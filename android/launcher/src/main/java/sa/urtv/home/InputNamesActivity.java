package sa.urtv.home;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Typeface;
import android.media.tv.TvInputInfo;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * «أسماء المصادر»: the inputs the TV reports, each with the name shown in the sources list. OK on one opens the name editor on the TV's
 * keyboard; an empty name brings the TV's own back. The names stay on this TV (InputNames). No list dialogs, like DockActivity: rows are
 * built right-aligned by hand. Opened from the screensaver's settings, or `am start -n sa.urtv.home/.InputNamesActivity`; behind
 * «قفل الإعدادات» as «ترتيب المفضلة» is.
 */
public class InputNamesActivity extends Activity {
    /** «اللغة» (docs/ENGLISH.md): with Arabic the context itself, with English an English one */
    @Override protected void attachBaseContext(android.content.Context b) { super.attachBaseContext(S.box(b)); }

    private int GOLD, INK, TEXT, DIM;   // from the glass look (glass(), before anything is drawn)
    private GlassStyle.Look look;

    private LinearLayout list;
    private View screen;
    private boolean verified;
    private Dialog editor;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Digits.init(this);
        Wide page = Wide.page(this, 272);   // what it is, and its rows beside it (24 Dec 2026)
        glass(page.root);   // the glass look: the home's photo, small and blurred once, under its veil
        ScrollView scroll = page.scroll;
        page.say(S.t("أسماء المصادر"), S.t("اضغط اختيار على أي مصدر وسمّه مثل ما تبي، مثل PS5. لو تركت الاسم فاضي يرجع اسم التلفزيون. ومن نفس المكان تضيفه للمفضلة أو تشيله."));
        list = page.list;
        // pinned like DockActivity: a TV set to Arabic does not mirror the rows under the D-pad; English is the mirror of the Arabic screen
        scroll.setLayoutDirection(Dir.layout(!Dir.rtl()));
        setContentView(page.root);
        screen = page.root;
        render(0);
    }

    /** «قفل الإعدادات»: with it on, this screen opens only after the PIN, whoever opens it (same target as «ترتيب المفضلة»). */
    @Override
    protected void onResume() {
        super.onResume();
        if (verified) return;
        String[] targets = ParentalPolicy.targets(ParentalPolicy.ARRANGE_SCREEN, null);
        if (!Parental.needsPin(this, targets)) {
            verified = true;
            return;
        }
        screen.setVisibility(View.INVISIBLE);
        Parental.guard(this, Parental.adhanFirst(this), "أسماء المصادر", targets, () -> {
            verified = true;
            screen.setVisibility(View.VISIBLE);
        }, () -> finish());
    }

    @Override
    protected void onPause() {
        super.onPause();
        PinPrompt.dismiss(this);
        if (editor != null) editor.dismiss();
    }

    @Override
    protected void onStop() {
        super.onStop();
        verified = false;
    }

    private void render(int focus) {
        list.removeAllViews();
        List<TvInputInfo> inputs = InputLabels.reported(this);
        Map<String, String> given = InputLabels.given(this);
        List<View> cards = new ArrayList<>();
        for (TvInputInfo t : inputs) {
            View c = card(InputLabels.fallback(this, t), given.get(InputLabels.key(t)), v -> edit(t));
            cards.add(c);
            list.addView(c, rowParams());
        }
        if (cards.isEmpty()) {
            list.addView(Wide.nothing(this, S.t("تلفزيونك ما عطانا أسماء مداخله")), Wide.under(this, 0));
            return;
        }
        for (int i = 0; i < cards.size(); i++) {
            cards.get(i).setNextFocusUpId(cards.get(Math.max(0, i - 1)).getId());
            cards.get(i).setNextFocusDownId(cards.get(Math.min(cards.size() - 1, i + 1)).getId());
        }
        View f = cards.get(Math.max(0, Math.min(focus, cards.size() - 1)));
        f.post(f::requestFocus);
    }

    /** [ the TV's name (dim) ]   [ the name shown ] — right-aligned by hand; a Latin name keeps its own order. */
    private View card(String own, String saved, View.OnClickListener click) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.HORIZONTAL);
        c.setGravity(Gravity.CENTER_VERTICAL | Dir.start());
        c.setPadding(dp(16), dp(12), dp(16), dp(12));
        c.setFocusable(true);
        c.setClickable(true);
        c.setId(View.generateViewId());
        boolean named = saved != null && !saved.isEmpty();
        final TextView tv = text(named ? own : "", 13, "Regular", DIM, true);
        tv.setSingleLine(true);
        c.addView(tv, new LinearLayout.LayoutParams(-2, -2));
        c.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        final TextView shown = text(InputNames.label(saved, own), 17, "Medium", named ? GOLD : TEXT, true);
        shown.setSingleLine(true);
        c.addView(shown, new LinearLayout.LayoutParams(-2, -2));
        GlassPaint.card(c, look, 14);   // the panel, the solid focus fill and its ink while focused
        c.setOnClickListener(click);
        return c;
    }

    /** The editor: the TV's keyboard in a wide, low box (Ask); «حفظ» keeps it, empty brings the TV's own name back. */
    private void edit(TvInputInfo t) {
        final String id = InputLabels.key(t), own = InputLabels.fallback(this, t);   // the CEC device's name when there is one
        String saved = InputLabels.given(this).get(id);
        Ask q = new Ask(this, R.drawable.ic_input, S.t("اسم المصدر: %s", own), null);
        final EditText in = q.field(saved == null ? "" : saved, own);
        q.answer(S.t("حفظ"), () -> {   // a name that can't be kept leaves the box open
            String name = InputNames.clean(in.getText().toString());
            if (name == null) { toast(S.t("الاسم حتى %s حرفاً في سطر واحد", Digits.of(String.valueOf(InputNames.MAX_LEN)))); return false; }
            InputLabels.set(this, id, name);
            toast(name.isEmpty() ? S.t("رجع اسم التلفزيون") : S.t("تم حفظ الاسم"));
            render(indexOf(id));
            return true;
        });
        q.answer(InputFav.has(Dock.saved(this), id) ? S.t("شيله من المفضلة") : S.t("أضفه للمفضلة"), () -> {   // the input as a favourite tile (InputFav)
            java.util.List<String> before = Dock.saved(this);
            boolean had = InputFav.has(before, id);
            java.util.List<String> after = InputFav.toggle(before, id, GamesTile.max(before, Dock.MAX));
            if (!had && !InputFav.has(after, id)) { toast(S.t("%s كحد أقصى", Digits.of(String.valueOf(Dock.MAX)))); return false; }
            android.content.SharedPreferences.Editor e = Dock.prefs(this).edit();
            Dock.putRow(this, e, after);
            e.apply();
            sendBroadcast(new android.content.Intent(Dock.CHANGED).setPackage(getPackageName()));
            toast(had ? S.t("انشال من المفضلة") : S.t("انضاف للمفضلة"));
            return true;
        });
        q.answer(S.t("إلغاء"), null);
        editor = q.dialog;
        editor.setOnDismissListener(d -> editor = null);
        q.show();
    }

    private int indexOf(String id) {
        List<TvInputInfo> inputs = InputLabels.reported(this);
        for (int i = 0; i < inputs.size(); i++) if (id.equals(InputLabels.key(inputs.get(i)))) return i;
        return 0;
    }

    // ---------------------------------------------------------------- helpers

    private TextView text(String s, float sp, String weight, int color, boolean ownDirection) {
        TextView t = new WordsText(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setGravity(Dir.start());
        if (ownDirection) t.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);   // «BN Sport» reads left to right inside the Arabic row
        try { t.setTypeface(Typeface.createFromAsset(getAssets(), "fonts/Thmanyah-" + weight + ".otf")); }
        catch (RuntimeException ignored) { }
        return t;
    }

    private LinearLayout.LayoutParams right(int bottom) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.bottomMargin = bottom;
        return p;
    }

    private LinearLayout.LayoutParams rowParams() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.bottomMargin = dp(8);
        return p;
    }

    private void toast(String s) { Say.make(this, s, Toast.LENGTH_SHORT).show(); }

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    /** The glass look on this page (GlassSource: the home's photo under its veil, or the look's solid colour), and this screen's colours from it. */
    private void glass(View page) {
        look = GlassSource.behindBox(this, page);
        GOLD = look.accent; INK = look.onFocus; TEXT = look.text; DIM = look.sub;
    }
}
