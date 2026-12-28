package sa.urtv.home;

import java.util.TimeZone;

/**
 * «وقت الأطفال كل يوم», every rule of it, with no Android in it (tests/KidsDayRun.java runs it): how long the children may watch in a day, on school days and at the weekend apart, or
 * until an hour of the evening. It is not a second timer: while a child is really using the TV it puts what is left of the day into the one running time (WatchRule), so the kind
 * words, the moon's page, the end, more time and the PIN are all that one's own; and it takes it out again when the screen is off or a grown-up has the TV.
 *
 * Nobody there for an hour or more: a day that was begun does not go on by itself. The sheet asks once who is there now; no answer in half a minute is «the children».
 *
 * Off by default, and it rests while there is no family PIN. The day begins at 04:00 of the TV, by the clock nobody can move (WatchClock).
 */
final class KidsDay {
    private KidsDay() { }

    /** a look comes once a minute while it counts: more than this between two looks is a TV that slept, and is not counted */
    static final long CREDIT = 90_000L;
    /** the look once a minute */
    static final long TICK = 60_000L;
    private static final long DAY = 24 * 3600_000L;
    /** the screen off, or our screensaver on, for so long: whoever comes now may be somebody else; and how long the question waits for its answer */
    static final long LEFT = 3600_000L, ANSWER = 30_000L;
    /** the lengths a parent may choose, in minutes, and the hours of the evening (minutes from midnight; after 1440 is after midnight) */
    static final int[] LENGTHS = {15, 30, 45, 60, 90, 120, 150, 180, 240, 300};
    static final int FIRST_HOUR = 12 * 60, LAST_HOUR = 24 * 60, HOUR_STEP = 30;

    static final class Day {
        // what the parents chose
        boolean on;
        /** only when a parent starts it; else whenever kids mode is on */
        boolean press;
        /** until an hour; else so many minutes */
        boolean hour;
        int school = 60, weekend = 120, schoolAt = 20 * 60, weekendAt = 21 * 60;

        // this day
        /** 04:00 after it; 0: no day yet */
        long ends;
        /** the hour it lasts until, today (hour) */
        long at;
        /** Friday or Saturday */
        boolean rest;
        /** what they used, and what a parent gave on top */
        long used, extra;
        /** with an hour: a parent gave time beyond it, until then */
        long grown;
        /** when they began today */
        long first;
        /** a parent opened the TV for today; a parent started it (press) */
        boolean free, started;

        // the last look
        boolean counted, kidsMode;
        long up;
        int boot;
        /** when somebody was last there (our clock), and when it was asked who it is (the time since the TV's start; 0: nothing is asked) */
        long seen, asked;
    }

    // ------------------------------------------------------------------ the look

    /** One look at both: the clock, the day, then the time that runs. */
    static WatchRule.Do look(Day d, WatchRule.State s, WatchRule.Now n) {
        long moved = WatchRule.settle(s, n);
        if (d.seen > 0) d.seen += moved;
        count(d, n);
        boolean ask = who(d, s, n), gone = step(d, s, n);
        WatchRule.Do o = WatchRule.due(s, n);
        o.ask = ask;
        if (s.overDay && s.over > 0) s.over = d.ends;
        if (gone) o.page = true;
        boolean wake = s.end > 0 && !s.day || s.offUp > 0;   // what must come though the TV sleeps: a time that runs, not the day's count
        if (s.over == 0 && (rules(d, n) || d.counted) && (o.next < 0 || o.next > TICK)) { o.next = TICK; o.wake = false; }   // also while the screen is off: whoever turns it on is seen within a minute
        else if (d.on && d.free && n.kidsMode && (o.next < 0 || o.next > d.ends - s.clock.at)) o.next = Math.max(500, d.ends - s.clock.at);   // a parent opened it for today: the next day begins by itself
        if (d.asked > 0) o.next = Math.max(500, Math.min(o.next < 0 ? ANSWER : o.next, d.asked + ANSWER - n.up));
        o.wake &= wake;
        return o;
    }

    /**
     * Who is there: the question is up for half a minute at most, whether it can be seen or not, and then it is the children. Only for a day that would go on: never for its first
     * minute, for one that is used up, or for a time the parents gave the children themselves. @return it is to be asked now
     */
    private static boolean who(Day d, WatchRule.State s, WatchRule.Now n) {
        if (!n.using || d.asked > n.up) d.asked = 0;   // nobody answered and the screen went off, or the TV has started again: asked anew
        if (!n.using) return false;
        long now = s.clock.at;
        if (n.kidsMode && !d.kidsMode) d.seen = now;   // a parent has just given the TV to the children
        boolean on = now < d.ends && rules(d, n) && d.used > 0 && left(d, now) > 0 && s.over == 0 && !(s.end > 0 && s.kids && !s.day);
        if (on && d.asked > 0 && n.up - d.asked < ANSWER) return false;
        if (on && d.asked == 0 && d.seen > 0 && now - d.seen >= LEFT) {
            if (n.adhan) return false;   // the adhan first
            d.asked = Math.max(1, n.up);
            return true;
        }
        d.asked = 0;
        d.seen = now;
        return false;
    }

    /** the answer. The children: their day goes on. {@code grown}, after the PIN: the TV is the grown-ups', and today waits for a parent to start it again (kids mode, where it is on, is turned off by the caller) */
    static void answer(Day d, WatchRule.State s, WatchRule.Now n, boolean grown) {
        WatchRule.settle(s, n);
        d.asked = 0;
        d.seen = s.clock.at;
        if (!grown) return;
        d.started = d.counted = false;
        WatchRule.pause(s);
    }

    /** the TV is the children's now: what they have may not be made more by a press alone */
    static boolean theirs(Day d, WatchRule.Now n) { return n.pin && (n.kidsMode || rules(d, n)); }

    /** starting this new time asks the family PIN: a children's time of {@code length} (millis) that is more than what is left of their day, or their first one in kids mode */
    static boolean asks(Day d, WatchRule.State s, WatchRule.Now n, long length, boolean kids) {
        return kids && theirs(d, n) && !(rules(d, n) && length <= left(d, s.clock.now(n.wall, n.up, n.boot, n.auto)));
    }

    /** the day's rule holds now: it is on, there is a PIN, and it is the children who have the TV */
    static boolean rules(Day d, WatchRule.Now n) { return d.on && n.pin && !d.free && (d.press ? d.started : n.kidsMode); }

    /** @return the day has nothing left and the page is to be seen, though nothing ran */
    private static boolean step(Day d, WatchRule.State s, WatchRule.Now n) {
        long now = s.clock.at;
        if (!n.pin) d.on = false;   // no PIN: nobody could give more time or end it. The choices stay, a parent turns it on again
        turn(d, now, n.zone);
        if (n.kidsMode && !d.kidsMode) d.free = false;   // a parent has given the TV to the children again
        d.kidsMode = n.kidsMode;
        boolean rules = rules(d, n);
        d.counted = d.on && n.using && d.asked == 0 && s.over == 0 && (rules || s.kids && s.end > 0);
        if (d.counted && d.first == 0) d.first = now;

        if (s.over > 0) {
            if (s.overDay && !rules) { s.over = 0; s.offUp = 0; s.overDay = false; }   // the grown-ups have the TV again
            return false;
        }
        if (!rules || !n.using || d.asked > 0) { WatchRule.pause(s); return false; }
        if (s.end > 0 && s.kids && !s.day) return false;   // a time the parents gave the children themselves: it is the one that rules
        long left = left(d, now);
        if (!s.day) {
            if (s.end > 0 && s.end - now <= left) return false;   // a grown-ups' time that ends first
            if (left <= 0) {   // they had it all already: the page, and nothing turns off under a parent's hand
                s.over = d.ends;
                s.overDay = true;
                return true;
            }
            WatchRule.lend(s, n, left);
        }
        s.end = now + left;
        s.total = total(d, now, left);
        return false;
    }

    /** what was watched since the last look. The screen went off somewhere in between: half a minute, so on and off again wins nothing */
    private static void count(Day d, WatchRule.Now n) {
        long since = d.boot == n.boot && n.up >= d.up ? n.up - d.up : 0;   // the TV has started again: the minute before it is lost, never more
        if (d.counted) d.used += Math.min(since, n.using ? CREDIT : TICK / 2);
        d.up = n.up;
        d.boot = n.boot;
    }

    /** the day of yesterday is over */
    private static void turn(Day d, long now, TimeZone zone) { if (d.ends == 0 || now >= d.ends || d.ends - now > DAY + 3600_000L) fresh(d, now, zone); }

    /** a new day: nothing used, nothing given */
    private static void fresh(Day d, long now, TimeZone zone) {
        d.used = d.extra = d.grown = d.first = 0;
        d.free = d.started = false;
        place(d, now, zone);
    }

    /** which day this is, and its hour: once, so another time zone in the TV's settings gives nothing until the next one */
    private static void place(Day d, long now, TimeZone zone) {
        d.ends = WatchRule.newDay(now, zone);
        java.util.Calendar c = java.util.Calendar.getInstance(zone, java.util.Locale.ROOT);
        c.setTimeInMillis(d.ends - DAY + 3600_000L);   // an hour into it: the day's own name, before midnight and after it
        int w = c.get(java.util.Calendar.DAY_OF_WEEK);
        d.rest = w == java.util.Calendar.FRIDAY || w == java.util.Calendar.SATURDAY;
        d.at = WatchRule.nextAt(d.ends - DAY, zone, (d.rest ? d.weekendAt : d.schoolAt) % 1440);
    }

    // ------------------------------------------------------------------ what a person does

    /** The parents' choices (the settings page). A change holds at once, and today's count stays. */
    static void choose(Day d, WatchRule.State s, WatchRule.Now n, Day from) {
        WatchRule.settle(s, n);
        boolean first = !d.on && from.on;
        d.on = from.on && n.pin;
        d.press = from.press;
        d.hour = from.hour;
        d.school = length(from.school);
        d.weekend = length(from.weekend);
        d.schoolAt = hour(from.schoolAt);
        d.weekendAt = hour(from.weekendAt);
        d.seen = s.clock.at;
        if (first) fresh(d, s.clock.at, n.zone);   // it begins now, not with what was watched before it
        else place(d, s.clock.at, n.zone);
        if (s.overDay && left(d, s.clock.at) > 0) { s.over = 0; s.offUp = 0; s.overDay = false; }
    }

    /** a parent starts it (press) */
    static void begin(Day d, WatchRule.State s, WatchRule.Now n) {
        if (theirs(d, n)) WatchRule.settle(s, n); else trust(d, s, n);   // in kids mode a press asks no PIN, so it says nothing about the clock
        turn(d, s.clock.at, n.zone);   // first the new day, then its start: the page may have stood open over 04:00
        d.started = true;
        d.free = false;
        d.asked = 0;
        d.seen = s.clock.at;
    }

    /** «زيادة» on the day's own time, or after it was over. False: it is not the day's (WatchRule.more is the one) */
    static boolean more(Day d, WatchRule.State s, WatchRule.Now n, int minutes) {
        if (!(s.day && s.end > 0 || s.overDay && s.over > 0)) return false;
        trust(d, s, n);
        long now = d.seen = s.clock.at, m = WatchRule.length(minutes), left = left(d, now) + m;
        if (d.hour) d.grown = now + left; else d.extra = left + d.used - chosen(d);
        s.over = 0;
        s.offUp = 0;
        s.overDay = false;
        s.held = 0;
        s.warned = WatchRule.NONE;
        s.from = left;
        if (s.day) s.end = now + left;
        return true;
    }

    /** «أوقف الوقت», or a parent opens the TV: today asks for nothing more, until the children get the TV again or the next day */
    static void stop(Day d, WatchRule.State s, WatchRule.Now n) {
        boolean theirs = s.day || s.kids || s.over > 0 || rules(d, n);
        count(d, n);
        WatchRule.stop(s, n);
        if (!theirs || !d.on) return;
        d.started = false;
        d.free = !d.press;
        d.counted = false;
    }

    /** a parent is here: the clock on the wall is right */
    private static void trust(Day d, WatchRule.State s, WatchRule.Now n) {
        WatchRule.settle(s, n);
        long moved = WatchRule.trust(s, n);
        if (Math.abs(moved) <= WatchClock.JUMP) return;
        if (d.grown > 0) d.grown += moved;
        if (d.first > 0) d.first += moved;
        if (d.seen > 0) d.seen += moved;
        place(d, s.clock.at, n.zone);
    }

    // ------------------------------------------------------------------ what a screen asks

    private static long chosen(Day d) { return (d.rest ? d.weekend : d.school) * WatchRule.MIN; }

    /** what is left of this day, in millis, by our own clock */
    static long left(Day d, long now) {
        if (d.hour) return Math.max(0, Math.min(d.ends, Math.max(d.at, d.grown)) - now);
        return Math.max(0, Math.min(d.ends - now, chosen(d) + d.extra - d.used));
    }

    /** the whole of it, for the moon's place */
    private static long total(Day d, long now, long left) {
        return Math.max(left, d.hour ? now + left - (d.first == 0 ? now : d.first) : chosen(d) + d.extra);
    }

    static int length(int m) { int best = LENGTHS[0]; for (int l : LENGTHS) if (Math.abs(l - m) < Math.abs(best - m)) best = l; return best; }

    static int hour(int at) { return Math.max(FIRST_HOUR, Math.min(LAST_HOUR, at / HOUR_STEP * HOUR_STEP)); }

    // ------------------------------------------------------------------ kept as one line

    static String line(Day d) {
        return "on=" + b(d.on) + ";press=" + b(d.press) + ";hour=" + b(d.hour) + ";s=" + d.school + ";w=" + d.weekend + ";sa=" + d.schoolAt + ";wa=" + d.weekendAt
                + ";ends=" + d.ends + ";at=" + d.at + ";rest=" + b(d.rest) + ";used=" + d.used + ";extra=" + d.extra + ";grown=" + d.grown + ";first=" + d.first
                + ";free=" + b(d.free) + ";started=" + b(d.started) + ";counted=" + b(d.counted) + ";kids=" + b(d.kidsMode) + ";up=" + d.up + ";boot=" + d.boot
                + ";seen=" + d.seen + ";asked=" + d.asked;
    }

    private static int b(boolean v) { return v ? 1 : 0; }

    /** a line that is empty or broken is no daily time */
    static Day parse(String line) {
        Day d = new Day();
        if (line == null || line.isEmpty()) return d;
        try {
            for (String part : line.split(";")) {
                int eq = part.indexOf('=');
                if (eq < 0) continue;
                long v = Long.parseLong(part.substring(eq + 1));
                boolean y = v == 1;
                switch (part.substring(0, eq)) {
                    case "on": d.on = y; break;
                    case "press": d.press = y; break;
                    case "hour": d.hour = y; break;
                    case "s": d.school = length((int) v); break;
                    case "w": d.weekend = length((int) v); break;
                    case "sa": d.schoolAt = hour((int) v); break;
                    case "wa": d.weekendAt = hour((int) v); break;
                    case "ends": d.ends = v; break;
                    case "at": d.at = v; break;
                    case "rest": d.rest = y; break;
                    case "used": d.used = Math.max(0, v); break;
                    case "extra": d.extra = v; break;
                    case "grown": d.grown = v; break;
                    case "first": d.first = v; break;
                    case "free": d.free = y; break;
                    case "started": d.started = y; break;
                    case "counted": d.counted = y; break;
                    case "kids": d.kidsMode = y; break;
                    case "up": d.up = v; break;
                    case "boot": d.boot = (int) v; break;
                    case "seen": d.seen = v; break;
                    case "asked": d.asked = v; break;
                    default: break;
                }
            }
        } catch (NumberFormatException e) {
            return new Day();
        }
        return d;
    }
}
