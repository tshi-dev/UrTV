package sa.urtv.screensaver;

import android.content.Context;

/**
 * 4.4 beta 2 «شكل شاشة الإعدادات: tvOS» (the owner approved docs/mockups/settings-style/, a2145c5c): the settings in the manner of tvOS Launcher
 * (Apache-2.0; named «tvOS» in the app, THIRD_PARTY_NOTICES.md). The 4.3.2 screen's logic (a first screen of sections, Back up a screen, the
 * same rows, search and actions); drawn as one list of rows, the focused one white with dark words and a little bigger, and a live preview
 * beside it (TvosHub, docs/design/LAYOUT.md §11), over the home's blurred picture and the veil of CouchStyle. A weak TV («الوضع الخفيف», Motion.lite) gets the light
 * version by itself: the photo blurred once as always, flat fills, no shadow and no growth. Colours and numbers only; SettingsActivity builds
 * the views with them.
 */
final class TvosStyle {
    /** the weak-TV version: flat, nothing grows */
    final boolean light;

    TvosStyle(Context c) { light = Motion.lite(c); }

    /** the focused row's growth (none on a weak TV) */
    static final float GROW = 1.035f;

    float grow() { return light ? 1f : GROW; }

    /**
     * The look's colours in the tvOS manner, over the person's look (its warn colour and the page's base kept): white words, glass rows (a
     * white of 8 %, its edge 16 %), a white focused row with dark words. Always on the dark glass: the white focus needs it.
     */
    GlassStyle.Look look(GlassStyle.Look base) {
        if (base.light) return base;   // THEME.md's light tokens: the glass look's own light side
        return new GlassStyle.Look(false, base.base, 0x0A0C10, light ? 0.45f : 0.30f, 0xFFFFFFFF, 0xA6FFFFFF, 0xFFFFFFFF, base.warn,
                light ? 0x1AFFFFFF : 0x14FFFFFF, 0x29FFFFFF, 0xF01C1E22, 0xFFFFFFFF, 0xFF111111, 0x8C000000, 0xCC14161A);
    }
}
