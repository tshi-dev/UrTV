"""FIX 4: the whole setup on the TV itself, then all three apps removed while the add-on runs, installed again and set up again (tester/auto/ci/matrix, s12_download)."""
import os, sys, threading, http.server, functools, subprocess, time
sys.path.insert(0, "tester/auto/ci/matrix")
os.makedirs(os.environ.get("OUT", "out"), exist_ok=True)
import s12_download as s
from tvlib import *
adb("wait-for-device")
if out("getprop ro.kernel.qemu").strip() != "1" and out("getprop ro.boot.qemu").strip() != "1": raise SystemExit("not an emulator")
quiet_tv()
out(f"settings put system font_scale {os.environ.get('CELL_FONT', '1.0')}")
log = open(f"{OUT}/logcat.txt", "ab")
p = subprocess.Popen(["sh", "-c", "while :; do adb logcat -v threadtime -b main,system,events; sleep 1; done"], stdout=log, stderr=subprocess.DEVNULL)
STATE["off_before"] = s.off_apps()
print(install("downloader.apk"))
out(f"appops set {s.DL} REQUEST_INSTALL_PACKAGES allow; settings put global verifier_verify_adb_installs 0; settings put global package_verifier_user_consent -1")
web = http.server.ThreadingHTTPServer(("0.0.0.0", s.PORT), functools.partial(s.Files, directory=APKS))
threading.Thread(target=web.serve_forever, daemon=True).start()
out("am start -W -a android.settings.SETTINGS", 60); time.sleep(3); key("HOME"); time.sleep(4)
STATE["home_key"] = "settings/" not in front()
real_shot = s.shot
n = [0]
def shot_and_language(name):
    look = real_shot(f"round{n[0]}-{name}")
    if name == "12-setup-start" and n[0] == 1 and os.environ.get("CELL_LANG") == "en":   # the setup's own button: the pages in English
        print("english:", s.press(("english",))); time.sleep(6); real_shot("round1-12-setup-start-english")
    if name == "12-setup-end":   # nobody reads the screen (uiautomator switches every accessibility service off while it does): what a person sees
        time.sleep(25); real_shot(f"round{n[0]}-end-left-alone")
    return look
s.shot = shot_and_language
s.restart = s.site_filter = s.update = lambda *a: None   # a restart would heal what is asked here
def services(tag):
    d = out("dumpsys accessibility", 60)
    with open(f"{OUT}/accessibility-{tag}.txt", "w") as f: f.write(d + "\n----\n" + out("dumpsys activity services sa.urtv.extras"))
    runs = "ExtrasA11yService" in out("dumpsys activity services sa.urtv.extras") and bool(pid(s.EXTRAS))
    result(f"services {tag}", "INFO", f"the add-on runs {runs}; list {out('settings get secure enabled_accessibility_services').strip()}")
for n[0] in (1, 2):
    result(f"==== round {n[0]}", "INFO", "removed, installed, set up")
    s.setup()
    services(f"round-{n[0]}")
    out(f"am start -W -n {HOME}/.setup.SetupActivity", 60); time.sleep(12); real_shot(f"round{n[0]}-setup-opened-again")
p.kill(); web.shutdown()
print("THE END")
