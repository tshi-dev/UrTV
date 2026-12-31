package sa.urtv.home;

/** phone_tv_side_test.py runs this: how the TV's name and address are written (PhoneNames). Not part of the app. */
public class PhoneNamesRun {
    public static void main(String[] a) {
        String wide = String.join("", java.util.Collections.nCopies(60, "x")), face = String.join("", java.util.Collections.nCopies(38, "x")) + "\uD83D\uDE00\uD83D\uDE00";
        System.out.println(PhoneNames.tv("تلفزيون الصالة", "M"));
        System.out.println(PhoneNames.tv("  \u202E\n ", "65C\t845") + "|" + PhoneNames.tv(null, null) + "|" + PhoneNames.tv("a\u2069b\nc", "M"));
        System.out.println(PhoneNames.tv(wide, "M").length() + " " + PhoneNames.tv(wide, "M").endsWith("…") + " " + PhoneNames.tv(face, "M").equals(face.substring(0, 38) + "…"));
        System.out.println(PhoneNames.address(new byte[] {(byte) 192, (byte) 168, 0, (byte) 255}));
    }
}
