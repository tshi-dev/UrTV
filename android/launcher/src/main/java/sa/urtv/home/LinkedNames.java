package sa.urtv.home;

import java.util.LinkedHashMap;
import java.util.Map;

/** The linked phones of now, number to the name they have on this TV, for «الجوال والأذان» (tilawah.AdhanPhoneActivity). Nothing else of a phone is here. */
public final class LinkedNames {
    private LinkedNames() { }

    public static Map<String, String> all() {
        Map<String, String> out = new LinkedHashMap<>();
        LinkedControl link = LinkedControl.get();
        if (link != null) for (LinkedPhones.Phone p : link.phones.list()) out.put(p.id, p.name);
        return out;
    }

    /** the family PIN first when there is one, then `yes`; `no` when it was not given */
    public static void grown(android.app.Activity a, String what, Runnable yes, Runnable no) {
        if (!Parental.pin(a).isSet()) { yes.run(); return; }
        Parental.confirm(a, Parental.adhanFirst(a), what, yes, no);
    }

    public static boolean kids(android.content.Context c) { return Parental.state(c).kids; }
}
