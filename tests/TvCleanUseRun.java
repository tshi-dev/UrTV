package sa.urtv.home.setup;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import sa.urtv.home.CleanGate;

/** R-1742 (what is in use, or that it could not be read) and R-1744 (one code, one visit), on a plain JVM. Prints «name<TAB>value» for tests/tv_clean_test.py. */
public final class TvCleanUseRun {
    static void p(String n, Object v) { System.out.println(n + "\t" + v); }

    public static void main(String[] a) {
        List<String> homes = Arrays.asList("sa.urtv.home", "com.maker.start"), boards = Arrays.asList("com.board.one", "com.board.two"), none = new ArrayList<>();
        p("use_all", TvClean.inUse("com.board.one/.Ime", boards, "com.keys/.Service:com.reader/x.Y", homes));
        p("use_plain", TvClean.inUse("com.board.one/.Ime", null, "", homes));
        p("use_no_board_set", TvClean.inUse(null, boards, "", homes));
        p("use_board_unread", TvClean.inUse(null, null, "", homes) + " " + TvClean.inUse("", null, "", homes));
        p("use_services_unread", TvClean.inUse("com.board.one/.Ime", boards, null, homes));
        p("use_homes_unread", TvClean.inUse("com.board.one/.Ime", boards, "", null) + " " + TvClean.inUse("com.board.one/.Ime", boards, "", none));

        // R-1750: Android's question, read from the window
        AskWait w = new AskWait();
        w.open(); w.asked(1_000); w.focus(false, 1_200); w.focus(true, 9_000);
        p("ask_cancel", w.on() + " " + w.cancelled(8_999) + w.cancelled(14_999) + w.cancelled(15_000));
        w.over();
        p("ask_over", w.on() + " " + w.cancelled(99_000));
        w.open(); w.asked(1_000); w.focus(false, 1_100);
        p("ask_waits", w.cancelled(60_000));
        w.open(); w.asked(1_000);
        p("ask_never_came", "" + w.cancelled(30_999) + w.cancelled(31_000));
        w.open(); w.asked(1_000); w.focus(false, 1_100); w.focus(true, 2_000); w.focus(false, 3_000);
        p("ask_twice", w.cancelled(20_000));

        CleanGate g = new CleanGate();
        String s = "" + g.asks(false, false) + g.asks(true, true) + g.asks(true, false);
        g.opened(g.visit());
        s += " " + g.asks(true, false);
        int before = g.visit();
        g.left();
        s += " " + g.asks(true, false) + g.same(before);
        g.opened(before);   // the right code of a visit that is over
        s += " " + g.asks(true, false);
        g.opened(g.visit());
        p("gate", s + " " + g.asks(true, false));
    }
}
