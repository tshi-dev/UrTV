package sa.urtv.home;

/** For tests/whatsnew_test.py: WhatsNewRule on a plain JVM. args: the asset files to parse. Prints "name = value" lines. */
public final class WhatsNewRun {
    static final StringBuilder out = new StringBuilder();

    static void put(String k, Object v) { out.append(k).append(" = ").append(v).append('\n'); }

    static String page(WhatsNewRule.Page p) {
        if (p == null) return "null";
        StringBuilder b = new StringBuilder(p.version);
        for (String[] l : p.lines) b.append(" | ").append(l[0]).append(": ").append(l[1]);
        return b.toString();
    }

    public static void main(String[] args) throws Exception {
        // the offer: a fresh install none, an update one, a second start none, a version with no page none, a tester's «again» one
        put("fresh_install", WhatsNewRule.decide(0, 440, false, true));
        put("first_update_to_this", WhatsNewRule.decide(0, 440, true, true));
        put("update", WhatsNewRule.decide(430, 440, true, true));
        put("second_start", WhatsNewRule.decide(440, 440, true, true));
        put("downgrade", WhatsNewRule.decide(450, 440, true, true));
        put("no_page", WhatsNewRule.decide(430, 440, true, false));
        put("again", WhatsNewRule.decide(-1, 440, false, true));
        put("files", WhatsNewRule.files("4.4") + " " + WhatsNewRule.files("4.4.1") + " " + WhatsNewRule.files("4.x"));
        put("title", WhatsNewRule.title("4.4", false) + " / " + WhatsNewRule.title("4.4", true));
        String ok = "{\"v\":1,\"version\":\"9.9\",\"ar\":{\"new\":[\"a1\",\"a2\",\"a3\"],\"better\":[\"b1\",\"b2\",\"b3\"],\"fixed\":[\"c1\",\"c2\"]}}";
        put("ok", page(WhatsNewRule.parse(ok, false)));
        put("ok_en_falls_back", page(WhatsNewRule.parse(ok, true)));
        put("too_few", page(WhatsNewRule.parse(ok.replace(",\"c2\"", ""), false)));
        put("unknown_group", page(WhatsNewRule.parse(ok.replace("\"fixed\"", "\"misc\""), false)));
        put("address", page(WhatsNewRule.parse(ok.replace("\"c2\"", "\"see https://x.example\""), false)));
        put("newer_format", page(WhatsNewRule.parse(ok.replace("\"v\":1", "\"v\":2"), false)));
        put("junk", page(WhatsNewRule.parse("nope", false)));
        for (int i = 0; i < args.length; i++) {
            String text = new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(args[i])), "UTF-8");
            put("asset" + i + "_ar", page(WhatsNewRule.parse(text, false)));
            put("asset" + i + "_en", page(WhatsNewRule.parse(text, true)));
        }
        System.out.print(out);
    }
}
