package sa.urtv.home;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Map;

/**
 * The home in small, drawn by the app itself before a choice is made: this TV's own picture (the scene or the photo that is on it), its clock of now, its own apps and words, by the
 * same numbers (CouchPlan) and the same clock and glass (CouchStage, CouchGlass) as the home. Off the UI thread: one bitmap comes out, nothing is kept.
 */
final class HomeMini {
    /** the size it is made at; the pages show it smaller or as it is */
    static final int W = 960, H = 540;
    private static final float K = H / 1080f;

    private final Context c;
    private final ConfigSnapshot cfg;
    private final Typeface light, regular, medium;
    private final boolean pale, darkInk;   // the home is in its light; its cards' words are dark ones (R-1420: never on the person's own glass)
    private final CouchStage.Still still;
    private final int aside;   // CouchPlan.aside
    private RoomPlan room;   // R-1561: the look's choices; its bar's follow the place that is drawn (home)
    private final String hello, day, shortDay;   // with the Hijri date, and without it
    private final int hour;

    /** reads the picture and makes the clock; off the UI thread */
    HomeMini(Context context, ConfigSnapshot cfg) {
        c = context.getApplicationContext();
        this.cfg = cfg;
        light = font(c, "Light");
        regular = font(c, "Regular");
        medium = font(c, "Medium");
        pale = GlassSource.light(c);
        darkInk = GlassStyle.cardsLight(pale);
        String tz = cfg.cityZone() == null ? java.util.TimeZone.getDefault().getID() : cfg.cityZone()[1];
        Calendar now = ClockZone.at(System.currentTimeMillis(), tz);
        String time = AdhanBar.clock(c, cfg, now);
        boolean photos = !"scenes".equals(cfg.homeBg);
        room = cfg.room();
        aside = CouchPlan.aside(cfg.cardsPlace, cfg.simple ? 0 : cfg.cards().size(), Dir.rtl());
        still = CouchStage.still(c, cfg, false, photos ? photo() : null, time, light, W, H, aside, room.natural);
        day = day(now, tz, DateNum.hijriOff(cfg.fragment));
        shortDay = day(now, tz, true);
        hour = now.get(Calendar.HOUR_OF_DAY);
        hello = cfg.greetingOn && !cfg.simple ? Greeting.words(c, cfg, now.get(Calendar.HOUR_OF_DAY)) : null;
    }

    /** Thmanyah in Light, Regular or Medium, for the pages drawn here */
    static Typeface font(Context c, String weight) {
        try { return Typeface.createFromAsset(c.getAssets(), "fonts/Thmanyah-" + weight + ".otf"); } catch (RuntimeException e) { return Typeface.create("sans-serif", Typeface.NORMAL); }
    }

    private String day(Calendar now, String tz, boolean noHijri) { return Digits.of(CouchDate.line(now, tz, HijriShift.fromFragment(cfg.fragment), Eid.moved(c, cfg.fragment, now), MonthNames.levant(cfg.fragment), noHijri, S.en())); }

    /** the home's own photo: the small copy it keeps of the last one, else the first that comes with the app */
    private Bitmap photo() {
        Bitmap b = null;
        File f = new File(c.getFilesDir(), "wall-small.webp");
        try {
            if (f.isFile()) b = BitmapFactory.decodeFile(f.getPath());
            if (b == null) {
                String[] all = c.getAssets().list("wallpapers");
                if (all == null || all.length == 0) return null;
                BitmapFactory.Options o = new BitmapFactory.Options();
                o.inSampleSize = 2;
                try (InputStream in = c.getAssets().open("wallpapers/" + all[0])) { b = BitmapFactory.decodeStream(in, null, o); }
            }
        } catch (IOException | RuntimeException | OutOfMemoryError e) { return null; }
        return b;
    }

    /** the favourites as the home has them, installed ones only, {@code n} at most: each as the row draws it */
    static List<Bitmap> icons(Context c, int n, int size, boolean light) {
        List<Bitmap> out = new ArrayList<>();
        Map<String, String> apps = Dock.launchable(c);
        for (String p : Dock.shown(c, apps)) {
            if (out.size() == n) break;
            Bitmap b = IconStore.read(c, p);   // R-1086: the person's own first
            boolean own = b != null;
            String face = b != null ? null : CouchFaces.face(p);
            if (face != null) try (InputStream in = c.getAssets().open(CouchFaces.asset(face))) { b = BitmapFactory.decodeStream(in); } catch (IOException | RuntimeException | OutOfMemoryError e) { b = null; }
            if (b == null) try { b = GlassArt.appIcon(AppArt.icon(c, p, apps.get(p), size * 2, light), size * 2); } catch (RuntimeException | OutOfMemoryError e) { b = null; }
            if (b != null) out.add(own ? b : GlassArt.calm(c, b));
        }
        return out;
    }

    /** «الوضع البسيط»: the clock, the day with what was kept, {@code icons} and the settings' gear; {@code match}: the line over them (null: none); {@code five}: today's prayers in one strip (NowPlaying.todayCard; null: none) in {@code place} */
    Bitmap simple(String after, String match, List<Bitmap> icons, String[] five, String place, java.util.Set<String> ticks) {
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas g = new Canvas(b);
        back(g);
        words(g, (CleanMode.shortDay(c) ? shortDay : day) + after);
        row(g, icons, 0, false);
        if (match != null) {
            Paint p = ink(medium, CouchPlan.LINE, CouchPlan.ink(darkInk));
            float w = Math.min(p.measureText(match) + 60 * K, W - 2 * CouchPlan.SIDE * K), h = CouchPlan.LINE_H * K, foot = H - (CouchPlan.CARD_BOTTOM + 12) * K;
            RectF r = new RectF((W - w) / 2, foot - h, (W + w) / 2, foot);
            glass(g, r, h / 2, CouchPlan.CARD);
            middle(g, match, W / 2f, r.centerY(), p);
        }
        if (five != null) strip(g, five, place, match != null);
        if (!ticks.isEmpty()) top(g, ticks);
        return b;
    }

    /** 4.3's ticks on the big clock's home: the greeting and the Wi-Fi mark at the start edge, the settings button at the end */
    private void top(Canvas g, java.util.Set<String> ticks) {
        boolean dark = still != null && still.baked.dark;
        int color = dark ? 0xFF000000 | CouchPlan.INK : 0xEBFFFFFF;
        float x = CouchPlan.SIDE * K, y = (CouchPlan.HELLO_TOP + CouchPlan.HELLO / 2f) * K;
        if (ticks.contains(CleanKeep.GREETING)) {
            String s = Greeting.words(c, cfg.simple(false, true), hour);
            Paint p = ink(room.natural ? regular : medium, CouchPlan.HELLO, color);
            float w = p.measureText(s);
            middle(g, s, Dir.rtl() ? W - x - w / 2 : x + w / 2, y, p);
            x += w + 16 * K;
        }
        if (ticks.contains(CleanKeep.WIFI)) mark(g, R.drawable.ic_wifi, Dir.rtl() ? W - x - (CouchPlan.HELLO + 8) * K / 2 : x + (CouchPlan.HELLO + 8) * K / 2, y, (CouchPlan.HELLO + 8) * K, color);
        if (!ticks.contains(CleanKeep.SETTINGS)) return;
        float d = CouchPlan.BUTTON * K, bx = Dir.rtl() ? CouchPlan.SIDE * K + d / 2 : W - CouchPlan.SIDE * K - d / 2, by = CouchPlan.BUTTON_TOP * K + d / 2;
        glass(g, new RectF(bx - d / 2, by - d / 2, bx + d / 2, by + d / 2), d / 2, CouchPlan.ROUND);
        mark(g, R.drawable.ic_settings, bx, by, d * 0.45f, CouchPlan.ink(pale));
    }

    private void mark(Canvas g, int res, float x, float y, float size, int color) {
        android.graphics.drawable.Drawable d = c.getDrawable(res).mutate();
        d.setTint(color);
        d.setBounds(Math.round(x - size / 2), Math.round(y - size / 2), Math.round(x + size / 2), Math.round(y + size / 2));
        d.draw(g);
    }

    /** today's five as the home's strip (MainActivity.showPrayerCard), by the same rule (PrayerCardBox) on the TV's own screen */
    private void strip(Canvas g, String[] five, String place, boolean match) {   // its dp are the home's own (ScreenFit): this context is the app's
        android.util.DisplayMetrics dm = c.getResources().getDisplayMetrics();
        float d = ScreenFit.fit(c).getResources().getDisplayMetrics().density, sp = d * c.getResources().getConfiguration().fontScale, k = H / (float) dm.heightPixels;
        int[] b = PrayerCardBox.place(place, Dir.rtl(), dm.widthPixels, dm.heightPixels, d, CouchPlan.clockBox(dm.widthPixels, dm.heightPixels), new int[0][], CouchPlan.linesFoot(dm.heightPixels, match));
        RectF r = new RectF(b[0] * k, b[1] * k, b[2] * k, b[3] * k);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(MainActivity.STRIP);
        g.drawRoundRect(r, 16 * d * k, 16 * d * k, p);
        float cell = (r.width() - 16 * d * k) / 5;
        float size = 15 * sp, wide = 0;
        for (int i = 0; i < 5; i++) wide = Math.max(wide, CardFace.ink(medium, size, 0, k).measureText(Digits.of(five[2 * i + 1])));
        size *= Math.min(1f, PrayerCardBox.CELL * d * k / wide);
        for (int i = 0; i < 5; i++) {
            float x = Dir.rtl() ? r.right - 8 * d * k - (i + 0.5f) * cell : r.left + 8 * d * k + (i + 0.5f) * cell;
            boolean next = String.valueOf(i).equals(five[10]);
            middle(g, five[2 * i], x, r.centerY() - 10 * sp * k, CardFace.ink(regular, 12 * sp, next ? MainActivity.GOLD : 0xFFC6BBA4, k));
            middle(g, Digits.of(five[2 * i + 1]), x, r.centerY() + 10 * sp * k, CardFace.ink(medium, size, next ? MainActivity.GOLD : 0xFFFFFFFF, k));
        }
    }

    /** «ترتيب الشاشة»: «كنبة» with its cards in {@code place} (one whose clock stands where this one's does), each saying what it said last ({@code words}); {@code icons}: the favourites, more than the tray holds are left out */
    Bitmap home(String place, List<Bitmap> icons, Map<String, CardWords> words) {
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas g = new Canvas(b);
        room = cfg.placed(place).room();
        back(g);
        if (hello != null) {
            boolean dark = still != null && still.baked.dark;
            Paint p = ink(room.natural ? regular : medium, room.natural ? RoomPlan.WORDS : CouchPlan.HELLO, dark ? 0xFF000000 | CouchPlan.INK : 0xEBFFFFFF);
            p.setTextAlign(Dir.rtl() ? Paint.Align.RIGHT : Paint.Align.LEFT);
            Paint.FontMetrics m = p.getFontMetrics();
            if (room.natural) middle(g, hello, W / 2f + aside * K, (RoomPlan.WORDS_MID - RoomPlan.WORDS_PITCH / 2f) * K, p);
            else g.drawText(hello, (Dir.rtl() ? 1920 - CouchPlan.SIDE : CouchPlan.SIDE) * K, (CouchPlan.HELLO_TOP + CouchPlan.HELLO / 2f) * K - (m.ascent + m.descent) / 2, p);
        }
        String after = room.line ? SimpleLines.after(SimpleLines.weather(Greeting.now(c, cfg)), cfg.partOff("prayer") ? null : Digits.of(sa.urtv.home.tilawah.NowPlaying.nextPrayer(c))) : "";
        words(g, (after.isEmpty() ? day : shortDay) + after);
        List<String> cards = CouchPlan.NONE.equals(place) ? new ArrayList<>() : cfg.cards();
        int n = Math.min(CouchPlan.CARDS, cards.size());
        int[][] panes = CouchPlan.panes(place, n, false, Dir.rtl());
        for (int[] r : panes) glass(g, new RectF(r[0] * K, r[1] * K, (r[0] + r[2]) * K, (r[1] + r[3]) * K), (r[3] == CouchPlan.BIG_H ? CouchPlan.BIG_RADIUS : CouchPlan.CARD_RADIUS) * K, CouchPlan.CARD);
        if (CouchPlan.ONE.equals(place) && n > 0) big(g, panes[0], cards.subList(0, n), words);
        else for (int i = 0; i < n; i++) card(g, panes[i], words.get(cards.get(i)), 28);
        int over = CouchPlan.over(place, n, false), most = (CouchPlan.WIDTH - 2 * room.trayX() + room.gap()) / (room.icon() + room.gap()) - 2;
        row(g, icons.subList(0, Math.min(most, icons.size())), over, true);
        return b;
    }

    /** a card's words in its glass {@code r} (px of 1920): the label, the strong line, two short lines at its end; {@code w} null (it has not said anything yet): two soft bars in their place */
    void card(Canvas g, int[] r, CardWords w, int pad) {
        float l = (r[0] + pad) * K, rt = (r[0] + r[2] - pad) * K, mid = (r[1] + r[3] / 2f) * K;
        if (w == null) { bars(g, l, rt, mid); return; }
        CardFace.draw(g, l, rt, mid, w, regular, medium, CouchPlan.ink(darkInk), CouchPlan.soft(darkInk), K);
    }

    /** the first card big, the others as its small facts at the end */
    private void big(Canvas g, int[] r, List<String> cards, Map<String, CardWords> words) {
        float l = (r[0] + 40) * K, rt = (r[0] + r[2] - 40) * K, mid = (r[1] + r[3] / 2f) * K;
        for (int i = cards.size() - 1; i > 0; i--) {   // from the end edge inwards
            CardWords w = words.get(cards.get(i));
            if (w == null) continue;
            Paint a = ink(regular, 22, CouchPlan.soft(darkInk)), b = ink(medium, 30, CouchPlan.ink(darkInk));
            float wide = Math.min(320 * K, Math.max(a.measureText(w.label), b.measureText(w.main)));
            float x0 = Dir.rtl() ? l : rt - wide, x1 = x0 + wide;
            CardFace.line(g, w.label, x0, x1, mid - 22 * K, a, true, wide);
            CardFace.line(g, w.main, x0, x1, mid + 17 * K, b, true, wide);
            if (Dir.rtl()) l += wide + 56 * K; else rt -= wide + 56 * K;
        }
        CardWords w = words.get(cards.get(0));
        if (w == null) { bars(g, l, rt, mid); return; }
        Paint strong = ink(medium, 52, CouchPlan.ink(darkInk));
        CardFace.line(g, w.label, l, rt, mid - 33 * K, ink(regular, 24, CouchPlan.soft(darkInk)), true, rt - l);
        float used = CardFace.line(g, w.main, l, rt, mid + 17 * K, strong, true, rt - l) + 28 * K;
        String more = String.join(" ", w.side);
        if (!more.isEmpty() && used < rt - l) CardFace.line(g, more, Dir.rtl() ? l : l + used, Dir.rtl() ? rt - used : rt, mid + 22 * K, ink(regular, 28, CouchPlan.soft(darkInk)), true, rt - l - used);
    }

    private void bars(Canvas g, float l, float r, float mid) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(CouchPlan.soft(darkInk) & 0xFFFFFF | 0x38000000);
        for (int i = 0; i < 2; i++) {
            float w = (i == 0 ? 130 : 260) * K, h = (i == 0 ? 14 : 22) * K, x = Dir.rtl() ? r - w : l, y = mid + (i == 0 ? -34 : 6) * K;
            g.drawRoundRect(x, y, x + w, y + h, h / 2, h / 2, p);
        }
    }

    /** the picture, the clock in it and the shades: what every layout stands on */
    private void back(Canvas g) {
        if (still == null) { g.drawColor(0xFF1E2126); return; }
        Bitmap ph = still.photo;
        float k = Math.max(W / (float) ph.getWidth(), H / (float) ph.getHeight());
        float w = ph.getWidth() * k, h = ph.getHeight() * k;
        g.drawBitmap(ph, null, new RectF((W - w) / 2, (H - h) / 2, (W + w) / 2, (H + h) / 2), new Paint(Paint.FILTER_BITMAP_FLAG));
        CouchClock.paint(g, still.art, W, H);
        CouchShade shade = new CouchShade();
        shade.setBounds(new Rect(0, 0, W, H));
        shade.set(still.baked.tint, still.baked.top, 0);
        shade.draw(g);
    }

    private Paint ink(Typeface t, float size, int color) { return CardFace.ink(t, size, color, K); }

    /** one line, its middle at (x, y) */
    private static void middle(Canvas g, String s, float x, float y, Paint p) {
        p.setTextAlign(Paint.Align.CENTER);
        Paint.FontMetrics m = p.getFontMetrics();
        g.drawText(s, x, y - (m.ascent + m.descent) / 2, p);
    }

    /** the line over the clock, white or dark as the home chooses it for this picture */
    private void words(Canvas g, String line) {
        boolean dark = still != null && still.baked.dark;
        Paint p = ink(room.natural ? medium : regular, room.natural ? RoomPlan.WORDS : CouchPlan.DATE, dark ? 0xFF000000 | CouchPlan.INK : 0xFFFFFFFF);
        p.setShadowLayer(12 * K, 0, dark ? 0 : 2 * K, dark ? 0x66FFFFFF : 0x73000000);
        if (room.natural) { middle(g, line, W / 2f + aside * K, (RoomPlan.WORDS_MID + (hello != null ? RoomPlan.WORDS_PITCH / 2f : 0)) * K, p); return; }
        middle(g, line, W / 2f + aside * K, (CouchPlan.DATE_TOP + CouchPlan.DATE / 2f) * K, p);
    }

    /** a card in the level the person chose (CardGlass), made here and now: these pictures are drawn on a thread */
    private int[] sheet;

    private void liquid(Canvas g, RectF r, float radius, int level) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        if (sheet == null && still != null && !Ram.low(c)) try {
            sheet = CouchGlass.small(still.baked);
            if (sheet != null) LiquidGlass.sheet(sheet, LiquidGlass.W, LiquidGlass.H, level);
        } catch (RuntimeException | OutOfMemoryError e) { sheet = null; }
        if (sheet == null) { p.setColor(GlassStyle.CARD_BLOCKS[level]); g.drawRoundRect(r, radius, radius, p); return; }
        Bitmap b = CardGlass.picture(sheet, r.left / K, r.top / K, r.right / K, r.bottom / K, radius / K, level);
        CardGlass.show(g, p, new Matrix(), new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP), b, r, radius, 255);
    }

    private void glass(Canvas g, RectF r, float radius, int kind) {
        if ((kind == CouchPlan.CARD || room.glass && kind == CouchPlan.TRAY) && GlassStyle.cardGlass() >= 0) { liquid(g, r, radius, GlassStyle.cardGlass()); return; }
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        Bitmap blur = still == null ? null : still.baked.blur;
        int tint = still == null ? CouchPlan.tint(null) : still.baked.tint;
        if (blur != null) {
            BitmapShader s = new BitmapShader(blur, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            Matrix m = new Matrix();
            m.setScale(W / (float) blur.getWidth(), H / (float) blur.getHeight());
            s.setLocalMatrix(m);
            p.setShader(s);
            g.drawRoundRect(r, radius, radius, p);
            p.setShader(null);
        }
        p.setColor(blur == null ? CouchPlan.flat(kind, tint, pale) : CouchPlan.fill(kind, tint, pale));
        g.drawRoundRect(r, radius, radius, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1);
        p.setColor(CouchPlan.line(pale));
        g.drawRoundRect(new RectF(r.left + .5f, r.top + .5f, r.right - .5f, r.bottom - .5f), radius, radius, p);
    }

    /** the apps and the settings' gear, the first of them under the focus as the home starts */
    private void row(Canvas g, List<Bitmap> icons, int cards, boolean tray) {
        int n = icons.size() + (tray ? 2 : 1), gear = icons.size();   // «كل التطبيقات» after the gear, as the home's own tray
        int[] t = room.tray(0, n, cards);   // these pictures have the apps' squares
        float top = H - (room.trayBottom() + room.trayH()) * K, w = n * room.icon() + (n - 1) * t[2];
        if (tray) glass(g, new RectF(t[0] * K, top, (t[0] + t[1]) * K, top + room.trayH() * K), CouchPlan.TRAY_RADIUS * K, CouchPlan.TRAY);
        for (int i = n - 1; i >= 0; i--) {   // the focused one last: over its neighbour
            float at = (1920 - w) / 2 + (Dir.rtl() ? n - 1 - i : i) * (room.icon() + t[2]);
            RectF r = new RectF(at * K, top + room.trayY() * K, (at + room.icon()) * K, top + (room.trayY() + room.icon()) * K);
            if (i == 0) {
                float grow = r.width() * (room.focus() - 1) / 2;
                r.inset(-grow, -grow);
                r.offset(0, -room.lift() * K);
            }
            if (i >= gear) gear(g, r, i == gear, !tray); else icon(g, icons.get(i), r, i == 0 && room.ring());
        }
    }

    private static void icon(Canvas g, Bitmap b, RectF r, boolean focused) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        BitmapShader s = new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        Matrix m = new Matrix();
        m.setScale(r.width() / b.getWidth(), r.height() / b.getHeight());
        m.postTranslate(r.left, r.top);
        s.setLocalMatrix(m);
        p.setShader(s);
        float radius = r.width() / 4;   // CouchPlan.ICON_RADIUS of ICON
        g.drawRoundRect(r, radius, radius, p);
        if (!focused) return;
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(CouchPlan.RING * K);
        p.setColor(0xEBFFFFFF);
        float in = CouchPlan.RING * K / 2;
        g.drawRoundRect(new RectF(r.left + in, r.top + in, r.right - in, r.bottom - in), radius - in, radius - in, p);
    }

    private void gear(Canvas g, RectF r, boolean settings, boolean bare) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(CouchPlan.tile(pale, bare));
        g.drawRoundRect(r, CouchPlan.ICON_RADIUS * K, CouchPlan.ICON_RADIUS * K, p);
        if (!settings) {   // three dots
            p.setColor(CouchPlan.ink(pale));
            for (int i = -1; i <= 1; i++) g.drawCircle(r.centerX() + i * 14 * K, r.centerY(), 4.5f * K, p);
            return;
        }
        Drawable d = c.getDrawable(R.drawable.ic_settings).mutate();
        d.setTint(CouchPlan.ink(pale));
        int in = Math.round(32 * K);
        d.setBounds(Math.round(r.left) + in, Math.round(r.top) + in, Math.round(r.right) - in, Math.round(r.bottom) - in);
        d.draw(g);
    }
}
