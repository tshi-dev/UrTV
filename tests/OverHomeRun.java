import java.util.*;

/** tests/over_home_test.py: the order of the full pages over the home (OverHome), in every case there is */
public final class OverHomeRun {
    static int bad;
    static void say(String what, boolean ok) { System.out.println((ok ? "PASS " : "FAIL ") + what); if (!ok) bad++; }

    public static void main(String[] a) throws Exception {
        Class<?> k = Class.forName("sa.urtv.home.OverHome");
        java.lang.reflect.Method top = k.getDeclaredMethod("top", boolean.class, boolean.class, boolean.class, boolean.class, boolean.class), comes = k.getDeclaredMethod("comes", int.class, int.class),
                rests = k.getDeclaredMethod("rests", int.class), quiet = k.getDeclaredMethod("quiet", int.class, boolean.class);
        for (java.lang.reflect.Method m : new java.lang.reflect.Method[] {top, comes, rests, quiet}) m.setAccessible(true);
        int home = f(k, "HOME"), eid = f(k, "EID"), school = f(k, "SCHOOL"), iftar = f(k, "IFTAR"), guests = f(k, "GUESTS"), moon = f(k, "MOON");
        say("the order: the children's moon, the guests' screen, the iftar's countdown, the school morning, the Eid's greeting, the home", moon > guests && guests > iftar && iftar > school && school > eid && eid > home);
        boolean one = true, pairs = true;
        int[] page = {moon, guests, iftar, school, eid};
        for (int s = 0; s < 32; s++) {
            boolean[] up = {(s & 1) != 0, (s & 2) != 0, (s & 4) != 0, (s & 8) != 0, (s & 16) != 0};
            int want = home;
            for (int i = 0; i < 5; i++) if (up[i]) { want = page[i]; break; }
            one &= (Integer) top.invoke(null, up[0], up[1], up[2], up[3], up[4]) == want;
        }
        say("one page is seen, whichever of them are up (all thirty-two cases)", one);
        // two of them in the same minute, in either order: the higher one stays, and when it has gone the lower one may come
        for (int i = 0; i < 5; i++) for (int j = i + 1; j < 5; j++)
            pairs &= (Boolean) comes.invoke(null, page[i], page[j]) && !(Boolean) comes.invoke(null, page[j], page[i]) && (Boolean) comes.invoke(null, page[j], home) && !(Boolean) comes.invoke(null, page[i], page[i]);
        say("each two of them: only the higher one takes the screen from the other, and nobody takes it twice", pairs);
        say("the home rests under all of them but the iftar's countdown, which leaves the person where they were", !(Boolean) rests.invoke(null, home) && !(Boolean) rests.invoke(null, iftar)
                && (Boolean) rests.invoke(null, eid) && (Boolean) rests.invoke(null, school) && (Boolean) rests.invoke(null, guests) && (Boolean) rests.invoke(null, moon));
        boolean q = (Boolean) quiet.invoke(null, home, false) && (Boolean) quiet.invoke(null, home, true) && (Boolean) quiet.invoke(null, guests, true);
        for (int p : new int[] {eid, school, iftar, moon}) q &= !(Boolean) quiet.invoke(null, p, true) && !(Boolean) quiet.invoke(null, p, false);
        say("a question that opens by itself waits for the home, one about the guests may stand over their screen", q && !(Boolean) quiet.invoke(null, guests, false));
        System.exit(bad == 0 ? 0 : 1);
    }

    static int f(Class<?> k, String n) throws Exception { java.lang.reflect.Field x = k.getDeclaredField(n); x.setAccessible(true); return x.getInt(null); }
}
