package sa.urtv.home.tilawah;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import sa.urtv.home.GuestsNow;
import sa.urtv.home.IqamaMinutes;
import sa.urtv.home.LinkedNames;
import sa.urtv.home.S;

/**
 * «الجوال والأذان»: the adhan from an accepted phone. Both ways in give the same order here: the phone page of the home's network (/api/adhan, "home") and a linked
 * phone (LinkedPhones, closed with its own key). Nothing works until somebody said yes on the TV (AdhanPhoneActivity), asked once for each phone; AdhanPhoneRule judges
 * every value. A change is one press: what was there before it is kept, and one press here or on the phone brings it back. Files are «صوتياتي»'s (AudioStore: checked there);
 * a prayer whose file is gone or will not play has the chosen muezzin (PrayerSound, MusicService). No name, time or place of anybody is written to the log.
 * Called off the UI thread (the phone's server and socket threads).
 */
public final class AdhanPhone {
    private AdhanPhone() { }

    private static final Uri SAVER = Uri.parse("content://sa.urtv.screensaver.config");
    static final Handler MAIN = new Handler(Looper.getMainLooper());

    /** the question on its way to the screen: one at a time */
    private static volatile String askWho;
    private static volatile long askAt;

    private static SharedPreferences sp(Context c) { return c.getApplicationContext().getSharedPreferences("adhan_phone", Context.MODE_PRIVATE); }

    static String may(Context c, String who) { return AdhanPhoneRule.may(sp(c).getString("may", ""), who); }

    /** counts from this moment; written to the disk at once on a thread of its own, so a «no» is still one after the power goes, and the remote does not wait for it (R-1628) */
    static synchronized void allow(Context c, String who, Boolean may) {
        final SharedPreferences all = sp(c);
        all.edit().putString("may", AdhanPhoneRule.with(all.getString("may", ""), who, may)).apply();
        new Thread(() -> all.edit().commit(), "adhan-phone-keep").start();   // an empty commit writes what apply() put in line, now
        if (who.equals(askWho)) askWho = null;
    }

    static String asking() { return AdhanPhoneRule.fresh(askAt, System.currentTimeMillis()) ? askWho : null; }
    static String askingName() { String who = askWho; return name(who == null ? AdhanPhoneRule.HOME : who); }
    static void askLater() { askWho = null; }

    /** how a phone is called on this TV: a linked one by the name it has here, the others «جوال البيت» */
    static String name(String who) {
        if (AdhanPhoneRule.HOME.equals(who)) return S.t("جوال البيت");
        String n = LinkedNames.all().get(who);
        return n == null ? S.t("جوال مرتبط") : n;
    }

    // ---- the orders

    /** @param linked it came closed with a linked phone's key (small pieces, FAR_MAX)   @param front our own screen that is in front, null when another app is */
    public static Map<String, Object> order(Context context, String who, boolean linked, Map<String, Object> v, Activity front) {
        final Context c = context.getApplicationContext();
        S.init(c);
        if (GuestsNow.on(c)) return fail("guests");
        String op = String.valueOf(v.get("op")), may = may(c, who);
        if ("ask".equals(op) && "ask".equals(may)) return ask(c, who, front);
        if (!"yes".equals(may)) return map("ok", true, "can", who.equals(asking()) ? "wait" : may);
        Prefs prefs = new Prefs(c);
        switch (op) {
            case "get": case "ask": return state(c, prefs, linked);
            case "save": return save(c, prefs, who, v, linked, front);
            case "undo": return undo(c, prefs, who, linked, front);
            case "piece": return piece(c, who, v, linked);
            case "name": AudioStore.rename(c, number(v, "id"), String.valueOf(v.get("name"))); return state(c, prefs, linked);
            case "delete": {
                AudioStore.Item it = AudioStore.get(c, number(v, "id"));
                if (it == null) return fail("not_found");
                AudioUse.forget(c, it.id);
                AudioStore.remove(c, it.id);
                say(c, S.t("انحذفت: %s", it.name), front);   // R-1629: a deleted recording does not come back, so nothing here says it can
                return state(c, prefs, linked);
            }
            case "reciters": return reciters(c);
            case "later": {
                String list = String.valueOf(v.get("list"));
                if (!LaterList.whole(list)) return fail("bad");
                prefs.setLater(list);
                return state(c, prefs, linked);
            }
            case "play": {
                String item = String.valueOf(v.get("item"));
                if (MusicService.adhanLive()) return fail("busy");   // never over an adhan
                if ("later".equals(item) ? LaterList.first(prefs.later()) == null : !playable(c, item)) return fail("not_found");
                MusicService.playItem(c, item);
                return map("ok", true);
            }
            case "player": {
                if (MusicService.adhanLive()) return fail("busy");   // an adhan has its own stop, and it is not this one
                switch (String.valueOf(v.get("do"))) {
                    case "pause": MusicService.fromPhone(c, MusicService.ACTION_PAUSE); break;
                    case "resume": MusicService.fromPhone(c, MusicService.ACTION_RESUME); break;
                    case "next": MusicService.fromPhone(c, MusicService.ACTION_NEXT); break;
                    default: MusicService.fromPhone(c, MusicService.ACTION_STOP); break;
                }
                return map("ok", true);
            }
            default: return fail("bad");
        }
    }

    /** the question goes to the screen when one of ours is there; else the home shows it when it is back (resumed) */
    private static Map<String, Object> ask(Context c, String who, Activity front) {
        String now = asking();
        if (now != null && !now.equals(who)) return fail("busy");
        if (now == null) { askWho = who; askAt = System.currentTimeMillis(); }
        if (front != null && !LinkedNames.kids(c)) MAIN.post(() -> question(front));
        return map("ok", true, "can", "wait");
    }

    private static void question(Activity a) {
        if (asking() == null || a.isFinishing() || a.isDestroyed() || AdhanPhoneActivity.open || MusicService.adhanLive()) return;
        try { a.startActivity(new Intent(a, AdhanPhoneActivity.class).putExtra(AdhanPhoneActivity.EXTRA_ASK, true)); } catch (RuntimeException ignored) { }
    }

    /** the home is in front again (its UI thread; two preferences, no disk of ours): a waiting question, or the one line of a change nobody saw */
    public static void resumed(Activity home) {
        if (LinkedNames.kids(home) || GuestsNow.on(home)) return;
        if (asking() != null) { question(home); return; }
        String news = sp(home).getString("news", "");
        if (news.isEmpty()) return;
        sp(home).edit().remove("news").apply();
        sa.urtv.home.Say.make(home, news, Toast.LENGTH_LONG).show();
    }

    // ---- what is there now

    private static Map<String, Object> state(Context c, Prefs prefs, boolean linked) {
        Place place = Place.get(c);
        PrayerTimes t = PrayerTimes.today(c, place);
        List<Object> times = new ArrayList<>(), vol = new ArrayList<>(), sound = new ArrayList<>(), voices = new ArrayList<>(), files = new ArrayList<>(), later = new ArrayList<>();
        for (int p : PrayerTimes.PRAYERS) {
            String[] hm = t.clock[p].split(":");
            times.add(Long.parseLong(hm[0]) * 60 + Long.parseLong(hm[1]));
            vol.add(prefs.prayerVolume(p));
            sound.add(prefs.prayerSound(p));
        }
        for (int i = 1; i <= Adhan.VOICES; i++) voices.add(list((long) i, Adhan.name(i), AdhanVoices.isFajr(i)));
        for (AudioStore.Item it : AudioStore.list(c)) files.add(list((long) it.id, it.name, it.ms / 1000, it.bytes));
        for (String i : LaterList.parse(prefs.later())) later.add(list(i, title(c, i)));
        JSONObject was = undoOf(c);
        return map("ok", true, "can", "yes", "on", prefs.adhanOn(), "times", times, "adj", PrayerAdjust.text(place.adj), "iqama", IqamaMinutes.text(prefs.iqamaMinutes()),
                "volume", prefs.adhanVolumeLevel() == AdhanLevel.TV ? "tv" : String.valueOf(prefs.adhanVolumeLevel()), "vol", vol, "sound", sound,
                "usual", Adhan.name(c, prefs.playVoice(c)), "fajr", Adhan.name(c, prefs.playFajrVoice(c)), "voices", voices, "files", files, "later", later,
                "undo", was == null ? 0L : was.optLong("at", 1), "up", upload, "playing", MusicService.isPlaying(), "shown", MusicService.currentSource() == Prefs.SOURCE_SURAH ? nowTitle(c) : "",
                "piece", (long) AdhanPhoneRule.PIECE, "max", linked ? AdhanPhoneRule.FAR_MAX : AudioRules.fileMax(AudioStore.big(c)), "linked", linked);
    }

    private static String nowTitle(Context c) { return NowPlaying.read(c).title; }

    private static Map<String, Object> reciters(Context c) {
        Catalog cat = Catalog.get(c);
        List<Object> r = new ArrayList<>(), s = new ArrayList<>();
        for (Catalog.Reciter x : cat.reciters) {
            StringBuilder missing = new StringBuilder();
            for (int m : x.missing) missing.append(missing.length() == 0 ? "" : ",").append(m);
            r.add(list(x.id, x.name, missing.toString()));
        }
        for (int i = 1; i <= SurahSet.LAST; i++) s.add(cat.surahName(i));
        return map("ok", true, "r", r, "s", s);
    }

    /** the words of an item of «لوقت لاحق» */
    static String title(Context c, String item) {
        int file = LaterList.file(item);
        if (file > 0) { String n = AudioStore.nameOf(c, file); return n.isEmpty() ? S.t("ملف محذوف") : n; }
        Catalog cat = Catalog.get(c);
        int r = cat.reciterIndex(LaterList.reciter(item));
        String surah = S.t("سورة %s", cat.surahName(LaterList.surah(item)));
        return r < 0 ? surah : surah + S.sep() + cat.reciters.get(r).name;
    }

    static boolean playable(Context c, String item) {
        if (!LaterList.valid(item)) return false;
        int file = LaterList.file(item);
        if (file > 0) return AudioStore.fileOf(c, file).length() > 0;
        int r = Catalog.get(c).reciterIndex(LaterList.reciter(item));
        return r >= 0 && Catalog.get(c).reciters.get(r).has(LaterList.surah(item));
    }

    // ---- a change, and back

    private static Map<String, Object> save(Context c, Prefs prefs, String who, Map<String, Object> v, boolean linked, Activity front) {
        String adj = (String) v.get("adj"), iqama = (String) v.get("iqama"), vol = (String) v.get("vol"), sound = (String) v.get("sound");
        if (adj == null && iqama == null && vol == null && sound == null) return fail("bad");
        // all or nothing: every value is looked at first
        if (adj != null && !AdhanPhoneRule.minutes(adj) || iqama != null && IqamaMinutes.parse(iqama) == null || vol != null && !AdhanPhoneRule.volumes(vol) || sound != null && !AdhanPhoneRule.sounds(sound)) return fail("bad");
        if (sound != null) for (String s : AdhanPhoneRule.five(sound)) {
            int id = PrayerSound.fileId(s);
            if (id < 0) continue;
            AudioStore.Item it = AudioStore.get(c, id);
            if (it == null) return fail("not_found");
            if (it.ms > OwnAdhanText.MAX_MS) return fail("too_long");
        }
        JSONObject before = snapshot(c, prefs);
        if (adj != null && !adjust(c, adj)) return fail("old");
        write(c, prefs, iqama == null ? null : IqamaMinutes.parse(iqama), AdhanPhoneRule.five(vol), AdhanPhoneRule.five(sound));
        JSONObject after = snapshot(c, prefs), kept = new JSONObject();
        try {
            kept.put("at", System.currentTimeMillis()).put("who", who);
            for (String[] x : new String[][] {{"adj", adj}, {"iqama", iqama}, {"vol", vol}, {"sound", sound}})   // only what this phone changed goes back with one press
                if (x[1] != null) kept.put(x[0], before.optString(x[0])).put("set_" + x[0], after.optString(x[0]));
        } catch (JSONException ignored) { }
        sp(c).edit().putString("undo", kept.toString()).commit();
        changed(c, who, front);
        return state(c, prefs, linked);
    }

    private static void write(Context c, Prefs prefs, int[] iqama, String[] vol, String[] sound) {
        if (iqama != null) prefs.setIqamaMinutes(iqama);
        for (int i = 0; i < PrayerTimes.PRAYERS.length; i++) {
            if (vol != null) prefs.setPrayerVolume(PrayerTimes.PRAYERS[i], vol[i]);
            if (sound != null) prefs.setPrayerSound(PrayerTimes.PRAYERS[i], sound[i]);
        }
        AdhanSync.reschedule(c);
        if (sound != null) Adhan.prefetchChosen(c);
    }

    /** the four of them as they stand now, five values each */
    private static JSONObject snapshot(Context c, Prefs prefs) {
        StringBuilder vol = new StringBuilder(), sound = new StringBuilder();
        for (int p : PrayerTimes.PRAYERS) {
            String between = p == PrayerTimes.FAJR ? "" : ",";
            vol.append(between).append(prefs.prayerVolume(p));
            sound.append(between).append(prefs.prayerSound(p));
        }
        JSONObject o = new JSONObject();
        try { o.put("adj", PrayerAdjust.text(Place.get(c).adj)).put("iqama", IqamaMinutes.text(prefs.iqamaMinutes())).put("vol", vol.toString()).put("sound", sound.toString()); }
        catch (JSONException ignored) { }
        return o;
    }

    /** what was there before the last change of a phone; null when there is nothing to go back to */
    static JSONObject undoOf(Context c) {
        String s = sp(c).getString("undo", "");
        if (s.isEmpty()) return null;
        try { return new JSONObject(s); } catch (JSONException e) { return null; }
    }

    static synchronized boolean back(Context c) {
        JSONObject was = undoOf(c);
        if (was == null) return false;
        Prefs prefs = new Prefs(c);
        JSONObject now = snapshot(c, prefs);
        String[] to = new String[4], keys = {"adj", "iqama", "vol", "sound"};
        for (int i = 0; i < 4; i++) to[i] = AdhanPhoneRule.back(now.optString(keys[i]), was.optString("set_" + keys[i]), was.optString(keys[i]));   // what somebody set on the TV since stays theirs
        if (to[0] != null && AdhanPhoneRule.minutes(to[0]) && !adjust(c, to[0])) return false;
        write(c, prefs, IqamaMinutes.parse(to[1]), to[2] != null && AdhanPhoneRule.volumes(to[2]) ? AdhanPhoneRule.five(to[2]) : null, to[3] != null && AdhanPhoneRule.sounds(to[3]) ? AdhanPhoneRule.five(to[3]) : null);
        sp(c).edit().remove("undo").remove("news").commit();
        return true;
    }

    private static Map<String, Object> undo(Context c, Prefs prefs, String who, boolean linked, Activity front) {
        if (undoOf(c) == null) return fail("nothing");
        if (!back(c)) return fail("old");
        say(c, S.t("رجع الأذان مثل ما كان"), front);
        return state(c, prefs, linked);
    }

    /** the prayers' minutes are the screensaver app's («تعديل وقت الصلاة»): written there and read back; false when it did not take them (an older one) */
    private static boolean adjust(Context c, String adj) {
        if (adj.equals(PrayerAdjust.text(Place.get(c).adj))) return true;
        Bundle b = new Bundle();
        b.putString("prayeradj", PrayerAdjust.any(PrayerAdjust.parse(adj)) ? "on" : "off");
        String[] keys = {"fajr", "dhuhr", "asr", "maghrib", "isha"}, five = AdhanPhoneRule.five(adj);
        for (int i = 0; i < keys.length; i++) b.putString("adj_" + keys[i], five[i]);
        try {
            Bundle r = !sa.urtv.home.PhoneApps.saverIsOurs(c) ? null : c.getContentResolver().call(SAVER, "phone_set", null, b);
            if (r == null || !r.getBoolean("ok")) return false;
        } catch (RuntimeException e) { return false; }
        return adj.equals(PrayerAdjust.text(Place.get(c).adj));
    }

    /** the calm line on the TV after a phone changed something: now when one of our screens is there, else the next time the home is */
    private static void changed(Context c, String who, Activity front) {
        say(c, S.t("تغيّر الأذان من %s. تقدر ترجّعه من تلاوة، الجوال والأذان", name(who)), front);
    }

    private static void say(Context c, String line, Activity front) {
        if (front == null || LinkedNames.kids(c)) { sp(c).edit().putString("news", line).commit(); return; }
        sp(c).edit().remove("news").commit();
        MAIN.post(() -> sa.urtv.home.Say.make(c, line, Toast.LENGTH_LONG).show());
    }

    // ---- a file in small closed pieces (a linked phone; the page of the home's network has its own way, /api/audio_piece)

    /** how the last file did: "" none, "check" the TV looks at it, "done:<id>" it is in «صوتياتي», or why not */
    private static volatile String upload = "";
    /** the phone whose file is on its way: only that one adds to it, and only that one starts it over */
    private static volatile String upWho;

    private static Map<String, Object> piece(Context c, String who, Map<String, Object> v, boolean linked) {
        long at = (Long) v.get("at"), size = (Long) v.get("size");
        byte[] data;
        try { data = java.util.Base64.getDecoder().decode((String) v.get("d")); } catch (IllegalArgumentException e) { return fail("bad"); }
        if (data.length == 0 || data.length > AudioRules.CHUNK || at < 0) return fail("bad");
        if (at > 0 && !who.equals(upWho)) return fail("busy");
        if (at == 0) {
            if (who.equals(upWho)) AudioStore.uploadDrop(c);
            String why = AdhanPhoneRule.size(size, linked, AudioRules.fileMax(AudioStore.big(c)), AudioStore.free(c));
            if (why.isEmpty()) why = AudioStore.uploadStart(c, size, String.valueOf(v.get("name")));
            if (!why.isEmpty()) return fail(why);
            upload = "";
            upWho = who;
        }
        if (at + data.length >= size) upload = "check";   // the last one: the TV looks at the whole file on a thread, the phone asks how it went
        String r = AudioStore.uploadPieceLater(c, at, data, done -> upload = done);
        if (!"check".equals(r) && "check".equals(upload)) upload = "";
        if ("order".equals(r)) return map("ok", false, "e", "order", "have", AudioStore.uploadHave(c));   // an answer was lost: the phone goes on from here
        if (!"more".equals(r)) upWho = null;
        if ("check".equals(r)) return map("ok", true, "up", "check");
        return "more".equals(r) ? map("ok", true, "have", at + data.length) : fail(r);
    }

    // ---- small things

    private static int number(Map<String, Object> v, String k) { Object n = v.get(k); return n instanceof Long ? ((Long) n).intValue() : -1; }
    private static List<Object> list(Object... x) { return new ArrayList<>(java.util.Arrays.asList(x)); }
    private static Map<String, Object> fail(String e) { return map("ok", false, "e", e); }
    private static Map<String, Object> map(Object... x) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < x.length; i += 2) m.put((String) x[i], x[i + 1]);
        return m;
    }
}
