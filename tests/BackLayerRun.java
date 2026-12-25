package sa.urtv.home;

import android.content.Context;
import android.os.Handler;
import android.view.View;

/** For tests/back_layer_test.py: the real BackLayer over small stand-ins of Android's classes. One line: name=what the backdrop was at each step (H ready picture, - none) */
public final class BackLayerRun {
    static String at(View v) { return v.type == View.LAYER_TYPE_HARDWARE ? "H" : "-"; }

    public static void main(String[] a) {
        StringBuilder modes = new StringBuilder();
        for (int tier = 0; tier <= 2; tier++) modes.append(BackLayer.mode(false, tier)).append(BackLayer.mode(true, tier)).append(' ');
        System.out.println("modes=" + modes.toString().trim());
        for (int tier = 0; tier <= 2; tier++) {
            Ram.now = tier;
            Handler h = new Handler();
            View v = new View();
            BackLayer b = new BackLayer(new Context(), v, h);
            StringBuilder s = new StringBuilder(at(v));
            b.came(); s.append(at(v));                              // the first pictures of the home
            h.pass(BackLayer.AFTER_MS - 1); s.append(at(v));
            h.pass(1); s.append(at(v));                             // quiet since AFTER_MS
            b.came(); h.pass(BackLayer.AFTER_MS); s.append(at(v));  // a dialog came and went (resumed again): the same
            int sets = v.sets;
            b.left(); s.append(at(v));                              // an app is in front
            b.came(); s.append(at(v)); b.left(); h.pass(9999); s.append(at(v));   // back and gone again within the wait: nothing comes later
            b.came(); h.pass(BackLayer.AFTER_MS); s.append(at(v));
            b.trim(20); s.append(at(v));                            // UI_HIDDEN: another app's business
            b.trim(5); s.append(at(v));                             // RUNNING_MODERATE: a word, no need
            b.trim(10); s.append(at(v));                            // RUNNING_LOW: let go
            b.came(); h.pass(9999); s.append(at(v));                // and not again
            System.out.println("tier" + tier + "=" + s + " sets=" + sets);
        }
    }
}
