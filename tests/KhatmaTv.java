package sa.urtv.home;

import java.util.Map;

/** tests/phone_test.py: the TV's side of «ختمة البيت» without Android: KhatmaRule on a shelf in memory, answered as KhatmaPhone answers (KhatmaJson) */
public final class KhatmaTv implements KhatmaRule.Shelf {
    private String state = "", past = "", gone = "";
    public volatile boolean guests;
    private int fresh;
    @Override public String state() { return state; }
    @Override public String past() { return past; }
    @Override public String gone() { return gone; }
    @Override public boolean keep(String s, String p, String g) { state = s; past = p; gone = g; return true; }

    public Map<String, Object> answer(Map<String, Object> v) {
        Map<String, Object> no = new java.util.LinkedHashMap<>();
        no.put("error", "guests_on");
        if (guests) return no;
        if (v == null) return KhatmaJson.back(KhatmaJson.state(KhatmaRule.parse(state), past, "2026-12-24"), KhatmaRule.parse(state), KhatmaRule.gone(gone));
        KhatmaRule.Out o = KhatmaRule.run(this, String.valueOf(v.get("op")), KhatmaJson.words(v), "2026-12-24", "k" + ++fresh);
        return KhatmaJson.answer(o.word, o.who, KhatmaJson.back(KhatmaJson.state(o.state, o.past, "2026-12-24"), o.state, o.gone));
    }
}
