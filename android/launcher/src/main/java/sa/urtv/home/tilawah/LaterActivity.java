package sa.urtv.home.tilawah;

import android.content.Intent;

import java.util.ArrayList;
import java.util.List;

import sa.urtv.home.S;

/** «لوقت لاحق»: the recitations put aside (a long OK on a surah, or an accepted phone), and the person's own recordings to put there. OK plays from here; each one leaves the list as it starts. */
public class LaterActivity extends RowScreen {
    private Prefs prefs;

    @Override protected void onCreate(android.os.Bundle state) { prefs = new Prefs(this); super.onCreate(state); }

    @Override protected void onResume() { super.onResume(); Fresh.look(this, this::refresh); }

    @Override Page first() {
        return new Page() {
            @Override public String title() { return S.t("لوقت لاحق"); }
            @Override public String tagline() { return S.t("تشتغل وحدة بعد الثانية، واللي ينسمع يطلع من القائمة"); }
            @Override public void rows(List<Row> out) {
                List<String> all = LaterList.parse(prefs.later());
                if (all.isEmpty()) out.add(Row.of(S.t("القائمة فاضية"), S.t("اضغط مطوّل على أي سورة وتنضاف هنا"), null));
                else out.add(Row.of(S.t("شغّل القائمة"), S.t("من أولها"), () -> play("later")));
                for (String i : all) out.add(Row.of(AdhanPhone.title(LaterActivity.this, i), "", () -> play(i)).onLong(() -> { prefs.setLater(LaterList.without(prefs.later(), i)); refresh(); }));
                List<AudioStore.Item> mine = new ArrayList<>();
                for (AudioStore.Item it : AudioStore.seen(LaterActivity.this)) if (!all.contains("a:" + it.id)) mine.add(it);
                if (!mine.isEmpty()) out.add(Row.head(S.t("من صوتياتي")));
                for (AudioStore.Item it : mine) out.add(Row.of(it.name, AudioText.length(it.ms), () -> play("a:" + it.id)).onLong(() -> {
                    prefs.setLater(LaterList.add(prefs.later(), "a:" + it.id));
                    if (!LaterList.parse(prefs.later()).contains("a:" + it.id)) toast(S.t("القائمة ممتلئة، شيل وحدة أول"));   // as from a surah (SurahActivity)
                    refresh();
                }));
            }
        };
    }

    private void play(String item) {
        if (!"later".equals(item) && !AdhanPhone.playable(this, item)) { toast(S.t("ما لقينا هذا التسجيل")); return; }
        MusicService.playItem(this, item);
        startActivity(new Intent(this, PlayerActivity.class));
    }

    @Override String hintText() { return S.t("اختيار يشغّل، ومطوّل يضيف أو يشيل، ورجوع يرجّعك"); }

    /** the tab's line */
    static String summary(Prefs prefs) {
        int n = LaterList.parse(prefs.later()).size();
        return n == 0 ? S.t("تلاوات تسمعها بعدين، ومعها تسجيلاتك") : S.t("%s بالانتظار", Ui.arabic(n));
    }
}
