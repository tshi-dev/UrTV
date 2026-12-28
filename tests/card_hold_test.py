#!/usr/bin/env python3
"""4.4, the owner on his TV: «I want to choose another card» standing on a card of the home (R-1062). Every card is a button in the classic look too, and OK held
on a card opens «بطاقاتك» at that card's place, in every look; the page says which place is being changed. The page's side: tests/card_tap.test.mjs.
Run: python3 tests/card_hold_test.py"""
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
H = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok
def read(n): return (H / n).read_text(encoding="utf-8")
def cut(s, a, b): i = s.index(a); return s[i:s.index(b, i)]

card, main, page, foot, tvos = read("HomeCard.java"), read("MainActivity.java"), read("CardsActivity.java"), read("FootballFocus.java"), read("TvosCards.java")
check("classic: every card has its place and its name, and the page is told so", "if (!tvos) addSpots();" in card and "kinds = choice != null ? CardsPlan.list(choice[1])" in card and '"&tap=1"' in card)
check("OK on a card without a page of its own is its place in «بطاقاتك»; the tasks and the stocks keep theirs, and are held as the others", "live.place(kinds.indexOf(k))" in card
      and "target.setOnClickListener(v -> live.open());" in card and "market.setOnClickListener(v -> live.markets());" in card and "for (View v : new View[] {target, market}) if (v != null) v.setOnLongClickListener(" in card)
check("another card chosen: the place that had the focus has it again, in the classic look too", "if (!tvos && again >= 0" in card and "were = hero == null ? targets()" in card)
hold = cut(main, "private void holdCard(", "/** the keys while")
check("held: at its place, in the classic look at once", "if (couch == null) { if (homeCard != null) openCards(homeCard.placeOf(v)); return; }" in hold)
key = cut(main, "private boolean cardKey(", "/** put down where it stands")
check("«كنبة»: OK on a card in the hand that was not moved opens its place, at the release (so that press opens nothing there)", "homeCard.order().equals(cardsBefore) ? homeCard.placeOf(getCurrentFocus()) : -1" in key
      and "if (cardUp && ok && !down && cardAt >= 0) startCards(cardAt);" in key and key.index("startCards(cardAt)") < key.index("if (!down) cardUp = false;"))
check("«tvOS» too; the football look has cards of its own, and its own menu for them (R-1098)", "hold(" in tvos and "t.setOnLongClickListener(v -> { hold(key); return true; });" in foot and "@Override public void hold(View target, String which, String leagues) { sportMenu(target, which, leagues); }" in main)
check("kids mode and the family lock: as before, before anything opens", "if (cleanShown || guests != null || Parental.state(this).kids) return;\n        guarded(ParentalPolicy.MENU, null" in cut(main, "private void openCards(", "private void startCards(") and main.count("startCards(") == 4)
wire = cut(main, "private void wireFocus()", "private void wireNudge") if "private void wireNudge" in main[main.index("private void wireFocus()"):] else main[main.index("private void wireFocus()"):][:12000]
check("three cards in the classic look: the third is under the two: down to it, up from it, up from the apps", "targets.size() == 3" in wire and "if (two && i < 2) t.setNextFocusDownId(targets.get(2).getId());" in wire and "two ? i == 2 ? targets.get(0) : null" in wire and "if (two) topId = targets.get(2).getId();" in wire)
check("the page says which place is being changed, and says it anew when another one is", 'getIntent().hasExtra(PLACE) ? S.t("هذا المكان %s من شاشتك، اختر بطاقته من تحت", Digits.of(String.valueOf(place + 1)))' in page and "place = at; which();" in page)
check("…and opens with the focus on that place, also where a view without its window refuses it (Android 13 and newer)", "places[place].setFocusedByDefault(true);" in page and page.index("setFocusedByDefault(") < page.index("places[place].requestFocus();"))
check("the football look: its widgets are its own, and the page says what a choice does there: nothing on that look, or with every card off its own come back", '"football".equals(cfg.homeLayout) && !HomeCardChoice.partOffIn(cfg.fragment, "matches") ? shown.isEmpty() ? S.t("الملعب له بطاقاته هو، وترجع إذا اخترت أي بطاقة هنا") : S.t("الملعب له بطاقاته هو، واللي تختاره هنا ما يظهر عليه")' in page)
sys.exit(1 if failed else 0)
