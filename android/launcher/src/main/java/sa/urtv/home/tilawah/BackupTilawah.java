package sa.urtv.home.tilawah;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 4.4 «نسخة احتياطية»: what the backup needs from «تلاوة»: the duas as text and back, and the station number in today's order. */
public final class BackupTilawah {
    private BackupTilawah() { }

    /** how a file's «a:ID» sound is found here (BackupRule.duaSound) */
    public interface Sounds { String here(String sound, String file, Map<Integer, String> files); }

    /** a station number saved before 4.3.1 is moved first, so the backup and the TV count the same way */
    public static void migrate(Context c) { new Prefs(c).station(); }

    /** the adhan's choices came back from a backup: the hidden prayers the home remembers are read again */
    public static void refresh(Context c) { Prefs p = new Prefs(c); sa.urtv.home.IqamaMinutes.cache(p.iqamaMinutes()); PrayerScreen.cache(p.hideMask()); }

    /** the duas by their id, without what only this TV knows (when each last played); "" when there is none */
    public static String duas(Context c) {
        List<DuaStore.Dua> all = DuaStore.list(c);
        if (all.isEmpty()) return "";
        Collections.sort(all, (a, b) -> Integer.compare(a.id, b.id));
        JSONArray out = new JSONArray();
        try {
            for (DuaStore.Dua d : all) {
                AudioStore.Item own = null;
                if (d.sound.startsWith("a:")) for (AudioStore.Item it : AudioStore.list(c)) if (d.sound.equals("a:" + it.id)) own = it;
                out.put(new JSONObject().put("id", d.id).put("name", d.name.replace("://", " ")).put("sound", d.sound)
                        .put("file", own == null ? "" : own.name.replace("://", " ")).put("rule", d.rule.text()).put("volume", d.volume)
                        .put("over", d.overOthers).put("on", d.on).put("fade", d.fade));
            }
        } catch (JSONException e) {
            return "";
        }
        return out.toString();
    }

    /** the list of a backup takes the place of the TV's, in one commit; false when it does not read or could not be written */
    public static boolean restoreDuas(Context c, String text, Sounds sounds) {
        Map<Integer, String> files = new LinkedHashMap<>();
        for (AudioStore.Item it : AudioStore.list(c)) files.put(it.id, it.name.replace("://", " "));
        Map<Integer, Long> played = new LinkedHashMap<>();
        for (DuaStore.Dua d : DuaStore.list(c)) played.put(d.id, d.lastDue);
        SharedPreferences sp = c.getSharedPreferences("duas", Context.MODE_PRIVATE);
        JSONArray out = new JSONArray();
        List<Integer> ids = new ArrayList<>();
        int next = sp.getInt("next", 1);
        try {
            JSONArray in = new JSONArray(text);
            for (int i = 0; i < in.length() && ids.size() < DuaStore.MAX; i++) {
                JSONObject o = in.getJSONObject(i);
                int id = o.getInt("id");
                if (id <= 0 || id > 1_000_000 || ids.contains(id) || DuaRule.parse(o.optString("rule", "")) == null) continue;
                String sound = sounds.here(o.optString("sound", ""), o.optString("file", ""), files);
                ids.add(id);
                next = Math.max(next, id + 1);
                out.put(new JSONObject().put("id", id).put("name", o.optString("name", "")).put("sound", sound).put("rule", o.getString("rule"))
                        .put("volume", o.optInt("volume", 30)).put("over", o.optBoolean("over", false)).put("on", o.optBoolean("on", true) && !sound.isEmpty())
                        .put("last", played.containsKey(id) ? (long) played.get(id) : 0L).put("fade", o.optBoolean("fade", true)).put("fresh", false));
            }
        } catch (JSONException e) {
            return false;
        }
        if (!sp.edit().putString("items", out.toString()).putInt("next", next).commit()) return false;
        DuaScheduler.schedule(c);
        return true;
    }
}
