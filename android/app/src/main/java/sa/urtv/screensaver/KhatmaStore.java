package sa.urtv.screensaver;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;

import java.util.HashMap;
import java.util.Map;

/**
 * 4.5 «ختمة البيت»: where the family's khatma is kept, on this TV only (two texts in the settings' own file, in the person's backup on purpose, never in a report or a log). The
 * home's page and the phones change it through the one door here ({@link ConfigProvider} «phone_khatma», our signature only), one change at a time (KhatmaRule.run).
 */
final class KhatmaStore {
    private KhatmaStore() { }

    static final String NOW = "khatma", PAST = "khatmaPast";
    private static final String[] WORDS = {"id", "part", "was", "to", "who", "name", "goal", "share"};

    private static SharedPreferences sp(Context c) { return c.getSharedPreferences("settings", Context.MODE_PRIVATE); }

    /** {@code how} null: only what is kept. The answer: word, who (a new name's number), state, past */
    static Bundle call(final Context c, String how, Bundle in) {
        final SharedPreferences sp = sp(c);
        KhatmaRule.Out o;
        if (how == null) o = new KhatmaRule.Out(KhatmaRule.SAME, KhatmaRule.parse(sp.getString(NOW, "")), KhatmaRule.past(sp.getString(PAST, "")), 0);
        else {
            Map<String, String> q = new HashMap<>();
            for (String w : WORDS) if (in != null && in.getString(w) != null) q.put(w, in.getString(w));
            o = KhatmaRule.run(new KhatmaRule.Shelf() {
                @Override public String state() { return sp.getString(NOW, ""); }
                @Override public String past() { return sp.getString(PAST, ""); }
                @Override public boolean keep(String state, String past) { return sp.edit().putString(NOW, state).putString(PAST, past).commit(); }   // on the disk before the person is told
            }, how, q, today(c), Long.toString(System.currentTimeMillis(), 36));
            if (o.changed()) c.sendBroadcast(new android.content.Intent(Prefs.CHANGED).setPackage(c.getPackageName()));
        }
        Bundle out = new Bundle();
        out.putString("word", o.word);
        out.putInt("who", o.who);
        out.putString("state", o.state.text());
        out.putString("past", o.past);
        return out;
    }

    /** the day in the TV's city; "-" while the clock is not right (a TV that has just started without the network) */
    static String today(Context c) {
        long t = System.currentTimeMillis();
        if (t < 1_767_225_600_000L) return "-";   // before 2026: this app is younger than that
        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.ROOT);
        f.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
        return f.format(new java.util.Date(t + ZoneFix.offset(new Prefs(c).cityTz(), t)));
    }

    /** the card's word in the page's address, only while there is a khatma: the address is what it was otherwise */
    static String fragment(Context c) {
        String card = KhatmaRule.card(KhatmaRule.parse(sp(c).getString(NOW, "")));
        return card.isEmpty() ? "" : "&khatma=" + Uri.encode(card);
    }
}
