package sa.urtv.home.phone;

/** «تحديث تلفزيوني», every sentence the owner reads, in one place (the tests hold the exact words). No Android in here. */
public final class UpdateText {
    public static final String TITLE = "تحديث تلفزيوني";
    public static final String CHECK = "تحقق من التحديث";
    public static final String OFFLINE = "ما فيه اتصال بالإنترنت";
    public static final String REPO = "github.com/tshi-dev/UrTV";
    /** The three lines for an update that did not go through: the Downloader code, which every person used once to install us (R-1020; it named an AI assistant before). The address goes small under them. */
    public static final String AI_MESSAGE = "التحديث من هنا ما مشى على هذا التلفزيون.\nافتح تطبيق Downloader، اكتب 9378345 وثبّت.\nإعداداتك تبقى مثل ما هي.";
    public static final String NEED_PERMISSION = "لازم تسمح لتطبيق تلفزيونك بتثبيت التحديثات.";
    public static final String OPEN_PERMISSION = "فتح شاشة السماح";
    public static final String WORKING = "جاري التحقق…";
    public static final String DOWNLOADING = "ننزّل التحديث ونتأكد منه…";
    /** R-1670: the line broke during the download, which goes on by itself */
    public static final String WEAK = "الإنترنت ضعيف، ونكمّل من حيث وقفنا";
    public static final String CONFIRM = "أكّد التثبيت على شاشة أندرويد بالريموت.";
    public static final String SHOW_CONFIRM = "اعرض شاشة التثبيت";
    public static final String NOT_DONE = "ما تم التحديث";
    public static final String DECLINED = "ألغيت التثبيت.";

    /** R-288: what failed, in a plain sentence (the failure screen says it first, the AI assistant line last). One %s: the file's name. */
    public static final String DOWNLOAD_FILE = "تعذّر تنزيل ملف %s", DOWNLOAD = "تعذّر تنزيل ملف التحديث", NETWORK = "التلفزيون غير متصل بالواي فاي أو الإيثرنت",
            STORAGE = "المساحة ما تكفي على التلفزيون", SIGNATURE = "الملف لا يطابق توقيع التطبيق", OTHER_APP = "الملف مو للتطبيق المطلوب",
            UNREADABLE = "تعذّرت قراءة الملف", NOT_NEWER = "الملف مو أحدث من المثبّت", PERMISSION = "تعذّر فتح شاشة السماح بالتثبيت",
            UNEXPECTED = "صار خطأ وقت التحديث", NOTHING = "ما وصلت ملفات للتحديث", RECORD = "تعذّر حفظ سجل التحديث",
            BLOCKED = "نظام التلفزيون يمنع التثبيت", INSTALLER_REFUSED = "رفض مثبّت أندرويد الملف", CONFLICT = "الملف يتعارض مع نسخة مثبّتة",
            INCOMPATIBLE = "الملف لا يناسب هذا الجهاز";

    private UpdateText() { }

    /** The version inside an Arabic line, isolated so its digits and dot keep together. */
    private static String isolate(String s) { return "⁧" + s + "⁩"; }

    /** The sentences with the version in them (and the failed step's): the Arabic templates, one %s each (Tr.format, as «اللغة» writes them). */
    public static final String INSTALLED = "الإصدار المثبّت %s", UP_TO_DATE = "تلفزيونك محدّث: %s", AVAILABLE = "فيه تحديث جديد", OFFERED = "فيه نسخة أحدث من اللي عندك", ASKS = "أندرويد بيسألك عن كل تطبيق. وافق كل مرة وانتظر لين ترجع الشاشة.",
            BEHIND = "باقي ما تحدّث: %s", BEHIND_WHY = "تلفزيونك على آخر نسخة، وهذا بس يلحقها. إعداداتك تبقى مثل ما هي.",
            STEP_OF = "%s من %s: %s", AGREE = "إذا سألك أندرويد، وافق وانتظر.", GO_ON = "كمّل",
            DONE = "تم التحديث ✓ %s", FAILED_STEP = "الخطوة: %s";

    /**
     * How a screen says a sentence (docs/ENGLISH.md): the Arabic itself by default; UpdateActivity passes the home's S.tv, which with «اللغة»
     * English gives the table's words (i18n/en/home.tsv). Plain Java: Tr does the filling in, byte for byte the old concatenation.
     */
    public interface Say { String t(String ar, Object... args); }
    public static final Say ARABIC = (ar, args) -> sa.urtv.home.Tr.t(sa.urtv.home.Tr.AR, null, ar, args);

    public static String installed(String version) { return installed(version, ARABIC); }
    public static String installed(String version, Say say) { return say.t(INSTALLED, isolate(version)); }

    public static String upToDate(String version) { return upToDate(version, ARABIC); }
    public static String upToDate(String version, Say say) { return say.t(UP_TO_DATE, isolate(version)); }

    public static String available() { return available(ARABIC); }
    public static String available(Say say) { return say.t(AVAILABLE); }
    /** R-947: version.txt has only the build, so the new version's name is not known before it is here: it is never called by this one's name («4.4 is
     *  installed, 4.4 is available»). apps: what is behind when the home itself is not (UpdateOrder.name), null when the home is. */
    public static String found(String apps, Say say) { return apps == null ? say.t(AVAILABLE) : say.t(BEHIND, apps); }
    /** home: the home itself is among them (R-1589), so this TV is not on the newest version */
    public static String foundWhy(String apps, boolean home, Say say) { return say.t(apps == null || home ? OFFERED : BEHIND_WHY); }

    /** R-1551: «١ من ٢: شاشة التوقف»: which app is next and how many there are, before Android asks about it (at, of: the digits as the person reads them) */
    public static String stepOf(String at, String of, String app, Say say) { return say.t(STEP_OF, isolate(at), isolate(of), app); }

    public static String done(String version) { return done(version, ARABIC); }
    public static String done(String version, Say say) { return say.t(DONE, isolate(version)); }

    /**
     * The sentence for the word an update stopped with (UpdateFlow's, UpdateRules.verify's, the installer's), or null for a word it does not know (the screen then has
     * only the AI assistant line). file: the file that failed to download, when it is known.
     */
    public static String reason(String why, String file, Say say) {
        if (why == null) return null;
        switch (why) {
            case "download": return file == null || file.isEmpty() ? say.t(DOWNLOAD) : say.t(DOWNLOAD_FILE, file);
            case "mixed": return say.t(DOWNLOAD);   // the release is only half there
            case "network": return say.t(NETWORK);
            case "space": case "storage": return say.t(STORAGE);
            case "other_key": case "unsigned": return say.t(SIGNATURE);
            case "other_app": return say.t(OTHER_APP);
            case "unreadable": return say.t(UNREADABLE);
            case "not_newer": return say.t(NOT_NEWER);
            case "permission_screen": return say.t(PERMISSION);
            case "exception": return say.t(UNEXPECTED);
            case "nothing": return say.t(NOTHING);
            case "record": return say.t(RECORD);
            case "blocked": return say.t(BLOCKED);
            case "invalid": case "installer": return say.t(INSTALLER_REFUSED);
            case "conflict": return say.t(CONFLICT);
            case "incompatible": return say.t(INCOMPATIBLE);
            default: return null;
        }
    }

    public static final String TRY_NET = "وصّله بالإنترنت وجرّب مرة ثانية.", TRY_LATER = "جرّب مرة ثانية بعد شوي.", TRY_ROOM = "احذف تطبيق ما تستخدمه وجرّب مرة ثانية.",
            TRY_PLUG = "جرّب مرة ثانية. وإذا تكرر، طفّ التلفزيون من الفيش وشغّله وجرّب.";

    /** R-745: what the person can do about it, with the remote alone; null: nothing (the AI assistant line). «Updating from the TV does not work here» stood under «not connected» too */
    public static String hint(String why, Say say) {
        if (why == null) return null;
        switch (why) {
            case "network": return say.t(TRY_NET);
            case "download": case "mixed": return say.t(TRY_LATER);
            case "space": case "storage": return say.t(TRY_ROOM);
            case "unreadable": case "exception": case "nothing": case "record": return say.t(TRY_PLUG);
            default: return null;
        }
    }

    public static String failedStep(String stepLabel) { return failedStep(stepLabel, ARABIC); }
    public static String failedStep(String stepLabel, Say say) { return say.t(FAILED_STEP, stepLabel); }

    /** What a person reads: the release's name alone, «4.0» (the owner: «4.0, nothing else»). The build stays in the update status and the reports. */
    public static String versionOf(String marketing, int build) { return marketing; }
}
