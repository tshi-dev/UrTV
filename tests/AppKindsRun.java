package sa.urtv.home;

import java.util.Arrays;
import java.util.List;

/** For tests/home_rows_test.py: AppKinds on a plain JVM. Prints "name = value" lines. */
public final class AppKindsRun {
    static final StringBuilder out = new StringBuilder();

    static void put(String k, Object v) { out.append(k).append(" = ").append(v).append('\n'); }

    static String rows(List<String[]> r) {
        StringBuilder b = new StringBuilder();
        for (String[] x : r) b.append(b.length() == 0 ? "" : " | ").append(String.join(",", x));
        return b.toString();
    }

    public static void main(String[] args) {
        put("youtube", AppKinds.of("com.google.android.youtube.tv", AppKinds.CAT_UNDEFINED, null));
        put("netflix", AppKinds.of("com.netflix.ninja", AppKinds.CAT_UNDEFINED, null));
        put("ytkids", AppKinds.of("com.google.android.youtube.tvkids", AppKinds.CAT_VIDEO, null));
        put("kids_word", AppKinds.of("com.example.shahidkids", AppKinds.CAT_VIDEO, null));
        put("kids_word2", AppKinds.of("tv.spacetoon.go", AppKinds.CAT_UNDEFINED, null));
        put("sports_word", AppKinds.of("com.example.sportstv", AppKinds.CAT_VIDEO, null));
        put("bein", AppKinds.of("com.bein.connect", AppKinds.CAT_UNDEFINED, null));
        put("match_app", AppKinds.of("com.example.streams", AppKinds.CAT_VIDEO, "com.example.streams"));
        put("player_not_sports", AppKinds.of(SuggestedApps.PLAYER, AppKinds.CAT_UNDEFINED, SuggestedApps.PLAYER));
        put("cat_video", AppKinds.of("com.example.films", AppKinds.CAT_VIDEO, null));
        put("cat_game", AppKinds.of("com.example.chess", AppKinds.CAT_GAME, null));
        put("cat_audio", AppKinds.of("com.example.radio", AppKinds.CAT_AUDIO, null));
        put("cat_news", AppKinds.of("com.example.daily", AppKinds.CAT_NEWS, null));
        put("cat_tools", AppKinds.of("com.example.files", AppKinds.CAT_PRODUCTIVITY, null));
        put("cat_social", AppKinds.of("com.example.chat", AppKinds.CAT_SOCIAL, null));
        put("none", AppKinds.of("com.example.thing", AppKinds.CAT_UNDEFINED, null));
        put("ours", AppKinds.of("sa.urtv.screensaver", AppKinds.CAT_UNDEFINED, null));
        put("settings", AppKinds.of("com.android.tv.settings", AppKinds.CAT_UNDEFINED, null));
        put("not_a_word", AppKinds.of("com.today.weather", AppKinds.CAT_UNDEFINED, null));   // «tod» inside a word is no sports app
        put("null", AppKinds.of(null, 2, null));

        List<String> pkgs = Arrays.asList("a", "b", "c", "d", "e", "f", "g", "h", "i");
        List<String> kinds = Arrays.asList("video", "kids", "video", null, "tools", "video", "sports", "video", "news");
        put("rows", rows(AppKinds.rows(pkgs, kinds, 3)));
        put("rows_wide", rows(AppKinds.rows(pkgs, kinds, 6)));   // video has four; sports, kids, tools and news one each: «تطبيقات أخرى»
        put("rows_two", rows(AppKinds.rows(Arrays.asList("a", "b", "c"), Arrays.asList("video", "video", "kids"), 6)));   // no row of fewer than three
        put("other_title", AppKinds.title(AppKinds.OTHER));
        put("rows_cap", AppKinds.rows(Arrays.asList("a", "b", "c", "d", "e", "f", "g"), Arrays.asList("video", "sports", "kids", "games", "audio", "news", "tools"), 5).size());
        put("rows_none", AppKinds.rows(Arrays.asList("a"), Arrays.asList((String) null), 5).size());
        put("rows_bad", AppKinds.rows(Arrays.asList("a"), Arrays.asList("video", "video"), 5).size());
        put("rows_dup", rows(AppKinds.rows(Arrays.asList("a", "a", "b", "c"), Arrays.asList("video", "video", "video", "video"), 5)));
        put("titles", AppKinds.title("video") + "," + AppKinds.title("sports") + "," + AppKinds.title("kids") + "," + AppKinds.title("tools"));
        System.out.print(out);
    }
}
