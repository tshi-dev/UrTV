#!/usr/bin/env python3
"""4.5 «ختمة البيت»: the rule of the family khatma (KhatmaRule, the same file in both apps), run as it is: one khatma at a time, a part free / taken / read, the way back of every
press, two phones on one part at the same moment (the first keeps it, the second is told), sharing out evenly and taking that back, names of every kind, the goal that is never
late, the end once, the khatmas before it as dates only, what is kept surviving a broken text and a wrong clock.
Run: python3 tests/khatma_rule_test.py"""
import base64
import random
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home/KhatmaRule.java"
SAVER = ROOT / "android/app/src/main/java/sa/urtv/screensaver/KhatmaRule.java"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok


rule = HOME.read_text(encoding="utf-8")
check("the rule is the same in both apps, but its package", rule.replace("package sa.urtv.home;", "package sa.urtv.screensaver;", 1) == SAVER.read_text(encoding="utf-8"))
check("no Android in it", "import android" not in rule and "android." not in rule)
if not shutil.which("javac"):
    print("SKIP the khatma rule: no javac here")
    sys.exit(1 if failed else 0)

b64 = lambda s: base64.b64encode(s.encode("utf-8")).decode("ascii")
un = lambda s: base64.b64decode(s).decode("utf-8")
DAY = "2026-12-24"
with tempfile.TemporaryDirectory() as tmp:
    subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(HOME), str(ROOT / "tests/KhatmaRuleRun.java")], check=True)
    p = subprocess.Popen(["java", "-Dfile.encoding=UTF-8", "-cp", tmp, "sa.urtv.home.KhatmaRuleRun"], stdin=subprocess.PIPE, stdout=subprocess.PIPE, encoding="utf-8")

    def ask(*q):
        p.stdin.write("\t".join(map(str, q)) + "\n")
        p.stdin.flush()
        return p.stdout.readline().rstrip("\n")

    class S:   # the kept text, read here a second time by this test's own eyes
        def __init__(self, text):
            self.text = text
            f = text.split("|")
            self.id, self.on, self.goal, self.rev, self.share, self.next, self.seen = f[1], f[2], f[3], int(f[4]), int(f[5]), int(f[6]), f[7] == "1"
            self.people = [(int(x.split(":")[0]), x.split(":")[1]) for x in f[8].split(",") if x]
            self.parts = [x.split(".")[0] for x in f[9].split(",")]

    state, past, who = None, "", 0
    def do(how, day=DAY, fresh="k1", **q):
        global state, past, who
        w, n, s, o, kept = ask("do", how, day, fresh, *[b64(f"{k}={v}") for k, v in q.items()]).split("\t")
        state, past, who = S(un(s)), un(o), int(n)
        if w == "ok": assert un(kept) == state.text, "what is kept is what was answered"
        return w
    def part(n, was, to, **k): return do("part", id=state.id, part=n, was=was, to=to, **k)
    def fresh(names=()):
        ask("set", b64(""), b64(""))
        do("start", fresh="k1")
        for n in names: do("name", name=n)

    # ---- one khatma, its parts, the way back
    ask("set", b64(""), b64(""))
    check("a TV with nothing kept has no khatma", S(un(ask("read"))).id == "" and un(ask("card")) == "")
    check("one press starts it, all thirty free", do("start") == "ok" and state.parts == ["f"] * 30 and state.id == "k1")
    check("a second start while it goes on changes nothing (two people press it at once)", do("start", fresh="k2") == "same" and state.id == "k1")
    do("name", name="أبوي"); a = who
    do("name", name="نورة"); n = who
    check("two names, two numbers", a != n and [x for _, x in state.people] == ["أبوي", "نورة"], state.people)
    check("a free part is taken by one press", part(12, "f", f"t{a}") == "ok" and state.parts[11] == f"t{a}")
    check("and read by one press", part(12, f"t{a}", f"d{a}") == "ok" and state.parts[11] == f"d{a}")
    check("the wrong press goes back by one press: to taken", part(12, f"d{a}", f"t{a}") == "ok" and state.parts[11] == f"t{a}")
    check("and to free", part(12, f"t{a}", "f") == "ok" and state.parts[11] == "f")
    check("a free part can be marked read at once", part(1, "f", f"d{n}") == "ok" and state.parts[0] == f"d{n}")
    check("with no name on it too", part(2, "f", "d0") == "ok" and state.parts[1] == "d0" and part(2, "d0", "f") == "ok")
    before = state.text
    check("the same press twice (or from two phones of one person) is no fight", part(1, "f", f"d{n}") == "same" and state.text == before)

    # ---- two phones
    part(5, "f", f"t{a}")
    before = state.text
    check("two phones, one part: the second is told, nothing changes, and it gets the fresh khatma", part(5, "f", f"t{n}") == "late" and state.text == before and state.parts[4] == f"t{a}")
    check("a press on a part that was read meanwhile is told too", part(5, f"t{a}", f"d{a}") == "ok" and part(5, f"t{a}", "f") == "late" and state.parts[4] == f"d{a}")
    check("a phone that still shows the khatma before is told", do("part", id="old", part=6, was="f", to=f"t{a}") == "old" and state.parts[5] == "f")
    for phones in (2, 6):
        one, told, held = map(int, ask("race", phones).split())
        check(f"{phones} phones press every part at the same moment: each part has one winner, who holds it, and all the others are told", (one, told, held) == (30, 30 * (phones - 1), 30), (one, told, held))
    check("not a part, not a person, not a change: nothing happens", [part(0, "f", f"t{a}"), part(31, "f", f"t{a}"), part(3, "f", "t99"), part(3, "f", "x"), do("part", id=state.id, part=3), do("dance", id=state.id)] == ["bad", "bad", "nobody", "bad", "bad", "bad"] and state.parts[2] == "f")
    ask("full", 1)
    check("a TV that cannot keep it says so, and shows what is kept", part(7, "f", f"t{a}") == "bad" and state.parts[6] == "f")
    ask("full", 0)

    # ---- names
    names = ["جدتي أم عبدالرحمن وفاطمة", "Abdulrahman Al Mutlaq", "نورة", "نورة", "Sara", "sara", "أ:ب,ج|د/ه;و~ز%ح", "  محمد \n العلي ", "a\u202eb\u200bc", "م" * 60, "11", "12"]
    fresh(names)
    kept = [x for _, x in state.people]
    check("twelve names of every kind are kept", len(kept) == 12 and state.next == 13)
    check("one line, no signs that are not seen, at most 24 letters", kept[7] == "محمد العلي" and kept[8] == "abc" and kept[9] == "م" * 24, kept)
    check("a name with the text's own signs comes back whole", S(un(ask("read"))).text == state.text and un(ask("clean", b64(names[6]))) == names[6] and "://" not in state.text)
    check("a thirteenth is told there is no room, an empty one that it needs a name", do("name", name="x") == "full" and do("name", name=" \u200b ") == "name" and len(state.people) == 12)
    check("two of one name are told apart, whatever the letters' case", [ask("twin", i) for i in (3, 4, 5, 6, 1)] == ["1", "2", "1", "2", "1"])
    check("a name is changed and keeps its parts", part(4, "f", "t3") == "ok" and do("rename", who=3, name="نورة الكبيرة") == "ok" and state.parts[3] == "t3" and ask("twin", 4) == "1")
    part(5, "t3", "d3"); part(5, "f", "d3")
    check("a person taken out frees what they had taken; what they read stays read", do("drop", who=3) == "ok" and state.parts[3] == "f" and state.parts[4] == "d0" and len(state.people) == 11, state.parts[:6])
    check("the number of a person taken out is never given again", do("name", name="جديد") == "ok" and who == 13)
    check("somebody who is not there", do("rename", who=99, name="x") == "nobody" and do("drop", who=99) == "same")

    # ---- sharing out
    for k in (1, 2, 3, 4, 5, 7, 11, 12):
        fresh([f"n{i}" for i in range(k)])
        do("share", id=state.id)
        per = [state.parts.count(f"t{i + 1}") for i in range(k)]
        runs = 1 + sum(x != y for x, y in zip(state.parts, state.parts[1:]))
        check(f"thirty among {k}: even, all given, each person's side by side", sum(per) == 30 and max(per) - min(per) <= 1 and runs == k, per)
    fresh(["a", "b", "c"])
    for i in (3, 9, 10, 11, 12): part(i, "f", "d1")
    part(20, "f", "t2")
    hand = list(state.parts)
    do("share", id=state.id)
    per = [sum(x[1:] == str(i) for x in state.parts) for i in (1, 2, 3)]
    check("what was taken by hand counts, and is not touched", per == [10, 10, 10] and all(state.parts[i] == h for i, h in enumerate(hand) if h != "f"), per)
    first = state.share
    part(1, "t1", "d1")
    check("one press takes the sharing back: only what it gave and nobody touched", do("unshare", id=state.id, share=first) == "ok" and state.parts[0] == "d1" and state.parts[1:] == hand[1:], state.parts)
    check("and only once", do("unshare", id=state.id, share=first) == "same")
    fresh()
    check("nobody to share among", do("share", id=state.id) == "nobody")
    fresh(["a"]); do("share", id=state.id)
    check("nothing free to share", do("share", id=state.id) == "same")
    r = random.Random(45)
    bad = 0
    for _ in range(60):   # any khatma, half way: shared out it is as even as what was taken by hand lets it be
        k = r.randint(1, 12)
        fresh([f"n{i}" for i in range(k)])
        for i in range(1, 31):
            if r.random() < .5: part(i, "f", r.choice("td") + str(r.randint(1, k)))
        mine = [sum(x[1:] == str(i + 1) for x in state.parts) for i in range(k)]
        free = state.parts.count("f")
        do("share", id=state.id)
        now = [sum(x[1:] == str(i + 1) for x in state.parts) for i in range(k)]
        got = [y - x for x, y in zip(mine, now)]
        bad += "f" in state.parts or sum(got) != free or any(got[i] and now[i] - 1 > min(now) for i in range(k))
    check("sixty khatmas half way, shared out: always even", bad == 0, bad)

    # ---- the way back of the two presses that take something away (R-818): the khatma that was ended last and the name that was taken out last, until a new khatma starts
    def reading():   # four names, eight parts taken and four read, one of them with nobody's name
        fresh(["أبوي", "نورة", "سارة", "علي"])
        for i in range(1, 13): part(i, "f", f"t{(i - 1) % 4 + 1}")
        for i in (1, 2, 5, 6): part(i, state.parts[i - 1], "d" + state.parts[i - 1][1:])
        part(30, "f", "d0")
        do("goal", id=state.id, goal="m2026-12-31")
    same = lambda a, b: (a.id, a.on, a.goal, a.people, a.parts) == (b.id, b.on, b.goal, b.people, b.parts)
    reading(); was = state
    check("an ended khatma comes back by one press, every part and every name as it was", do("stop", id=was.id) == "ok" and state.id == "" and do("unstop", id=was.id) == "ok" and same(state, was) and state.rev > was.rev, state.text)
    check("pressed twice, or on a second phone, it is no fault; one that is not the last is told", do("unstop", id=was.id) == "same" and do("unstop", id="zz") == "old" and same(state, was))
    do("stop", id=was.id); do("name", name="ريم"); do("rename", who=1, name="بابا")
    check("names that were added or changed meanwhile stay", do("unstop", id=was.id) == "ok" and state.parts == was.parts and [x for _, x in state.people] == ["بابا", "نورة", "سارة", "علي", "ريم"], state.people)
    reading(); was = state
    do("drop", who=2)
    check("a name that was taken out comes back to its place by one press, with what it had taken and what it had read", state.parts[1] == "d0" and state.parts[9] == "f" and do("undrop", who=2) == "ok" and same(state, was) and who == 2, state.text)
    check("… pressed twice, or a name that is not the last one", do("undrop", who=2) == "same" and do("undrop", who=99) == "old" and same(state, was))
    do("drop", who=2); part(10, "f", "t1"); part(2, "d0", "f"); part(2, "f", "d0")
    check("what somebody pressed meanwhile is theirs: only what nobody touched comes back with the name", do("undrop", who=2) == "ok" and state.parts[9] == "t1" and state.parts[1] == "d0" and state.parts[5] == "d2", state.parts)
    do("drop", who=2); do("drop", who=3)
    check("one name: the last", do("undrop", who=2) == "old" and do("undrop", who=3) == "ok")
    reading(); was = state
    do("drop", who=2); do("stop", id=was.id)
    check("a name out, then the khatma ended: both come back, the khatma first", do("unstop", id=was.id) == "ok" and state.parts[9] == "f" and do("undrop", who=2) == "ok" and same(state, was), state.text)
    do("drop", who=2); do("stop", id=was.id)
    check("… and the name first", do("undrop", who=2) == "ok" and do("unstop", id=was.id) == "ok" and same(state, was), state.text)
    do("stop", id=was.id); do("rename", who=2, name="نورة الكبيرة"); do("drop", who=2)
    check("the khatma ended, then a name out: the khatma without it, its parts free, and with the name they are its own again", do("unstop", id=was.id) == "ok" and state.parts[9] == "f" and state.parts[1] == "d0"
          and do("undrop", who=2) == "ok" and state.parts == was.parts and [x for _, x in state.people] == ["أبوي", "نورة الكبيرة", "سارة", "علي"], state.text)
    do("stop", id=was.id); do("drop", who=2)
    check("… and the name first", do("undrop", who=2) == "ok" and do("unstop", id=was.id) == "ok" and state.parts == was.parts, state.text)
    do("drop", who=4); do("stop", id=was.id)
    check("a new khatma starts: neither comes back", do("start", fresh="k2") == "ok" and do("unstop", id=was.id) == "old" and do("undrop", who=4) == "old" and state.id == "k2" and len(state.people) == 3)
    fresh([f"n{i}" for i in range(12)]); do("drop", who=5); do("name", name="new")
    check("no room for it any more: told so", do("undrop", who=5) == "full" and len(state.people) == 12)
    fresh(["a"])
    for i in range(1, 31): part(i, "f", "d1")
    do("seen", id=state.id); was, days = state, past
    check("a finished one that was put away comes back whole with its day, and that day is not counted twice", do("stop", id=was.id) == "ok" and past == DAY and do("unstop", id=was.id) == "ok" and same(state, was) and state.seen and past == days == "", past)
    do("stop", id=was.id)
    check("what can come back is said only while it can: the ended khatma", ask("back") == was.id + "\t")
    ask("set", b64("1|x9|||1|0|1|0||" + ",".join(["f"] * 30)), b64(""), "keep")
    check("a copy that was restored put another khatma there: the ended one does not come over it", do("unstop", id=was.id) == "old" and state.id == "x9" and ask("back") == "\t")
    fresh(["أ/ب~ج", "ب"]); do("drop", who=1); name = ask("back")
    do("undrop", who=1)
    check("… and the name, with the text's own signs in it", name == "\t1:" + b64("أ/ب~ج") and ask("back") == "\t" and un(ask("clean", b64("أ/ب~ج"))) == "أ/ب~ج" and len(state.people) == 2, name)
    for t in ("x", "/", "//", "k|/77~", "1|k|/77~1|", was.text + "/77~" + was.text):
        ask("gone", b64(t))
        check(f"a broken note of what went away harms nothing: {t[:12]}", do("undrop", who=77) == "old" and ask("back").endswith("\t") and do("name", name="b") in ("ok", "full"))

    # ---- the goal
    fresh(["a"])
    check("a goal, and none again", do("goal", id=state.id, goal="r2027-03-09") == "ok" and state.goal == "r2027-03-09" and do("goal", id=state.id, goal="") == "ok" and state.goal == "")
    check("a goal that is none", [do("goal", id=state.id, goal=g) for g in ("x2027-03-09", "m2027-13-09", "soon", "m")] == ["bad"] * 4)
    do("goal", id=state.id, goal="m2026-12-31")
    check("it is said while it lies ahead, on its day too, and never after: nobody is late", [ask("ahead", d) for d in (DAY, "2026-12-31", "2027-01-01", "-")] == [str(ord("m")), str(ord("m")), "0", str(ord("m"))])

    # ---- the end, and the ones before it
    fresh(["أبوي", "نورة"])
    do("share", id=state.id)
    for i in range(1, 30): part(i, state.parts[i - 1], "d" + state.parts[i - 1][1:])
    check("twenty nine are not thirty", state.on == "" and do("seen", id=state.id) == "same")
    part(30, state.parts[29], "d" + state.parts[29][1:])
    check("the thirtieth part ends it, with its day", state.on == DAY and not state.seen)
    check("its full page is seen once", do("seen", id=state.id) == "ok" and state.seen and do("seen", id=state.id) == "same")
    part(30, "d2", "t2")
    check("a wrong last press goes back, and it goes on", state.on == "" and not state.seen)
    part(30, "t2", "d2", day="2026-12-25")
    check("and ends again, once more to be seen", state.on == "2026-12-25" and not state.seen)
    check("one press starts a new one: the names stay, the day goes to the ones before", do("start", fresh="k9") == "ok" and state.id == "k9" and state.parts == ["f"] * 30 and len(state.people) == 2 and past == "2026-12-25" and state.on == "")
    check("the same number twice (a clock put back) is still a new khatma", True if all(part(i, "f", "d1") == "ok" for i in range(1, 31)) and do("start", fresh="k9") == "ok" and state.id != "k9" and past == "2026-12-25," + DAY else False, (state.id, past))
    check("ending one before its end leaves no trace but the names", part(3, "f", "t1") == "ok" and do("stop", id=state.id) == "ok" and state.id == "" and state.parts == ["f"] * 30 and past == "2026-12-25," + DAY and len(state.people) == 2)
    check("a phone left open on it is told", do("part", id="k9a", part=3, was="f", to="t1") == "old")
    check("names can be written before a khatma", do("name", name="سارة") == "ok" and len(state.people) == 3)
    do("start", fresh="w")
    for i in range(1, 31): part(i, "f", "d0", day="1970-01-01")
    check("a TV whose clock is not right still ends it, with no day", state.on == "-" and do("stop", id="w") == "ok" and past.endswith(",-"), (state.on, past))
    ask("set", b64(""), b64(",".join(["2026-01-01"] * 200)))
    do("start", fresh="z")
    for i in range(1, 31): part(i, "f", "d0")
    do("start", fresh="y")
    check("the days of the last two hundred, no more", past.count(",") == 199 and past.endswith(DAY))

    # ---- what is kept
    fresh(names)
    do("share", id=state.id)
    for i in range(1, 30): part(i, state.parts[i - 1], "d" + state.parts[i - 1][1:])
    check("the longest text fits the backup's 4000 letters", len(state.text) < 2000, len(state.text))
    good = state.text
    broken = ["", "x", "1|k|", good.replace("|", ""), good + "|", good[:-3], "2" + good[1:], good.replace("d1.", "d99999999999."), "1|K!|||0|0|1|0||" + ",".join(["f"] * 30), "1|k|2026-99-99|q|x|x|x|x|:,,9,0:a,3:|" + ",".join(["z", "t", "d", "t9.9", "d9.9"] * 6)]
    ok = 0
    for t in broken:
        ask("set", b64(t), b64("a,2026-01-01,,2026-13-01,-"))
        s = S(un(ask("read")))
        ok += len(s.parts) == 30 and do("start", fresh="n") in ("ok", "same") and past == "2026-01-01,-"
    check("a text that is broken anywhere is read as far as it is one, and a khatma can always be started", ok == len(broken), ok)

    # ---- the card's words
    fresh(["أبوي", "نورة", "سارة", "نورة"])
    part(12, "f", "t1"); part(13, "f", "t2"); part(12, "t1", "d1"); part(20, "f", "t3"); part(18, "f", "t3"); part(25, "f", "t4")
    do("goal", id=state.id, goal="r2027-03-09")
    check("the card: who read last, then who has one now, the newest first, each person once, three at most", un(ask("card")) == "1;r2027-03-09;;أبوي~1~12~d,نورة~2~25~t,سارة~1~18~t;1", un(ask("card")))
    fresh(["a,b;c~d"]); part(1, "f", "d1"); part(2, "f", "d0")
    check("a name with the card's own signs does not break it, a part with no name says none", un(ask("card")) == "2;;;a%2Cb%3Bc%7Ed~1~1~d;3", un(ask("card")))
    for i in range(3, 31): part(i, "f", "d0")
    check("a finished khatma: its day, nobody's name, and that its end was not seen yet", un(ask("card")) == f"30;;{DAY};!", un(ask("card")))
    do("seen", id=state.id)
    check("its end seen: only the day", un(ask("card")) == f"30;;{DAY};", un(ask("card")))

    # ---- where each part begins
    b = [tuple(map(int, x.split(":"))) for x in ask("begins").split()]
    check("thirty beginnings, each after the one before", len(b) == 30 and b == sorted(set(b)) and b[0] == (1, 1) and b[14] == (17, 1) and b[29] == (78, 1), b)
    p.stdin.close()
    p.wait()
print("khatma rule:", "FAILED" if failed else "all good")
sys.exit(1 if failed else 0)
