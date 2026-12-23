package sa.urtv.home;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 4.4 «علّم زر»: any button of any remote opens what the person wants. «اضغط الزر» for ten seconds (this window reads the key, and the add-on's key filter where
 * this TV may have one, turned on only for that time: many TVs hand an app button to the stock launcher alone), then what it opens, then the result in words
 * with «جرّبه الآن». The keys never taught are TaughtKeys.refusal's; where a taught button works is TaughtKeys.overApps', and the page says it. Opened by the home
 * (behind «قفل الإعدادات») from the settings' «أزرار الريموت», or for one taught button (EXTRA_KEY). Only the button's numbers are logged.
 */
public class TeachKeyActivity extends Activity {
    /** "CODE:SCAN" of a taught button to change; none: a new one */
    static final String EXTRA_KEY = "sa.urtv.home.TEACH_KEY";
    private static final String TAG = "UrTVKeys";
    private static final int SECONDS = 10;

    /** what the screen is on: looking at the add-on, waiting for the press, anything else */
    private static final int LOOKING = 0, WAITING = 1, SHOWN = 2;

    private static WeakReference<TeachKeyActivity> current = new WeakReference<>(null);

    private final Handler handler = new Handler(Looper.getMainLooper());
    private PinPrompt.Before adhan;
    private GlassStyle.Look look;
    private Box box;
    private TextView count, said;
    private Dialog editor;
    /** the fixed button under the box's words (a mouse has no Back); the page's number: what a thread brings for an earlier page is dropped */
    private TextView foot;
    private int pageNo;
    /** a question asked before the last pause is not for this screen any more */
    private int asks;
    /** the add-on's «listen» and «stop», in the order they were asked */
    private static final java.util.concurrent.ExecutorService TEACH = java.util.concurrent.Executors.newSingleThreadExecutor(r -> new Thread(r, "teach"));
    private int state = LOOKING, left;
    private int code, scan;
    /** the add-on listens too in this wait; it is on; a taught button works over other apps */
    private boolean listening, addonOn, over, later;
    /** the person went to the add-on's screen: come back here; «كمّل بدونها» was chosen */
    private boolean away, without;

    @Override protected void attachBaseContext(android.content.Context b) { super.attachBaseContext(S.wrap(b)); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Digits.init(this);
        adhan = Parental.adhanFirst(this);
        look = GlassSource.look(this);
        box = Box.make(this, GlassPaint.fill(this, GlassStyle.over(look.dialog, look.base), Theme.RADIUS_BOX_DP, look.line), look.text, look.sub, font("Thmanyah-Medium"), Dir.layout());
        box.page.setBackgroundColor((look.base & 0x00FFFFFF) | 0xF0000000);
        Wide.big(box);
        setContentView(box.page);
        TaughtKeys.Key k = asked(getIntent());
        if (k != null) { code = k.code; scan = k.scan; state = SHOWN; }
    }

    private TaughtKeys.Key asked(Intent i) {
        int[] id = i == null ? null : TaughtKeys.ids(i.getStringExtra(EXTRA_KEY));
        return id == null ? null : TaughtKeys.find(Dock.taught(this), id[0], id[1]);
    }

    @Override protected void onResume() {
        super.onResume();
        current = new WeakReference<>(this);
        away = false;
        look();
    }

    @Override protected void onPause() {
        super.onPause();
        asks++;
        PinPrompt.dismiss(this);
        if (editor != null) editor.dismiss();
        if (state == WAITING) { stopWaiting(); state = LOOKING; }   // something came over the screen: nothing is taught behind it
    }

    @Override protected void onStop() {
        super.onStop();
        if (!away) finish();   // it was opened past «قفل الإعدادات»: never left open behind another app
    }

    /** the add-on asked on a thread, then the page: the taught button's, the add-on's offer, or the wait */
    private void look() {
        final boolean fresh = state == LOOKING;
        final int ask = ++asks;
        if (fresh) page(S.t("علّم زر جديد"));
        new Thread(() -> {
            final boolean on = Boolean.TRUE.equals(Extras.askNow()), o = on && Extras.keysOver(this), l = on && !o && Extras.keysLater(this);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed() || current.get() != this || ask != asks) return;   // paused meanwhile: onResume asks again
                addonOn = on;
                over = o;
                later = l;
                if (!fresh) { if (state == SHOWN && count == null && TaughtKeys.find(Dock.taught(this), code, scan) != null) result(); return; }
                if (state != LOOKING) return;
                if (Dock.taught(this).size() >= TaughtKeys.MAX) full();
                else if (!on && !without && KeyButton.taughtAllowed()) addon();
                else await();
            });
        }, "teach-look").start();
    }

    // ---------------------------------------------------------------- the pages

    /** the add-on is missing or off, on a TV where it would help */
    private void addon() {
        state = LOOKING;
        page(S.t("علّم زر جديد"));
        words(S.t("عشان الزر يشتغل وأنت داخل أي تطبيق نحتاج إضافات تلفزيونك. بدونها يشتغل على شاشة UrTV الرئيسية بس، وفيه أزرار ما توصلنا."), look.text);
        View first = button(Extras.installed(this) ? S.t("شغّل الإضافة") : S.t("ثبّت الإضافة"), () ->
            Parental.guard(this, adhan, "إضافات تلفزيونك", ParentalPolicy.targets(ParentalPolicy.PILL_TV_SETTINGS, null), () -> {
                away = true;
                startActivity(Extras.intent(this, "settingskey"));
            }, () -> { }));
        button(S.t("كمّل بدونها"), () -> { without = true; await(); });
        cancel(true);
        box.focusFirst(first);
    }

    private void full() {
        state = SHOWN;
        page(S.t("علّم زر جديد"));
        words(S.t("وصلت %s زر، وهذا الحد. احذف واحد منها وارجع علّم الجديد.", Digits.of(String.valueOf(TaughtKeys.MAX))), look.text);
        box.focusFirst(button(S.t("تم"), this::finish));
    }

    private void await() {
        state = WAITING;
        listening = false;
        page(S.t("علّم زر جديد"));
        words(S.t("اضغط الزر اللي تبيه في الريموت"), look.text);
        count = text(Digits.of(String.valueOf(SECONDS)), 2 * Compact.HERO_SP, look.accent, "Thmanyah-Medium");
        count.setGravity(Gravity.CENTER);
        beside(count);
        said = words("", look.text);
        if (!KeyButton.taughtAllowed()) words(S.t("في هذا التلفزيون يشتغل على الشاشة الرئيسية فقط."), look.sub);   // no key filter here (KeyFilterRule): said before the press
        words(S.t("زر الرجوع يلغي."), look.sub);
        left = SECONDS;
        handler.removeCallbacks(tick);
        handler.postDelayed(tick, 1000);
        cancel(false);   // a click only: with the focus on it, OK would look like the way out, and OK is a key we read here
        if (addonOn) {
            final int ask = asks, no = pageNo;
            TEACH.execute(() -> {
                final boolean l = Extras.teach(getApplicationContext(), true);
                runOnUiThread(() -> { if (state == WAITING && ask == asks && no == pageNo) listening = l; });   // else a stop is behind it in the line already
            });
        }
    }

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (state != WAITING) return;
            if (--left > 0) { count.setText(Digits.of(String.valueOf(left))); handler.postDelayed(this, 1000); return; }
            nothing();
        }
    };

    private void stopWaiting() {
        handler.removeCallbacks(tick);
        count = null;
        stopListening();
    }

    private void stopListening() { if (addonOn) TEACH.execute(() -> Extras.teach(getApplicationContext(), false)); }

    /** ten seconds and no key: said as it is */
    private void nothing() {
        boolean l = listening;
        stopWaiting();
        state = SHOWN;
        android.util.Log.i(TAG, l ? "teach nothing came, the add-on listened" : "teach nothing came");
        page(S.t("ما وصلنا الزر"));
        words(l ? S.t("تلفزيونك ما يوصّل هذا الزر للتطبيقات، فما نقدر نغيّره. وما تغيّر أي شيء.")
                : later ? S.t("إضافات تلفزيونك ما تقدر تسمع أزرار الريموت الحين، فما عرفنا الزر. إذا فيه ماوس أو يد ألعاب موصّلة بالتلفزيون افصلها وجرّب مرة ثانية. وما تغيّر أي شيء.")
                : KeyButton.taughtAllowed() ? S.t("هذا الزر ما وصل شاشة UrTV. ممكن يوصل مع إضافات تلفزيونك إذا كانت شغّالة. وما تغيّر أي شيء.")
                : S.t("تلفزيونك ما يوصّل هذا الزر لشاشة UrTV، فما نقدر نغيّره. وما تغيّر أي شيء."), look.text);
        View first = button(S.t("جرّب مرة ثانية"), () -> { state = LOOKING; without = false; look(); });
        button(S.t("تم"), this::finish);
        box.focusFirst(first);
    }

    /** a button came, from this window or from the add-on */
    private void came(int c, int s) {
        if (state != WAITING) return;
        android.util.Log.i(TAG, "teach key=" + c + " scan=" + s);   // the numbers only
        if (KeyButton.known(c, s)) { said.setText(S.t("هذا الزر موجود باسمه في أزرار الريموت، غيّره من هناك.")); return; }
        stopWaiting();
        code = c;
        scan = s;
        choose();
    }

    /** ExtrasBridge: the add-on saw the press */
    static void pressed(final int c, final int s) {
        final TeachKeyActivity a = current.get();
        if (a != null) a.handler.post(() -> { if (TaughtKeys.refusal(c, s, false, false) == TaughtKeys.OK) a.came(c, s); });
    }

    /** what it opens: our screens, then the TV's apps */
    private void choose() {
        state = SHOWN;
        page(S.t("وصل الزر. وش يفتح؟"));
        rows = Wide.column(this);
        box.content.addView(rows);
        TaughtKeys.Key now = TaughtKeys.find(Dock.taught(this), code, scan);
        final String was = now == null ? null : now.target;
        View first = null, picked = null;
        for (final String t : TaughtKeys.SCREENS) {
            View v = button(Dock.taughtWhat(this, t), () -> save(t));
            if (first == null) first = v;
            if (t.equals(was)) picked = v;
        }
        cancel(true);
        final View f = picked != null ? picked : first;
        f.post(f::requestFocus);
        // the TV's apps after our screens, read on a thread: the page is there at once, also on a weak TV with many apps
        final int no = pageNo;
        new Thread(() -> {
            final Map<String, String> apps = Dock.launchable(this);
            final List<String> pkgs = new ArrayList<>(apps.keySet());
            java.util.Collections.sort(pkgs, (x, y) -> apps.get(x).compareToIgnoreCase(apps.get(y)));
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed() || no != pageNo) return;
                for (final String t : pkgs) {
                    if (!TaughtKeys.validTarget(t)) continue;
                    View v = button(apps.get(t), () -> save(t));
                    if (t.equals(was) && f.isFocused()) v.post(v::requestFocus);   // what it opens now, unless the person moved meanwhile
                }
            });
        }, "teach-apps").start();
    }

    private void save(String target) {
        List<TaughtKeys.Key> keys = TaughtKeys.with(Dock.taught(this), code, scan, target);
        if (keys == null) { full(); return; }
        Dock.setTaught(this, keys);
        result();
    }

    /** the button in words, and what can be done with it */
    private void result() {
        final TaughtKeys.Key k = TaughtKeys.find(Dock.taught(this), code, scan);
        if (k == null) { finish(); return; }
        state = SHOWN;
        final String name = Dock.taughtName(this, k);
        page(name);
        boolean none = k.target.equals(TaughtKeys.NONE);
        words(none ? S.t("ما يفتح شيء.") : S.t("يفتح: %s", Dock.taughtWhat(this, k.target)), look.text);
        words(where(), look.sub);
        View first = null;
        if (!none) first = button(S.t("جرّبه الآن"), () -> tryIt(k.target));
        View change = button(S.t("غيّر وش يفتح"), this::choose);
        button(S.t("غيّر الاسم"), () -> rename(k));
        button(S.t("احذف الزر"), () -> { Dock.setTaught(this, TaughtKeys.without(Dock.taught(this), k.code, k.scan)); finish(); });
        button(S.t("تم"), this::finish);
        box.focusFirst(first != null ? first : change);
    }

    /** where it works, as it is on this TV now */
    private String where() {
        if (over) return S.t("يشتغل على الشاشة الرئيسية وفوق التطبيقات.");
        if (later) return S.t("الحين يشتغل على الشاشة الرئيسية فقط.");
        if (KeyButton.taughtAllowed() && !addonOn) return S.t("يشتغل على الشاشة الرئيسية فقط، ومع إضافات تلفزيونك يشتغل فوق التطبيقات بعد.");
        return S.t("في هذا التلفزيون يشتغل على الشاشة الرئيسية فقط.");
    }

    /** as the button's own press: the home opens it, behind the same locks */
    private void tryIt(String target) {
        startActivity(new Intent(this, MainActivity.class).putExtra(ExtrasWords.EXTRA_KEY_TARGET, target).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        finish();
    }

    private void rename(final TaughtKeys.Key k) {
        Ask q = new Ask(this, R.drawable.ic_center, S.t("غيّر الاسم"), null);
        final EditText in = q.field(Dock.taughtName(this, k), null);
        in.setFilters(new android.text.InputFilter[] {new android.text.InputFilter.LengthFilter(TaughtKeys.NAME_MAX)});
        q.answer(S.t("حفظ"), () -> { Dock.renameTaught(this, k, in.getText().toString()); result(); return true; });
        q.answer(S.t("إلغاء"), null);
        editor = q.dialog;
        editor.setOnDismissListener(d -> editor = null);
        q.show();
    }

    /** the settings' rows (NowPlayingProvider "taught_keys"): "CODE:SCAN<tab>name<tab>what it opens" a line */
    public static String rows(Context c) {
        Context w = S.wrap(c);
        StringBuilder b = new StringBuilder();
        for (TaughtKeys.Key k : Dock.taught(c))
            b.append(b.length() > 0 ? "\n" : "").append(k.id()).append('\t').append(Dock.taughtName(w, k)).append('\t').append(Dock.taughtWhat(w, k.target).replaceAll("[\t\n]", " "));
        return b.toString();
    }

    // ---------------------------------------------------------------- the keys

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        if (adhan.take(e)) return true;
        if (state != WAITING) return super.dispatchKeyEvent(e);
        int k = e.getKeyCode();
        if (k == KeyEvent.KEYCODE_BACK || VoiceKeys.is(k)) return super.dispatchKeyEvent(e);   // Back leaves (nothing changed); the voice key is Android's
        boolean first = e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0;
        int no = KeyButton.refusal(e);
        if (no == TaughtKeys.OK) { if (first) came(k, e.getScanCode()); return true; }
        if (first) said.setText(no == TaughtKeys.GAMEPAD ? S.t("هذا زر يد ألعاب. اضغط زر من الريموت.")
            : no == TaughtKeys.NO_NUMBER ? S.t("هذا الزر ما له رقم نعرفه به.")
            : S.t("هذا الزر أساسي في الريموت، فما ينفع نغيّره."));
        boolean volume = k == KeyEvent.KEYCODE_VOLUME_UP || k == KeyEvent.KEYCODE_VOLUME_DOWN || k == KeyEvent.KEYCODE_VOLUME_MUTE || k == KeyEvent.KEYCODE_MUTE;
        return !volume || super.dispatchKeyEvent(e);   // the volume still works
    }

    // ---------------------------------------------------------------- helpers

    private void page(String title) {
        pageNo++;
        if (foot != null) { box.box.removeView(foot); foot = null; }
        count = null;
        box.title.setText(title);
        box.content.removeAllViews();
        box.noSide();
        sided = false;
        rows = null;
        box.scroll.scrollTo(0, 0);
    }

    private TextView words(String s, int color) {
        TextView t = text(s, Compact.BODY_SP, color, "Thmanyah-Regular");
        t.setGravity(Dir.start());
        box.content.addView(t, row(10));
        return t;
    }

    /** «إلغاء» under the box's words (or the last of the buttons beside them), always in sight: nothing is changed. {@code focus}: the D-pad reaches it too */
    private void cancel(boolean focus) {
        TextView last = made(S.t("إلغاء"), this::finish);
        if (focus && sided) { beside(last); return; }   // with the page's own buttons, the last of them
        foot = last;
        foot.setFocusable(focus);
        box.box.addView(foot, row(8));
    }

    /** what a button may open: many short names, two in a row over the whole box; null on every other page */
    private LinearLayout rows;

    private void grid(View v) {
        LinearLayout last = rows.getChildCount() == 0 ? null : (LinearLayout) rows.getChildAt(rows.getChildCount() - 1);
        if (last != null && last.getTag() != null) {   // the half that waited for it
            last.removeView((View) last.getTag());
            last.setTag(null);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -1, 1f);
            p.setMarginStart(dp(8));
            last.addView(v, p);
            return;
        }
        last = new LinearLayout(this);
        last.setBaselineAligned(false);
        last.addView(v, new LinearLayout.LayoutParams(0, -1, 1f));
        View empty = new android.widget.Space(this);   // as tall as the row, never a height of its own: beside a view 1 dp tall the name was as low as it
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -1, 1f);
        p.setMarginStart(dp(8));
        last.addView(empty, p);
        last.setTag(empty);
        rows.addView(last, row(8));
    }

    /** a button of the page: beside its words, or in the names' two columns */
    private TextView button(String s, final Runnable act) {
        TextView t = made(s, act);
        if (rows != null) { t.setGravity(Gravity.CENTER_VERTICAL | Dir.start()); grid(t); }
        else beside(t);
        return t;
    }

    /** something is beside the words of this page */
    private boolean sided;

    private void beside(View v) {
        sided = true;
        LinearLayout side = box.side();
        side.setGravity(Gravity.CENTER_VERTICAL);
        side.addView(v, row(side.getChildCount() == 0 ? 0 : 8));
    }

    private TextView made(String s, final Runnable act) {
        TextView t = text(s, Compact.BODY_SP, look.text, "Thmanyah-Medium");
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(16), dp(8), dp(16), dp(8));
        t.setMinHeight(dp(Compact.BUTTON_DP));
        t.setFocusable(true);
        t.setClickable(true);
        t.setOnClickListener(v -> act.run());
        GlassPaint.card(t, look, Theme.RADIUS_BUTTON_DP);
        return t;
    }

    private TextView text(String s, int sp, int color, String face) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setLineSpacing(0, 1.25f);
        t.setTextDirection(Dir.rtl() ? View.TEXT_DIRECTION_RTL : View.TEXT_DIRECTION_LTR);
        Typeface f = font(face);
        if (f != null) t.setTypeface(f);
        return t;
    }

    private Typeface font(String f) { try { return Typeface.createFromAsset(getAssets(), "fonts/" + f + ".otf"); } catch (RuntimeException e) { return null; } }

    private LinearLayout.LayoutParams row(int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(top);
        return p;
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
