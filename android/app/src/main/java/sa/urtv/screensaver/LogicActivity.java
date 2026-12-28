package sa.urtv.screensaver;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import sa.urtv.screensaver.games.emoji.EmojiGame;
import sa.urtv.screensaver.games.logic.LogicItems;

/**
 * «ألغاز المنطق» (docs/GAMES-NEW.md): a puzzle and four answers, for 1 to 8 phones or one remote. Two of five come from the bundled bank assets/games/logic.gb (nothing from it repeats on this
 * TV), the rest are made by code and are always right (LogicItems). Each puzzle is written in both languages; the TV and the phones show the TV's.
 */
public class LogicActivity extends PickActivity {
    @Override protected String id() { return "logic"; }
    @Override protected int most() { return 8; }
    @Override protected List<EmojiGame.Puzzle> load() { return LogicItems.bank(GameBundles.load(this, "logic")); }
    @Override protected String[] kinds() { return new String[] {S.t("مزيج"), S.t("ألغاز"), S.t("أعداد"), S.t("مين أطول ومين أكبر")}; }
    @Override protected boolean levels() { return false; }
    @Override protected int many(int kind, int level) { return kind == LogicItems.WRITTEN ? bank == null ? 0 : bank.size() : Integer.MAX_VALUE; }
    @Override protected String variant() { return "0" + sort(); }
    @Override protected List<EmojiGame.Puzzle> pick(int n) {
        if (kind == LogicItems.WRITTEN) return EmojiGame.pick(bank, n, false, recent(), rnd);
        if (kind != LogicItems.ALL) return LogicItems.generate(kind, n, rnd);
        List<EmojiGame.Puzzle> v = new ArrayList<>(EmojiGame.pick(bank, Math.min(n * 2 / 5, bank.size()), false, recent(), rnd)); v.addAll(LogicItems.generate(n - v.size(), rnd)); Collections.shuffle(v, rnd); return v;
    }
    @Override protected boolean kept(String id) { return !id.startsWith("lg-order-") && !id.startsWith("lg-seq-") && !id.startsWith("lg-odd-") && !id.startsWith("lg-age-"); }
    @Override protected String words(String s) { return super.words(LogicItems.side(s, en)); }
}
