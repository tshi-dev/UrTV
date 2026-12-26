package sa.urtv.home;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * R-1106, for tests/market_room_test.py: the values 4.3.8 (the tag v4.3.737) left in its stores, in the form it wrote them, read by the methods of
 * this version. The test puts those methods in where the marks SAVER and HOME are and the names of the wallet's keys where the marks key are, so a
 * renamed key, another separator or another order fails here.
 */
public final class Kept438Run {
    static int failed;

    static void check(String name, boolean ok, Object detail) {
        System.out.println((ok ? "PASS " : "FAIL ") + "R-1106: " + name + (ok ? "" : "  -> " + detail));
        if (!ok) failed++;
    }

    /** a store of plain values, with the few calls the methods use */
    static final class Store {
        final Map<String, String> m = new HashMap<>();
        String getString(String k, String d) { return m.containsKey(k) ? m.get(k) : d; }
        Store edit() { return this; }
        Store putString(String k, String v) { m.put(k, v); return this; }
        void apply() { }
    }

    static final class S { static String n(String s) { return s; } }

    /** the screensaver app: it keeps the list of stocks */
    static final class Saver {
        final Store sp = new Store();
        /*SAVER*/
    }

    /** the home app's page */
    static final class Home {
        final Saver saver;
        final Store fx = new Store();
        List<String> carried;
        Home(Saver s) { saver = s; }
        Store fxPrefs() { return fx; }
        String param(String k) { return "stocks".equals(k) ? Saver.join(saver.stocks(), ",") : null; }
        /*HOME*/
    }

    public static void main(String[] args) {
        Saver s = new Saver();
        Home h = new Home(s);
        check("a person who never chose anything has the list and the currencies of 4.3.8", h.watchlist().equals(Arrays.asList("2222", "1120", "7010", "2010"))
            && h.fxChosen().equals(Arrays.asList("USD", "KWD", "AED", "QAR", "BHD", "OMR", "JOD", "EGP", "EUR", "GBP", "TRY", "INR", "PKR")), h.watchlist() + " " + h.fxChosen());

        s.sp.putString("stocks", "7010;AAPL;1120;2222;4338;BRK.B;2010;1180");
        check("the stocks of 4.3.8 are all there, in their order", h.watchlist().equals(Arrays.asList("7010", "AAPL", "1120", "2222", "4338", "BRK.B", "2010", "1180")), h.watchlist());

        h.fx.putString("list", "USD,EGP,JPY,PHP");
        check("the currencies of 4.3.8 are all there, in their order", h.fxChosen().equals(Arrays.asList("USD", "EGP", "JPY", "PHP")), h.fxChosen());

        Store wallet = new Store();
        String text = "2222|100:27.1;50:26\nAAPL|3.5:190.25\n1120|80:57\n";
        wallet.putString("holdings", text);
        List<Holdings.Holding> all = Holdings.parse(wallet.getString(/*key HOLDINGS*/, ""));
        check("the wallet of 4.3.8 is all there: each stock, each buy, its average, in its order", all.size() == 3 && all.get(0).code.equals("2222") && all.get(0).buys.size() == 2 && all.get(0).qty() == 150
            && Math.abs(all.get(0).avg() - 4010 / 150d) < 1e-9 && all.get(1).code.equals("AAPL") && all.get(1).usd() && all.get(1).qty() == 3.5 && all.get(2).code.equals("1120"), all.size());
        check("and it is written back as it was", Holdings.write(all).trim().equals(text.trim()), Holdings.write(all));

        check("both parts of the page show after the update", s.stocksPage("line") && s.stocksPage("companies") && MarketRules.part(null, "line") && MarketRules.part("", "companies"), s.stocksPage());
        String ways = "";
        for (String id : new String[] {"line", "companies", "line", "companies", "companies", "line", "companies", "line"}) {
            String home = MarketRules.turned(s.stocksPage(), id);   // the page's menu
            s.turnStocksPage(id);                                   // the settings' row
            if (!home.equals(s.stocksPage()) || !Saver.stocksPageOk(home)) ways += home + " / " + s.stocksPage() + "; ";
            for (String p : Saver.STOCKS_PAGE) if (MarketRules.part(home, p) != s.stocksPage(p)) ways += p + " in " + home + "; ";
        }
        check("the page's menu and the settings' rows turn the same choice into the same words", ways.isEmpty() && s.stocksPage().equals("line,companies"), ways + s.stocksPage());
        s.setStocksPage("news");
        check("a word that is no part of the page is not kept", s.stocksPage().equals("line,companies") && !Saver.stocksPageOk("line,line") && !Saver.stocksPageOk("") && Saver.stocksPageOk("none"), s.stocksPage());
        s.sp.putString("stkPage", "gone");
        check("a kept value that cannot be read is the page as it always was", s.stocksPage().equals("line,companies"), s.stocksPage());
        check("the list and the wallet are not touched by the choice", h.watchlist().size() == 8 && wallet.getString("holdings", "").equals(text), "");

        // the room: 47 over the page and 94 under it, a row and its gap 53 of 540 as it was
        String rows = "";
        for (int i = 0; i < 4; i++) {
            boolean line = (i & 1) == 0, companies = (i & 2) == 0;
            float pitch = (313.5f + (line ? 0 : 47) + (companies ? 0 : 94) + 4.5f) / MarketRules.rows(line, companies);
            if (pitch < 50 || pitch > 53.5f) rows += line + " " + companies + " " + pitch + "; ";
        }
        check("the list takes the room in more rows, each as high as before (53, no less than 50)", MarketRules.rows(true, true) == 6 && rows.isEmpty(), rows);
        System.out.println(failed == 0 ? "ALL PASS" : failed + " FAILED");
        System.exit(failed == 0 ? 0 : 1);
    }
}
