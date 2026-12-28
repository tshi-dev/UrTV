package sa.urtv.screensaver;

import android.content.Intent;
import android.os.Bundle;

import java.util.ArrayList;
import java.util.List;

/**
 * A round of «على جبيني» on its way between its two screens: with phones it is ForeheadActivity, with one remote a mode of CharadesActivity. The points, whose turn it is, what the turn has so far
 * and its time, and the words that were seen. The teams' names are the TV's own (GameActivity.teamNames), the same on both.
 */
final class HeadRound {
    static final String KEY = "round";
    int[] points = new int[0], tied = new int[0]; int turn, each = 3, got, skipped, sudden, tiedAt; long left = -1; boolean over; List<String> words = new ArrayList<>();

    Intent into(Intent i) {
        Bundle b = new Bundle(); b.putIntArray("points", points); b.putIntArray("tied", tied); b.putInt("turn", turn); b.putInt("each", each); b.putInt("got", got); b.putInt("skipped", skipped);
        b.putInt("sudden", sudden); b.putInt("tiedAt", tiedAt); b.putLong("left", left); b.putBoolean("over", over); b.putStringArrayList("words", new ArrayList<>(words)); return i.putExtra(KEY, b);
    }
    /** null: the screen was opened without a round, or with one that makes no sense */
    static HeadRound from(Intent i) {
        Bundle b = i == null ? null : i.getBundleExtra(KEY); if (b == null) return null;
        HeadRound r = new HeadRound(); r.points = b.getIntArray("points"); r.tied = b.getIntArray("tied"); r.turn = b.getInt("turn"); r.each = b.getInt("each"); r.got = b.getInt("got"); r.skipped = b.getInt("skipped");
        r.sudden = b.getInt("sudden"); r.tiedAt = b.getInt("tiedAt"); r.left = b.getLong("left", -1); r.over = b.getBoolean("over"); if (b.getStringArrayList("words") != null) r.words = b.getStringArrayList("words");
        return r.points == null || r.tied == null || r.points.length == 0 || r.each < 1 || r.turn < 0 || r.sudden > 0 && (r.tiedAt < 0 || r.tiedAt >= r.tied.length) ? null : r;
    }
    /** the words of the round go to the end of the ones this TV has seen (`recent`, the oldest first), so none of them comes back */
    void seen(List<String> recent) { recent.removeAll(words); recent.addAll(words); }
}
