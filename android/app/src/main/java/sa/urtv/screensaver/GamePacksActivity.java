package sa.urtv.screensaver;

import android.os.Bundle;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * «حزم المحتوى»: the packs of the games with their size, «خلّه دايم» or «تلقائي» (a pack nobody opened for 14 days deletes itself and comes back when its game
 * opens) and «حذف الآن». Opened from the games list. docs/GAMES-PACKS.md.
 */
public class GamePacksActivity extends GameActivity {
    private List<GamePacks.Pack> rows = new ArrayList<>();
    private int sel, col, first;   // col: 0 «خلّه دايم» / «تلقائي», 1 «حذف الآن»; first: the row at the top (the list scrolls)
    private ReciterStore clips; private boolean reading; private static final String CLIPS = "reciter-clips";
    private boolean clips(GamePacks.Pack p) { return p.id.equals(CLIPS); }
    private boolean keep(GamePacks.Pack p) { return clips(p) ? clips.pack.keep() : GamePackStore.mode(this, p.id) == GamePacks.KEEP; }
    private static final int FIT = 5;   // the rows that stand on the screen at once

    @Override protected String id() { return "packs"; }
    @Override protected boolean inPlay() { return false; }

    @Override protected void onCreate(Bundle b) { super.onCreate(b); load(); }
    private void load() {
        rows = new ArrayList<>();
        for (GamePacks.Pack p : GamePackStore.index(this)) rows.add(p);
        for (java.io.File f : new java.io.File(getFilesDir(), "gamepacks").listFiles() == null ? new java.io.File[0] : new java.io.File(getFilesDir(), "gamepacks").listFiles()) {   // a pack on this TV that the index no longer lists
            String n = f.getName();
            if (!n.endsWith(".gb")) continue;
            String pid = n.substring(0, n.length() - 3); boolean known = false;
            for (GamePacks.Pack p : rows) known |= p.id.equals(pid);
            if (!known) rows.add(new GamePacks.Pack(pid, pid, pid, 0, f.length(), ""));
        }
        reading = new java.io.File(getFilesDir(), "reciter/state.txt").isFile();   // «من القارئ؟» keeps its own clips (docs/GAMES-QURAN.md): the same line, the same two buttons
        if (reading) new Thread(() -> {   // its table is big: read on a thread, the line comes when it is there
            ReciterStore s = ReciterStore.of(getApplicationContext()); boolean show = s != null && s.pack.accepted();
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                reading = false; clips = s;
                if (show) { if (!rows.isEmpty()) sel++; rows.add(0, new GamePacks.Pack(CLIPS, "مقاطع لعبة من القارئ؟", "The Reciter: clips", 0, 1, "", "", "", 0)); }   // the focus stays on the pack it was on: OK may be «حذف الآن»
                redraw();
            });
        }, "reciter-open").start();
        GamePackStore.ensure(this, "", null);   // the newest index, for the next time this screen opens
    }

    private static final float TOP = 298, STEP = 122;   // the first row, and from one to the next
    @Override protected void draw() {
        page(S.t("حزم المحتوى"), null); peek(196, TOP);
        root.addView(oneLine(text(S.t("أسئلة ومقاطع زيادة للألعاب. تنزل لحالها، وأنت تختار وش يبقى"), 44, GameLook.LAMP, true), 1290), at(1300, 74, 96, 212));
        if (rows.isEmpty()) {
            root.addView(card(reading ? S.t("لحظة") : S.t("ما فيه حزم الآن"), 110, GameLook.CARD, 1728, 330, 1), at(1728, 330, 96, TOP));
            if (!reading) root.addView(white(S.t("تنزل أول ما تفتحون لعبة تحتاجها والنت شغّال"), 50, true), at(1728, 90, 96, 680));
            hints(S.t("رجوع"), S.t("الألعاب")); return;
        }
        first = scrollTo(rows.size(), sel, first, FIT);
        for (int i = first; i < rows.size() && i < first + FIT; i++) {
            GamePacks.Pack p = rows.get(i);
            boolean on = clips(p) ? clips.pack.count() > 0 : GamePackStore.installed(this, p.id), keep = keep(p), here = sel == i;
            float y = TOP + (i - first) * STEP, h = STEP - 10;
            long bytes = clips(p) ? clips.pack.onDisk() : GamePackStore.size(this, p.id) > 0 ? GamePackStore.size(this, p.id) : p.bytes;
            boolean fresh = p.isNew(System.currentTimeMillis()); float w = fresh ? 770 : 930;
            android.view.View row = new android.view.View(this); row.setBackground(round(GameLook.soft(GameLook.WORD, here ? 0x99 : 0x66), 28)); root.addView(row, at(1728, h, 96, y));
            TextView name = oneLine(text(p.name(en), 50, GameLook.WHITE, true), w); name.setGravity(android.view.Gravity.CENTER_VERTICAL); root.addView(name, at(w + 20, 66, 130, y + 2));
            if (fresh) { TextView tag = centered(S.t("جديد"), 34, GameLook.WORD, true); tag.setPadding(0, 0, 0, px(6)); tag.setBackground(round(GameLook.LAMP, 16)); root.addView(tag, at(130, 50, 930, y + 11)); }
            root.addView(text((on ? S.t("محمّلة") : S.t("غير محمّلة")) + ": " + (clips(p) ? num(Math.round(bytes / 1e6f)) + " MB" : num(Math.max(1, Math.round(bytes / 1000f))) + " KB") + (clips(p) ? "   " + S.t("%s مقطع", num(clips.pack.count())) : p.count > 0 ? "   " + S.t("%s سؤال", num(p.count)) : ""), 34, GameLook.soft(GameLook.WHITE, 0xD9), false), at(960, 46, 130, y + 66));
            String mode = keep ? S.t("خلّه دايم") : S.t("تلقائي"), gone = S.t("حذف الآن");
            root.addView(pill(mode, fitLine(mode, 42, 290), here && col == 0, here && col == 0), at(370, h, 1096, y));
            root.addView(pill(gone, fitLine(gone, 42, 260), here && col == 1, here && col == 1), at(340, h, 1474, y));
        }
        if (first > 0) root.addView(centered("▲", 34, GameLook.LAMP, true), at(64, 40, 24, TOP + 36));            // more packs above
        if (first + FIT < rows.size()) root.addView(centered("▼", 34, GameLook.LAMP, true), at(64, 40, 24, TOP + (FIT - 1) * STEP + 36));   // more packs below
        String what = col == 1 ? S.t("تنحذف الحين، وتقدر ترجّعها من لعبتها") : keep(rows.get(sel)) ? S.t("تبقى على التلفزيون دايم") : S.t("تنحذف لحالها إذا ما فتحتوها ١٤ يوم");
        root.addView(oneLine(text(digits(what), 40, GameLook.WHITE, false), 1700), at(1728, 58, 96, 912));   // what the button under the focus does
        hints("▲ ▼ ◀ ▶", S.t("الاختيار"), S.t("اختيار"), S.t("غيّر"), S.t("رجوع"), S.t("الألعاب"));
    }

    /** the first row to show so that `sel` is on the screen (the same offset rule as GameActivity.setup's chip rows) */
    static int scrollTo(int n, int sel, int first, int fit) {
        if (sel < first) first = sel;
        if (sel >= first + fit) first = sel - fit + 1;
        return Math.max(0, Math.min(first, Math.max(0, n - fit)));
    }

    @Override protected void onKey(boolean back, boolean ok, int dx, int dy) {
        if (back) { finish(); return; }
        if (rows.isEmpty()) return;
        if (dy != 0) { sel = Math.max(0, Math.min(rows.size() - 1, sel + dy)); redraw(); return; }
        if (dx != 0) { col = dx > 0 ? 1 : 0; redraw(); return; }
        if (!ok) return;
        GamePacks.Pack p = rows.get(sel);
        if (clips(p)) { if (col == 0) clips.pack.keep(!clips.pack.keep()); else { new Thread(() -> clips.pack.delete(), "reciter-delete").start(); rows.remove(sel); sel = Math.max(0, Math.min(sel, rows.size() - 1)); } redraw(); return; }
        if (col == 0) GamePackStore.setMode(this, p.id, GamePackStore.mode(this, p.id) == GamePacks.KEEP ? GamePacks.AUTO : GamePacks.KEEP);
        else GamePackStore.delete(this, p.id);
        redraw();
    }
}
