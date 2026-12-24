package sa.urtv.screensaver;

/**
 * The settings' lists with «حفظ» («الدوريات كاملة», «الفرق المتابعة», «التصنيفات», «اللغات», «رياضات أخرى», «الأسواق», «مسلسلات مختارة»):
 * on a TV a long list is taller than the screen, and its buttons were below it, out of reach of the remote (a user's report: no way to
 * save «الدوريات كاملة»). The list gets a height that leaves room for the title and the buttons, DOWN on its last row goes to «حفظ», and
 * Back saves too (SettingsActivity.Dlg.multi). Plain Java: tests/DialogFitRun.java runs it.
 */
final class DialogFit {
    private DialogFit() { }

    /** dp the dialog needs besides its list (WideBox: the title and the buttons stand beside it): the box's own padding and its margin on the screen */
    static final int RESERVED_DP = 130;
    /** the list never takes more than this share of the screen's height */
    static final float MAX_SHARE = 0.75f;
    /** dp: the least height a list keeps, about two rows, even on the smallest screen */
    static final int MIN_DP = 96;

    /** The most the list may take on a screen this tall (pixels; density = pixels per dp). */
    static int maxHeight(int screenH, float density) {
        if (density <= 0) density = 1;
        int byShare = Math.round(screenH * MAX_SHARE), byRoom = screenH - Math.round(RESERVED_DP * density);
        return Math.max(Math.round(MIN_DP * density), Math.min(byShare, byRoom));
    }

    /** The list's height: -2 (as tall as its rows) when they fit, else the most it may take (and it scrolls). content = its rows' height. */
    static int listHeight(int content, int screenH, float density) {
        int max = maxHeight(screenH, density);
        return content <= max ? -2 : max;
    }

    /** the box: as wide as a TV's safe area (90 % of 960 dp), never wider than this screen's own, at least 80 % of a screen of small words; and never taller than 90 % of the screen */
    static final int BOX_W_DP = 864;
    static int width(int screenW, float density) { return Math.min(Math.max(Math.round(BOX_W_DP * (density <= 0 ? 1 : density)), Math.round(screenW * 0.8f)), screenW - 2 * Math.round(screenW * 0.05f)); }
    /** a page's column: up to `most`, with `air` left free; on a screen of small words at least 80 % of it (R-753) */
    static int wide(int screenW, int air, int most) { return Math.min(screenW - air, Math.max(most, Math.round(screenW * 0.8f))); }
    static int boxHeight(int screenH) { return screenH - 2 * Math.round(screenH * 0.05f); }

    /** sp of the big first line (the home's Compact.HERO_SP and TITLE_SP): large for a name or a short question, smaller for a whole sentence */
    static int titleSp(int letters) { return letters <= 26 ? 30 : 22; }

    /** a title that is more than one sentence: {its first sentence, the rest}; {the title, null} when it is one */
    static String[] split(String title) {
        int dot = title.indexOf(". "), line = title.indexOf('\n'), at = dot < 0 ? line : line < 0 ? dot : Math.min(dot, line);
        if (at <= 0) return new String[] {title, null};
        String rest = title.substring(at + 1).trim();
        return rest.isEmpty() ? new String[] {title, null} : new String[] {title.substring(0, at), rest};
    }

    /** DOWN from this row goes to «حفظ»: the last row of a list that has rows (anything else is the list's own move) */
    static boolean downToSave(int selected, int count) {
        return count > 0 && selected == count - 1;
    }
}
