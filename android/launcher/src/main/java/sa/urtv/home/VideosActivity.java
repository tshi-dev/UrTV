package sa.urtv.home;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Outline;
import android.net.Uri;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * R-1890 «مقترحات» (the approved picture): six videos of our list on one page, over the home's photo; OK opens one in the TV's own YouTube, nothing plays here. The pictures are YouTube's small
 * ones, asked for only while the page is open and kept in the cache; without one the tile is calm and has its name. Opened by the home's button, behind the lock of the app that plays them.
 */
public class VideosActivity extends MiniPage {
    /** px of 1920 x 1080 */
    private static final int TOP = 196, CELL_W = 553, CELL_H = 398, GAP_X = 22, GAP_Y = 14, PAD = 14, SHOT_H = 295;
    private static final int PICTURE_MAX = 200 * 1024, PICTURES = 24;

    private final List<Cell> cells = new ArrayList<>();
    private TextView others;
    private volatile int turn;
    private boolean young;   // the page was made for children

    @Override boolean onPhoto() { return true; }

    @Override float titled() { return 1f; }   // the names stand on the photo down to the last row

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (!Videos.may(this) || Videos.list().isEmpty()) { finish(); return; }
        big = Math.min(big, 1.15f);
        head(S.t("مقترحات"), S.t("مقاطع اخترناها لكم، وتفتح في يوتيوب"), big, big > 1f ? 40 : 56);
        others = text(S.t("غيرها"), 30, medium, look.text);
        others.setId(View.generateViewId());
        others.setGravity(android.view.Gravity.CENTER);
        others.setPadding(px(40), px(12), px(40), px(16));
        others.setFocusable(true);
        others.setClickable(true);
        others.setOnFocusChangeListener((v, has) -> dressOthers(has));
        others.setOnClickListener(v -> show(false));
        dressOthers(false);
        root.addView(others, at(-2, -2, Dir.end(), TITLE_EDGE, 72));
        show(true);
    }

    private void dressOthers(boolean has) {
        others.setBackground(GlassPaint.fill(this, has ? look.focus : rest(), 14, 0));
        others.setTextColor(has ? look.onFocus : look.text);
    }

    @Override protected void onResume() {
        super.onResume();
        if (isFinishing()) return;
        if (!Videos.may(this)) finish();   // the time is over, or kids mode came on
        else if (young != Videos.children(this)) show(true);
    }

    /** another page of them; the focus stays on «غيرها» when it was pressed */
    private void show(boolean first) {
        final int mine = ++turn;
        for (Cell c : cells) root.removeView(c);
        cells.clear();
        young = Videos.children(this);
        List<VideosRule.Video> page = Videos.next(this);
        if (page.isEmpty()) { finish(); return; }
        for (int i = 0; i < page.size(); i++) {
            Cell c = new Cell(page.get(i));
            cells.add(c);
            root.addView(c, at(CELL_W, CELL_H, Dir.start(), TITLE_EDGE - PAD + (i % 3) * (CELL_W + GAP_X), TOP + (i / 3) * (CELL_H + GAP_Y)));
        }
        boolean more = VideosRule.allowed(Videos.list(), young).size() > page.size();
        others.setVisibility(more ? View.VISIBLE : View.GONE);
        for (int i = 0; i < cells.size(); i++) {   // every arrow has its place
            int next = i % 3 < 2 && i + 1 < cells.size() ? i + 1 : i, before = i % 3 > 0 ? i - 1 : i;
            Cell c = cells.get(i);
            c.setNextFocusLeftId(cells.get(Dir.rtl() ? next : before).getId());
            c.setNextFocusRightId(cells.get(Dir.rtl() ? before : next).getId());
            c.setNextFocusUpId(i >= 3 ? cells.get(i - 3).getId() : more ? others.getId() : c.getId());
            c.setNextFocusDownId(i < 3 && cells.size() > 3 ? cells.get(Math.min(i + 3, cells.size() - 1)).getId() : c.getId());
        }
        others.setNextFocusDownId(cells.get(Math.min(2, cells.size() - 1)).getId());
        for (View v : new View[] {others}) { v.setNextFocusLeftId(v.getId()); v.setNextFocusRightId(v.getId()); v.setNextFocusUpId(v.getId()); }
        if (first || !more) cells.get(0).post(cells.get(0)::requestFocus);   // once it stands in the window: before that «غيرها» may get it
        final List<Cell> want = new ArrayList<>(cells);
        final File dir = new File(getCacheDir(), "videos");
        io.execute(() -> {
            for (final Cell c : want) {
                if (mine != turn || isDestroyed()) return;
                final Bitmap p = picture(dir, c.video.id);
                if (p != null) runOnUiThread(() -> { if (!isDestroyed()) c.picture(p); });
            }
            trim(dir);
        });
    }

    /** from the cache, else YouTube's; null: the calm tile stays */
    private static Bitmap picture(File dir, String id) {
        File f = new File(dir, id + ".jpg");
        try {
            Bitmap b = f.isFile() ? BitmapFactory.decodeFile(f.getPath(), small()) : null;
            if (b != null) return b;
            Net.Reply r = Net.get("https://i.ytimg.com/vi/" + id + "/hqdefault.jpg", null, 8000, 10000, PICTURE_MAX);
            b = r.status == 200 ? BitmapFactory.decodeByteArray(r.body, 0, r.body.length, small()) : null;
            if (b == null || !dir.isDirectory() && !dir.mkdirs()) return b;
            File tmp = new File(dir, id + ".tmp");
            try (FileOutputStream out = new FileOutputStream(tmp)) { out.write(r.body); }
            if (!tmp.renameTo(f)) tmp.delete();
            return b;
        } catch (Exception | OutOfMemoryError e) { return null; }
    }

    private static BitmapFactory.Options small() {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inPreferredConfig = Bitmap.Config.RGB_565;
        return o;
    }

    /** the newest of them stay */
    private static void trim(File dir) {
        File[] all = dir.listFiles();
        if (all == null || all.length <= PICTURES) return;
        Arrays.sort(all, (a, b) -> Long.compare(b.lastModified(), a.lastModified()));
        for (int i = PICTURES; i < all.length; i++) all[i].delete();
    }

    private void open(VideosRule.Video v) {
        final String app = Videos.app(this);
        if (!Videos.may(this)) { finish(); return; }
        if (!Videos.may(this, v)) { show(true); return; }   // R-1897: children came while the page stood here
        if (app == null) { Say.make(this, S.t("ما لقينا يوتيوب على هذا التلفزيون. ركّبه من المتجر وجرّب مرة ثانية"), Toast.LENGTH_LONG).show(); return; }
        Parental.guard(this, Parental.adhanFirst(this), S.t("مقترحات"), ParentalPolicy.targets(ParentalPolicy.TILE, app), () -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/watch?v=" + v.id)).setPackage(app).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (RuntimeException e) {   // it does not take the link
                Say.make(this, S.t("ما انفتح المقطع. جرّب غيره"), Toast.LENGTH_LONG).show();
            }
        }, () -> { });
    }

    /** a picture, under it the name and how long it is; the whole of it white under the focus */
    private final class Cell extends LinearLayout {
        final VideosRule.Video video;
        private final ImageView shot = new ImageView(VideosActivity.this);
        private final TextView name, length;

        Cell(VideosRule.Video v) {
            super(VideosActivity.this);
            video = v;
            setId(View.generateViewId());
            setOrientation(VERTICAL);
            setLayoutDirection(Dir.layout());
            setFocusable(true);
            setClickable(true);
            setPadding(px(PAD), px(PAD), px(PAD), 0);
            shot.setScaleType(ImageView.ScaleType.CENTER);
            shot.setImageResource(R.drawable.ic_videos);
            shot.setImageAlpha(90);
            shot.setBackground(GlassPaint.fill(VideosActivity.this, panel(), 18, 0));
            shot.setOutlineProvider(new ViewOutlineProvider() { @Override public void getOutline(View w, Outline o) { o.setRoundRect(0, 0, w.getWidth(), w.getHeight(), px(18)); } });
            shot.setClipToOutline(true);
            shot.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            addView(shot, new LayoutParams(-1, px(SHOT_H)));
            LinearLayout line = new LinearLayout(VideosActivity.this);
            line.setGravity(android.view.Gravity.CENTER_VERTICAL);
            String title = S.en() ? v.english : v.title;
            name = text(title, 30, medium, look.text);
            length = text(v.minutes == 60 ? S.t("ساعة") : S.t("%s د", Digits.of(String.valueOf(v.minutes))), 25, regular, look.sub);
            length.setSingleLine(true);
            float room = px(CELL_W - 2 * PAD - 20 - 24) - length.getPaint().measureText(length.getText().toString());
            if (name.getPaint().measureText(title) > room) {   // two smaller lines, never cut
                name.setTextSize(TypedValue.COMPLEX_UNIT_PX, px(24) * big);
                name.setMaxLines(2);
                name.setLineSpacing(0, 0.9f);
            }
            name.setIncludeFontPadding(false);
            line.addView(name, new LayoutParams(0, -2, 1f));
            LayoutParams lp = new LayoutParams(-2, -2);
            lp.setMarginStart(px(24));
            line.addView(length, lp);
            line.setPadding(px(10), 0, px(10), 0);
            addView(line, new LayoutParams(-1, 0, 1f));
            setContentDescription(title + S.sep() + length.getText());
            setOnClickListener(x -> open(video));
            dress(false);
        }

        void picture(Bitmap b) {
            shot.setImageAlpha(255);
            shot.setScaleType(ImageView.ScaleType.CENTER_CROP);
            shot.setImageBitmap(b);
        }

        private void dress(boolean has) {
            setBackground(has ? GlassPaint.fill(VideosActivity.this, look.focus, 16, 0) : null);
            name.setTextColor(has ? look.onFocus : look.text);
            length.setTextColor(has ? look.onFocus : look.sub);
            setElevation(has ? px(16) : 0);
        }

        @Override protected void onFocusChanged(boolean has, int dir, android.graphics.Rect was) {
            super.onFocusChanged(has, dir, was);
            dress(has);
        }
    }
}
