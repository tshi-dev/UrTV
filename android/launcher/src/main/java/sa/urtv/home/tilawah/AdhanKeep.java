package sa.urtv.home.tilawah;

/**
 * 4.4 beta 3 «الأذان محفوظ مسبقاً»: the recordings the adhan plays (the usual voice and the Fajr one) are kept on the TV in the app's own files, not the
 * cache Android may empty when the TV runs short of space, and checked for from the home's minute tick (more often in the last {@link #SOON_MS} before
 * a prayer). At the prayer, a chosen voice that is not on the TV while the network is down (or whose stream fails) gives way to another voice that is,
 * and an adhan that could not be played at all is said in «الأذان» (never a silent no-op). The rules, with no Android in here (tests/AdhanKeepRun.java).
 */
final class AdhanKeep {
    private AdhanKeep() { }

    static final long MINUTE = 60_000L;
    /** after a failed try, the next one: an hour, or ten minutes in the last 45 before a prayer */
    static final long RETRY_MS = 60 * MINUTE, SOON_MS = 45 * MINUTE, SOON_RETRY_MS = 10 * MINUTE;
    /** a missed adhan is said for a day */
    static final long MISSED_SHOWN_MS = 24 * 60 * MINUTE;

    /** the voices kept on the TV: the usual one and the Fajr one (once when the same); 1..count, anything else left out */
    static int[] wanted(int chosen, int fajr, int count) {
        boolean c = chosen >= 1 && chosen <= count, f = fajr >= 1 && fajr <= count && fajr != chosen;
        if (c && f) return new int[] {chosen, fajr};
        if (c) return new int[] {chosen};
        if (f) return new int[] {fajr};
        return new int[0];
    }

    /** the same and the muezzin chosen for one prayer alone («v7», PrayerSound): before, only the general two were kept, and that prayer waited for the network */
    static int[] withEach(int[] wanted, String[] choices, int count) {
        int[] out = wanted;
        for (String c : choices) {
            if (c == null || !c.matches("v[0-9]{1,3}")) continue;
            int v = Integer.parseInt(c.substring(1));
            if (v < 1 || v > count || isWanted(v, out)) continue;
            out = java.util.Arrays.copyOf(out, out.length + 1);
            out[out.length - 1] = v;
        }
        return out;
    }

    /** what plays when the recording that was playing failed */
    static final int MUEZZIN = 1, STREAM = 2, STAND = 3, MISSED = 4;

    /**
     * The adhan is never lost to a bad file. The person's own recording that cannot play gives way to the chosen muezzin; a damaged kept copy is asked for
     * from the network once, else another saved voice plays; when that one fails too the miss is said (no loop).
     */
    static int afterFail(boolean own, boolean fromCache, boolean streamed, boolean stood, boolean online) {
        if (own) return MUEZZIN;
        if (stood) return MISSED;
        return fromCache && !streamed && online ? STREAM : STAND;
    }

    /** the numbered muezzin for an own recording that cannot play: Fajr's at Fajr (prayer 0), the usual one at the others */
    static int insteadOfOwn(int prayer, int voice, int fajrVoice) { return prayer == 0 ? fajrVoice : voice; }

    static boolean isWanted(int voice, int[] wanted) {
        for (int w : wanted) if (w == voice) return true;
        return false;
    }

    /** whether to fetch now: something wanted is missing, and the last try was long enough ago (a clock that went back counts as long enough) */
    static boolean due(boolean missing, long now, long lastTry, long nextAdhan) {
        if (!missing) return false;
        if (lastTry <= 0 || lastTry > now) return true;
        boolean soon = nextAdhan > now && nextAdhan - now <= SOON_MS;
        return now - lastTry >= (soon ? SOON_RETRY_MS : RETRY_MS);
    }

    /**
     * The saved voice to play when {@code voice} cannot be: the other chosen voice first (the Fajr one for the usual, and the other way), then the
     * lowest saved; -1 when none is saved. {@code saved[v]} for v in 1..count. 4.4 beta 4 (review F92): at any prayer but Fajr a Fajr recording (10, 13, 17, 20: «الصلاة خير
     * من النوم») never stands in, whatever is saved ({@code fajrPrayer} false); better the plain one the other way, or none.
     */
    static int stand(int voice, int other, boolean[] saved, boolean fajrPrayer) {
        if (saved == null) return -1;
        if (other != voice && other >= 1 && other < saved.length && saved[other] && (fajrPrayer || !AdhanVoices.isFajr(other))) return other;
        for (int v = 1; v < saved.length; v++) if (v != voice && saved[v] && (fajrPrayer || !AdhanVoices.isFajr(v))) return v;
        return -1;
    }

    /** the saved voices as the prefs keep them, «3,10»: one short text written by the check, read at the prayer (no file is looked at on the UI thread for it) */
    static String savedText(boolean[] saved) {
        StringBuilder b = new StringBuilder();
        for (int v = 1; saved != null && v < saved.length; v++) if (saved[v]) b.append(b.length() == 0 ? "" : ",").append(v);
        return b.toString();
    }

    static boolean[] parseSaved(String text, int count) {
        boolean[] out = new boolean[count + 1];
        if (text == null) return out;
        for (String s : text.split(",")) {
            try { int v = Integer.parseInt(s.trim()); if (v >= 1 && v <= count) out[v] = true; } catch (NumberFormatException ignored) { }
        }
        return out;
    }

    /** whether the wanted voices are all saved */
    static boolean allSaved(int[] wanted, boolean[] saved) {
        for (int w : wanted) if (saved == null || w >= saved.length || !saved[w]) return false;
        return true;
    }

    /** whether «الأذان» says the last adhan was missed: within a day, and not from the future */
    static boolean missedShown(long missedAt, long now) {
        return missedAt > 0 && missedAt <= now && now - missedAt < MISSED_SHOWN_MS;
    }
}
