package sa.urtv.screensaver;

import android.graphics.Bitmap;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;

/**
 * «مين يلعب؟» (docs/GAMES-NUMBERS.md): the people of the home as faces with their names, opened from a game's start screen while the home's numbers are on. OK on a face puts that person in the next free
 * place (their number shows on the card), OK again takes them out; whoever is not here is a guest. «شخص جديد» is the last card. A step of the arrows changes two cards only, the drawings
 * are made in a thread of their own.
 */
final class HomeSeats {
    /** up to ten cards stand large in two rows of five; more of them in rows of six that go up and down with the focus */
    private int COLS = 6, ROWS = 3; private float W = 274, H = 186, STEP_X = 290.8f, STEP_Y = 200;
    private static final float X = 96, Y = 236;
    private final GameActivity a; private final int places; private final boolean first;
    private List<HomePeople.Person> people; private int at, top; private boolean done; private FrameLayout[] cells = new FrameLayout[0]; private FrameLayout foot;
    private final ExecutorService painter = Executors.newSingleThreadExecutor(); private volatile int drawn;

    /** what the key asks of the game: stay, close the page, or write a new name */
    static final int STAY = 0, CLOSE = 1, NEW = 2;

    HomeSeats(GameActivity a, int places) { this.a = a; this.places = Math.max(1, Math.min(HomePeople.SLOTS, places)); first = !HomeStore.told(a); HomeStore.setTold(a); people = HomeStore.read(a, HomePeople::all); }
    void close() { drawn = -1; painter.shutdownNow(); }

    private boolean room() { return people.size() < HomePeople.MOST; }
    private int count() { return people.size() + (room() ? 1 : 0); }
    private int placeOf(int i) { return i >= people.size() ? -1 : HomeStore.read(a, h -> { for (int k = 0; k < places; k++) if (h.slot(k) == people.get(i)) return k; return -1; }); }
    private int free() { return HomeStore.read(a, h -> { for (int k = 0; k < places; k++) if (h.slot(k) == null) return k; return -1; }); }

    /** somebody new was written: they sit down at once */
    void came(HomePeople.Person p) {
        people = HomeStore.read(a, HomePeople::all); at = Math.max(0, people.indexOf(p));
        if (placeOf(at) < 0) sit(at);
    }
    private boolean sit(int i) {
        int to = free(); if (to < 0) { if (places > 1) return false; to = 0; }
        final int place = to; HomeStore.change(a, h -> { h.sit(place, people.get(i).id); return null; }); HomeStore.seats(a); return true;
    }

    void draw() {
        final int mine = ++drawn; a.page(S.t("مين يلعب؟"), places == 1 ? null : S.t("%s أماكن", a.num(places)));
        boolean big = count() <= 10; COLS = big ? 5 : 6; ROWS = big ? 2 : 3; W = big ? 330 : 274; H = big ? 270 : 186; STEP_X = big ? 349.5f : 290.8f; STEP_Y = big ? 288 : 200;
        top = Math.max(0, Math.min(top, at / COLS)); if (at / COLS >= top + ROWS) top = at / COLS - ROWS + 1;
        cells = new FrameLayout[count()];
        for (int i = top * COLS; i < Math.min(count(), (top + ROWS) * COLS); i++) {
            FrameLayout f = cells[i] = new FrameLayout(a); boolean add = i >= people.size(); String name = add ? S.t("شخص جديد") : people.get(i).name; boolean face = !add && a.scene.on();
            if (face) {
                ImageView v = new ImageView(a); v.setScaleType(ImageView.ScaleType.FIT_CENTER); v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(a.px(big ? 220 : 150), a.px(big ? 184 : 120), Gravity.CENTER_HORIZONTAL | Gravity.TOP); p.topMargin = a.px(12); f.addView(v, p);
                final int look = GamePeople.look(GamePeople.index(people.get(i).look), GamePeople.tone(people.get(i).look));
                try { painter.execute(() -> { if (mine != drawn) return; Bitmap b = a.scene.art().person(look, GamePeople.CALM, a.px(big ? 176 : 116)); a.runOnUiThread(() -> { if (mine == drawn && b != null && !b.isRecycled()) v.setImageBitmap(b); }); }); }
                catch (RejectedExecutionException closed) { /* the page is gone */ }
            }
            TextView n = a.centered(a.clip(name, big ? 46 : 38, W - 24), a.fitLine(name, big ? 46 : 38, W - 24), GameLook.WHITE, true); n.setSingleLine(true); n.setTag("name");
            FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-1, a.px(face ? big ? 68 : 56 : H), Gravity.BOTTOM); f.addView(n, p); if (face) p.bottomMargin = a.px(4);
            TextView k = a.centered("", 30, GameLook.WORD, true); k.setTag("place"); FrameLayout.LayoutParams kp = new FrameLayout.LayoutParams(a.px(50), a.px(50), Gravity.TOP | Gravity.START); kp.setMarginStart(a.px(12)); kp.topMargin = a.px(12); f.addView(k, kp);
            f.setLayoutDirection(Dir.layout()); a.root.addView(f, a.at(W, H, X + i % COLS * STEP_X, Y + (i / COLS - top) * STEP_Y)); look(i);
        }
        if (top > 0) a.root.addView(a.centered("▲", 34, GameLook.LAMP, true), a.at(64, 40, 24, 240));
        if ((top + ROWS) * COLS < count()) a.root.addView(a.centered("▼", 34, GameLook.LAMP, true), a.at(64, 40, 24, 790));
        foot = new FrameLayout(a); foot.setLayoutDirection(Dir.layout()); a.root.addView(foot, a.at(1728, 110, 96, 852)); foot();
        a.hints("◀ ▶ ▲ ▼", S.t("الاختيار"), S.t("اختيار"), S.t("يلعب أو ما يلعب"), S.t("رجوع"), S.t("تم"));
    }
    /** a card: warm white with dark words in focus, saffron for who plays, glass for the others */
    private void look(int i) {
        if (i >= cells.length || cells[i] == null) return;
        boolean focus = !done && i == at; int place = placeOf(i), fill = focus ? GameLook.CARD : place >= 0 ? GameLook.GOLD : GameLook.soft(GameLook.WORD, 0x80);
        cells[i].setBackground(a.round(fill, 30));
        TextView n = cells[i].findViewWithTag("name"), k = cells[i].findViewWithTag("place"); n.setTextColor(focus || place >= 0 ? GameLook.WORD : GameLook.WHITE);
        k.setVisibility(place >= 0 ? View.VISIBLE : View.GONE); if (place >= 0) { k.setText(a.num(place + 1)); GradientDrawable g = a.round(focus ? GameLook.GOLD : GameLook.CARD, 16); k.setBackground(g); }
        String name = n.getText().toString(); cells[i].setContentDescription(place >= 0 ? name + ", " + a.num(place + 1) : name);
    }
    private void foot() {
        foot.removeAllViews(); TextView b = a.centered(S.t("تم"), 48, GameLook.WORD, true); b.setBackground(a.round(done ? GameLook.CARD : GameLook.GOLD, 28)); b.setAlpha(1f); foot.addView(b, a.at(360, 100, 0, 5));
        int guests = 0; for (int k = 0; k < places; k++) { final int j = k; if (HomeStore.read(a, h -> h.slot(j) == null)) guests++; }
        String say = first ? S.t("خلّوا نفس الاسم كل مرة، عشان أرقامكم تبقى لكم") : guests == places ? S.t("اضغطوا على أسمائكم") : guests > 0 ? S.t("الباقي ضيوف، يلعبون بدون أرقام") : null;
        if (say != null) { TextView t = a.text(say, a.fitLine(say, 42, 1300), GameLook.LAMP, true); t.setSingleLine(true); t.setGravity(Gravity.CENTER_VERTICAL); foot.addView(t, a.at(1320, 100, 396, 5)); }
    }

    int key(boolean back, boolean ok, int dx, int dy) {
        if (back || ok && done) return CLOSE;
        if (ok) {
            if (at >= people.size()) return NEW;
            int place = placeOf(at);
            if (place >= 0) { HomeStore.change(a, h -> { h.sit(place, ""); return null; }); HomeStore.seats(a); }
            else if (!sit(at)) { a.toast(S.t("الأماكن كاملة، شيلوا واحد أول")); return STAY; }
            for (int i = 0; i < cells.length; i++) look(i); foot(); return STAY;
        }
        int was = at;
        if (done) { if (dy < 0) { done = false; look(at); foot(); } return STAY; }
        if (dy > 0 && at / COLS >= (count() - 1) / COLS) { done = true; look(at); foot(); return STAY; }
        if (dy != 0) { int to = at + (dy > 0 ? COLS : -COLS); if (to >= 0) at = Math.min(to, count() - 1); }
        else at = Math.max(0, Math.min(count() - 1, at + dx));
        if (at / COLS < top || at / COLS >= top + ROWS) { a.redraw(); return STAY; }
        look(was); look(at); return STAY;
    }
}
