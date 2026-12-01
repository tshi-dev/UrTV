#!/usr/bin/env python3
"""A dua's sound can come from a USB stick (X, 27 Nov: «a dua on a chosen day and time, from a file on a USB stick»). The path is
«الأدعية والتذكيرات» → the dua's sound → «صوتياتي» in pick mode → «أضف من فلاشة أو التنزيلات» → the copied file goes straight back to
the dua. tests/dua_test.py and tests/dua_time_test.py pin the schedule, nothing pinned this path (docs/review/OLD-ISSUES-44.md).
Run: python3 tests/regressions/dua_usb_pick_test.py"""
import re, sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
T = ROOT / "android/launcher/src/main/java/sa/urtv/home/tilawah"
dua = (T / "DuaActivity.java").read_text(encoding="utf-8")
audio = (T / "AudioActivity.java").read_text(encoding="utf-8")
failed = 0


def check(name, ok):
    global failed
    print(("PASS " if ok else "FAIL ") + name)
    failed += not ok


check("the dua opens «صوتياتي» in pick mode for its sound",
      re.search(r"new Intent\(this, AudioActivity\.class\)\.putExtra\(AudioActivity\.EXTRA_PICK, true\)", dua) is not None)
check("the dua takes the picked file's id as its sound («a:<id>»)",
      'data.getIntExtra("id", -1)' in dua and 'edit.sound = "a:" + it.id' in dua)
check("«صوتياتي» reads pick mode from its intent", "getBooleanExtra(EXTRA_PICK, false)" in audio)
# the USB row is added before the pick-only branch, so pick mode shows it too
usb_row = audio.find('S.t("أضف من فلاشة أو التنزيلات"), S.t("يُنسخ الملف إلى التلفزيون')
not_pick = audio.find("if (!pick) {")
check("the «أضف من فلاشة أو التنزيلات» row is shown in pick mode as well (not inside «if (!pick)»)",
      usb_row != -1 and (not_pick == -1 or usb_row < not_pick))
check("a file in the list is handed back in pick mode", "if (pick) hand(it); else openItem(it);" in audio)
check("a file copied from the stick is handed back in pick mode", "if (pick) { hand(a.item); return; }" in audio)
check("hand() returns RESULT_OK with the file's id and closes",
      re.search(r"void hand\(AudioStore\.Item it\) \{\s*setResult\(RESULT_OK, new Intent\(\)\.putExtra\(\"id\", it\.id\)\);\s*finish\(\);",
                audio) is not None)
check("a picked file is never made the adhan by the way (AudioUse.set only when not picking)", "!pick && useAs != null ? AudioUse.set(" in audio)
sys.exit(1 if failed else 0)
