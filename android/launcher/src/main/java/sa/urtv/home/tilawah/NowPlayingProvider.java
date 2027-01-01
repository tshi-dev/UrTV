package sa.urtv.home.tilawah;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;

/**
 * What the screensaver's «يُتلى الآن» card asks: one row (playing, title, who) while a surah or a station is playing, no row for
 * anything else (nothing on, paused, the adhan). Read-only; only the screensaver, signed with the same key, may ask (the manifest's
 * READ_NOW_PLAYING). Also ".../adhan": one row (prayer, any_key) while an adhan for a prayer plays, which the screensaver's bar shows; and
 * ".../setup_hold": one row (held 1 or 0), 1 while «إعداد تلفزيوني» waits for the TV's debugging prompt (SaverHold), which the screensaver
 * asks when it starts and then ends at once; and call("stop_adhan"), which ends that adhan (the same permission is checked; a key press on the screensaver is the only caller). The screensaver asks when it starts and then once a minute, so nothing is pushed from here.
 * And ".../setup": one row (running) while «إعداد تلفزيوني» runs a setup (SetupHold): the screensaver steps aside then.
 * And ".../adhan_on": one row (on 1 or 0), the adhan's switch, which the screensaver's settings show on their «الأذان» button. Nothing here
 * changes it: that button opens the adhan's page through the home, behind its family lock.
 * 4.4: ".../ads", one row (takka, zadhm, playing): where the two ads may stand and whether they may move (docs/ADS.md).
 * 4.5: ".../guests", one row (guests 1 or 0), «وضع الضيوف»: on or off, never its Wi-Fi.
 * 4.5: ".../start_app", one row (name), what opens by itself when the TV starts («-»: nothing); call("start_app") hands its choices and takes one (StartApp).
 * 4.4: ".../asleep", one row (until), «البيت نايم»: until when, 0 for off.
 * 4.4: ".../kids", one row (on 1 or 0), kids mode, which the screensaver's page reads (no kick-off notice over it then); and
 * call("kickoff_whistle"), the whistle once for «جرّب التنبيه» (never over the adhan).
 */
public class NowPlayingProvider extends ContentProvider {
    @Override public boolean onCreate() { return true; }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] args, String order) {
        if (getContext() == null) return new MatrixCursor(new String[]{"playing", "title", "who"});
        if (uri != null && "setup_hold".equals(uri.getLastPathSegment())) {   // «إعداد تلفزيوني» waits for «السماح بتصحيح USB؟»: no screensaver over it
            MatrixCursor h = new MatrixCursor(new String[]{"held"});
            h.addRow(new Object[]{sa.urtv.home.setup.SaverHold.held(getContext()) ? 1 : 0});
            return h;
        }
        if (uri != null && "kids".equals(uri.getLastPathSegment())) {   // 4.4 kids mode (read only): the screensaver's page then draws no kick-off notice
            MatrixCursor k = new MatrixCursor(new String[]{"on"});
            k.addRow(new Object[]{sa.urtv.home.KidsNow.on(getContext()) ? 1 : 0});
            return k;
        }
        if (uri != null && "ads".equals(uri.getLastPathSegment())) {   // 4.4 the two ads (read only, docs/ADS.md): whether Takka and Zadhm's line in the settings may be shown (AdRule), and whether anything plays (nothing moves then; Ads.playbackChanged says when it changes)
            MatrixCursor k = new MatrixCursor(new String[]{"takka", "zadhm", "playing", "zadhm_shown", "zadhm_open"});
            k.addRow(new Object[]{sa.urtv.home.Ads.games(getContext()) ? 1 : 0, sa.urtv.home.Ads.line(getContext()) ? 1 : 0, MusicService.carryOurPlaying() || sa.urtv.home.AsleepNow.on(getContext()) /* «البيت نايم»: the games stay silent */ ? 1 : 0, sa.urtv.home.Ads.shown(getContext()), sa.urtv.home.Ads.opened(getContext())});
            return k;
        }
        if (uri != null && "pin_set".equals(uri.getLastPathSegment())) {   // «ابدأ بـ» «للصغار» waits for a PIN (read only: set or not, never the PIN)
            MatrixCursor k = new MatrixCursor(new String[]{"set"});
            k.addRow(new Object[]{sa.urtv.home.KidsNow.pinSet(getContext()) ? 1 : 0});
            return k;
        }
        if (uri != null && "setup".equals(uri.getLastPathSegment())) {
            MatrixCursor h = new MatrixCursor(new String[]{"running"});
            if (sa.urtv.home.setup.SetupHold.on()) h.addRow(new Object[]{1});
            return h;
        }
        if (uri != null && "adhan_on".equals(uri.getLastPathSegment())) {   // the settings' «الأذان» button shows the switch's state (read only)
            MatrixCursor a = new MatrixCursor(new String[]{"on"});
            a.addRow(new Object[]{new Prefs(getContext()).adhanOn() ? 1 : 0});
            return a;
        }
        if (uri != null && "clean_on".equals(uri.getLastPathSegment())) {   // the settings' «الوضع البسيط» row says when it is on (read only; CleanActivity changes it)
            MatrixCursor a = new MatrixCursor(new String[]{"on", "factory", "prayer"});
            a.addRow(new Object[]{sa.urtv.home.SimpleNow.on(getContext()) ? 1 : 0, sa.urtv.home.setup.SetupHook.factoryOff(getContext()) ? 1 : 0,
                    sa.urtv.home.SimpleNow.prayer(getContext()) ? 1 : 0});   // the saver's page keeps its next-prayer line when the home does
            return a;
        }
        if (uri != null && "guests".equals(uri.getLastPathSegment())) {   // 4.5 «وضع الضيوف» (read only): the screensaver then hides what is the family's (its GuestsMask)
            MatrixCursor a = new MatrixCursor(new String[]{"guests"});
            a.addRow(new Object[]{sa.urtv.home.GuestsNow.on(getContext()) ? 1 : 0});
            return a;
        }
        if (uri != null && "start_app".equals(uri.getLastPathSegment())) {   // 4.4 «يفتح على طول» (read only): the settings' row says what is chosen
            String[] now = sa.urtv.home.StartApp.now(getContext());
            MatrixCursor a = new MatrixCursor(new String[]{"name"});
            a.addRow(new Object[]{now[0].isEmpty() ? "-" : now[1]});
            return a;
        }
        if (uri != null && "asleep".equals(uri.getLastPathSegment())) {   // 4.4 «البيت نايم» (read only): until when, by the time since the TV started, 0 when it is off; the screensaver's copy is its AsleepMask
            MatrixCursor a = new MatrixCursor(new String[]{"until"});
            a.addRow(new Object[]{sa.urtv.home.AsleepNow.untilUp(getContext())});
            return a;
        }
        if (uri != null && "eid".equals(uri.getLastPathSegment())) {   // 4.5 «العيد» (read only): off, an Eid that was turned off, the day they said it is; the screensaver's copy is its EidMask
            MatrixCursor a = new MatrixCursor(new String[]{"eid", "school", "videos", "maghrib"});   // «صباح المدرسة»: with it, only that it is on (the screensaver's SchoolMask)
            a.addRow(new Object[]{sa.urtv.home.EidNow.words(getContext()), sa.urtv.home.SchoolNow.on(getContext()) ? 1 : 0, sa.urtv.home.Videos.here(getContext()) ? 1 : 0, MaghribSettings.counts(getContext()) ? 2 : MaghribSettings.on(getContext()) ? 1 : 0});   // R-1890 «مقترحات»: only that there is a list
            return a;
        }
        if (uri != null && "school".equals(uri.getLastPathSegment())) {   // 4.5 «صباح المدرسة»: what the screensaver's page draws this minute, asked in its minutes only
            MatrixCursor a = new MatrixCursor(new String[]{"now"});
            a.addRow(new Object[]{sa.urtv.home.SchoolNow.words(getContext(), uri)});
            return a;
        }
        if (uri != null && "adhan_prayers".equals(uri.getLastPathSegment())) {
            // 4.4 beta 4 (the screensaver's settings row «الأذان لكل صلاة» and its page's bar): per prayer, the four states (PrayerScreen) as five digits in the prayers' order, and the hidden mask
            Prefs pr = new Prefs(getContext());
            StringBuilder st = new StringBuilder();
            for (int p : PrayerScreen.IDS) st.append(pr.prayerState(p));
            MatrixCursor a = new MatrixCursor(new String[]{"states", "hide", "iftar_off", "iqama"});   // 4.5: and the evening whose iftar countdown was closed on the home
            a.addRow(new Object[]{st.toString(), pr.hideMask(), sa.urtv.home.IftarClosed.get(getContext()), pr.iqamaMoved() ? sa.urtv.home.IqamaMinutes.text(pr.iqamaMinutes()) : ""});
            return a;
        }
        if (uri != null && "adhan_voice".equals(uri.getLastPathSegment())) {
            // 4.4 beta 4 (the screensaver's settings row «المؤذن»): the muezzin of the prayers now (his name, or «أذاني»), and the Fajr one
            Prefs pr = new Prefs(getContext());
            MatrixCursor a = new MatrixCursor(new String[]{"name", "fajr"});
            a.addRow(new Object[]{Adhan.name(pr.playVoice(getContext())), Adhan.name(pr.playFajrVoice(getContext()))});
            return a;
        }
        if (uri != null && "duas_new".equals(uri.getLastPathSegment())) {
            // 4.4 beta 4 (the settings row «الأدعية والتذكيرات»): how many duas added from «صوتياتي» still wait to be timed on the TV
            MatrixCursor a = new MatrixCursor(new String[]{"n"});
            a.addRow(new Object[]{DuaStore.freshCount(getContext())});
            return a;
        }
        if (uri != null && "adhan".equals(uri.getLastPathSegment())) {
            // 4.4: a third column, the dua's name while a dua or reminder plays ("" for an adhan): an older screensaver reads the first two only
            MatrixCursor a = new MatrixCursor(new String[]{"prayer", "any_key", "name"});
            String dua = MusicService.duaName();
            if (MusicService.adhanLive()) a.addRow(new Object[]{MusicService.adhanPrayer(), new Prefs(getContext()).adhanStopKey() ? 1 : 0, dua == null ? "" : dua});
            return a;
        }
        MatrixCursor out = new MatrixCursor(new String[]{"playing", "title", "who"});
        NowPlaying.State s = NowPlaying.read(getContext());
        if (s.show && s.playing) out.addRow(new Object[]{1, s.title, s.who});
        return out;
    }

    @Override
    public Bundle call(String method, String arg, Bundle extras) {
        if ("stop_adhan".equals(method) && getContext() != null
                && getContext().checkCallingPermission("sa.urtv.home.READ_NOW_PLAYING") == PackageManager.PERMISSION_GRANTED) {
            if (MusicService.adhanLive()) MusicService.stopAdhan(getContext());
        }
        if ("iftar_closed".equals(method) && getContext() != null   // 4.5 «رمضان في البيت»: Back on the screensaver's countdown (same key only): the home does not bring it again that evening
                && getContext().checkCallingPermission("sa.urtv.home.READ_NOW_PLAYING") == PackageManager.PERMISSION_GRANTED) {
            sa.urtv.home.IftarClosed.set(getContext(), arg);
            return new Bundle();
        }
        if ("school_press".equals(method) && getContext() != null   // 4.5 «صباح المدرسة»: a press on the screensaver's page (same key only)
                && getContext().checkCallingPermission("sa.urtv.home.READ_NOW_PLAYING") == PackageManager.PERMISSION_GRANTED) {
            if (extras != null) sa.urtv.home.SchoolNow.press(getContext(), arg, extras.getLong("day"), extras.getInt("leave"));
            return new Bundle();
        }
        // 4.4 «جرّب التنبيه» in the screensaver's settings (same key only): the kick-off whistle once, never over the adhan
        if ("kickoff_whistle".equals(method) && getContext() != null
                && getContext().checkCallingPermission("sa.urtv.home.READ_NOW_PLAYING") == PackageManager.PERMISSION_GRANTED) {
            if (!MusicService.adhanLive()) Whistle.play(getContext());
            return new Bundle();
        }
        // 4.3.3 «مسح الملفات المؤقتة» in the screensaver's settings (same key only): this app's cache folder, its size or the sweep (CacheSweep keeps the adhan's sounds and an APK on its way)
        // 4.4: a fresh install of the screensaver takes back the copy of its settings the home kept (SaverSettingsCopy), the screensaver only
        if ("saver_settings_copy".equals(method) && getContext() != null
                && getContext().checkCallingPermission("sa.urtv.home.READ_NOW_PLAYING") == PackageManager.PERMISSION_GRANTED) {
            Bundle b = new Bundle();
            b.putString("copy", sa.urtv.home.SaverSettingsCopy.kept(getContext()));
            return b;
        }
        // 4.4 «إحصائية الاستخدام» was turned off in the screensaver's settings (same key only): the ads' two sums here go too (docs/COUNTS.md)
        if ("counts_off".equals(method) && getContext() != null
                && getContext().checkCallingPermission("sa.urtv.home.READ_NOW_PLAYING") == PackageManager.PERMISSION_GRANTED) {
            sa.urtv.home.Ads.forget(getContext());
            return new Bundle();
        }
        if (("cache_size".equals(method) || "clear_cache".equals(method)) && getContext() != null
                && getContext().checkCallingPermission("sa.urtv.home.READ_NOW_PLAYING") == PackageManager.PERMISSION_GRANTED) {
            java.io.File cache = getContext().getCacheDir();
            Bundle b = new Bundle();
            b.putLong("bytes", "clear_cache".equals(method) ? sa.urtv.home.CacheSweep.clear(cache) : sa.urtv.home.CacheSweep.size(cache));
            return b;
        }
        // 4.4 «زر الرئيسية يفتح تلفزيونك مباشرة» in the screensaver's settings (same key only): the add-on's Home key catch, arg "on", "off" or null to read;
        // no "on" in the answer when the add-on did not answer (the row is then not shown)
        if ("home_key".equals(method) && getContext() != null
                && getContext().checkCallingPermission("sa.urtv.home.READ_NOW_PLAYING") == PackageManager.PERMISSION_GRANTED) {
            Boolean on = sa.urtv.home.Extras.homeKey(getContext(), "on".equals(arg) || "off".equals(arg) ? arg : null);
            Bundle b = new Bundle();
            if (on != null && sa.urtv.home.Extras.homeCatchHere()) b.putBoolean("on", on);   // no row on a TV where the catch never runs
            return b;
        }
        // 4.4 «علّم زر» in the screensaver's settings (same key only): the taught buttons' rows, "CODE:SCAN<tab>name<tab>what it opens" a line; "" for none
        if ("taught_keys".equals(method) && getContext() != null
                && getContext().checkCallingPermission("sa.urtv.home.READ_NOW_PLAYING") == PackageManager.PERMISSION_GRANTED) {
            Bundle b = new Bundle();
            b.putString("rows", sa.urtv.home.TeachKeyActivity.rows(getContext()));
            return b;
        }
        // 4.4 beta 3 «الوضع الخفيف» in the screensaver's settings (same key only): the row's line when this TV's own signs turned it on, "" otherwise
        if ("lite_line".equals(method) && getContext() != null
                && getContext().checkCallingPermission("sa.urtv.home.READ_NOW_PLAYING") == PackageManager.PERMISSION_GRANTED) {
            Bundle b = new Bundle();
            b.putString("result", sa.urtv.home.LiteAutoStore.rowLine(getContext()));
            return b;
        }
        // 4.4 «يفتح على طول» in the screensaver's settings (same key only): one of the favourites or "" for none sets it, null only asks; the answer is what may be chosen and what is
        if ("start_app".equals(method) && getContext() != null
                && getContext().checkCallingPermission("sa.urtv.home.READ_NOW_PLAYING") == PackageManager.PERMISSION_GRANTED) {
            if (arg != null) sa.urtv.home.StartApp.set(getContext(), arg);
            String[][] all = sa.urtv.home.StartApp.choices(getContext());
            String[] entries = new String[all.length], names = new String[all.length];
            for (int i = 0; i < all.length; i++) { entries[i] = all[i][0]; names[i] = all[i][1]; }
            Bundle b = new Bundle();
            b.putStringArray("entries", entries);
            b.putStringArray("names", names);
            b.putString("chosen", sa.urtv.home.StartApp.now(getContext())[0]);
            return b;
        }
        // 4.4 «بدء شاشة التوقف بعد» in the screensaver's settings (same key only): the TV's idle delay over our adb (SetupHook.setIdle), the answer in "result"
        if ("set_idle".equals(method) && getContext() != null
                && getContext().checkCallingPermission("sa.urtv.home.READ_NOW_PLAYING") == PackageManager.PERMISSION_GRANTED) {
            Bundle b = new Bundle();
            b.putString("result", sa.urtv.home.setup.SetupHook.setIdle(getContext(), arg));
            return b;
        }
        return null;
    }

    @Override public String getType(Uri uri) { return null; }
    @Override public Uri insert(Uri uri, ContentValues v) { return null; }
    @Override public int delete(Uri uri, String s, String[] a) { return 0; }
    @Override public int update(Uri uri, ContentValues v, String s, String[] a) { return 0; }
}
