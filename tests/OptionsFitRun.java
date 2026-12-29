package sa.urtv.home;

/** tests/options_fit_test.py: each argument is "width widest screenW margin", "left centreX w screenW margin", "row letters density lineH room" or "place l t r b w h screenW screenH gap margin rtl"; one answer a line */
public final class OptionsFitRun {
    public static void main(String[] args) {
        for (String a : args) {
            String[] p = a.split(" ");
            if (p[0].equals("row")) { System.out.println(OptionsFit.rowHeight(Float.parseFloat(p[1]), Float.parseFloat(p[2]), Integer.parseInt(p[3]), Integer.parseInt(p[4]))); continue; }
            int[] n = new int[p.length];
            for (int i = 1; i < p.length; i++) n[i] = Integer.parseInt(p[i]);
            if (p[0].equals("width")) System.out.println(OptionsFit.width(n[1], n[2], n[3]));
            else if (p[0].equals("left")) System.out.println(OptionsFit.left(n[1], n[2], n[3], n[4]));
            else { int[] at = OptionsFit.place(n[1], n[2], n[3], n[4], n[5], n[6], n[7], n[8], n[9], n[10], n[11] == 1); System.out.println(at[0] + "," + at[1] + "," + at[2]); }
        }
    }
}
