package sa.urtv.home;

import java.util.Calendar;
import java.util.TimeZone;

/** For tests/watch_rule_test.py: WatchRule.java and WatchClock.java. Prints one line per check: name TAB ok. */
public final class WatchRuleRun {
    static final long MIN = 60_000L, HOUR = 60 * MIN;
    static final TimeZone RIYADH = TimeZone.getTimeZone("Asia/Riyadh");

    static void check(String name, boolean ok) { System.out.println(name + "\t" + (ok ? "ok" : "FAIL")); }

    /** a TV with a real time, a clock on the wall that somebody may move, a start and an end */
    static final class Tv {
        long real, moved, started;
        int boot = 5;
        boolean auto = true, pin = true, adhan, sheet;
        TimeZone zone = RIYADH;
        WatchRule.State s = new WatchRule.State();
        String said = "";
        Tv(int h, int mi) {
            Calendar c = Calendar.getInstance(RIYADH);
            c.set(2027, Calendar.JANUARY, 5, h, mi, 0);
            c.set(Calendar.MILLISECOND, 0);
            real = c.getTimeInMillis();
            started = real - 3 * HOUR;
        }
        WatchRule.Now now() {
            WatchRule.Now n = new WatchRule.Now();
            n.wall = real + moved; n.up = real - started; n.boot = boot; n.auto = auto; n.pin = pin; n.adhan = adhan; n.sheet = sheet; n.zone = zone;
            return n;
        }
        WatchRule.Do look() {
            s = WatchRule.parse(WatchRule.line(s));   // what is kept is all there is
            WatchRule.Do d = WatchRule.look(s, now());
            if (d.warn > 0) said += "w" + d.warn + " ";
            if (d.end) said += "end ";
            if (d.page) said += "page ";
            if (d.off) said += "off ";
            return d;
        }
        /** time passes the way WatchTime lives it: it looks when it asked to be woken */
        Tv pass(long ms) {
            long until = real + ms;
            for (int i = 0; i < 5000; i++) {
                WatchRule.Do d = look();
                if (d.next < 0 || real + d.next > until) break;
                real += d.next;
            }
            real = until;
            look();
            return this;
        }
        /** no look at all (nobody wakes us) */
        Tv sleep(long ms) { real += ms; return this; }
        Tv off(long ms) { real += ms; started = real; boot++; return this; }
        /** the plug out for so long, on a TV that starts with a wrong clock and hears from the network a minute later */
        Tv plug(long ms) { off(ms); moved = -300 * 24 * HOUR; look(); pass(MIN); moved = 0; look(); return this; }
        long left() { return WatchRule.left(s, now()); }
        int minutes() { return WatchRule.minutes(left()); }
        boolean over() { return WatchRule.over(s, now()); }
        String said() { String t = said.trim(); said = ""; return t; }
    }

    static String hm(long wall) {
        Calendar c = Calendar.getInstance(RIYADH);
        c.setTimeInMillis(wall);
        return c.get(Calendar.HOUR_OF_DAY) + ":" + c.get(Calendar.MINUTE);
    }

    public static void main(String[] a) {
        Tv t = new Tv(18, 0);
        check("nothing chosen: nothing runs, nothing is over, nobody wakes us", t.look().next == -1 && t.left() == 0 && !t.over());
        WatchRule.start(t.s, t.now(), 120, false);
        check("two hours: a hundred and twenty minutes left", t.minutes() == 120);
        t.pass(100 * MIN);
        check("20 minutes before the end: not a word yet", t.said().isEmpty() && t.minutes() == 20);
        t.pass(19 * MIN + 30_000);
        check("the kind words at 15, 5 and 1", t.said().equals("w15 w5 w1"));
        t.pass(MIN);
        check("a grown-ups' end: the TV turns off, and there is no page", t.said().equals("end") && t.left() == 0 && !t.over());
        check("and nothing is waited for after it", t.look().next == -1);

        t = new Tv(18, 0);
        WatchRule.start(t.s, t.now(), 15, false);
        t.pass(16 * MIN);
        check("a quarter of an hour is not told that it has 15 minutes", t.said().equals("w5 w1 end"));

        t = new Tv(18, 0);
        WatchRule.start(t.s, t.now(), 60, false);
        t.pass(50 * MIN);
        t.said();
        WatchRule.more(t.s, t.now(), 30);
        check("half an hour more on ten minutes is forty", t.minutes() == 40);
        t.pass(41 * MIN);
        check("the words are said again after more time", t.said().equals("w15 w5 w1 end"));

        t = new Tv(18, 0);
        WatchRule.start(t.s, t.now(), 60, false);
        WatchRule.stop(t.s, t.now());
        t.pass(2 * HOUR);
        check("stopped: the TV does not turn off", t.said().isEmpty() && t.left() == 0);
        WatchRule.more(t.s, t.now(), 30);
        check("more time on nothing is nothing", t.left() == 0);

        // an hour of the day
        t = new Tv(18, 7);
        WatchRule.startUntil(t.s, t.now(), 20 * 60 + 30, false);
        check("until 20:30 at 18:07", t.minutes() == 143 && hm(t.s.end).equals("20:30"));
        t = new Tv(23, 50);
        WatchRule.startUntil(t.s, t.now(), 30, false);
        check("until 00:30 at 23:50 is tonight's", t.minutes() == 40);
        check("the picker opens two hours ahead, on a quarter", WatchRule.firstAt(18 * 60 + 7, -1) == 20 * 60 + 15);
        check("the picker opens on the last hour when it is still ahead", WatchRule.firstAt(18 * 60, 21 * 60) == 21 * 60);
        check("and not on one that has passed", WatchRule.firstAt(22 * 60, 21 * 60) == 0);
        check("a step is a quarter of an hour", WatchRule.step(20 * 60, 1, 18 * 60) == 20 * 60 + 15 && WatchRule.step(20 * 60, -1, 18 * 60) == 19 * 60 + 45);
        check("never before now", WatchRule.step(18 * 60 + 15, -1, 18 * 60 + 2) == 18 * 60 + 15);
        check("never the quarter that is a minute away", WatchRule.step(18 * 60 + 15, -1, 18 * 60 + 13) == 18 * 60 + 30);
        check("over midnight", WatchRule.step(23 * 60 + 45, 1, 22 * 60) == 0);
        int hour = 20 * 60;
        for (int i = 0; i < 100; i++) hour = WatchRule.step(hour, 1, 18 * 60);
        check("never more than twelve hours ahead", hour == 6 * 60);

        // the children's time
        t = new Tv(18, 0);
        WatchRule.start(t.s, t.now(), 60, true);
        t.pass(60 * MIN + 1000);
        check("kids: the end is the moon's page, not a black screen", t.said().equals("w15 w5 w1 page") && t.over());
        t.pass(29_000);
        check("the TV is still on for the page", t.said().equals("off") || t.said().isEmpty());
        t.pass(MIN);
        t.said();
        check("it is over still, and the TV is not turned off a second time", t.over() && t.look().off == false);
        t.pass(7 * HOUR + 55 * MIN);
        check("five minutes before eight hours are over: still over", t.over() && hm(t.real).equals("2:56"));
        t.pass(5 * MIN);
        check("eight hours after the end: a normal TV", !t.over() && t.said().isEmpty());
        t = new Tv(22, 0);
        WatchRule.start(t.s, t.now(), 60, true);
        t.pass(5 * HOUR + 59 * MIN);
        check("ended at eleven: over until four", t.over() && hm(t.real).equals("3:59"));
        t.pass(MIN);
        check("at four a new day", !t.over());
        t = new Tv(4, 30);
        WatchRule.start(t.s, t.now(), 30, true);
        t.pass(31 * MIN);
        check("ended at five in the morning: over", t.over() && t.said().equals("w15 w5 w1 page off"));
        t.pass(8 * HOUR);
        check("but not for the whole day after it", !t.over());
        t = new Tv(18, 0);
        WatchRule.start(t.s, t.now(), 60, true);
        t.zone = TimeZone.getTimeZone("Pacific/Auckland");   // there it is four in the morning
        t.pass(61 * MIN);
        check("another time zone set before the end brings no four o'clock nearer", t.over() && t.s.over - t.real > 7 * HOUR);

        t = new Tv(18, 0);
        WatchRule.start(t.s, t.now(), 60, true);
        t.pass(61 * MIN);
        check("half a minute after the page the TV turns off, once", t.said().equals("w15 w5 w1 page off"));
        t.off(MIN);
        t.look();
        check("turned off and on again: still over", t.over() && t.said().isEmpty());
        t.off(5 * MIN);
        check("the plug pulled: still over", t.over());
        WatchRule.more(t.s, t.now(), 30);
        check("more time by the parents: half an hour, and not over", !t.over() && t.minutes() == 30);
        t.pass(31 * MIN);
        check("and it ends as the first one did", t.said().equals("w15 w5 w1 page off") && t.over());
        WatchRule.stop(t.s, t.now());
        t.pass(HOUR);
        check("the parents open the TV: no time, no page", !t.over() && t.said().isEmpty());

        t = new Tv(18, 0);
        WatchRule.start(t.s, t.now(), 60, true);
        t.pass(20 * MIN);
        t.off(10 * MIN);
        t.look();
        check("kids: a power cut keeps the running time", t.minutes() == 30);
        t.off(40 * MIN);
        check("the time ended while the TV was off: turned on, it is over", t.look().page && t.over());
        t = new Tv(18, 0);
        WatchRule.start(t.s, t.now(), 60, true);
        t.pass(MIN);
        t.off(14 * HOUR);
        check("turned on the next morning: a normal TV", !t.look().page && !t.over() && t.left() == 0);

        t = new Tv(18, 0);
        WatchRule.start(t.s, t.now(), 60, false);
        t.pass(20 * MIN);
        t.off(MIN);
        check("grown-ups: a restart forgets it", t.left() == 0);
        t.pass(HOUR);
        check("and it never ends late", t.said().isEmpty());
        t = new Tv(18, 0);
        WatchRule.start(t.s, t.now(), 60, false);
        t.sleep(3 * HOUR);
        check("grown-ups: a TV that slept through the end is not turned off in the face of who turned it on", !t.look().end && t.left() == 0);

        // the plug, and a TV that starts with a wrong clock
        t = new Tv(18, 0);
        WatchRule.start(t.s, t.now(), 120, true);
        t.pass(100 * MIN).plug(MIN);
        check("100 of 120 minutes used, the plug out for a minute: 18 are left, not the whole of it", t.minutes() == 18);
        for (int i = 0; i < 5; i++) t.pass(2 * MIN).plug(MIN);
        check("five times more: it is used up as it should be", t.minutes() <= 1 || t.over());
        t = new Tv(18, 0);
        WatchRule.start(t.s, t.now(), 120, true);
        WatchRule.Do look = t.look();
        check("while a children's time runs it is looked at once a minute, and the TV is not woken for it", look.next == MIN && !look.wake);
        t = new Tv(18, 0);
        WatchRule.start(t.s, t.now(), 120, true);
        t.pass(30 * MIN).off(59 * MIN).look();
        check("off for 59 minutes: it goes on, and those are gone", t.minutes() == 31);
        t = new Tv(18, 0);
        WatchRule.start(t.s, t.now(), 120, true);
        t.pass(30 * MIN).off(61 * MIN).look();
        t.pass(3 * HOUR);
        check("off for more than an hour: it is over quietly, no page and no turning off", t.said().isEmpty() && t.left() == 0 && !t.over());
        check("and the sheet can say why, for today", t.s.lost > t.s.clock.at);
        WatchRule.start(t.s, t.now(), 30, true);
        check("until a new time is chosen", t.s.lost == 0 && t.minutes() == 30);
        t = new Tv(18, 0);
        WatchRule.start(t.s, t.now(), 120, true);
        t.pass(90 * MIN).off(11 * HOUR).look();
        t.pass(HOUR);
        check("the next morning: a normal TV, whoever is there", t.said().isEmpty() && t.left() == 0 && !t.over());
        t = new Tv(20, 0);
        WatchRule.start(t.s, t.now(), 120, true);
        t.pass(30 * MIN).plug(11 * HOUR);
        t.pass(3 * HOUR);
        check("and with a wrong clock at the start: the same, as soon as the network says so", t.said().isEmpty() && t.left() == 0 && !t.over());
        t = new Tv(18, 0);
        WatchRule.start(t.s, t.now(), 60, true);
        t.pass(61 * MIN).off(3 * HOUR).look();
        check("one that was over already stays over, however long the TV was off", t.over());
        t = new Tv(18, 0);
        t.moved = -10 * HOUR;
        t.auto = false;
        WatchRule.start(t.s, t.now(), 60, true, false);
        check("a time that nobody typed the PIN for says nothing about the clock", t.minutes() == 60 && t.s.clock.at == t.now().wall);
        t = new Tv(18, 0);
        WatchRule.start(t.s, t.now(), 60, true);
        t.look();
        t.auto = false;
        t.moved = 12 * HOUR;
        t.look();
        long at = t.s.clock.at;
        WatchRule.start(t.s, t.now(), 60, true, false);
        check("moved by hand and started anew: our own clock goes on", t.s.clock.at == at && t.minutes() == 60);

        // the TV turns off half a minute after the page
        t = new Tv(18, 0);
        WatchRule.start(t.s, t.now(), 60, true);
        t.pass(60 * MIN + 5000);
        t.said();
        t.sleep(2 * HOUR).look();
        t.pass(5 * MIN);
        check("it slept through that: turned on two hours later, it is not turned off in the face of who did", t.over() && t.said().isEmpty());
        t = new Tv(18, 0);
        WatchRule.start(t.s, t.now(), 60, true);
        t.pass(60 * MIN + 5000);
        t.said();
        t.sheet = true;
        t.pass(4 * MIN);
        check("a parent is at the sheet, the PIN half typed: it waits", t.over() && t.said().isEmpty());
        t.sheet = false;
        t.pass(MIN);
        check("and turns off when nobody is", t.said().equals("off"));
        t = new Tv(18, 0);
        WatchRule.start(t.s, t.now(), 60, true);
        t.pass(60 * MIN);
        t.said();
        t.sheet = true;
        t.pass(12 * MIN);
        check("but not for ever", t.said().equals("off"));

        // no PIN
        t = new Tv(18, 0);
        t.pin = false;
        WatchRule.start(t.s, t.now(), 60, true);
        t.pass(61 * MIN);
        check("no PIN: the kids' switch does nothing, the TV just turns off", t.said().equals("w15 w5 w1 end") && !t.over());
        t = new Tv(18, 0);
        WatchRule.start(t.s, t.now(), 60, true);
        t.pass(61 * MIN);
        t.pin = false;
        check("the PIN taken away (from the computer): not over any more", !t.over() && t.look().next == -1);

        // the adhan
        t = new Tv(18, 0);
        WatchRule.start(t.s, t.now(), 30, true);
        t.pass(29 * MIN + 30_000);
        t.said();
        t.adhan = true;
        t.pass(3 * MIN);
        check("the adhan passes before the end", t.said().isEmpty() && !t.over() && t.minutes() == 1);
        t.adhan = false;
        t.pass(MIN);
        check("and then it ends", t.said().equals("page off"));
        t = new Tv(18, 0);
        WatchRule.start(t.s, t.now(), 30, false);
        t.adhan = true;
        t.pass(45 * MIN);
        check("a sound that never ends does not hold it for ever", t.said().equals("w15 w5 w1 end"));

        // the clock on the wall
        t = new Tv(18, 0);
        WatchRule.start(t.s, t.now(), 120, true);
        t.pass(30 * MIN);
        t.auto = false;
        t.look();
        t.moved = -5 * HOUR;
        t.look();
        check("the clock five hours back: not a minute more", t.minutes() == 90);
        t.moved = 24 * HOUR;
        t.look();
        check("the clock a day forward: not a minute less", t.minutes() == 90 && !t.over());
        t.pass(91 * MIN);
        check("it ends when it should", t.over());
        t.moved = 48 * HOUR;
        t.pass(MIN);
        check("two days forward is not a new day", t.over());
        t.off(MIN);
        t.look();
        check("nor after a restart", t.over());
        t.auto = true;
        t.look();
        t.pass(5 * MIN);
        check("nor with the network's clock on again before the network came", t.over());
        t.moved = 0;
        t.look();
        check("the network sets it right: still over", t.over());
        t.pass(9 * HOUR);
        check("and at four a new day", !t.over());
        t = new Tv(18, 0);
        WatchRule.start(t.s, t.now(), 30, true);
        t.pass(31 * MIN);
        t.auto = false;
        t.moved = 24 * HOUR;
        t.look();
        t.off(12 * HOUR);
        t.moved = 0;
        t.auto = true;
        t.look();
        check("moved, turned off, set right over night: the morning is a new day", !t.over());

        t = new Tv(18, 0);
        t.moved = -40 * 365 * 24 * HOUR;
        WatchRule.start(t.s, t.now(), 60, true);
        t.pass(10 * MIN);
        t.moved = 0;
        t.look();
        check("a TV that starts in the wrong year: the network sets it right, and an hour is still an hour", t.minutes() == 50);
        t = new Tv(18, 0);
        t.auto = false;
        t.moved = -40 * 365 * 24 * HOUR;
        WatchRule.start(t.s, t.now(), 60, true);
        t.pass(61 * MIN);
        t.off(12 * HOUR);
        t.moved = -40 * 365 * 24 * HOUR - 13 * HOUR;
        t.look();
        check("a TV with no clock of its own: over until the PIN, never a crash", t.over());
        WatchRule.stop(t.s, t.now());
        check("and the PIN opens it", !t.over());

        // the moon, and what is kept
        check("the moon: high with all of it, on the ground at the end", WatchRule.share(60, 60) == 1f && WatchRule.share(0, 60) == 0f && WatchRule.share(15, 60) == .25f);
        t = new Tv(18, 0);
        WatchRule.startUntil(t.s, t.now(), 21 * 60, true);
        check("kept and read again: the same line", WatchRule.line(WatchRule.parse(WatchRule.line(t.s))).equals(WatchRule.line(t.s)));
        check("a broken line is no time at all", WatchRule.parse("at=1;end=x;;over").end == 0 && WatchRule.parse("").over == 0 && WatchRule.parse(null).end == 0);
        check("the last choice is remembered", t.s.lastMinutes == 0 && t.s.lastAt == 21 * 60 && t.s.lastKids);
        check("minutes are rounded up, and never none while it runs", WatchRule.minutes(1) == 1 && WatchRule.minutes(61_000) == 1 && WatchRule.minutes(90_000) == 2 && WatchRule.minutes(0) == 0);
        {   // R-1229: summer time begins in the night (Berlin, 28 March 2027, 02:00 is 03:00)
            Calendar c = Calendar.getInstance(TimeZone.getTimeZone("Europe/Berlin")); c.set(2027, Calendar.MARCH, 27, 23, 0, 0); c.set(Calendar.MILLISECOND, 0);
            Tv x = new Tv(20, 0); x.zone = c.getTimeZone(); x.started += c.getTimeInMillis() - x.real; x.real = c.getTimeInMillis();
            WatchRule.start(x.s, x.now(), 30, true); x.pass(31 * MIN);
            c.set(2027, Calendar.MARCH, 28, 4, 0, 0);
            check("the clock changes in the night: over until 04:00 as the wall says it", x.s.over == c.getTimeInMillis());
        }
    }
}
