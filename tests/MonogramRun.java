package sa.urtv.home;

/** Prints Monogram's letters for tests/layout_grid_test.py (docs/design/LAYOUT.md §8). */
public class MonogramRun {
    public static void main(String[] a) {
        for (String s : new String[] {"الجزيرة", "شاهد", "Netflix", "youtube", "  9Now", "", "★ Fav", "ال", "قناة الأخبار"}) System.out.println(s + "\t" + Monogram.letter(s));
        System.out.println("wide\t" + Monogram.withName(320, 180) + "\t" + Monogram.withName(112, 112));
    }
}
