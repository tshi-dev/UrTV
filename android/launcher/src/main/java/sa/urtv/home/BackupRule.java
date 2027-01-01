package sa.urtv.home;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import sa.urtv.home.phone.Json;

/**
 * 4.4 «نسخة احتياطية» (a user who compared us with other TV homes): the settings of both apps in one file the person keeps on the TV or on the
 * phone, and back. Plain Java (tests/BackupRun.java). The file is JSON:
 *
 *   {"urtv_backup": 1, "made": "2026-12-01", "version": "4.4…",
 *    "saver": {"look": ["s", "glass"], "clock24": ["b", true], …},     the screensaver app's settings (its "settings" file)
 *    "home":  {"dock": ["s", "pkg,pkg"], …},                            the home's own (favourites, their order, hidden apps, names, the remote)
 *    "adhan": {"adhan_voice": ["i", "3"], …},                           the adhan's choices, the chosen reciter and station (the home's "tilawah" file)
 *    "control": …, "duas": …, "games": …, "taught": …,                  «مركز التحكم», the duas, the games' settings, the taught buttons
 *    "icons": {"the.app": ["s", "…"]}}                                 the pictures the person gave to apps (R-1088), small, as text
 *
 *    "unset": {"saver": "accent keyApp_* …", …}                         the allowed keys that held nothing there (R-639): a restore puts them back to nothing
 *
 * A value is [type, value]: b (true/false), i (a whole number, as text), l (a long, as text), f (a fraction, as text), s (text). Versioned: a file
 * of a newer format is refused whole; a key this version does not know, a value of the wrong type, and anything else in the file are left out (and
 * counted). An ALLOW-LIST, never a deny-list: what is not named below is never written nor taken back. Never in it, on purpose: the parental PIN
 * and locks (the home's "Parental" file is not read at all), the phone sessions, the tasks (private notes), the person's own photos and own adhan,
 * «وقت المشاهدة» and the children's daily time (they go with the PIN: a restored TV asks the parents again),
 * the update channel and auto-update, positions and times of what played, and no web address of any kind (a value with "://" in it is dropped both
 * ways: nothing of UrTV Player's sources, nothing that would make the TV fetch from an address a file brought).
 */
public final class BackupRule {
    private BackupRule() { }

    public static final int FORMAT = 1;
    public static final String MARK = "urtv_backup", SAVER = "saver", HOME = "home", ADHAN = "adhan";
    public static final int MAX_CHARS = 256 * 1024, MAX_VALUE = 4000;
    /** 4.4: later sections; an app that does not know one leaves it out, so the format stays 1 */
    public static final String CONTROL = "control", DUAS = "duas", GAMES = "games", TAUGHT = "taught", ICONS = "icons";
    static final int MAX_DUAS = 32000, MAX_ICON = 16000;
    static final String UNSET = "unset";
    static final String[] SECTIONS = {SAVER, HOME, ADHAN, CONTROL, DUAS, GAMES, TAUGHT, ICONS};

    // ---- the allow-lists: key -> type (b i l f s); a key ending in '*' is a prefix, the rest of the key matching TAIL

    private static final Map<String, Character> SAVER_KEYS = keys(
        "s", "accent appearance appsAlign appsStyle asr albumFit albumMode albumSize bar barAt cardCorner cardSize cardStyle cd cdMore cdName cityCountry cityLat cityLon cityName cityTz"
            + " cardsPlace clockFace clockSize design digits favBar focusStyle formStyle goldCard glassRows glassSize glowMode greeting_name homeBg homeClock homeExit homeLayout homePacksOn homePanel"
            + " homePanelHidden homePanelMine khatma khatmaPast lang lite look matchApp minRating mkStyle months national nightLine packShares packsOn pageZone panel panel2 partsOff partsByLook photoMinutes"
            + " pillsHidden prayerAdj prayerMethod preset presetCombo presetBefore presetApplied presetMine_* settingsStyleBefore lookKept_* quoteEvery sceneStay settingsStyle sideCards sit iconLook cardGlass barGlass roomClock roomBar roomIcons cardsLine cardsWere slot stkChg stkPage taraweehAt verseKind wxAt"
            + " events genres langs leagues markets scenePacks shows stocks teams tournamentsOff keyApp_* surfaceFill*",
        "b", "adhanBar albumDate albumTitle backSaver backTwice clearText clock24 couchOn dateNum duaAdhan fbHideDone fridayKahf greeting hijriShown iftarCannon homeOursOn homePanelNever homeRows homeSame"
            + " kickoff kickoffEnd kickoffGoal kickoffOver kickoffWhistle listenPill lookSync marketsOn matchBig matchesToday nightDim nightPics occasion oursOn pagesDark photoPlace prayerAdjOn prayerBar"
            + " saverAyah searchPill seconds sceneByTime sceneByWeather startSeen sunrise tasksPill tournaments uiPanel uiSmooth uiUndo updateBell watchNext wxMore yearStrip",
        "i", "adhanLead barPercent hijriOffset iftarLead suhoorLead teamCap wallDim surfacePercent*");
    private static final Map<String, Character> HOME_KEYS = keys(
        "s", "dock apps_order hidden shown names input_names key_app_* sport_hide sport_league",
        "b", "dock_exact games_tile back_saver phone_message phone_message_over_apps sport_prayer_off");
    private static final Map<String, Character> ADHAN_KEYS = keys(
        "b", "adhan_on adhan_short adhan_stopkey adhan_takbir adhan_notice adhan_saver_only adhan_saver_at adhan_volume_tv friday_dhuhr iqama_notice quiet_on adhan_hear ps_*",
        "i", "adhan_voice adhan_fajr_voice adhan_volume iqama_volume quiet_adhan quiet_from quiet_to station station_order",
        "s", "reciter reciter_favs iqama_sound iqama_min pp_* pv_*");
    /** «مركز التحكم»: the blocks' order, what is hidden; and the older panel's rows and shape */
    private static final Map<String, Character> CONTROL_KEYS = keys("s", "blocks rows off known layout");
    private static final Map<String, Character> DUAS_KEYS = keys("s", "items");
    /** the games' settings, as the screensaver's GamesCopy names them */
    private static final Map<String, Character> GAMES_KEYS = keys("b", "sound simple playBox quizKids quizSound", "i", "night palette filter quizLevel quizCount packMode_*",
        "s", "quizCat chips_*");
    /** «علّم زر»: taken back only on the same model of TV (key codes differ from one remote to another) */
    private static final Map<String, Character> TAUGHT_KEYS = keys("s", "model keys names");
    /** the pictures of apps: a key is the app's package */
    private static final Map<String, Character> ICON_KEYS = keys("s", "*");
    private static final String APP = "[A-Za-z0-9._]{1,200}", PICTURE = "[A-Za-z0-9_-]{40,}";
    /** R-1115: what a ready look keeps beside it (the person's own home under it, what they changed on it): it belongs to the home of the file */
    private static final String[] LOOK_NOTES = {"presetBefore", "presetApplied", "presetMine_*", "settingsStyleBefore", "homePanelNever"}, LOOK_ON = {"preset", "presetCombo"},
            /** R-1561: the choices of «رَحب»; a file older than them says nothing of them, and its home had none */
            ROOM = {"barGlass", "roomClock", "roomBar", "roomIcons", "cardsLine", "cardsWere"};
    /** what may follow a prefix key: a short id (a remote button, a surface, a prayer's number) */
    private static final String TAIL = "[A-Za-z0-9-]{1,24}";

    private static Map<String, Character> keys(String... typeAndNames) {
        Map<String, Character> m = new LinkedHashMap<>();
        for (int i = 0; i + 1 < typeAndNames.length; i += 2) for (String k : typeAndNames[i + 1].trim().split("\\s+")) m.put(k, typeAndNames[i].charAt(0));
        return m;
    }

    static Map<String, Character> allowed(String section) {
        switch (section) {
            case SAVER: return SAVER_KEYS;
            case HOME: return HOME_KEYS;
            case ADHAN: return ADHAN_KEYS;
            case CONTROL: return CONTROL_KEYS;
            case DUAS: return DUAS_KEYS;
            case GAMES: return GAMES_KEYS;
            case TAUGHT: return TAUGHT_KEYS;
            case ICONS: return ICON_KEYS;
            default: return new LinkedHashMap<>();
        }
    }

    /** the type a key of a section must have, or 0 when the key is not in the backup at all */
    static char typeOf(String section, String key) {
        if (key == null || key.isEmpty()) return 0;
        Map<String, Character> m = allowed(section);
        Character t = m.get(key);
        if (t != null && !key.endsWith("*")) return t;
        for (Map.Entry<String, Character> e : m.entrySet()) {
            String k = e.getKey();
            if (under(k, key)) return e.getValue();
        }
        return 0;
    }

    /** a key of this prefix ("ps_*": ps_0) */
    private static boolean under(String prefix, String key) {
        if (prefix.equals("*")) return key.matches(APP);
        int n = prefix.length() - 1;
        return prefix.endsWith("*") && key.startsWith(prefix.substring(0, n)) && key.substring(n).matches(TAIL);
    }

    /** the type letter of a stored value (Boolean b, Integer i, Long l, Float f, String s), 0 for anything else (a set, null) */
    static char typeOfValue(Object v) {
        return v instanceof Boolean ? 'b' : v instanceof Integer ? 'i' : v instanceof Long ? 'l' : v instanceof Float ? 'f' : v instanceof String ? 's' : 0;
    }

    /** a value that may go in the file or come back from one: the right type, text of a sane length with no web address and no control character but a line break */
    static boolean safe(char type, Object v) { return safe(type, v, MAX_VALUE); }

    private static int max(String section) { return DUAS.equals(section) ? MAX_DUAS : ICONS.equals(section) ? MAX_ICON : MAX_VALUE; }

    private static boolean safe(char type, Object v, int max) {
        if (type == 0 || typeOfValue(v) != type) return false;
        if (!(v instanceof String)) return !(v instanceof Float) || !((Float) v).isNaN() && !((Float) v).isInfinite();
        String s = (String) v;
        if (s.length() > max || s.toLowerCase(java.util.Locale.ROOT).contains("://")) return false;
        for (int i = 0; i < s.length(); i++) { char c = s.charAt(i); if (c < 0x20 && c != '\n') return false; }
        return true;
    }

    /** a value of a section's key that may be kept: never one of this TV's own files as the iqama's sound (a7 is another recording on another TV), nor a station below the first */
    private static boolean good(String section, String key, Object v) {
        if (!safe(typeOf(section, key), v, max(section))) return false;
        if (ICONS.equals(section)) return ((String) v).matches(PICTURE);
        if (!ADHAN.equals(section)) return true;
        return !(key.equals("iqama_sound") && ((String) v).matches("a[0-9]+") || key.startsWith("pp_") && ((String) v).matches("f[0-9]+") || key.equals("reciter") && ((String) v).startsWith("own:") || key.equals("station") && (Integer) v < 0);
    }

    /** What a section keeps of what a file or the TV gives: allowed keys of the right type and safe values only, sorted by key. */
    static Map<String, Object> keep(String section, Map<String, ?> all) {
        Map<String, Object> out = new TreeMap<>();
        if (all == null) return out;
        for (Map.Entry<String, ?> e : all.entrySet()) {
            if (good(section, e.getKey(), e.getValue())) out.put(e.getKey(), e.getValue());
        }
        return out;
    }

    /**
     * May the file say this key (or this prefix, «ps_*») was unset? Only one of the allow-list, as it is written there. Never the duas and the taught
     * buttons (an empty list would take the other TV's away), nor «ابدأ بـ» already answered: it would be asked again.
     */
    private static boolean mayUnset(String section, String key) {
        return !DUAS.equals(section) && !TAUGHT.equals(section) && allowed(section).containsKey(key) && !"startSeen".equals(key) && !key.startsWith("khatma");   // names and days are never emptied by a copy (keepsOurs says what else stays)
    }

    /** the allowed keys that hold nothing here; a prefix stands for its keys that are not in the file. One that holds a value the file leaves out is not named */
    static List<String> unset(String section, Map<String, ?> all) {
        List<String> out = new ArrayList<>();
        for (String k : allowed(section).keySet()) {
            boolean named = mayUnset(section, k) && !all.containsKey(k);
            if (named) for (Map.Entry<String, ?> e : all.entrySet()) named &= !under(k, e.getKey()) || good(section, e.getKey(), e.getValue());
            if (named) out.add(k);
        }
        return out;
    }

    // ---- writing

    /** The file: every section given (a missing one is not in the file), each filtered by its allow-list. */
    public static String encode(Map<String, Map<String, ?>> sections, String made, String version) {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put(MARK, (long) FORMAT);
        root.put("made", made == null ? "" : made);
        root.put("version", version == null ? "" : version);
        Map<String, Object> unset = new LinkedHashMap<>();
        for (String sec : SECTIONS) {
            if (sections == null || sections.get(sec) == null) continue;
            // no duas, no taught button: nothing to say (an empty list would take the other TV's away)
            if (DUAS.equals(sec) && blank(sections.get(sec).get("items")) || TAUGHT.equals(sec) && blank(sections.get(sec).get("keys"))) continue;
            Map<String, Object> out = new LinkedHashMap<>();
            for (Map.Entry<String, Object> e : keep(sec, sections.get(sec)).entrySet()) {
                List<Object> pair = new ArrayList<>();
                char t = typeOfValue(e.getValue());
                pair.add(String.valueOf(t));
                pair.add(t == 'b' ? e.getValue() : String.valueOf(e.getValue()));
                out.put(e.getKey(), pair);
            }
            root.put(sec, out);
            List<String> none = unset(sec, sections.get(sec));
            if (!none.isEmpty()) unset.put(sec, String.join(" ", none));   // one text: the phone's Json takes no list this long
        }
        if (!unset.isEmpty()) root.put(UNSET, unset);
        return pretty(Json.write(root));
    }

    private static boolean blank(Object v) { return !(v instanceof String) || ((String) v).isEmpty(); }

    /** one section per line, so a person who opens the file sees its shape (the JSON is the same) */
    private static String pretty(String json) {
        StringBuilder b = new StringBuilder();
        int depth = 0;
        boolean inString = false;
        for (int i = 0; i < json.length(); i++) {
            char c = json.charAt(i);
            b.append(c);
            if (inString) { if (c == '\\') { b.append(json.charAt(++i)); } else if (c == '"') inString = false; continue; }
            if (c == '"') inString = true;
            else if (c == '{' || c == '[') depth++;
            else if (c == '}' || c == ']') depth--;
            else if (c == ',' && depth <= 2) b.append('\n').append(depth == 2 ? "  " : "");
        }
        return b.append('\n').toString();
    }

    // ---- reading

    /** A file read back: its values per section (only what this version knows), or an error and nothing. */
    public static final class Read {
        public final Map<String, Map<String, Object>> values = new LinkedHashMap<>();
        /** the keys that held nothing when the file was made, by section; none in an older file */
        public final Map<String, Set<String>> unset = new LinkedHashMap<>();
        public String error;   // null, or: not_backup, newer, too_big, empty
        public int format, ignored;
        public String made = "", version = "";
        public boolean ok() { return error == null; }
        public int count() { int n = 0; for (Map<String, Object> m : values.values()) n += m.size(); return n; }
    }

    public static Read decode(String text) {
        Read r = new Read();
        if (text == null || text.trim().isEmpty()) { r.error = "not_backup"; return r; }
        if (text.length() > MAX_CHARS) { r.error = "too_big"; return r; }
        Map<String, Object> root;
        try {
            String t = text.charAt(0) == '﻿' ? text.substring(1) : text;   // a byte-order mark an editor may have added
            root = Json.parseObject(t.trim());
        } catch (Json.Bad e) {
            r.error = "not_backup";
            return r;
        }
        Object mark = root.get(MARK);
        if (!(mark instanceof Long) || (Long) mark < 1) { r.error = "not_backup"; return r; }
        r.format = (int) Math.min(Integer.MAX_VALUE, (Long) mark);
        if (r.format > FORMAT) { r.error = "newer"; return r; }   // a file of a newer app: never read in part
        if (root.get("made") instanceof String) r.made = clip((String) root.get("made"));
        if (root.get("version") instanceof String) r.version = clip((String) root.get("version"));
        for (Map.Entry<String, Object> e : root.entrySet()) {
            String sec = e.getKey();
            boolean known = false;
            for (String s : SECTIONS) known |= s.equals(sec);
            if (!known) { if (!sec.equals(MARK) && !sec.equals("made") && !sec.equals("version") && !sec.equals(UNSET)) r.ignored++; continue; }   // a later section: left out
            if (!(e.getValue() instanceof Map)) { r.ignored++; continue; }
            Map<String, Object> out = new TreeMap<>();
            for (Map.Entry<?, ?> kv : ((Map<?, ?>) e.getValue()).entrySet()) {
                String key = String.valueOf(kv.getKey());
                Object v = value(kv.getValue());
                if (v == null || !good(sec, key, v)) { r.ignored++; continue; }
                out.put(key, v);
            }
            r.values.put(sec, out);
        }
        Object unset = root.get(UNSET);
        if (unset instanceof Map) for (Map.Entry<?, ?> e : ((Map<?, ?>) unset).entrySet()) {
            String sec = String.valueOf(e.getKey());
            if (!r.values.containsKey(sec) || !(e.getValue() instanceof String)) { r.ignored++; continue; }
            Set<String> keys = new LinkedHashSet<>();
            for (String k : ((String) e.getValue()).split(" ")) if (mayUnset(sec, k)) keys.add(k); else r.ignored++;
            if (!keys.isEmpty()) r.unset.put(sec, keys);
        }
        if (r.count() == 0 && r.unset.isEmpty()) r.error = "empty";
        return r;
    }

    private static String clip(String s) { return s.length() > 40 ? s.substring(0, 40) : s; }

    /** [type, value] as the Java value it stands for; null when it is not one */
    static Object value(Object pair) {
        if (!(pair instanceof List) || ((List<?>) pair).size() != 2 || !(((List<?>) pair).get(0) instanceof String)) return null;
        String t = (String) ((List<?>) pair).get(0);
        Object v = ((List<?>) pair).get(1);
        try {
            switch (t) {
                case "b": return v instanceof Boolean ? v : null;
                case "s": return v instanceof String ? v : null;
                case "i": return v instanceof String && ((String) v).matches("-?[0-9]{1,10}") ? Integer.valueOf((String) v) : null;
                case "l": return v instanceof String && ((String) v).matches("-?[0-9]{1,19}") ? Long.valueOf((String) v) : null;
                case "f": return v instanceof String && ((String) v).matches("-?[0-9]{1,9}(\\.[0-9]{1,9})?([eE]-?[0-9]{1,2})?") ? Float.valueOf((String) v) : null;
                default: return null;
            }
        } catch (NumberFormatException e) {
            return null;
        }
    }

    // ---- the screensaver's own copy format («type TAB key TAB value» per line; the screensaver's SettingsCopyRule, tests/BackupRun.java checks both agree)

    /** the screensaver's «settings_copy» as values (a set and a line that does not read are left out); null for no copy */
    static Map<String, Object> fromCopy(String text) {
        if (text == null || text.isEmpty() || text.length() > MAX_CHARS) return null;
        Map<String, Object> out = new LinkedHashMap<>();
        for (String line : text.split("\n", -1)) {
            String[] f = line.split("\t", -1);
            if (f.length != 3) continue;
            String k = unesc(f[1]), v = unesc(f[2]);
            if (k == null || v == null || k.isEmpty()) continue;
            try {
                switch (f[0]) {
                    case "b": if (v.equals("true") || v.equals("false")) out.put(k, Boolean.valueOf(v)); break;
                    case "i": out.put(k, Integer.valueOf(v)); break;
                    case "l": out.put(k, Long.valueOf(v)); break;
                    case "f": out.put(k, Float.valueOf(v)); break;
                    case "s": out.put(k, v); break;
                    default: break;
                }
            } catch (NumberFormatException ignored) { }
        }
        return out;
    }

    /** values in the screensaver's copy format, for its «phone_backup_restore»; a null value: «- TAB key», the key is removed (a screensaver that does not know it refuses the whole) */
    static String toCopy(Map<String, Object> vals) {
        StringBuilder b = new StringBuilder();
        for (Map.Entry<String, Object> e : new TreeMap<>(vals).entrySet()) {
            char t = typeOfValue(e.getValue());
            if (e.getValue() == null) b.append("-\t").append(esc(e.getKey())).append('\n');
            if (t == 0) continue;
            b.append(t).append('\t').append(esc(e.getKey())).append('\t').append(esc(String.valueOf(e.getValue()))).append('\n');
        }
        return b.toString();
    }

    static String esc(String s) {
        StringBuilder b = new StringBuilder(s.length());
        for (char ch : s.toCharArray()) {
            if (ch == '\\') b.append("\\\\"); else if (ch == '\t') b.append("\\t"); else if (ch == '\n') b.append("\\n"); else if (ch == '\r') b.append("\\r"); else b.append(ch);
        }
        return b.toString();
    }

    static String unesc(String s) {
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch != '\\') { b.append(ch); continue; }
            if (++i >= s.length()) return null;
            char n = s.charAt(i);
            if (n == '\\') b.append('\\'); else if (n == 't') b.append('\t'); else if (n == 'n') b.append('\n'); else if (n == 'r') b.append('\r'); else return null;
        }
        return b.toString();
    }

    // ---- what a restore changes

    public static final class Change {
        public final String section, key;
        public final Object before, after;   // after null: the key goes back to nothing, its default
        Change(String section, String key, Object before, Object after) { this.section = section; this.key = key; this.before = before; this.after = after; }
    }

    /** the values of the file that differ from the TV's now (a key the TV does not have counts as a change), then what the TV has and the file says was unset, section by section */
    public static List<Change> changes(Map<String, Map<String, ?>> now, Read file) {
        List<Change> out = new ArrayList<>();
        for (Map.Entry<String, Map<String, Object>> sec : file.values.entrySet()) {
            Map<String, ?> have = now == null || now.get(sec.getKey()) == null ? new LinkedHashMap<String, Object>() : now.get(sec.getKey());
            if (GAMES.equals(sec.getKey()) && (now == null || now.get(GAMES) == null)) continue;   // an older screensaver: it could not take them
            if (TAUGHT.equals(sec.getKey()) && otherModel(now, file)) continue;
            for (Map.Entry<String, Object> e : sec.getValue().entrySet()) {
                if (TAUGHT.equals(sec.getKey()) && e.getKey().equals("model")) continue;
                if (SAVER.equals(sec.getKey()) && keepsOurs(e.getKey(), have, sec.getValue())) continue;
                Object before = have.get(e.getKey());
                if (!e.getValue().equals(before)) out.add(new Change(sec.getKey(), e.getKey(), before, e.getValue()));
            }
            Set<String> unset = file.unset.get(sec.getKey());
            if (HOME.equals(sec.getKey())) gamesTile(out, have, sec.getValue(), unset);
            if (SAVER.equals(sec.getKey()) && !says(file, "presetBefore") && (says(file, "preset") || says(file, "homeLayout"))) {   // R-1115: a file older than the notes: this TV's own are of the home that goes
                unset = unset == null ? new LinkedHashSet<String>() : new LinkedHashSet<>(unset);
                unset.addAll(java.util.Arrays.asList(LOOK_NOTES));
                if (!says(file, "preset")) unset.addAll(java.util.Arrays.asList(LOOK_ON));
            }
            if (SAVER.equals(sec.getKey()) && !says(file, "partsByLook") && (says(file, "partsOff") || says(file, "preset"))) {   // R-1935: a file of before 4.4.1: the parts it brings are the person's, not this TV's look's
                unset = unset == null ? new LinkedHashSet<String>() : new LinkedHashSet<>(unset);
                unset.add("partsByLook");
            }
            if (SAVER.equals(sec.getKey()) && says(file, "homeLayout") && !says(file, "roomClock")) {
                unset = unset == null ? new LinkedHashSet<String>() : new LinkedHashSet<>(unset);
                unset.addAll(java.util.Arrays.asList(ROOM));
            }
            if (unset == null) continue;
            for (Map.Entry<String, ?> e : new TreeMap<String, Object>(have).entrySet()) {
                String k = e.getKey();
                boolean gone = unset.contains(k);
                for (String p : unset) gone |= under(p, k);
                if (gone && e.getValue() != null && !sec.getValue().containsKey(k)) out.add(new Change(sec.getKey(), k, e.getValue(), null));
            }
        }
        return out;
    }

    /**
     * R-1077: a row of an older version (it never heard of «الألعاب» as a tile: neither a value nor an unset key) is a row the tile was never put in or taken
     * out of, so it stands second there again as after an update (GamesTile.read). A file of this version says itself where the person left it.
     */
    private static void gamesTile(List<Change> out, Map<String, ?> have, Map<String, Object> file, Set<String> unset) {
        boolean row = file.containsKey("dock") ? !file.get("dock").equals(have.get("dock")) : unset != null && unset.contains("dock") && have.get("dock") != null;
        boolean knows = file.containsKey("games_tile") || unset != null && unset.contains("games_tile");
        if (row && !knows && have.get("games_tile") != null) out.add(new Change(HOME, "games_tile", have.get("games_tile"), null));
    }

    /** the file knows this key of the screensaver's: a value, or that there was none */
    private static boolean says(Read file, String key) {
        return file.values.get(SAVER).containsKey(key) || file.unset.containsKey(SAVER) && file.unset.get(SAVER).contains(key);
    }

    private static boolean note(Change c) {
        if (c.section.equals(SAVER)) for (String k : LOOK_NOTES) if (k.equals(c.key) || under(k, c.key)) return true;
        return false;
    }

    /**
     * 4.5 «ختمة البيت»: what a copy never takes from this TV: the khatma it has now, running or finished and not ended yet (the copy's comes only when it is that very one and further
     * on: its changes are numbered), and a day of the ones before it.
     */
    private static boolean keepsOurs(String key, Map<String, ?> have, Map<String, Object> file) {
        if (!key.startsWith("khatma")) return false;
        if (key.equals("khatmaPast") && !KhatmaRule.past(text(file, key)).startsWith(KhatmaRule.past(text(have, key)))) return true;
        KhatmaRule.State ours = KhatmaRule.parse(text(have, "khatma")), theirs = KhatmaRule.parse(text(file, "khatma"));
        return ours.active() && !(theirs.id.equals(ours.id) && theirs.rev > ours.rev);
    }

    private static String text(Map<String, ?> m, String key) { Object v = m == null ? null : m.get(key); return v instanceof String ? (String) v : ""; }

    /** the file has a khatma, another than the TV's, and the TV's stays: the screen says so */
    public static boolean khatmaStays(Map<String, Map<String, ?>> now, Read file) {
        Map<String, Object> f = file.values.get(SAVER);
        Map<String, ?> have = now == null ? null : now.get(SAVER);
        return KhatmaRule.parse(text(f, "khatma")).active() && !text(f, "khatma").equals(text(have, "khatma")) && keepsOurs("khatma", have, f);
    }

    /** the file has taught buttons of another model of TV (or says none): they are not taken, and the screen says so */
    public static boolean otherModel(Map<String, Map<String, ?>> now, Read file) {
        Map<String, Object> t = file.values.get(TAUGHT);
        if (t == null || blank(t.get("keys"))) return false;
        Object here = now == null || now.get(TAUGHT) == null ? null : now.get(TAUGHT).get("model");
        return here == null || !here.equals(t.get("model"));
    }

    /**
     * A dua's sound on this TV. The person's own files («a:ID») are not in the backup and their numbers differ from one TV to another, so one is
     * kept only for a file of the same name here (the same number first); "" when there is none: the dua comes back off. Anything else as it is.
     */
    static String duaSound(String sound, String file, Map<Integer, String> here) {
        if (sound == null || !sound.startsWith("a:")) return sound == null ? "" : sound;
        if (file == null || file.isEmpty()) return "";
        for (Map.Entry<Integer, String> e : here.entrySet()) if (sound.equals("a:" + e.getKey()) && file.equals(e.getValue())) return sound;
        for (Map.Entry<Integer, String> e : here.entrySet()) if (file.equals(e.getValue())) return "a:" + e.getKey();
        return "";
    }

    /** the values of one section a restore writes (only the changed ones; null: the key is removed) */
    public static Map<String, Object> toWrite(List<Change> changes, String section) {
        Map<String, Object> out = new LinkedHashMap<>();
        for (Change c : changes) if (c.section.equals(section)) out.put(c.key, c.after);
        return out;
    }

    // the groups the confirm screen names, in this order: [group name, keys (a prefix ends in '*')]
    static final String[][] GROUPS = {
        {S.n("المدينة والموقع"), "cityName cityLat cityLon cityTz cityCountry pageZone"},
        {S.n("الصلاة والأذان"), "prayerMethod asr prayerAdj prayerAdjOn adhanBar adhanLead iftarLead iftarCannon suhoorLead taraweehAt duaAdhan nightLine sunrise prayerBar hijriOffset adhan_* friday_dhuhr iqama_* quiet_* pp_* ps_* pv_* reciter reciter_favs station station_order"},
        {S.n("المفضلة وترتيب التطبيقات"), "dock dock_exact games_tile apps_order hidden shown names input_names favBar"},
        {S.n("أزرار الريموت"), "key_app_* keyApp_* back_saver backSaver backTwice homeExit"},
        {S.n("المباريات والأسواق"), "teams leagues tournaments tournamentsOff teamCap matchApp matchesToday matchBig kickoff* formStyle fbHideDone markets stocks marketsOn mkStyle stkChg stkPage goldCard shows events genres langs minRating"},
        {S.n("شاشة التوقف"), "design bar barAt wxAt clockSize clockFace panel panel2 slot cd cdMore cdName yearStrip occasion national saverAyah quoteEvery verseKind nightDim nightPics showWeek photoMinutes packsOn packShares oursOn wxMore"},
        {S.n("مركز التحكم"), ""},
        {S.n("الأدعية والتذكيرات"), ""},
        {S.n("الألعاب"), ""},
        {S.n("ختمة البيت"), "khatma khatmaPast"},   // 4.5: the family's own, in the copy on purpose
        {S.n("الشكل والشاشة الرئيسية"), "*"},
    };

    private static int group(Change c) {
        switch (c.section) {
            case CONTROL: return 6;
            case DUAS: return 7;
            case GAMES: return 8;
            case TAUGHT: return 3;   // «أزرار الريموت»
            case ICONS: return 2;   // «المفضلة وترتيب التطبيقات»
            default: return group(c.key);
        }
    }

    /** the group a key is in (the last group takes the rest) */
    static int group(String key) {
        for (int g = 0; g < GROUPS.length; g++) for (String k : GROUPS[g][1].split(" "))
            if (k.equals("*") || k.equals(key) || k.endsWith("*") && key.startsWith(k.substring(0, k.length() - 1))) return g;
        return GROUPS.length - 1;
    }

    /**
     * The confirm screen's lines, in Arabic (S.tv on the screen): the city by name when it changes («المدينة: الرياض ← جدة»), then each group with
     * how many of its settings change («الصلاة والأذان: ٣ تغييرات»). Digits as the TV shows them.
     */
    public static List<String> summary(List<Change> changes, boolean latin) {
        List<String> out = new ArrayList<>();
        int[] per = new int[GROUPS.length];
        String cityBefore = null, cityAfter = null;
        boolean taught = false, more = false;
        for (Change c : changes) more |= !note(c);
        for (Change c : changes) {
            if (more && note(c)) continue;   // the look's own notes are no change to read about
            if (!c.section.equals(TAUGHT) || !taught) per[group(c)]++;   // the taught buttons count once (their numbers and their names)
            taught |= c.section.equals(TAUGHT);
            if (c.key.equals("cityName") && c.after != null) { cityBefore = c.before instanceof String ? (String) c.before : ""; cityAfter = (String) c.after; }
        }
        if (cityAfter != null) out.add(cityBefore == null || cityBefore.isEmpty() ? S.n("المدينة") + ": " + cityAfter : S.n("المدينة") + ": " + cityBefore + " ← " + cityAfter);
        for (int g = 0; g < GROUPS.length; g++) if (per[g] > 0) out.add(GROUPS[g][0] + ": " + count(per[g], latin));
        return out;
    }

    private static final String[] MONTHS = {"يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو", "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"};

    /**
     * The file's date for the confirm screen, on its own line in words (the supervisor's review: «2026-12-01 17:38» beside the file name came out
     * in the wrong order in a right-to-left line): «١ ديسمبر ٢٠٢٦، ١٧:٣٨»; "" when the file has no date of this shape.
     */
    static String madeLine(String made, boolean latin) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d{4})-(\\d{2})-(\\d{2})(?: (\\d{2}):(\\d{2}))?").matcher(made == null ? "" : made);
        if (!m.matches()) return "";
        int month = Integer.parseInt(m.group(2));
        if (month < 1 || month > 12) return "";
        String day = Integer.parseInt(m.group(3)) + " " + MONTHS[month - 1] + " " + m.group(1);
        return DigitsText.convert(m.group(4) == null ? day : day + "، " + m.group(4) + ":" + m.group(5), latin);
    }

    /** «تغيير واحد»، «تغييران»، «٣ تغييرات»، «١١ تغييرًا» */
    static String count(int n, boolean latin) {
        if (n == 1) return S.n("تغيير واحد");
        if (n == 2) return S.n("تغييران");
        String num = DigitsText.convert(String.valueOf(n), latin);
        int r = n % 100;
        return num + " " + (r >= 3 && r <= 10 ? S.n("تغييرات") : S.n("تغييرًا"));
    }
}
