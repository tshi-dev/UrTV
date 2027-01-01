#!/usr/bin/env python3
"""The fake-TV matrix (.github/workflows/fake-tvs.yml): one emulator (one Android, memory, screen, language, font), ten scenarios, one line of verdict each.
  OUT=dir APKS=dir CELL=name CELL_LANG=ar|en CELL_FONT=1.0|1.3 CELL_ONLY=1,2 python3 tester/auto/ci/matrix/run.py
It installs debug builds, kills apps and restarts the machine: never on a person's TV (it stops unless ro.kernel.qemu is 1)."""
import importlib
import os
import re
import subprocess
import sys
import threading
import time
import traceback

os.makedirs(os.environ.get("OUT", "matrix-out"), exist_ok=True)
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from tvlib import *   # noqa: E402

STEPS = [("1", "s1_fresh"), ("2", "s2_cards"), ("10", "s10_games"), ("6", "s6_mouse"), ("7", "s7_kills"), ("8", "s8_memory"), ("5", "s5_net_clock"), ("4", "s4_restart"), ("3", "s3_update"), ("16", "s16_button"), ("17", "s17_dead"), ("15", "s15_doors"), ("18", "s18_beside"), ("11", "s11_saver14"), ("12", "s12_download"), ("13", "s13_pages"), ("14", "s14_broken"), ("19", "s19_city"), ("20", "s20_one"), ("21", "s21_dead438"), ("22", "s22_lists"), ("23", "s23_evening"), ("24", "s24_site"), ("25", "s25_homes"), ("26", "s26_new"), ("27", "s27_screen"), ("28", "s28_easy"), ("29", "s29_lite"), ("30", "s30_worst"), ("31", "s31_stock"), ("32", "s32_more"), ("33", "s33_slownet"), ("34", "s34_weakup"), ("35", "s35_dream"), ("36", "s36_blind"), ("37", "s37_blind_made"), ("38", "s38_adhan_level"), ("39", "s39_beta_link")]
stop = threading.Event()


def keep_log():
    """the TV's log into one file, through the restarts"""
    with open(f"{OUT}/logcat.txt", "ab") as f:
        while not stop.is_set():
            p = subprocess.Popen(["adb", "logcat", "-v", "threadtime", "-b", "main,system,crash,events", "-T", "1"], stdout=f, stderr=subprocess.DEVNULL)
            while p.poll() is None and not stop.is_set():
                time.sleep(1)
            p.kill()
            time.sleep(1)


def main():
    adb("wait-for-device")
    if out("getprop ro.kernel.qemu").strip() != "1" and out("getprop ro.boot.qemu").strip() != "1":
        result("0 machine", "FAIL", "not an emulator: nothing was touched")
        return 1
    quiet_tv()
    out(f"settings put system font_scale {os.environ.get('CELL_FONT', '1.0')}")
    t = threading.Thread(target=keep_log, daemon=True)
    t.start()
    web = re.search(r"com\.\S*webview\S*, ?([\d.]+)|versionName=([\d.]+)", out("dumpsys webviewupdate; dumpsys package com.google.android.webview | grep versionName"))
    result("0 WebView", "INFO", web.group(1) or web.group(2) if web else "unknown")
    mem = out("grep MemTotal /proc/meminfo").split()
    result("0 machine", "INFO", f"{os.environ.get('CELL', '')}: Android {out('getprop ro.build.version.release').strip()} (API {out('getprop ro.build.version.sdk').strip()}), "
           f"{int(mem[1]) // 1024 if len(mem) > 1 else '?'} MB really, {out('nproc').strip()} cores, {out('wm size').strip()}, {out('wm density').strip()}, font {out('settings get system font_scale').strip()}, {LANG}, online {wait_online(90)}")
    only = [x for x in os.environ.get("CELL_ONLY", "").split(",") if x]
    began = time.monotonic()
    for n, mod in STEPS:
        if (only and n not in only) or (n in ("11", "12", "13", "14", "16", "17", "19", "20", "21", "22", "23", "24", "25", "30", "31", "32", "33", "34", "35", "36", "38", "39") and n not in only):
            continue
        if time.monotonic() - began > 64 * 60:   # the job ends at 85: the report is worth more than the last scenario
            result(f"{n} {mod}", "SKIP", "no time left in this job")
            continue
        if adb("get-state", timeout=20)[0] != 0:
            result(f"{n} {mod}", "SKIP", "the emulator itself is gone: the machine, not the app")
            continue
        mark(mod)
        s = time.monotonic()
        try:
            importlib.import_module(mod).run()
        except Exception as e:   # a scenario that breaks says so and the next one runs
            result(f"{n} {mod}", "BROKEN", f"the script itself: {type(e).__name__} {e} at {traceback.extract_tb(e.__traceback__)[-1].lineno}")
        a, b = pss(HOME), pss(SAVER)
        result(f"{n} end", "INFO", f"{time.monotonic() - s:.0f} s; memory: home {a} MB, screensaver {b} MB")
    for name, cmd in (("kernel", "sudo dmesg | grep -iE 'qemu|emulator|segfault|killed|oom|trap|kvm' | tail -12"), ("free memory", "free -m | sed -n 2,3p"), ("emulator", "pgrep -a qemu | cut -c1-120 || echo none")):   # what the machine itself says when an emulator is gone
        try:
            result(f"0 host: {name}", "INFO", subprocess.run(["bash", "-c", cmd], capture_output=True, text=True, timeout=30).stdout or "nothing")
        except Exception as e:
            result(f"0 host: {name}", "INFO", repr(e))
    time.sleep(3)
    stop.set()
    t.join(5)
    importlib.import_module("s9_logs").run()
    os.remove(f"{OUT}/logcat.txt")   # the short one stays
    with open(f"{OUT}/summary.md", "w", encoding="utf-8") as f:
        f.write(f"### {os.environ.get('CELL', '')}\n\n| | what | why |\n|---|---|---|\n" + "".join(f"| {v} | {n} | {w.replace('|', '/')} |\n" for n, v, w in RESULTS))
    return 1 if any(v in ("FAIL", "BROKEN") for _, v, _ in RESULTS) else 0


if __name__ == "__main__":
    sys.exit(main())
