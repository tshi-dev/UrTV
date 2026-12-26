"""23 the pages made on the evening of 26 December 2026, walked by the remote before a person's TV does it. Only where CELL_ONLY names it.
  update  4.3.8 with the usual favourites, then with the football look and favourites in the person's own order; the new build over it: all of it there, «الألعاب» second (R-1071, R-1077)
  home    a new install: «الألعاب» second, the first app has the focus and is whole; OK opens the games; a game's setup page stands still between one remote and phones (R-1052)
  centre  the arrows reach every block, all of them inside the screen; how long it takes to open; hold OK: move one, hide one, both kept; Back closes
  stocks  the three words and back, the arrows never leave their page (R-1104), a locked wallet is passed over without its PIN; with a slow or missing network the page still stands
  looks   «أشكال جاهزة» opens on the look that is on, seven rows, each one picked: the home comes up; back to «تلفزيونك» everything is as it was
  football its home with a team and without: up from the apps reaches a card, the arrows, back down
CELL_FACTORY=cuts: the power goes right after each choice (a block moved and hidden, a look, the favourites) and the choice has to be there afterwards.
Crashes and ANRs of the whole run are s9_logs' to count; here each part says whether our processes are the ones it began with, and their memory."""
import html
import os
import re
import time
import s13_pages
from tvlib import *

CUTS = "cuts" in os.environ.get("CELL_FACTORY", "")
FORWARD, BACKWARD = ("RIGHT", "LEFT") if LANG == "en" else ("LEFT", "RIGHT")   # along a row of ours: from its first thing on, and back
GAMES = "@games"
TEAM = "136013:Al-Hilal"
LIMIT = 62 * 60   # the job ends at 85 minutes; each part is let in only while there is time for it
LOOKS = ("tv", "couch", "tvos", "sport", "family", "calm", "clean")
LAYOUT = {"tv": "classic", "couch": "couch", "tvos": "tvos", "sport": "football", "family": "classic", "calm": "classic", "clean": "classic"}


# ---- what is on the screen, with the boxes
def nodes(name=""):
    """every node uiautomator sees: its words, its description, its box and its marks; kept under xml/ when it has a name. An open window of ours (the control centre, a question) is the one it reads"""
    x = ""
    for _ in range(4):   # nothing comes while something moves: asked again
        out("rm -f /sdcard/e.xml; uiautomator dump /sdcard/e.xml", 60)
        x = out("cat /sdcard/e.xml", 30)
        if "<node " in x:
            break
        time.sleep(2)
    if name:
        os.makedirs(f"{OUT}/xml", exist_ok=True)
        with open(f"{OUT}/xml/{name}.xml", "w", encoding="utf-8") as f:
            f.write(x)
    got = []
    for n in re.findall(r"<node [^>]*>", x):
        g = {k: html.unescape(v) for k, v in re.findall(r'([\w-]+)="([^"]*)"', n)}
        b = [int(v) for v in re.findall(r"-?\d+", g.get("bounds", ""))]
        if len(b) == 4:
            got.append({"text": g.get("text", ""), "desc": g.get("content-desc", ""), "box": b, **{k: g.get(k) == "true" for k in ("focused", "focusable", "clickable", "selected")}})
    return got


def lit(ns):
    """the deepest node with the focus"""
    at = [n for n in ns if n["focused"]]
    return at[-1] if at else None


def says(n):
    return (n["desc"] or n["text"]) if n else ""


def name_of(n):
    """a block's name: what its description says before its state"""
    return re.split(r"[،,]", says(n))[0].strip()


def screen():
    s = [int(v) for v in re.findall(r"\d+", out("wm size").split(":")[-1])[:2]] or [1920, 1080]
    return max(s), min(s)


def outside(ns):
    w, h = screen()
    return [says(n) for n in ns if says(n) and (n["box"][0] < 0 or n["box"][1] < 0 or n["box"][2] > w or n["box"][3] > h)]


def press(*keys, wait=0.6):
    for k in keys:
        key("DPAD_" + k if k in ("UP", "DOWN", "LEFT", "RIGHT", "CENTER") else k, 8)
        time.sleep(wait)


def facts():
    return {k.strip(): v.strip() for k, s, v in (l.partition(":") for l in saver_get().splitlines()) if s and re.match(r"^\w+$", k.strip())}


def row():
    """the favourites as they stand: the packages in their order"""
    d = dock("GET_DOCK")
    return [p.strip() for p in d.split(":", 1)[1].split(",") if p.strip()] if d.startswith("dock:") else []


def second(now, was):
    """«الألعاب» is second and the others stand as they stood"""
    return len(now) > 1 and now[1] == GAMES and now.count(GAMES) == 1 and [p for p in now if p != GAMES] == was


def verdict(what, bad, note=""):
    bad = [b for b in bad if b]
    result("23 " + what, "FAIL" if bad else "PASS", "; ".join(bad + [note] if note else bad) or "fine")
    return not bad


def cut(what):
    """the power goes and comes back; the home stands again"""
    adb("reboot")
    took = wait_boot()
    if took is None:
        result(f"23 the power goes after {what}", "SKIP", "the emulator did not come back in 5 minutes: the machine, not the app")
        return False
    out("logcat -G 8M")
    came = wait_front(HOME, 90)
    time.sleep(12)
    look = shot("23-cut-" + re.sub(r"\W+", "-", what))
    verdict(f"the power goes after {what}", ["" if came is not None else f"the home did not come: {front()}", f"{look[0]:.0%} black" if blank(look) else ""], f"booted in {took:.0f} s")
    return True


# ---- the parts
def new_build(name, fresh):
    if fresh:
        out(f"pm uninstall {HOME}")
        out(f"pm uninstall {SAVER}")
    for apk in ("app-debug.apk", "launcher-debug.apk", "extras-debug.apk"):
        ok, o = install(apk)
        if not ok:
            result(f"23 {name}: the new build installs", "FAIL", f"{apk}: {o}")
            return False
    return True


def update():
    """twice: the favourites nobody touched, then the person's own order with the football look"""
    if not os.path.exists(f"{APKS}/old-launcher-debug.apk"):
        result("23 update from 4.3.8", "SKIP", "4.3.8 could not be built from its tag in this run")
        return
    KEEP = ("city", "homelayout", "home_panel", "accent", "teams", "stocks", "clock24", "lang", "background", "digits")
    for own in (False, True):
        what = "an update from 4.3.8, " + ("their own order and the football look" if own else "the usual favourites")
        out(f"pm uninstall {HOME}")
        out(f"pm uninstall {SAVER}")
        for apk in ("old-app-debug.apk", "old-launcher-debug.apk"):
            ok, o = install(apk, "-g")
            if not ok:
                result("23 " + what, "BROKEN", f"4.3.8 did not install: {apk}: {o}")
                return
        make_default()
        open_home(12)
        saver(f"--es city '{RIYADH}' --es lang {LANG} --es teams {TEAM} --es stocks 2222,1120 --es accent teal")
        if own:
            saver("--es homelayout football --es clock24 on")
            apps = [a.split("|")[0].strip() for a in dock("LIST_APPS").split("\n") if "." in a.split("|")[0]]
            dock("SET_DOCK", "--es apps " + ",".join(reversed(apps[:4])))
        open_home(8)
        was, before = row(), facts()
        shot(f"23-update-{int(own)}-before")
        if not new_build(what, False):
            return
        time.sleep(4)
        go_home()
        came = wait_front(HOME, 45)
        time.sleep(15)
        saver("--es start same")
        if own and CUTS:
            cut("the update")
        else:
            open_home(12)
        now, after = row(), facts()
        look = shot(f"23-update-{int(own)}-after")
        lost = [f"{k}: «{before[k][:60]}» became «{after.get(k, 'nothing')[:60]}»" for k in KEEP if k in before and before[k] != after.get(k)]
        verdict(what, ["" if came is not None else "the home did not come to the front", f"{look[0]:.0%} black" if blank(look) else "",
                       "" if was else "4.3.8 gave no favourites to compare with", "" if second(now, was) else f"the favourites were {was}, now {now}", "; ".join(lost)], f"{len(was)} favourites, «الألعاب» second")
        judge("23 remote after " + what, walk(20))


def start():
    """a new install, chosen as the home, past its first questions"""
    if not new_build("a new install", True):
        return False
    out(f"am start -W -n {HOME_ACT}", 90)
    time.sleep(12)
    saver("--es start same")
    saver(f"--es city '{RIYADH}' --es lang {LANG}")
    make_default()
    out(f"am force-stop {HOME}")
    open_home(15)
    return True


def home():
    ns, w = nodes("23-home"), screen()[0]
    look = shot("23-home")
    fav, at = row(), lit(ns)
    label = {a.split("|")[0].strip(): a.split("|")[1].strip() for a in dock("LIST_APPS").split("\n") if "|" in a}
    texts = lambda x: [n["text"] for n in x if n["text"]]
    bad = [f"{look[0]:.0%} black" if blank(look) else "", "" if len(fav) > 1 and fav[1] == GAMES else f"«الألعاب» is not second: {fav}"]
    if not at:
        bad.append("nothing has the focus")
    else:
        b = at["box"]
        beside = [n["box"] for n in ns if n["focusable"] and n["box"][1] < (b[1] + b[3]) // 2 < n["box"][3] and n["box"][2] - n["box"][0] < w // 2]
        first = min(x[0] for x in beside) >= b[0] - 4 if LANG == "en" else max(x[2] for x in beside) <= b[2] + 4
        bad += ["" if first else f"the focus at {b} is not on the row's first tile", f"the first tile is cut: {b}" if outside([dict(at, desc="x")]) else "",
                "" if not fav or label.get(fav[0], "?") in texts(ns) else f"the name shown is not the first app's «{label.get(fav[0])}»"]
    verdict("home: «الألعاب» second, the first app in focus and whole", bad, ",".join(fav))
    word = words("الألعاب")
    press(FORWARD, wait=1.2)
    ns = nodes("23-home-games")
    shot("23-home-games")
    on = any(word in (n["text"], n["desc"]) for n in ns)
    press("CENTER")
    t, came = time.monotonic(), None
    while came is None and time.monotonic() - t < 25:
        f = front()
        came = f if f.startswith(SAVER + "/") else None
        time.sleep(0.5)
    time.sleep(5)
    f, look = front(), shot("23-games-opened")
    verdict("home: OK on «الألعاب» opens the games", ["" if on else "one arrow from the first app did not say «الألعاب»", "" if came else f"{f} is in front", "" if any(x in f for x in ("Games", "Hub")) else f"another page of ours: {f}", f"{look[0]:.0%} black" if blank(look) else ""], f)
    press("BACK", "BACK", wait=2)
    go_home()
    time.sleep(4)
    verdict("home: Back and Home from the games", ["" if front().startswith(HOME + "/") else f"{front()} is in front"])


def setup_page():
    """one game's page before it starts: from one remote to phones and back, nothing that stays moves (R-1052)"""
    ask, one, many = words("كيف تلعبون؟"), words("ريموت واحد"), words("جوالات")
    no = s13_pages.open_page(SAVER, ".MissingWordActivity")
    time.sleep(5)
    if no:
        result("23 a game's setup page stands still", "FAIL", f"it did not open: {front()}; {no}")
        return
    chips = lambda ns: [n for n in ns if ": " in n["desc"]]
    ns = nodes("23-setup-one")
    rows = list(dict.fromkeys(n["desc"].split(": ")[0] for n in chips(ns)))
    shot("23-setup-one")
    if not any(n["desc"] == f"{ask}: {many}" for n in ns):
        result("23 a game's setup page stands still", "FAIL", f"no «{ask}» with «{many}» on it: {rows}")
        return

    def pick(way):
        """the focus is drawn and not Android's: from the start button up to the first row, along it, OK"""
        up = len(dict.fromkeys(n["desc"].split(": ")[0] for n in chips(nodes())))
        press("DOWN", "DOWN", *["UP"] * up, *[BACKWARD] * 3, *([FORWARD] if way == many else []), "CENTER", wait=0.4)
        time.sleep(1.5)

    pick(one)
    a = nodes("23-setup-one")
    pick(many)
    b = nodes("23-setup-phones")
    shot("23-setup-phones")
    phones = [n["text"] for n in b if n["text"] in (words("على عدد الجوالات"), words("كل واحد يكتب اسمه في جواله"))]
    pick(one)
    c = nodes("23-setup-one-again")
    shot("23-setup-one-again")
    place = lambda ns: {says(n): n["box"] for n in ns if says(n) and sum(says(m) == says(n) for m in ns) == 1}
    pa, pb, pc = place(a), place(b), place(c)
    moved = [f"«{k}» from {pa[k]} to {pb[k]}" for k in pa if k in pb and any(abs(x - y) > 2 for x, y in zip(pa[k], pb[k]))]
    back = [k for k in pa if pc.get(k) != pa[k]]
    verdict("a game's setup page stands still between one remote and phones", ["" if phones else "the page did not go over to phones (nothing on it says so)", "moved: " + "; ".join(moved[:5]) if moved else "",
            "not as before after going back: " + ", ".join(back[:5]) if back else "", "" if len(set(pa) & set(pb)) > 5 else f"only {len(set(pa) & set(pb))} things to compare"], f"{len(set(pa) & set(pb))} things in their place")
    press("BACK", wait=2)


def popup():
    return "PopupWindow" in out("dumpsys window windows | grep -E 'Window #|Window\\{'")


def open_center(ask="center"):
    """opened as the settings' own button does it; the seconds until its window stands, counted on the TV itself (a dumpsys each time: about a tenth of a second is that)"""
    go_home()
    time.sleep(3)
    said = out(f"dumpsys gfxinfo {HOME} reset > /dev/null; a=$(cut -d ' ' -f 1 /proc/uptime); am start -n {HOME_ACT} --es open {ask} > /dev/null; n=0; "
               "while [ $n -lt 60 ]; do dumpsys window windows | grep -q PopupWindow && break; n=$((n+1)); done; echo $a $(cut -d ' ' -f 1 /proc/uptime) $n", 90)
    v = re.findall(r"[\d.]+", said)
    time.sleep(3)
    return float(v[-2]) - float(v[-3]) if len(v) >= 3 and int(float(v[-1])) < 60 else None


def blocks(ns):
    """the page's own buttons: what can be pressed and says a name"""
    return [n for n in ns if n["clickable"] and n["focusable"] and says(n)]


def step(a, b, stuck):
    """the arrow from one box towards another; the other way round when the first moved nothing"""
    down = b[1] >= a[3] - 4
    up = b[3] <= a[1] + 4
    side = "RIGHT" if b[0] + b[2] > a[0] + a[2] else "LEFT"
    first = "DOWN" if down else "UP" if up else side
    other = side if first in ("DOWN", "UP") else "DOWN" if b[1] > a[1] else "UP"
    return other if stuck else first


def reach(target, most=9):
    """the arrows to the block of this name; what had the focus on the way"""
    seen, stuck = [], False
    for _ in range(most):
        ns = nodes()
        at, to = lit(ns), next((n for n in blocks(ns) if name_of(n) == target), None)
        if not at or not to:
            return seen, False
        seen.append(name_of(at))
        if name_of(at) == target:
            return seen, True
        k = step(at["box"], to["box"], stuck)
        press(k)
        stuck = lit(nodes()) == at
    return seen, name_of(lit(nodes())) == target


def hold():
    """OK held for a second. A View waits for a real hold: the key goes down and up on the emulator's own keyboard; `input` can only do it on newer Androids"""
    want = {words("انقل"), words("أخفِ")}
    there = lambda: bool(want & {says(n) for n in nodes()})
    if "held" not in STATE:
        STATE["held"] = [d for d, body in re.findall(r"add device \d+: (\S+)\n(.*?)(?=add device|\Z)", out("getevent -pl"), re.S) if "KEY_ENTER" in body and "KEY_A" in body]
    for dev in STATE["held"]:
        for su in ("", "su 0 "):
            send = lambda v: f"{su}sendevent {dev} 1 28 {v}; {su}sendevent {dev} 0 0 0"
            said = out(f"{send(1)}; sleep 1; {send(0)}")
            time.sleep(1.2)
            if there():
                return "a key held on the keyboard" + (" (as root)" if su else "")
            if "denied" not in said.lower():
                break
    for how in ("--longpress", "--duration 1200"):
        out(f"input keyevent {how} KEYCODE_DPAD_CENTER")
        time.sleep(1.2)
        if there():
            return "input " + how
        if not popup():   # it was taken for a short press, which opened the block's page
            open_center()
    return ""


def choose(word):
    """a line of the small menu: down to it, OK"""
    for _ in range(4):
        if says(lit(nodes())) == word:
            press("CENTER", wait=1.5)
            return True
        press("DOWN")
    return False


def rounds(ns):
    """the line of round buttons, in reading order: the lowest line but the bottom words"""
    all_, more = blocks(ns), words("المزيد")
    all_ = [n for n in all_ if name_of(n) != more]
    low = max((n["box"][1] for n in all_), default=0)
    return [name_of(n) for n in sorted((n for n in all_ if abs(n["box"][1] - low) < 12), key=lambda n: n["box"][0], reverse=LANG != "en")]


def centre():
    took = open_center()
    ns = nodes("23-centre")
    look = shot("23-centre")
    frames = re.search(r"Janky frames: ([^\n]*)", out(f"dumpsys gfxinfo {HOME}"))
    have = [name_of(n) for n in blocks(ns)]
    result("23 control centre: how long until it stands", "INFO", f"{'it did not come' if took is None else f'{took:.1f} s'}; frames so far: {frames.group(1) if frames else 'unknown'}; memory: home {pss(HOME)} MB")
    if not verdict("control centre: it opens, whole", ["" if took is not None and popup() else "no window of it", f"{look[0]:.0%} black" if blank(look) else "", "" if len(have) >= 8 else f"only {have}",
                   "outside the screen: " + " / ".join(outside(ns)[:4]) if outside(ns) else "", "" if lit(ns) else "nothing has the focus"], f"{len(have)} blocks: " + ", ".join(have)):
        if not popup():
            return
    seen, lost, away = set(), [], ""
    for name in have:
        if name in seen:
            continue
        way, ok = reach(name)
        seen |= set(way)
        if ok:
            seen.add(name)
        elif name not in seen:
            lost.append(f"{name} (by {' > '.join(way[-4:])})")
        if not popup():
            away = f"the page closed on the way to {name}: {front()}"
            break
    shot("23-centre-walked")
    verdict("control centre: the arrows reach every block", ["not reached: " + "; ".join(lost) if lost else "", away], f"{len(seen & set(have))} of {len(have)}")

    # hold: one of the round buttons goes one place on, another is hidden; both are kept after the page closed
    move, gone = words("المدينة"), words("سرعة النت")
    line = rounds(nodes())
    if move not in line or gone not in line:
        result("23 control centre: hold, move and hide", "FAIL", f"«{move}» or «{gone}» is not in the line {line}")
        return
    reach(move)
    how = hold()
    shot("23-centre-menu")
    if not how:
        result("23 control centre: hold, move and hide", "INFO", "no way to hold a key on this image: not tried here")
    else:
        i = line.index(move)
        want = line[:i] + [line[i + 1], move] + line[i + 2:] if i + 1 < len(line) else line
        ok = choose(words("انقل"))
        press(FORWARD, wait=1)
        shot("23-centre-moving")
        press("CENTER", wait=1.2)
        after = rounds(nodes("23-centre-moved"))
        bad = ["" if ok else f"no «{words('انقل')}» in the menu", "" if after == want else f"moved, the line is {after}, wanted {want}"]
        reach(gone)
        hidden = bool(hold()) and choose(words("أخفِ"))
        time.sleep(1)
        after = [name_of(n) for n in blocks(nodes("23-centre-hidden"))]
        bad += ["" if hidden else f"«{gone}» could not be hidden", f"«{gone}» still stands there" if gone in after else "", "" if popup() else "the page closed by itself"]
        kept = [n for n in after]
        verdict("control centre: hold, move and hide", bad, how)
        if CUTS:
            cut("a block was moved and hidden")
        else:
            press("BACK", wait=1.5)
        open_center()
        ns = nodes("23-centre-again")
        shot("23-centre-again")
        now = [name_of(n) for n in blocks(ns)]
        verdict("control centre: moved and hidden stay after it closed", ["" if now == kept else f"now {now}, it was {kept}"], "as it was left")
    for n in range(3):
        if not popup():
            break
        press("BACK", wait=1.5)
    verdict("control centre: Back closes it", ["still there after three" if popup() else "", "" if front().startswith(HOME + "/.MainActivity") else f"{front()} is in front"])
    judge("23 remote on the home after the control centre", walk(12))


def stocks():
    three = [words(w) for w in ("أسهمي", "محفظتي", "العملات")]
    no = s13_pages.open_page(HOME, ".MarketsActivity")
    if no:
        result("23 stocks", "FAIL", f"the page did not come: {front()}; {no}")
        return
    time.sleep(8)
    shown = lambda ns: next((n["text"] for n in ns if n["selected"] and n["text"] in three), "")
    held = lambda ns: next((n["text"] for n in ns if n["focused"] and n["text"] in three), "")

    def to_word():
        for _ in range(9):
            if held(nodes()):
                return True
            press("UP")
        return False

    ns = nodes("23-stocks")
    look = shot("23-stocks")
    if not verdict("stocks: the page stands" + ("" if online() else " with no network"), [f"{look[0]:.0%} black" if blank(look) else "", "" if shown(ns) == three[0] else f"it opened on «{shown(ns)}»",
                   "" if all(any(n["text"] == w for n in ns) for w in three) else "not all three words are there", "" if lit(ns) else "nothing has the focus", "outside: " + " / ".join(outside(ns)[:3]) if outside(ns) and len(outside(ns)) > 40 else ""], f"{len(ns)} nodes"):
        if not shown(ns):
            return
    bad, path = ["" if to_word() else "UP does not come to the words"], []
    for k in (FORWARD, FORWARD, BACKWARD, BACKWARD):
        press(k, wait=2)
        ns = nodes()
        path.append(shown(ns))
        if len(path) == 2:
            shot("23-stocks-currencies")
    verdict("stocks: the three words and back", bad + ["" if path == [three[1], three[2], three[1], three[0]] else f"the pages came as {path}"], " > ".join(path))
    for i in (1, 2):   # R-1104: up and the outer arrows from the page's own buttons
        to_word()
        for _ in range(3):   # from wherever it stands to this word
            now = held(nodes())
            if now == three[i] or not now:
                break
            press(FORWARD if three.index(now) < i else BACKWARD, wait=1.5)
        time.sleep(1.5)
        press("DOWN", wait=1.2)
        ns = nodes(f"23-stocks-page-{i}")
        shot(f"23-stocks-page-{i}")
        inside, left = lit(ns), []
        for k in ("LEFT", "LEFT", "LEFT", "LEFT", "RIGHT", "RIGHT", "RIGHT", "RIGHT", "UP"):
            press(k, wait=0.9)
            now = shown(nodes())
            if now != three[i]:
                left.append(f"{k} went to «{now}»")
                break
        verdict(f"stocks: the arrows stay on «{three[i]}» (R-1104)", ["" if inside and says(inside) not in three else "DOWN did not go into the page", *left], f"from «{says(inside)[:40]}»")
    wallet(three, shown, held, to_word)
    press("BACK", wait=2)
    if front().startswith(HOME + "/.MarketsActivity"):
        press("BACK", wait=2)
    verdict("stocks: Back leaves", [f"{front()} is in front" if "MarketsActivity" in front() else ""])


def wallet(three, shown, held, to_word):
    """the wallet asks for the PIN: the arrows pass over its word, no question opens until OK (R-1104)"""
    file = "shared_prefs/portfolio.xml"
    out(f"am force-stop {HOME}")
    was = out(f"run-as {HOME} cat {file}")
    dock("PIN_SET", "--es pin 4711")
    out(f"am force-stop {HOME}")
    out(f"echo \"<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map><boolean name='lock_with_pin' value='true' /></map>\" | run-as {HOME} sh -c 'cat > {file}'")
    if "lock_with_pin" not in out(f"run-as {HOME} cat {file}"):
        result("23 stocks: a locked wallet is passed over", "INFO", "the lock could not be written on this image: not tried")
    else:
        s13_pages.open_page(HOME, ".MarketsActivity")
        time.sleep(8)
        n0, ok = s13_pages.windows(HOME), to_word()
        press(FORWARD, wait=2)
        a = nodes("23-stocks-locked")
        shot("23-stocks-locked")
        asked = s13_pages.windows(HOME) > n0 or "MarketsActivity" not in front()
        press(FORWARD, wait=2)
        b = nodes()
        press(BACKWARD, BACKWARD, wait=2)
        c = nodes()
        verdict("stocks: a locked wallet is passed over", ["" if ok else "UP does not come to the words", "it asked for the PIN on the way" if asked else "", f"the locked wallet opened" if shown(a) == three[1] else "",
                "" if held(a) == three[1] else f"the focus is on «{says(lit(a))}», not on the wallet's word", "" if shown(b) == three[2] else f"after it «{shown(b)}», not the currencies", "" if shown(c) == three[0] else f"back, «{shown(c)}»"], "no question on the way")
    out(f"am force-stop {HOME}")
    if "<map" in was:
        out(f"cat > /data/local/tmp/portfolio.xml << 'EOF'\n{was.strip()}\nEOF\nrun-as {HOME} sh -c 'cat > {file}' < /data/local/tmp/portfolio.xml; rm -f /data/local/tmp/portfolio.xml")
    else:
        out(f"run-as {HOME} rm -f {file}")
    dock("PIN_OFF")
    s13_pages.open_page(HOME, ".MarketsActivity")
    time.sleep(3)


def looks_page():
    """the settings, their row «أشكال جاهزة», OK: the seven rows, or nothing"""
    word = words("أشكال جاهزة")
    out(f"am force-stop {SAVER}")
    out(f"am start -W --activity-clear-task -n {SAVER}/.SettingsActivity --es screen look --es hubAt look --es want 'أشكال جاهزة'", 60)
    time.sleep(5)
    s13_pages.into()   # a style with its sections at the side
    for n in range(14):
        ns = nodes()
        at = lit(ns)
        b = at["box"] if at else [0, 0, 0, 0]
        if at and any(x["text"] == word and b[0] <= x["box"][0] and b[1] <= x["box"][1] and x["box"][3] <= b[3] for x in ns):
            break
        press("DOWN" if n else "UP")
    press("CENTER", wait=3)
    ns = nodes("23-looks")
    title = words("وش شكل شاشتك؟")
    return ns if any(n["text"] == title for n in ns) else []


def looks():
    KEEP = ("homelayout", "home_panel", "accent", "settingsstyle", "background", "favbar", "clock", "appsstyle", "look", "appearance", "city", "teams")
    current, first, before = words("الحالي"), None, facts()
    now = "tv"
    for i, k in enumerate(LOOKS[1:] + LOOKS[:1]):
        ns = looks_page()
        if not ns:
            verdict(f"looks: the page opens ({k})", [f"it did not: {front()}, focus on «{says(lit(nodes()))}»"])
            continue
        rows = [n for n in ns if n["focusable"] and n["desc"]]
        at = lit(ns)
        if first is None:
            shot("23-looks")
        bad = ["" if len(rows) == 7 else f"{len(rows)} rows", "" if at and current in at["desc"] else f"it opened on «{says(at)[:40]}», not on the look that is on", "outside: " + " / ".join(x[:30] for x in outside(rows)) if outside(rows) else ""]
        move = LOOKS.index(k) - LOOKS.index(now)
        press(*(["DOWN"] * move if move > 0 else ["UP"] * -move), wait=0.8)
        if i in (0, 3):
            shot(f"23-looks-on-{k}")
        press("CENTER", wait=2)
        if any(words("خلّ بطاقاتي داخل التصميم") == n["text"] for n in nodes()):   # a full design asks about the cards: the first answer keeps them
            press("CENTER", wait=2)
        first, now = True, k
        got = facts()
        open_home(20)
        look = shot(f"23-look-{k}")
        bad += ["" if got.get("preset", "").startswith(k) else f"the look says «{got.get('preset')}»", "" if got.get("homelayout") == LAYOUT[k] else f"its home is {got.get('homelayout')}, not {LAYOUT[k]}",
                "" if front().startswith(HOME + "/") else f"{front()} is in front", f"{look[0]:.0%} black" if blank(look) else ""]
        verdict(f"looks: {k}", bad, f"home {pss(HOME)} MB, screensaver {pss(SAVER)} MB")
        if k == "sport" and CUTS and cut("a look was chosen"):
            verdict("looks: the chosen one is there after the power went", ["" if facts().get("preset", "").startswith(k) else f"it is «{facts().get('preset')}»"])
    after = facts()
    verdict("looks: back to «تلفزيونك» everything is as it was", [f"{k}: «{before[k][:50]}» became «{after.get(k, 'nothing')[:50]}»" for k in KEEP if k in before and before[k] != after.get(k)], f"{sum(k in before for k in KEEP)} things")


def football():
    said = saver("--es homelayout football")
    for team in (TEAM, ""):
        what = "with a team" if team else "without a team"
        saver(f"--es teams '{team}'")
        out(f"am force-stop {HOME}")
        open_home(30)
        name = "23-football-" + ("team" if team else "none")
        look = shot(name)
        a, h = lit(nodes(name)), screen()[1]
        bad = [f"{look[0]:.0%} black" if blank(look) else "", "" if "football" in saver_get() else f"the look is not on: {said[:60]}"]
        press("UP", wait=2)
        b = lit(nodes(name + "-card"))
        shot(name + "-card")
        if not a or not b:
            bad.append("nothing has the focus")
        else:
            bad.append("" if b["box"][3] <= a["box"][1] + h // 20 and b["box"] != a["box"] else f"UP from the apps at {a['box']} stands at {b['box']}: not a card")
        note = f"UP reaches «{says(b)[:70]}»"
        went = {says(b)}
        for k in (FORWARD, FORWARD, BACKWARD, BACKWARD, BACKWARD, "UP", "DOWN"):
            press(k, wait=0.9)
            went.add(says(lit(nodes())))
        press("DOWN", "DOWN", "DOWN", wait=0.9)
        c = lit(nodes(name + "-back"))
        bad += ["" if c and a and c["box"][1] >= a["box"][1] - h // 20 else f"DOWN does not come back to the apps: {c['box'] if c else 'no focus'}", "" if front().startswith(HOME + "/") else f"{front()} is in front"]
        verdict(f"football home {what}", bad, note + f"; the arrows were on {len(went)} things")
        judge(f"23 remote on the football home {what}", walk(20))
    saver("--es homelayout classic")


def run():
    began = time.monotonic()
    parts = (("the update", update, 0), ("a new install", start, 0), ("home", home, 0), ("a game's setup page", setup_page, 0), ("control centre", centre, 0), ("football home", football, 48), ("stocks", stocks, 52), ("looks", looks, 48))
    for name, part, by in (parts if not CUTS else parts[:5] + parts[7:] + parts[5:7]):   # with the power going, the looks come before what has no choice in it
        if time.monotonic() - began > (by * 60 or LIMIT):
            result(f"23 {name}", "SKIP", "no time left in this job")
            continue
        mark("s23-" + name.replace(" ", "-").replace("'", ""))
        s, p = time.monotonic(), (pid(HOME), pid(SAVER))
        try:
            if part() is False:
                return
        except Exception as e:   # one part that breaks says so and the next one runs
            result(f"23 {name}", "BROKEN", f"the script itself: {type(e).__name__} {e} at line {e.__traceback__.tb_next.tb_lineno if e.__traceback__.tb_next else '?'}")
        result(f"23 {name}: end", "INFO", f"{time.monotonic() - s:.0f} s; processes {p} then {(pid(HOME), pid(SAVER))}; memory: home {pss(HOME)} MB, screensaver {pss(SAVER)} MB")
        go_home()
        time.sleep(3)
