package sa.urtv.screensaver;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TimeZone;

/**
 * 4.4 «شكلك السابق» (the owner, 29 Dec 2026: test44/presets/PLAN.txt): the looks this TV had before the one that is on, and the rules of keeping them. One sitting is one change; going back swaps; the two last
 * stay for good, one used in the last seven days stays too, five at most; the same look is kept once. A look is a text (LookKeep writes and reads it): a line a value, KEY=VALUE; a line that begins with «-» goes
 * with the look but does not make it another one. No Android and no clock of its own (tests/LookHistoryTest.java).
 */
final class LookHistory {
    static final long SIT = 10 * 60_000L, WEEK = 7 * 86_400_000L;
    static final int STAY = 2, MOST = 5;
    /** a TV that has not found the time yet stands at 1970 or at the year it was built: no «when», and nothing is too old by such a clock (1 January 2025) */
    static final long SURE = 1_735_689_600_000L;

    static final class Was {
        final String look;
        final long left;     // when it was left; 0: not known
        Was(String look, long left) { this.look = look; this.left = left; }
    }

    String now;              // the look that is on; null: never read
    long touched;            // the last change of this sitting, or its end; 0: no sitting
    boolean visit;           // something was changed since the settings were opened (they are still open)
    final List<Was> before = new ArrayList<>();

    /** what makes a look this look: the same key, the same look */
    static String key(String look) {
        StringBuilder b = new StringBuilder();
        for (String line : look.split("\n")) if (!line.isEmpty() && line.charAt(0) != '-') b.append(line).append('\n');
        return b.toString();
    }
    static boolean same(String a, String b) { return a != null && b != null && key(a).equals(key(b)); }

    boolean sitting(long at) { return visit || touched != 0 && Math.abs(at - touched) < SIT; }

    /** the look is {@code look} at this time; true: something here is to be saved */
    boolean note(String look, long at) {
        if (now == null) { now = look; return true; }
        if (same(now, look)) { boolean moved = !now.equals(look); now = look; return moved; }
        if (!sitting(at)) push(now, at);
        now = look;
        touched = at;
        visit = open;
        prune(at);
        return true;
    }

    private boolean open;
    void opened() { open = true; }
    /** the settings are closed: the ten minutes begin now; true: to be saved */
    boolean closed(long at) {
        open = false;
        if (!visit) return false;
        visit = false;
        touched = at;
        return true;
    }

    private void push(String look, long at) {
        drop(look);
        before.add(0, new Was(look, at < SURE ? 0 : at));
    }
    private void drop(String look) { for (int i = before.size() - 1; i >= 0; i--) if (same(before.get(i).look, look)) before.remove(i); }

    /** the first update: the person's own home under the ready look that is on (Prefs «presetBefore») is the look before */
    void first(String own) { if (before.isEmpty() && own != null && !same(own, now)) before.add(new Was(own, 0)); }

    /** the look of now takes the first earlier place, {@code was} is taken out of the list, and the sitting ends: whatever comes next is a change of its own */
    void swap(Was was, long at) {
        String left = now;
        drop(was.look);
        push(left, at);
        now = was.look;
        touched = 0;
        visit = false;
        prune(at);
    }

    /** the earlier looks to show, the last first: never the one that is on, the two last always, the others for a week, five at most */
    List<Was> shown(long at) {
        List<Was> out = new ArrayList<>();
        for (Was w : before) {
            if (same(w.look, now) || out.size() >= MOST) continue;
            if (out.size() >= STAY && at >= SURE && w.left > 0 && at - w.left > WEEK) continue;
            out.add(w);
        }
        return out;
    }
    /** what is never shown again goes; the one that is on stays in its place until the sitting ends (it may be left again) */
    private void prune(long at) {
        List<Was> keep = shown(at);
        for (int i = before.size() - 1; i >= 0; i--) if (!keep.contains(before.get(i)) && !same(before.get(i).look, now)) before.remove(i);
    }

    // ---- the words

    static final String SOON = "قبل شوي", HOUR = "قبل ساعة", TWO = "قبل ساعتين", HOURS = "قبل %s ساعات", MANY = "قبل %s ساعة", YESTERDAY = "أمس", WEEK_AGO = "قبل أسبوع", LONG = "من زمان", TODAY = "اليوم";
    static final String[] DAYS = {"يوم الأحد", "يوم الاثنين", "يوم الثلاثاء", "يوم الأربعاء", "يوم الخميس", "يوم الجمعة", "يوم السبت"};

    /** how many midnights of {@code zone} lie between the two (both after SURE) */
    private static int days(long from, long to, TimeZone zone) { return (int) ((to + zone.getOffset(to)) / 86_400_000L - (from + zone.getOffset(from)) / 86_400_000L); }

    /** {the words, the number in them or ""}: when a look was left; "" when no clock can say */
    static String[] when(long left, long at, TimeZone zone) {
        if (left < SURE || at < left) return new String[] {"", ""};
        long hours = (at - left) / 3_600_000L;
        int d = days(left, at, zone);
        if (d == 0 || hours < 3) return hours < 1 ? new String[] {SOON, ""} : hours == 1 ? new String[] {HOUR, ""} : hours == 2 ? new String[] {TWO, ""} : new String[] {hours <= 10 ? HOURS : MANY, String.valueOf(hours)};
        return new String[] {day(left, at, zone), ""};
    }
    /** the day a look was left; "" when no clock can say */
    static String day(long left, long at, TimeZone zone) {
        if (left < SURE || at < left) return "";
        int d = days(left, at, zone);
        if (d <= 1) return d == 0 ? TODAY : YESTERDAY;
        if (d >= 7) return d < 14 ? WEEK_AGO : LONG;
        Calendar c = Calendar.getInstance(zone);
        c.setTimeInMillis(left);
        return DAYS[c.get(Calendar.DAY_OF_WEEK) - 1];
    }

    // ---- the text

    /** a look's text from its values, and back; a value may hold new lines */
    static String text(Map<String, String> values) {
        StringBuilder b = new StringBuilder();
        for (Map.Entry<String, String> e : values.entrySet()) b.append(b.length() == 0 ? "" : "\n").append(e.getKey()).append('=').append(e.getValue().replace("\\", "\\\\").replace("\n", "\\n"));
        return b.toString();
    }
    /** its values by their names, without the «-» */
    static Map<String, String> values(String look) {
        Map<String, String> m = new LinkedHashMap<>();
        for (String line : look.split("\n")) {
            int eq = line.indexOf('=');
            if (eq <= 0) continue;
            StringBuilder v = new StringBuilder();
            for (int i = eq + 1; i < line.length(); i++) {
                char c = line.charAt(i);
                if (c == '\\' && i + 1 < line.length()) { char n = line.charAt(++i); v.append(n == 'n' ? '\n' : n); } else v.append(c);
            }
            m.put(line.substring(line.charAt(0) == '-' ? 1 : 0, eq), v.toString());
        }
        return m;
    }
}
