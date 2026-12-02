package sa.urtv.home;

/**
 * tests/extras_install_test.py (R-562, report 837): where «ثبّت الإضافة» looks for the add-on (ExtrasWords.urlFor, by the TV's channel), and the words under the button for each
 * answer of Android's installer (UpdateFlow.failure, then SaverInstallRule.installFailed). One line each: "url N URL", "status CODE WORDS".
 */
public final class ExtrasInstallRun {
    public static void main(String[] a) {
        String[] chans = {"latest", "beta", "next"};
        for (int i = 0; i < chans.length; i++) System.out.println("url " + i + " " + ExtrasWords.urlFor(chans[i]));
        for (int s : new int[] {1, 2, 3, 4, 5, 6, 7, 99}) System.out.println("status " + s + " " + SaverInstallRule.installFailed(sa.urtv.home.phone.UpdateFlow.failure(s)));
    }
}
