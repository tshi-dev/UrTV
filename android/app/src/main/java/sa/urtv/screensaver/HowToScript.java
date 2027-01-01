package sa.urtv.screensaver;

/**
 * The moving «طريقة اللعب» (docs/GAMES-KIT.md; no Android, tests/HowToTest.java): three steps, what you see, what you do, how you win, each one line of words over a few beats of the
 * game's own screen. Here are the lines (`LINES`, one source for the TV and for the phone page) and the clock that goes through the beats; what stands on a beat is the game's own
 * (GameActivity.howtoPose). It goes round by itself; a step that somebody chose plays twice before it goes on. Where nothing moves (the simple look, a weak TV) each step is one still
 * picture, `still` of its beats. With phones the beats are those of HowToShow, which also has what is on the phone.
 */
final class HowToScript {
    static final int STEPS = 3; static final String PHONES = "phones", REMOTE = "remote"; static final long STILL_MS = 6000;
    /** the beats of a game whose questions go from team to team with one remote (GameTurns.show) */
    static final int[][] TURNS = {{2000, 2000}, {800, 800, 1300, 1700}, {2300, 2700}};
    /** `{id, way, what you see, what you do, how you win}` in Arabic, marked in Words.java */
    static final String[][] LINES = {
        {"quiz", PHONES, "السؤال يطلع على التلفزيون", "اضغط الجواب في جوالك", "الأسرع ياخذ أكثر، والأعلى نقاط يفوز"},
        {"quiz", REMOTE, "كل سؤال لفريق، بالدور", "اختيار يحدد الجواب، ومرة ثانية يثبته", "الصح بنقطة، والأعلى نقاط يفوز"},
        {"letter-hive", REMOTE, "كل فريق يوصّل بين جهتيه", "اختاروا حرف، وجاوبوا بكلمة تبدأ فيه", "أول سلسلة من جهة لجهة تفوز"},
        {"emoji", PHONES, "الإيموجي على التلفزيون يدل على كلمة", "اختر الكلمة في جوالك", "الأسرع ياخذ أكثر، والأعلى نقاط يفوز"},
        {"emoji", REMOTE, "كل سؤال لفريق، بالدور", "اختيار يحدد الجواب، ومرة ثانية يثبته", "الصح بنقطة، والأعلى نقاط يفوز"},
        {"logic", PHONES, "اللغز يطلع على التلفزيون", "اختر الحل في جوالك", "الأسرع ياخذ أكثر، والأعلى نقاط يفوز"},
        {"logic", REMOTE, "كل لغز لفريق، بالدور", "اختيار يحدد الجواب، ومرة ثانية يثبته", "الصح بنقطة، والأعلى نقاط يفوز"},
        {"maths", PHONES, "المسألة تطلع على التلفزيون", "اكتب الجواب في جوالك وأرسله", "الأسرع ياخذ أكثر، والأعلى نقاط يفوز"},
        {"maths", REMOTE, "كل مسألة لفريق، بالدور", "اختيار يحدد الجواب، ومرة ثانية يثبته", "الصح بنقطة، والأعلى نقاط يفوز"},
        {"closest", PHONES, "سؤال جوابه رقم", "اكتب رقمك في جوالك وأرسله", "الأقرب ياخذ أكثر، والأعلى نقاط يفوز"},
        {"closest", REMOTE, "سؤال جوابه رقم، وكل فريق بدوره", "اختاروا أقرب رقم من الأربعة", "الأقرب بنقطة، والأعلى نقاط يفوز"},
        {"quran-verse", PHONES, "بداية آية تطلع على التلفزيون", "اختر تكملتها في جوالك", "الأسرع ياخذ أكثر، والأعلى نقاط يفوز"},
        {"quran-verse", REMOTE, "كل آية لفريق، بالدور", "اختيار يحدد الجواب، ومرة ثانية يثبته", "الصح بنقطة، والأعلى نقاط يفوز"},
        {"who-said", PHONES, "كلمة مشهورة تطلع على التلفزيون", "اختر مين قالها في جوالك", "الأسرع ياخذ أكثر، والأعلى نقاط يفوز"},
        {"who-said", REMOTE, "كلمة مشهورة، وكل فريق بدوره", "اختيار يحدد الجواب، ومرة ثانية يثبته", "الصح بنقطة، والأعلى نقاط يفوز"},
        {"reciter", PHONES, "تسمعون آية كاملة", "اختر القارئ في جوالك", "الأسرع ياخذ أكثر، والأعلى نقاط يفوز"},
        {"reciter", REMOTE, "تسمعون آية، وكل فريق بدوره", "اختيار يحدد القارئ، ومرة ثانية يثبته", "الصح بنقطة، والأعلى نقاط يفوز"},
        {"author", PHONES, "سؤال للكل، واكتب إجابتك في جوالك", "الإجابات تطلع بدون أسماء، خمّن الكاتب", "عرفته؟ نقطة لك. ما عرفته؟ نقطة له"},
        {"draw", PHONES, "دورك؟ ارسم الكلمة على جوالك", "رسم غيرك؟ اكتب وش هي في جوالك", "الأسرع ياخذ أكثر، ومن رسم له نقاط"},
        {"forehead", PHONES, "الجوال على جبينك، والكلمة تطلع فيه", "يوصفونها لك. عرفتها؟ نزّل الجوال", "كل كلمة بنقطة، والأعلى نقاط يفوز"},
        {"forehead", REMOTE, "ولّ ظهرك، والكلمة على التلفزيون", "يوصفونها لك. عرفتها؟ اضغط اختيار", "كل كلمة بنقطة، والأعلى نقاط يفوز"},
        {"charades", PHONES, "الكلمة تطلع في جوالك وحدك", "مثّلها بدون كلام، وفريقك يخمّن", "كل كلمة بنقطة، والأعلى نقاط يفوز"},
        {"charades", REMOTE, "واحد يشوف الكلمة، والباقي ما يشوفون", "مثّلها بدون كلام. عرفوها؟ اضغط اختيار", "كل كلمة بنقطة، والأعلى نقاط يفوز"},
        {"liar", PHONES, "ثلاثة يحكون، والسر في جوالاتهم", "واحد يكذب. اسمعوا وصوّتوا في الجوال", "كشفته؟ نقطة لك. ما انكشف؟ له نقطتين"},
        {"liar", REMOTE, "ثلاثة يحكون، وواحد منهم يكذب", "اسألوهم، وأشّروا كلكم على واحد", "كشفتوه؟ نقطة لكم. ما انكشف؟ له نقطتين"},
        {"night", PHONES, "جوالك يقول لك دورك بالسر", "بالليل تختارون، والصبح تصوّتون", "اكشفوا الذيب قبل ما ياخذكم"},
        {"missing-word", PHONES, "جملة ناقصها كلمة، وكل فريق بدوره", "في دورك اكتب الكلمة في جوالك", "الصح بنقطة، والأعلى نقاط يفوز"},
        {"missing-word", REMOTE, "جملة ناقصها كلمة، وكل فريق بدوره", "قولوا الكلمة، ثم اكشفوها بالريموت", "الصح بنقطة، والأعلى نقاط يفوز"},
        {"khanat", PHONES, "حرف واحد للكل، ولكل خانة كلمة", "اكتب كلماتك في جوالك وأرسلها", "المختلفة بعشر نقاط، والمكررة بخمس"},
        {"khanat", REMOTE, "حرف واحد للكل، ولكل خانة كلمة", "اكتبوا على ورق. خلّصتوا؟ اضغطوا اختيار", "المختلفة بعشر نقاط، والمكررة بخمس"},
        {"word5", PHONES, "كلمة مخفية من خمسة حروف، وكلكم فريق", "اكتبوا أي كلمة في الجوال، ثم إدخال", "الأخضر في مكانه، والأصفر مكانه غير"},
        {"word5", REMOTE, "كلمة مخفية من خمسة حروف، وكلكم فريق", "اكتبوا أي كلمة بالريموت، ثم إدخال", "الأخضر في مكانه، والأصفر مكانه غير"},
        {"odd-one", PHONES, "الكلمة في جوالاتكم كلكم، إلا واحد", "اسألوا بعض، ثم صوّتوا في الجوال", "كشفتوه؟ نقطة لكم. ما انكشف؟ له نقطتين"},
        {"odd-one", REMOTE, "كلكم تشوفون الكلمة، إلا واحد", "كل واحد يقول جملة، ثم أشّروا على واحد", "كشفتوه؟ نقطة لكم. ما انكشف؟ له نقطتين"},
        {"domino", PHONES, "أحجارك في جوالك، والطاولة للكل", "اضغط حجر مضوّي يركب على طرف", "خلّص أول، ولك نقاط أحجار الباقين"},
        {"domino", REMOTE, "الريموت يمشي، وكل واحد يشوف أحجاره", "اختر الحجر الفاتح، وحطّه بزر اختيار", "خلّص أول، ولك نقاط أحجار الباقين"},
        {"link", PHONES, "الكابتن وحده يشوف كلمات فريقه", "يلمّح لهم بكلمة وحدة وعدد", "افتحوا كلماتكم أول. والسوداء تخسّركم"},
        {"link", REMOTE, "الكابتن وحده يشوف، والباقي ما يشوفون", "يقول كلمة وحدة، ويختار كم تربط", "افتحوا كلماتكم أول. والسوداء تخسّركم"},
        {"penalty", PHONES, "المرمى ثلاثة أماكن، وواحد يشوت وواحد يحرس", "كل واحد يختار مكان في جواله", "نفس المكان؟ صدّة. مكان ثاني؟ هدف"},
        {"penalty", REMOTE, "المرمى ثلاثة أماكن، وواحد يشوت وواحد يحرس", "يسار 1، واختيار 2، ويمين 3. وغطّوا الريموت", "نفس المكان؟ صدّة. مكان ثاني؟ هدف"},
        {"letter-hive", PHONES, "كل فريق يوصّل بين جهتيه", "تعرف الجواب؟ اضغط الزر قبل غيرك", "أول سلسلة من جهة لجهة تفوز"},
    };
    /** a game that the engine plays (docs/GAME-ENGINE.md) is explained by the kind of question it has most and by its scoring: `engine:choose:first` in place of its id (EngineHowTo.key) */
    static final String ENGINE = "engine:";
    /** `{the kind of question, what you see, what you do, how you win where the scoring does not say it}` */
    static final String[][] KINDS = {
        {"choose", "السؤال يطلع على التلفزيون", "اضغط الجواب في جوالك", null}, {"tf", "جملة تطلع على التلفزيون", "اختر في جوالك: صح أو غلط", null}, {"odd", "واحد منها ما يشبه الباقين", "اختره في جوالك", null},
        {"order", "أشياء تطلع بدون ترتيب", "اضغطها في جوالك من الأول للأخير", null}, {"pairs", "لكل واحد شي يناسبه", "اضغط ما يناسبها في جوالك بالترتيب", null}, {"word", "السؤال يطلع على التلفزيون", "اكتب الجواب في جوالك وأرسله", null},
        {"blank", "جملة ناقصها كلمة", "اكتب الكلمة في جوالك وأرسلها", null}, {"closest", "سؤال جوابه رقم", "اكتب رقمك في جوالك وأرسله", null}, {"draw", "دورك؟ ارسم الكلمة على جوالك", "رسم غيرك؟ اكتب وش هي في جوالك", "كل تخمين صح بنقاط، ومن رسم له نقطة"},
        {"buzz", "السؤال يطلع على التلفزيون", "تعرف الجواب؟ اضغط الزر قبل غيرك", "الجواب الصح بنقاط، والأعلى يفوز"}, {"vote", "السؤال يطلع على التلفزيون", "صوّت في جوالك للاعب الأنسب", "صوّت مع الأغلبية؟ نقطة لك"}};
    /** GameDef.SCORES */
    static final String[][] WINS = {{"first", "الأسرع ياخذ أكثر، والأعلى نقاط يفوز"}, {"all", "كل صح بنقاطه، والأعلى نقاط يفوز"}, {"speed", "الأسرع ياخذ أكثر، والأعلى نقاط يفوز"}, {"closest", "الأقرب ياخذ أكثر، والأعلى نقاط يفوز"}, {"bank", "كلكم فريق: أكثركم صح؟ تزيد نقاطكم"}};
    private static String[] engine(String[] k) {
        String win = null; for (String[] w : WINS) if (w[0].equals(k[2]) && !(k[2].equals("closest") && !k[1].equals("closest"))) win = w[1]; if (win == null) win = WINS[0][1];   // «closest» counts for a number only (EngineHowTo)
        for (String[] r : KINDS) if (r[0].equals(k[1])) return new String[] {r[1], r[2], r[3] == null ? win : r[3]}; return null;
    }
    /** «بدون كلام» in its other way, «وصّف»: the same steps, but the word is described in words */
    static final String DESCRIBE = "charades:describe", DESCRIBED = "وصّفها بدون ما تقولها";
    /** the three lines of a game for one way of playing it, or null */
    static String[] lines(String id, String way) {
        if (id.equals(DESCRIBE)) { String[] l = lines("charades", way); return l == null ? null : new String[] {l[0], DESCRIBED, l[2]}; }
        if (id.startsWith(ENGINE)) return engine(id.split(":")); for (String[] r : LINES) if (r[0].equals(id) && r[1].equals(way)) return new String[] {r[2], r[3], r[4]}; return null; }

    final String way; final String[] lines; HowToShow.Beat[][] show; final int[][] beats; final int[] still; final boolean moves;
    int step, beat; private long since = -1; private int again;

    /** each step's still picture is its last beat */
    HowToScript(String id, String way, int[][] beats, boolean moves) { this(id, way, beats, last(beats), moves); }
    private static int[] last(int[][] beats) { int[] v = new int[STEPS]; for (int i = 0; i < STEPS; i++) v[i] = beats[i].length - 1; return v; }
    /** `beats`: how long each beat of each step stands, in milliseconds */
    HowToScript(String id, String way, int[][] beats, int[] still, boolean moves) {
        this.way = way; lines = lines(id, way); this.beats = beats; this.still = still; this.moves = moves; beat = moves ? 0 : still[0];
    }

    /** with phones: the beats of HowToShow, the last one of a step is its still picture */
    static HowToScript phones(String id, HowToShow.Beat[][] show, boolean moves) {
        int[][] beats = new int[STEPS][]; for (int i = 0; i < STEPS; i++) { beats[i] = new int[show[i].length]; for (int k = 0; k < beats[i].length; k++) beats[i][k] = show[i][k].ms; }
        HowToScript s = new HowToScript(id, PHONES, beats, moves); s.show = show; return s;
    }
    /** what is on the phone just now, null with a remote */
    HowToShow.Pic phone() { return show == null ? null : show[step][beat].phone; }
    /** how long this beat's step has been going when the beat begins, or, with `whole`, the steps before it too: a clock that runs on from step to step */
    long before(boolean whole) { long ms = 0; if (whole) for (int i = 0; i < step; i++) for (int b : beats[i]) ms += b; for (int i = 0; i < beat; i++) ms += beats[step][i]; return ms; }

    /** the time now: true when another beat stands from here on */
    boolean tick(long now) {
        if (since < 0) since = now;
        if (now - since < (moves ? beats[step][beat] : STILL_MS)) return false;
        since = now;
        if (moves && beat + 1 < beats[step].length) beat++;
        else if (moves && again > 0) { again--; beat = 0; }
        else to(step + 1);
        return true;
    }
    /** how long this beat has been standing */
    long ms(long now) { return since < 0 ? 0 : Math.max(0, now - since); }
    /** ◀ ▶: the step before or after this one, round and round */
    void go(int d) { to(step + d); again = 1; since = -1; }
    /** the screen comes back (from the rules, from HOME): this step from its beginning */
    void wake() { to(step); since = -1; }
    private void to(int s) { step = (s % STEPS + STEPS) % STEPS; beat = moves ? 0 : still[step]; }
    int whole() { int ms = 0; for (int[] s : beats) for (int b : s) ms += b; return ms; }
}
