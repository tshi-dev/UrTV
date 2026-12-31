package sa.urtv.home;

import java.nio.file.*;
import java.util.*;

/** videos_test.py runs this: VideosRule in all its cases, over the invented list tests/videos-v1.sample.json. Not part of the app. */
public class VideosRun {
    static void out(String name, boolean ok, Object why) { System.out.println((ok ? "PASS " : "FAIL ") + name + (ok ? "" : "  -> " + why)); }
    static Object json(String s) throws Exception { return MiniJson.parse(s); }
    static String line(String id, String more) { return "{\"id\":\"" + id + "\",\"title\":\"t\",\"minutes\":5,\"kind\":\"nature\",\"age\":8,\"checked\":\"2026-12-31\"" + more + "}"; }
    static String id(int n) { return String.format(Locale.ROOT, "TEST%07d", n); }
    static List<VideosRule.Video> list(String... lines) throws Exception { return VideosRule.read(json("{\"v\":1,\"videos\":[" + String.join(",", lines) + "]}")); }
    static String ids(List<VideosRule.Video> l) { StringBuilder s = new StringBuilder(); for (VideosRule.Video v : l) s.append(v.id).append(' '); return s.toString().trim(); }

    public static void main(String[] a) throws Exception {
        List<VideosRule.Video> all = VideosRule.read(json(new String(Files.readAllBytes(Paths.get(a[0])), "UTF-8")));
        out("the invented list is read whole", all.size() == 9 && all.get(0).title.equals("نافورة في حديقة هادية") && all.get(0).weight == 2 && all.get(2).age == 13, all.size());

        String good = line(id(1), "");
        String[][] bad = {{"a short id", good.replace("TEST0000001", "TEST")}, {"a strange sign in the id", good.replace("TEST0000001", "TEST000000/")}, {"no title", good.replace("\"title\":\"t\",", "")},
            {"a title that is too long", good.replace("\"t\"", "\"" + String.join("", Collections.nCopies(49, "x")) + "\"")}, {"minutes of 0", good.replace(":5,", ":0,")}, {"minutes as words", good.replace(":5,", ":\"5\",")},
            {"a kind with a space", good.replace("nature", "na ture")}, {"an age of 18", good.replace(":8,", ":18,")}, {"never checked", good.replace(",\"checked\":\"2026-12-31\"", "")},
            {"a weight of 99", line(id(1), ",\"weight\":99")}, {"a channel that is a sentence", line(id(1), ",\"ch\":\"My Channel\"")}, {"not an object", "7"}, {"null", "null"}};
        for (String[] b : bad) { List<VideosRule.Video> l = list(b[1], line(id(2), "")); out("a line with " + b[0] + " is left out, the next one stays", ids(l).equals(id(2)), ids(l)); }
        for (String n : new String[] {"[\"mute\"]", "[\"x\",\"mute\"]", "\"mute\"", "[7]", "true"}) out("one that needs " + n + " is left out whole", ids(list(line(id(1), ",\"needs\":" + n), line(id(2), ""))).equals(id(2)), "");
        out("needs nothing: as any other", list(line(id(1), ",\"needs\":[]")).size() == 1 && list(line(id(1), ",\"needs\":null")).size() == 1, "");
        out("only such videos in the list: as an empty one, the last good stays", !VideosRule.good(json("{\"videos\":[" + line(id(1), ",\"needs\":[\"mute\"]") + "]}"), null, false), "");
        out("fields nobody knows are passed over", list(line(id(1), ",\"later\":{\"x\":[1]}")).size() == 1, "");
        out("age as words or a number", list(line(id(1), "").replace(":8,", ":\"8\",")).get(0).age == 8 && list(good).get(0).age == 8, "");
        List<VideosRule.Video> twice = list(good, good.replace("\"t\"", "\"u\""));
        out("the second of two with one id is left out", twice.size() == 1 && twice.get(0).title.equals("t"), twice.size());
        out("quote marks do not reach the screen", list(good.replace("\"t\"", "\"«a» b\"")).get(0).title.equals("a b"), "");
        String[] many = new String[620];
        for (int i = 0; i < many.length; i++) many[i] = line(id(i), "");
        out("500 lines at most", list(many).size() == 500, list(many).size());

        Object rev5 = json("{\"rev\":5,\"videos\":[" + good + "]}"), rev4 = json("{\"rev\":4,\"videos\":[" + good + "]}");
        out("an empty list, a list of bad lines, a file without a list: the last good one stays", !VideosRule.good(json("{\"rev\":9,\"videos\":[]}"), rev5, false) && !VideosRule.good(json("{\"rev\":9,\"videos\":[7]}"), rev5, false)
            && !VideosRule.good(json("{\"rev\":9}"), rev5, false) && !VideosRule.good(json("[]"), rev5, false) && !VideosRule.good(null, rev5, false), "");
        out("the slower copy never takes a newer one's place; GitHub's own may go back", !VideosRule.good(rev4, rev5, true) && VideosRule.good(rev5, rev5, true) && VideosRule.good(rev4, rev5, false) && VideosRule.good(rev4, null, true), "");
        Object off = json("{\"rev\":6,\"off\":true,\"videos\":[" + good + "]}");
        out("off: taken, and then there is nothing", VideosRule.good(off, rev5, false) && VideosRule.read(off).isEmpty(), "");

        List<VideosRule.Video> kids = VideosRule.allowed(all, true);
        boolean eight = kids.size() == 7;
        for (VideosRule.Video v : kids) eight &= v.age == 8;
        out("with children only what is for eight", eight && VideosRule.allowed(all, false).size() == 9, kids.size());

        boolean six = true, two = true, none = true, mixed = true, whole = true;
        for (int seed = 0; seed < 400; seed++) {
            Random by = new Random(seed);
            List<String> seen = new ArrayList<>();
            Set<String> met = new HashSet<>();
            for (int turn = 0; turn < 5; turn++) {
                List<VideosRule.Video> page = VideosRule.pick(all, seen, by);
                Map<String, Integer> ch = new HashMap<>();
                Set<String> once = new HashSet<>(), kinds = new HashSet<>();
                for (VideosRule.Video v : page) { ch.merge(v.channel, 1, Integer::sum); once.add(v.id); kinds.add(v.kind); }
                six &= page.size() == 6 && once.size() == 6;
                for (int n : ch.values()) two &= n <= 2;
                if (turn == 0) mixed &= kinds.size() == 6;   // six kinds in the list: one of each
                if (turn == 1) for (VideosRule.Video v : all) if (!met.contains(v.id)) none &= once.contains(v.id);   // the three left come before any again
                met.addAll(once);
                seen = VideosRule.after(all, all, seen, page);
            }
            whole &= met.size() == 9;
        }
        out("always six, none twice on a page", six, ""); out("at most two of one channel", two, ""); out("the kinds are mixed", mixed, "");
        out("those not seen yet come first, and all are seen", none && whole, "");

        String[] apart = new String[60];
        for (int i = 0; i < apart.length; i++) apart[i] = line(id(i), ",\"ch\":\"c" + i + "\"");
        List<VideosRule.Video> sixty = list(apart);
        List<String> seen = new ArrayList<>();
        Set<String> met = new HashSet<>();
        boolean again = false;
        for (int t = 0; t < 10; t++) { List<VideosRule.Video> p = VideosRule.pick(sixty, seen, new Random(t)); for (VideosRule.Video v : p) again |= !met.add(v.id); seen = VideosRule.after(sixty, sixty, seen, p); }
        out("60 videos: ten pages without one twice", !again && met.size() == 60, met.size());
        out("then it begins anew, and the last page is not the first again", seen.size() == 6 && Collections.disjoint(Arrays.asList(ids(VideosRule.pick(sixty, seen, new Random(1))).split(" ")), seen), seen.size());

        int heavy = 0, light = 0;
        for (int i = 0; i < apart.length; i++) if (i == 0) apart[i] = line(id(0), ",\"ch\":\"c0\",\"weight\":10");
        List<VideosRule.Video> w = list(apart);
        for (int s = 0; s < 3000; s++) { String p = ids(VideosRule.pick(w, new ArrayList<>(), new Random(s * 7919L))); if (p.contains(id(0))) heavy++; if (p.contains(id(1))) light++; }
        out("weight counts", heavy > 4 * light && light > 0, heavy + " to " + light);

        out("fewer than six: those", VideosRule.pick(all.subList(0, 4), new ArrayList<>(), new Random(1)).size() == 4 && VideosRule.pick(new ArrayList<>(), new ArrayList<>(), new Random(1)).isEmpty(), "");
        List<String> gone = VideosRule.after(all.subList(0, 8), all.subList(0, 8), Arrays.asList("TESTVIDEO09", "TESTVIDEO01"), all.subList(1, 3));
        out("one that was taken out of the list is forgotten", gone.equals(Arrays.asList("TESTVIDEO01", "TESTVIDEO02", "TESTVIDEO03")), gone);
        List<String> child = VideosRule.after(all, kids, Arrays.asList("TESTVIDEO03"), kids);
        out("the children's round does not forget what the others saw", child.contains("TESTVIDEO03"), child);

        List<String> tube = Arrays.asList("yt.tv", "yt.phone");
        out("the TV's YouTube first, then the app of the YouTube button, else none", "yt.phone".equals(VideosRule.app(tube, "com.other", p -> !p.equals("yt.tv"))) && "com.other".equals(VideosRule.app(tube, "com.other", "com.other"::equals))
            && VideosRule.app(tube, "com.other", p -> false) == null && VideosRule.app(tube, "", p -> true).equals("yt.tv") && VideosRule.app(tube, null, "x"::equals) == null, "");
    }
}
