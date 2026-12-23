package sa.urtv.home.setup;

/**
 * 4.4 (R-672): the setup's sentences lost their « » and two buttons have another name. An end or a reason written to the disk by the version before still says them the old way:
 * it is read as today's sentence, so the page, its English and the comparisons know it. No Android in here (tests/SetupRunnerRun.java).
 */
final class OldWords {
    private OldWords() { }

    /** old piece, today's piece, in this order; what is left loses only its marks */
    private static final String[][] PAIRS = {
        {"ثم «جهّز كل شي» ليكمل", "وبعدها اضغط ابدأ ليكمل"},
        {"«جهّز كل شي»", "ابدأ"},
        {"على «السماح بتصحيح USB؟»", "على سؤال السماح بتصحيح USB"},
        {"يسأل «السماح بتصحيح USB؟»", "يسأل عن السماح بتصحيح USB"},
        {"«السماح بتصحيح USB؟»", "السماح بتصحيح USB"},
        {"الزر «تراجع»", "زر التراجع"},
        {"جرّب «تراجع»", "جرّب التراجع"},
        {"«تراجع» يرج", "زر التراجع يرج"},
        {"جرّب «رجّع واجهة المصنع»", "اضغط رجّع واجهة المصنع"},
        {"«رجّع واجهة المصنع» يرج", "زر رجّع واجهة المصنع يرج"},
        {"تلفزيونك يشتغل من أيقونة «تلفزيونك» في", "افتح تلفزيونك من أيقونته في"},
        {"من مربع «تلفزيونك» في", "من مربعه في"},
        {"في مجلد UrTV وقل له: «اقرأ docs/SETUP-PROMPT.md وجهّز تلفزيوني».", "في مجلد UrTV، واطلب منه يقرأ docs/SETUP-PROMPT.md ويجهّز تلفزيونك."},
        {"ثم «كمّل».", "ثم اضغط كمّل."},
    };

    static String now(String s) {
        if (s == null || s.indexOf('«') < 0) return s;
        for (String[] p : PAIRS) s = s.replace(p[0], p[1]);
        return s.replace("«", "").replace("»", "");
    }
}
