package sa.urtv.home;

import android.app.Activity;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

import sa.urtv.home.phone.PhoneControl;
import sa.urtv.home.phone.PhoneHost;
import sa.urtv.home.phone.Pairing;
import sa.urtv.home.phone.PrivateScreen;
import sa.urtv.home.phone.QrCode;
import sa.urtv.home.phone.QrView;
import sa.urtv.home.phone.Sessions;

/**
 * «تحكم من الجوال»: the owner's switch and the screen for it. Off, it only offers «تشغيل»; nothing listens. On, it shows the QR code for the
 * pairing address (and the address with a 6-digit code under it), asks «جوال جديد يطلب التحكم» with سماح / رفض, lists «الجوالات المتصلة» with
 * إلغاء for each, and has «إيقاف التحكم من الجوال». Leaving this screen with no phone connected turns it off again. No dialogs, like
 * DockActivity: rows are built right-aligned by hand. Opened from the screensaver's settings (behind the signature permission sa.urtv.home.OPEN_PHONE) or from «محفظتي».
 * It is a PrivateScreen: keys sent from a phone never reach it, so a phone can't press سماح for another one.
 */
public class PhoneActivity extends Activity implements PrivateScreen {
    /** «اللغة» (docs/ENGLISH.md): with Arabic the context itself, with English an English one */
    @Override protected void attachBaseContext(android.content.Context b) { super.attachBaseContext(S.box(b)); }

    private int GOLD, INK, TEXT, DIM, RED;   // from the glass look (colours(), before anything is drawn)
    private View ground;   // the page, with the photo behind it: 1 for one question in its box, 2 for words on the photo itself
    private int photo;
    private GlassStyle.Look look;
    /** from «محفظتي» («أسهل من الجوال»): the QR and the address open the phone's portfolio page (/m), which pairs the same way */
    static final String EXTRA_PORTFOLIO = "portfolio";
    private boolean portfolio;   // the extra asked for «محفظتي»'s view; shown only once the window is open (portfolioShown)
    /** 4.4 from «نسخة احتياطية»: the QR and the address open the phone's backup page (/b), which pairs the same way; it holds nothing secret */
    static final String EXTRA_BACKUP = "backup";
    private boolean backup;
    private boolean managing, switching, online;
    private String offerUrl, shownCode, selected;
    /** 4.5: the code of a linked phone stands here and nothing is over it (LinkedControl.shown) */
    static volatile boolean codeInFront;
    private boolean asking;      // the PIN keypad (for «محفظتي», or for allowing a phone) is on the screen
    /** 4.5 from «وضع الضيوف»: the QR and the address open the page where its Wi-Fi is typed (/g), which pairs the same way */
    static final String EXTRA_GUESTS = "guests";
    private boolean guests;
    /** 4.5 «ختمة البيت»: the code opens its page on the phone */
    static final String EXTRA_KHATMA = "khatma";
    private boolean khatma;
    /** 4.4 «اعرضها على التلفزيون»: the code opens the page that shows the phone's photos (/s) */
    static final String EXTRA_SHOW = "show";
    private boolean show;
    /** 4.4: opened from the guests' screen: the phone let in here may show its own photos and nothing else, and this page tells nothing of the family's phones */
    private boolean guestDoor;

    private PhoneControl control;
    private LinearLayout col;
    private TextView countdown;
    private String shownToken = "";
    private boolean left;   // the person left this screen (Home, another app): not the screensaver coming over it
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            update();
            main.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Digits.init(this);
        control = PhoneHost.get(this);
        portfolio = getIntent().getBooleanExtra(EXTRA_PORTFOLIO, false);
        backup = getIntent().getBooleanExtra(EXTRA_BACKUP, false);
        guests = getIntent().getBooleanExtra(EXTRA_GUESTS, false);
        khatma = getIntent().getBooleanExtra(EXTRA_KHATMA, false);
        show = getIntent().getBooleanExtra(EXTRA_SHOW, false) || "اعرض صورك على التلفزيون".equals(getIntent().getStringExtra("row"));
        guestDoor = show && Guests.on(this);
        control.setOnSessionEnd(Portfolio::closeEditing);   // a phone revoked, logged out or control stopped: «محفظتي»'s window closes
        control.setPinGate(new sa.urtv.home.phone.PinStoreGate(Parental.pin(this), android.os.SystemClock::elapsedRealtime));   // with a family PIN, the phone's changes ask for it (same lockout as the TV's keypad)
        ScrollView scroll = new ScrollView(this);
        ground = scroll;
        look = GlassSource.look(this);   // the glass look; its photo comes with what the page shows (render)
        colours();
        scroll.setVerticalScrollBarEnabled(false);
        FrameLayout frame = new FrameLayout(this);
        scroll.addView(frame);
        col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        int safe = Math.round(getResources().getDisplayMetrics().heightPixels * 0.05f);   // 4.3.2: the 5 % safe area (the title's top was at y 40 of 1080)
        col.setPadding(0, Math.max(dp(28), safe), 0, Math.max(dp(16), safe));
        // wide enough for the code's two columns (the QR beside the address and the code) on one TV screen, no scrolling
        int wide = Math.min(Math.round(getResources().getDisplayMetrics().widthPixels / getResources().getDisplayMetrics().density) - 96, 1000);
        scroll.setFillViewport(true);
        frame.addView(col, new FrameLayout.LayoutParams(dp(wide), -2, Gravity.CENTER));   // a short question in the middle of the screen
        scroll.setLayoutDirection(Dir.layout());   // its buttons and D-pad ids are right-to-left (English: left-to-right, ids swapped): pinned, so a TV set to the other language does not mirror them
        setContentView(scroll);
    }

    @Override
    protected void onResume() {
        super.onResume();
        left = false;
        if (guestDoor && !GuestsNow.photos(this)) { finish(); return; }   // the guests left, or the family turned it off
        if (portfolio) authorizePortfolio();   // the extra is a wish: «محفظتي» opens only as its own tab would (the PIN, with «اقفل محفظتي»)
        PhoneHost.setUi(new Runnable() {
            @Override public void run() { runOnUiThread(new Runnable() { @Override public void run() { render(); } }); }
        });
        render();
        main.postDelayed(tick, 1000);
    }

    @Override
    protected void onPause() {
        super.onPause();
        keepAwake(false);
        cancelLink();
        managing = false; selected = null;
        main.removeCallbacks(tick);
        PhoneHost.setUi(null);
        if (asking) {   // the keypad goes with the screen; coming back asks again
            PinPrompt.dismiss(this);
            asking = false;
        }
        // the code is shown only here: leaving with nobody connected turns it off, so nothing keeps listening for a code nobody can see.
        // The screensaver coming over it is not leaving (the TV test of 159: it came while a phone was pairing and switched control off): Android
        // starts the dream without the user-leaving hint, so control stays on and the code is there again on the way back; the «unused» stop
        // after 15 minutes still applies.
        if (control.isOn() && control.phones().isEmpty() && (left || isFinishing())) {
            control.withdrawOffer();
            control.stop("owner");
        }
    }

    /**
     * «محفظتي» from this screen: never on the extra alone (any caller can set it). Already opened by the owner on the TV (the tab, «أسهل من
     * الجوال»): shown as it is. With «اقفل محفظتي» and a PIN: the PIN first, here; cancelled, the plain phone view, nothing opened. Otherwise
     * this screen on the TV opens it, as the tab itself would.
     */
    private void authorizePortfolio() {
        if (asking) return;
        int entry = PortfolioWindow.entry(Portfolio.editing(Portfolio.now()), Portfolio.locked(this), Parental.state(this).pinSet);
        if (entry == PortfolioWindow.OPEN) Portfolio.openEditing(Portfolio.now());
        if (entry != PortfolioWindow.ASK) return;
        asking = true;
        Parental.confirm(this, Parental.adhanFirst(this), S.n("محفظتي"), () -> {
            asking = false;
            Portfolio.openEditing(Portfolio.now());
            render();
        }, () -> {
            asking = false;
            portfolio = false;   // cancelled: the plain phone view; the window stays shut
            render();
        });
    }

    /** R-1217: with a family PIN, «سماح» for a new phone asks for it: a child with the TV's remote and a phone can't allow that phone. Only the phone that was asked about. */
    private void allow(String id) {
        if (asking) return;
        if (guestDoor) { control.approve(id, true); return; }   // no PIN: the family said yes to guests' photos, and this phone can do nothing else
        if (!Parental.state(this).pinSet) { control.approve(id); return; }
        asking = true;
        Parental.confirm(this, Parental.adhanFirst(this), S.n("تحكم من الجوال"), () -> {
            asking = false;
            control.approve(id);
            render();
        }, () -> {
            asking = false;
            render();
        });
    }

    /** The portfolio's view (/m) only while its window is open: the extra alone never shows it. */
    private boolean portfolioShown() { return portfolio && Portfolio.editing(Portfolio.now()); }

    /** Home, or another app started over this screen by the person: Android's user-leaving hint (never for the screensaver). */
    @Override
    protected void onUserLeaveHint() {
        super.onUserLeaveHint();
        left = true;
    }

    // ---------------------------------------------------------------- screen

    /**
     * The screensaver must not start while the code is on screen or a phone waits for «سماح / رفض» (it closed this screen and switched phone control off
     * in the TV test): the window keeps the screen awake while phone control is on and this screen is shown, and never otherwise.
     */
    private void keepAwake(boolean on) {
        if (on) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    /** R-839: the settings open this page from two rows; it has the name of the one pressed */
    private String name() {
        if (show) return S.t("اعرض صورك على التلفزيون");
        String row = getIntent().getStringExtra("row");
        return "أضف صوري من الجوال".equals(row) ? S.t("أضف صوري من الجوال") : "الجوالات المسموح لها".equals(row) ? S.t("الجوالات المسموح لها") : S.t("تحكم من الجوال");
    }

    private void render() {
        keepAwake(control.isOn() || offerUrl != null);
        if (photo != (control.isOn() ? 2 : 1)) {   // one question in its box, or words on the photo itself
            photo = control.isOn() ? 2 : 1;
            if (photo == 1) GlassSource.behindBox(this, ground); else GlassSource.page(this, ground);
        }
        col.removeAllViews();
        drawn++;
        aboutTv = false;
        shownToken = "";
        if (managing) { linkedRows(); return; }
        if (control.isOn()) col.addView(text(name(), 26, "Medium", TEXT, Dir.start()), right(0));
        View focus;
        LinearLayout under = col;   // where the way to the linked phones stands: beside the words while the control is off, for both cards have to fit on one screen
        if (!control.isOn()) {
            LinearLayout[] two = question(R.drawable.ic_phone, name());
            two[0].addView(text(S.t("يشتغل على شبكة بيتك فقط، ولا يبدأ إلا إذا ضغطت تشغيل. ويوقف وحده بعد آخر جوال."),
                17, "Regular", DIM, Dir.start()), right(dp(8)));
            two[0].addView(text(S.t("اضغط تشغيل ويطلع لك رمز: امسحه بكاميرا الجوال، ثم اضغط سماح هنا."), 17, "Regular", DIM, Dir.start()), right(0));
            String why = control.lastStop();
            if (!why.isEmpty()) two[1].addView(text(stopText(why), 14, "Medium", GOLD, Dir.start()), right(dp(14)));
            focus = button(S.t("تشغيل"), GOLD, new View.OnClickListener() {
                @Override public void onClick(View v) { turnOn(); }
            });
            two[1].addView(focus, button());
            under = two[1];
            if (!portfolio && !backup && !show && !guests && !khatma) thisTv();
        } else {
            focus = renderOn();
        }
        if (!portfolio && !backup && !show && control.pending() == null) {
            LinkedControl link = LinkedControl.get();
            boolean parent = false;
            if (link != null) for (LinkedPhones.Phone p : link.phones.list()) parent |= link.phones.parent(p.id);
            String title = parent ? S.t("الجوالات المرتبطة بالموقع، فيه جوال للوالدين") : S.t("ربط الجوال بالموقع");
            under.addView(button(title, GOLD, v -> authorizeLink(() -> { managing = true; render(); })), button());
        }
        if (!control.isOn()) fitScreen();
        if (focus != null && !asking) {   // never under the PIN keypad
            final View f = focus;
            f.post(new Runnable() { @Override public void run() { f.requestFocus(); } });
        }
    }

    private void authorizeLink(Runnable accepted) {
        if (!Parental.pin(this).isSet()) { accepted.run(); return; }
        asking = true;
        Parental.confirm(this, Parental.adhanFirst(this), S.n("ربط الجوال بالموقع"), () -> {
            asking = false;
            if (!left && !isFinishing() && !isDestroyed()) accepted.run();
        }, () -> { asking = false; render(); });
    }

    private void cancelLink() {
        codeInFront = false;
        LinkedControl link = LinkedControl.get();
        if (link != null && offerUrl != null) link.phones.cancel();
        offerUrl = shownCode = null;
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
    }

    /** 4.5: another window came over the code (an assistant, a question of the TV's): it is covered, and ends */
    @Override public void onWindowFocusChanged(boolean has) {
        super.onWindowFocusChanged(has);
        LinkedControl link = has ? null : LinkedControl.get();
        if (link != null && offerUrl != null) { codeInFront = false; link.phones.cancel(); }   // the page draws itself again within the second (update())
    }

    @Override public void onBackPressed() {
        if (!managing) { super.onBackPressed(); return; }
        if (offerUrl == null && selected == null) managing = false;
        selected = null;
        cancelLink();
        render();
    }

    private void linkButton(LinearLayout col, String title, Runnable run) {
        col.addView(button(title, GOLD, v -> { if (!switching && !asking) run.run(); }), button());
    }

    private void linkedRows() {
        LinkedControl link = LinkedControl.get();
        online = link != null && link.online();
        LinearLayout[] box = question(R.drawable.ic_phone, S.t("ربط الجوال بالموقع"));
        LinearLayout words = box[0], buttons = box[1];
        if (link != null && offerUrl != null) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
            shownCode = link.phones.code();
            linkButton(buttons, S.t("إلغاء"), this::onBackPressed);
            if (shownCode == null) {
                words.addView(text(S.t("امسح الرمز بجوالك خلال دقيقتين"), 17, "Regular", TEXT, Dir.start()));
                QrView qr = new QrView(this);
                qr.setCode(QrCode.encode(offerUrl));
                words.addView(qr, new LinearLayout.LayoutParams(dp(240), dp(240)));
            } else {
                words.addView(text(S.t("تأكد أن الرقم نفسه على الجوال"), 17, "Regular", TEXT, Dir.start()));
                words.addView(text(ltr(spaced(shownCode)), 38, "Medium", GOLD, Dir.start()));
                String code = shownCode;
                linkButton(buttons, S.t("الرقم صحيح، اربط الجوال"), () -> {
                    List<LinkedPhones.Phone> had = link.phones.list();
                    if (!link.phones.approve(code)) toast(S.t("ما اشتغل، جرّب مرة ثانية"));
                    else for (LinkedPhones.Phone p : link.phones.list()) if (!had.contains(p)) selected = p.id;   // what it may do is asked right away
                    cancelLink(); render();
                });
            }
        } else if (link != null && selected != null) {
            for (LinkedPhones.Phone p : link.phones.list()) if (p.id.equals(selected)) {
                android.widget.EditText name = new android.widget.EditText(this);
                name.setTypeface(OurFace.of(this, OurFace.REGULAR)); name.setText(p.name); name.setTextColor(TEXT); name.setSingleLine(true);
                name.setGravity(Dir.start()); name.setBackground(GlassPaint.panel(this, look, 14));
                name.setPadding(dp(12), dp(8), dp(12), dp(8));
                name.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
                words.addView(text(S.t("اسم الجوال على هذا التلفزيون فقط"), 16, "Regular", DIM, Dir.start()));
                words.addView(name, right(dp(10)));
                words.addView(text(S.t("الآيفون ما يوصل للتلفزيون مباشرة. إذا جوالك آيفون، اسمح له بالتحكم من أي مكان."), 16, "Regular", DIM, Dir.start()), right(dp(10)));
                boolean parent = link.phones.parent(p.id);
                linkButton(buttons, S.t("حفظ الاسم"), () -> changePhone(link, p, name.getText().toString(), parent, p.away));
                linkButton(buttons, p.away ? S.t("خلّ التحكم في البيت فقط") : S.t("اسمح بالتحكم من أي مكان"),
                        () -> changePhone(link, p, p.name, parent, !p.away));
                linkButton(buttons, parent ? S.t("إلغاء صلاحية الوالدين") : S.t("إعطاء صلاحية الوالدين"), () -> {
                    if (parent) changePhone(link, p, p.name, false, p.away);
                    else if (!Parental.pin(this).isSet()) toast(S.t("حط رمز للوالدين أول"));
                    else authorizeLink(() -> changePhone(link, p, p.name, true, p.away));
                });
                linkButton(buttons, S.t("إزالة هذا الجوال"), () -> {
                    if (!link.phones.remove(p.id)) toast(S.t("ما اشتغل، جرّب مرة ثانية"));
                    selected = null; render();
                });
            }
        } else {
            String hint = link == null ? S.t("اربط جوالك مرة وحدة. التحكم في البيت، وصلاحية الوالدين من أي مكان.")
                    : online ? S.t("التلفزيون متصل بالموقع") : S.t("التلفزيون ما اتصل بالموقع");
            words.addView(text(hint, 17, "Regular", DIM, Dir.start()));
            linkButton(buttons, link == null ? S.t("تشغيل الربط بالموقع") : S.t("إيقاف الربط بالموقع"), () -> {
                switching = true;
                LinkedControl.switchTo(this, link == null, () -> {
                    switching = false;
                    if (isDestroyed() || isFinishing()) return;
                    if (link == null && LinkedControl.get() == null) toast(S.t("ما اشتغل، جرّب مرة ثانية"));
                    render();
                });
            });
            if (link != null) {
                if (online) linkButton(buttons, S.t("ربط جوال جديد"), () -> {
                    codeInFront = true;
                    offerUrl = link.phones.begin();
                    codeInFront = offerUrl != null;
                    if (offerUrl == null) toast(S.t("ما اشتغل، جرّب مرة ثانية"));
                    render();
                });
                for (LinkedPhones.Phone p : link.phones.list()) {
                    String label = p.name + (link.phones.parent(p.id) ? S.t(" (للوالدين)") : "");
                    linkButton(col, label, () -> { selected = p.id; render(); });
                }
                if (!link.phones.list().isEmpty()) linkButton(col, S.t("إزالة كل الجوالات"), () -> {
                    if (!link.phones.remove(null)) toast(S.t("ما اشتغل، جرّب مرة ثانية"));
                    render();
                });
            }
        }
        if (buttons.getChildCount() > 0) buttons.getChildAt(0).requestFocus();
    }

    private void changePhone(LinkedControl link, LinkedPhones.Phone p, String name, boolean parent, boolean away) {
        if (!link.phones.change(p.id, name, parent, away)) toast(S.t("ما اشتغل، جرّب مرة ثانية"));
        render();
    }

    private View renderOn() {
        PhoneControl.Pending pending = control.pending();
        List<Sessions.Info> phones = control.phones();
        View focus = null;
        LinearLayout below = col;   // where the phones and «إيقاف» go: under the code, in the right column, when the code is shown
        if (pending != null && pending.waiting()) {
            LinearLayout[] two = question(R.drawable.ic_phone, guestDoor ? S.t("جوال يبي يعرض صوره هنا") : S.t("جوال جديد يطلب التحكم"));
            two[0].addView(text(guestDoor ? S.t("يعرض صوره وبس، وما يشوف ولا يغيّر شي ثاني.") : S.t("العنوان: %s. اضغط سماح فقط إذا كان هذا جوالك.", ltr(pending.ip)), 17, "Regular", TEXT, Dir.start()), right(0));
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            View deny = button(S.t("رفض"), RED, new View.OnClickListener() {
                @Override public void onClick(View v) { control.deny(); }
            });
            View allow = button(S.t("سماح"), GOLD, new View.OnClickListener() {
                @Override public void onClick(View v) { allow(pending.id); }
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(52), 1f);
            p.setMarginEnd(dp(12));   // the screen is pinned right-to-left (English left-to-right): the end is between the two buttons
            row.addView(allow, p);   // the start button first: the screen reads right to left (English: left to right)
            row.addView(deny, new LinearLayout.LayoutParams(0, dp(52), 1f));
            two[1].addView(row, button());
            focus = deny;   // the safe answer is the one under a stray press
            if (Dir.rtl()) deny.setNextFocusRightId(allow.getId()); else deny.setNextFocusLeftId(allow.getId());
            if (Dir.rtl()) allow.setNextFocusLeftId(deny.getId()); else allow.setNextFocusRightId(deny.getId());
        } else {
            Pairing.Offer o = control.offer();
            if (o == null) {
                col.addView(text(control.pairingLocked() ? S.t("الرمز انكتب غلط خمس مرات، ووقّفنا إضافة الجوالات. الجوال المتصل شغّال مثل ما هو. تبي تضيف جوال؟ أوقف التحكم وشغّله من جديد.")
                        : control.lastStop().isEmpty() ? S.t("ما فيه رمز جاهز.") : stopText(control.lastStop()), 16, "Medium", GOLD, Dir.start()), right(dp(14)));
            } else {
                // one page, two columns (the owner, on the TV test: no scrolling, the address and the code stand out): on the right the
                // address and the 6-digit code each in their own large box, the countdown, the phones and «إيقاف»; on the left the QR code
                shownToken = o.token;
                LinearLayout body = new LinearLayout(this);
                body.setOrientation(LinearLayout.HORIZONTAL);   // right to left, as the screen: the first column is the right one
                LinearLayout info = new LinearLayout(this);
                info.setOrientation(LinearLayout.VERTICAL);
                info.addView(text(S.t("افتح هذا العنوان في متصفح الجوال"), 15, "Regular", DIM, Dir.start()), right(dp(6)));
                info.addView(boxed(ltr(control.address() + (portfolioShown() ? "/m" : backup ? "/b" : guests ? "/g" : khatma ? "/k" : show ? "/s" : "/p")), 28, GOLD, 0f), right(dp(14)));
                info.addView(text(S.t("واكتب هذا الرمز"), 15, "Regular", DIM, Dir.start()), right(dp(6)));
                info.addView(boxed(ltr(spaced(o.code)), 48, TEXT, 0.08f), right(dp(8)));
                countdown = text("", 13, "Regular", DIM, Dir.start());
                info.addView(countdown, right(dp(14)));
                below = info;
                body.addView(info, new LinearLayout.LayoutParams(0, -2, 1f));
                LinearLayout qrCol = new LinearLayout(this);
                qrCol.setOrientation(LinearLayout.VERTICAL);
                qrCol.setGravity(Gravity.CENTER_HORIZONTAL);
                qrCol.addView(text(S.t("أو امسح الرمز بكاميرا الجوال"), 15, "Regular", DIM, Gravity.CENTER), new LinearLayout.LayoutParams(-1, -2));
                QrView qr = new QrView(this);
                qr.setCode(QrCode.encode(portfolioShown() ? control.pairUrl(o).replace("/p#", "/m#") : backup ? control.pairUrl(o).replace("/p#", "/b#") : guests ? control.pairUrl(o).replace("/p#", "/g#") : khatma ? control.pairUrl(o).replace("/p#", "/k#") : show ? control.pairUrl(o).replace("/p#", "/s#") : control.pairUrl(o)));
                LinearLayout.LayoutParams qp = new LinearLayout.LayoutParams(dp(240), dp(240));
                qp.topMargin = dp(8);
                qrCol.addView(qr, qp);
                // 4.4 beta 3 (a user: the QR opened «لا يمكن الوصول إلى هذا الموقع», the same link typed worked): the phone's camera can open it in
                // its own browser or ask for https; the way that always works, said under the code
                LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(-1, -2);
                hp.topMargin = dp(8);
                qrCol.addView(text(S.t("ما فتح؟ افتح متصفح الجوال واكتب العنوان بنفسك"), 13, "Regular", DIM, Gravity.CENTER), hp);
                LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(dp(280), -2);
                cp.setMarginStart(dp(36));
                body.addView(qrCol, cp);
                col.addView(body, right(dp(8)));
                update();
            }
        }

        if (guestDoor) {   // the family's phones, and the stop that is theirs too, are not a guest's
            View back = button(S.t("رجوع"), TEXT, new View.OnClickListener() {
                @Override public void onClick(View v) { finish(); }
            });
            LinearLayout.LayoutParams bp = button();
            bp.topMargin = dp(8);
            below.addView(back, bp);
            return focus != null ? focus : back;
        }
        boolean list = !show || !phones.isEmpty();   // the photos' page says it only when there is one
        if (list) below.addView(text(S.t("الجوالات المتصلة"), 16, "Medium", GOLD, Dir.start()), right(dp(4)));
        if (list && phones.isEmpty()) below.addView(text(S.t("ما فيه جوال متصل."), 14, "Regular", DIM, Dir.start()), right(dp(8)));
        int n = 0;
        for (final Sessions.Info s : phones) {
            n++;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            View cancel = button(S.t("إلغاء"), RED, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    control.revoke(s.id);
                    toast(S.t("انفصل الجوال"));
                }
            });
            row.addView(cancel, new LinearLayout.LayoutParams(dp(110), dp(46)));
            TextView label = text(S.t("جوال %s، %s", Digits.of(String.valueOf(n)), ltr(s.ip)), 16, "Medium", TEXT, Dir.start());
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
            lp.setMarginStart(dp(4));
            row.addView(label, lp);
            below.addView(row, rowParams());
            if (focus == null) focus = cancel;
        }
        View stop = button(S.t("إيقاف التحكم من الجوال"), RED, new View.OnClickListener() {
            @Override public void onClick(View v) {
                control.withdrawOffer();
                control.stop("owner");
            }
        });
        LinearLayout.LayoutParams sp = button();
        sp.topMargin = below == col ? dp(18) : dp(4);
        below.addView(stop, sp);
        if (focus == null) focus = stop;
        if (!show) col.addView(text(S.t("الجلسة تنتهي بعد %s دقيقة بدون استخدام، أو %s ساعات بالكثير، وما ينحفظ شي بعد إعادة التشغيل.", Digits.of("30"), Digits.of("4")), 12, "Regular", DIM, Dir.start()), right(dp(6)));
        return focus;
    }

    /** Once a second: the countdown of the code, and a new code when it ran out. */
    private void update() {
        if (guestDoor && !GuestsNow.photos(this)) { finish(); return; }
        if (aboutTv && !asking && (Guests.on(this) || Videos.children(this))) { render(); return; }   // R-1921: guests came, or children's time began, while the page stood open
        if (managing) {
            LinkedControl link = LinkedControl.get();
            if (link != null && offerUrl != null && !link.phones.offering()) { cancelLink(); render(); }
            else if (link != null && !asking && (online != link.online() && selected == null || !java.util.Objects.equals(shownCode, link.phones.code()))) render();
            return;
        }
        if (!control.isOn()) return;
        Pairing.Offer o = control.offer();
        if (o == null) return;
        if (!shownToken.isEmpty() && !o.token.equals(shownToken) && control.pending() == null) { render(); return; }
        if (countdown != null) {
            long left = Math.max(0, (o.expiresAt - android.os.SystemClock.elapsedRealtime()) / 1000);
            countdown.setText(S.t("ينتهي هذا الرمز بعد %s ويتجدد وحده، ويصلح لجوال واحد مرة واحدة.", Digits.of(String.format(java.util.Locale.ROOT, "%d:%02d", left / 60, left % 60))));
        }
    }

    private int drawn;   // R-1921: which drawing of the page this is: a late answer for an older one changes nothing
    private boolean aboutTv;   // «هذا التلفزيون» is on the page
    private boolean turning;   // «تشغيل» was pressed and the address is being read

    /**
     * R-1895: for whoever links a phone's own app or a computer to this TV: its name and its address at home, the way to Android's developer options, and how a phone's permission is taken back there.
     * Only shown: nothing is kept, sent or turned on. Not for guests, and not in children's time.
     */
    private void thisTv() {
        if (Guests.on(this) || Videos.children(this)) return;
        aboutTv = true;
        final int mine = drawn;
        LinearLayout[] two = question(R.drawable.ic_tv, S.t("هذا التلفزيون"));
        final TextView line = text(name(tvName()), 17, "Regular", TEXT, Dir.start()), at = text("", 32, "Medium", TEXT, Dir.start());
        two[0].addView(line, right(dp(2)));
        at.setSingleLine(true);
        two[0].addView(at, right(0));
        LinearLayout.LayoutParams last = right(0);
        last.topMargin = dp(8);
        two[0].addView(text(S.t("تبي تلغي سماح جوال؟ في خيارات المطوّر اختر إلغاء تراخيص تصحيح USB، وينلغي السماح للكل."), 14, "Regular", DIM, Dir.start()), last);
        two[1].addView(button(S.t("افتح خيارات المطوّر"), GOLD, v -> openDeveloper()), button());
        new Thread(() -> {   // the system is asked which network is the TV's own
            final byte[] home = PhoneHost.address(this);
            runOnUiThread(() -> {
                if (isDestroyed() || mine != drawn) return;
                line.setText(home == null ? S.t("%s مو متصل بشبكة البيت، فما له عنوان.", name(tvName())) : S.t("اسمه %s، وعنوانه في شبكة بيتك:", name(tvName())));
                at.setText(home == null ? "" : ltr(PhoneNames.address(home)));
                at.setVisibility(home == null ? View.GONE : View.VISIBLE);
                fitScreen();
            });
        }, "tv-address").start();
    }

    /** behind the lock of the TV's settings and the lock of the settings app itself (R-1921), as every other way there */
    private void openDeveloper() {
        if (asking) return;
        android.content.Intent all = new android.content.Intent(android.provider.Settings.ACTION_SETTINGS);
        android.content.ComponentName app = all.resolveActivity(getPackageManager());
        asking = true;   // the PIN's keypad goes with the page
        Parental.guard(this, Parental.adhanFirst(this), S.t("إعدادات التلفزيون"), ParentalPolicy.targets(ParentalPolicy.PILL_TV_SETTINGS, app == null ? null : app.getPackageName()), () -> {
            asking = false;
            try { startActivity(new android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)); }
            catch (RuntimeException e) { try { startActivity(all); } catch (RuntimeException ignored) { } }
        }, () -> asking = false);
    }

    /** the two cards and the button stand on one screen at every «مكان جلوسك»: first the cards' room above and below gives way, then the lines become smaller; the titles and the address keep their size */
    private void fitScreen() {
        android.util.DisplayMetrics m = getResources().getDisplayMetrics();
        int wide = View.MeasureSpec.makeMeasureSpec(col.getLayoutParams().width, View.MeasureSpec.EXACTLY), any = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED);
        for (int i = 0; i < 12; i++) {
            col.measure(wide, any);
            if (col.getMeasuredHeight() <= m.heightPixels) return;
            if (i == 0) for (int k = 0; k < col.getChildCount(); k++) { View q = col.getChildAt(k); q.setPadding(q.getPaddingLeft(), dp(16), q.getPaddingRight(), dp(12)); }
            else smaller(col);
        }
    }

    private void smaller(ViewGroup g) {
        for (int i = 0; i < g.getChildCount(); i++) {
            View v = g.getChildAt(i);
            if (v instanceof ViewGroup) smaller((ViewGroup) v);
            else if (v instanceof TextView && ((TextView) v).getTextSize() < dp(26)) ((TextView) v).setTextSize(TypedValue.COMPLEX_UNIT_PX, ((TextView) v).getTextSize() * 0.96f);
        }
    }

    /** the name the person gave the TV in Android's settings (what a phone sees), else its model */
    private String tvName() {
        String n = null;
        try { n = android.provider.Settings.Global.getString(getContentResolver(), "device_name"); } catch (RuntimeException ignored) { }
        return PhoneNames.tv(n, android.os.Build.MODEL);
    }

    /** a name inside a line of the other direction */
    private static String name(String s) { return "\u2068" + s + "\u2069"; }

    /** the address first, on a thread (the system is asked which network is the TV's own), then control, unless the person left meanwhile */
    private void turnOn() {
        if (turning) return;
        turning = true;
        new Thread(() -> {
            final byte[] at = PhoneHost.address(this);
            runOnUiThread(() -> { turning = false; if (!left && !isFinishing() && !isDestroyed()) turnOn(at); });
        }, "phone-address").start();
    }

    private void turnOn(byte[] address) {
        PhoneControl.Start r = PhoneHost.turnOn(this, address);
        if (r == PhoneControl.Start.NO_NETWORK) toast(S.t("وصّل التلفزيون بشبكة البيت أول، بالواي فاي أو بالكيبل"));
        else if (r == PhoneControl.Start.FAILED) toast(S.t("ما اشتغل، جرّب مرة ثانية"));
        render();
    }

    private static String stopText(String why) {
        switch (why) {
            case "locked": return S.t("وقف التحكم من الجوال: الرمز انكتب غلط خمس مرات.");
            case "ended": return S.t("وقف التحكم من الجوال: آخر جوال انتهى اتصاله.");
            case "unused": return S.t("وقف التحكم من الجوال: ما اتصل أي جوال.");
            default: return "";
        }
    }

    // ---------------------------------------------------------------- helpers

    /** a short question of this page (24 Dec 2026, picture 485): a low, wide box with its icon; the words' column, and the one for what to press beside it */
    private LinearLayout[] question(int icon, String title) {
        LinearLayout q = new LinearLayout(this);
        q.setGravity(Gravity.CENTER_VERTICAL);
        q.setPadding(dp(24), dp(28), dp(24), dp(20));
        q.setBackground(Wide.face(this, look));
        q.addView(Wide.icon(this, look, icon, 64));
        LinearLayout words = Wide.column(this), side = Wide.column(this);
        words.addView(Wide.hero(this, look, title), right(dp(8)));
        LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(0, -2, 1.2f), sp = new LinearLayout.LayoutParams(0, -2, 1f);
        wp.setMarginStart(dp(20));
        sp.setMarginStart(dp(32));
        q.addView(words, wp);
        q.addView(side, sp);
        col.addView(q, right(dp(16)));
        return new LinearLayout[] {words, side};
    }

    /** A value that must stand out (the address, the code): large, in a framed box of its own. */
    private TextView boxed(String s, float sp, int color, float spacing) {
        TextView t = text(s, sp, "Medium", color, Gravity.CENTER);
        t.setLetterSpacing(spacing);
        t.setPadding(dp(16), dp(10), dp(16), dp(12));
        t.setSingleLine(true);
        t.setBackground(GlassPaint.panel(this, look, 16));   // a glass panel of its own
        return t;
    }

    /** «123 456»: the six digits read in two halves. */
    static String spaced(String code) {
        return code != null && code.length() == 6 ? code.substring(0, 3) + " " + code.substring(3) : code;
    }

    /** Latin text (an address, a code) inside an Arabic line: kept in its own direction. */
    private static String ltr(String s) { return "⁦" + s + "⁩"; }

    private LinearLayout.LayoutParams button() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(52));
        p.bottomMargin = dp(8);
        return p;
    }

    /** a button: its word in the warning colour when {@code accent} is RED (stop, deny, cancel), the solid focus fill while focused */
    private View button(String label, final int accent, View.OnClickListener click) {
        final TextView p = text(label, 17, "Medium", accent == RED ? RED : TEXT, Gravity.CENTER);
        p.setFocusable(true);
        p.setClickable(true);
        p.setId(View.generateViewId());
        GlassPaint.card(p, look, 14);
        p.setOnClickListener(click);
        return p;
    }

    private TextView text(String s, float sp, String weight, int color, int gravity) {
        TextView t = new WordsText(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setGravity(gravity);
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

    /** this screen's colours from the look of now */
    private void colours() {
        GOLD = look.accent; INK = look.onFocus; TEXT = look.text; DIM = look.sub; RED = look.warn;
    }
}
