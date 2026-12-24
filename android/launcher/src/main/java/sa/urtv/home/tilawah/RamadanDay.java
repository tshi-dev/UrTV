package sa.urtv.home.tilawah;

import android.content.Context;

import java.util.Calendar;
import java.util.Locale;

import sa.urtv.home.HijriShift;
import sa.urtv.home.ZoneFix;
import sa.urtv.home.ZoneIcu;

/**
 * 4.5 «رمضان في البيت»: today in the person's city: the Hijri day (Umm al-Qura with their «فرق التاريخ الهجري», as the home's date and the duas) and the adhan's own times.
 * null when the city is not known (nothing was ever read of it) or the calendar is not there: no screen then, nothing is guessed.
 */
public final class RamadanDay {
    public final int year, month, day, tomorrowsMonth;
    /** today's, in millis; and as "HH:mm" in the city. The imsak is the Fajr, as everywhere in the app */
    public final long fajr, maghrib;
    public final String fajrClock, maghribClock, ishaClock;
    /** the city's date, yyyy-MM-dd */
    public final String date;

    private RamadanDay(int[] h, int tomorrowsMonth, PrayerTimes t, String date) {
        year = h[0]; month = h[1]; day = h[2];
        this.tomorrowsMonth = tomorrowsMonth;
        fajr = t.at[PrayerTimes.FAJR]; maghrib = t.at[PrayerTimes.MAGHRIB];
        fajrClock = t.clock[PrayerTimes.FAJR]; maghribClock = t.clock[PrayerTimes.MAGHRIB]; ishaClock = t.clock[PrayerTimes.ISHA];
        this.date = date;
    }

    /**
     * From the settings the caller has read already, nothing is asked of the other app (safe on the UI thread). {@code placeFragment}, {@code ticket}: as for
     * DayParts (null: an old copy, the last good place); {@code fragment}: the words themselves, for «فرق التاريخ الهجري».
     */
    public static RamadanDay of(Context c, String fragment, String placeFragment, long ticket) {
        try {
            Place place = Place.get(c, placeFragment, ticket);
            return place.bundled ? null : of(place, PrayerTimes.today(c, place), HijriShift.fromFragment(fragment));
        } catch (RuntimeException | LinkageError e) { return null; }
    }

    private static RamadanDay of(Place place, PrayerTimes times, int shift) {
        Calendar noon = Calendar.getInstance(ZoneFix.zone(place.tz), Locale.US);
        noon.set(Calendar.HOUR_OF_DAY, 12); noon.set(Calendar.MINUTE, 0); noon.set(Calendar.SECOND, 0); noon.set(Calendar.MILLISECOND, 0);
        String date = String.format(Locale.US, "%04d-%02d-%02d", noon.get(Calendar.YEAR), noon.get(Calendar.MONTH) + 1, noon.get(Calendar.DAY_OF_MONTH));
        int[] today = hijri(place, noon, shift), tomorrow = hijri(place, noon, shift + 1);
        return new RamadanDay(today, tomorrow[1], times, date);
    }

    private static int[] hijri(Place place, Calendar noon, int days) {
        android.icu.util.Calendar h = android.icu.util.Calendar.getInstance(ZoneIcu.of(place.tz), new android.icu.util.ULocale("en-u-ca-islamic-umalqura"));
        h.setTime(HijriShift.date(noon, days));
        return new int[] {h.get(android.icu.util.Calendar.EXTENDED_YEAR), h.get(android.icu.util.Calendar.MONTH) + 1, h.get(android.icu.util.Calendar.DAY_OF_MONTH)};
    }

    /** is the Maghrib adhan heard on this TV (the settings' page says when the cannon has nothing to go with) */
    public static boolean maghribSounds(Context c) {
        try { Prefs p = new Prefs(c); return p.adhanOn() && PrayerScreen.sound(p.prayerState(PrayerTimes.MAGHRIB)); } catch (RuntimeException e) { return false; }
    }

    /** the cannon goes before this adhan (IftarPlan.cannon); the evening is kept first, on the disk, so nothing after it can bring a second one. Anything wrong here is no cannon, never no adhan. */
    static boolean cannon(Context c, Prefs prefs, boolean plays, int prayer, long due, long now) {
        if (!plays || prayer != PrayerTimes.MAGHRIB) return false;
        try {
            String fragment = c.getSharedPreferences("place", Context.MODE_PRIVATE).getString("fragment", null);   // what the alarm's own check read a moment ago (Place.get)
            if (!sa.urtv.home.IftarPlan.cannonOn(fragment)) return false;
            RamadanDay d = of(c, fragment, null, 0);
            if (d == null) return false;
            String evening = sa.urtv.home.IftarPlan.key(d.date, false);
            return sa.urtv.home.IftarPlan.cannon(true, true, prayer, d.month, due, now, evening, prefs.cannonEvening()) && prefs.setCannonEvening(evening);
        } catch (RuntimeException | LinkageError e) { return false; }
    }
}
