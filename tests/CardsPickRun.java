package sa.urtv.home;

import java.util.*;

/** «بطاقاتك»: CardsPlan, as tests/cards_pick_test.py reads it */
public final class CardsPickRun {
    public static void main(String[] a) {
        String[] some = {"", "x1", "x1,x2", "x1,x2,x3"};
        for (String l : some) for (int place = 0; place < 3; place++) for (String k : new String[] {"new", "x1", "x2", "x3"})
            System.out.println("put\t" + l + "\t" + place + "\t" + k + "\t" + String.join(",", CardsPlan.put(CardsPlan.list(l), place, k)));
        for (String[] s : new String[][] {{"a,b", "a,hid,b", "a,b"}, {"a,b,c", "a,hid,b", "a,b"}, {"", "a,hid", "a"}, {"", "a", "a"}, {"b,a", "a,b", "a,b"}})
            System.out.println("said\t" + String.join("|", s) + "\t" + CardsPlan.said(CardsPlan.list(s[0]), CardsPlan.list(s[1]), CardsPlan.list(s[2])));
        System.out.println("swap\t" + CardsPlan.swap(Arrays.asList("a", "b", "c"), "a", "c") + CardsPlan.swap(Arrays.asList("a", "b"), "a", "z"));
        for (int t = 0; t < 6; t++) {
            System.out.println("tab\t" + t + "\t" + String.join(",", CardsPlan.kinds(t, null, "", false)));
            System.out.println("off\t" + t + "\t" + String.join(",", CardsPlan.kinds(t, null, "off=matches,markets", true)));
        }
        System.out.println("old\t" + String.join(",", CardsPlan.kinds(0, Arrays.asList("prayers", "none", "stocks"), "", false)));
    }
}
