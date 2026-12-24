package sa.urtv.home;

import java.util.Calendar;
import java.util.TimeZone;

/**
 * «وقت المشاهدة», every rule of it, with no Android in it (tests/WatchRuleRun.java runs it): one running time for the whole TV, the kind words
 * before it ends, the end, and with «للأطفال» the page that stays until 04:00 or the family PIN. WatchTime is the Android side: it asks look()
 * at each alarm, start of the TV, change of the clock and return to the home, does what it says, and keeps the State.
 *
 * Grown-ups: when the time ends the TV turns off, and that is all; a restart forgets it (as «مؤقت النوم» always did).
 * «للأطفال» (only while there is a PIN): it goes on over a restart, and when it ends our page says so until 04:00 of the TV's next day.
 */
final class WatchRule {
    private WatchRule() { }

    static final long MIN = 60_000L;
    /** the kind words come this many minutes before the end */
    static final int[] WARN = {15, 5, 1};
    /** the moon's page is seen this long before the TV turns off */
    static final long PAGE_FIRST = 30_000L;
    /** an end that comes this late (the TV slept through it) turns nothing off: a grown-up has just turned it on */
    static final long LATE = 3 * MIN;
    /** the adhan is never cut: the end waits for it, a third of a minute at a time, but not longer than ten minutes */
    static final long ADHAN = 20_000L;
    static final int ADHAN_TIMES = 30;
    static final int NONE = 99;
    /** the longest time a person may ask for, in minutes */
    static final int LONGEST = 600;

    /** What is kept (WatchTime writes it as one line). */
    static final class State {
        final WatchClock clock = new WatchClock();
        /** when the running time ends, on our own clock; 0: none */
        long end;
        /** the time since the TV started when it was set (a grown-ups' time from before a restart is forgotten) */
        long since;
        /** the whole of it, for the moon's place */
        long total;
        /** it was «إلى ساعة معيّنة»: it keeps its hour when the clock is set right */
        boolean until;
        /** «للأطفال» */
        boolean kids;
        /** what was left when it was started or grew last, and the last kind word said since */
        long from;
        int warned = NONE;
        /** the time is over until then (our clock); 0: it is not */
        long over;
        /** the TV turns off at this time since its start; 0: not waiting for that */
        long offUp;
        /** how many times the end waited for an adhan */
        int held;
        /** the last choice: minutes, or 0 for an hour of the day (lastAt, in minutes from midnight) */
        int lastMinutes = 60, lastAt = 20 * 60;
        boolean lastKids;

        /** what runs is the children's daily time (KidsDay); it was over because of it */
        boolean day, overDay;
        /** a grown-ups' time that waits under it: when it ends, and since when */
        long restEnd, restSince;
    }

    /** What the look needs to know of the TV. */
    static final class Now {
        long wall, up;
        int boot;
        boolean auto, pin, adhan;
        /** kids mode is on; somebody is really watching (the screen is on, and not our screensaver): KidsDay's */
        boolean kidsMode, using;
        TimeZone zone = TimeZone.getTimeZone("UTC");   // WatchTime.now gives the city's
    }

    /** What is to be done now. */
    static final class Do {
        /** say that this many minutes are left (0: nothing to say) */
        int warn;
        /** the time has just ended: grown-ups: turn off now */
        boolean end;
        /** the kids' time has just ended: the moon's page */
        boolean page;
        /** the page was seen: turn off now */
        boolean off;
        /** look again after this long (millis); -1: nothing is waited for */
        long next = -1;
        /** the TV may be woken for it */
        boolean wake = true;
    }

    // ------------------------------------------------------------------ what a person does

    /** A new time of so many minutes; it takes the place of the one before. */
    static void start(State s, Now n, int minutes, boolean kids) {
        settle(s, n);
        s.clock.trust(n.wall);
        begin(s, n, Math.max(1, Math.min(LONGEST, minutes)) * MIN, false, kids);
        s.lastMinutes = minutes;
        s.lastKids = kids;
    }

    /** A time that ends at an hour of the day (minutes from midnight): its next coming. */
    static void startUntil(State s, Now n, int at, boolean kids) {
        settle(s, n);
        s.clock.trust(n.wall);
        begin(s, n, nextAt(n.wall, n.zone, at) - n.wall, true, kids);
        s.lastMinutes = 0;
        s.lastAt = at;
        s.lastKids = kids;
    }

    private static void begin(State s, Now n, long left, boolean until, boolean kids) {
        s.end = s.clock.at + left;
        s.since = n.up;
        s.total = left;
        s.from = left;
        s.warned = NONE;
        s.until = until;
        s.kids = kids && n.pin;
        s.over = 0;
        s.offUp = 0;
        s.held = 0;
        s.day = s.overDay = false;
        s.restEnd = 0;
    }

    /** «زيادة»: more minutes on the running time, or a new kids' time after it was over. Nothing running and nothing over: nothing. */
    static void more(State s, Now n, int minutes) {
        settle(s, n);
        trust(s, n);
        long m = Math.max(1, Math.min(LONGEST, minutes)) * MIN;
        if (s.end > 0) {
            long left = Math.max(0, s.end - s.clock.at) + m;
            s.end = s.clock.at + left;
            s.total = Math.max(s.total + m, left);
            s.from = left;
            s.warned = NONE;
            s.until = false;
            s.held = 0;
        } else if (s.over > 0) {
            begin(s, n, m, false, true);
        }
    }

    /** a parent is here: the clock on the wall is right, and what is left stays what is left */
    static long trust(State s, Now n) {
        long d = s.clock.trust(n.wall);
        if (s.end > 0) s.end += d;
        if (s.over > 0) s.over += d;
        if (s.restEnd > 0) s.restEnd += d;
        return d;
    }

    /** the children's daily time runs from now; a grown-ups' longer one waits under it */
    static void lend(State s, Now n, long left) {
        s.restEnd = s.end;
        s.restSince = s.since;
        s.end = s.clock.at + left;
        s.since = n.up;
        s.total = s.from = left;
        s.warned = NONE;
        s.until = false;
        s.kids = s.day = true;
        s.held = 0;
    }

    /** nobody of the children is watching: their daily time stands still, and what waited under it goes on */
    static void pause(State s) {
        if (!s.day) return;
        s.day = s.kids = false;
        s.end = s.restEnd > s.clock.at ? s.restEnd : 0;
        s.since = s.restSince;
        s.total = s.from = Math.max(0, s.end - s.clock.at);
        s.warned = NONE;
        s.restEnd = 0;
    }

    /** «أوقف الوقت», or a parent opens the TV after the end: nothing runs, nothing is over. */
    static void stop(State s, Now n) {
        s.clock.look(n.wall, n.up, n.boot, n.auto);
        s.clock.trust(n.wall);
        s.end = 0;
        s.kids = false;
        s.over = 0;
        s.offUp = 0;
        s.day = s.overDay = false;
        s.restEnd = 0;
    }

    // ------------------------------------------------------------------ the look

    /** The clock and what a restart, a PIN that is gone or a new day changed; nothing is said or done yet. */
    static void settle(State s, Now n) {
        boolean restarted = s.clock.at != 0 && !(s.clock.boot == n.boot && n.up >= s.clock.up);
        long moved = s.clock.look(n.wall, n.up, n.boot, n.auto);
        long now = s.clock.at;
        if (s.restEnd > 0) s.restEnd = restarted ? 0 : s.restEnd + moved;
        if (s.end > 0 && moved != 0 && !s.until) s.end += moved;   // the network set the clock right: two hours are still two hours
        if (restarted) s.offUp = 0;
        if (!n.pin) {   // no PIN: nobody could open it again
            if (s.day) pause(s);
            s.kids = false;
            s.over = 0;
            s.offUp = 0;
            s.overDay = false;
        }
        if (s.end > 0 && !s.kids && restarted) s.end = 0;
        if (s.over > 0 && moved != 0) s.over = Math.min(s.over, newDay(now, n.zone));
        if (s.over > 0 && now >= s.over) { s.over = 0; s.offUp = 0; s.overDay = false; }
    }

    static Do look(State s, Now n) {
        settle(s, n);
        return due(s, n);
    }

    /** what is due now, after settle */
    static Do due(State s, Now n) {
        Do d = new Do();
        long now = s.clock.at;
        if (s.end > 0) {
            long left = s.end - now;
            if (left > 0) {
                for (int i = WARN.length - 1; i >= 0; i--) {
                    int t = WARN[i];
                    if (left <= t * MIN + 1500 && t < s.warned && (t + 1) * MIN <= s.from) {
                        s.warned = t;
                        d.warn = minutes(left);
                        break;
                    }
                }
            } else if (n.adhan && s.held < ADHAN_TIMES) {   // the adhan passes first
                s.held++;
                s.end = now + ADHAN;
            } else {
                boolean kids = s.kids;
                long ended = s.end;
                s.overDay = s.day;
                s.end = 0;
                s.kids = s.day = false;
                s.restEnd = 0;
                if (!kids) {
                    d.end = -left <= LATE;
                } else if (newDay(ended, n.zone) > now) {
                    s.over = newDay(ended, n.zone);
                    s.offUp = n.up + PAGE_FIRST;
                    d.page = true;
                }
            }
        }
        if (s.offUp > 0 && !d.page && n.up >= s.offUp) {
            if (n.adhan && s.held < ADHAN_TIMES) { s.held++; s.offUp = n.up + ADHAN; }
            else { s.offUp = 0; d.off = true; }
        }
        d.next = next(s, n);
        return d;
    }

    private static long next(State s, Now n) {
        long now = s.clock.at, next = -1;
        if (s.end > 0) {
            long left = s.end - now;
            next = left;
            for (int t : WARN) if (t < s.warned && (t + 1) * MIN <= s.from && left > t * MIN + 1500) { next = left - t * MIN; break; }
        }
        if (s.offUp > 0) next = next < 0 ? s.offUp - n.up : Math.min(next, s.offUp - n.up);
        if (s.over > 0) next = next < 0 ? s.over - now : Math.min(next, s.over - now);
        return next < 0 ? -1 : Math.max(500, next);
    }

    // ------------------------------------------------------------------ what a screen asks

    /** how long is left, in millis; 0: nothing runs. Changes nothing. */
    static long left(State s, Now n) {
        if (s.end == 0) return 0;
        long now = s.clock.now(n.wall, n.up, n.boot, n.auto);
        boolean kids = s.kids && n.pin;
        if (!SleepWindow.running(s.end, now, kids ? 0 : s.since, n.up)) return 0;
        return s.end - now;
    }

    /** the kids' time is over: our page, until the day's new start or the PIN. Changes nothing. */
    static boolean over(State s, Now n) {
        return s.over > 0 && n.pin && s.clock.now(n.wall, n.up, n.boot, n.auto) < s.over;
    }

    /** the share of the time that is left, 0..1: the moon's place on its arc */
    static float share(long left, long total) {
        return total <= 0 ? 0 : Math.max(0f, Math.min(1f, left / (float) total));
    }

    /** whole minutes, rounded up: «باقي دقيقة» until the very end */
    static int minutes(long left) { return left <= 0 ? 0 : (int) Math.max(1, (left + MIN - 1501) / MIN); }

    /** which of the kind words so many minutes belong to: 15, 5 or 1 */
    static int stage(int minutes) { return minutes <= WARN[2] ? WARN[2] : minutes <= WARN[1] ? WARN[1] : minutes <= WARN[0] ? WARN[0] : NONE; }

    /** 04:00 of the TV's next day after t */
    static long newDay(long t, TimeZone zone) { return nextAt(t, zone, 4 * 60); }

    /** the next time after t when the clock in zone says that minute of the day */
    static long nextAt(long t, TimeZone zone, int minuteOfDay) {
        Calendar c = Calendar.getInstance(zone, java.util.Locale.ROOT);
        c.setTimeInMillis(t);
        c.set(Calendar.HOUR_OF_DAY, minuteOfDay / 60);
        c.set(Calendar.MINUTE, minuteOfDay % 60);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        if (c.getTimeInMillis() <= t) c.add(Calendar.DAY_OF_MONTH, 1);
        return c.getTimeInMillis();
    }

    /** «إلى ساعة معيّنة» opens on the last hour chosen when it is still ahead tonight, else two hours from now, on a quarter */
    static int firstAt(int minuteNow, int last) {
        int ahead = Math.floorMod(last - minuteNow, 1440);
        if (last >= 0 && ahead >= 15 && ahead <= 6 * 60) return last / 15 * 15 % 1440;
        return (minuteNow + 120 + 14) / 15 * 15 % 1440;
    }

    /** one press of the picker: a quarter hour later or earlier; never now or before, never more than twelve hours ahead */
    static int step(int at, int quarters, int minuteNow) {
        int first = (minuteNow / 15 + 1) * 15;   // the first quarter that is still ahead
        if (first - minuteNow < 5) first += 15;
        int ahead = Math.floorMod(at - first, 1440);
        if (ahead >= 12 * 60) ahead = 0;   // it has just passed
        ahead += quarters * 15;
        return (first + Math.max(0, Math.min(12 * 60 - 15, ahead))) % 1440;
    }

    // ------------------------------------------------------------------ kept as one line

    static String line(State s) {
        return "at=" + s.clock.at + ";up=" + s.clock.up + ";boot=" + s.clock.boot + ";shift=" + s.clock.shift + ";auto=" + (s.clock.auto ? 1 : 0)
                + ";end=" + s.end + ";since=" + s.since + ";total=" + s.total + ";until=" + (s.until ? 1 : 0) + ";kids=" + (s.kids ? 1 : 0)
                + ";from=" + s.from + ";warned=" + s.warned + ";over=" + s.over + ";off=" + s.offUp + ";held=" + s.held
                + ";day=" + (s.day ? 1 : 0) + ";od=" + (s.overDay ? 1 : 0) + ";re=" + s.restEnd + ";rs=" + s.restSince
                + ";m=" + s.lastMinutes + ";a=" + s.lastAt + ";k=" + (s.lastKids ? 1 : 0);
    }

    /** a line that is empty or broken is simply no time at all */
    static State parse(String line) {
        State s = new State();
        if (line == null || line.isEmpty()) return s;
        try {
            for (String part : line.split(";")) {
                int eq = part.indexOf('=');
                if (eq < 0) continue;
                long v = Long.parseLong(part.substring(eq + 1));
                switch (part.substring(0, eq)) {
                    case "at": s.clock.at = v; break;
                    case "up": s.clock.up = v; break;
                    case "boot": s.clock.boot = (int) v; break;
                    case "shift": s.clock.shift = v; break;
                    case "auto": s.clock.auto = v == 1; break;
                    case "end": s.end = v; break;
                    case "since": s.since = v; break;
                    case "total": s.total = v; break;
                    case "until": s.until = v == 1; break;
                    case "kids": s.kids = v == 1; break;
                    case "from": s.from = v; break;
                    case "warned": s.warned = (int) v; break;
                    case "over": s.over = v; break;
                    case "off": s.offUp = v; break;
                    case "held": s.held = (int) v; break;
                    case "day": s.day = v == 1; break;
                    case "od": s.overDay = v == 1; break;
                    case "re": s.restEnd = v; break;
                    case "rs": s.restSince = v; break;
                    case "m": s.lastMinutes = (int) v; break;
                    case "a": s.lastAt = (int) v; break;
                    case "k": s.lastKids = v == 1; break;
                    default: break;
                }
            }
        } catch (NumberFormatException e) {
            return new State();
        }
        return s;
    }
}
