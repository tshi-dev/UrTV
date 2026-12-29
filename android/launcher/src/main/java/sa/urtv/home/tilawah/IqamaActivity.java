package sa.urtv.home.tilawah;

import java.util.List;

import sa.urtv.home.IqamaMinutes;
import sa.urtv.home.S;

/**
 * 4.4 «الإقامة»: a sound at the iqama (none by default, our short bell, or one of «صوتياتي») at its own volume, and «تنبيه الإقامة» (a notice
 * where the person is, over another app as the kick-off notice, never there in kids mode). The same rows and focus as «أذان كل صلاة» (RowScreen).
 */
public class IqamaActivity extends RowScreen {
    private Prefs prefs;

    @Override protected void onCreate(android.os.Bundle state) {
        prefs = new Prefs(this);
        super.onCreate(state);
    }

    @Override protected void onResume() { super.onResume(); Fresh.look(this, this::refresh); }

    @Override Page first() {
        return new Page() {
            @Override public String title() { return S.t("الإقامة"); }
            @Override public String tagline() { return S.t("كم دقيقة بعد الأذان، مثل مسجدكم. ولا إقامة لظهر الجمعة"); }
            @Override public void rows(List<Row> out) {
                out.add(Row.of(S.t("صوت الإقامة"), soundName(IqamaActivity.this, prefs.iqamaSound()), () -> chooseSound()));
                out.add(Row.of(S.t("مستوى صوت الإقامة"), MainActivity.volumeText(prefs.iqamaVolume()), () -> hear()).onStep(d -> {
                    prefs.setIqamaVolume(prefs.iqamaVolume() + d * 10);
                    hear();
                }));
                out.add(Row.of(S.t("تنبيه الإقامة"), prefs.iqamaNotice() ? S.t("مفعّل: فوق التطبيقات الأخرى أيضًا، إلا في وضع الأطفال") : S.t("متوقف"), () -> {
                    prefs.setIqamaNotice(!prefs.iqamaNotice());
                    AdhanScheduler.schedule(IqamaActivity.this);   // the adhan's alarm sets the iqama's: it is wanted now
                    refresh();
                }));
                // each prayer's minutes, with the time they make today: left and right a minute, OK the usual ones to pick from
                out.add(Row.head(S.t("وقت الإقامة")));
                Place place = Place.seen(IqamaActivity.this);   // known already: a held arrow makes the page again at each step
                PrayerTimes t = PrayerTimes.today(IqamaActivity.this, place);
                int[] five = prefs.iqamaMinutes();
                for (int i = 0; i < PrayerTimes.PRAYERS.length; i++) {
                    final int k = i, p = PrayerTimes.PRAYERS[i];
                    out.add(Row.of(S.tv(PrayerTimes.NAMES[p]), after(five[i], t.at[p], place.tz), () -> chooseMinutes(k)).onStep(d -> minutes(IqamaMinutes.step(prefs.iqamaMinutes(), k, d))));
                }
                if (prefs.iqamaMoved()) out.add(Row.of(S.t("رجّعها مثل الأصل"), S.t("الفجر ٢٥، والمغرب ١٠، والبقية ٢٠"), () -> { minutes(null); refresh(); }));
            }
        };
    }

    private void minutes(int[] five) { prefs.setIqamaMinutes(five); IqamaScheduler.againSoon(this); }   // one that waits moves with them

    /** «بعد ٢٥ دقيقة، الساعة ٥:٣٠ ص» */
    private String after(int minutes, long adhanAt, String tz) {
        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("HH:mm", java.util.Locale.US);
        f.setTimeZone(sa.urtv.home.ZoneFix.zone(tz));
        return S.t("%s، الساعة %s", PrayerTimes.remaining(minutes * 60_000L), PrayerTimes.clockText(f.format(new java.util.Date(adhanAt + minutes * 60_000L))));
    }

    private void chooseMinutes(int i) {
        final int p = PrayerTimes.PRAYERS[i];
        open(new Page() {
            @Override public String title() { return S.t("إقامة %s", S.tv(PrayerTimes.NAMES[p])); }
            @Override public String tagline() { return ""; }
            @Override public void rows(List<Row> out) {
                Place place = Place.seen(IqamaActivity.this);
                long at = PrayerTimes.today(IqamaActivity.this, place).at[p];
                int now = prefs.iqamaMinutes()[i];
                for (int m = 5; m <= 45; m += 5) {
                    final int minutes = m;
                    out.add(Row.of(after(m, at, place.tz), m == now ? S.t("الحالي") : "", () -> { int[] v = prefs.iqamaMinutes(); v[i] = minutes; minutes(v); back(); }));
                }
            }
        });
    }

    @Override String hintText() { return S.t("اختيار يحدد، ويمين ويسار يغيّره وتسمعه، ورجوع يرجّعك"); }

    /** the sound's name: «بدون صوت», «نغمة قصيرة», or the sound's own */
    static String soundName(android.content.Context c, String sound) {
        if (sound.isEmpty()) return S.t("بدون صوت");
        if (sound.equals("chime")) return S.t("نغمة قصيرة");
        int id = Integer.parseInt(sound.substring(1));
        for (AudioStore.Item it : AudioStore.seen(c)) if (it.id == id) return it.name;
        return S.t("بدون صوت");
    }

    /** the adhan tab's line */
    static String summary(android.content.Context c, Prefs prefs) {
        String s = soundName(c, prefs.iqamaSound());
        return prefs.iqamaNotice() ? S.t("%s، مع تنبيه", s) : s;
    }

    private void chooseSound() {
        open(new Page() {
            @Override public String title() { return S.t("صوت الإقامة"); }
            @Override public String tagline() { return soundName(IqamaActivity.this, prefs.iqamaSound()); }
            @Override public void rows(List<Row> out) {
                out.add(Row.of(S.t("بدون صوت"), S.t("الافتراضي"), () -> set("")));
                out.add(Row.of(S.t("نغمة قصيرة"), S.t("جرس هادئ من نغمتين"), () -> set("chime")));
                List<AudioStore.Item> mine = AudioStore.seen(IqamaActivity.this);
                if (!mine.isEmpty()) out.add(Row.head(S.t("صوتياتي")));
                for (AudioStore.Item it : mine) {
                    final String c = "a" + it.id;
                    out.add(Row.of(it.name, "", () -> set(c)));
                }
            }
        });
    }

    private void set(String sound) {
        prefs.setIqamaSound(sound);
        AdhanScheduler.schedule(this);
        back();
        hear();
    }

    /** the chosen sound at its volume, now (nothing when none is chosen) */
    private void hear() {
        String path = prefs.iqamaSound().isEmpty() ? null : IqamaReceiver.source(this, prefs.iqamaSound());
        if (path != null) MusicService.dua(this, path, S.n("الإقامة"), prefs.iqamaVolume());
    }
}
