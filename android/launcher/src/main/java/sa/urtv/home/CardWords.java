package sa.urtv.home;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONTokener;

import java.util.HashMap;
import java.util.Map;

/** what each card said last (the page's cardWords), for the pictures of the home before a choice: the person's own words, never made up. A card with none is drawn as an empty one. */
final class CardWords {
    final String label, main;
    final String[] side;   // two at most
    Figure figure;   // the small picture that stands for the two lines; null: the card has none

    /** the page's {a, c}, {l, u, c} or {h} (couchFig): how much of the day has passed, a share's closes from 0 to 100, or the next hours and their degrees */
    static final class Figure {
        float gone = -1;
        int[] line;
        boolean up, flat;   // flat: no change (R-1167)
        String[][] hours;
        /** 4.5 «ختمة البيت»: how many of the thirty pieces of its ring are lit; -1: it is not that */
        int ring = -1;
        String caption = "";

        static Figure day(float gone, String caption) { Figure f = new Figure(); f.gone = gone; f.caption = caption; return f; }
        static Figure line(boolean up, String caption, int... closes) { Figure f = new Figure(); f.line = closes; f.up = up; f.caption = caption; return f; }
        static Figure ring(int done, String caption) { Figure f = new Figure(); f.ring = Math.max(0, Math.min(KhatmaRule.PARTS, done)); f.caption = caption; return f; }
        static Figure hours(String[]... hours) { Figure f = new Figure(); f.hours = hours; return f; }

        /** null when it is not one of the three whole: the words are drawn */
        static Figure of(JSONObject g) {
            if (g == null) return null;
            Figure f = new Figure();
            f.caption = g.optString("c");
            f.up = g.optInt("u") == 1;
            f.flat = g.optInt("u") == 2;
            JSONArray l = g.optJSONArray("l"), h = g.optJSONArray("h");
            if (l != null && l.length() > 1 && l.length() <= 24) {
                f.line = new int[l.length()];
                for (int i = 0; i < f.line.length; i++) f.line[i] = Math.max(0, Math.min(100, l.optInt(i)));
                return f;
            }
            if (h != null && h.length() > 0 && h.length() <= 4) {
                f.hours = new String[h.length()][];
                for (int i = 0; i < f.hours.length; i++) { JSONArray x = h.optJSONArray(i); if (x == null) return null; f.hours[i] = new String[] {x.optString(0), x.optString(1)}; }
                return f;
            }
            if (g.has("r")) return ring(g.optInt("r"), f.caption);
            double a = g.optDouble("a", -1);
            if (!(a >= 0 && a <= 1)) return null;
            f.gone = (float) a;
            return f;
        }
    }

    CardWords with(Figure f) { figure = f; return this; }

    CardWords(String label, String main, String... side) { this.label = label; this.main = main; this.side = side; }

    private static SharedPreferences sp(Context c) { return c.getApplicationContext().getSharedPreferences("homecard", Context.MODE_PRIVATE); }

    /** the page's answer: a JSON string of a list; the kinds it names are kept over the older ones */
    static void keep(Context c, String answer) {
        try {
            Object o = answer == null ? null : new JSONTokener(answer).nextValue();
            if (!(o instanceof String) || ((String) o).length() > 20_000 || !((String) o).startsWith("[")) return;
            JSONArray now = new JSONArray((String) o);
            JSONObject all = all(c);
            for (int i = 0; i < now.length(); i++) {
                JSONObject w = now.getJSONObject(i);
                if (!w.optString("k").matches("[a-z0-9]{2,20}")) continue;
                if (w.has("none")) all.remove(w.getString("k")); else all.put(w.getString("k"), w);   // it has nothing to say now: not what it said last week
            }
            sp(c).edit().putString("words", all.toString()).apply();
        } catch (JSONException e) { /* not the page's answer: what was kept stays */ }
    }

    /** what a card said is of an older choice: not kept until the page says it anew */
    static void drop(Context c, String kind) {
        JSONObject all = all(c);
        if (all.remove(kind) != null) sp(c).edit().putString("words", all.toString()).apply();
    }

    private static JSONObject all(Context c) {
        try { return new JSONObject(sp(c).getString("words", "{}")); } catch (JSONException | ClassCastException e) { return new JSONObject(); }
    }

    static Map<String, CardWords> read(Context c) {
        Map<String, CardWords> m = new HashMap<>();
        JSONObject all = all(c);
        for (java.util.Iterator<String> it = all.keys(); it.hasNext(); ) {
            String k = it.next();
            JSONObject w = all.optJSONObject(k);
            if (w == null || w.optString("m").isEmpty()) continue;
            JSONArray s = w.optJSONArray("s");
            String[] side = new String[s == null ? 0 : Math.min(2, s.length())];
            for (int i = 0; i < side.length; i++) side[i] = s.optString(i);
            m.put(k, new CardWords(w.optString("l"), w.optString("m"), side).with(Figure.of(w.optJSONObject("g"))));
        }
        return m;
    }
}
