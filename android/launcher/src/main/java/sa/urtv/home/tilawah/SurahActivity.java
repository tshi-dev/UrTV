package sa.urtv.home.tilawah;

import android.app.Activity;
import android.content.Intent;
import android.content.Context;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.TextView;
import sa.urtv.home.R;

/** The 114 surahs of one reciter, six columns, made for the remote's arrows. A surah the reciter has no recording of (reciters.json «missing», 4.3.3) keeps its place, dimmed, «غير متوفرة». */
public class SurahActivity extends Activity {
    /** «اللغة» (docs/ENGLISH.md): with Arabic the context itself, with English an English one */
    @Override protected void attachBaseContext(android.content.Context b) { super.attachBaseContext(sa.urtv.home.S.box(b)); }


    /** 4.5 «ختمة البيت»: the surah the focus starts on */
    private static final String EXTRA_SURAH = "surah";

    /** a surah's name in the TV's language; reads the app's own list the first time: not on the UI thread */
    public static String surah(Context c, int n) { return Catalog.get(c).surahName(n); }

    /** 4.5 «ورد اليوم» (the iftar's screen) and a part of the family's khatma: this page at a surah, with the reciter of last time, else the first; the main page when there is none */
    public static Intent at(android.content.Context c, int surah) {
        Catalog cat = Catalog.get(c);
        int i = Math.max(0, cat.reciterIndex(new Prefs(c).reciter()));
        return i >= cat.reciters.size() ? new Intent(c, MainActivity.class) : new Intent(c, SurahActivity.class).putExtra("reciter", i).putExtra(EXTRA_SURAH, surah);
    }

    private Catalog cat;
    private Catalog.Reciter reciter;
    private SurahGrid grid;
    private long lastMove;   // the last cell move by a held left/right key

    @Override protected void onCreate(Bundle state) {
        setTheme(Ui.theme(this));   // «المظهر»: the look and the light of now, before anything is drawn
        super.onCreate(state);
        Ui.oneLanguage(this);
        sa.urtv.home.Digits.init(this);   // the screensaver's «الأرقام» setting
        cat = Catalog.get(this);
        int index = getIntent().getIntExtra("reciter", -1);
        if (index < 0 || index >= cat.reciters.size()) { finish(); return; }
        reciter = cat.reciters.get(index);
        setContentView(R.layout.activity_surah);
        Ui.localize(this);   // «اللغة»: English reads left to right, the layout's words in English
        Ui.glassPage(this, R.id.bg);   // the glass page

        TextView name = findViewById(R.id.reciter);
        name.setText(reciter.name);
        Ui.text(name, "ThmanyahDisplay-Bold.otf", 36, R.color.sand);
        TextView count = findViewById(R.id.count);
        count.setText(Ui.str(this, R.string.surah_count, Ui.arabic(reciter.surahs)));
        Ui.text(count, "Thmanyah-Regular.otf", 14, R.color.dim);
        Ui.text((TextView) findViewById(R.id.choose), "Thmanyah-Regular.otf", 16, R.color.gold);
        Ui.text((TextView) findViewById(R.id.hint), "Thmanyah-Regular.otf", 14, R.color.dim);

        grid = findViewById(R.id.grid);
        SurahAdapter cells = new SurahAdapter();
        grid.rows(dp(78), cells.least(), cells::notifyDataSetChanged);   // R-1830: whole rows only
        grid.setAdapter(cells);
        grid.setOnItemClickListener((parent, view, position, id) -> {
            if (!reciter.has(position + 1)) {   // 4.3.3: nothing to play; said, and the grid stays
                sa.urtv.home.Say.make(this, sa.urtv.home.S.t("هذه السورة غير متوفرة بصوت هذا القارئ"), android.widget.Toast.LENGTH_SHORT).show();
                return;
            }
            MusicService.playSurah(this, reciter.id, position + 1);
            startActivity(new Intent(this, PlayerActivity.class));
        });

        grid.setOnItemLongClickListener((parent, view, position, id) -> {   // «لوقت لاحق»: put aside, or taken out again
            if (!reciter.has(position + 1)) return false;
            Prefs p = new Prefs(this);
            String item = "r:" + reciter.id + ":" + (position + 1);
            boolean in = LaterList.parse(p.later()).contains(item);
            p.setLater(in ? LaterList.without(p.later(), item) : LaterList.add(p.later(), item));
            boolean now = LaterList.parse(p.later()).contains(item);
            sa.urtv.home.Say.make(this, in ? sa.urtv.home.S.t("طلعت من لوقت لاحق") : now ? sa.urtv.home.S.t("صارت في لوقت لاحق") : sa.urtv.home.S.t("القائمة ممتلئة، شيل وحدة أول"), android.widget.Toast.LENGTH_SHORT).show();
            return true;
        });

        Prefs prefs = new Prefs(this);
        int asked = getIntent().getIntExtra(EXTRA_SURAH, 0);
        if (asked >= 1 && asked <= SurahSet.LAST) grid.post(() -> grid.setSelection(asked - 1));
        else if (prefs.source() == Prefs.SOURCE_SURAH && reciter.id.equals(prefs.reciter())) {
            int last = Math.max(0, prefs.surah() - 1);
            grid.post(() -> grid.setSelection(last));
        }
        grid.post(() -> grid.requestFocus());
    }

    @Override public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus && grid != null) grid.post(() -> grid.requestFocus());
    }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        // the grid reads from the right, so the cells are walked by hand: right is right. A held key too, a cell
        // at a time: its repeats used to reach Android's own search, which went the other way
        if (e.getAction() == KeyEvent.ACTION_DOWN
                && (e.getKeyCode() == KeyEvent.KEYCODE_DPAD_LEFT
                    || e.getKeyCode() == KeyEvent.KEYCODE_DPAD_RIGHT)) {
            if (e.getRepeatCount() > 0 && e.getEventTime() - lastMove < 90) return true;
            if (moveCell(e.getKeyCode() == KeyEvent.KEYCODE_DPAD_RIGHT)) { lastMove = e.getEventTime(); return true; }
            // on a cell with nowhere to go (an end of the grid), or held: stay there. Android's own search counts the cells the other way
            if (CellWalk.consume(false, e.getRepeatCount(), onCell())) return true;
        }
        return super.dispatchKeyEvent(e);
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private boolean onCell() {
        View focused = getCurrentFocus();
        return focused != null && grid.indexOfChild(focused) >= 0;
    }

    /** Moves the focus to the cell on the right (true) or on the left (false) of the focused one. */
    private boolean moveCell(boolean right) {
        View focused = getCurrentFocus();
        if (focused == null) return false;
        int child = grid.indexOfChild(focused);
        if (child < 0) return false;
        int position = grid.getFirstVisiblePosition() + child;
        // the first cell of the grid sits on the right, so the cell before is the one on the right (English: on the left, so the walk
        // goes the other way: CellWalk counts for a grid that reads from the right)
        int next = CellWalk.next(position, grid.getCount(), right == sa.urtv.home.Dir.rtl());
        if (next == CellWalk.NONE) return false;
        View cell = grid.getChildAt(next - grid.getFirstVisiblePosition());
        if (cell == null) {
            grid.setSelection(next);
            return true;
        }
        cell.requestFocus();
        return true;
    }

    private final class SurahAdapter extends BaseAdapter {
        @Override public int getCount() { return SurahSet.LAST; }   // all 114 in their places; reciter.surahs (the count above) is how many it has
        /** a cell's words and a little air over and under them: they grow with the TV's large letters */
        int least() {
            View view = getView(0, null, grid);
            int free = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED);
            view.measure(free, free);
            return view.getMeasuredHeight() + 2 * dp(5);
        }

        @Override public Object getItem(int position) { return position + 1; }
        @Override public long getItemId(int position) { return position + 1; }

        @Override public View getView(int position, View convertView, ViewGroup parent) {
            View view = convertView != null ? convertView
                    : LayoutInflater.from(parent.getContext()).inflate(R.layout.item_surah, parent, false);
            TextView number = view.findViewById(R.id.number);
            TextView name = view.findViewById(R.id.name);
            boolean has = reciter.has(position + 1);
            number.setText(has ? Ui.arabic(position + 1) : sa.urtv.home.S.t("غير متوفرة"));
            name.setText(cat.surahName(position + 1));
            view.setAlpha(has ? 1f : 0.4f);
            ViewGroup.LayoutParams p = view.getLayoutParams();
            if (p.height != grid.cell()) { p.height = grid.cell(); view.setLayoutParams(p); }
            number.setTypeface(Ui.font(SurahActivity.this, "Thmanyah-Regular.otf"));
            name.setTypeface(Ui.font(SurahActivity.this, "Thmanyah-Medium.otf"));
            return view;
        }
    }
}
