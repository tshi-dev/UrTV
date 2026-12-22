"""5 no internet, a wrong clock, and the internet back"""
import time
from tvlib import *


def rooted():
    adb("root")
    time.sleep(3)
    adb("wait-for-device")
    return out("id -u").strip() == "0"


def alive(name):
    out(f"am force-stop {HOME}")
    out(f"am force-stop {SAVER}")
    open_home(15)
    look = shot(name.replace(" ", "-"))
    f = front()
    bad = blank(look) or not f.startswith("sa.urtv.")
    result(name, "FAIL" if bad else "PASS", f"cold start: {f} in front, {look[0]:.0%} black, {views(f)} views")
    judge(name + ": remote, 12 keys", walk(12))


def run():
    root = rooted()
    out("svc wifi disable; svc data disable; cmd connectivity airplane-mode enable")
    if root:   # the images' cable (eth0) stays on through that: the apps' own traffic is refused (adb is not one of them)
        out("iptables -I OUTPUT -m owner --uid-owner 10000-19999 -j REJECT; ip6tables -I OUTPUT -m owner --uid-owner 10000-19999 -j REJECT; for i in eth0 wlan0 radio0; do ip link set $i down; done")
    time.sleep(6)
    if online():
        out("settings put global http_proxy 10.0.2.2:1")   # no root here: every request of the apps goes to a door that is shut
        time.sleep(3)
        alive("5 no internet (a dead proxy)")
        out("settings put global http_proxy :0")
    else:
        alive("5 no internet")
    out("settings put global auto_time 0")
    real = int(time.time())
    if root:
        out("date 010100002019.00")
    else:
        out("cmd alarm set-time 1546300800000")
    now = out("date +%Y").strip()
    if now != "2019":
        result("5 wrong clock", "SKIP", f"the clock could not be set (root: {root}, year {now})")
    else:
        alive("5 wrong clock and no internet")
    if root:
        out(f"date @{real + 60}; iptables -F OUTPUT; ip6tables -F OUTPUT; for i in eth0 wlan0 radio0; do ip link set $i up; done")
    else:
        out(f"cmd alarm set-time {(real + 60) * 1000}")
    out("cmd connectivity airplane-mode disable; svc wifi enable; svc data enable; settings put global auto_time 1")
    back = wait_online(90)
    if not back:
        result("5 internet back", "SKIP", "the emulator's internet did not come back: the machine, not the app")
    # the home is not restarted here: it has to find the right time and the internet by itself
    go_home()
    time.sleep(75)
    look = shot("5-internet-back")
    f = front()
    if back:
        result("5 internet back", "FAIL" if blank(look) or not f.startswith("sa.urtv.") else "PASS", f"{f} in front, {look[0]:.0%} black; TV time {out('date +%Y-%m-%dT%H:%M').strip()}")
    judge("5 internet back: remote, 12 keys", walk(12))
