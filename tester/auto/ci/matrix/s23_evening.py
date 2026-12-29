"""23 the pages made on the evening of 26 December 2026, walked by the remote before a person's TV does it. Only where CELL_ONLY names it.
  update  4.3.8 with the usual favourites, then with the football look and favourites in the person's own order; the new build over it: all of it there, «الألعاب» second (R-1071, R-1077),
          read from the screen; «ابدأ بـ» comes once, by itself, and stays away (R-1126)
  start   a new install: «ابدأ بـ» comes; answered, and the home ended before it heard the answer: not asked again (R-1138)
  home    a new install: «الألعاب» second, the first app has the focus and is whole; OK opens the games; a game's setup page stands still between one remote and phones (R-1052)
  centre  the arrows reach every block, all of them inside the screen; how long it takes to open; hold OK: move one, hide one, both kept; Back closes
  stocks  the three words and back, the arrows never leave their page (R-1104), a locked wallet is passed over without its PIN; with a slow or missing network the page still stands
  looks   «أشكال جاهزة» opens on the look that is on, seven rows, each one picked: the home comes up; back to «تلفزيونك» everything is as it was; the big glass clock over the change of
          a minute (R-1124), tvOS's card and its dots before and after its turn (R-1130)
  football its home with a team and without: up from the apps reaches a card, the arrows, back down
CELL_FACTORY=cuts: the power goes right after each choice (a block moved and hidden, a look, the favourites) and the choice has to be there afterwards.
A FAIL is the app's; BROKEN means the script could not look. Where a page never stands still (the stocks' line, a game's places) it is first walked as it is, then read with the TV's animations off.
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
FOOTBALL = "livenow,nextmatches,minitable"   # the cards «الملعب» brings; 4.3.8 knows none of them and refuses the whole line
LAYOUT = {"tv": "classic", "couch": "couch", "tvos": "tvos", "sport": "football", "family": "classic", "calm": "classic", "clean": "classic"}


class Blind(Exception):
    """uiautomator gave no tree: the script saw nothing, which says nothing about the app"""


def still(on):
    """the TV's own animations off and on again: uiautomator waits for a screen where nothing moves, and the stocks' line and a game's places never stand still. Both read this setting"""
    out("settings put global animator_duration_scale " + ("0" if on else "1"))


# ---- what is on the screen, with the boxes
def nodes(name=""):
    """every node uiautomator sees: its words, its description, its box and its marks; kept under xml/ when it has a name. An open window of ours (the control centre, a question) is the one it reads"""
    x = ""
    for _ in range(6):   # nothing comes while something moves: asked again
        out("rm -f /sdcard/e.xml; uiautomator dump /sdcard/e.xml", 60)
        x = out("cat /sdcard/e.xml", 30)
        if "<node " in x:
            break
        time.sleep(2)
    if name:
        os.makedirs(f"{OUT}/xml", exist_ok=True)
        with open(f"{OUT}/xml/{name}.xml", "w", encoding="utf-8") as f:
            f.write(x)
    if "<node " not in x:
        shot("23-blind-" + (name or "page"))
        raise Blind(f"uiautomator gave no tree in 6 tries ({name or 'on the way'}; {front()} in front): {x[:80]}")
    got = []
    for n in re.findall(r"<node [^>]*>", x):
        g = {k: html.unescape(v) for k, v in re.findall(r'([\w-]+)="([^"]*)"', n)}
        b = [int(v) for v in re.findall(r"-?\d+", g.get("bounds", ""))]
        if len(b) == 4:
            got.append({"text": g.get("text", ""), "desc": g.get("content-desc", ""), "box": b, "class": g.get("class", ""), **{k: g.get(k) == "true" for k in ("focused", "focusable", "clickable", "selected")}})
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


def labels():
    return {a.split("|")[0].strip(): a.split("|")[1].strip() for a in dock("LIST_APPS").split("\n") if "|" in a}


def walked():
    """the favourites as a person sees them: the arrows from the first tile to the last, each time the name that stands over the tile. Nothing when a name could not be read.
    4.3.8 answers GET_DOCK in another order than its home shows (R-1125), so an update is compared by this"""
    names = {v: k for k, v in labels().items()}
    names[words("الألعاب")] = GAMES
    go_home()
    time.sleep(3)

    def here():
        ns, h = nodes(), screen()[1]
        at = lit(ns)
        # the line over the tile and nothing else: on the football home the page of the cards (a WebView) says «شاشة تلفزيونك» as its own name, over every tile
        over = [n for n in ns if n["text"] in names and "WebView" not in n["class"] and at and 0 <= at["box"][1] + 8 - n["box"][3] <= h // 8]   # (just over the row: the home keeps the name at the row's start, the round icons under or over the tile)
        if not at or not over:
            return None, None
        return names[min(over, key=lambda n: abs(n["box"][3] - at["box"][1]))["text"]], at["box"]

    last = here()
    for _ in range(8):
        press(BACKWARD)
        now = here()
        if now == last:
            break
        last = now
    seen = []
    for _ in range(12):
        now = here()
        if now[0] is None:
            return []
        if now in seen:
            break
        seen.append(now)
        press(FORWARD)
    return [p for p, _ in seen]


def second(now, was):
    """«الألعاب» is second and the others stand as they stood; the row holds one app less when it was full"""
    rest = [p for p in now if p != GAMES]
    n = min(len(rest), len(was))   # a row with room may be filled up after them
    return now[1:2] == [GAMES] and now.count(GAMES) == 1 and rest[:n] == was[:n] and n >= len(was) - 1


def on_football(ns):
    """«الملعب» has the clock in its top line at the end side; every other home has it lower or at the start side"""
    w, h = screen()
    for n in ns:
        x = n["box"][0] + n["box"][2]
        if re.match(r"[٠-٩\d]{1,2}:[٠-٩\d]{2}", n["text"]) and n["box"][1] < h * .15 and (x > w if LANG == "en" else x < w):
            return True
    return False


def question():
    """«ابدأ بـ» in the TV's own list of open screens, also when something stands over it ("front", "behind" or "")"""
    d = out("dumpsys activity activities")
    if not re.search(r"Hist\s+#\d+: ActivityRecord\{[^}\n]*" + re.escape(SAVER) + r"/\.StartActivity", d):
        return ""
    return "front" if ".StartActivity" in front() else "behind"


def asked(secs):
    """waits for it: "front" as soon as it is there, else what the list says at the end"""
    t = time.monotonic()
    while True:
        q = question()
        if q == "front" or time.monotonic() - t > secs:
            return q
        time.sleep(0.5)


def comes(secs):
    """the home and its question. The home comes back by itself up to Android 10, and as the only home on any; it asks within two seconds. It is opened here only when nothing of ours came in
    15 s, else that would put the home over the question: ("front", "behind" or "", how the home came)"""
    q, by = asked(15), "by itself"
    if not q and not front().startswith(HOME + "/"):
        by = "opened by the script"
        out(f"am start -n {HOME_ACT}")
    return (q if q == "front" else asked(secs)), by


def welcome(answer):
    """«ابدأ بـ» after an update: it comes once over the home and is answered as a person does: OK on «خلّه مثل ما هو», or the Home key. Then it stays away (R-1126),
    and when it was only left, a home that starts anew does not ask either (R-1142)"""
    q, by = comes(60)
    if q != "front":
        shot("23-welcome-none")
        return [f"«ابدأ بـ» did not come in a minute (the home {by}, {front()} is in front)" if not q else f"«ابدأ بـ» stands behind {front()} (the home {by})"]
    time.sleep(3)
    shot("23-welcome-" + answer)
    if answer == "home":
        go_home()
    else:
        at = lit(nodes())
        if says(at) != words("خلّه مثل ما هو"):
            return [f"«ابدأ بـ» came with the focus on «{says(at)}»"]
        press("CENTER", wait=1)
    if wait_front(HOME, 30) is None:
        return [f"after «ابدأ بـ» {front()} is in front"]
    for _ in range(12):
        time.sleep(1)
        if not front().startswith(HOME + "/"):
            return [f"the home came after «ابدأ بـ» and {front()} stands over it again"]
    said = facts().get("start", "")
    if answer == "home":   # as a weak TV does it: the home is ended and starts again
        out(f"am force-stop {HOME}")
        open_home(12)
        if question() == "front":
            shot("23-welcome-again")
            press("BACK", wait=2)
            return ["left with the Home key it came again as soon as the home began anew (R-1142)"]
    return [f"answered «خلّه مثل ما هو», kept is «{said}»"] if answer == "same" and said != "same" else []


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
    again = question()   # every cut here comes after it was answered
    verdict(f"the power goes after {what}", [f"«ابدأ بـ» came again ({again}); kept is «{facts().get('start')}» (R-1138)" if again else "", "" if came is not None or again == "front" else f"the home did not come: {front()}", f"{look[0]:.0%} black" if blank(look) else ""], f"booted in {took:.0f} s")
    if again:
        press("BACK", wait=2)
    return True


# ---- the parts
def whats_new(own):
    """the page of what is new comes by itself after a real update, before «ابدأ بـ»; back leaves it, and it does not come again, not even when the home begins anew"""
    t = time.monotonic()
    while ".WhatsNewActivity" not in front() and time.monotonic() - t < 60:
        if time.monotonic() - t > 15 and not front().startswith((HOME + "/", SAVER + "/")):
            out(f"am start -n {HOME_ACT}")
            time.sleep(4)
        time.sleep(1)
    if ".WhatsNewActivity" not in front():
        shot(f"23-new-{int(own)}-none")
        return [f"it did not open in a minute, {front()} is in front"]
    took = time.monotonic() - t
    time.sleep(3)
    look = shot(f"23-new-{int(own)}")
    nodes(f"23-new-{int(own)}")
    bad = [f"{look[0]:.0%} black"] if blank(look) else []
    if question():
        bad.append("«ابدأ بـ» is there too")
    press("RIGHT", wait=2)
    press("DOWN", wait=2)
    shot(f"23-new-{int(own)}-moved")
    press("BACK", wait=4)
    if not front().startswith(HOME + "/.MainActivity"):
        bad.append(f"back led to {front()}")
    time.sleep(8)
    if question():
        bad.append("«ابدأ بـ» came right behind it")
    if own:   # a weak TV ends the home: the page must not come again
        out(f"am force-stop {HOME}")
    else:
        out("am start -W -a android.settings.SETTINGS")
        time.sleep(3)
    go_home()
    time.sleep(3)
    if ".WhatsNewActivity" in front():
        bad.append("it came again")
    result(f"23 what is new, {int(own)}", "INFO", f"it was there {took:.0f} s after the install")
    return bad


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
        since = time.monotonic()
        make_default()
        open_home(12)
        saver(f"--es city '{RIYADH}' --es lang {LANG} --es teams {TEAM} --es stocks 2222,1120 --es accent teal")
        chosen = []
        if own:
            said = saver("--es homelayout football --es home_panel matches --es clock24 on")   # with a card it has: with none on, this layout is the usual home, in 4.3.8 too
            if said.startswith("error"):
                result("23 " + what, "BROKEN", f"4.3.8 did not take the football look: {said}")
                return
            chosen = [a.split("|")[0].strip() for a in dock("LIST_APPS").split("\n") if "." in a.split("|")[0]][:4][::-1]
            dock("SET_DOCK", "--es apps " + ",".join(chosen))
        open_home(8)
        was, listed, before = walked(), row(), facts()
        go_home()
        time.sleep(3)
        shot(f"23-update-{int(own)}-before")
        ball = on_football(nodes(f"23-update-{int(own)}-before")) or (before.get("homelayout") == "football" and before.get("home_panel", "none") != "none")   # its page, or what 4.3.8 itself goes by (HomeCardChoice.football)
        time.sleep(max(0, 80 - (time.monotonic() - since)))   # an app replaced within a minute of its first install is not counted as updated (DoctorOfferRule.UPDATED_AFTER_MS); nobody at home is that fast
        if not new_build(what, False):
            return
        wrong = whats_new(own)
        verdict(what + ": «الجديد في التحديث» opens by itself, once", wrong, "with its pictures, over the calm home; back leads home, and «ابدأ بـ» waits for the next visit")
        came_up = welcome("same" if own else "home")
        if not own or came_up:   # left with the Home key it is not answered: here it is, for the rest of the walk
            saver("--es start same")
        if own and CUTS:
            cut("the update")
        else:
            open_home(12)
        came = wait_front(HOME, 20)
        time.sleep(3)
        top = nodes(f"23-update-{int(own)}-after")
        now, saved, after = walked(), row(), facts()
        look = shot(f"23-update-{int(own)}-after")
        lost = [f"{k}: «{before[k][:60]}» became «{after.get(k, 'nothing')[:60]}»" for k in KEEP if k in before and before[k] != after.get(k)]
        verdict(what, ["" if came is not None else "the home did not come to the front", f"{look[0]:.0%} black" if blank(look) else "",
                       *came_up, "" if now else "the names over the apps could not be read", "" if not now or (second(now, was) if was else now[1:2] == [GAMES] and [p for p in now if p != GAMES][:len(chosen)] == chosen) else f"the favourites were {was or listed}, now {now}",
                       "" if [p for p in saved if p != GAMES][:len(chosen)] == chosen else f"their own order was {chosen}, saved is {saved}", "" if not ball or on_football(top) else "4.3.8 had the football home, now it is another", "; ".join(lost)],
                ("" if was else "4.3.8's names could not be read, so only «الألعاب» and their own four are compared; ") + ("the football home before; " if ball else "") + f"on the screen {' '.join(was)}, then {' '.join(now)}; «ابدأ بـ» once, answered with {'«خلّه مثل ما هو»' if own else 'the Home key'}")
        judge("23 remote after " + what, walk(20))


def start():
    """a new install, chosen as the home, past its first questions. «ابدأ بـ» is answered while the home stands behind it, and the home ends before it hears the answer
    (as a weak TV or the power does it): what it kept on disk still says «not answered», and it must not ask again (R-1138)"""
    if not new_build("a new install", True):
        return False
    q, by = comes(40)
    time.sleep(3)
    shot("23-start")
    over = front()
    saver(f"--es city '{RIYADH}' --es lang {LANG}")
    said = saver("--es start same")
    out(f"am force-stop {HOME}")
    out(f"am force-stop {SAVER}")   # its page goes with it
    make_default()
    open_home(15)
    again = question()
    verdict("a new install: «ابدأ بـ» once, and not again after the answer", ["" if q == "front" else f"it did not come in 40 s ({q or 'not in the list'}, the home {by}, {over} in front)", f"the answer was not taken: {said[:80]}" if said.startswith("error") else "",
            f"answered, the home began again and it came again ({again}); kept is «{facts().get('start')}»" if again else ""], "answered behind the home's back, the home ended at once")
    if again:
        shot("23-start-again")
        press("BACK", wait=2)
        go_home()
        time.sleep(3)
    return True


def home():
    ns, w = nodes("23-home"), screen()[0]
    look = shot("23-home")
    fav, at = row(), lit(ns)
    label = labels()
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
    seen = walked()
    called = {v: k for k, v in label.items()}   # two apps of one name are one here
    bad.append("" if seen and seen == [called.get(label.get(p), p) for p in fav][:len(seen)] else f"on the screen it is {seen}, `dock.sh` and the editors say {fav}")   # R-1125
    verdict("home: «الألعاب» second, the first app in focus and whole", bad, ",".join(fav))
    go_home()
    time.sleep(3)
    word, now = words("الألعاب"), lit(nodes())
    kept = "" if not at or not now or abs(now["box"][0] - at["box"][0]) < 40 else f"the Home key left the focus at {now['box']}, the first app is at {at['box']}"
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
    verdict("home: OK on «الألعاب» opens the games", [kept, "" if on else "one arrow from the first app did not say «الألعاب»", "" if came else f"{f} is in front", "" if any(x in f for x in ("Games", "Hub")) else f"another page of ours: {f}", f"{look[0]:.0%} black" if blank(look) else ""], f)
    press("BACK", "BACK", wait=2)
    go_home()
    time.sleep(4)
    verdict("home: Back and Home from the games", ["" if front().startswith(HOME + "/") else f"{front()} is in front"])


def setup_page():
    """one game's page before it starts: from one remote to phones and back, nothing that stays moves (R-1052)"""
    ask, one, many = words("كيف تلعبون؟"), words("ريموت واحد"), words("جوالات")
    s13_pages.open_page(SAVER, ".MissingWordActivity")   # as a person sees it, its characters moving
    time.sleep(5)
    shot("23-setup-moving")
    press("BACK", wait=2)
    still(True)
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
        """the focus is drawn and not Android's, so it is counted: up past every row to the small «!» at the top (up goes no further), one down is the first row, along it, OK"""
        ns = nodes()
        up = len(dict.fromkeys(n["desc"].split(": ")[0] for n in chips(ns))) + 2
        press(*["UP"] * up, *(["DOWN"] if any(n["text"] == "!" for n in ns) else []), *[BACKWARD] * 3, *([FORWARD] if way == many else []), "CENTER", wait=0.4)
        time.sleep(1.5)
        ns = nodes()
        if not chips(ns):   # another page than the rows: the script stood somewhere else
            shot("23-setup-lost")
            raise Blind(f"OK for «{way}» was not on the row «{ask}»: the page says {[n['text'] for n in ns if n['text']][:6]}")

    pick(one)
    a = nodes("23-setup-one")
    pick(many)
    b = nodes("23-setup-phones")
    shot("23-setup-phones")
    phones = [n["text"] for n in b if n["text"] in (words("على عدد الجوالات"), words("كل واحد يكتب اسمه في جواله"))]
    pick(one)
    c = nodes("23-setup-one-again")
    shot("23-setup-one-again")
    low = screen()[1] * .89   # the line of the remote's keys at the bottom says what OK does where the focus is («اختيار», «متابعة»), so its words are of other lengths
    place = lambda ns: {says(n): n["box"] for n in ns if says(n) and n["box"][1] < low and sum(says(m) == says(n) for m in ns) == 1}
    pa, pb, pc = place(a), place(b), place(c)
    moved = [f"«{k}» from {pa[k]} to {pb[k]}" for k in pa if k in pb and any(abs(x - y) > 2 for x, y in zip(pa[k], pb[k]))]
    back = [k for k in pa if pc.get(k) != pa[k]]
    verdict("a game's setup page stands still between one remote and phones", ["" if phones else "the page did not go over to phones (nothing on it says so)", "moved: " + "; ".join(moved[:5]) if moved else "",
            "not as before after going back: " + ", ".join(back[:5]) if back else "", "" if len(set(pa) & set(pb)) > 5 else f"only {len(set(pa) & set(pb))} things to compare"], f"on the first row, «{rows[0]}»; {len(set(pa) & set(pb))} things in their place")
    press("BACK", wait=2)


def popup():
    return "PopupWindow" in out("dumpsys window windows | grep -E 'Window #|Window\\{'")


def open_center(ask="center"):
    """opened as the settings' own button does it; the seconds until its window stands, counted on the TV itself (a dumpsys each time: about a tenth of a second is that)"""
    go_home()
    time.sleep(3)
    said = out(f"dumpsys gfxinfo {HOME} reset > /dev/null; a=$(cut -d ' ' -f 1 /proc/uptime); am start -n {HOME_ACT} --es open {ask} > /dev/null; n=0; "
               "while [ $n -lt 60 ]; do dumpsys window windows 2> /dev/null | grep -q PopupWindow && break; n=$((n+1)); done; echo \"T $a $(cut -d ' ' -f 1 /proc/uptime) $n\"", 90)
    v = re.search(r"T (\d+\.\d+) (\d+\.\d+) (\d+)", said)   # its own line: dumpsys complains between when grep has seen enough
    time.sleep(3)
    return float(v[2]) - float(v[1]) if v and int(v[3]) < 60 else None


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
    shot("23-stocks-moving")
    judge("23 remote on the stocks while their line moves", walk(16))   # read without uiautomator, which cannot
    still(True)
    out(f"am force-stop {HOME}")
    s13_pages.open_page(HOME, ".MarketsActivity")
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
    """the settings, their row «أشكال جاهزة», OK: the seven rows, or nothing. OK only when that row has the focus: pressed blindly it chose a look (Android 9, in English)"""
    word, title, dark = words("أشكال جاهزة"), words("وش شكل شاشتك؟"), None
    for _ in range(3):
        try:
            out(f"am force-stop {SAVER}")
            out(f"am start -W --activity-clear-task -n {SAVER}/.SettingsActivity --es screen look --es hubAt look --es want 'أشكال جاهزة'", 60)
            time.sleep(6)
            nodes()   # it stands
            s13_pages.into()   # a style with its sections at the side
            for n in range(14):
                ns = nodes()
                at = lit(ns)
                b = at["box"] if at else [0, 0, 0, 0]
                if at and any(x["text"] == word and b[0] <= x["box"][0] and b[1] <= x["box"][1] and x["box"][3] <= b[3] for x in ns):
                    press("CENTER", wait=3)
                    ns = nodes("23-looks")
                    if any(n["text"] == title for n in ns):
                        return ns
                    break
                press("DOWN" if n else "UP")
            else:
                shot("23-looks-not-found")   # 14 rows and not it: what stood there instead
                nodes("23-looks-not-found")
        except Blind as e:
            dark = e
    if dark:
        raise dark
    return []


def look_name(n):
    """a look's name: what its row says before its first stop"""
    return re.split(r"[.،,]", says(n))[0].strip()


def glass_clock():
    """the big glass clock on Android 8 and 9, whose GPU drew thin lines across the digits, and once more right after the minute turned (R-1124): two pictures for a person's eyes"""
    if int(out("getprop ro.build.version.sdk").strip() or 0) > 28:
        return
    shot("23-glass-clock")
    s = re.search(r"\d+", out("date +%S"))
    time.sleep(max(1, 60 - int(s.group()) if s else 60))
    shot("23-glass-clock-turned")
    result("23 looks: the big glass clock", "INFO", "two pictures, 23-glass-clock and 23-glass-clock-turned: no lines across the digits, none missing")


def dots():
    """tvOS's one large card: it is there, it turns by itself after 12 s, and the dots under it go along (R-1130): a picture before and after"""
    def card():
        h = screen()[1]
        return next((says(n) for n in nodes("23-look-tvos") if n["focusable"] and says(n) and n["box"][1] > h * .12 and n["box"][3] < h * .72), "")
    t, one = time.monotonic(), ""
    while not one and time.monotonic() - t < 30:
        one = card()
    if not one:
        return ["no card on its page"]
    shot("23-dots")
    t, two = time.monotonic(), one
    while two.split()[:2] == one.split()[:2] and time.monotonic() - t < 45:
        time.sleep(1)
        two = card() or one
    shot("23-dots-turned")
    result("23 looks: tvOS's dots", "INFO", f"«{one[:40]}» then «{two[:40]}»: pictures 23-dots and 23-dots-turned" + ("" if two.split()[:2] != one.split()[:2] else " (the card did not turn in 45 s)"))
    return []


def one_look(i, k):
    current = words("الحالي")
    ns = looks_page()
    if not ns:
        verdict(f"looks: the page opens ({k})", [f"it did not in three tries: {front()}"])
        return
    rows = sorted((n for n in ns if n["focusable"] and n["desc"]), key=lambda n: n["box"][1])
    at = lit(ns)
    if not i:
        shot("23-looks")
    bad = ["" if at and current in at["desc"] else f"it opened on «{says(at)[:40]}», not on the look that is on", "outside: " + " / ".join(x[:30] for x in outside(rows)) if outside(rows) else ""]
    if len(rows) != 7 or at not in rows:
        verdict(f"looks: {k}", bad + [f"{len(rows)} rows, the focus on «{says(at)[:40]}»"])
        return
    to, move = look_name(rows[LOOKS.index(k)]), LOOKS.index(k) - rows.index(at)   # from the row that has the focus, not from what was picked last
    press(*(["DOWN"] * move if move > 0 else ["UP"] * -move), wait=0.8)
    if i in (0, 3):
        shot(f"23-looks-on-{k}")
    if look_name(lit(nodes())) != to:
        verdict(f"looks: {k}", bad + [f"{abs(move)} arrows from «{look_name(at)}» stand on «{look_name(lit(nodes()))}», not on «{to}»"])
        return
    press("CENTER", wait=2)
    if any(words("خلّ بطاقاتي داخل التصميم") == n["text"] for n in nodes()):   # a full design asks about the cards: the first answer keeps them
        press("CENTER", wait=2)
    got = facts()
    open_home(20)
    look = shot(f"23-look-{k}")
    bad += ["" if got.get("preset", "").startswith(k) else f"the look says «{got.get('preset')}»", "" if got.get("homelayout") == LAYOUT[k] else f"its home is {got.get('homelayout')}, not {LAYOUT[k]}",
            "" if front().startswith(HOME + "/") else f"{front()} is in front", f"{look[0]:.0%} black" if blank(look) else ""]
    if k in ("couch", "tvos"):   # a TV whose cards were never turned off: both full designs bring them (R-1014)
        bad.append("" if got.get("home_panel", "none") != "none" else "it came without its cards")
    if k == "couch":
        glass_clock()
    if k == "tvos":
        bad += dots()
    if k == "sport":
        bad.append("" if on_football(nodes("23-look-sport")) else "the football home is not what shows")
    verdict(f"looks: {k}", bad, f"home {pss(HOME)} MB, screensaver {pss(SAVER)} MB")
    if k == "sport" and CUTS and cut("a look was chosen"):
        verdict("looks: the chosen one is there after the power went", ["" if facts().get("preset", "").startswith(k) else f"it is «{facts().get('preset')}»"])


def looks():
    KEEP = ("homelayout", "home_panel", "accent", "settingsstyle", "background", "favbar", "clock", "appsstyle", "look", "appearance", "city", "teams")
    before = facts()
    for i, k in enumerate(LOOKS[1:] + LOOKS[:1]):
        try:
            one_look(i, k)
        except Blind as e:
            result(f"23 looks: {k}", "BROKEN", f"the script could not read the screen: {e}")
    after = facts()
    verdict("looks: back to «تلفزيونك» everything is as it was", [f"{k}: «{before[k][:50]}» became «{after.get(k, 'nothing')[:50]}»" for k in KEEP if k in before and before[k] != after.get(k)], f"{sum(k in before for k in KEEP)} things")


def football():
    """after the looks, never before them: cards set here and taken away again are «بدون» to the app, the person's own choice, and tvOS and «كنبة» then come without theirs (R-1014)"""
    cards = facts().get("home_panel") or "none"
    said = saver(f"--es homelayout football --es home_panel {FOOTBALL}")   # as the look brings it: with no card this layout is the usual home (4.3.8 too), and this walked the wrong one
    for team in (TEAM, ""):
        what = "with a team" if team else "without a team"
        saver(f"--es teams '{team}'")
        out(f"am force-stop {HOME}")
        open_home(30)
        name = "23-football-" + ("team" if team else "none")
        look = shot(name)
        ns, h = nodes(name), screen()[1]
        a = lit(ns)
        if not on_football(ns):
            verdict(f"football home {what}", ["it is not the football home"])
            continue
        bad = [f"{look[0]:.0%} black" if blank(look) else "", "" if "football" in saver_get() else f"the look is not on: {said[:60]}"]
        press("UP", wait=2)
        b = lit(nodes(name + "-card"))
        shot(name + "-card")
        if not a or not b:
            bad.append("nothing has the focus")
        else:
            bad.append("" if b["box"][3] <= a["box"][1] + h // 20 and b["box"] != a["box"] else f"UP from the apps at {a['box']} stands at {b['box']}: not a card")
            bad.append("UP goes past the cards to the top buttons" if says(b).startswith((words("مركز التحكم"), words("الجوال"))) else "")
        note = f"UP reaches «{says(b)[:70]}»"
        went = {says(b)}
        for k in (FORWARD, FORWARD, BACKWARD, BACKWARD, BACKWARD, "UP", "DOWN"):
            press(k, wait=0.9)
            went.add(says(lit(nodes())))
        for _ in range(4):   # down to the apps and no further: under them «كل التطبيقات» begins
            c = lit(nodes(name + "-back"))
            if c and a and abs(c["box"][1] - a["box"][1]) <= h // 20:
                break
            press("DOWN", wait=0.9)
        bad += ["" if c and a and abs(c["box"][1] - a["box"][1]) <= h // 20 else f"DOWN does not come back to the apps: {c['box'] if c else 'no focus'}", "" if front().startswith(HOME + "/") else f"{front()} is in front"]
        verdict(f"football home {what}", bad, note + f"; the arrows were on {len(went)} things")
        judge(f"23 remote on the football home {what}", walk(20))
    saver(f"--es homelayout classic --es home_panel {cards}")


def run():
    began = time.monotonic()
    out("am start -W -a android.settings.SETTINGS")
    time.sleep(5)
    key("HOME")
    time.sleep(4)
    STATE["home_key"] = "settings/" not in front()   # Android 8.0's image does not answer it, with its own home either: go_home sends the Home intent there
    result("23 the Home key without UrTV", "INFO", "works" if STATE["home_key"] else "this image does not answer it: the Home intent is sent instead")
    parts = (("the update", update, 0), ("a new install", start, 0), ("home", home, 0), ("a game's setup page", setup_page, 0), ("control centre", centre, 0), ("looks", looks, 48), ("football home", football, 48), ("stocks", stocks, 52))
    for name, part, by in parts:
        if time.monotonic() - began > (by * 60 or LIMIT):
            result(f"23 {name}", "SKIP", "no time left in this job")
            continue
        mark("s23-" + name.replace(" ", "-").replace("'", ""))
        s, p = time.monotonic(), (pid(HOME), pid(SAVER))
        try:
            if part() is False:
                return
        except Blind as e:
            result(f"23 {name}", "BROKEN", f"the script could not read the screen: {e}")
        except Exception as e:   # one part that breaks says so and the next one runs
            result(f"23 {name}", "BROKEN", f"the script itself: {type(e).__name__} {e} at line {e.__traceback__.tb_next.tb_lineno if e.__traceback__.tb_next else '?'}")
        still(False)
        result(f"23 {name}: end", "INFO", f"{time.monotonic() - s:.0f} s; processes {p} then {(pid(HOME), pid(SAVER))}; memory: home {pss(HOME)} MB, screensaver {pss(SAVER)} MB")
        go_home()
        time.sleep(3)
