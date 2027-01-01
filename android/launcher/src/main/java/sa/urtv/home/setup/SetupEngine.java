package sa.urtv.home.setup;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * «إعداد تلفزيوني»: what `optimize/run.sh` does from a computer, done by the TV itself over its own local ADB (see {@link AdbClient}). The same
 * steps, the same lists (SetupLists, generated from optimize/lists), the same ledger of what was turned off (disabled-by-us.txt) and the same
 * journal of the home switch (home-switch.json, the same fields as optimize/home-journal.sh), so the undo follows optimize/restore.sh.
 * Fail closed: an empty or missing answer from the TV is «unknown», never «done» and never «nothing to do»; a list counts only when it ends with
 * its marker. A subset on purpose: the checks, the grants, the safe list, the screensaver and the home switch. Plain Java (the shell, the files
 * and the clock are passed in) so tests/SetupEngineRun.java runs it on a JVM against a fake TV.
 */
final class SetupEngine {
    static final String SELF = "sa.urtv.home", SAVER = "sa.urtv.screensaver", OURS_DREAM = SAVER + "/.ScreenDream", HOME_ACTIVITY = SELF + "/.MainActivity";
    static final String WRAITH = "com.google.android.tungsten.setupwraith";
    /** the person's choice on a Chromecast (optimize/cast.sh): «off» = our home first, the wizard may go; anything else = casting kept */
    static final String CAST_CHOICE = "cast.txt";
    static final String LAUNCHERX = "com.google.android.apps.tv.launcherx", LAUNCHERX_HOME = LAUNCHERX + "/.home.HomeActivity";
    static final String TVLAUNCHER = "com.google.android.tvlauncher", TVLAUNCHER_HOME = TVLAUNCHER + "/.MainActivity";
    static final String NOTIFICATION_LISTENER = LAUNCHERX + "/.coreservices.notificationlistener.TvNotificationListenerService";
    static final String RESOLVE_HOME = "cmd package resolve-activity --brief -c android.intent.category.HOME -a android.intent.action.MAIN";
    static final String ROLE_HOLDERS = "cmd role get-role-holders --user 0 android.app.role.HOME 2> /dev/null";
    static final Pattern PKG = Pattern.compile("[A-Za-z0-9_.]+");
    static final Pattern COMPONENT = Pattern.compile("[A-Za-z0-9_.]+/[A-Za-z0-9_.$]+");
    /** R-1002: the page is kept whole on Chrome 58, what the first Android 8 brings (tests/old_webview.test.mjs; seen on fake TVs with 58, 61 and 66), and SaverNet stands behind it. Until 4.4 this was 80; optimize/precheck.py says the same number */
    static final int MIN_WEBVIEW = 58, SAFETY_SECONDS = 300;
    /** install.sh's wifi-ask.txt: the person was asked once to forget the Wi-Fi and join it again («wifi-changed» added when the safe order saw it change). */
    static final String WIFI_ASK = "wifi-ask.txt";

    /** Runs one command in the TV's shell (an {@link AdbClient} on the TV, a fake in the tests). */
    interface Shell { AdbClient.Result run(String command) throws IOException; }
    /** Small text files: the ledger and the journals (files in the app's private folder on the TV). */
    interface Store {
        String get(String name);
        void put(String name, String text) throws IOException;
        /** 4.4: one at a time, also between our two processes (HomeLock): «state» around a change of HomeTrust, «home» around every command that gives Home to anybody. null: not got in time */
        default java.io.Closeable lock(String name, long ms) { return () -> { }; }
        /** the time since the TV started, the same in every process */
        default long clock() { return 0; }
        /** the file goes; also on a full disk, where nothing can be written (R-626) */
        default void drop(String name) { try { put(name, ""); } catch (IOException ignored) { } }
        /** the state as it counts at this moment (a trial past its time is a failed one) */
        default HomeTrust trust() { return HomeTrust.read(get(HomeTrust.DEBT), get(HomeTrust.FILE), HomeTrust.of(HomeTrust.State.SAFE)); }
    }
    /** One line for the screen (never a name of a network, a serial or an address). */
    interface Out { void line(String text); }
    /**
     * The in-app safety switch: after the given seconds the stock home is put back unless it was disarmed. arm returns false when no alarm could
     * be set (then the home switch does not start); exact says whether it will fire on time (Android 12 and newer need a permission for that).
     */
    interface Deadman { boolean arm(int seconds); void disarm(); boolean exact(); }
    interface Sleeper { void sleep(int ms) throws IOException; }

    enum Status { DONE, SKIPPED, FAILED }

    static final class Result {
        final Status status;
        final String message;
        Result(Status status, String message) { this.status = status; this.message = message; }
        @Override public String toString() { return status + ": " + message; }
    }

    private final Shell sh;
    private final Store store;
    private final Out out;
    private final Deadman deadman;
    private final Sleeper sleeper;
    private final String stamp;
    private int sdk = 0;
    /** how long a command that was cut may still land on the TV (HomeSwitch) */
    int landsMs = HomeSwitch.LANDS_MS;

    SetupEngine(Shell sh, Store store, Out out, Deadman deadman, Sleeper sleeper, String stamp) {
        this.sh = sh; this.store = store; this.out = out; this.deadman = deadman; this.sleeper = sleeper; this.stamp = stamp;
        homes = new HomeSwitch(this, store);
    }

    /** One value for the TV's shell, in single quotes: a `$Inner` in a component name must not be expanded there. Never called with an apostrophe in it. */
    static String q(String v) {
        if (v.indexOf('\'') >= 0 || v.indexOf('\n') >= 0) throw new IllegalArgumentException("not a value the shell gets");
        return "'" + v + "'";
    }

    // ---- parsing (pure) -------------------------------------------------------------------------------------------------------------

    /** The packages of a `pm list packages` answer; null when it does not end with its marker (the TV did not say) or has no «android» in it. */
    static Set<String> packagesOf(String text) {
        if (text == null) return null;
        String[] lines = text.replace("\r", "").split("\n");
        int last = lines.length - 1;
        while (last >= 0 && lines[last].trim().isEmpty()) last--;
        if (last < 0 || !lines[last].trim().equals("END_OF_LIST")) return null;
        Set<String> out = new LinkedHashSet<>();
        for (int i = 0; i < last; i++) {
            String l = lines[i].trim();
            if (l.startsWith("package:")) out.add(l.substring("package:".length()).trim());
        }
        return out;
    }

    /** The safe list without anything in the never-turn-off lists (keep.txt, core.txt) and without anything that is not a package name. */
    static List<String> filterSafe(String[] safe) {
        List<String> out = new ArrayList<>();
        for (String p : safe) {
            if (!PKG.matcher(p).matches() || contains(SetupLists.KEEP, p)) continue;
            boolean core = false;
            for (String re : SetupLists.CORE) if (p.matches(re)) { core = true; break; }
            if (!core && !CommunityMatch.input(p) && !out.contains(p)) out.add(p);
        }
        return out;
    }

    private static boolean contains(String[] a, String x) {
        for (String s : a) if (s.equals(x)) return true;
        return false;
    }

    /** Lines of text as a trimmed, de-duplicated list of package names (anything else on a line is dropped). */
    static List<String> ledgerNames(String text) {
        List<String> out = new ArrayList<>();
        if (text == null) return out;
        for (String l : text.replace("\r", "").split("\n")) {
            l = l.trim();
            if (PKG.matcher(l).matches() && !out.contains(l)) out.add(l);
        }
        return out;
    }

    /** everything our setup turned off: its own list, and the community list's record */
    static List<String> turnedOff(Store store) {
        List<String> all = ledgerNames(store.get("disabled-by-us.txt"));
        for (String p : ledgerNames(store.get("community-applied.txt"))) if (!all.contains(p)) all.add(p);
        return all;
    }

    /**
     * 4.3.5: the setup report's «WebView:» line: the package and its version as `dumpsys webviewupdate` names them («com.android.webview 66.0.3359.158»),
     * or «none» when the TV says it has none, «?» when it does not say. Only package-name and version characters are kept.
     */
    static String webviewLine(String dump) {
        if (dump == null || dump.trim().isEmpty()) return "?";
        Matcher m = Pattern.compile("Current WebView package \\(name, version\\): \\(([\\w.]+), ([\\w.\\-]+)\\)").matcher(dump);
        if (m.find()) return m.group(1) + " " + m.group(2);
        return dump.contains("Current WebView package: null") || dump.toLowerCase(java.util.Locale.ROOT).contains("no webview") ? "none" : "?";
    }

    /** The WebView major version from `dumpsys webviewupdate`, or -1 when the TV does not say. */
    static int webviewMajor(String dump) {
        if (dump == null) return -1;
        Matcher m = Pattern.compile("Current WebView package \\(name, version\\): \\(([\\w.]+), (\\d+)[\\w.\\-]*\\)").matcher(dump);
        return m.find() ? Integer.parseInt(m.group(2)) : -1;
    }

    // ---- the TV's answers -----------------------------------------------------------------------------------------------------------

    private String text(String command) throws IOException { return sh.run(command).output.replace("\r", ""); }

    /** `pm list packages …` with an end marker; null (the TV did not say) when the marker is missing or «android» is not in it. */
    Set<String> packages(String command) throws IOException {
        Set<String> p = packagesOf(text(command + "; echo END_OF_LIST"));
        if (p == null) return null;
        return command.equals("pm list packages -d") || p.contains("android") ? p : null;   // the full list must hold the android package itself
    }

    private String lastLine(String text) {
        String last = "";
        for (String l : text.replace("\r", "").split("\n")) if (!l.trim().isEmpty()) last = l.trim();
        return last;
    }

    /** What Home resolves to now («pkg/.Activity»), or «» when the TV said nothing. */
    String resolveHome() throws IOException { return lastLine(text(RESOLVE_HOME)); }

    String roleHolder() throws IOException {
        String l = text(ROLE_HOLDERS).trim().split("\n")[0].trim();
        return PKG.matcher(l).matches() ? l : "";
    }

    static final String ROLES = "dumpsys role 2> /dev/null | grep -A 4 'name=android.app.role.HOME'";

    /** who holds the HOME role now, on Android 10 to 13 too: only 14 knows the command above (four fake TVs, R-611); "" when the TV does not say */
    String roleNow() throws IOException {
        String h = roleHolder();
        if (!h.isEmpty()) return h;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("holders=([A-Za-z0-9_.]+)").matcher(text(ROLES).split("\\}", 2)[0]);   // the first block only: with no holder the next role, or another profile's, is not Home's
        return m.find() ? m.group(1) : "";
    }

    /** A value of `settings get`: null when the TV said nothing; the word «null» means «not set». */
    private String setting(String ns, String key) throws IOException {
        String t = lastLine(text("settings get " + ns + " " + key));
        return t.isEmpty() ? null : t;
    }

    private Result done(String m) { out.line(m); return new Result(Status.DONE, m); }
    private Result skipped(String m) { out.line(m); return new Result(Status.SKIPPED, m); }
    private Result failed(String m) { out.line(m); return new Result(Status.FAILED, m); }

    // ---- 1. the checks --------------------------------------------------------------------------------------------------------------

    /** the TV's Android version; asked when it is not known yet: a run that goes on after a restart, and the undo, do not start with the checks (4.4, R-608) */
    private int sdk() throws IOException {
        if (sdk == 0) {
            String t = lastLine(text("getprop ro.build.version.sdk")).replaceAll("[^0-9]", "");
            sdk = t.isEmpty() ? 0 : Integer.parseInt(t);
        }
        return sdk;
    }

    /** a box that runs the phones' Android (R-703) */
    static final String NOT_A_TV = "هذا الجهاز يشتغل بنظام الجوالات مو نظام التلفزيونات، فما غيّرنا فيه شي. تقدر تختار تلفزيونك من إعدادات الشاشة الرئيسية.";

    Result precheck() throws IOException {
        sdk = 0;
        sdk();
        String features = text("pm list features");
        if (!features.contains("feature:")) return failed("ما قال لنا التلفزيون وش هو، فما غيّرنا شي. انتظر دقيقة وجرّب مرة ثانية.");
        if (!features.contains("feature:android.software.leanback")) return failed(NOT_A_TV);
        Set<String> pk = packages("pm list packages");
        if (pk == null) return failed("ما قال لنا التلفزيون وش تطبيقاته، فما غيّرنا شي. جرّب مرة ثانية.");
        return done("التلفزيون جاهز: أندرويد تلفزيون، ويجاوب.");
    }

    // ---- 2. the grants (optimize/install.sh) ----------------------------------------------------------------------------------------

    /** allow, ignore, deny, default or foreground from an `appops get` answer; «» when the TV said nothing usable. */
    static String modeOf(String text) {
        if (text == null) return "";
        Matcher m = Pattern.compile("[A-Z_]+: *(allow|ignore|deny|default|foreground)").matcher(text);
        if (m.find()) return m.group(1);
        return text.contains("No operations") ? "default" : "";
    }

    Result grants() throws IOException {
        List<String> bad = new ArrayList<>();
        if (sh.run("pm grant " + SELF + " android.permission.ACCESS_FINE_LOCATION").code != 0) bad.add("الموقع");
        if (sdk() >= 31) {
            // exact alarms for the adhan; the mode it had is kept once, so the undo gives back that and nothing else
            String was = modeOf(text("appops get " + SELF + " SCHEDULE_EXACT_ALARM"));
            if (!was.equals("allow")) {
                String saved = store.get("exact-alarm-appop.txt");
                if ((saved == null || saved.trim().isEmpty()) && !was.isEmpty()) store.put("exact-alarm-appop.txt", was + "\n");
                sh.run("appops set " + SELF + " SCHEDULE_EXACT_ALARM allow");
                if (!modeOf(text("appops get " + SELF + " SCHEDULE_EXACT_ALARM")).equals("allow")) bad.add("المنبّهات الدقيقة");
            }
        }
        // «install unknown apps» for the TV's own update: the mode it had is kept once, and only Android's own default is replaced
        String saved = store.get("install-appop.txt");
        if (sdk() == KILLS) return grantsSaid(bad);   // asked at the first update there, by Android itself
        if (saved == null || saved.trim().isEmpty()) {
            String mode = modeOf(text("appops get " + SELF + " REQUEST_INSTALL_PACKAGES"));
            if (!mode.isEmpty()) { store.put("install-appop.txt", mode + "\n"); saved = mode; }
        }
        if (saved != null && saved.trim().equals("default")) {
            sh.run("appops set " + SELF + " REQUEST_INSTALL_PACKAGES allow");
            if (!modeOf(text("appops get " + SELF + " REQUEST_INSTALL_PACKAGES")).equals("allow")) bad.add("تثبيت التحديثات");
        }
        return grantsSaid(bad);
    }
    /** 4.4 (R-608): Android 11 alone kills an app the moment this permission of it changes («REQUEST_INSTALL_PACKAGES changed»): the setup ended there, in its middle, and so did the undo */
    static final int KILLS = 30;
    private Result grantsSaid(List<String> bad) {
        if (!bad.isEmpty()) return failed("لم يقبل التلفزيون بعض الأذونات (" + String.join("، ", bad) + "). الإعداد يمشي عادي، بس ممكن هالميزات ما تشتغل.");
        return done("أعطينا تلفزيونك الأذونات اللازمة.");
    }

    // ---- 3. the safe list (optimize/disable.sh) -------------------------------------------------------------------------------------

    /**
     * 4.4 (the owner, 23 Dec 2026: the extra apps have to go on every TV): on a firmware we have not tested only inside the remote's trial (SetupRunner.clearApps): the remote is asked
     * again after it, and a trial that does not pass turns every one of them on again (rescueBack). Outside a trial nobody would ask the remote, so nothing goes off there.
     */
    Result debloat() throws IOException {
        List<String> pkgs = filterSafe(SetupLists.SAFE);
        Set<String> installed = packages("pm list packages"), wasOff = packages("pm list packages -d");
        if (installed == null || wasOff == null) {
            return failed("لم يقل التلفزيون أي التطبيقات عنده وأيها موقوف أصلاً، فما أوقفنا شيئاً (ما نقدر نرجعها بدقة). جرّب مرة ثانية.");
        }
        healKept(wasOff);
        if (ClearGuard.trial(trust()).isEmpty() && !testedFirmware()) return done(HomeKeep.NOT_TESTED);   // done, not «left»: there is nothing for the person to go back to
        Set<String> came = SetupPrep.section(store.get(SetupPrep.BACKUP), "disabled packages");   // off when the TV came to us and on now: somebody wanted it on, and the ledger would not name it (ledgerText)
        pkgs.removeAll(came);
        List<String> intended = new ArrayList<>();
        for (String p : pkgs) if (installed.contains(p) && !wasOff.contains(p)) intended.add(p);
        if (!intended.isEmpty()) {   // disable.sh's handler guard (4.4): what opens the TV's Settings, channels or inputs stays on
            Set<String> h = InputGuard.handlers(text(InputGuard.HANDLERS));
            if (h == null) return failed(InputGuard.HANDLERS_SAID);
            List<String> held = new ArrayList<>();
            for (String p : intended) if (h.contains(p)) held.add(p);
            if (!held.isEmpty()) {
                out.line(InputGuard.HANDLERS_LEFT + String.join(" ", held));
                pkgs = InputGuard.without(pkgs, new LinkedHashSet<>(held));
                intended = InputGuard.without(intended, new LinkedHashSet<>(held));
            }
        }
        if (!intended.isEmpty()) {   // disable.sh's input guard: what the TV says drives an HDMI input or is a keyboard stays on
            InputGuard.Answer a = InputGuard.parse(text(InputGuard.command(intended)));
            if (a == null) return failed("لم يقل التلفزيون أي التطبيقات تشغّل مداخل HDMI أو لوحة المفاتيح، فما أوقفنا شيئاً. جرّب مرة ثانية.");
            if (a.hung) return failed("التلفزيون أوقف تقارير النظام (hung system process)، فما عرفنا أي التطبيقات تشغّل مداخل HDMI، وما أوقفنا شيئاً. أعد تشغيل التلفزيون ثم جرّب مرة ثانية.");
            if (!a.left().isEmpty()) {
                out.line("تركنا شغّالاً ما يشغّل مداخل التلفزيون (HDMI، الموالف) أو لوحة المفاتيح: " + String.join(" ", a.left()));
                pkgs = InputGuard.without(pkgs, a.left());
                intended = InputGuard.without(intended, a.left());
            }
        }
        List<String> prev = ledgerNames(store.get("disabled-by-us.txt"));
        String trial = ClearGuard.trial(trust());
        if (!trial.isEmpty()) {
            pkgs = intended;
            if (!intended.isEmpty() && !ClearGuard.set(sh, trial, ClearGuard.SAFE, intended)) return failed(ClearGuard.NOT_SET);
        }
        remember(prev, intended);    // written BEFORE the commands: a run that dies half way is still undone by the undo
        if (!ClearGuard.off(sh, store, pkgs, intended)) return failed(ClearGuard.OVER);
        Set<String> nowOff = packages("pm list packages -d");
        if (nowOff == null) return failed("أوقفنا التطبيقات لكن التلفزيون لم يؤكد القائمة. زر التراجع يرجعها كلها بأمان.");
        List<String> confirmed = new ArrayList<>();
        for (String p : intended) if (nowOff.contains(p)) confirmed.add(p);
        remember(prev, confirmed);   // the ledger holds what the TV says is off now
        return done("أوقفنا " + confirmed.size() + " تطبيقاً من القائمة الآمنة" + (intended.size() > confirmed.size() ? " (" + (intended.size() - confirmed.size()) + " رفض التلفزيون إيقافها)." : "."));
    }

    /**
     * 4.4 (report row 765, R-362): a package an earlier setup turned off (it is in the ledger) and that the protected list now names (com.tcl.partnercustomizer: a TCL
     * OTT box on Android 8 lost its remote after the setup) is turned back on and leaves the ledger. Only what the ledger holds, and only what is off now: nothing the
     * maker or the person had off is touched. The step does nothing when the ledger is empty or the TV said nothing.
     */
    private void healKept(Set<String> wasOff) throws IOException {
        List<String> prev = ledgerNames(store.get("disabled-by-us.txt"));
        List<String> back = healed(prev, wasOff);
        if (back.isEmpty()) return;
        for (String p : back) sh.run("pm enable --user 0 " + p);
        Set<String> still = packages("pm list packages -d");
        if (still == null) return;   // the TV did not say: the ledger keeps them, «تراجع» still knows them (F142)
        back.removeAll(still);
        if (back.isEmpty()) return;
        List<String> rest = new ArrayList<>(prev);
        rest.removeAll(back);
        store.put("disabled-by-us.txt", ledgerText(rest, new ArrayList<String>(), store.get(SetupPrep.BACKUP)));
        out.line("رجّعنا شغّالاً ما كنا أوقفناه قبل من تطبيقات يحتاجها التلفزيون: " + String.join(" ", back));
    }

    /** Named, not «everything protected»: the factory step turns the stock home off on purpose and writes it in the ledger (it is protected too). */
    static final String[] HEAL = {"com.tcl.partnercustomizer",
        // 4.4 (a TCL on Android 12: the Assistant and the accounts page showed errors after the setup): accounts, sign-in, sync and the Assistant
        "com.google.android.partnersetup", "com.google.android.syncadapters.calendar", "com.google.android.syncadapters.contacts",
        "com.google.android.sss.authbridge", "com.google.android.backuptransport", "com.tcl.usercenter", "com.tcl.assistant",
        // 4.4 (T3): the remote or a key of it, standby, the Wi-Fi and picture pages broke without these on some TVs
        "com.google.android.tvrecommendations", "com.google.android.apps.tv.dreamx", "com.mitv.overseaservice", "com.xiaomi.tvqs.overseas.y24", "com.xiaomi.mitv.smartpanel", "com.tianci.user", "com.tianci.ipc", "com.sony.dtv.sensingfusionservice", "com.sony.dtv.customersupport", "com.mediatek.backgrounddetection"};

    /** The ledger's names that were turned off by mistake (HEAL) and are off now. */
    static List<String> healed(List<String> ledger, Set<String> off) {
        List<String> back = new ArrayList<>();
        for (String p : ledger) if (contains(HEAL, p) && contains(SetupLists.KEEP, p) && off.contains(p) && !back.contains(p)) back.add(p);
        // 4.3.8 (reports 858, 859): the connectivity path (core.txt's pattern) that a setup before 4.3.7 turned off
        for (String p : ledger) if (p.matches("(.*(wifi|connectivity|captiveportal|networkrecommendation|networkscor|carrierconfig).*|com\\.mediatek\\.network)") && off.contains(p) && !back.contains(p)) back.add(p);
        return back;
    }

    /** What debloat would turn off on this TV now (installed, not off already): the start screen's count. Null when the TV did not say. */
    List<String> safeToTurnOff() throws IOException {
        Set<String> installed = packages("pm list packages"), wasOff = packages("pm list packages -d");
        if (installed == null || wasOff == null) return null;
        List<String> out = new ArrayList<>();
        for (String p : filterSafe(SetupLists.SAFE)) if (installed.contains(p) && !wasOff.contains(p)) out.add(p);
        return out;
    }

    private void remember(List<String> prev, List<String> add) throws IOException {
        store.put("disabled-by-us.txt", ledgerText(prev, add, store.get(SetupPrep.BACKUP)));
    }

    /**
     * 4.4 (reports, cause 10): the ledger never names a package that was already off when the TV came to us (the backup's «disabled packages», taken
     * once, before anything was changed): the undo must not turn on what the maker had off, and the report must not call it ours. The earlier
     * ledger's names and the new ones, in order, once each, without those.
     */
    static String ledgerText(List<String> prev, List<String> add, String backup) {
        Set<String> before = SetupPrep.section(backup, "disabled packages");
        List<String> all = new ArrayList<>();
        for (List<String> l : java.util.Arrays.asList(prev, add)) for (String p : l) if (!all.contains(p) && !before.contains(p)) all.add(p);
        StringBuilder b = new StringBuilder();
        for (String p : all) b.append(p).append('\n');
        return b.toString();
    }

    // ---- 4. the screensaver (optimize/install.sh saver) -----------------------------------------------------------------------------

    /** the reason asks the person to update the WebView; a TV that did not say its version needs no update that we know of */
    static boolean asksWebView(String reason) { return reason != null && reason.contains("حدّث Android System WebView"); }

    Result screensaver() throws IOException {
        Set<String> pk = packages("pm list packages");
        if (pk == null) return failed("لم يقل التلفزيون قائمة تطبيقاته، فما غيّرنا شاشة التوقف.");
        if (!pk.contains(SAVER)) return skipped("شاشة التوقف غير مثبّتة بعد: تأكد أن التلفزيون متصل بالإنترنت ثم أعد الإعداد. ما غيّرنا شيئاً.");
        int web = webviewMajor(text("dumpsys webviewupdate"));
        if (web < 0) return skipped("لم يقل التلفزيون نسخة WebView، فتركنا شاشة التوقف كما هي (النسخة القديمة لا تشغّلها). جرّب مرة ثانية.");
        if (web < MIN_WEBVIEW) return skipped("نسخة WebView في التلفزيون قديمة (" + web + ") وشاشة التوقف تحتاج " + MIN_WEBVIEW + " أو أحدث. حدّث Android System WebView من متجر Play ثم أعد الإعداد.");
        // what the TV had, once, before anything is changed (null = it was never set)
        String savedBefore = store.get("screensaver-before.txt");
        if (savedBefore == null || savedBefore.trim().isEmpty()) {
            String comps = setting("secure", "screensaver_components"), enabled = setting("secure", "screensaver_enabled"), def = setting("secure", "screensaver_default_component");
            if (comps == null || enabled == null || def == null) return failed("لم يقل التلفزيون إعداد شاشة التوقف الحالي، فما غيّرناه. جرّب مرة ثانية.");
            store.put("screensaver-before.txt", comps + "\n" + enabled + "\n" + def + "\n");
        }
        sh.run("settings put secure screensaver_enabled 1");
        sh.run("settings put secure screensaver_components " + q(OURS_DREAM));
        sh.run("settings put secure screensaver_default_component " + q(OURS_DREAM));
        String got = setting("secure", "screensaver_components");
        if (got == null || !got.contains(SAVER + "/")) return failed("التلفزيون لم يقبل شاشة التوقف؛ اخترها من إعدادات التلفزيون (شاشة التوقف). زر التراجع يرجع ما كان.");
        store.put("saver-owned.txt", "1");   // 4.4 (R-475, SaverKeep.OWNED; written here as a name: the engine also runs on a plain JVM): our own hand-off: the keeper may put ours back if the TV resets it
        return done("فعّلنا شاشة التوقف.");
    }

    // ---- 5. the home switch (optimize/install.sh switch_home) -----------------------------------------------------------------------

    /** The journal's fields, read the way optimize/home-journal.sh reads them. */
    String journal(String key) {
        String j = store.get("home-switch.json");
        if (j == null) return "";
        Matcher m = Pattern.compile("^  \"" + Pattern.quote(key) + "\": \"(.*)\",?$", Pattern.MULTILINE).matcher(j);
        return m.find() ? m.group(1) : "";
    }

    private void journalWrite(String state, String stock, String holder, String wizard, String stockBefore, String safety) throws IOException {
        store.put("home-switch.json", "{\n  \"nonce\": \"" + "app" + "\",\n  \"state\": \"" + state + "\",\n  \"stock\": \"" + stock + "\",\n  \"role_holder_before\": \""
            + holder + "\",\n  \"wizard_before\": \"" + wizard + "\",\n  \"stock_before\": \"" + stockBefore + "\",\n  \"safety_switch\": \"" + safety + "\",\n  \"written\": \"" + stamp
            + "\",\n  \"step\": \"armed\"\n}\n");
    }

    /**
     * home-journal.sh's jstep: the step of the switch that is about to act, written BEFORE it acts (armed, wizard_off, wifi_check, home_start, stock_off,
     * switch, verify), so after a cut the journal says how far the switch got. A journal without the field (an older one) is left as it is.
     */
    void journalStep(String step) throws IOException {
        String j = store.get("home-switch.json");
        if (j != null && j.contains("  \"step\": \"")) store.put("home-switch.json", j.replaceAll("(?m)^  \"step\": \"[^\"]*\"", "  \"step\": \"" + step + "\""));
    }

    /** R-560: this TV is in optimize/lists/home-keep.txt (HomeKeep): the home switch and the factory step both ask */
    boolean keepsOwnHome() throws IOException { return HomeKeep.listed(SetupLists.HOME_KEEP, HomeKeep.props(text(HomeKeep.PROPS)), packages("pm list packages")); }

    /** 4.4: this firmware was tested with TV apps turned off (optimize/lists/tested-tvs.txt); on any other TV the maker's home stays on and a community list turns off only what UAD-ng recommends (SetupRunner.clearApps): without adb nobody could turn it on again */
    boolean testedFirmware() throws IOException { return HomeKeep.listed(HomeKeep.tested, HomeKeep.props(text(HomeKeep.PROPS)), null); }

    /** 4.4: may our home be this TV's home (HomeTrust); every step that takes or keeps Home asks it first */
    HomeTrust trust() { return store.trust(); }

    /** the trial this engine switches for; "" outside a trial */
    private String trialId = "";
    /** who holds Home changes only there */
    private final HomeSwitch homes;
    private HomeSwitch.Seen seen(String home) { return new HomeSwitch.Seen(trust(), home); }
    AdbClient.Result run(String command) throws IOException { return sh.run(command); }
    void sleep(int ms) throws IOException { sleeper.sleep(ms); }

    /** Home is given to ours, on what the caller saw. STOPPED: ours may not be the home (any more), or somebody chose another; what was sent already is given back where ours may not stay */
    private HomeSwitch.Give giveUs(HomeSwitch.Seen s) throws IOException {
        if (!(trialId.isEmpty() ? s.trust.mayTake() : s.trust.live(trialId))) return HomeSwitch.Give.STOPPED;
        HomeSwitch.Give g = homes.give(s, sdk() > 0 && sdk() < 29);
        if (g == HomeSwitch.Give.CUT || g == HomeSwitch.Give.STOPPED && !KEEP_STOCK_ON) { rescueBack(seen("")); return HomeSwitch.Give.STOPPED; }   // (the old switch has the stock home off by now)
        return g;
    }

    /** HomeSwitch.back read it back: the switch is over, and nobody wants ours as the home. An open debt keeps its alarm until it is paid */
    void restored() throws IOException {
        if (!trust().owed()) deadman.disarm();
        clearDeadline();
        journalState("restored");
        clearFile(HOME_WANTED);
    }

    /** R-1471: Home is with the TV's own home, not seen yet: ours is not brought back over it; the deadline and the journal stay */
    void unwanted() throws IOException { clearFile(HOME_WANTED); }

    private Result stopped() { return failed("توقف تبديل الشاشة الرئيسية، والشاشة الأصلية للتلفزيون هي اللي تبقى."); }

    static final String NEEDS_TRIAL = "الشاشة الأصلية بقيت كما هي: تلفزيونك ما يصير الشاشة الرئيسية إلا بعد تجربة الريموت. افتحه من أيقونته في صف التطبيقات.";

    private void journalState(String state) throws IOException {
        String j = store.get("home-switch.json");
        if (j != null) store.put("home-switch.json", j.replaceAll("(?m)^  \"state\": \".*\",", "  \"state\": \"" + state + "\","));
    }

    /**
     * 4.3 A3, install.sh's «another maker's own home»: on a TV without Google's homes (a CVTE board's com.cvte.tv.launcher, a MediaTek set's own)
     * the stock home is the one app that answers Home besides ours, the setup wizard, the settings apps, a bare FallbackHome and Android's core,
     * and only when it is installed. Two or none: null (the switch is not made, as before). Never a guessed name.
     */
    String otherHome(Set<String> installed) throws IOException {
        return otherHome(text("cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME 2> /dev/null"), installed);
    }

    /** a home a person can use: not ours, the setup wizard, the settings apps, a bare FallbackHome or Android's core (its chooser) */
    static boolean realHome(String s) {
        if (!COMPONENT.matcher(s).matches()) return false;
        String pkg = s.substring(0, s.indexOf('/'));
        if (pkg.startsWith("sa.urtv.") || pkg.equals(WRAITH)) return false;
        for (String n : RescueHome.NOT_A_STOCK_HOME) if (n.equals(pkg)) return false;   // the settings apps, and Android's first-run helpers (R-764; here since R-1035: one of them was taken for the TV's own home)
        if (s.matches(".*/([A-Za-z0-9_.]*\\.)?FallbackHome")) return false;
        for (String c : SetupLists.CORE) if (pkg.matches(c)) return false;
        return true;
    }

    /**
     * The TV's own home as a component; null when not known. 4.4 (R-615): many a cheap TV has Google's home in it, off or never used, and its maker's own home answers Home (and
     * drives the remote): that one is the TV's. A home the person installed is not, as long as Google's is on.
     */
    String ownHome(Set<String> pk, String res) throws IOException {
        String g = pk.contains(LAUNCHERX) ? LAUNCHERX_HOME : pk.contains(TVLAUNCHER) ? TVLAUNCHER_HOME : null;
        if (g == null) return otherHome(pk);
        String gp = g.substring(0, g.indexOf('/') + 1), gPkg = gp.substring(0, gp.length() - 1), was = journal("stock");
        Set<String> off = packages("pm list packages -d");
        boolean makerOff = off != null && off.contains(gPkg) && !turnedOff(store).contains(gPkg) && !(was.startsWith(gp) && "enabled".equals(journal("stock_before")));   // off, and not by us
        if (realHome(res) && !res.startsWith(gp)) {
            if (makerOff) return res;
            Set<String> own = res.startsWith(TVLAUNCHER + "/") ? null : packages("pm list packages -s");
            if (own != null && own.contains(res.substring(0, res.indexOf('/')))) return res;
        }
        if (res.startsWith(SELF + "/") && COMPONENT.matcher(was).matches() && realHome(was) && !neverUsed(was, off) && pk.contains(was.substring(0, was.indexOf('/')))) return was;   // ours holds Home: what an earlier switch wrote down
        if (makerOff) {   // R-620: ours was chosen by hand or by a computer, so nothing is written down: the home that still answers, never the one its maker turned off
            String all = text(RescueHome.HOMES), other = otherHome(all, pk);
            if (other != null) return other;
            if (g.equals(LAUNCHERX_HOME) && pk.contains(TVLAUNCHER) && !off.contains(TVLAUNCHER) && all != null && all.contains(TVLAUNCHER + "/")) return TVLAUNCHER_HOME;
            // none answers: an earlier setup from a computer turned Google's off (R-1035), and the TV has no other home to give back
        }
        return g;
    }

    /** R-622: 4.3.8 wrote Google's home down as the TV's own also where it was off and the maker's was in use: such a one, off before us and still off, not by us, is not the TV's own */
    private boolean neverUsed(String stock, Set<String> off) {
        if (!(stock.startsWith(LAUNCHERX + "/") || stock.startsWith(TVLAUNCHER + "/")) || !"disabled".equals(journal("stock_before"))) return false;
        String pkg = stock.substring(0, stock.indexOf('/'));
        return off != null && off.contains(pkg) && !turnedOff(store).contains(pkg);
    }

    static String otherHome(String query, Set<String> installed) {
        Set<String> cand = new java.util.TreeSet<>();
        for (String l : (query == null ? "" : query).split("\n")) {
            String s = l.trim();
            if (realHome(s)) cand.add(s);
        }
        if (cand.size() != 1) return null;
        String only = cand.iterator().next();
        return installed != null && installed.contains(only.substring(0, only.indexOf('/'))) ? only : null;
    }

    private boolean wraithAnswersHome() throws IOException {
        return text("cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME 2> /dev/null").contains("setupwraith");
    }

    /**
     * install.sh's wraith_casts: on a Chromecast with Google TV (and the Google TV Streamer) the cast receiver reads its device credentials from a
     * provider inside the setup wizard (…castinfo.CastInfoProvider); with the wizard off, casting from a phone and the Google Home remote say «untrusted
     * device» after the next restart (a user report on 4.1). Told by that provider, never by the model name. The wizard is then never turned off here,
     * unless the person chose our home first («cast.txt» = off, optimize/dock.sh cast off).
     */
    boolean castKeepsWizard() throws IOException {
        String c = store.get(CAST_CHOICE);
        if (c != null && c.trim().equals("off")) return false;
        return castDevice(text("getprop ro.product.manufacturer; getprop ro.product.device; dumpsys package " + WRAITH + " 2> /dev/null | grep -m 1 castinfo.CastInfoProvider"));
    }

    /**
     * install.sh's cast_device: the provider AND a Google-made device (ro.product.manufacturer «Google», or the codename sabrina, boreal or
     * kirkwood). Other makers' Google TV builds share the wizard and its provider (a TCL G07 has it, tester 4.2): there the wizard goes as before.
     */
    static boolean castDevice(String answer) {
        if (answer == null || !answer.contains("castinfo.CastInfoProvider")) return false;
        String[] l = answer.replace("\r", "").split("\n", -1);
        String maker = l.length > 0 ? l[0].trim().toLowerCase(java.util.Locale.ROOT) : "", device = l.length > 1 ? l[1].trim().toLowerCase(java.util.Locale.ROOT) : "";
        return maker.equals("google") || device.equals("sabrina") || device.equals("boreal") || device.equals("kirkwood");
    }

    /** owned: a saved network belongs to the setup wizard · other: none does · unknown: the TV did not say. */
    private String wifiOwner() throws IOException {
        int[] o = wifiOwners();
        return o[1] == 0 ? "unknown" : o[0] > 0 ? "owned" : "other";
    }

    /**
     * 4.3 A3: how many of the saved networks the setup wizard owns, and how many saved networks say an owner at all: {owned, all}. A TV can hold
     * several networks saved during its first-run wizard (a neighbour's, the shop's): each of them keeps the wizard, so the person is told to
     * forget ALL of them, not only the one in use. No network name is read or kept.
     */
    int[] wifiOwners() throws IOException { return owners(text("dumpsys wifi")); }

    static int[] owners(String dump) {
        Matcher m = Pattern.compile("cname=([^\\s]*)").matcher(dump == null ? "" : dump);
        int owned = 0, all = 0;
        while (m.find()) { all++; if (m.group(1).contains("setupwraith")) owned++; }
        return new int[] {owned, all};
    }

    /** The line said with the Wi-Fi ask (4.3 A3): the count, and «forget them all» (Western digits: the screen writes them in the person's). */
    static String ownersLine(int owned, int all) {
        String n = owned > 1 ? owned + " من " + all + " شبكات واي فاي محفوظة" : all > 1 ? "شبكة من " + all + " شبكات واي فاي محفوظة" : "شبكة الواي فاي المحفوظة";
        return n + " باسم وسيط الإعداد. انسَ كل الشبكات المحفوظة في إعدادات التلفزيون ← الشبكة (كلها، لا الشبكة الحالية فقط)، ثم اتصل بشبكتك من جديد بكلمة المرور.";
    }

    /**
     * install.sh's wifi_state: the TV's Wi-Fi, read only, as «<connected> <saved>» (connected yes|no|unknown; saved: how many networks are saved, or
     * unknown). No network name is kept or said. Null when the TV did not answer (no end marker).
     */
    String wifiState() throws IOException {
        String o = text("cmd wifi status 2> /dev/null; echo W_END; cmd wifi list-networks 2> /dev/null; echo L_END");
        List<String> lines = new ArrayList<>();
        for (String l : o.split("\n")) lines.add(l);
        int w = lines.indexOf("W_END"), l = lines.indexOf("L_END");
        if (w < 0 || l < w) return null;
        String st = String.join("\n", lines.subList(0, w)).toLowerCase(java.util.Locale.ROOT);
        List<String> ls = lines.subList(w + 1, l);
        String c = st.contains("is connected to") ? "yes" : st.matches("(?s).*(not connected|disconnected|wifi is disabled).*") ? "no" : "unknown";
        String joined = String.join("\n", ls).toLowerCase(java.util.Locale.ROOT), n;
        if (joined.contains("network id")) {
            int k = 0;
            for (String x : ls) if (x.matches("^[ \t]*[0-9]+[ \t].*")) k++;
            n = String.valueOf(k);
        } else n = joined.contains("no networks") ? "0" : "unknown";
        return c + " " + n;
    }

    /** install.sh's wifi_same: the Wi-Fi as it was (still connected if it was, no saved network fewer, at least one). */
    static boolean wifiSame(String before, String now) {
        if (before == null || now == null) return false;
        String[] b = before.split(" "), n = now.split(" ");
        if (b.length != 2 || n.length != 2) return false;
        if (b[0].equals("yes") && !n[0].equals("yes")) return false;
        if (!b[1].matches("[0-9]+") || !n[1].matches("[0-9]+")) return false;
        int n0 = Integer.parseInt(b[1]), n1 = Integer.parseInt(n[1]);
        return n1 >= n0 && n1 >= 1;
    }

    /**
     * 4.3.2: the home switch keeps the stock home, the setup wizard and the stock home's helpers ON: it makes ours the HOME role and the home activity and nothing
     * else. A TV whose stock home or wizard was turned off could not start (a blank screen and a restart loop on some Google TVs: couch-tv's 0.10 findings, and the
     * setup that stopped at 20 to 26 %), and the wizard owning the saved Wi-Fi made the switch stop altogether. «تخلّص من واجهة المصنع» (the factory step, factoryOff)
     * is the one place that still turns the stock home off, only when the person asks for it. false = the old switch (kept for the tests of its rules).
     */
    static boolean KEEP_STOCK_ON = true;   // not final: the tests of the old switch's rules (the safe order, the wizard asked about the Wi-Fi) set it false

    /**
     * install.sh's step 0, before anything is changed: the setup wizard answers Home and owns the saved Wi-Fi (TCL G08/G10/G14, Google TV sets), so the
     * person is asked ONCE to forget the network and join it again in the TV's Settings (wifi-ask.txt says it was asked; never twice). True: ask now
     * (the run pauses; nothing was changed). We never forget, delete or change a network ourselves.
     */
    /** 4.3.8: how many times the person was asked (the lines «asked …» of wifi-ask.txt); asking ends at 3, or at «wifi-changed». */
    static int asks(String asked) {
        if (asked == null) return 0;
        int n = 0;
        for (String l : asked.split("\n")) if (l.startsWith("asked")) n++;
        return n;
    }

    /** 4.3.8 (reports 856, 869, 873): a person who forgot only the network in use left the wizard its network and the first ask was the only one: ask again, up to 3 asks. */
    static boolean askOpen(String asked) { return asks(asked) < 3 && (asked == null || !asked.contains("wifi-changed")); }

    boolean askWifi() throws IOException {
        if (KEEP_STOCK_ON) return false;   // nothing is turned off by the switch any more, so the Wi-Fi is never at risk: no question
        String asked = store.get(WIFI_ASK);
        if (!askOpen(asked)) return false;
        Set<String> pk = packages("pm list packages");
        if (pk == null || !(pk.contains(LAUNCHERX) || pk.contains(TVLAUNCHER))) return false;
        String res = resolveHome();
        if (res.isEmpty() || res.startsWith(SELF + "/")) return false;
        if (!wraithAnswersHome() || castKeepsWizard()) return false;   // a Chromecast keeps its wizard anyway
        int[] own = wifiOwners();
        if (own[0] == 0) return false;
        store.put(WIFI_ASK, (asked == null ? "" : asked) + "asked " + stamp + " owned=" + own[0] + "/" + own[1] + "\n");
        if (asks(asked) > 0) out.line("المرة " + (asks(asked) + 1) + " من 3: الشبكة ما زالت باسم وسيط الإعداد. غالباً بقيت شبكة محفوظة ما انسيتها: انسَ كل واحدة في القائمة، لا المتصل فيها بس.");
        out.line(ownersLine(own[0], own[1]));
        return true;
    }

    /** For the start screen: will the home switch ask the person about the Wi-Fi first? (the same reads as askWifi, nothing written) */
    boolean wizardOwnsWifi() throws IOException {
        if (KEEP_STOCK_ON) return false;   // 4.3.3 (A17): the wizard is never turned off (the switch, the factory step), so its Wi-Fi is never at risk: no word on the start screen, no refusal of «تخلّص من واجهة المصنع»
        if (!askOpen(store.get(WIFI_ASK))) return false;
        String res = resolveHome();
        return !res.isEmpty() && !res.startsWith(SELF + "/") && wraithAnswersHome() && wifiOwner().equals("owned") && !castKeepsWizard();
    }

    private boolean ours(String top) { return top.contains(SELF + "/") && top.contains("MainActivity"); }

    private static final String CHECK_HOME = " اضغط زر الرئيسية في الريموت للتأكد.";

    /** the switch really started on this try (the journal said «switching»): HomeFails counts only these */
    private boolean homeAttempted;

    /**
     * 4.4: the home switch, counted (HomeFails): after two tries that did not make UrTV the home, the in-app switch is not offered any more on this TV; the step says
     * the one line and the setup screen shows the computer's way. A try that worked starts the count again.
     */
    Result home() throws IOException {
        // 4.4 (step 88, T1): never skipped because of earlier failures any more. On a Google TV the home step is the add-on and «wanted», which an earlier
        // build never tried: a fresh run skipped it («1 تُركت: الشاشة الرئيسية…») and the add-on was never turned on. The count still shows the
        // computer's way on the start screen; an update and «تراجع» clear it (SetupHook.clearOldFails, undo)
        homeAttempted = false;
        watchFor = null;
        Result r = homeSwitch(false);
        if (watchFor != null) return r;   // the Home watch is being set up (SetupRunner): finishWatch counts it
        if (homeAttempted || r.status == Status.DONE) {   // nothing tried (the TV did not say, no stock home known): nothing written
            try { store.put(HomeFails.FILE, HomeFails.after(store.get(HomeFails.FILE), homeAttempted, r.status == Status.DONE)); } catch (IOException ignored) { }
        }
        return r;
    }

    /**
     * 4.4: the switch of a trial (HomeTrial): Home is given to ours with no key sent by us, the journal stays «switching» and the safety switch stays set: the person's own
     * remote decides (HomeStateProvider PASS, or the rescue). Only while the state says TRIAL. DONE: ours answers Home now.
     */
    Result trialSwitch(String id) throws IOException {
        homeAttempted = false; watchFor = null;
        if (id == null || id.isEmpty()) return done(NEEDS_TRIAL);
        trialId = id;
        try { return homeSwitch(true); } finally { trialId = ""; }
    }

    private Result homeSwitch(boolean trial) throws IOException {
        Set<String> pk = packages("pm list packages");
        if (pk == null) return failed("التلفزيون ما عطانا قائمة تطبيقاته، فما بدّلنا الشاشة الرئيسية." + CHECK_HOME);
        String res = resolveHome(), stock = ownHome(pk, res);
        if (stock == null) return skipped("ما عرفنا ما الشاشة الرئيسية الأصلية لهذا التلفزيون، فتركناها كما هي." + CHECK_HOME);
        String stockPkg = stock.substring(0, stock.indexOf('/'));
        if (keepsOwnHome()) {   // R-560: a TV of home-keep.txt never gets the switch
            // 4.4: where ours holds Home already and works (an update of a TV set up before the list knew it), nothing is moved: on such a TV the switch itself is the danger
            return res.startsWith(SELF + "/") && trust().mayTake() ? done(HomeKeep.OURS_STAYS) : skipped(HomeKeep.LINE);
        }
        final HomeSwitch.Seen seen = seen(res);   // what this switch is decided on
        if (!(trial ? seen.trust.live(trialId) : seen.trust.mayTake())) return done(NEEDS_TRIAL);   // 4.4: only the trial switches such a TV (trialSwitch)
        if (!trial && res.startsWith(SELF + "/") && !"switching".equals(journal("state"))) return done("تلفزيونك هو الشاشة الرئيسية أصلاً.");
        boolean wizardListed = false, safeOrder = false;
        String wifiBefore = null, asked = store.get(WIFI_ASK);
        String wifiNote = "";
        boolean wasAsked = asked != null && !asked.trim().isEmpty();
        if (KEEP_STOCK_ON) {
            // the wizard, the stock home and its helpers stay on (KEEP_STOCK_ON): nothing to decide about the Wi-Fi
        } else if (castKeepsWizard()) {
            out.line("وسيط الإعداد في هذا الجهاز يحمل شهادة البث (Chromecast)، فنتركه شغّالاً كي يشتغل البث من الجوال وريموت Google Home، ونحاول نخلي تلفزيونك الشاشة الرئيسية.");
        } else if (wraithAnswersHome()) {
            String owner = wifiOwner();
            if (owner.equals("owned")) wifiNote = " تركنا وسيط الإعداد شغّالاً عشان ما تضيع شبكة الواي فاي المحفوظة باسمه.";
            if (owner.equals("other")) {
                wizardListed = true;
                // the network moved off the wizard after the person was asked: the safe order, if the Wi-Fi can be read
                if (wasAsked && !asked.contains("wifi-changed")) {
                    wifiBefore = wifiState();
                    if (wifiSame(wifiBefore, wifiBefore) && !wifiBefore.startsWith("unknown")) {
                        safeOrder = true;
                        out.line("شبكة الواي فاي ما عادت تتبع وسيط الإعداد: نوقف الوسيط أولاً، ثم نتأكد من الواي فاي، ثم نشغّل تلفزيونك، وبعدها فقط نوقف الشاشة الأصلية.");
                    } else {
                        out.line("شبكة الواي فاي ما عادت تتبع وسيط الإعداد، لكن التلفزيون لم يقل حالة الواي فاي الآن: نبدّل بالطريقة المعتادة.");
                    }
                }
            } else if (owner.equals("owned") && wasAsked) {
                int[] own = wifiOwners();
                out.line("شبكة الواي فاي ما زالت تتبع وسيط الإعداد (" + own[0] + " من " + own[1] + "؛ ما نُسيت كلها ورجع الاتصال من الإعدادات): نتركه شغّالاً كي لا تضيع الشبكة، ونمشي في التبديل كما كان.");
            } else {
                out.line("وسيط الإعداد الأول في التلفزيون يملك شبكة الواي فاي المحفوظة (أو لم نعرف)، فنتركه شغّالاً كي لا تضيع الشبكة.");
            }
        }
        // who held Home before (the undo gives it back): the role, else the journal of an earlier try, else the app that answers Home now
        String holder = roleHolder();
        if (holder.equals(SELF) || holder.isEmpty()) holder = journalHolder(stock);
        if (holder.isEmpty()) {
            if (res.isEmpty()) return failed("ما عرفنا أي تطبيق هو الشاشة الرئيسية الآن، فما بدّلناها." + CHECK_HOME);
            String pkg = res.contains("/") ? res.substring(0, res.indexOf('/')) : "";
            holder = pkg.equals(stockPkg) ? pkg : "";   // only the stock home counts as «before»; anything else: a restore goes to the stock home
        }
        Set<String> off = packages("pm list packages -d");
        String wiz = "absent", stk = "absent";
        if (off != null) { wiz = off.contains(WRAITH) ? "disabled" : "enabled"; stk = off.contains(stockPkg) ? "disabled" : "enabled"; }
        if (wiz.equals("disabled") && "enabled".equals(journal("wizard_before"))) wiz = "enabled";    // we turned it off in an earlier try
        if (stk.equals("disabled") && "enabled".equals(journal("stock_before"))) stk = "enabled";
        journalWrite("switching", stock, holder, wiz, stk, "armed");
        homeAttempted = true;
        // the safety switch first, and the switch does not start without it: its deadline is on disk, so a restart or a force-stop does not lose it
        if (!trial) store.put("home-deadline.txt", (now() + SAFETY_SECONDS * 1000L) + "\n");   // a trial has its own time limit, set and kept with its state (HomeState.arm)
        if (!trial && !deadman.arm(SAFETY_SECONDS)) {
            clearDeadline();
            journalState("aborted");
            return failed("ما قدرنا نضبط مفتاح الأمان، فما بدّلنا الشاشة الرئيسية." + CHECK_HOME);
        }
        if (!deadman.exact()) out.line("مفتاح الأمان قد يتأخر بضع دقائق على هذا التلفزيون (لا إذن للمنبّهات الدقيقة)، فلا تطفئه أثناء الإعداد.");
        if (!trial) out.line("الشاشة الأصلية سترجع وحدها بعد 5 دقائق إن لم تنجح الشاشة الجديدة.");
        if (safeOrder) {
            Result r = safeSwitch(seen, stock, stockPkg, holder, wifiBefore);
            if (r != null) return r;
            return verifyAndFinish(seen, stock, stockPkg, holder, pk, true, wifiNote);
        }
        journalStep("switch");
        HomeSwitch.Give given = giveUs(seen);
        if (given == HomeSwitch.Give.STOPPED) return stopped();
        if (given == HomeSwitch.Give.REFUSED) return abort(stock, stockPkg, holder, "ما قبل التلفزيون تعيين تلفزيونك شاشة رئيسية." + wifiNote, false);
        if (trial) { journalStep("trial"); return new Result(Status.DONE, "trial"); }
        if (KEEP_STOCK_ON) {   // ours holds Home; the stock home and the wizard are left as they are
            sayHomeKeyTry();
            sh.run("am force-stop com.android.tv.settings");
            sh.run("input keyevent KEYCODE_HOME");
            // 4.4: the check is the person's: another app in front, the Home key, then who is in front. With the stock home on, Google TV's launcherx keeps the Home key
            // whatever the role says (16 TV-side runs: it «passed» on the role, and Home opened launcherx on every Google TV): then the setup sets up the add-on's
            // Home watch (SetupRunner: «إضافات تلفزيونك», installed and turned on over this adb) and checks again (finishWatch). The role stays ours meanwhile.
            journalStep("verify");
            if (homeKeyOpensOurs()) return finishHome(pk, "تلفزيونك الآن هو الشاشة الرئيسية. اضغط زر الرئيسية في الريموت للتأكد.");
            watchFor = new String[] {stock, stockPkg, holder};
            out.line("زر الرئيسية ما زال يفتح الشاشة الأصلية في هذا التلفزيون: نجرّب إضافات تلفزيونك التي ترجّعك لتلفزيونك.");
            return new Result(Status.FAILED, "watch needed");
        }
        if (wizardListed) sh.run("pm disable-user --user 0 " + WRAITH);
        AdbClient.Result disable = homes.stockOff(seen, stockPkg);
        if (disable == null) return stopped();
        if (disable.output.toLowerCase().contains("illegal")) {   // Nokia Streaming Box 8000: no switch there
            return abort(stock, stockPkg, holder, "هذا الجهاز لا يسمح بإيقاف شاشته الرئيسية الأصلية." + wifiNote, true);
        }
        if (disable.code != 0) return abort(stock, stockPkg, holder, "ما قبل التلفزيون إيقاف الشاشة الرئيسية الأصلية." + wifiNote, false);
        if (giveUs(seen) == HomeSwitch.Give.STOPPED) return stopped();
        sh.run("am force-stop com.android.tv.settings");
        sh.run("input keyevent KEYCODE_HOME");
        return verifyAndFinish(seen, stock, stockPkg, holder, pk, false, wifiNote);
    }

    /**
     * install.sh's safe order (CleanYourTV, github.com/Gathin23/cleanyourtv, MIT; it held on a TCL G08 through three restarts), with the safety switch
     * already armed: a. the wizard off first, while the stock home still answers Home; b. the Wi-Fi read again (still connected, no saved network
     * fewer); c. our home started and confirmed in front; d. only then the stock home off, and the HOME role and the home activity ours. A changed
     * Wi-Fi or our home not in front puts the wizard and the stock home back (checked) and never turns the stock home off. Null: go on to the check.
     */
    private Result safeSwitch(HomeSwitch.Seen seen, String stock, String stockPkg, String holder, String wifiBefore) throws IOException {
        journalStep("wizard_off");
        sh.run("pm disable-user --user 0 " + WRAITH);
        journalStep("wifi_check");
        boolean wok = false;
        for (int i = 0; i < 4 && !wok; i++) {
            sleeper.sleep(5000);
            wok = wifiSame(wifiBefore, wifiState());
        }
        if (!wok) {
            String a = store.get(WIFI_ASK);
            store.put(WIFI_ASK, (a == null ? "" : a) + "wifi-changed " + stamp + "\n");   // the next run keeps the wizard on, as before, never this order again
            return abort(stock, stockPkg, holder, "الواي فاي ما بقي كما كان بعد إيقاف وسيط الإعداد، فأوقفنا التبديل.", false, " إذا انقطع الواي فاي اتصل به من إعدادات التلفزيون ← الشبكة.");
        }
        journalStep("home_start");
        String started = text("am start -W -a android.intent.action.MAIN -c android.intent.category.HOME -n " + q(HOME_ACTIVITY));
        boolean front = false;
        if (started.contains("Status: ok") && !Pattern.compile("(?mi)^Error").matcher(started).find()) {
            for (int i = 0; i < 3 && !front; i++) {
                sleeper.sleep(3000);
                front = text("dumpsys activity activities | grep -E 'mResumedActivity|topResumedActivity|mFocusedApp'").contains(SELF + "/");
            }
        }
        if (!front) {
            return abort(stock, stockPkg, holder, "تلفزيونك ما ظهر في الواجهة لما شغّلناه.", true);
        }
        journalStep("stock_off");
        AdbClient.Result disable = homes.stockOff(seen, stockPkg);
        if (disable == null) return stopped();
        if (disable.output.toLowerCase().contains("illegal")) {
            return abort(stock, stockPkg, holder, "هذا الجهاز لا يسمح بإيقاف شاشته الرئيسية الأصلية.", true);
        }
        if (disable.code != 0) return abort(stock, stockPkg, holder, "ما قبل التلفزيون إيقاف الشاشة الرئيسية الأصلية.", false);
        HomeSwitch.Give given = giveUs(seen);
        if (given == HomeSwitch.Give.STOPPED) return stopped();
        if (given == HomeSwitch.Give.REFUSED) return abort(stock, stockPkg, holder, "ما قبل التلفزيون تعيين تلفزيونك شاشة رئيسية.", false);
        sh.run("am force-stop com.android.tv.settings");
        sh.run("input keyevent KEYCODE_HOME");
        return null;
    }

    /**
     * 4.3.2 (StockMigration): a TV switched the old way gets back, once, what that switch turned off (the stock home, the wizard, the stock home's helpers), by what the journal
     * says; ours stays the HOME role. null: nothing to do (or the TV did not answer: tried again at the next start); a result: what was done, in one line.
     */
    Result migrateStockHome() throws IOException {
        if (!KEEP_STOCK_ON) return null;
        String j = store.get("home-switch.json");
        if (j == null || !StockMigration.due(journal("state"), journal("stock_before"), journal("wizard_before"), store.get(FACTORY), store.get(StockMigration.MARK))) return null;
        String stock = journal("stock");
        if (stock.isEmpty() || !COMPONENT.matcher(stock).matches()) return null;
        String stockPkg = stock.substring(0, stock.indexOf('/'));
        Set<String> off = packages("pm list packages -d"), pk = packages("pm list packages");
        if (off == null || pk == null) return null;   // the TV did not say: the next start asks again
        List<String> turn = StockMigration.toEnable(journal("stock_before"), stockPkg, journal("wizard_before"), WRAITH, off, java.util.Arrays.asList(SetupLists.HOME_HELPERS), pk);
        if (turn.isEmpty()) { store.put(StockMigration.MARK, "none " + stamp + "\n"); return null; }   // nothing of ours was off: nothing to say
        boolean ours = resolveHome().startsWith(SELF + "/");
        for (String p : turn) sh.run("pm enable " + p);
        Set<String> after = packages("pm list packages -d");
        if (after == null) return null;
        for (String p : turn) if (after.contains(p)) return failed("ما قبل التلفزيون تشغيل بعض ما أوقفه الإعداد القديم؛ نجرّب مرة ثانية عند التشغيل القادم.");
        if (ours) giveUs(seen(stock));   // ours stays Home, also when the TV went to its own one now that it is on
        // R-1472: the TV's own home answers Home again and nobody saw it work: the rescue's screen stays on behind ours, until a give-back sees that home stand (HomeSwitch.aside)
        store.put(StockMigration.MARK, "done " + stamp + "\n");
        return done(StockMigration.NOTICE);
    }

    /**
     * 4.4 (R7): a TV switched the old way from the PC (its journal is on the computer, not here): no stock home answers Home and the person did not choose «عطّل واجهة
     * المصنع». Uninstalling UrTV there leaves a black screen, so Google's stock home (launcherx, else tvlauncher) is turned back on, once; ours stays Home. Another
     * maker's home is not guessed (StockMigration.TOLD tells the person the way by hand instead). null: nothing done (or the TV did not say: tried at the next start).
     */
    Result migrateStockNoJournal() throws IOException {
        if (factoryIsOff()) return null;
        String mark = store.get(StockMigration.MARK);
        if (mark != null && !mark.trim().isEmpty()) return null;
        String homes = text(RescueHome.HOMES);
        if (homes == null || RescueHome.packages(homes).isEmpty()) return null;   // the TV did not say
        if (RescueHome.stockHomeOn(RescueHome.packages(homes))) { store.put(StockMigration.MARK, "none " + stamp + "\n"); return null; }
        Set<String> off = packages("pm list packages -d"), pk = packages("pm list packages");
        if (off == null || pk == null) return null;
        String stockPkg = StockMigration.googleStockOff(pk, off, LAUNCHERX, TVLAUNCHER);
        if (stockPkg == null) return null;
        boolean ours = resolveHome().startsWith(SELF + "/");
        sh.run("pm enable " + stockPkg);
        Set<String> after = packages("pm list packages -d");
        if (after == null || after.contains(stockPkg)) return null;   // tried again at the next start
        if (ours) giveUs(seen(stockPkg));   // ours stays Home
        // R-1472: as above, the rescue's screen stays on
        store.put(StockMigration.MARK, "done " + stamp + "\n");
        return done(StockMigration.NOTICE);
    }

    // ---- 4.4: the Home key, checked the person's way; the add-on's Home watch where the stock home keeps the key ------------------

    static final String EXTRAS_A11Y = "extras-a11y.txt";
    /** the add-on stands in the TV's list and was never seen running: the end page goes on offering it (SetupHook.watchOpen). Written before the list, gone once it is bound */
    static final String UNBOUND = "watch-unbound.txt";
    /** 4.4 (step 88 T3): the add-on may start and be bound at boot on TCL, written to disk now (write-settings); quiet elsewhere. R-1937: all three ops, as for our two apps */
    static final String EXTRAS_APPOPS = SetupPrep.allowStart(sa.urtv.home.ExtrasWords.PACKAGE);
    /** stock, stockPkg, holder while the Home watch is being set up (the switch is armed, the role is ours, the stock home still wins the key) */
    private String[] watchFor;

    /** the switch waits for the add-on's Home watch (SetupRunner sets it up, then finishWatch) */
    boolean watchPending() { return watchFor != null; }

    /** R-1041: said before the TV's settings come over the page by themselves (a person took it for a fault), and how long it stands there first */
    static final String HOME_KEY_TRY = "نجرّب زر الرئيسية: تطلع إعدادات التلفزيون لحظة وترجع وحدها. لا تضغط شي.";
    static final int HOME_KEY_SAID_MS = 3000;

    /** while the setup's page is still in front: the Home press that follows a switch covers it */
    private void sayHomeKeyTry() throws IOException {
        out.line(HOME_KEY_TRY);
        sleeper.sleep(HOME_KEY_SAID_MS);
    }

    /**
     * the real check: the TV's settings in front, then the Home key (up to three presses, 3 s apart): true only when our home is in front. On a Google TV
     * the Home key always goes to its own home whatever the role says (the Home doctor, step 87): what brings ours is the add-on's watch, so this is
     * also the check of the watch. 4.4 (step 88): the setup page is brought back at once after it (the TV's settings had stayed over it).
     */
    boolean homeKeyOpensOurs() throws IOException {
        sh.run("am start -a android.settings.SETTINGS");
        sleeper.sleep(3000);
        boolean ok = false;
        for (int i = 0; i < 3 && !ok; i++) {
            sh.run("input keyevent KEYCODE_HOME");
            sleeper.sleep(3000);
            String front = lastLine(text("dumpsys activity activities | grep -E 'mResumedActivity|topResumedActivity' | head -n 1"));
            homeKeyFront = front;   // R-409: what Home opened, for wizardHoldsHome
            ok = ours(front);
            if (!ok && sdk() > 0 && sdk() <= 30) {   // R-1497: up to Android 11 every start by another app waits 5 s after the Home key, the add-on's too, and each new press began the wait again
                sleeper.sleep(HOME_HELD_MS);
                front = lastLine(onScreen());
                homeKeyFront = front;
                ok = ours(front);
            }
        }
        backToSetup();
        return ok;
    }

    /** with the 3 s before it: past Android's 5 s and the add-on's look at 6 s */
    private static final int HOME_HELD_MS = 5_000;
    /** R-1497: how long Android has to bind the add-on, asked once a second, before it is turned off and on again (2.5 s was too short on a loaded TV, and the turning off began it anew) */
    private static final int BIND_MS = 10_000;

    /** R-409: the resumed line the last Home of homeKeyOpensOurs left (null before a check) */
    private String homeKeyFront;

    /** 4.4 (R-409): the setup wizard keeps Home on this TV: the last Home opened it, or Android's HOME resolves to it (a TCL/Xiaomi of Android 11/14) */
    boolean wizardHoldsHome() throws IOException {
        return WizardHome.holds(homeKeyFront, lastLine(text("cmd package resolve-activity --brief -c android.intent.category.HOME -a android.intent.action.MAIN")));
    }

    /** R-409: the result when the wizard keeps Home: our home stays the TV's home (confirmed by finishWatch), Home opens ours through the add-on's catch */
    Result wizardHome(boolean catchOn) {
        try { store.put(WizardHome.FILE, catchOn ? "on\n" : "off\n"); } catch (IOException ignored) { }   // the report's line
        String said = catchOn ? WizardHome.SAID_CATCH : WizardHome.SAID_NO_CATCH;
        out.line(said);
        return new Result(catchOn ? Status.DONE : Status.FAILED, said);
    }

    /** 4.4 (step 88): the setup page in front again after a check put another screen over it (the TV's settings, the Home key) */
    void backToSetup() throws IOException { sh.run("am start --activity-reorder-to-front -n " + SETUP_ACTIVITY); }

    static final String SETUP_ACTIVITY = SELF + "/.setup.SetupActivity";

    /** the switch is confirmed: the safety switch off, the journal done, the count of failed tries starts again */
    private Result finishHome(Set<String> pk, String said) throws IOException {
        confirmOurs();
        return done(said);
    }

    /**
     * 4.4 (step 86 B): our home holds the HOME role and works; the safety switch is for a TV left with no home, so it is disarmed and the journal
     * is «done». HOME_WANTED says the person chose our home: the add-on's watch brings it back, and the home re-applies the role once if the TV
     * takes it back by itself (SetupHook.reapplyIfLost).
     */
    private void confirmOurs() throws IOException {
        if (!trust().mayTake()) return;   // 4.4: only a home that may be the TV's home is confirmed: during a trial the safety switch stays armed
        deadman.disarm();
        clearDeadline();
        journalState("done");
        store.put(WIFI_ASK, "");
        store.put(HOME_WANTED, "1");
        store.put(HOME_REAPPLIED, "");
    }

    /**
     * 4.4 (step 86 B): the person's home is ours (HOME_WANTED) but the TV gave the HOME role back to its own home by itself (a Google TV did, two minutes
     * after the owner's switch). The role and the home activity are given to ours again, ONCE (SetupHook.reapplyIfLost keeps the time; a second loss
     * is left to the person: it may be their own choice in the TV's settings). Nothing is turned off. {@code still}: asked again right before each command (the person chose no
     * other home). True when Home resolves to ours after it.
     */
    boolean reapplyHomeRole(java.util.function.BooleanSupplier still) throws IOException {
        if (giveUs(new HomeSwitch.Seen(trust(), resolveHome(), still)) == HomeSwitch.Give.STOPPED) return false;
        store.put(HOME_REAPPLIED, String.valueOf(now()));
        return resolveHome().startsWith(SELF + "/");
    }

    /**
     * R-1035 (RescueActivity with nobody there, and the safe page): the TV's own home, turned off by an earlier setup, is turned on so that it can be opened; Home stays whose it was. Android 8 and 9 forget the
     * chosen home when a new one appears and would ask with a chooser no dead remote can answer: then it is given to ours again.
     */
    boolean stockOnHomeStays(String pkg, String[] known) throws IOException {
        boolean ours = resolveHome().startsWith(SELF + "/");
        if (!StockEnable.run(sh, pkg, known)) return false;
        if (ours && !resolveHome().startsWith(SELF + "/")) giveUs(seen(pkg));
        return true;
    }

    /** 4.4: «1» while the person's chosen home is ours (set when a switch is confirmed; cleared when the stock home is put back or by «تراجع») */
    static final String HOME_WANTED = "home-wanted.txt";

    /** 4.4: the HOME role was re-applied after the TV took it back by itself (the time, once; cleared by a new switch) */
    static final String HOME_REAPPLIED = "home-reapplied.txt";

    /**
     * 4.4 (step 86 B): our home was drawn (MainActivity resumed) while it is the TV's default home and the journal still says «switching»: the switch
     * works, so the safety switch must not undo it. Disarmed and «done» here, with no adb (files and the alarm are this app's). False: nothing to do.
     */
    static boolean confirmDrawn(Store store, Deadman deadman) throws IOException {
        String j = store.get("home-switch.json");
        if (j == null || !j.contains("  \"state\": \"switching\",") || !store.trust().mayTake()) return false;
        store.put("home-switch.json", j.replaceAll("(?m)^  \"state\": \".*\",", "  \"state\": \"done\","));
        store.put("home-deadline.txt", "");
        store.put(HOME_WANTED, "1");
        store.put(HOME_REAPPLIED, "");
        deadman.disarm();
        return true;
    }

    /**
     * After the add-on's watch was set up (watchOk: installed, turned on and bound): the Home key is checked again the person's way. Ours in front: done. Else the stock
     * home is given Home back and checked (abort), the person is told plainly, and the try counts (HomeFails: after two the in-app switch is not offered any more).
     */
    Result finishWatch(boolean watchOk) throws IOException {
        String[] w = watchFor;
        watchFor = null;
        if (w == null) return failed("ما بدأ تبديل الشاشة الرئيسية.");
        // 4.4 (step 86 B): Home still opening the stock home is not a broken TV. Our home holds the role and opens from its tile, so nothing is put back
        // (that undid the owner's switch two minutes later); the switch is confirmed and the person told plainly. Only a TV left with no home is put back.
        Result r;
        if (watchOk) sayHomeKeyTry();
        if (watchOk && boundWithin(BOUND_WAIT_MS) && homeKeyOpensOurs()) r = finishHome(null, WATCH_OK);
        else {
            confirmOurs();
            r = failed(WATCH_FAILED);
        }
        try { store.put(HomeFails.FILE, HomeFails.after(store.get(HomeFails.FILE), true, r.status == Status.DONE)); } catch (IOException ignored) { }
        return r;
    }

    /**
     * 4.4 (build 413, the tester's T1): the result said the Home step failed while it worked: it was judged before Android had bound the add-on. Android's
     * own answer (Bound services) is read once a second, up to BOUND_WAIT_MS, before the Home key is tried; false when it never said ours.
     */
    static final int BOUND_WAIT_MS = 30_000;   // was 10 s (build 413): build 427 on a slow TV still said the step failed while Home worked; the wait ends the second Android says «bound», so a fast TV loses nothing

    /** Android's own answer to this app (its list of running services), where the setup runs on the TV: Android 8 writes no «Bound services» line, and a second service stands on a line of its own */
    static volatile java.util.function.BooleanSupplier runsHere = () -> false;

    static boolean watchRuns(String line) { return sa.urtv.home.ExtrasWords.bound(line) || runsHere.getAsBoolean(); }

    boolean boundWithin(int ms) throws IOException {
        for (int waited = 0; ; waited += 1000) {
            if (watchRuns(text("dumpsys accessibility | grep -m1 'Bound services:'"))) return true;
            if (waited >= ms) return false;
            sleeper.sleep(1000);
        }
    }

    /** 4.4 (step 87): on a Google TV the Home key is the TV's own whatever the role says; the add-on's watch is what brings ours, so it must stay on */
    static final String WATCH_OK = "زر الرئيسية يفتح تلفزيونك الآن عن طريق إضافات تلفزيونك: هذا التلفزيون يرسل زر الرئيسية لشاشته الأصلية دائماً، وإضافات تلفزيونك ترجّعك لتلفزيونك. خلّها مفعّلة. اضغط زر الرئيسية في الريموت للتأكد.";

    /** 4.4: Home still opens the stock home after the add-on was set up; our home stays the TV's home for everything else */
    static final String WATCH_FAILED = "ما قدرنا نخلي زر الرئيسية يفتح تلفزيونك على هذا التلفزيون، وكل شيء غيره يشتغل: افتح تلفزيونك من أيقونته في صف التطبيقات. تلفزيونك بقي الشاشة الرئيسية، وزر التراجع يرجّع الأصلية.";

    /**
     * R-1000: the TV's list of services that are on; "" or "null": none; null: the TV did not say, and then nothing is written (another app's service would be lost). Android 8 and 9
     * leave the list EMPTY, not «null», when an app with such a service is removed: read as «did not say», no setup after a removal could turn the add-on on. So an empty answer is «none»
     * when it comes three times and the switch beside it is a number (it was on once).
     */
    private String services() throws IOException {
        for (int i = 0; ; i++) {
            String list = lastLine(text("settings get secure enabled_accessibility_services")).trim();
            if (!list.isEmpty()) return list;
            if (!lastLine(text("settings get secure accessibility_enabled")).trim().matches("[0-9]+")) return null;
            if (i == 2) return "";
            sleeper.sleep(1000);
        }
    }

    /**
     * The add-on's service on, over this adb: what the TV had is kept once (EXTRAS_A11Y, «تراجع» puts it back), our entry added (the home's own entries of 4.3.2 and before
     * leave the list), the switch on; then Android's own answer (Bound services) is read, and while ours is not in it the list goes off and on again (a TCL's TclAppBoot
     * refused the first bind), twice at most. DONE only when it is bound.
     */
    Result enableWatch() throws IOException {
        String svc = sa.urtv.home.ExtrasWords.SERVICE;
        String list = services(), sw = lastLine(text("settings get secure accessibility_enabled")).trim();
        if (list == null || sw.isEmpty()) return failed("التلفزيون لم يقل أي خدمات تسهيل الاستخدام مشغّلة، فما غيّرنا شيئاً.");
        String had = store.get(EXTRAS_A11Y);
        if (had == null || had.trim().isEmpty()) store.put(EXTRAS_A11Y, "list=" + list + "\nswitch=" + sw + "\n");
        String now = WatchList.with(list, svc);
        if (now == null) return failed("قائمة تسهيل الاستخدام في هذا التلفزيون فيها ما لا نرسله، فما غيّرناها.");
        // TCL's boot manager (TclAppBoot): after a restart it refused to bind the add-on («callee doesn't have OP_AUTO_START», step 88 T3). All its ops allowed,
        // then written to disk at once: AppOps flushes only about 30 minutes later, so a restart before that lost them (3 of 3 boots with this)
        // R-1937: and before the service is turned on: a TCL of Android 11 refused the first bind, and Android does not ask again by itself
        sh.run(EXTRAS_APPOPS);
        store.put(UNBOUND, "1\n");
        sh.run("settings put secure enabled_accessibility_services '" + now + "'");
        sh.run("settings put secure accessibility_enabled 1");
        for (int i = 0; i < 3; i++) {
            if (boundWithin(BIND_MS)) { store.put(UNBOUND, ""); return done("إضافات تلفزيونك شغّالة."); }
            if (i == 2) break;
            String rest = WatchList.without(now, svc);
            if (rest.isEmpty()) sh.run("settings delete secure enabled_accessibility_services");
            else sh.run("settings put secure enabled_accessibility_services '" + rest + "'");
            sh.run("settings put secure enabled_accessibility_services '" + now + "'");
            out.line("التلفزيون ما شغّل إضافات تلفزيونك أول مرة: أطفأناها وشغّلناها من جديد.");
        }
        return failed("التلفزيون ما شغّل إضافات تلفزيونك. افتح إعدادات التلفزيون ← تسهيل الاستخدام ← إضافات تلفزيونك، وأطفئها وشغّلها من جديد.");
    }

    /**
     * «تراجع»: our entry leaves the list (4.4, step 88 T8: ALWAYS, also when this app did not record turning it on: it stayed after an undo), the TV's
     * other services kept; the switch goes back to what the TV had only when it was recorded (EXTRAS_A11Y) and nothing else is on.
     */
    private void undoWatch() throws IOException {
        String had = store.get(EXTRAS_A11Y);
        if (had == null) had = "";
        String list = services();
        if (list == null) return;   // the TV did not say: left for the next «تراجع»
        String rest = WatchList.without(list, sa.urtv.home.ExtrasWords.SERVICE);
        if (!rest.equals(WatchList.without(list, ""))) {
            if (rest.isEmpty()) sh.run("settings delete secure enabled_accessibility_services");
            else sh.run("settings put secure enabled_accessibility_services '" + rest + "'");
        }
        String sw = WatchList.field(had, "switch");
        if (rest.isEmpty() && sw.matches("[0-9]+")) sh.run("settings put secure accessibility_enabled " + sw);
        else if (rest.isEmpty() && "null".equals(sw)) sh.run("settings delete secure accessibility_enabled");
        store.put(EXTRAS_A11Y, "");
        store.put(UNBOUND, "");
    }

    /** Step 4 of the switch: Home really opens ours (two rounds), then the safety switch is disarmed; else everything is put back. */
    private Result verifyAndFinish(HomeSwitch.Seen seen, String stock, String stockPkg, String holder, Set<String> pk, boolean safeOrder, String wifiNote) throws IOException {
        journalStep("verify");
        boolean ok = verifyHome();
        if (!ok) {
            out.line("الشاشة الرئيسية لم تفتح تلفزيونك: نسأل مرة ثانية.");
            if (giveUs(seen) == HomeSwitch.Give.STOPPED) return stopped();
            sh.run("input keyevent KEYCODE_HOME");
            ok = verifyHome();
        }
        if (!ok) return abort(stock, stockPkg, holder, "الشاشة الرئيسية ما فتحت تلفزيونك." + wifiNote, false);
        confirmOurs();   // done: a later run starts afresh (install.sh removes wifi-ask.txt here)
        if (!KEEP_STOCK_ON) for (String h : SetupLists.HOME_HELPERS) if (pk.contains(h)) sh.run("pm disable-user --user 0 " + h);   // only now: the stock home's helpers are dead weight
        if (safeOrder) out.line("وسيط الإعداد موقوف، والواي فاي بقي متصلاً وشبكته محفوظة (تأكدنا بعد إيقاف الوسيط وقبل إيقاف الشاشة الأصلية).");
        return done("تلفزيونك الآن هو الشاشة الرئيسية. اضغط زر الرئيسية في الريموت للتأكد.");
    }

    /**
     * The switch cannot go on: the stock home is put back and CHECKED (Home resolves to it). Only then is the journal «restored» and the safety switch
     * disarmed; if Home cannot be confirmed, both stay, so the safety switch keeps trying by itself.
     */
    private Result abort(String stock, String stockPkg, String holder, String why, boolean skipOnly) throws IOException {
        return abort(stock, stockPkg, holder, why, skipOnly, " افتح تلفزيونك من صف التطبيقات.");
    }

    private Result abort(String stock, String stockPkg, String holder, String why, boolean skipOnly, String action) throws IOException {
        if (homes.back(seen(stock), stock, holder, false)) {
            String message = why + " رجّعنا الشاشة السابقة وتأكدنا أن تلفزيونك مو الشاشة الرئيسية." + action;
            return skipOnly ? skipped(message) : failed(message);
        }
        return failed(why + " ما تأكدنا أي شاشة تفتح الآن، ومفتاح الأمان بيحاول يرجّع السابقة. انتظر 5 دقائق ثم اضغط زر الرئيسية في الريموت.");
    }

    private void clearDeadline() throws IOException { store.put("home-deadline.txt", ""); }

    /** a file emptied only when it holds something (a TV that answers nothing gets no file written) */
    private void clearFile(String name) throws IOException { String v = store.get(name); if (v != null && !v.trim().isEmpty()) store.put(name, ""); }

    long now() { return System.currentTimeMillis(); }

    /** The wait in seconds before retry number n of the safety switch: 30, 60, 120, 240, 480, then 600 at most. */
    static int backoffSeconds(int n) {
        long w = 30;
        for (int i = 0; i < n && w < 600; i++) w *= 2;
        return (int) Math.min(w, 600);
    }

    /** The deadline of the safety switch in epoch milliseconds, 0 when none is set. */
    long deadline() {
        String d = store.get("home-deadline.txt");
        try { return d == null || d.trim().isEmpty() ? 0 : Long.parseLong(d.trim()); } catch (NumberFormatException e) { return 0; }
    }

    /** The package that held Home before, from the journal: a package name or the stock home (a journal value is never trusted as a shell word). */
    private String journalHolder(String stock) {
        String h = journal("role_holder_before"), was = journal("stock");
        if (!was.equals(stock) && was.startsWith(h + "/")) return "";   // R-622: the home that was not the TV's own (neverUsed)
        return PKG.matcher(h).matches() && !h.equals(SELF) ? h : "";
    }

    /** Home really resolves to ours AND ours is what is on screen after Home (a few tries: a slow TV). */
    private boolean verifyHome() throws IOException {
        for (int i = 0; i < 3; i++) {
            sleeper.sleep(6000);
            String res = resolveHome();
            String top = lastLine(text("dumpsys activity activities | grep -E 'mResumedActivity|topResumedActivity' | head -n 1"));
            if (res.startsWith(SELF + "/") && ours(top)) return true;
            sh.run("input keyevent KEYCODE_HOME");
        }
        return false;
    }

    static final String STOCK_NOT_SEEN = "الشاشة الأصلية للتلفزيون ما انفتحت، فتركنا تلفزيونك مكانها عشان ما يبقى التلفزيون بدون شاشة رئيسية. بنعيد المحاولة تلقائياً.";

    /**
     * At the start of the app, at boot, and when the safety switch fires: a switch that was cut off (the connection dropped, the TV restarted) is
     * undone from the journal when Home is not ours. «switching» stays until the stock home is CHECKED; null when there was nothing to do.
     */
    Result recoverIfCutOff() throws IOException {
        if (!"switching".equals(journal("state"))) return null;
        HomeSwitch.Seen was = seen("");
        String res = resolveHome();
        if (res.isEmpty()) return failed("بدأ تبديل الشاشة الرئيسية ثم انقطع، والتلفزيون لا يجاوب الآن. سنعيد المحاولة تلقائياً.");
        if (!was.trust.mayTake()) return rescueBack(was);   // 4.4 (F4): ours holding Home is no proof that the remote works
        if (res.startsWith(SELF + "/")) {    // ours is Home, and this code is running: the switch took
            confirmOurs();
            return done("سجّلنا أن تلفزيونك صار الشاشة الرئيسية بعد تبديل انقطع (لم نفحص الشاشة بعد). اضغط زر الرئيسية للتأكد.");
        }
        String stock = COMPONENT.matcher(journal("stock")).matches() ? stockHome(res) : "";
        if (stock == null) return failed("حاولنا نرجّع الشاشة الأصلية وما تأكدنا منها للحين، وبنحاول مرة ثانية لحالنا.");
        if (stock.isEmpty()) return failed("سجل التبديل ناقص، فاضغط تراجع.");
        if (!homes.back(was, stock, journalHolder(stock), false)) return failed("حاولنا نرجّع الشاشة الأصلية وما تأكدنا منها للحين، وبنحاول مرة ثانية لحالنا.");
        return done("كان تبديل الشاشة الرئيسية قد انقطع؛ رجّعنا الشاشة الأصلية وتأكدنا منها.");
    }

    /** 4.4: the trial passed (HomeStateProvider wrote it): the switch is done, as {@link #confirmOurs} */
    void confirmTrial() throws IOException {
        confirmOurs();
        try { store.put(HomeFails.FILE, ""); } catch (IOException ignored) { }
    }

    /**
     * 4.4, before any trial: the TV's own home is on, opens, and was seen in front. A TV where it does not is never switched: there would be nothing to give back. The setup's
     * page comes back after it.
     */
    boolean stockSeen() throws IOException {
        String stock = stockHome();
        if (stock.isEmpty()) return false;
        String pkg = stock.substring(0, stock.indexOf('/'));
        Set<String> off = packages("pm list packages -d");
        if (off == null) return false;
        if (off.contains(pkg)) sh.run("pm enable " + pkg);
        boolean seen = opens(pkg, stock);
        backToSetup();
        return seen;
    }

    /** the activity on the screen as Android says it; "" when it does not */
    String onScreen() throws IOException { return text("dumpsys activity activities | grep -E 'mResumedActivity|topResumedActivity' | head -n 1"); }

    /** a home that is on is opened (by its component when that is known) and seen in front; opened again when a page of ours is there instead (R-1033), never while it is only slow to start */
    boolean opens(String pkg, String component) throws IOException {
        boolean start = true;
        // R-1489, R-1498: by its component wherever the TV names it, and without the HOME category: from Android 11 on a start with that category is taken for the home whoever asks, by name
        // too, and one that dies at its start is then started again without end
        if (!component.startsWith(pkg + "/")) component = RescueHome.component(text(RescueHome.HOMES), pkg);
        for (int i = 0; i < 4; i++) {
            if (start) sh.run("am start -a android.intent.action.MAIN " + (component.startsWith(pkg + "/") ? "-n " + q(component) : "-c android.intent.category.HOME -p " + pkg));
            sleeper.sleep(2500);
            String top = onScreen();
            if (top.contains(" " + pkg + "/")) return true;
            start = top.contains(" " + SELF + "/");
        }
        return false;
    }

    /** rescueBack when there is nothing to give back: ours may be the home now */
    static final String NOT_OWED = "not owed";

    /** the TV's own home as a component: what the switch wrote down, else what is known or answers Home on this TV; "" when not known */
    String stockHome() throws IOException {
        String s = stockHome(null);
        return s != null ? s : "";
    }

    /** {@code res}: who answers Home, null: asked here when it is needed. Null: the TV did not say its packages */
    private String stockHome(String res) throws IOException {
        String stock = journal("stock");
        if (COMPONENT.matcher(stock).matches()) {
            if (!"disabled".equals(journal("stock_before"))) return stock;
            Set<String> off = packages("pm list packages -d");
            if (off == null) return null;
            if (!neverUsed(stock, off)) return stock;
        }
        Set<String> pk = packages("pm list packages");
        if (pk == null) return null;
        String own = ownHome(pk, res != null ? res : resolveHome());
        return own != null ? own : "";
    }

    /** R-1444: said where the TV has no home of its own that can come back: ours stays, and must not be removed */
    static final String NO_HOME = "ما فيه شاشة أصلية على هذا التلفزيون نرجع لها، فخلّينا تلفزيونك مكانها. لا تحذفه من الإعدادات قبل ما ترجع الأصلية، عشان ما يبقى التلفزيون بدون شاشة رئيسية.";

    /** R-1444: this home of the TV was removed for the user and is here again now. False: it was never away, it is none we know, or the TV would not */
    boolean returned(String pkg) throws IOException {
        Set<String> pk = packages("pm list packages");
        return pk != null && !pk.contains(pkg) && StockEnable.run(sh, pkg, sa.urtv.home.StockHome.known());
    }

    /** R-1444: the TV's own home for a give-back, as {@link #stockHome(String)}; where none is known and one was removed for the user, that one is brought back first */
    private String stockOrReturned(String res) throws IOException {
        String stock = stockHome(res);
        if (stock == null || !stock.isEmpty()) return stock;
        String gone = StockEnable.removed(sh, sa.urtv.home.StockHome.known(), "");
        return gone != null && returned(gone) ? stockHome(res) : stock;
    }

    /** a person asks for the TV's own home where none is: the known one that was removed for the user ({@code was} first) is here again and on. Home stays whose it was */
    boolean stockReturns(String was) throws IOException {
        String gone = StockEnable.removed(sh, sa.urtv.home.StockHome.known(), was);
        return gone != null && stockOnHomeStays(gone, sa.urtv.home.StockHome.known());
    }

    /** ours is the only home there is: the TV's own is neither here nor to be brought back */
    private boolean onlyOurs(String stock) throws IOException {
        if (!resolveHome().startsWith(SELF + "/")) return false;
        Set<String> pk = packages("pm list packages");
        return pk != null && (stock.isEmpty() ? otherHome(pk) == null : !pk.contains(stock.substring(0, stock.indexOf('/'))));
    }

    /** R-624: a give-back that did not work is really tried again by itself (SetupRecovery: a debt, or a switch still open; ours as the home that may stay only closes that switch) */
    private boolean triedAgain() throws IOException {
        HomeTrust t = trust();
        if (HomeBook.Tries.written(store) >= HomeBook.Tries.CAP) return false;
        return t.owed() || "switching".equals(journal("state")) && !(t.mayTake() && resolveHome().startsWith(SELF + "/"));
    }

    /**
     * 4.4, the rescue's part over adb (Rescue): the TV's own home gets Home back and is read back, and every app our setup turned off is turned on again. DONE only when both
     * were read back; anything else is tried again (SetupRecovery): an app that does not come on again stays in the list until it does or is gone from the TV. Home is moved only once:
     * a later try that finds the TV's own home in its place goes on with the rest. Where ours may be the home meanwhile (a new trial, a pass), nothing is moved.
     */
    Result rescueBack() throws IOException { return rescueBack(seen("")); }

    /** {@code was}: the debt this try was started for */
    Result rescueBack(HomeSwitch.Seen was) throws IOException {
        if (was.trust.mayAnswer() || !was.trust.same(trust())) return skipped(NOT_OWED);
        String stock = stockOrReturned(null);
        if (stock == null || stock.isEmpty()) return failed("ما عرفنا الشاشة الرئيسية الأصلية لهذا التلفزيون. افتح إعدادات التلفزيون، التطبيقات، ثم التطبيقات الافتراضية.");
        boolean home = homes.back(was, stock, journalHolder(stock), true);
        String notYet = homes.stockShut ? STOCK_NOT_SEEN : "حاولنا نرجّع الشاشة الأصلية وما تأكدنا منها للحين، وبنحاول مرة ثانية لحالنا.";
        if (!home && !was.trust.same(trust())) return failed(notYet);
        // the apps come on whether Home was read back or not: the remote, or the TV's own home, may be waiting for one of them
        List<String> ledger = turnedOff(store);
        for (String p : ledger) sh.run("pm enable " + p);
        Set<String> off = ledger.isEmpty() ? new HashSet<>() : packages("pm list packages -d");
        if (off != null) for (String p : ledger) if (off.contains(p)) sh.run("pm enable --user 0 " + p);
        if (off != null && !ledger.isEmpty()) off = packages("pm list packages -d");
        if (off == null) return failed("حاولنا نرجّع الشاشة الأصلية وما تأكدنا منها للحين، وبنحاول مرة ثانية لحالنا.");
        if (!home) return failed(notYet);
        if (!was.trust.same(trust())) return skipped(NOT_OWED);   // another try paid it, and the list may be a new setup's
        ledger.retainAll(off);
        store.put("disabled-by-us.txt", ledger.isEmpty() ? "" : String.join("\n", ledger) + "\n");
        clearFile("community-applied.txt");   // what is left of it is in the list above
        if (!ledger.isEmpty()) return failed("رجعت الشاشة الأصلية، وباقي تطبيقات ما رجعت تشتغل؛ سنعيد المحاولة تلقائياً.");
        return done("رجّعنا الشاشة الأصلية للتلفزيون وتأكدنا منها.");
    }

    // ---- the undo (optimize/restore.sh) ---------------------------------------------------------------------------------------------

    /**
     * In optimize/reset.sh's order: the home first (never leave the TV without one), then the apps in the ledger, the protected features (keep.sh),
     * the screensaver and the appops as they were, TCL's auto-start, the apps the setup installed (and nothing else), and the speed tweaks last.
     */
    Result undo() throws IOException {
        List<String> problems = new ArrayList<>();
        HomeSwitch.Seen was = seen(resolveHome());
        clearFile(HOME_WANTED);   // 4.4: the person wants the TV as it was: nothing brings our home back or re-applies its role
        clearFile(HOME_REAPPLIED);
        clearFile(SetupRunner.CLEARED);
        clearFile(HomeFails.FILE);   // 4.4 (step 88): a new start after «تراجع» begins with no memory of failed home switches
        String stock = stockOrReturned(was.home);
        if (stock == null) return failed("لم يقل التلفزيون قائمة تطبيقاته، فلم نمسّ الشاشة الرئيسية. جرّب التراجع مرة ثانية.");
        if (!stock.isEmpty()) {
            if (!homes.back(was, stock, journalHolder(stock), true)) problems.add(onlyOurs(stock) ? NO_HOME : triedAgain() ? "ما تأكدنا أن الشاشة الأصلية رجعت، ونعيد المحاولة وحدنا. إذا ما ظهرت اضغط تراجع مرة ثانية."
                : "ما تأكدنا من رجوع الشاشة الرئيسية الأصلية. إذا ما ظهرت اضغط تراجع مرة ثانية.");
        } else {
            problems.add(onlyOurs(stock) ? NO_HOME : "ما عرفنا الشاشة الرئيسية الأصلية، فاضغط زر الرئيسية؛ وإن لم يفتح شيء فاختر الشاشة من إعدادات التلفزيون (التطبيقات، التطبيقات الافتراضية).");
        }
        undoWatch();   // 4.4: the add-on's service, turned on by the setup, is turned off again (the list as the TV had it)
        // the apps our run turned off: the ledger, and the community list's own record (optimize/reset.sh hands community-applied.txt to restore.sh)
        List<String> ledger = turnedOff(store);
        for (String p : ledger) sh.run("pm enable " + p);
        Set<String> off = packages("pm list packages -d");
        if (off == null) {
            problems.add("أرجعنا التطبيقات لكن التلفزيون لم يؤكد القائمة؛ اضغط تراجع مرة ثانية.");
        } else {
            boolean again = false;
            for (String p : ledger) if (off.contains(p)) { sh.run("pm enable --user 0 " + p); again = true; }
            Set<String> off2 = again ? packages("pm list packages -d") : off;
            List<String> keep = new ArrayList<>();
            if (off2 == null) keep = ledger; else for (String p : ledger) if (off2.contains(p)) keep.add(p);
            StringBuilder b = new StringBuilder();
            for (String p : keep) b.append(p).append('\n');
            store.put("disabled-by-us.txt", b.toString());
            if (store.get("community-applied.txt") != null) {
                StringBuilder cb = new StringBuilder();
                for (String p : ledgerNames(store.get("community-applied.txt"))) if (keep.contains(p)) cb.append(p).append('\n');
                store.put("community-applied.txt", cb.toString());
            }
            if (!keep.isEmpty()) problems.add(keep.size() + " تطبيقاً لم يقبل التلفزيون تشغيله؛ جرّب التراجع مرة ثانية.");
        }
        // the protected features (optimize/reset.sh runs optimize/keep.sh here): only ever turned on; its own lines say what it found. Only after a
        // full setup (it saved backup.txt): the TV button's own setup never touched them, and its undo stays what it was
        String backup = store.get(SetupPrep.BACKUP);
        if (backup != null && !backup.isEmpty()) new SetupPrep(sh, store, out).keep();
        // the screensaver as the TV had it (null: it was never set)
        String before = store.get("screensaver-before.txt");
        if (before != null && !before.trim().isEmpty()) {
            String[] v = before.split("\n", -1);
            if (v.length >= 3) {
                String comps = v[0].trim(), enabled = v[1].trim();
                sh.run("settings delete secure screensaver_default_component");
                if (comps.equals("null") || comps.contains(SAVER + "/")) sh.run("settings delete secure screensaver_components");
                else if (comps.matches("[A-Za-z0-9_.$/,]+") && COMPONENT.matcher(comps.split(",")[0]).matches()) sh.run("settings put secure screensaver_components " + q(comps));
                if (enabled.equals("null")) sh.run("settings delete secure screensaver_enabled");
                else if (enabled.matches("[01]")) sh.run("settings put secure screensaver_enabled " + enabled);
                store.put("screensaver-before.txt", "");
                store.put("saver-owned.txt", "");   // 4.4 (R-475, SaverKeep.OWNED): the TV's own screensaver again: the keeper lets it be
            }
        }
        // the appops: only what we changed, back to the mode it had
        String exact = store.get("exact-alarm-appop.txt");
        if (exact != null && exact.trim().matches("ignore|deny|default|foreground")) {
            sh.run("appops set " + SELF + " SCHEDULE_EXACT_ALARM " + exact.trim());
            store.put("exact-alarm-appop.txt", "");
        }
        String mode = store.get("install-appop.txt");
        if (sdk() != KILLS && mode != null && mode.trim().matches("allow|ignore|deny|default|foreground")) sh.run("appops set " + SELF + " REQUEST_INSTALL_PACKAGES " + mode.trim());
        // TCL's auto-start, back to what each op had (autostart-before.txt)
        new SetupPrep(sh, store, out).autostartUndo();
        // the screensaver timeout a measurement stretched (a run cut while it was), and what this setup installed (installed-by-us.txt): only that is removed
        new SetupMeasure(sh, store, out, sleeper).putTimeoutBack();
        List<String> stay = new SetupInstall(sh, null, null, store, out, sleeper).undo();
        if (!stay.isEmpty()) problems.add("لم يقبل التلفزيون إزالة ما ثبّته الإعداد (" + String.join(" ", stay) + ")؛ اضغط تراجع مرة ثانية.");
        // the tweaks last, as optimize/reset.sh does: exactly what the TV had (tweaks-journal.txt); nothing when the app never changed one
        if (new SetupTweaks(sh, store, out).restore().status != Status.DONE) problems.add("لم يقبل التلفزيون إرجاع بعض إعدادات السرعة؛ اضغط تراجع مرة ثانية.");
        if (!problems.isEmpty()) return failed(String.join(" ", problems));
        // #89: no record of ours at all (no list, no backup): it was set up from a computer, and what that turned off is not ours to name. Never «as it was» then
        if ((backup == null || backup.isEmpty()) && RescuePlan.unknownOff(ledger, off) > 0) return done("رجّعنا الشاشة الأصلية. " + RescuePlan.NO_RECORD);
        return done("رجّعنا تلفزيونك كما كان. تطبيق تلفزيونك يبقى مثبتاً؛ تقدر تحذفه من إعدادات التلفزيون (التطبيقات).");
    }
    // ---- «تخلّص من واجهة المصنع» (asked for from the settings): turning the stock interface off from the TV, and giving it back --------------------------

    /** what the step wrote: «on <stamp>» while the stock interface is off by this step, «off <stamp>» after the one-press restore */
    static final String FACTORY = "factory-off.txt";

    /** What the step would do on this TV (nothing changed): the reason it refuses, or the plan. */
    static final class FactoryOffer {
        final String refusal;          // null: it may go on
        final String stock;            // the stock home's component ("" when unknown)
        final List<String> packages;   // what would be turned off, in the order it is done: the stock home first, then the safe list on this TV
        FactoryOffer(String refusal, String stock, List<String> packages) { this.refusal = refusal; this.stock = stock; this.packages = packages; }
    }

    /**
     * Offered only when it is safe, else the reason in plain words: the setup wizard owns the saved Wi-Fi (turning it off would lose the network: the person forgets and
     * rejoins it in the TV's settings first, as for the home switch); the safety switch cannot be set (an alarm that puts the stock home back); the stock home is not known;
     * the TV did not say what is installed. Never touches the protected features (SetupLists.KEEP): the list is the safe list and the stock home, nothing else.
     */
    FactoryOffer factoryOffer() throws IOException {
        Set<String> pk = packages("pm list packages"), off = packages("pm list packages -d");
        if (pk == null || off == null) return new FactoryOffer("التلفزيون لم يقل أي تطبيقاته مثبّتة وأيها موقوف، فما نقدر نقول وش بنوقف. جرّب مرة ثانية.", "", new ArrayList<String>());
        // 4.4 (R7): only where Home does not open ours without it (the switch, the add-on's watch included, failed: HomeFails), and only with the rescue's fallback home
        if (HomeFails.count(store.get(HomeFails.FILE)) < 1) return new FactoryOffer(RescueHome.NOT_NEEDED, "", new ArrayList<String>());
        if (!pk.contains(RescueHome.PKG)) return new FactoryOffer(RescueHome.NEED, "", new ArrayList<String>());
        if (RescueHome.old(text(RescueHome.HEARS))) return new FactoryOffer(RescueHome.OLD, "", new ArrayList<String>());   // R-1486: the update screen brings all our apps to one build
        if (!trust().mayTake()) return new FactoryOffer(NEEDS_TRIAL, "", new ArrayList<String>());   // R-1528: ours may not hold Home here yet, so nothing could be turned off
        String stock = ownHome(pk, resolveHome());   // R-620
        if (keepsOwnHome() || !testedFirmware()) return new FactoryOffer(HomeKeep.NO_FACTORY, "", new ArrayList<String>());
        if (stock == null || stock.isEmpty()) return new FactoryOffer("ما عرفنا ما الشاشة الرئيسية الأصلية لهذا التلفزيون، فما نعطّل شيئاً.", "", new ArrayList<String>());
        if (wizardOwnsWifi())
            return new FactoryOffer("وسيط الإعداد في هذا التلفزيون يملك شبكة الواي فاي المحفوظة، وتعطيله يضيّع الشبكة. انسَ الشبكة وأعد الاتصال بها من إعدادات التلفزيون، ثم جرّب.", stock, new ArrayList<String>());
        if (!deadman.arm(30)) return new FactoryOffer("ما نقدر نضبط مفتاح الأمان (منبّه يرجّع الشاشة الأصلية) على هذا التلفزيون، فما نعطّلها.", stock, new ArrayList<String>());
        deadman.disarm();
        List<String> plan = new ArrayList<>();
        String stockPkg = stock.substring(0, stock.indexOf('/'));
        if (!off.contains(stockPkg)) plan.add(stockPkg);
        for (String p : filterSafe(SetupLists.SAFE)) if (pk.contains(p) && !off.contains(p) && !plan.contains(p)) plan.add(p);
        return new FactoryOffer(null, stock, plan);
    }

    /** true while the step's mark says the stock interface is off by it */
    boolean factoryIsOff() { String f = store.get(FACTORY); return f != null && f.startsWith("on"); }

    /**
     * Turns the stock interface off, in this order: the offer is checked again; the home is switched to ours (home(): its own safety switch, wizard rules and journal); the stock
     * home, if it is still on, is written into the ledger BEFORE it is turned off; then the safe list (debloat(): its input guard, its ledger). «disabled-by-us.txt» is the
     * ledger of everything this step and the setup turned off, and the one list the restore turns back on. Disable only: nothing is ever uninstalled.
     */
    Result factoryOff() throws IOException {
        FactoryOffer o = factoryOffer();
        if (o.refusal != null) return failed(o.refusal);
        String stockPkg = o.stock.substring(0, o.stock.indexOf('/'));
        // 4.3.6 (review F2): the TV is asked before anything changes; a stock home that opens the TV's Settings or channels is never turned off
        Set<String> handlers = InputGuard.handlers(text(InputGuard.HANDLERS));
        if (handlers == null) return failed(InputGuard.HANDLERS_SAID);
        if (handlers.contains(stockPkg)) return failed("واجهة المصنع في هذا التلفزيون هي اللي تفتح إعداداته أو قنواته، فما عطّلناها. ما تغيّر شيء.");
        // 4.4 (R7): the rescue's fallback home is armed and read back BEFORE the stock home goes; not armed: put back, nothing else changed
        String answers = text(RescueHome.HOMES);
        boolean net = RescueHome.armed(answers), held = SELF.equals(roleNow());   // R-1528: how it was
        List<String> listed = ledgerNames(store.get("disabled-by-us.txt"));
        sh.run(RescueHome.ARM);
        if (!RescueHome.armed(text(RescueHome.HOMES))) { if (!net) sh.run(RescueHome.DISARM); return failed(RescueHome.NOT_ARMED); }   // R-1580: on before this step: it stays
        boolean stockWasOn = o.packages.contains(stockPkg);   // the offer lists it only when it was on: what this step turns off is in the ledger, whoever runs the command
        if (stockWasOn) remember(ledgerNames(store.get("disabled-by-us.txt")), java.util.Collections.singletonList(stockPkg));   // written BEFORE any command
        Result h = home();
        if (watchFor != null) h = keyStays(held);
        String mark = store.get(FACTORY);
        if (h.status == Status.FAILED) return nothingOff(h, stockPkg, listed, net, mark);
        Set<String> off = packages("pm list packages -d");
        if (off == null) return failed("لم يقل التلفزيون أي التطبيقات عنده وأيها موقوف أصلاً، فما أوقفنا شيئاً (ما نقدر نرجعها بدقة). جرّب مرة ثانية.");   // R-1580: no answer is not a yes. The list and the rescue's screen stay
        // R-1580: before the stock home goes: the list step takes minutes, and a power cut there left no «رجّع واجهة المصنع» and no count of failed starts (review F2: also when that step failed)
        store.put(FACTORY, "on " + stamp + "\n");
        if (!off.contains(stockPkg)) {
            String holds = resolveHome();
            if (holds.startsWith(SELF + "/")) homes.stockOff(seen(holds), stockPkg);   // never while the TV has no other home in front
            off = packages("pm list packages -d");
            if (off == null || !off.contains(stockPkg)) return nothingOff(failed("ما قبل التلفزيون إيقاف الشاشة الأصلية. ما تغيّر شيء مهم؛ زر رجّع واجهة المصنع يرجّع كل ما أوقفناه."), stockPkg, listed, net, mark);
        }
        Result d = debloat();
        if (d.status == Status.FAILED) return d;
        return done("عطّلنا واجهة المصنع (تعطيل لا حذف). زر رجّع واجهة المصنع يرجّعها بضغطة وحدة.");
    }

    /**
     * R-1528: the switch inside the factory step asks for the add-on's Home watch, which only the setup can set up (SetupRunner): here nobody waits for it. Ours held Home before the step:
     * it stays so; else the TV's own home gets Home back. Said in plain words, with the way on.
     */
    private Result keyStays(boolean held) throws IOException {
        String[] w = watchFor;
        watchFor = null;
        if (!held) return abort(w[0], w[1], w[2], KEY_STAYS, false, " " + ADDON_FIRST);
        confirmOurs();
        return failed(KEY_STAYS + " " + ADDON_FIRST);
    }

    static final String KEY_STAYS = "زر الرئيسية ما زال يفتح الشاشة الأصلية، فما عطّلناها.", ADDON_FIRST = "شغّل إضافات تلفزيونك من إعداد تلفزيوني أول، وبعدها ارجع هنا.";

    /** R-1528: the factory step ends and the TV's own home was never turned off: its name leaves our list, the step's mark ({@code mark}: before it) goes back, and the rescue's screen goes where this step turned it on and nothing needs it */
    private Result nothingOff(Result said, String stockPkg, List<String> listed, boolean net, String mark) throws IOException {
        Set<String> off = packages("pm list packages -d");
        if (off == null || off.contains(stockPkg)) return said;   // it is off, or the TV does not say: all of it stays
        if (!listed.contains(stockPkg)) {
            StringBuilder b = new StringBuilder();
            for (String p : ledgerNames(store.get("disabled-by-us.txt"))) if (!p.equals(stockPkg)) b.append(p).append('\n');
            store.put("disabled-by-us.txt", b.toString());
        }
        store.put(FACTORY, mark == null ? "" : mark);
        if (!net) homes.unarm();
        return said;
    }

    /**
     * «رجّع واجهة المصنع»: EXACTLY the ledger comes back, and the stock home: the stock home is given Home again and checked, then every package of «disabled-by-us.txt» is
     * enabled and the list is read back from the TV (one that did not come back stays in the ledger for the next try). Nothing else is touched: no app of ours is
     * removed, the protected features and the tweaks are left as they are (this is not the setup's full undo).
     */
    Result restoreFactory() throws IOException {
        List<String> problems = new ArrayList<>();
        HomeSwitch.Seen was = seen(resolveHome());
        String stock = stockOrReturned(was.home);   // R-620
        if (stock == null) return failed("لم يقل التلفزيون قائمة تطبيقاته، فلم نمسّ شيئاً. اضغط رجّع واجهة المصنع مرة ثانية.");
        if (!stock.isEmpty()) {
            if (!homes.back(was, stock, journalHolder(stock), true)) problems.add(onlyOurs(stock) ? NO_HOME : triedAgain() ? "ما تأكدنا أن الشاشة الأصلية رجعت، ونعيد المحاولة وحدنا."
                : "ما تأكدنا من رجوع الشاشة الأصلية. اضغط رجّع واجهة المصنع مرة ثانية.");
        } else {
            problems.add(onlyOurs(stock) ? NO_HOME : "ما عرفنا الشاشة الأصلية؛ اضغط زر الرئيسية، وإن لم يفتح شيء فاختر الشاشة من إعدادات التلفزيون.");
        }
        List<String> ledger = ledgerNames(store.get("disabled-by-us.txt"));
        for (String p : ledger) sh.run("pm enable " + p);
        Set<String> off = packages("pm list packages -d");
        List<String> keep = new ArrayList<>();
        if (off == null) { keep.addAll(ledger); problems.add("أرجعنا التطبيقات لكن التلفزيون لم يؤكد القائمة؛ اضغط رجّع واجهة المصنع مرة ثانية."); }
        else for (String p : ledger) if (off.contains(p)) keep.add(p);
        StringBuilder b = new StringBuilder();
        for (String p : keep) b.append(p).append('\n');
        store.put("disabled-by-us.txt", b.toString());
        if (!keep.isEmpty() && off != null) problems.add(keep.size() + " تطبيقاً لم يقبل التلفزيون تشغيله؛ جرّب مرة ثانية.");
        if (problems.isEmpty()) { store.put(FACTORY, "off " + stamp + "\n"); }   // 4.4 (R7), R-1461: the rescue's own screen went in homes.back, and only when the TV's home was seen to stand
        if (!problems.isEmpty()) return failed(String.join(" ", problems));
        return done("رجّعنا واجهة المصنع وكل ما أوقفناه.");
    }
}
