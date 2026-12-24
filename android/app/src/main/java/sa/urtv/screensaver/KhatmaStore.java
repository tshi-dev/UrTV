package sa.urtv.screensaver;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;

import java.util.HashMap;
import java.util.Map;

/**
 * 4.5 «ختمة البيت»: where the family's khatma is kept, on this TV only (two texts in the settings' own file, in the person's backup on purpose, never in a report or a log; and what
 * one press can still bring back, khatmaGone, which stays out of the backup too). The
 * home's page and the phones change it through the one door here ({@link ConfigProvider} «phone_khatma», our signature only), one change at a time (KhatmaRule.run).
 */
final class KhatmaStore {
    private KhatmaStore() { }

    private static final String[] WORDS = {"id", "part", "was", "to", "who", "name", "goal", "share"};

    private static SharedPreferences sp(Context c) { return c.getSharedPreferences("settings", Context.MODE_PRIVATE); }

    /** {@code how} null: only what is kept. The answer: word, who (a new name's number), state, past */
    static Bundle call(final Context c, String how, Bundle in) {
        final SharedPreferences sp = sp(c);
        KhatmaRule.Out o;
        if (how == null) {
            o = new KhatmaRule.Out(KhatmaRule.SAME, KhatmaRule.parse(sp.getString("khatma", "")), KhatmaRule.past(sp.getString("khatmaPast", "")), 0);
            o.gone = KhatmaRule.gone(sp.getString("khatmaGone", ""));
        }
        else {
            Map<String, String> q = new HashMap<>();
            for (String w : WORDS) if (in != null && in.getString(w) != null) q.put(w, in.getString(w));
            o = KhatmaRule.run(new KhatmaRule.Shelf() {
                @Override public String state() { return sp.getString("khatma", ""); }
                @Override public String past() { return sp.getString("khatmaPast", ""); }
                @Override public String gone() { return sp.getString("khatmaGone", ""); }
                @Override public boolean keep(String state, String past, String gone) { return sp.edit().putString("khatma", state).putString("khatmaPast", past).putString("khatmaGone", gone).commit(); }   // on the disk before the person is told
            }, how, q, today(c), Long.toString(System.currentTimeMillis(), 36));
            if (o.changed()) c.sendBroadcast(new android.content.Intent(Prefs.CHANGED).setPackage(c.getPackageName()));
        }
        Bundle out = new Bundle();
        out.putString("word", o.word);
        out.putInt("who", o.who);
        out.putString("state", o.state.text());
        out.putString("past", o.past);
        out.putString("gone", o.gone.text());
        if (how == null) out.putStringArray("known", known(c, o.state));
        return out;
    }

    /** the names this TV knows already (the greeting's, the players' of the games) and the khatma has not: offered for its first names, never put in by themselves */
    private static String[] known(Context c, KhatmaRule.State s) {
        java.util.LinkedHashSet<String> out = new java.util.LinkedHashSet<>();
        if (GuestsMask.on(c)) return new String[0];
        java.util.List<String> all = new java.util.ArrayList<>();
        all.add(new Prefs(c).greetingName());
        all.addAll(java.util.Arrays.asList(GamePrefs.names(c, "players")));
        for (String n : all) {
            n = KhatmaRule.clean(n);
            boolean there = n.isEmpty();
            for (KhatmaRule.Person p : s.people) there |= p.name.equalsIgnoreCase(n);
            for (String o : out) there |= o.equalsIgnoreCase(n);
            if (!there && out.size() < KhatmaRule.PEOPLE) out.add(n);
        }
        return out.toArray(new String[0]);
    }

    /** the day in the TV's city; "-" while the clock is not right (a TV that has just started without the network) */
    static String today(Context c) {
        long t = System.currentTimeMillis();
        if (t < 1_767_225_600_000L) return "-";   // before 2026: this app is younger than that
        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.ROOT);
        f.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
        return f.format(new java.util.Date(t + ZoneFix.offset(new Prefs(c).cityTz(), t)));
    }

    /** the next part nobody has read yet; "" when no khatma runs */
    static String next(Context c) {
        int n = KhatmaRule.next(KhatmaRule.parse(sp(c).getString("khatma", "")));
        return n == 0 ? "" : String.valueOf(n);
    }

    /** the card's word in the page's address, only while there is a khatma: the address is what it was otherwise */
    static String fragment(Context c) {
        String card = KhatmaRule.card(KhatmaRule.parse(sp(c).getString("khatma", "")));
        return card.isEmpty() ? "" : "&khatma=" + Uri.encode(card);
    }
}
