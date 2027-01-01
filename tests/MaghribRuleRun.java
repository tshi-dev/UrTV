package sa.urtv.home.tilawah;

/** For tests/maghrib_test.py: «قبل المغرب» with no Android: what may be asked, when it is due, and every evening second by second (CONTRACT-45 chapter B). */
public final class MaghribRuleRun {
    static int bad;
    static void ok(String n, boolean v) { System.out.println((v ? "PASS " : "FAIL ") + n); if (!v) bad++; }

    /** an evening: what the TV says at each second, and what the rule answers */
    static final class Eve {
        final MaghribRule.Quiet q; int t = 0; final MaghribRule.Now n = new MaghribRule.Now(); final StringBuilder did = new StringBuilder(); int last = -1;
        Eve(boolean film, boolean own) { q = new MaghribRule.Quiet(film, own); n.back = true; n.on = true; n.screen = true; n.others = film ? 1 : 0; n.ownPlaying = own; }
        /** go on until second `to`, obeying as the TV would */
        Eve to(int to) {
            while (t < to && last != MaghribRule.END && last != MaghribRule.GO_ON) {
                t++; n.since = t * 1000L;
                int a = q.step(n); last = a;
                if (a == MaghribRule.WAIT) continue;
                did.append(t).append(a == MaghribRule.MUTE ? "mute " : a == MaghribRule.PAUSE_OWN ? "own " : a == MaghribRule.HUSH_OWN ? "hush " : a == MaghribRule.END ? "end " : "goon ");
                if (a == MaghribRule.MUTE) { n.muted = n.marked = true; }
                if (a == MaghribRule.PAUSE_OWN) n.ownPlaying = false;
            }
            return this;
        }
        Eve adhan(boolean sounds) { n.adhan = true; n.adhanSounds = sounds; n.ownPlaying = false; return this; }
        Eve over() { n.adhan = n.adhanSounds = false; return this; }
        String did() { return did.toString().trim(); }
    }
    static void is(String n, Eve e, String want) { ok(n + "  [" + e.did() + "]", e.did().equals(want)); }

    public static void main(String[] a) {
        ok("four words, always; on without count and hush is bad, back without hush is bad", MaghribRule.fits(true, true, true, true) && MaghribRule.fits(true, true, false, false) && MaghribRule.fits(true, false, true, false)
            && !MaghribRule.fits(true, false, false, false) && !MaghribRule.fits(true, true, false, true) && !MaghribRule.fits(false, false, false, true) && MaghribRule.fits(false, false, false, false));
        long m = 1_798_900_000_000L;
        ok("due in its minute only: not before, not 61 seconds late, never without a time", MaghribRule.due(m, m) && MaghribRule.due(m + 60_000, m) && !MaghribRule.due(m + 60_001, m) && !MaghribRule.due(m - 1, m) && !MaghribRule.due(m, 0));
        ok("the next one: today's until its minute has passed, then tomorrow's", MaghribRule.next(m, m, m + 86_400_000) == m && MaghribRule.next(m + 59_999, m, m + 86_400_000) == m && MaghribRule.next(m + 60_000, m, m + 86_400_000) == m + 86_400_000);
        ok("the line: the last ten minutes, not at the minute itself", MaghribRule.counts(m - 600_000, m) && !MaghribRule.counts(m - 600_001, m) && !MaghribRule.counts(m, m) && MaghribRule.counts(m - 1, m));

        Eve e = new Eve(true, false).to(1); e.n.others = 0; is("a film that pauses, no adhan: on again after four minutes, never a mute", e.to(300), "240goon");
        e = new Eve(true, false); is("a film that does not pause: muted after two seconds, back after four minutes, and no «go on» was owed", e.to(300), "2mute 240end");
        e = new Eve(true, false).to(1); e.n.others = 0; e.n.back = false; is("back is off: it stays paused", e.to(300), "240end");
        e = new Eve(true, false).to(4); e.n.others = 0; is("it falls silent under our mute: ours or their hand, nobody can tell; the mute goes and nothing is sent", e.to(300), "2mute 7end");
        e = new Eve(true, false).to(60); e.n.others = 0; is("under our mute they paused it themselves: the mute goes at once, nothing starts", e.to(300), "2mute 63end");
        e = new Eve(true, false).to(60); e.n.muted = false; is("they unmuted: over at once", e.to(300), "2mute 61end");
        e = new Eve(true, false).to(1); e.n.others = 0; e.to(50); e.n.others = 1; is("they played it again in the quiet: over, nothing of ours follows", e.to(300), "52end");
        e = new Eve(true, false); e.n.muted = true; is("muted before: no mute of ours, nothing to take away", e.to(300), "240end");
        e = new Eve(false, false); e.n.others = 0; e.to(1); e.n.others = 1; is("nothing played at the minute, something began after it: that is theirs, it is not muted", e.to(300), "240end");
        for (int when : new int[] {1, 2, 30, 200}) {
            e = new Eve(true, false).to(when); e.n.screen = false; ok("the screen goes off at second " + when + ": over at once  [" + e.to(300).did() + "]", e.did().endsWith((when + 1) + "end") && !e.did().contains("goon"));
            e = new Eve(true, false).to(when); e.n.on = false; ok("turned off at second " + when + ": over at once  [" + e.to(300).did() + "]", e.did().endsWith((when + 1) + "end") && !e.did().contains("goon"));
        }
        e = new Eve(true, false).to(20); e.n.ourPage = true; is("another thing in front (they pressed Home): over", e.to(300), "2mute 23end");
        e = new Eve(true, false); e.n.ourPage = true; e.to(3); e.n.ourPage = false; is("without an adhan a page that goes is their hand", e.to(300), "2mute 6end");
        e = new Eve(true, false); e.n.ourPage = true; e.n.adhan = true; e.to(20); e.n.adhanSounds = true; e.to(22); e.n.ourPage = false; e.to(100); e.n.adhan = e.n.adhanSounds = false; is("our own screensaver that comes with a slow adhan is nobody's hand", e.to(300), "101end");
        e = new Eve(true, false).to(20); e.n.ourPage = true; e.to(21); e.n.ourPage = false; is("one second between two pages is no other app", e.to(300), "2mute 240end");

        e = new Eve(true, false).adhan(true).to(1); e.n.others = 0; e.to(200); e.over(); is("our adhan: never a mute, and the film goes on when it has ended", e.to(900), "201goon");
        e = new Eve(true, false).adhan(true).to(200); e.over(); is("a film that cannot be paused is heard under our adhan: no mute, nothing sent", e.to(900), "201end");
        e = new Eve(true, false).adhan(false).to(1); e.n.others = 0; e.to(30); e.n.adhanSounds = true; e.to(300); e.over(); is("an adhan that loads for half a minute", e.to(900), "301goon");
        e = new Eve(true, false).adhan(false).to(20); e.over(); is("an adhan that never sounded: then it is an evening without one", e.to(900), "21mute 240end");
        e = new Eve(true, false).to(10); e.n.marked = e.n.muted = false; e.adhan(true).to(100); e.over(); is("an adhan begins under our mute (the mark is given back by its start): none of ours again", e.to(900), "2mute 101end");
        e = new Eve(true, false).adhan(true).to(1); e.n.others = 0; e.to(50); e.n.others = 1; is("they played the film during the adhan: over, nothing is sent after it", e.to(900), "52end");
        e = new Eve(true, false).adhan(true).to(1); e.n.others = 0; is("ten minutes are the end whatever happens, and nothing starts over an adhan that still sounds", e.to(900), "600end");
        for (int s = 0; s < 900; s += 7) { Eve x = new Eve(true, false); int muted = -1, end = -1; if (s % 2 == 0) x.adhan(false); x.to(s); if (s % 3 == 0) x.over(); x.to(1000); if (!x.did().matches(".*(end|goon)")) { ok("an evening that never ends at " + s, false); } }
        ok("no evening is without its end", true);

        e = new Eve(false, true).to(1); is("our own recitation, no adhan: paused by us, on again after it", e.to(300), "2own 240goon");
        ok("and what goes on is our own player, not a key to whoever", e.q.own() && !e.q.film());
        e = new Eve(false, true).to(1); e.n.back = false; is("our own recitation, back is off: it stays paused", e.to(300), "2own 240end");
        e = new Eve(false, true).to(20); e.n.ownPlaying = true; is("they started the recitation again", e.to(300), "2own 22end");
        e = new Eve(false, true).adhan(true).to(100); e.over(); is("our own recitation and our adhan: the adhan brings it back itself, as in 4.4", e.to(900), "101end");
        e = new Eve(false, true); e.n.back = false; e.adhan(true).to(100); e.over(); is("the same with back off: the adhan is told once to leave it quiet", e.to(900), "2hush 101end");
        e = new Eve(true, false).to(1); e.n.others = 0; e.to(5); ok("a film we paused: a key, not our player", e.q.film() && !e.q.own());
        System.out.println(bad == 0 ? "ALL PASS" : bad + " FAILED");
    }
}
