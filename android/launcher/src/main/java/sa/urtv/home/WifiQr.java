package sa.urtv.home;

import java.nio.charset.StandardCharsets;

import sa.urtv.home.phone.QrCode;

/**
 * The guests' Wi-Fi as the words of a QR code every phone's camera reads (the usual «WIFI:T:WPA;S:name;P:password;;»), and what may be typed for it. Pure: nothing here keeps,
 * logs or sends the name or the password (GuestsWifi keeps them, on this TV only).
 */
final class WifiQr {
    private WifiQr() { }

    /** what is wrong with what was typed; OK: nothing */
    enum Check { OK, NO_NAME, LONG_NAME, SHORT_PASSWORD, LONG_PASSWORD, ODD_PASSWORD }

    /** a name is 1 to 32 bytes; a password (none for an open network) 8 to 63 plain English letters, digits and marks, or the 64 hex digits of the key itself */
    static Check check(String name, String password, boolean open) {
        if (name == null || name.isEmpty()) return Check.NO_NAME;
        if (name.getBytes(StandardCharsets.UTF_8).length > 32) return Check.LONG_NAME;
        if (open) return Check.OK;
        String p = password == null ? "" : password;
        for (int i = 0; i < p.length(); i++) if (p.charAt(i) < 32 || p.charAt(i) > 126) return Check.ODD_PASSWORD;
        if (p.length() < 8) return Check.SHORT_PASSWORD;
        return p.length() <= 63 || p.matches("[0-9A-Fa-f]{64}") ? Check.OK : Check.LONG_PASSWORD;
    }

    /** a password holds no Arabic digits, so the ones an Arabic keyboard types are the plain ones; nothing else is changed (a space at its end is a part of it) */
    static String password(String typed) {
        if (typed == null) return "";
        StringBuilder b = new StringBuilder(typed.length());
        for (int i = 0; i < typed.length(); i++) {
            char c = typed.charAt(i);
            b.append(c >= '\u0660' && c <= '\u0669' ? (char) (c - '\u0660' + '0') : c >= '\u06F0' && c <= '\u06F9' ? (char) (c - '\u06F0' + '0') : c);
        }
        return b.toString();
    }

    /** the code's words; null when what is kept is not a network (check) */
    static String text(String name, String password, boolean open, boolean hidden) {
        if (check(name, password, open) != Check.OK) return null;
        return "WIFI:T:" + (open ? "nopass" : "WPA") + ";S:" + escape(name) + ";" + (open ? "" : "P:" + escape(password) + ";") + (hidden ? "H:true;" : "") + ";";
    }

    /** the code itself; the largest name and password with marks in them need a little more than the strong level holds, and then the light one is used. null: no network */
    static QrCode code(String name, String password, boolean open, boolean hidden) {
        String t = text(name, password, open, hidden);
        if (t == null) return null;
        try { return QrCode.encode(t); } catch (IllegalArgumentException tooLong) { return QrCode.encodeLarge(t); }
    }

    /** \ ; , : and " are the code's own marks: each with a \ before it */
    static String escape(String v) {
        StringBuilder b = new StringBuilder(v.length() + 8);
        for (int i = 0; i < v.length(); i++) {
            char c = v.charAt(i);
            if (c == '\\' || c == ';' || c == ',' || c == ':' || c == '"') b.append('\\');
            b.append(c);
        }
        return b.toString();
    }
}
