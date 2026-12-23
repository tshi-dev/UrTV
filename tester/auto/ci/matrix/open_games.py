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
print(len(set(acts)), "screens open for the test")
