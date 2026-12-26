package sa.urtv.home.setup;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The speed and memory tweaks of optimize/tweaks.sh, ported line by line, with the same journal (tweaks-journal.txt, and tweaks-journal.done once it
 * was put back): animations at half length, the Play Store kept from running in the background, app caches trimmed only when storage is low, our two
 * apps compiled ahead of time (Android 7 and newer; whole where 1 GB is free, else from their profile; undone with --reset). The
 * cached-app freezer is no longer set (tweaks.sh, 4.2: one report linked it to apps hanging after standby): apply leaves it and does not record it,
 * but a TV an older run set gets its original back. The Play Store's standby bucket is set on Android 11 and newer only (on 9 and 10 it did not hold). What the TV had is recorded BEFORE anything is changed; only the word «null» the TV prints means «not set», an empty or
 * failed read is «unknown» and is never written as null (a restore would delete the TV's real value), and a setting whose original is unknown is not
 * changed. Every value is read back. device_config needs Android 10 (SDK 29), standby buckets Android 9 (28), the «restricted» bucket Android 11 (30).
 * CACHED_LIMIT is not offered here (tweaks.sh keeps it opt-in). The screen's lines are in Arabic; the commands and the journal are the script's, to
 * the letter (the parity test: tests/setup_tweaks_test.py).
 */
final class SetupTweaks {
    static final String JOURNAL = "tweaks-journal.txt", JOURNAL_DONE = "tweaks-journal.done", PS = "com.android.vending";
    static final String HEADER = "# what the TV had before optimize/tweaks.sh apply (null: it was not set; unknown: it could not be read, so it was not changed); optimize/tweaks.sh restore puts exactly this back";

    private final SetupTv tv;
    private final SetupEngine.Store store;
    private final SetupEngine.Out out;
    private int sdk;
    private String sdkSay;
    private final List<String> keys = new ArrayList<>(Arrays.asList("window_animation_scale", "transition_animation_scale", "animator_duration_scale", "cached_apps_freezer", "max_cached_processes"));
    private final List<String> psKeys = new ArrayList<>(Arrays.asList("standby_bucket", "appop_RUN_IN_BACKGROUND", "appop_RUN_ANY_IN_BACKGROUND"));
    private final List<String> skipped = new ArrayList<>();
    private String bucket;

    SetupTweaks(SetupEngine.Shell sh, SetupEngine.Store store, SetupEngine.Out out) {
        this.tv = new SetupTv(sh);
        this.store = store;
        this.out = out;
    }

    /** apply: what apply records and sets; restore: everything a journal may hold. */
    private void init(boolean apply) throws IOException {
        String s = tv.text("getprop ro.build.version.sdk").replaceAll("[^0-9]", "");
        sdkSay = s.isEmpty() ? "unknown" : s;
        try { sdk = s.isEmpty() ? 0 : Integer.parseInt(s); } catch (NumberFormatException e) { sdk = 0; }
        if (sdk < 29) { keys.remove("max_cached_processes"); skipped.add("max_cached_processes: device_config needs Android 10 (this TV is SDK " + sdkSay + ")"); }
        bucket = sdk >= 30 ? "restricted" : "rare";
        if (sdk < 28) { psKeys.remove("standby_bucket"); skipped.add("standby_bucket: standby buckets need Android 9 (this TV is SDK " + sdkSay + ")"); }
        // Android 9 and 10: not asked for a bucket at all (only apply; a restore still puts back a bucket an older run recorded)
        if (apply && sdk < 30 && sdk >= 28) { psKeys.remove("standby_bucket"); skipped.add("standby_bucket: the Play Store's standby bucket is only set on Android 11 and newer (this TV is SDK " + sdkSay + ")"); }
        if (sdk < 24) skipped.add("compile: cmd package compile needs Android 7 (this TV is SDK " + sdkSay + ")");
    }

    /** Our two apps, compiled ahead of time by apply (journaled as compiled_<package>), back to «as installed» by restore. */
    static final String[] OURS = {"sa.urtv.home", "sa.urtv.screensaver"};
    /** R-1041: on the page of every setup, so in a person's words, no megabytes */
    static final String ENOUGH_SPACE = "المساحة في تلفزيونك تكفي.", LOW_SPACE = "المساحة قليلة، فنظّفنا الملفات المؤقتة.";
    /** one of OURS in the person's words (R-1005: the page showed the package's name) */
    private static String named(String p) { return p.equals(OURS[1]) ? "شاشة التوقف" : "تلفزيونك"; }

    /**
     * tweaks.sh's compile step (Android 7 / SDK 24 and newer): a sideloaded app runs on the JIT until Android's idle job compiles it. Only an app on
     * the TV, and only a «Success» (or a compile still going, below) is journaled; anything else is said and left to Android (nothing to put back). Never a failure of the step.
     * 4.4 speed 10: right after an install there is no profile yet, so «speed-profile» compiles next to nothing: with 1 GB free or more (the compiled code
     * takes room) the whole app is compiled (-m speed). That can take minutes; a command silent for 60 s is cut off, and one longer than 120 s ends the paired
     * route (PairHost.RUN_MS): a dot is printed every 5 s, and after 90 s only the waiting ends («Still»): the TV's package service goes on by itself.
     * R-1037: its answer goes through «cat», never straight to us: the TV's package service holds the command's own output open until the compile ends, so after «Still» the
     * line to the TV stayed silent for 60 s more, was taken for lost, and the whole step began again, three times, on every TV that needs more than 150 s for it.
     */
    static String compileCmd(String p, boolean room) {
        return room ? "cmd package compile -m speed -f " + p + " 2>&1 < /dev/null | cat & p=$!; n=0; while kill -0 $p 2> /dev/null; do n=$((n+1)); [ $n -le 18 ] || { kill $p; echo Still; p=; break; }; echo .; sleep 5; done; [ -z \"$p\" ] || wait $p"
                    : "cmd package compile -m speed-profile -f " + p + " 2>&1";
    }

    private void compileOurs(boolean room) throws IOException {
        if (sdk < 24) { out.line("تطبيقاتنا: ما جهّزناها مسبقاً (يحتاج أندرويد 7، وهذا التلفزيون SDK " + sdkSay + ")."); return; }
        for (String p : OURS) {
            if (!tv.installed(p)) continue;
            boolean whole = room;
            String r;
            try { r = tv.text(compileCmd(p, whole)); }
            catch (IOException e) {   // an add-on older than this home does not know the longer command (PairGuard): the one it knows; a lost connection says so again
                if (!whole) throw e;
                whole = false;
                r = tv.text(compileCmd(p, false));
            }
            boolean ok = false, still = false;
            for (String l : r.split("\n")) { if (l.equals("Success")) ok = true; if (l.equals("Still")) still = true; }
            if (ok || still) jset("compiled_" + p, whole ? "speed" : "speed-profile");   // «Still» too: it ends later, and the undo must know
            if (!ok && still) out.line("التلفزيون يخلّص تجهيز " + named(p) + " بنفسه.");
            else if (ok) out.line("جهّزنا " + named(p) + " عشان الفتح يصير أسرع.");
            else out.line("ما قدرنا نجهّز " + named(p) + " الحين، والتلفزيون يكمّل التجهيز بنفسه بعدين.");
        }
    }

    /** The undo of compileOurs: back to how it was installed. */
    private void resetOurs() throws IOException {
        for (String p : OURS) {
            if (jget("compiled_" + p).isEmpty()) continue;
            tv.text("cmd package compile --reset " + p + " 2>&1");
            out.line("رجّعنا تجهيز " + named(p) + " زي ما كان.");
        }
    }

    /** The keys apply records and sets: the freezer is no longer one of them. */
    private List<String> applyKeys() {
        List<String> a = new ArrayList<>(keys);
        a.remove("cached_apps_freezer");
        return a;
    }

    private boolean hasKey(String k) { return keys.contains(k) || psKeys.contains(k); }

    static String getcmd(String k) { return k.equals("max_cached_processes") ? "device_config get activity_manager " + k : "settings get global " + k; }

    static String putcmd(String k, String v) {
        if (k.equals("max_cached_processes")) return v.equals("null") ? "device_config delete activity_manager " + k : "device_config put activity_manager " + k + " " + v;
        return v.equals("null") ? "settings delete global " + k : "settings put global " + k + " " + v;
    }

    /** What the TV says for a setting; «unknown» when it said nothing (never «null»: that word is only the TV's own). */
    String tvget(String k) throws IOException {
        String v = tv.tail1(getcmd(k));
        return v.isEmpty() ? "unknown" : v;
    }

    static String bucketName(String n) {
        switch (n) {
            case "5": return "exempted";
            case "10": return "active";
            case "20": return "working_set";
            case "30": return "frequent";
            case "40": return "rare";
            case "45": return "restricted";
            case "50": return "never";
            default: return "unknown";
        }
    }

    String psget(String k) throws IOException {
        if (k.equals("standby_bucket")) return bucketName(tv.tail1("am get-standby-bucket " + PS).replaceAll("[^0-9]", ""));
        String op = k.substring("appop_".length());
        String o = SetupTv.head1of(tv.text("appops get " + PS + " " + op));
        if (o.startsWith("No operations")) return "default";
        if (o.startsWith(op + ": ")) {
            o = o.substring(o.indexOf(": ") + 2);
            int cut = o.length();
            for (char c : new char[] {';', ',', ' '}) { int i = o.indexOf(c); if (i >= 0 && i < cut) cut = i; }
            o = o.substring(0, cut);
            return o.matches("[a-z_]+") ? o : "unknown";
        }
        return "unknown";
    }

    static String psput(String k, String v) {
        return k.equals("standby_bucket") ? "am set-standby-bucket " + PS + " " + v : "cmd appops set " + PS + " " + k.substring("appop_".length()) + " " + v;
    }

    private boolean testBuild() throws IOException {
        for (String l : tv.text("getprop ro.build.type").split("\n")) if (l.equals("userdebug") || l.equals("eng")) return true;
        return false;
    }

    // ---- the journal ----------------------------------------------------------------------------------------------------------------

    private static boolean present(String text) { return text != null && !text.isEmpty(); }

    String jget(String k) {
        String j = store.get(JOURNAL);
        if (j == null) return "";
        for (String l : j.split("\n", -1)) if (l.startsWith(k + "=")) return l.substring(k.length() + 1);
        return "";
    }

    private void jset(String k, String v) throws IOException {
        String j = store.get(JOURNAL);
        if (j == null) j = "";
        StringBuilder b = new StringBuilder();
        boolean found = false;
        for (String l : j.split("\n", -1)) {
            if (l.isEmpty()) continue;
            if (l.startsWith(k + "=")) { b.append(k).append('=').append(v).append('\n'); found = true; }
            else b.append(l).append('\n');
        }
        if (!found) b.append(k).append('=').append(v).append('\n');
        store.put(JOURNAL, b.toString());
    }

    /** What the journal has; an «unknown» one is read again (the TV's value was never touched, so it is still the original). */
    private String original(String k, boolean ps) throws IOException {
        String o = jget(k);
        if (o.isEmpty() || o.equals("unknown")) {
            o = ps ? psget(k) : tvget(k);
            if (!o.equals("unknown")) jset(k, o);
        }
        return o.isEmpty() ? "unknown" : o;
    }

    // ---- apply ----------------------------------------------------------------------------------------------------------------------

    SetupEngine.Result apply() throws IOException {
        init(true);
        List<String> cmds = new ArrayList<>(), want = new ArrayList<>(), psWant = new ArrayList<>();
        if (!present(store.get(JOURNAL))) {   // the first apply records what the TV had; a later one keeps that record
            StringBuilder b = new StringBuilder(HEADER).append('\n');
            for (String k : applyKeys()) b.append(k).append('=').append(tvget(k)).append('\n');
            for (String k : psKeys) b.append(k).append('=').append(psget(k)).append('\n');
            for (String sk : skipped) b.append("skipped_").append(sk, 0, sk.indexOf(':')).append('=').append(sk.substring(sk.indexOf(": ") + 2)).append('\n');
            store.put(JOURNAL_DONE, "");
            store.put(JOURNAL, b.toString());
        }
        if (hasKey("standby_bucket")) {
            String o = original("standby_bucket", true);
            if (o.equals("exempted")) out.line("متجر Play مستثنى من وضع الاستعداد في هذا التلفزيون، فتركناه كما هو.");
            else if (o.equals("unknown")) out.line("لم يقل التلفزيون وضع الاستعداد لمتجر Play، فتركناه كما هو (لا شيء نرجعه).");
            else { cmds.add(psput("standby_bucket", bucket)); psWant.add("standby_bucket=" + bucket); }
        } else {
            out.line("وضع الاستعداد لمتجر Play: تركناه (نضبطه على أندرويد 11 أو أحدث فقط، وهذا التلفزيون SDK " + sdkSay + ").");
        }
        for (String op : new String[] {"RUN_IN_BACKGROUND", "RUN_ANY_IN_BACKGROUND"}) {
            if (original("appop_" + op, true).equals("unknown")) out.line("لم يقل التلفزيون إذن متجر Play بالعمل في الخلفية (" + op + ")، فتركناه كما هو (لا شيء نرجعه).");
            else { cmds.add(psput("appop_" + op, "deny")); psWant.add("appop_" + op + "=deny"); }
        }
        for (String k : new String[] {"window_animation_scale", "transition_animation_scale", "animator_duration_scale"}) change(k, "0.5", cmds, want);
        if (!hasKey("max_cached_processes")) out.line("عدد التطبيقات المغلقة في الذاكرة: تركناه (يحتاج أندرويد 10، وهذا التلفزيون SDK " + sdkSay + ").");
        else change("max_cached_processes", "null", cmds, want);   // Android's own limit (undoes an older run; the journal has the original)
        // the freezer: a TV an older run set (its journal has the original) gets that back now; a TV that never had it set is not touched
        String fz = jget("cached_apps_freezer");
        if (fz.matches("null|[A-Za-z0-9_.-]+") && !fz.equals("unknown")) { cmds.add(putcmd("cached_apps_freezer", fz)); want.add("cached_apps_freezer=" + fz); }
        // trimming throws away every app's cache: only worth it when storage is short (under 1 GB, or under 10%)
        String[] w = tv.tail1("df -k /data 2> /dev/null | tail -n 1").trim().split("\\s+");
        String total = w.length > 1 ? w[1] : "", avail = w.length > 3 ? w[3] : "";
        boolean room = false;   // 1 GB free or more (unknown: no)
        if (total.matches("[0-9]+") && avail.matches("[0-9]+") && Long.parseLong(total) > 0) {
            long t = Long.parseLong(total), a = Long.parseLong(avail);
            room = a >= 1048576;
            if (a < 1048576 || a * 10 < t) {
                cmds.add("pm trim-caches 999G");
                out.line(LOW_SPACE);
            } else {
                out.line(ENOUGH_SPACE);
            }
        } else {
            out.line("لم يقل التلفزيون مساحة التخزين، فتركنا الملفات المؤقتة للتطبيقات.");
        }
        for (String c : cmds) tv.run(c);
        boolean bad = readBack(want, psWant);
        compileOurs(room);
        if (bad) return new SetupEngine.Result(SetupEngine.Status.FAILED, "سرّعنا التلفزيون، لكنه لم يقبل بعض القيم. زر التراجع يرجع ما تغيّر.");
        return new SetupEngine.Result(SetupEngine.Status.DONE, "سرّعنا التلفزيون: حركات أقصر، ومتجر Play لا يعمل في الخلفية. زر التراجع يرجعها كما كانت.");
    }

    private void change(String k, String v, List<String> cmds, List<String> want) throws IOException {
        if (original(k, false).equals("unknown")) { out.line("لم يقل التلفزيون قيمة " + k + "، فتركناها كما هي (لا شيء نرجعه)."); return; }
        cmds.add(putcmd(k, v));
        want.add(k + "=" + v);
    }

    /** Every value read back: a setting the TV did not take is said (and makes the step a failure); the standby bucket of a test build is the system's. */
    private boolean readBack(List<String> want, List<String> psWant) throws IOException {
        boolean bad = false;
        for (String kv : want) {
            String k = kv.substring(0, kv.indexOf('=')), v = kv.substring(kv.indexOf('=') + 1), got = tvget(k);
            if (!got.equals(v)) { out.line("التلفزيون لم يقبل " + k + " (طلبنا " + v + "، ويقول " + got + ")."); bad = true; }
        }
        for (String kv : psWant) {
            String k = kv.substring(0, kv.indexOf('=')), v = kv.substring(kv.indexOf('=') + 1), got = psget(k);
            if (!got.equals(v) && !(k.startsWith("appop_") && v.equals("allow") && got.equals("default"))) {   // allow IS the default for these appops: the same thing
                if (k.equals("standby_bucket") && testBuild()) out.line("وضع الاستعداد لمتجر Play يبقى " + got + " في نسخة الاختبار هذه من النظام: النظام يحتفظ به.");
                else { out.line("التلفزيون لم يقبل " + k + " (طلبنا " + v + "، ويقول " + got + ")."); bad = true; }
            }
        }
        return bad;
    }

    // ---- restore (the undo) -----------------------------------------------------------------------------------------------------------

    /**
     * The values the journal recorded, exactly (null: deleted). With no journal the app never changed a tweak, so nothing is written (tweaks.sh
     * would write Android's defaults there; the app has nothing of its own to undo). A refused value keeps the journal for the next undo.
     */
    SetupEngine.Result restore() throws IOException {
        if (!present(store.get(JOURNAL))) return new SetupEngine.Result(SetupEngine.Status.DONE, "");
        init(false);
        List<String> cmds = new ArrayList<>(), want = new ArrayList<>(), psWant = new ArrayList<>();
        for (String k : keys) {
            String o = jget(k);
            if (k.equals("cached_apps_freezer") && o.isEmpty()) continue;   // not set by this version (no line in the journal): nothing to put back
            if (o.equals("unknown") || o.isEmpty()) out.line("لم نسجّل قيمة " + k + " الأصلية (لم يقلها التلفزيون)، فتركناها كما هي.");
            else if (o.matches("null|[A-Za-z0-9_.-]+")) { cmds.add(putcmd(k, o)); want.add(k + "=" + o); }
            else out.line("القيمة المسجّلة لـ " + k + " ليست مما نرجعه، فتركناها كما هي.");
        }
        for (String k : psKeys) {
            String o = jget(k);
            if (k.equals("standby_bucket") && o.isEmpty() && !jget("skipped_standby_bucket").isEmpty()) continue;   // apply never touched it (Android 9 and 10)
            if (o.equals("exempted")) continue;
            if (o.matches("[a-z_]+") && !o.equals("unknown")) { cmds.add(psput(k, o)); psWant.add(k + "=" + o); }
            else out.line("لم نسجّل قيمة " + k + " الأصلية (لم يقلها التلفزيون)، فتركناها كما هي.");
        }
        out.line("نرجع إعدادات السرعة كما كانت في التلفزيون.");
        for (String c : cmds) tv.run(c);
        boolean bad = readBack(want, psWant);
        resetOurs();
        if (!bad) {
            store.put(JOURNAL_DONE, store.get(JOURNAL));
            store.put(JOURNAL, "");
            return new SetupEngine.Result(SetupEngine.Status.DONE, "");
        }
        return new SetupEngine.Result(SetupEngine.Status.FAILED, "لم يقبل التلفزيون إرجاع بعض إعدادات السرعة؛ اضغط تراجع مرة ثانية.");
    }
}
