package sa.urtv.home.tilawah;

import android.content.Context;
import android.util.AttributeSet;
import android.widget.GridView;

/** The grid of the surah page: it knows how high a cell is before it makes the first one (SurahRows), so the rows on the screen are always whole ones. */
public final class SurahGrid extends GridView {
    private int want, least, cell;
    private Runnable changed;

    public SurahGrid(Context c, AttributeSet a) { super(c, a); }

    /** the wanted and the least height of a cell, and what to do when a cell's height changes after the first cells were made */
    void rows(int want, int least, Runnable changed) { this.want = want; this.least = least; this.changed = changed; }

    /** a cell's height in px */
    int cell() { return cell > 0 ? cell : want; }

    @Override protected void onMeasure(int w, int h) {
        int room = MeasureSpec.getSize(h) - getPaddingTop() - getPaddingBottom();
        if (want > 0 && room > 0 && MeasureSpec.getMode(h) == MeasureSpec.EXACTLY) {
            int now = SurahRows.fit(room, getVerticalSpacing(), want, least)[1];
            if (cell > 0 && now != cell) post(changed);
            cell = now;
        }
        super.onMeasure(w, h);
    }
}
