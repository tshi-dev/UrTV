"""What every scenario of the fake-TV matrix shares (tester/auto/ci/matrix/run.py): adb, the front app, the focus, the walk with the D-pad, shots, the results.
Only for the CI emulators: run.py stops on anything whose ro.kernel.qemu is not 1."""
import os
import re
import struct
import subprocess
import time

HOME = "sa.urtv.home"
SAVER = "sa.urtv.screensaver"
HOME_ACT = HOME + "/.MainActivity"
HOME_ICON = f"am start -W -a android.intent.action.MAIN -c android.intent.category.LEANBACK_LAUNCHER -n {HOME}/.HomeTile"   # our tile in the TV's own home; the activity itself does not take this category (Android 13 says so)
OUT = os.environ.get("OUT", "matrix-out")
APKS = os.environ.get("APKS", "apks")
LANG = os.environ.get("CELL_LANG", "ar")
RIYADH = "الرياض"
RESULTS = []
STATE = {"baseline_max": 0.0, "baseline_med": 0.0, "tag": "start"}


def sh(cmd, timeout=60):
    """one command in the TV's shell: (seconds it took, its output); a command that does not come back is said, never waited for"""
    t = time.monotonic()
    try:
        r = subprocess.run(["adb", "shell", cmd], capture_output=True, timeout=timeout)
        out = (r.stdout + r.stderr).decode("utf-8", "replace").replace("\r", "")
    except subprocess.TimeoutExpired:
        out = "TIMEOUT"
    return time.monotonic() - t, out


def out(cmd, timeout=60):
    return sh(cmd, timeout)[1]


def adb(*a, timeout=180):
    try:
        r = subprocess.run(["adb", *a], capture_output=True, timeout=timeout)
        return r.returncode, (r.stdout + r.stderr).decode("utf-8", "replace").replace("\r", "")
    except subprocess.TimeoutExpired:
        return 99, "TIMEOUT"


def say(s):
    print(time.strftime("%H:%M:%S ") + s, flush=True)


def result(name, verdict, why):
    why = " ".join(str(why).split())
    if verdict == "FAIL" and adb("get-state", timeout=20)[0] != 0:   # still a FAIL (nothing was proved), but the line says that this cell has to run again
        why = "THE FAKE TV ITSELF DIED: " + why
    RESULTS.append((name, verdict, why))
    with open(f"{OUT}/results.tsv", "a", encoding="utf-8") as f:
        f.write(f"{name}\t{verdict}\t{why}\n")
    say(f"{verdict}  {name}: {why}")


def mark(tag):
    """a line in the TV's own log, so a crash can be put to its scenario afterwards"""
    STATE["tag"] = tag
    out(f"log -t FAKETV begin-{tag}")


# ---- the apps
def broadcast(pkg, recv, action, extras=""):
    raw = out(f"am broadcast -n {pkg}/{recv} -a {pkg}.{action} {extras}", 90)
    m = re.search(r'data="(.*)"', raw, re.S)
    return m.group(1) if m else "error: no answer (" + raw[-160:] + ")"


def saver(extras):
    return broadcast(SAVER, ".SaverReceiver", "SET", extras)


def saver_get():
    return broadcast(SAVER, ".SaverReceiver", "GET")


def dock(action, extras=""):
    return broadcast(HOME, ".DockReceiver", action, extras)


def install(apk, *flags):
    rc, o = adb("install", "-r", "-d", *flags, f"{APKS}/{apk}", timeout=300)
    return "Success" in o, o[-200:]


def others():
    """the packages that answer the Home key besides ours (the stock homes and the setup wizard); Android's own fallback in the settings app stays"""
    q = out("cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME")
    return sorted({m for m in re.findall(r"^\s*([\w.]+)/[\w.$]+\s*$", q, re.M) if m not in (HOME, "com.android.tv.settings", "com.android.settings", "android")})


def make_default():
    """UrTV as the Home of this TV, in the setup's own order (SetupEngine): the role, the home activity, the wizard and the stock homes off, the home activity again"""
    off = others()
    o = out(f"cmd role add-role-holder --user 0 android.app.role.HOME {HOME}; cmd package set-home-activity --user 0 {HOME_ACT}")
    for p in off:
        o += out(f"pm disable-user --user 0 {p}")
    o += out(f"cmd package set-home-activity --user 0 {HOME_ACT}")
    STATE["off"] = sorted(set(STATE.get("off", []) + off))
    return resolves(), o[-200:]


def resolves():
    return out("cmd package resolve-activity --brief -c android.intent.category.HOME -a android.intent.action.MAIN").strip().split("\n")[-1]


def front():
    """package/activity in front"""
    d = out("dumpsys activity activities")
    for k in ("topResumedActivity", "mResumedActivity", "ResumedActivity", "mFocusedActivity"):
        m = re.search(k + r"[=:]\s*ActivityRecord\{\S+ \S+ (\S+?)[ }]", d)
        if m:
            return m.group(1)
    return "none"


def wait_front(pkg, secs=20):
    """seconds until pkg is in front, or None"""
    t = time.monotonic()
    while time.monotonic() - t < secs:
        if front().startswith(pkg + "/"):
            return time.monotonic() - t
        time.sleep(0.5)
    return None


def key(k, timeout=60):
    return sh("input keyevent KEYCODE_" + k, timeout)[0]


def go_home():
    """the Home key; on an image whose own system does not answer it (s1_fresh tries it before UrTV is there), what that key does on a TV: the Home intent, with no app named"""
    key("HOME")
    if not STATE.get("home_key", True):
        out("am start -a android.intent.action.MAIN -c android.intent.category.HOME")


def stacks(name):
    """where the home's threads stand now: SIGQUIT, and the newest trace Android keeps (dropbox: the shell may read it)"""
    p = pid(HOME)
    out(f"run-as {HOME} kill -3 {p} || su 0 kill -3 {p}")
    time.sleep(3)
    t = out("su 0 sh -c 'cat /data/anr/traces.txt /data/anr/anr_* /data/anr/trace_*' 2> /dev/null | head -c 400000", 60)
    t += "\n==== dropbox\n" + out("dumpsys dropbox --print data_app_anr | tail -c 400000", 60)
    os.makedirs(f"{OUT}/stacks", exist_ok=True)
    with open(f"{OUT}/stacks/{name.replace(' ', '-').replace(':', '')}.txt", "w", encoding="utf-8") as f:
        f.write(t)


def open_home(wait=8):
    out(f"am start -W -a android.intent.action.MAIN -c android.intent.category.HOME -n {HOME_ACT}", 90)
    time.sleep(wait)


def pid(pkg):
    p = out(f"pidof {pkg}").split()
    return p[0] if p and p[0].isdigit() else ""


def pss(pkg):
    m = re.search(r"TOTAL(?: PSS)?:?\s+(\d+)", out(f"dumpsys meminfo {pkg}"))
    return int(m.group(1)) // 1024 if m else 0


# ---- what is on the screen
def tree(comp=None):
    """the views of the front screen (dumpsys, which does not wait for an idle screen as uiautomator does)"""
    comp = comp or front()
    return out(f"dumpsys activity {comp}", 40)


VIEW = re.compile(r"^\s*(\S+)\{([0-9a-f]+) (\S{9}) (\S{8}) (\S+)(.*)\}")


def focus(comp=None):
    """a name for the focused view: its class, its own number and its place; empty when none has it"""
    last = ""
    STATE["tree"] = t = tree(comp)
    for line in t.split("\n"):
        m = VIEW.match(line)
        if m and m.group(4)[1] == "F":
            last = f"{m.group(1).split('.')[-1]}@{m.group(2)}"   # the deepest one
    return last


def views(comp=None):
    """how many visible views the front screen has"""
    n = 0
    for line in tree(comp).split("\n"):
        m = VIEW.match(line)
        if m and m.group(3)[0] == "V":
            n += 1
    return n


def look(step=24):
    """how the screen is now: (share of black, how many different colours in a coarse sample); None when the emulator gave nothing it can read"""
    try:
        raw = subprocess.run(["adb", "exec-out", "screencap"], capture_output=True, timeout=60).stdout
    except subprocess.TimeoutExpired:
        return None
    if len(raw) < 20:
        return None
    w, h = struct.unpack("<II", raw[:8])
    head = len(raw) - w * h * 4
    if head not in (12, 16):
        return None
    black = total = 0
    colours = set()
    for y in range(4, h, step):
        for x in range(4, w, step):
            p = head + (y * w + x) * 4
            r, g, b = raw[p], raw[p + 1], raw[p + 2]
            total += 1
            black += r < 6 and g < 6 and b < 6
            colours.add((r >> 3, g >> 3, b >> 3))
    return black / max(total, 1), len(colours)


def shot(name):
    """a picture in OUT/shots, and how it looks: (share of black, how many different colours in a coarse sample)"""
    os.makedirs(f"{OUT}/shots", exist_ok=True)
    png = b""
    try:
        png = subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True, timeout=60).stdout
        with open(f"{OUT}/shots/{name}.png", "wb") as f:
            f.write(png)
        raw = subprocess.run(["adb", "exec-out", "screencap"], capture_output=True, timeout=60).stdout
        if len(raw) < 20:   # a busy emulator gave nothing: asked once more, or a good screen is called black
            time.sleep(3)
            raw = subprocess.run(["adb", "exec-out", "screencap"], capture_output=True, timeout=60).stdout
    except subprocess.TimeoutExpired:
        raw = b""
    if len(raw) < 20:   # no raw picture: the PNG's size says it (a black 1080p one is under 40 kB)
        return (0.0, 999) if len(png) > 150_000 else (1.0, 0)
    w, h = struct.unpack("<II", raw[:8])
    head = len(raw) - w * h * 4
    if head not in (12, 16):
        return 0.0, 999   # not a format this reads: no verdict from it
    black = total = 0
    colours = set()
    for y in range(4, h, 12):
        for x in range(4, w, 12):
            p = head + (y * w + x) * 4
            r, g, b = raw[p], raw[p + 1], raw[p + 2]
            total += 1
            black += r < 6 and g < 6 and b < 6
            colours.add((r >> 3, g >> 3, b >> 3))
    return black / max(total, 1), len(colours)


def blank(look):
    """a black or one-colour screen"""
    return look[0] > 0.97 or look[1] < 6


def dump(name):
    """the screen's texts through uiautomator: a list of (text, description, x, y, focused, clickable)"""
    os.makedirs(f"{OUT}/xml", exist_ok=True)
    for _ in range(4):   # it gives nothing while something on the screen moves: asked again
        out("rm -f /sdcard/m.xml; uiautomator dump /sdcard/m.xml", 60)
        x = out("cat /sdcard/m.xml", 30)
        if "<node " in x:
            break
        time.sleep(2)
    with open(f"{OUT}/xml/{name}.xml", "w", encoding="utf-8") as f:
        f.write(x)
    nodes = []
    for n in re.findall(r"<node [^>]*>", x):
        g = dict(re.findall(r'([\w-]+)="([^"]*)"', n))
        b = [int(v) for v in re.findall(r"-?\d+", g.get("bounds", ""))]
        if len(b) == 4:
            nodes.append((g.get("text", ""), g.get("content-desc", ""), (b[0] + b[2]) // 2, (b[1] + b[3]) // 2, g.get("focused") == "true", g.get("clickable") == "true"))
    return nodes


# ---- the remote
ORDER = ["RIGHT", "RIGHT", "DOWN", "LEFT", "UP", "UP", "LEFT", "DOWN", "DOWN", "RIGHT"]


def walk(n, own=True, order=ORDER):
    """n arrow keys. At an edge a key moves nothing, as on any TV, so the next key goes another way; «stuck» = four different arrows in a row that moved nothing."""
    times, moves, late, stuck, dead, away = [], 0, 0, 0, [], ""
    want = "sa.urtv." if own else front().split("/")[0] + "/"
    if not front().startswith(want):
        return {"n": 0, "moves": 0, "late": 0, "stuck": 0, "max": 0, "med": 0, "slow": [], "away": f"{front()} is in front, not ours"}
    prev = focus()
    i = 0
    for k in range(1, n + 1):
        d = order[i % len(order)]
        if dead:
            left = [x for x in ("DOWN", "LEFT", "UP", "RIGHT") if x not in dead]
            d = left[0] if left else d
        i += 1
        times.append(key("DPAD_" + d, 8))
        if times[-1] >= 8:   # still held: the stacks now, while it stands still, then how long it goes on
            t0 = time.monotonic()
            with open(f"{OUT}/tree-before-held-key.txt", "w", encoding="utf-8") as f:
                f.write(f"the key: {d}\n" + STATE.get("tree", ""))   # the views as they stood before this key
            stacks(f"held-{STATE['tag']}-{time.strftime('%H%M%S')}")
            while time.monotonic() - t0 < 50 and sh("input keyevent KEYCODE_UNKNOWN", 5)[1] == "TIMEOUT":
                pass
            times[-1] += time.monotonic() - t0
        time.sleep(0.25)
        now = focus()
        if now != prev and now:
            moves += 1
            late += k > n // 2
            dead = []
        else:
            dead.append(d)
            if len(set(dead)) == 4:
                stuck += 1
                dead = []
        prev = now
        if k % 10 == 0:
            f = front()
            if not f.startswith(want):
                away = f"key {k}: {f} is in front, not {want}"
                break
    return {"n": len(times), "moves": moves, "late": late, "stuck": stuck, "max": max(times), "med": sorted(times)[len(times) // 2],
            "slow": [f"{j + 1}:{t:.1f}s" for j, t in enumerate(times) if t > 2], "away": away}


def judge(name, w, need=0.25):
    if w["max"] > 5:
        shot("slow-" + name.replace(" ", "-").replace(":", "").replace(",", ""))
        stacks(name)
    """the walk's verdict. A key is slow over 2 s, but never sooner than the emulator's own slowest key in a plain system app, half as much again"""
    limit = max(2.0, STATE["baseline_max"] * 1.5)
    line = (f"{w['n']} keys, focus moved {w['moves']} times ({w['late']} in the second half), stuck {w['stuck']}, slowest {w['max']:.1f} s, middle {w['med']:.1f} s"
            f" (system app: slowest {STATE['baseline_max']:.1f}, middle {STATE['baseline_med']:.1f})")
    bad = []
    if w["away"]:
        bad.append(w["away"])
    if w["max"] > limit:
        bad.append(f"a key over {limit:.1f} s ({', '.join(w['slow'][:6])})")
    if w["stuck"]:
        bad.append("four arrows in a row moved nothing")
    if w["moves"] < w["n"] * need or not w["late"]:
        bad.append("the focus moved too seldom")
    result(name, "FAIL" if bad else "PASS", ("; ".join(bad) + ". " if bad else "") + line)
    return not bad


def online():
    return "OK" in out("(ping -c 1 -W 3 github.com > /dev/null 2>&1 || ping -c 1 -W 3 1.1.1.1 > /dev/null 2>&1 || toybox nc -w 4 github.com 443 < /dev/null > /dev/null 2>&1) && echo OK", 30)


def wait_online(secs):
    t = time.monotonic()
    while time.monotonic() - t < secs:
        if online():
            return True
        time.sleep(4)
    return False


def words(ar):
    """the word as this emulator's language shows it (i18n/en)"""
    if LANG != "en":
        return ar
    for f in ("saver", "home", "page", "setup"):
        for line in open(f"i18n/en/{f}.tsv", encoding="utf-8"):
            p = line.rstrip("\n").split("\t")
            if p[0] == ar and len(p) > 1:
                return p[1]
    return ar


def kill9(pkg):
    """kill -9, as the system would: through the debug build's own user, else as root; says how"""
    p = pid(pkg)
    for how in (f"run-as {pkg} kill -9 {p}", f"su 0 kill -9 {p}", f"kill -9 {p}"):
        o = out(how).strip()
        time.sleep(1)
        if pid(pkg) != p:
            return f"pid {p} killed"
    return f"pid {p} could not be killed ({o[:80]})"


def wait_boot(secs=300):
    t = time.monotonic()
    time.sleep(8)
    while time.monotonic() - t < secs:
        if out("getprop sys.boot_completed", 10).strip() == "1":
            return time.monotonic() - t
        time.sleep(3)
    return None


def quiet_tv():
    """the emulator never sleeps and never starts a screensaver of its own"""
    out("settings put global device_provisioned 1; settings put secure user_setup_complete 1; settings put system screen_off_timeout 86400000; "
        "settings put secure screensaver_enabled 0; svc power stayon true; settings put secure immersive_mode_confirmations confirmed; logcat -G 8M")
