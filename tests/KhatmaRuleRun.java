package sa.urtv.home;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.atomic.AtomicIntegerArray;

/** tests/khatma_rule_test.py: one line per question (its words base64), one line of answer; one khatma is kept between them, as on the TV */
public class KhatmaRuleRun {
    static String un(String b) { return new String(Base64.getDecoder().decode(b), StandardCharsets.UTF_8); }
    static String b(String s) { return Base64.getEncoder().encodeToString(s.getBytes(StandardCharsets.UTF_8)); }

    static final class Mem implements KhatmaRule.Shelf {
        String state = "", past = "", gone = "";
        boolean full, slow;
        @Override public String state() { if (slow) Thread.yield(); return state; }
        @Override public String past() { return past; }
        @Override public String gone() { return gone; }
        @Override public boolean keep(String s, String p, String g) { if (full) return false; if (slow) Thread.yield(); state = s; past = p; gone = g; return true; }
    }

    static Map<String, String> words(String[] q, int from) {
        Map<String, String> m = new HashMap<>();
        for (int i = from; i < q.length; i++) { String[] kv = un(q[i]).split("=", 2); m.put(kv[0], kv[1]); }
        return m;
    }

    /** {@code phones} people press the same free part at the same moment, all thirty parts one after another: how many times a part had one winner who holds it, and how many losers were told */
    static String race(int phones) throws Exception {
        final Mem m = new Mem();
        m.slow = true;
        KhatmaRule.run(m, "start", new HashMap<>(), "2026-12-24", "race");
        for (int i = 0; i < phones; i++) { Map<String, String> q = new HashMap<>(); q.put("name", "n" + i); KhatmaRule.run(m, "name", q, "2026-12-24", ""); }
        final AtomicIntegerArray won = new AtomicIntegerArray(31), late = new AtomicIntegerArray(31), holder = new AtomicIntegerArray(31);
        final CyclicBarrier line = new CyclicBarrier(phones);
        Thread[] all = new Thread[phones];
        for (int i = 0; i < phones; i++) {
            final int me = i + 1;
            all[i] = new Thread(() -> {
                try {
                    for (int n = 1; n <= 30; n++) {
                        line.await();
                        Map<String, String> q = new HashMap<>();
                        q.put("id", "race"); q.put("part", "" + n); q.put("was", "f"); q.put("to", "t" + me);
                        KhatmaRule.Out o = KhatmaRule.run(m, "part", q, "2026-12-24", "");
                        if (o.word.equals("ok")) { won.incrementAndGet(n); holder.set(n, me); }
                        if (o.word.equals("late") && !o.state.part(n).equals("f") && !o.state.part(n).equals("t" + me)) late.incrementAndGet(n);
                    }
                } catch (Exception e) { throw new RuntimeException(e); }
            });
            all[i].start();
        }
        for (Thread t : all) t.join();
        KhatmaRule.State s = KhatmaRule.parse(m.state);
        int one = 0, told = 0, held = 0;
        for (int n = 1; n <= 30; n++) { if (won.get(n) == 1) one++; told += late.get(n); if (s.part(n).equals("t" + holder.get(n))) held++; }
        return one + " " + told + " " + held;
    }

    public static void main(String[] a) throws Exception {
        java.io.PrintStream out = new java.io.PrintStream(System.out, true, "UTF-8");
        java.util.Scanner in = new java.util.Scanner(System.in, "UTF-8");
        Mem m = new Mem();
        while (in.hasNextLine()) {
            String[] q = in.nextLine().split("\t", -1);
            switch (q[0]) {
                case "set": m.state = un(q[1]); m.past = un(q[2]); if (q.length < 4) m.gone = ""; out.println("-"); break;   // a fourth word: a restored copy, which does not know what went away here
                case "gone": m.gone = un(q[1]); out.println("-"); break;
                case "back": { KhatmaRule.State s = KhatmaRule.parse(m.state); KhatmaRule.Gone g = KhatmaRule.gone(m.gone); KhatmaRule.Person p = g.name(s); out.println(g.khatma(s) + "\t" + (p == null ? "" : p.id + ":" + b(p.name))); break; }
                case "full": m.full = q[1].equals("1"); out.println("-"); break;
                case "do": {   // how, today, fresh, words…
                    KhatmaRule.Out o = KhatmaRule.run(m, q[1], words(q, 4), q[2], q[3]);
                    out.println(o.word + "\t" + o.who + "\t" + b(o.state.text()) + "\t" + b(o.past) + "\t" + b(m.state));
                    break;
                }
                case "read": out.println(b(KhatmaRule.parse(m.state).text())); break;
                case "card": out.println(b(KhatmaRule.card(KhatmaRule.parse(m.state)))); break;
                case "ahead": out.println((int) KhatmaRule.ahead(KhatmaRule.parse(m.state), q[1])); break;
                case "clean": out.println(b(KhatmaRule.clean(un(q[1])))); break;
                case "twin": out.println(KhatmaRule.parse(m.state).twin(Integer.parseInt(q[1]))); break;
                case "begins": { StringBuilder s = new StringBuilder(); for (int i = 1; i <= 30; i++) s.append(KhatmaRule.surah(i)).append(':').append(KhatmaRule.ayah(i)).append(' '); out.println(s.toString().trim()); break; }
                case "race": out.println(race(Integer.parseInt(q[1]))); break;
                default: out.println("?");
            }
        }
    }
}
