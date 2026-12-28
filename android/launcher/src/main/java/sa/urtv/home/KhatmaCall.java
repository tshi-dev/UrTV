package sa.urtv.home;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;

import java.time.LocalDate;
import java.util.Calendar;

/**
 * 4.5 «ختمة البيت», the home's side: the settings app keeps the khatma (KhatmaStore) and everything here is a question to it, the TV's own page and the phones alike. Never on the
 * UI thread. A TV whose settings app is missing or older answers null, and the page says that kindly.
 */
public final class KhatmaCall {
    private KhatmaCall() { }

    static final class Got {
        final String word, past;
        /** a new name's number */
        final int who;
        final KhatmaRule.State state;
        /** what one press still brings back: an ended khatma, a name taken out (nothing, from a settings app that does not know it) */
        final KhatmaRule.Gone gone;
        /** names this TV already knows (the greeting's, the games'), for the first names of a khatma */
        final String[] known;
        Got(Bundle b, int shift, long said) {
            word = b.getString("word", "");
            past = KhatmaRule.past(b.getString("past"));
            who = b.getInt("who");
            state = KhatmaRule.parse(b.getString("state"));
            state.goal = KhatmaDays.house(state.goal, shift, said);
            gone = KhatmaRule.gone(b.getString("gone"));
            known = b.getStringArray("known") == null ? new String[0] : b.getStringArray("known");
        }
        boolean ok() { return word.equals(KhatmaRule.OK) || word.equals(KhatmaRule.SAME); }
    }

    /** {@code how} null: only what there is; else a change (KhatmaRule.change) and its words, a name and its value one after the other */
    static Got ask(Context c, String how, String... words) {
        Bundle in = new Bundle();
        for (int i = 0; i + 1 < words.length; i += 2) if (words[i + 1] != null) in.putString(words[i], words[i + 1]);
        try {
            Bundle b = !HomePage.providerIsOurs(c) ? null : c.getContentResolver().call(Uri.parse("content://sa.urtv.screensaver.config"), "phone_khatma", how, in);   // R-789: the family's names go to our own app only
            if (b == null || b.getString("state") == null) return null;
            ConfigSnapshot cfg = ConfigSnapshot.known();
            Got g = new Got(b, HijriShift.fromFragment(cfg == null ? null : cfg.fragment), Eid.said(c));
            if (KhatmaRule.OK.equals(g.word) && how != null) {   // the cards behind, and the TV's page when a phone changed it
                ConfigSnapshot.expire();
                c.sendBroadcast(new Intent(HomeCard.CHANGED).putExtra(HomeCard.SETTLE, true).setPackage(c.getPackageName()));
            }
            return g;
        } catch (RuntimeException e) { return null; }
    }

    private static ConfigSnapshot config(Context c) { ConfigSnapshot s = ConfigSnapshot.known(); return s != null ? s : ConfigSnapshot.ui(c); }

    /** the settings' fragment says a khatma is done and its end was not seen on this TV (KhatmaRule.card) */
    static boolean unseen(String fragment) { return word(fragment).endsWith(";!"); }

    /** the next part nobody has read yet, for the iftar's box; 0: no khatma runs now, or the settings app is older and does not say */
    static int next(String fragment) { return KhatmaDays.next(word(fragment)); }

    private static String word(String fragment) {
        if (fragment != null) for (String p : fragment.split("&")) if (p.startsWith("khatma=")) return Uri.decode(p.substring(7));
        return "";
    }

    /** today in the TV's city */
    static LocalDate today(Context c) {
        ConfigSnapshot cfg = config(c);
        String[] z = cfg == null ? null : cfg.cityZone();
        Calendar now = ClockZone.at(System.currentTimeMillis(), z == null ? java.util.TimeZone.getDefault().getID() : z[1]);
        return LocalDate.of(now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1, now.get(Calendar.DAY_OF_MONTH));
    }

    /** "" for none, "month" or "ramadan": the word that is kept */
    static String goal(Context c, String kind) {
        if ("month".equals(kind)) return KhatmaDays.month(today(c));
        if (!"ramadan".equals(kind)) return "";
        ConfigSnapshot cfg = config(c);
        final int shift = HijriShift.fromFragment(cfg == null ? null : cfg.fragment);
        final long said = Eid.said(c);
        return KhatmaDays.ramadan(today(c), d -> EidRule.house(d.toEpochDay(), shift, said)[1]);   // this house's Ramadan
    }

    // ---------------------------------------------------------------- its words, the same on the page and (assets/phone/khatma.html) on the phone

    static String digits(int n) { return Digits.of(String.valueOf(n)); }

    static String left(int n) {
        if (n == 1) return S.t("باقي جزء واحد");
        if (n == 2) return S.t("باقي جزأين");
        return n % 100 >= 3 && n % 100 <= 10 ? S.t("باقي %s أجزاء", digits(n)) : S.t("باقي %s جزء", digits(n));
    }

    /** the person as they are called: two of one name are told apart by a number */
    static String name(KhatmaRule.State s, int who) {
        KhatmaRule.Person p = s.person(who);
        if (p == null) return "";
        int twin = s.twin(who);
        return twin > 1 ? p.name + " " + digits(twin) : p.name;
    }

    /** a kept day (yyyy-MM-dd) as people write it; "" for one nobody knows */
    static String day(Context c, String kept, boolean year) {
        if (!KhatmaRule.day(kept)) return "";
        try {
            LocalDate d = LocalDate.parse(kept);
            ConfigSnapshot cfg = config(c);
            String m = CountdownActivity.month(d.getMonthValue(), cfg != null && MonthNames.levant(cfg.fragment));
            return digits(d.getDayOfMonth()) + " " + m + (year ? " " + digits(d.getYear()) : "");
        } catch (RuntimeException e) { return ""; }
    }

    /** «إلى نهاية رمضان», «إلى ٣١ ديسمبر»; "" with no goal, and when it has gone by: nobody is late here */
    static String until(Context c, KhatmaRule.State s) {
        char g = KhatmaRule.ahead(s, today(c).toString());
        return g == 0 ? "" : g == 'r' ? S.t("إلى نهاية رمضان") : S.t("إلى %s", day(c, s.goal.substring(1), false));
    }

    /** the khatmas before this one: how many and their days (the last three), nothing else */
    static String earlier(Context c, String past) {
        String[] d = KhatmaRule.days(past);
        if (d.length == 0) return "";
        StringBuilder days = new StringBuilder();
        for (int i = d.length - 1, n = 0; i >= 0 && n < 3; i--) {
            String s = day(c, d[i], true);
            if (s.isEmpty()) continue;
            days.append(n++ > 0 ? S.sep() : "").append(s);
        }
        String many = d.length == 1 ? S.t("قبلها ختمة واحدة") : d.length == 2 ? S.t("قبلها ختمتين") : d.length <= 10 ? S.t("قبلها %s ختمات", digits(d.length)) : S.t("قبلها %s ختمة", digits(d.length));
        return days.length() == 0 ? many : many + ": " + days;
    }
}
