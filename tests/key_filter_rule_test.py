#!/usr/bin/env python3
"""R-581: an accessibility key filter can take the whole remote with it on a cheap TV. KeyFilterRule is the one answer to «may the add-on ask for this TV's keys»: only a TV on the
list, never Android 8, never a Xiaomi on Android 11, for any use. The rule runs in Java, TV by TV; then every path that could turn the filter on, or act on a filtered key,
is read from the source: it asks the rule, and there is no other place that sets the flag.   Run: python3 tests/key_filter_rule_test.py"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok


read = lambda p: p.read_text(encoding="utf-8")
svc, kb, rule = read(ROOT / "android/extras/src/main/java/sa/urtv/home/ExtrasA11yService.java"), read(HOME / "KeyButton.java"), read(HOME / "KeyFilterRule.java")
prov, main, recv = read(ROOT / "android/extras/src/main/java/sa/urtv/home/ExtrasCallProvider.java"), read(HOME / "MainActivity.java"), read(HOME / "DockReceiver.java")
check("the add-on has the same rules file, with no Android in it", "'KeyFilterRule.java'" in read(ROOT / "android/extras/build.gradle") and "import android" not in rule)
sets = [(p.name, l.strip()) for p in ROOT.glob("android/*/src/main/java/**/*.java") for l in read(p).split("\n") if re.search(r"\|\s*AccessibilityServiceInfo\.FLAG_REQUEST_FILTER_KEY_EVENTS", l)]
check("the flag is set in one place in all the apps", len(sets) == 1 and sets[0][0] == "ExtrasA11yService.java", sets)
check("... and not in the service's XML", "flagRequestFilterKeyEvents" not in read(ROOT / "android/extras/src/main/res/xml/extras_service.xml"))
fk = svc.split("private void filterKeys() {")[1].split("\n    }\n")[0]
check("filterKeys: whatever wanted it, the rule is asked last, before the flag", "want = want && KeyButton.mayFilter();" in fk and fk.index("|| homeKeyActive());") < fk.index("KeyButton.mayFilter()") < fk.index("setServiceInfo(info)"))
key = svc.split("protected boolean onKeyEvent(KeyEvent e) {")[1].split("return keyEvent(e);")[0]
check("a key that comes anyway goes on untouched there", "if (!KeyButton.mayFilter()) return false;" in key)
check("each use asks the same rule with this TV's own names", "KeyFilterRule.tv(TV, Build.MANUFACTURER, Build.BRAND, Build.MODEL, Build.VERSION.SDK_INT)" in kb and "KeyFilterRule.may(use, TV, Build.MANUFACTURER, Build.BRAND, Build.MODEL, Build.VERSION.SDK_INT)" in kb
      and all(f"return may(KeyFilterRule.{u});" in kb for u in ("TAUGHT", "APP_BUTTON", "HOME_CATCH", "XIAOMI_GTV_BUTTON")))
check("teaching, a taught button and the Home catch ask it before they start", "!(KeyButton.taughtAllowed() && keyFilter(c))" in svc and "!KeyButton.taughtAllowed() || " in svc and "homeKey(this) && KeyButton.homeCatchSafe()" in svc)
check("the family PIN's watch does not need the filter", "KeyButton" not in svc[svc.index("private void askPin("):svc.index("private void pinAnswer(")] and "pinWatch.on()" in svc.split("public void onAccessibilityEvent(AccessibilityEvent e) {")[1].split("\n    }\n")[0])
check("nobody is told the add-on helps there with the buttons: no hint, no «on» for the Home key, the teach page says our home only",
      "OverlayOfferRule.KEY_MIN_SDK && KeyButton.mayFilter() ? Extras.askNow()" in main and "ExtrasA11yService.homeKey(getContext()) && KeyButton.homeCatchSafe()" in prov
      and "KeyButton.homeCatchSafe() ? \"\" : NOT_LISTED" in recv and "KeyButton.mayFilter() ? \"\" : NOT_LISTED" in recv
      and 'if (!KeyButton.taughtAllowed()) words(S.t("في هذا التلفزيون يشتغل على الشاشة الرئيسية فقط."), look.sub);' in read(HOME / "TeachKeyActivity.java"))
check("documented", "KeyFilterRule" in read(ROOT / "docs/TVS.md"))

if not shutil.which("javac"):
    print("SKIP key filter rule: no javac here")
    sys.exit(1 if failed else 0)
with tempfile.TemporaryDirectory() as tmp:
    subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, *[str(HOME / f"{n}.java") for n in ("KeyFilterRule", "RemoteButtons", "SettingsKey")], str(ROOT / "tests/KeyFilterRuleRun.java")], check=True)
    out = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.KeyFilterRuleRun"], check=True, capture_output=True).stdout.decode("utf-8").splitlines()
print("\n".join(out))
failed += sum(not l.startswith("PASS ") for l in out)
check("every rule ran", len(out) >= 45, len(out))
print("ALL PASS" if not failed else f"{failed} FAILED")
sys.exit(1 if failed else 0)
