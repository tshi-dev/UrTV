package sa.urtv.home;

import java.util.Arrays;

/** «بطاقاتك» (CardsActivity): the tabs' names, and an example of every card for a TV whose card has nothing to say yet. An example is always shown with the word «مثال». */
final class CardExamples {
    private CardExamples() { }

    static final String[] TABS = {S.n("الكل"), S.n("الصلاة والقرآن"), S.n("المباريات"), S.n("الطقس"), S.n("الأسهم"), S.n("يومك")};

    /** a card: its label, its strong line, two short ones */
    private static final String[][] EXAMPLES = {
        {"nextprayer", S.n("الصلاة القادمة"), S.n("المغرب ٥:٤٠"), S.n("بعد ساعة")},
        {"prayers", S.n("مواقيت اليوم"), S.n("المغرب ٥:٤٠"), S.n("العشاء ٧:١٠"), S.n("الفجر ٥:١٠")},
        {"prayerrow", S.n("مواقيت اليوم"), S.n("المغرب ٥:٤٠"), S.n("العشاء ٧:١٠"), S.n("الفجر ٥:١٠")},
        {"verse", S.n("آية أو حديث اليوم"), S.n("آية اليوم"), S.n("الشرح ٥")},
        {"hadith", S.n("حديث اليوم"), S.n("حديث كل يوم")},
        {"adhkar", S.n("أذكار"), S.n("أذكار المساء")},
        {"fasting", S.n("الصيام"), S.n("غدًا صيام الإثنين"), S.n("الفجر"), S.n("٥:١٠")},
        {"wisdom", S.n("حكمة اليوم"), S.n("حكمة كل يوم")},
        {"nextmatch", S.n("مباراة فريقك"), S.n("الهلال × النصر"), S.n("غداً"), S.n("٩:٠٠ م")},
        {"matches", S.n("مبارياتك"), S.n("الهلال × النصر"), S.n("غداً"), S.n("٩:٠٠ م")},
        {"nextmatches", S.n("مباراة كل فريق القادمة"), S.n("الهلال × النصر"), S.n("الجمعة"), S.n("٩:٠٠ م")},
        {"matchday", S.n("مباراة اليوم"), S.n("الهلال × النصر"), S.n("اليوم"), S.n("٩:٠٠ م")},
        {"livenow", S.n("مباشر الآن"), S.n("الهلال ٢ - ١ النصر"), S.n("الدقيقة ٦٧")},
        {"minitable", S.n("جدول الترتيب"), S.n("الهلال الأول"), S.n("٣٤ نقطة"), S.n("١٣ مباراة")},
        {"yesterday", S.n("نتائج أمس"), S.n("الهلال ٢ - ١ النصر")},
        {"weekend", S.n("نهاية الأسبوع"), S.n("الهلال × النصر"), S.n("الجمعة"), S.n("٩:٠٠ م")},
        {"cuppath", S.n("طريق الكأس"), S.n("الهلال × النصر"), S.n("نصف النهائي")},
        {"national", S.n("المنتخب السعودي"), S.n("السعودية × العراق"), S.n("الخميس"), S.n("٨:٠٠ م")},
        {"formula", S.n("فورمولا ١"), S.n("سباق جدة"), S.n("الأحد"), S.n("٨:٠٠ م")},
        {"hourly", S.n("الطقس"), S.n("٢٤° صافي"), S.n("العظمى ٣١°"), S.n("الصغرى ١٨°")},
        {"forecast", S.n("طقس الأيام القادمة"), S.n("الجمعة ٣١° صافي"), S.n("السبت ٣٠°"), S.n("الأحد ٢٩°")},
        {"stocks", S.n("الأسهم"), S.n("أرامكو ٢٧٫٤٠"), S.n("٠٫٥٪ ▲")},
        {"tasks", S.n("المهام"), S.n("موعد الأسنان"), S.n("٣ مهام")},
        {"today", S.n("يومك"), S.n("العصر ٣:٢٠"), S.n("بعد ساعة")},
        {"countdown", S.n("رمضان"), S.n("بعد ٤٨ يوماً"), S.n("١٤٤٨")},
        {"khatma", S.n("ختمة البيت"), S.n("١٢ من ٣٠"), S.n("باقي ١٨ جزء")},
        {"smart", S.n("البطاقة الذكية"), S.n("تتغير مع يومك")},
        {"album", S.n("ألبوم صوري"), S.n("صورك أنت")},
        {"shows", S.n("جديد المسلسلات"), S.n("حلقات هذا الأسبوع")},
        {"year", S.n("السنة"), S.n("اليوم ١٨٠ من ٣٦٥"), S.n("٤٩٪")},
    };

    /** {label, main, side…} in Arabic (the page puts it in the TV's language); null: a card this build does not know */
    static String[] example(String kind) {
        for (String[] e : EXAMPLES) if (e[0].equals(kind)) return Arrays.copyOfRange(e, 1, e.length);
        return null;
    }
    /** the small picture of that example; null: its card has two lines */
    static CardWords.Figure figure(String kind) {
        switch (kind) {
            case "nextprayer": return CardWords.Figure.day(.52f, S.tv(example(kind)[2]));
            case "khatma": return CardWords.Figure.ring(12, S.tv(example(kind)[2]));
            case "stocks": return CardWords.Figure.line(true, Digits.of(S.tv(example(kind)[2])), 0, 24, 14, 52, 40, 72, 60, 100);
            case "hourly": return CardWords.Figure.hours(hour("9", "24°"), hour("10", "23°"), hour("11", "22°"), hour("12", "21°"));
            default: return null;
        }
    }
    private static String[] hour(String at, String degrees) { return new String[] {Digits.of(at), Digits.of(degrees)}; }
    /** its name for a screen reader and for a card with no words */
    static String name(String kind) { String[] e = example(kind); return e == null ? kind : e[0]; }
}
