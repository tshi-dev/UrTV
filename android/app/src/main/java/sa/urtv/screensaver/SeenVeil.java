package sa.urtv.screensaver;

/**
 * R-950 how strong the veil over the home's photo is behind our pages, so that the photo is seen and every word is read (GlassSource, in both apps: this file is the same in both, only the package
 * line differs). Plain numbers: tests/SeenVeilRun.java measures them over the photos we ship, a white one and a black one.
 */
final class SeenVeil {
    private SeenVeil() { }

    /** behind the one box, which has a solid face of its own: every word stands in it */
    static final float BOX = 0.45f;
    /** words on the photo itself: never lighter, or a dark photo makes the soft dark black (R-528); never stronger */
    static final float LEAST = 0.75f, MOST = 0.92f;

    /** a row at rest on such a page */
    static int row(GlassStyle.Look l) { return l.light ? 0x1414161A : 0x16FFFFFF; }

    /** words on the photo itself: the lightest veil under which each of them, on the page, on a row and on a panel, reads over the brightest and the darkest of this photo */
    static float least(GlassStyle.Look l, int hi, int lo) {
        int[] fills = {0, l.panel, row(l)}, inks = {l.text, l.sub};
        for (int step = Math.round(LEAST * 100); step < 90; step++) {
            int veil = GlassStyle.scrimColor(l, step / 100f);
            boolean reads = true;
            for (int px : new int[] {hi, lo}) for (int f : fills) for (int ink : inks) reads &= GlassStyle.contrast(ink, GlassStyle.over(f, GlassStyle.over(veil, px))) >= GlassStyle.MIN_CONTRAST;
            if (reads) return step / 100f + 0.02f;   // the TV scales the picture a little otherwise
        }
        return MOST;
    }
}
