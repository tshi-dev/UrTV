package sa.urtv.screensaver;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The parts of the page's code in files of their own beside it (src/template.html's loadPart: sports.js, eid.js, iftar.js, and -en.js for the English page). Each carries the build
 * stamp of its page, and the page runs only the one of its own build: so a page that was downloaded brings its parts with it, or it is not taken (R-820). The same file in both apps
 * but for its package; plain Java: tests/PagePartsRun.java runs it.
 */
final class PageParts {
    private static final Pattern ASKED = Pattern.compile("loadPart\\('([a-z]{2,12})'");
    /** the page's stamp is in its first bytes */
    private static final int HEAD = 8192;

    private PageParts() { }

    /** where the parts come from: the bytes, or null when there is no such file there; anything else is thrown */
    interface Source { byte[] get(String file) throws IOException; }

    /** the name of a part, and never a path */
    static boolean file(String name) { return name != null && name.matches("[a-z]{2,12}(-en)?\\.js"); }

    /** the files this page asks for, by its own words; none for a page from before there were any */
    private static List<String> asked(String page, boolean en) {
        List<String> out = new ArrayList<>();
        Matcher m = ASKED.matcher(page);
        while (m.find()) if (!out.contains(m.group(1) + (en ? "-en.js" : ".js"))) out.add(m.group(1) + (en ? "-en.js" : ".js"));
        return out;
    }

    private static String stamp(String page) { return PageStamp.of(page.substring(0, Math.min(page.length(), HEAD))); }

    /** a part of this very build */
    private static boolean of(byte[] js, String file, String stamp) {
        String part = file.substring(0, file.length() - (file.endsWith("-en.js") ? 6 : 3));
        return new String(js, StandardCharsets.UTF_8).contains(part.toUpperCase(Locale.ROOT) + "_BUILD:" + stamp + ":");
    }

    /**
     * All the parts the page asks for, by their names. Null when one of them did not arrive, or is another build's (a CDN serves old ones for minutes): the page is not taken then. A
     * part that is not there at all (an older branch) stops nothing: the page goes on without it.
     */
    static Map<String, byte[]> bring(String page, boolean en, Source from) {
        Map<String, byte[]> out = new LinkedHashMap<>();
        for (String f : asked(page, en)) {
            byte[] js;
            try { js = from.get(f); } catch (IOException e) { return null; }
            if (js == null) continue;
            if (!of(js, f, stamp(page))) return null;
            out.put(f, js);
        }
        return out;
    }

    /** a page that is there with every part it asks for beside it */
    static boolean whole(File page, boolean en) {
        String text = read(page);
        for (String f : asked(text, en)) if (!of(read(new File(page.getParentFile(), f)).getBytes(StandardCharsets.UTF_8), f, stamp(text))) return false;
        return true;
    }

    /** the page and its parts, written first and put in their places after: false when they could not be, and then nothing has changed */
    static boolean keep(File page, byte[] body, Map<String, byte[]> parts) {
        File dir = page.getParentFile(), tmp = new File(dir, "page.tmp");
        if (!write(dir, parts)) return false;
        try { write(tmp, body); } catch (IOException e) { drop(dir, parts); tmp.delete(); return false; }
        if (!tmp.renameTo(page)) { drop(dir, parts); tmp.delete(); return false; }
        place(dir, parts);   // cut here, the next check finds the page without them and asks again
        return true;
    }

    /** the parts alone, beside a page that is there */
    static boolean put(File dir, Map<String, byte[]> parts) { return write(dir, parts) && place(dir, parts); }

    private static boolean write(File dir, Map<String, byte[]> parts) {
        try {
            for (Map.Entry<String, byte[]> e : parts.entrySet()) write(new File(dir, e.getKey() + ".tmp"), e.getValue());
            return true;
        } catch (IOException e) { drop(dir, parts); return false; }   // no room: what is there stays
    }
    private static boolean place(File dir, Map<String, byte[]> parts) {
        boolean all = true;
        for (String f : parts.keySet()) all &= new File(dir, f + ".tmp").renameTo(new File(dir, f));
        return all;
    }
    private static void drop(File dir, Map<String, byte[]> parts) { for (String f : parts.keySet()) { File t = new File(dir, f + ".tmp"); if (t.isFile()) t.delete(); } }
    private static void write(File f, byte[] b) throws IOException {
        FileOutputStream out = new FileOutputStream(f);
        try { out.write(b); } finally { out.close(); }
    }

    /** "" when it is not there or cannot be read */
    static String read(File f) {
        try { return new String(all(new FileInputStream(f)), StandardCharsets.UTF_8); } catch (IOException e) { return ""; }
    }

    /** everything in a stream, closed here */
    static byte[] all(InputStream in) throws IOException {
        try {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
            return b.toByteArray();
        } finally { in.close(); }
    }
}
