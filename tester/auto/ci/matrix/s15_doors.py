"""15 the doors (R-784): what our two apps tell themselves arrives on every Android, and the same words from another app (the shell here) do not"""
import datetime
import re
import time
from tvlib import *

DENIED = r"(Permission|Exported) Denial[^\n]*{}|{}[^\n]*(requires|not exported)[^\n]*"


def denied(action, pkg):
    """the shell says our own word: Android's log must say it was refused"""
    door = "door-" + action.split(".")[-1]
    out("log -t FAKETV " + door)
    out(f"am broadcast -a {action} -p {pkg}")
    a = re.escape(action)
    for _ in range(6):   # only the lines that name it: a busy log (Google TV) pushes the last few hundred lines away in seconds
        time.sleep(3)
        log = out(f"logcat -d | grep -F -e {door} -e {action} | tail -n 60", 60)
        m = re.search(DENIED.format(a, a), log[max(0, log.rfind(door)):])
        if m:
            return m.group(0)[:160]
    # Android 14 writes nothing in its log: its own list of the last broadcasts has who was left out, and why
    kept = re.search(r"act=" + a + r"\b.*?(?=\n\s*(?:Historical )?[Bb]roadcast\S* |\n\s*#\d+:|\Z)", out("dumpsys activity broadcasts", 60), re.S)
    m = re.search(r"[^\n]*(?:Permission|Exported) Denial[^\n]*|[^\n]*(?:SKIPPED|skipped)[^\n]*", kept.group(0)) if kept else None
    if not m:
        say("the broadcast as Android kept it: " + (" / ".join(kept.group(0).split("\n"))[:900] if kept else "not in its list"))
    return " ".join(m.group(0).split())[:200] if m else ""


def web():
    """the page's view of the front screen: another one after the page was made again"""
    m = re.search(r"WebView\w*\{([0-9a-f]+) ", tree())
    return m.group(1) if m else ""


def run():
    for pkg in (HOME, SAVER):
        o = out(f"dumpsys package {pkg}")
        ok = re.search(re.escape(pkg) + r"\.INTERNAL: granted=true", o)
        result(f"15 {pkg}: its own permission is granted", "PASS" if ok else "FAIL", ok.group(0) if ok else (re.search(r"[^\n]*INTERNAL[^\n]*", o) or ["no word of it"])[0])
    # the home: the shell's word is refused, the favourites follow their own
    open_home(12)
    why = denied(HOME + ".REMINDER_SHOW", HOME)
    result("15 the home does not listen to another app", "PASS" if why else "FAIL", why or "Android's log has no refusal")
    apps = [a.split("|")[0].strip() for a in dock("LIST_APPS").split("\n") if "." in a.split("|")[0]]
    if len(apps) > 1:
        dock("SET_DOCK", "--es apps " + ",".join(apps[:3]))
        time.sleep(6)
        a = [t or d for t, d, *_ in dump("15-dock-1")]
        dock("SET_DOCK", "--es apps " + ",".join(reversed(apps[:3])))
        time.sleep(6)
        b = [t or d for t, d, *_ in dump("15-dock-2")]
        result("15 the home follows a change of the favourites", "PASS" if a != b and a and b else "FAIL", "the order on the screen changed" if a != b else "the same words in the same order")
    # a task two minutes from now, the home in front: its card comes
    now = int(re.search(r"\d+", out("date +%s"))[0])
    at = datetime.datetime.fromtimestamp(now - now % 60 + 120, datetime.timezone(datetime.timedelta(hours=3))).strftime("%Y-%m-%d %H:%M")
    saver(f"--es city '{RIYADH}'")
    a = broadcast(SAVER, ".SaverReceiver", "TASKS", f"--es op add --es text BABALBAIT --es at '{at}' --es where home")
    out(f"am broadcast -n {HOME}/.ReminderReceiver -a {HOME}.REMINDER_RESCHEDULE")
    go_home()
    came, t0 = None, time.monotonic()
    while came is None and time.monotonic() - t0 < 240:
        time.sleep(15)
        if any("BABALBAIT" in t + d for t, d, *_ in dump("15-task")):
            came = time.monotonic() - t0
    shot("15-task")
    result("15 a task's card comes over the home", "PASS" if came else "FAIL", f"set for {at} ({a[:60]}), " + (f"seen {came:.0f} s later" if came else "not seen in 4 minutes"))
    broadcast(SAVER, ".SaverReceiver", "TASKS", "--es op clear")
    # the screensaver's page: a new city makes it again; the shell's word does not
    out(f"am start -W -n {SAVER}/.MainActivity")
    time.sleep(25)
    was = web()
    why = denied(SAVER + ".SETTINGS_CHANGED", SAVER)
    result("15 the screensaver does not listen to another app", "PASS" if why else "FAIL", why or "Android's log has no refusal")
    saver("--es city 'جدة'")
    time.sleep(20)
    now_ = web()
    look = shot("15-saver-city")
    result("15 the screensaver follows a change of the city", "PASS" if was and now_ and was != now_ and not blank(look) else "FAIL", f"its page {was} became {now_}, {look[0]:.0%} black")
    saver(f"--es city '{RIYADH}'")
    go_home()
