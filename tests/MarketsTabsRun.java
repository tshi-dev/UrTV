package sa.urtv.home;

/** For tests/markets_tabs_test.py: «shown,ready bits,closed bits,weak» -> the tab TabKeep builds next; «d,tab,shown,before,weak» -> 1 when it is let go. */
public final class MarketsTabsRun {
    private static boolean[] bits(String s) { boolean[] b = new boolean[s.length()]; for (int i = 0; i < b.length; i++) b[i] = s.charAt(i) == '1'; return b; }

    public static void main(String[] args) {
        for (String a : args) {
            String[] f = a.split(",");
            if (f[0].equals("d")) System.out.println(TabKeep.drops(Integer.parseInt(f[1]), Integer.parseInt(f[2]), Integer.parseInt(f[3]), f[4].equals("1")) ? 1 : 0);
            else System.out.println(TabKeep.next(Integer.parseInt(f[0]), bits(f[1]), bits(f[2]), f[3].equals("1")));
        }
    }
}
