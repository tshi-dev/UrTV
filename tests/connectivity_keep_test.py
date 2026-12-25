#!/usr/bin/env python3
"""4.4 beta 3 (a Xiaomi box: since the setup the Wi-Fi dropped and did not reconnect to saved networks): nothing in the connectivity path is ever
turned off, on any TV, from any list. core.txt (the never list, which disable.sh, community.sh and the TV's own setup all refuse) covers Wi-Fi,
connectivity, captive portal login, network recommendation and scoring, carrier config and the network stack; SetupLists.CORE says the same.
Run: python3 tests/connectivity_keep_test.py"""
import re, sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok

core = [l.strip() for l in (ROOT / "optimize/lists/core.txt").read_text(encoding="utf-8").splitlines() if l.strip() and not l.startswith("#")]
java = (ROOT / "android/launcher/src/main/java/sa/urtv/home/setup/SetupLists.java").read_text(encoding="utf-8")
jcore = [s.encode().decode("unicode_escape") for s in re.findall(r'"((?:[^"\\]|\\.)*)"', java.split("static final String[] CORE = {", 1)[1].split("};", 1)[0])]
check("SetupLists.CORE is core.txt, line for line (the TV's own setup refuses the same)", jcore == core, [x for x in core if x not in jcore] + [x for x in jcore if x not in core])
def kept(p): return any(re.fullmatch(r, p) for r in core)
PATH = ["com.android.wifi.resources", "com.google.android.wifi.resources", "com.android.networkstack", "com.google.android.networkstack",
        "com.android.networkstack.tethering", "com.android.tethering", "com.android.captiveportallogin", "com.google.android.captiveportallogin",
        "com.android.networkrecommendation", "com.sony.dtv.networkrecommendation", "com.google.android.apps.tv.connectivity",
        "com.android.connectivity.resources", "com.android.carrierconfig", "com.mediatek.network", "com.xiaomi.wifiservice", "com.mitv.wifi"]
missing = [p for p in PATH if not kept(p)]
check("the connectivity path is never turned off (Wi-Fi, network stack, tethering, captive portal, recommendation, carrier config, vendor)", not missing, missing)
WIRED = ["com.droidlogic.ethernet", "com.android.ethernet", "com.rockchip.netd", "com.vendor.nsd", "com.vendor.dhcp.service", "com.rockchip.pppoe", "android.ethernet.config"]
check("the wired side too: Ethernet, netd, nsd, dhcp and pppoe by name, on a box of any maker (a box with no network after an OTA, report)", not [p for p in WIRED if not kept(p)], [p for p in WIRED if not kept(p)])
check("... and only whole words: a game with netd inside a longer word may still go", not any(kept(p) for p in ("com.netdragon.game", "com.example.minsdk", "com.vendor.mansdale")), "")
shipped = {l.split("#")[0].split()[0] for f in (ROOT / "optimize/lists").rglob("*.txt") if f.name not in ("core.txt", "keep.txt") for l in f.read_text(encoding="utf-8").splitlines() if l.split("#")[0].strip()}
check("no shipped list's entry is newly refused by the wired lines (no behaviour change)", not [p for p in shipped if any(re.fullmatch(r, p) for r in core[-2:])], [p for p in shipped if any(re.fullmatch(r, p) for r in core[-2:])])
check("... while the ordinary packages around it may still go", not any(kept(p) for p in ("com.miui.tv.analytics", "com.xm.webcontent", "com.google.android.feedback",
      "com.mitv.tvhome.michannel", "com.apps.networkspeed")), "")
lists = [f for f in (ROOT / "optimize/lists/community").glob("xiaomi-*.txt")] + [f for f in (ROOT / "optimize/lists/community").glob("redmi-*.txt")]
named = sorted({l.split()[0] for f in lists for l in f.read_text(encoding="utf-8").splitlines() if l.strip() and not l.startswith("#") and kept(l.split()[0])})
print("NOTE Xiaomi community entries now refused by core.txt:", ", ".join(named) or "none")
# 4.3.8 (reports 858, 859): the setup wizard owns the saved Wi-Fi on Google TV sets: only install.sh launcher may turn it off, behind its Wi-Fi guard
import importlib.util
WRAITH = "com.google.android.tungsten.setupwraith"
keep = [l.split()[0] for l in (ROOT / "optimize/lists/keep.txt").read_text(encoding="utf-8").splitlines() if l.strip() and not l.lstrip().startswith("#")]
check("the setup wizard is on keep.txt (no list turns it off; only install.sh launcher, behind its Wi-Fi guard)", WRAITH in keep)
check("... and on the TV's own KEEP (SetupLists)", WRAITH in java.split("KEEP", 1)[1])
spec = importlib.util.spec_from_file_location("community", ROOT / "optimize/community.py")
com = importlib.util.module_from_spec(spec); spec.loader.exec_module(com)
hit = {f.name for f in (ROOT / "optimize/lists/community").glob("*.txt") if not f.name.startswith("LICENSE") and WRAITH in com.packages(str(f), set(keep))}
check("no community list (tcl-*, sony-*, …), after our filters, turns the setup wizard off", not hit, sorted(hit)[:5])
check("our own lists do not name it", all(WRAITH not in (ROOT / "optimize/lists" / n).read_text(encoding="utf-8") for n in ("tcl-safe.txt", "tcl-optional.txt", "home-replaced.txt")))
check("restore.sh turns the setup wizard back on", f"pm enable {WRAITH}" in (ROOT / "optimize/restore.sh").read_text(encoding="utf-8"))
dis = (ROOT / "optimize/disable.sh").read_text(encoding="utf-8")
check("disable.sh turns back on a connectivity package an earlier run turned off (the ledger)", "netback=" in dis and "carrierconfig" in dis)
check("tests/run.sh runs this test", "tests/connectivity_keep_test.py" in (ROOT / "tests/run.sh").read_text(encoding="utf-8"))
sys.exit(1 if failed else 0)
