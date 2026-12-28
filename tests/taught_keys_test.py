#!/usr/bin/env python3
"""4.4 «علّم زر» (R-580): any button of any remote is taught by one press, then opens an app or one of our screens. The rules run in Java
(TaughtKeys: what can be taught, the kept line, when the filter is wanted, one press; where it may be: key_filter_rule_test); then the wiring is read from the source: an older add-on or home
reads KEY_APPS as before, codes only in the log, the locks of a tile, the settings' rows, dock.sh.   Run: python3 tests/taught_keys_test.py"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
EXT = ROOT / "android/extras/src/main/java/sa/urtv/home"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok


read = lambda p: p.read_text(encoding="utf-8")
main, dock, bridge, extras, words = (read(HOME / n) for n in ("MainActivity.java", "Dock.java", "ExtrasBridge.java", "Extras.java", "ExtrasWords.java"))
teach, recv, svc, prov = read(HOME / "TeachKeyActivity.java"), read(HOME / "DockReceiver.java"), read(EXT / "ExtrasA11yService.java"), read(EXT / "ExtrasCallProvider.java")
sa, hub, sh = read(APP / "SettingsActivity.java"), read(APP / "SettingsHub.java"), read(ROOT / "optimize/dock.sh")
gradle = read(ROOT / "android/extras/build.gradle")

check("the add-on has the same rules file, with no Android in it", "'TaughtKeys.java'" in gradle and "import android" not in read(HOME / "TaughtKeys.java"))
check("version mismatch: the taught line travels beside KEY_APPS' line, never inside it (an older add-on ignores it, an older home sends none and both are off)",
      "ExtrasTrust.call(c, ExtrasWords.KEY_APPS, line, more);" in extras and "out.putString(ExtrasWords.TAUGHT" in dock and "Dock.keySnapshot(c, out)" in bridge and "keyExtras(c, out);" in dock
      and "b == null ? null : b.getString(ExtrasWords.TAUGHT_ALL, b.getString(ExtrasWords.TAUGHT))" in svc and "{ return KeyApps.line(keyApps(c)); }" in dock)
check("the add-on reads the kept ones when it starts and asks again when the home is updated", "        keepExtras();\n        watchChanges();\n        watchIme();\n        watchLog(" in svc and "        filterKeys();\n        askChoices();\n    }" in svc and "main.postDelayed(ExtrasA11yService.this::askChoices, REARM_MS);" in svc)
check("the filter: only for a taught button or while one is being taught, at most a few seconds, off by itself",
      "TaughtKeys.filterWanted(KeyButton.taughtAllowed(), lowRam, homeFront, !taught.isEmpty(), teaching())" in svc and re.search(r"TEACH_MS = 12_000", svc) and "s.main.postDelayed(s::filterKeys, TEACH_MS + 50)" in svc)
check("the person's «key-filter off» wins", "!(KeyButton.taughtAllowed() && keyFilter(c))" in svc and "!keyFilter(c)) return false" in svc)
check("R-630: teaching and «works over apps» follow what the filter follows now, and the page says «not now», not that the TV has no such button",
      "return mayFilter() && KeyFilterRule.now(awake, pointer, firmwareKeys);" in svc and "if (!s.keysNow()) return false;" in svc.split("static boolean keysOver(")[1][:300] and "ExtrasWords.KEYS_LATER, ExtrasA11yService.keysLater(" in prov
      and "b.getBoolean(ExtrasWords.KEYS_LATER, false)" in extras and teach.index(": later ? S.t(") < teach.index(": KeyButton.taughtAllowed() ? S.t(") and "if (later) return S.t(" in teach)
check("R-631: where UrTV is only an app a taught «UrTV's screen» opens it by its name, not as a press of Home (our door hands that on to the TV's home)",
      "if (mayTake()) bringOurs(21); else openOurs();" in svc and "CATEGORY_HOME" not in svc.split("private void openOurs()")[1].split("\n    }\n")[0])
check("a refused key is never kept while teaching, nor answered later", "KeyButton.refusal(e) != TaughtKeys.OK) return false;" in svc and "KeyButton.refusal(e) != TaughtKeys.OK ? null : TaughtKeys.find(" in svc)
check("the voice key passes before anything of this (R-404)", svc.index("VoiceKeys.is(") < svc.index("if (teachKey(e)) return true;") < svc.index("if (taughtKey(e)) return true;"))
check("over apps a taught app opens as a button's app does (hidden, PIN); the settings, the control center and the inputs by our home, so kids mode and the locks hold there too", "default: openKeyApp(target);" in svc
      and "case TaughtKeys.SETTINGS: case TaughtKeys.CENTER: case TaughtKeys.INPUTS:" in svc and svc.count("case TaughtKeys.SETTINGS") == 1 and "TaughtKeys.SETTINGS" in main)
check("the log has the button's numbers only: no target, no name", 'Log.i(TAG, "teach key=" + c + " scan=" + s);' in teach and 'Log.i("UrTVKeys", "taught key=" + e.getKeyCode() + " scan=" + e.getScanCode());' in main
      and not re.search(r"Log\.\w\([^;]*(target|name)", teach))
own = main[main.index("private void openTaught(String t)"):main.index("static void offerAgain()")]
check("on our home the same locks as the tile or the pill, and kids mode opens its own apps only",
      "guarded(ParentalPolicy.REMOTE_APP, t, labelOf(t), () -> openPackage(t));" in own and "ParentalPolicy.REMOTE_SETTINGS" in own and "ParentalPolicy.PILL_CENTER" in own and "ParentalPolicy.PILL_INPUTS" in own
      and own.count("(!kids") == 3 and "ParentalPolicy.visible(Parental.state(this), t)" in own)
check("another app's intent opens nothing a person did not teach", "if (k.target.equals(t)) { handler.post(() -> openTaught(t)); return; }" in main)
check("the teach screen is not exported and is opened behind «قفل الإعدادات», never in kids mode",
      re.search(r'TeachKeyActivity"[^>]*android:exported="false"', read(ROOT / "android/launcher/src/main/AndroidManifest.xml"), re.S)
      and 'if (!Parental.state(this).kids) handler.post(() -> launchGuarded(ParentalPolicy.OUR_SETTINGS, teach, "أزرار الريموت"));' in main)
check("the lines are read in one go with their time, sent one after the other, and an older one is not kept over a newer",
      "synchronized (TELL)" in dock and "out.putLong(ExtrasWords.READ_AT" in dock and "TELL.execute(() -> Extras.keyApps(app));" in dock and "newSingleThreadExecutor" in dock
      and "NEWEST.take(" in svc and "ExtrasA11yService.fromHome(getContext(), arg, extras);" in prov and "fromHome(this, line, b);" in svc)
tk = svc[svc.index("private boolean taughtKey("):svc.index("private void openTaught(")]
check("an older add-on is sent a cleaned line, never the raw kept one", "out.putString(ExtrasWords.TAUGHT, TaughtKeys.line(TaughtKeys.forOlder(keys)));" in dock and "out.putString(ExtrasWords.TAUGHT_ALL, TaughtKeys.line(keys));" in dock
      and not re.search(r'putString\(ExtrasWords\.TAUGHT\w*, prefs', dock))
check("no app is looked up while a key waits, and the picker is there before the TV's apps are read", "launchIntent(" not in tk and "gone.contains(k.target)" in tk and "LOOKS.execute(" in svc
      and '}, "teach-apps").start();' in teach and teach.index("cancel(true);\n        final View f") < teach.index("Dock.launchable(this)"))
wait, pick, offer = (teach[teach.index(f"private void {a}()"):teach.index(f"private {b}")] for a, b in (("await", "final Runnable tick"), ("choose", "void save("), ("addon", "void full()")))
foot = teach[teach.index("private void cancel(boolean focus)"):teach.index("private TextView button(")]
check("a mouse alone is enough: every page has a button that leaves it, «إلغاء» always in sight (under the scroll), and OK never lands on it while it waits",
      "cancel(false);" in wait and "cancel(true);" in pick and "cancel(true);" in offer and "box.box.addView(foot" in foot and "this::finish" in foot and "foot.setFocusable(focus);" in foot
      and "if (foot != null) { box.box.removeView(foot); foot = null; }" in teach and teach.count('button(S.t("تم"), this::finish)') == 3 and "t.setClickable(true);" in teach)
check("an answer that comes after the screen was left starts nothing, and «stop» follows «listen» on one thread", "asks++;" in teach[teach.index("void onPause()"):teach.index("void onStop()")]
      and "|| ask != asks) return;" in teach and teach.count("TEACH.execute(") == 2 and "ask == asks && no == pageNo" in teach)
check("a taught button's row is known by its numbers, never by the name a person gave it", "row(FocusKey.taught(k[0]), k[2]," in sa and "rowTitle = k[1];" in sa and sa.count("rowTitle != null ? rowTitle") == 2)
check("ten seconds, Back leaves, nothing came is said as it is and changes nothing", "SECONDS = 10" in teach and "k == KeyEvent.KEYCODE_BACK" in teach
      and "وما تغيّر أي شي." in teach and "setTaught" not in teach[teach.index("private void nothing()"):teach.index("private void came(")])
check("without the add-on it goes on, and says «على الشاشة الرئيسية فقط»", "كمّل بدونها" in teach and "يشتغل على الشاشة الرئيسية فقط" in teach)
rows = sa[sa.index('row("إضافات تلفزيونك"'):sa.index('row("علّم زر جديد"') + 200]
check("«أزرار الريموت» on every TV: the add-on, the known buttons, the taught ones, then «علّم زر جديد»; 4.5: the buttons on a page of their own, one row under the add-on",
      rows.index("إضافات تلفزيونك") < rows.index("RemoteButtons.buttons(Prefs.remoteTv())") < rows.index("taughtSeen()") < rows.index("علّم زر جديد") and '{"علّم زر جديد", APPS}' in hub
      and 'H + "أزرار الريموت", "إضافات تلفزيونك", "وش تفتح أزرار الريموت", "زر يوتيوب في الريموت"' in hub and 'if (key != null && key.startsWith("taught_")) key = "علّم زر جديد";' in hub and '"زر IVI في الريموت", "علّم زر جديد"}' in hub)
check("the settings ask the home for the taught rows off the UI thread", '"taught-keys").start();' in sa and '"taught_keys"' in read(APP / "NowPlayingBridge.java") and '"taught_keys"' in read(HOME / "tilawah/NowPlayingProvider.java"))
check("dock.sh key list|learn|forget, checked before they are sent, documented", 'send KEY_TEACH "--es op list"' in sh and 'send KEY_TEACH "--es op forget --es key $3"' in sh and "^[0-9]{1,5}:[0-9]{1,5}$" in sh
      and "sa.urtv.home.KEY_TEACH" in recv and all(f"optimize/dock.sh key {w}" in read(ROOT / "docs/SETTINGS.md") for w in ("list", "learn", "forget")))
for bad in (["key", "learn", "4:158", "x;reboot"], ["key", "learn", "a:b", "@home"], ["key", "forget", "1;2"], ["key", "learn", "190:1", "@rm"], ["key", "nothing"]):
    r = subprocess.run(["bash", "optimize/dock.sh", *bad], cwd=ROOT, capture_output=True, text=True)
    check("dock.sh refuses " + " ".join(bad), r.returncode == 1 and "usage" in r.stdout, (r.returncode, r.stdout, r.stderr))
check("the hint after the setup names the buttons, and is looked at again once our home is the person's", "أزرار الريموت (يوتيوب، نتفليكس، الإعدادات) تحتاج إضافات تلفزيونك" in main and "MainActivity.offerAgain();" in extras)

if not shutil.which("javac"):
    print("SKIP taught keys: no javac here")
    sys.exit(1 if failed else 0)
with tempfile.TemporaryDirectory() as tmp:
    subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, *[str(HOME / f"{n}.java") for n in ("TaughtKeys", "KeyApps", "RemoteButtons", "SettingsKey", "VoiceKeys")], str(ROOT / "tests/TaughtKeysRun.java")], check=True)
    out = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.TaughtKeysRun"], check=True, capture_output=True).stdout.decode("utf-8").splitlines()
print("\n".join(out))
failed += sum(not l.startswith("PASS ") for l in out)
check("every rule ran", len(out) > 75, len(out))
print("ALL PASS" if not failed else f"{failed} FAILED")
sys.exit(1 if failed else 0)
