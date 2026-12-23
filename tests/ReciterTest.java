package sa.urtv.screensaver;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import sa.urtv.screensaver.games.reciter.ReciterClips;
import sa.urtv.screensaver.games.reciter.ReciterGame;
import sa.urtv.screensaver.games.reciter.ReciterPack;
import sa.urtv.screensaver.games.reciter.VerseGate;
import sa.urtv.screensaver.games.remote.TeamTurns;

/** For tests/reciter_test.py: the table, the rules on the phones and on one remote, the sound's rules, and the clips' store against a small server on this machine. args: the table, the reciters' list. Prints PASS/FAIL lines. */
public final class ReciterTest {
    static int failed = 0;
    static void check(String what, boolean ok) { System.out.println((ok ? "PASS " : "FAIL ") + what); if (!ok) failed++; }
    static final long DAY = 24L * 3600 * 1000;

    public static void main(String[] a) throws Exception {
        String table = new String(Files.readAllBytes(new File(a[0]).toPath()), StandardCharsets.UTF_8);
        List<ReciterClips.Clip> all = ReciterClips.parse(table);
        table(all, table); phones(all); remote(); sound(); failing(); store(all); network();
        System.out.println(failed == 0 ? "ALL OK" : failed + " FAILED"); System.exit(failed == 0 ? 0 : 1);
    }

    static void table(List<ReciterClips.Clip> all, String raw) {
        check("the table: at least 1000 clips", all != null && all.size() >= ReciterClips.MIN);
        Map<String, Integer> per = new HashMap<>(); Set<Integer> surahs = new HashSet<>(); boolean secs = true, cap = true; int known = 0; Set<String> kr = new HashSet<>();
        for (ReciterClips.Clip c : all) { per.merge(c.reciter, 1, Integer::sum); surahs.add(c.surah); int ms = c.endMs - c.startMs; secs &= ms >= 7000 && ms <= 18000; cap &= c.bytes() <= ReciterClips.CLIP_CAP && c.to() < c.file; if (c.known) { known++; kr.add(c.reciter); } }
        int least = Integer.MAX_VALUE; for (int n : per.values()) least = Math.min(least, n);
        check("the table: every reciter in it has at least 10 clips (" + per.size() + " reciters, the least " + least + ")", least >= 10 && per.size() >= 20);
        check("the table: whole verses of 8 to 16 seconds with the pauses around them, none over the cap", secs && cap);
        check("the table: enough of the best known for the easy level (" + kr.size() + " reciters, " + known + " clips)", kr.size() >= 8 && known >= 300);
        boolean only = true; for (int s : surahs) only &= s >= 50 || s == 12 || s == 18 || s == 19 || s == 25 || s == 31 || s == 36 || s == 48 || s == 49; check("the table: surahs 50 to 114 and a few known ones", only && surahs.size() >= 30);
        int[][] sajdah = {{19, 58}, {25, 60}, {53, 62}, {84, 21}, {96, 19}}; boolean none = true; for (ReciterClips.Clip c : all) for (int[] s : sajdah) none &= c.surah != s[0] || c.ayah != s[1]; check("the table: no verse of sajdah", none);
        check("the table: a bad line is left out, another version or nothing gives no table", ReciterClips.parse(null) == null && ReciterClips.parse("v2\n") == null && ReciterClips.parse("v1\nr sudais 1\nf 67 zz 0 x 44100 1:1:1\n") == null && ReciterClips.parse("v1\nr sudais 1\nf 67 2n9c 0 128 44100 1:1:1 2:a:rs\nf 900 2n9c 0 128 44100 2:a:rs\nfoo\n") == null);
    }

    static ReciterGame.Question q(int right) { List<ReciterClips.Clip> v = ReciterClips.parse("v1\nr aa 1\nf 67 2n9cc 0 128 44100 2:0:rs\nr bb 1\nf 67 2n9cc 0 128 44100 2:0:rs\nr cc 1\nf 67 2n9cc 0 128 44100 2:0:rs\nr dd 1\nf 67 2n9cc 0 128 44100 2:0:rs\n"); List<String> o = new ArrayList<>(); for (ReciterClips.Clip c : v) o.add(c.reciter); return new ReciterGame.Question(v.get(right), o); }
    static void phones(List<ReciterClips.Clip> all) {
        Random rnd = new Random(4); boolean four = true, mine = true, easy = true, surah = true, mostly = true; Set<Integer> places = new HashSet<>(); Set<String> known = new HashSet<>(); for (ReciterClips.Clip c : all) if (c.known) known.add(c.reciter);
        Map<Integer, Set<String>> here = new HashMap<>(); for (ReciterClips.Clip c : all) here.computeIfAbsent(c.surah, k -> new HashSet<>()).add(c.reciter);
        for (ReciterClips.Clip c : all) for (int l = 0; l < 2; l++) {
            if (l == 0 && !c.known) continue;
            ReciterGame.Question q = ReciterGame.question(c, all, l == 0, rnd); four &= q.options.size() == 4 && new HashSet<>(q.options).size() == 4; mine &= q.options.get(q.right).equals(c.reciter); places.add(q.right);
            int k = 0, s = 0; for (String o : q.options) { if (known.contains(o)) k++; if (here.get(c.surah).contains(o)) s++; }
            if (l == 0) easy &= k == 4; else mostly &= k >= 2; int hs = 0; for (String r : here.get(c.surah)) if (known.contains(r)) hs++; if (l == 0) surah &= s >= Math.min(4, hs);
        }
        check("choices: four different names, the right one among them, in every place", four && mine && places.size() == 4);
        check("choices: the easy level has the best known only, the hard one at least two of them", easy && mostly);
        check("choices: the wrong ones have clips of the same surah too, as far as there are any", surah);

        ReciterGame g = new ReciterGame(4, 0, 2, null, 0); g.ask(q(1));
        g.answer(0, 1, 30); g.answer(1, 1, 10); g.answer(2, 1, 20); g.answer(3, 0, 5); g.answer(3, 1, 6);
        check("a verse is never cut: everyone has answered and the answer still waits for its end", g.answers() == 4 && !g.reveal() && g.phase == ReciterGame.Phase.ASK && g.score[1] == 0);
        g.heard(true); check("alone each: the first right 3, then 2, then 1, a second pick changes nothing", g.reveal() && g.gained[1] == 3 && g.gained[2] == 2 && g.gained[0] == 1 && g.gained[3] == 0);
        g.next(); g.ask(q(0)); g.heard(true); check("nobody answered: nobody wins, the game goes on", g.reveal() && g.gained[0] == 0); g.next(); check("the end after the last", g.phase == ReciterGame.Phase.END && g.score[1] == 3);
        ReciterGame t = new ReciterGame(6, 2, 5, null, 0); t.ask(q(2));   // team 0: seats 0 2 4, team 1: 1 3 5
        t.answer(0, 2, 10); t.answer(2, 2, 40); t.answer(4, 0, 5); t.answer(1, 3, 10); t.answer(3, 2, 20); t.heard(true); t.reveal();
        check("teams: what most of a team chose is its answer, and each right team gets one point", t.sideAnswer(0) == 2 && t.gained[0] == 1);
        check("teams: a tie is the one of the tied that was chosen first", t.sideAnswer(1) == 3 && t.gained[1] == 0);
        t.next(); t.ask(q(2)); t.answer(0, 1, 50); t.answer(2, 2, 40); t.answer(1, 2, 1); t.heard(true); t.reveal(); check("teams: the tie the other way round, and both teams can be right at once", t.gained[0] == 1 && t.gained[1] == 1 && t.score[0] == 2);
        int[] s = ReciterGame.split(7, 2); int z = 0; for (int x : s) z += x; check("teams are split evenly as people come in", s[0] == 0 && s[1] == 1 && z == 3);
        ReciterGame one = new ReciterGame(1, 0, 5, null, 0); one.ask(q(0)); one.answer(0, 0, 1); one.heard(true); one.reveal(); check("one phone alone: one for each right answer", one.gained[0] == 1);
        ReciterGame on = new ReciterGame(5, 2, 10, new int[] {3, 1}, 6); check("from the remote to the phones: the points and the place in the round stay", on.score[0] == 3 && on.score[1] == 1 && on.index == 6 && on.total == 10);
    }

    static void play(TeamTurns t, boolean right) { t.ask(4, 2, false); int o = right ? 2 : 1; t.press(o); t.press(o); }
    static void remote() {
        TeamTurns t = new TeamTurns(2, 3, null, 0); t.ask(4, 2, true);
        check("one remote: the first OK marks, moving on to another marks that one", !t.press(1) && t.marked == 1 && !t.press(2) && t.marked == 2 && t.phase == TeamTurns.Phase.ASK);
        check("one remote: a second OK confirms, and the answer still waits for the end of the verse", t.press(2) && t.locked() && t.phase == TeamTurns.Phase.ASK && t.score[0] == 0 && !t.press(1) && t.chosen == 2);
        t.release(); check("one remote: the verse is over: right, one point", t.phase == TeamTurns.Phase.ANSWER && t.wasRight() && t.score[0] == 1 && t.after() == 1);
        t.next(); t.ask(4, 2, true); check("the next question is the next team's", t.turn == 1 && t.asked == 1); t.timeOver(); check("the time never ends while the verse is heard", t.phase == TeamTurns.Phase.ASK);
        t.release(); t.hold(); t.press(0); t.press(0); check("heard once more: the answer waits again", t.phase == TeamTurns.Phase.ASK); t.release(); check("wrong: no point, nothing is taken", t.phase == TeamTurns.Phase.ANSWER && !t.wasRight() && t.score[1] == 0);
        t.next(); t.ask(4, 0, false); t.press(0); t.timeOver(); check("the time is over: what was marked counts", t.wasRight() && t.score[0] == 2); t.next(); t.ask(4, 0, false); t.timeOver(); check("the time is over with nothing marked: no point", t.chosen == -1 && t.score[1] == 0 && t.phase == TeamTurns.Phase.ANSWER);
        int[] n = new int[3]; TeamTurns e = new TeamTurns(3, 4, null, 0); while (e.phase != TeamTurns.Phase.END) { n[e.turn]++; play(e, e.turn == 1); e.next(); } check("every team gets the same number of questions, and a clear winner ends it", n[0] == 4 && n[1] == 4 && n[2] == 4 && e.asked == 12);
        n = new int[3]; TeamTurns d = new TeamTurns(3, 2, null, 0); while (d.phase != TeamTurns.Phase.END) { n[d.turn]++; play(d, d.turn != 1 && !(d.draw() && d.turn == 0)); if (d.asked == 5) check("a draw: the answer page knows whose the extra question is", d.after() == 0); d.next(); }
        check("a draw for the first place: one question more for each of the tied, and only for them", n[0] == 3 && n[1] == 2 && n[2] == 3 && d.score[2] == 3 && d.score[0] == 2);
        n = new int[2]; TeamTurns two = new TeamTurns(2, 1, null, 0); while (two.phase != TeamTurns.Phase.END) { n[two.turn]++; play(two, true); two.next(); } check("still equal after the extra ones: it ends there, the place is shared", n[0] == 2 && n[1] == 2 && two.score[0] == two.score[1]);
        TeamTurns z = new TeamTurns(2, 1, null, 0); while (z.phase != TeamTurns.Phase.END) { play(z, false); z.next(); } check("nobody has a point: no extra questions", z.asked == 2);
        TeamTurns one = new TeamTurns(1, 5, null, 0); while (one.phase != TeamTurns.Phase.END) { play(one, one.asked != 2); one.next(); } check("alone: five questions, no draw", one.asked == 5 && one.score[0] == 4);
        TeamTurns w = new TeamTurns(2, 3, null, 0); check("to the phones: a question there is for every team, the one in hand among them", w.forAll() == 3 && w.drawn() == null); play(w, true); check("and after an answer what is left, rounded up", w.forAll() == 3); w.next(); play(w, true); check("two of six answered: two for everybody", w.forAll() == 2 && w.drawn() == null);
        TeamTurns last = new TeamTurns(2, 1, null, 0); play(last, true); last.next(); play(last, false); check("the last answer on the screen: nothing is left, the phones get the result", last.forAll() == 0);
        TeamTurns tie = new TeamTurns(3, 1, null, 0); play(tie, true); tie.next(); play(tie, false); tie.next(); play(tie, true); check("a draw is known on the last answer: one question more, for the tied", tie.forAll() == 1 && Arrays.equals(tie.drawn(), new boolean[] {true, false, true}));
        tie.next(); check("the same with the extra question in hand", tie.draw() && tie.forAll() == 1 && Arrays.equals(tie.drawn(), new boolean[] {true, false, true})); play(tie, true); check("one of the tied had its question: only the other one still has one", tie.forAll() == 1 && Arrays.equals(tie.drawn(), new boolean[] {false, false, true}) && tie.turn == 0 && tie.asked == 3);
        ReciterGame out = new ReciterGame(3, 0, 5, new int[] {1, 0, 1}, 4); out.drawn = new boolean[] {true, false, true}; out.ask(4, 2, false); out.answer(1, 2, 1); out.answer(0, 2, 2); out.reveal(); check("the extra question on the phones: one point, and only a tied one can win it", out.score[0] == 2 && out.score[1] == 0 && out.score[2] == 1 && out.gained[1] == 0);
        TeamTurns go = new TeamTurns(4, 2, new int[] {1, 0, 2, 0}, 1); check("from the phones to the remote: the points stay", go.score[2] == 2 && go.turn == 1 && ReciterGame.eachFrom(7, 2) == 4 && ReciterGame.eachFrom(1, 4) == 1);
    }

    static void sound() {
        VerseGate g = new VerseGate(); g.want(); check("the sound: it is asked for before the verse starts", g.state() == VerseGate.State.WAIT && g.mayAsk() && g.busy() && g.granted() && g.state() == VerseGate.State.PLAYING);
        check("an adhan takes the sound: the verse stops at once and waits", g.loss(false) && g.state() == VerseGate.State.WAIT && !g.mayAsk() && !g.granted() && g.busy() && !g.needsOk());
        check("the adhan is over: the verse is asked for again, from its beginning", g.gain() && g.mayAsk() && g.granted()); check("heard to its end", g.over() && g.state() == VerseGate.State.OVER && !g.busy() && !g.over());
        check("an adhan while they think: their time stands still, and a verse asked for then waits", !g.loss(false) && g.busy()); g.want(); check("and it waits until the adhan is over", !g.mayAsk() && g.gain() && g.mayAsk());
        g.granted(); check("another app takes the sound for good: only OK brings the verse back", g.loss(true) && g.needsOk() && !g.mayAsk() && g.ok() && g.mayAsk() && g.granted()); g.over(); g.loss(true); check("taken for good while they think: the time goes on, the next verse may ask again", !g.busy()); g.want(); check("the next verse asks", g.mayAsk());
        g.idle(); check("the pause card: silent, nothing waits", g.state() == VerseGate.State.IDLE && !g.busy() && !g.loss(false));
    }

    static void failing() {
        VerseGate g = new VerseGate(); g.want(); g.granted(); check("the player gave up once: the verse waits and is asked for again", g.failed() && g.state() == VerseGate.State.WAIT && g.mayAsk() && g.busy());
        check("an adhan before the second try: it waits for the adhan", !g.loss(false) && !g.mayAsk() && g.gain() && g.granted()); check("the second time the clip is the one at fault", !g.failed());
        g.idle(); g.want(); g.granted(); check("the next verse has its own second try", g.failed());
    }

    // ---------------------------------------------------------------- the store

    static File dir(String n) throws IOException { return new File(Files.createTempDirectory("reciter").toFile(), n); }
    static byte[] made(ReciterClips.Clip c) { return ReciterTestMp3.window(c); }
    static final ReciterPack.Room ROOM = b -> true;
    static List<String> files(File d) { List<String> v = new ArrayList<>(); String[] f = d.list(); if (f != null) for (String s : f) if (s.endsWith(".mp3")) v.add(s.substring(0, s.length() - 4)); Collections.sort(v); return v; }

    static long bytes(File d) { long n = 0; for (String s : files(d)) n += new File(d, s + ".mp3").length(); return n; }
    static void store(List<ReciterClips.Clip> all) throws Exception {
        Map<String, ReciterClips.Clip> by = ReciterClips.byId(all); Map<String, ReciterClips.Clip> at = new HashMap<>(); for (ReciterClips.Clip c : all) at.put(c.reciter + "/" + c.name() + "/" + c.from(), c);
        AtomicInteger asked = new AtomicInteger(); boolean[] net = {true}; ReciterPack.Fetch f = (r, n, x, y, s) -> { if (!net[0]) throw new IOException("no network"); asked.incrementAndGet(); return made(at.get(r + "/" + n + "/" + x)); };
        File d = dir("a"); ReciterPack p = new ReciterPack(d, all, new Random(1));
        long offer = p.offerBytes(); check("before the yes: the real size is known (" + Math.round(offer / 1e5) / 10.0 + " MB) and nothing is fetched", offer > 5_000_000 && offer < 40_000_000 && p.offerCount() == 100 && !p.accepted() && p.download(false, f, ROOM, null) == ReciterPack.Stop.STOPPED && asked.get() == 0 && files(d).isEmpty());
        check("the same hundred is offered after the TV was off", new ReciterPack(d, all, new Random(9)).offerBytes() == offer);
        p.accept(1000); check("not enough room: nothing is written", p.download(false, f, b -> false, null) == ReciterPack.Stop.NO_ROOM && files(d).isEmpty());
        int[] n = {0}; check("a cut: what came stays", p.download(false, f, ROOM, () -> { if (++n[0] == 37) net[0] = false; }) == ReciterPack.Stop.NO_NETWORK && p.count() == 37 && !p.complete());
        Files.write(new File(d, "half.mp3.tmp").toPath(), new byte[9]); net[0] = true; asked.set(0); p = new ReciterPack(d, all, new Random(2));
        check("it goes on where it stopped, also after the TV was off; half a file is cleared away", p.count() == 37 && !new File(d, "half.mp3.tmp").exists() && p.accepted());
        final ReciterPack pp = p; int[] k = {0}; check("«وقّف التنزيل» stops it", p.download(false, f, ROOM, () -> { if (++k[0] == 5) pp.pause(); }) == ReciterPack.Stop.STOPPED && p.count() == 42 && new ReciterPack(d, all, new Random(3)).paused());
        p.accept(2000); check("and it goes on: only what was missing is asked for", p.download(false, f, ROOM, null) == ReciterPack.Stop.DONE && p.complete() && asked.get() == 63 && files(d).size() == 100 && !p.paused());
        check("the size on the disk is what was said", Math.abs(p.onDisk() - offer) < offer / 50 && Math.abs(p.onDisk() - bytes(d)) < offer / 50);
        Set<String> first = new LinkedHashSet<>(files(d)); int known = 0; Map<String, Integer> per = new HashMap<>(); for (String s : first) { if (by.get(s).known) known++; per.merge(by.get(s).reciter, 1, Integer::sum); } check("a hundred has 60 of the best known and many reciters (" + per.size() + ")", known == 60 && per.size() >= 20 && Collections.max(per.values()) <= 9);
        Set<String> heard = new HashSet<>(); ReciterClips.Clip c; boolean twice = false; int easy = 0; while ((c = p.take(true, Collections.<String>emptyList(), "")) != null) { twice |= !heard.add(c.id); p.played(c, 3000); easy++; } check("the easy level asks the best known only, none twice", easy == 60 && !twice && p.ready(true) == 0 && p.ready(false) == 40 && !p.finished());
        ReciterPack q = new ReciterPack(d, all, new Random(5)); check("what was played is still known after the TV was off", q.ready(false) == 40 && q.coming(true) == 0);
        String last = ""; int same = 0; while ((c = q.take(false, Collections.<String>emptyList(), last)) != null) { twice |= !heard.add(c.id); if (c.reciter.equals(last)) same++; last = c.reciter; q.played(c, 4000); } check("all hundred were played once, and it knows that it is finished", !twice && heard.size() == 100 && q.finished() && same <= 3);
        ReciterPack half = new ReciterPack(dir("half"), all, new Random(21)); half.offerBytes(); half.accept(1); half.download(false, f, ROOM, null); while ((c = half.take(true, Collections.<String>emptyList(), "")) != null) half.played(c, 2);
        check("the easy ones are through, the hard ones not: «نزّل الجديدة» brings a new hundred all the same", !half.finished() && half.coming(true) == 0 && half.download(true, f, ROOM, null) == ReciterPack.Stop.DONE && half.coming(true) >= ReciterPack.KNOWN && half.ready(false) == 100);
        for (int way = 0; way < 2; way++) {   // «نزّل الجديدة», and while its first clip is on the way: deleted, or the screen left
            File x = dir("stop" + way); ReciterPack s = new ReciterPack(x, all, new Random(20)); s.offerBytes(); s.accept(1); s.download(false, f, ROOM, null); List<String> had = files(x); for (String y : had) s.played(by.get(y), 2); final int w = way; int[] came = {0};
            ReciterPack.Stop end = s.download(true, (r, m, a, b, z) -> { byte[] v = f.get(r, m, a, b, z); if (came[0]++ == 0) { if (w == 0) s.delete(); else s.rest(); } return v; }, ROOM, null);
            if (way == 0) check("deleted while the first new clip was coming: it stays deleted, nothing is accepted again", end == ReciterPack.Stop.STOPPED && !s.accepted() && files(x).isEmpty() && s.onDisk() == 0);
            else check("the screen left while the first new clip was coming: the old hundred is still there", end == ReciterPack.Stop.STOPPED && s.accepted() && files(x).equals(had) && had.size() == 100);
        }
        net[0] = false; check("a new hundred without a network: nothing is lost", q.download(true, f, ROOM, null) == ReciterPack.Stop.NO_NETWORK && files(d).equals(new ArrayList<>(first)) && q.finished());
        net[0] = true; int[] most = {0}, i = {0}; boolean[] mixed = {false}; q.download(true, f, ROOM, () -> { List<String> v = files(d); most[0] = Math.max(most[0], v.size()); if (i[0]++ == 0) for (String s : v) mixed[0] |= first.contains(s); });
        List<String> second = files(d); boolean old = false; for (String s : second) old |= first.contains(s); check("the new hundred takes the old one's place: never both on the TV, none of the old again", !mixed[0] && most[0] == 100 && second.size() == 100 && !old && q.ready(false) == 100 && !q.finished());
        q.delete(); check("«احذفها بس»: the files go, and it asks again before anything comes", files(d).isEmpty() && !q.accepted() && q.onDisk() == 0 && new ReciterPack(d, all, new Random(6)).onDisk() == 0);
        // every clip once, then again in another order
        File e = dir("b"); ReciterPack r = new ReciterPack(e, all, new Random(7)); r.offerBytes(); r.accept(1); r.download(false, f, ROOM, null); Set<String> ever = new HashSet<>(); int rounds = 0; boolean again = false; List<String> before = new ArrayList<>();
        while (rounds < 40 && ever.size() < all.size()) { rounds++; before = files(e); while ((c = r.take(false, Collections.<String>emptyList(), "")) != null) { if (!ever.add(c.id) && ever.size() < all.size() - 100) again = true; r.played(c, 2); } if (ever.size() < all.size()) r.download(true, f, ROOM, null); }
        check("every clip of the table is used before one comes back (" + rounds + " hundreds, " + ever.size() + " clips)", !again && ever.size() == all.size() && rounds <= (all.size() + 99) / 100 + 1);
        r.download(true, f, ROOM, null); List<String> now = files(e); int back = 0; for (String s : now) if (before.contains(s)) back++; check("then the order starts again, without the hundred that was just heard", now.size() == 100 && back == 0);
        long t = 5_000_000_000L; ReciterPack w = new ReciterPack(dir("c"), all, new Random(8)); w.offerBytes(); w.accept(t); w.download(false, f, ROOM, null); check("14 days without a game: the clips go; «احتفظ دائمًا» keeps them", !w.sweep(t + 13 * DAY) && w.count() == 100); w.keep(true); check("kept", !w.sweep(t + 90 * DAY)); w.keep(false); check("gone after 14 days", w.sweep(t + 15 * DAY) && w.count() == 0 && !w.accepted());
        ReciterPack b = new ReciterPack(dir("d"), all, new Random(9)); b.offerBytes(); b.accept(1); b.download(false, f, ROOM, null); c = b.take(false, Collections.<String>emptyList(), ""); b.broken(c); check("a clip that does not play here goes, and another one will come", b.count() == 99 && b.size() == 100 && !b.complete() && b.download(false, f, ROOM, null) == ReciterPack.Stop.DONE && b.count() == 100 && !files(new File(b.file(c).getParent())).contains(c.id));
        AtomicInteger bad = new AtomicInteger(); ReciterPack h = new ReciterPack(dir("e"), all, new Random(10)); h.offerBytes(); h.accept(1); check("a hotel's Wi-Fi that answers everything with its own page: it stops, nothing is written", h.download(false, (x, y, x1, y1, s) -> { bad.incrementAndGet(); return "<html>".getBytes(StandardCharsets.UTF_8); }, ROOM, null) == ReciterPack.Stop.NO_NETWORK && h.count() == 0 && bad.get() <= 13);
    }

    static void network() throws Exception {
        List<ReciterClips.Clip> v = ReciterClips.parse(ReciterTestMp3.table()); byte[] mp3 = ReciterTestMp3.file(); int[] sent = {0}; String[] mode = {"ok"}, range = {""};
        com.sun.net.httpserver.HttpServer s = com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1", 0), 0);
        s.createContext("/", x -> {
            range[0] = String.valueOf(x.getRequestHeaders().getFirst("Range")) + "|" + x.getRequestURI(); byte[] b = mp3; if (mode[0].equals("other")) b = java.util.Arrays.copyOf(mp3, mp3.length + 500);
            if (mode[0].equals("gone")) { x.sendResponseHeaders(404, -1); x.close(); return; } if (mode[0].equals("busy")) { x.sendResponseHeaders(503, -1); x.close(); return; }
            java.io.OutputStream o; try { if (mode[0].equals("whole")) { x.sendResponseHeaders(200, b.length); o = x.getResponseBody(); for (int i = 0; i < b.length; i += 8192) { o.write(b, i, Math.min(8192, b.length - i)); sent[0] += 8192; } o.close(); return; }
            String[] r = range[0].substring(6, range[0].indexOf('|')).split("-"); int f = Integer.parseInt(r[0]), t = Integer.parseInt(r[1]); x.getResponseHeaders().set("Content-Range", "bytes " + f + "-" + t + "/" + b.length); x.sendResponseHeaders(206, t - f + 1); x.getResponseBody().write(b, f, t - f + 1); } catch (IOException e) { /* the TV hung up */ } x.close(); });
        s.start(); String base = "http://127.0.0.1:" + s.getAddress().getPort() + "/a/"; ReciterClips.Clip c = v.get(0);
        byte[] b = ReciterFetch.get(base, c.name(), c.from(), c.to(), c.file); check("the network: only the verse's bytes are asked for", b != null && b.length == c.bytes() && range[0].equals("bytes=" + c.from() + "-" + c.to() + "|/a/067.mp3"));
        byte[] f = ReciterClips.frames(b, c.kbps, c.hz); check("whole mp3 frames of the right length come out (" + ReciterClips.millis(f, c.kbps) + " ms of " + (c.endMs - c.startMs) + ")", f != null && (f[0] & 255) == 255 && Math.abs(ReciterClips.millis(f, c.kbps) - (c.endMs - c.startMs)) <= 60);
        mode[0] = "whole"; check("a server that ignores the range: the surah is not read", ReciterFetch.get(base, c.name(), c.from(), c.to(), c.file) == null && sent[0] < 4_000_000); mode[0] = "other"; check("another file stands there now: the clip is not used", ReciterFetch.get(base, c.name(), c.from(), c.to(), c.file) == null); mode[0] = "gone"; check("the file is gone: the clip is not used", ReciterFetch.get(base, c.name(), c.from(), c.to(), c.file) == null);
        mode[0] = "busy"; boolean io = false; try { ReciterFetch.get(base, c.name(), c.from(), c.to(), c.file); } catch (IOException e) { io = true; } check("a busy server: later, nothing is thrown away", io); s.stop(0); io = false; try { ReciterFetch.get(base, c.name(), c.from(), c.to(), c.file); } catch (IOException e) { io = true; } check("no network: later", io);
        check("a variable rate, a page, a cut in the middle: refused", ReciterClips.frames(ReciterTestMp3.vbr(), 128, 44100) == null && ReciterClips.frames("<html>no</html>".getBytes(StandardCharsets.UTF_8), 128, 44100) == null && ReciterClips.frames(b, 64, 44100) == null && ReciterClips.frames(null, 128, 44100) == null);
    }
}

/** mp3 frames made here: right headers, quiet nothing inside; no sound of anybody */
final class ReciterTestMp3 {
    private ReciterTestMp3() {}
    static int[] head(int kbps, int hz) {
        int[] k1 = {0, 32, 40, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320}, k2 = {0, 8, 16, 24, 32, 40, 48, 56, 64, 80, 96, 112, 128, 144, 160}; boolean one = hz >= 32000; int r = 0, h = 0; for (int i = 1; i < 15; i++) if ((one ? k1 : k2)[i] == kbps) r = i;
        int[] hs = one ? new int[] {44100, 48000, 32000} : hz >= 16000 ? new int[] {22050, 24000, 16000} : new int[] {11025, 12000, 8000}; for (int i = 0; i < 3; i++) if (hs[i] == hz) h = i; return new int[] {255, one ? 0xFB : hz >= 16000 ? 0xF3 : 0xE3, r << 4 | h << 2};
    }
    /** constant-rate frames from the file's first frame on, `bytes` long, padded as an encoder pads them */
    static byte[] frames(int kbps, int hz, long from, int bytes) {
        byte[] out = new byte[bytes]; int[] h = head(kbps, hz); double exact = (hz >= 32000 ? 144000.0 : 72000.0) * kbps / hz; long i = Math.max(0, (long) (from / exact) - 1);
        for (; ; i++) { long at = (long) Math.floor(i * exact), next = (long) Math.floor((i + 1) * exact); if (at >= from + bytes) return out; int pad = (int) (next - at) - (int) Math.floor(exact); int[] b = {h[0], h[1], h[2] | pad << 1, 0x44}; for (int j = 0; j < 4; j++) { long p = at + j - from; if (p >= 0 && p < bytes) out[(int) p] = (byte) b[j]; } }
    }
    static byte[] window(ReciterClips.Clip c) { return frames(c.kbps, c.hz, c.from() - c.first, c.bytes()); }
    static byte[] file() { byte[] f = frames(128, 44100, 0, 1_500_000), out = new byte[f.length + 1000]; out[0] = 'I'; out[1] = 'D'; out[2] = '3'; System.arraycopy(f, 0, out, 1000, f.length); return out; }
    static String table() { return "v1\nr aa 1\nf 67 " + Long.toString(1_501_000, 36) + " " + Long.toString(1000, 36) + " 128 44100 2:" + Integer.toString(2000, 36) + ":" + Integer.toString(1000, 36) + "\n"; }
    static byte[] vbr() { byte[] a = frames(128, 44100, 0, 100_000), b = frames(64, 44100, 0, 100_000), o = new byte[200_000]; System.arraycopy(a, 0, o, 0, 100_000); System.arraycopy(b, 0, o, 100_000, 100_000); return o; }
}
