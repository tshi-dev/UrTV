package sa.urtv.home;

import java.util.Arrays;

/** R-979: the shade behind the words at the top of the home (tests/home_words_test.py) */
public class WordsPlanRun {
    static int failed;
    static void ok(String n, boolean b) { System.out.println((b ? "PASS " : "FAIL ") + n); if (!b) failed++; }
    static int[] flat(int rgb) { int[] p = new int[WordsPlan.W * WordsPlan.H]; Arrays.fill(p, rgb); return p; }
    static float after(int photo, WordsPlan.Line n, int[] veil, byte[] shade) {   // the contrast at the line's middle, as the screen has it
        int x = (n.l + n.r) / 2, y = (n.t + n.b) / 2, tint = veil[0] & 0xFFFFFF;
        int p = TvosPlan.mix(photo, tint, WordsPlan.veil(veil, y / 1080f));
        if (shade != null) p = TvosPlan.mix(p, tint, (shade[y / 8 * WordsPlan.SW + x / 8] & 255) / 255f);
        return CouchPlan.contrast(CouchPlan.lum(p), CouchPlan.lum(n.ink & 0xFFFFFF));
    }
    public static void main(String[] a) {
        for (String look : new String[] {"gulf", "sand"}) for (boolean light : new boolean[] {false, true}) for (boolean rtl : new boolean[] {true, false}) {
            Look.Palette p = Look.of(look, light);
            int l = rtl ? 1346 : 130, r = rtl ? 1790 : 574;
            WordsPlan.Line date = new WordsPlan.Line(l, 340, r, 372, p.soft, WordsPlan.WORDS), zone = new WordsPlan.Line(rtl ? 1650 : 130, 392, rtl ? 1790 : 270, 418, p.gold, WordsPlan.WORDS), clock = new WordsPlan.Line(rtl ? 1630 : 130, 226, rtl ? 1790 : 290, 316, p.text, WordsPlan.DIGITS);
            WordsPlan.Line[] all = {date, zone, clock};
            String of = look + (light ? " light" : " dark") + (rtl ? " ar" : " en");
            boolean read = true, wasBad = false;
            for (int g = 0; g < 256; g += 5) {
                int photo = g << 16 | g << 8 | g;
                byte[] s = WordsPlan.shade(flat(photo), all, p.scrim, 0f);
                for (WordsPlan.Line n : all) { wasBad |= after(photo, n, p.scrim, null) < n.ask; read &= after(photo, n, p.scrim, s) >= n.ask - 0.1f; }
            }
            ok(of + ": there were photos they did not read on", wasBad);
            ok(of + ": every line reads over every grey, black to white", read);
            ok(of + ": a photo they read on gets nothing, the home is as it was", WordsPlan.shade(flat(light ? 0xFFFFFF : 0x101010), all, p.scrim, 0f) == null);
            byte[] s = WordsPlan.shade(flat(light ? 0 : 0xFFFFFF), all, p.scrim, 0f);
            int step = 0, far = 0;
            for (int y = 0; y < WordsPlan.SH; y++) for (int x = 0; x < WordsPlan.SW; x++) { int v = s[y * WordsPlan.SW + x] & 255; if (x > 0) step = Math.max(step, Math.abs(v - (s[y * WordsPlan.SW + x - 1] & 255))); if (y > 0) step = Math.max(step, Math.abs(v - (s[(y - 1) * WordsPlan.SW + x] & 255))); if (rtl ? x < 5 : x > WordsPlan.SW - 6) far = Math.max(far, v); }
            ok(of + ": soft: no step the eye takes for an edge (" + step + ")", step <= 4);
            ok(of + ": the other side of the photo is left alone", far <= 12);
        }
        for (int m = 0; m < 4; m++) {   // R-1026: the bar before the adhan
            boolean light = (m & 1) != 0, held = (m & 2) != 0;
            float least = 99f;
            for (String look : new String[] {"gulf", "glass", "sand"}) for (int g = 0; g < 256; g += 5) {
                int[] veil = Look.of(look, light).scrim;
                int under = TvosPlan.mix(g << 16 | g << 8 | g, veil[0] & 0xFFFFFF, WordsPlan.veil(veil, 0.01f)), bar = WordsPlan.strip(light, held);
                least = Math.min(least, CouchPlan.contrast(CouchPlan.lum(TvosPlan.mix(under, bar & 0xFFFFFF, (bar >>> 24) / 255f)), CouchPlan.lum(WordsPlan.stripInk(light, held) & 0xFFFFFF)));
            }
            ok("the bar before the adhan reads over every photo" + (light ? ", light" : ", dark") + (held ? ", with the focus" : "") + " (" + String.format(java.util.Locale.ROOT, "%.1f", least) + ")", least >= WordsPlan.WORDS);
        }
        Look.Palette d = Look.of("gulf", false);
        int[] half = flat(0x202020); for (int i = 0; i < half.length; i++) if (i % WordsPlan.W < WordsPlan.W / 2) half[i] = 0xFFFFFF;
        ok("a light half with no words on it asks for nothing", WordsPlan.shade(half, new WordsPlan.Line[] {new WordsPlan.Line(1346, 340, 1790, 372, d.soft, WordsPlan.WORDS)}, d.scrim, 0f) == null);
        ok("the dimming the person chose counts", WordsPlan.need(flat(0xB0B0B0), new WordsPlan.Line(1346, 340, 1790, 372, d.soft, WordsPlan.WORDS), d.scrim, 0.5f) < WordsPlan.need(flat(0xB0B0B0), new WordsPlan.Line(1346, 340, 1790, 372, d.soft, WordsPlan.WORDS), d.scrim, 0f));
        ok("another minute, a few px wider: the same question", new WordsPlan.Line(10, 20, 100, 60, 1, 3f).equals(new WordsPlan.Line(14, 20, 100, 60, 1, 3f)) && !new WordsPlan.Line(10, 20, 100, 60, 1, 3f).equals(new WordsPlan.Line(10, 20, 100, 100, 1, 3f)));
        System.out.println(failed == 0 ? "ALL PASS" : failed + " FAILED");
    }
}
