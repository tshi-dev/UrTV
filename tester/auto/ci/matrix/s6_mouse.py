"""6 a mouse only (a cheap TV's air mouse): the control centre, the settings, one look changed, and back to the home. No key is pressed."""
import re
import time
from html import unescape
from tvlib import *

T = tuple(words(w) for w in ("مركز التحكم", "الإعدادات", "شاشتك", "الشكل"))   # 4.4: «الشكل» is a room of «شاشتك»
SECTIONS = ("شاشتك", "الصلاة والأذان", "التطبيقات والأزرار", "المباريات والأسواق", "العائلة والجوال", "اللغة والموقع")


def click(nodes, *words):
    """the first node with exactly one of these words (else starting with it), clicked in its middle"""
    for exact in (True, False):
        for w in words:
            for t, d, x, y, _, _ in nodes:
                if (unescape(t).strip() == w or unescape(d).strip() == w) if exact else (t.startswith(w) or d.startswith(w)):
                    out(f"input mouse tap {x} {y}")
                    return f"{w} at {x},{y}"
    return ""


def names(nodes):
    return " / ".join([(t or d)[:18] for t, d, *_ in nodes if t or d][:14])


def run():
    saver("--es accent default --es appearance dark")
    open_home(10)
    way = []
    for step, word in enumerate(T):
        n = dump(f"6-step{step}")
        hit = click(n, word)
        if not hit:
            shot(f"6-stopped-{step}")
            result("6 mouse only", "FAIL", f"«{word}» is not on the screen ({front()}) after {way or 'the start'}; seen: {names(n)}")
            return
        way.append(hit)
        time.sleep(6)
        shot(f"6-after-{step}")
    before = saver_get()
    hit = click(dump("6-look"), words("مباريات"), words("كنبة"))   # a ready look: its picture, then (when it asks) its button
    time.sleep(4)
    n = dump("6-layouts")
    shot("6-layouts")
    hit2 = "" if saver_get() != before else click(n, words("خلّ بطاقاتي داخل التصميم"), words("اختره"), words("طبّقه"), words("مباريات"), words("كنبة"))
    time.sleep(6)
    shot("6-look-changed")
    dump("6-look-changed")
    after = saver_get()
    changed = [a for a, b in zip(after.split("\n"), before.split("\n")) if a != b]
    result("6 mouse: a look changed", "PASS" if changed else "FAIL", f"clicked {hit or 'nothing'}, {hit2 or 'nothing'}: {'; '.join(changed)[:160] or 'no setting changed'}")
    for tries in range(1, 6):   # back with the mouse: a button on the screen, else the mouse's right button, which Android turns into Back
        if front().startswith(HOME + "/"):
            break
        if not click(dump(f"6-back{tries}"), words("رجوع")):
            out("input mouse keyevent KEYCODE_BACK")   # what InputReader sends for BUTTON_SECONDARY: KEYCODE_BACK from the mouse
        time.sleep(3)
    f = front()
    if not f.startswith(HOME + "/"):
        for _ in range(6):   # the settings are several pages deep: each Back one page
            key("BACK")
            time.sleep(2)
            if front().startswith(HOME + "/"):
                break
        f += f"; real Back keys then give {front()}"
        # the same mouse Back in the TV's own settings: if they stay open too, it is this Android's way with an injected mouse Back, not ours
        out("am start -W -a android.settings.SETTINGS")
        time.sleep(4)
        s1 = front()
        out("input mouse keyevent KEYCODE_BACK")
        time.sleep(3)
        s2 = front()
        f += f"; the TV's own settings on a mouse Back: {s1} -> {s2} ({'they stay too' if s1 == s2 else 'they close'})"
        go_home()
    shot("6-back-home")
    result("6 mouse: back on the home", "PASS" if f.startswith(HOME + "/") else "INFO" if "(they stay too)" in f and HOME + "/" in f.split("the TV's own")[0] else "FAIL", f"{f} in front")
    saver("--es homelayout classic --es couch off --es look glass --es accent default --es appearance dark")
    # every section opened with the mouse; in English, a word left in Arabic is a missing translation
    out(f"am start -W --activity-clear-task -n {SAVER}/.SettingsActivity")
    time.sleep(5)
    arabic, unopened = [], []
    for i, s in enumerate(SECTIONS):
        w = words(s)
        if i:   # «شاشتك» is a page of its own: the list of sections again
            out(f"am start -W --activity-clear-task -n {SAVER}/.SettingsActivity")
            time.sleep(4)
        if not click(dump(f"6-section{i}-list"), w):
            unopened.append(w)
            continue
        time.sleep(3)
        shot(f"6-section{i}")
        if LANG == "en":
            arabic += [t for t, *_ in dump(f"6-section{i}") if re.search("[\u0621-\u064a]{2}", t)]
    result("6 mouse: the settings' sections", "FAIL" if unopened else "PASS", f"not found: {unopened}" if unopened else f"{len(SECTIONS)} opened")
    if LANG == "en":
        left = sorted(set(arabic))
        result("6 English settings", "FAIL" if left else "PASS", f"{len(left)} lines still in Arabic: " + " / ".join(x[:50] for x in left[:6]) if left else "no Arabic left")
    go_home()
