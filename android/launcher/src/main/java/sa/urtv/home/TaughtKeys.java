package sa.urtv.home;

import java.util.ArrayList;
import java.util.List;

/**
 * 4.4 «علّم زر»: a button of the remote the person taught, on any TV: pressed once on «علّم زر جديد» (TeachKeyActivity), then given an app or a screen.
 * A button is its key code AND its scan code (a vendor's button often has key code 0), and only these numbers and the target are kept, in one line,
 * "190:55=com.x.y,0:578=@settings". The home keeps the line (Dock.taught) and hands it to the add-on beside KEY_APPS, never inside it: an add-on or a
 * home that does not know it reads KEY_APPS exactly as before. The names («زر ١», or the person's own) stay in the home.
 *
 * The same file is in the add-on (android/extras/build.gradle). No Android in here (KeyEvent's numbers are written out): tests/TaughtKeysRun.java.
 */
final class TaughtKeys {
    private TaughtKeys() { }

    static final int MAX = 12;

    /** what a button can open besides an app: the TV's settings, «مركز التحكم», the inputs, «وقت المشاهدة» (over the app in front), our home, or nothing at all */
    static final String SETTINGS = "@settings", CENTER = "@center", INPUTS = "@inputs", WATCH = "@watch", HOME = "@home", NONE = "@none";
    static final String[] SCREENS = {SETTINGS, CENTER, INPUTS, WATCH, HOME, NONE};

    static final class Key {
        final int code, scan;
        final String target;
        Key(int code, int scan, String target) { this.code = code; this.scan = scan; this.target = target; }
        String id() { return id(code, scan); }
        static String id(int code, int scan) { return code + ":" + scan; }
    }

    static boolean validTarget(String t) {
        for (String s : SCREENS) if (s.equals(t)) return true;
        return KeyApps.chosen(t);
    }

    static boolean isApp(String t) { return KeyApps.chosen(t); }

    // ---------------------------------------------------------------- which buttons can be taught

    /** refusal(): it can be taught; a key the remote cannot do without; the voice / search key; a gamepad's; a key with no number at all */
    static final int OK = 0, BASIC = 1, VOICE = 2, GAMEPAD = 3, NO_NUMBER = 4;

    /**
     * Never taught: Home, Back, OK, the arrows, the volume, mute, power, the digits (and the keys that mean the same: Escape, Enter, sleep and wake), Menu
     * (kids mode's way out), and the voice / search key (R-404). {@code homeKey}: this TV's own Home key by another number (R-504).
     */
    static int refusal(int code, int scan, boolean gamepad, boolean homeKey) {
        if (gamepad) return GAMEPAD;
        if (homeKey) return BASIC;
        if (VoiceKeys.is(code)) return VOICE;
        if (code >= 7 && code <= 16 || code >= 144 && code <= 153) return BASIC;   // 0-9, and a number pad's
        if (code >= 19 && code <= 26 || code >= 268 && code <= 271 || code >= 280 && code <= 283) return BASIC;   // arrows, OK, volume, power; diagonals; system navigation
        switch (code) {
            case 3: case 4: case 66: case 82: case 91: case 111: case 160: case 164:   // Home, Back, Enter, Menu, mic mute, Escape, pad Enter, mute
            case 177: case 179: case 181: case 223: case 224: case 276:   // TV, set-top box and receiver power, sleep, wake up, soft sleep
                return BASIC;
            case 96: case 97:   // a gamepad's A and B: Android takes them for OK and Back (our own cards A too: AdhanKeys, ReminderKeys), and a remote may send them so
                return BASIC;
            case 0: break;
            default: return OK;
        }
        // key code 0: only Linux's number says which button it is
        switch (scan) {
            case 0: return NO_NUMBER;
            case 217: case 582: return VOICE;   // KEY_SEARCH, KEY_VOICECOMMAND
            case 1: case 28: case 102: case 103: case 105: case 106: case 108: case 113: case 114: case 115: case 116: case 139: case 142: case 143: case 158: case 172: case 304: case 305: case 352: case 353:
                return BASIC;   // Esc, Enter, Home, the arrows, mute, volume, power, menu, sleep, wake up, back, homepage, A, B, OK, select
            default: return scan >= 2 && scan <= 11 || scan >= 512 && scan <= 521 ? BASIC : OK;   // the digits
        }
    }

    // ---------------------------------------------------------------- the line

    static String line(List<Key> keys) {
        StringBuilder b = new StringBuilder();
        for (Key k : keys) b.append(b.length() > 0 ? "," : "").append(k.id()).append('=').append(k.target);
        return b.toString();
    }

    /** the line back; a part that is not "CODE:SCAN=TARGET", a button never taught, one there already, or one past {@link #MAX} is left out */
    static List<Key> parse(String line) {
        List<Key> out = new ArrayList<>();
        if (line == null) return out;
        for (String part : line.split(",")) {
            int eq = part.indexOf('=');
            int[] id = eq <= 0 ? null : ids(part.substring(0, eq));
            if (id == null || !validTarget(part.substring(eq + 1)) || out.size() >= MAX) continue;
            if (refusal(id[0], id[1], false, false) != OK || find(out, id[0], id[1]) != null) continue;
            out.add(new Key(id[0], id[1], part.substring(eq + 1)));
        }
        return out;
    }

    /** "CODE:SCAN" to its two numbers, or null */
    static int[] ids(String s) {
        if (s == null || !s.matches("[0-9]{1,6}:[0-9]{1,6}")) return null;
        int c = s.indexOf(':');
        return new int[] {Integer.parseInt(s.substring(0, c)), Integer.parseInt(s.substring(c + 1))};
    }

    static Key find(List<Key> keys, int code, int scan) {
        for (Key k : keys) if (k.code == code && k.scan == scan) return k;
        return null;
    }

    /** the list with this button's target (a taught one keeps its place), or null: full, or not a button or target we keep */
    static List<Key> with(List<Key> keys, int code, int scan, String target) {
        if (!validTarget(target) || refusal(code, scan, false, false) != OK) return null;
        List<Key> out = new ArrayList<>();
        boolean there = false;
        for (Key k : keys) {
            boolean it = k.code == code && k.scan == scan;
            there |= it;
            out.add(it ? new Key(code, scan, target) : k);
        }
        if (there) return out;
        if (out.size() >= MAX) return null;
        out.add(new Key(code, scan, target));
        return out;
    }

    static List<Key> without(List<Key> keys, int code, int scan) {
        List<Key> out = new ArrayList<>();
        for (Key k : keys) if (k.code != code || k.scan != scan) out.add(k);
        return out;
    }

    /**
     * what an add-on made before the settings went through our home may have: its own code opens them past kids mode, so it does not learn of those buttons (they
     * then do over an app what the TV does). A refused button (A, B) is in no line, nor one for «وقت المشاهدة», which it does not know.
     */
    static List<Key> forOlder(List<Key> keys) {
        List<Key> out = new ArrayList<>();
        for (Key k : keys) if (refusal(k.code, k.scan, false, false) == OK && !k.target.equals(SETTINGS) && !k.target.equals(WATCH)) out.add(k);
        return out;
    }

    /** the home's lines come on several threads (its push, its answer to our question): one read earlier than what we keep is thrown away */
    static final class Newest {
        private long last;

        /** {@code readAt}: ExtrasWords.READ_AT, 0 from an older home (always taken, as before) */
        boolean take(long readAt) {
            if (readAt == 0) return true;
            if (readAt < last) return false;
            last = readAt;
            return true;
        }
    }

    // ---------------------------------------------------------------- the names (in the home only, never handed to the add-on)

    static final int NAME_MAX = 24;

    /** a name on one line, without the signs the names' line uses, NAME_MAX letters at most; "" for none */
    static String cleanName(String s) {
        if (s == null) return "";
        String t = s.replaceAll("[\\p{Cntrl}=]", " ").replaceAll("\\s+", " ").trim();
        return t.length() > NAME_MAX ? t.substring(0, NAME_MAX).trim() : t;
    }

    /** "CODE:SCAN=NAME" lines: the names of the buttons that are there; "#3" is «زر ٣», the name a button is given at first */
    static java.util.Map<String, String> names(String kept, List<Key> keys) {
        java.util.Map<String, String> had = new java.util.HashMap<>(), out = new java.util.LinkedHashMap<>();
        if (kept != null) for (String l : kept.split("\n")) { int eq = l.indexOf('='); if (eq > 0) had.put(l.substring(0, eq), cleanName(l.substring(eq + 1))); }
        for (Key k : keys) { String n = had.get(k.id()); if (n != null && !n.isEmpty()) out.put(k.id(), n); }
        for (Key k : keys) {
            if (out.containsKey(k.id())) continue;
            int n = 1;
            while (out.containsValue("#" + n)) n++;
            out.put(k.id(), "#" + n);
        }
        return out;
    }

    static String namesLine(java.util.Map<String, String> names) {
        StringBuilder b = new StringBuilder();
        for (java.util.Map.Entry<String, String> e : names.entrySet()) b.append(b.length() > 0 ? "\n" : "").append(e.getKey()).append('=').append(e.getValue());
        return b.toString();
    }

    // ---------------------------------------------------------------- where a taught button works, and the key filter

    /**
     * a taught button works over other apps here. On a weak TV (a filtered key lags in the app in front) the add-on never listens there for these buttons, so only
     * on our home; unless it listens there already for another reason ({@code listening}: the Settings key of a TV with its stock home off, R-407; the Home catch)
     */
    static boolean overApps(boolean allowed, boolean lowRam, boolean listening) { return allowed && (!lowRam || listening); }

    /** the add-on asks Android for the keys for these buttons: while one is being taught, or once one was; nothing taught: never */
    static boolean filterWanted(boolean allowed, boolean lowRam, boolean homeFront, boolean anyTaught, boolean teaching) {
        return allowed && (teaching || anyTaught && (homeFront || !lowRam));
    }

    // ---------------------------------------------------------------- one press

    static final int PASS = 0, EAT = 1, ACT = 2;

    /** a taught button's press acts once; its repeats, its release and the rest of a burst are eaten */
    static final class Press {
        private boolean holding;
        private int code, scan;
        private long last = Long.MIN_VALUE / 2;

        boolean holding() { return holding; }

        /** {@code act}: a press of this key would do something now (a taught one, here); burstMs: Xiaomi's burst window, 0 elsewhere */
        int decide(boolean act, int keyCode, int scanCode, int action, int repeat, long time, long burstMs) {
            boolean same = keyCode == code && scanCode == scan;
            if (action != KeyApps.ACTION_DOWN || repeat > 0) {
                if (!holding || !same) return PASS;
                if (action == KeyApps.ACTION_UP) holding = false;
                return EAT;
            }
            if (!act) { if (same) holding = false; return PASS; }
            boolean burst = same && burstMs > 0 && time - last < burstMs;
            holding = true;
            code = keyCode;
            scan = scanCode;
            last = time;
            return burst ? EAT : ACT;
        }
    }
}
