package sa.urtv.home;

import android.content.Context;

import sa.urtv.home.tilawah.DayParts;
import sa.urtv.home.tilawah.NowPlaying;

/**
 * The slim bar at the top of the home screen before the adhan: «الأذان بعد ٨ دقائق» in the last 10 minutes before each
 * prayer, «الإقامة بعد ١٢ دقيقة» from the adhan to the iqama. The times are the adhan's own (DayParts), the words
 * AdhanBarText's; «تنبيه قبل الأذان» in the screensaver's settings turns it off (its ConfigProvider, same signing key).
 */
final class AdhanBar {
    private AdhanBar() { }

    /** An adhan for a prayer is playing and the bar is on: the bar names it and says how to stop it (a key stops it: AdhanKeys). */
    static boolean playing(ConfigSnapshot snap) {
        return snap.adhanBarOn && NowPlaying.adhanLive() && NowPlaying.duaName() == null && !sa.urtv.home.tilawah.PrayerScreen.hiddenNow(NowPlaying.adhanPrayer());   // 4.4: a dua has its card (DuaCard), not the bar
    }

    /** 4.4 «شكل الساعة: عقارب»: what «كنبة»'s clock shows now: the digits, or the hands' words with the next prayer on their rim (HandsPlan) */
    static String clock(Context c, ConfigSnapshot snap, java.util.Calendar now) {
        int h = now.get(java.util.Calendar.HOUR_OF_DAY), mi = now.get(java.util.Calendar.MINUTE), next = -1;
        if (!snap.hands()) return ClockText.face(h, mi, snap.clock24(), Digits.latin());
        if (!snap.partOff("prayer")) try {
            DayParts d = DayParts.now(c, snap.placeFragment(), snap.placeTicket());
            int mask = sa.urtv.home.tilawah.PrayerScreen.mask(c), hide = 0;
            int[] id = {0, 2, 3, 4, 5};   // PrayerTimes' numbers of the five
            for (int i = 0; i < id.length; i++) if ((mask >> id[i] & 1) != 0) hide |= 1 << i;
            long at = HandsPlan.next(now.getTimeInMillis(), new long[] {d.fajr, d.dhuhr, d.asr, d.maghrib, d.isha}, hide);
            if (at >= 0) {
                java.util.Calendar x = (java.util.Calendar) now.clone();
                x.setTimeInMillis(at);
                next = x.get(java.util.Calendar.HOUR_OF_DAY) * 60 + x.get(java.util.Calendar.MINUTE);
            }
        } catch (RuntimeException ignored) { }   // no times: no bead
        return HandsPlan.words(h, mi, next, Digits.latin());
    }

    /** 4.4 «يفتح على طول»: the adhan or a dua plays, the adhan is a minute away, or it is not the iqama yet; whether the bar is shown or not. No prayer part in the home: only what plays */
    static boolean prayer(Context c, ConfigSnapshot snap) {
        if (NowPlaying.adhanLive() || NowPlaying.duaName() != null) return true;
        if (snap == null || snap.partOff("prayer")) return false;
        try {
            DayParts d = DayParts.now(c, snap.placeFragment(), snap.placeTicket());
            return AdhanBarText.text(System.currentTimeMillis(), new long[]{d.fajr, d.dhuhr, d.asr, d.maghrib, d.isha}, d.friday, false, 1, NowPlaying.unsaid(c)) != null;
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** What the bar says now, or null: it is off, nothing is near, or the times are out of reach. */
    static String text(Context c, ConfigSnapshot snap) {
        if (!snap.adhanBarOn) return maghrib(c, snap);
        sa.urtv.home.tilawah.PrayerScreen.mask(c);   // loaded before the adhan's own check below (4.4 beta 4)
        if (NowPlaying.duaName() != null) return null;   // 4.4: a dua plays: its card says it
        try {
            if (NowPlaying.adhanLive()) {
                if (sa.urtv.home.tilawah.PrayerScreen.hiddenNow(NowPlaying.adhanPrayer())) return null;   // 4.4 beta 4: this prayer is set to no screen
                boolean friday = false;
                try { friday = DayParts.now(c, snap.placeFragment(), snap.placeTicket()).friday; } catch (RuntimeException ignored) { }
                return AdhanBarText.playing(NowPlaying.adhanPrayer(), friday, NowPlaying.adhanStopKey(c));
            }
            DayParts d = DayParts.now(c, snap.placeFragment(), snap.placeTicket());
            String t = AdhanBarText.text(System.currentTimeMillis(), new long[]{d.fajr, d.dhuhr, d.asr, d.maghrib, d.isha}, d.friday, snap.latin(), snap.adhanLead(), sa.urtv.home.tilawah.PrayerScreen.mask(c));
            return t != null ? t : maghrib(c, snap);
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** 4.5 «قبل المغرب»: its line stands where the one before every adhan is off: Maghrib only, its last ten minutes only */
    private static String maghrib(Context c, ConfigSnapshot snap) {
        if (!sa.urtv.home.tilawah.MaghribSettings.counts(c) || snap.partOff("prayer") || !snap.cityChosen || IftarPlan.clockOff(snap.fragment) || NowPlaying.duaName() != null || NowPlaying.adhanLive()) return null;
        try {
            long at = DayParts.now(c, snap.placeFragment(), snap.placeTicket()).maghrib;
            return AdhanBarText.before(System.currentTimeMillis(), at, 3, snap.latin());
        } catch (RuntimeException e) { return null; }
    }
}
