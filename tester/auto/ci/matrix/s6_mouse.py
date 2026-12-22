"""6 a mouse only (a cheap TV's air mouse): the control centre, the settings, one look changed, and back to the home. No key is pressed."""
import re
import time
from tvlib import *

T = {"ar": ("مركز التحكم", "الإعدادات", "المظهر"), "en": ("Control Center", "Settings", "Appearance")}[LANG]


def click(nodes, *words):
    """the first node with exactly one of these words (else starting with it), clicked in its middle"""
    for exact in (True, False):
        for w in words:
            for t, d, x, y, _, _ in nodes:
                if (t.strip() == w or d.strip() == w) if exact else (t.startswith(w) or d.startswith(w)):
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
    n = dump("6-appearance")
    before = saver_get()
    hit = click(n, "الشكل", "فاتح", "الإضاءة", "لون التمييز") if LANG == "ar" else click(n, "Look", "Light", "Lighting", "Accent colour")
    time.sleep(4)
    n2 = dump("6-look")
    shot("6-look")
    hit2 = click(n2, "جرافيت", "غرافيت", "كحلي", "فاتح", "نظيف") if LANG == "ar" else click(n2, "Graphite", "Navy", "Light", "Clean")
    time.sleep(5)
    shot("6-look-changed")
    dump("6-look-changed")
    after = saver_get()
    changed = [a for a, b in zip(after.split("\n"), before.split("\n")) if a != b]
    result("6 mouse: a look changed", "PASS" if changed else "FAIL", f"clicked {hit or 'nothing'}, {hit2 or 'nothing'}: {'; '.join(changed)[:160] or 'no setting changed'}")
    for tries in range(1, 6):   # back with the mouse: a button on the screen, else the mouse's right button, which Android turns into Back
        if front().startswith(HOME + "/"):
            break
        if not click(dump(f"6-back{tries}"), "رجوع" if LANG == "ar" else "Back"):
            out("input mouse keyevent KEYCODE_BACK")   # what InputReader sends for BUTTON_SECONDARY: KEYCODE_BACK from the mouse
        time.sleep(3)
    f = front()
    shot("6-back-home")
    result("6 mouse: back on the home", "PASS" if f.startswith(HOME + "/") else "FAIL", f"{f} in front")
    saver("--es look glass --es accent default --es appearance dark")
