package sa.urtv.home;

/**
 * 4.5 «العيد»: which day of which Eid it is in this house, and what the TV shows of it. The date is Umm al-Qura's with the person's own correction («فرق التاريخ الهجري»), and over it
 * the one thing no calendar knows: whether the moon was seen on the 29th of Ramadan. That is asked on the TV («العيد بكرة؟») and kept as a day, the first of Shawwal in this house:
 * {@link #house} is the one place that puts the two together, for every card that needs the Hijri day around the Eid. The correction itself is never changed by it.
 * The page has the same rule (src/template.html, houseHijri and eidAt); tests/eid_rule_test.py runs the two side by side. No Android in here. A day is an epoch day (LocalDate.toEpochDay).
 */
final class EidRule {
    private EidRule() { }

    // ---------------------------------------------------------------- the calendar

    /** Umm al-Qura's months, 1446 to 1460, a bit each (set: 30 days), and the epoch day of 1 Muharram 1446: the page's own table (UQ) */
    static final String MONTHS = "764baa5b52b6a56e4db25b52b6a5ad2ae92f49764b6a5";
    static final long FIRST = 2460499L - 2440588L;

    /** {year, month, day} of the Hijri date of {@code day}; outside those years the tabular calendar, a day or two off at times */
    static int[] hijri(long day) {
        long k = day - FIRST;
        if (k >= 0) for (int i = 0; i < 180; i++) {
            int len = (Character.digit(MONTHS.charAt(i >> 2), 16) >> (3 - (i & 3)) & 1) == 1 ? 30 : 29;
            if (k < len) return new int[] {1446 + i / 12, i % 12 + 1, (int) k + 1};
            k -= len;
        }
        long l0 = day + 2440588L - 1948440 + 10632, n = Math.floorDiv(l0 - 1, 10631L), l1 = l0 - 10631 * n + 354;
        long j = ((10985 - l1) / 5316) * ((50 * l1) / 17719) + (l1 / 5670) * ((43 * l1) / 15238);
        long l2 = l1 - ((30 - j) / 15) * ((17719 * j) / 50) - (j / 16) * ((15238 * j) / 43) + 29, m = (24 * l2) / 709;
        return new int[] {(int) (30 * n + j - 30), (int) m, (int) (l2 - (709 * m) / 24)};
    }

    /**
     * THE ONE FUNCTION for the cards (fasting, the countdown, Ramadan's own): the Hijri day as this house keeps it. {@code shift} is the person's correction, {@code said} the day they said
     * is the Eid (0: not asked, or not answered). From the day before it to the day after its three days their word stands; every other day is the calendar's.
     */
    static int[] house(long day, int shift, long said) {
        int[] h = hijri(day + shift);
        if (said == 0 || day < said - 1 || day > said + 3 || h[1] != 9 && h[1] != 10) return h;
        long k = said - (day - h[2] + 1);   // from the month's own first day: an answer that no longer fits the calendar (a wrong clock, a correction since) is not used
        if (h[1] == 9 ? k < 29 || k > 30 : Math.abs(k) > 1) return h;
        if (day == said - 1) return h[1] == 9 ? h : new int[] {h[0], 9, 30};
        return new int[] {h[0], 10, (int) (day - said) + 1};
    }

    /** the same, for a line that writes the date out: null on the days that are the calendar's own (nearly all: their line is written as ever), else the day their word made of it */
    static int[] moved(long day, int shift, long said) {
        if (said == 0) return null;
        int[] h = house(day, shift, said);
        return java.util.Arrays.equals(h, hijri(day + shift)) ? null : h;
    }

    /**
     * The last day of the Ramadan that a kept day belongs to («إلى نهاية رمضان» of the khatma is kept as the calendar's last day): the calendar, the correction and their word may have
     * moved it since, by a day or a few. The kept day itself when no Ramadan ends near it. The page has the same (khGoal).
     */
    static long lastOfRamadan(long kept, int shift, long said) {
        for (int k = 0; k <= 4; k++) for (long d = kept - k; d <= kept + k; d += Math.max(1, 2 * k))
            if (house(d, shift, said)[1] == 9 && house(d + 1, shift, said)[1] == 10) return d;
        return kept;
    }

    // ---------------------------------------------------------------- what shows

    static final int NONE = 0, ASK = 1, EVE = 2, DAY = 3;
    static final int FITR = 10, ADHA = 12;

    static final class Now {
        /** NONE, ASK (the 29th of Ramadan after Isha, nobody said yet), EVE (from Maghrib of the day before) or DAY */
        final int what;
        /** FITR or ADHA; the Hijri year; which day of it, from 1 (0 on the eve) */
        final int eid, year, n;
        /** the first day of this Eid */
        final long first;
        Now(int what, int eid, int year, int n, long first) { this.what = what; this.eid = eid; this.year = year; this.n = n; this.first = first; }
        /** this Eid, as «أوقف تهنئة العيد» keeps it: "1448-10" */
        String key() { return year + "-" + eid; }
        /** and this part of it: the eve, and each day, greet once by themselves */
        String part() { return key() + "-" + n; }
    }

    private static final Now NOTHING = new Now(NONE, 0, 0, 0, 0);

    /** 3 days of the Fitr; the Adha's 4 are its day and the three of Tashreeq */
    static int days(int eid) { return eid == FITR ? 3 : 4; }

    /**
     * @param minute  the city's time of day, in minutes; {@code maghrib} and {@code isha} the same (-1: not known, then no eve and no question)
     * @param off     the Eid that was turned off ("1448-10"; null or "" none)
     */
    static Now now(boolean on, String off, long day, int minute, int maghrib, int isha, int shift, long said) {
        if (!on) return NOTHING;
        int[] h = house(day, shift, said);
        Now r = NOTHING;
        if (h[1] == 10 && h[2] <= 3) r = new Now(DAY, FITR, h[0], h[2], day - h[2] + 1);
        else if (h[1] == 12 && h[2] >= 10 && h[2] <= 13) r = new Now(DAY, ADHA, h[0], h[2] - 9, day - h[2] + 10);
        else if (h[1] == 12 && h[2] == 9) { if (maghrib >= 0 && minute >= maghrib) r = new Now(EVE, ADHA, h[0], 0, day + 1); }
        else if (h[1] == 9 && h[2] >= 29 && maghrib >= 0 && minute >= maghrib) {
            boolean sure = said == day + 1 || h[2] >= 30;   // they said so, or thirty days are full: there is no thirty-first
            if (sure) r = new Now(EVE, FITR, h[0], 0, day + 1);
            else if (said != day + 2 && minute >= (isha > maghrib ? isha : maghrib + 90)) r = new Now(ASK, FITR, h[0], 0, 0);
        }
        return r.what != NONE && r.key().equals(off) ? NOTHING : r;
    }

    /** what each answer to «العيد بكرة؟» on {@code day} is kept as: the first day of the Eid */
    static long said(long day, boolean tomorrow) { return day + (tomorrow ? 1 : 2); }

    /** asked again only after an hour, and twice in one evening at the most ({@code times} so far, the last at {@code at}) */
    static boolean asks(int times, long at, long now) { return times < 1 || times < 2 && (now - at >= 3600_000L || now < at); }

    /**
     * The days the Eid can be on, for the settings: the calendar's thirtieth day after 1 Ramadan and the one after it, from the 28th of Ramadan to the third of Shawwal; null in the rest of the year.
     * It counts from the calendar's own start of the month, so an answer given does not move them.
     */
    static long[] choices(long day, int shift) {
        int[] h = hijri(day + shift);
        long start;
        if (h[1] == 9 && h[2] >= 28) start = day - h[2] + 1;
        else if (h[1] == 10 && h[2] <= 3) {
            long last = day - h[2];   // the calendar's last day of Ramadan
            start = last - hijri(last + shift)[2] + 1;
        } else return null;
        return new long[] {start + 29, start + 30};
    }

    /** the next first day of {@code eid} from {@code day} on, or the one of these days while it lasts: DAY, its first */
    static Now next(int eid, long day, int shift, long said) {
        for (long d = day - days(eid) + 1; d < day + 400; d++) {
            int[] h = house(d, shift, said);
            if (h[1] == eid && h[2] == (eid == FITR ? 1 : 10)) return new Now(DAY, eid, h[0], 1, d);
        }
        return NOTHING;   // never: a Hijri year is shorter than that
    }

    /** is {@code off} the Eid that is here on this day, or its eve */
    static boolean offNow(String off, long day, int shift, long said) {
        return off != null && !off.isEmpty() && now(true, null, day, 1439, 0, 0, shift, said).key().equals(off);
    }

    // ---------------------------------------------------------------- the greeting on the home

    /** a greeting that was put aside comes by itself again for the next part of the Eid, or after this long */
    static final long AGAIN_MS = 6 * 3600_000L;

    static boolean greets(String part, String asidePart, long asideAt, long now) { return !part.equals(asidePart) || now - asideAt >= AGAIN_MS || now < asideAt; }

    /** its light: paper by day, dark from Maghrib until the sun is up ({@code sunrise}, {@code maghrib} in minutes; not known: six to six) */
    static boolean dark(int minute, int sunrise, int maghrib) { return minute < (sunrise >= 0 ? sunrise : 360) || minute >= (maghrib >= 0 ? maghrib : 1080); }

    // ---------------------------------------------------------------- the photos over it

    static final int MOST = 5;

    /**
     * Photos side by side in one band, each as wide as its own shape so that nobody's head is cut: {@code shapes} are width over height, {@code band} the band's own. Answers the width of
     * each photo used, in shares of 1 (the first ones, as many as fill the band); when they do not fill it, the last share is a photo of ours, and {@code own[0]} is how many are theirs.
     */
    static double[] strip(double[] shapes, double band, int[] own) {
        double sum = 0;
        int k = 0;
        while (k < shapes.length && k < MOST && sum < band * 0.85) sum += Math.max(0.5, Math.min(2.2, shapes[k++]));
        own[0] = k;
        boolean fill = sum < band * 0.85;
        double[] w = new double[k + (fill ? 1 : 0)];
        double all = fill ? band : sum;
        for (int i = 0; i < k; i++) w[i] = Math.max(0.5, Math.min(2.2, shapes[i])) / all;
        if (fill) w[k] = 1 - sum / all;
        return w;
    }
}
