package sa.urtv.home;

import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import sa.urtv.home.setup.TvCleanLast;
import sa.urtv.home.setup.TvCleaner;

/**
 * 4.6 «تنظيف التلفزيون» (the approved pictures of 29 Dec 2026): the free space and the memory, the temporary files of every app, the open apps to pick from, the apps our setup turned
 * off (only to be turned on again), and the switch of the home's own button. It goes over the setup's line to the TV (TvCleaner); with debugging off the page is another one: what is
 * needed and the way to it, and our own two apps' temporary files, which need nothing. Nothing on it is done before the person presses it, and the family's code is asked first when one
 * is set. No app is removed here. Opened by the settings' row and the home's button (a signature permission); by nothing outside our apps.
 */
public class TvCleanActivity extends MiniPage {
    /** px of 1920 x 1080, the approved picture */
    private static final int EDGE = 96, TOP = 304, WIDE = 1728, ROW_H = 152, HALF_H = 140, GAP = 18, LIST_H = 112;

    private Item files, close, extra, pill, all;
    private Choice custom, every;
    private String told = "";   // what the row says instead of what its lit choice does: «لحظات», the result
    private TextView space, memory;
    private TvCleaner.Look seen = new TvCleaner.Look();
    private final CleanGate gate = new CleanGate();
    private boolean busy, list;
    private int asks;

    @Override boolean onPhoto() { return true; }
    @Override float titled() { return (258 + lower()) / 1080f; }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        page(adb() || TvCleaner.last(this) > 0);   // the first frame by what is known at once; the add-on (the paired line) is asked behind it
    }

    @Override protected void onResume() {
        super.onResume();
        if (!list && !busy) read(false, null);   // R-1749: not over a press that still waits for Android's question: its answer would come too late for its own number
    }

    /** R-1749: Android's own question comes over the page and Android calls that leaving: the page stays while it waits */
    @Override protected void onUserLeaveHint() { if (!TvCleaner.asking()) super.onUserLeaveHint(); }

    @Override public void onWindowFocusChanged(boolean has) {
        super.onWindowFocusChanged(has);
        TvCleaner.focus(has);
    }

    @Override protected void onPause() {
        super.onPause();
        PinPrompt.dismiss(this);
    }

    /** R-1744: left: the code is asked for again, as on the parents' page, and the list of what the family opened is not there for whoever comes back */
    @Override protected void onStop() {
        super.onStop();
        if (isChangingConfigurations() || isFinishing()) return;
        gate.left();
        if (!Front.is()) Parental.SESSION.clear();
        if (list) page(true);
    }

    private boolean adb() {
        try { return android.provider.Settings.Global.getInt(getContentResolver(), android.provider.Settings.Global.ADB_ENABLED, 0) == 1; } catch (RuntimeException e) { return false; }
    }

    /** the TV is asked for its numbers behind the page; {@code ask}: the person pressed something, so the TV may ask them too */
    private void read(final boolean ask, final Runnable then) {
        final int n = ++asks, visit = gate.visit();
        if (io.isShutdown()) return;
        final android.content.Context app = getApplicationContext();
        io.execute(() -> {
            final boolean line = TvCleaner.line(app);
            final TvCleaner.Look l = line ? TvCleaner.look(app, ask) : new TvCleaner.Look();
            runOnUiThread(() -> {
                if (then != null) { free(); if (!list) told = ""; }
                if (isDestroyed() || isFinishing() || n != asks) return;   // R-1751: on its way out it opens nothing any more
                seen = l;
                if (!list && !busy && line == (files == null)) page(line);
                numbers();
                if (then != null && line && (gate.same(visit) || !coded())) then.run();   // R-1744: not a list for whoever is there now
            });
        });
    }

    // ---------------------------------------------------------------- the page

    private void clear() {
        root.removeAllViews();
        files = close = extra = pill = all = null;
        custom = every = null;
        told = "";
        space = memory = null;
    }

    private void top(String title, String under) {
        LinearLayout head = column();
        TextView t = text(title, 72, OurFace.of(this, OurFace.TITLE), look.text), s = text(under, 32, regular, look.sub);
        t.setIncludeFontPadding(false);
        t.setPadding(0, px(LETTERS), 0, px(LETTERS));
        head.addView(t, new LinearLayout.LayoutParams(-2, -2));   // its own width: as wide as the line under it, a long title lost its last word (R-1546)
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-2, -2);
        sp.topMargin = px(14 - LETTERS);
        head.addView(s, sp);
        root.addView(head, at(-2, -2, Dir.start(), EDGE, 84 - LETTERS));
    }

    private void page(boolean line) {
        clear();
        list = false;
        top(S.t("تنظيف التلفزيون"), S.t("يفضّي مساحة ويسكّر الزايد. ما نحذف أي تطبيق."));
        LinearLayout stats = new LinearLayout(this);
        stats.setLayoutDirection(Dir.layout());
        space = stat(stats, S.t("المساحة الفاضية"), 0);
        memory = stat(stats, S.t("الذاكرة المتاحة"), 72);
        root.addView(stats, at(-2, -2, Dir.end(), EDGE, 96));
        LinearLayout col = column();
        root.addView(col, at(WIDE, -2, Dir.start(), EDGE, TOP + lower()));
        Item first;
        if (line) {
            first = files = new Item(R.drawable.ic_clean, S.t("امسح الملفات المؤقتة"), S.t("لكل التطبيقات. تسجيل دخولك وإعداداتك تبقى."));
            files.setOnClickListener(v -> pin(this::trim));
            col.addView(files, row(ROW_H, GAP));
            close = new Item(R.drawable.ln_close, S.t("سكّر التطبيقات المفتوحة"), S.t("تفتح القائمة وتختار منها."));
            choices();
            col.addView(close, row(ROW_H, GAP));
            extra = new Item(R.drawable.ic_apps, S.t("التطبيقات الزايدة"), S.t("رجّع اللي تبيه."));
            extra.setOnClickListener(v -> pin(this::extras));
            col.addView(extra, row(ROW_H, GAP));
            // up and down into the row land on «مخصّص», always
            files.setNextFocusDownId(custom.getId());
            extra.setNextFocusUpId(custom.getId());
            for (Choice c : new Choice[] {custom, every}) { c.setNextFocusUpId(files.getId()); c.setNextFocusDownId(extra.getId()); }
            side(custom, true);
            side(every, false);
            LinearLayout two = new LinearLayout(this);
            two.setLayoutDirection(Dir.layout());
            pill = new Item(R.drawable.ic_center, S.t("زر في الشاشة الرئيسية"), S.t("تنظيف بضغطة وحدة"));
            pill.setOnClickListener(v -> pin(() -> { TvCleaner.setPill(this, !TvCleaner.pill(this)); numbers(); }));
            all = new Item(R.drawable.ln_back, S.t("رجّع كل اللي وقفناه"), S.t("ترجع التطبيقات زي ما كانت"));
            all.setOnClickListener(v -> pin(this::allBack));
            two.addView(pill, new LinearLayout.LayoutParams(0, -1, 1f));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -1, 1f);
            p.setMarginStart(px(GAP));
            two.addView(all, p);
            col.addView(two, row(HALF_H, GAP));
        } else {
            first = new Item(R.drawable.ln_again, S.t("تصحيح USB مطفي"), S.t("نحتاجه عشان ننظّف كل التطبيقات. الخطوات قدامك، وتاخذ دقيقة."));
            first.end.setText(S.t("افتح الخطوات"));
            first.setOnClickListener(v -> startActivity(new Intent(this, sa.urtv.home.setup.SetupActivity.class)));
            col.addView(first, row(ROW_H, GAP));
            Item ours = new Item(R.drawable.ic_clean, S.t("امسح ملفات UrTV المؤقتة"), S.t("للشاشة الرئيسية وشاشة التوقف. صورك وإعداداتك تبقى."));
            ours.setOnClickListener(v -> pin(() -> ours(ours)));
            col.addView(ours, row(ROW_H, GAP));
            int off = TvCleaner.written(this);
            if (off > 0) note(col, S.t("التطبيقات اللي وقفناها ترجعها من هنا لما تشغّل تصحيح USB."));
        }
        numbers();
        first.requestFocus();
    }

    /** a calm line under the rows, never in the way of the arrows */
    private void note(LinearLayout col, String words) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
        p.topMargin = px(4);
        TextView t = plate(text(words, 28, regular, look.sub));
        t.setTag("note");
        col.addView(t, p);
    }

    private TextView stat(LinearLayout to, String label, int before) {
        LinearLayout c = column();
        TextView n = text("", 42, medium, look.text);
        c.addView(text(label, 28, regular, look.sub));
        c.addView(n);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
        p.setMarginStart(px(before));
        to.addView(c, p);
        return n;
    }

    /** the numbers as they were read last; one that was not read is not there */
    private void numbers() {
        if (space == null) return;
        number(space, TvCleanWords.room());
        number(memory, TvCleanWords.memory(this));
        if (files == null) return;
        long last = TvCleaner.last(this);
        files.say(last == 0 ? "" : S.t("آخر مرة %s", day(last)));
        tell(told);
        // R-1549: what a press of the home's button does, the last way again
        TvCleanLast.Way way = TvCleaner.way(this);
        pill.under.setText(!TvCleaner.pill(this) ? S.t("تنظيف بضغطة وحدة") : way == TvCleanLast.Way.ALL ? S.t("يسكّر الكل مثل آخر مرة") : way == TvCleanLast.Way.PICKS ? S.t("يسكّر اللي اخترته آخر مرة") : S.t("يسكّر المفتوح غير يوتيوب ونتفلكس"));
        extra.say(seen.off == null ? "" : TvCleanWords.off(seen.off.size()));
        all.say("");
        pill.say(TvCleaner.pill(this) ? S.t("شغّال") : S.t("مطفي"));
        LinearLayout col = (LinearLayout) files.getParent();
        View old = col.findViewWithTag("note");
        if (old != null) col.removeView(old);
        if (seen.back > 0) note(col, seen.back == 1 ? S.t("تطبيق كنا وقفناه رجع يشتغل. يصير بعد تحديث التلفزيون.") : S.t("تطبيقات كنا وقفناها رجعت تشتغل. يصير بعد تحديث التلفزيون."));
    }

    private static void number(TextView t, long bytes) {
        ((View) t.getParent()).setVisibility(bytes < 0 ? View.GONE : View.VISIBLE);
        if (bytes >= 0) t.setText(TvCleanWords.size(bytes));
    }

    private String day(long at) {
        java.util.Calendar a = java.util.Calendar.getInstance(), b = java.util.Calendar.getInstance();
        a.setTimeInMillis(at);
        if (a.get(java.util.Calendar.YEAR) == b.get(java.util.Calendar.YEAR) && a.get(java.util.Calendar.DAY_OF_YEAR) == b.get(java.util.Calendar.DAY_OF_YEAR)) return S.t("اليوم");
        ConfigSnapshot c = ConfigSnapshot.ui(this);
        String d = new java.text.SimpleDateFormat("d MMMM", S.en() ? java.util.Locale.ENGLISH : new java.util.Locale("ar")).format(a.getTime());
        return Digits.of(MonthNames.of(d, c != null && MonthNames.levant(c.fragment)));
    }

    // ---------------------------------------------------------------- what the rows do

    private boolean take(Item on) {
        if (busy) return false;
        busy = true;
        if (on != null && on == close) tell(S.t("لحظات")); else if (on != null) on.say(S.t("لحظات"));
        return true;
    }

    private void free() { busy = false; }

    private interface Work { Runnable run(android.content.Context app); }

    /** {@code w} on the page's thread; what it answers runs on the screen while the page is there, and the numbers are read again */
    private void work(Item on, Work w) {
        if (!take(on) || io.isShutdown()) return;
        final android.content.Context app = getApplicationContext();
        io.execute(() -> {
            final Runnable then = w.run(app);
            runOnUiThread(() -> {
                if (isDestroyed() || isFinishing()) return;
                free();
                then.run();
                if (!list) { numbers(); read(false, null); }
            });
        });
    }

    private void trim() {
        work(files, app -> {
            final TvCleaner.Done d = TvCleaner.clean(app, true, new ArrayList<>());
            return () -> said(d);
        });
    }

    /** what was done and what was read; and what went wrong, when something did */
    private void said(TvCleaner.Done d) { toast(done(d)); }

    private static String done(TvCleaner.Done d) {
        String did = TvCleanWords.did(d), room = d.trimmed ? TvCleanWords.space(d) : "";
        if (!room.isEmpty()) did = did + " " + room + ".";
        if (did.isEmpty() && d.sorry.isEmpty()) did = d.closed == 0 ? S.t("ما فيه شي تسكّر")  : S.t("ما قدرنا نتأكد وش تسكّر");
        return d.sorry.isEmpty() ? did : did.isEmpty() ? d.sorry : did + " " + d.sorry;
    }

    private void ours(Item on) {
        work(on, app -> {
            final long n = TvCleaner.ours(app);
            return () -> { on.say(""); toast(n < 100_000 ? S.t("ما فيه ملفات مؤقتة الحين") : S.t("مسحنا %s", TvCleanWords.size(Math.max(1_000_000, n)))); };
        });
    }

    private void allBack() {
        if (seen.off == null) { again(all, true, this::allBack); return; }
        if (seen.off.isEmpty()) { toast(S.t("ما فيه تطبيق موقّف")); return; }
        final List<String> which = seen.off;
        new Ask(this, R.drawable.ln_back, S.t("نرجّع كل التطبيقات؟"), S.t("ترجع كلها تشتغل، مثل ما كانت قبل الإعداد."))
                .answer(S.t("رجّعها"), () -> { pin(() -> on(all, which)); return true; }).answer(S.t("إلغاء"), null).show();
    }

    private void on(Item at, final List<String> which) {
        work(at, app -> {
            final String[] why = {""};
            final List<String> left = TvCleaner.backOn(app, which, why);
            return () -> {
                if (at != null) at.say("");   // R-1751: the page became another one while its question stood there
                if (left != null) MainActivity.healAgain();
                toast(left == null ? why[0] : left.isEmpty() ? which.size() == 1 ? S.t("رجع يشتغل") : S.t("رجعت كلها تشتغل") : S.t("التلفزيون ما رضي يرجّع بعضها. جرّب مرة ثانية."));
                if (left != null && seen.off != null) { List<String> now = new ArrayList<>(seen.off); now.removeAll(which); now.addAll(left); seen.off = now; }
                if (list) { if (seen.off == null || seen.off.isEmpty()) page(true); else extras(); }
            };
        });
    }

    /** the TV had not said it: asked now that the person is here, then the same again; still nothing: why */
    private void again(Item at, final boolean off, final Runnable go) {
        if (!take(at)) return;
        read(true, () -> { if (off ? seen.off != null : seen.open != null) go.run(); else toast(seen.sorry.isEmpty() ? S.t("التلفزيون ما قال لنا. جرّب مرة ثانية.") : seen.sorry); });
    }

    // ---------------------------------------------------------------- the two lists

    private void pick() {
        if (seen.open == null) { again(close, false, this::pick); return; }
        if (seen.open.isEmpty() && seen.asked.isEmpty()) { toast(seen.playing.isEmpty() ? S.t("ما فيه شي مفتوح") : S.t("اللي مفتوح يشتغل الحين، ما نسكّره")); return; }
        final Set<String> picked = new LinkedHashSet<>(TvCleaner.lastNow(this, seen));   // the picks of the last time that are open now
        clear();
        list = true;
        top(S.t("سكّر التطبيقات المفتوحة"), S.t("اختر اللي تبي. تفتحها متى ما بغيت."));
        LinearLayout col = scroller();
        final Item go = new Item(R.drawable.ln_close, S.t("سكّر اللي اخترته"), "");
        final Runnable words = () -> go.say(picked.isEmpty() ? "" : Digits.of(String.valueOf(picked.size())));
        words.run();
        go.setOnClickListener(v -> {
            if (picked.isEmpty()) { toast(S.t("اختر تطبيق أول")); return; }
            pin(() -> work(go, app -> {
                final TvCleaner.Done d = TvCleaner.closePicked(app, new ArrayList<>(picked));   // R-1548: kept as the last way
                return () -> { said(d); if (list) page(true); };   // R-1752: Back was pressed meanwhile: the page is there already, and the focus where the person took it
            }));
        });
        col.addView(go, row(LIST_H, GAP));
        for (Map.Entry<String, String> a : names(seen.playing).entrySet()) {   // R-1547: seen, said, not offered: the arrows pass it by
            Item r = new Item(a.getKey(), a.getValue(), "");
            r.say(S.t("يشتغل الحين"));
            r.setFocusable(false);
            r.setClickable(false);
            col.addView(r, row(LIST_H, GAP));
        }
        List<String> both = new ArrayList<>(seen.open);
        both.addAll(seen.asked);
        Item head = null;
        for (Map.Entry<String, String> a : names(both).entrySet()) {
            final String p = a.getKey();
            final Item r = new Item(p, a.getValue(), "");
            r.setOnClickListener(v -> { if (busy) return; if (!picked.remove(p)) picked.add(p); r.tick(picked.contains(p)); words.run(); });
            r.tick(picked.contains(p));
            col.addView(r, row(LIST_H, GAP));
            if (head == null) head = r;
        }
        (picked.isEmpty() ? head : go).requestFocus();   // with picks one press does it like the last time; without, the first app to pick
    }

    // ---------------------------------------------------------------- R-1681: «مخصّص» and «الكل» in the row

    /** the row's two choices at its end (the owner's picture of 29 Dec 2026): only the one under the focus is lit, the row stays calm; its line says what the lit one does */
    private void choices() {
        close.setFocusable(false);
        close.setClickable(false);
        close.removeView(close.end);
        custom = new Choice(S.t("مخصّص"));
        every = new Choice(S.t("الكل"));
        custom.setOnClickListener(v -> pin(this::pick));
        every.setOnClickListener(v -> pin(this::everything));
        close.addView(custom, new LinearLayout.LayoutParams(px(230), px(92)));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(px(230), px(92));
        p.setMarginStart(px(16));
        close.addView(every, p);
    }

    /** nothing beyond {@code v} on its outer side: the arrow stays, it does not jump to another row (R-1682) */
    private static void side(View v, boolean start) {
        if (start == Dir.rtl()) v.setNextFocusRightId(v.getId());
        else v.setNextFocusLeftId(v.getId());
    }

    private final class Choice extends TextView {
        Choice(String name) {
            super(TvCleanActivity.this);
            TextView like = text(name, 38, medium, look.text);
            setText(name);
            setTypeface(like.getTypeface());
            setTextSize(TypedValue.COMPLEX_UNIT_PX, like.getTextSize());
            setTextDirection(like.getTextDirection());
            setSingleLine(true);
            setGravity(Gravity.CENTER);
            setFocusable(true);
            setDefaultFocusHighlightEnabled(false);   // Android's own faint square stays out of ours (R-1683)
            setClickable(true);
            setId(View.generateViewId());
            dress(false);
        }

        private void dress(boolean has) {
            setTextColor(has ? look.onFocus : look.text);
            setBackground(has ? GlassPaint.focused(TvCleanActivity.this, look, 13) : GlassPaint.fill(TvCleanActivity.this, look.text & 0xFFFFFF | 0x1E000000, 13, 0));
        }

        @Override protected void onFocusChanged(boolean has, int dir, android.graphics.Rect from) {
            super.onFocusChanged(has, dir, from);
            dress(has);
            if (has) tell("");
        }
    }

    /** the row's line: {@code s}, or what the lit choice does */
    private void tell(String s) {
        told = s;
        if (close == null) return;
        boolean all = every != null && every.isFocused();
        close.under.setText(!s.isEmpty() ? s : all ? allLine() : S.t("تفتح القائمة وتختار منها."));
        String row = close.title.getText() + ". ";
        if (custom != null) custom.setContentDescription(row + custom.getText() + ". " + S.t("تفتح القائمة وتختار منها."));
        if (every != null) every.setContentDescription(row + every.getText() + ". " + (s.isEmpty() ? allLine() : s));
    }

    private String allLine() {
        if (seen.open == null) return S.t("يسكّر كل المفتوح بضغطة وحدة.");
        int n = seen.open.size() + seen.asked.size();
        if (n == 0) return seen.playing.isEmpty() ? S.t("ما فيه شي مفتوح") : S.t("اللي مفتوح يشتغل الحين، ما نسكّره");
        return seen.playing.isEmpty() ? S.t("يسكّر %s بضغطة وحدة.", TvCleanWords.apps(n)) : S.t("يسكّر %s بضغطة وحدة، واللي يشتغل الحين يبقى.", TvCleanWords.apps(n));
    }

    /** «الكل»: at once, without the list; what was done stands in the row until the focus moves */
    private void everything() {
        work(close, app -> {
            final TvCleaner.Done d = TvCleaner.closeAll(app);
            return () -> {
                String s = done(d);
                tell(s);
                if (close == null || close.under.getPaint().measureText(s) > close.under.getWidth()) toast(s);   // too long for the row: whole below
            };
        });
    }

    private void extras() {
        if (seen.off == null) { again(extra, true, this::extras); return; }
        if (seen.off.isEmpty()) { toast(S.t("ما فيه تطبيق موقّف")); return; }
        clear();
        list = true;
        top(S.t("التطبيقات الزايدة"), S.t("وقفناها وقت الإعداد. اضغط على اللي تبيه ويرجع يشتغل."));
        LinearLayout col = scroller();
        Item first = null;
        for (Map.Entry<String, String> a : names(seen.off).entrySet()) {
            final String p = a.getKey();
            final Item r = new Item(p, a.getValue(), "");
            r.say(S.t("رجّعه"));
            r.setOnClickListener(v -> pin(() -> on(r, Collections.singletonList(p))));
            col.addView(r, row(LIST_H, GAP));
            if (first == null) first = r;
        }
        if (first != null) first.requestFocus();
    }

    private LinearLayout scroller() {
        LinearLayout col = column();
        col.setPadding(px(24), px(16), px(24), px(80));
        col.setClipToPadding(false);
        col.setClipChildren(false);
        ScrollView s = new ScrollView(this);
        s.setVerticalScrollBarEnabled(false);
        s.setClipToPadding(false);
        s.setFocusable(false);
        s.addView(col, new FrameLayout.LayoutParams(-1, -2));
        root.addView(s, at(WIDE + 48, -1, Dir.start(), EDGE - 24, TOP - 16 + lower()));
        return col;
    }

    /** package → the name the home shows for it, else the app's own; by name */
    private Map<String, String> names(List<String> of) {
        PackageManager pm = getPackageManager();
        Map<String, String> known = new LinkedHashMap<>();
        for (ResolveInfo r : Dock.catalogue(this)) if (of.contains(r.activityInfo.packageName) && !known.containsKey(r.activityInfo.packageName)) known.put(r.activityInfo.packageName, AppNames.label(this, r));
        for (String p : of) if (!known.containsKey(p)) {
            String n = p;
            try { ApplicationInfo i = pm.getApplicationInfo(p, PackageManager.MATCH_DISABLED_COMPONENTS); n = String.valueOf(i.loadLabel(pm)); } catch (PackageManager.NameNotFoundException | RuntimeException ignored) { }
            known.put(p, n);
        }
        List<Map.Entry<String, String>> l = new ArrayList<>(known.entrySet());
        Collections.sort(l, (a, b) -> a.getValue().compareToIgnoreCase(b.getValue()));
        Map<String, String> out = new LinkedHashMap<>();
        for (Map.Entry<String, String> e : l) out.put(e.getKey(), e.getValue());
        return out;
    }

    @Override public void onBackPressed() {
        if (list) { page(true); if (!busy) read(false, null); } else super.onBackPressed();
    }

    // ---------------------------------------------------------------- pieces

    private LinearLayout column() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setLayoutDirection(Dir.layout());
        return c;
    }

    private static final int LETTERS = 12;   // R-1546: room above and below a line, for the dots of a last ya and the tail of a ha: the font reaches deeper than its line

    /** a wide calm box: a picture, a name with one line under it, and a few words at its end; the whole of it turns white under the focus */
    private final class Item extends LinearLayout {
        final TextView title, under, end;
        private final ImageView mark;
        private final boolean ours;

        Item(int icon, String name, String line) { this(getDrawable(icon), true, name, line, 88); }

        /** an app of the TV, with its own picture */
        Item(String pkg, String name, String line) { this(picture(pkg), false, name, line, 88); }

        private Item(Drawable d, boolean ours, String name, String line, int size) {
            super(TvCleanActivity.this);
            this.ours = ours;
            setLayoutDirection(Dir.layout());
            setGravity(Gravity.CENTER_VERTICAL);
            setPadding(px(36), 0, px(36), 0);
            setFocusable(true);
            setDefaultFocusHighlightEnabled(false);   // Android's own faint square stays out of ours (R-1683)
            setClickable(true);
            setId(View.generateViewId());
            mark = new ImageView(TvCleanActivity.this);
            mark.setImageDrawable(d);
            mark.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            int in = px(ours ? 23 : 8);   // the names stand under each other, with our picture or an app's
            mark.setPadding(in, in, in, in);
            addView(mark, new LayoutParams(px(size), px(size)));
            LinearLayout words = column();
            title = text(name, 38, medium, look.text);
            under = text(line, 28, regular, look.sub);
            for (TextView t : new TextView[] {title, under}) { t.setSingleLine(true); t.setIncludeFontPadding(false); t.setPadding(0, px(LETTERS), 0, px(LETTERS)); t.setEllipsize(android.text.TextUtils.TruncateAt.END); words.addView(t, new LayoutParams(-1, -2)); }
            ((LayoutParams) under.getLayoutParams()).topMargin = px(6 - 2 * LETTERS);   // the two lines stand where they stood
            if (line.isEmpty()) under.setVisibility(GONE);
            LayoutParams wp = new LayoutParams(0, -2, 1f);
            wp.setMarginStart(px(32));
            wp.setMarginEnd(px(24));
            addView(words, wp);
            end = text("", 32, regular, look.text);
            end.setSingleLine(true);
            addView(end, new LayoutParams(-2, -2));
            dress(false);
            say("");
        }

        void name(String s) { title.setText(s); say(end.getText().toString()); }

        void say(String s) {
            end.setText(s);
            StringBuilder b = new StringBuilder(title.getText());
            if (under.getVisibility() == VISIBLE) b.append(". ").append(under.getText());
            if (!s.isEmpty()) b.append(": ").append(s);
            setContentDescription(b);
        }

        private ImageView box;
        private boolean ticked;

        /** an app of the list to pick from: a box at its end, filled with a check when it is picked */
        void tick(boolean on) {
            ticked = on;
            if (box == null) {
                box = new ImageView(TvCleanActivity.this);
                box.setPadding(px(9), px(9), px(9), px(9));
                addView(box, new LayoutParams(px(52), px(52)));
            }
            box.setImageDrawable(on ? getDrawable(R.drawable.ic_check) : null);
            setSelected(on);
            setContentDescription(title.getText() + ": " + (on ? S.t("معلّم") : S.t("غير معلّم")));
            dress(isFocused());
        }

        private void dress(boolean has) {
            if (box != null) {
                int full = ticked ? (has ? look.onFocus : look.accent) : (has ? look.onFocus : look.text) & 0xFFFFFF | 0x33000000;
                box.setBackground(GlassPaint.fill(TvCleanActivity.this, full, 7, 0));
                box.setColorFilter(GlassStyle.contrast(0xFFFFFFFF, full) >= GlassStyle.contrast(0xFF14161A, full) ? 0xFFFFFFFF : 0xFF14161A);
            }
            setBackground(has ? GlassPaint.focused(TvCleanActivity.this, look, 16) : GlassPaint.fill(TvCleanActivity.this, rest(), 16, 0));
            title.setTextColor(has ? look.onFocus : look.text);
            end.setTextColor(has ? look.onFocus : look.text);
            under.setTextColor(has ? look.onFocusSub : look.sub);
            if (ours) {
                int ink = has ? look.onFocus : look.text;
                mark.setColorFilter(ink);
                mark.setBackground(GlassPaint.fill(TvCleanActivity.this, ink & 0xFFFFFF | 0x1E000000, 11, 0));
            }
        }

        @Override protected void onFocusChanged(boolean has, int dir, android.graphics.Rect from) {
            super.onFocusChanged(has, dir, from);
            dress(has);
        }
    }

    private Drawable picture(String pkg) {
        try { return getPackageManager().getApplicationIcon(pkg); } catch (PackageManager.NameNotFoundException | RuntimeException e) { return getDrawable(R.drawable.ic_apps); }
    }

    private void toast(String s) { if (!s.isEmpty()) Say.make(this, s, android.widget.Toast.LENGTH_LONG).show(); }

    private boolean coded() { return gate.asks(Parental.state(this).pinSet, Parental.SESSION.has(ParentalPolicy.OWN_SETTINGS)); }

    /** the family's code once for this visit, when one is set */
    private void pin(final Runnable go) {
        if (busy) { toast(S.t("لحظات")); return; }
        if (!coded()) { go.run(); return; }
        final int visit = gate.visit();
        Parental.confirm(this, Parental.adhanFirst(this), S.t("تنظيف التلفزيون"), () -> { gate.opened(visit); if (gate.same(visit)) go.run(); }, () -> { });
    }
}
