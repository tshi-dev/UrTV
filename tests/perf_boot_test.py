#!/usr/bin/env python3
"""docs/dev/PERF-BOOT.md («لمن أشغل الجهاز صار فيه ثقل شوي»): what the home and the add-on do right after a boot, kept light. Source checks (the
network's boot quiet has its own pure cases in tests/netgate_test.py).   Run: python3 tests/perf_boot_test.py"""
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
H = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0


def check(name, ok, why=""):
    global failed
    print(("PASS " if ok else "FAIL ") + "perf-boot " + name + ("" if ok else "  " + str(why)))
    failed += not ok


def src(p):
    return p.read_text(encoding="utf-8")


def method(text, head):
    """the body of the method that starts at `head` (to the closing brace at the same indent)"""
    i = text.index(head)
    indent = re.search(r"\n( *)\S", "\n" + text[text.rfind("\n", 0, i) + 1:i + 1]).group(1)
    j = text.index("\n" + indent + "}", i)
    return text[i:j]


# ---- the home card's WebView: after a boot, made after the home's first frame (not during it)
card = src(H / "HomeCard.java")
apply = method(card, "private void applyUrl(String want)")
check("HomeCard: applyUrl asks bootWait before it makes the page", apply.index("if (bootWait(want)) return;") < apply.index("if (!create(want)) return;"))
bw = method(card, "private boolean bootWait(final String want)")
check("HomeCard: only the process's first page, and only in the boot's quiet", "firstPage = false;" in bw and "if (!first || NetGateAndroid.settled()) return false;" in bw)
check("HomeCard: the wait counts as loading (the home's last picture stays over the card)", "loading = true;" in bw and bw.index("loading = true;") < bw.index("AfterFrame.run("))
check("HomeCard: after the first frame and BOOT_CARD_WAIT_MS, made unless a later refresh made it or the home left",
      "AfterFrame.run(activity.getWindow().getDecorView(), () -> idle.postDelayed(" in bw and "if (web != null) return;" in bw
      and "if (gen == refreshGen && resumed && !hidden) applyUrl(want);" in bw and "BOOT_CARD_WAIT_MS));" in bw)
m = re.search(r"static final long BOOT_CARD_WAIT_MS = (\d+);", card)
check("HomeCard: the wait is short (at most 3 s after the first frame)", m and 0 < int(m.group(1)) <= 3000, m and m.group(1))

# ---- the card's page left out of the accessibility tree unless a screen reader is on (Chromium's tree cost the home and system_server while any service was on)
cr = method(card, "private boolean create(String u)")
check("HomeCard: the page is hidden from accessibility when hideFromA11y says so, before it loads",
      "if (hideFromA11y(activity)) web.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);" in cr
      and cr.index("hideFromA11y(activity)") < cr.index("web.loadUrl(u);"))
ha = method(card, "static boolean hideFromA11y(Context c)")
check("HomeCard: a screen reader (spoken feedback or touch exploration) keeps the page readable; not known keeps it as before",
      "!am.isTouchExplorationEnabled()" in ha and "FEEDBACK_SPOKEN).isEmpty()" in ha and "return false;   // not known: as before" in ha)
check("HomeCard: the card's own focus targets keep their names (the tester's round reads them)",
      'target.setContentDescription(S.t("المهام"));' in card and 'market.setContentDescription(S.t("الأسواق"));' in card)

# ---- the add-on's accessibility service: it slows the WHOLE TV if it listens to more than it needs (every app's content changes) or works per key
X = ROOT / "android/extras/src/main"
xml = src(X / "res/xml/extras_service.xml")
types = re.search(r'android:accessibilityEventTypes="([^"]*)"', xml)
check("add-on: one event type, the window in front (typeWindowStateChanged); no content, focus, scroll or all-events mask",
      types and types.group(1) == "typeWindowStateChanged", types and types.group(1))
check("add-on: a short notificationTimeout stays set (events are batched)", 'android:notificationTimeout="100"' in xml)
svc = src(X / "java/sa/urtv/home/ExtrasA11yService.java")
check("add-on: the event types are never widened at run time (setServiceInfo only turns the key flag)", "eventTypes" not in svc and "packageNames" not in svc)
ev = method(svc, "@Override public void onAccessibilityEvent(AccessibilityEvent e)")
check("add-on: any other event returns at once, before anything is read",
      ev.index("e.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED") < ev.index("String pkg"))
check("add-on: only a stock home's window reads further (prefs, the role); any other app's window stops there",
      ev.index("if (!stockPackages.contains(pkg)) return;") < ev.index("watchOn(this)"))
ke = method(svc, "private boolean keyEvent(KeyEvent e)")
check("add-on: per key no thread and no package query before the key's decision (a thread only for a key that is ours)",
      "getPackageManager" not in ke and ke.index("new Thread") > ke.index("settingsKey.decide("))
check("add-on: the key filter is asked for at run time only while wanted (filterKeys), never in the XML",
      "canRequestFilterKeyEvents" in xml and "flagRequestFilterKeyEvents" not in xml and "FLAG_REQUEST_FILTER_KEY_EVENTS : info.flags & ~" in svc)

sys.exit(1 if failed else 0)
