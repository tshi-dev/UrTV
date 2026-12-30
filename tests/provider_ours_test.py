#!/usr/bin/env python3
"""R-789: the home hands the family's photos, tasks and settings to the app that answers «sa.urtv.screensaver.config», and believes what it says, only
when that app is ours: our package, signed with our key (HomePage.providerIsOurs). On a TV without our screensaver any app can take that name.
Run: python3 tests/provider_ours_test.py"""
import re
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    if not ok:
        failed += 1


# 1. every place that asks: the line itself asks whose app it is first
ASKS = re.compile(r"getContentResolver\(\)\.(query|call|insert)\((.*)")
OURS = re.compile(r"(HomePage\.providerIsOurs|PhoneApps\.saverIsOurs)\((c|app|this)\) (\? null :|&&)")
bare, guarded = set(), {}
for f in sorted(HOME.rglob("*.java")):
    t = f.read_text(encoding="utf-8")
    names = re.findall(r'Uri (\w+) = Uri\.parse\("content://sa\.urtv\.screensaver\.config', t)
    for ln in t.splitlines():
        m = ASKS.search(ln)
        if not m or not ("sa.urtv.screensaver.config" in m.group(2) or any(re.match(rf"{n}\b", m.group(2)) for n in names)):
            continue
        if OURS.search(ln[:m.start()]):
            guarded[f.name] = guarded.get(f.name, 0) + 1
        else:
            bare.add(f.name)
MUST = {"PhoneActions.java": 2, "UpdateChannel.java": 1, "ConfigSnapshot.java": 1, "TasksActivity.java": 2, "TaskReminderActivity.java": 1, "ReminderStore.java": 1,
        "MatchesActivity.java": 1, "MarketsActivity.java": 1, "PhotoAddActivity.java": 1, "HomeFollows.java": 2,
        "KhatmaCall.java": 1, "Guests.java": 1, "Eid.java": 1}
check("the photos, tasks and settings from the phone, the settings the home shows, the update channel, and what a person writes on the TV: only for our own app",
      all(guarded.get(k, 0) >= n for k, n in MUST.items()), str({k: guarded.get(k, 0) for k in MUST}))
# these hand over nothing of the family's (a language, a light mode, a layout, a question) or have a check of their own (Backup, Ads); a new file asks first
KNOWN = {"Ads.java", "Backup.java", "CardsActivity.java", "CleanMode.java", "HomeFollows.java", "KickoffReceiver.java", "LayoutsActivity.java", "LiteOfferStore.java",
         "MainActivity.java", "MatchesActivity.java", "SimpleLines.java", "AdhanFront.java", "Place.java", "SetupLang.java", "SaverSettingsCopy.java", "HomeCard.java"}
check("no other place asks without it but the known ones, which hand over nothing of the family's", bare <= KNOWN, str(sorted(bare - KNOWN)))

# 2. the real check and the real channel reader, against an app that took the name
page = (HOME / "HomePage.java").read_text(encoding="utf-8")
a = page.index("static boolean providerIsOurs(")
body = page[a:page.index("\n    }\n", a) + 7]
SRC = {
    "android/net/Uri.java": "package android.net; public class Uri { public static Uri parse(String s) { return new Uri(); } }",
    "android/database/Cursor.java": """package android.database; public class Cursor implements AutoCloseable {
  public boolean moveToFirst() { return true; } public int getColumnIndex(String s) { return s.equals("update_channel") ? 0 : -1; } public String getString(int i) { return "next"; } public void close() { } }""",
    "android/content/ContentResolver.java": """package android.content; public class ContentResolver { public static int asked;
  public android.database.Cursor query(android.net.Uri u, String[] a, String b, String[] c, String d) { asked++; return new android.database.Cursor(); } }""",
    "android/content/pm/ProviderInfo.java": "package android.content.pm; public class ProviderInfo { public String packageName; }",
    "android/content/pm/PackageManager.java": """package android.content.pm; public class PackageManager { public static final int SIGNATURE_MATCH = 0; public static String owner; public static boolean sameKey;
  public ProviderInfo resolveContentProvider(String n, int f) { if (owner == null || !n.equals("sa.urtv.screensaver.config")) return null; ProviderInfo p = new ProviderInfo(); p.packageName = owner; return p; }
  public int checkSignatures(String a, String b) { return a.equals("sa.urtv.home") && b.equals(owner) && sameKey ? 0 : -3; } }""",
    "android/content/Context.java": """package android.content; public class Context { public ContentResolver getContentResolver() { return new ContentResolver(); }
  public android.content.pm.PackageManager getPackageManager() { return new android.content.pm.PackageManager(); } public String getPackageName() { return "sa.urtv.home"; } }""",
    "sa/urtv/home/PhoneApps.java": "package sa.urtv.home; import android.content.Context; public class PhoneApps {\n    " + body + "    public static boolean saverIsOurs(Context c) { return providerIsOurs(c); }\n}",
    "sa/urtv/home/phone/PhoneUpdater.java": "package sa.urtv.home.phone; public class PhoneUpdater { public static long installedCode(android.content.Context c, String p) { return 5; } static int betaDeclined(android.content.Context c) { return -1; } static void declineOver(android.content.Context c) { } }",   # all of one build (R-1734)
    "ProviderOursRun.java": """import android.content.ContentResolver; import android.content.Context; import android.content.pm.PackageManager; import sa.urtv.home.phone.UpdateChannel;
public class ProviderOursRun {
  static void say(String owner, boolean key) { PackageManager.owner = owner; PackageManager.sameKey = key; ContentResolver.asked = 0;
    System.out.println(UpdateChannel.read(new Context()) + " " + ContentResolver.asked); }
  public static void main(String[] a) { say("sa.urtv.screensaver", true); say("com.example.other", false); say("sa.urtv.screensaver", false); say("com.example.other", true); say(null, false); } }""",
}
if not shutil.which("javac"):
    print("SKIP no javac: the run")
else:
    with tempfile.TemporaryDirectory() as tmp:
        for n, s in SRC.items():
            p = Path(tmp) / n
            p.parent.mkdir(parents=True, exist_ok=True)
            p.write_text(s, encoding="utf-8")
        shutil.copy(HOME / "phone/UpdateChannel.java", tmp)
        for n in ("UpdateRules.java", "UpdateOrder.java", "UpdateSource.java"):   # the channel's rules (R-1734)
            shutil.copy(HOME / "phone" / n, Path(tmp) / "sa/urtv/home/phone" / n)
        subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, "-sourcepath", tmp, f"{tmp}/ProviderOursRun.java", f"{tmp}/UpdateChannel.java"], check=True)
        out = subprocess.run(["java", "-cp", tmp, "ProviderOursRun"], capture_output=True, text=True).stdout.split("\n")
    check("our own app is asked and believed", out[0] == "next 1", str(out))
    check("another app with that name, or our name on another key, is not asked at all, and its word counts for nothing; a TV without the app too",
          out[1:5] == ["latest 0"] * 4, str(out))

print("\nall passed" if not failed else f"\n{failed} failed")
sys.exit(1 if failed else 0)
