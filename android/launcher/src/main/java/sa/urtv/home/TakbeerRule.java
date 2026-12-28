package sa.urtv.home;

/**
 * 4.5 «تكبير العيد»: after which prayers of which days its card shows, and when. The days are the house's own (EidRule.house); the prayers are numbered as DuaAfter's times: the five of today
 * from the dawn, then last night's Isha ({@link #LAST}: just before midnight, its minutes are in the new day). The Fitr: from Maghrib of its eve, once the Eid is sure, to the Eid prayer, so
 * after Maghrib, Isha and the dawn. The Adha: after every prayer from the dawn of Arafah to the Asr of the thirteenth. (binbaz.org.sa/fatwas/5181 and 8774; islamqa.info/ar/answers/48969.)
 * The page has the same (src/eid.js, tkCounts and tkAt); tests/takbeer_rule_test.py runs the two side by side. No Android in here.
 */
final class TakbeerRule {
    private TakbeerRule() { }

    static final int LAST = 5;
    /** minutes: a prayer after its iqama; Friday's sermon and prayer, from the adhan (it has no iqama); and the card's stay */
    static final int PRAYER = 10, FRIDAY = 40, STAY = 5;

    /** the only days anything is worked out in */
    static boolean near(int month, int d) { return month == 9 && d >= 29 || month == 10 && d == 1 || month == 12 && d >= 9 && d <= 13; }

    /** {@code eve}: this evening is surely the eve of the Fitr (EidRule) */
    static boolean counts(int month, int d, boolean eve, int i) {
        if (month == 12) return i == LAST ? d >= 10 && d <= 13 : d >= 9 && (d <= 12 || d == 13 && i <= 2);
        return month == 10 ? d == 1 && (i == 0 || i == LAST) : month == 9 && eve && (i == 3 || i == 4);
    }

    /** from the adhan to the card, in minutes: when the people of the house have prayed */
    static int after(int i, boolean friday, int[] iqama) { return i == 1 && friday ? FRIDAY : iqama[i == LAST ? 4 : i] + PRAYER; }

    /** which of the six prayers {@code at} (0: not asked for) the card is for now; -1 none */
    static int due(long now, long[] at, int[] iqama, boolean friday, int month, int d, boolean eve) {
        for (int i = 0; i < at.length; i++) {
            long from = at[i] + after(i, friday, iqama) * 60_000L;
            if (at[i] > 0 && now >= from && now < from + STAY * 60_000L && counts(month, d, eve, i)) return i;
        }
        return -1;
    }
}
