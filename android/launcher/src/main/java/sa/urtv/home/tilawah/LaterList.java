package sa.urtv.home.tilawah;

import java.util.ArrayList;
import java.util.List;

/**
 * «لوقت لاحق»: the recitations a person put aside, in the order they were put: "r:<reciter>:<surah>" (a surah of the catalogue) or "a:<id>" (a recording of
 * their own, AudioStore). At most MAX, none twice. One line of text in the preferences. No Android in it (tests/AdhanPhoneRun.java runs it).
 */
final class LaterList {
    private LaterList() { }

    static final int MAX = 20;

    static boolean valid(String item) {
        if (item == null) return false;
        if (item.matches("a:[1-9][0-9]{0,5}")) return true;
        if (!item.matches("r:[A-Za-z0-9_-]{1,40}:[1-9][0-9]{0,2}")) return false;
        return surah(item) <= 114;
    }

    static int file(String item) { return item != null && item.startsWith("a:") && valid(item) ? Integer.parseInt(item.substring(2)) : -1; }
    static String reciter(String item) { return item.startsWith("r:") ? item.split(":")[1] : ""; }
    static int surah(String item) { return item.startsWith("r:") ? Integer.parseInt(item.split(":")[2]) : 0; }

    /** what is kept: what does not read is left out, never a crash */
    static List<String> parse(String text) {
        List<String> out = new ArrayList<>();
        if (text == null) return out;
        for (String i : text.split("\\|")) if (valid(i) && !out.contains(i) && out.size() < MAX) out.add(i);
        return out;
    }

    static String text(List<String> items) {
        StringBuilder b = new StringBuilder();
        for (String i : items) b.append(b.length() == 0 ? "" : "|").append(i);
        return b.toString();
    }

    /** a phone's whole list: every item reads, none twice, not more than MAX; "" is an empty list */
    static boolean whole(String text) {
        if (text == null) return false;
        if (text.isEmpty()) return true;
        return parse(text).size() == text.split("\\|", -1).length;
    }

    /** put at the end; the same list when it is there already or there is no room */
    static String add(String text, String item) {
        List<String> l = parse(text);
        if (valid(item) && !l.contains(item) && l.size() < MAX) l.add(item);
        return text(l);
    }

    static String without(String text, String item) {
        List<String> l = parse(text);
        l.remove(item);
        return text(l);
    }

    /** the first one, null when there is none */
    static String first(String text) { List<String> l = parse(text); return l.isEmpty() ? null : l.get(0); }
}
