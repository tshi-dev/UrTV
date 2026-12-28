package sa.urtv.home.tilawah;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * «الجوال والأذان»: what an accepted phone may change of the adhan, and when. Off until somebody said yes on the TV for that phone, asked once; a «لا» is kept
 * and never asked again (the TV's page turns it on). The orders are flat words, so one check serves the phone on the home's network and the one far away.
 * No Android in it (tests/AdhanPhoneRun.java runs it).
 *   may     "home=y;<phone's 32 letters>=n": "home" is every phone the owner allowed on this network, the others are the linked phones by their number
 *   change  adj "0,2,0,0,-1" (minutes on the prayer times, -20..20), iqama "25,20,20,10,20" (1..60), vol ",tv,30,," (AdhanLevel), sound ",v3,silent,f12," (PrayerSound)
 */
final class AdhanPhoneRule {
    private AdhanPhoneRule() { }

    static final String HOME = "home";
    /** a file from outside goes through the relay in small closed pieces: more than this is only from the home's network */
    static final long FAR_MAX = OwnAdhanText.MAX_BYTES;
    /** one piece as the phone sends it, before base64: its envelope stays under the 4096 bytes of the protocol */
    static final int PIECE = 2700;
    /** a question nobody answered goes away */
    static final long ASK_MS = 10 * 60_000L;

    static boolean who(String id) { return HOME.equals(id) || id != null && id.matches("[0-9a-f]{32}"); }

    static Map<String, Boolean> parse(String text) {
        Map<String, Boolean> out = new LinkedHashMap<>();
        if (text != null) for (String p : text.split(";")) {
            int at = p.indexOf('=');
            if (at > 0 && who(p.substring(0, at)) && p.substring(at + 1).matches("[yn]")) out.put(p.substring(0, at), p.endsWith("y"));
        }
        return out;
    }

    static String with(String text, String id, Boolean may) {
        Map<String, Boolean> m = parse(text);
        if (may == null) m.remove(id); else if (who(id)) m.put(id, may);
        StringBuilder b = new StringBuilder();
        for (Map.Entry<String, Boolean> e : m.entrySet()) b.append(b.length() == 0 ? "" : ";").append(e.getKey()).append('=').append(e.getValue() ? 'y' : 'n');
        return b.toString();
    }

    /** "yes", "no" or "ask" (nobody was asked yet) */
    static String may(String text, String id) {
        Boolean b = parse(text).get(id);
        return b == null ? "ask" : b ? "yes" : "no";
    }

    /** five parts of a change, each checked by its own rule; null when anything in it is wrong (then nothing is changed) */
    static String[] five(String csv) { String[] p = csv == null ? new String[0] : csv.split(",", -1); return p.length == 5 ? p : null; }

    /**
     * One press back: of the five in {@code now}, each that is still what the phone made it ({@code set}) becomes what it was ({@code before}); one that somebody changed since stays as they
     * left it. null: nothing of it goes back
     */
    static String back(String now, String set, String before) {
        String[] n = five(now), s = five(set), b = five(before);
        if (n == null || s == null || b == null) return null;
        boolean any = false;
        for (int i = 0; i < 5; i++) if (n[i].equals(s[i]) && !n[i].equals(b[i])) { n[i] = b[i]; any = true; }
        return any ? n[0] + "," + n[1] + "," + n[2] + "," + n[3] + "," + n[4] : null;
    }

    static boolean minutes(String csv) {
        String[] p = five(csv);
        if (p == null) return false;
        for (String x : p) if (!x.matches("-?[0-9]{1,2}") || Math.abs(Integer.parseInt(x)) > PrayerAdjust.MAX) return false;
        return true;
    }

    static boolean volumes(String csv) {
        String[] p = five(csv);
        if (p == null) return false;
        for (String x : p) if (!AdhanLevel.valid(x)) return false;
        return true;
    }

    /** a Fajr recording at another prayer is refused, not quietly another voice */
    static boolean sounds(String csv) {
        String[] p = five(csv);
        if (p == null) return false;
        for (int i = 0; i < 5; i++) {
            if (!PrayerSound.valid(p[i])) return false;
            if (i > 0 && p[i].startsWith("v") && AdhanVoices.isFajr(Integer.parseInt(p[i].substring(1)))) return false;
        }
        return true;
    }

    /** may a file of this size come in from there: "" yes, else "too_big_far" (from the home's network it may), "too_big", "room" */
    static String size(long bytes, boolean linked, long max, long free) {
        if (linked && bytes > FAR_MAX) return "too_big_far";
        if (bytes > max) return "too_big";
        return AudioRules.room(bytes, free) ? "" : "room";
    }

    static boolean fresh(long askedAt, long now) { return askedAt > 0 && now >= askedAt && now - askedAt < ASK_MS; }
}
