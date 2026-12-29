package sa.urtv.home;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ContentValues;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.os.SystemClock;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.text.InputFilter;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/**
 * «المهام»: the tasks kept by the screensaver app (its ConfigProvider, same signing key), listed with OK to mark
 * one done, «حذف» beside each, a text field with «إضافة» (the TV keyboard's own mic dictates into it, so it works where
 * the system's speech window does not, e.g. Google TV), and a mic that starts Android's speech recognizer when the TV has one. Said in Arabic:
 * «أضف مهمة …» adds, «خلصت …» finishes, «احذف …» deletes (TaskVoice). Nothing changes until «نعم» is pressed.
 * No dialogs, like DockActivity: rows are built right-aligned by hand. `am start -n sa.urtv.home/.TasksActivity`.
 */
public class TasksActivity extends Activity implements sa.urtv.home.phone.TextTarget {
    /** «اللغة» (docs/ENGLISH.md): with Arabic the context itself, with English an English one */
    @Override protected void attachBaseContext(android.content.Context b) { super.attachBaseContext(S.box(b)); }

    private static final Uri TASKS = Uri.parse("content://sa.urtv.screensaver.config/tasks");
    private static final int SPEECH = 41;
    /** from the home screen's «المهام» card (kept for the callers); the list opens with the focus on the text field either way (tester T1) */
    static final String EXTRA_MIC = "mic";
    /** the keyboard's action key: its own id with the label «إضافة», so a keyboard that shows labels reads «إضافة», not ✓ (DONE stays the fallback) */
    static final int ACTION_ADD = 100;
    private int GOLD, INK, TEXT, DIM;   // from the glass look (glass(), before anything is drawn)
    private GlassStyle.Look look;
    private static final int MAX_CHARS = 60;   // as the screensaver keeps them (Prefs.TASK_CHARS)

    private final List<String> texts = new ArrayList<>();
    private final List<Boolean> dones = new ArrayList<>();
    /** each task's own id, which stays with it when the list moves or two tasks say the same (0: an older screensaver app that gives none) */
    private final List<Long> ids = new ArrayList<>();
    /** each task's appointment (epoch ms, 0 = no reminder); empty when the screensaver app is older than reminders */
    private final List<Long> dues = new ArrayList<>();
    private LinearLayout list, confirm;
    private TextView status, question;
    private View mic, yes, no, addBtn;
    private EditText field;   // the task typed (or dictated by the keyboard's mic): «إضافة» or the keyboard's action key adds it
    private long listenedAt;   // when the speech window was opened (SystemClock.elapsedRealtime), to tell one that never worked
    private Runnable onYes;
    private boolean fieldFirst = true;   // the first render puts the focus on the text field, later ones on the list as always

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Digits.init(this);
        Wide page = Wide.page(this, 288);   // a new task, and the list beside it (24 Dec 2026)
        glass(page.root);   // the glass look: the home's photo, small and blurred once, under its veil
        ScrollView scroll = page.scroll;
        LinearLayout col = page.head;
        col.addView(Wide.hero(this, look, S.t("المهام")), right(dp(4)));
        col.addView(text(S.t("خلّصت مهمة؟ اضغط عليها اختيار. ولمهمة جديدة اكتبها واضغط إضافة، أو اضغط تكلّم وقلها بصوتك. وتقدر تقول: خلصت … أو احذف …"), 14, "Regular", DIM), right(dp(10)));

        field = new EditText(this);
        field.setId(View.generateViewId());
        field.setHint(S.t("اكتب المهمة هنا"));
        field.setHintTextColor(DIM);
        field.setTextColor(TEXT);
        field.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        field.setSingleLine(true);
        field.setInputType(InputType.TYPE_CLASS_TEXT);   // plain text: the keyboard's dictation writes here
        field.setImeOptions(EditorInfo.IME_ACTION_DONE | EditorInfo.IME_FLAG_NO_EXTRACT_UI);   // the action key is «إضافة», never a search
        field.setImeActionLabel(S.t("إضافة"), ACTION_ADD);
        field.setFilters(new InputFilter[] { new InputFilter.LengthFilter(MAX_CHARS) });
        field.setTextDirection(Dir.text());
        field.setGravity(Dir.start() | Gravity.CENTER_VERTICAL);
        field.setPadding(dp(16), dp(10), dp(16), dp(10));
        field.setFocusable(true);
        field.setFocusableInTouchMode(true);
        try { field.setTypeface(Typeface.createFromAsset(getAssets(), "fonts/Thmanyah-Medium.otf")); }
        catch (RuntimeException ignored) { }
        field.setOnFocusChangeListener((v, has) -> field.setHintTextColor(has ? look.onFocusSub : DIM));   // before card(): it keeps this one
        GlassPaint.card(field, look, 14);   // the same panel and solid focus fill as every button: the focus is clear
        field.setOnEditorActionListener((v, action, e) -> {
            boolean enter = e != null && e.getKeyCode() == KeyEvent.KEYCODE_ENTER;
            if (action == ACTION_ADD || action == EditorInfo.IME_ACTION_DONE || (enter && e.getAction() == KeyEvent.ACTION_DOWN)) { addTyped(); return true; }
            return enter;   // the key-up of an Enter we already took
        });
        col.addView(field, right(dp(8)));

        LinearLayout actions = new LinearLayout(this);
        actions.setGravity(Dir.start());
        addBtn = pill("إضافة", GOLD, v -> addTyped());
        actions.addView(addBtn, new LinearLayout.LayoutParams(dp(110), dp(40)));
        mic = pill(S.t("تكلّم"), GOLD, v -> listen());
        micIcon((TextView) mic);
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(-2, dp(40));   // as wide as its icon and word: they stand together
        mp.setMarginStart(dp(10));
        actions.addView(mic, mp);   // to the left of «إضافة» (the right in English)
        col.addView(actions, new LinearLayout.LayoutParams(-1, -2));
        field.setNextFocusDownId(addBtn.getId());
        addBtn.setNextFocusUpId(field.getId());
        mic.setNextFocusUpId(field.getId());
        if (Dir.rtl()) addBtn.setNextFocusLeftId(mic.getId()); else addBtn.setNextFocusRightId(mic.getId());
        if (Dir.rtl()) mic.setNextFocusRightId(addBtn.getId()); else mic.setNextFocusLeftId(addBtn.getId());
        status = text("", 14, "Medium", GOLD);
        col.addView(status, right(dp(8)));

        confirm = new LinearLayout(this);
        confirm.setOrientation(LinearLayout.VERTICAL);
        confirm.setVisibility(View.GONE);
        confirm.setPadding(dp(16), dp(12), dp(16), dp(12));
        confirm.setBackground(GlassPaint.dialog(this, look));   // the question: a glass panel of its own
        question = text("", 17, "Medium", TEXT);
        confirm.addView(question, right(dp(10)));
        LinearLayout buttons = new LinearLayout(this);
        buttons.setGravity(Dir.start());
        yes = pill(S.t("نعم"), GOLD, v -> answer(true));
        no = pill(S.t("لا"), DIM, v -> answer(false));
        buttons.addView(yes, new LinearLayout.LayoutParams(dp(90), dp(38)));
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(dp(90), dp(38));
        np.setMarginStart(dp(10));
        buttons.addView(no, np);
        confirm.addView(buttons, new LinearLayout.LayoutParams(-1, -2));
        col.addView(confirm, right(dp(12)));

        list = page.list;
        // the D-pad ids of these rows are left-to-right: pinned, so a TV set to Arabic does not mirror the rows under them. English is the
        // mirror of the Arabic screen: the same rows laid out right to left, their margins at the end and their ◀▶ ids swapped (Dir.rtl())
        scroll.setLayoutDirection(Dir.layout(!Dir.rtl()));
        setContentView(page.root);

        if (!hasRecognizer()) noMic(S.t("الإدخال بالصوت ما يشتغل على هالتلفزيون. اكتب المهمة في الخانة، أو استخدم مايك لوحة المفاتيح"));
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (fieldFirst && field != null) field.post(field::requestFocus);   // ready to type while the list is still on its way
        refresh(0);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        io.shutdown();   // what is queued (a change, the reminders' alarm) still runs; nothing new
    }

    // ---------------------------------------------------------------- list

    /**
     * 4.4 QA-12: the screensaver's tasks provider is asked on this screen's own thread (io), one job at a time and in order, and the answer
     * is drawn on the UI thread when it comes; a key, onCreate and onResume never wait on the other process. The list on screen is the last
     * answer (empty, and not yet drawn, until the first one).
     */
    private final java.util.concurrent.ExecutorService io = java.util.concurrent.Executors.newSingleThreadExecutor();
    private boolean loadOk = true;   // false: the screensaver app is missing, too old or refuses us (the last answer)

    /** the tasks as one answer of the provider; ok is false when the screensaver app is missing, too old or refuses us */
    private static final class Tasks {
        final List<String> texts = new ArrayList<>();
        final List<Boolean> dones = new ArrayList<>();
        final List<Long> ids = new ArrayList<>();
        final List<Long> dues = new ArrayList<>();
        boolean ok;
    }

    /** the provider's list: a cross-process query, only ever on the io thread */
    private static Tasks fetch(android.content.Context app) {
        Tasks r = new Tasks();
        try (Cursor c = !HomePage.providerIsOurs(app) ? null : app.getContentResolver().query(TASKS, null, null, null, null)) {
            if (c == null) return r;
            while (c.moveToNext()) {
                r.texts.add(c.getString(1));
                r.dones.add(c.getInt(2) != 0);
                r.ids.add(c.getColumnCount() > 4 ? c.getLong(4) : 0L);
                r.dues.add(c.getColumnCount() > 5 ? c.getLong(5) : 0L);
            }
            r.ok = true;
        } catch (RuntimeException e) {
            r = new Tasks();
        }
        return r;
    }

    /** the answer becomes the list on screen (UI thread) */
    private void apply(Tasks t) {
        texts.clear(); texts.addAll(t.texts);
        dones.clear(); dones.addAll(t.dones);
        ids.clear(); ids.addAll(t.ids);
        dues.clear(); dues.addAll(t.dues);
        loadOk = t.ok;
    }

    private void post(Runnable r) {
        runOnUiThread(() -> { if (!isDestroyed() && !isFinishing()) r.run(); });
    }

    /** asks the provider on the io thread, then draws the list (focus: the row to keep) */
    private void refresh(final int focus) {
        final android.content.Context app = getApplicationContext();
        io.execute(() -> {
            final Tasks t = fetch(app);
            post(() -> { apply(t); render(focus); });
        });
    }

    /** «٥:٠٠ م» of an appointment, with the day when it is not today (the city's clock) */
    private String reminderWhen(long due) {
        java.util.TimeZone tz = ZoneFix.tvZone();
        try {
            String[] z = ConfigSnapshot.ui(this).cityZone();
            if (z != null) tz = ZoneFix.zone(ClockZone.valid(z[1]));
        } catch (RuntimeException ignored) { }
        java.util.Calendar c = java.util.Calendar.getInstance(tz), n = java.util.Calendar.getInstance(tz);
        c.setTimeInMillis(due);
        String time = ClockText.time(c.get(java.util.Calendar.HOUR_OF_DAY), c.get(java.util.Calendar.MINUTE), Digits.clock24(), Digits.latin());
        if (c.get(java.util.Calendar.YEAR) == n.get(java.util.Calendar.YEAR) && c.get(java.util.Calendar.DAY_OF_YEAR) == n.get(java.util.Calendar.DAY_OF_YEAR)) return time;
        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("EEEE d MMMM", S.lang().equals(Tr.EN) ? java.util.Locale.ENGLISH : new java.util.Locale("ar"));
        f.setTimeZone(tz);
        return DigitsText.convert(f.format(new java.util.Date(due)), Digits.latin()) + "  " + time;
    }

    /** draws the list as last answered (UI thread, no query) */
    private void render(int focus) {
        boolean ok = loadOk;
        list.removeAllViews();
        if (!ok) status.setText(S.t("تطبيق شاشة التوقف غير مثبّت أو قديم"));
        else if (texts.isEmpty()) list.addView(Wide.nothing(this, S.t("ما عندك مهام اليوم")), Wide.under(this, 0));
        View first = null, wanted = null;
        for (int i = 0; i < texts.size(); i++) {
            final String t = texts.get(i);
            final boolean done = dones.get(i);
            final long id = ids.get(i);
            LinearLayout r = new LinearLayout(this);
            r.setMinimumHeight(dp(56));   // every row the same height, its card and buttons filling it: the gap between two rows is the same everywhere (16, then 20, step 27)
            View del = pill(S.t("حذف"), look.warn, v -> ask(S.t("أحذف %s؟", t), () -> delete(t, id)));
            r.addView(del, new LinearLayout.LayoutParams(dp(84), -1));
            final long due = i < dues.size() ? dues.get(i) : 0L;
            View bell = null;
            if (!done && id > 0 && dues.size() == texts.size()) {   // «ذكّرني»: this task's reminder page (the screensaver app must know reminders)
                bell = pill(S.t("ذكّرني"), GOLD, v -> startActivity(new Intent(this, TaskReminderActivity.class).putExtra(TaskReminderActivity.EXTRA_ID, id)));
                LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(dp(96), -1);
                bp.setMarginStart(dp(8));
                r.addView(bell, bp);
            }
            View card = card((done ? "✓  " : "●  ") + t + (due > 0 && !done ? "   🔔 " + reminderWhen(due) : ""), done, v -> {
                if (done) toast(S.t("هذي المهمة منجزة"));
                else markDone(t, id);
            });
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, -1, 1f);
            cp.setMarginStart(dp(10));
            ((TextView) card).setGravity(Gravity.CENTER_VERTICAL | Dir.start());
            r.addView(card, cp);
            if (Dir.rtl()) card.setNextFocusLeftId(del.getId()); else card.setNextFocusRightId(del.getId());
            if (Dir.rtl()) del.setNextFocusRightId(card.getId()); else del.setNextFocusLeftId(card.getId());
            if (bell != null) {   // the row from the card outwards: the card, «ذكّرني», «حذف»
                if (Dir.rtl()) { card.setNextFocusLeftId(bell.getId()); bell.setNextFocusRightId(card.getId()); bell.setNextFocusLeftId(del.getId()); del.setNextFocusRightId(bell.getId()); }
                else { card.setNextFocusRightId(bell.getId()); bell.setNextFocusLeftId(card.getId()); bell.setNextFocusRightId(del.getId()); del.setNextFocusLeftId(bell.getId()); }
            }
            list.addView(r, rowParams());
            if (first == null) first = card;
            if (i == focus) wanted = card;
        }
        View f = wanted != null ? wanted : first != null ? first : mic.getVisibility() == View.VISIBLE ? mic : field;
        if (fieldFirst) f = field;   // the first render: the text field, ready to type (OK opens the keyboard); «تكلّم» is one ▼ ◀ away
        boolean typing = field != null && field.hasFocus() && !fieldFirst;   // 4.4 review: a late render (an add's answer) must not take the focus from the person typing the next task
        fieldFirst = false;
        if (f != null && !typing && confirm.getVisibility() != View.VISIBLE) f.post(f::requestFocus);
    }

    // ---------------------------------------------------------------- changes (the list itself lives in the screensaver app)

    /** id is the task the person pointed at (0 when it is not known: found again by its text, the first open one) */
    private void markDone(String t, long id) { change(DONE, t, id, S.t("تم: %s", t), this::failed); }

    private void delete(String t, long id) { change(DELETE, t, id, S.t("انحذفت: %s", t), this::failed); }

    /** Text typed on the phone («تحكم من الجوال») becomes a task, like a spoken one. */
    @Override public boolean acceptText(String t) {
        String text = TaskVoice.typed(t, MAX_CHARS);
        if (text.isEmpty()) return false;
        add(text);
        return true;
    }

    /** «إضافة» / the keyboard's action key / Enter: the field's text becomes a task, the same insert as `saver.sh tasks add` (ConfigProvider -> Prefs.addTask). */
    private void addTyped() {
        String t = TaskVoice.typed(field.getText().toString(), MAX_CHARS);
        if (t.isEmpty()) { toast(S.t("اكتب المهمة أولاً")); return; }
        if (add(t)) field.setText("");   // a refused one (full list) keeps its words
        hideKeyboard();
        field.post(field::requestFocus);   // ready for the next one
    }

    private void hideKeyboard() {
        InputMethodManager m = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (m != null) m.hideSoftInputFromWindow(field.getWindowToken(), 0);
    }

    private boolean add(String t) {
        if (texts.size() >= MAX_TASKS) { toast(S.t("%s مهمة كحد أقصى", ar(MAX_TASKS))); return false; }   // said on the screen (a toast alone was not seen on the TV, step 27)
        // the insert is on the io thread; a refused one (full list, empty text) says so when the provider answers and puts the words back in the field
        change(ADD, t, 0, S.t("انضافت: %s", t),
                () -> { toast(S.t("ما أضفت المهمة: القائمة ممتلئة (%s) أو النص فاضي", ar(MAX_TASKS))); if (field.getText().length() == 0) field.setText(t); });
        return true;
    }

    private static final int ADD = 0, DONE = 1, DELETE = 2;

    /**
     * One change of the screensaver's list, off the UI thread: the write, the reminders' alarm (a task done or deleted may have been the next
     * reminder), then the fresh list; the UI thread then says what happened and draws it.
     */
    private void change(final int kind, final String t, final long id, final String okMsg, final Runnable refused) {
        final android.content.Context app = getApplicationContext();
        io.execute(() -> {
            boolean ok;
            try {
                if (kind == ADD) {
                    ContentValues v = new ContentValues();
                    v.put("t", t);
                    ok = HomePage.providerIsOurs(app) && app.getContentResolver().insert(TASKS, v) != null;
                } else {
                    boolean open = kind == DONE;
                    Tasks cur = id > 0 ? null : fetch(app);
                    long which = id > 0 ? id : idOf(cur, t, open);
                    int n = which > 0 ? 0 : numberOf(cur, t, open);
                    if (which <= 0 && n <= 0) ok = false;
                    else if (kind == DONE) {
                        ContentValues v = new ContentValues();
                        if (which > 0) v.put("id", which); else v.put("i", n);
                        ok = app.getContentResolver().update(TASKS, v, null, null) > 0;
                    } else {
                        Uri uri = which > 0 ? TASKS.buildUpon().appendPath("id").appendPath(String.valueOf(which)).build()
                                : TASKS.buildUpon().appendPath(String.valueOf(n)).build();
                        ok = app.getContentResolver().delete(uri, null, null) > 0;
                    }
                }
                ReminderScheduler.schedule(app);
            } catch (RuntimeException e) {   // SecurityException: not the same signing key; or the app is gone
                ok = false;
            }
            final boolean done = ok;
            final Tasks fresh = fetch(app);
            post(() -> {
                apply(fresh);
                if (done) { render(0); toast(okMsg); }
                else refused.run();
            });
        });
    }

    private void failed() {
        toast(S.t("تعذّر التعديل، افتح المهام من جديد"));
        render(0);
    }

    /** the id of the first task with this text (an open one when openOnly) in this answer; 0 when there is none, or the app gives no ids */
    private static long idOf(Tasks cur, String t, boolean openOnly) {
        if (cur == null || !cur.ok) return 0;
        for (int i = 0; i < cur.texts.size(); i++)
            if (cur.texts.get(i).equals(t) && !(openOnly && cur.dones.get(i))) return cur.ids.get(i);
        return 0;
    }

    /** the number the screensaver gives it now (from 1), found again by its text: for an older screensaver app that has no ids */
    private static int numberOf(Tasks cur, String t, boolean openOnly) {
        if (cur == null || !cur.ok) return 0;
        for (int i = 0; i < cur.texts.size(); i++)
            if (cur.texts.get(i).equals(t) && !(openOnly && cur.dones.get(i))) return i + 1;
        return 0;
    }

    // ---------------------------------------------------------------- confirm

    private void ask(String q, Runnable yesAction) {
        onYes = yesAction;
        question.setText(q);
        confirm.setVisibility(View.VISIBLE);
        yes.post(yes::requestFocus);
    }

    private void answer(boolean ok) {
        Runnable r = onYes;
        onYes = null;
        confirm.setVisibility(View.GONE);
        if (ok && r != null) r.run();
        else render(0);
    }

    @Override
    public void onBackPressed() {
        if (confirm.getVisibility() == View.VISIBLE) answer(false);
        else super.onBackPressed();
    }

    // ---------------------------------------------------------------- voice

    private Intent speechIntent() {
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-SA");
        i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3);
        i.putExtra(RecognizerIntent.EXTRA_PROMPT, "أضف مهمة … / خلصت … / احذف …");
        return i;
    }

    /** the TV offers a recognizer: a RecognitionService (SpeechRecognizer) or an activity for RECOGNIZE_SPEECH (both visible through the manifest's queries) */
    private boolean hasRecognizer() {
        return SpeechRecognizer.isRecognitionAvailable(this) || speechIntent().resolveActivity(getPackageManager()) != null;
    }

    /** no (working) voice here: no dead button, the typed field is the way */
    private void noMic(String why) {
        mic.setVisibility(View.GONE);
        if (Dir.rtl()) addBtn.setNextFocusLeftId(View.NO_ID); else addBtn.setNextFocusRightId(View.NO_ID);   // on to the list beside it
        status.setText(why);
    }

    private void listen() {
        status.setText("");
        onYes = null;
        confirm.setVisibility(View.GONE);
        listenedAt = SystemClock.elapsedRealtime();
        try { startActivityForResult(speechIntent(), SPEECH); }
        catch (ActivityNotFoundException | SecurityException e) {
            noMic(S.t("الإدخال بالصوت ما يشتغل على هالتلفزيون. اكتب المهمة في الخانة"));
            field.post(field::requestFocus);
        }
    }

    @Override
    protected void onActivityResult(int code, int result, Intent data) {
        super.onActivityResult(code, result, data);
        if (code == SPEECH && TaskVoice.micDead(result == RESULT_CANCELED && data == null, SystemClock.elapsedRealtime() - listenedAt)) {
            // a window that opened and closed at once with nothing (Google TV's search): the button would stay dead, so it goes
            noMic(S.t("الإدخال بالصوت ما يشتغل على هالتلفزيون (فتح وقفل بدون صوت). اكتب المهمة في الخانة، أو استخدم مايك لوحة المفاتيح"));
            field.post(field::requestFocus);
            return;
        }
        if (code != SPEECH || result != RESULT_OK || data == null) return;
        ArrayList<String> heard = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
        if (heard == null || heard.isEmpty()) {   // #48: a recognizer (Google TV's assistant) that hands the words back as a search query
            String q = data.getStringExtra(android.app.SearchManager.QUERY);
            if (q == null || q.trim().isEmpty()) return;
            heard = new ArrayList<>();
            heard.add(q);
        }
        TaskVoice.Result r = null;   // against the list on screen (the last answer; the screen's return refreshes it)
        for (String h : heard) {   // the recognizer's best guess first; the first one that is a command
            r = TaskVoice.understand(h, texts, dones);
            if (r.kind != TaskVoice.Kind.NONE) break;
        }
        if (r.kind == TaskVoice.Kind.NONE) r = TaskVoice.spoken(heard.get(0), texts, dones, MAX_CHARS);   // #48: just the task, said with no «أضف»: asked as one to add
        status.setText(S.t("سمعت: %s", heard.get(0)));
        switch (r.kind) {
            case ADD: {
                final String t = clip(r.text);
                ask(S.t("أضيف %s؟", t), () -> add(t));
                break;
            }
            case DONE: {
                final String t = r.text;
                ask(S.t("خلصت %s؟", t), () -> markDone(t, 0));
                break;
            }
            case DELETE: {
                final String t = r.text;
                ask(S.t("أحذف %s؟", t), () -> delete(t, 0));
                break;
            }
            case NO_MATCH:
                status.setText(S.t("ما لقيت مهمة تطابق %s", r.text));
                break;
            case AMBIGUOUS:
                status.setText(S.t("أكثر من مهمة تطابق %s، قل جزءاً أوضح", r.text));
                break;
            default:
                status.setText(S.t("ما فهمت. قل: أضف مهمة … أو خلصت … أو احذف …"));
        }
    }

    private static String clip(String s) {
        s = s.replaceAll("\\s+", " ").trim();
        return s.length() > MAX_CHARS ? s.substring(0, MAX_CHARS).trim() : s;
    }

    // ---------------------------------------------------------------- views

    private View card(String label, boolean done, View.OnClickListener click) {
        TextView c = text(label, 17, "Medium", done ? DIM : TEXT);
        c.setPadding(dp(16), dp(12), dp(16), dp(12));
        c.setFocusable(true);
        c.setClickable(true);
        c.setId(View.generateViewId());
        GlassPaint.card(c, look, 14);   // the panel, the solid focus fill and its ink while focused
        c.setOnClickListener(click);
        return c;
    }

    /** the microphone before the word, in the word's own colour (R-968: it was an emoji) */
    private void micIcon(TextView t) {
        android.graphics.drawable.Drawable d = getDrawable(R.drawable.ic_mic).mutate();
        int side = Math.round(t.getTextSize() * 1.4f);
        d.setBounds(0, 0, side, side);
        d.setTintList(t.getTextColors());
        t.setCompoundDrawablesRelative(d, null, null, null);
        final View.OnFocusChangeListener was = t.getOnFocusChangeListener();   // GlassPaint.card's: the word's colour
        t.setOnFocusChangeListener((v, has) -> { if (was != null) was.onFocusChange(v, has); d.setTintList(t.getTextColors()); });
        t.setCompoundDrawablePadding(Math.round(t.getTextSize() * 0.4f));
        t.setPaddingRelative(dp(22), 0, dp(26), 0);
    }

    /** a small button: its word in {@code accent} (the warning colour for «حذف») at rest, the solid focus fill while focused */
    private View pill(String label, final int accent, View.OnClickListener click) {
        final TextView p = text(label, 14, "Medium", accent == look.warn ? look.warn : DIM);
        p.setGravity(Gravity.CENTER);
        p.setFocusable(true);
        p.setClickable(true);
        p.setId(View.generateViewId());
        GlassPaint.card(p, look, 14);
        p.setOnClickListener(click);
        return p;
    }

    private TextView text(String s, float sp, String weight, int color) {
        TextView t = new WordsText(this);
        t.setText(S.tv(s));   // the words of the screen given as Arabic (pill("إضافة")) are said in «اللغة»; one already said stays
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

    private LinearLayout.LayoutParams rowParams() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.bottomMargin = dp(8);
        return p;
    }

    /** the most tasks the list holds (the same limit as `saver.sh tasks add`) */
    static final int MAX_TASKS = 12;

    /** a toast, and the same words on the page itself under the buttons: some TVs draw no toast over this screen */
    private void toast(String s) {
        if (status != null) status.setText(s);
        Say.make(this, s, Toast.LENGTH_SHORT).show();
    }

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private static String ar(int n) {
        return Digits.of(String.valueOf(n));
    }

    /** The glass look on this page (GlassSource: the home's photo under its veil, or the look's solid colour), and this screen's colours from it. */
    private void glass(View page) {
        look = GlassSource.behindBox(this, page);
        GOLD = look.accent; INK = look.onFocus; TEXT = look.text; DIM = look.sub;
    }
}
