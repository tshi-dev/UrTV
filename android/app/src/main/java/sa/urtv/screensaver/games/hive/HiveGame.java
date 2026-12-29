package sa.urtv.screensaver.games.hive;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * «خلية الحروف»: one game's rules (no Android, a clock and a Random are handed in; tests/HiveTest.java). games/letter-hive/SPEC.md, the remote-only flow:
 *
 *   PICK   the team in turn chooses a free hexagon.
 *   ASK    its question is up, the options hidden; «خيارات» shows them once a turn (never in «تحدّي»). The team answers aloud while the time runs. When the time
 *          is up: with the steal on, the other team may answer the same question (STEAL, a new time); otherwise the screen says so and waits for OK.
 *   JUDGE  OK showed the answer: the host says WHO answered, a team or nobody (judge(who)). The hexagon and the point go to that team (a team whose time ran out and
 *          whose rival answered gets nothing); nobody leaves it free. Then the turn: the team that answered right picks the next letter
 *          (the default), or when nobody answered it passes to the other team; with Settings.alternate the turn passes to the other team every time.
 *   WON    a team's two sides are joined; chain() is what to light up.
 *
 * The board: 25 letters drawn for each game from the alphabet (three Arabic letters stay out, one English). A letter with no question for this game's filter
 * stays out first, then the letters with few questions more often than the rest.
 *
 * A question is never shown twice in a game. One that was asked but whose answer was NOT shown stays on its hexagon for whoever picks it next; once the answer
 * was shown a missed hexagon gets a new question. A letter with no question left is still playable: first any level, then the category
 * question (the host judges, sample answers as a hint), and where we have no samples either, the free «اذكر اسمًا» question.
 */
public final class HiveGame {
    public enum Phase { PICK, ASK, STEAL, JUDGE, WON }
    public enum Kind { BANK, CATEGORY, NAME }

    public static final int LEVEL_MIXED = 0, LEVEL_EASY = 1, LEVEL_MEDIUM = 2;
    public static final int[] SECONDS = {15, 20, 30, 0};   // 0: no time (last, so the choice kept on a TV stays what it was)

    public static final class Settings {
        public int level = LEVEL_MIXED, seconds = 15;   // seconds 0: the question waits for the host's OK, however long; a steal, which begins when the time ends, never comes
        public boolean kids, challenge, steal, english;
        /** false (the default): the team that answered right picks the next letter, and when nobody did the turn passes to the other team. true: the turns alternate whoever answered. */
        public boolean alternate;
    }

    public static final class Question {
        public final Kind kind; public final char letter;
        /** BANK only: the item, and where each of the four options sits (0 is the right answer, 1 to 3 the wrong ones) */
        public final HiveBank.Item item; public final int[] order;
        /** CATEGORY only: sample answers */
        public final String[] hints;
        /** BANK only: the wrong choices ({ar, en} each): answers of other questions of the SAME letter (and the same category first), never the answer, never twice */
        public final String[][] wrong;
        Question(Kind kind, char letter, HiveBank.Item item, int[] order, String[] hints, String[][] wrong) { this.kind = kind; this.letter = letter; this.item = item; this.order = order; this.hints = hints; this.wrong = wrong; }
        /** how many choices «خيارات» shows: 0 (an open answer: the letter has too few answers of its own), else MIN_CHOICES to MAX_CHOICES */
        public int choices() { return order == null || order.length < MIN_CHOICES ? 0 : order.length; }
        public String option(int place, boolean english) { int o = order[place]; return o == 0 ? item.a[english ? 1 : 0] : wrong[o - 1][english ? 1 : 0]; }
        public int rightPlace() { for (int i = 0; i < order.length; i++) if (order[i] == 0) return i; return -1; }
    }

    public final HiveBoard board = new HiveBoard();
    public final Settings settings;
    /** what time it is (Android 5 has no java.util.function, R-1260) */
    public interface Clock { long getAsLong(); }
    private final HiveBank bank; private final Clock clock; private final Random rnd;
    private final Set<String> used = new HashSet<>();
    private final Set<String> recent = new java.util.LinkedHashSet<>();
    private final List<String> asked = new ArrayList<>();
    private final Question[] kept = new Question[HiveBoard.CELLS];

    private Phase phase = Phase.PICK;
    private int turn, answering, cell = -1, winner;
    private Question question;
    private boolean optionsShown, optionsUsed, timeUp, saying;
    private long deadline, rest;
    private int[] chain;

    public HiveGame(HiveBank bank, Settings settings, int firstTeam, Clock clock, Random rnd) {
        this.bank = bank; this.settings = settings; this.clock = clock; this.rnd = rnd;
        this.turn = firstTeam == HiveBoard.TEAM_TOP ? HiveBoard.TEAM_TOP : HiveBoard.TEAM_SIDES;
        char[] letters = draw(bank, settings, rnd);
        for (int i = 0; i < HiveBoard.CELLS; i++) board.letter[i] = letters[i];
    }

    private static int count(HiveBank bank, char letter, boolean kids) {
        int n = 0;
        for (HiveBank.Item it : bank.of(letter)) if (!kids || it.kids) n++;
        return n;
    }

    /** how ready a letter is to stay out: by its different answers, squared (R-1219: ث has ten questions and two answers) */
    private static double thin(HiveBank bank, char letter, Settings s) {
        Set<String> v = new HashSet<>();
        for (HiveBank.Item it : bank.of(letter)) if (!s.kids || it.kids) v.add(fold(it.a[s.english ? 1 : 0]));
        return 1.0 / ((1 + v.size()) * (1 + v.size()));
    }

    /** the 25 letters of a game, shuffled: the letters with no question for this filter are left out first, then a letter is the likelier to stay out the fewer different answers it has */
    public static char[] draw(HiveBank bank, Settings settings, Random rnd) {
        List<Character> in = new ArrayList<>(), none = new ArrayList<>();
        for (char c : (settings.english ? HiveBank.EN : HiveBank.AR).toCharArray()) (count(bank, c, settings.kids) == 0 ? none : in).add(c);
        Collections.shuffle(none, rnd);
        while (in.size() < HiveBoard.CELLS) in.add(none.remove(none.size() - 1));   // more empty letters than may stay out: some play with the category question
        while (in.size() > HiveBoard.CELLS) {
            double total = 0;
            for (char c : in) total += thin(bank, c, settings);
            double at = rnd.nextDouble() * total;
            int out = in.size() - 1;
            for (int i = 0; i < in.size(); i++) { at -= thin(bank, in.get(i), settings); if (at < 0) { out = i; break; } }
            in.remove(out);
        }
        Collections.shuffle(in, rnd);
        char[] letters = new char[HiveBoard.CELLS];
        for (int i = 0; i < letters.length; i++) letters[i] = in.get(i);
        return letters;
    }

    /** the ids asked in the last games on this TV: they come up again only when a letter has nothing else */
    public void avoid(java.util.Collection<String> ids) { recent.clear(); if (ids != null) recent.addAll(ids); }
    /** the ids of the bank questions this game has asked, in order */
    public List<String> asked() { return asked; }
    public Phase phase() { return phase; }
    /** the team whose turn it is (it picks) */
    public int turn() { return turn; }
    /** the team that answers now: the one in turn, or the other one during a steal */
    public int answering() { return answering; }
    public int cell() { return cell; }
    public Question question() { return question; }
    public boolean optionsShown() { return optionsShown; }
    public boolean canShowOptions() {
        return (phase == Phase.ASK || phase == Phase.STEAL) && !settings.challenge && !optionsUsed && question != null && question.kind == Kind.BANK && question.choices() >= MIN_CHOICES;
    }
    public boolean timeUp() { return timeUp; }
    public int winner() { return winner; }
    public int[] chain() { return chain; }
    public long leftMs() { return settings.seconds > 0 && (phase == Phase.ASK || phase == Phase.STEAL) ? Math.max(0, deadline - clock.getAsLong()) : 0; }

    private static int other(int team) { return team == HiveBoard.TEAM_SIDES ? HiveBoard.TEAM_TOP : HiveBoard.TEAM_SIDES; }

    /** the team in turn takes a free hexagon: its question comes up and the time starts */
    public boolean pick(int at) {
        if (phase != Phase.PICK || at < 0 || at >= HiveBoard.CELLS || board.owner[at] != HiveBoard.FREE) return false;
        cell = at; answering = turn; optionsShown = false; optionsUsed = false; timeUp = false; saying = false;
        question = kept[at] != null ? kept[at] : next(board.letter[at]);
        kept[at] = question;
        phase = Phase.ASK;
        deadline = clock.getAsLong() + settings.seconds * 1000L;
        return true;
    }

    private String answerOf(String id, char letter) {
        for (HiveBank.Item it : bank.of(letter)) if (it.id.equals(id)) return fold(it.a[settings.english ? 1 : 0]);
        return null;
    }

    private Question next(char letter) {
        List<HiveBank.Item> level = new ArrayList<>(), any = new ArrayList<>(), four = new ArrayList<>();
        for (HiveBank.Item it : bank.of(letter)) {
            if (used.contains(it.id) || (settings.kids && !it.kids) || !HiveBank.starts(letter, it.a[settings.english ? 1 : 0])) continue;   // never a question whose answer is not of the cell's letter (an index error would mix letters)
            any.add(it);
            if (near(bank, it, letter, settings.english, settings.kids, rnd).size() >= MAX_CHOICES - 1) four.add(it);
        }
        // the owner, 27 Dec: four choices of one letter; a question whose four would not be of one kind is asked only when the letter has no other left. R-1219: or when all that is
        // left has an answer that was just heard (ث: a dozen animals, all of them «ثدييات»): a new answer comes before one kind, and before an answer of the last games
        Set<String> heard = new HashSet<>(); int l = settings.english ? 1 : 0;
        for (HiveBank.Item it : bank.of(letter)) if (used.contains(it.id) || recent.contains(it.id)) heard.add(fold(it.a[l]));
        List<HiveBank.Item> newFour = new ArrayList<>(), newAny = new ArrayList<>();
        for (HiveBank.Item it : four) if (!heard.contains(fold(it.a[l]))) newFour.add(it);
        if (newFour.isEmpty()) for (HiveBank.Item it : any) if (!heard.contains(fold(it.a[l])) && wrongChoices(bank, it, letter, settings.english, settings.kids, rnd).length + 1 >= MIN_CHOICES) newAny.add(it);
        if (newFour.isEmpty() && newAny.isEmpty()) {   // every answer was heard: not the last one again
            String last = null;
            for (int i = asked.size() - 1; last == null && i >= 0; i--) last = answerOf(asked.get(i), letter);
            for (String id : recent) { if (last != null) break; last = answerOf(id, letter); }   // the last game's are first (GamePrefs.remember)
            for (HiveBank.Item it : any) if (!fold(it.a[l]).equals(last) && wrongChoices(bank, it, letter, settings.english, settings.kids, rnd).length + 1 >= MIN_CHOICES) newAny.add(it);
        }
        any = !newFour.isEmpty() ? newFour : !newAny.isEmpty() ? newAny : !four.isEmpty() ? four : any;
        for (HiveBank.Item it : any) {
            if (settings.level == LEVEL_MIXED || it.level == settings.level) level.add(it);
        }
        List<HiveBank.Item> pool = level.isEmpty() ? any : level;
        List<HiveBank.Item> fresh = new ArrayList<>();
        for (HiveBank.Item it : pool) if (!recent.contains(it.id)) fresh.add(it);
        if (!fresh.isEmpty()) pool = fresh;   // one asked in the last games on this TV only when nothing else is left
        if (!pool.isEmpty()) {
            HiveBank.Item it = pool.get(rnd.nextInt(pool.size()));
            used.add(it.id); asked.add(it.id);
            String[][] wrong = wrongChoices(bank, it, letter, settings.english, settings.kids, rnd);
            if (wrong.length + 1 < MIN_CHOICES) return new Question(Kind.BANK, letter, it, new int[] {0}, null, wrong);   // too few answers of this letter: an open answer
            List<Integer> order = new ArrayList<>();
            for (int i = 0; i <= wrong.length; i++) order.add(i);
            Collections.shuffle(order, rnd);
            int[] o = new int[order.size()]; for (int i = 0; i < o.length; i++) o[i] = order.get(i);
            return new Question(Kind.BANK, letter, it, o, null, wrong);
        }
        String[] hints = bank.hints(letter);
        return new Question(hints.length > 0 ? Kind.CATEGORY : Kind.NAME, letter, null, null, hints, null);
    }

    /** the fewest and the most choices «خيارات» shows (the right one included): every choice starts with the cell's letter, so with fewer than MIN_CHOICES such answers the cell is answered open */
    public static final int MIN_CHOICES = 4, MAX_CHOICES = 4;

    /**
     * The wrong choices of a question, all starting with its letter (HiveBank.starts, the letter index's own folding; the question's language): its own three, else words of its kind
     * (a city among cities), then answers of the same category, then any; never the right answer or the same text twice (compared folded); a kids game only from kids' questions. Up to MAX_CHOICES - 1; fewer when the letter has no more.
     */
    public static String[][] wrongChoices(HiveBank bank, HiveBank.Item it, char letter, boolean english, boolean kids, Random rnd) {
        int l = english ? 1 : 0;
        List<String[]> first = near(bank, it, letter, english, kids, rnd), same = new ArrayList<>(), other = new ArrayList<>(); Set<String> seen = new HashSet<>();
        seen.add(fold(it.a[l])); for (String[] w : first) seen.add(fold(w[l]));
        for (HiveBank.Item o : bank.of(letter)) {
            if (o == it || o.id.equals(it.id) || (kids && !o.kids)) continue;
            String t = o.a[l];
            if (t == null || t.isEmpty() || !HiveBank.starts(letter, t) || !seen.add(fold(t))) continue;
            (o.cat.equals(it.cat) ? same : other).add(new String[] {o.a[0], o.a[1]});
        }
        Collections.shuffle(same, rnd); Collections.shuffle(other, rnd); same.addAll(other); first.addAll(same);
        return first.subList(0, Math.min(MAX_CHOICES - 1, first.size())).toArray(new String[0][]);
    }
    /** the wrong choices that fit the question: its own, or others of its kind; of a kind nobody named, the category's answers */
    private static List<String[]> near(HiveBank bank, HiveBank.Item it, char letter, boolean english, boolean kids, Random rnd) {
        int l = english ? 1 : 0; String kind = bank.kindOf(it.id);
        List<String[]> all = new ArrayList<>(), out = new ArrayList<>(); Set<String> seen = new HashSet<>(); seen.add(fold(it.a[l]));
        for (String w : bank.ownOf(it.id, english)) all.add(new String[] {w, w});
        if (all.isEmpty()) {
            for (HiveBank.Item o : bank.of(letter)) if (o != it && !(kids && !o.kids) && (kind == null ? o.cat.equals(it.cat) : kind.equals(bank.kindOf(o.id)))) all.add(o.a);
            if (kind != null) all.addAll(bank.wordsOf(kind));
            Collections.shuffle(all, rnd);
        }
        for (String[] w : all) if (w[l] != null && !w[l].isEmpty() && HiveBank.starts(letter, w[l]) && seen.add(fold(w[l]))) out.add(new String[] {w[0], w[1]});
        return out;
    }
    private static String fold(String s) { return s.replaceAll("[\\u064B-\\u0670\\u0640]", "").replace('\u0623', '\u0627').replace('\u0625', '\u0627').replace('\u0622', '\u0627').replace('\u0629', '\u0647').replace('\u0649', '\u064A').trim().toLowerCase(java.util.Locale.ROOT); }

    /** «خيارات»: the four options, once a turn */
    public boolean showOptions() {
        if (!canShowOptions()) return false;
        optionsShown = true; optionsUsed = true;
        return true;
    }

    /** how long someone who pressed first has for the answer, and the least the others have after a wrong one */
    public static final long SAY_MS = 10_000, REST_MS = 5_000;
    /** with phones: somebody pressed first. The question's time stands still for the others, the one who pressed has a time of their own (none in a game without time). */
    public boolean press() {
        if ((phase != Phase.ASK && phase != Phase.STEAL) || timeUp || saying) return false;
        saying = true; rest = deadline - clock.getAsLong(); deadline = clock.getAsLong() + SAY_MS; return true;
    }
    /** what they said was wrong and the answer was not shown: the others go on with the time that was left */
    public boolean again() {
        if ((phase != Phase.ASK && phase != Phase.STEAL) || !saying) return false;
        saying = false; timeUp = false; deadline = clock.getAsLong() + Math.max(REST_MS, rest); return true;
    }

    /** the time is up by no more than this, and somebody has pressed: it is not over until the room says who was first (with phones from outside that takes up to 400 ms) */
    public static final long GRACE_MS = 500;
    public boolean grace() { return settings.seconds > 0 && !saying && !timeUp && (phase == Phase.ASK || phase == Phase.STEAL) && clock.getAsLong() < deadline + GRACE_MS; }
    /** call it a few times a second: the time running out */
    public void tick() {
        if (settings.seconds <= 0 || (phase != Phase.ASK && phase != Phase.STEAL) || timeUp || clock.getAsLong() < deadline) return;
        if (phase == Phase.ASK && settings.steal && !saying) {
            phase = Phase.STEAL; answering = other(turn);
            deadline = clock.getAsLong() + settings.seconds * 1000L;
        } else timeUp = true;
    }

    /** OK: the answer is shown, the host judges what the answering team said */
    public boolean reveal() {
        if (phase != Phase.ASK && phase != Phase.STEAL) return false;
        phase = Phase.JUDGE;
        kept[cell] = null;   // its answer has been seen: this hexagon gets another question if it stays free
        return true;
    }

    /** «من جاوب؟»: `who` is the team that answered right (TEAM_SIDES or TEAM_TOP), or 0 for nobody. The hexagon goes to that team. */
    public boolean judge(int who) {
        if (phase != Phase.JUDGE || (who != 0 && who != HiveBoard.TEAM_SIDES && who != HiveBoard.TEAM_TOP)) return false;
        if (who != 0) {
            board.owner[cell] = who;
            int w = board.winner();
            if (w != HiveBoard.FREE) { winner = w; chain = board.chain(w); phase = Phase.WON; return true; }
        }
        endTurn(who != 0 && !settings.alternate ? who : other(turn));
        return true;
    }

    /** the older yes or no: right means the team that was answering (the one in turn, or the one that stole), wrong means nobody */
    public boolean judge(boolean right) { return judge(right ? answering : 0); }

    /** the pause card's way out of a question: nobody answers, the answer was not shown, the question stays on its hexagon, the turn passes */
    public boolean skip() {
        if (phase != Phase.ASK && phase != Phase.STEAL) return false;
        endTurn(other(turn));
        return true;
    }

    private void endTurn(int next) {
        turn = next; answering = turn; cell = -1; question = null; optionsShown = false; timeUp = false;
        phase = Phase.PICK;
    }
}
