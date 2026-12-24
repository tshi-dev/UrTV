package sa.urtv.home;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

import sa.urtv.home.phone.QrCode;
import sa.urtv.home.phone.QrView;

/**
 * «وضع الضيوف» as a page: the big switch, the guests' Wi-Fi typed once (here with the remote, or from the phone), a tile for it beside the apps, and beside them what hides, what
 * stays and the code as the guests will see it. The network is kept on this TV only (GuestsWifi) and its password is never drawn, only dots. With a family PIN set, everything here
 * asks for it once, but turning the mode on. Opened by the home's quick controls, its guests screen and a row of the settings (a signature permission); by nothing outside our apps.
 */
public class GuestsActivity extends MiniPage {
    /** px of 1920 x 1080 */
    private static final int EDGE = 98, TOP = 220, ROWS_W = 840, ROW_H = 72, GAP = 7, SIDE_W = 800, CODE = 220;
    private static final int PAPER = 0xFFFBF7EC, INK = 0xFF17150F;

    private Row main, tile, photos;
    private int rowH;   // a row's height: the large font has less room for the eight of them, and the last one is never cut
    private LinearLayout codeCard;
    private QrView qr;
    private TextView codeWords;
    private Row name, password, open, hidden, clear;
    /** what is typed until it is a network a phone can join; then GuestsWifi keeps it */
    private String typedName, typedPassword;
    private boolean typedOpen, typedHidden, passed;
    private final SharedPreferences.OnSharedPreferenceChangeListener changed = (p, k) -> runOnUiThread(this::fresh);   // held here: the listeners are weak

    @Override boolean onPhoto() { return true; }   // 4.5: the home's photo stands behind it

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        head(S.t("وضع الضيوف"), S.t("ترحيب لضيوفك، وأشياءك تختفي لين يروحون"));
        kept();
        final int top = TOP + lower();
        rowH = big > 1.05f ? 64 : ROW_H;   // 4.5: eight of them now
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutDirection(Dir.layout());
        col.setPadding(px(24), 0, px(24), px(40));
        col.setClipToPadding(false);
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setClipToPadding(false);
        scroll.setFocusable(false);
        scroll.addView(col, new FrameLayout.LayoutParams(-1, -2));
        root.addView(scroll, at(ROWS_W + 48, -1, Dir.start(), EDGE - 24, top));

        main = new Row(36, rowH + 34);
        main.setOnClickListener(v -> flip());
        col.addView(main, row(rowH + 34, 24));
        TextView net = plate(text(S.t("واي فاي الضيوف"), 26, medium, look.sub));
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(-2, -2);
        np.bottomMargin = px(12);
        col.addView(net, np);
        name = value(S.t("اسم الشبكة"), () -> typedName.isEmpty() ? S.t("اكتبه") : typedName, () -> pin(this::askName));
        col.addView(name, row(rowH, GAP));
        password = value(S.t("رقمها السري"), () -> typedOpen ? S.t("بدون") : typedPassword.isEmpty() ? S.t("اكتبه") : "••••••••", () -> pin(() -> { if (typedName.isEmpty()) askName(); else askPassword(); }));
        col.addView(password, row(rowH, GAP));
        col.addView(button(S.t("اكتبها من جوالك"), () -> pin(() -> startActivity(new Intent(this, PhoneActivity.class).putExtra(PhoneActivity.EXTRA_GUESTS, true)))), row(rowH, GAP));
        open = new Row(30, rowH);
        open.label.setText(S.t("شبكة بدون رقم سري"));
        open.setOnClickListener(v -> pin(() -> { typedOpen = !typedOpen; if (!typedOpen && typedPassword.isEmpty() && !typedName.isEmpty()) askPassword(); else keep(); }));
        col.addView(open, row(rowH, GAP));
        hidden = new Row(30, rowH);
        hidden.label.setText(S.t("الشبكة مخفية"));
        hidden.setOnClickListener(v -> pin(() -> { typedHidden = !typedHidden; keep(); }));
        col.addView(hidden, row(rowH, GAP));
        clear = button(S.t("امسح الشبكة"), () -> pin(this::askClear));
        col.addView(clear, row(rowH, GAP));
        photos = new Row(30, rowH);   // 4.5 «اعرضها على التلفزيون»: off until the family says yes
        photos.label.setText(S.t("الضيوف يعرضون صورهم من جوالهم"));
        photos.setOnClickListener(v -> pin(() -> { Guests.photos(this, !Guests.photos(this)); draw(); }));
        View air = new View(this);
        col.addView(air, row(12, 0));
        tile = new Row(30, rowH);
        tile.label.setText(S.t("زر وضع الضيوف مع تطبيقاتك"));
        tile.setOnClickListener(v -> pin(this::tile));
        col.addView(tile, row(rowH, GAP));
        col.addView(photos, row(rowH, GAP));

        side(top);
        draw();
        main.requestFocus();
        Guests.listen(this, changed, true);
        GuestsWifi.listen(this, changed, true);
    }

    @Override protected void onDestroy() {
        Guests.listen(this, changed, false);
        GuestsWifi.listen(this, changed, false);
        super.onDestroy();
    }

    private void kept() {
        typedName = GuestsWifi.name(this);
        typedPassword = GuestsWifi.password(this);
        typedOpen = GuestsWifi.open(this);
        typedHidden = GuestsWifi.hidden(this);
    }

    private void fresh() { if (!isDestroyed()) { if (GuestsWifi.has(this) || typedName.isEmpty()) kept(); draw(); } }

    // ---------------------------------------------------------------- the side: the code, what hides, what stays

    private void side(int top) {
        final boolean large = big > 1.05f;   // the large font: the code a little smaller, and the two lists alone
        LinearLayout side = new LinearLayout(this);
        side.setOrientation(LinearLayout.VERTICAL);
        side.setLayoutDirection(Dir.layout());
        codeCard = new LinearLayout(this);
        codeCard.setLayoutDirection(Dir.layout());
        codeCard.setGravity(Gravity.CENTER_VERTICAL);
        codeCard.setPadding(px(26), px(26), px(26), px(26));
        codeCard.setBackground(GlassPaint.fill(this, PAPER, 14, 0));
        qr = new QrView(this);
        qr.onCard(INK, PAPER);
        qr.setContentDescription(S.t("مربع واي فاي الضيوف"));
        codeCard.addView(qr, new LinearLayout.LayoutParams(px(large ? 170 : CODE), px(large ? 170 : CODE)));
        codeWords = text(S.t("يصوّره ضيفك ويتصل على طول"), 32 / big, medium, INK);   // one line in the large font too
        LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(0, -2, 1f);
        wp.setMarginStart(px(30));
        codeCard.addView(codeWords, wp);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2);
        cp.bottomMargin = px(24);
        side.addView(codeCard, cp);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setLayoutDirection(Dir.layout());
        box.setPadding(px(32), px(28), px(32), px(30));
        box.setBackground(GlassPaint.fill(this, panel(), 14, 0));
        part(box, S.t("يختفي لين يروحون"), S.t("صورك وألبوماتك، المهام، المحفظة، تابع المشاهدة، اسمك، مواعيدك، ورسائل الجوال"), 0);
        part(box, S.t("يبقى مثل ما هو"), S.t("الصلاة والأذان، الأدعية، الطقس، المباريات، التطبيقات والألعاب"), 22);
        if (!large) part(box, S.t("إذا راحوا"), S.t("اضغط الضيوف راحوا، ويرجع كل شي مثل ما كان"), 22);
        side.addView(box, new LinearLayout.LayoutParams(-1, -2));
        root.addView(side, at(SIDE_W, -2, Dir.end(), TITLE_EDGE, top));
    }

    private void part(LinearLayout box, String title, String words, int above) {
        TextView t = text(title, 30, medium, look.text), w = text(words, 26, regular, look.sub);
        w.setLineSpacing(px(6), 1f);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-1, -2), p = new LinearLayout.LayoutParams(-1, -2);
        tp.topMargin = px(above);
        p.topMargin = px(4);
        box.addView(t, tp);
        box.addView(w, p);
    }

    private void draw() {
        boolean on = Guests.on(this), any = !typedName.isEmpty();
        main.label.setText(on ? S.t("وضع الضيوف شغّال") : S.t("شغّل وضع الضيوف"));
        main.on(on);
        name.paint.run();
        password.paint.run();
        open.on(typedOpen);
        hidden.on(typedHidden);
        if (!any && clear.isFocused()) name.requestFocus();
        clear.setVisibility(any ? View.VISIBLE : View.GONE);
        photos.on(Guests.photos(this));
        tile.on(InputFav.has(Dock.saved(this), InputFav.GUESTS_ID));
        final android.content.Context app = getApplicationContext();
        if (!io.isShutdown()) io.execute(() -> {
            final QrCode q = GuestsWifi.code(app);
            runOnUiThread(() -> { if (!isDestroyed()) { qr.setCode(q); codeCard.setVisibility(q == null ? View.GONE : View.VISIBLE); } });
        });
    }

    // ---------------------------------------------------------------- what the rows do

    private void flip() {
        if (Guests.on(this)) { pinAlways(() -> { Guests.set(this, false); toast(S.t("رجعت شاشتك مثل ما كانت")); }); return; }
        Guests.set(this, true);
        startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setClass(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP));
        finish();   // the guests' screen itself, at once
    }

    private void askName() {
        Ask q = new Ask(this, R.drawable.ic_wifi, S.t("اسم شبكة الضيوف"), S.t("مثل ما هو مكتوب في الجوال، بنفس الحروف الكبيرة والصغيرة"));
        final EditText f = q.field(typedName, S.t("اسم الشبكة"));
        q.answer(typedOpen ? S.t("احفظ") : S.t("التالي"), () -> {
            String n = f.getText().toString().trim();
            WifiQr.Check k = WifiQr.check(n, "", true);
            if (k != WifiQr.Check.OK) { toast(GuestsWifi.say(k)); return false; }
            typedName = n;
            if (typedOpen) keep(); else root.post(this::askPassword);
            return true;
        }).answer(S.t("إلغاء"), null).show();
    }

    private void askPassword() {
        Ask q = new Ask(this, R.drawable.ic_wifi, S.t("الرقم السري للشبكة"), S.t("ينحفظ في هذا التلفزيون وبس"));
        final EditText f = q.field("", S.t("رقمها السري"));
        f.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);   // seen while it is typed with a remote; no keyboard learns it
        q.answer(S.t("احفظ"), () -> {
            String p = WifiQr.password(f.getText().toString());
            WifiQr.Check k = WifiQr.check(typedName, p, false);
            if (k != WifiQr.Check.OK) { toast(GuestsWifi.say(k)); return false; }
            typedPassword = p;
            typedOpen = false;
            keep();
            return true;
        }).answer(S.t("إلغاء"), null).show().setOnDismissListener(d -> { if (!isDestroyed()) { if (typedPassword.isEmpty()) typedOpen = GuestsWifi.has(this) && GuestsWifi.open(this); draw(); } });
    }

    private void askClear() {
        new Ask(this, R.drawable.ic_wifi, S.t("تمسح شبكة الضيوف؟"), S.t("المربع يختفي من شاشة الضيوف، وتقدر تكتبها من جديد"))
                .answer(S.t("امسحها"), () -> { typedName = typedPassword = ""; typedOpen = typedHidden = false; GuestsWifi.clear(this); draw(); return true; }).warn()
                .answer(S.t("خلّها"), null).safe().show();
    }

    /** kept when it is a network; else it waits here, typed, for the rest */
    private void keep() {
        if (!typedName.isEmpty() && GuestsWifi.save(this, typedName, typedPassword, typedOpen, typedHidden) == WifiQr.Check.OK) { typedPassword = GuestsWifi.password(this); toast(S.t("انحفظت شبكة الضيوف")); }
        draw();
    }

    private void tile() {
        List<String> before = Dock.saved(this), after = InputFav.toggle(before, InputFav.GUESTS_ID, Dock.MAX);
        if (!InputFav.has(before, InputFav.GUESTS_ID) && !InputFav.has(after, InputFav.GUESTS_ID)) { toast(S.t("%s كحد أقصى", Digits.of(String.valueOf(Dock.MAX)))); return; }
        Dock.save(this, after);
        draw();
    }

    // ---------------------------------------------------------------- pieces

    private Row value(final String title, final Now now, final Runnable go) {
        final Row r = new Row(30, rowH);
        r.label.setText(title);
        r.label.setSingleLine(true);
        final TextView v = text("", 28, medium, look.text);
        v.setSingleLine(true);
        v.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);
        v.setMaxWidth(px(ROWS_W - 52 - 24) - Math.round(r.label.getPaint().measureText(title)));
        v.setEllipsize(android.text.TextUtils.TruncateAt.END);
        r.end(v);
        r.paint = () -> {
            v.setText(now.get());
            v.setTextColor(r.isFocused() ? look.onFocus : look.text);
            r.setContentDescription(title + ": " + (now.get().startsWith("•") ? S.t("مكتوب") : now.get()));
        };
        r.setOnClickListener(x -> go.run());
        return r;
    }

    private Row button(String words, Runnable go) {
        Row r = new Row(30, rowH);
        r.bare(words);
        r.setOnClickListener(v -> go.run());
        return r;
    }

    private void toast(String s) { android.widget.Toast.makeText(this, s, android.widget.Toast.LENGTH_LONG).show(); }

    /** the family PIN once for this page, when one is set (the home's own guard may have asked it already) */
    private void pin(final Runnable go) {
        if (passed || !Parental.state(this).pinSet || Parental.SESSION.has(ParentalPolicy.OWN_SETTINGS)) { go.run(); return; }
        pinAlways(() -> { passed = true; go.run(); });
    }

    private void pinAlways(final Runnable go) {
        if (!Parental.state(this).pinSet) { go.run(); return; }
        Parental.confirm(this, Parental.adhanFirst(this), S.t("وضع الضيوف"), go, () -> { });
    }
}
