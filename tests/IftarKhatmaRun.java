package sa.urtv.home;

import java.util.HashMap;
import java.util.Map;

/** tests/iftar_khatma_test.py: a khatma read part by part with the real rule, and what the iftar's third box says of it each time */
public final class IftarKhatmaRun {
    static int bad;
    static void say(String what, boolean ok, String got) { System.out.println((ok ? "PASS " : "FAIL ") + what + (ok ? "" : "  -> " + got)); if (!ok) bad++; }
    static KhatmaRule.State s = new KhatmaRule.State();

    static void change(String how, String... words) {
        Map<String, String> q = new HashMap<>();
        q.put("id", s.id);
        for (int i = 0; i < words.length; i += 2) q.put(words[i], words[i + 1]);
        KhatmaRule.Out o = KhatmaRule.change(s.text(), "", how, q, "2027-02-19", "k1");
        if (!o.changed()) throw new IllegalStateException(how + " " + o.word);
        s = o.state;
    }
    static void read(int part) { change("part", "part", "" + part, "was", s.part(part), "to", "d0"); }

    static int next() { return KhatmaDays.next(KhatmaRule.card(s)); }
    static String box(int phase, int day) { String[] b = IftarText.boxes(phase, "05:06", "17:50", "19:50", "", day, false, next(), false, false)[2]; return b[0] + " / " + b[1]; }

    public static void main(String[] a) {
        say("no khatma: the box is the day's own part", box(IftarPlan.IFTAR, 12).equals("ورد اليوم / الجزء ١٢"), box(IftarPlan.IFTAR, 12));
        change("name", "name", "نورة");
        say("names and no khatma: still the day's part", box(IftarPlan.IFTAR, 12).equals("ورد اليوم / الجزء ١٢"), box(IftarPlan.IFTAR, 12));
        change("start");
        say("a khatma that has just begun: its first part, whatever the day is", box(IftarPlan.IFTAR, 12).equals("ختمة البيت / الجزء ١"), box(IftarPlan.IFTAR, 12));
        read(1); read(2); read(4);
        say("the next part nobody has read yet is the first one that is not read, also between read ones", next() == 3 && box(IftarPlan.IFTAR, 12).equals("ختمة البيت / الجزء ٣"), box(IftarPlan.IFTAR, 12));
        change("part", "part", "3", "was", "f", "to", "t1");
        say("a part somebody has taken is not read yet", next() == 3, "" + next());
        say("before the imsak too", box(IftarPlan.SUHOOR, 12).equals("ختمة البيت / الجزء ٣"), box(IftarPlan.SUHOOR, 12));
        change("part", "part", "3", "was", "t1", "to", "d1");
        say("read: the one after the read ones", next() == 5, "" + next());
        boolean walk = true;
        for (int p = 5; p < 30; p++) { walk &= next() == p; read(p); }
        say("to the thirtieth, one after the other", walk && next() == 30, "" + next());
        read(30);
        say("a finished khatma runs no more: the day's part again, and the word still says that its end was not seen", next() == 0 && box(IftarPlan.IFTAR, 30).equals("ورد اليوم / الجزء ٣٠") && KhatmaRule.card(s).endsWith(";!"), box(IftarPlan.IFTAR, 30) + " " + KhatmaRule.card(s));
        change("seen");
        say("and after it was seen", next() == 0, "" + next());
        boolean odd = true;
        for (String w : new String[] {null, "", "3;;;", "3;;;نورة~1~3~t", "3;;;;0", "3;;;;31", "3;;;;x", "3;;;;-1", ";;;;;"}) odd &= KhatmaDays.next(w) == 0;
        say("the word of an older settings app, or a broken one: no part", odd, "");
        System.exit(bad == 0 ? 0 : 1);
    }
}
