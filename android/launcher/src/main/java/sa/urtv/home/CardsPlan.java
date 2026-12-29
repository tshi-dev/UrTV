package sa.urtv.home;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * «بطاقاتك» (the owner's «yes» on v-cards, 22 Dec 2026): which card stands under which tab, and what a choice or a
 * move makes of the person's own list. No Android in here (tests/cards_pick_test.py runs it).
 */
final class CardsPlan {
    private CardsPlan() { }

    static final int PLACES = 3;
    /** each tab's cards (CardExamples.TABS), the most asked for first; «الكل» is the FIRST ones, then every other */
    private static final String[][] KINDS = {
        {"nextprayer", "prayers", "prayerrow", "verse", "hadith", "adhkar", "fasting", "khatma"},
        {"nextmatch", "matches", "nextmatches", "matchday", "livenow", "minitable", "yesterday", "weekend", "cuppath", "national", "formula"},
        {"hourly", "forecast"},
        {"stocks"},
        {"today", "tasks", "countdown", "smart", "album", "shows", "year", "wisdom"},
    };
    private static final String[] FIRST = {"nextprayer", "nextmatch", "hourly", "stocks", "verse", "tasks", "today", "minitable", "countdown", "khatma"};

    /** the cards under that tab, of those the settings app knows ({@code known}, null: all) and whose part is on ({@code frag}); {@code one}: a look that says «مواقيت اليوم» one way has one card for it */
    static List<String> kinds(int tab, List<String> known, String frag, boolean one) {
        LinkedHashSet<String> l = new LinkedHashSet<>();
        if (tab == 0) l.addAll(Arrays.asList(FIRST));
        for (int i = 0; i < KINDS.length; i++) if (tab == 0 || tab == i + 1) l.addAll(Arrays.asList(KINDS[i]));
        List<String> out = new ArrayList<>();
        for (String k : l) if ((known == null || known.contains(k)) && !(one && "prayerrow".equals(k)) && !"none".equals(HomeCardChoice.withoutParts(k, frag))) out.add(k);
        return out;
    }

    /**
     * {@code kind} in {@code place} of the list the home shows: the card that was there gives way; one that already stands elsewhere changes places with it; the one that is
     * there already goes. A place past the end is the end (no holes).
     */
    static List<String> put(List<String> now, int place, String kind) {
        List<String> l = new ArrayList<>(now);
        int at = l.indexOf(kind);
        if (at >= 0 && at == place) { l.remove(at); return l; }
        if (at >= 0) {
            if (place < l.size()) { l.set(at, l.get(place)); l.set(place, kind); } else { l.remove(at); l.add(kind); }
        } else if (place < l.size()) l.set(place, kind);
        else if (l.size() < PLACES) l.add(kind);
        return l;
    }

    /** what is written: the shown list, then those of the person's cards that wait for their part to come back ({@code all}: theirs, whatever is off), as many as there is room for */
    static String said(List<String> shown, List<String> all, List<String> before) {
        List<String> l = new ArrayList<>(shown);
        for (String k : all) if (!before.contains(k) && !l.contains(k) && l.size() < PLACES) l.add(k);
        return l.isEmpty() ? "none" : String.join(",", l);
    }

    /** two cards change places, whatever stands between them */
    static List<String> swap(List<String> l, String a, String b) {
        List<String> out = new ArrayList<>(l);
        int i = out.indexOf(a), j = out.indexOf(b);
        if (i >= 0 && j >= 0) { out.set(i, b); out.set(j, a); }
        return out;
    }

    /** R-1493 the page of ours that a short OK on this card opens: "tasks", "stocks", "khatma" or "matches"; "": it has none (the page of the games shows no races) */
    static String page(String kind) {
        if ("tasks".equals(kind) || "stocks".equals(kind) || "khatma".equals(kind)) return kind;
        return Arrays.asList(KINDS[1]).contains(kind) && !"formula".equals(kind) ? "matches" : "";
    }

    static List<String> list(String panels) {
        List<String> l = new ArrayList<>();
        if (panels != null) for (String s : panels.split(",")) if (!s.trim().isEmpty() && !"none".equals(s.trim()) && !l.contains(s.trim())) l.add(s.trim());
        return l;
    }
}
