"""29 the light mode message (R-1246): a weak TV with no bad signs is not asked; with two signs in a week it is, the focus comes to «مو الحين» after some seconds without a key, OK there ends it for good, ▼ goes back"""
import base64
import time
from tvlib import *

ASK = ("تلفزيونك بطيء؟ جرّب الوضع الخفيف", "slow")
NO, YES = ("مو الحين", "Not now"), ("شغّله", "Turn it on")


def prefs(signs, more=""):
    now = int(time.time() * 1000)
    text = f"trim {now - 86_400_000}&#10;slow {now - 18_000_000}&#10;" if signs else ""
    far = now + 90 * 86_400_000
    out(f"am force-stop {HOME}")
    ram = f"<map><string name='lite'>auto</string><boolean name='kept' value='false' /><string name='auto_signals'>{text}</string>{more}</map>"
    nud = f"<map><int name='home_offer' value='99' /><long name='city_later_until' value='{far}' /><long name='extras_later_until' value='{far}' /><int name='overlay_offer_v' value='9' /><int name='settings_key_offer_v' value='9' /></map>"
    for f, x in (("ram", ram), ("home_nudge", nud)):
        out(f"""run-as {HOME} sh -c 'mkdir -p shared_prefs; echo {base64.b64encode(x.encode()).decode()} | base64 -d > shared_prefs/{f}.xml; rm -f shared_prefs/{f}.xml.bak'""")


def seen(name):
    n = dump(name)
    texts = [f"{t} {d}" for t, d, *_ in n]
    ask = any(ASK[0] in t or ASK[1] in t.lower() and "light" in t.lower() for t in texts)
    at = next((t or d for t, d, x, y, f, c in n if f), "")
    return ask, at, " | ".join(t.strip() for t in texts if t.strip())[:300]


def run():
    saver(f"--es city 'الرياض' --es lang {LANG}")
    prefs(False)
    open_home(25)
    a, at, all_ = seen("29-no-signs")
    shot("29-no-signs")
    result("29 weak parts and no signs: not asked", "FAIL" if a else "PASS", all_)
    prefs(True)
    open_home(25)
    a, at, all_ = seen("29-asked")
    shot("29-asked")
    result("29 two signs in a week: asked", "PASS" if a else "FAIL", all_)
    if not a:
        return
    result("29 the focus is on «مو الحين» by itself", "PASS" if any(w in at for w in NO) else "FAIL", f"the focus is on «{at}»")
    key("DPAD_DOWN"); time.sleep(2)
    a, at, _ = seen("29-down")
    shot("29-down")
    result("29 down leaves it, and it stays", "PASS" if a and not any(w in at for w in NO + YES) else "FAIL", f"the focus is on «{at}»")
    for _ in range(6):
        key("DPAD_UP"); time.sleep(1)
        a, at, all_ = seen("29-up")
        if any(w in at for w in NO + YES):
            break
    result("29 up finds it again", "PASS" if any(w in at for w in NO + YES) else "FAIL", f"the focus is on «{at}»")
    for _ in range(3):
        if any(w in at for w in NO):
            break
        key("DPAD_LEFT" if LANG == "ar" else "DPAD_RIGHT"); time.sleep(1)
        a, at, _ = seen("29-side")
    key("DPAD_CENTER"); time.sleep(4)
    a, at, all_ = seen("29-answered")
    shot("29-answered")
    kept = out(f"run-as {HOME} cat shared_prefs/ram.xml")
    result("29 OK on «مو الحين»: gone for good, light mode is not on", "PASS" if not a and "offer_answered" in kept and ">on<" not in kept else "FAIL", all_ if a else kept[:300])
