package sa.urtv.home;

import android.app.Activity;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * «تصفية المواقع (DNS)»: one switch, with the remote. On sets Android's Private DNS to AdGuard Family after checking the service can
 * be reached. The old setting goes back by itself only during the 20-second check after switching on (if Private DNS does not
 * validate or the internet stops); after that the person turns it off from the row, and it works offline (see FamilyDns). Without
 * the permission the press asks the TV for it first, over this app's own adb (R-712: no computer; given only when the person asks for it, never by the setup); on Android below 9 (API 28) it says it is unsupported;
 * when Private DNS already points at our host without our record (set from the computer) the switch does nothing either.
 * Exported, but guarded by the signature permission sa.urtv.home.FAMILY_DNS (the screensaver has the same key). Opened from the screensaver's settings (الشاشة الرئيسية ← تصفية المواقع)
 * or `optimize/dock.sh familydns`. (Not `am start` from the shell: the shell lacks the permission.) The page polls once a second only while a check is running and the screen is
 * in front.
 */
public class FamilyDnsActivity extends Activity {
    /** «اللغة» (docs/ENGLISH.md): with Arabic the context itself, with English an English one */
    @Override protected void attachBaseContext(android.content.Context b) { super.attachBaseContext(S.wrap(b)); }

    private int GOLD, INK, TEXT, DIM;   // from the glass look (glass(), before anything is drawn)
    private GlassStyle.Look look;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable poll = new Runnable() { public void run() { refresh(); } };
    private TextView state, message, button, hint;
    private String last = "";

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Box page = Wide.box(this);   // what it does, and beside it how it is now with its one button (24 Dec 2026)
        glass(page.page);   // the glass look: the home's photo, small and blurred once, under its veil
        page.title.setText(S.t("تصفية المواقع (DNS)"));
        page.content.addView(text(S.t("تحجب المواقع غير المناسبة للعائلة على كل التلفزيون. قبل التفعيل نتأكد أن الخدمة تشتغل، وإذا وقف الإنترنت نرجّع الإعداد القديم تلقائياً."), 17, "Regular", DIM), right(dp(14)));
        hint = text(S.t("الإعداد القديم يرجع لحاله وقت الفحص بس (٢٠ ثانية). بعدها توقّفها من هنا، حتى بدون إنترنت."), 14, "Regular", DIM);
        page.content.addView(hint, right(0));
        LinearLayout side = page.side();
        side.setGravity(Gravity.CENTER_VERTICAL);
        state = text("", 17, "Medium", GOLD);
        side.addView(state, right(dp(14)));
        button = Wide.button(this, look, "", new View.OnClickListener() { public void onClick(View v) { press(); } });
        side.addView(button, right(dp(12)));
        message = text("", 14, "Regular", DIM);
        side.addView(message, right(0));
        setContentView(page.page);
        page.focusFirst(button);
    }

    @Override protected void onResume() { super.onResume(); refresh(); }

    @Override protected void onPause() {
        super.onPause();
        handler.removeCallbacks(poll);
    }

    /** the TV's question «السماح بتصحيح USB؟» lies over this page while it waits for the answer */
    @Override public void onWindowFocusChanged(boolean has) { super.onWindowFocusChanged(has); sa.urtv.home.setup.SecureAsk.focus(has); }

    private boolean nothingToDo() {
        if (!FamilyDnsAndroid.supported(this) || FamilyDnsAndroid.busy() || sa.urtv.home.setup.SecureAsk.asking()) return true;
        FamilyDns.Status now = FamilyDnsAndroid.status(this);
        return now.state == FamilyDns.State.ON && "other".equals(now.by);   // set from the computer: no second record
    }

    /** the family PIN first, where one is set: a child neither turns the filter off nor gives this app the TV's permission */
    private void press() {
        if (nothingToDo() || perm == REFUSED) return;
        if (perm == NO_WAY) { askPermission(); return; }   // only opens «إعداد تلفزيوني», which asks for the PIN itself
        PinGuard.confirm(this, "تصفية المواقع (DNS)", this::toggle, () -> { });
    }

    private void toggle() {
        if (nothingToDo()) { refresh(); return; }
        if (!new FamilyDnsAndroid(this).canWriteSecure()) { askPermission(); return; }
        FamilyDns.Status now = FamilyDnsAndroid.status(this);
        final boolean enable = now.state != FamilyDns.State.ON;
        FamilyDnsAndroid.run(this, enable, new FamilyDnsAndroid.Done() {
            public void done(final FamilyDns.Result r) {
                runOnUiThread(new Runnable() { public void run() { last = S.tv(FamilyDns.arabic(r)); refresh(); } });
            }
        });
        refresh();
    }

    private void refresh() {
        handler.removeCallbacks(poll);
        if (!FamilyDnsAndroid.supported(this)) {
            state.setText(S.t("غير مدعومة في هذا التلفزيون (أندرويد قديم)"));
            hint.setVisibility(View.GONE);   // no word about a test that cannot be made here
            button.setText(S.t("غير متاح"));
            button.setAlpha(.5f);
            message.setText("");
            return;
        }
        boolean can = new FamilyDnsAndroid(this).canWriteSecure();
        if (can) perm = UNASKED;
        if (sa.urtv.home.setup.SecureAsk.asking()) {   // from this page, or from the one before it
            state.setText(S.t("نطلب الإذن من التلفزيون…"));
            onState(false);
            button.setText(S.t("انتظر"));
            button.setAlpha(1f);
            message.setText(S.t("أول مرة بس: إذا سألك التلفزيون عن تصحيح USB اختر السماح."));
            handler.postDelayed(poll, 1000);
            return;
        }
        if (perm == REFUSED) {
            state.setText(S.t("تلفزيونك ما يسمح بهالإذن"));
            onState(false);
            button.setText(S.t("غير متاح"));
            button.setAlpha(.5f);
            message.setText("");
            return;
        }
        if (perm == NO_WAY) {
            state.setText(S.t("ما قدرنا ناخذ الإذن من التلفزيون"));
            onState(false);
            button.setText(S.t("إعداد تلفزيوني"));
            button.setAlpha(1f);
            message.setText(S.t("شغّل إعداد تلفزيوني مرة، وجرّب من هنا."));
            return;
        }
        button.setAlpha(1f);
        if (FamilyDnsAndroid.busy()) {   // a check takes up to about 40 seconds
            state.setText(S.t("جاري الفحص…"));
            onState(false);
            button.setText(S.t("انتظر"));
            message.setText("");
            handler.postDelayed(poll, 1000);
            return;
        }
        FamilyDns.Status s = FamilyDnsAndroid.status(this);
        if (s.state == FamilyDns.State.ON && "other".equals(s.by)) {
            state.setText(S.t("مفعّلة من الكمبيوتر، أوقفها من هناك"));
            onState(true);
            button.setText(S.t("غير متاح"));
            button.setAlpha(.5f);
            message.setText(last);
            return;
        }
        state.setText(S.t("الحالة: %s", S.tv(FamilyDns.arabic(s))));
        onState(s.state == FamilyDns.State.ON);
        button.setText(s.state == FamilyDns.State.ON ? S.t("إيقاف الحماية") : S.t("تفعيل الحماية"));
        message.setText(can || !last.isEmpty() ? last : S.t("أول مرة بس: إذا سألك التلفزيون عن تصحيح USB اختر السماح."));
    }

    /** R-712: where the permission stands on this page: not asked for yet, refused by the TV, or no way to ask (this app's adb does not answer) */
    private static final int UNASKED = 0, REFUSED = 1, NO_WAY = 2;
    private int perm;

    /** the switch was pressed and the permission is missing: the TV is asked for it, then the press goes on */
    private void askPermission() {
        if (perm == NO_WAY) {   // back here the press is new
            perm = UNASKED;
            startActivity(new android.content.Intent(this, sa.urtv.home.setup.SetupActivity.class));
            return;
        }
        last = "";
        sa.urtv.home.setup.SecureAsk.start(this, what -> runOnUiThread(() -> {
            if (isFinishing() || isDestroyed()) return;
            switch (what) {
                case sa.urtv.home.setup.SecureAsk.REFUSED: perm = REFUSED; break;
                case sa.urtv.home.setup.SecureAsk.NO_ADB: perm = NO_WAY; break;
                case sa.urtv.home.setup.SecureAsk.NOT_ALLOWED: last = S.t("ما وصلنا السماح. اضغط مرة ثانية واختر السماح."); break;
                case sa.urtv.home.setup.SecureAsk.BUSY: last = S.t("إعداد تلفزيونك شغّال الحين. جرّب بعد ما يخلص."); break;
                default: break;
            }
            refresh();
            if (what == sa.urtv.home.setup.SecureAsk.GIVEN && new FamilyDnsAndroid(this).canWriteSecure()) toggle();
        }));
        refresh();
    }

    private TextView text(String s, float sp, String weight, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setGravity(Dir.start());
        try { t.setTypeface(Typeface.createFromAsset(getAssets(), "fonts/Thmanyah-" + weight + ".otf")); }
        catch (RuntimeException ignored) { }
        return t;
    }

    private LinearLayout.LayoutParams right(int bottom) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.bottomMargin = bottom;
        return p;
    }

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    /** The state line drawn as every on/off one (OnOff): on, the three green triangles at its start and the line in green; else in the accent, as before. */
    private void onState(boolean on) {
        android.graphics.drawable.Drawable mark = null;
        int green = OnOff.green(look.light ? 0xFFFFFFFF : 0xFF000000);
        if (on) {
            mark = getDrawable(R.drawable.ic_on).mutate();
            mark.setTint(green);
            mark.setBounds(0, 0, dp(7), dp(22));
        }
        if (Dir.rtl()) state.setCompoundDrawables(null, null, mark, null);   // on the right: where an Arabic line starts (this page is not laid out RTL)
        else state.setCompoundDrawables(mark, null, null, null);   // English: on the left, where its line starts
        state.setCompoundDrawablePadding(dp(10));
        state.setTextColor(on ? green : GOLD);
    }

    /** The glass look on this page (GlassSource: the home's photo under its veil, or the look's solid colour), and this screen's colours from it. */
    private void glass(View page) {
        look = GlassSource.page(this, page);
        GOLD = look.accent; INK = look.onFocus; TEXT = look.text; DIM = look.sub;
    }
}
