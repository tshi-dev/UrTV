package sa.urtv.home.setup;

/**
 * R-1440: our home was the TV's home and is not now, or the step that makes it so was cut half way. Until now that was one line for six seconds, with no button, often one start late, and
 * nothing at all after a trial that a restart had cut. Now our app says it once per loss on the home's bar, with one button; this class says when, and keeps the last reason for the
 * reports (a fixed word and a day). It decides nothing about who may be the home: that is HomeTrust, HomeSwitch and the rescue, as before. Never against the person: «تراجع»,
 * «ريموتي ما يشتغل», a home they installed, or a no to this very question end it. No Android in here: tests/HomeLostRun.java.
 */
final class HomeLost {
    static final String FILE = "home-lost.txt";
    static final String NEW = "new", TOLD = "told", BACK = "back";
    /** so many «لاحقاً» in all (each to a loss of its own), and it is not said again: whoever says no twice has chosen */
    static final int NOES = 2;

    /** the last reason (a fixed word, "" none ever) and its day, which loss it is about, whether that one was said, the noes so far */
    final String reason, day, about, said;
    final int noes;

    HomeLost(String reason, String day, String about, String said, int noes) { this.reason = reason; this.day = day; this.about = about; this.said = said; this.noes = noes; }

    static HomeLost parse(String t) {
        try {
            String[] f = t.trim().split(" ");
            if (f.length == 5 && f[0].matches("[a-z_]{1,24}") && f[1].matches("\\d{4}-\\d\\d-\\d\\d") && f[3].matches(NEW + "|" + TOLD + "|" + BACK)) return new HomeLost(f[0], f[1], f[2], f[3], Math.max(0, Integer.parseInt(f[4])));
        } catch (RuntimeException ignored) { }
        return new HomeLost("", "", "-", BACK, 0);
    }

    String text() { return reason.isEmpty() ? "" : reason + " " + day + " " + (about.isEmpty() ? "-" : about) + " " + said + " " + noes + "\n"; }

    boolean due() { return NEW.equals(said); }

    /** what one look found (SetupHook.lookLost) */
    static final class Look {
        HomeTrust trust;
        /** SetupEngine.HOME_WANTED as it is on the disk; null: never written (a TV that comes from 4.3.8 has none) */
        String wanted;
        /** Android opens ours for Home   ... or never named ours, also on the day the trial passed: there the add-on brings ours (RoleBootRule.neverOurs) */
        boolean ours, neverOurs;
        /** the add-on stands in the TV's list of such services (one that is there and does not run has a line of its own) */
        boolean addon;
        /** R-1445: the TV opened its own home at this start though the role is ours (RoleBootRule.tookStart) */
        boolean atStart;
        /** RoleBootRule.took: who holds Home */
        int who;
    }

    /** ours is the home again, or still */
    static final String FINE = "";
    /** nothing can be said: neither a loss nor its end */
    static final String UNKNOWN = "?";
    /** the person's own doing: written for the reports, never asked about */
    static final String CHOSEN = "chosen", PERSON = "person";
    static final String TV = "tv", NOT_KNOWN = "not_known", NOBODY = "nobody", ADDON = "addon_off", START = "start", UPDATE = "update", CUT = "cut", UNFINISHED = "unfinished", UNREADABLE = "unreadable";
    /** ours is still the TV's home, but the TV's own was opened in its place for a while (only for the reports): after short starts with no key, or because ours kept failing */
    static final String SHORT_STARTS = "short_starts", RESTS = "home_failed";

    /**
     * the word for what the look found. A failed trial counts only when nobody could finish it (the power, the time of the whole trial, adb): one that ended at the squares or at Home may be a
     * dead remote, and is not offered again by itself
     */
    static String of(Look l) {
        HomeTrust t = l.trust;
        if (l.ours && !t.mayTake()) return UNKNOWN;   // Android opens ours, and the state is not one of ours: nothing was lost
        switch (t.state) {
            case FAILED:
                if (t.owed()) return UNKNOWN;   // the TV's own home is still being put back: no trial may start yet
                switch (t.get("why")) {
                    case "restart": case "old_switch": return CUT;
                    case "time": case "adb": case "arm": case "clear": case "save": case "switch": case "late": case "error": return UNFINISHED;
                    default: return UNKNOWN;
                }
            case NONE: return "1".equals(t.get("wait")) ? UNKNOWN : "1".equals(t.get("lost")) ? UPDATE : UNKNOWN;
            case SAFE: return UNREADABLE;
            case EXISTING: case PASSED:
                if (l.ours && !l.atStart) return FINE;
                if (l.wanted != null && l.wanted.trim().isEmpty()) return UNKNOWN;   // our wish for Home was ended on purpose
                if (l.atStart) return START;
                if (l.who == sa.urtv.home.RoleBootRule.UNASKED) return UNKNOWN;
                if (l.neverOurs) return l.addon ? FINE : ADDON;
                return l.who == sa.urtv.home.RoleBootRule.PERSON ? CHOSEN : l.who == sa.urtv.home.RoleBootRule.TV ? TV : l.who == sa.urtv.home.RoleBootRule.NOBODY ? NOBODY : NOT_KNOWN;
            default: return UNKNOWN;
        }
    }

    /** which loss it is: a trial by its number, so that the next one is another; else the home itself, once until it was ours again */
    static String about(HomeTrust t) { String id = t.get("id"); return t.state == HomeTrust.State.FAILED ? (id.matches("[A-Za-z0-9-]{1,40}") ? id : "trial") : t.state == HomeTrust.State.EXISTING || t.state == HomeTrust.State.PASSED ? "home" : "first"; }

    /** the record after a look; the same object when nothing changed */
    HomeLost seen(String word, String loss, String today) {
        if (UNKNOWN.equals(word)) return this;
        if (FINE.equals(word)) return BACK.equals(said) ? this : new HomeLost(reason, day, about, BACK, noes);
        if (about.equals(loss) && !BACK.equals(said)) return this;   // said, or waiting to be
        return new HomeLost(word, today, loss, CHOSEN.equals(word) || noes >= NOES ? TOLD : NEW, noes);
    }

    /** it was on the screen, or its button was pressed; {@code no}: «لاحقاً» */
    HomeLost told(boolean no) { return due() || no ? new HomeLost(reason, day, about, TOLD, noes + (no ? 1 : 0)) : this; }

    /** a word for the reports alone: whether something is asked stays as it is, and a loss that waits to be said keeps its word */
    HomeLost noted(String word, String today) { return due() ? this : new HomeLost(word, today, about, said, noes); }

    /** the step was cut before ours was the home: other words than for a home that was ours */
    boolean halfWay() { return CUT.equals(reason) || UNFINISHED.equals(reason); }

    /** the person took the TV's own home themselves: nothing is asked about what is lost now ({@link #about}) */
    HomeLost person(String loss, String today) { return new HomeLost(PERSON, today, loss, TOLD, noes); }

    /** the reports' line: a fixed word and a day, nothing else */
    String reportLine() { return "- Home lost: " + (reason.isEmpty() ? "never" : reason + ", " + day + (BACK.equals(said) ? ", ours again" : "")); }
}
