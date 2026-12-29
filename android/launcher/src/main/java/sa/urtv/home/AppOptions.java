package sa.urtv.home;

import android.app.Activity;
import android.graphics.Typeface;
import android.view.View;
import android.widget.PopupWindow;

import java.util.ArrayList;
import java.util.List;

/**
 * The app's options (docs/UX-REVIEW.md, the owner's v5): a small box over the app with no title. Rows one under another, «انقل», «أخفِ», «اقفل»…, and
 * under them two equal buttons: ★ (filled: a favourite, OK takes it out; not filled: OK adds it) and ⓘ (the app's details), the ★ at the start.
 * Its sizes, its place and its drawing are MenuBox's, the same for every small menu of the home (R-1560).
 * Opened by «⋮ خيارات» at the end of the favourites and by a long OK on the app (a shortcut to the same box); the colours are the look's.
 */
final class AppOptions {
    private AppOptions() {}

    /** the words: the rows, and the two icon buttons' names for a screen reader */
    static final String MOVE = S.n("انقل"), HIDE = S.n("أخفِ"), LOCK = S.n("اقفل"), UNLOCK = S.n("افتح القفل"),
            ADD_FAV = S.n("أضف للمفضلة"), REMOVE_FAV = S.n("شيله من المفضلة"), INFO = S.n("تفاصيل التطبيق"),
            START = S.n("يفتح مع التلفزيون"), NO_START = S.n("لا يفتح مع التلفزيون"),
            UNINSTALL = S.n("إلغاء التثبيت"), STORE = S.n("صفحته في المتجر"), ICON_ROW = S.n("الاسم والأيقونة"), ALL_APPS = S.n("كل التطبيقات");

    /** What the box offers for this app, and what each does (null: the row is not there; kids mode moves and hides nothing). */
    static final class Spec {
        Runnable move, hide, lock, favourite, info;   // lock, info null: not offered («الألعاب»)
        Runnable uninstall;   // null: not offered (a system app, or ours)
        Runnable store;       // null: not offered (no Play Store on this TV)
        Runnable allApps;     // «الوضع البسيط»: «كل التطبيقات» in the place of «انقل» (null: not offered)
        Runnable icon;        // «الاسم والأيقونة»: every look (R-1086), never in kids mode (null: not offered)
        Runnable start;       // «يفتح على طول»: what is in the favourites, never in kids mode (null: not offered)
        boolean locked, favouriteNow, startNow;
        /** every choice there is, through {@code f} */
        void each(java.util.function.UnaryOperator<Runnable> f) {
            move = with(f, move); hide = with(f, hide); lock = with(f, lock); favourite = with(f, favourite); info = with(f, info); uninstall = with(f, uninstall);
            store = with(f, store); allApps = with(f, allApps); icon = with(f, icon); start = with(f, start);
        }
        private static Runnable with(java.util.function.UnaryOperator<Runnable> f, Runnable r) { return r == null ? null : f.apply(r); }
        String lockLabel;     // null: «اقفل» / «افتح القفل»; kids mode: «الرقابة الأبوية» (the way out, behind the PIN)
    }

    /** Shows the menu over {@code card} (its size as it shows while focused: {@code scale}) and gives the window: the caller closes it when the page goes. */
    static PopupWindow show(Activity a, View card, float scale, GlassStyle.Look l, Typeface medium, Spec s) {
        List<MenuBox.Line> rows = new ArrayList<>(), small = new ArrayList<>();
        if (s.allApps != null) rows.add(new MenuBox.Line(R.drawable.ic_apps, ALL_APPS, s.allApps));
        if (s.move != null) rows.add(new MenuBox.Line(R.drawable.ic_move, MOVE, s.move));
        if (s.hide != null) rows.add(new MenuBox.Line(R.drawable.ic_hide, HIDE, s.hide));
        if (s.lock != null) rows.add(new MenuBox.Line(R.drawable.ic_lock, s.lockLabel != null ? s.lockLabel : s.locked ? UNLOCK : LOCK, s.lock));
        if (s.start != null) rows.add(new MenuBox.Line(R.drawable.ic_power, s.startNow ? NO_START : START, s.start));
        if (s.icon != null) rows.add(new MenuBox.Line(R.drawable.ic_image, ICON_ROW, s.icon));
        if (s.store != null) rows.add(new MenuBox.Line(R.drawable.ic_store, STORE, s.store));
        if (s.uninstall != null) rows.add(new MenuBox.Line(R.drawable.ic_delete, UNINSTALL, s.uninstall));
        small.add(new MenuBox.Line(s.favouriteNow ? R.drawable.ic_star_filled : R.drawable.ic_star, s.favouriteNow ? REMOVE_FAV : ADD_FAV, s.favourite, s.favouriteNow));
        if (s.info != null) small.add(new MenuBox.Line(R.drawable.ic_info, INFO, s.info));   // null: not an app («الألعاب», a source): ★ alone, the whole row
        return MenuBox.show(a, card, scale, l, medium, rows, small, 0, false);
    }
}
