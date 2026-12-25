package sa.urtv.home;

/** For tests/icons_note_test.py: IconsNote's rule. One line per check: name TAB ok|FAIL. */
public final class IconsNoteRun {
    static void check(String name, boolean ok) { System.out.println(name + "\t" + (ok ? "ok" : "FAIL")); }

    public static void main(String[] a) {
        check("«أيقونات» with apps left out of the row, the home in front, never said: it is said", IconsNote.due(false, true, false, 7));
        check("said once only", !IconsNote.due(true, true, false, 7));
        check("not while the home is behind another screen (it waits for the next build)", !IconsNote.due(false, false, false, 7));
        check("the other ways show the grid: nothing to say", !IconsNote.due(false, true, true, 7));
        check("every app is a favourite: nothing to say", !IconsNote.due(false, true, false, 0));
        System.exit(0);
    }
}
