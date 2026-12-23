package sa.urtv.screensaver;

/**
 * The family games, first to last as the games list shows them (docs/GAMES-KIT.md; no Android here, tests/GamesKitTest.java). Adding a game is ONE line here
 * (plus its activity in the manifest); the list, its tiles and the «قريبًا» mark come from it. `ready` off = the tile says «قريبًا» and opens nothing.
 * `phones` = the game cannot be played without phones (only «الأسرع»): its tile says «بالجوالات»; every other game is played with one remote.
 * The Arabic words are marked for the English table in QuizGamesActivity.WORDS (this file has no S in it).
 */
final class GameRegistry {
    private GameRegistry() {}

    static final class Game {
        /** the id (games/<id>/SPEC.md, the data file's name), the Arabic name, one line about it, the activity's simple class name in this package */
        final String id, name, line, activity; final boolean phones, ready;
        Game(String id, String name, String line, String activity, boolean phones, boolean ready) { this.id = id; this.name = name; this.line = line; this.activity = activity; this.phones = phones; this.ready = ready; }
    }

    static final Game[] ALL = {
        new Game("quiz", "الأسرع", "الكل يجاوب من جواله، والأسرع يكسب", "QuizActivity", true, true),
        new Game("khanat", "خمس خانات", "حرف واحد، وخانة لكل من حيوان ونبات وجماد وبلاد واسم", "KhanatActivity", false, true),
        new Game("missing-word", "الكلمة المفقودة", "جملة ناقصة كلمة، من يكملها؟", "MissingWordActivity", false, true),
        new Game("odd-one", "واحد مو معنا", "الكل يعرف الكلمة إلا واحد، من هو؟", "OddOneActivity", false, true),
        new Game("charades", "بدون كلام", "مثّل الكلمة وفريقك يخمّنها", "CharadesActivity", false, true),
        new Game("letter-hive", "خلية الحروف", "فريقان يتسابقان على وصل الخلية", "LetterHiveActivity", false, true),
        new Game("word5", "خمّن الكلمة", "كلمة من خمسة حروف في ست محاولات", "Word5Activity", false, true),
        new Game("domino", "دومينو", "أحجارك في جوالك، والطاولة على التلفزيون", "DominoActivity", false, true),
        new Game("forehead", "على جبيني", "الجوال على جبينك، والفريق يوصف لك الكلمة", "ForeheadActivity", true, true),
        new Game("author", "من كاتبها؟", "الكل يكتب إجابة، وتخمّنون من كتبها", "AuthorActivity", true, true),
        new Game("closest", "أقرب رقم", "خمّنوا الرقم، والأقرب يكسب", "ClosestActivity", true, true),
        new Game("liar", "واحد يكذب", "ثلاثة يحكون وواحد منهم يكذب، فمن هو؟", "LiarActivity", true, true),
        new Game("emoji", "اقرأ الإيموجي", "إيموجي يدل على كلمة، والأسرع يعرفها", "EmojiActivity", true, true),
        new Game("link", "اربط الكلمات", "تلميح بكلمة واحدة يربط كلمات فريقك على اللوحة", "LinkActivity", true, true),
        new Game("night", "الذيب بيننا", "واحد منكم ذيب، من يكشفه؟", "NightActivity", true, true),
        new Game("draw", "ارسم وخمّن", "ارسم بإصبعك والباقي يخمّن", "DrawActivity", true, true),
        new Game("quran-verse", "كمّل الآية", "أكمل الآية من أربعة خيارات", "QuranVerseActivity", true, true),
        new Game("reciter", "من القارئ؟", "اسمعوا آية كاملة واعرفوا القارئ", "QuranReciterActivity", true, true),
        new Game("who-said", "من قالها؟", "كلمة مشهورة أو بيت شعر، مين قائلها؟", "WhoSaidActivity", true, true),
        new Game("maths", "سباق الحساب", "أسرع من يحسب أولًا", "MathActivity", true, true),
        new Game("logic", "ألغاز المنطق", "فكّروا قبل لا يسبقكم غيركم", "LogicActivity", true, true),
        new Game("packs", "حزم المحتوى", "حجم ما حمّلتموه من الألعاب، واحتفظوا به أو احذفوه", "GamePacksActivity", false, true),
    };

    /** how many play it, {least, most}, for the games page; null: nothing is said (the packs, an engine game). tests/games_kit_test.py keeps it the same as the games' own numbers */
    static int[] players(String id) {
        switch (id) {
            case "quiz": case "word5": return new int[] {1, 12};
            case "charades": case "letter-hive": case "forehead": return new int[] {2, 12};
            case "khanat": return new int[] {2, 10};
            case "closest": case "emoji": case "quran-verse": return new int[] {1, 10};
            case "maths": case "logic": return new int[] {1, 8};
            case "missing-word": return new int[] {1, 4};
            case "reciter": case "who-said": return new int[] {1, 10};
            case "domino": return new int[] {2, 4};
            case "odd-one": case "author": case "draw": case "liar": case "night": return new int[] {3, 10};
            case "link": return new int[] {4, 10};
            default: return null;
        }
    }

    /** the games that can be played with the phones (every game that has a phone mode: «الأسرع», the party games and the older games' phase 1): the list's tag and the «بالجوالات» filter use this list, so every game with the phone picture stays when the list is filtered; a game whose phone mode is added later goes here */
    static final String[] PHONE_GAMES = {"quiz", "khanat", "missing-word", "letter-hive", "word5", "odd-one", "charades", "domino", "forehead", "author", "closest", "liar", "emoji", "link", "night", "draw", "quran-verse", "reciter", "who-said", "maths", "logic"};
    /** the engine games (GameReleaseStore) are played with phones, and their ids in the hub start with «e:» */
    static boolean inPhones(String id) { if (id.startsWith("e:")) return true; return inPhonesList(id); }
    private static boolean inPhonesList(String id) { for (String g : PHONE_GAMES) if (g.equals(id)) return true; return false; }

    /**
     * «طريقة اللعب» (the panel behind the «!» of a start screen, docs/GAMES-KIT.md): one row a game, `{id, goal, phones, scoring, end, step 1, step 2…}` in Arabic (`phones` is empty when the game has no phone mode). The words are
     * docs/mockups/howto/TEXTS.md, written from each game's rules; each has its English in i18n/en/saver.tsv and its mark in Words.java (tests/howto_test.py keeps the three the same). The panel shows them through S.tv.
     */
    static final String[][] HOWTO = {
        {"quiz", "الكل يجاوب من جواله، والأسرع والأدق ياخذ نقاط أكثر.", "كل واحد يجاوب من جواله، والأسرع ياخذ أكثر. وبريموت واحد السؤال لفريق واحد بالدور: زر اختيار يحدد الجواب، ومرة ثانية يأكده، والصح بنقطة.", "الجواب الصحيح 500 + حتى 500 حسب الوقت الباقي. ثلاث إجابات صحيحة متتالية: +50، والرابعة +100، والخامسة وما بعدها +150. الخطأ أو عدم الجواب: صفر.", "بعد آخر سؤال تظهر منصة أول ثلاثة (▼ للقائمة كاملة)، وبعدها تلعبون مرة أخرى أو تغيّرون الإعدادات أو تخرجون.", "اختاروا الفئة والمستوى وعدد الأسئلة بالأسهم وزر اختيار، ثم افتحوا الغرفة.", "كل لاعب يمسح الرمز أو يفتح العنوان في جواله ويكتب اسمه.", "اضغطوا ابدأ. بالجوالات لكل سؤال 20 ثانية، وبالريموت تختارون الوقت. وتقدر تلعب لحالك وتكسر رقمك.", "اضغط جوابًا في جوالك: الضغطة الأولى تقفله. السؤال ينتهي قبل الوقت إذا جاوب الجميع."},
        {"khanat", "لكل حرف تظهر خانات (حيوان، نبات، جماد، بلاد، اسم): اكتبوا كلمة لكل خانة تبدأ بالحرف قبل الآخرين.", "كل جوال لاعب: يكتب إجاباته، وتظهر على التلفزيون عند الكشف، ويقترح اللعب أحكامًا أولية يغيّرها المضيف.", "10 لإجابة صحيحة لم يكتبها غيرك، 5 إذا كتبها غيرك أيضًا، صفر لا شيء. من خلّص أول وكل خاناته صحيحة: +5.", "بعد آخر جولة (3 أو 5 أو 8) يفوز الأعلى نقاطًا؛ التعادل في المركز الأول تحسمه جولة فاصلة بخانة واحدة.", "اختاروا الجولات والوقت ونوع اللعب (فرق أو أفراد) ثم اضغطوا ابدأ.", "الحرف يلف ثم يوقف: اكتبوا على ورقة أو قولوا أجوبتكم.", "من يخلّص أول يضغط زر اختيار ويقول خلّصنا، ثم تختارون من خلّص أول.", "تُكشف الخانات واحدة واحدة: اتفقوا بصوت عالٍ، وعلّموا جواب كل فريق بزر اختيار: صحيحة أو مكررة أو بدون. وزر أمثلة يُظهر أمثلة للحرف."},
        {"missing-word", "جملة ناقصة كلمة: قولوا الكلمة الصحيحة.", "كل جوال فريق: يكتب الكلمة بنفسه، والجواب الصحيح يُحتسب فورًا، وغيره يحكم فيه المضيف.", "صح: 10 نقاط، وبعد التلميح 5. الخطف: 5 للفريق الذي خطف.", "بعد آخر سؤال (5 أو 10 أو 15) يفوز الأعلى نقاطًا.", "اختاروا النوع (حكمة ومثل، معلومة) وعدد الفرق والأسئلة والوقت، ثم اضغطوا ابدأ. وتقدر تلعب لحالك وتكسر رقمك.", "تظهر الجملة وفيها فراغ. الفريق صاحب الدور يقول الكلمة بصوت عالٍ في الوقت المحدد.", "زر تلميح (مرة لكل سؤال) يُظهر أول حرف، وزر اكشف الكلمة يُظهر الجواب.", "يعلّم المضيف الجواب صح أو خطأ، ومع الخطف يجرّب الفريق التالي."},
        {"odd-one", "الكل يعرف الكلمة إلا واحد: اكشفوه، أو إن كنت أنت هو فاخفِ أنك لا تعرفها.", "كل جوال يشوف كلمته فورًا، والتصويت من الجوالات.", "انكشف وأخطأ التخمين: نقطة لكل لاعب آخر. انكشف وأصاب: نقطة له. لم ينكشف: نقطتان له.", "بعد آخر جولة (3 أو 5) يفوز الأعلى؛ التعادل يتشاركونه.", "من 3 إلى 10 لاعبين، ثم اختاروا الجولات والكلام (لفّة أو لفّتان) واضغطوا ابدأ.", "الريموت يمشي بين اللاعبين: كل واحد يشوف كلمته وحده ويخفيها بزر اختيار. الذي برا السالفة يشوف الموضوع فقط.", "كل واحد يتكلم عن الكلمة بدون أن يقولها، وزر اختيار ينقل الدور.", "يشير الجميع على من يظنونه، والمضيف يختار اللي عليه أصابع أكثر، أو ما اتفقنا إذا اختلفتوا.", "إذا انكشف يحاول تخمين الكلمة."},
        {"charades", "مثّل الكلمة (أو وصّفها) ليخمّنها فريقك قبل انتهاء الوقت.", "الكلمة تظهر على جوال الممثل فقط، والتلفزيون لا يعرضها أبدًا.", "نقطة لكل كلمة صحيحة، والمخالفة تخصم نقطة (ليست أقل من صفر).", "كل فريق يلعب 3 أدوار. التعادل في الصدارة: كلمة واحدة لكل فريق متعادل في 30 ثانية. وإذا لعبتوا كلكم سوا: ثلاثة أدوار، والتلفزيون يحفظ أفضل نتيجة لكم.", "اختاروا الطريقة (بدون كلام أو وصّف)، والفرق (2 إلى 4، أو كلكم سوا إذا كنتم قليل)، والوقت (45 أو 60 أو 90 ثانية)، ثم اضغطوا ابدأ.", "من يمثّل يستلم الريموت ويشوف الكلمة وحده، ثم يخفيها بزر اختيار ويبدأ الوقت.", "زر اختيار = صح والكلمة التالية. ◀ = تخطّي (3 مرات في الدور). ▲ تُظهر الكلمة 3 ثوانٍ. ▼ = مخالفة (في طريقة وصّف إذا كانت مفعّلة)."},
        {"letter-hive", "صلوا الجهتين المخصصتين لفريقكم على لوحة الخلايا السداسية قبل الفريق الآخر.", "على كل سؤال أسرع من يضغط زر الجرس في جواله هو من يجاوب. الجوالات تأخذ الفريقين بالتناوب.", "لا نقاط: اللوحة هي التي تحسم.", "أول فريق يكمل سلسلة متصلة بين جهتيه يفوز، وتُضاء السلسلة.", "الفريق الأول يصل يمين اللوحة بيسارها، والثاني أعلاها بأسفلها.", "الفريق صاحب الدور يحرّك الإطار بالأسهم إلى خلية حرّة ويضغط اختيار، ويظهر سؤال جوابه يبدأ بحرف الخلية.", "جاوبوا بصوت عالٍ. زر خيارات يُظهر خيارات كلها تبدأ بحرف الخلية، وزر اكشف الجواب يُظهره.", "المضيف يختار من جاوب صح والخلية له. وإذا اختار ما أحد تبقى الخلية حرّة.", "من جاوب صح يختار الحرف التالي (أو بالتناوب، حسب الإعداد)."},
        {"word5", "خمّنوا كلمة عربية من خمسة حروف في عدد محدود من المحاولات (6 افتراضيًا).", "لوحة وحدة للكل: كل الجوالات تكتب في نفس السطر، والتلفزيون يعرض كل حرف أول ما ينكتب. يكفي جوال واحد يكتب والباقين يشوفون التلفزيون.", "لا نقاط.", "تفوزون إن عرفتم الكلمة، وتُعرض الكلمة بعد الفوز أو الخسارة.", "اختاروا المحاولات (6 أو 5 أو 7) والفئة (للجميع أو أطفال) ثم اضغطوا ابدأ. الكلمة يختارها التلفزيون ولا يراها أحد.", "حرّكوا الإطار على لوحة الحروف بالأسهم واكتبوا بزر اختيار. زر حذف يمسح حرفًا، وزر إدخال يرسل التخمين.", "بعد كل تخمين: أخضر = الحرف في مكانه، أصفر = في الكلمة في مكان آخر، رمادي = ليس فيها.", "إذا كانت الكلمة غير معروفة يقول لكم التلفزيون، ولا تُحسب محاولة."},
        {"domino", "تخلّص من أحجارك أولًا، أو اجعل مجموع نقاط أحجارك أقل ما يمكن.", "كل جوال هو يد صاحبه، والتلفزيون يعرض السلسلة وعدد أحجار كل لاعب.", "من يلعب كل أحجاره يأخذ مجموع نقاط أحجار الباقين. في الجولة المسدودة يفوز الأقل نقاطًا ويأخذ مجموع الباقين.", "أول من يصل إلى الهدف يفوز.", "اختاروا اللاعبين (1 إلى 4) والكمبيوتر ومستواه والهدف (50 أو 100 أو 150) ثم اضغطوا ابدأ.", "الريموت يمشي بين اللاعبين: اضغط أظهر أحجاري، ثم ◀ ▶ لاختيار حجر وزر اختيار لوضعه.", "إذا صلح الحجر على الطرفين اختر الطرف بـ◀ ▶.", "إذا ما عندك حجر مناسب اسحب من المخزون حتى يصلح حجر، وإذا انتهى المخزون مرّر الدور."},
        {"forehead", "خمّن الكلمة اللي على جبينك، والباقين يوصفونها بدون ما يقولونها.", "ضع الجوال على جبينك واضغط جاهز. نزّله: صح. ارفعه: تخطّي. ويكفي جوال واحد.", "نقطة لكل كلمة صح. التخطّي ما يخصم شيء.", "بعد آخر دور يفوز الأعلى. وإذا لعبتوا كلكم سوا، التلفزيون يحفظ أفضل نتيجة لكم.", "اختاروا ريموت واحد أو جوالات، وفريقين إلى أربعة، أو كلكم سوا إذا كنتم قليل.", "بريموت واحد: اللي يخمّن يعطي ظهره للتلفزيون، والكلمة على الشاشة للباقين.", "زر اختيار = صح والكلمة اللي بعدها. ◀ = تخطّي."},
        {"author", "اكتب إجابة مضحكة، وخمّن مين كتب كل إجابة.", "", "تخمين صح: نقطة لك. تخمين غلط: نقطة للكاتب.", "بعد آخر سؤال يفوز الأعلى نقاطًا.", "من 3 إلى 10 لاعبين، كل واحد بجواله. هاللعبة بالجوالات بس، لأن كل واحد يكتب بالسر.", "التلفزيون يعرض سؤال، وكل واحد يكتب إجابة قصيرة.", "تطلع الإجابات وحدة وحدة بدون أسماء، وتخمّنون الكاتب.", "إذا كانت إجابتك، اختر أي اسم. ما ينحسب، وما أحد يدري."},
        {"closest", "سؤال جوابه رقم: جيبوا أقرب رقم له.", "كل واحد يكتب رقمه في جواله، ويكفي جوال واحد.", "بريموت واحد: نقطة لأقرب رقم من الأربعة. بالجوالات: الأقرب 3 (5 إذا كان بالضبط)، ثم 2، ثم 1.", "بعد آخر سؤال يفوز الأعلى. وإذا تعادلوا بالريموت، سؤال زيادة لكل واحد. ولحالك: التلفزيون يحفظ أفضل نتيجة لك.", "اختاروا ريموت واحد أو جوالات، ومن يلعب: لحالي أو فرق أو أفراد.", "بريموت واحد السؤال لفريق واحد بالدور: زر اختيار يحدد الجواب، ومرة ثانية يأكده.", "بعد كل سؤال يظهر الرقم الصحيح. ولحالك بالجوال: نقطة إذا كان رقمك قريب."},
        {"liar", "ثلاثة يحكون قصصهم وواحد منهم يكذب. اكشفوه.", "كل واحد يشوف سره في جواله، ويصوّت منه.", "اللي يكشف الكذّاب له نقطة. وإذا كشفه أقل من نص اللاعبين، للكذّاب نقطتين.", "بعد آخر جولة يفوز الأعلى نقاطًا.", "من 3 إلى 10 لاعبين، بريموت واحد أو بالجوالات.", "التلفزيون يختار ثلاثة وموضوع. كل واحد منهم يشوف سره وحده: يحكي قصة حقيقية أو يكذب.", "بريموت واحد: الريموت يمر عليهم، والباقين يغطون عيونهم.", "يحكون، والباقي يسألون. بعدها الكل يصوّت، حتى اللي حكوا."},
        {"emoji", "اعرف الكلمة اللي يدل عليها سطر الإيموجي قبل الباقين.", "كل واحد يختار الجواب من أربعة في جواله، ويكفي جوال واحد.", "بريموت واحد: نقطة لكل جواب صح. بالجوالات: الأول 3، الثاني 2، والباقي 1. الخطأ ما يخصم شيء.", "بعد آخر سؤال يفوز الأعلى. وإذا تعادلوا بالريموت، سؤال زيادة لكل واحد. ولحالك: التلفزيون يحفظ أفضل نتيجة لك.", "اختاروا ريموت واحد أو جوالات، ومن يلعب: لحالي أو فرق أو أفراد.", "بريموت واحد السؤال لفريق واحد بالدور: زر اختيار يحدد الجواب، ومرة ثانية يأكده.", "مثال: 🍚🍗 = كبسة."},
        {"link", "تلميح بكلمة وحدة من كابتنكم يوصلكم لكلمات فريقكم قبل الفريق الثاني.", "من 4 إلى 10 جوالات. أول جوال في كل فريق للكابتن، والمفتاح عليه وحده، والباقي يلمسون الكلمات.", "ما فيه نقاط.", "أول فريق يكشف كل كلماته يفوز. ومن يكشف كلمة النهاية يخسر على طول.", "فريقين من 4 إلى 10 أشخاص: كل فريق كابتن ومعه واحد يخمّن على الأقل.", "بريموت واحد: الكابتن ياخذ الريموت والباقي يغطّون عيونهم، يشوف المفتاح ويحدد العدد ويخفيه.", "الكابتن يقول كلمة وحدة وكم كلمة تربط، والفريق يختار من اللوحة. وزر أنهينا يوقف الدور.", "كلمتكم: كمّلوا. كلمة ما هي لأحد أو للفريق الثاني: يخلص دوركم."},
        {"night", "القرية تكشف الذيب، والذيب ياخذ أهل القرية واحد واحد.", "", "لا نقاط.", "تكسب القرية إذا طلع آخر ذيب، ويكسب الذيب إذا صار الذيابة بعدد الباقين.", "من 3 إلى 10 جوالات. كل جوال ياخذ دور بالسر: ذيب أو حارس أو قصّاص الأثر أو من أهل القرية.", "بالليل الكل يختار واحد من جواله: الذيب ياخذه، والحارس يحميه، وقصّاص الأثر يسأل هو ذيب ولا لا، والباقي يخمّن.", "الصباح تعرفون مين راح وتتكلمون 90 ثانية. إذا كنتم 3 أو 4 فأول ليلة ما ياخذ الذيب أحد.", "ثم تصوّتون من جوالاتكم، والتعادل ما يطلّع أحد."},
        {"draw", "ارسموا الكلمة بالإصبع، والباقي يخمّنها.", "", "أول تخمين صح 3، الثاني 2، والباقي 1. ومن يرسم له نقطة عن كل تخمين صح.", "كل واحد يرسم مرة أو مرتين، ويفوز الأعلى.", "من 3 إلى 10 جوالات. الجوال هو القلم، والكلمة على جوال من يرسم وحده.", "جوال واحد يستلم كلمة ويرسمها، والرسم يطلع على التلفزيون أول بأول.", "الباقي يكتبون تخمينهم في جوالاتهم. بدون حروف ولا أرقام في الرسم.", "يخلص الدور إذا خمّن الكل أو خلص الوقت، وتقدرون تلعبون بدون وقت."},
        {"quran-verse", "أكمل الآية باختيار تمامها من أربعة.", "كل واحد يختار الجواب من أربعة في جواله، ويكفي جوال واحد.", "بريموت واحد: نقطة لكل جواب صح. بالجوالات: الأول 3، الثاني 2، والباقي 1. الخطأ ما يخصم شيء.", "بعد آخر سؤال يفوز الأعلى. وإذا تعادلوا بالريموت، سؤال زيادة لكل واحد. ولحالك: التلفزيون يحفظ أفضل نتيجة لك.", "اختاروا ريموت واحد أو جوالات، ومن يلعب: لحالي أو فرق أو أفراد.", "بريموت واحد السؤال لفريق واحد بالدور: زر اختيار يحدد الجواب، ومرة ثانية يأكده.", "بعد كل سؤال يظهر اسم السورة ورقم الآية. وهذه اللعبة بدون أي صوت."},
        {"reciter", "تسمعون آية كاملة وتعرفون من القارئ من بين أربعة.", "كل واحد يختار من جواله، لحاله أو مع فريقه. جواب الفريق هو اختيار أغلبه.", "كل واحد لحاله: أول صح 3، الثاني 2، والباقي 1. الفرق: نقطة لكل فريق صح. الخطأ ما ينقص شي.", "بعد آخر مقطع يفوز الأعلى. بالريموت وعند التعادل: مقطع زيادة لكل فريق متعادل.", "اختاروا الجوالات أو الريموت، وفريقين أو كل واحد لحاله، ثم اضغطوا ابدأ. واللي لحاله يلعب ويحفظ أفضل نتيجة له.", "أول مرة يسألكم التلفزيون قبل ما ينزّل 100 مقطع. ما ينزل شي إلا إذا وافقتوا.", "الآية تنسمع لآخرها، والجواب ما يطلع إلا بعدها. وزر نعيدها يعيدها مرة وحدة.", "بالريموت كل مقطع لفريق: زر اختيار مرة يعلّم الجواب، ومرة ثانية يأكده.", "بعد الجواب يطلع اسم القارئ والسورة ورقم الآية."},
        {"who-said", "كلمة مشهورة أو بيت شعر أو مثل، وتعرفون من قائلها من بين أربعة أسماء.", "كل واحد يختار من جواله، لحاله أو مع فريقه. جواب الفريق هو اختيار أغلبه.", "كل واحد لحاله: أول صح 3، الثاني 2، والباقي 1. الفرق: نقطة لكل فريق صح. الخطأ ما ينقص شي.", "بعد آخر سؤال يفوز الأعلى. بالريموت وعند التعادل: سؤال زيادة لكل فريق متعادل.", "اختاروا الجوالات أو الريموت، وفريقين أو كل واحد لحاله، ثم اضغطوا ابدأ. واللي لحاله يلعب ويحفظ أفضل نتيجة له.", "بعدها اختاروا وش تبون: كلمات سعودية، شعر، أمثال، من العالم، أو خلطة من كل شي.", "الكلمة تطلع على التلفزيون، والأسماء الأربعة على الجوالات. والمثل نسأل عن أول من يقال إنه قاله.", "بالريموت كل سؤال لفريق: زر اختيار مرة يعلّم الجواب، ومرة ثانية يأكده.", "بعد الجواب يطلع الاسم الصحيح ومعلومة قصيرة عن الكلمة."},
        {"maths", "احسب المسألة قبل الباقين.", "كل واحد يكتب الجواب بلوحة الأرقام في جواله، ويكفي جوال واحد.", "بريموت واحد: نقطة لكل جواب صح. بالجوالات: الأول 3، الثاني 2، والباقي 1. الخطأ ما يخصم شيء.", "بعد آخر سؤال يفوز الأعلى. وإذا تعادلوا بالريموت، سؤال زيادة لكل واحد. ولحالك: التلفزيون يحفظ أفضل نتيجة لك.", "اختاروا ريموت واحد أو جوالات، ومن يلعب: لحالي أو فرق أو أفراد.", "بريموت واحد السؤال لفريق واحد بالدور: زر اختيار يحدد الجواب، ومرة ثانية يأكده.", "اختاروا المستوى (سهل، متوسط، صعب) والوقت، أو العبوا بدون وقت."},
        {"logic", "فكّروا وحلّوا اللغز قبل الباقين.", "كل واحد يختار الجواب من أربعة في جواله، ويكفي جوال واحد.", "بريموت واحد: نقطة لكل جواب صح. بالجوالات: الأول 3، الثاني 2، والباقي 1. الخطأ ما يخصم شيء.", "بعد آخر سؤال يفوز الأعلى. وإذا تعادلوا بالريموت، سؤال زيادة لكل واحد. ولحالك: التلفزيون يحفظ أفضل نتيجة لك.", "اختاروا ريموت واحد أو جوالات، ومن يلعب: لحالي أو فرق أو أفراد.", "بريموت واحد السؤال لفريق واحد بالدور: زر اختيار يحدد الجواب، ومرة ثانية يأكده.", "الألغاز: من الأطول أو الأقصر، العدد التالي، العدد المختلف، والأعمار."},
    };
    /** the how-to row of a game (see HOWTO), or null when it has none */
    static String[] howto(String id) { for (String[] r : HOWTO) if (r[0].equals(id)) return r; return null; }
    /** the games of this list that are held back: the hub shows one only when the release file (GameReleaseStore.nativeOn) has turned it on for this TV's group. None now: all of them are ready */
    static final String[] HELD = {};
    /** the game cannot be played without phones (the tile and the setup page say «جوال», every other game says «ريموت»): «الأسرع» and the party games, every game of the engine */
    static boolean needsPhones(String id) {
        if (id == null) return false;
        if (id.startsWith("e:") || id.startsWith("e-")) return true;
        for (Game g : ALL) if (g.id.equals(id)) return g.phones;
        return false;
    }
    /** how a game can be played, for the tile's tag: 0 one remote only, 1 the remote or phones (the player chooses on the setup page), 2 phones only */
    static int way(String id) { return needsPhones(id) ? (remoteWay(id) ? 1 : 2) : inPhones(id) ? 1 : 0; }
    /** the party games that also have a one-remote way (they ask «كيف تلعبون؟», and their room has «نلعب بالريموت»; docs/GAMES-REMOTE.md) */
    static final String[] REMOTE_WAY = {"quiz", "forehead", "closest", "liar", "emoji", "link", "quran-verse", "reciter", "who-said", "maths", "logic"};
    static boolean remoteWay(String id) { for (String g : REMOTE_WAY) if (g.equals(id)) return true; return false; }
    /** the game can be played with ONE remote (docs/games/PLAY-MODES.md): an older game (it has «كيف تلعبون؟» with «ريموت واحد») or a party game of REMOTE_WAY. These, and only these, have
     *  «نلعب بالريموت» in their phone room (their activity overrides GameActivity.remoteWay; tests/play_modes_test.py keeps the two the same). «حزم المحتوى» is not a game. */
    static boolean remote(String id) { Game g = byId(id); return g != null && (g.phones ? remoteWay(id) : inPhonesList(id)); }
    /** the games where a player holds something the others must not see (a word, a role, a hand, who wrote what): on phones it is on that player's phone only, never on the TV;
     *  with one remote it goes round behind «غطّوا عيونكم» (the kit's hand-over) or a cover, or the game has no remote way (docs/games/PLAY-MODES.md) */
    static final String[] SECRET = {"odd-one", "charades", "domino", "forehead", "liar", "link", "night", "draw", "author"};
    static boolean secret(String id) { for (String g : SECRET) if (g.equals(id)) return true; return false; }
    static boolean held(String id) { for (String g : HELD) if (g.equals(id)) return true; return false; }

    static Game byId(String id) { for (Game g : ALL) if (g.id.equals(id)) return g; return null; }

    /** where the list's focus starts, among `list` (what the hub shows now: the engine games are in it when they are on) */
    static int firstFocus(java.util.List<Game> list, String lastId) {
        for (int i = 0; i < list.size(); i++) if (list.get(i).ready && list.get(i).id.equals(lastId)) return i;
        for (int i = 0; i < list.size(); i++) if (list.get(i).ready && !list.get(i).phones) return i;
        return 0;
    }

    /** where the list's focus starts: the game played last when it is still ready, else the first ready game played with no phones (the default way), else the first */
    static int firstFocus(String lastId) {
        for (int i = 0; i < ALL.length; i++) if (ALL[i].ready && ALL[i].id.equals(lastId)) return i;
        for (int i = 0; i < ALL.length; i++) if (ALL[i].ready && !ALL[i].phones) return i;
        return 0;
    }
}
