package sa.urtv.home;

import android.content.Context;

/** 4.5 «العيد» for the other packages of this app (tilawah.NowPlayingProvider, which the screensaver asks): what its page is told, in the words of its address. */
public final class EidNow {
    private EidNow() { }

    /** "" (as the calendar has it), or eid=0 | eidoff=1448-10 and eidsaid=2027-03-10; nothing about the person */
    public static String words(Context c) {
        if (!Eid.on(c)) return "eid=0";
        String off = Eid.off(c);
        long said = Eid.said(c);
        String s = (off.isEmpty() ? "" : "&eidoff=" + off) + (said == 0 ? "" : "&eidsaid=" + java.time.LocalDate.ofEpochDay(said));
        return s.isEmpty() ? "" : s.substring(1);
    }
}
