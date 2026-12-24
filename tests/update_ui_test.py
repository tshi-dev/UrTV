#!/usr/bin/env python3
"""«تحديث تلفزيوني» in the 4.2 language (owner, 4.3): a card on a solid surface inside the safe area, a quiet four-step line (no pills), a calm progress bar with the percent
and the MB, one 56 dp button; the same behaviour (the same states and buttons), read-only counters from PhoneUpdater, the picture hook in debug builds only.

    python3 tests/update_ui_test.py
"""
import re, sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok


def text(p):
    return Path(p).read_text(encoding="utf-8")


ua, pu = text(HOME / "UpdateActivity.java"), text(HOME / "phone/PhoneUpdater.java")
check("the card: a solid surface of the look's dialog fill, the one box of the setup and install screens (4.4: Box, the same size always, in the 5 % safe area)",
      "GlassPaint.fill(this, GlassStyle.over(look.dialog, look.base), 22, look.line)" in ua and "box = Box.make(this," in ua and "setContentView(box.page);" in ua)
check("the steps «تنزيل · تحقق · تثبيت · تم» are a line and four dots (a custom view), laid out the way the language reads, with no pill",
      'S.t("تنزيل"), S.t("تحقق"), S.t("تثبيت"), S.t("تم")' in ua and "private final class Stepper extends View" in ua and "boolean rtl = Dir.rtl();" in ua and "setBackground" not in ua.split("class Stepper")[1].split("// ----")[0])
check("the bar: an 8 dp track with the share in the accent colour, «٤٥٪ · ١٢٫٦ من ٢٨٫٠ م.ب» under it; nothing when the size is unknown",
      "new CalmBar(this, look.line, GOLD)" in ua and 'S.t("%s من %s م.ب"' in ua and "if (total <= 0) return;" in ua)
check("the one button of a state is 44 dp high (4.4 compact), full width, 16 dp below what it answers", "new LinearLayout.LayoutParams(-1, dp(Compact.BUTTON_DP))" in ua and "lp.topMargin = dp(16);" in ua)
check("every state and button is still there (checking, downloading, uptodate, found/available, waiting_owner, done, error with its reasons, the record of an earlier update)",
      all(w in ua for w in ('case "checking":', 'case "downloading"', 'case "uptodate":', 'case "found":', 'case "available":', 'case "waiting_owner":', 'case "done":', 'case "error":',
                            'case "offline":', 'case "need_permission":', 'case "declined":', 'case "failed":', "renderRecord()", "doneButton()", "checkButton()", "aiMessage()")))
check("PhoneUpdater only counts bytes for the bar (read-only: progress(), told at most four times a second); no decision changed",
      "public static long[] progress()" in pu and "if (now - dlAt < 250) return;" in pu and "dlDone += n;" in pu and "verifying = true;" in pu and "verifying = false;" in pu)
check("the picture hook is for debug builds: the extra is read only when BuildConfig.DEBUG, the receiver lives in src/debug",
      "if (BuildConfig.DEBUG) preview = getIntent().getStringExtra(\"preview\");" in ua and "extends Activity" in text(ROOT / "android/launcher/src/debug/java/sa/urtv/home/DebugUpdateShot.java")
      and "DebugUpdateShot" not in text(ROOT / "android/launcher/src/main/AndroidManifest.xml"))
check("R-712: the picture asked for with «failed» is the page of a failed update (its status is «error»), not the page before any check",
      'm.put("status", preview.equals("failed") ? "error" : preview);' in ua and 'm.put("reason", "failed");' in ua)
wf = text(ROOT / ".github/workflows/update-shots.yml")
sh = text(ROOT / ".github/screens/update_shots.sh")
check("a picture is taken only while UpdateActivity is the resumed activity (else the script fails), and only a successful run commits, and only all 100 pictures (72, 14 of the redesigned setup, 4 of the control center, 2 of the home's stand-in picture, 4 of the «تلفزيونك» entry and 4 of «الوضع البسيط»)",
      'grep -q "$expect"' in sh and "topResumedActivity" in sh and sh.count("exit 1") >= 2 and "sa.urtv.home/.DebugUpdateShot" in sh and "sa.urtv.home/.setup.DebugSetupShot" in sh
      and "if: success() && contains(join(github.event.commits.*.message, ' '), '[shots]')" in wf and "= 100" in wf)
check("the pictures workflow: this branch and master with the hook, glass and sand, Arabic and English, published to data-screens on «[shots]», never committed to the pushed branch",
      "branches: ['work/update-ui', 'work/fix-182']" in wf and "update_before_patch.py" in wf and "contains(join(github.event.commits.*.message, ' '), '[shots]')" in wf
      and "publish_shots.sh shots-out" in wf and "git add docs/shots" not in wf and 'HEAD:${GITHUB_REF_NAME}' not in wf
      and "HEAD:data-screens" in text(ROOT / ".github/screens/publish_shots.sh") and "--force" not in text(ROOT / ".github/screens/publish_shots.sh")
      and "for look in glass sand" in text(ROOT / ".github/screens/update_shots.sh") and "for lang in ar en" in text(ROOT / ".github/screens/update_shots.sh"))

# the setup screen in the same language (4.3)
sa_ = text(HOME / "setup/SetupActivity.java")
check("setup: one card on a solid surface in the safe area (4.4: the one box, Box; tests/compact_test.py), the steps one row of plain words, «٧ من ١٥» with the ring and its share (the approved picture 482)",
      "GlassPaint.fill(this, sa.urtv.home.GlassStyle.over(look.dialog, look.base), 22, look.line)" in sa_ and "page = sa.urtv.home.Box.make(this," in sa_ and "new SetupProgressView(this, look" in sa_
      and 'S.t("%s من %s خطوة"' in sa_ and "ring.set(m.percent, m.share);" in (HOME / "setup/SetupProgressView.java").read_text(encoding="utf-8"))
check("setup: the restart notice is said before the TV restarts (the measuring steps, on a TV that survives it), one primary button of 44 dp (4.4 compact) and the other choices quiet",
      'S.t("بيطفي التلفزيون ويشتغل، ونرجع نجهّزه وحدنا.")' in sa_ and "pv.restarts" in sa_ and "t.setMinHeight(dp(sa.urtv.home.Compact.BUTTON_DP));" in sa_ and "TextView t = quiet(label);" in sa_ and sa_.count("quiet(S.t(") + sa_.count("under(") >= 5)
check("setup: the behaviour is the runner's, untouched: the same go/confirm/cancel calls", all(w in sa_ for w in ("SetupRunner.get().confirm(new java.util.ArrayList<>(picks))", "SetupRunner.get().cancel()", "go(false)", "go(true)", "dismissed = e;")))
dbg = text(ROOT / "android/launcher/src/debug/java/sa/urtv/home/setup/DebugSetupShot.java")
check("setup: the picture hook is debug only (src/debug), and sets the runner's fields, nothing runs", "SetupRunner.class.getDeclaredField(name)" in dbg and "DebugSetupShot" not in text(ROOT / "android/launcher/src/main/AndroidManifest.xml"))
check("setup: «تم» on the done screen opens the home and closes the screen (build 208: nothing happened, the screen stayed in front)",
      "dismissed = e;\n                // it ends the setup" in sa_ and "sa.urtv.home.MainActivity.class).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK | android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP));\n                finish();" in sa_)
check("the redesigned setup is shot in the glass look, dark and light, Arabic, in seven states, including the USB prompt card and its 20 s notice",
      'for state in start plan progress restart prompt promptlate done; do' in sh and 'for appearance in dark light; do' in sh and '"after-setup-glass-$appearance-ar-$state"' in sh)
pu, ua = text(HOME / "phone/PhoneUpdater.java"), text(HOME / "UpdateActivity.java")
check("R-947: only what is behind is offered by its name, worked out where the check runs (never on the drawing thread), and no installed name stands for the new one",
      'installedCode(c, UpdateOrder.LAUNCHER) < newest ? "" : late(c, newest, gone)' in pu and 'm.put("behind", behind)' in pu and "UpdateText.found(apps, S::tv)" in ua
      and "late(" not in ua and 'm.put("version"' not in pu and "u.version" not in text(ROOT / "android/launcher/src/main/assets/phone/index.html"))
sys.exit(1 if failed else 0)
