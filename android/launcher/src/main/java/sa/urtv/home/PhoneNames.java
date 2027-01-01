package sa.urtv.home;

/** R-1895: how this TV's name and home address are written on the phone's page. No Android in here: tests/PhoneNamesRun.java runs it. */
final class PhoneNames {
    private PhoneNames() { }

    static final int MAX = 40;

    /** the first of the two that says something, on one line, at most MAX signs */
    static String tv(String given, String model) {
        for (String s : new String[] {given, model}) {
            String t = s == null ? "" : s.replaceAll("[\\p{Cntrl}\\p{Cf}\\s]+", " ").trim();
            if (t.length() > MAX) t = t.substring(0, Character.isHighSurrogate(t.charAt(MAX - 2)) ? MAX - 2 : MAX - 1).trim() + "…";
            if (!t.isEmpty()) return t;
        }
        return "Android TV";
    }

    /** four numbers with dots between them, in Latin digits in both languages, for it is typed on the phone */
    static String address(byte[] at) {
        StringBuilder s = new StringBuilder();
        for (byte b : at) s.append(s.length() == 0 ? "" : ".").append(b & 255);
        return s.toString();
    }
}
