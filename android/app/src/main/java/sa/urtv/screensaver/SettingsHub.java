package sa.urtv.screensaver;

/**
 * The settings (4.3.2, the owner's ask: every option in the one section it belongs to). A first screen of ten big buttons and nothing deeper: the city
 * (wide, on top) and the adhan are shortcuts that do one thing at once (a DIRECT button runs the row it names); the eight sections open their rows; the
 * last button is the search. SettingsActivity.render builds every row as before; this says where each one is, by its FocusKey, and in what order
 * ({@link #ORDER}: a header is an entry that starts with H). A row missing from {@link #ROWS} goes with the category of its group's header, so none is ever lost;
 * tests/settings_hub_test.py fails on such a row all the same (every row is named here). The old categories (cards, more, clock, listen…) are
 * {@link #canon}ised to their new section, so a link that still carries one keeps working. Plain Java: tests/SettingsHubRun.java runs it.
 */
final class SettingsHub {
    private SettingsHub() { }

    static final String SIMPLE = "simple", SEARCH = "search", LANG = "lang", PLACE = "place", LOOK = "look", APPS = "apps", BUTTONS = "buttons", PRAY = "pray",
            CONTENT = "content", SAVER = "saver", FAMILY = "family", UPDATE = "update", PHOTOS = "photos";

    /**
     * key, name, the line under its title on its own screen, the screen its button is on (null: the first; nothing is deeper), and the row a DIRECT
     * button runs ("" when it opens a screen). In this order on the first screen; the first one (the search) is the wide one. 4.4 beta 4 (the owner,
     * docs/research/SETTINGS-FINDABILITY.md): nine sections, the most used first, each named for what is in it; the city in one of them only.
     */
    static final String[][] CATEGORIES = {
        // 4.4: the first of all, one press to its page (the home's CleanActivity)
        {SIMPLE, "الوضع البسيط", "", null, "الوضع البسيط"},
        {SEARCH, "بحث في الإعدادات", "", null, "بحث في الإعدادات"},
        {PRAY, "الصلاة والأذان", "الأذان والمؤذن وأذان كل صلاة، والتنبيهات والأدعية، وطريقة حساب المواقيت.", null, ""},
        {PHOTOS, "صوري والخلفيات", "إضافة صورك وحذفها، وألبوم صوري، وخلفية الشاشة الرئيسية وصور شاشة التوقف.", null, ""},
        {LOOK, "شاشتك", "الرئيسية وشاشة التوقف: الشكل والصور والساعة والبطاقات والألوان.", null, ""},
        // 4.4: a door of «شاشتك» (ScreenRooms), so no button of its own (tiles, apart); «صوري والخلفيات» the same: its rows are in the rooms «الخلفية» and «الصور»
        {SAVER, "شاشة التوقف", "متى تبدأ، وتصميمها، وما بجانب الساعة، وفتحها بزر الرجوع.", null, ""},
        {APPS, "التطبيقات والأزرار", "إعداد التلفزيون، وشريط التطبيقات والمخفية والأقفال، والأزرار السريعة وأزرار الريموت.", null, ""},
        {CONTENT, "المباريات والأسواق", "فرقك ودورياتك، والأسواق والأسهم، وجديد المسلسلات.", null, ""},
        {FAMILY, "العائلة والجوال", "ختمة البيت، ورمضان في البيت، والعيد، ووضع الضيوف، وصباح المدرسة، والبيت نايم، ووقت الأطفال والرقابة الأبوية، والجوالات.", null, ""},
        {LANG, "اللغة والموقع", "لغة التلفزيون والأرقام والتقويم، والمدينة ومنها الطقس ومواقيت الصلاة.", null, ""},
        {UPDATE, "حول والتحديث", "الإصدار والتحديث، وإرسال تقرير، والنسخة الاحتياطية، والأداء.", null, ""},
    };

    /** The old categories (3.x to 4.3.2) and the section each one went to: a stored or passed old key still lands somewhere right. */
    static final String[][] OLD = {
        {PLACE, LANG}, {BUTTONS, APPS}, {"clean", SIMPLE},
        {"clock", LANG}, {"listen", PRAY}, {"adhan", PRAY}, {"cards", SAVER}, {"more", CONTENT}, {"shows", CONTENT}, {"home", APPS}, {"city", LANG},
        {"parental", FAMILY}, {"phone", FAMILY}, {"control", APPS}, {"report", UPDATE},
    };

    /** A category key as of today: a current one as it is, an old one as its section, anything else null. */
    static String canon(String key) {
        if (key == null) return null;
        for (String[] c : cats()) if (c[0].equals(key)) return key;
        for (String[] o : OLD) if (o[0].equals(key)) return o[1];
        return null;
    }

    /** each row of SettingsActivity by its FocusKey.key (the name without its numbers), and its category */
    static final String[][] ROWS = {
        {"الوضع البسيط", SIMPLE},
        {"الأذان", PRAY}, {"أصوات الأذان", PRAY}, {"المؤذن", PRAY}, {"أذاني من ملف", PRAY}, {"الأذان لكل صلاة", PRAY}, {"تنبيه قبل الأذان", PRAY}, {"الأدعية والتذكيرات", PRAY}, {"صوتياتي", PRAY}, 
        {"دعاء الوسيلة", PRAY}, {"أوقات الليل", PRAY}, {"الشروق بعد الفجر", PRAY}, {"شريط الوقت بين الصلاتين", PRAY}, {"طريقة الحساب", PRAY}, {"وقت العصر", PRAY}, {"تعديل وقت الصلاة", PRAY}, {"افتح تلاوة وأذان", PRAY},
        {"أضف صوري من الجوال", PHOTOS}, {"اعرض صورك على التلفزيون", PHOTOS}, {"أضف من فلاشة أو التنزيلات", PHOTOS}, {"احذف صورة", PHOTOS}, {"صوري", PHOTOS}, {"سرعة ألبوم صوري", PHOTOS},
        {"شكل صورة ألبوم صوري", PHOTOS}, {"حجم ألبوم صوري", PHOTOS}, {"عنوان ألبوم صوري", PHOTOS}, {"تاريخ الصورة في ألبوم صوري", PHOTOS}, {"الخلفية", PHOTOS},
        {"حزم الآفاق", PHOTOS}, {"بقاء كل أفق", PHOTOS}, {"الأفق يتبع الوقت", PHOTOS}, {"الأفق يتبع الطقس", PHOTOS}, {"صور شاشة التوقف", PHOTOS},
        {"تبديل الصورة كل", PHOTOS}, {"مكان الصورة", PHOTOS}, {"المظهر على الرئيسية", LOOK}, {"رجّع الشكل السابق", LOOK}, {"أشكال جاهزة", LOOK}, {"ابدأ من جديد", LOOK}, {"أجزاء UrTV", LOOK}, {"شكل شاشة الإعدادات", LOOK}, {"تخصيص", LOOK},
        {"رجّع بطاقاتك", LOOK}, {"شكل رَحب", LOOK}, {"رتّب الشاشة بنفسك", LOOK}, {"التخطيط", LOOK}, {"ترتيب الشاشة", LOOK}, {"الألوان والإضاءة", LOOK}, {"صفحات الأسهم والمباريات داكنة", LOOK},
        {"لوحة المظهر على الرئيسية", LOOK}, {"زر رجّع الشكل السابق", LOOK}, {"تبديل الشكل بدون وميض", LOOK}, {"زجاج البطاقات", LOOK}, {"شكل الشاشة", LOOK}, {"شكل البطاقة", LOOK}, {"حجم البطاقات", LOOK},
        {"زوايا البطاقات", LOOK}, {"بطاقاتك", LOOK}, {"البطاقة الأولى", LOOK}, {"البطاقة الثانية", LOOK}, {"البطاقة الثالثة", LOOK}, {"كمّل المشاهدة", LOOK}, {"صفوف تحت المفضلة", LOOK}, {"الساعة", LOOK},
        {"شكل الساعة", LOOK}, {"إظهار الثواني", LOOK}, {"نص أوضح", LOOK}, {"صور ليلية", LOOK}, {"تعتيم الليل", LOOK}, {"شكل التطبيقات", LOOK}, {"ألوان الأيقونات", LOOK}, {"مكان جلوسك", LOOK}, {"محاذاة التطبيقات", LOOK}, {"حجم الشريط الزجاجي", LOOK},
        {"صفوف الشريط الزجاجي", LOOK}, {"توهّج لون التطبيق", LOOK}, {"معاينة الشاشة", SAVER}, {"بدء شاشة التوقف بعد", SAVER}, {"إذن شاشة التوقف", SAVER}, {"تصميم شاشة التوقف", SAVER},
        {"حجم الساعة", SAVER}, {"الشريط في الوسط", SAVER}, {"مكان الشريط", SAVER}, {"مكان الطقس", SAVER}, {"المحتوى", SAVER}, {"بطاقة ثانية", SAVER},
        {"إظهار الآية والحديث", SAVER}, {"تبديل الآية والحديث", SAVER}, {"الآية والحديث", SAVER}, {"الخانة اليسرى", SAVER}, {"العدّ التنازلي", SAVER}, {"شريط السنة تحت الساعة", SAVER},
        {"المناسبة القادمة", SAVER}, {"المناسبات الوطنية", SAVER}, {"الرجوع يفتح شاشة التوقف", SAVER}, {"رجوع مرتين يفتح شاشة التوقف", SAVER}, {"حركة فتح شاشة التوقف", SAVER},
        {"إعداد تلفزيوني", APPS}, {"تخلّص من واجهة المصنع", APPS}, {"رجّع واجهة المصنع", APPS}, {"قبل ما تحذف التطبيق", APPS},
        {"الخروج من تلفزيونك", APPS}, {"تطبيقات في الشريط", APPS}, {"ترتيب التطبيقات", APPS}, {"ترتيب المفضلة", APPS}, {"تعديل المفضلة", APPS},
        {"تطبيقات مقترحة", APPS}, {"ترتيب كل التطبيقات", APPS}, {"إظهار التطبيقات وإخفاؤها", APPS}, {"التطبيقات المخفية", APPS}, {"أسماء المصادر", APPS}, {"أول ما يشتغل التلفزيون", APPS}, {"قفل التطبيقات", APPS}, {"تفاصيل التطبيقات", APPS},
        {"مركز التحكم", APPS}, {"زر مركز التحكم", APPS}, {"زر الجوال", APPS}, {"زر البحث", APPS}, {"زر المهام", APPS}, {"زر المصادر", APPS}, {"زر الأسواق", APPS},
        {"زر المباريات", APPS}, {"زر تلاوة وأذان", APPS}, {"جرس التحديثات", APPS}, {"زر الرئيسية يفتح تلفزيونك مباشرة", APPS}, {"وش تفتح أزرار الريموت", APPS}, {"زر يوتيوب في الريموت", APPS},
        {"زر نتفليكس في الريموت", APPS}, {"زر Prime Video في الريموت", APPS}, {"زر ديزني بلس في الريموت", APPS}, {"زر Paramount Plus في الريموت", APPS},
        {"زر Free TV في الريموت", APPS}, {"الزر المخصص ★ في الريموت", APPS}, {"زر BRAVIA CORE في الريموت", APPS}, {"زر Crunchyroll في الريموت", APPS},
        {"زر Google Play في الريموت", APPS}, {"زر SonyLIV في الريموت", APPS}, {"زر Tabii في الريموت", APPS}, {"زر TCL Channel في الريموت", APPS},
        {"زر Okko في الريموت", APPS}, {"زر VK في الريموت", APPS}, {"زر Rutube في الريموت", APPS}, {"زر KION في الريموت", APPS}, {"زر Wink في الريموت", APPS},
        {"زر IVI في الريموت", APPS}, {"إضافات تلفزيونك", APPS}, {"علّم زر جديد", APPS}, {"مباريات اليوم", CONTENT}, {"الفرق المتابعة", CONTENT}, {"حد الفرق", CONTENT}, {"تطبيق المباريات", CONTENT}, {"الدوريات كاملة", CONTENT},
        {"بطاقة المباريات لليوم فقط", CONTENT}, {"تكبير مباراة فريقك", CONTENT}, {"شكل آخر المباريات", CONTENT}, {"رياضات أخرى", CONTENT}, {"إخفاء المباريات المنتهية", CONTENT}, {"تنبيه بداية المباراة", CONTENT},
        {"صوت التنبيه", CONTENT}, {"عند الهدف", CONTENT}, {"صافرة النهاية", CONTENT}, {"فوق تطبيق آخر", CONTENT}, {"جرّب التنبيه", CONTENT},
        {"افتح صفحة الأسواق", CONTENT}, {"أجزاء صفحة الأسواق", CONTENT}, {"الشريط المتحرك", CONTENT}, {"الشركات الكبيرة", CONTENT}, {"الأسواق على شاشة التوقف", CONTENT}, {"شريط الأسواق", CONTENT}, {"أسواق الشريط", CONTENT}, {"السعر أو الاتجاه", CONTENT}, {"بطاقة الأسهم", CONTENT}, {"قائمة الأسهم", CONTENT}, {"تغيّر الأسهم", CONTENT}, {"الذهب بالعيار", CONTENT},
        {"التصنيفات", CONTENT}, {"اللغات", CONTENT}, {"مسلسلات مختارة", CONTENT}, {"أقل تقييم", CONTENT}, {"وضع الضيوف", FAMILY}, {"صباح المدرسة", FAMILY}, {"البيت نايم", FAMILY}, {"ختمة البيت", FAMILY}, {"رمضان في البيت", FAMILY}, {"تذكير سورة الكهف", PRAY}, {"تهنئة العيد", FAMILY}, {"وش نلعب؟", FAMILY}, {"تكبير العيد", FAMILY}, {"وقت الأطفال كل يوم", FAMILY}, {"دور مين؟", FAMILY}, {"الرقابة الأبوية", FAMILY}, {"تصفية المواقع", FAMILY},
        {"الجوالات المسموح لها", FAMILY}, {"أرقام البيت", FAMILY}, {"اللغة", LANG}, {"المدينة", LANG}, {"الدولة", LANG}, {"الأرقام", LANG}, {"التاريخ بالأرقام", LANG}, {"التاريخ الهجري", LANG},
        {"أسماء الأشهر الميلادية", LANG}, {"نظام الساعة", LANG}, {"فرق التاريخ الهجري", LANG}, {"التحية والطقس", LANG}, {"اسمك في التحية", LANG},
        {"الرطوبة والرياح", LANG}, {"التحديثات", UPDATE}, {"تحديث تلفزيوني", UPDATE}, {"الجديد في التحديث", UPDATE}, {"ادعم UrTV", UPDATE}, {"التحديث التلقائي للصفحة", UPDATE}, {"تحديث صفحة شاشة التوقف", UPDATE}, {"النسخ التجريبية", UPDATE},
        {"أرسل ملاحظة عن النسخة التجريبية", UPDATE}, {"رجّع شاشة التلفزيون الأصلية", UPDATE}, {"نسخة احتياطية", UPDATE}, {"أرسل تقرير", UPDATE}, {"مصادر البيانات", UPDATE}, {"إحصائية الاستخدام", UPDATE}, {"الوضع الخفيف", UPDATE},
        {"مسح الملفات المؤقتة", UPDATE}, {"تنظيف التلفزيون", UPDATE}, {"بحث في الإعدادات", SEARCH},
    };

    /** each group header and the category it belongs to (a row of no name goes with it); the headers that are DRAWN are the header entries of ORDER */
    static final String[][] HEADERS = {
        {"الموقع", PRAY}, {"المباريات", CONTENT}, {"العرض", SAVER}, {"صفحة الأسواق", CONTENT}, {"الأسواق (أعلى اليسار)", CONTENT}, {"بجانب الساعة", SAVER},
        {"الشاشة الرئيسية (تلفزيونك)", APPS}, {"جديد المسلسلات", CONTENT}, {"الأسهم", CONTENT}, {"التوقيت", PHOTOS}, {"التطبيق", UPDATE},
    };

    /**
     * The rows of each section in the order the person meets them, by FocusKey; H + text is a header drawn above the rows after it. A row of no entry
     * (the prayers' minute rows, made by adjRow) stays right after the entry before it in the code; a section with no entry here keeps the code's order.
     */
    static final String H = "\u0000";   // an ORDER entry that starts with it is a header
    static final String[][] ORDER = {
        {SIMPLE, "الوضع البسيط"},
        {PRAY, "الأذان", "أصوات الأذان", "المؤذن", "أذاني من ملف", "صوتياتي", "الأدعية والتذكيرات", "الأذان لكل صلاة", "تنبيه قبل الأذان", "دعاء الوسيلة", "الشروق بعد الفجر", "شريط الوقت بين الصلاتين", "أوقات الليل", "تذكير سورة الكهف", H + "المواقيت", "طريقة الحساب", "وقت العصر", "تعديل وقت الصلاة", H + "تلاوة وأذان", "افتح تلاوة وأذان"},
        {PHOTOS, H + "صوري", "أضف صوري من الجوال", "اعرض صورك على التلفزيون", "أضف من فلاشة أو التنزيلات", "احذف صورة", "صوري", H + "ألبوم صوري", "سرعة ألبوم صوري", "شكل صورة ألبوم صوري", "حجم ألبوم صوري", "عنوان ألبوم صوري", "تاريخ الصورة في ألبوم صوري", H + "الخلفيات", "الخلفية", "حزم الآفاق", "بقاء كل أفق", "الأفق يتبع الوقت", "الأفق يتبع الطقس", "صور شاشة التوقف", "تبديل الصورة كل", "مكان الصورة"},
        {LOOK, H + "أشكال جاهزة والتخطيط", "رجّع الشكل السابق", "أشكال جاهزة", "رجّع بطاقاتك", "رتّب الشاشة بنفسك", "التخطيط", "ترتيب الشاشة", "تخصيص", "شكل رَحب", "المظهر على الرئيسية", "لوحة المظهر على الرئيسية", "ابدأ من جديد", "أجزاء UrTV", "الألوان والإضاءة", "مكان جلوسك", H + "البطاقات", "بطاقاتك", "شكل الشاشة", "زجاج البطاقات", "شكل البطاقة", "حجم البطاقات", "زوايا البطاقات", "البطاقة الأولى", "البطاقة الثانية", "البطاقة الثالثة", "كمّل المشاهدة", "صفوف تحت المفضلة", H + "الساعة والنص", "الساعة", "شكل الساعة", "إظهار الثواني", "نص أوضح", "صور ليلية", "تعتيم الليل", H + "التطبيقات", "شكل التطبيقات", "ألوان الأيقونات", "محاذاة التطبيقات", "حجم الشريط الزجاجي", "صفوف الشريط الزجاجي", "توهّج لون التطبيق", H + "خيارات أخرى للشكل", "شكل شاشة الإعدادات", "صفحات الأسهم والمباريات داكنة", "زر رجّع الشكل السابق", "تبديل الشكل بدون وميض"},
        {SAVER, "معاينة الشاشة", "بدء شاشة التوقف بعد", "إذن شاشة التوقف", "حركة فتح شاشة التوقف", "تصميم شاشة التوقف", "حجم الساعة", "الشريط في الوسط", "مكان الشريط", "مكان الطقس", H + "بجانب الساعة", "المحتوى", "بطاقة ثانية", "إظهار الآية والحديث", "تبديل الآية والحديث", "الآية والحديث", "الخانة اليسرى", "العدّ التنازلي", "شريط السنة تحت الساعة", "المناسبة القادمة", "المناسبات الوطنية", H + "فتحها بزر الرجوع", "الرجوع يفتح شاشة التوقف", "رجوع مرتين يفتح شاشة التوقف"},
        {APPS, H + "الشاشة الرئيسية للتلفزيون", "إعداد تلفزيوني", "تخلّص من واجهة المصنع", "رجّع واجهة المصنع", "قبل ما تحذف التطبيق", "الخروج من تلفزيونك", H + "شريط التطبيقات", "إظهار التطبيقات وإخفاؤها", "التطبيقات المخفية", "تعديل المفضلة", "تطبيقات في الشريط", "ترتيب التطبيقات", "ترتيب المفضلة", "ترتيب كل التطبيقات", "تطبيقات مقترحة", "أسماء المصادر", "أول ما يشتغل التلفزيون", "قفل التطبيقات", "تفاصيل التطبيقات", H + "الأزرار السريعة", "مركز التحكم", "زر مركز التحكم", "زر الجوال", "زر البحث", "زر المهام", "زر المصادر", "زر الأسواق", "زر المباريات", "زر تلاوة وأذان", "جرس التحديثات", "زر الرئيسية يفتح تلفزيونك مباشرة", H + "أزرار الريموت", "إضافات تلفزيونك", "وش تفتح أزرار الريموت", "زر يوتيوب في الريموت", "زر نتفليكس في الريموت", "زر Prime Video في الريموت", "زر ديزني بلس في الريموت", "زر Paramount Plus في الريموت", "زر Free TV في الريموت", "الزر المخصص ★ في الريموت", "زر BRAVIA CORE في الريموت", "زر Crunchyroll في الريموت", "زر Google Play في الريموت", "زر SonyLIV في الريموت", "زر Tabii في الريموت", "زر TCL Channel في الريموت", "زر Okko في الريموت", "زر VK في الريموت", "زر Rutube في الريموت", "زر KION في الريموت", "زر Wink في الريموت", "زر IVI في الريموت", "علّم زر جديد"},
        {CONTENT, H + "المباريات", "مباريات اليوم", "الفرق المتابعة", "تنبيه بداية المباراة", "صوت التنبيه", "عند الهدف", "صافرة النهاية", "فوق تطبيق آخر", "جرّب التنبيه", "حد الفرق", "تطبيق المباريات", "الدوريات كاملة", "بطاقة المباريات لليوم فقط", "تكبير مباراة فريقك", "شكل آخر المباريات", "رياضات أخرى", "إخفاء المباريات المنتهية", H + "صفحة الأسواق", "افتح صفحة الأسواق", "أجزاء صفحة الأسواق", "الشريط المتحرك", "الشركات الكبيرة", "الأسواق على شاشة التوقف", "شريط الأسواق", "أسواق الشريط", "السعر أو الاتجاه", "بطاقة الأسهم", "قائمة الأسهم", "تغيّر الأسهم", "الذهب بالعيار", H + "جديد المسلسلات", "التصنيفات", "اللغات", "مسلسلات مختارة", "أقل تقييم"},
        {FAMILY, "ختمة البيت", "رمضان في البيت", "تهنئة العيد", "تكبير العيد", "وضع الضيوف", "البيت نايم", "صباح المدرسة", "وش نلعب؟", "وقت الأطفال كل يوم", "دور مين؟", "الرقابة الأبوية", "تصفية المواقع", "الجوالات المسموح لها", "أرقام البيت"},
        {LANG, "اللغة", "المدينة", "الدولة", "الأرقام", "التاريخ بالأرقام", "التاريخ الهجري", "أسماء الأشهر الميلادية", "نظام الساعة", "فرق التاريخ الهجري", H + "الطقس", "التحية والطقس", "اسمك في التحية", "الرطوبة والرياح"},
        {UPDATE, "التحديثات", "تحديث تلفزيوني", "التحديث التلقائي للصفحة", "تحديث صفحة شاشة التوقف", "الجديد في التحديث", "ادعم UrTV", "النسخ التجريبية", "أرسل ملاحظة عن النسخة التجريبية", "رجّع شاشة التلفزيون الأصلية", "نسخة احتياطية", "أرسل تقرير", "مصادر البيانات", "إحصائية الاستخدام", H + "الأداء", "الوضع الخفيف", "تنظيف التلفزيون", "مسح الملفات المؤقتة"},
    };


    /** rows that got a clearer name in 4.4 (their old name mixed them with the ready look «tvOS»): a link or a saved focus with the old one still finds them */
    static final String[][] OLD_ROWS = {{"شكل كنبة", "شكل رَحب"}, {"حجم شريط tvOS", "حجم الشريط الزجاجي"}, {"صفوف شريط tvOS", "صفوف الشريط الزجاجي"},
        {"الأسواق", "أسواق الشريط"}, {"عرض الأسواق", "السعر أو الاتجاه"}, {"خلّ UrTV هي الشاشة الرئيسية", "إعداد تلفزيوني"}};
    /** the section a named row is in now, or null for a name that is no row: a link kept from before may still say the section it was in */
    static String home(String key) {
        for (String[] r : ROWS) if (r[0].equals(key) && !SEARCH.equals(r[1])) return r[1];
        return null;
    }

    static String today(String key) {
        for (String[] o : OLD_ROWS) if (o[0].equals(key)) return o[1];
        return key;
    }

    /**
     * 4.5 (the owner: «straightforward, and any set in one place»): rows that do one job are one row of their section, and OK on it shows them alone on a page
     * of their own; Back is that row again. The group's row, the plain line under the page's name, its rows. They keep their keys, their section and their
     * place in {@link #ORDER} (right after the group's row), so the search, a link and what is saved all work as before.
     */
    static final String[][] GROUPS = {
        {"أجزاء صفحة الأسواق", "وش يظهر في صفحة الأسواق مع قائمتك.", "الشريط المتحرك", "الشركات الكبيرة"},
        {"الأسواق على شاشة التوقف", "شريط الأسعار فوق في شاشة التوقف.", "شريط الأسواق", "أسواق الشريط", "السعر أو الاتجاه"},
        {"بطاقة الأسهم", "بطاقة أسهمك على الرئيسية وشاشة التوقف.", "قائمة الأسهم", "تغيّر الأسهم", "الذهب بالعيار"},
        {"إظهار التطبيقات وإخفاؤها", "أرجع تطبيقًا أخفيته، أو احذف من المفضلة.", "التطبيقات المخفية", "تعديل المفضلة"},
        {"ترتيب التطبيقات", "المفضلة وحدها، أو كل التطبيقات.", "ترتيب المفضلة", "ترتيب كل التطبيقات"},
        {"أصوات الأذان", "المؤذن، أو أذانك أنت من ملف، وصوتياتك.", "المؤذن", "أذاني من ملف", "صوتياتي"},
        {"التحديثات", "تطبيقا تلفزيونك، وصفحة شاشة التوقف، ورقم إصدارك تحتها.", "تحديث تلفزيوني", "التحديث التلقائي للصفحة", "تحديث صفحة شاشة التوقف"},
        {"وش تفتح أزرار الريموت", "اختر التطبيق اللي يفتحه كل زر في ريموتك.", "زر يوتيوب في الريموت", "زر نتفليكس في الريموت", "زر Prime Video في الريموت", "زر ديزني بلس في الريموت", "زر Paramount Plus في الريموت", "زر Free TV في الريموت", "الزر المخصص ★ في الريموت", "زر BRAVIA CORE في الريموت", "زر Crunchyroll في الريموت", "زر Google Play في الريموت", "زر SonyLIV في الريموت", "زر Tabii في الريموت", "زر TCL Channel في الريموت", "زر Okko في الريموت", "زر VK في الريموت", "زر Rutube في الريموت", "زر KION في الريموت", "زر Wink في الريموت", "زر IVI في الريموت", "علّم زر جديد"},
        {"رتّب الشاشة بنفسك", "التخطيط، ومكان البطاقات، وكل جزء وحده.", "التخطيط", "ترتيب الشاشة", "تخصيص", "شكل رَحب", "المظهر على الرئيسية", "لوحة المظهر على الرئيسية"},
    };
    /** the group a row is inside, null for a row that stands in its section itself */
    static String groupOf(String key) {
        key = today(key);
        if (key != null && key.startsWith("taught_")) key = "علّم زر جديد";   // the buttons the person taught (FocusKey.taught) are beside it
        for (String[] g : GROUPS) for (int i = 2; i < g.length; i++) if (g[i].equals(key)) return g[0];
        return null;
    }
    /** whether a row is a group's: OK on it is a page of rows */
    static boolean isGroup(String key) { return !groupLine(key).isEmpty(); }
    /** the line under a group's name on its page */
    static String groupLine(String group) {
        for (String[] g : GROUPS) if (g[0].equals(group)) return g[1];
        return "";
    }

    // ---- 4.4 beta 4 (the owner, the findability review: docs/research/SETTINGS-FINDABILITY.md): ONE tree for every settings style. «أزرار» and tvOS
    // show the sections above as their first screen of buttons (the search the wide one), «كنبة» as its side list; nothing is deeper than section ←
    // row ← its picker. The 4.3.2 keys a link or a saved screen may still carry are canon()ised by OLD.

    /** 4.4: the 4.3.2 screen is the one shown (Prefs.couchOn() false); SettingsActivity sets it before it builds anything */
    static volatile boolean classic;
    static void classic(boolean on) { classic = on; }   // the layout only (buttons or a side list): the tree is the same
    private static String[][] cats() { return CATEGORIES; }
    private static String[][] rows() { return ROWS; }
    private static String[][] order() { return ORDER; }
    private static String[][] heads() { return HEADERS; }

    /** A row's place in its section's order: its index in {@link #ORDER}, -1 for none; a header is looked up as H + text. */
    static int rank(String category, String key) {
        key = today(key);
        for (String[] o : order()) if (o[0].equals(category)) for (int i = 1; i < o.length; i++) if (o[i].equals(key)) return i;
        return -1;
    }

    /** The headers of a section, in its order. */
    static java.util.List<String> headers(String category) {
        java.util.List<String> out = new java.util.ArrayList<>();
        for (String[] o : order()) if (o[0].equals(category)) for (int i = 1; i < o.length; i++) if (o[i].startsWith(H)) out.add(o[i].substring(1));
        return out;
    }

    /**
     * Words people type for a row that its name does not hold (the search finds a row by its name, its section's name and these): word, row.
     * Written the way {@link #fold} leaves a word.
     */
    static final String[][] ALIASES = {
        {"النظيف", "الوضع البسيط"}, {"نظيف", "الوضع البسيط"}, {"بسيط", "الوضع البسيط"}, {"ساعه وتطبيقات", "الوضع البسيط"}, {"simple", "الوضع البسيط"}, {"clean", "الوضع البسيط"},
        {"صوت", "الأذان"}, {"مؤذن", "المؤذن"}, {"فجر", "الأذان"}, {"اذان الفجر", "الأذان لكل صلاة"}, {"كتم الاذان", "الأذان لكل صلاة"}, {"الاذان في الشاشه", "الأذان لكل صلاة"}, {"نوم", "مركز التحكم"}, {"واي فاي", "مركز التحكم"}, {"شبكه", "مركز التحكم"}, {"بلوتوث", "مركز التحكم"},
        {"افطار", "رمضان في البيت"}, {"الافطار", "رمضان في البيت"}, {"مدفع", "رمضان في البيت"}, {"سحور", "رمضان في البيت"}, {"امساك", "رمضان في البيت"}, {"تراويح", "رمضان في البيت"}, {"iftar", "رمضان في البيت"}, {"ramadan", "رمضان في البيت"},
        {"ضيوف", "وضع الضيوف"}, {"واي فاي الضيوف", "وضع الضيوف"}, {"guests", "وضع الضيوف"}, {"العاب", "وش نلعب؟"}, {"لعبة", "وش نلعب؟"}, {"games", "وش نلعب؟"},
        {"يفتح لحاله", "أول ما يشتغل التلفزيون"}, {"رسيفر", "أول ما يشتغل التلفزيون"}, {"receiver", "أول ما يشتغل التلفزيون"}, {"autostart", "أول ما يشتغل التلفزيون"},
        {"مدرسه", "صباح المدرسة"}, {"دوام", "صباح المدرسة"}, {"school", "صباح المدرسة"},
        {"نايم", "البيت نايم"}, {"نايمين", "البيت نايم"}, {"سكوت", "البيت نايم"}, {"asleep", "البيت نايم"},
        {"ختمه", "ختمة البيت"}, {"قران", "ختمة البيت"}, {"جزء", "ختمة البيت"}, {"khatma", "ختمة البيت"}, {"quran", "ختمة البيت"},
        {"رمز", "الرقابة الأبوية"}, {"اطفال", "وقت الأطفال كل يوم"}, {"الدور", "دور مين؟"}, {"ادوار", "دور مين؟"}, {"turn", "دور مين؟"}, {"pin", "الرقابة الأبوية"}, {"لون", "الألوان والإضاءة"}, {"داكن", "الألوان والإضاءة"}, {"فاتح", "الألوان والإضاءة"}, {"خلفيه", "صور شاشة التوقف"},
        {"الالعاب", "أرقام البيت"}, {"لعب", "أرقام البيت"}, {"نتايج", "أرقام البيت"}, {"بطل", "أرقام البيت"},
        {"english", "اللغة"}, {"هجري", "فرق التاريخ الهجري"}, {"انجليزي", "اللغة"}, {"نسخه", "تحديث تلفزيوني"}, {"جوال", "الجوالات المسموح لها"}, {"ريموت", "الجوالات المسموح لها"}, {"ازرار الريموت", "علّم زر جديد"}, {"زر الريموت", "علّم زر جديد"}, {"يوتيوب", "علّم زر جديد"}, {"نتفليكس", "علّم زر جديد"}, {"تحكم من الجوال", "الجوالات المسموح لها"}, {"ثواني", "إظهار الثواني"}, {"عقارب", "شكل الساعة"},
        {"مباراه", "مباريات اليوم"}, {"عدد الفرق", "حد الفرق"}, {"اسهم", "قائمة الأسهم"}, {"ذهب", "افتح صفحة الأسواق"},
        {"الشاشه الرئيسيه", "إعداد تلفزيوني"}, {"واجهه المصنع", "تخلّص من واجهة المصنع"}, {"مشاهد", "حزم الآفاق"}, {"مشهد", "حزم الآفاق"},
        // 4.4: deleting a photo is in «صوري» (one at a time or all); the hidden apps come back in «ترتيب كل التطبيقات» ← «تعديل التطبيقات» ← «المخفية»
        // 4.5 how people ask (a user: «can I remove the Ramadan countdown?»): the next occasion's line is Ramadan, Eid, iftar and suhoor
        {"شكل الاعدادات", "شكل شاشة الإعدادات"}, {"القائمه الجانبيه", "شكل شاشة الإعدادات"}, {"الازرار", "شكل شاشة الإعدادات"}, {"ازرار", "شكل شاشة الإعدادات"},
        {"رمضان", "المناسبة القادمة"}, {"العيد", "المناسبة القادمة"}, {"الأعياد", "المناسبة القادمة"}, {"العد التنازلي", "المناسبة القادمة"}, {"كم باقي", "المناسبة القادمة"},
        {"العيد", "تهنئة العيد"}, {"الأعياد", "تهنئة العيد"}, {"عيد الفطر", "تهنئة العيد"}, {"عيد الأضحى", "تهنئة العيد"}, {"التكبير", "تكبير العيد"}, {"تكبيرات", "تكبير العيد"}, {"takbeer", "تكبير العيد"},
        {"الإفطار", "المناسبة القادمة"}, {"الإمساك", "المناسبة القادمة"}, {"السحور", "المناسبة القادمة"},
        {"اليوم الوطني", "المناسبات الوطنية"}, {"يوم التأسيس", "المناسبات الوطنية"},
        {"الأسهم", "أسواق الشريط"}, {"تاسي", "أسواق الشريط"}, {"tasi", "أسواق الشريط"}, {"البورصة", "أسواق الشريط"}, {"سوق", "أسواق الشريط"}, {"عملات", "أسواق الشريط"}, {"دولار", "أسواق الشريط"},
        {"سكرين سيفر", "بدء شاشة التوقف بعد"}, {"سكرين سيفر", "تصميم شاشة التوقف"}, {"screensaver", "بدء شاشة التوقف بعد"}, {"screensaver", "تصميم شاشة التوقف"},
        {"رحب", "أشكال جاهزة"}, {"rahb", "أشكال جاهزة"}, {"كنبة", "أشكال جاهزة"}, {"رحب", "شكل الشاشة"}, {"عرض الشريط", "شكل الشاشة"}, {"زجاج الشريط", "شكل الشاشة"}, {"إخفاء البطاقات", "شكل الشاشة"}, {"ثيم", "أشكال جاهزة"}, {"theme", "أشكال جاهزة"}, {"ستايل", "أشكال جاهزة"}, {"ثيم", "الألوان والإضاءة"},
        {"حرارة", "التحية والطقس"}, {"قرآن", "الآية والحديث"}, {"قرآن", "إظهار الآية والحديث"}, {"ايه", "إظهار الآية والحديث"}, {"حديث", "إظهار الآية والحديث"}, {"قفل", "الرقابة الأبوية"}, {"رقم سري", "الرقابة الأبوية"},
        {"سطوع", "تعتيم الليل"}, {"ليل", "صور ليلية"}, {"ساعة كبيرة", "حجم الساعة"}, {"حجم الخط", "مكان جلوسك"}, {"خط كبير", "مكان جلوسك"}, {"تكبير", "مكان جلوسك"}, {"تصغير", "مكان جلوسك"}, {"المقاس", "مكان جلوسك"}, {"المسافة", "مكان جلوسك"}, {"text size", "مكان جلوسك"}, {"أيقونات", "ألوان الأيقونات"}, {"شفافية", "زجاج البطاقات"}, {"شفاف", "زجاج البطاقات"}, {"glass", "زجاج البطاقات"}, {"liquid", "زجاج البطاقات"},
        {"حذف الصور", "احذف صورة"}, {"حذف صوره", "احذف صورة"}, {"مسح صوره", "احذف صورة"}, {"شيل صوره", "احذف صورة"}, {"صوري", "صوري"},
        {"اضف صور", "أضف صوري من الجوال"}, {"اضافه صور", "أضف صوري من الجوال"}, {"رفع صور", "أضف صوري من الجوال"}, {"صور من الجوال", "أضف صوري من الجوال"}, {"عرض الصور", "اعرض صورك على التلفزيون"}, {"اعرض صور", "اعرض صورك على التلفزيون"},
        {"المخفيه", "التطبيقات المخفية"}, {"اظهار التطبيقات المخفيه", "التطبيقات المخفية"}, {"رجع تطبيق", "التطبيقات المخفية"}, {"تعديل التطبيقات", "ترتيب كل التطبيقات"},
        // 4.4 beta 4 (the findability review): what lives in «تلاوة» (the adhan's own screen) is found from here and opens there; the words people use
        {"اذاني", "أذاني من ملف"}, {"اذان خاص", "أذاني من ملف"}, {"مستوي صوت الاذان", "الأذان"}, {"الاقامه", "الأذان"}, {"وقت الاقامه", "الأذان"}, {"دقايق الاقامه", "الأذان"}, {"اذان من الجوال", "أذاني من ملف"}, {"لوقت لاحق", "افتح تلاوة وأذان"}, {"تنبيه عند الاذان", "الأذان"}, {"اذان الجمعه", "الأذان"}, {"الاذان المختصر", "الأذان"},
        {"دعاء", "الأدعية والتذكيرات"}, {"ادعيه", "الأدعية والتذكيرات"}, {"تذكير", "الأدعية والتذكيرات"}, {"تذكيرات", "الأدعية والتذكيرات"}, {"صوتياتي", "صوتياتي"}, {"ملف صوت", "صوتياتي"}, {"اذان من ملف", "أذاني من ملف"}, {"تسجيل اذان", "أذاني من ملف"}, {"المؤذن", "المؤذن"},
        {"فلاشه", "أضف من فلاشة أو التنزيلات"}, {"usb", "أضف من فلاشة أو التنزيلات"}, {"يو اس بي", "أضف من فلاشة أو التنزيلات"}, {"التنزيلات", "أضف من فلاشة أو التنزيلات"}, {"فلاشه", "الأذان"}, {"usb", "الأذان"},
        // «الألوان والإضاءة» opens its own screen: what is on it
        {"شفافيه", "الألوان والإضاءة"}, {"لون التمييز", "الألوان والإضاءة"}, {"شكل التركيز", "الألوان والإضاءة"}, {"تعتيم الخلفيه", "الألوان والإضاءة"}, {"صور الرئيسيه", "الألوان والإضاءة"}, {"وضع الالوان", "الألوان والإضاءة"},
        // R-839: a row and its page have one name; the page's (or tvOS's) other word still finds it
        {"المظهر", "الألوان والإضاءة"}, {"مناظر", "الخلفية"}, {"مناظر", "حزم الآفاق"}, {"دورياتك", "الدوريات كاملة"}, {"المنطقه", "المدينة"}, {"بجانب", "المحتوى"}, {"dns", "تصفية المواقع"}, {"ترتيب التطبيقات المفضله", "ترتيب المفضلة"}, {"القفل", "قفل التطبيقات"}, {"تجهيز", "إعداد تلفزيوني"},
        {"زوايا", "زوايا البطاقات"}, {"حجم البطاقه", "حجم البطاقات"}, {"كبر البطاقات", "حجم البطاقات"},
        {"جعفري", "طريقة الحساب"}, {"شيعه", "طريقة الحساب"}, {"ام القري", "طريقة الحساب"}, {"حنفي", "وقت العصر"}, {"كراتشي", "طريقة الحساب"},
        {"ريموتي ما يشتغل", "رجّع شاشة التلفزيون الأصلية"}, {"وش الجديد", "الجديد في التحديث"}, {"التغييرات", "الجديد في التحديث"}, {"whats new", "الجديد في التحديث"}, {"نسخ احتياطي", "نسخة احتياطية"}, {"استرجاع الاعدادات", "نسخة احتياطية"}, {"نقل الاعدادات", "نسخة احتياطية"}, {"backup", "نسخة احتياطية"}, {"الريموت", "رجّع شاشة التلفزيون الأصلية"}, {"remote", "رجّع شاشة التلفزيون الأصلية"}, {"الشاشه الاصليه", "رجّع شاشة التلفزيون الأصلية"}, {"تصنيفات", "صفوف تحت المفضلة"}, {"متابعه المشاهده", "كمّل المشاهدة"},
    };

    /**
     * 4.4 the owner: where each row shows: "home" (the home screen), "saver" (the screensaver), "both", or "tv" (the whole TV, not a screen of its own).
     * SettingsActivity.row shows it at the row's end; docs/SETTINGS-TREE.md beside the row. tests/settings_scope_test.py: every row has one.
     */
    static final String[][] SCOPES = {
        {"التاريخ بالأرقام", "both"}, {"التاريخ الهجري", "both"}, {"الوضع الخفيف", "both"}, {"زر البحث", "home"}, {"إخفاء المباريات المنتهية", "home"}, {"تنبيه بداية المباراة", "both"}, {"صوت التنبيه", "both"}, {"عند الهدف", "both"}, {"صافرة النهاية", "both"}, {"فوق تطبيق آخر", "tv"}, {"جرّب التنبيه", "both"},
        {"اللغة", "tv"}, {"الأرقام", "both"}, {"أسماء الأشهر الميلادية", "both"}, {"نظام الساعة", "both"}, {"فرق التاريخ الهجري", "both"},
        {"المدينة", "tv"}, {"الدولة", "tv"}, {"التحية والطقس", "home"}, {"اسمك في التحية", "home"}, {"الرطوبة والرياح", "saver"},
        {"المظهر على الرئيسية", "home"}, {"لوحة المظهر على الرئيسية", "home"}, {"زر رجّع الشكل السابق", "both"}, {"تبديل الشكل بدون وميض", "home"}, {"رجّع الشكل السابق", "both"}, {"أشكال جاهزة", "both"}, {"ابدأ من جديد", "tv"}, {"أجزاء UrTV", "tv"}, {"شكل شاشة الإعدادات", "tv"}, {"تخصيص", "both"}, {"رجّع بطاقاتك", "home"}, {"شكل رَحب", "home"}, {"رتّب الشاشة بنفسك", "home"}, {"التخطيط", "home"}, {"ترتيب الشاشة", "home"}, {"الألوان والإضاءة", "home"}, {"صفحات الأسهم والمباريات داكنة", "home"},
        {"الخلفية", "home"}, {"حزم الآفاق", "home"}, {"بقاء كل أفق", "home"}, {"الأفق يتبع الوقت", "home"}, {"الأفق يتبع الطقس", "home"},
        {"الساعة", "home"}, {"حجم الساعة", "saver"}, {"تصميم شاشة التوقف", "saver"}, {"الشريط في الوسط", "saver"}, {"مكان الشريط", "saver"}, {"مكان الطقس", "saver"}, {"شكل الساعة", "both"}, {"إظهار الثواني", "both"}, {"نص أوضح", "home"}, {"صور ليلية", "both"}, {"تعتيم الليل", "saver"},
        {"شكل التطبيقات", "home"}, {"ألوان الأيقونات", "home"}, {"مكان جلوسك", "tv"}, {"محاذاة التطبيقات", "home"}, {"حجم الشريط الزجاجي", "home"}, {"صفوف الشريط الزجاجي", "home"}, {"توهّج لون التطبيق", "home"},
        {"زجاج البطاقات", "home"}, {"شكل الشاشة", "home"}, {"شكل البطاقة", "both"}, {"بطاقاتك", "home"}, {"البطاقة الأولى", "home"}, {"البطاقة الثانية", "home"}, {"البطاقة الثالثة", "home"}, {"كمّل المشاهدة", "home"}, {"صفوف تحت المفضلة", "home"},
        {"صور شاشة التوقف", "both"}, {"صوري", "both"}, {"تبديل الصورة كل", "saver"}, {"مكان الصورة", "saver"},
        {"سرعة ألبوم صوري", "both"}, {"شكل صورة ألبوم صوري", "both"}, {"حجم ألبوم صوري", "both"}, {"عنوان ألبوم صوري", "both"}, {"تاريخ الصورة في ألبوم صوري", "both"},
        {"تخلّص من واجهة المصنع", "tv"}, {"رجّع واجهة المصنع", "tv"}, {"قبل ما تحذف التطبيق", "tv"}, {"الوضع البسيط", "both"},
        {"الخروج من تلفزيونك", "tv"}, {"تطبيقات في الشريط", "home"}, {"ترتيب التطبيقات", "home"}, {"ترتيب المفضلة", "home"}, {"تعديل المفضلة", "home"}, {"تطبيقات مقترحة", "home"},
        {"ترتيب كل التطبيقات", "home"}, {"أسماء المصادر", "home"}, {"أول ما يشتغل التلفزيون", "tv"}, {"قفل التطبيقات", "tv"}, {"تفاصيل التطبيقات", "tv"},
        {"مركز التحكم", "home"}, {"زر مركز التحكم", "home"}, {"زر الجوال", "home"}, {"زر المهام", "home"}, {"زر المصادر", "home"}, {"زر الأسواق", "home"}, {"زر المباريات", "home"},
        {"زر تلاوة وأذان", "home"}, {"جرس التحديثات", "home"}, {"الرجوع يفتح شاشة التوقف", "home"}, {"رجوع مرتين يفتح شاشة التوقف", "saver"}, {"حركة فتح شاشة التوقف", "saver"}, {"إضافات تلفزيونك", "home"}, {"علّم زر جديد", "home"}, {"زر الرئيسية يفتح تلفزيونك مباشرة", "home"}, {"وش تفتح أزرار الريموت", "home"}, {"زر يوتيوب في الريموت", "home"}, {"زر نتفليكس في الريموت", "home"}, {"زر Prime Video في الريموت", "home"}, {"زر ديزني بلس في الريموت", "home"}, {"زر Paramount Plus في الريموت", "home"}, {"زر Free TV في الريموت", "home"}, {"الزر المخصص ★ في الريموت", "home"}, {"زر BRAVIA CORE في الريموت", "home"}, {"زر Crunchyroll في الريموت", "home"}, {"زر Google Play في الريموت", "home"}, {"زر SonyLIV في الريموت", "home"}, {"زر Tabii في الريموت", "home"}, {"زر TCL Channel في الريموت", "home"}, {"زر Okko في الريموت", "home"}, {"زر VK في الريموت", "home"}, {"زر Rutube في الريموت", "home"}, {"زر KION في الريموت", "home"}, {"زر Wink في الريموت", "home"}, {"زر IVI في الريموت", "home"},
        {"الأذان", "tv"}, {"أصوات الأذان", "tv"}, {"المؤذن", "tv"}, {"أذاني من ملف", "tv"}, {"الأذان لكل صلاة", "tv"}, {"تنبيه قبل الأذان", "both"}, {"الأدعية والتذكيرات", "tv"}, {"صوتياتي", "tv"}, {"رمضان في البيت", "both"}, {"تذكير سورة الكهف", "both"}, {"دعاء الوسيلة", "both"}, {"أوقات الليل", "both"}, {"الشروق بعد الفجر", "both"}, {"شريط الوقت بين الصلاتين", "saver"}, {"طريقة الحساب", "tv"}, {"وقت العصر", "tv"},
        {"تعديل وقت الصلاة", "tv"}, {"افتح تلاوة وأذان", "tv"},
        {"مباريات اليوم", "tv"}, {"الفرق المتابعة", "both"}, {"حد الفرق", "both"}, {"تطبيق المباريات", "home"}, {"الدوريات كاملة", "both"}, {"بطاقة المباريات لليوم فقط", "home"}, {"تكبير مباراة فريقك", "both"}, {"شكل آخر المباريات", "both"}, {"رياضات أخرى", "both"},
        {"افتح صفحة الأسواق", "home"}, {"الشريط المتحرك", "home"}, {"الشركات الكبيرة", "home"}, {"شريط الأسواق", "saver"}, {"أسواق الشريط", "saver"}, {"السعر أو الاتجاه", "saver"}, {"أجزاء صفحة الأسواق", "home"}, {"الأسواق على شاشة التوقف", "saver"}, {"بطاقة الأسهم", "both"}, {"قائمة الأسهم", "both"}, {"تغيّر الأسهم", "both"}, {"الذهب بالعيار", "both"},
        {"التصنيفات", "both"}, {"اللغات", "both"}, {"مسلسلات مختارة", "both"}, {"أقل تقييم", "both"},
        {"معاينة الشاشة", "saver"}, {"بدء شاشة التوقف بعد", "saver"}, {"إذن شاشة التوقف", "saver"}, {"المحتوى", "saver"}, {"بطاقة ثانية", "saver"}, {"إظهار الآية والحديث", "saver"}, {"تبديل الآية والحديث", "both"},
        {"الآية والحديث", "both"}, {"الخانة اليسرى", "saver"}, {"العدّ التنازلي", "saver"}, {"شريط السنة تحت الساعة", "saver"}, {"المناسبة القادمة", "saver"},
        {"المناسبات الوطنية", "saver"}, {"تهنئة العيد", "both"}, {"تكبير العيد", "both"},
        {"وضع الضيوف", "both"}, {"البيت نايم", "both"}, {"صباح المدرسة", "both"}, {"وش نلعب؟", "tv"}, {"ختمة البيت", "both"}, {"وقت الأطفال كل يوم", "tv"}, {"دور مين؟", "tv"}, {"الرقابة الأبوية", "tv"}, {"تصفية المواقع", "tv"}, {"الجوالات المسموح لها", "tv"}, {"أرقام البيت", "tv"},
        {"التحديثات", "tv"}, {"تحديث تلفزيوني", "tv"}, {"الجديد في التحديث", "tv"}, {"التحديث التلقائي للصفحة", "both"}, {"تحديث صفحة شاشة التوقف", "both"}, {"النسخ التجريبية", "tv"}, {"أرسل ملاحظة عن النسخة التجريبية", "tv"}, {"إعداد تلفزيوني", "tv"}, {"رجّع شاشة التلفزيون الأصلية", "tv"}, {"نسخة احتياطية", "tv"}, {"مسح الملفات المؤقتة", "tv"}, {"تنظيف التلفزيون", "tv"}, {"مصادر البيانات", "both"},
        {"أرسل تقرير", "tv"}, {"ادعم UrTV", "tv"}, {"إحصائية الاستخدام", "tv"},
        // 4.4 beta 4, the findability review: the new rows (and the release session's, placed ahead in ORDER)
        {"أضف صوري من الجوال", "both"}, {"اعرض صورك على التلفزيون", "tv"}, {"أضف من فلاشة أو التنزيلات", "both"}, {"احذف صورة", "both"}, {"إظهار التطبيقات وإخفاؤها", "home"}, {"التطبيقات المخفية", "home"},
        {"حجم البطاقات", "both"}, {"زوايا البطاقات", "both"},
    };

    /** the words shown for a scope, at the row's end; "" for none */
    static String scopeWords(String row) {
        // the owner (the audit, S1): said only on a row that reaches more than one place, and short; a row of one place says nothing (its
        // section says where)
        for (String[] r : SCOPES) if (r[0].equals(row)) return "both".equals(r[1]) ? "الرئيسية والتوقف" : "tv".equals(r[1]) ? "كل التلفزيون" : "";
        return "";
    }

    /** Arabic letters in one form for matching: no tashkeel or tatweel, alef/ya/ta-marbuta folded, lower case. */
    static String fold(String t) {
        StringBuilder b = new StringBuilder();
        for (char c : t.toLowerCase(java.util.Locale.ROOT).toCharArray()) {
            if (c >= 0x064B && c <= 0x065F || c == 0x0640 || c == 0x0670 || c == 0x2066 || c == 0x2069) continue;
            if (c == 'أ' || c == 'إ' || c == 'آ' || c == 'ٱ') c = 'ا';
            else if (c == 'ى') c = 'ي';
            else if (c == 'ة') c = 'ه';
            b.append(c);
        }
        return b.toString().trim();
    }

    /**
     * The rows that answer a typed word, best first: the name starts with it, the name holds it, an alias, the section's name holds it. Each result is
     * {row key, category}; never the search's own row (it has no screen of its own).
     */
    static java.util.List<String[]> search(String query) {
        String q = fold(query);
        java.util.List<String[]> out = new java.util.ArrayList<>();
        if (q.isEmpty()) return out;
        java.util.List<String[]> starts = new java.util.ArrayList<>(), holds = new java.util.ArrayList<>(), sect = new java.util.ArrayList<>(), alias = new java.util.ArrayList<>();
        // R-1674: the other names are asked once for the question, not once for every row (a row times a name: two seconds and more on the screen's own thread of a weak TV)
        java.util.Set<String> named = new java.util.HashSet<>(), once = new java.util.HashSet<>();
        String[] ts = q.split("\\s+");
        Folded f = Folded.get();
        for (int i = 0; i < f.alias.length; i++) if (answers(f.alias[i], f.aliasWords[i], q, ts)) named.add(f.row[i]);
        for (int i = 0; i < f.old.length; i++) if (f.old[i].contains(q) || answers(f.old[i], f.oldWords[i], q, ts)) once.add(OLD_ROWS[i][1]);   // the name it had
        for (String[] r : rows()) {
            if (SEARCH.equals(r[1])) continue;
            String name = fold(r[0]);
            String[] hit = {r[0], r[1]};
            if (name.startsWith(q)) starts.add(hit);
            else if (name.contains(q)) holds.add(hit);
            else {
                if (named.contains(name) || once.contains(r[0])) alias.add(hit);
                else if (fold(name(r[1])).contains(q)) sect.add(hit);
            }
        }
        out.addAll(starts); out.addAll(holds); out.addAll(alias); out.addAll(sect);
        return out;
    }

    /** the other names of the rows, folded and cut into words once */
    private static final class Folded {
        private static Folded one;
        final String[] alias, row, old;
        final String[][] aliasWords, oldWords;
        private Folded() {
            alias = new String[ALIASES.length]; row = new String[ALIASES.length]; aliasWords = new String[ALIASES.length][];
            for (int i = 0; i < ALIASES.length; i++) { alias[i] = fold(ALIASES[i][0]); row[i] = fold(ALIASES[i][1]); aliasWords[i] = alias[i].split("\\s+"); }
            old = new String[OLD_ROWS.length]; oldWords = new String[OLD_ROWS.length][];
            for (int i = 0; i < OLD_ROWS.length; i++) { old[i] = fold(OLD_ROWS[i][0]); oldWords[i] = old[i].split("\\s+"); }
        }
        static synchronized Folded get() { if (one == null) one = new Folded(); return one; }
    }

    /** a word without its «ال» (العيد = عيد), when something is left */
    static String bare(String w) { return w.startsWith("ال") && w.length() > 3 ? w.substring(2) : w; }

    /**
     * An alias answers a typed question when it starts with the whole of it (as before), or when a word of the question (three letters or more, with or
     * without «ال») is one of its words; the last word may be half typed. «كم باقي على رمضان», «عيد» and «الإفطار» find «المناسبة القادمة», while
     * «تاسي» does not find «يوم التأسيس» (a word inside a question must be whole). {@code a}: the alias folded, {@code ws} and {@code ts}: its words and the question's.
     */
    private static boolean answers(String a, String[] ws, String q, String[] ts) {
        if (a.startsWith(q)) return true;
        for (int i = 0; i < ts.length; i++) {
            String t = bare(ts[i]);
            if (t.length() < 3) continue;
            boolean last = i == ts.length - 1 && ts.length > 1;
            for (String w : ws) if (last ? bare(w).startsWith(t) : bare(w).equals(t)) return true;
        }
        return false;
    }

    /** The category of a row (its FocusKey.key); one not named goes with its group's ({@code group}, a header's category), else «شاشة التوقف». */
    static String of(String key, String group) {
        key = today(key);
        for (String[] r : rows()) if (r[0].equals(key)) return r[1];
        return group != null ? group : SAVER;
    }

    /** The category of a group header, null for one not named. */
    static String ofHeader(String text) {
        for (String[] h : heads()) if (h[0].equals(text)) return h[1];
        return null;
    }

    private static String[] find(String category) {
        for (String[] c : cats()) if (c[0].equals(category)) return c;
        return null;
    }

    /** A category's name, null for none. */
    static String name(String category) {
        String[] c = find(category);
        return c == null ? null : c[1];
    }

    /** The line under a category's title on its own screen, "" for none. */
    static String about(String category) {
        String[] c = find(category);
        return c == null ? "" : c[2];
    }

    /** The screen a category's button is on: null for the first screen (and for none). */
    static String parent(String category) {
        String[] c = find(category);
        return c == null ? null : c[3];
    }

    /** The row a DIRECT button runs at once, null for a button that opens a screen. */
    static String direct(String category) {
        String[] c = find(category);
        return c == null || c[4].isEmpty() ? null : c[4];
    }

    /** A screen of buttons (the first, «البطاقات», «المزيد»): a category some others are in. */
    static boolean hasTiles(String category) {
        if (category == null) return true;
        for (String[] c : cats()) if (category.equals(c[3])) return true;
        return false;
    }

    /** 4.4 «شاشة التوقف» has a button of its own again: only where «شاشتك» cannot be shown (SettingsActivity.noRooms) */
    static volatile boolean apart;

    /** The buttons of a screen (null: the first one), in order; «شاشة التوقف» is inside «شاشتك». */
    /** a section «شاشتك» shows inside its rooms: the screensaver's, and the photos' (27 Dec, the owner: each thing in one place) */
    static boolean door(String category) { return SAVER.equals(category) || PHOTOS.equals(category); }

    static String[] tiles(String screen) {
        java.util.List<String> out = new java.util.ArrayList<>();
        for (String[] c : cats()) if ((screen == null ? c[3] == null : screen.equals(c[3])) && (apart || !door(c[0]))) out.add(c[0]);
        return out.toArray(new String[0]);
    }

    /** Where a category's button is on its screen, -1 for none. */
    static int index(String category) {
        String[] on = tiles(parent(category));
        for (int i = 0; i < on.length; i++) if (on[i].equals(category)) return i;
        return -1;
    }

    /** The first screen's first button is wide, alone on its line; the other screens have none. */
    static boolean wide(String screen) { return screen == null; }

    /**
     * The D-pad on a screen of buttons, two to a row, the first on the right (an Arabic screen); with {@code wide} the first button is alone
     * on the top line: the button a key goes to from button {@code i} of {@code n}, or NONE at an edge (nothing wraps, and no button is ever its own next).
     * dir: 0 up, 1 down, 2 left, 3 right.
     */
    static final int NONE = -1;
    static int next(int i, int n, int dir, boolean wide) {
        if (!wide) return next(i, n, dir);
        if (i == 0) return dir == 1 && n > 1 ? 1 : NONE;              // the wide one: down to the right one under it
        if (dir == 0 && i - 1 < 2) return 0;                     // up from the first pair: the wide one
        int j = next(i - 1, n - 1, dir);                         // the pairs under it, counted from 0
        return j == NONE ? NONE : j + 1;
    }

    /** {@link #next(int, int, int, boolean)} without a wide button. */
    static int next(int i, int n, int dir) {
        int col = i % 2;
        switch (dir) {
            case 0: return i >= 2 ? i - 2 : NONE;
            case 1: return i + 2 < n ? i + 2 : NONE;
            case 2: return col == 0 && i + 1 < n ? i + 1 : NONE;   // the second of a row is on the left of the first
            case 3: return col == 1 ? i - 1 : NONE;
            default: return NONE;
        }
    }

    /** 4.4 beta 2 «كنبة» v2 (the owner approved docs/mockups/settings-style/couch-v2-*): the one plain line under a focused section's big name,
     *  what is inside, shorter than CATEGORIES' own line; none for the search */
    static final String[] SHORT_KEYS = {SIMPLE, PRAY, PHOTOS, LOOK, SAVER, APPS, CONTENT, FAMILY, LANG, UPDATE};
    static final String[] SHORT_LINES = {
        "ساعة وتطبيقاتك، وبس",
        "الأذان والمؤذن والتنبيهات والأدعية",
        "أضف صورك أو احذفها، والخلفيات",
        "شكل الرئيسية وشاشة التوقف، بالصورة",
        "متى تبدأ، وما يظهر عليها",
        "شريط التطبيقات والمخفية، والأزرار",
        "فرقك ودورياتك، والأسواق، وجديد المسلسلات",
        "ختمة البيت، ورمضان، والعيد، والضيوف، والأطفال",
        "اللغة والأرقام، والمدينة والطقس",
        "الإصدار والتحديث، وإرسال تقرير"};
    static String shortLine(String category) { int i = java.util.Arrays.asList(SHORT_KEYS).indexOf(category); return i < 0 ? "" : SHORT_LINES[i]; }
}
