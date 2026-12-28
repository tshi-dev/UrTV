package sa.urtv.home;

import android.content.Context;

/** 4.5 «العيد» for the other packages of this app (tilawah.NowPlayingProvider, which the screensaver asks): what its page is told, in the words of its address. */
public final class EidNow {
    private EidNow() { }

    /** "" (off, as it is until the person turns it on), or eid=1 and with it eidoff=1448-10 and eidsaid=2027-03-10; nothing about the person */
    public static String words(Context c) {
        if (!Eid.on(c)) return "";
        String off = Eid.off(c);
        long said = Eid.said(c);
        return "eid=1" + (off.isEmpty() ? "" : "&eidoff=" + off) + (said == 0 ? "" : "&eidsaid=" + java.time.LocalDate.ofEpochDay(said));
    }
}
