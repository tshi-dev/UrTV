package sa.urtv.screensaver;

/**
 * The glass look of every UrTV screen (the owner's choice, «د · زجاج»): flat translucent panels over ONE small, blurred copy of the
 * home's photo, made once when the photo changes, never a live blur. Dark is smoked glass, light frosted white glass with dark ink.
 *
 * <p>The veil over the photo (the scrim) is as strong as THIS photo needs: {@link #scrimAlpha} finds the lightest veil under which
 * every text of every look reads at {@link #MIN_CONTRAST} or more, over the photo's brightest and darkest colours, so a photo of
 * the owner's own reads as well as ours. No Android in here: tests/GlassRun.java runs it over every photo we ship.
 *
 * <p>This file is the SAME in both apps (sa.urtv.home and sa.urtv.screensaver, only the package line differs):
 * tests/glass_test.py fails when the two copies differ.
 */
public final class GlassStyle {
    private GlassStyle() { }

    /** the backdrop's size: the photo at 1/8 of 1920x1080 */
    static final int W = 240, H = 135;
    /** the box blur's radius at that size, and its passes (three boxes come close to a Gaussian) */
    static final int RADIUS = 5, PASSES = 3;
    /** WCAG AA for ordinary text, asked of every text here, the small lines too */
    static final double MIN_CONTRAST = 4.5;
    /** a little more veil than the least that passes: the backdrop on the TV is scaled by Android, here by an average */
    static final float MARGIN = 0.04f;

    /** One look's colours (ARGB). */
    public static final class Look {
        public final boolean light;
        public final int base;        // the page with no photo yet: solid
        public final int scrim;       // the veil's colour over the photo (its alpha comes from scrimAlpha)
        public final float scrimMin;  // the veil is never lighter than this, whatever the photo
        public final int text, sub, accent;
        public final int warn;        // a word that warns: delete, an error
        public final int panel, line; // a tile, a row's panel, a list
        public final int dialog;      // a dialog's own fill
        public final int focus, onFocus, onFocusSub;   // the focused tile: a solid fill and its text
        public final int hint;        // the hint line's pill
        /** a line drawn round the focused tile, over its fill; 0: none (the solid fill alone shows the focus, as every look before «رملي») */
        public final int ring;

        Look(boolean light, int base, int scrim, float scrimMin, int text, int sub, int accent, int warn, int panel, int line, int dialog,
             int focus, int onFocus, int onFocusSub, int hint) {
            this(light, base, scrim, scrimMin, text, sub, accent, warn, panel, line, dialog, focus, onFocus, onFocusSub, hint, 0);
        }

        Look(boolean light, int base, int scrim, float scrimMin, int text, int sub, int accent, int warn, int panel, int line, int dialog,
             int focus, int onFocus, int onFocusSub, int hint, int ring) {
            this.light = light; this.base = base; this.scrim = scrim; this.scrimMin = scrimMin; this.text = text; this.sub = sub;
            this.accent = accent; this.warn = warn; this.panel = panel; this.line = line; this.dialog = dialog; this.focus = focus;
            this.onFocus = onFocus; this.onFocusSub = onFocusSub; this.hint = hint; this.ring = ring;
        }
    }

    /** the soft dark, the default of every app (docs/design/THEME.md): slate glass, not black; soft white words over a slate veil; the focused tile is solid soft white */
    public static final Look DARK = new Look(false, 0xFF1E2126, 0x1E2126, 0.30f, 0xFFEEF0F2, 0xFFC4C9D0, 0xFFEEF0F2, 0xFFFFC2B3,
            0x8C2A2E35, 0x29FFFFFF, 0xD9262A30, 0xF2EEF0F2, 0xFF1E2126, 0xFF3A3E46, 0xCC1E2126);

    /** frosted white glass: dark ink over a white veil and white panels; the focused tile is solid ink */
    public static final Look LIGHT = new Look(true, 0xFFECEDEF, 0xF5F6F8, 0.40f, 0xFF14161A, 0xFF3A3E46, 0xFF14161A, 0xFF8E2A10,
            0x9EFFFFFF, 0x1F14161A, 0xD9FFFFFF, 0xF214161A, 0xFFFFFFFF, 0xFFDADCE0, 0xE6FFFFFF);

    public static Look of(boolean light) { return clearer(light ? LIGHT : DARK); }

    /** the chosen tab while the focus is elsewhere: a lighter solid block, no ring */
    public static int chosen(Look l) { return l.light ? 0x3314161A : 0x3DFFFFFF; }

    /**
     * R-968 (the owner, 25 Dec 2026: the line round the boxes looks made by a machine): no page of any look draws a thin line round its boxes;
     * a see-through tile takes half of that line's light (or ink) into its fill, so that it stands out on a box and on the photo. A whole box stays as it is.
     */
    public static int lit(int fill, int line) {
        int a = fill >>> 24;
        if (line == 0 || a == 0 || a == 0xFF) return fill;
        float top = (line >>> 24) / 2f / 255f, under = a / 255f * (1 - top), all = top + under;
        int out = Math.round(all * 255) << 24;
        for (int s = 16; s >= 0; s -= 8) out |= Math.round(((line >> s & 0xFF) * top + (fill >> s & 0xFF) * under) / all) << s;
        return out;
    }

    // ---------------------------------------------------------------- the other looks («المظهر ← الشكل»; the mockups in docs/dev/BACKLOG.md)
    // Each keeps the same backdrop under a strong veil of its own colour, so every look reads by the same rules over every photo.

    /** أ · فحمي: charcoal with an amber accent; the focused tile is solid amber */
    public static final Look GRAPHITE_DARK = new Look(false, 0xFF121314, 0x121314, 0.82f, 0xFFF2F0EC, 0xFFB9B6B0, 0xFFF0A64A, 0xFFFFB4A0,
            0xE6202124, 0x14FFFFFF, 0xFF1E1F22, 0xFFF0A64A, 0xFF1A1206, 0xFF3D2A0E, 0xF2202124);
    public static final Look GRAPHITE_LIGHT = new Look(true, 0xFFF3F1EE, 0xF3F1EE, 0.85f, 0xFF1C1B1A, 0xFF55514B, 0xFF8A4F00, 0xFF8E2A10,
            0xF2FFFFFF, 0x1F1C1B1A, 0xFFFFFFFF, 0xFF8A4F00, 0xFFFFFFFF, 0xFFF3E2CC, 0xF2FFFFFF);

    /** ب · كحلي: the home's night sky, deep navy with gold; the focused tile is solid gold */
    public static final Look NAVY_DARK = new Look(false, 0xFF0B1630, 0x0B1630, 0.80f, 0xFFF3EEE2, 0xFFB7BFD0, 0xFFE0BA74, 0xFFFFC2B3,
            0xD9142247, 0x1FE0BA74, 0xFF101D3D, 0xFFE0BA74, 0xFF0B1630, 0xFF2A3350, 0xF2101D3D);
    public static final Look NAVY_LIGHT = new Look(true, 0xFFEEF1F7, 0xEEF1F7, 0.85f, 0xFF14213D, 0xFF46516B, 0xFF6E5017, 0xFF8E2A10,
            0xF2FFFFFF, 0x1F14213D, 0xFFFFFFFF, 0xFF14213D, 0xFFFFFFFF, 0xFFD5DBE8, 0xF2FFFFFF);

    /** ج · نظيف: white tiles on soft grey, a deep-teal solid focus; light only: its dark is graphite's (the mockup's note) */
    public static final Look CLEAN_LIGHT = new Look(true, 0xFFECECE8, 0xF4F4F1, 0.88f, 0xFF1B1D21, 0xFF50555E, 0xFF0B5E51, 0xFF8E2A10,
            0xFAFFFFFF, 0x1414181E, 0xFFFFFFFF, 0xFF0B5E51, 0xFFFFFFFF, 0xFFCFE6E1, 0xFAFFFFFF);

    /**
     * د · رملي (docs/UX-REVIEW.md): white cards on sand, hairline borders, and a calm focus: a soft green fill with a DGA green line
     * round it (sa-flag 600 #1B8354 in the light, 400 #54C08A in the dark) instead of a solid block; green words in the light are a darker flag green,
     * #166A45, as 600 reads at 4.3:1 on sand, under MIN_CONTRAST. The photo shows more under a lighter veil.
     */
    public static final Look SAND_LIGHT = new Look(true, 0xFFF6F4EF, 0xF6F4EF, 0.55f, 0xFF1B1F1D, 0xFF545A57, 0xFF166A45, 0xFF8E2A10,
            0xE6FFFFFF, 0xFFE3DFD5, 0xFFFFFFFF, 0xFFEEF6F1, 0xFF1B1F1D, 0xFF3F4A44, 0xF2FFFFFF, 0xFF1B8354);
    public static final Look SAND_DARK = new Look(false, 0xFF151A17, 0x151A17, 0.80f, 0xFFF2F1EC, 0xFFB8BDB9, 0xFF54C08A, 0xFFFFB4A0,
            0xE61E2420, 0x1AFFFFFF, 0xFF1E2420, 0xFF1F3A2C, 0xFFF2F1EC, 0xFFC9D6CE, 0xF21E2420, 0xFF54C08A);

    // ---------------------------------------------------------------- 4.3: four more looks (docs: design/43), dark ones; their light is the glass light

    /** سينمائي: near black, a red accent, a white ring round the focus */
    public static final Look CINEMA_DARK = new Look(false, 0xFF0A0A0C, 0x0A0A0C, 0.86f, 0xFFF5F1EA, 0xFFB4AEA5, 0xFFE5484D, 0xFFFFB4A0,
            0xF20B0B0D, 0x14FFFFFF, 0xFF141417, 0xFF2A2A2F, 0xFFF5F1EA, 0xFFD8D2C8, 0xF2141417, 0xFFFFFFFF);
    /** أفق: a deep blue night with an amber horizon; the focus is a warm solid with an amber ring */
    public static final Look HORIZON_DARK = new Look(false, 0xFF0E1424, 0x0E1424, 0.78f, 0xFFFFF6EA, 0xFFD2C6B6, 0xFFF2A65A, 0xFFFFB4A0,
            0xE0101828, 0x4DF2A65A, 0xFF141C30, 0xFF3A2E24, 0xFFFFF6EA, 0xFFE6D8C4, 0xF2141C30, 0xFFF2A65A);
    /** شفق: violet to teal, white glass, the focus a solid white */
    public static final Look DAWN_DARK = new Look(false, 0xFF1E1536, 0x1E1536, 0.80f, 0xFFFFFFFF, 0xFFE2DCF0, 0xFFB7A6FF, 0xFFFFB4A0,
            0xD92A2050, 0x33FFFFFF, 0xFF2A2050, 0xFFFFFFFF, 0xFF241A3E, 0xFF4A4066, 0xF22A2050);
    /** بسيط: black, nothing but text and a line, the focus a thin white ring */
    public static final Look MINIMAL_DARK = new Look(false, 0xFF000000, 0x000000, 0.55f, 0xFFFFFFFF, 0xFFE6E6E6, 0xFFFFFFFF, 0xFFFFB4A0,
            0x66000000, 0x1FFFFFFF, 0xFF121212, 0xFF2C2C2C, 0xFFFFFFFF, 0xFFE0E0E0, 0xCC000000, 0xFFFFFFFF);

    /** the looks «المظهر ← الشكل» offers, in its order; the first is the default */
    public static final String[] LOOKS = {"glass", "graphite", "navy", "clean", "sand", "cinema", "horizon", "dawn", "minimal"};
    public static final String[] LOOK_NAMES = {"زجاجي", "فحمي", "كحلي", "نظيف", "رملي", "سينمائي", "أفق", "شفق", "بسيط"};

    /** A look's key as kept; anything else (an older app, nothing set) is the glass look. */
    public static String look(String raw) {
        for (String k : LOOKS) if (k.equals(raw)) return k;
        return LOOKS[0];
    }

    // ---------------------------------------------------------------- 4.3: the owner's own touches on a look (design/43: «اللون والتحكم»)
    // One string, "accent=teal;bar=70;dim=30;focus=frame", the same in both apps (the screensaver keeps it, the launcher reads it from the provider); empty = the look as it is.

    /** the eight accent colours: key, Arabic name, colour */
    public static final String[][] ACCENTS = {{"amber", "كهرماني", "#F0A64A"}, {"gold", "ذهبي", "#E0BA74"}, {"green", "أخضر", "#54C08A"}, {"teal", "فيروزي", "#2FB5A3"},
            {"sky", "سماوي", "#5AA9F0"}, {"violet", "بنفسجي", "#9B8CF5"}, {"rose", "وردي", "#F07A9A"}, {"coral", "مرجاني", "#F2705A"}};
    /** the focus: solid (as every look had it), a frame round the tile, or a glow */
    public static final String[] FOCUS_STYLES = {"solid", "frame", "glow"};

    private static volatile String tweakAccent = "";
    private static volatile int tweakBar = 100, tweakDim = 0;
    private static volatile String tweakFocus = "solid";
    private static volatile String tweakGlow = "off";   // «توهّج لون التطبيق»: off (default) | light | on
    private static volatile int tweakGlass = -1;   // R-1420 «زجاج البطاقات»: LiquidGlass's level, -1: each look's own glass
    private static volatile boolean tweakClear;   // «نص أوضح»: the grey words and numbers take the look's full text colour

    // ---------------------------------------------------------------- 4.3 «توحيد المظهر» (design/43 sync-*): ONE material for the home's three surfaces
    // The upper quick buttons (PillBar), the cards (HomeCard, the page's #hpanel) and the apps bar (the tray's band) take their fill, line, corners, shadow, ink, accent and focus
    // from material() and nowhere else. On (the default): the three are the look's own panel, as thin as «شفافية الشريط», in the dark and in the light. Off: each has its own
    // strength and fill, and with nothing chosen each is what it was before the switch (FILL_BEFORE).

    /** the three surfaces, in the order of their rows under «توحيد المظهر» */
    public static final int QUICK = 0, CARDS = 1, BAR = 2;
    public static final String[] SURFACES = {"quick", "cards", "tray"};
    public static final String[] SURFACE_NAMES = {"الأزرار العلوية", "البطاقات", "شريط التطبيقات"};
    /** a surface's fill while the switch is off: the look's own panel, the white glass, or charcoal */
    public static final String[] FILLS = {"look", "glass", "graphite"};
    public static final String[] FILL_NAMES = {"لون الشكل", "زجاجي", "فحمي"};
    /** what each surface wore before the switch: the buttons the look's panel, the cards and the apps bar the white glass */
    static final String[] FILL_BEFORE = {"look", "glass", "glass"};
    /** the white glass: 14 % white with a 28 % line over a photo (a dark look), 72 % with an 85 % line on a light one; under the cards' own light words in the light, a neutral dark glass */
    public static final int GLASS_FILL_DARK = 0x24FFFFFF, GLASS_LINE_DARK = 0x47FFFFFF, GLASS_FILL_LIGHT = 0xB8FFFFFF, GLASS_LINE_LIGHT = 0xD9FFFFFF;
    static final int CARD_FILL_UNDER_LIGHT_WORDS = 0xA014161A, CARD_LINE_UNDER_LIGHT_WORDS = 0x33FFFFFF;
    /** the corners, in px of the 1080p screen: 24 round a surface, 16 round what stands in it (a tile, a button, a row) */
    public static final int RADIUS_OUTER = 24, RADIUS_INNER = 16;
    /** the shadow: none, on all three. A drop shadow under translucent glass shows as a dark patch (step 52), and a shadow layer is work on every frame of the tray's scroll */
    public static final int SHADOW = 0;

    private static volatile boolean tweakSync = true;
    private static volatile int[] surfPct = {100, 100, 100};
    private static volatile String[] surfFill = FILL_BEFORE.clone();

    /** One surface's material (ARGB): everything the three surfaces draw themselves with. */
    public static final class Material {
        public final boolean light;       // its ink is dark (a light fill)
        public final boolean ownInk;      // the surface takes text, sub and accent from here (the switch on); off, the cards keep the page's own words
        public final int fill, line;
        public final int text, sub, accent;
        public final int focus, onFocus;  // the focused piece: its fill and the ink on it
        public final int ring;            // the line round the focused piece, in the focus style (0: none)
        public final int ringWidth;       // px at 1080p
        public final int radius = RADIUS_OUTER, inner = RADIUS_INNER, shadow = SHADOW;
        public final String focusStyle;

        Material(boolean light, boolean ownInk, int fill, int line, Look l, String focusStyle) {
            this.light = light; this.ownInk = ownInk; this.fill = fill; this.line = line; this.text = l.text; this.sub = l.sub; this.accent = l.accent;
            this.focus = l.focus; this.onFocus = l.onFocus; this.focusStyle = focusStyle;
            // «شكل التركيز», as GlassPaint.focused and Pill draw it: frame a thick accent line, glow a soft wide one, solid the look's own ring
            if ("frame".equals(focusStyle)) { ring = l.accent; ringWidth = 4; }
            else if ("glow".equals(focusStyle)) { ring = (l.accent & 0x00FFFFFF) | 0x80000000; ringWidth = 6; }
            else { ring = l.ring != 0 ? l.ring : 0xFF000000 | l.focus; ringWidth = 3; }
        }
    }

    /** «توحيد المظهر» is on (the default; an older screensaver says nothing: on) */
    public static boolean sync() { return tweakSync; }
    /** a surface's own strength (30..100) and fill while the switch is off */
    public static int surfacePercent(int surface) { return surfPct[surface]; }
    public static String surfaceFill(int surface) { return surfFill[surface]; }

    /** The material of one surface (QUICK, CARDS, BAR) in this look, with the owner's touches. */
    public static Material material(String look, boolean light, int surface) { return material(of(look, light), look, surface); }

    /** The same from the look's colours already in hand ({@code l} is of(look, light)). */
    public static Material material(Look l, String look, int surface) { return material(l, look, surface, tweakSync); }

    /** The same as the switch would make it ({@code sync}): «المظهر» shows both before one is chosen. */
    public static Material material(Look l, String look, int surface, boolean sync) {
        if (surface == CARDS && cardGlass() >= 0) return new Material(false, true, CARD_BLOCKS[cardGlass()], 0, onGlass(of(look, false)), tweakFocus);   // R-1420: the level is the cards' own: no slider, no switch and no light look changes it, and no line is drawn
        if (sync) return new Material(l.light, true, scaled(l.panel, tweakBar), l.line, l, tweakFocus);
        int pct = surfPct[surface];
        String kind = surfFill[surface];
        boolean lightWords = surface == CARDS;   // off, the cards keep the page's own light words: their fill is always a dark one
        boolean lightFill = l.light && !lightWords;
        int fill, line;
        if ("graphite".equals(kind)) { Look g = lightFill ? GRAPHITE_LIGHT : GRAPHITE_DARK; fill = g.panel; line = g.line; }
        else if ("glass".equals(kind)) {
            if (l.light && lightWords) { fill = CARD_FILL_UNDER_LIGHT_WORDS; line = CARD_LINE_UNDER_LIGHT_WORDS; }
            else { fill = lightFill ? GLASS_FILL_LIGHT : GLASS_FILL_DARK; line = lightFill ? GLASS_LINE_LIGHT : GLASS_LINE_DARK; }
        } else { Look own = lightWords && l.light ? of(look, false) : l; fill = own.panel; line = own.line; }
        return new Material(lightFill, false, scaled(fill, pct), scaled(line, pct), l, tweakFocus);
    }

    /** «زجاج البطاقات»: its words as kept; "" (or anything else): each look's own glass. And its plain block on a weak TV, or before there is a photo: lighter with the level, white reads on each over a white photo too */
    public static final String[] CARD_GLASS = {"dark", "clear", "liquid"};
    static final int[] CARD_BLOCKS = {0xE61E1D21, 0xD92A2B35, 0xCC2C2F3D};
    /** the level of a kept word, -1 for none */
    public static int cardGlass(String key) {
        for (int i = 0; i < CARD_GLASS.length; i++) if (CARD_GLASS[i].equals(key)) return i;
        return -1;
    }
    /** R-1420 the cards' glass the person chose (LiquidGlass.DARK, CLEAR, LIQUID), -1 for none: each look's own */
    public static int cardGlass() { return previewGlass > -2 ? previewGlass : tweakGlass; }
    private static volatile int previewGlass = -2;
    /** the level under the focus in «المظهر على الرئيسية», shown and never kept; null: what is kept */
    static void previewGlass(String key) { previewGlass = key == null ? -2 : cardGlass(key); }
    /** the cards' words are dark ones: a light look, and no glass of the person's own (its words are white in every look) */
    public static boolean cardsLight(boolean light) { return light && cardGlass() < 0; }
    /** the second words on that glass */
    public static final int GLASS_SUB = 0xE6FFFFFF;
    /** the brightest the glass is under words (LiquidGlass.MOST), as a grey */
    static final int GLASS_MOST = 0xFF606060;

    /** a dark look's colours for words on the glass: white, and an accent that reads on its brightest */
    private static Look onGlass(Look l) {
        int a = l.accent;
        for (int i = 0; i < 20 && contrast(a, GLASS_MOST) < MIN_CONTRAST; i++) a = over(0x26FFFFFF, a);
        return new Look(false, l.base, l.scrim, l.scrimMin, 0xFFFFFFFF, tweakClear ? 0xFFFFFFFF : GLASS_SUB, a, l.warn, l.panel, 0, l.dialog, l.focus, l.onFocus, l.onFocusSub, l.hint, l.ring);
    }

    /** everything material() reads, as one word: a change of it repaints the home */
    public static String materialKey() {
        return (cardGlass() < 0 ? "" : "cards" + cardGlass() + "|") + (tweakClear ? "clear|" : "") + ("off".equals(tweakGlow) ? "" : "glow" + tweakGlow + "|") + (tweakSync ? "sync" : surfPct[0] + surfFill[0] + surfPct[1] + surfFill[1] + surfPct[2] + surfFill[2]);
    }

    /** an ARGB colour with its alpha at this percent of what it was */
    public static int scaled(int argb, int percent) { return (Math.round((argb >>> 24) * percent / 100f) << 24) | (argb & 0x00FFFFFF); }

    /** a colour as the page reads it: rgba(r,g,b,a) with three decimals */
    public static String rgba(int argb) {
        int a = Math.round((argb >>> 24) * 1000 / 255f);
        return "rgba(" + ((argb >> 16) & 255) + "," + ((argb >> 8) & 255) + "," + (argb & 255) + "," + (a >= 1000 ? "1" : a == 0 ? "0" : "0." + String.format(java.util.Locale.US, "%03d", a)) + ")";
    }

    /** Set from the settings string; anything unknown is left out (the look as it is). */
    public static void setTweaks(String s) {
        String accent = "", focus = "solid";
        int bar = 100, dim = 0, glass = -1;
        boolean sync = true, clear = false;
        String glow = "off";
        int[] pct = {-1, -1, -1};
        String[] fills = FILL_BEFORE.clone();
        if (s != null) for (String kv : s.split(";")) {
            int e = kv.indexOf('=');
            if (e < 1) continue;
            String k = kv.substring(0, e), v = kv.substring(e + 1);
            try {
                if ("accent".equals(k)) { for (String[] a : ACCENTS) if (a[0].equals(v)) accent = v; }
                else if ("bar".equals(k)) bar = Math.max(30, Math.min(100, Integer.parseInt(v)));
                else if ("dim".equals(k)) dim = Math.max(0, Math.min(90, Integer.parseInt(v)));
                else if ("focus".equals(k)) { for (String f : FOCUS_STYLES) if (f.equals(v)) focus = v; }
                else if ("sync".equals(k)) sync = !"off".equals(v);
                else if ("glass".equals(k)) glass = cardGlass(v);
                else if ("text".equals(k)) clear = "clear".equals(v);
                else if ("glow".equals(k)) glow = "on".equals(v) ? "on" : "light".equals(v) ? "light" : "off";
                else for (int i = 0; i < SURFACES.length; i++) if (SURFACES[i].equals(k)) {   // a surface's own: "quick=70:look" (the apps bar is "tray": "bar" is «شفافية الشريط» above)
                    int c = v.indexOf(':');
                    if (c < 0) continue;
                    pct[i] = Math.max(30, Math.min(100, Integer.parseInt(v.substring(0, c))));
                    for (String f : FILLS) if (f.equals(v.substring(c + 1))) fills[i] = f;
                }
            } catch (NumberFormatException ignored) { }
        }
        for (int i = 0; i < pct.length; i++) if (pct[i] < 0) pct[i] = bar;   // a surface never set on its own keeps «شفافية الشريط»
        tweakAccent = accent; tweakBar = bar; tweakDim = dim; tweakFocus = focus;
        surfPct = pct; surfFill = fills; tweakSync = sync; tweakClear = clear; tweakGlow = glow; tweakGlass = glass;
    }

    /** the tray's and the cards' fill strength, 30..100 percent (100: as the look has it) */
    public static int barPercent() { return tweakBar; }
    /** extra dimming of the wallpaper, 0..90 percent (0: as it is) */
    public static int dimPercent() { return tweakDim; }
    public static String focusStyle() { return tweakFocus; }
    /** «نص أوضح» is on: the secondary words (the date, the hints, the lines under a title) are drawn in the look's text colour, white in a dark look and the ink in a light one */
    public static boolean clearText() { return tweakClear; }
    /** «توهّج لون التطبيق» behind the focused app on the home: "off" (the default), "light" (a third of the strength) or "on" */
    public static String glowMode() { return tweakGlow; }

    /** the look with its secondary text as clear as its main text (and the secondary text on a focused tile as clear as the focused one's); nothing else changes */
    private static Look clearer(Look l) {
        if (!tweakClear) return l;
        return new Look(l.light, l.base, l.scrim, l.scrimMin, l.text, l.text, l.accent, l.warn, l.panel, l.line, l.dialog, l.focus, l.onFocus, l.onFocus, l.hint, l.ring);
    }

    private static int accentColor(String key) {
        for (String[] a : ACCENTS) if (a[0].equals(key)) return 0xFF000000 | Integer.parseInt(a[2].substring(1), 16);
        return 0;
    }

    /** the look with the chosen accent: its accent colour, and where the focus was the solid accent (graphite, navy, clean) that too; light looks get a darker one that still reads */
    private static Look tinted(Look l) {
        int a = accentColor(tweakAccent);
        if (a == 0) return l;
        int text = a;
        if (l.light) for (int i = 0; i < 12 && contrast(text, over(l.dialog, l.base)) < MIN_CONTRAST; i++) text = darker(text);
        boolean solid = l.focus == l.accent;
        int focus = solid ? a : l.focus;
        int onFocus = solid ? (contrast(0xFF14161A, a) >= contrast(0xFFFFFFFF, a) ? 0xFF14161A : 0xFFFFFFFF) : l.onFocus;   // the ink that reads better on this accent
        int onSub = solid ? onFocus : l.onFocusSub;
        int ring = l.ring == l.accent && l.ring != 0 ? a : l.ring;
        return new Look(l.light, l.base, l.scrim, l.scrimMin, l.text, l.sub, text, l.warn, l.panel, l.line, l.dialog, focus, onFocus, onSub, l.hint, ring);
    }

    private static int darker(int c) {
        return 0xFF000000 | (((c >> 16) & 255) * 85 / 100) << 16 | (((c >> 8) & 255) * 85 / 100) << 8 | ((c & 255) * 85 / 100);
    }

    /** The colours of a look in the dark or the light. */
    public static Look of(String look, boolean light) { return clearer(tinted(plain(look, light))); }

    private static Look plain(String look, boolean light) {
        switch (look(look)) {
            case "graphite": return light ? GRAPHITE_LIGHT : GRAPHITE_DARK;
            case "navy": return light ? NAVY_LIGHT : NAVY_DARK;
            case "clean": return light ? CLEAN_LIGHT : GRAPHITE_DARK;
            case "sand": return light ? SAND_LIGHT : SAND_DARK;
            case "cinema": return light ? LIGHT : CINEMA_DARK;
            case "horizon": return light ? LIGHT : HORIZON_DARK;
            case "dawn": return light ? LIGHT : DAWN_DARK;
            case "minimal": return light ? LIGHT : MINIMAL_DARK;
            default: return light ? LIGHT : DARK;
        }
    }

    /** The veil's colour at this strength. */
    static int scrimColor(Look l, float alpha) {
        return (Math.round(Math.max(0f, Math.min(1f, alpha)) * 255) << 24) | (l.scrim & 0xFFFFFF);
    }

    // ---------------------------------------------------------------- the backdrop

    /** The photo (any size, ARGB) averaged down to W x H, each pixel the mean of its block. */
    static int[] downscale(int[] src, int sw, int sh) {
        int[] out = new int[W * H];
        for (int y = 0; y < H; y++) {
            int y0 = y * sh / H, y1 = Math.max(y0 + 1, (y + 1) * sh / H);
            for (int x = 0; x < W; x++) {
                int x0 = x * sw / W, x1 = Math.max(x0 + 1, (x + 1) * sw / W);
                long r = 0, g = 0, b = 0, n = 0;
                for (int yy = y0; yy < y1; yy++) for (int xx = x0; xx < x1; xx++) {
                    int p = src[yy * sw + xx];
                    r += (p >> 16) & 255; g += (p >> 8) & 255; b += p & 255; n++;
                }
                out[y * W + x] = 0xFF000000 | (int) (r / n) << 16 | (int) (g / n) << 8 | (int) (b / n);
            }
        }
        return out;
    }

    /** A box blur, PASSES times each way, in place; the edges repeat their last pixel. Small: W x H only. */
    static int[] blur(int[] px, int w, int h) { return blur(px, w, h, RADIUS); }

    static int[] blur(int[] px, int w, int h, int radius) {
        int[] tmp = new int[px.length];
        for (int pass = 0; pass < PASSES; pass++) {
            box(px, tmp, w, h, 1, w, radius);        // along the rows
            box(tmp, px, h, w, w, 1, radius);        // along the columns
        }
        return px;
    }

    /** one box along lines of {@code len} pixels, {@code step} apart, {@code lines} of them, {@code lineStep} apart */
    private static void box(int[] in, int[] out, int len, int lines, int step, int lineStep, int radius) {
        int span = 2 * radius + 1;
        for (int l = 0; l < lines; l++) {
            int start = l * lineStep;
            int r = 0, g = 0, b = 0;
            for (int i = -radius; i <= radius; i++) {
                int p = in[start + clamp(i, len) * step];
                r += (p >> 16) & 255; g += (p >> 8) & 255; b += p & 255;
            }
            for (int i = 0; i < len; i++) {
                out[start + i * step] = 0xFF000000 | (r / span) << 16 | (g / span) << 8 | (b / span);
                int add = in[start + clamp(i + radius + 1, len) * step], drop = in[start + clamp(i - radius, len) * step];
                r += ((add >> 16) & 255) - ((drop >> 16) & 255);
                g += ((add >> 8) & 255) - ((drop >> 8) & 255);
                b += (add & 255) - (drop & 255);
            }
        }
    }

    private static int clamp(int i, int len) { return i < 0 ? 0 : i >= len ? len - 1 : i; }

    // ---------------------------------------------------------------- reading

    /**
     * The lightest veil (from the look's least, up to 0.95) under which every text reads at MIN_CONTRAST over this backdrop, plus
     * MARGIN. Checked against two colours that bound every pixel: the brightest and the darkest of each channel (a pixel under the
     * veil and a panel is never lighter than the first nor darker than the second, so this holds for every pixel of the photo).
     */
    static float scrimAlpha(int[] px, Look l) {
        int[] b = bounds(px);
        return scrimAlpha(b[0], b[1], l);
    }

    /**
     * The two colours that bound every pixel of the backdrop, {brightest, darkest} channel by channel. Kept with the backdrop (two
     * numbers), so any look's veil is worked out from them when it is drawn (scrimAlpha(hi, lo, look)), not stored once per look.
     */
    static int[] bounds(int[] px) {
        int hi = 0xFF000000, lo = 0xFFFFFFFF;
        for (int p : px) {
            hi = 0xFF000000 | Math.max(hi & 0xFF0000, p & 0xFF0000) | Math.max(hi & 0xFF00, p & 0xFF00) | Math.max(hi & 0xFF, p & 0xFF);
            lo = 0xFF000000 | Math.min(lo & 0xFF0000, p & 0xFF0000) | Math.min(lo & 0xFF00, p & 0xFF00) | Math.min(lo & 0xFF, p & 0xFF);
        }
        return new int[] {hi, lo};
    }

    /** The lightest veil for a backdrop bounded by {@code hi} and {@code lo} (bounds), plus MARGIN; the strongest, 0.95, if none reads. */
    public static float scrimAlpha(int hi, int lo, Look l) {
        for (int step = Math.round(l.scrimMin * 100); step <= 95; step++) {
            float a = step / 100f;
            if (worst(l, a, hi, lo) >= MIN_CONTRAST) return Math.min(0.95f, a + MARGIN);
        }
        return 0.95f;
    }

    /**
     * The lowest contrast of any text of the look over every pixel between {@code lo} and {@code hi} (channel by channel) under a veil of
     * this strength: the page, a panel, a dialog, the hint, the focused tile. Each background is laid over both bounds; a text whose
     * lightness falls between the two (a pixel in between could match it) counts as 1.
     */
    static double worst(Look l, float alpha, int hi, int lo) {
        double w = Double.MAX_VALUE;
        for (int[] bgs : backgrounds(l, alpha, hi, lo)) {
            int[] texts = bgs[2] == 1 ? new int[] {l.onFocus, l.onFocusSub} : new int[] {l.text, l.sub, l.accent, l.warn};
            for (int t : texts) w = Math.min(w, between(t, bgs[0], bgs[1]));
        }
        return w;
    }

    /** One pixel's worst. */
    static double worst(Look l, float alpha, int pixel) { return worst(l, alpha, pixel, pixel); }

    /** each background as {over hi, over lo, 1 for the focused tile} */
    private static int[][] backgrounds(Look l, float alpha, int hi, int lo) {
        int s = scrimColor(l, alpha);
        int pageHi = over(s, hi), pageLo = over(s, lo);
        int tile = lit(l.panel, l.line);   // as GlassPaint draws it
        int panelHi = over(tile, pageHi), panelLo = over(tile, pageLo);
        int dialogHi = over(l.dialog, pageHi), dialogLo = over(l.dialog, pageLo);
        return new int[][] {
            {pageHi, pageLo, 0}, {panelHi, panelLo, 0}, {dialogHi, dialogLo, 0}, {over(l.hint, pageHi), over(l.hint, pageLo), 0},
            {over(tile, dialogHi), over(tile, dialogLo), 0},   // a tile on a dialog (the Control Center's)
            {over(l.focus, panelHi), over(l.focus, panelLo), 1}, {over(l.focus, dialogHi), over(l.focus, dialogLo), 1},
            {over(l.focus, over(tile, dialogHi)), over(l.focus, over(tile, dialogLo)), 1},
        };
    }

    /** The contrast of a text over every background from {@code a} to {@code b}: 1 when the text's own lightness is between them. */
    private static double between(int text, int a, int b) {
        double lt = luminance(text), la = luminance(a), lb = luminance(b);
        if ((lt - la) * (lt - lb) < 0) return 1;
        return Math.min(contrast(text, a), contrast(text, b));
    }

    /** The solid page with no photo: its texts read too. */
    static double worstSolid(Look l) {
        return worst(l, 0f, l.base);
    }

    /** A colour laid over another (both ARGB; the result is opaque when the one under it is). */
    public static int over(int top, int under) {
        float a = (top >>> 24) / 255f;
        int r = Math.round(((top >> 16) & 255) * a + ((under >> 16) & 255) * (1 - a));
        int g = Math.round(((top >> 8) & 255) * a + ((under >> 8) & 255) * (1 - a));
        int b = Math.round((top & 255) * a + (under & 255) * (1 - a));
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    /** The WCAG contrast ratio of two opaque colours (1 to 21). */
    static double contrast(int a, int b) {
        double la = luminance(a), lb = luminance(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }

    private static double luminance(int c) {
        double r = lin(((c >> 16) & 255) / 255.0), g = lin(((c >> 8) & 255) / 255.0), b = lin((c & 255) / 255.0);
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }

    private static double lin(double v) { return v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4); }
}
