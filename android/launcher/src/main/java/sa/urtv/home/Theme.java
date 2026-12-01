package sa.urtv.home;

/**
 * The theme family (the owner, 1 Dec 2026: «the interface theme always the same across all of our apps, light mode always unless it's switched; all
 * install pages the same theme and the same box size»): the one token set of docs/design/THEME.md, as plain numbers. Light is the default of every
 * app; dark only when the person switches it, and the switch is kept per app. The colours are GlassStyle.LIGHT and GlassStyle.DARK (the home's glass
 * look) and the sizes Compact's; tests/theme_family_test.py holds the three together. No Android in here: the rescue app copies this file
 * (android/rescue/build.gradle), as it does Box and Compact.
 */
public final class Theme {
    private Theme() { }

    /** the default of every app and page: light */
    public static final boolean DEFAULT_LIGHT = true;

    /** The colours of one side (ARGB). box: the box's face, opaque (the dialog glass over the page); button: a button at rest; line: its hairline. */
    public static final class Colors {
        public final boolean light;
        public final int page, box, line, text, sub, accent, warn, button, focus, onFocus;
        Colors(boolean light, int page, int box, int line, int text, int sub, int accent, int warn, int button, int focus, int onFocus) {
            this.light = light; this.page = page; this.box = box; this.line = line; this.text = text; this.sub = sub; this.accent = accent; this.warn = warn;
            this.button = button; this.focus = focus; this.onFocus = onFocus;
        }
    }

    /** frosted white glass, dark ink (GlassStyle.LIGHT): page #ECEDEF, box = #D9FFFFFF over the page, focus solid ink with white words */
    public static final Colors LIGHT = new Colors(true, 0xFFECEDEF, 0xFFFCFCFD, 0x1F14161A, 0xFF14161A, 0xFF3A3E46, 0xFF14161A, 0xFF8E2A10,
            0x9EFFFFFF, 0xF214161A, 0xFFFFFFFF);
    /** smoked glass, white words (GlassStyle.DARK): page #17181B, box = #B318191D over the page, focus solid white with dark ink */
    public static final Colors DARK = new Colors(false, 0xFF17181B, 0xFF18191C, 0x24FFFFFF, 0xFFFFFFFF, 0xFFDADCE0, 0xFFFFFFFF, 0xFFFFC2B3,
            0x6B14161A, 0xF2FFFFFF, 0xFF14161A);

    public static Colors of(boolean light) { return light ? LIGHT : DARK; }

    /** corners in dp: the box, a button or row inside it */
    public static final int RADIUS_BOX_DP = 22, RADIUS_BUTTON_DP = 14;
    /** corners in px of the 1080p home (GlassStyle.RADIUS_OUTER / RADIUS_INNER): a surface, what stands in it */
    public static final int RADIUS_SURFACE_PX = 24, RADIUS_TILE_PX = 16;
    /** the focus: the solid fill (focus, onFocus ink); a ring when one is drawn is 3 px of the 1080p screen */
    public static final int FOCUS_RING_PX = 3;
    /** the spacing steps in dp */
    public static final int SPACE_S_DP = 8, SPACE_M_DP = 16, SPACE_L_DP = 24;
}
