#!/usr/bin/env python3
"""4.5 (the owner: «straightforward and easy, and any set in one place»): rows that do one job are one row of their section, and OK on it shows them alone
on a page of their own (SettingsHub.GROUPS). Nothing may be lost on the way: every row 4.4 had (tests/settings_44_rows.tsv, frozen) is still a row, by its
name or by the one it has now, the search finds it by the old name, a link to it lands on it, and Back from a group's page is the group's row, one step.
Needs javac for the JVM part.   Run: python3 tests/settings_groups_test.py"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok

st, hub = ((APP / f).read_text(encoding="utf-8") for f in ("SettingsActivity.java", "SettingsHub.java"))
table = lambda name: hub[hub.index(name + " = {"):hub.index("\n    };", hub.index(name + " = {"))]
rows = dict(re.findall(r'\{"([^"]+)", ([A-Z]+)\}', table("ROWS")))
groups = [re.findall(r'"([^"]*)"', g) for g in re.findall(r"\{([^{}]*)\}", table("GROUPS").split("{", 1)[1])]
order = [re.findall(r'(H \+ )?"([^"]+)"', o) for o in re.findall(r"\n        \{([^{}]*)\}", table("ORDER"))]
flat = [[("# " if h else "") + n for h, n in o] for o in order]
names = [g[0] for g in groups]
inside = [m for g in groups for m in g[2:]]
check("the groups are read, each with its plain line and two rows or more", len(groups) >= 3 and all(len(g) >= 4 and len(g[1]) > 8 for g in groups), groups)
check("a row is in one group only, and no group is inside another", len(set(inside)) == len(inside) and not set(inside) & set(names), inside)
check("a group and its rows are in one section", all(m in rows and rows[m] == rows.get(g[0]) for g in groups for m in g[2:]), [(g[0], m) for g in groups for m in g[2:] if rows.get(m) != rows.get(g[0])])
check("its rows stand right after it in the section's order", all(any(g[0] in o and o[o.index(g[0]) + 1:o.index(g[0]) + len(g) - 1] == g[2:] for o in flat) for g in groups),
      [g[0] for g in groups if not any(g[0] in o and o[o.index(g[0]) + 1:o.index(g[0]) + len(g) - 1] == g[2:] for o in flat)])
check("OK on a group's row opens its own page", all(re.search(r'row\("%s", [^\n]*openGroup\("%s"\)' % (re.escape(g), re.escape(g)), st) for g in names), [g for g in names if f'openGroup("{g}")' not in st])

fn = lambda sig: st[st.index(sig):].split("\n    }\n")[0]
back, render, row, op, arr = fn("public void onBackPressed()"), fn("    private void render() {"), fn("    private View row(String label, String value"), fn("    private void open(String category) {"), fn("    private void arrange() {")
check("Back on a group's page is the group's row in its section, before anything else Back does",
      "if (group != null && page == null) {" in back and back.index("forceWant = group;") < back.index("render();") < back.index("if (classic) {"))
check("a link, the search or the way back to a row inside a group opens the group on it; any other row closes the group; a section opens on itself",
      "if (forceWant != null) group = SettingsHub.groupOf(forceWant);" in render and "if (group != null && !SettingsHub.of(group, null).equals(screen)) group = null;" in render and "group = null;" in op
      and render.index("group = SettingsHub.groupOf(forceWant)") < render.index("final String want = forceWant"))
check("a group's page shows its rows and no other; the section shows the group's row and none of what is inside; the action of every row is kept for the search",
      "if (!java.util.Objects.equals(group, SettingsHub.groupOf(FocusKey.key(label)))) return offscreen();" in row and row.index("actions.put(") < row.index("Objects.equals(group"))
check("a group with no row on this TV is never an empty page", "if (group != null && rows().isEmpty()) { group = null; aimed = null; forceWant = null; render(); return; }" in render)
check("no heading of the section on a group's page", "if (group == null) for (String h : heads)" in arr)

rooms, hub = (APP / "ScreenRooms.java").read_text(encoding="utf-8"), (APP / "SettingsHub.java").read_text(encoding="utf-8")
check("R-1237: nothing of java.util.function in the settings' new pages (Android 5 and 6 do not have it)", "java.util.function" not in rooms and "java.util.function" not in hub)
check("R-1237: a link kept from before, to a row that went to another section, opens the section the row is in now", "SettingsHub.home(forceWant)" in st and "screen = hubAt = home;" in st)
check("R-1237: every search of the settings leaves out the stocks card's rows while there is no such card",
      st.count("Parts.withLocked(") == st.count("present(Parts.withLocked(SettingsHub.search(") == 3 and "stocksCard()" in fn("private List<String[]> present("))
check("R-1237: part of a row's old name still finds it", "if (f.old[i].contains(q) ||" in hub and "old[i] = fold(OLD_ROWS[i][0]);" in hub and "once.contains(r[0])) alias.add(hit);" in hub)   # R-1674: the old names are kept folded

check("R-1221: a page opened on a row keeps the focus there when a late answer builds the list again before the first key, and DOWN on the last row of a short page stays",
      "if (!keyed && aimed != null && forceWant == null && page == null) forceWant = aimed;" in st and "keyed = true; aimed = null;" in st and "lowRow != null && lowRow.isFocused()) {\n            scroll.arrowScroll(View.FOCUS_DOWN);\n            return true;" in st)

if not shutil.which("javac"):
    print("SKIP the rows of 4.4: no javac here")
    sys.exit(1 if failed else 0)
feed = ROOT / "tests/settings_44_rows.tsv"
was = dict(l.split("\t") for l in feed.read_text(encoding="utf-8").splitlines())
with tempfile.TemporaryDirectory() as tmp:
    subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(APP / "SettingsHub.java"), str(APP / "FocusKey.java"), str(ROOT / "tests/SettingsGroupsRun.java")], check=True)
    out = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-cp", tmp, "sa.urtv.screensaver.SettingsGroupsRun", str(feed)], check=True, capture_output=True).stdout.decode("utf-8")
got = [l.split("\t") for l in out.splitlines()]
MOVED = {"إعداد تلفزيوني": "apps"}   # a row that went to another section on purpose: its name in 4.4 and the section it is in now
check(f"every one of the {len(was)} rows of 4.4 is still a row, in its section", len(got) == len(was) == 194 and all(g[1] in rows and g[2] == MOVED.get(g[0], was[g[0]]) for g in got),
      [g for g in got if g[1] not in rows or g[2] != MOVED.get(g[0], was[g[0]])])
check("each has its place in the order", all(int(g[5]) > 0 or g[2] == "search" for g in got), [g[0] for g in got if int(g[5]) <= 0])
check("the search finds each by the name it had", all(g[4] == "true" or g[2] == "search" for g in got), [g[:2] for g in got if g[4] != "true"])
sys.exit(1 if failed else 0)
