package sa.urtv.home;

import android.app.Activity;
import android.content.pm.PackageInfo;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

import sa.urtv.home.phone.PhoneUpdater;
import sa.urtv.home.phone.QrCode;
import sa.urtv.home.phone.UpdateText;
import sa.urtv.home.phone.QrView;

/**
 * «أرسل تقرير», opened from the screensaver's settings: the report's few lines (Report) shown as they are, and a QR code to docs/share with
 * them. Nothing is sent from the TV: the owner sends it from the phone if they want. Back closes it.
 */
public class ReportActivity extends Activity {
    /** «اللغة» (docs/ENGLISH.md): with Arabic the context itself, with English an English one */
    @Override protected void attachBaseContext(android.content.Context b) { super.attachBaseContext(S.box(b)); }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Digits.init(this);
        Wide page = Wide.page(this, HEAD);
        GlassStyle.Look look = GlassSource.behindBox(this, page.root);
        page.say("أرسل ملاحظة عن النسخة التجريبية".equals(getIntent().getStringExtra("row")) ? S.t("أرسل ملاحظة عن النسخة التجريبية") : S.tv(Report.TITLE), S.tv(Report.HOW));
        if (getResources().getConfiguration().fontScale > 1.15f) ((TextView) page.head.getChildAt(1)).setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);   // large letters: still larger than the usual ones, and the code keeps its size
        ScrollView scroll = page.scroll;
        scroll.setLayoutDirection(Dir.layout());
        LinearLayout col = page.list;
        long saver = PhoneUpdater.installedCode(this, "sa.urtv.screensaver");   // the build of each app, written as everywhere (UpdateText.versionOf)
        final String homeV = PhoneUpdater.installedName(this), saverV = saver < 0 ? null : UpdateText.versionOf(BuildConfig.MARKETING, (int) saver);
        final List<String> errors = new ArrayList<>();
        String crashed = getIntent().getStringExtra("error");   // BetaNotes: the class name of the crash that restarted the home (Report.name cleans it again)
        if (crashed != null && !crashed.isEmpty()) errors.add(crashed);
        // what it is about: one pick from a short list, so a report is never empty (a short row each; OK picks)
        col.addView(text(S.tv(Report.ABOUT), 16, "Medium", look.accent), lp(dp(6)));
        final TextView[] rowsOf = new TextView[Report.TOPICS.length];
        final TextView shown = text("", 15, "Regular", look.sub);
        shown.setTextDirection(View.TEXT_DIRECTION_LTR);   // the report's own lines are English, as share.py writes them
        shown.setGravity(Gravity.START);
        final LinearLayout qrBox = new LinearLayout(this);
        final Runnable[] refresh = new Runnable[1];
        for (int i = 0; i < Report.TOPICS.length; i++) {
            final int at = i;
            TextView r = text(S.tv(Report.TOPICS[i][1]), 17, "Medium", look.text);
            r.setFocusable(true);
            r.setClickable(true);
            r.setPadding(dp(16), dp(10), dp(16), dp(10));
            GlassPaint.card(r, look, 12);
            r.setOnClickListener(v -> { topic = Report.TOPICS[at][0]; refresh[0].run(); });
            rowsOf[i] = r;
            col.addView(r, lp(dp(8)));
        }
        refresh[0] = () -> {
            for (int i = 0; i < rowsOf.length; i++) rowsOf[i].setText((Report.TOPICS[i][0].equals(topic) ? "✓ " : "") + S.tv(Report.TOPICS[i][1]));
            if (loading) {
                shown.setText(S.t("جاري التحميل…"));
                return;
            }
            List<String> lines = Report.lines(homeV, saverV, Build.VERSION.RELEASE, Build.VERSION.SDK_INT, webView(), topic,
                    GlassSource.lookName(this), GlassSource.light(this) ? "light" : "dark", HomeCard.footballShown ? "football" : "standard", LiteAutoStore.report(this), errors);   // (the «ram» preferences Ram.tier already holds in memory)
            lines = Report.withChannel(lines, sa.urtv.home.phone.UpdateChannel.cached());   // 4.3.3 hotfix: the kept word, no query on the UI thread; «channel: beta|latest»: the nightly analysis splits the two
            lines = Report.withSpeed(lines, speedHow);
            if (!trial.isEmpty()) lines.add(Math.min(4, lines.size()), trial);   // 4.4 (R-595): the home trial's state, before the long lines a full code would drop
            shown.setText(String.join("\n", lines));
            qrBox.removeAllViews();
            String url = Report.url(lines);
            if (url != null) {
                QrView qr = new QrView(this);
                QrCode code = QrCode.encodeLarge(url);
                qr.setCode(code);
                int side = Report.side(code.size, roomForCode(page));   // R-982: as large as the page allows, its words under it whole
                qrBox.addView(qr, new LinearLayout.LayoutParams(side, side));
            }
        };
        refresh[0].run();
        col.addView(text(S.tv(Report.WHAT), 16, "Medium", look.accent), lp(dp(6)));
        col.addView(shown, lp(dp(24)));
        TextView back = text(S.tv(Report.BACK), 18, "Medium", look.text);
        back.setFocusable(true);
        back.setClickable(true);
        back.setPadding(dp(22), dp(12), dp(22), dp(12));
        GlassPaint.card(back, look, 14);   // the focus fill and the focus ink, as every button of the glass look
        back.setOnClickListener(v -> finish());
        col.addView(back, new LinearLayout.LayoutParams(-2, -2));
        LinearLayout.LayoutParams qp = new LinearLayout.LayoutParams(-2, -2);   // the code right under the title, whole with large letters too; what to do with it under it, the choices beside them (24 Dec 2026)
        qp.topMargin = dp(8);
        page.head.addView(qrBox, 1, qp);
        setContentView(page.root);
        rowsOf[0].post(rowsOf[0]::requestFocus);
        // 4.4 QA-13, 4.3.9: logcat of this process is read on a thread (a child process: never on the UI thread), 1.5 s at most; the lines and the code come after it
        logRead = new LogRead(recent -> {
            if (isFinishing() || isDestroyed()) return;
            loading = false;
            if (!recent.isEmpty()) {
                if (crashed != null && !crashed.isEmpty() && !recent.contains(crashed)) recent.add(crashed);
                errors.clear();
                errors.addAll(recent);
            }
            refresh[0].run();
        });
        logRead.start();
        final android.content.Context app = getApplicationContext();
        new Thread(() -> {   // 4.4 (R-595): the home trial's state, from its files
            final String line = sa.urtv.home.setup.HomeState.reportLine(app), how = ControlCenter.speedHow(app);
            runOnUiThread(() -> { trial = line; speedHow = how; if (!loading && !isDestroyed()) refresh[0].run(); });
        }, "report-trial").start();
    }

    /** the code's column (dp), and the most the code itself takes of it */
    private static final int HEAD = 336, MOST = 304;

    /** the height left for the code between the title and the words under it, both as they are now (any language, any letter size) */
    private int roomForCode(Wide page) {
        int wide = View.MeasureSpec.makeMeasureSpec(dp(HEAD), View.MeasureSpec.EXACTLY), free = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED);
        int high = Math.round(getResources().getDisplayMetrics().heightPixels * 0.9f) - page.box.getPaddingTop() - page.box.getPaddingBottom() - dp(8 + 6 + 2);
        for (int i = 0; i < page.head.getChildCount(); i++) {
            View v = page.head.getChildAt(i);
            if (!(v instanceof TextView)) continue;
            v.measure(wide, free);
            high -= v.getMeasuredHeight();
        }
        return Math.min(dp(MOST), Math.max(dp(200), high));
    }

    private boolean loading = true;
    private String speedHow;   // how the last speed test went (ControlCenter.speedHow)
    private String trial = "";
    private LogRead logRead;

    @Override protected void onDestroy() {
        if (logRead != null) logRead.cancel();
        super.onDestroy();
    }

    /** Only the main thread owns the callback. A slow start may return after cancellation. */
    private static final class LogRead {
        private final Handler main = new Handler(Looper.getMainLooper());
        private final Runnable timeout = () -> finish(new ArrayList<>());
        private java.util.function.Consumer<List<String>> callback;
        private volatile Process process;
        private volatile boolean cancelled;

        LogRead(java.util.function.Consumer<List<String>> callback) { this.callback = callback; }

        void start() {
            main.postDelayed(timeout, 1500);
            new Thread(() -> {
                List<String> recent = recentErrors();
                main.post(() -> finish(recent));
            }, "report-logcat").start();
        }

        private void finish(List<String> recent) {
            if (callback == null) return;
            java.util.function.Consumer<List<String>> ready = callback;
            cancel();
            ready.accept(recent);
        }

        void cancel() {
            callback = null;
            main.removeCallbacks(timeout);
            cancelled = true;
            Process p = process;
            if (p != null) p.destroyForcibly();
        }

        /** the exception class names this app's own log shows (logcat of our own process needs no permission), at most five, nothing else of any line */
        private List<String> recentErrors() {
            List<String> out = new ArrayList<>();
            try {
                if (cancelled) return out;
                Process p = process = new ProcessBuilder("logcat", "-d", "-t", "400", "--pid=" + android.os.Process.myPid(), "*:E").redirectErrorStream(true).start();
                if (cancelled) return out;
                java.util.regex.Pattern n = java.util.regex.Pattern.compile("\\b([A-Za-z_][A-Za-z0-9_]*(?:\\.[A-Za-z_][A-Za-z0-9_]*)*(?:Exception|Error))\\b");
                try (java.io.BufferedReader r = new java.io.BufferedReader(new java.io.InputStreamReader(p.getInputStream(), "UTF-8"))) {
                    for (String line; (line = r.readLine()) != null; ) {
                        java.util.regex.Matcher m = n.matcher(line);
                        while (m.find()) { String c = m.group(1); if (!out.contains(c)) out.add(c); }
                    }
                }
            } catch (Exception | Error ignored) {
            } finally {
                Process p = process;
                if (p != null) p.destroyForcibly();
                process = null;
            }
            return out.size() > 5 ? out.subList(out.size() - 5, out.size()) : out;
        }

    }

    private String topic = "other";   // the pick; «شي ثاني» until the person chooses

    private static String webView() {
        try {
            PackageInfo p = android.webkit.WebView.getCurrentWebViewPackage();
            if (p == null) return "none";   // 4.3.5: a TV without a WebView says so (the home runs without its card: WebViews)
            // the package (4.3.5: a CVTE set's own WebView tells more than its number) and its build number (no versionName is read anywhere: tests/version_name_test.py)
            return p.packageName + "-" + (Build.VERSION.SDK_INT >= 28 ? p.getLongVersionCode() : (long) p.versionCode);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private TextView text(String s, float sp, String weight, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setLineSpacing(dp(4), 1f);
        try { t.setTypeface(Typeface.createFromAsset(getAssets(), "fonts/Thmanyah-" + weight + ".otf")); }
        catch (RuntimeException ignored) { }
        return t;
    }

    private LinearLayout.LayoutParams lp(int bottom) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.bottomMargin = bottom;
        return p;
    }

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
