package sa.urtv.home;

/**
 * The theme family (the owner, 1 Dec 2026: «the interface theme always the same across all of our apps; all install pages the same theme and the same
 * box size», then «dark by default, a soft dark, not too dark; light only when switched»): the one token set of docs/design/THEME.md, as plain numbers.
 * The soft dark is the default of every app; light only when the person switches it, and the switch is kept per app. The colours are GlassStyle.LIGHT and GlassStyle.DARK (the home's glass
 * look) and the sizes Compact's; tests/theme_family_test.py holds the three together. No Android in here: the rescue app copies this file
 * (android/rescue/build.gradle), as it does Box and Compact.
 */
public final class Theme {
    private Theme() { }

    /** the default of every app and page: the soft dark (light only by the person's switch) */
    public static final boolean DEFAULT_LIGHT = false;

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
    /** the soft dark, the default (GlassStyle.DARK): slate page #1E2126, box = #D9262A30 over the page, soft white words, focus solid soft white with slate ink */
    public static final Colors DARK = new Colors(false, 0xFF1E2126, 0xFF25292F, 0x29FFFFFF, 0xFFEEF0F2, 0xFFC4C9D0, 0xFFEEF0F2, 0xFFFFC2B3,
            0x8C2A2E35, 0xF2EEF0F2, 0xFF1E2126);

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
