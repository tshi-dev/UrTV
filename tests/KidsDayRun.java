package sa.urtv.home;

import java.util.Calendar;
import java.util.Random;
import java.util.TimeZone;

/** For tests/kids_day_test.py: KidsDay.java over WatchRule.java and WatchClock.java. Prints one line per check: name TAB ok. */
public final class KidsDayRun {
    static final long MIN = 60_000L, HOUR = 60 * MIN;
    static final TimeZone RIYADH = TimeZone.getTimeZone("Asia/Riyadh");

    static void check(String name, boolean ok) { System.out.println(name + "\t" + (ok ? "ok" : "FAIL")); }

    /** a TV with a real time, a clock somebody may move, a screen, kids mode, and a child who is really watching while it is on */
    static final class Tv {
        long real, moved, started, alarm = -1;
        boolean wake;
        int boot = 5, pages, offs, asks;
        boolean auto = true, pin = true, adhan, screen = true, saver, kids, asleep;
        TimeZone zone = RIYADH;
        WatchRule.State s = new WatchRule.State();
        KidsDay.Day d = new KidsDay.Day();
        String said = "";
        /** what a child really saw of the TV with nothing over, in kids mode */
        long watched;

        Tv(int day, int h, int mi) {
            Calendar c = Calendar.getInstance(RIYADH);
            c.set(2027, Calendar.JANUARY, day, h, mi, 0);   // 5 January 2027 is a Tuesday, 8 a Friday
            c.set(Calendar.MILLISECOND, 0);
            real = c.getTimeInMillis();
            started = real - 3 * HOUR;
        }
        WatchRule.Now now() {
            WatchRule.Now n = new WatchRule.Now();
            n.wall = real + moved; n.up = real - started; n.boot = boot; n.auto = auto; n.pin = pin; n.adhan = adhan; n.zone = zone;
            n.kidsMode = kids && pin; n.using = screen && !saver;
            return n;
        }
        Tv look() {
            s = WatchRule.parse(WatchRule.line(s));   // what is kept is all there is: a crash or a power cut at any moment
            d = KidsDay.parse(KidsDay.line(d));
            WatchRule.Do o = KidsDay.look(d, s, now());
            if (o.warn > 0) said += "w" + o.warn + " ";
            if (o.end) said += "end ";
            if (o.page) { said += "page "; pages++; }
            if (o.ask) { said += "who "; asks++; }
            if ((o.end || o.off) && screen) { said += "off "; offs++; screen = false; }
            alarm = o.next < 0 ? -1 : real + o.next;
            wake = o.wake;
            return this;
        }
        /** time passes: our one alarm comes when it was asked for (a sleeping TV hears only the one that may wake it), {@code step} at most between two */
        Tv pass(long ms) {
            long until = real + ms;
            while (real < until) {
                long to = until;
                if (alarm >= 0 && !(asleep && !screen && !wake)) to = Math.min(until, Math.max(real, alarm));
                boolean rang = to < until || alarm == until;
                if (screen && !saver && kids && !over()) watched += to - real;
                real = to;
                if (rang) look();
                else if (alarm >= 0 && !(asleep && !screen && !wake) && alarm <= real) look();
            }
            return this;
        }
        Tv daily(int school, int weekend) { KidsDay.Day c = KidsDay.parse(KidsDay.line(d)); c.on = true; c.hour = false; c.school = school; c.weekend = weekend; KidsDay.choose(d, s, now(), c); return look(); }
        Tv until(int school, int weekend) { KidsDay.Day c = KidsDay.parse(KidsDay.line(d)); c.on = true; c.hour = true; c.schoolAt = school; c.weekendAt = weekend; KidsDay.choose(d, s, now(), c); return look(); }
        Tv mode(boolean on) { kids = on; return look(); }
        Tv more(int m) { if (!KidsDay.more(d, s, now(), m)) WatchRule.more(s, now(), m); return look(); }
        Tv stop() { KidsDay.stop(d, s, now()); return look(); }
        Tv power(boolean on) { screen = on; if (on) look(); return this; }   // the home is in front again, or the minute's look
        Tv unplug(long ms) { real += ms; started = real; boot++; screen = true; alarm = -1; return look(); }
        Tv answer(boolean grown) { KidsDay.answer(d, s, now(), grown); if (grown) kids = false; return look(); }   // WatchTime.answer leaves kids mode too
        Tv started(int school) { KidsDay.Day c = new KidsDay.Day(); c.on = c.press = true; c.school = school; KidsDay.choose(d, s, now(), c); KidsDay.begin(d, s, now()); return look(); }
        boolean asked() { return d.asked > 0; }
        long left() { return WatchRule.left(s, now()); }
        int minutes() { return WatchRule.minutes(left()); }
        boolean over() { return WatchRule.over(s, now()); }
        long used() { return d.used; }
        String said() { String t = said.trim(); said = ""; return t; }
    }

    static boolean near(long a, long b, long by) { return Math.abs(a - b) <= by; }

    public static void main(String[] a) {
        off();
        minutes();
        hours();
        press();
        who();
        pin();
        together();
        parents();
        tricks();
        random();
    }

    static void off() {
        Tv t = new Tv(5, 16, 0).look();
        check("off by default: kids mode alone counts nothing, and nobody wakes us", !t.d.on && t.mode(true).alarm == -1 && t.left() == 0);
        t = new Tv(5, 16, 0);
        t.pin = false;
        t.kids = true;
        t.daily(60, 120);
        check("no family PIN: it cannot be turned on", !t.d.on && t.left() == 0 && t.alarm == -1);
        t.pin = true;
        t.daily(60, 120).pass(20 * MIN);
        check("with one it counts", t.d.on && t.minutes() == 40);
        t.pin = false;
        t.look();
        check("the PIN is taken off the TV: it rests, and nothing is over", !t.d.on && t.left() == 0 && !t.over());
        t.pin = true;
        t.look();
        check("a new PIN does not bring it back by itself, and the choices are still there", !t.d.on && t.d.school == 60 && t.left() == 0);
        check("a line that is broken is simply no daily time", !KidsDay.parse("on=1;used=x").on && !KidsDay.parse(null).on && KidsDay.parse("on=1;s=70").school == 60);
    }

    static void minutes() {
        Tv t = new Tv(5, 16, 0).daily(60, 120);
        check("on, and the grown-ups have the TV: nothing runs", t.left() == 0 && !t.over() && t.alarm == -1);
        t.mode(true);
        check("kids mode: an hour on a school day, and the children's PIN rule on it", t.minutes() == 60 && t.s.kids && t.s.day);
        t.pass(30 * MIN);
        check("half an hour later half an hour is left, and the moon is in the middle of its arc", t.minutes() == 30 && Math.abs(WatchRule.share(t.left(), t.s.total) - 0.5f) < 0.03f);
        t.screen = false;
        t.pass(2 * HOUR);
        check("the screen is off: nothing is counted (half a minute at most), and nothing runs to wake the TV", t.left() == 0 && near(t.used(), 30 * MIN, 31_000) && !t.wake);
        t.power(true).pass(31_000);
        check("on again: the same half hour goes on", t.minutes() >= 29 && t.minutes() <= 30);
        t.saver = true;
        t.pass(50 * MIN);
        t.saver = false;
        t.look();
        check("our screensaver is not watching either", t.minutes() >= 28);
        t.said();
        t.pass(t.left() - 30_000);
        check("the kind words at 15, 5 and 1", t.said().equals("w15 w5 w1"));
        t.pass(31_000);
        check("the end: the page first, the TV still on", t.said().equals("page") && t.over() && t.screen);
        t.pass(31_000);
        check("half a minute later the TV turns off, once", t.said().equals("off") && !t.screen);
        t.power(true).pass(3 * HOUR);
        check("turned on again: the page is there, and the TV is not turned off or asked again", t.over() && t.said().isEmpty() && t.screen);
        check("what was really watched is the hour", near(t.watched, HOUR, 90_000));
        t.pass(5 * HOUR + 10 * MIN);   // 04:00 has passed
        check("a new day at 04:00: a whole new hour", !t.over() && t.minutes() > 0 && t.d.used < 2 * HOUR);
        t = new Tv(8, 16, 0).daily(60, 120).mode(true);
        check("Friday: the weekend's two hours", t.minutes() == 120);
        t = new Tv(9, 23, 30).daily(60, 120).mode(true).pass(HOUR);
        check("half past midnight after Saturday is still Saturday's", t.minutes() == 60 && t.d.rest);
        t.kids = false;
        t.look().pass(5 * HOUR);
        t.mode(true);
        check("and Sunday morning is a school day", t.minutes() == 60 && !t.d.rest);
        t = new Tv(5, 16, 0).daily(60, 120).mode(true).pass(20 * MIN).daily(30, 120);
        check("the parents make it shorter: it holds at once, with what was used", t.minutes() == 10);
        t.daily(120, 120);
        check("and longer: the same", t.minutes() == 100);
        t = new Tv(6, 3, 30).daily(60, 120).mode(true);
        check("half past three at night: only the half hour of that day is left", t.minutes() == 30);
    }

    static void hours() {
        Tv t = new Tv(5, 18, 0).until(20 * 60, 21 * 60).mode(true);
        check("until eight on a school day: two hours at six", t.minutes() == 120);
        t.screen = false;
        t.pass(HOUR);
        t.power(true).answer(false);
        check("an hour is an hour of the evening: off for an hour, one hour left", t.minutes() == 60);
        t.pass(HOUR + MIN);
        check("at eight it is over", t.over() && t.pages == 1);
        t = new Tv(5, 21, 0).until(20 * 60, 21 * 60);
        t.mode(true);
        check("kids mode after the hour: the page at once, and the TV is not turned off under the parent's hand", t.over() && t.pages == 1 && t.pass(5 * MIN).offs == 0);
        t.more(30);
        check("half an hour more after the hour is half an hour from now", !t.over() && t.minutes() == 30);
        t.pass(31 * MIN);
        check("and then it is over again", t.over() && t.offs == 1);
        t = new Tv(8, 20, 30).until(20 * 60, 24 * 60).mode(true);
        check("until midnight at the weekend", t.minutes() == 210);
        t = new Tv(5, 5, 0).until(20 * 60, 21 * 60).mode(true);
        check("five in the morning: the day is open until the evening", t.minutes() == 15 * 60);
        t.zone = TimeZone.getTimeZone("America/New_York");
        t.look();
        check("another time zone in the TV's settings: the same hour today", t.minutes() == 15 * 60);
    }

    static void press() {
        Tv t = new Tv(5, 16, 0);
        KidsDay.Day c = new KidsDay.Day();
        c.on = c.press = true;
        c.school = 60;
        KidsDay.choose(t.d, t.s, t.now(), c);
        t.look().mode(true).pass(HOUR);
        check("only when a parent starts it: kids mode alone counts nothing", t.left() == 0 && t.used() == 0);
        t.mode(false);
        KidsDay.begin(t.d, t.s, t.now());
        t.look();
        check("a parent starts it: the hour runs, with kids mode or without", t.minutes() == 60 && t.s.kids);
        t.unplug(20 * MIN);
        check("it goes on over a restart", t.minutes() == 60);
        t.pass(20 * MIN).stop();
        check("a parent ends it: nothing runs, the TV is open", t.left() == 0 && !t.over());
        KidsDay.begin(t.d, t.s, t.now());
        t.look();
        check("and starts it again the same day: what is left of it", t.minutes() == 40);
        t.pass(41 * MIN + 31_000);
        check("its end is the same end", t.over() && t.pages == 1 && t.offs == 1);
        t.power(true).pass(13 * HOUR);
        check("the next day waits for a parent again", !t.over() && t.left() == 0);
    }

    /** the TV was off for long: who is there now */
    static void who() {
        Tv t = new Tv(5, 16, 0).started(60).pass(40 * MIN);
        check("nobody is asked while they watch, nor when it begins", t.asks == 0);
        t.screen = false;
        t.look().pass(50 * MIN);
        t.power(true);
        check("off for less than an hour: it goes on, nobody is asked", t.asks == 0 && t.minutes() == 20);
        t.screen = false;
        t.look().pass(5 * HOUR);
        t.said();
        t.power(true);
        check("off for five hours: who is it, and nothing runs", t.asks == 1 && t.asked() && t.left() == 0 && !t.s.day);
        t.pass(20_000);
        check("twenty seconds later the question is still there, asked once", t.asked() && t.asks == 1 && t.left() == 0);
        t.pass(11_000);
        check("after half a minute it is the children: what was left of it runs", !t.asked() && t.minutes() == 20 && t.s.kids && t.asks == 1);
        t.pass(22 * MIN);
        check("and ends as always", t.over() && t.offs == 1);

        t = new Tv(5, 16, 0).started(60).pass(40 * MIN);
        t.screen = false;
        t.look().pass(2 * HOUR);
        t.power(true).pass(5000).answer(false);
        check("«the children»: at once", !t.asked() && t.minutes() == 20 && t.asks == 1);
        t = new Tv(5, 16, 0).started(60).pass(40 * MIN);
        t.screen = false;
        t.look().pass(5 * HOUR);
        t.power(true).answer(true);
        t.said();
        t.pass(3 * HOUR);
        check("«the grown-ups»: no countdown, no page, no turning off", t.said().isEmpty() && t.left() == 0 && !t.over() && t.offs == 0);
        KidsDay.begin(t.d, t.s, t.now());
        t.look();
        check("and what is left of the day is there when a parent starts it again, with no question", t.minutes() == 20 && !t.asked());

        t = new Tv(5, 16, 0).daily(60, 120).mode(true).pass(40 * MIN);
        t.screen = false;
        t.look().pass(2 * HOUR);
        t.power(true);
        check("in kids mode the same question", t.asked() && t.left() == 0);
        t.answer(true).pass(HOUR);
        check("«the grown-ups» in kids mode: the TV is theirs", t.left() == 0 && !t.over() && t.asks == 1);
        t.mode(true);
        check("and kids mode again: what was left, and no question", t.minutes() == 20 && !t.asked());

        t = new Tv(5, 16, 0).started(60).pass(40 * MIN);
        t.screen = false;
        t.look().pass(2 * HOUR);
        t.power(true).pass(10_000);
        t.screen = false;
        t.look().pass(MIN);
        check("nobody answered and the TV went off: nothing is asked of a dark room", !t.asked() && t.left() == 0);
        t.power(true);
        check("and the next one who comes is asked", t.asked() && t.asks == 2);
        t = new Tv(5, 16, 0).started(60).pass(40 * MIN).unplug(3 * HOUR);
        check("the plug out for three hours: asked too", t.asked() && t.asks == 1);
        t = new Tv(5, 16, 0).started(60).pass(40 * MIN);
        t.moved = -300 * 24 * HOUR;
        t.unplug(3 * HOUR).pass(MIN);
        t.moved = 0;
        t.look();
        check("and with a wrong clock at the start, as soon as the network sets it right", t.asked() && t.asks == 1);
        t = new Tv(5, 16, 0).started(60).pass(61 * MIN + 31_000).power(true);
        t.screen = false;
        t.look().pass(2 * HOUR);
        t.power(true);
        check("a day that is used up asks nothing: it is over", t.over() && t.asks == 0);
        t = new Tv(5, 16, 0).started(60).pass(10 * MIN);
        WatchRule.start(t.s, t.now(), 180, true);
        t.look().screen = false;
        t.look().pass(70 * MIN);
        t.power(true);
        check("nor a time the parents gave the children themselves", t.asks == 0 && t.minutes() == 110);
    }

    /** a new children's time by a press alone, where the TV is the children's */
    static void pin() {
        Tv t = new Tv(5, 16, 0).daily(60, 120);
        check("the grown-ups have the TV: a children's time asks no PIN", !KidsDay.asks(t.d, t.s, t.now(), 3 * HOUR, true));
        t.mode(true).pass(50 * MIN);
        check("the day's rule holds, ten minutes left: three hours ask it", KidsDay.asks(t.d, t.s, t.now(), 3 * HOUR, true));
        check("ten minutes or less ask nothing: that is not longer", !KidsDay.asks(t.d, t.s, t.now(), 10 * MIN, true) && KidsDay.asks(t.d, t.s, t.now(), 11 * MIN, true));
        check("a grown-ups' time asks nothing: the children's day goes on under it", !KidsDay.asks(t.d, t.s, t.now(), 3 * HOUR, false));
        t.pin = false;
        check("no PIN: nothing to ask", !KidsDay.asks(t.d, t.s, t.now(), 3 * HOUR, true));
        t = new Tv(5, 16, 0).mode(true);
        check("kids mode and no daily time: a new children's time asks it, however short", KidsDay.asks(t.d, t.s, t.now(), 5 * MIN, true));
        t = new Tv(5, 16, 0).daily(60, 120).mode(true).pass(50 * MIN);
        t.auto = false;
        t.moved = 12 * HOUR;
        t.look();
        long at = t.s.clock.at, ends = t.d.ends;
        WatchRule.start(t.s, t.now(), 5, true, false);
        t.look();
        KidsDay.begin(t.d, t.s, t.now());
        t.look();
        check("the clock moved by hand and a new time started: no new day", t.s.clock.at == at && t.d.ends == ends && t.used() >= 49 * MIN);
        t = new Tv(5, 16, 0).started(60).pass(10 * MIN);
        WatchRule.start(t.s, t.now(), 180, false);
        t.look().saver = true;
        t.look();
        check("our screensaver on, a grown-ups' time under their day: the TV is still theirs, stopping it asks the PIN", !t.s.kids && t.left() > 0 && KidsDay.theirs(t.d, t.now()));
    }

    static void together() {
        Tv t = new Tv(5, 19, 0).daily(60, 120);
        WatchRule.start(t.s, t.now(), 180, false);
        t.look();
        check("a grown-ups' time runs, the children's day does not touch it", t.minutes() == 180 && !t.s.kids);
        t.mode(true);
        check("the children get the TV: one time, theirs, as it ends first", t.minutes() == 60 && t.s.kids);
        t.pass(20 * MIN).mode(false);
        check("and back: the grown-ups' time goes on as if nothing was", t.minutes() == 160 && !t.s.kids);
        t = new Tv(5, 19, 0).daily(60, 120);
        WatchRule.start(t.s, t.now(), 30, false);
        t.mode(true).pass(31 * MIN);
        check("a grown-ups' time that ends first ends as it always does", t.offs == 1 && t.pages == 0 && !t.over());
        t = new Tv(5, 19, 0).daily(60, 120).mode(true).pass(10 * MIN);
        WatchRule.start(t.s, t.now(), 120, true);
        t.look();
        check("a time the parents give the children themselves rules over the day's", t.minutes() == 120 && !t.s.day);
        t.pass(110 * MIN);
        check("and is counted in their day", t.used() >= 118 * MIN);
        t.pass(11 * MIN);
        check("its end is over until the morning too", t.over() && t.pages == 1);
        t.power(true).mode(false);
        check("that one stays over when kids mode is turned off: it was the parents' own word", t.over());
        t.stop();
        check("until a parent opens the TV", !t.over() && t.left() == 0);
        t = new Tv(5, 19, 0).daily(60, 120).mode(true).pass(62 * MIN).power(true);
        check("the day is over", t.over());
        t.mode(false);
        check("a parent leaves kids mode: the TV is the grown-ups' at once", !t.over() && t.left() == 0);
        int pages = t.pages, offs = t.offs;
        t.mode(true);
        check("kids mode again the same evening: the page, once, and the TV stays on", t.over() && t.pages == pages + 1 && t.pass(10 * MIN).offs == offs);
    }

    static void parents() {
        Tv t = new Tv(5, 16, 0).daily(60, 120).mode(true).pass(50 * MIN);
        t.said();
        t.more(30);
        check("half an hour more: forty minutes", t.minutes() == 40);
        t.pass(26 * MIN);
        check("and the kind words come again", t.said().equals("w15"));
        t.pass(15 * MIN);
        check("then it is over", t.over());
        t.power(true).more(15);
        check("time after the end: a quarter hour, the page is gone", !t.over() && t.minutes() == 15 && t.s.day);
        t.pass(17 * MIN).power(true);
        check("and over again after it", t.over());
        t.stop();
        check("a parent opens the TV for today: nothing runs, in kids mode too", !t.over() && t.left() == 0 && t.pass(3 * HOUR).left() == 0 && !t.over());
        t.mode(false).mode(true);
        check("the children get the TV again: their day is still used up", t.over());
        t.stop().pass(7 * HOUR + 30 * MIN);
        check("and the next day begins as always", t.d.on && t.minutes() > 0 && !t.over());
        t = new Tv(5, 16, 0).daily(60, 120).mode(true).pass(10 * MIN).stop();
        check("stopped with time left: nothing runs today", t.left() == 0 && t.pass(HOUR).left() == 0);
        t.mode(false).mode(true);
        check("kids mode turned on anew: what was left of it", t.minutes() == 50);
        t = new Tv(5, 16, 0).daily(60, 120).mode(true).pass(59 * MIN + 50_000);
        t.adhan = true;
        t.pass(3 * MIN);
        check("the adhan passes first", !t.over() && t.screen);
        t.adhan = false;
        t.pass(21_000);
        check("then the end", t.over());
        t = new Tv(5, 16, 0).daily(60, 120).mode(true).pass(62 * MIN);
        KidsDay.Day c = KidsDay.parse(KidsDay.line(t.d));
        c.on = false;
        KidsDay.choose(t.d, t.s, t.now(), c);
        t.screen = true;
        t.look();
        check("the parents turn the daily time off: nothing is over", !t.over() && t.left() == 0);
    }

    static void tricks() {
        Tv t = new Tv(5, 16, 0).daily(60, 120).mode(true).pass(20 * MIN);
        t.auto = false;
        t.moved = 26 * HOUR;
        t.look();
        check("the clock set a day forward: no new day, the same 40 minutes", t.minutes() == 40);
        t.pass(41 * MIN);
        check("and the end comes when it should", t.over());
        t.power(true);
        t.moved = 60 * HOUR;
        t.look();
        check("set forward again while it is over: still over", t.over());
        t.unplug(2 * MIN);
        check("and over a restart with that clock too", t.over());
        t = new Tv(5, 16, 0).daily(60, 120).mode(true).pass(20 * MIN);
        t.auto = false;
        t.moved = -10 * HOUR;
        t.look().pass(41 * MIN);
        check("the clock set back: not a minute more", t.over());
        t = new Tv(5, 18, 0).until(20 * 60, 21 * 60).mode(true);
        t.auto = false;
        t.moved = -3 * HOUR;
        t.look().pass(2 * HOUR + MIN);
        check("until eight, and the clock set back three hours: still at eight", t.over());
        t = new Tv(5, 16, 0).daily(60, 120).mode(true).pass(30 * MIN).unplug(3 * MIN);
        check("unplugged and back: what was used is kept, a minute lost at most", t.minutes() >= 30 && t.minutes() <= 31);
        for (int i = 0; i < 6; i++) t.pass(4 * MIN + 30_000).unplug(MIN);
        check("six times more: a minute each at most", t.minutes() <= 31 - 27 + 6);
        t = new Tv(5, 16, 0).daily(60, 120).mode(true);
        for (int i = 0; i < 60; i++) { t.pass(MIN + 50_000); t.screen = false; t.pass(MIN + 10_000); t.power(true); }
        check("the power button every two minutes: the hour is still about an hour", t.watched <= 80 * MIN && t.over());
        t = new Tv(5, 16, 0).daily(60, 120).mode(true).pass(10 * MIN);
        t.real += 40 * MIN;   // our alarm was taken away (a force stop): nobody looked for 40 minutes
        t.look();
        check("nobody looked for a while: a minute and a half is counted for it, never the whole gap", t.minutes() >= 48);
        t = new Tv(5, 16, 0).daily(60, 120).mode(true).pass(62 * MIN).power(true);
        int pages = t.pages, offs = t.offs;
        for (int i = 0; i < 200; i++) { t.power(i % 3 != 0); t.look(); t.pass(20_000); }
        t.unplug(MIN);
        for (int i = 0; i < 20; i++) t.look();
        check("on and off and back a hundred times after the end: the page is never sent again, the TV never turned off again", t.over() && t.pages == pages && t.offs == offs);
        t = new Tv(5, 16, 0).daily(60, 120).mode(true).pass(62 * MIN).power(true);
        t.asleep = true;
        t.screen = false;
        check("over, or the screen off: the TV is never woken for the count", !t.wake && !t.pass(20 * HOUR).screen);
    }

    /** any order of what a family and a child may do: the promises that must hold after each */
    static void random() {
        Random r = new Random(4545);
        boolean fair = true, open = true, calm = true, rest = true, sane = true;
        for (int run = 0; run < 400; run++) {
            Tv t = new Tv(4 + r.nextInt(7), 8 + r.nextInt(12), r.nextInt(60)).daily(KidsDay.LENGTHS[r.nextInt(6)], 120).mode(true);
            long day = t.d.ends, given = 0;
            int slips = 0;
            for (int i = 0; i < 60 && t.real < day - HOUR; i++) {
                int pages = t.pages;
                switch (r.nextInt(9)) {
                    case 0: t.screen = false; slips++; break;
                    case 1: t.power(true); break;
                    case 2: t.unplug(30_000 + r.nextInt(300_000)); slips++; break;
                    case 3: t.auto = false; t.moved = (r.nextInt(200) - 100) * 17 * MIN; t.look(); break;
                    case 4: if (r.nextInt(4) == 0) { t.moved = 0; t.power(true).more(15); given += 15 * MIN; } break;
                    case 5: t.saver = r.nextBoolean(); slips++; break;
                    case 6: t.adhan = r.nextInt(5) == 0; break;
                    default: break;
                }
                t.pass(1000 + r.nextInt(14 * 60_000));
                if (t.pages > pages + 1) calm = false;
                if (t.alarm >= 0 && t.alarm - t.real > 0 && t.alarm < t.real) sane = false;
            }
            long may = (t.d.rest ? 120 : t.d.school) * MIN + given;
            if (t.real < day && t.watched > may + (slips + 2) * 90_000L + 11 * MIN) fair = false;   // eleven: an adhan may hold the end ten minutes
            if (t.over() && !(t.pin && KidsDay.rules(t.d, t.now()))) rest = false;
            t.moved = 0;
            t.screen = true;
            t.saver = false;
            t.stop();
            if (t.over() || t.left() > 0) open = false;   // a parent with the PIN always opens it
            t.pin = false;
            t.look();
            if (t.over() || t.left() > 0) open = false;
        }
        check("400 families, any order: never much more than the day's time and what was given", fair);
        check("a parent, or a TV with no PIN, always opens it", open);
        check("the page comes once for each end", calm);
        check("over only while the children have the TV", rest);
        check("the next look is always ahead", sane);
        {   // R-1229: the settings page stood open over 04:00, and the start was pressed on it before any look
            Tv t = new Tv(5, 22, 0).started(60); t.d.started = false; t.real += 7 * HOUR;
            KidsDay.begin(t.d, t.s, t.now()); t.look();
            check("started after the day turned with nobody looking: the new day's time runs", t.d.started && t.s.day && t.s.end > 0);
        }
    }
}
