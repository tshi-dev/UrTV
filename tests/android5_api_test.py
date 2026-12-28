#!/usr/bin/env python3
"""R-1260: the screensaver app (android/app) installs from Android 5 (minSdk 21), and the games, the reminders, the clubs and the towns called parts of Java
that came with Android 7 (List.sort, removeIf, getOrDefault, Comparator.comparing, java.util.function ...). The build does not mind: the page closes on
the TV, with NoSuchMethodError or NoClassDefFoundError. Two checks:
 1. always: no source of the app names one of these calls (a plain reading, no tools needed);
 2. with javac and the Android SDK (its platforms/android-34/data/api-versions.xml): the whole module is compiled and EVERY class, method and field it
    asks for is looked up. Newer than minSdk: a java.* one is refused, an android.* one must stand behind a Build.VERSION check.
What D8 itself writes into the app for older systems (String.join and its like) is allowed by name. Run: python3 tests/android5_api_test.py"""
import os, re, shutil, struct, subprocess, sys, tempfile
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SRC = ROOT / "android/app/src/main/java"
MIN = int(re.search(r"minSdk\s+(\d+)", (ROOT / "android/app/build.gradle").read_text(encoding="utf-8")).group(1))
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok


# ---- 1. by reading
NEVER = re.compile(r"\.(?:removeIf|getOrDefault|computeIfAbsent|computeIfPresent|thenComparing\w*|stream|parallelStream|spliterator|replaceAll\(\s*\w+\s*->"
                   r"|forEach|ifPresent)\(|\bComparator\s*\.\s*(?:<[^>]*>\s*)?(?:comparing|naturalOrder|reverseOrder|nulls)|Map\.Entry\.comparing|java\.util\.(?:function|stream|Optional)\b"
                   r"|java\.time\b|\.putIfAbsent\(")


def code_of(text):
    """the source without its comments and strings, line by line as it was"""
    def blank(m):
        s = m.group(0)
        return re.sub(r"[^\n]", " ", s) if s[0] == "/" else '""' + " " * (len(s) - 2)
    return re.sub(r'/\*.*?\*/|//[^\n]*|"(?:\\.|[^"\\\n])*"|\'(?:\\.|[^\'\\\n])+\'', blank, text, flags=re.S)


SORT = re.compile(r"(\b[\w.]+)\s*\.\s*sort\(")
hits = []
for f in sorted(SRC.rglob("*.java")):
    for i, line in enumerate(code_of(f.read_text(encoding="utf-8")).split("\n"), 1):
        if NEVER.search(line) or any(m.group(1).split(".")[-1] not in ("Collections", "Arrays") for m in SORT.finditer(line)):
            hits.append(f"{f.relative_to(SRC)}:{i}")
check("no source of the app calls what came to Java with Android 7", not hits, hits)

# ---- 2. by the compiled classes
sdk = next((Path(p) for p in (os.environ.get("ANDROID_HOME"), os.environ.get("ANDROID_SDK_ROOT")) if p and (Path(p) / "platforms/android-34/data/api-versions.xml").is_file()), None)
if not sdk or not shutil.which("javac"):
    print("SKIP the compiled look: no javac or no Android SDK 34 on this machine")
    sys.exit(1 if failed else 0)

API = {}
for c in ET.parse(sdk / "platforms/android-34/data/api-versions.xml").getroot().iter("class"):
    a = int(c.get("since", "1").split(".")[0])
    API[c.get("name")] = (a, [(x.get("name"), int(x.get("since", str(a)))) for x in c if x.tag in ("extends", "implements")],
                          {x.get("name"): int(x.get("since", str(a)).split(".")[0]) for x in c if x.tag in ("method", "field")})


def since(cls, member, seen=()):
    """the first Android whose `cls` has `member`, in itself or in what it comes from; None: not one of Android's"""
    if cls not in API or cls in seen: return None
    a, ups, own = API[cls]
    found = [max(a, own[member])] if member in own else []
    for up, s in ups:
        x = since(up, member, seen + (cls,))
        if x is not None: found.append(max(a, s, x))
    return min(found) if found else None


def pool(data):
    n = struct.unpack(">H", data[8:10])[0]; at = 10; out = [None] * n; i = 1
    while i < n:
        t = data[at]
        if t == 1:
            k = struct.unpack(">H", data[at + 1:at + 3])[0]; out[i] = (1, data[at + 3:at + 3 + k].decode("utf-8", "replace")); at += 3 + k
        elif t in (3, 4): at += 5
        elif t in (5, 6): at += 9; i += 1
        elif t in (7, 8, 16, 19, 20): out[i] = (t, struct.unpack(">H", data[at + 1:at + 3])[0]); at += 3
        elif t in (9, 10, 11, 12, 17, 18): out[i] = (t,) + struct.unpack(">HH", data[at + 1:at + 5]); at += 5
        elif t == 15: at += 4
        else: raise ValueError(f"tag {t}")
        i += 1
    return out


def wanted(data):
    p = pool(data); s = lambda i: p[i][1]
    for e in p:
        if not e: continue
        if e[0] == 7: yield s(e[1]).lstrip("[").removeprefix("L").rstrip(";"), None
        elif e[0] in (9, 10, 11):
            nt = p[e[2]]
            yield s(p[e[1]][1]), s(nt[1]) + ("" if e[0] == 9 else s(nt[2]))
        elif e[0] == 12:
            for c in re.findall(r"L([^;]+);", s(e[2])): yield c, None


# D8 writes these into the app itself (looked up in the dex d8 makes at minSdk 21)
D8 = {("java/lang/String", "join(Ljava/lang/CharSequence;[Ljava/lang/CharSequence;)Ljava/lang/String;"), ("java/lang/String", "join(Ljava/lang/CharSequence;Ljava/lang/Iterable;)Ljava/lang/String;"),
      ("java/lang/Math", "floorMod(II)I"), ("java/lang/Math", "floorDiv(JJ)J")}
CAUGHT = {("javax/net/ssl/SSLParameters", "setEndpointIdentificationAlgorithm(Ljava/lang/String;)V")}   # Net.tls: asked for in a try that catches LinkageError, the older Androids have the check after it
LAMBDA = ("java/lang/invoke/",)   # the lambdas themselves: D8 turns them into classes
with tempfile.TemporaryDirectory() as w:
    w = Path(w); names = {}
    for f in SRC.rglob("*.java"):
        for t, n in re.findall(r"\bR\.(\w+)\.(\w+)", f.read_text(encoding="utf-8")): names.setdefault(t, set()).add(n)
    stub = w / "stub"; stub.mkdir(); k = 0; r = ["package sa.urtv.screensaver; public final class R {"]
    for t, ns in sorted(names.items()):
        r.append(f"public static final class {t} {{" + " ".join(f"public static final int {n} = {0x7f000000 + i};" for i, n in enumerate(sorted(ns))) + "}")
    (stub / "R.java").write_text("\n".join(r + ["}"]))
    (stub / "BuildConfig.java").write_text('package sa.urtv.screensaver; public final class BuildConfig { public static final String VERSION_NAME="x", MARKETING="4", BRANCH="master", PIN_RECOVERY="", APPLICATION_ID="sa.urtv.screensaver"; public static final int VERSION_CODE=1; public static final boolean DEBUG=false; }')
    out = w / "out"; out.mkdir()
    res = subprocess.run(["javac", "-encoding", "UTF-8", "-proc:none", "-nowarn", "-source", "8", "-target", "8", "-bootclasspath", f"{sdk}/platforms/android-34/android.jar:{sdk}/platforms/android-34/core-for-system-modules.jar", "-d", str(out)]
                         + [str(p) for p in SRC.rglob("*.java")] + [str(stub / "R.java"), str(stub / "BuildConfig.java")], capture_output=True, text=True)
    check("the app compiles", res.returncode == 0, "\n".join(x for x in res.stderr.split("\n") if "error:" in x)[:3000])
    if res.returncode: sys.exit(1)
    java, droid = {}, {}
    for f in out.rglob("*.class"):
        src = f.relative_to(out).as_posix()[:-6].split("$")[0] + ".java"
        for cls, member in set(wanted(f.read_bytes())):
            if cls.startswith(LAMBDA) or (cls, member) in D8 | CAUGHT: continue
            a = since(cls, member) if member else (API[cls][0] if cls in API else None)
            if a and a > MIN: (java if cls.startswith(("java/", "javax/")) else droid).setdefault(f"{cls}.{member or ''} ({a})", set()).add(src)
    check(f"nothing of Java that is newer than Android {MIN} is asked for", not java, "\n   " + "\n   ".join(f"{k}: {', '.join(sorted(v))}" for k, v in sorted(java.items())))
    bare = []   # a call of a newer Android: the words SDK_INT (or @TargetApi: the system itself calls it) on its line or in the 12 before it. A class alone (a field, an import) is fine.
    for k, v in sorted(droid.items()):
        cls, rest = k.split(".", 1); name = rest.split("(")[0].strip()
        if name in ("", "build"): continue   # build(): its Builder is asked about already
        word = cls.split("/")[-1].replace("$", ".") if name == "<init>" else name
        for f in sorted(v):
            lines = code_of((SRC / f).read_text(encoding="utf-8")).split("\n")
            for i, line in enumerate(lines):
                if re.search(rf"(?:\.|new |\b){re.escape(word)}\s*\(", line) and not re.search(r"SDK_INT|@TargetApi", "\n".join(lines[max(0, i - 12):i + 1])): bare.append(f"{f}:{i + 1} {k}")
    check(f"nothing of Android newer than {MIN} is called without asking which Android this is", not bare, "\n   " + "\n   ".join(bare))
sys.exit(1 if failed else 0)
