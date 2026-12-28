"""9 the whole run's log: crashes, ANRs, StrictMode and frozen-frame lines of our apps, each put to the scenario it came in"""
import collections
import re
from tvlib import *

OURS = re.compile(r"sa\.urtv\.")


def clock(l):
    """the line's time in seconds of its day"""
    m = re.match(r"\S+ (\d+):(\d+):(\d+\.\d+)", l)
    return int(m[1]) * 3600 + int(m[2]) * 60 + float(m[3]) if m else -1


def replaced(lines, i, last):
    """Android 14 starting an app of ours in the very moment it puts the new one in its place: the app has no resources yet, and Android's own code falls before a line of ours runs. Android starts it
    again at once. This one stack, in the second after an install of this package; anything else is a crash"""
    who = re.search(r"Process: (sa\.urtv\.\w+)", lines[i])
    a, b, c = (lines[i + 1:i + 4] + ["", "", ""])[:3]
    return bool(who and who[1] in last and 0 <= clock(lines[i]) - last[who[1]] <= 1 and "NullPointerException" in a and "android.content.res.Resources.getConfiguration()" in a
                and "at android.app.ConfigurationController.updateLocaleListFromAppContext(" in b and "at android.app.ActivityThread.handleBindApplication(" in c)


def run():
    try:
        lines = open(f"{OUT}/logcat.txt", encoding="utf-8", errors="replace").read().split("\n")
    except OSError:
        result("9 log", "FAIL", "no log was kept")
        return
    tag, crash, anr, skips, strict, native, stuck, other = "start", [], [], [], collections.Counter(), [], [], collections.Counter()
    ours, last, races = set(), {}, []
    for i, l in enumerate(lines):
        m = re.search(r"FAKETV\s*: begin-(\S+)", l)
        if m:
            tag = m.group(1)
        m = re.search(r"am_proc_start: \[\d+,(\d+),\d+,(sa\.urtv\.[\w.:]+)", l) or re.search(r"Start proc (\d+):(sa\.urtv\.[\w.:]+)", l)
        if m:
            ours.add(m.group(1))
        m = re.search(r"Force stopping (sa\.urtv\.\w+) .*installPackageLI", l)
        if m:
            last[m.group(1)] = clock(l)
        f = l.split()
        mine = len(f) > 3 and f[2] in ours
        if tag == "s14_broken" and ("am_crash" in l or "am_anr" in l or "Fatal signal" in l or "AndroidRuntime" in l or "UrTVCrash" in l):
            if "AndroidRuntime" in l and "Process: sa.urtv." in l and not re.search("broken on purpose|shell-induced crash", " ".join(lines[i + 1:i + 4])):
                crash.append(f"[{tag}] {l.split('Process:')[-1][:60]} {' '.join(x[-120:] for x in lines[i + 1:i + 3])}")   # one that nobody asked for
        elif "AndroidRuntime" in l and "Process: sa.urtv." in l and replaced(lines, i, last):
            races.append(f"[{tag}] {l.split('Process:')[-1].strip()[:40]}")
        elif "AndroidRuntime" in l and "Process: sa.urtv." in l:   # our process ends itself after a crash (R-718): Android writes no am_crash for it
            crash.append(f"[{tag}] {l.split('Process:')[-1][:60]} {' '.join(x[-120:] for x in lines[i + 1:i + 3])}")
        elif "am_crash" in l and OURS.search(l) and "Process: sa.urtv." not in " ".join(lines[max(0, i - 80):i]):
            crash.append(f"[{tag}] {l.split('am_crash')[-1][:260]}")
        elif re.search(r"UrTVCrash.*(stopped answering|never drew|stopped before any page)|UrTVWatch.*main thread stuck", l):   # a page or a start of ours that our own watch gave up: on a slow TV that must not happen
            stuck.append(f"[{tag}] {l[-300:]}")
        elif "am_anr" in l:
            if OURS.search(l):
                anr.append(f"[{tag}] {l.split('am_anr')[-1][:260]}")
            else:
                other["ANR of another app"] += 1
        elif "Fatal signal" in l and mine:
            native.append(f"[{tag}] {l[-200:]}")
        elif "Skipped" in l and "frames!" in l and mine:
            n = int(re.search(r"Skipped (\d+)", l).group(1))
            if n >= 120:
                skips.append((n, tag))
        elif "StrictMode" in l and mine:
            m = re.search(r"policy violation[;:]? ?(\S*)|(\w+Violation)", l)
            if m:
                where = ""
                for k in lines[i + 1:i + 45]:
                    w = re.search(r"at (sa\.urtv\.[\w.$]+)\((\w+\.java:\d+)\)", k)
                    if w and "HomeApp.strict" not in w.group(1):
                        where = f"{w.group(1).split('.')[-2]}.{w.group(1).split('.')[-1]} {w.group(2)}"
                        break
                strict[f"{(re.search(r'(Disk\w+|Network|CustomSlow\w*|LeakedClosable\w*|InstanceCount\w*|\w+Violation)', l) or m).group(0)[:40]} at {where or 'unknown'}"] += 1
    with open(f"{OUT}/log-findings.txt", "w", encoding="utf-8") as f:
        for name, rows in (("CRASHES", crash), ("ANRS", anr), ("NATIVE", native), ("ENDED BY OUR OWN WATCH", stuck), ("FROZEN FRAMES >= 120", [f"{n} frames in {t}" for n, t in skips]),
                           ("STRICTMODE", [f"{c} x {k}" for k, c in strict.most_common(40)])):
            f.write(f"== {name}: {len(rows)}\n" + "\n".join(rows) + "\n")
    kept = re.compile(r"FAKETV|am_kill.*sa\.urtv|am_proc_died.*sa\.urtv|am_proc_start.*sa\.urtv|(Killing|Force stopping|has died|Force removing).*sa\.urtv|AndroidRuntime|am_crash|am_anr|ANR in|DEBUG +:|UrTV|lowmemorykiller|Skipped \d+ frames|Input dispatching|cr_|chromium: |CONSOLE")
    with open(f"{OUT}/logcat-short.txt", "w", encoding="utf-8") as f:
        f.write("\n".join(l for l in lines if kept.search(l))[-6_000_000:])
    result("9 crashes", "FAIL" if crash or native else "PASS", f"{len(crash)} crashes, {len(native)} native; " + " | ".join((crash + native)[:3]))
    if races:
        result("9 Android's own race while our app is replaced", "INFO", f"{len(races)} times (started before the new app was in its place, started again at once); " + " | ".join(races[:3]))
    result("9 ended by our own watch", "FAIL" if stuck else "PASS", f"{len(stuck)} times; " + " | ".join(stuck[:3]))
    result("9 not responding", "FAIL" if anr else "PASS", f"{len(anr)} ANRs of ours, {other['ANR of another app']} of other apps; " + " | ".join(anr[:3]))
    by = collections.Counter(t for _, t in skips)
    result("9 frozen frames", "INFO", f"{len(skips)} times 2 s or longer without a frame, worst {max([n for n, _ in skips] or [0])} frames; {dict(by)}")
    result("9 StrictMode", "INFO", f"{sum(strict.values())} lines; most: " + "; ".join(f"{c}x {k}" for k, c in strict.most_common(4)))
