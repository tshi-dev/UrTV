package sa.urtv.home;

import java.util.Locale;

/**
 * What «مركز التحكم» says and decides, with no Android in it (tests/ControlTextRun.java runs it). Numbers are written with western
 * digits here and the screen passes them through Digits.of, like every other number of the home screen.
 */
final class ControlText {
    private ControlText() {}

    /** The panel's name: on the pill, over the panel, and in the family lock's list. */
    static final String NAME = S.n("مركز التحكم");

    /**
     * «انعكاس الشاشة»: the TV's own screen-mirroring (Miracast) receiver, which our cleaning keeps on (optimize/lists/keep.txt) but people
     * cannot find, and which our home may hide. The packages are the ones our lists name (keep.txt and names-ar.txt: com.tcl.miracast; the
     * community lists of the TVs that have them: Allwinner projectors, Homwee/CHiQ, Xiaomi, MediaTek), in this order; the tile opens the
     * first one installed that has a screen to open, and is not there when none does. Each one is in the manifest's <queries> too.
     */
    static final String[] MIRROR_APPS = {
        "com.tcl.miracast",                  // TCL: «عرض الشاشة (Miracast)», names-ar.txt, keep.txt
        "com.softwinner.miracastReceiver",   // Allwinner (projectors such as the HY300 Pro)
        "com.homwee.mmp.screenshare",        // Homwee boards (CHiQ, RCA, Aiwa, OK)
        "com.xiaomi.mitv.smartshare",        // Xiaomi Mi TV
        "com.mediatek.wfd",                  // MediaTek's Wi-Fi Display (Miracast) receiver
    };
    static final String MIRROR = S.n("انعكاس الشاشة");
    /** the one line under the tile's name: what the person does on the phone */
    static final String MIRROR_HINT = S.n("من الجوال: شارك الشاشة واختر التلفزيون");

    /**
     * «البلوتوث»: the TV's own screen for remotes and Bluetooth accessories, tried in this order: Android's Bluetooth settings action, then
     * Android TV's «add an accessory» action (its pairing search). The tile opens the first one the TV can open and is not there when
     * none can. Each one is in the manifest's <queries>, so Android 11+ shows the screen to the home.
     */
    static final String[] BLUETOOTH_ACTIONS = {
        "android.settings.BLUETOOTH_SETTINGS",
        "com.google.android.intent.action.CONNECT_INPUT",
    };
    static final String BLUETOOTH = S.n("بلوتوث");
    /** the one line under the tile's name */
    static final String BLUETOOTH_HINT = S.n("سماعة وريموت");

    /**
     * «إدارة التطبيقات» (based on PR #18 by alihaydaralmossa22-png): the TV's own screen for its apps (remove, stop, permissions), the first of these the TV can
     * open, and no tile when none can. Each one is in the manifest's <queries>.
     */
    static final String[] APPS_ACTIONS = {
        "android.settings.MANAGE_ALL_APPLICATIONS_SETTINGS",
        "android.settings.MANAGE_APPLICATIONS_SETTINGS",
        "android.settings.APPLICATION_SETTINGS",
    };
    static final String APPS = S.n("إدارة التطبيقات");
    static final String APPS_HINT = S.n("حذف وإيقاف وصلاحيات");

    /** 4.3.3 «الأذان والإقامة»: the row's name, and its line until the next prayer's times are known */
    static final String ADHAN = S.n("الأذان والإقامة");
    static final String ADHAN_HINT = S.n("اضغط اختيار لتسمع المؤذن");

    /** the game to name on «المباريات»: the first of these kick-offs (ms) still ahead and before the end of this evening (4 in the morning); -1 when there is none */
    static int today(long[] kickOffs, long now, java.util.TimeZone zone) {
        java.util.Calendar end = java.util.Calendar.getInstance(zone, Locale.ROOT);
        end.setTimeInMillis(now);
        if (end.get(java.util.Calendar.HOUR_OF_DAY) >= 4) end.add(java.util.Calendar.DAY_OF_MONTH, 1);
        end.set(java.util.Calendar.HOUR_OF_DAY, 4);
        end.set(java.util.Calendar.MINUTE, 0);
        end.set(java.util.Calendar.SECOND, 0);
        int best = -1;
        for (int i = 0; i < kickOffs.length; i++) if (kickOffs[i] > now && kickOffs[i] < end.getTimeInMillis() && (best < 0 || kickOffs[i] < kickOffs[best])) best = i;
        return best;
    }

    /** «الليلة» for a kick-off from 6 in the evening on, «اليوم» before it */
    static boolean night(long at, java.util.TimeZone zone) {
        java.util.Calendar c = java.util.Calendar.getInstance(zone, Locale.ROOT);
        c.setTimeInMillis(at);
        int h = c.get(java.util.Calendar.HOUR_OF_DAY);
        return h >= 18 || h < 4;
    }

    /** how many days from today that moment is, a day ending at four in the morning as the evening's games do; 0 or less: today */
    static int daysTo(long at, long now, java.util.TimeZone zone) {
        java.util.Calendar a = java.util.Calendar.getInstance(zone, Locale.ROOT), b = java.util.Calendar.getInstance(zone, Locale.ROOT);
        a.setTimeInMillis(at - 4 * 3_600_000L);
        b.setTimeInMillis(now - 4 * 3_600_000L);
        return (int) (day(a) - day(b));
    }

    private static long day(java.util.Calendar c) { return Math.floorDiv(c.getTimeInMillis() + c.get(java.util.Calendar.ZONE_OFFSET) + c.get(java.util.Calendar.DST_OFFSET), 86_400_000L); }

    /** the day's name: «الثلاثاء», "Tuesday" */
    static String dayOf(long at, java.util.TimeZone zone, boolean en) {
        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("EEEE", en ? Locale.ENGLISH : new Locale("ar"));
        f.setTimeZone(zone);
        return f.format(new java.util.Date(at - 4 * 3_600_000L));
    }

    private static final String[] PRAYERS = {S.n("الفجر"), S.n("الظهر"), S.n("العصر"), S.n("المغرب"), S.n("العشاء")};

    /** the next of today's five (times: Fajr … Isha in ms, then 1 on a Friday) after now, -1 after Isha or with no times */
    static int nextPrayer(long[] times, long now) {
        if (times == null || times.length < 5) return -1;
        for (int i = 0; i < 5; i++) if (times[i] > now) return i;
        return -1;
    }

    /** the iqama's time of prayer i (AdhanBarText.IQAMA minutes after its adhan); 0 for a Friday's Dhuhr (the khutba comes first) */
    static long iqamaAt(long[] times, int i) {
        boolean friday = times.length > 5 && times[5] == 1;
        if (i < 0 || i >= 5 || (i == 1 && friday)) return 0;
        return times[i] + AdhanBarText.iqama[i] * 60_000L;
    }

    /** our Arabic word for prayer i (said with S.tv); a Friday's Dhuhr is «الجمعة» */
    static String prayerName(int i, long[] times) {
        return i == 1 && times.length > 5 && times[5] == 1 ? "الجمعة" : PRAYERS[i];
    }

    /** «العصر ٣:١٥ م، الإقامة ٣:٣٥ م»; with no iqama time (a Friday's Dhuhr) the adhan's alone: «الظهر ١٢:٠٢ م». No «·»: a comma, as the other lines. */
    static String adhanLine(String prayer, String adhan, String iqama) {
        return iqama == null || iqama.isEmpty() ? prayer + " " + adhan : S.t("%s %s، الإقامة %s", prayer, adhan, iqama);
    }

    /** R-1707: «١١:٥٦ ص» as «١١:٥٦»: two times in one small line, the last letter fell to a line of its own */
    static String bareTime(String t) { return t.replaceAll("[\\s\\u00a0\\u202f]+\\D+$", ""); }

    /** R-1779: the two times of that line: both bare, unless one is before noon and the other after it («١١:٥٦ ص، الإقامة ١٢:١٦ م»): then both keep their letter, held to its time so it never falls to a line of its own */
    static String[] twoTimes(String a, String b) {
        String x = bareTime(a), y = bareTime(b);
        if (a.substring(x.length()).trim().equals(b.substring(y.length()).trim())) return new String[] {x, y};
        return new String[] {x + "\u00a0" + a.substring(x.length()).trim(), y + "\u00a0" + b.substring(y.length()).trim()};
    }

    /** The action the tile opens: the first of BLUETOOTH_ACTIONS this TV can open, or null (then there is no tile). */
    static String bluetoothAction(Opens tv) {
        for (String a : BLUETOOTH_ACTIONS) if (tv.opens(a)) return a;
        return null;
    }

    /** the TV's own settings: the Bluetooth tile's last try */
    static final String TV_SETTINGS = "android.settings.SETTINGS";

    /**
     * R-563 (report 837: «البلوتوث» opened nothing): what the tile tries on OK, in order: each of BLUETOOTH_ACTIONS this TV resolves, then the TV's own
     * settings. An answer that resolves but will not start (not exported, no CATEGORY_DEFAULT, a vendor's stub) throws, and the next is tried, never nothing.
     */
    static java.util.List<String> bluetoothTries(Opens tv) {
        java.util.List<String> out = new java.util.ArrayList<>();
        for (String a : BLUETOOTH_ACTIONS) if (tv.opens(a)) out.add(a);
        out.add(TV_SETTINGS);
        return out;
    }

    /** The action the «إدارة التطبيقات» tile opens: the first of APPS_ACTIONS this TV can open, or null (then there is no tile). */
    static String appsAction(Opens tv) {
        for (String a : APPS_ACTIONS) if (tv.opens(a)) return a;
        return null;
    }

    /** Whether this TV can open a package (it is installed, enabled, and has a screen to open), or an action (the Bluetooth tile). */
    interface Opens { boolean opens(String pkg); }

    /** The mirroring app the tile opens: the first of MIRROR_APPS this TV can open, or null (then there is no tile). */
    static String mirrorApp(Opens tv) {
        for (String p : MIRROR_APPS) if (tv.opens(p)) return p;
        return null;
    }

    /** Mbps for the person: one decimal below 100, whole above; «٫» is the decimal mark (Digits.of turns it into «.» for latin digits) */
    static String mbps(double v) { return S.t("%s ميجابت/ث", number(v)); }

    /** …the number alone: it stands large in the button's disc (R-1365), its unit under the name */
    static String number(double v) {
        if (Double.isNaN(v) || Double.isInfinite(v) || v < 0) v = 0;
        String n = v < 100 ? String.format(Locale.ROOT, "%.1f", v) : String.format(Locale.ROOT, "%.0f", v);
        return n.replace('.', '٫');
    }

    /** a second OK this soon after the first is the same press to the person: it does not stop the test (R-1365) */
    static final long SPEED_HOLD_MS = 2000;

    /** what a failed speed test says (SpeedTest.reason): three different things */
    static String speedFailed(int reason) {
        return reason == SpeedTest.WRONG_CLOCK ? S.t("ساعة التلفزيون غلط") : reason == SpeedTest.OFFLINE ? S.t("ما فيه إنترنت") : S.t("موقع القياس ما رد");
    }

    /** the Wi-Fi's signal as 0..4 bars from its dBm; below -100 is 0, from -55 up is 4 (the system's own five-step scale) */
    static int signalLevel(int rssi) {
        if (rssi <= -100) return 0;
        if (rssi >= -55) return 4;
        return (int) Math.round((rssi + 100) * 4.0 / 45);
    }

    static String signal(int level) {
        switch (Math.max(0, Math.min(4, level))) {
            case 0: return S.t("إشارة ضعيفة جدًا");
            case 1: return S.t("إشارة ضعيفة");
            case 2: return S.t("إشارة متوسطة");
            case 3: return S.t("إشارة جيدة");
            default: return S.t("إشارة ممتازة");
        }
    }

    /** the first line of the network tile: the cable, the Wi-Fi by name, or not connected (the same words as PillText.network) */
    static String network(boolean wired, boolean wifi, String ssid) { return PillText.network(wired, wifi, ssid); }

    /** the second line: the signal when it is Wi-Fi and the TV says it (rssi 0 or more = unknown), else nothing */
    static String networkDetail(boolean wired, boolean wifi, int rssi) {
        if (wired) return S.t("اتصال ثابت");
        if (!wifi) return S.t("افتح إعدادات الشبكة");
        return rssi >= 0 ? S.t("افتح إعدادات الشبكة") : signal(signalLevel(rssi));
    }

    // The values of android.media.AudioDeviceInfo.TYPE_*, so the names can be tested without Android.
    static final int BUILTIN_SPEAKER = 2, WIRED_HEADSET = 3, WIRED_HEADPHONES = 4, LINE_ANALOG = 5, LINE_DIGITAL = 6, BLUETOOTH_SCO = 7,
            BLUETOOTH_A2DP = 8, HDMI = 9, HDMI_ARC = 10, USB_DEVICE = 11, USB_ACCESSORY = 12, USB_HEADSET = 22, HDMI_EARC = 29;

    /** the name of an output the TV reports, or null for one the person would not call an output (telephony, the bus, and the like) */
    static String outputName(int type) {
        switch (type) {
            case BUILTIN_SPEAKER: return S.t("سماعات التلفزيون");
            case WIRED_HEADSET:
            case WIRED_HEADPHONES: return S.t("سماعة بسلك");
            case LINE_ANALOG:
            case LINE_DIGITAL: return S.t("مخرج صوت خارجي");
            case BLUETOOTH_SCO:
            case BLUETOOTH_A2DP: return S.t("بلوتوث");
            case HDMI: return "HDMI";
            case HDMI_ARC:
            case HDMI_EARC: return S.t("مضخم أو ساوند بار");
            case USB_DEVICE:
            case USB_ACCESSORY:
            case USB_HEADSET: return "USB";
            default: return null;
        }
    }

    /** an output that is a device the person connected: when one is there the TV's own speakers are not what the sound goes to */
    private static boolean external(int type) {
        switch (type) {
            case WIRED_HEADSET: case WIRED_HEADPHONES: case LINE_ANALOG: case LINE_DIGITAL: case BLUETOOTH_SCO: case BLUETOOTH_A2DP:
            case HDMI_ARC: case HDMI_EARC: case USB_DEVICE: case USB_ACCESSORY: case USB_HEADSET:
                return true;
            default:
                return false;
        }
    }

    /**
     * One output as the tile says it: its kind, then the product name the device reports («بلوتوث: JBL Flip») when it has a real one.
     * A blank name, or one that only repeats the kind («HDMI», «USB») or is the TV's own model (the speakers report it), is left out. A long
     * name is said alone, and only in whole words (R-837): with its kind before it, it shrank to small letters and still ended in dots.
     */
    static String outputLabel(int type, String product) {
        String kind = outputName(type);
        if (kind == null) return null;
        if (type == BUILTIN_SPEAKER || product == null) return kind;
        String p = product.trim();
        String lower = p.toLowerCase(Locale.ROOT);
        if (p.isEmpty() || lower.equals("hdmi") || lower.equals("usb") || lower.equals("bluetooth") || lower.equals("hdmi arc")
                || lower.equals("hdmi earc") || lower.equals("unknown") || kind.startsWith(p)) return kind;
        if (p.length() > LINE_MAX) { int cut = p.lastIndexOf(' ', LINE_MAX); p = p.substring(0, cut > 0 ? cut : LINE_MAX).trim(); }
        String said = (type == HDMI_ARC || type == HDMI_EARC ? "HDMI ARC" : kind) + ": " + p;   // R-780: a sound bar that says its name needs no word more, and the line fits
        return said.length() <= LINE_MAX ? said : p;
    }
    /** the letters one output may have in the panel's narrow row (two lines of it) */
    private static final int LINE_MAX = 24, LINES_MAX = 37;   // and all of them together

    /**
     * What the tile shows: the outputs the TV reports that have a name, each once, with its product name; the TV's own speakers only
     * when nothing was connected, and a plain HDMI output only when it is all there is. products[i] is the name of types[i] (null, or
     * shorter, when the TV gave none). None = the TV did not say.
     */
    static String outputs(int[] types, String[] products) {
        boolean ext = false;
        for (int t : types) if (external(t)) ext = true;
        java.util.Set<String> seen = new java.util.LinkedHashSet<>(), kinds = new java.util.LinkedHashSet<>();
        for (int i = 0; i < types.length; i++) {
            int t = types[i];
            if (ext && !external(t)) continue;
            if (!ext && t == HDMI && hasSpeaker(types)) continue;
            String n = outputLabel(t, products != null && i < products.length ? products[i] : null);
            if (n != null) { seen.add(n); kinds.add(outputName(t)); }
        }
        if (seen.isEmpty()) return S.t("مو معروف");
        String all = String.join(S.t("، "), seen);
        if (seen.size() == 1 || all.length() <= LINES_MAX) return all;
        String said = "";   // R-837: several with long names: their kinds, as many as the two lines hold
        for (String k : kinds) {
            String next = said.isEmpty() ? k : said + S.t("، ") + k;
            if (next.length() > LINES_MAX) return S.t("%s وغيرها", said);
            said = next;
        }
        return said;
    }

    /** the TV said at least one output that a person would call one */
    static boolean known(int[] types) {
        for (int t : types) if (outputName(t) != null) return true;
        return false;
    }

    private static final int HEARING_AID = 23, BLE_HEADSET = 26, BLE_SPEAKER = 27;

    /** the Bluetooth headphones or speaker the sound can go to now, by the name it reports (whole words), «السماعة» when it has none; null: none is connected */
    static String bluetooth(int[] types, String[] products) {
        for (int i = 0; i < types.length; i++) {
            int t = types[i];
            if (t != BLUETOOTH_SCO && t != BLUETOOTH_A2DP && t != HEARING_AID && t != BLE_HEADSET && t != BLE_SPEAKER) continue;
            String p = products == null || i >= products.length || products[i] == null ? "" : products[i].trim();
            if (p.isEmpty() || p.equalsIgnoreCase("bluetooth") || p.equalsIgnoreCase("unknown")) return S.t("السماعة");
            if (p.length() > LINE_MAX) { int cut = p.lastIndexOf(' ', LINE_MAX); p = p.substring(0, cut > 0 ? cut : LINE_MAX).trim(); }
            return p;
        }
        return null;
    }

    private static boolean hasSpeaker(int[] types) {
        for (int t : types) if (t == BUILTIN_SPEAKER) return true;
        return false;
    }
}
