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
            m.put(k, new CardWords(w.optString("l"), w.optString("m"), side));
        }
        return m;
    }
}
