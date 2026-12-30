package sa.urtv.screensaver;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * What the family games remember (docs/GAMES-KIT.md): the chips of each game's last round, the game opened last, the sound switch (one for all the
 * remote-only games) and, for a game that asks items, the ids of the last 100 asked. Never a team or a round's score; the only result kept is the best one of someone who plays alone (`best`).
 */
final class GamePrefs {
    private GamePrefs() {}

    static final int RECENT_MAX = 100;

    private static SharedPreferences sp(Context c) { return c.getSharedPreferences("games", Context.MODE_PRIVATE); }

    static String chips(Context c, String id) { return sp(c).getString("chips." + id, ""); }
    static void saveChips(Context c, String id, String v) { sp(c).edit().putString("chips." + id, v).apply(); }
    static String last(Context c) { return sp(c).getString("last", ""); }
    static void setLast(Context c, String id) { sp(c).edit().putString("last", id).apply(); }
    static boolean sound(Context c) { return sp(c).getBoolean("sound", true); }
    /** somebody used the switch in one of the games */
    static boolean soundChosen(Context c) { return sp(c).contains("sound"); }
    static void setSound(Context c, boolean on) { sp(c).edit().putBoolean("sound", on).apply(); }

    /** the best result of someone who played `key` («word5.5») alone on this TV: a number, nothing else */
    static int best(Context c, String key) { return sp(c).getInt("best." + key, 0); }
    static void setBest(Context c, String key, int v) { sp(c).edit().putInt("best." + key, v).apply(); }

    /** the simple look of the games (docs/GAMES-LOOK.md): the same screens without the scenes, the characters and the decoration (GameScene leaves them out) */
    static boolean simple(Context c) { return sp(c).getBoolean("simple", false); }
    static void setSimple(Context c, boolean on) { sp(c).edit().putBoolean("simple", on).apply(); }

    /** somebody saw how this game is played, or started a round of it: it is not offered again */
    static boolean learnt(Context c, String id) { return sp(c).getBoolean("learnt." + id, false); }
    static void setLearnt(Context c, String id) { sp(c).edit().putBoolean("learnt." + id, true).apply(); }

    /** 4.4 «وش نلعب؟»: is its box at the end of the row of games. Off until they said yes, to the one question (PlayPickActivity.askNow) or in the settings' row of the same name */
    static boolean playBox(Context c) { return sp(c).getBoolean("playbox", false); }
    static void setPlayBox(Context c, boolean on) { sp(c).edit().putBoolean("playbox", on).putBoolean("playasked", true).apply(); }   // chosen in the settings: nothing is left to ask
    /** was it offered: once, whatever they answered */
    static boolean playAsked(Context c) { return sp(c).getBoolean("playasked", false); }
    static void setPlayAsked(Context c) { sp(c).edit().putBoolean("playasked", true).apply(); }
    /** the evening's answers and the games it has offered (PlayRule.Evening), "" for none */
    static String play(Context c) { return sp(c).getString("play", ""); }
    static void setPlay(Context c, String v) { sp(c).edit().putString("play", v).apply(); }

    /** the night look: 0 off (the default), 1 on. There is no automatic state: dark or light, the person chooses (an old «automatic» value reads as off). */
    static final int NIGHT_OFF = 0, NIGHT_ON = 1, PALETTES = 3;
    /** did the person ever switch «ليلي» (on or off) here: if not, the games follow «الإضاءة» (GameLook.of) */
    static boolean chose(Context c) { return sp(c).contains("night"); }
    static int night(Context c) { return chose(c) ? (sp(c).getInt("night", NIGHT_OFF) == NIGHT_ON ? NIGHT_ON : NIGHT_OFF) : (GlassSource.light(c) ? NIGHT_OFF : NIGHT_ON); }
    static void setNight(Context c, int v) { sp(c).edit().putInt("night", v).apply(); }
    /** the filter of the games list: 0 all the games (the default), 1 only the ones that can be played with phones */
    static int filter(Context c) { return sp(c).getInt("filter", 0) == 1 ? 1 : 0; }
    static void setFilter(Context c, int v) { sp(c).edit().putInt("filter", v == 1 ? 1 : 0).apply(); }
    /** the names the people playing gave (kind "teams" or "players"): kept on this TV for next time, "" in a slot = the game's suggestion; setNames with nothing forgets them */
    static String[] names(Context c, String kind) {
        if (GuestsMask.on(c)) { String g = guestNames.get(kind); return GameNames.split(g == null ? "" : g); }
        return GameNames.split(sp(c).getString("names." + kind, ""));
    }
    /** 4.5 «وضع الضيوف»: the family's names are neither shown nor written over; the guests' own live while the games do */
    private static final java.util.Map<String, String> guestNames = new java.util.concurrent.ConcurrentHashMap<>();
    static void setNames(Context c, String kind, String[] v) {
        String j = GameNames.join(v);
        if (GuestsMask.on(c)) { guestNames.put(kind, j); return; }
        if (j.replace("\n", "").isEmpty()) sp(c).edit().remove("names." + kind).apply(); else sp(c).edit().putString("names." + kind, j).apply();
    }
    /** the characters chosen beside those names («saad.3», GamePeople.id), kept and forgotten with them; "" in a slot = the one the list gives */
    static String[] faces(Context c, String kind) {
        String[] v = new String[GameNames.SLOTS], s = (GuestsMask.on(c) ? guestNames.containsKey("faces." + kind) ? guestNames.get("faces." + kind) : "" : sp(c).getString("faces." + kind, "")).split(",", -1);
        for (int i = 0; i < v.length; i++) v[i] = i < s.length && GamePeople.index(s[i]) >= 0 ? s[i] : "";
        return v;
    }
    static void setFaces(Context c, String kind, String[] v) {
        String j = String.join(",", v);
        if (GuestsMask.on(c)) { guestNames.put("faces." + kind, j); return; }
        if (j.replace(",", "").isEmpty()) sp(c).edit().remove("faces." + kind).apply(); else sp(c).edit().putString("faces." + kind, j).apply();
    }
    /** were the names of this kind ever asked for on this TV (the first start asks; after that they are kept and changed with «الأسماء») */
    static boolean namesAsked(Context c, String kind) { return sp(c).getBoolean("names.asked." + kind, false); }
    static void setNamesAsked(Context c, String kind) { sp(c).edit().putBoolean("names.asked." + kind, true).apply(); }
    /** which night palette: 0 warm charcoal, 1 blue-black, 2 dim sepia (the default: the owner chose it) */
    static final int PALETTE_DEFAULT = 2;
    static int palette(Context c) { int v = sp(c).getInt("palette", PALETTE_DEFAULT); return v < 0 || v >= PALETTES ? PALETTE_DEFAULT : v; }
    static void setPalette(Context c, int v) { sp(c).edit().putInt("palette", v).apply(); }
    /** is the night look on right now: only when the person switched it on */
    static boolean nightNow(Context c) { return night(c) == NIGHT_ON; }

    static Set<String> recent(Context c, String id) {
        String s = sp(c).getString("recent." + id, "");
        Set<String> v = new LinkedHashSet<>();
        if (!s.isEmpty()) for (String x : s.split(",")) v.add(x);
        return v;
    }
    /** this round's ids go to the front of the last 100; the emoji bank is large and asks up to 38 in a round: 300 of them, a whole evening (R-1821) */
    static void remember(Context c, String id, List<String> asked) { remember(c, id, asked, id.equals("emoji") ? 300 : RECENT_MAX); }
    /** the same with a game's own length: a small bank remembers all of it, so nothing comes again before the rest was asked */
    static void remember(Context c, String id, List<String> asked, int max) {
        List<String> all = new ArrayList<>(asked);
        for (String x : recent(c, id)) if (!all.contains(x)) all.add(x);
        if (all.size() > max) all = all.subList(0, max);
        sp(c).edit().putString("recent." + id, String.join(",", all)).apply();
    }
}
