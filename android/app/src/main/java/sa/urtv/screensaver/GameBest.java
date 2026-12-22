package sa.urtv.screensaver;

import android.content.Context;
import android.content.SharedPreferences;

/** «أفضل نتيجة لك»: the best result of someone who plays a game alone, kept on this TV only (a number for each game and way of playing; never a name). */
final class GameBest {
    private GameBest() {}
    private static SharedPreferences sp(Context c) { return c.getSharedPreferences("gamebest", Context.MODE_PRIVATE); }
    static int of(Context c, String game, String how) { return sp(c).getInt(game + "." + how, 0); }
    /** keeps it when it is better; true then */
    static boolean keep(Context c, String game, String how, int points) { if (points <= of(c, game, how)) return false; sp(c).edit().putInt(game + "." + how, points).apply(); return true; }
}
