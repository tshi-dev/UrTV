package sa.urtv.home.tilawah;

import android.content.Context;

import java.util.Calendar;
import java.util.Locale;

import sa.urtv.home.ZoneFix;

/** 4.5 «العيد»: the dawn and the sunrise of a day, for the eve's page (PrayerTimes stays private to this package): the same numbers as the adhan and «الشروق». Worked out here, nothing is asked of the network. */
public final class EidTimes {
    private EidTimes() { }

    /** {dawn, sunrise} as the screen writes a time, {@code ahead} days from today in the city; the settings' fragment and its ticket as DayParts takes them */
    public static String[] of(Context c, String fragment, long ticket, int ahead) {
        PrayerTimes t = at(c, fragment, ticket, ahead);
        return new String[] {PrayerTimes.clockText(t.clock[PrayerTimes.FAJR]), PrayerTimes.clockText(t.clock[PrayerTimes.SUNRISE])};
    }

    /** {sunrise, Maghrib, Isha} of today in minutes of the city's day (an Isha after midnight is past 1440) */
    public static int[] today(Context c, String fragment, long ticket) {
        PrayerTimes t = PrayerTimes.today(c, Place.get(c, fragment, ticket));
        int rise = minutes(t.clock[PrayerTimes.SUNRISE]), set = minutes(t.clock[PrayerTimes.MAGHRIB]), isha = minutes(t.clock[PrayerTimes.ISHA]);
        return new int[] {rise, set, isha < set ? isha + 1440 : isha};
    }

    private static PrayerTimes at(Context c, String fragment, long ticket, int ahead) {
        Place place = Place.get(c, fragment, ticket);
        Calendar day = Calendar.getInstance(ZoneFix.zone(place.tz), Locale.US);
        day.add(Calendar.DAY_OF_MONTH, ahead);
        return ahead == 0 ? PrayerTimes.today(c, place) : PrayerTimes.of(day, place);
    }

    private static int minutes(String hhmm) { String[] p = hhmm.split(":"); return Integer.parseInt(p[0]) * 60 + Integer.parseInt(p[1]); }
}
