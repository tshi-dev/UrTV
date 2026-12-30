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


def run():
    make_default()
    go_home()
    time.sleep(10)
    rounds("ours-off", HOME_ACT)
    rounds("settings-off", "", "am start -W -a android.settings.SETTINGS")
    out("settings put secure screensaver_enabled 1; settings put secure screensaver_components sa.urtv.screensaver/.UrTVDream; settings put secure screensaver_default_component sa.urtv.screensaver/.UrTVDream")
    dream = re.search(r"(sa\.urtv\.screensaver/\S+)", out("cmd package query-services --brief -a android.service.dreams.DreamService"))
    if dream:
        out(f"settings put secure screensaver_components {dream.group(1)}")
    result("35 the screensaver chosen", "INFO", dream.group(1) if dream else "none found")
    rounds("ours-on", HOME_ACT)
    rounds("settings-on", "", "am start -W -a android.settings.SETTINGS")
    out("settings put secure screensaver_enabled 0")
    out("pm enable com.google.android.tvlauncher")
    time.sleep(4)
    rounds("google-off", "", "am start -W -n com.google.android.tvlauncher/.MainActivity")
