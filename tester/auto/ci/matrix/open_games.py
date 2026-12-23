"""For the fake TVs' own build only: the screens s10_games opens become exported. Never run on a tree that is released (tests check the manifest)."""
import re

MAN = "android/app/src/main/AndroidManifest.xml"
REG = "android/app/src/main/java/sa/urtv/screensaver/GameRegistry.java"
acts = ["QuizGamesActivity"] + re.findall(r'new Game\("[\w-]+", "[^"]*", "[^"]*", "(\w+)"', open(REG, encoding="utf-8").read())
s = open(MAN, encoding="utf-8").read()
for a in dict.fromkeys(acts):
    s, n = re.subn(r'(android:name="\.%s"\s+android:exported=")false"' % a, r'\1true"', s)
    assert n == 1, (a, n)
open(MAN, "w", encoding="utf-8").write(s)
# and every page of both apps, for the photographs (s13_pages)
for m in (MAN, "android/launcher/src/main/AndroidManifest.xml"):
    t = open(m, encoding="utf-8").read()
    t, n = re.subn(r'(<activity\b[^>]*?android:exported=")false"', r'\1true"', t)
    open(m, "w", encoding="utf-8").write(t)
    print(n, "more pages open in", m)
print(len(set(acts)), "screens open for the test")
