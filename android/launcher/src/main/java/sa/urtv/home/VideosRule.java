package sa.urtv.home;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * R-1890 «مقترحات»: what a line of videos-v1.json must be, and which six stand on the page. The list is written by hand in urtv-data (content/); nothing about who watches what is kept
 * but the ids this TV has already shown. No Android in here: tests/VideosRun.java runs it.
 */
final class VideosRule {
    private VideosRule() { }

    static final int MAX = 500, SHOWN = 6, OF_ONE_CHANNEL = 2, BYTES = 192 * 1024;

    static final class Video {
        final String id, title, english, kind, channel;
        final int minutes, age, weight;
        Video(String id, String title, String english, int minutes, String kind, String channel, int age, int weight) {
            this.id = id; this.title = title; this.english = english; this.minutes = minutes; this.kind = kind; this.channel = channel; this.age = age; this.weight = weight;
        }
    }

    /** the lines that keep every rule, the first of two with one id, at most MAX; a file that says "off" has none. Never null */
    static List<Video> read(Object file) {
        List<Video> out = new ArrayList<>();
        if (!(file instanceof Map) || off(file)) return out;
        Object lines = ((Map<?, ?>) file).get("videos");
        if (!(lines instanceof List)) return out;
        Set<String> ids = new HashSet<>();
        for (Object o : (List<?>) lines) {
            Video v = o instanceof Map ? line((Map<?, ?>) o) : null;
            if (v != null && ids.add(v.id)) out.add(v);
            if (out.size() == MAX) break;
        }
        return out;
    }

    /** {"off": true}: every TV puts the page away. An empty list is taken for a mistake and does not */
    static boolean off(Object file) { return file instanceof Map && Boolean.TRUE.equals(((Map<?, ?>) file).get("off")); }

    /** may this file take the place of the kept one: something of it can be shown, or it says off; one from the slower copy (DataHost.DOOR) never goes back to an earlier rev */
    static boolean good(Object file, Object kept, boolean copy) {
        if (!off(file) && read(file).isEmpty()) return false;
        return !copy || kept == null || number(((Map<?, ?>) file).get("rev"), 0, Integer.MAX_VALUE, 0) >= number(((Map<?, ?>) kept).get("rev"), 0, Integer.MAX_VALUE, 0);
    }

    /** what a video needs from the TV beside being opened ("mute": silence at its known moments). This version knows no such word, so whatever names one is left out whole */
    private static boolean able(Object needs) { return needs == null || needs instanceof List && ((List<?>) needs).isEmpty(); }

    private static Video line(Map<?, ?> m) {
        if (!able(m.get("needs"))) return null;
        String id = word(m.get("id"), "[A-Za-z0-9_-]{11}"), kind = word(m.get("kind"), "[a-z]{2,16}"), title = title(m.get("title")), age = age(m.get("age"));
        int minutes = number(m.get("minutes"), 1, 600, -1), weight = m.get("weight") == null ? 1 : number(m.get("weight"), 1, 10, -1);
        String channel = m.get("ch") == null ? "" : word(m.get("ch"), "[a-z0-9]{1,12}");
        if (id == null || kind == null || title == null || age == null || minutes < 0 || weight < 0 || channel == null || word(m.get("checked"), "20\\d\\d-[01]\\d-[0-3]\\d") == null) return null;
        String en = title(m.get("title_en"));
        return new Video(id, title, en == null ? title : en, minutes, kind, channel, Integer.parseInt(age), weight);
    }

    private static String word(Object o, String shape) { return o instanceof String && ((String) o).matches(shape) ? (String) o : null; }

    private static String age(Object o) {
        String s = o instanceof Double ? String.valueOf(((Double) o).intValue()) : String.valueOf(o);
        return s.equals("8") || s.equals("13") ? s : null;
    }

    /** as it stands on the screen: one line, no quote marks (docs/STYLE-AR.md) */
    private static String title(Object o) {
        if (!(o instanceof String)) return null;
        String s = ((String) o).replaceAll("[\\u00ab\\u00bb\\u201c\\u201d\"]", "").replaceAll("[\\p{Cntrl}\\s]+", " ").trim();
        return s.isEmpty() || s.length() > 48 ? null : s;
    }

    private static int number(Object o, int from, int to, int none) {
        if (!(o instanceof Double)) return none;
        double d = (Double) o;
        return d == Math.rint(d) && d >= from && d <= to ? (int) d : none;
    }

    /** what may be shown now: with children, only what is for eight and up */
    static List<Video> allowed(List<Video> all, boolean children) {
        List<Video> out = new ArrayList<>();
        for (Video v : all) if (!children || v.age <= 8) out.add(v);
        return out;
    }

    /**
     * the page: by weight, the kinds mixed, at most two of one channel. First of those not shown yet; only when they cannot fill it, of the ones shown longest ago ({@code seen}: the oldest first).
     * Fewer than six there: those.
     */
    static List<Video> pick(List<Video> may, List<String> seen, Random by) {
        List<Video> fresh = new ArrayList<>(), page = new ArrayList<>();
        Map<String, Video> old = new HashMap<>();
        for (Video v : may) if (seen.contains(v.id)) old.put(v.id, v); else fresh.add(v);
        while (page.size() < SHOWN) {
            Video v = one(fresh, page, by);
            if (v == null) break;
            fresh.remove(v);
            page.add(v);
        }
        for (String id : seen) if (page.size() < SHOWN && old.containsKey(id) && fits(old.get(id), page)) page.add(old.remove(id));
        return page;
    }

    private static boolean fits(Video v, List<Video> page) {
        int n = 0;
        for (Video p : page) if (!v.channel.isEmpty() && v.channel.equals(p.channel)) n++;
        return n < OF_ONE_CHANNEL;
    }

    private static Video one(List<Video> from, List<Video> page, Random by) {
        Map<String, Integer> kinds = new HashMap<>();
        for (Video p : page) kinds.put(p.kind, count(kinds, p.kind) + 1);
        int least = Integer.MAX_VALUE, sum = 0;
        for (Video v : from) if (fits(v, page)) least = Math.min(least, count(kinds, v.kind));
        for (Video v : from) if (fits(v, page) && count(kinds, v.kind) == least) sum += v.weight;
        if (sum == 0) return null;
        int at = by.nextInt(sum);
        for (Video v : from) if (fits(v, page) && count(kinds, v.kind) == least && (at -= v.weight) < 0) return v;
        return null;
    }

    private static int count(Map<String, Integer> kinds, String k) { Integer n = kinds.get(k); return n == null ? 0 : n; }

    /** what this TV has shown once this page was: the oldest first, only what is still in the list ({@code all}); when none is left unseen of what may be shown, it begins anew with this page */
    static List<String> after(List<Video> all, List<Video> may, List<String> seen, List<Video> page) {
        Set<String> there = new HashSet<>();
        List<String> now = new ArrayList<>(), out = new ArrayList<>();
        for (Video v : all) there.add(v.id);
        for (Video v : page) now.add(v.id);
        for (String id : seen) if (there.contains(id) && !now.contains(id) && !out.contains(id)) out.add(id);
        out.addAll(now);
        for (Video v : may) if (!out.contains(v.id)) return out;
        for (Video v : may) if (!now.contains(v.id)) out.remove(v.id);
        return out;
    }

    /** the app that opens it: the TV's YouTube, else the one the person gave the YouTube button; null: neither is there */
    static String app(Iterable<String> youtube, String chosen, java.util.function.Predicate<String> here) {
        for (String p : youtube) if (here.test(p)) return p;
        return KeyApps.chosen(chosen) && here.test(chosen) ? chosen : null;
    }
}
