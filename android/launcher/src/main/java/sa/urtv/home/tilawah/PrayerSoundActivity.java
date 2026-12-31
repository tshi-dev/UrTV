package sa.urtv.home.tilawah;

import java.util.List;

import sa.urtv.home.S;

/**
 * 4.4 «أذان كل صلاة» (docs/mockups/audio-prayers.png): for each of the five prayers, its adhan's sound: like the general adhan (the default, as before),
 * silent (its time, card and bar stay), a muezzin of ours, or the person's own recording. Kept at once; the alarm is the same one.
 */
public class PrayerSoundActivity extends RowScreen {
    private Prefs prefs;

    @Override protected void onCreate(android.os.Bundle state) {
        prefs = new Prefs(this);
        super.onCreate(state);
    }

    @Override protected void onResume() { super.onResume(); Fresh.look(this, this::refresh); }

    @Override Page first() {
        return new Page() {
            @Override public String title() { return S.t("الأذان لكل صلاة"); }
            @Override public String tagline() { return S.t("لكل صلاة: صوتها وظهورها على الشاشة (الشريط والتنبيه)، كل شي لحاله"); }
            @Override public void rows(List<Row> out) {
                // 4.4: the common wish in one OK: every prayer heard, Fajr silent (its time, card and notice stay); OK again: all five heard
                out.add(Row.of(S.t("كل الصلوات بصوت عدا الفجر"), allButFajr(prefs) ? S.t("مفعّل") : S.t("متوقف"), () -> {
                    boolean on = !allButFajr(prefs);
                    for (int p : PrayerTimes.PRAYERS) {
                        if (p == PrayerTimes.FAJR) prefs.setPrayerSound(p, on ? "silent" : "");
                        else if ("silent".equals(prefs.prayerSound(p))) prefs.setPrayerSound(p, "");   // the others heard; their own muezzin kept
                    }
                    refresh();
                }));
                out.add(Row.head(S.t("كل صلاة")));
                for (int p : PrayerTimes.PRAYERS) out.add(Row.of(S.tv(PrayerTimes.NAMES[p]), line(p), () -> choose(p)));
                // touch «أذان الجمعة»: a silent Dhuhr is heard on Fridays
                out.add(Row.of(S.t("أذان الجمعة"), prefs.fridayDhuhr() ? S.t("مفعّل: الظهر ينسمع يوم الجمعة حتى لو كان صامت") : S.t("متوقف"),
                        () -> { prefs.setFridayDhuhr(!prefs.fridayDhuhr()); refresh(); }));
            }
        };
    }

    @Override String hintText() { return S.t("اختيار يحدد، ومطوّل على المؤذن تسمعه، ورجوع يرجّعك"); }

    /** what will sound at this prayer, in one look: its muezzin or file by name, or «صامت» (the adhan tab's row and this page's) */
    static String who(android.content.Context c, Prefs prefs, int prayer) {
        int v = prefs.playSeen(c, prayer);
        return v == PrayerSound.SILENT ? S.t("صامت") : Adhan.name(c, v);
    }

    /** the row of a prayer: its state, and who will be heard when it has a sound */
    private String line(int p) {
        String state = PrayerScreen.word(prefs.prayerState(p));
        return prefs.soundOff(p) ? state : state + S.sep() + who(this, prefs, p);
    }

    private void choose(int prayer) {
        open(new Page() {
            @Override public String title() { return S.tv(PrayerTimes.NAMES[prayer]); }
            @Override public String tagline() { return PrayerScreen.word(prefs.prayerState(prayer)); }
            @Override public void rows(List<Row> out) {
                // 4.4 beta 4: the four states, one focus target each (the UI session: no two toggles in one row); the muezzin below is for the sound
                int now = prefs.prayerState(prayer);
                for (int st : new int[] {PrayerScreen.BOTH, PrayerScreen.SOUND_ONLY, PrayerScreen.SCREEN_ONLY, PrayerScreen.NONE})
                    out.add(Row.of(PrayerScreen.word(st), st == now ? S.t("الحالي") : "", () -> { prefs.setPrayerState(prayer, st); back(); }));
                out.add(Row.head(S.t("المؤذن")));
                int general = prefs.playVoiceFor(PrayerSoundActivity.this, prayer == PrayerTimes.FAJR);
                final String has = prefs.prayerSound(prayer);
                out.add(Row.of(S.t("مثل الأذان العام"), mark(has.isEmpty(), Adhan.name(general)), () -> set(prayer, "")).onLong(() -> hear(general, prayer)));
                if (OwnAdhan.exists(PrayerSoundActivity.this)) out.add(Row.of(S.tv(OwnAdhanText.NAME), mark(has.equals("own"), ""), () -> set(prayer, "own")).onLong(() -> hear(Prefs.OWN, prayer)));
                if (OwnAdhan.fajrExists(PrayerSoundActivity.this)) out.add(Row.of(S.tv(OwnAdhanText.NAME_FAJR), mark(has.equals("own_fajr"), ""), () -> set(prayer, "own_fajr")).onLong(() -> hear(Prefs.OWN_FAJR, prayer)));
                if (!sa.urtv.home.GuestsNow.on(PrayerSoundActivity.this)) for (AudioStore.Item it : AudioStore.seen(PrayerSoundActivity.this)) {   // a file of theirs for this prayer alone, short enough for an adhan
                    if (it.ms > OwnAdhanText.MAX_MS) continue;
                    final String c = "f" + it.id;
                    out.add(Row.of(it.name, mark(has.equals(c), S.t("من صوتياتي")), () -> set(prayer, c)).onLong(() -> hear(Prefs.FILE + it.id, prayer)));
                }
                for (int v = 1; v <= Adhan.VOICES; v++) {
                    if (AdhanVoices.isFajr(v) && prayer != PrayerTimes.FAJR) continue;   // «الصلاة خير من النوم»: Fajr only
                    final String c = "v" + v;
                    final int voice = v;
                    out.add(Row.of(Adhan.name(v), mark(has.equals(c), Adhan.place(v)), () -> set(prayer, c)).onLong(() -> hear(voice, prayer)));
                }
            }
        });
    }

    /** the one in use says so in front of its line */
    private static String mark(boolean chosen, String line) { return !chosen ? line : line.isEmpty() ? S.t("الحالي") : S.t("الحالي") + S.sep() + line; }

    /** R-1859: at the prayer's own volume, as its adhan will be */
    private void hear(int voice, int prayer) { MusicService.adhan(this, voice, Adhan.name(this, voice), 6, prayer); }

    private void set(int prayer, String choice) {
        prefs.setPrayerSound(prayer, choice);
        Adhan.prefetchChosen(this);   // its muezzin on the TV now, not at the prayer (off the screen's thread)
        back();
    }

    /** 4.4: Fajr silent and the four others heard */
    static boolean allButFajr(Prefs prefs) {
        for (int p : PrayerTimes.PRAYERS) if ("silent".equals(prefs.prayerSound(p)) != (p == PrayerTimes.FAJR)) return false;
        return true;
    }

    /** the adhan tab's line: «الخمس بصوت», or which ones are silent */
    static String summary(Prefs prefs) {
        int[] st = new int[PrayerScreen.IDS.length];
        String[] names = new String[st.length];
        for (int i = 0; i < st.length; i++) { st[i] = prefs.prayerState(PrayerScreen.IDS[i]); names[i] = S.tv(PrayerTimes.NAMES[PrayerScreen.IDS[i]]); }
        return PrayerScreen.summary(st, names, n -> sa.urtv.home.DigitsText.convert(String.valueOf(n), sa.urtv.home.Digits.latin()));
    }
}
