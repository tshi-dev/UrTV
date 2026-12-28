package sa.urtv.home.tilawah;

import android.content.Context;

import java.util.Calendar;
import java.util.Locale;

import sa.urtv.home.Eid;
import sa.urtv.home.ZoneFix;

/**
 * 4.5 «رمضان في البيت»: today in the person's city: the Hijri day as this house keeps it (Eid.house: Umm al-Qura, their «فرق التاريخ الهجري» and their answer to «العيد بكرة؟»,
 * so a thirtieth day has its evening and an Eid has none) and the adhan's own times. null when the city is not known (nothing was ever read of it): no screen then, nothing is guessed.
 */
public final class RamadanDay {
    public final int year, month, day, tomorrowsMonth;
    /** today's, in millis; and as "HH:mm" in the city; the Fajr of tomorrow too, for what the evening says. The imsak is the Fajr, as everywhere in the app */
    public final long fajr, maghrib;
    public final String fajrClock, maghribClock, ishaClock, nextFajrClock;
    /** the city's date, yyyy-MM-dd */
    public final String date;

    private RamadanDay(int[] h, int tomorrowsMonth, PrayerTimes t, PrayerTimes next, String date) {
        year = h[0]; month = h[1]; day = h[2];
        this.tomorrowsMonth = tomorrowsMonth;
        fajr = t.at[PrayerTimes.FAJR]; maghrib = t.at[PrayerTimes.MAGHRIB];
        fajrClock = t.clock[PrayerTimes.FAJR]; maghribClock = t.clock[PrayerTimes.MAGHRIB]; ishaClock = t.clock[PrayerTimes.ISHA]; nextFajrClock = next.clock[PrayerTimes.FAJR];
        this.date = date;
    }

    /**
     * From the settings the caller has read already, nothing is asked of the other app (safe on the UI thread). {@code placeFragment}, {@code ticket}: as for
     * DayParts (null: an old copy, the last good place); {@code fragment}: the words themselves, for «فرق التاريخ الهجري».
     */
    public static RamadanDay of(Context c, String fragment, String placeFragment, long ticket) {
        try {
            Place place = Place.get(c, placeFragment, ticket);
            return place.bundled ? null : of(place, PrayerTimes.today(c, place), PrayerTimes.tomorrow(c, place), c, fragment);
        } catch (RuntimeException | LinkageError e) { return null; }
    }

    private static RamadanDay of(Place place, PrayerTimes times, PrayerTimes next, Context c, String fragment) {
        Calendar noon = Calendar.getInstance(ZoneFix.zone(place.tz), Locale.US);
        noon.set(Calendar.HOUR_OF_DAY, 12); noon.set(Calendar.MINUTE, 0); noon.set(Calendar.SECOND, 0); noon.set(Calendar.MILLISECOND, 0);
        String date = String.format(Locale.US, "%04d-%02d-%02d", noon.get(Calendar.YEAR), noon.get(Calendar.MONTH) + 1, noon.get(Calendar.DAY_OF_MONTH));
        long n = Eid.dayOf(noon);
        return new RamadanDay(Eid.house(c, fragment, n), Eid.house(c, fragment, n + 1)[1], times, next, date);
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
