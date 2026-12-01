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

sys.exit(1 if failed else 0)
