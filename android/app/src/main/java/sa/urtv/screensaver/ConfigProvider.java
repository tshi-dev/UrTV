package sa.urtv.screensaver;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;

import java.io.File;
import java.io.FileNotFoundException;

import java.util.ArrayList;
import java.util.List;

/**
 * Hands the launcher (same signing key, see READ_CONFIG in the manifest) what its home-screen card needs:
 * the page settings as a URL fragment, which card to show ("none" = off) and whether the greeting is on ("1"/"0").
 *
 * «المهام»: content://sa.urtv.screensaver.config/tasks lists the tasks (i from 1, t, done, at). The launcher
 * may also change them, which needs WRITE_TASKS (signature, same key as READ_CONFIG):
 *   insert  ContentValues t = the text               -> .../tasks/N, or null when refused (empty, full)
 *           with due (epoch ms), bf (minutes before: 0 10 30 60), rp (repeat 0 no 1 daily 2 weekly), snd (chime 0/1), wh (0 both, 1 screensaver, 2 home): a reminder
 *   update  ContentValues id = ID (or i = N)         -> 1 when that task is marked done (a repeating reminder moves to its next time)
 *           id with due (0 = none) bf rp snd wh      -> 1 when that task's reminder is set;  id with snooze = minutes -> 1 when its card is asked again then
 *   query   also due, bf, rp, snd, wh, sn (the snooze time) after id; an older launcher reads the first five
 *   delete  .../tasks/id/ID (or .../tasks/N)         -> 1 when that task is gone
 * N is the place in the list, which moves when the list does; id is the task's own and stays (the screens use it, `list` shows N).
 *
 * «صوري»: the owner's own photos (Own). query .../own gives n (how many), mode (mix|only) and rev (changes whenever
 * the photos do); openFile .../own/N opens photo N (1..n) read-only, which READ_CONFIG allows the launcher. Nothing
 * else can be read or written there. .../own-in takes the next photo from the shell (`content write`), which the
 * manifest lets in with DUMP, as for SaverReceiver; SaverReceiver PHOTOS then checks and keeps it.
 *
 * 4.3: query .../homepacks gives the packs the home's wallpaper rotates (id, n, ours, rev; id "" and n 0 when none); openFile .../homepack/ID/N opens photo N of one of them, read only.
 *
 * .../nextmatch: one row (line) with the followed teams' next match, none when there is none (the home's «الوضع البسيط»).
 *
 * .../opening?photo=KEY&w=W&h=H: one row (clock, dark, veil) when the screensaver would open on that photo of the home (R-1450), none when not. With &go=1: no row, the photo is
 * begun with for the start that is on its way.
 *
 * .../dreaming: one row (dreaming 1|0), whether the dream or its preview is on the screen (the home's «الأذان على شاشة التوقف فقط»).
 *
 * «تحكم من الجوال» (the launcher's phone control) uses call(), and only with PHONE_SETTINGS (signature, same key):
 *   phone_state                         -> city, home_cards (list), panels (codes) and panel_names (Arabic, same order), idle (minutes), lang (ar|en)
 *   phone_set  extras city, home_panel, idle, lang -> ok (and idle_denied when the TV does not let this app change the idle time), the same checks as SaverReceiver SET (it is that code)
 *              also stocks and markets: the home's «الأسواق» page («أضف إلى قائمتي», «أظهره في شريط الأسواق»); the phone's API never sends them
 *   phone_cities  arg = words           -> cities: the built-in names that match (at most 20)
 *   clean_mask (READ_CONFIG)  extras mask 0|1|2 -> «الوضع البسيط» as the home has it now (CleanMask)
 *   guests_mask (READ_CONFIG)  extras mask 0|1 -> «وضع الضيوف» as the home has it now (GuestsMask)
 *   asleep_mask (READ_CONFIG)  extras until = its end, by the time since the TV started, 0 for off -> «البيت نايم» (Asleep)
 *   eid_mask (READ_CONFIG)  extras eid = the page's words -> «تهنئة العيد» as the home has it now (EidMask)
 *   turn_people (READ_CONFIG) -> names («دور مين؟», TurnPeople)
 *   school_mask (READ_CONFIG)  extras on 0|1 -> «صباح المدرسة» as the home has it now (SchoolMask)
 *   games_copy (READ_CONFIG) -> copy: the games' settings; phone_games_restore  extras copy -> written (GamesCopy, 4.4 «نسخة احتياطية»)
 *   phone_backup_restore  extras copy (SettingsCopyRule's text) -> written: how many values were written, -1 for none (4.4 «نسخة احتياطية»)
 * Nothing else can be set this way.
 *
 * 4.4, for the move to one app (MoveExportRule; nothing calls it yet): call «move_export» -> list (JSON), then openFile .../move/NAME for a listed NAME,
 * read only. Both need READ_CONFIG and a caller signed with our key.
 */
public class ConfigProvider extends ContentProvider {
    @Override public boolean onCreate() { return true; }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] args, String sort) {
        if (uri != null && "dreaming".equals(uri.getLastPathSegment())) {   // the home's «الأذان على شاشة التوقف فقط»: is the dream (or its preview) on the screen now
            MatrixCursor d = new MatrixCursor(new String[] {"dreaming"});
            d.addRow(new Object[] {Showing.now() ? 1 : 0});
            return d;
        }
        Prefs p = new Prefs(getContext());
        if (uri != null && uri.getPathSegments().size() == 1 && "homepacks".equals(uri.getPathSegments().get(0))) {   // the home's wallpaper: which packs (id, photos), whether ours is in, and a revision that moves with the set
            MatrixCursor h = new MatrixCursor(new String[] {"id", "n", "ours", "rev"});
            java.util.Map<String, Integer> set = p.homePacks();
            String rev = String.valueOf(p.homePacksRev().hashCode());
            if (set.isEmpty()) h.addRow(new Object[] {"", 0, p.homeOurs() ? 1 : 0, rev});
            for (java.util.Map.Entry<String, Integer> e : set.entrySet()) h.addRow(new Object[] {e.getKey(), e.getValue(), p.homeOurs() ? 1 : 0, rev});
            return h;
        }
        if (uri != null && uri.getPathSegments().size() == 1 && "nextmatch".equals(uri.getPathSegments().get(0))) {   // «الوضع البسيط»: the followed teams' next match in one line, asked only while its switch is on
            MatrixCursor m = new MatrixCursor(new String[] {"line"});
            String line = NextMatch.cached(getContext(), p, null);
            if (line != null) m.addRow(new Object[] {line});
            return m;
        }
        if (uri != null && uri.getPathSegments().size() == 1 && "opening".equals(uri.getPathSegments().get(0))) {   // R-1450: would the screensaver open on this photo of the home (?photo=, ?w=, ?h=), and where its clock stands; no row: no
            MatrixCursor o = new MatrixCursor(new String[] {"clock", "dark", "veil"});
            String[] row = null;
            if ("1".equals(uri.getQueryParameter("go"))) {   // the press: the start is on its way, its photo is begun with now
                try { SaverOpening.early(getContext(), String.valueOf(uri.getQueryParameter("photo")), Integer.parseInt(String.valueOf(uri.getQueryParameter("w")))); } catch (RuntimeException e) { }
                return o;
            }
            try { row = SaverOpening.forHome(getContext(), uri.getQueryParameter("photo"), Integer.parseInt(String.valueOf(uri.getQueryParameter("w"))), Integer.parseInt(String.valueOf(uri.getQueryParameter("h")))); }
            catch (RuntimeException e) { }   // a question that is none
            if (row != null) o.addRow(row);
            return o;
        }
        if (isOwn(uri)) {
            MatrixCursor o = new MatrixCursor(new String[] {"n", "mode", "rev", "dates", "home", "dark"});
            StringBuilder dates = new StringBuilder();   // «ألبوم صوري»: the day each photo was taken, comma separated, in the list's order, empty where nobody knew; read (a small file each) only when the query asks for it
            int count = Own.count(getContext());
            if (projection == null || java.util.Arrays.asList(projection).contains("dates")) for (int k = 1; k <= count; k++) dates.append(k > 1 ? "," : "").append(Own.date(getContext(), k));
            o.addRow(new Object[] {count, Own.mode(getContext()), p.ownRev(), dates.toString(), p.homeMineEffective(), p.nightPics() ? OwnDark.list(getContext()) : ""});   // «dark»: 4.4 «صور ليلية», the numbers of the dark ones (each measured once; never on the UI thread); «home»: what the HOME does with «صوري» (its own choice, else the mode above)
            return o;
        }
        if (isTasks(uri)) {
            MatrixCursor t = new MatrixCursor(new String[] {"i", "t", "done", "at", "id", "due", "bf", "rp", "snd", "wh", "sn", "tz"});
            List<Task> all = p.tasks();
            String tz = p.cityTz();   // the zone the repeats count whole days in (the home's alarm plans the next one with it)
            for (int k = 0; k < all.size(); k++) {
                Task x = all.get(k);
                t.addRow(new Object[] {k + 1, x.text, x.done ? 1 : 0, x.at, x.id, x.due, x.before, x.repeat, x.sound ? 1 : 0, x.where, x.snooze, tz});
            }
            return t;
        }
        synchronized (Prefs.LOOK_LOCK) {   // 4.5: a look being written is read whole or not at all (Prefs.setPreset), never half
            // home_panel: the first card alone (what an older launcher reads); home_panels: all of them, "a,b,c" or "none"
            List<String> cards = p.homePanels();
            MatrixCursor c = new MatrixCursor(new String[] {"fragment", "home_panel", "greeting", "home_panels", "adhan_bar", "listen_pill", "update_channel", "appearance", "update_bell", "watch_next", "look", "home_layout", "fav_bar", "pages_dark", "pills_hidden", "look_tweaks", "match_app", "page_zone", "city_chosen", "lite", "scene_packs", "scene_stay", "scene_time", "scene_weather", "home_bg", "home_clock", "apps_style", "key_apps", "kickoff", "greeting_name", "ui_smooth", "glass_size", "glass_rows", "card_fit", "apps_align", "lite_asked", "cards_place", "look_id", "room"});
            c.addRow(new Object[] {p.fragment() + ClockCheck.fragment(getContext()), cards.isEmpty() ? "none" : cards.get(0), p.greeting() ? "1" : "0", p.homePanel(), p.adhanBar() ? "1" : "0", p.listenPill() ? "1" : "0", p.updateChannel(), p.appearance(), p.updateBell() ? "1" : "0", p.watchNext() ? "1" : "0", p.look(), p.homeLayout(), p.favBar(), p.pagesDark() ? "1" : "0", p.pillsHidden(), p.tweaks(), p.matchApp(), p.pageZone(), p.cityChosen() ? "1" : "0", p.lite(), Prefs.join(p.scenePacks(), ","), p.sceneStay(), p.sceneByTime() ? "1" : "0", p.sceneByWeather() ? "1" : "0", p.homeBg(), p.homeClock(), p.appsStyle(), p.keyApps(), p.kickoffColumn(), p.greetingName(), p.uiSmooth() ? "1" : "0", p.glassSize(), p.glassRows(), cardFit(p, cards), p.appsAlign(), p.liteAsked() ? "1" : "0", p.cardsPlace(), LookKeep.id(LookKeep.read(p)), p.roomLine()});
            return c;
        }
    }

    @Override public String getType(Uri uri) { return null; }

    static final String PHONE_PERMISSION = "sa.urtv.screensaver.PHONE_SETTINGS";

    @Override
    public Bundle call(String method, String arg, Bundle extras) {
        if ("settings_copy".equals(method)) {   // 4.4: the home keeps a copy of the settings (SettingsCopy), for a reinstall of this app
            Context c = getContext();
            if (c == null || c.checkCallingPermission("sa.urtv.screensaver.READ_CONFIG") != android.content.pm.PackageManager.PERMISSION_GRANTED)
                throw new SecurityException("the home only");
            Bundle out = new Bundle();
            out.putString("copy", SettingsCopy.export(c));
            return out;
        }
        if ("clear_cache".equals(method)) {   // 4.6 «تنظيف التلفزيون» in the home while debugging is off: this app's temporary files, the same ones as «مسح الملفات المؤقتة»
            Context c = getContext();
            if (c == null || c.checkCallingPermission("sa.urtv.screensaver.READ_CONFIG") != android.content.pm.PackageManager.PERMISSION_GRANTED)
                throw new SecurityException("the home only");
            Bundle out = new Bundle();
            out.putLong("bytes", CacheSweep.clear(SettingsActivity.ownCaches(c)));
            return out;
        }
        if ("clean_mask".equals(method)) {   // 4.4 «الوضع البسيط» was pressed in the home: our copy of it now, not at the next open (CleanMask)
            Context c = getContext();
            if (c == null || c.checkCallingPermission("sa.urtv.screensaver.READ_CONFIG") != android.content.pm.PackageManager.PERMISSION_GRANTED)
                throw new SecurityException("the home only");
            CleanMask.keep(c, extras == null ? -1 : extras.getInt("mask", -1));
            return new Bundle();
        }
        if ("guests_mask".equals(method)) {   // 4.5 «وضع الضيوف» was pressed in the home: our copy of it now (GuestsMask)
            Context c = getContext();
            if (c == null || c.checkCallingPermission("sa.urtv.screensaver.READ_CONFIG") != android.content.pm.PackageManager.PERMISSION_GRANTED)
                throw new SecurityException("the home only");
            GuestsMask.keep(c, extras == null ? -1 : extras.getInt("mask", -1));
            return new Bundle();
        }
        if ("asleep_mask".equals(method)) {   // 4.4 «البيت نايم» was pressed in the home: until when, 0 for off (Asleep)
            Context c = getContext();
            if (c == null || c.checkCallingPermission("sa.urtv.screensaver.READ_CONFIG") != android.content.pm.PackageManager.PERMISSION_GRANTED)
                throw new SecurityException("the home only");
            Asleep.keep(c, extras == null ? -1 : extras.getLong("until", -1));
            return new Bundle();
        }
        if ("eid_mask".equals(method)) {   // 4.5 «تهنئة العيد»: its switch, or the answer to «العيد بكرة؟», in the home: our copy of it now (EidMask)
            Context c = getContext();
            if (c == null || c.checkCallingPermission("sa.urtv.screensaver.READ_CONFIG") != android.content.pm.PackageManager.PERMISSION_GRANTED)
                throw new SecurityException("the home only");
            EidMask.keep(c, extras == null ? null : extras.getString("eid"));
            return new Bundle();
        }
        if ("turn_people".equals(method)) {   // 4.4 «دور مين؟»: the names this TV already has (TurnPeople)
            Context c = getContext();
            if (c == null || c.checkCallingPermission("sa.urtv.screensaver.READ_CONFIG") != android.content.pm.PackageManager.PERMISSION_GRANTED)
                throw new SecurityException("the home only");
            return TurnPeople.names(c);
        }
        if ("school_mask".equals(method)) {   // 4.5 «صباح المدرسة»: its switch in the home: our copy of it now (SchoolMask)
            Context c = getContext();
            if (c == null || c.checkCallingPermission("sa.urtv.screensaver.READ_CONFIG") != android.content.pm.PackageManager.PERMISSION_GRANTED)
                throw new SecurityException("the home only");
            SchoolMask.told(c, extras != null && extras.getInt("on") == 1);
            return new Bundle();
        }
        if ("counts_on".equals(method)) {   // 4.4 «إحصائية الاستخدام»: where the QR code of Zadhm's page in the home leads (docs/COUNTS.md)
            Context c = getContext();
            if (c == null || c.checkCallingPermission("sa.urtv.screensaver.READ_CONFIG") != android.content.pm.PackageManager.PERMISSION_GRANTED)
                throw new SecurityException("the home only");
            Bundle out = new Bundle();
            out.putString("link", Counts.link(c, "zadhm", ""));
            return out;
        }
        if ("move_export".equals(method)) {
            Context c = getContext();
            if (c == null || !MoveExport.callerAllowed(c)) throw new SecurityException("our apps only");
            Bundle out = new Bundle();
            out.putString("list", MoveExport.list(c));
            return out;
        }
        if ("games_copy".equals(method)) {   // 4.4 «نسخة احتياطية»: the games' settings (GamesCopy), as text
            Context c = getContext();
            if (c == null || c.checkCallingPermission("sa.urtv.screensaver.READ_CONFIG") != android.content.pm.PackageManager.PERMISSION_GRANTED)
                throw new SecurityException("the home only");
            java.util.Map<String, java.util.Map<String, ?>> files = new java.util.HashMap<>();
            for (String f : GamesCopy.FILES) files.put(f, c.getSharedPreferences(f, Context.MODE_PRIVATE).getAll());
            Bundle out = new Bundle();
            out.putString("copy", SettingsCopyRule.encode(GamesCopy.flat(files)));
            return out;
        }
        if (method == null || !method.startsWith("phone_")) return super.call(method, arg, extras);
        Context c = getContext();
        if (c.checkCallingPermission(PHONE_PERMISSION) != android.content.pm.PackageManager.PERMISSION_GRANTED)
            throw new SecurityException("phone control only");
        Prefs p = new Prefs(c);
        Bundle out = new Bundle();
        switch (method) {
            case "phone_backup_restore": {   // 4.4 «نسخة احتياطية»: what the person confirmed on the home's screen (SettingsCopy.applyBackup)
                out.putInt("written", SettingsCopy.applyBackup(c, extras == null ? null : extras.getString("copy")));
                return out;
            }
            case "phone_games_restore": {   // 4.4 «نسخة احتياطية»: the games' settings the person confirmed on the home's screen
                java.util.Map<String, Object> vals = SettingsCopyRule.decodeBackup(extras == null ? null : extras.getString("copy"));
                int n = vals == null ? -1 : 0;
                if (vals != null) for (java.util.Map.Entry<String, java.util.Map<String, Object>> file : GamesCopy.split(vals).entrySet()) {
                    android.content.SharedPreferences.Editor e = c.getSharedPreferences(file.getKey(), Context.MODE_PRIVATE).edit();
                    for (java.util.Map.Entry<String, Object> v : file.getValue().entrySet()) {
                        Object x = v.getValue();
                        if (x == null) e.remove(v.getKey());
                        else if (x instanceof Boolean) e.putBoolean(v.getKey(), (Boolean) x);
                        else if (x instanceof Integer) e.putInt(v.getKey(), (Integer) x);
                        else e.putString(v.getKey(), (String) x);
                        n++;
                    }
                    if (!e.commit()) { n = -1; break; }
                }
                out.putInt("written", n);
                return out;
            }
            case "phone_photo_add": {   // 4.3: «صوري» from a paired phone (the launcher's /api/photo): a JPEG the phone re-encoded
                byte[] jpeg = extras == null ? null : JpegMeta.strip(extras.getByteArray("jpeg"));
                String why = jpeg == null || jpeg.length == 0 ? "no photo" : jpeg.length > Own.MAX_BYTES ? "too large"
                        : Own.cameraData(jpeg) ? "camera data" : Own.count(c) >= Own.max(c) && !Own.sameBytes(c, jpeg) ? "full" : null;
                if (why == null) {
                    File dir = Own.dir(c);
                    try {
                        if (!dir.isDirectory() && !dir.mkdirs()) throw new java.io.IOException("no folder");
                        try (java.io.OutputStream o = new java.io.FileOutputStream(Own.incoming(c))) { o.write(jpeg); }
                        why = Own.add(c, Own.incoming(c), extras.getString("taken", ""));   // 4.4: the day it was taken, the one thing the phone says of it
                    } catch (java.io.IOException e) {
                        Own.incoming(c).delete();
                        why = "no room";
                    }
                }
                out.putString("result", why == null ? "photo_added" : "photo_refused");
                out.putString("why", why == null ? "" : why);
                out.putInt("count", Own.count(c));
                out.putInt("max", Own.max(c));
                return out;
            }
            case "phone_photo_list": {   // 4.4: the photos on the TV for the phone's «صوري»: each one's pick (OwnPick: its number and file time)
                int n = Own.count(c);
                String[] ids = new String[n];
                for (int i = 1; i <= n; i++) ids[i - 1] = OwnPick.id(i, Own.stamp(c, i));
                out.putStringArray("ids", ids);
                out.putInt("count", n);
                out.putInt("max", Own.max(c));
                return out;
            }
            case "phone_photo_thumb": {   // 4.4: a small JPEG of the picked photo (arg: its pick); nothing when the pick names no photo now
                OwnPick pick = OwnPick.parse(arg);
                if (pick != null && pick.same(Own.count(c), Own.stamp(c, pick.n))) {
                    byte[] jpeg = Own.thumbJpeg(c, pick.n);
                    if (jpeg != null) out.putByteArray("jpeg", jpeg);
                }
                return out;
            }
            case "phone_photo_del": {   // 4.4: deletes the picked photo (arg: its pick) and its mask; «photo_moved» when the pick names no photo now
                boolean done = Own.deletePick(c, OwnPick.parse(arg));
                out.putString("result", done ? "photo_deleted" : "photo_moved");
                out.putInt("count", Own.count(c));
                return out;
            }
            case "phone_photo_mask": {   // 4.4: the mask of the photo the same phone just added (the launcher's /api/photo-mask), a PNG
                byte[] png = extras == null ? null : extras.getByteArray("png");
                String why = png == null || png.length == 0 || png.length > 1_000_000 ? "bad" : Own.addMask(c, png);
                out.putString("result", why == null ? "mask_added" : "mask_refused");
                out.putString("why", why == null ? "" : why);
                return out;
            }
            case "phone_state": {
                ArrayList<String> codes = new ArrayList<>(), names = new ArrayList<>();
                for (String[] x : Prefs.PANELS) { codes.add(x[0]); names.add(x[1]); }
                out.putString("city", p.city()[0]);
                out.putStringArrayList("home_cards", new ArrayList<>(p.homePanels()));
                out.putStringArrayList("panels", codes);
                out.putStringArrayList("panel_names", names);
                out.putString("idle", String.valueOf(Prefs.idleMs(c) / 60000));
                out.putString("idle_s", String.valueOf(Prefs.idleMs(c) / 1000));   // the real delay: 45 s is not a whole minute ("idle" says 0)
                out.putString("lang", p.lang());   // «اللغة»: an older screensaver says nothing, and the phone takes that as ar
                out.putString("fav_bar", p.favBar());   // «تطبيقات في الشريط»
                out.putString("card_glass", p.cardGlass());   // R-1420 «زجاج البطاقات»: "" until one is chosen
                return out;
            }
            case "phone_set": {
                if (extras != null && "1".equals(extras.getString("lite_asked"))) { p.setLiteAsked(); out.putBoolean("ok", true); return out; }   // 4.4: «مو الحين» on the home's offer of «الوضع الخفيف»
                android.content.Intent i = new android.content.Intent();
                for (String k : new String[] {"city", "home_panel", "idle", "lang", "favbar", "cardglass"}) if (extras != null && extras.getString(k) != null) i.putExtra(k, extras.getString(k));
                if (extras != null) for (String k : extras.keySet()) if (k.startsWith("room_")) i.putExtra(k, extras.getString(k));   // R-1561: a row of «شكل الشاشة» (SaverReceiver.set checks it)
                // the home's own pages: «الأسواق», «ترتيب الشاشة», the countdown's date (the phone's API never sends these)
                for (String k : new String[] {"stocks", "markets", "lite", "cards_place", "countdown", "cdname", "cdmore"}) if (extras != null && extras.getString(k) != null) i.putExtra(k, extras.getString(k));
                if (extras != null && extras.getString("stocks_page") != null) i.putExtra("stocks_page", extras.getString("stocks_page"));   // R-1106: from the stocks page's own choices
                // the prayer times' minutes, all five at once, from the home's «الجوال والأذان» (an accepted phone); SaverReceiver.set checks them again
                if (extras != null && extras.getString("prayeradj") != null) { i.putExtra("prayeradj", extras.getString("prayeradj")); for (String k : PrayerAdj.KEYS) if (extras.getString("adj_" + k) != null) i.putExtra("adj_" + k, extras.getString("adj_" + k)); }
                for (String k : IftarSetting.KEYS) if (extras != null && extras.getString(k) != null) i.putExtra(k, extras.getString(k));   // 4.5: and «رمضان في البيت»
                String r = SaverReceiver.set(c, p, i);
                out.putBoolean("ok", r.startsWith("saved"));
                out.putBoolean("idle_denied", r.startsWith("error: idle not allowed"));
                return out;
            }
            case "phone_khatma": return KhatmaStore.call(c, arg, extras);   // 4.5 «ختمة البيت»: the home's page and the phones, one change at a time (KhatmaRule)
            case "phone_follow": {   // «تابع» on «مباريات اليوم» (the launcher's MatchesActivity): arg "id:EnglishName", as saver.sh teams takes it
                String[] kv = arg == null ? new String[0] : arg.split(":", 2);
                boolean ok = kv.length == 2 && kv[0].matches("\\d{1,9}");
                if (ok) {
                    TeamSearch.Team known = Teams.byId(c, kv[0]);
                    String name = known != null && !known.ar.isEmpty() ? known.ar : kv[1].trim().isEmpty() ? "#" + kv[0] : Arabic.team(c, kv[1].trim());
                    ok = p.addTeam(kv[0], name);
                }
                out.putBoolean("ok", ok);
                return out;
            }
            case "phone_follow_check": {   // 4.4 the launcher's page asks before a «تابع»: "add", "warn" (past the soft limit, the warning not yet answered) or "full"; arg "leagues" or "teams"
                String kind = FollowLimit.LEAGUES.equals(arg) ? FollowLimit.LEAGUES : FollowLimit.TEAMS;
                out.putString("state", FollowLimit.word(p.followState(kind)));
                out.putBoolean("ok", true);
                return out;
            }
            case "phone_follow_warned": {   // 4.4 …and the warning was answered «أضف» on the launcher's page: never asked again, here or there
                String kind = FollowLimit.LEAGUES.equals(arg) ? FollowLimit.LEAGUES : FollowLimit.TEAMS;
                p.setFollowWarned(kind);
                out.putBoolean("ok", true);
                return out;
            }
            case "phone_unfollow": {   // «شيل … من فرقي» on a game's card: arg is the team's id
                out.putBoolean("ok", arg != null && arg.matches("\\d{1,9}") && p.removeTeam(arg));
                return out;
            }
            case "phone_follow_league": {   // 4.3.3 «تابع» a league on «المباريات» (or the home's kept one): arg "id|ar|en"; false when there already or full
                String[] kv = arg == null ? new String[0] : arg.split("\\|", -1);
                out.putBoolean("ok", kv.length == 3 && p.addLeague(kv[0], kv[1], kv[2]));
                return out;
            }
            case "phone_unfollow_league": {   // 4.3.3 its «ألغِ متابعة»: arg "id|en"
                String[] kv = arg == null ? new String[0] : arg.split("\\|", -1);
                out.putBoolean("ok", kv.length == 2 && p.removeLeague(kv[0], kv[1]));
                return out;
            }
            case "phone_cities": {
                ArrayList<String> names = new ArrayList<>();
                for (String[] city : CityMatch.find(arg == null ? "" : arg)) if (names.size() < 20) names.add(city[0]);
                out.putStringArrayList("cities", names);
                return out;
            }
            default:
                return super.call(method, arg, extras);
        }
    }

    private static boolean isOwn(Uri uri) {
        return uri != null && uri.getPathSegments().size() == 1 && "own".equals(uri.getPathSegments().get(0));
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        Context c = getContext();
        java.util.List<String> seg = uri.getPathSegments();
        if (seg.size() >= 2 && "move".equals(seg.get(0))) {
            File f = "r".equals(mode) && MoveExport.callerAllowed(c) ? MoveExport.open(android.text.TextUtils.join("/", seg.subList(1, seg.size()))) : null;
            if (f == null) throw new FileNotFoundException();
            return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
        }
        if (seg.size() == 2 && "own".equals(seg.get(0)) && "r".equals(mode)) {
            int n;
            try { n = Integer.parseInt(seg.get(1)); } catch (NumberFormatException e) { throw new FileNotFoundException(); }
            if (n < 1 || n > Own.count(c)) throw new FileNotFoundException();
            return ParcelFileDescriptor.open(Own.file(c, n), ParcelFileDescriptor.MODE_READ_ONLY);
        }
        if (seg.size() == 3 && "own".equals(seg.get(0)) && "mask".equals(seg.get(2)) && "r".equals(mode)) {   // 4.4 .../own/N/mask: photo N's mask, when it has one
            int n;
            try { n = Integer.parseInt(seg.get(1)); } catch (NumberFormatException e) { throw new FileNotFoundException(); }
            if (n < 1 || n > Own.count(c) || !Own.mask(c, n).isFile()) throw new FileNotFoundException();
            return ParcelFileDescriptor.open(Own.mask(c, n), ParcelFileDescriptor.MODE_READ_ONLY);
        }
        if (seg.size() == 3 && "homepack".equals(seg.get(0)) && "r".equals(mode)) {   // .../homepack/ID/N: photo N of a pack the home rotates, read only
            String id = seg.get(1);
            int n;
            try { n = Integer.parseInt(seg.get(2)); } catch (NumberFormatException e) { throw new FileNotFoundException(); }
            Integer count = new Prefs(c).homePacks().get(id);
            if (count == null || n < 1 || n > count) throw new FileNotFoundException();
            File f = PackStore.photo(c, id, n);
            if (!f.isFile()) throw new FileNotFoundException();
            return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
        }
        if (seg.size() == 2 && "page".equals(seg.get(0)) && "r".equals(mode)) {   // the home card's page (the launcher's HomePage)
            File f = sharedPage(c, seg.get(1));
            if (f == null) f = sharedPart(c, seg.get(1));
            if (f == null) throw new FileNotFoundException();
            return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
        }
        if (seg.size() == 1 && "own-in".equals(seg.get(0)) && mode.contains("w") && !mode.contains("a")) {
            File dir = Own.dir(c);
            if (!dir.isDirectory() && !dir.mkdirs()) throw new FileNotFoundException();
            return ParcelFileDescriptor.open(Own.incoming(c), ParcelFileDescriptor.MODE_WRITE_ONLY
                | ParcelFileDescriptor.MODE_CREATE | ParcelFileDescriptor.MODE_TRUNCATE);
        }
        throw new FileNotFoundException();
    }

    /**
     * .../page/tv.html (or tv-en.html): the page this app downloaded (Updater), only when it is newer than the one in this APK and the
     * owner left the automatic update on: the launcher's own copy never gets the page's fixes otherwise (its stocks card stayed stale
     * while this one was fresh). null: nothing newer to share, the launcher keeps its own.
     */
    static File sharedPage(Context c, String name) {
        String lang = "tv-en.html".equals(name) ? Tr.EN : "tv.html".equals(name) ? Tr.AR : null;
        if (lang == null || !new Prefs(c).autoUpdate()) return null;
        File f = Updater.pageFile(c, lang);
        if (!f.isFile() || SaverNet.bad(c, f) || !PageStamp.newer(Updater.fileStamp(f), Updater.assetStamp(c, lang))) return null;
        return f;
    }

    /** .../page/eid.js: a part of that page's code (PageParts), only with the page itself: it is of the same build and lies beside it */
    static File sharedPart(Context c, String name) {
        File page = PageParts.file(name) ? sharedPage(c, Tr.pageName(name.endsWith("-en.js") ? Tr.EN : Tr.AR)) : null, f = page == null ? null : new File(page.getParentFile(), name);
        return f != null && f.isFile() ? f : null;
    }

    private static boolean isTasks(Uri uri) {
        return uri != null && uri.getPathSegments().size() >= 1 && "tasks".equals(uri.getPathSegments().get(0));
    }

    private static int intOf(ContentValues v, String k) {
        Integer n = v.getAsInteger(k);
        return n == null ? 0 : n;
    }

    /** a screen that is up (the dream, the home) starts over with the reminders as they are now */
    private void changed() {
        getContext().sendBroadcast(new Intent(Prefs.CHANGED).setPackage(getContext().getPackageName()));
    }

    @Override
    public Uri insert(Uri uri, ContentValues v) {
        if (!isTasks(uri) || v == null) return null;
        Prefs p = new Prefs(getContext());
        Long due = v.getAsLong("due");
        if (due != null && due > 0) {   // with a reminder: the time, «قبلها بـ» minutes, repeat 0/1/2, chime 0/1, where 0/1/2
            if (p.addReminder(v.getAsString("t"), due, intOf(v, "bf"), intOf(v, "rp"), intOf(v, "snd") == 1, intOf(v, "wh")) != null) return null;
            changed();
        } else if (p.addTask(v.getAsString("t")) != null) return null;
        return Uri.withAppendedPath(uri, String.valueOf(p.tasks().size()));
    }

    @Override
    public int delete(Uri uri, String s, String[] a) {
        if (!isTasks(uri) || uri.getPathSegments().size() < 2) return 0;
        List<String> seg = uri.getPathSegments();
        try {
            Prefs p = new Prefs(getContext());
            if (seg.size() == 3 && "id".equals(seg.get(1))) return p.deleteTaskId(Long.parseLong(seg.get(2))) ? 1 : 0;
            return p.deleteTask(Integer.parseInt(uri.getLastPathSegment())) ? 1 : 0;
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    @Override
    public int update(Uri uri, ContentValues v, String s, String[] a) {
        if (!isTasks(uri) || v == null) return 0;
        Prefs p = new Prefs(getContext());
        Long id = v.getAsLong("id");
        if (id != null && v.getAsLong("due") != null) {   // «ذكّرني» of one task: the reminder is set (due 0 takes it off)
            boolean ok = p.remindTaskId(id, v.getAsLong("due"), intOf(v, "bf"), intOf(v, "rp"), intOf(v, "snd") == 1, intOf(v, "wh"));
            if (ok) changed();
            return ok ? 1 : 0;
        }
        if (id != null && v.getAsInteger("snooze") != null) {   // «ذكّرني بعد ١٠ دقائق»
            boolean ok = p.snoozeTaskId(id, v.getAsInteger("snooze"));
            if (ok) changed();
            return ok ? 1 : 0;
        }
        if (id != null) {
            boolean ok = p.doneTaskId(id);
            if (ok) changed();
            return ok ? 1 : 0;
        }
        if (v.getAsInteger("i") == null) return 0;
        return p.doneTask(v.getAsInteger("i")) ? 1 : 0;
    }

    /**
     * 4.4 beta 2 the full looks: each home card slot's decision for the look and the background (CardFit.decide: "" fits, wide, row4, picks, no),
     * comma-separated in the order of home_panels. The home and the page read only this, never their own copy of the table.
     */
    static String cardFit(Prefs p, List<String> cards) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < cards.size(); i++) {
            if (i > 0) b.append(',');
            b.append(CardFit.decide(cards.get(i), p.cardLook(), p.homeBg()));
        }
        return b.toString();
    }
}
