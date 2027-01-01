"""35 the TV's own screensaver started over a home, then OK: is a home left with no window that takes keys (one-73 and one-75, Android 14, scenario 32)? The same three rounds with our home and with
the TV's own, and what Android itself says about its windows at that moment"""
import re
import time
from tvlib import *

LOG = f"{OUT}/logcat.txt"


def anrs():
    try:
        with open(LOG, encoding="utf-8", errors="replace") as f:
            return [x.strip()[-230:] for x in f if "am_anr" in x]
    except OSError:
        return []


def state(name):
    w = out("dumpsys window displays | grep -E 'mCurrentFocus|mFocusedApp|mFocusedWindow|isKeyguardShowing|mDreaming'; dumpsys window | grep -E 'mCurrentFocus|mFocusedApp|mAwake|mDreaming|mShowingDream|KeyguardShowing|mOccluded|mTopFullscreen'")
    d = out("dumpsys dreams | head -40; dumpsys power | grep -E 'mWakefulness=|mDreamsEnabled|mUserActivitySummary'; dumpsys activity activities | grep -E 'ResumedActivity|DreamActivity' | head -8; settings get secure screensaver_components; settings get secure screensaver_enabled")
    with open(f"{OUT}/35-{name}.txt", "w", encoding="utf-8") as f:
        f.write(w + "\n=====\n" + d + "\n=====\n" + out("dumpsys window windows | grep -E 'Window #|mAttrs|fl=|pfl=|focusable|isVisible|mViewVisibility|mHasSurface|canReceiveKeys|isOnScreen' | cut -c1-220 | head -160"))
    m = re.findall(r"mCurrentFocus=(\S+(?: \S+){0,2})", w)
    return f"focus {m[0] if m else '?'}; {' '.join(re.findall(r'mWakefulness=(\w+)', d)[:1])}"


def rounds(who, act, opens="am start -W -a android.intent.action.MAIN -c android.intent.category.HOME"):
    before = len(anrs())
    said = []
    for i in range(3):
        out("input keyevent KEYCODE_WAKEUP")
        out(opens)
        time.sleep(6)
        a = state(f"{who}-{i}-0-before")
        out("cmd dreams start-dreaming || am start -n com.android.systemui/.Somnambulator")
        time.sleep(3)
        b = state(f"{who}-{i}-1-dream")
        shot(f"35-{who}-{i}-dream")
        time.sleep(5)
        key("DPAD_CENTER")
        time.sleep(1)
        c = state(f"{who}-{i}-2-after")
        time.sleep(9)
        d = state(f"{who}-{i}-3-later")
        shot(f"35-{who}-{i}-later")
        said.append(f"[{a} | {b} | {c} | {d}]")
        key("DPAD_DOWN")
        time.sleep(7)
    got = anrs()[before:]
    result(f"35 {who}: the TV's screensaver, then OK, three times", "INFO", f"{len(got)} not responding; {front()}; {' '.join(said)} {got}")


def once(who, start):
    """one start, with every window step Android writes down"""
    before = len(anrs())
    out("input keyevent KEYCODE_WAKEUP; am start -W -a android.intent.action.MAIN -c android.intent.category.HOME")
    time.sleep(7)
    a = state(f"{who}-0-before")
    out("logcat -b events,main,system -c")
    said = out(start)
    seen = []
    for i in range(4):
        time.sleep(1.5)
        seen.append(state(f"{who}-{i + 1}"))
    with open(f"{OUT}/35-{who}-log.txt", "w", encoding="utf-8") as f:
        f.write(said + "\n=====\n" + out("logcat -d -v threadtime -b events,main,system | grep -vE 'StrictMode|chromium|UrTVLayout' | tail -400") + "\n=====\n" + out("dumpsys activity activities | head -150") + "\n=====\n" + out("dumpsys window | grep -iE 'transit|focus|freez|input|recents' | head -80") + "\n=====\n" + out("dumpsys input | grep -iE 'focus|anr' | head -40"))
    key("DPAD_DOWN")
    time.sleep(9)
    b = state(f"{who}-9-later")
    result(f"35 {who}", "INFO", f"{len(anrs()) - before} not responding; home {resolves()}; before {a} | {' | '.join(seen)} | after a key {b}; {said[-160:]}")


SOMNA = "am start -n com.android.systemui/.Somnambulator"
WAYS = (("cmd", "cmd dreams start-dreaming"), ("somna", SOMNA), ("somna-again", SOMNA))


def all_ways(who):
    for n, w in WAYS:
        once(f"{who}-{n}", w)


def run():
    make_default()
    go_home()
    time.sleep(10)
    all_ways("ours")
    out("pm enable com.google.android.tvlauncher; cmd role add-role-holder --user 0 android.app.role.HOME com.google.android.tvlauncher; cmd package set-home-activity --user 0 com.google.android.tvlauncher/.MainActivity")
    time.sleep(4)
    all_ways("google")
    ok, o = install("factory-0.apk", "-g")
    out("settings put global ci_factory none; cmd role add-role-holder --user 0 android.app.role.HOME com.hisilicon.tvdesk; cmd package set-home-activity --user 0 com.hisilicon.tvdesk/ci.factory.home.Desk")
    time.sleep(4)
    all_ways("bare")
