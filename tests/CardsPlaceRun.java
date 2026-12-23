package sa.urtv.home;

/** 4.4 «ترتيب الشاشة»: every place, every number of cards, with a notice and without, both directions, as CouchPlan says it (tests/cards_place_test.py reads it). */
public final class CardsPlaceRun {
    static String box(int[] b) { return b[0] + "," + b[1] + "," + b[2] + "," + b[3]; }

    public static void main(String[] a) throws Exception {
        for (String said : new String[] {"row", "one", "side", "none", "", "other", null}) System.out.println("place\t" + said + "\t" + CouchPlan.place(said));
        System.out.println("places\t" + String.join(",", CouchPlan.PLACES));
        for (String p : CouchPlan.PLACES) for (int n = 0; n <= 3; n++) for (int notice = 0; notice < 2; notice++) for (int rtl = 0; rtl < 2; rtl++) {
            int cards = CouchPlan.NONE.equals(p) ? 0 : CouchPlan.pageCards(p, n, notice == 1);
            StringBuilder panes = new StringBuilder();
            for (int[] b : CouchPlan.panes(p, cards, notice == 1, rtl == 1)) panes.append(panes.length() > 0 ? ";" : "").append(box(b));
            int aside = CouchPlan.aside(p, cards, rtl == 1);
            int[][] w = CouchPlan.words(rtl == 1, aside);
            System.out.println("at\t" + p + "\t" + n + "\t" + cards + "\t" + notice + "\t" + rtl + "\t" + box(CouchPlan.page(p, cards, notice == 1, rtl == 1)) + "\t" + panes + "\t" + box(CouchPlan.noticeBox(p, cards, rtl == 1))
                    + "\t" + aside + "\t" + CouchPlan.over(p, cards, notice == 1) + "\t" + w[0][0] + "," + w[0][1]);
        }
        // the row as it was before there was a choice: cardLeft and card() alone
        for (int n = 1; n <= 3; n++) for (int i = 0; i < n; i++) for (int rtl = 0; rtl < 2; rtl++)
            System.out.println("was\t" + n + "\t" + i + "\t" + rtl + "\t" + CouchPlan.cardLeft(i, n, rtl == 1) + "," + (1080 - CouchPlan.CARD_BOTTOM - CouchPlan.CARD_H) + "," + CouchPlan.card(n) + "," + CouchPlan.CARD_H);
        // the clock beside the column, over an even sky of each grey and over one that is bright on one side only
        for (int aside : new int[] {-CouchPlan.ASIDE, CouchPlan.ASIDE}) for (int g = 0; g <= 5; g++) for (int half = 0; half < 2; half++) {
            int[] px = new int[240 * 135];
            for (int i = 0; i < px.length; i++) { int v = half == 1 && (i % 240 < 120) == (aside > 0) ? 20 : g * 51; px[i] = 0xFF000000 | v * 0x10101; }
            int tint = CouchPlan.tint(px);
            float[] up = CouchPlan.sky(px, px, 240, 135, tint, CouchPlan.CLOCK_TOP, false, aside < 0, false, aside);
            System.out.println("sky\t" + aside + "\t" + g + "\t" + half + "\t" + up[0] + "\t" + CouchPlan.digitsRead(px, px, 240, 135, tint, CouchPlan.CLOCK_TOP, false, up[0], up[2], false, aside));
        }
    }
}
