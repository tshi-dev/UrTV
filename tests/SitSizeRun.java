package sa.urtv.home;

/** For tests/sit_size_test.py: SitSize's four places, the home's rows at each of them, and CalmIcon on pictures made here and on the faces that come with the app (a[0], tests/CalmIconRun). */
public final class SitSizeRun {
    static void p(Object... v) { StringBuilder b = new StringBuilder(); for (Object o : v) b.append(b.length() == 0 ? "" : "\t").append(o); System.out.println(b); }

    public static void main(String[] a) {
        for (String f : new String[] {"", "a=1&sit=far&b=2", "sit=near", "lang=ar&sit=farther", "x=1&sit=huge", "visit=far", "&sit=far", "transit=near&c=1"}) p("from", f, SitSize.fromFragment(f));
        for (String s : SitSize.ALL) {
            p("words", s, SitSize.words(s), SitSize.font(1f, s), SitSize.font(1.3f, s), SitSize.font(1.15f, s), SitSize.font(1.5f, s), SitSize.font(0.85f, s));
            FavBar.sit = CouchPlan.sit = SitSize.things(s);
            for (int h : new int[] {1080, 720}) {
                p("row", s, h, FavBar.rowH(FavBar.BANNERS, h, 5), FavBar.rowH(FavBar.ICONS, h, 5), FavBar.cellW(FavBar.BANNERS, h, 5, 0), FavBar.cellW(FavBar.ICONS, h, 5, 0));
            }
            for (int n = 5; n <= 10; n++) p("seated", s, n, FavBar.seated(n));
            for (String g : new String[] {"50", "100", "150"}) p("glass", s, g, FavBar.sized(g), FavBar.glassK(g));
            for (int n = 1; n <= 14; n++) for (int cards = 0; cards <= 3; cards++) { int[] t = CouchPlan.tray(n, cards); p("couch", s, n, cards, t[0], t[1], t[2], CouchPlan.icon(), CouchPlan.trayY(), CouchPlan.lift(), CouchPlan.linesFoot(1080, false)); }
            p("tvos", s, TvosPlan.tiles(), TvosPlan.tileW(), TvosPlan.tileGap(), TvosPlan.trayY(), TvosPlan.TRAY_X, TvosPlan.SIDE, TvosPlan.TRAY_H, TvosPlan.FOCUS);
        }
    }
}
