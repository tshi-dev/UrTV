package sa.urtv.home.setup;

/**
 * 4.4 (R-672): the setup's sentences lost their « », two buttons have another name, and nothing is «completed» any more. An end or a reason written to the disk by the version before still says them the old way:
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
        {"هذا التلفزيون يخرب فيه شيء مهم (الريموت أو التشغيل) إذا صارت شاشة غير شاشته هي الرئيسية، فتركنا شاشته الرئيسية كما هي.", "هذا التلفزيون (ريموته أو تشغيله) ما يضبط إلا مع شاشته الأصلية، فخلّيناها هي الرئيسية."},
        {"من مربع «تلفزيونك» في", "من مربعه في"},
        {"في مجلد UrTV وقل له: «اقرأ docs/SETUP-PROMPT.md وجهّز تلفزيوني».", "في مجلد UrTV، واطلب منه يقرأ docs/SETUP-PROMPT.md ويجهّز تلفزيونك."},
        {"ثم «كمّل».", "ثم اضغط كمّل."},
        // the stiff «complete / continue» words
        {"ليكمل الإعداد من حيث توقف.", "ونمشي من وين وقفنا."},
        {"ليكمل من حيث توقف.", "ونمشي من وين وقفنا."},
        {"اضغط ابدأ لإكمالها.", "اضغط ابدأ ونرجع لها."},
        {"باقي نكمل إرجاع الشاشة", "باقي نرجّع الشاشة"},
        {"المرة اللي قبل ما اكتملت تجربة", "المرة اللي قبل ما خلصت تجربة"},
        {"ما اكتملت تجربة الريموت، ف", "ما خلصت تجربة الريموت، ف"},
        {"؛ بقية الإعداد تكمل.", "، والباقي يمشي عادي."},
        {"أكمل الإعداد؛ تلك الميزات قد لا تعمل.", "الإعداد يمشي عادي، بس ممكن هالميزات ما تشتغل."},
        {"تعذّر القياس، كمّلنا.", "ما قدرنا نقيس، ومشينا بدونه."},
    };

    static String now(String s) {
        if (s == null) return null;
        for (String[] p : PAIRS) s = s.replace(p[0], p[1]);
        return s.replace("«", "").replace("»", "");
    }
}
