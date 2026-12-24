package sa.urtv.home;

import android.content.Context;

/** 4.5 «العيد» for the other packages of this app (tilawah.NowPlayingProvider, which the screensaver asks): what its page is told, in the words of its address. */
public final class EidNow {
    private EidNow() { }

    /** "" (as the calendar has it), or eid=0 | eidoff=1448-10 and eidsaid=2027-03-10; takbeer=1 at the end when they want it, and the day they said then too, greeting or not. Nothing about the person */
    public static String words(Context c) {
        boolean takbeer = Takbeer.on(c);
        if (!Eid.on(c) && !takbeer) return "eid=0";
        String off = Eid.off(c);
        long said = Eid.said(c);
        String s = (Eid.on(c) ? "" : "&eid=0") + (off.isEmpty() ? "" : "&eidoff=" + off) + (said == 0 ? "" : "&eidsaid=" + java.time.LocalDate.ofEpochDay(said)) + (takbeer ? "&takbeer=1" : "");
        return s.isEmpty() ? "" : s.substring(1);
    }
}
