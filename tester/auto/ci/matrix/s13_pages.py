"""13 every page, question and box of UrTV opened by itself and photographed (24 December 2026: wide, calm boxes and plain words). Only where CELL_ONLY names it.
What a script can see is judged here: the page comes, something has the focus, no word stands outside the screen, no « » is left in our own words. The rest is for the eyes: shots/13-*.png.
open_games.py opens the private screens in this build alone."""
import os
import re
import time
from tvlib import *

HOMES = [
    ("setup", ".setup.SetupActivity", ""), ("setup-dead-remote", ".setup.SetupActivity", "--ez deadRemote true"), ("setup-factory", ".setup.FactoryActivity", ""),
    ("setup-rescue", ".setup.RescueActivity", ""), ("crash", ".SafeActivity", ""),
    ("update", ".UpdateActivity", ""), ("update-found", ".UpdateActivity", "--es preview found"), ("update-downloading", ".UpdateActivity", "--es preview downloading"), ("update-asks", ".UpdateActivity", "--es preview waiting_owner"), ("update-done", ".UpdateActivity", "--es preview done"), ("update-failed", ".UpdateActivity", "--es preview failed"),
    ("whatsnew", ".WhatsNewActivity", ""), ("install-saver", ".InstallSaverActivity", ""), ("install-player", ".InstallPlayerActivity", ""), ("extras", ".ExtrasActivity", ""), ("suggested-apps", ".SuggestedAppsActivity", ""),
    ("teach-key", ".TeachKeyActivity", ""), ("input-names", ".InputNamesActivity", ""), ("dock", ".DockActivity", ""), ("parental", ".ParentalActivity", ""), ("family-dns", ".FamilyDnsActivity", ""),
    ("tasks", ".TasksActivity", ""), ("task-reminder", ".TaskReminderActivity", ""), ("watch-next", ".WatchNextActivity", ""), ("backup", ".BackupActivity", ""), ("report", ".ReportActivity", ""), ("phone", ".PhoneActivity", ""),
    ("clean", ".CleanActivity", ""), ("layouts", ".LayoutsActivity", ""), ("cards", ".CardsActivity", ""), ("countdown", ".CountdownActivity", ""), ("markets", ".MarketsActivity", ""), ("matches", ".MatchesActivity", ""),
    ("photo-add", ".PhotoAddActivity", ""), ("all-apps", ".AllAppsActivity", ""), ("icon-editor", ".IconEditorActivity", "--es pkg com.android.tv.settings"), ("message", ".MessageActivity", "--es text سلام"),
    ("tilawah", ".tilawah.MainActivity", ""), ("adhan", ".tilawah.AdhanActivity", ""), ("iqama", ".tilawah.IqamaActivity", ""), ("dua", ".tilawah.DuaActivity", ""), ("audio", ".tilawah.AudioActivity", ""),
    ("adhan-volume", ".tilawah.AdhanVolumeActivity", ""), ("prayer-sound", ".tilawah.PrayerSoundActivity", ""), ("quiet", ".tilawah.QuietActivity", ""),
    ("surahs", ".tilawah.SurahActivity", "--ei reciter 0"), ("quran-player", ".tilawah.PlayerActivity", ""), ("trial", ".setup.TrialActivity", ""), ("zadhm", ".ZadhmActivity", ""),
]
SAVERS = [("start", ".StartActivity", ""), ("hub", ".YourTvHubActivity", ""), ("games-list", ".QuizGamesActivity", ""), ("packs", ".GamePacksActivity", ""), ("photo-packs", ".PhotoPacksActivity", ""), ("leagues", ".LeaguesActivity", ""),
          ("settings", ".SettingsActivity", ""), ("looks", ".AppearanceActivity", ""), ("look-panel", ".LookPanelActivity", ""), ("takka", ".TakkaActivity", ""), ("update-cover", ".UpdateCover", "")]
SECTIONS = ("pray", "photos", "look", "saver", "apps", "content", "family", "lang", "update")
GAMES = ("QuizActivity", "WhoSaidActivity", "CharadesActivity", "DominoActivity", "Word5Activity", "LinkActivity", "NightActivity", "QuranReciterActivity")
MARKS = re.compile("[«»“”]")
KEEPS = ("WhoSaid", "dua")   # real quotations stand there
SEEN = {}


def look(name, own=True):
    """one picture and what a script can say about it"""
    time.sleep(1)
    was = front()
    s = shot(f"13-{name}")
    ns = dump(f"13-{name}")
    moved = front() != was   # the safe page opens the home after a few seconds: the words read then are another page's than the picture
    size = [int(v) for v in re.findall(r"\d+", out("wm size").split(":")[-1])[:2]] or [1920, 1080]
    w, h = max(size), min(size)
    bad, note = [], []
    if own and not front().startswith("sa.urtv."):
        bad.append(f"{front()} is in front, not ours")
    if blank(s):
        bad.append(f"an empty screen ({s[0]:.0%} black)")
    marks = [t for n in ns for t in n[:2] if t and MARKS.search(t) and "ﷺ" not in t]   # a hadith stands as its source has it: its marks say where the Prophet's own words begin
    if marks and not any(k in name for k in KEEPS):
        bad.append("marks are left: " + " / ".join(dict.fromkeys(marks))[:300])
    if moved:
        note.append(f"the page changed while it was looked at ({was} -> {front()})")
    if ns and not moved and not any(n[4] for n in ns):
        note.append("nothing has the focus")
    try:
        held = [n for n in re.findall(r"<node [^>]*>", open(f"{OUT}/xml/13-{name}.xml", encoding="utf-8").read()) if 'focused="true"' in n and 'class="android.widget.ScrollView"' in n and 'scrollable="false"' in n]
        if held and not moved:
            bad.append("the words hold the focus though they all show: nobody sees where it is")
    except OSError:
        pass
    if any(n[0] and not (0 <= n[2] <= w and 0 <= n[3] <= h) for n in ns):
        note.append("words outside the screen")
    SEEN[name] = [t for n in ns for t in n[:2] if t]
    return bad, note, ns


def windows(pkg):
    return len(set(re.findall(r"Window\{\w+ u\d+ (%s/\S+|\S*%s\S*)\}" % (re.escape(pkg), re.escape(pkg)), out("dumpsys window windows"))) | set(re.findall(r"Window #\d+ (Window\{\w+ \S+ \S*%s\S*\})" % re.escape(pkg), out("dumpsys window windows"))))


def open_page(pkg, act, extra=""):
    if act in (".AllAppsActivity", ".IconEditorActivity") and "light" in os.environ.get("CELL_FACTORY", ""):
        extra += " --ez light true"   # our home says it to these two as it opens them
    said = out(f"am start -W --activity-clear-task -n {pkg}/{act} {extra}", 60)
    for _ in range(10):
        if front().startswith(pkg + "/") and front().split("/")[1].endswith(act.split(".")[-1]):
            return ""
        time.sleep(1)
    return " ".join(said.split())[:200] or "it did not come"


def one(pkg, name, act, extra="", keys=()):
    p = pid(pkg)
    no = open_page(pkg, act, extra)
    if no:
        result(f"13 {name}", "INFO", f"did not stay in front: {front()}; {no}")
        shot(f"13-{name}-gone")
        return False
    time.sleep(0 if name == "crash" else 3)   # the safe page is there for four seconds, then the home opens over it: three seconds later the picture was of the change between them
    bad, note, ns = look(name)
    for i, k in enumerate(keys):
        key(k, 8)
        time.sleep(1.5)
    if keys:
        b, n, _ = look(name + "-then")
        bad += b
        note += n
    if p and pid(pkg) != p:
        note.append("the app's process is a new one")
    result(f"13 {name}", "FAIL" if bad else "PASS", "; ".join(bad + note) or "fine")
    return True


def into():
    """the settings with their sections at the side open on the section's name: OK goes to its rows"""
    m = re.search(r'<node [^>]*focused="true"[^>]*bounds="\[(\d+),\d+\]\[(\d+),\d+\]"', out("uiautomator dump /sdcard/f.xml > /dev/null; cat /sdcard/f.xml", 60))
    w = max([int(v) for v in re.findall(r"\d+", out("wm size").split(":")[-1])[:2]] or [1920])
    if m and int(m[2]) - int(m[1]) < w * .36:
        key("DPAD_CENTER", 8)
        time.sleep(1.2)


def rows_now(w):
    """the words of the column the focus is in: what a question that opens in place of the rows changes"""
    ns = dump("13-walk")
    at = [n[2] for n in ns if n[4]]
    return {n[0] for n in ns if n[0] and abs(n[2] - at[0]) < w * .3} if at else set()


def dialogs(section):
    """OK on every row of one section: a question or list that opens over the page is photographed, then Back"""
    if not one(SAVER, f"settings-{section}", ".SettingsActivity", f"--es screen {section} --es hubAt {section}"):
        return
    into()
    n0, got, last, still = windows(SAVER), 0, "", 0
    w = max([int(v) for v in re.findall(r"\d+", out("wm size").split(":")[-1])[:2]] or [1920])
    for row in range(26):
        was = rows_now(w)
        key("DPAD_CENTER", 8)
        time.sleep(1.6)
        if not front().startswith(f"{SAVER}/.SettingsActivity"):
            if front().startswith("sa.urtv."):
                look(f"settings-{section}-{row:02d}-page")
            open_page(SAVER, ".SettingsActivity", f"--es screen {section} --es hubAt {section}")
            time.sleep(2)
            into()
            for _ in range(row):
                key("DPAD_DOWN", 8)
        elif windows(SAVER) > n0:
            bad, note, _ = look(f"settings-{section}-{row:02d}")
            got += 1
            if bad or note:
                result(f"13 settings {section}, row {row}", "FAIL" if bad else "INFO", "; ".join(bad + note))
            for _ in range(3):
                key("BACK", 8)
                time.sleep(1)
                if windows(SAVER) <= n0:
                    break
        elif was and len(was & rows_now(w)) < len(was) * .4:   # the Couch look: the question opens in place of the rows
            bad, note, _ = look(f"settings-{section}-{row:02d}-in")
            got += 1
            if bad or note:
                result(f"13 settings {section}, row {row}", "FAIL" if bad else "INFO", "; ".join(bad + note))
            key("BACK", 8)
            time.sleep(1)
        else:
            key("DPAD_CENTER", 8)   # a switch: as it was
            time.sleep(0.5)
        key("DPAD_DOWN", 8)
        time.sleep(0.4)
        now = focus()
        still = still + 1 if now == last else 0
        last = now
        if still >= 2:
            break
    result(f"13 settings {section}: its questions", "INFO", f"{got} photographed; memory: screensaver {pss(SAVER)} MB")


CLUBS = ("136013:Al-Hilal", "136022:Al-Nassr", "136018:Al-Ittihad")


def short_lists():
    """a list of one, two and three rows (R-688): the box was as low as its rows, so the title and the buttons were cut and the focus stood on a button"""
    for n in range(1, len(CLUBS) + 1):
        saver("--es teams '%s'" % ",".join(CLUBS[:n]))
        out(f"am force-stop {SAVER}")
        no = open_page(SAVER, ".SettingsActivity", "--ez manageTeams true")
        if no:
            result(f"13 list of {n}", "FAIL", no)
            continue
        time.sleep(3)
        bad, note, ns = look(f"list-of-{n}")
        have = " / ".join(t for x in ns for t in x[:2] if t)
        for one_of in (("الفرق المتابعة", "Followed teams", "Teams you follow"), ("حفظ", "Save"), ("إضافة فريق", "Add a team", "Add team"), ("إلغاء", "Cancel")):
            if not any(w in have for w in one_of):
                bad.append("not on the screen: " + one_of[0])
        at = [x[0] for x in ns if x[4] and x[0]]
        if any(w in at for w in ("حفظ", "إضافة فريق", "إلغاء", "Save", "Add a team", "Cancel")):
            bad.append("it opened on a button: " + at[0])
        result(f"13 list of {n}", "FAIL" if bad else "PASS", "; ".join(bad + note) or "fine")
        key("BACK", 8)


def football():
    """the matches pages with the remote's keys (R-952): the day, a league with its five words, a club with its four, a game; the archive's files come from the network"""
    fwd = "DPAD_RIGHT" if LANG == "en" else "DPAD_LEFT"
    said = saver("--es teams '%s' --es leagues 'Saudi-Arabian Pro League'" % ",".join(CLUBS[:2]))
    result("13 football: the leagues followed", "INFO", " ".join(said.split())[:300])
    go_home()
    time.sleep(6)
    p = pid(HOME)

    def press(*keys, wait=1.2):
        for k in keys:
            key(k, 8)
            time.sleep(wait)

    def shoot(name, wait=4):
        time.sleep(wait)
        bad, note, _ = look("foot-" + name)
        result(f"13 football {name}", "FAIL" if bad else "PASS", "; ".join(bad + note) or "fine")

    no = open_page(HOME, ".MatchesActivity")
    if no:   # once more, and what the system said the first time
        result("13 football: the first try", "INFO", f"{front()}; {no}")
        time.sleep(5)
        no = open_page(HOME, ".MatchesActivity")
    if no:
        result("13 football", "FAIL", "the matches page did not come: " + no)
        shot("13-foot-gone")
        return
    shoot("day", 20)
    press("DPAD_UP")
    shoot("day-wheel", 1)
    press("DPAD_UP", "DPAD_UP", fwd, "DPAD_CENTER")
    shoot("league", 8)
    for name in ("round", "table", "clubs", "seasons"):
        press("DPAD_UP", "DPAD_UP", "DPAD_UP", fwd, "DPAD_CENTER")
        shoot(name)
        if name == "table":
            press("DPAD_DOWN", "DPAD_DOWN", "DPAD_CENTER")
            shoot("table-quick", 2)
            press("BACK")
        if name == "seasons":
            press("DPAD_DOWN", fwd, "DPAD_CENTER")
            shoot("past-season", 6)
            press("BACK")
    press("BACK", "BACK", "BACK")
    open_page(HOME, ".MatchesActivity")
    time.sleep(12)
    press("DPAD_CENTER")
    shoot("game")
    press("BACK")
    press("DPAD_UP", "DPAD_UP", "DPAD_UP", fwd, fwd, "DPAD_CENTER")   # «فرقي», then the first club
    shoot("mine")
    press("DPAD_CENTER")   # the first club has the focus already
    shoot("club", 6)
    for name in ("club-month", "club-titles", "club-meetings"):
        press("DPAD_UP", "DPAD_UP", "DPAD_UP", fwd, "DPAD_CENTER")
        shoot(name)
    if p and pid(HOME) != p:
        result("13 football", "FAIL", "the home's process ended on the way")


def styles():
    """the three looks of the home and the settings in each (the owner, 25 December 2026: every page in our design)"""
    for name, how in (("couch", "--es preset couch"), ("tvos", "--es preset tvos"), ("classic", "--es preset tv")):
        said = saver(how)
        if said.startswith("error"):
            saver(f"--es homelayout {name}")
        open_home(20)
        look(f"style-{name}")
        for i, k in enumerate(("DPAD_UP", "DPAD_UP", "DPAD_DOWN", "DPAD_DOWN", "DPAD_DOWN")):
            key(k, 8)
            time.sleep(1.5)
            look(f"style-{name}-{i}{k[5:].lower()}")
        one(SAVER, f"style-{name}-settings", ".SettingsActivity")
        key("DPAD_DOWN", 8)
        look(f"style-{name}-settings-down")
        go_home()
    result("13 the three looks", "INFO", said[:120])


def run():
    part, *how = (os.environ.get("CELL_FACTORY", "") or "all").split("-")   # «pages-160»: a factory that says a low density for its large screen (R-753: the boxes were narrow there); «pages-light»: in the light look
    dense = next((x for x in how if x.isdigit()), "")
    if dense:
        out(f"wm density {int(dense)}")
        time.sleep(5)
    for apk in ("app-debug.apk", "launcher-debug.apk", "extras-debug.apk"):
        ok, o = install(apk)
        if not ok:
            result("13 install", "FAIL", f"{apk}: {o}")
            return
    out(f"am start -W -n {HOME_ACT}", 90)
    time.sleep(12)
    saver("--es start same")
    if LANG == "en":
        saver("--es lang en")
    if "light" in how:
        saver("--es appearance light")
    make_default()
    out(f"am force-stop {HOME}")
    open_home(15)
    look("home")
    began = time.monotonic()
    if part in ("all", "pages"):
        for name, act, extra in HOMES:
            if name == "crash":
                continue
            one(HOME, name, act, extra)
            key("BACK", 8)
        for name, act, extra in SAVERS:
            one(SAVER, name, act, extra)
            key("BACK", 8)
        for act in GAMES:
            one(SAVER, act, "." + act, "", ("DPAD_CENTER",))
            key("BACK", 8)
            time.sleep(1)
            look(act + "-back", own=False)
            out(f"am force-stop {SAVER}")
        short_lists()
        football()
        styles()
        one(HOME, *next(h for h in HOMES if h[0] == "crash"))   # last: after it the home is the light one for an hour (R-715), and the three looks were photographed as that one
        key("BACK", 8)
    if part in ("all", "questions"):
        for s in SECTIONS:
            if time.monotonic() - began > 55 * 60:
                result(f"13 settings {s}", "SKIP", "no time left")
                continue
            dialogs(s)
        out(f"am start -W -n {HOME_ACT}", 60)   # does it give back what forty minutes of questions took? (165 to 177 MB in the rounds 35 to 37)
        time.sleep(20)
        out(f"am send-trim-memory {SAVER} COMPLETE")
        time.sleep(5)
        result("13 after the questions", "INFO", f"memory: screensaver {pss(SAVER)} MB behind the home, the memory asked back")
    words = sorted({t for v in SEEN.values() for t in v})
    with open(f"{OUT}/words.txt", "w", encoding="utf-8") as f:
        f.write("\n".join(words))
    stiff = [t for t in words if re.search("يكتمل|اكتمل|تكتمل|يُستكمل|استكمال|يكمل", t)]
    result("13 stiff words", "INFO", " / ".join(stiff)[:500] or "none")
