package sa.urtv.home.phone;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What the phone page may send, per endpoint: the keys that exist (anything else is refused), their types and their values. A value that passes
 * here is still checked again by the code that applies it (the same code the TV's own settings and optimize/*.sh use: SaverReceiver.set,
 * the adhan's AdhanSettings); this is the first gate, so a free-form string never gets past it into anything but a text field.
 * No Android in it.
 */
public final class Schema {
    public static final String[] KEYS = {"up", "down", "left", "right", "ok", "back", "home", "vol_up", "vol_down", "mute", "play_pause"};
    public static final String[] QURAN_OPS = {"play", "pause", "resume", "toggle", "next", "prev", "stop", "sleep"};
    /** 4.4 «صوتياتي»: what a file may be used for ("dua" comes with «الأدعية والتذكيرات») */
    /** «الجوال والأذان»: the orders of its page (tilawah.AdhanPhone) */
    public static final String[] ADHAN_OPS = {"get", "ask", "save", "undo", "piece", "name", "delete", "reciters", "later", "play", "player"};
    public static final String[] AUDIO_USES = {"own", "own_fajr", "dua", "none"};
    public static final int MAX_TEXT = 120, MAX_CITY = 40, MAX_QUERY = 30, MAX_HOME_CARDS = 3, SURAHS = 114;
    /** AdhanVoices.COUNT: the number of adhan recordings of ours (tests/phone_test.py checks they agree) */
    public static final int ADHAN_VOICES = 21;
    public static final int MIN_SLEEP = 0, MAX_SLEEP = 180;
    /** «مؤقت النوم» of the home (SleepTimer.MINUTES, and 0 = cancel) and the screensaver's idle minutes (Prefs.IDLE_MINUTES): tests/phone_test.py checks they agree. */
    public static final int[] SLEEP_MINUTES = {0, 15, 30, 60, 90};
    public static final int[] SAVER_IDLE = {1, 2, 5, 10, 15, 30};
    /** «وقت المشاهدة»: the sheet's own choices (WatchTimeActivity.CHOICES and MORE): tests/phone_test.py checks they agree */
    public static final int[] WATCH_MINUTES = {30, 60, 120, 180}, WATCH_MORE = {15, 30, 60};
    public static final String[] DO_OPS = {"screensaver", "sleep_cancel"};
    /** 4.5 «ختمة البيت»: what its page may ask, beside looking */
    static final String[] KHATMA_OPS = {"start", "stop", "unstop", "name", "rename", "drop", "undrop", "part", "share", "unshare", "goal"};
    public static final String[] TOOLS = {"@tasks", "@saver", "@inputs", "@settings", "@listen", "@parental", "@guests"};   // 4.4 beta 3: «@parental», kids mode's way out (its screen asks the PIN on the TV)
    /** «واي فاي الضيوف»: the longest name of a network (its own rule, in bytes, is WifiQr's) */
    public static final int MAX_WIFI = 32;
    /** «محفظتي»: the buys of one holding (Holdings.MAX_BUYS), each a quantity and a price, Western digits and «.» */
    public static final int MAX_BUYS = 20;
    public static final String BUY = "\\d{1,9}(\\.\\d{1,4})?:\\d{1,9}(\\.\\d{1,4})?";

    /** A checked body: the allowed keys with their typed values, or why it was refused (a fixed word, never the input). */
    public static final class Clean {
        public final Map<String, Object> values;
        public final String error;
        Clean(Map<String, Object> values, String error) { this.values = values; this.error = error; }
        public boolean ok() { return error == null; }
    }

    private Schema() { }

    private static Clean no(String why) { return new Clean(null, why); }

    /** Checks the body of one endpoint; the clean map has only the allowed keys, typed (Boolean, Long, String, List of String). */
    public static Clean check(String endpoint, Map<String, Object> body) {
        switch (endpoint) {
            case "pair": {
                Clean c = only(body, "token", "code");
                if (!c.ok()) return c;
                boolean t = body.containsKey("token"), k = body.containsKey("code");
                if (t == k) return no("one of token or code");
                if (t && !hex(body.get("token"), 32)) return no("bad token");
                if (k && !digits(body.get("code"), 6)) return no("bad code");
                return c;
            }
            case "pairstatus": {
                Clean c = only(body, "id");
                if (!c.ok()) return c;
                if (!hex(body.get("id"), 32)) return no("bad id");
                return c;
            }
            case "key": {
                Clean c = only(body, "key");
                if (!c.ok()) return c;
                if (!(body.get("key") instanceof String) || !Arrays.asList(KEYS).contains(body.get("key"))) return no("bad key");
                return c;
            }
            case "text": {
                Clean c = only(body, "text", "mode", "search", "due");
                if (!c.ok()) return c;
                // due: a reminder's appointment (epoch milliseconds), from the new-task form: this year or the next
                if (body.containsKey("due") && !(body.get("due") instanceof Long && (Long) body.get("due") > 1_700_000_000_000L && (Long) body.get("due") < 4_000_000_000_000L)) return no("bad due");
                if (!plainText(body.get("text"), MAX_TEXT, true)) return no("bad text");
                if (body.containsKey("mode") && !"append".equals(body.get("mode")) && !"replace".equals(body.get("mode"))) return no("bad mode");
                if (body.containsKey("search") && !(body.get("search") instanceof Boolean)) return no("bad search");
                return c;
            }
            case "cities": {
                Clean c = only(body, "q");
                if (!c.ok()) return c;
                if (!name(body.get("q"), MAX_QUERY)) return no("bad query");
                return c;
            }
            case "set": return set(body);
            case "quran": return quran(body);
            case "update": {
                Clean c = only(body, "op", "pin");
                if (!c.ok()) return c;
                Object op = body.get("op");
                if (!"check".equals(op) && !"install".equals(op)) return no("bad op");
                if (!pin(body)) return no("bad pin");
                return c;
            }
            case "launch": {
                Clean c = only(body, "target");
                if (!c.ok()) return c;
                if (!target(body.get("target"))) return no("bad target");
                return c;
            }
            case "adhanstop": return only(body);
            case "do": {
                Clean c = only(body, "op", "pin");
                if (!c.ok()) return c;
                if (!(body.get("op") instanceof String) || !Arrays.asList(DO_OPS).contains(body.get("op"))) return no("bad op");
                if (!pin(body)) return no("bad pin");
                return c;
            }
            case "logout": return only(body);
            case "adbpair": {   // 4.4 beta 3, wireless debugging: the six digits of the TV's «إقران الجهاز برمز الإقران» dialog (digits only; never logged)
                Clean c = only(body, "code");
                if (!c.ok()) return c;
                if (!(body.get("code") instanceof String) || !((String) body.get("code")).matches("\\d{6}")) return no("bad code");
                return c;
            }
            case "audio": {   // 4.4 «صوتياتي»: {"op":"use","id":3,"as":"own"} or {"op":"delete","id":3}
                Clean c = only(body, "op", "id", "as", "pin");
                if (!c.ok()) return c;
                if (!pin(body)) return no("bad pin");
                if (!"use".equals(body.get("op")) && !"delete".equals(body.get("op"))) return no("bad op");
                if (!range(body.get("id"), 1, 1_000_000)) return no("bad id");
                if ("use".equals(body.get("op")) != body.containsKey("as")) return no("as goes with use");
                if (body.containsKey("as") && !Arrays.asList(AUDIO_USES).contains(body.get("as"))) return no("bad as");
                return c;
            }
            case "adhan": {   // «الجوال والأذان»: one flat order (tilawah.AdhanPhoneRule judges its values again)
                Clean c = only(body, "op", "adj", "iqama", "vol", "sound", "id", "name", "list", "item", "do", "at", "size", "d", "pin");
                if (!c.ok()) return c;
                if (!pin(body)) return no("bad pin");
                Object op = body.get("op");
                if (!Arrays.asList(ADHAN_OPS).contains(op)) return no("bad op");
                List<String> own = "save".equals(op) ? Arrays.asList("adj", "iqama", "vol", "sound") : "name".equals(op) ? Arrays.asList("id", "name") : "delete".equals(op) ? Arrays.asList("id")
                    : "later".equals(op) ? Arrays.asList("list") : "play".equals(op) ? Arrays.asList("item") : "player".equals(op) ? Arrays.asList("do") : "piece".equals(op) ? Arrays.asList("at", "size", "name", "d") : new ArrayList<String>();
                for (String k : body.keySet()) if (!k.equals("op") && !k.equals("pin") && !own.contains(k)) return no(k + " is not of this op");
                if (!"save".equals(op)) for (String k : own) if (!body.containsKey(k)) return no("no " + k);
                for (String k : new String[] {"adj", "iqama", "vol", "sound"}) if (body.containsKey(k) && !(body.get(k) instanceof String && ((String) body.get(k)).matches("[a-z0-9,_-]{4,60}"))) return no("bad " + k);
                if (body.containsKey("id") && !range(body.get("id"), 1, 1_000_000)) return no("bad id");
                if (body.containsKey("name") && !plainText(body.get("name"), 80, true, true)) return no("bad name");
                if (body.containsKey("list") && !(body.get("list") instanceof String && ((String) body.get("list")).matches("[A-Za-z0-9:|_-]{0,1200}"))) return no("bad list");
                if (body.containsKey("item") && !(body.get("item") instanceof String && ((String) body.get("item")).matches("[A-Za-z0-9:_-]{1,60}"))) return no("bad item");
                if (body.containsKey("do") && !Arrays.asList("pause", "resume", "next", "stop").contains(body.get("do"))) return no("bad do");
                for (String k : new String[] {"at", "size"}) if (body.containsKey(k) && !range(body.get(k), k.equals("size") ? 1 : 0, 60_000_000)) return no("bad " + k);
                if (body.containsKey("d") && !(body.get("d") instanceof String && ((String) body.get("d")).length() <= 3700)) return no("bad piece");
                return c;
            }
            case "photodel": {   // 4.4 «صوري»: {"id":"3:1763300000000"}, a pick of one photo (OwnPick in the screensaver app)
                Clean c = only(body, "id", "pin");
                if (!c.ok()) return c;
                if (!pin(body)) return no("bad pin");
                if (!photoPick(body.get("id"))) return no("bad id");
                return c;
            }
            case "guests": {   // 4.5 «وضع الضيوف»: its Wi-Fi, {"op":"wifi","name":"…","password":"…","open":false,"hidden":false} or {"op":"clear"}; kept on the TV, never logged, never sent back
                Clean c = only(body, "op", "name", "password", "open", "hidden", "pin");
                if (!c.ok()) return c;
                if (!pin(body)) return no("bad pin");
                if ("clear".equals(body.get("op"))) return body.containsKey("name") || body.containsKey("password") ? no("clear is alone") : c;
                if (!"wifi".equals(body.get("op"))) return no("bad op");
                if (!plainText(body.get("name"), MAX_WIFI, true)) return no("bad name");
                if (body.containsKey("password") && !(body.get("password") instanceof String && ((String) body.get("password")).length() <= 2 * MAX_WIFI)) return no("bad password");
                for (String k : new String[] {"open", "hidden"}) if (body.containsKey(k) && !(body.get(k) instanceof Boolean)) return no("bad " + k);
                return c;
            }
            case "watch": {   // 4.5 «وقت المشاهدة»: {"op":"start","minutes":120,"kids":true}, {"op":"until","at":1260,"kids":false} (minutes from midnight, on a quarter), {"op":"more","minutes":30}, {"op":"day"} (start the children's day) or {"op":"stop"}
                Clean c = only(body, "op", "minutes", "at", "kids", "pin");
                if (!c.ok()) return c;
                if (!pin(body)) return no("bad pin");
                Object op = body.get("op");
                boolean start = "start".equals(op), until = "until".equals(op), more = "more".equals(op);
                if (!start && !until && !more && !"stop".equals(op) && !"day".equals(op)) return no("bad op");
                if (start || more ? !oneOf(body.get("minutes"), start ? WATCH_MINUTES : WATCH_MORE) : body.containsKey("minutes")) return no("bad minutes");
                if (until ? !range(body.get("at"), 0, 1439) || (Long) body.get("at") % 15 != 0 : body.containsKey("at")) return no("bad at");
                if (body.containsKey("kids") && !((start || until) && body.get("kids") instanceof Boolean)) return no("bad kids");
                return c;
            }
            case "khatma": {   // 4.5 «ختمة البيت»: one press: {"op":"part","id":"…","part":12,"was":"f","to":"t3"}, a name, sharing out, a goal by its word, start or stop
                Clean c = only(body, "op", "id", "part", "was", "to", "who", "name", "goal", "share");
                if (!c.ok()) return c;
                Object op = body.get("op");
                if (!Arrays.asList(KHATMA_OPS).contains(op)) return no("bad op");
                if (body.containsKey("id") && !(body.get("id") instanceof String && ((String) body.get("id")).matches("[0-9a-z]{1,16}"))) return no("bad id");
                if (body.containsKey("part") && !range(body.get("part"), 1, 30)) return no("bad part");
                for (String k : new String[] {"was", "to"}) if (body.containsKey(k) && !(body.get(k) instanceof String && ((String) body.get(k)).matches("f|[td]\\d{1,9}"))) return no("bad " + k);
                for (String k : new String[] {"who", "share"}) if (body.containsKey(k) && !range(body.get(k), 1, 999_999_999)) return no("bad " + k);
                if (body.containsKey("name") && !plainText(body.get("name"), 80, true, true)) return no("bad name");   // a sign newer than this Android is let through: KhatmaRule.clean leaves it out
                if (body.containsKey("goal") && !Arrays.asList("", "month", "ramadan").contains(body.get("goal"))) return no("bad goal");
                List<String> own = "part".equals(op) ? Arrays.asList("id", "part", "was", "to") : "name".equals(op) ? Arrays.asList("name") : "rename".equals(op) ? Arrays.asList("who", "name")
                    : "drop".equals(op) || "undrop".equals(op) ? Arrays.asList("who") : "unshare".equals(op) ? Arrays.asList("id", "share") : "goal".equals(op) ? Arrays.asList("id", "goal") : "start".equals(op) ? Arrays.<String>asList() : Arrays.asList("id");
                for (String k : body.keySet()) if (!k.equals("op") && !own.contains(k)) return no(k + " is not of this op");
                for (String k : own) if (!body.containsKey(k)) return no("no " + k);
                return c;
            }
            case "show": {   // 4.4 «اعرضها على التلفزيون»: {"op":"next"}, prev, play, pause, end; {"op":"go","n":3} and {"op":"keep","n":3}: a photo by its number, from 0
                Clean c = only(body, "op", "n");
                if (!c.ok()) return c;
                Object op = body.get("op");
                boolean one = "go".equals(op) || "keep".equals(op);
                if (!one && !"next".equals(op) && !"prev".equals(op) && !"play".equals(op) && !"pause".equals(op) && !"end".equals(op)) return no("bad op");
                return one ? range(body.get("n"), 0, ShowRule.MAX - 1) ? c : no("bad n") : body.containsKey("n") ? no("n is not of this op") : c;
            }
            case "message": {   // 4.3 #53: a short message for the TV's screen (up to 200 characters, a few lines)
                Clean c = only(body, "text");
                if (!c.ok()) return c;
                if (!plainText(body.get("text"), PhoneMessage.MAX, true)) return no("bad text");   // one line: the page joins its lines
                return c;
            }
            case "draw": {   // 4.3 «ارسم»: a batch of strokes {"s": [[id, colour, x, y, …], …]} (PhoneDraw.valid), or {"clear": true}
                Clean c = only(body, "s", "clear");
                if (!c.ok()) return c;
                boolean clear = Boolean.TRUE.equals(body.get("clear"));
                if (body.containsKey("clear") && !clear) return no("bad clear");
                if (clear == body.containsKey("s")) return no("strokes or clear");
                if (!clear && !PhoneDraw.valid(body.get("s"))) return no("bad strokes");
                return c;
            }
            case "portfolio": {   // «محفظتي» from the phone: one holding's buys, each "qty:price" (whole numbers only in the phone's JSON); none removes it
                Clean c = only(body, "code", "buys");
                if (!c.ok()) return c;
                if (!(body.get("code") instanceof String) || !((String) body.get("code")).matches("\\d{4}|[A-Z][A-Z.\\-]{0,5}")) return no("bad code");
                Object b = body.get("buys");
                if (!(b instanceof List) || ((List<?>) b).size() > MAX_BUYS) return no("bad buys");
                for (Object x : (List<?>) b) if (!(x instanceof String) || !((String) x).matches(BUY)) return no("bad buys");
                return c;
            }
            default: return no("unknown endpoint");
        }
    }

    private static Clean set(Map<String, Object> b) {
        Clean c = only(b, "city", "home_cards", "adhan_on", "adhan_voice", "adhan_fajr_voice", "adhan_short", "adhan_stopkey", "adhan_volume", "adhan_prayers", "sleep_minutes", "saver_idle", "lang", "fav_bar", "card_glass", "pin");
        if (!c.ok()) return c;
        if (!pin(b)) return no("bad pin");
        boolean any = false;
        for (String k : b.keySet()) {
            if (k.equals("pin")) continue;
            any = true;
            Object v = b.get(k);
            switch (k) {
                case "city": if (!name(v, MAX_CITY)) return no("bad city"); break;
                case "home_cards": {
                    if (!(v instanceof List) || ((List<?>) v).size() > MAX_HOME_CARDS) return no("bad home_cards");
                    List<String> seen = new ArrayList<>();
                    for (Object x : (List<?>) v) {
                        if (!(x instanceof String) || !((String) x).matches("[a-z]{3,12}") || seen.contains(x)) return no("bad home_cards");
                        seen.add((String) x);
                    }
                    break;
                }
                case "adhan_on": case "adhan_short": case "adhan_stopkey": if (!(v instanceof Boolean)) return no("bad " + k); break;
                case "adhan_voice": case "adhan_fajr_voice": if (!range(v, 1, ADHAN_VOICES)) return no("bad " + k); break;
                case "adhan_prayers": if (!(v instanceof String) || !((String) v).matches("[0-3]{5}")) return no("bad adhan_prayers"); break;   // 4.4 beta 4: each prayer's sound and screen, five digits (Fajr Dhuhr Asr Maghrib Isha)
                case "adhan_volume": if (!range(v, 10, 100)) return no("bad adhan_volume"); break;
                case "sleep_minutes": if (!oneOf(v, SLEEP_MINUTES)) return no("bad sleep_minutes"); break;
                case "saver_idle": if (!oneOf(v, SAVER_IDLE)) return no("bad saver_idle"); break;
                case "lang": if (!"ar".equals(v) && !"en".equals(v)) return no("bad lang"); break;   // «اللغة» (docs/ENGLISH.md)
                case "fav_bar": if (!(v instanceof String) || !((String) v).matches("[5-9]|10|all")) return no("bad fav_bar"); break;   // «تطبيقات في الشريط»
                case "card_glass": if (!"dark".equals(v) && !"clear".equals(v) && !"liquid".equals(v)) return no("bad card_glass"); break;   // R-1420 «زجاج البطاقات»
                default: return no("unknown key");
            }
        }
        return any ? c : no("nothing to set");
    }

    private static Clean quran(Map<String, Object> b) {
        Clean c = only(b, "op", "reciter", "surah", "minutes");
        if (!c.ok()) return c;
        Object op = b.get("op");
        if (!(op instanceof String) || !Arrays.asList(QURAN_OPS).contains(op)) return no("bad op");
        if (b.containsKey("reciter") && !(b.get("reciter") instanceof String && ((String) b.get("reciter")).matches("[A-Za-z0-9_-]{1,40}"))) return no("bad reciter");
        if (b.containsKey("surah") && !range(b.get("surah"), 1, SURAHS)) return no("bad surah");
        if (b.containsKey("minutes") && !range(b.get("minutes"), MIN_SLEEP, MAX_SLEEP)) return no("bad minutes");
        if ("play".equals(op) && !(b.containsKey("reciter") && b.containsKey("surah"))) return no("play needs reciter and surah");
        if ("sleep".equals(op) && !b.containsKey("minutes")) return no("sleep needs minutes");
        if (!"play".equals(op) && (b.containsKey("reciter") || b.containsKey("surah"))) return no("reciter and surah go with play");
        if (!"sleep".equals(op) && b.containsKey("minutes")) return no("minutes goes with sleep");
        return c;
    }

    /** 4.4: a pick of one photo of «صوري»: «n:stamp», n 1..999, the stamp up to 14 digits (the screensaver app checks it names the same photo) */
    static boolean photoPick(Object v) { return v instanceof String && ((String) v).matches("[1-9][0-9]{0,2}:[0-9]{1,14}"); }

    /** The body may only have these keys; the clean map is a copy of it. */
    private static Clean only(Map<String, Object> body, String... allowed) {
        List<String> ok = Arrays.asList(allowed);
        for (String k : body.keySet()) if (!ok.contains(k)) return no("unknown key");
        return new Clean(new LinkedHashMap<>(body), null);
    }

    private static boolean pin(Map<String, Object> b) {
        return !b.containsKey("pin") || (b.get("pin") instanceof String && ((String) b.get("pin")).matches("[0-9]{4}"));
    }

    private static boolean oneOf(Object v, int[] allowed) {
        if (!(v instanceof Long)) return false;
        for (int a : allowed) if (a == (Long) v) return true;
        return false;
    }

    /** An app's package name as the system writes it (letters, digits, underscores, at least two dotted parts). */
    public static boolean packageName(Object v) {
        return v instanceof String && ((String) v).length() <= 150 && ((String) v).matches("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+");
    }

    /** What /api/launch may name: a package, or one of TOOLS. Whether it is one of the favourites is checked again where it is applied. */
    public static boolean target(Object v) {
        return packageName(v) || (v instanceof String && Arrays.asList(TOOLS).contains(v));
    }

    private static boolean range(Object v, int lo, int hi) {
        return v instanceof Long && (Long) v >= lo && (Long) v <= hi;
    }

    private static boolean hex(Object v, int n) {
        return v instanceof String && ((String) v).matches("[0-9a-f]{" + n + "}");
    }

    private static boolean digits(Object v, int n) {
        return v instanceof String && ((String) v).matches("[0-9]{" + n + "}");
    }

    /** A name or a search word: letters (any script), marks, digits, spaces, hyphens, the two Arabic parentheses; no control, no markup. */
    public static boolean name(Object v, int max) {
        if (!(v instanceof String)) return false;
        String s = (String) v;
        int n = s.codePointCount(0, s.length());
        if (n < 1 || n > max) return false;
        for (int i = 0; i < s.length(); ) {
            int cp = s.codePointAt(i);
            i += Character.charCount(cp);
            boolean okChar = Character.isLetterOrDigit(cp) || cp == ' ' || cp == '-' || cp == '(' || cp == ')'
                || Character.getType(cp) == Character.NON_SPACING_MARK;
            if (!okChar) return false;
        }
        return true;
    }

    /** Typed text: any character but controls, unpaired surrogates and the invisible direction overrides that could hide what is typed. */
    public static boolean plainText(Object v, int max, boolean oneLine) { return plainText(v, max, oneLine, false); }

    static boolean plainText(Object v, int max, boolean oneLine, boolean unknown) {
        if (!(v instanceof String)) return false;
        String s = (String) v;
        int n = s.codePointCount(0, s.length());
        if (n < 1 || n > max) return false;
        for (int i = 0; i < s.length(); ) {
            int cp = s.codePointAt(i);
            i += Character.charCount(cp);
            int t = Character.getType(cp);
            if (t == Character.CONTROL || t == Character.SURROGATE || t == Character.UNASSIGNED && !unknown || t == Character.PRIVATE_USE) return false;
            if (cp >= 0x202a && cp <= 0x202e || cp >= 0x2066 && cp <= 0x2069) return false;
            if (oneLine && (cp == 0x2028 || cp == 0x2029)) return false;
        }
        return !s.trim().isEmpty();
    }
}
