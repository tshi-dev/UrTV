#!/usr/bin/env python3
"""R-1086, R-1087 (the owner, 26 Dec 2026: «everything customisable»): an app's own name and own picture, in every look and every kind of row, from one page
(OK held on the app, «الاسم والأيقونة»). The ground and size of the picture: tests/tile_art_test.py; the backup: tests/backup_test.py; the looks: tests/looks_keep_test.py.
Run: python3 tests/own_app_test.py"""
import shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok


def read(f): return (HOME / f).read_text(encoding="utf-8")


def part(s, a, b): return s[s.index(a):s.index(b, s.index(a) + len(a))]


main, art, page, names, store = (read(f) for f in ("MainActivity.java", "AppArt.java", "IconEditorActivity.java", "AppNames.java", "IconStore.java"))

# ---- the picture
own = part(main, "    private boolean ownArt(App a) {", "\n    }\n")
of = part(main, "    private App appOf(", "\n    }\n")
check("R-1086: the person's picture comes before the app's banner, our own drawing, a letter and couch-tv's face", 0 < of.index("if (ownArt(a)) return a;") < min(of.index(x) for x in ("OwnArt.is(", "loadBanner(", "monogramApp(", "faces.get(")))
check("no picture kept: nothing is read and nothing changes", own.index("if (at == 0) return false;") < own.index("artCache.get(") < own.index("IconStore.ready("))
check("it is made for the wide tile and, in a row of icons, the square; a new picture is a new one in the cache", "AppArt.own(this, own, w, w * 9 / 16)" in own and "AppArt.own(this, own, side, side)" in own
      and own.count('":" + at') == 2 and "a.composed = true;" in own and "a.iconComposed = square;" in own)
draw = part(art, "    static Drawable own(Context c, Bitmap pic, int w, int h) {", "\n    }\n")
check("never stretched: the picture is drawn with one side for its width and height, on its own ground to the tile's edges", "new android.graphics.RectF(x, y, x + how[1], y + how[1])" in draw and "b.eraseColor(how[0]);" in draw)
check("the lists (the favourites' and the family's, the phone's) show it too; the page itself still starts from the app's own", "return icon(c, pkg, label, size, light, true);" in art and "Bitmap theirs = own ? IconStore.ready(c, pkg) : null;" in art
      and "AppArt.icon(this, pkg, null, 256, light, false)" in page)
store = read("IconStore.java")
check("the screen's thread never reads a picture's file: they are in memory before the apps are drawn, and a new, restored or removed one changes there too", "BitmapFactory" not in part(store, "    static Bitmap ready(", "\n") and main.index("IconStore.warm(this);") < main.index("all = loadApps(wanted, gen);")
      and "IconStore.warm(app)" in read("HomeApp.java") and "ready(f);" in part(store, "    private static boolean keep(", "\n    }\n") and "READY.remove(" in part(store, "    static void clear(", "\n    }\n"))
check("the small home of the settings: the person's first", "Bitmap b = IconStore.read(c, p);" in read("HomeMini.java"))
save = part(page, "    private void save() {", "\n    }\n")
check("«حفظ» with nothing of the picture changed writes no picture: a new name never turns a banner into an icon", save.index("if (!touched) { finish(); return; }") < save.index("IconStore.write("))
check("...every change of the picture counts, the app's own picture back too", page.count("touched(); }") == 5 and page.count("touched();") >= 8 and "touched();" in part(page, "    private void original() {", "\n    }\n"))

# ---- the name
check("R-1087: the name is kept with the names the home already reads; empty is the app's usual one again", 'if (name.isEmpty()) m.remove(pkg); else m.put(pkg, name);' in names and "save(c, m);" in part(names, "    static boolean put(", "\n    }\n"))
ren = part(page, "    private void rename() {", "\n    }\n")
check("it is written in the wide box the other names have (Ask: its line, dark on white with the focus), the original one press away", "new Ask(this," in ren and "q.field(mine == null ? \"\" : mine, usual)" in ren and 'S.t("الاسم الأصلي"), () -> name("")' in ren)
ask = read("Ask.java")
check("...the line gets the focus's ink on the focus's ground after its own colours (R-1044)", ask.index("field.setTextColor(look.text);") < ask.index("GlassPaint.card(field, look"))
said = part(page, "    private boolean name(String s) {", "\n    }\n")
check("a name that cannot be kept leaves the box open and says why; a kept one is told to the home and the phone", said.index("return false;") < said.index("Dock.CHANGED") and "الاسم حتى %s حرفاً في سطر واحد" in said)
check("the screen reader hears it on the page", 'nameRow.setContentDescription(S.t("اسم التطبيق: %s", now));' in page)
check("«tvOS» says every app's name under its square, the person's own where they gave one (R-1494: no banner says it any more)", "isBanner && !((App) f.getTag()).named" not in main and "a.label = AppNames.label(this, ri, given);" in of)
check("a long name: whole on the screen under a tile at the edge, «…» in the grid", "Math.max(words, Math.min(hero.getWidth() - words, centre - h[0]))" in main
      and "label.setEllipsize(android.text.TextUtils.TruncateAt.END);" in part(main, "    private View tile(App app, boolean inDock) {", "    /** Explicit D-pad targets"))
check("R-1089: the name under a tile is placed from the screen's left, so it is right before it is laid out (Arabic, the first focus)", "hero.addView(zoomName, new FrameLayout.LayoutParams(-2, -2, Gravity.TOP));" in main)
check("a letter tile says the new name (its picture is kept by the name)", '"ml:" : "md:") + a.pkg + ":" + a.label;' in main)
# ---- the page itself
check("R-1118: the home's photo behind it under the veil every page has, at once when this process knows it", "GlassPaint.page(this, GlassSource.backdropKnown(), look, GlassSource.pageScrim(this, look))" in page
      and "float veil = GlassSource.pageScrim(this, pageLook);" in page and "GlassSource.scrim(" not in page)
check("...a button at rest is seen on a light page: a tint of ink, not white on white", "return look.light ? SeenVeil.row(look) : GlassStyle.lit(look.panel, look.line);" in page and page.count("rest()") == 3)
check("...and «تلقائي» is read while it has the focus: the focus's ink on its solid block", "setTextColor(has ? look.onFocus : look.text); g.setAlpha(has ? 0 : 255);" in page)
check("R-1119: all the colours on the screen (two lines of seven), no thin line at the side, «حفظ» and «إلغاء» under the rows and never scrolled away", "i += 7" in page and page.count("new HorizontalScrollView(") == 1
      and "scroll.setVerticalScrollBarEnabled(false);" in page and "side.addView(end, endP);" in page and "col.addView(end" not in page)
load = page[page.index("Bitmap kept = IconStore.read(this, pkg);"):page.index("private boolean moveKey(")]
check("R-1121: opened again, a change starts from the picture the person gave (drawn and saved from it), in the shape it has; not over one just chosen, nor over «الأيقونة الأصلية»",
      "if (kept != null && image == null && !own) {" in load and "if (made == 0) image = kept; else if (!touched) colour = made;" in load and "if (!touched) shape = was;" in load
      and load.index("image = kept;") < load.index("preview.setImageBitmap(kept); else render();") and page.count("image != null ? image : appIcon") == 2)
check("...the app's own icon on a colour of theirs is known by drawing it again, and starts from the icon, so another colour still works", "TileArt.same(px, pixels(GlassArt.render(ic, kept.getWidth(), on, was, false, 1f, 0, 0)))" in load)
glass = read("GlassSource.java")
one = part(glass, "    public static GlassStyle.Look look(Context c) {", "\n    }\n")
check("R-1122: a page being made has one look: the same answer for the whole turn, forgotten after it; the home itself always asks", "if (turnOf != c) {" in one and "postAtFrontOfQueue(() -> { turnOf = null; turnLook = null; })" in one
      and "c instanceof MainActivity" in one and one.rstrip().endswith("return turnLook;"))
back = part(page, "    private void original() {", "\n    }\n")
check("R-1123: a shape, colour, size or move after «الأيقونة الأصلية» is saved as it is shown", "touched = true; own = false; render();" in page and back.index("touched();") < back.index("own = true;"))
check("R-1123: the PIN's question and «علّم زر» say the person's name; the search finds an app by both its names", "AppNames.given(this).get(pkg);" in part(main, "    private String labelOf(", "\n    }\n")
      and "AppNames.given(c).get(target);" in part(read("Dock.java"), "static String taughtWhat(", "\n    }\n") and "it.folded += " in read("AllAppsActivity.java"))
check("R-1123: a picture from a backup is one of our sizes or it is refused (all are kept in memory)", "o.outWidth >= 48 && o.outWidth == o.outHeight && o.outWidth <= SIZE" in store)
html = (ROOT / "android/launcher/src/main/assets/phone/backup.html").read_text(encoding="utf-8")
check("R-1123 (privacy): the TV's page and the phone's say that the pictures chosen for the apps are in the file, and the other photos are not", all("والصور اللي اخترتها لها" in x and "ولا باقي صورك" in x and "ولا صورك" not in x for x in (read("BackupActivity.java"), html))
      and "the pictures you chose for them" in html and "none of your other photos" in html)
if not (shutil.which("javac") and shutil.which("java")):
    print("SKIP the names' rule: no javac here"); sys.exit(1 if failed else 0)
with tempfile.TemporaryDirectory() as tmp:
    (Path(tmp) / "R.java").write_text("""package sa.urtv.home; public class R { public static void main(String[] a) throws Exception { java.io.PrintStream o = new java.io.PrintStream(System.out, true, "UTF-8");
      for (String s : new String[] {" أفلام العائلة ", "Kids TV", "", "   ", "أ|ب", "سطر\\nثاني", "\\u202Eabc", new String(new char[30]).replace('\\0', 'س'), new String(new char[31]).replace('\\0', 'س')}) o.println("[" + InputNames.clean(s, 30) + "]"); } }""", encoding="utf-8")
    subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(HOME / "InputNames.java"), tmp + "/R.java"], check=True)
    r = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-cp", tmp, "sa.urtv.home.R"], check=True, capture_output=True).stdout.decode("utf-8").splitlines()
check("the names' rule: any letters, trimmed, up to 30; no bar, no second line, nothing invisible", r == ["[أفلام العائلة]", "[Kids TV]", "[]", "[]", "[null]", "[null]", "[null]", "[" + "س" * 30 + "]", "[null]"], r)
check("...30 is AppNames' own number, and a web address would keep all the names out of the backup", "MAX_LEN = 30" in names and 'InputNames.clean(raw, MAX_LEN);' in names and 'name.contains("://")) return false;' in names)
sys.exit(1 if failed else 0)
