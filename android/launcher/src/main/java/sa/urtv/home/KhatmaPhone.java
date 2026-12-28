package sa.urtv.home;

import android.content.Context;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 4.5 «ختمة البيت» for the phone's page (/k): the same questions as the TV's own page (KhatmaCall), and the words only this TV knows: the days a goal can be, where each part begins. */
public final class KhatmaPhone {
    private KhatmaPhone() { }

    /** {@code v} null: what there is now; else a request that Schema let through. {"error": …} while the guests are here, or when the settings app is missing or older. */
    public static Map<String, Object> answer(Context c, Map<String, Object> v) {
        if (Guests.on(c)) return no("guests_on");
        S.init(c);
        String today = KhatmaCall.today(c).toString();
        if (v == null) {
            KhatmaCall.Got g = KhatmaCall.ask(c, null);
            if (g == null) return no("old");
            Map<String, Object> m = now(c, g, today);
            List<Object> known = new ArrayList<>(), begins = new ArrayList<>();
            for (String n : g.known) known.add(n);
            Context said = S.wrap(c);
            for (int i = 1; i <= KhatmaRule.PARTS; i++) {
                List<Object> one = new ArrayList<>();
                one.add(sa.urtv.home.tilawah.SurahActivity.surah(said, KhatmaRule.surah(i)));
                one.add(KhatmaRule.ayah(i));
                begins.add(one);
            }
            m.put("known", known);
            m.put("begins", begins);
            m.put("monthSay", KhatmaCall.day(c, KhatmaCall.goal(c, "month").substring(1), false));
            m.put("ramadan", KhatmaCall.goal(c, "ramadan"));
            return m;
        }
        Map<String, String> q = KhatmaJson.words(v);
        if (q.containsKey("goal")) q.put("goal", KhatmaCall.goal(c, q.get("goal")));
        List<String> flat = new ArrayList<>();
        for (Map.Entry<String, String> e : q.entrySet()) { flat.add(e.getKey()); flat.add(e.getValue()); }
        KhatmaCall.Got g = KhatmaCall.ask(c, String.valueOf(v.get("op")), flat.toArray(new String[0]));
        return g == null ? no("old") : KhatmaJson.answer(g.word, g.who, now(c, g, today));
    }

    /** what the page draws, with the days written as this TV writes them */
    private static Map<String, Object> now(Context c, KhatmaCall.Got g, String today) {
        Map<String, Object> m = KhatmaJson.back(KhatmaJson.state(g.state, g.past, today), g.state, g.gone);
        m.put("until", KhatmaCall.until(c, g.state));
        m.put("goalSay", g.state.goal.isEmpty() ? "" : KhatmaCall.day(c, g.state.goal.substring(1), false));
        m.put("onSay", KhatmaCall.day(c, g.state.on, true));
        m.put("before", KhatmaCall.earlier(c, g.past));
        return m;
    }

    private static Map<String, Object> no(String why) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("error", why);
        return m;
    }
}
