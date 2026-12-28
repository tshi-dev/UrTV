package sa.urtv.screensaver;

import java.util.ArrayList;
import java.util.List;

/**
 * «طريقة اللعب» of a game that the engine plays (docs/GAME-ENGINE.md; no Android, tests/HowToTest.java): its words are put together from what the game is made of, GameDef.Def: the
 * line of its tile, a step for each kind of question it has, how it scores and how it ends, as GameEngine plays them. So a game that arrives later is explained from the day it is on.
 * Arabic here, marked in Words.java; `Words` gives a text in the TV's language (S.tv).
 */
final class EngineHowTo {
    private EngineHowTo() {}
    interface Words { String in(String ar); }

    static final String JOIN = "كل واحد يمسح الرمز بجواله ويكتب اسمه، ثم اضغطوا ابدأ.", TEAMS = "العبوا فرق أو كل واحد لحاله. وفي الفرق تتوزع الجوالات عليها بالدور.";
    /** a kind of question (GameDef.BLOCKS) and what the players do with it */
    static final String[][] STEPS = {
        {"choose", "السؤال على التلفزيون: اختر الجواب الصح في جوالك."}, {"tf", "جملة على التلفزيون: اختر في جوالك صح أو غلط."}, {"odd", "شي واحد ما يشبه الباقين: اختره في جوالك."},
        {"order", "رتّبها في جوالك من الأول إلى الأخير."}, {"pairs", "لكل واحد شي يناسبه: اضغطها في جوالك بالترتيب."}, {"word", "اكتب الجواب في جوالك."}, {"blank", "جملة ناقصتها كلمة: اكتبها في جوالك."},
        {"closest", "الجواب رقم: اكتب في جوالك أقرب رقم له."}, {"draw", "واحد يرسم الكلمة في جواله، والباقين يكتبون تخمينهم."},
        {"buzz", "اللي يعرف يضغط في جواله أول ويجاوب بصوت عالي. واللي معه الريموت يحكم: اختيار صح، و▼ غلط."}, {"vote", "صوّت في جوالك للاعب الأنسب."}};
    /** GameDef.SCORES, and what it means */
    static final String[][] SCORES = {
        {"first", "أول جواب صح ياخذ أكثر، واللي بعده أقل."}, {"all", "كل جواب صح له نفس النقاط."}, {"speed", "كل ما جاوبت أسرع أخذت أكثر."}, {"closest", "الأقرب ياخذ أكثر، واللي بعده أقل. والرقم بالضبط له نقطة زيادة."},
        {"bank", "إذا جاوب أكثر من نصكم صح تزيد نقاط الفريق، وإذا لا تروح وحدة من ثلاث فرص."}};
    static final String VOTE = "نقطة لكل من صوّت مع الأغلبية.", DRAW = "نقطة لمن يرسم عن كل تخمين صح.", BUZZ = "أول من يضغط ويجاوب صح ياخذ النقاط. وإذا غلط، الفرصة للباقين.",
        END = "بعد آخر سؤال يفوز الأعلى نقاط.", END_BANK = "تخلص بعد آخر سؤال، أو إذا راحت الفرص الثلاث.";

    private static String of(String[][] table, String key) { for (String[] r : table) if (r[0].equals(key)) return r[1]; return null; }

    /** no more steps than the panel shows (GameHowTo.STEPS_MAX): a game with many kinds of question has two of them in one step, from the end up, so none is lost */
    static List<String> few(List<String> steps) {
        List<String> v = new ArrayList<>(steps);
        for (int at = v.size() - 2; v.size() > GameHowTo.STEPS_MAX; at = at - 1 < 1 ? v.size() - 2 : at - 1) { String two = v.get(at) + " " + v.get(at + 1); if (two.length() > GameHowTo.TEXT_MAX) continue; v.set(at, two); v.remove(at + 1); }
        return v;
    }

    /** what its moving part is found under (HowToScript.ENGINE): the kind of question it has most, the first of them when two are even, and how it scores; null for a game with no question */
    static String key(GameDef.Def d) {
        String best = null; int most = 0; for (GameDef.Item i : d.items) { int n = 0; for (GameDef.Item x : d.items) if (x.t.equals(i.t)) n++; if (n > most) { most = n; best = i.t; } } return best == null ? null : HowToScript.ENGINE + best + ":" + d.score;
    }

    /** the registry's kind of row (GameHowTo.of), or null for a game with no question */
    static String[] row(GameDef.Def d, boolean english, Words w) {
        List<String> steps = new ArrayList<>(), score = new ArrayList<>(); steps.add(w.in(JOIN)); if (d.teams) steps.add(w.in(TEAMS));
        boolean plain = false;
        for (String[] s : STEPS) if (d.usesBlock(s[0])) { steps.add(w.in(s[1])); plain |= !s[0].equals("vote") && !s[0].equals("buzz") && !(d.score.equals("closest") && s[0].equals("closest")); }
        if (steps.size() == (d.teams ? 2 : 1)) return null;
        if (d.score.equals("closest")) { if (d.usesBlock("closest")) score.add(w.in(of(SCORES, "closest"))); if (plain) score.add(w.in(of(SCORES, "first"))); }   // «closest» counts for a number only; the rest is scored as «first»
        else if (plain) score.add(w.in(of(SCORES, d.score)));
        if (d.usesBlock("buzz")) score.add(w.in(BUZZ));
        if (d.usesBlock("draw")) score.add(w.in(DRAW));
        if (d.usesBlock("vote")) score.add(w.in(VOTE));
        List<String> row = new ArrayList<>(); row.add(d.id); row.add(d.line.get(english)); row.add(""); row.add(String.join(" ", score)); row.add(w.in(d.score.equals("bank") ? END_BANK : END)); row.addAll(few(steps));
        return row.toArray(new String[0]);
    }
}
