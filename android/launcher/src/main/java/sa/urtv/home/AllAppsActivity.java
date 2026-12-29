package sa.urtv.home;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 4.5 «زجاجي»: «كل التطبيقات» as a frosted-glass window over the home (docs/mockups/glass/glass-all-apps.png): its count, a search field (a
 * rectangle with small corners) beside its title and every app in seven columns, the focused one in a light frame. The list is the home's (Dock.catalogue,
 * kids mode's allowed apps only, the names the owner gave); every icon is read and drawn off the main thread. OK on an app gives it back to
 * the home, which opens it through its own tile (the family lock asks there, as for any app). OK held on it is its menu (R-1510). Back closes the window.
 */
public final class AllAppsActivity extends Activity {
    static final String PKG = "pkg", LOOK = "look", LIGHT = "light";
    private boolean light;
    static final int COLS = 7, GAP = 8;   // GAP: dp between two apps

    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final List<Item> all = new ArrayList<>(), shown = new ArrayList<>();
    private Adapter adapter;
    private TextView count;
    private GridView grid;
    private LinearLayout panel, head;
    private int nameLines = 1;   // two when a name of the list does not fit its column in one: the same for every app, so the rows are level
    private GlassStyle.Look look;
    private Typeface medium;
    private volatile boolean alive = true;

    static final class Item {
        String pkg, label, folded;
        ResolveInfo ri;
        volatile android.graphics.drawable.Drawable icon;
    }

    @Override protected void attachBaseContext(android.content.Context b) { super.attachBaseContext(S.box(b)); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        medium = font("Thmanyah-Medium");
        android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
        FrameLayout root = new FrameLayout(this);
        root.setLayoutDirection(Dir.layout());
        // the look and the light come from the home that opened this (no read of the screensaver's settings on the main thread); the page is the
        // home's photo, already blurred once (GlassSource), under its veil: the frost
        light = getIntent().getBooleanExtra(LIGHT, false);
        look = GlassStyle.of(GlassStyle.look(getIntent().getStringExtra(LOOK)), light);
        root.setBackgroundColor(look.base);   // the look's own colour at once; the photo when it was read on the worker
        final GlassStyle.Look pageLook = look;
        worker.execute(() -> {
            Bitmap photo = GlassSource.backdrop(this);
            float veil = GlassSource.scrim(this, pageLook);
            runOnUiThread(() -> { if (alive && photo != null) root.setBackground(GlassPaint.page(this, photo, pageLook, veil)); });
        });

        panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setLayoutDirection(Dir.layout());
        panel.setPadding(dp(28), dp(20), dp(28), 0);   // its foot: fit()
        GradientDrawable glass = new GradientDrawable();
        glass.setCornerRadius(dp(28));
        glass.setColor(light ? 0x99FFFFFF : 0x33FFFFFF);   // R-968: no line round it
        panel.setBackground(glass);
        root.addView(panel, new FrameLayout.LayoutParams(Box.width(this), -2, Gravity.CENTER));   // R-778: as wide as the other wide boxes, as low as what it shows (fit)

        head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = label(22, look.text);
        title.setText(S.t("كل التطبيقات"));
        count = label(15, look.sub);
        head.addView(title, new LinearLayout.LayoutParams(-2, -2));
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-2, -2);
        cp.setMarginStart(dp(12));
        head.addView(count, cp);

        EditText search = new EditText(this);
        search.setId(View.generateViewId());
        search.setSingleLine(true);
        search.setHint(S.t("ابحث عن تطبيق"));
        search.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        search.setTypeface(medium);
        search.setTextColor(ink(look.text));
        search.setHintTextColor(ink(look.sub));
        GlassPaint.cursor(search, look);
        search.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        search.setTextDirection(Dir.rtl() ? View.TEXT_DIRECTION_RTL : View.TEXT_DIRECTION_LTR);   // the app's language, not the TV's: beside the title the hint begins where the field does
        search.setPadding(dp(14), dp(8), dp(14), dp(8));
        search.setBackground(field());
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int c, int d) { }
            @Override public void onTextChanged(CharSequence s, int a, int c, int d) { }
            @Override public void afterTextChanged(Editable s) { filter(s.toString()); }
        });
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(0, -2, 1f);
        sp.setMarginStart(dp(32));
        head.addView(search, sp);   // on the title's own line: the room under it is the apps', and ▲ from the first row is the field
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(-1, -2);
        hp.bottomMargin = dp(10);
        panel.addView(head, hp);

        grid = new GridView(this);
        grid.setNumColumns(COLS);
        grid.setLayoutDirection(Dir.layout());
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        grid.setVerticalSpacing(dp(GAP));
        grid.setHorizontalSpacing(dp(GAP));
        grid.setNextFocusUpId(search.getId());
        grid.setSelector(new android.graphics.drawable.ColorDrawable(0));   // the item draws its own frame
        grid.setDrawSelectorOnTop(false);
        grid.setClipToPadding(false);
        grid.setPadding(dp(6), dp(6), dp(6), dp(6));
        grid.setVerticalScrollBarEnabled(false);
        grid.setVerticalFadingEdgeEnabled(false);   // 4.4 beta 4: no faded top row either
        adapter = new Adapter();
        grid.setAdapter(adapter);
        grid.setOnItemClickListener((p, v, pos, id) -> {
            if (pos < 0 || pos >= shown.size()) return;
            setResult(RESULT_OK, new Intent().putExtra(PKG, shown.get(pos).pkg));
            finish();
        });
        grid.setOnItemLongClickListener((p, v, pos, id) -> menu(v, pos));   // R-1510: held, an app shows its menu, here as on the home
        panel.addView(grid, new LinearLayout.LayoutParams(-1, 0));
        fit(Integer.MAX_VALUE);
        setContentView(root);
        // the keyboard only when the person goes to the search (the emulator: it opened with the window, and Back closed only it)
        getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        search.setFocusable(true);
        search.setFocusableInTouchMode(false);
        load();
    }

    private android.widget.PopupWindow options;

    private boolean menu(View cell, int pos) {
        if (cell == null || pos < 0 || pos >= shown.size()) return false;
        MainActivity.menuInWindow(this, cell, shown.get(pos).pkg);
        return true;
    }

    /** the app's menu (MainActivity.showAppMenuNow) over its place here */
    void options(View cell, AppOptions.Spec o) {
        if (!alive) return;
        if (options != null) options.dismiss();
        options = AppOptions.show(this, cell, 1f, look, medium, o);
    }

    @Override public boolean dispatchKeyEvent(android.view.KeyEvent e) {
        if (e.getKeyCode() == android.view.KeyEvent.KEYCODE_MENU && grid.hasFocus() && grid.getSelectedView() != null) {   // the Menu key on an app, as on the home: at its release
            if (e.getAction() == android.view.KeyEvent.ACTION_UP) menu(grid.getSelectedView(), grid.getSelectedItemPosition());
            return true;
        }
        return super.dispatchKeyEvent(e);
    }

    @Override protected void onPause() {
        if (options != null) { options.dismiss(); options = null; }
        super.onPause();
    }

    /** the apps of the list with their names, by name */
    private List<Item> items() {
        Map<String, String> given = AppNames.given(this);
        ParentalPolicy.State family = Parental.state(this);
        List<Item> got = new ArrayList<>();
        for (ResolveInfo ri : Dock.catalogue(this)) {
            if (!ParentalPolicy.visible(family, ri.activityInfo.packageName)) continue;
            Item it = new Item();
            it.pkg = ri.activityInfo.packageName;
            it.ri = ri;
            it.label = AppNames.label(this, ri, given);
            it.folded = it.label.toLowerCase(Locale.ROOT);
            if (given.containsKey(it.pkg)) it.folded += "\n" + AppNames.label(this, ri, java.util.Collections.emptyMap()).toLowerCase(Locale.ROOT);   // R-1123: found by the app's own name too
            got.add(it);
        }
        if (Dock.gamesHere(this)) {   // «الألعاب» (GamesTile): chosen here it opens through its own tile, as every app
            Item it = new Item();
            it.pkg = GamesTile.PKG;
            it.label = S.t("الألعاب");
            it.folded = it.label.toLowerCase(Locale.ROOT);
            got.add(it);
        }
        Collections.sort(got, (x, y) -> x.label.compareToIgnoreCase(y.label));
        return got;
    }

    /** R-773: how often and how soon the list is asked again after the TV's package manager failed (the home's own numbers, R-717) */
    private static final int TRIES = 10;
    private static final long AGAIN_MS = 3_000;
    private int tries;

    /**
     * The grid's height and the sheet's with it (R-778): whole rows, the next one looking in from under the sheet's edge while there are more than the screen holds (GridFit); all of
     * them, and the sheet as low as they are, when they fit. By every app there is, not by what the search leaves: the sheet stands still while the person types.
     */
    private void fit(int apps) {
        android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
        View cell = cell();
        cell.measure(View.MeasureSpec.makeMeasureSpec(cellWidth(), View.MeasureSpec.EXACTLY), View.MeasureSpec.UNSPECIFIED);
        head.measure(View.MeasureSpec.makeMeasureSpec(Box.width(this) - panel.getPaddingLeft() - panel.getPaddingRight(), View.MeasureSpec.EXACTLY), View.MeasureSpec.UNSPECIFIED);
        int room = dm.heightPixels - 2 * Math.round(dm.heightPixels * 0.05f) - panel.getPaddingTop() - head.getMeasuredHeight() - dp(10), rim = dp(6), foot = dp(14);
        int[] g = GridFit.sheet(room, cell.getMeasuredHeight(), dp(GAP), rim, foot, apps / COLS + (apps % COLS == 0 ? 0 : 1));
        grid.setPadding(rim, rim, rim, g[1]);
        ViewGroup.LayoutParams p = grid.getLayoutParams();
        if (p.height != g[0]) { p.height = g[0]; grid.setLayoutParams(p); }
    }

    private int cellWidth() { return (Box.width(this) - panel.getPaddingLeft() - panel.getPaddingRight() - 2 * dp(6) - (COLS - 1) * dp(GAP)) / COLS; }

    /** the list off the main thread, the names first (it shows at once), then the icons a few at a time */
    private void load() {
        worker.execute(() -> {
            PackageManager pm = getPackageManager();
            final List<Item> got;
            try { got = items(); }
            catch (RuntimeException | LinkageError | OutOfMemoryError e) {   // R-773: thrown out of here it ended the home's process: the page stays and asks again
                android.util.Log.w("UrTVHome", "all apps: the list failed: " + e.getClass().getName());
                runOnUiThread(() -> {
                    if (!alive) return;
                    if (tries++ < TRIES) { grid.postDelayed(() -> { if (alive) load(); }, AGAIN_MS); return; }
                    Say.make(this, S.t("التلفزيون ما عطانا التطبيقات، جرّب بعد شوي"), android.widget.Toast.LENGTH_LONG).show();   // never an empty page without a word
                    finish();
                });
                return;
            }
            runOnUiThread(() -> {
                if (!alive) return;
                all.clear();
                all.addAll(got);
                android.text.TextPaint p = label(13, look.text).getPaint();
                nameLines = 1;
                for (Item it : got) if (p.measureText(it.label) > cellWidth() - 2 * dp(SIDE)) nameLines = 2;
                fit(got.size());
                filter(null);
                grid.post(() -> { if (alive && !shown.isEmpty()) { grid.setSelection(0); grid.requestFocus(); } });   // the first app has the focus once there is one (an empty grid could not take it)
            });
            int size = FavBar.glassCell(getResources().getDisplayMetrics().heightPixels, 1.25f);
            for (int i = 0; i < got.size() && alive; i++) {
                Item it = got.get(i);
                try {   // one app's broken or huge icon is that app's alone: the ones after it still get theirs
                    if (it.ri == null) it.icon = new android.graphics.drawable.BitmapDrawable(getResources(), GlassArt.calm(this, GlassArt.appIcon(GamesMark.icon(this, size), size)));   // «الألعاب»
                    else {
                        Bitmap own = IconStore.read(this, it.pkg);
                        final boolean theirs = own != null;   // the person's own picture keeps its colours
                        if (own == null && OwnArt.is(it.pkg)) own = GlassArt.appIcon(OwnArt.square(this, size, 0), size);   // R-1063
                        boolean bare = own == null && (AppArt.bare(it.ri) || AppArt.isDefault(pm, it.ri.loadIcon(pm)));   // LAYOUT.md §8: never the robot
                        it.icon = new android.graphics.drawable.BitmapDrawable(getResources(), theirs ? own : GlassArt.calm(this, own != null ? own : bare ? GlassArt.appIcon(AppArt.monogram(this, it.label, size, size, light), size) : GlassArt.appIcon(it.ri.loadIcon(pm), size)));
                    }
                } catch (RuntimeException | OutOfMemoryError e) { it.icon = null; }
                if (i % 10 == 9 || i == got.size() - 1) runOnUiThread(() -> { if (alive) adapter.notifyDataSetChanged(); });
            }
        });
    }

    private String query = "";

    /** the apps whose name has the words typed (any case), the count of them */
    private void filter(String q) {
        if (q != null) query = q.trim().toLowerCase(Locale.ROOT);
        shown.clear();
        for (Item it : all) if (query.isEmpty() || it.folded.contains(query) || it.pkg.contains(query)) shown.add(it);
        count.setText(Digits.of(String.valueOf(shown.size())));
        adapter.notifyDataSetChanged();
    }

    private final class Adapter extends BaseAdapter {
        @Override public int getCount() { return shown.size(); }
        @Override public Object getItem(int i) { return shown.get(i); }
        @Override public long getItemId(int i) { return i; }
        @Override public View getView(int i, View v, ViewGroup parent) {
            LinearLayout cell = (LinearLayout) v;
            if (cell == null) cell = cell();
            Item it = shown.get(i);
            ((ImageView) cell.getChildAt(0)).setImageDrawable(it.icon);
            ((TextView) cell.getChildAt(1)).setText(it.label);
            cell.setContentDescription(it.label);
            return cell;
        }
    }

    private static final int SIDE = 6;   // dp between an app's name and its frame

    /** one app's place: its icon and its name under it, one line or two (nameLines) */
    private LinearLayout cell() {
        LinearLayout cell = new LinearLayout(this);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.CENTER_HORIZONTAL);
        cell.setPadding(dp(SIDE), dp(10), dp(SIDE), dp(6));
        cell.setBackground(frame());
        final int icon = dp(56 * SitSize.things(S.sit()));   // «مكان جلوسك»: as the home's own row
        ImageView img = new ImageView(this);
        img.setScaleType(ImageView.ScaleType.FIT_CENTER);
        cell.addView(img, new LinearLayout.LayoutParams(icon, icon));
        TextView name = label(13, look.text);
        name.setTextColor(ink(look.text));
        name.setLines(nameLines);
        name.setIncludeFontPadding(false);
        name.setPadding(0, 0, 0, dp(3));   // the dots of a last ي
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        name.setGravity(Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(-1, -2);
        np.topMargin = dp(6);
        cell.addView(name, np);
        return cell;
    }

    /** the focused app: the look's solid focus block under its icon, its name in the focus ink (cell); nothing at rest */
    private StateListDrawable frame() {
        GradientDrawable on = new GradientDrawable();
        on.setCornerRadius(dp(16));
        on.setColor(look.focus);   // the theme family (docs/design/THEME.md): ink in light, white in dark
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[] {android.R.attr.state_selected}, on);
        s.addState(new int[] {android.R.attr.state_focused}, on);
        s.addState(new int[] {android.R.attr.state_pressed}, on);
        s.addState(new int[] {}, new android.graphics.drawable.ColorDrawable(0));
        return s;
    }

    /** the search field: a shade lighter than the panel, the solid focus block while it is typed in */
    private StateListDrawable field() {
        GradientDrawable rest = new GradientDrawable(), on = new GradientDrawable();
        for (GradientDrawable g : new GradientDrawable[] {rest, on}) g.setCornerRadius(dp(12));
        rest.setColor(light ? 0x1F14161A : 0x2EFFFFFF);
        on.setColor(look.focus);
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[] {android.R.attr.state_focused}, on);
        s.addState(new int[] {}, rest);
        return s;
    }

    /** a text's colour, the focus ink on the solid block */
    private android.content.res.ColorStateList ink(int color) {
        return new android.content.res.ColorStateList(new int[][] {{android.R.attr.state_selected}, {android.R.attr.state_focused}, {android.R.attr.state_pressed}, {}}, new int[] {look.onFocus, look.onFocus, look.onFocus, color});
    }

    private TextView label(float sp, int color) {
        TextView t = new WordsText(this);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTypeface(medium);
        t.setTextColor(color);
        return t;
    }

    private Typeface font(String f) { try { return Typeface.createFromAsset(getAssets(), "fonts/" + f + ".otf"); } catch (RuntimeException e) { return null; } }

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    @Override protected void onDestroy() {
        alive = false;
        worker.shutdownNow();
        super.onDestroy();
    }
}
