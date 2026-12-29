package sa.urtv.home;

/** For tests/key_filter_rule_test.py: KeyFilterRule (4.4), where the add-on may ask for the remote's keys, TV by TV; one "PASS|FAIL name" line per check. */
public final class KeyFilterRuleRun {
    private static final int[] USES = {KeyFilterRule.SETTINGS_KEY, KeyFilterRule.HOME_CATCH, KeyFilterRule.APP_BUTTON, KeyFilterRule.XIAOMI_GTV_BUTTON, KeyFilterRule.TAUGHT};

    private static void ok(String name, boolean got) { System.out.println((got ? "PASS " : "FAIL ") + name); }

    /** the uses allowed on this TV, one letter each: Settings, Home, Buttons, Xiaomi's own, Taught */
    private static String uses(String maker, String brand, String model, int sdk) {
        int tv = RemoteButtons.tv(maker, brand, model, "x", sdk);
        StringBuilder b = new StringBuilder();
        for (int u : USES) if (KeyFilterRule.may(u, tv, maker, brand, model, sdk)) b.append("SHBXT".charAt(u));
        if ((b.length() > 0) && !KeyFilterRule.tv(tv, maker, brand, model, sdk)) b.append("!");
        return b.toString();
    }

    private static void is(String want, String maker, String brand, String model, int sdk) {
        String got = uses(maker, brand, model, sdk);
        ok(brand + " " + model + " (SDK " + sdk + "): " + (want.isEmpty() ? "no filter for anything" : want) + (got.equals(want) ? "" : ", got " + got), got.equals(want));
    }

    public static void main(String[] args) {
        // a TV that is not on the list: nothing, on any Android
        for (int sdk : new int[] {26, 28, 29, 30, 31, 33, 34}) {
            is("", "SKYWORTH", "SKYWORTH", "SWTV-22AE", sdk);
            is("", "Hisilicon", "Hisilicon", "Hi3751", sdk);
            is("", "MStar", "m7332", "m7332_eu", sdk);
        }
        is("", "Changhong", "Changhong", "AI PONT", 34);
        is("", "Haier", "Haier", "MatrixTV BE", 34);
        is("", "Amlogic", "Droidlogic", "X96", 28);
        is("", "", "", "", 34);
        // the list, as before
        is("SHBT", "TCL", "TCL", "Smart TV Pro", 34);
        is("SHBT", "TCL", "TCL", "Smart TV", 31);
        is("SHBT", "Sony", "Sony", "BRAVIA VH21", 34);
        is("SHBT", "Hisense", "Hisense", "VIDAA", 30);
        is("SHBT", "Vestel", "Vestel", "x", 30);
        // the limits that were there: Android 8, TCL's Android 11
        is("", "TCL", "TCL", "Percee TV", 26);
        is("", "Sony", "Sony", "BRAVIA 4K", 27);
        is("SH", "TCL", "TCL", "BeyondTV", 30);
        // Xiaomi: never on Android 11, whatever the model or the name on it; an unlisted one never
        for (String m : new String[] {"MiTV-MOOR2", "MiTV-AFKR0", "MiTV-AXSO2", "MiTV-AFMU0", "MiTV-MZTU0", "MIBOX4"}) is("", "Xiaomi", "Xiaomi", m, 30);
        is("", "Other", "Redmi", "MiTV-AFMU0", 30);
        is("", "Formovie", "Xiaomi", "x", 30);
        is("", "Xiaomi", "Xiaomi", "MIBOX4", 28);
        is("", "Xiaomi", "Redmi", "X55", 34);
        // R-405, R-406, R-566: the Xiaomi Google TVs from reports keep their Home key and their own buttons; never a taught button
        is("SHX", "Xiaomi", "Xiaomi", "MiTV-MZTU0", 34);
        ok("MiTV-AFMU0, a listed Google TV whose remote is not in the table: the Home key, never a taught button", uses("Xiaomi", "Xiaomi", "MiTV-AFMU0", 34).contains("H") && !uses("Xiaomi", "Xiaomi", "MiTV-AFMU0", 34).contains("T"));
        is("S", "Xiaomi", "Xiaomi", "MiTV-MSSP3", 28);
        ok("a listed Xiaomi's name on another maker's box opens nothing", uses("Skyworth", "Skyworth", "MiTV-AFMU0", 34).isEmpty());
        // 4.4: the filter of a listed TV, at this moment
        ok("on with the screen on, no mouse, no firmware keys", KeyFilterRule.now(true, false, false));
        ok("off with the screen off or still waking", !KeyFilterRule.now(false, false, false));
        ok("off with a mouse or a gamepad", !KeyFilterRule.now(true, true, false));
        ok("off where the firmware runs the buttons", !KeyFilterRule.now(true, false, true));
        ok("a mouse counts, a keyboard or a plain remote does not", KeyFilterRule.pointer(true, false, false, false, false) && !KeyFilterRule.pointer(false, false, true, false, true));
        ok("a remote that also points (it has OK) does not count, but on the strict TVs it does", !KeyFilterRule.pointer(true, false, true, false, false) && KeyFilterRule.pointer(true, false, true, false, true));
        ok("a virtual device never counts", !KeyFilterRule.pointer(true, true, false, false, false) && !KeyFilterRule.pointer(true, true, false, false, true));
        ok("R-1491 a pointer built into the TV (TCL's gIrTouch_Mouse) does not count, but on the strict TVs it does", !KeyFilterRule.pointer(true, false, false, true, false) && KeyFilterRule.pointer(true, false, false, true, true));
        int tcl = RemoteButtons.tv("TCL", "TCL", "Smart TV", "x", 28), sony = RemoteButtons.tv("Sony", "Sony", "BRAVIA 4K", "x", 28);
        ok("R-1525 a TCL with Android 9: its own gIrTouch_Mouse is a part of the TV, and the filter may be on", KeyFilterRule.builtIn(tcl, 28, true, "gIrTouch_Mouse")
            && KeyFilterRule.now(true, KeyFilterRule.pointer(true, false, false, KeyFilterRule.builtIn(tcl, 28, true, "gIrTouch_Mouse"), false), false));
        boolean real = true;
        for (String n : new String[] {"Logitech USB Receiver", "Xbox Wireless Controller", "USB OPTICAL MOUSE", "", null}) real &= KeyFilterRule.pointer(true, false, false, KeyFilterRule.builtIn(tcl, 28, true, n), false);
        ok("... a real mouse or gamepad there still counts, and so does that name on another maker's TV", real && !KeyFilterRule.builtIn(sony, 28, true, "gIrTouch_Mouse"));
        ok("... from Android 10 on Android's own word decides, whatever the name", KeyFilterRule.builtIn(tcl, 29, false, "x") && !KeyFilterRule.builtIn(tcl, 34, true, "gIrTouch_Mouse"));
        ok("strict: a Xiaomi and the FFalcon T966D5, by any of its names", KeyFilterRule.pointerStrict(RemoteButtons.NONE, "Xiaomi", "Redmi", "x") && KeyFilterRule.pointerStrict(RemoteButtons.NONE, "TCL", "FFALCON", "x", "T966D5_CN")
            && !KeyFilterRule.pointerStrict(RemoteButtons.TCL, "TCL", "TCL", "Smart TV Pro", null));
        ok("an unknown use is never allowed", !KeyFilterRule.may(99, RemoteButtons.TCL, "TCL", "TCL", "x", 34));
    }
}
