package sa.urtv.home.tilawah;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.content.Context;
import android.os.Bundle;
import android.provider.Settings;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.ImageView;

import sa.urtv.home.OnOff;

import sa.urtv.home.R;
import java.util.ArrayList;
import java.util.List;

/**
 * The «تلاوة» screen: three sections that never share a page. The tab bar switches between the
 * reciters, the live stations and the adhan (today's times, the switch and the muezzin).
 */
public class MainActivity extends Activity {
    /** «اللغة» (docs/ENGLISH.md): with Arabic the context itself, with English an English one */
    @Override protected void attachBaseContext(android.content.Context b) { super.attachBaseContext(sa.urtv.home.S.box(b)); }


    /** opens the screen on its «الأذان» tab: the adhan's settings from the home's app menu and from the screensaver's settings (value "adhan") */
    public static final String EXTRA_OPEN = "open";
    private static final int TAB_RECITERS = 0, TAB_STATIONS = 1, TAB_ADHAN = 2;

    private static final int KIND_RESUME = 0, KIND_RECITER = 1, KIND_STATION = 2,
            KIND_PRAYER = 3, KIND_ADHAN_TOGGLE = 4, KIND_VOICE = 5, KIND_VOLUME = 6, KIND_EXACT = 7, KIND_FAJR_VOICE = 8, KIND_SHORT = 9, KIND_STOPKEY = 10, KIND_SAVER_ONLY = 11, KIND_NOTICE = 12, KIND_TAKBIR = 13, KIND_SAVER_AT = 14, KIND_LINK = 15, KIND_AUDIO = 16, KIND_DUAS = 17, KIND_PRAYER_SOUND = 18, KIND_QUIET = 19, KIND_IQAMA = 20, KIND_ASLEEP = 21, KIND_PHONE = 22, KIND_LATER = 23, KIND_HEAR = 24, KIND_MAGHRIB = 25;

    private Catalog cat;
    private Prefs prefs;
    private ListView list;
    private ViewGroup tabs;
    private TextView[] tabViews;
    private int tab = TAB_RECITERS;
    private RowsAdapter adapter;
    private View lastSelected;
    private boolean focusedOnce;
    private sa.urtv.home.ZadhmBanner ad;   // 4.4 Zadhm's banner in the empty corner (docs/ADS.md), or null

    /** singleTop: the settings' «الأذان» row asked again while this is already open: show the adhan tab. */
    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (intent != null && "adhan".equals(intent.getStringExtra(EXTRA_OPEN))) selectTab(TAB_ADHAN);
    }

    @Override protected void onCreate(Bundle state) {
        setTheme(Ui.theme(this));   // «المظهر»: the look and the light of now, before anything is drawn
        super.onCreate(state);
        Ui.oneLanguage(this);
        sa.urtv.home.Digits.init(this);   // the screensaver's «الأرقام» setting
        setContentView(R.layout.activity_main);
        Ui.localize(this);   // «اللغة»: English reads left to right, the layout's words in English
        Ui.glassPage(this, R.id.bg);   // the glass page
        cat = Catalog.get(this);
        prefs = new Prefs(this);
        ad = sa.urtv.home.ZadhmBanner.in((android.widget.FrameLayout) findViewById(R.id.bg).getParent());

        Ui.text((TextView) findViewById(R.id.title), "ThmanyahDisplay-Bold.otf", 44, R.color.sand);
        Ui.text((TextView) findViewById(R.id.tagline), "Thmanyah-Regular.otf", 17, R.color.dim);
        besideAd();
        Ui.text((TextView) findViewById(R.id.hint), "Thmanyah-Regular.otf", 14, R.color.dim);

        list = findViewById(R.id.list);
        Ui.fade(list);
        adapter = new RowsAdapter();
        list.setAdapter(adapter);
        list.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (list.hasFocus() && position >= 0 && position < adapter.rows.size()
                        && !adapter.rows.get(position).header) {
                    highlight(view);
                    Ui.whole(list, view);
                }
            }
            @Override public void onNothingSelected(AdapterView<?> parent) { }
        });
        // one focus ring at a time: the row keeps its gold frame only while the list owns the focus
        list.setOnFocusChangeListener((v, hasFocus) -> {
            if (!hasFocus) {
                if (lastSelected != null) resetRow(lastSelected);
                lastSelected = null;
            } else {
                int selected = list.getSelectedItemPosition();
                if (selected >= 0 && selected < adapter.rows.size() && !adapter.rows.get(selected).header) {
                    highlight(list.getSelectedView());
                }
            }
        });
        list.setOnItemClickListener((parent, view, position, id) -> {
            Row row = adapter.rows.get(position);
            if (row.kind == KIND_RESUME) {
                MusicService.resumeLast(this);
                openPlayer();
            } else if (row.kind == KIND_RECITER) {
                startActivity(new Intent(this, SurahActivity.class).putExtra("reciter", row.index));
            } else if (row.kind == KIND_STATION) {
                MusicService.playRadio(this, row.index);
                openPlayer();
            } else if (row.kind == KIND_PRAYER) {
                // 4.4 QA-12: which voice plays reads the place (Friday's Dhuhr: a question to the screensaver), so it is picked on a thread, as the
                // control centre's preview does (AdhanPreview); the press never waits on the other process
                final android.content.Context app = getApplicationContext();
                final int prayer = row.index;
                new Thread(() -> {
                    int voice = prefs.playFor(app, prayer);   // Fajr has its own muezzin; 4.4: the prayer's own choice (a silent one: its general voice, to hear it)
                    if (voice == PrayerSound.SILENT) voice = prefs.playVoiceFor(app, prayer == PrayerTimes.FAJR);
                    final int v = voice;
                    runOnUiThread(() -> {
                        if (isDestroyed() || isFinishing()) return;
                        MusicService.adhan(app, v, Adhan.name(app, v), WHOLE_PREVIEW_S, prayer);   // 4.4: heard whole, at that prayer's level, as a preview: a real
                        openPlayer();                                                        // adhan that comes meanwhile takes its place (it used to be swallowed)
                    });
                }, "adhan-row").start();
            } else if (row.kind == KIND_ADHAN_TOGGLE) {
                prefs.setAdhanOn(!prefs.adhanOn());
                AdhanScheduler.scheduleSoon(this);
                adapter.rebuild();
                focusList(list.getSelectedItemPosition());
            } else if (row.kind == KIND_VOICE) {
                startActivity(new Intent(this, AdhanActivity.class));
            } else if (row.kind == KIND_FAJR_VOICE) {
                startActivity(new Intent(this, AdhanActivity.class).putExtra(AdhanActivity.EXTRA_FAJR, true));
            } else if (row.kind == KIND_SHORT) {
                prefs.setAdhanShort(!prefs.adhanShort());
                adapter.rebuild();
                focusList(list.getSelectedItemPosition());
            } else if (row.kind == KIND_TAKBIR) {
                prefs.setAdhanTakbir(!prefs.adhanTakbir());
                adapter.rebuild();
                focusList(list.getSelectedItemPosition());
            } else if (row.kind == KIND_STOPKEY) {
                prefs.setAdhanStopKey(!prefs.adhanStopKey());
                adapter.rebuild();
                focusList(list.getSelectedItemPosition());
            } else if (row.kind == KIND_SAVER_ONLY) {
                prefs.setAdhanSaverOnly(!prefs.adhanSaverOnly());
                adapter.rebuild();
                focusList(list.getSelectedItemPosition());
            } else if (row.kind == KIND_NOTICE) {
                prefs.setAdhanNotice(!prefs.adhanNotice());
                AdhanScheduler.scheduleSoon(this);   // the alarm is wanted for the notice alone, too
                adapter.rebuild();
                focusList(list.getSelectedItemPosition());
            } else if (row.kind == KIND_SAVER_AT) {
                prefs.setAdhanSaverAt(!prefs.adhanSaverAt());
                AdhanScheduler.scheduleSoon(this);   // the alarm is wanted for the screensaver alone, too
                adapter.rebuild();
                focusList(list.getSelectedItemPosition());
            } else if (row.kind == KIND_LINK) {
                openHaramLive(row.index);
            } else if (row.kind == KIND_QUIET) {
                startActivity(new Intent(this, QuietActivity.class));
            } else if (row.kind == KIND_ASLEEP) {   // 4.4 «البيت نايم»: what the adhan does meanwhile, the next of three
                sa.urtv.home.AsleepNow.nextAdhan(this);
                adapter.rebuild();
                focusList(list.getSelectedItemPosition());
            } else if (row.kind == KIND_HEAR) {
                prefs.setHearOnFocus(!prefs.hearOnFocus());
                adapter.rebuild();
                focusList(list.getSelectedItemPosition());
            } else if (row.kind == KIND_PHONE) {
                startActivity(new Intent(this, AdhanPhoneActivity.class));
            } else if (row.kind == KIND_LATER) {
                startActivity(new Intent(this, LaterActivity.class));
            } else if (row.kind == KIND_IQAMA) {   // 4.4 «الإقامة»: its sound and its notice
                startActivity(new Intent(this, IqamaActivity.class));
            } else if (row.kind == KIND_MAGHRIB) {   // 4.5 «قبل المغرب»
                startActivity(new Intent(this, MaghribActivity.class));
            } else if (row.kind == KIND_PRAYER_SOUND) {
                startActivity(new Intent(this, PrayerSoundActivity.class));
            } else if (row.kind == KIND_DUAS) {
                startActivity(new Intent(this, DuaActivity.class));
            } else if (row.kind == KIND_AUDIO) {
                startActivity(new Intent(this, AudioActivity.class));
            } else if (row.kind == KIND_EXACT) {
                openExactAlarmSettings();
            } else if (row.kind == KIND_VOLUME) {   // 4.4 «مستوى صوت الأذان»: every level, «مثل صوت التلفزيون», and each prayer's own
                startActivity(new Intent(this, AdhanVolumeActivity.class));
            }   // left/right on «صوت الأذان» still step it (changeVolume)
        });

        tabs = findViewById(R.id.tabs);
        tabViews = new TextView[]{
                findViewById(R.id.tab_reciters),
                findViewById(R.id.tab_stations),
                findViewById(R.id.tab_adhan)
        };
        for (int i = 0; i < tabViews.length; i++) {
            final int which = i;
            tabViews[i].setTypeface(Ui.font(this, "Thmanyah-Medium.otf"));
            tabViews[i].setTextSize(19);
            tabViews[i].setOnClickListener(v -> {
                selectTab(which);
                focusList(firstSelectable());
            });
        }
        buildLetters();
        selectTab("adhan".equals(getIntent().getStringExtra(EXTRA_OPEN)) ? TAB_ADHAN : TAB_RECITERS);

        // the notifications permission is asked once, by the player when something first plays (NotifyAsk), not each time this screen opens

        // today's times from Aladhan when the network answers, and the recordings kept for offline
        // (refresh also puts the alarm back for the new times)
        PrayerTimes.refresh(this, () -> { adapter.rebuild(); focusList(list.getSelectedItemPosition()); });
        Adhan.prefetchAll(this);
        AdhanScheduler.scheduleSoon(this);
    }

    @Override protected void onResume() {
        super.onResume();
        if (ad != null && !sa.urtv.home.Ads.zadhm(this)) { ((ViewGroup) ad.getParent()).removeView(ad); ad = null; besideAd(); }   // kids mode or a lock came meanwhile
        adapter.rebuild();
        int target;
        if (!focusedOnce) {
            target = firstReciter();
            focusedOnce = true;
        } else {
            target = list.getSelectedItemPosition();
            if (target < 0 || target >= adapter.getCount()) {
                target = Math.min(Math.max(0, list.getFirstVisiblePosition()), adapter.getCount() - 1);
            }
        }
        while (target < adapter.getCount() && adapter.rows.get(target).header) target++;
        if (target >= adapter.getCount()) target = 0;
        focusList(target);
        front = true;
        Fresh.look(this, () -> { adapter.rebuild(); if (list.hasFocus()) focusList(list.getSelectedItemPosition()); });
        if (ad != null) list.post(adReady);   // after the list has the focus
    }
    private boolean front;
    private final Runnable adReady = () -> { if (front && ad != null) ad.ready(); };

    /** the name and its line end before the ad's corner: a long name («Quran and Adhan») is a little smaller, a line with no room left is not shown */
    private void besideAd() {
        TextView name = findViewById(R.id.title), line = findViewById(R.id.tagline);
        name.setTextSize(44);
        line.setVisibility(View.VISIBLE);
        if (ad == null) return;
        float room = ad.roomBeside(), wide = name.getPaint().measureText(name.getText().toString());
        if (wide > room) { name.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, name.getTextSize() * room / wide * .99f); wide = room; }
        int between = ((ViewGroup.MarginLayoutParams) line.getLayoutParams()).getMarginStart();
        if (wide + between + line.getPaint().measureText(line.getText().toString()) > room) line.setVisibility(View.GONE);
    }

    @Override protected void onPause() { front = false; list.removeCallbacks(adReady); if (ad != null) ad.stop(); super.onPause(); }

    @Override public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus && list != null) {
            focusList(Math.max(0, list.getSelectedItemPosition()));
        }
    }

    /**
     * The broadcaster's live page in its own app or the browser (ACTION_VIEW): nothing plays here. A TV with nothing to open it says so; the
     * player and the radio are not touched.
     */
    /** HaramLive.LIVE's titles, marked for the table (HaramLive is plain Java; the rows say them with Ui.line) */
    static final String[] LIVE_WORDS = {sa.urtv.home.S.n("مكة المكرمة، قناة القرآن الكريم"), sa.urtv.home.S.n("المدينة المنورة، قناة السنة النبوية")};

    /** One live channel (HaramLive.LIVE[which]): in the YouTube app, else SmartTube, else the browser (HaramLive.openOrder). */
    private void openHaramLive(int which) {
        if (which < 0 || which >= HaramLive.LIVE.length || !HaramLive.shown(HaramLive.LIVE[which][1])) return;
        for (String pkg : HaramLive.openOrder(p -> {
            try { getPackageManager().getPackageInfo(p, 0); return true; } catch (Exception e) { return false; }
        })) {
            Uri link = Uri.parse(HaramLive.linkFor(which, pkg));   // the browser gets SBA's own Aloula page (4.3)
            if (!HaramLive.shown(link.toString())) continue;
            Intent i = new Intent(Intent.ACTION_VIEW, link).addCategory(Intent.CATEGORY_BROWSABLE);
            if (pkg != null) i.setPackage(pkg);
            try {
                startActivity(i);
                return;
            } catch (android.content.ActivityNotFoundException | SecurityException e) {
                // this app does not take the link: the next one
            }
        }
        sa.urtv.home.Say.make(this, Ui.str(this, R.string.haram_live_none), android.widget.Toast.LENGTH_LONG).show();
    }

    /** The tab changes what the list holds; the selected row becomes the first one of that section. */
    private void selectTab(int which) {
        tab = Math.max(TAB_RECITERS, Math.min(TAB_ADHAN, which));
        for (int i = 0; i < tabViews.length; i++) tabViews[i].setSelected(i == tab);
        if (adapter != null) adapter.rebuild();
        paintLetters();
        if (list != null) list.setSelection(firstSelectable());
    }

    private int firstSelectable() {
        int i = 0;
        while (i < adapter.getCount() && adapter.rows.get(i).header) i++;
        return Math.min(i, Math.max(0, adapter.getCount() - 1));
    }

    private int firstReciter() {
        for (int i = 0; i < adapter.rows.size(); i++) {
            if (adapter.rows.get(i).kind == KIND_RECITER) return i;
        }
        return firstSelectable();
    }

    private void focusList(int position) {
        list.setSelection(position);
        if (ad != null && ad.hasFocus()) return;   // back from the ad's page, or the times came: the person is on the banner
        list.post(() -> {
            list.requestFocus();
            int selected = list.getSelectedItemPosition();
            if (selected >= 0 && selected < adapter.rows.size() && !adapter.rows.get(selected).header) {
                highlight(list.getSelectedView());
            }
        });
    }

    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        // long OK on a reciter marks it ★ (or takes it off); the OK that ends the long press opens nothing
        int kc = event.getKeyCode();
        boolean center = kc == KeyEvent.KEYCODE_DPAD_CENTER || kc == KeyEvent.KEYCODE_ENTER || kc == KeyEvent.KEYCODE_NUMPAD_ENTER;
        if (center && list != null && list.hasFocus() && tab == TAB_RECITERS) {
            if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 1) { longFav = true; toggleFavourite(); return true; }
            if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() > 1 && longFav) return true;
            if (event.getAction() == KeyEvent.ACTION_UP && longFav) { longFav = false; return true; }
            // R-503: a remote that sends no repeats (or TCL Android 12 while a key filter is on): the hold time on the release says it
            if (event.getAction() == KeyEvent.ACTION_UP && sa.urtv.home.LongPress.onRelease(event.getEventTime(), event.getDownTime(), false)) { toggleFavourite(); return true; }
        }
        // the list swallows «up» even on its first row, so the jump back to the tabs happens here
        if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0
                && event.getKeyCode() == KeyEvent.KEYCODE_DPAD_UP
                && list != null && list.hasFocus()
                && list.getSelectedItemPosition() <= firstSelectable()) {
            tabViews[tab].requestFocus();
            return true;
        }
        return super.dispatchKeyEvent(event);
    }

    @Override public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (ad != null && ad.hasFocus()) {   // the ad over the tabs: down goes back to them, the other arrows stay
            if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) { tabViews[tab].requestFocus(); return true; }
            if (keyCode == KeyEvent.KEYCODE_DPAD_UP || keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) return true;
        }
        // on «صوت الأذان» left/right are the volume: left louder, right quieter (the bar fills from the right, like the page); English mirrored
        if ((keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) && list.hasFocus()
                && tab == TAB_ADHAN && selectedKind() == KIND_VOLUME) {
            changeVolume(keyCode == sa.urtv.home.Dir.forwardKey() ? 1 : -1);
            return true;
        }
        // the letter index: the key toward the column (the start edge: right in Arabic, left in English) enters it from the list, the other key leaves it
        if (tab == TAB_RECITERS && (keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT)) {
            if (lettersHaveFocus()) {
                if (keyCode == sa.urtv.home.Dir.forwardKey()) focusList(list.getSelectedItemPosition());   // back to the list, where the letter put it
                return true;
            }
            if (list.hasFocus() && keyCode == sa.urtv.home.Dir.backKey() && enterLetters()) return true;
        }
        // left/right walk the tab bar from anywhere on the screen: the sections are one key apart
        if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
            // RTL: the first tab sits on the right, so right is «previous» (English: left)
            int delta = keyCode == sa.urtv.home.Dir.backKey() ? -1 : 1;
            int next = Math.max(TAB_RECITERS, Math.min(TAB_ADHAN, tab + delta));
            if (next == tab) return true;
            boolean fromTabs = tabs.hasFocus();
            selectTab(next);
            if (fromTabs) tabViews[next].requestFocus();
            else focusList(firstSelectable());
            return true;
        }
        if (tabs.hasFocus()) {
            if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN || keyCode == KeyEvent.KEYCODE_DPAD_CENTER
                    || keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER) {
                focusList(firstSelectable());
                return true;
            }
            if (keyCode == KeyEvent.KEYCODE_DPAD_UP) { if (ad != null) ad.requestFocus(); return true; }
        }
        // up from the first row lands on the tab bar instead of doing nothing
        if (keyCode == KeyEvent.KEYCODE_DPAD_UP && list.hasFocus()
                && list.getSelectedItemPosition() <= firstSelectable()) {
            tabViews[tab].requestFocus();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    /** The TV is far away: the selected row gets a solid gold frame and a chevron, not just a hairline. */
    private void highlight(View view) {
        if (lastSelected != null && lastSelected != view) resetRow(lastSelected);
        if (view == null) {
            lastSelected = null;
            return;
        }
        view.setBackgroundResource(R.drawable.row_selected);
        view.setSelected(true);   // its words in the focus ink (res/color)
        View cursor = view.findViewById(R.id.cursor);
        if (cursor != null) { cursor.setVisibility(View.VISIBLE); cursor.setScaleX(sa.urtv.home.Dir.rtl() ? 1f : -1f); }   // it is drawn for Arabic; in English it points the other way
        lastSelected = view;
    }

    /** The green of an on row (OnOff.green, the DGA greens): the one that reads on the panel at rest, the one that reads on the focus fill when selected. */
    private android.content.res.ColorStateList onGreens() {
        android.util.TypedValue t = new android.util.TypedValue();
        int text = getTheme().resolveAttribute(R.attr.gText, t, true) ? t.data : 0xFFFFFFFF;
        int focus = getTheme().resolveAttribute(R.attr.gFocus, t, true) ? t.data : 0xFFFFFFFF;
        int rest = OnOff.green(text) == OnOff.GREEN_ON_LIGHT ? OnOff.GREEN_ON_DARK : OnOff.GREEN_ON_LIGHT;   // light words: a dark panel
        int on = OnOff.green(focus);
        return new android.content.res.ColorStateList(new int[][] {{android.R.attr.state_focused}, {android.R.attr.state_selected}, {}}, new int[] {on, on, rest});
    }

    private void resetRow(View view) {
        view.setBackgroundResource(R.drawable.row_bg);
        view.setSelected(false);
        View cursor = view.findViewById(R.id.cursor);
        if (cursor != null) cursor.setVisibility(View.INVISIBLE);
    }

    /** 4.4: a prayer's row plays its adhan whole as a preview (no adhan is longer than this) */
    static final int WHOLE_PREVIEW_S = 600;

    private int selectedKind() {
        int at = list.getSelectedItemPosition();
        return at >= 0 && at < adapter.rows.size() ? adapter.rows.get(at).kind : -1;
    }

    /** 4.4: the adhan's volume in steps of 5 (AdhanLevel: «مثل صوت التلفزيون», 0 to 100, no wrapping), heard for two seconds at the new level. */
    private void changeVolume(int dir) {
        int was = prefs.adhanVolumeLevel(), now = AdhanLevel.step(was, dir);
        if (now == was) return;
        prefs.setAdhanVolumeLevel(now);
        adapter.rebuild();
        focusList(list.getSelectedItemPosition());
        int voice = prefs.playVoice(this);   // the voice that will be heard, their own recording too
        MusicService.adhan(this, voice, Adhan.name(this, voice), 2);
    }

    /** ٣٠٪ and a bar of ten (one mark, drawn by Ui.line: LevelBar); 4.4: «مثل صوت التلفزيون» for AdhanLevel.TV */
    static String volumeText(int value) {
        if (value == AdhanLevel.TV) return sa.urtv.home.S.t("مثل صوت التلفزيون");
        return percent(value) + "  " + LevelBar.mark(value);
    }

    /** From Android 12 exact alarms are the user's to allow: the system screen for it, else the app's own page. */
    private void openExactAlarmSettings() {
        Uri app = Uri.parse("package:" + getPackageName());
        Intent[] tries = Build.VERSION.SDK_INT >= 31
                ? new Intent[]{new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, app),
                        new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, app)}
                : new Intent[]{new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, app)};
        for (Intent intent : tries) {
            try { startActivity(intent); return; } catch (RuntimeException ignored) { }
        }
    }

    private void openPlayer() {
        startActivity(new Intent(this, PlayerActivity.class));
    }

    /** ٣٠٪ (or 30%): the adhan volume in the digits the rest of the screen uses. */
    static String percent(int value) {
        return Ui.digits(value + "%");
    }

    private static final class Row {
        final boolean header;
        final int kind, index;
        final String title, detail;
        final boolean next;
        Row(boolean header, int kind, String title, String detail, int index) {
            this(header, kind, title, detail, index, false);
        }
        Row(boolean header, int kind, String title, String detail, int index, boolean next) {
            this.header = header; this.kind = kind; this.title = title; this.detail = detail;
            this.index = index; this.next = next;
        }
        static Row header(String title) { return new Row(true, -1, title, null, -1); }
    }

    /** the reciters tab's rows as ReciterOrder made them, and where they start among the adapter's rows (a «متابعة التلاوة» row may come first) */
    private List<ReciterOrder.Item> reciterItems = new ArrayList<>();
    private int reciterOffset;

    private List<String> reciterIds() {
        List<String> ids = new ArrayList<>();
        for (Catalog.Reciter r : cat.reciters) ids.add(r.id);
        return ids;
    }

    private List<String> reciterNames() {
        List<String> names = new ArrayList<>();
        for (Catalog.Reciter r : cat.reciters) names.add(r.name);
        return names;
    }

    // ---- the letter index of the reciters tab: a column at the list's start edge; a letter no reciter starts with is dimmed and skipped

    private LinearLayout letters;
    private TextView[] letterViews;
    private boolean[] letterLit;
    private String[] alphabet;
    private boolean longFav;

    private void buildLetters() {
        letters = findViewById(R.id.letters);
        alphabet = ReciterOrder.alphabet(sa.urtv.home.S.en());
        letterViews = new TextView[alphabet.length];
        letters.removeAllViews();
        for (int i = 0; i < alphabet.length; i++) {
            final int which = i;
            TextView t = new Letter(this);
            t.setText(alphabet[i]);
            t.setTypeface(Ui.font(this, "Thmanyah-Medium.otf"));
            t.setTextSize(16);   // 16 sp at least (11 was unreadable on a TV, step 28); the letters no reciter starts with are not drawn, so the lit ones have the room
            t.setGravity(android.view.Gravity.CENTER);
            t.setIncludeFontPadding(false);
            t.setTextColor(getColorStateList(R.color.sand));   // the look's own text and focus ink (the tester, step 37: the fixed cream was nearly invisible in «رملي»)
            t.setOnFocusChangeListener((v, has) -> {
                v.setBackgroundResource(has ? R.drawable.tab_bg : 0);
                v.setSelected(has);
                if (has && !enteringLetters) jumpToLetter(which);   // just focusing it jumps the list; 4.4: not the focus that only enters the column (the row stays)
            });
            t.setOnClickListener(v -> jumpToLetter(which));
            letters.addView(t, new LinearLayout.LayoutParams(-1, 0, 1f));
            letterViews[i] = t;
        }
        paintLetters();
    }

    /**
     * R-983: one letter of the column, drawn by its own ink in the middle of its share of the height, so nothing of it is cut: a line of text is taller than its letter, and with large letters
     * on a 720 lines TV twelve lines did not fit (every letter lost its foot, ب its dot). A letter whose ink is taller than its share is drawn smaller, never cut.
     */
    private static final class Letter extends TextView {
        private final android.graphics.Rect ink = new android.graphics.Rect();
        Letter(android.content.Context c) { super(c); }
        @Override protected void onDraw(android.graphics.Canvas c) {
            String s = getText().toString();
            android.text.TextPaint p = new android.text.TextPaint(getPaint());
            p.setColor(getCurrentTextColor());
            p.getTextBounds(s, 0, s.length(), ink);
            float room = getHeight() * 0.9f;
            if (ink.height() > room && room > 0) p.setTextSize(p.getTextSize() * room / ink.height());
            sa.urtv.home.InkText.draw(c, s, getWidth() / 2f, getHeight() / 2f, p);   // R-1186: across too
        }
    }

    /** lit letters: those a reciter's name starts with; the others are dimmed and cannot take the focus (the D-pad skips them) */
    private void paintLetters() {
        if (letters == null) return;
        letterLit = ReciterOrder.present(alphabet, reciterNames());
        for (int i = 0; i < letterViews.length; i++) {
            letterViews[i].setFocusable(letterLit[i]);
            letterViews[i].setClickable(letterLit[i]);
            letterViews[i].setAlpha(letterLit[i] ? 1f : 0.3f);
            letterViews[i].setVisibility(letterLit[i] ? View.VISIBLE : View.GONE);
        }
        letters.setVisibility(tab == TAB_RECITERS ? View.VISIBLE : View.GONE);
    }

    private void jumpToLetter(int which) {
        int at = ReciterOrder.jump(reciterItems, reciterNames(), alphabet[which]);
        if (at >= 0) list.setSelectionFromTop(reciterOffset + at, 0);
    }

    /** the letter column gets the focus (the letter of the row the list is on, else the first lit one) */
    private boolean enterLetters() {
        if (tab != TAB_RECITERS || letters == null || letters.getVisibility() != View.VISIBLE) return false;
        int sel = list.getSelectedItemPosition(), target = -1;
        if (sel >= 0 && sel < adapter.rows.size() && adapter.rows.get(sel).kind == KIND_RECITER) {
            String l = ReciterOrder.letterOf(cat.reciters.get(adapter.rows.get(sel).index).name);
            for (int i = 0; i < alphabet.length; i++) if (alphabet[i].equals(l) && letterLit[i]) target = i;
        }
        for (int i = 0; target < 0 && i < letterLit.length; i++) if (letterLit[i]) target = i;
        if (target < 0) return false;
        enteringLetters = true;   // 4.4: entering the column keeps the list where the person was; moving to another letter jumps
        try { letterViews[target].requestFocus(); } finally { enteringLetters = false; }
        return true;
    }

    private boolean enteringLetters;

    private boolean lettersHaveFocus() {
        if (letters == null) return false;
        for (TextView t : letterViews) if (t.hasFocus()) return true;
        return false;
    }

    /** long OK on a reciter: ★ on or off, the list kept on that reciter */
    private void toggleFavourite() {
        int sel = list.getSelectedItemPosition();
        if (sel < 0 || sel >= adapter.rows.size() || adapter.rows.get(sel).kind != KIND_RECITER) return;
        int reciter = adapter.rows.get(sel).index;
        String id = cat.reciters.get(reciter).id;
        boolean on = !ReciterOrder.parse(prefs.reciterFavs()).contains(id);
        prefs.setReciterFavs(ReciterOrder.toggle(prefs.reciterFavs(), id, on));
        adapter.rebuild();
        paintLetters();
        for (int p = 0; p < adapter.rows.size(); p++) if (adapter.rows.get(p).kind == KIND_RECITER && adapter.rows.get(p).index == reciter) { focusList(p); break; }
    }

    private final class RowsAdapter extends BaseAdapter {
        final List<Row> rows = new ArrayList<>();

        void rebuild() {
            rows.clear();
            if (tab == TAB_RECITERS) {
                if (prefs.source() == Prefs.SOURCE_SURAH) {
                    int index = cat.reciterIndex(prefs.reciter());
                    if (index >= 0) {
                        rows.add(new Row(false, KIND_RESUME, getString(R.string.continue_listening),
                                Ui.str(MainActivity.this, R.string.continue_detail,
                                        cat.surahName(prefs.surah()), cat.reciters.get(index).name), index));
                    }
                }
                if (prefs.reciter().startsWith("own:") && prefs.source() == Prefs.SOURCE_SURAH && !sa.urtv.home.GuestsNow.on(MainActivity.this)) {   // a recording of their own was the last one: carried on the same way
                    String mine = AudioStore.nameOf(MainActivity.this, Integer.parseInt(prefs.reciter().substring(4)));
                    if (!mine.isEmpty()) rows.add(new Row(false, KIND_RESUME, getString(R.string.continue_listening), mine, -1));
                }
                if (!sa.urtv.home.GuestsNow.closes(MainActivity.this, LaterActivity.class)) rows.add(new Row(false, KIND_LATER, sa.urtv.home.S.t("لوقت لاحق"), LaterActivity.summary(prefs), -1));
                reciterOffset = rows.size();
                reciterItems = ReciterOrder.order(reciterIds(), new java.util.HashSet<>(ReciterOrder.parse(prefs.reciterFavs())));
                for (ReciterOrder.Item it : reciterItems) {
                    if (it.header) { rows.add(Row.header(sa.urtv.home.S.t("المفضلون"))); continue; }   // the ★ reciters first, under their heading
                    Catalog.Reciter reciter = cat.reciters.get(it.reciter);
                    rows.add(new Row(false, KIND_RECITER, (it.fav ? "★ " : "") + reciter.name,
                            Ui.str(MainActivity.this, R.string.surah_count, Ui.arabic(reciter.surahs)), it.reciter));
                }
            } else if (tab == TAB_STATIONS) {
                if (prefs.source() == Prefs.SOURCE_RADIO && prefs.station() < cat.stations.size()) {
                    rows.add(new Row(false, KIND_RESUME, getString(R.string.continue_listening),
                            cat.stations.get(prefs.station()).name, -1));
                }
                // 4.4: a station the stations check found dead is left out (StationStatus), never the one in use
                java.util.List<String> keys = new java.util.ArrayList<>();
                for (Catalog.Station s : cat.stations) keys.add(s.key);
                boolean[] gone = StationStatus.hidden(sa.urtv.home.StationFeed.status(MainActivity.this), keys,
                        prefs.source() == Prefs.SOURCE_RADIO ? prefs.station() : -1, System.currentTimeMillis());
                for (int i = 0; i < cat.stations.size(); i++) {
                    if (gone[i]) continue;
                    rows.add(new Row(false, KIND_STATION, cat.stations.get(i).name, getString(R.string.live), i));
                }
                // «البث المباشر من الحرم»: a link out to the broadcaster's own page, only once its official link is filled in (HaramLive)
                for (int h = 0; h < HaramLive.LIVE.length; h++) {
                    if (HaramLive.shown(HaramLive.LIVE[h][1])) rows.add(new Row(false, KIND_LINK, HaramLive.LIVE[h][0], getString(R.string.haram_live_detail), h));
                }
            } else {
                // the adhan section: the switch first (the settings' «الأذان» button lands on it: OK, OK turns it on), then today's times
                // with the next one marked, then the muezzin and the rest
                Place place = Place.seen(MainActivity.this);   // R-1625: known already, one place for the whole page; Fresh asks the screensaver on a thread
                PrayerTimes times = PrayerTimes.today(MainActivity.this, place);
                PrayerTimes.Next next = PrayerTimes.next(MainActivity.this, place);
                // the audit («ما تخلي شيء مكرر»): the switch says on or off; the time left is said once, on the next prayer's own row below it
                String toggle = prefs.adhanOn() ? getString(R.string.adhan_on) : getString(R.string.adhan_off);
                rows.add(new Row(false, KIND_ADHAN_TOGGLE, getString(R.string.adhan_auto), toggle, -1));
                if (prefs.adhanOn() && !AdhanScheduler.exactAllowed(MainActivity.this)) {   // the alarm may be minutes late
                    rows.add(new Row(false, KIND_EXACT, getString(R.string.adhan_exact_title), getString(R.string.adhan_exact_detail), -1));
                }
                for (int prayer : PrayerTimes.PRAYERS) {
                    boolean isNext = next != null && next.index == prayer;
                    String detail = PrayerTimes.clockText(times.clock[prayer]);
                    if (isNext) detail += sa.urtv.home.S.sep() + PrayerTimes.remaining(next.at - System.currentTimeMillis());
                    if ("silent".equals(prefs.prayerSound(prayer))) detail = sa.urtv.home.S.t("%s، صامت", detail);   // 4.4 «أذان كل صلاة»
                    else if (prefs.adhanOn()) detail += sa.urtv.home.S.sep() + PrayerSoundActivity.who(MainActivity.this, prefs, prayer);   // its time and who will be heard, in one look
                    rows.add(new Row(false, KIND_PRAYER, PrayerTimes.NAMES[prayer], detail, prayer, isNext));
                }
                rows.add(Row.header(sa.urtv.home.S.t("المؤذن والصوت")));   // what is looked for first stands first: who, how loud, for which prayer
                int playVoice = prefs.playVoice(MainActivity.this);
                rows.add(new Row(false, KIND_VOICE, getString(R.string.adhan_voice), Adhan.label(playVoice) + Adhan.keepNote(prefs, OwnAdhan.isOwn(playVoice)), -1));   // beta 3: saved on the TV, or the last adhan missed
                rows.add(new Row(false, KIND_FAJR_VOICE, getString(R.string.adhan_fajr_voice), Adhan.label(prefs.playFajrVoice(MainActivity.this)), -1));
                rows.add(new Row(false, KIND_VOLUME, getString(R.string.adhan_volume),
                        volumeText(prefs.adhanVolumeLevel()), -1));
                // 4.4 «أذان كل صلاة»: which prayers are heard, and with what
                rows.add(new Row(false, KIND_PRAYER_SOUND, sa.urtv.home.S.t("الأذان لكل صلاة"), PrayerSoundActivity.summary(prefs), -1));
                // 4.4: the person's own sound files (USB or the phone), and from them «أذاني الخاص» and the Fajr one
                if (!sa.urtv.home.GuestsNow.closes(MainActivity.this, AudioActivity.class)) rows.add(new Row(false, KIND_AUDIO, sa.urtv.home.S.t("صوتياتي وأذاني الخاص"), sa.urtv.home.S.t("من فلاشة USB أو من الجوال"), -1));
                if (!sa.urtv.home.GuestsNow.closes(MainActivity.this, AdhanPhoneActivity.class)) rows.add(new Row(false, KIND_PHONE, sa.urtv.home.S.t("الجوال والأذان"), sa.urtv.home.S.t("ترسل أذان وتضبط الأوقات من جوالك"), -1));
                rows.add(Row.header(sa.urtv.home.S.t("حول الأذان")));
                // 4.4 «الأدعية والتذكيرات»: sounds the person picks, played at their times like the adhan
                int duasOn = 0;
                for (DuaStore.Dua d : DuaStore.list(MainActivity.this)) if (d.on) duasOn++;
                rows.add(new Row(false, KIND_DUAS, sa.urtv.home.S.t("الأدعية والتذكيرات"),
                        duasOn == 0 ? sa.urtv.home.S.t("أصوات تختارها وتشتغل في وقتها، مثل الأذان") : sa.urtv.home.S.t("%s مفعّلة", Ui.arabic(duasOn)), -1));
                // 4.4 «ساعات الهدوء»: no dua at night; the adhan in it as the person chose
                rows.add(new Row(false, KIND_QUIET, sa.urtv.home.S.t("ساعات الهدوء"), QuietActivity.summary(prefs), -1));
                if (sa.urtv.home.AsleepNow.family(MainActivity.this)) rows.add(new Row(false, KIND_ASLEEP, sa.urtv.home.S.t("الأذان والبيت نايم"), sa.urtv.home.AsleepNow.adhanWord(MainActivity.this), -1));   // 4.4: heard as always unless they choose
                rows.add(new Row(false, KIND_IQAMA, sa.urtv.home.S.t("الإقامة"), IqamaActivity.summary(MainActivity.this, prefs), -1));   // 4.4: a sound and a notice at the iqama
                rows.add(new Row(false, KIND_MAGHRIB, sa.urtv.home.S.t("قبل المغرب"), MaghribSettings.summary(MainActivity.this), -1));   // 4.5: the last ten minutes and the minute itself, off until chosen
                rows.add(Row.header(sa.urtv.home.S.t("خيارات")));
                rows.add(new Row(false, KIND_SHORT, getString(R.string.adhan_short),
                        getString(prefs.adhanShort() ? R.string.adhan_short_on : R.string.adhan_short_off), -1));
                rows.add(new Row(false, KIND_TAKBIR, getString(R.string.adhan_takbir),
                        getString(prefs.adhanTakbir() ? R.string.adhan_on : R.string.adhan_off), -1));
                rows.add(new Row(false, KIND_HEAR, sa.urtv.home.S.t("اسمع المؤذن وأنت تتنقل"), getString(prefs.hearOnFocus() ? R.string.adhan_on : R.string.adhan_off), -1));
                rows.add(new Row(false, KIND_STOPKEY, getString(R.string.adhan_stopkey),
                        getString(prefs.adhanStopKey() ? R.string.adhan_stopkey_on : R.string.adhan_stopkey_off), -1));
                rows.add(new Row(false, KIND_SAVER_ONLY, getString(R.string.adhan_saver_only),
                        getString(prefs.adhanSaverOnly() ? R.string.adhan_on : R.string.adhan_off), -1));
                rows.add(new Row(false, KIND_NOTICE, getString(R.string.adhan_notice),
                        getString(prefs.adhanNotice() ? R.string.adhan_on : R.string.adhan_off), -1));
                rows.add(new Row(false, KIND_SAVER_AT, getString(R.string.adhan_saver_at),
                        getString(prefs.adhanSaverAt() ? R.string.adhan_on : R.string.adhan_off), -1));
            }
            notifyDataSetChanged();
        }

        @Override public int getCount() { return rows.size(); }
        @Override public Object getItem(int position) { return rows.get(position); }
        @Override public long getItemId(int position) { return position; }
        @Override public boolean areAllItemsEnabled() { return false; }
        @Override public boolean isEnabled(int position) { return !rows.get(position).header; }
        @Override public int getViewTypeCount() { return 2; }
        @Override public int getItemViewType(int position) { return rows.get(position).header ? 0 : 1; }

        @Override public View getView(int position, View convertView, ViewGroup parent) {
            Row row = rows.get(position);
            LayoutInflater inflater = LayoutInflater.from(parent.getContext());
            if (row.header) {
                TextView header = (TextView) (convertView != null ? convertView
                        : inflater.inflate(R.layout.item_header, parent, false));
                header.setText(LevelBar.drawn(Ui.line(row.title)));
                header.setTypeface(Ui.font(MainActivity.this, "Thmanyah-Medium.otf"));
                return header;
            }
            View view = convertView != null ? convertView : inflater.inflate(R.layout.item_row, parent, false);
            resetRow(view);
            TextView name = view.findViewById(R.id.name);
            TextView detail = view.findViewById(R.id.detail);
            name.setText(LevelBar.drawn(Ui.line(row.title)));   // the rows keep our Arabic words (OnOff reads them below); the screen says them in «اللغة»
            detail.setText(LevelBar.drawn(Ui.line(row.detail)));
            name.setTypeface(Ui.font(MainActivity.this, "Thmanyah-Medium.otf"));
            detail.setTypeface(Ui.font(MainActivity.this, "Thmanyah-Light.otf"));
            name.setTextColor(getColorStateList(row.next ? R.color.gold : R.color.sand));   // the focus ink when selected
            // an on/off row (OnOff: its detail starts «مفعّل» or «متوقف»): the three green triangles at its start while on, its line in green
            int state = OnOff.state(row.detail);
            ImageView mark = view.findViewById(R.id.mark);
            if (mark != null) mark.setVisibility(state == 1 ? View.VISIBLE : View.INVISIBLE);
            if (state == 1) {
                android.content.res.ColorStateList green = onGreens();
                detail.setTextColor(green);
                if (mark != null) mark.setImageTintList(green);
            } else {
                detail.setTextColor(getColorStateList(R.color.dim));
            }
            return view;
        }
    }
}
