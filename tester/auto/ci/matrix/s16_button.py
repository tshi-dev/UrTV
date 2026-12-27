"""16 the update as people do it: the released 4.3.8 (built from its tag, pointed at this machine) opens «تحديث تلفزيوني» on the TV, downloads 4.4 itself, and Android's installer is answered
with the remote's OK. Twice: UrTV is the TV's home, and UrTV beside the TV's own home (25 December 2026: most people have 4.3.8)"""
import functools
import http.server
import os
import re
import threading
import time
from tvlib import *
import s12_download as dl

PAGE = "sa.urtv.home/.UpdateActivity"
ROWS = ("city", "home_panel", "accent", "teams", "clock24", "lang")


def facts():
    g = saver_get()
    f = {k: (m.group(1).strip() if (m := re.search(rf"^{k}\s*[:=]\s*(.*)$", g, re.M)) else None) for k in ROWS}
    f["dock"] = dock("GET_DOCK")
    return f


def update(tag):
    """the page is opened and every question answered with OK, as a person would: (did both apps rise, what was seen)"""
    want = {p: dl.on_tv(p)[1] for p in (SAVER, HOME)}
    seen, shots, t, pressed = [], 0, time.monotonic(), ""
    out(f"am start -n {PAGE}")
    while time.monotonic() - t < 420:
        time.sleep(3)
        now = {p: dl.on_tv(p)[1] for p in want}
        if all(now[p] > want[p] for p in want):
            time.sleep(12)
            return True, seen, round(time.monotonic() - t)
        ns = dl.nodes()
        if not ns:
            continue
        words_ = [n[0] for n in ns if n[0]]
        for w in words_:
            if w not in seen:
                seen.append(w)
                shots += 1
                if shots <= 14:
                    shot(f"16-{tag}-{shots:02d}")
                    break
        theirs = [n for n in ns if n[0].strip().lower() in dl.INSTALL and any(x in n[7] for x in ("packageinstaller", "vending", "gms"))]
        if theirs:   # Android's own question, or Play Protect's
            if theirs[0][4]:
                key("DPAD_CENTER")
            else:
                dl.tap(theirs[0])
            continue
        ours = [n for n in ns if n[4] and n[7] == HOME and n[0]]
        if ours and front().endswith("UpdateActivity"):   # the one button of our page has the focus: OK
            if ours[0][0] != pressed or int(time.monotonic() - t) % 30 < 4:
                key("DPAD_CENTER")
            pressed = ours[0][0]
        elif time.monotonic() - t > 60 and not front().startswith(("sa.urtv.", "com.android.packageinstaller", "com.google.android.packageinstaller")) and not any("installer" in n[7] for n in ns):
            out(f"am start -n {PAGE}")   # the home was replaced under the page: the person opens it again
    return False, seen, 420


def one(tag, main):
    for p in STATE.get("off", []):
        out(f"pm enable --user 0 {p}")
    out(f"pm uninstall {HOME}")
    out(f"pm uninstall {SAVER}")
    time.sleep(3)
    for apk in ("old-app-debug.apk", "old-launcher-debug.apk"):
        ok, o = install(apk, "-g")
        if not ok:
            result(f"16 {tag}: 4.3.8 is on the TV", "FAIL", f"{apk}: {o}")
            return
    if main:
        make_default()
        open_home(12)
    else:
        out(HOME_ICON, 90)
        time.sleep(10)
    saver(f"--es city '{RIYADH}' --es home_panel stocks,verse --es accent teal --es clock24 on --es teams 136013:Al-Hilal --es lang {LANG}")
    apps = [x.split("|")[0].strip() for x in dock("LIST_APPS").split("\n") if "." in x.split("|")[0]]
    dock("SET_DOCK", "--es apps " + ",".join(reversed(apps[:3])))   # chosen by the person: the automatic row is by name, and Play Store changes its own name when it updates itself
    out(f"appops set {HOME} REQUEST_INSTALL_PACKAGES allow; appops write-settings")   # the person's one-time «السماح» for this app
    time.sleep(3)
    old, was = facts(), resolves()
    ok, seen, secs = update(tag)
    codes = {p.split(".")[-1]: dl.on_tv(p)[1] for p in (SAVER, HOME)}
    result(f"16 {tag}: the update button of 4.3.8 brings 4.4", "PASS" if ok else "FAIL", f"{codes} after {secs} s; seen: " + " | ".join(seen)[:700])
    if not ok:
        shot(f"16-{tag}-stuck")
        return
    shot(f"16-{tag}-end")
    result(f"16 {tag}: what stands on the screen after it", "INFO", f"{front()}; {[w[0] for w in dl.nodes() if w[0]][:8]}")
    new = facts()
    for f in (old, new):
        f["dock"] = f["dock"] and ",".join([p for p in f["dock"].split(": ", 1)[-1].split(",") if p != "@games"][:3])   # their three, in their order: «الألعاب» is a new tile of 4.4 (R-1071), and what fills the row after them GET_DOCK lists otherwise in 4.3.8 (R-1125; the screen itself is s23's)
    lost = [f"{k}: «{str(old[k])[:400]}» became «{str(new[k])[:400]}»" for k in old if old[k] is not None and old[k] != new[k]]
    result(f"16 {tag}: everything is kept", "FAIL" if lost else "PASS", "; ".join(lost) or ", ".join(k for k in old if old[k] is not None))
    go_home()
    time.sleep(8)
    f = front()
    s = shot(f"16-{tag}-home")
    good = not blank(s) and resolves() == was and f.startswith("sa.urtv.") == main
    result(f"16 {tag}: the Home key goes where it went", "PASS" if good else "FAIL", f"{f} in front, HOME {resolves()} (before: {was}), {s[0]:.0%} black")
    if main:
        saver("--es start same")
        open_home(8)
        w = walk(20)
        result(f"16 {tag}: the remote, 20 keys", "PASS" if not w["away"] and w["moves"] >= 8 else "FAIL", f"focus moved {w['moves']} of {w['n']}, slowest {w['max']:.1f} s {w['away']}")


def run():
    if not os.path.exists(f"{APKS}/old-launcher-debug.apk"):
        result("16 the update button of 4.3.8", "SKIP", "4.3.8 could not be built from its tag in this run")
        return
    with open(f"{APKS}/version.txt", "w", encoding="ascii") as f:
        f.write("3.900\n")
    dl.Files.REL["version.txt"] = "version.txt"
    web = http.server.ThreadingHTTPServer(("0.0.0.0", dl.PORT), functools.partial(dl.Files, directory=APKS))
    threading.Thread(target=web.serve_forever, daemon=True).start()
    out("am start -W -a android.settings.SETTINGS", 60)
    time.sleep(3)
    key("HOME")   # does this image answer the Home key at all (s1_fresh)?
    time.sleep(4)
    STATE["home_key"] = "settings/" not in front()
    try:
        one("main", True)
        one("beside", False)
    finally:
        web.shutdown()
        web.server_close()
