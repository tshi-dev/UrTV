package sa.urtv.screensaver;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** tests/page_parts_test.py: a page and its parts as the updater brings them (PageParts), from a branch that is a map and into a folder. args: dist/ of this checkout. */
public final class PagePartsRun {
    static int failed;
    static void check(String name, boolean ok, Object got) { System.out.println((ok ? "PASS " : "FAIL ") + name + (ok ? "" : "  -> " + got)); if (!ok) failed++; }
    static byte[] b(String s) { return s.getBytes(StandardCharsets.UTF_8); }
    static final String OLD = "20261224170805", NEW = "20261230120000";

    static String page(String stamp, String... parts) {
        StringBuilder s = new StringBuilder("<html><meta name=\"urtv-build\" content=\"" + stamp + "\"><script>");
        for (String p : parts) s.append("loadPart('").append(p).append("',()=>{});");
        return s + "function loadPart(part,then){}</script></html>";
    }
    static byte[] js(String part, String stamp) { return b("const X='" + part.toUpperCase(java.util.Locale.ROOT) + "_BUILD:" + stamp + ":';"); }

    /** the branch: what is not in it is a 404; {@code down} answers nothing */
    static final class Branch implements PageParts.Source {
        final Map<String, byte[]> files = new LinkedHashMap<>();
        final List<String> asked = new ArrayList<>();
        String down = "";
        Branch with(String... f) { for (String x : f) files.put(x, js(x.replaceAll("(-en)?\\.js", ""), NEW)); return this; }
        @Override public byte[] get(String f) throws IOException { asked.add(f); if (f.equals(down)) throw new IOException("timeout"); return files.get(f); }
    }

    static String has(File dir) throws IOException {
        StringBuilder s = new StringBuilder();
        File[] all = dir.listFiles();
        Arrays.sort(all);
        for (File f : all) s.append(f.getName()).append(':').append(f.isDirectory() ? "dir" : new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8).contains(NEW) ? "new" : "old").append(' ');
        return s.toString().trim();
    }

    /** a TV that has yesterday's page and its parts */
    static File tv() throws IOException {
        File dir = Files.createTempDirectory("web").toFile();
        Files.write(new File(dir, "tv.html").toPath(), b(page(OLD, "iftar", "eid", "sports")));
        for (String p : new String[] {"iftar", "eid", "sports"}) Files.write(new File(dir, p + ".js").toPath(), js(p, OLD));
        return dir;
    }
    static boolean take(File dir, String page, boolean en, Branch from) {
        Map<String, byte[]> parts = PageParts.bring(page, en, from);
        return parts != null && PageParts.keep(new File(dir, en ? "tv-en.html" : "tv.html"), b(page), parts);
    }

    public static void main(String[] a) throws Exception {
        String now = page(NEW, "iftar", "eid", "sports");
        File dir = tv();
        Branch all = new Branch().with("iftar.js", "eid.js", "sports.js");
        check("the page comes with every part it asks for, and they lie beside it", take(dir, now, false, all) && has(dir).equals("eid.js:new iftar.js:new sports.js:new tv.html:new"), has(dir));
        check("a page that is whole asks the network for nothing more", PageParts.whole(new File(dir, "tv.html"), false), has(dir));

        dir = tv();
        Branch cut = new Branch().with("iftar.js", "eid.js", "sports.js");
        cut.down = "sports.js";
        check("one part did not arrive: the page is not taken, the old one stays whole", !take(dir, now, false, cut) && has(dir).equals("eid.js:old iftar.js:old sports.js:old tv.html:old"), has(dir));

        Branch late = new Branch().with("iftar.js", "eid.js", "sports.js");
        late.files.put("eid.js", js("eid", OLD));
        check("one part is still the build before (a CDN serves old ones for minutes): the same", !take(dir, now, false, late) && has(dir).equals("eid.js:old iftar.js:old sports.js:old tv.html:old"), has(dir));

        Branch less = new Branch().with("sports.js");
        check("an older branch that has no such part (404): the page goes on without it", take(dir, now, false, less) && has(dir).equals("eid.js:old iftar.js:old sports.js:new tv.html:new"), has(dir));
        check("... and it is not called whole, so the next check looks once more", !PageParts.whole(new File(dir, "tv.html"), false), "");

        dir = tv();
        Branch none = new Branch();
        check("a page from before there were parts: nothing is asked for, it is taken as it was", take(dir, page(NEW), false, none) && none.asked.isEmpty() && has(dir).endsWith("tv.html:new"), none.asked);

        Branch en = new Branch().with("iftar-en.js", "eid-en.js", "sports-en.js");
        check("the English page has its own parts, and the Arabic ones stay", take(dir, now, true, en) && en.asked.equals(Arrays.asList("iftar-en.js", "eid-en.js", "sports-en.js")) && has(dir).contains("eid-en.js:new eid.js:old"), en.asked + " " + has(dir));

        dir = tv();
        new File(dir, "sports.js.tmp").mkdir();   // it cannot be written
        check("no room to keep a part: nothing is changed", !take(dir, now, false, all) && has(dir).equals("eid.js:old iftar.js:old sports.js:old sports.js.tmp:dir tv.html:old"), has(dir));

        Branch odd = new Branch();
        PageParts.bring(page(NEW, "../x", "a/b", "EID", "e", "eid", "eid"), false, odd);
        check("only a plain short name is asked for, and once", odd.asked.equals(Arrays.asList("eid.js")), odd.asked);
        check("what the home may ask for by name", PageParts.file("eid.js") && PageParts.file("sports-en.js") && !PageParts.file("tv.html") && !PageParts.file("../eid.js") && !PageParts.file("eid.js/x") && !PageParts.file("shared_prefs") && !PageParts.file(null), "");

        for (boolean e : new boolean[] {false, true}) {   // the real ones of this checkout
            File d = new File(a[0]);
            String real = new String(Files.readAllBytes(new File(d, e ? "tv-en.html" : "tv.html").toPath()), StandardCharsets.UTF_8);
            Map<String, byte[]> got = PageParts.bring(real, e, f -> new File(d, f).isFile() ? Files.readAllBytes(new File(d, f).toPath()) : null);
            String x = e ? "-en.js" : ".js";
            check("this checkout's " + (e ? "English" : "Arabic") + " page: its four parts, all of its own build", got != null && got.keySet().equals(new java.util.HashSet<>(Arrays.asList("iftar" + x, "school" + x, "eid" + x, "sports" + x))), got == null ? null : got.keySet());
        }
        System.out.println(failed == 0 ? "ALL PASS" : "FAILED " + failed);
    }
}
