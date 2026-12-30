"""An odd TV of a small factory: what a fake TV is given before UrTV comes, picked by chance (the seed is in the results: CELL_SEED repeats it). These are the habits and gaps of cheap
boxes, on Google's emulator: a real factory's own Android cannot run here, so this widens the net and proves nothing about one brand."""
import os
import random
from tvlib import *

HOMES = ["com.hisilicon.tvdesk", "com.softwinner.launcher", "com.droidlogic.mboxlauncher", "com.rockchip.tvui", "com.cvte.desk", "com.kk.xx.mainui", "com.sfy.smartdesk"]   # factory-<n>.apk
GOOGLE = ["com.google.android.tvlauncher", "com.google.android.apps.tv.launcherx", "com.google.android.leanbacklauncher"]


def make():
    seed = os.environ.get("CELL_SEED") or f"{os.environ.get('GITHUB_RUN_ID', '0')}-{os.environ.get('CELL', '')}"
    r = random.Random(seed)
    n = r.randrange(len(HOMES))
    pkg = HOMES[n]
    t = {"home": pkg, "google home": r.choice(["off", "gone", "off", "on"]), "habit": r.choice(["none", "none", "boot", "boot", "key", "boot key"]),
         "density": r.choice([0, 0, 160, 213, 240, 320]), "no google": r.random() < .35, "no text to speech": r.random() < .4,
         "clock": r.choice(["Asia/Shanghai", "Asia/Riyadh", "GMT", "America/New_York"]), "processes": r.choice([0, 0, 2, 4])}
    if os.environ.get("CELL_FACTORY") in ("a", "b", "c", "d") and "key" not in t["habit"]:   # the hardest habit, always on Android 8 to 11: those hold such a home back for 5 s after Home (R-705)
        t["habit"] = "key" if t["habit"] == "none" else t["habit"] + " key"
    o = adb("install", "-r", "-g", f"{APKS}/factory-{n}.apk")[1]
    if "Success" not in o:
        result("0 factory TV", "BROKEN", o[:300])
        return None
    out(f"appops set {pkg} SYSTEM_ALERT_WINDOW allow; settings put global ci_factory '{t['habit']}'; setprop persist.sys.timezone {t['clock']}; cmd alarm set-timezone {t['clock']}")
    out(f"cmd role add-role-holder --user 0 android.app.role.HOME {pkg}; cmd package set-home-activity --user 0 {pkg}/ci.factory.home.Desk")
    if t["google home"] != "on":
        for g in GOOGLE:
            out(f"pm disable-user --user 0 {g}" if t["google home"] == "off" else f"pm uninstall --user 0 {g}")
    if t["no google"]:
        for g in ("com.google.android.gms", "com.android.vending", "com.google.android.katniss", "com.google.android.gsf"):
            out(f"pm disable-user --user 0 {g}")
    if t["no text to speech"]:
        out("pm disable-user --user 0 com.google.android.tts")
    if t["density"]:
        out(f"wm density {t['density']}")
    if t["processes"]:
        out(f"settings put global activity_manager_constants max_cached_processes={t['processes']}")
    time.sleep(3)
    out(f"am start -n {pkg}/ci.factory.home.Desk")
    time.sleep(3)
    t["was"] = resolves().split("/")[0]
    STATE["factory"] = t
    result("0 factory TV", "INFO", f"seed {seed}: " + ", ".join(f"{k} {v}" for k, v in t.items()) + f"; HOME resolves to {resolves()}")
    return t
