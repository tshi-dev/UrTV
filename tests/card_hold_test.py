#!/usr/bin/env python3
"""4.4, the owner on his TV: «I want to choose another card» standing on a card of the home (R-1062). Every card is a button in the classic look too, and OK held
on a card leads to «بطاقاتك» at that card's place, in every look; the page says which place is being changed. The page's side: tests/card_tap.test.mjs.
R-1493, the owner on 29 Dec 2026: a short OK opens what the card is about and never the page that changes it; OK held opens a small menu (change it, move it in
«كنبة»); in the hand OK puts it down and nothing else. (Until then OK on a card without a page, OK held in the classic look, and OK in the hand all opened that page.)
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
check("R-1493: OK on a card opens its own page: the games, the khatma, the tasks and the stocks; every card is held for its menu, in every look, by its own name", "if (khatma) live.khatma(); else live.card(k);" in card
      and "target.setOnClickListener(v -> live.open());" in card and "market.setOnClickListener(v -> live.markets());" in card and "s.view.setOnLongClickListener(v -> { live.hold(v, k); return true; });" in card
      and "for (View v : new View[] {target, market}) if (v != null) v.setOnLongClickListener(x -> { live.hold(x, kindOf(x)); return true; });" in card and "live.place(" not in card and "if (!couch && !khatma) continue;" not in card)
short = cut(main, "private void openCard(String kind)", "/** R-1493 OK held")
check("R-1493: a card with no page of its own: one short word how to change it, and the page that changes cards never opens from a short OK", '"matches".equals(CardsPlan.page(kind))) { sportOpen(""); return; }' in short and 'toast(S.t("اضغط اختيار مطوّلًا وتغيّر البطاقة"));' in short and "Cards(" not in short)
check("another card chosen: the place that had the focus has it again, in the classic look too", "if (!tvos && again >= 0" in card and "were = hero == null ? targets()" in card)
hold = cut(main, "private void holdCard(", "/** «كنبة»: the card is in the hand")
check("held: a small menu in every look, changing the card at its place first, and moving it only where it can move", hold.index('S.t("غيّر البطاقة"), () -> startCards(homeCard.placeOf(kind))') < hold.index('if (homeCard.movable(v)) rows.add(new MenuBox.Line(R.drawable.ic_move, S.t("انقل البطاقة"), () -> takeCard(v)));') < hold.index("cardMenu(v, rows, 0);")
      and "couch == null" not in hold and "boolean movable(View v) { return couch && web != null && !loading && kindOf(v) != null && targets().size() > 1; }" in card)
menu = cut(read("MenuBox.java"), "static PopupWindow show(", "\n    }\n")   # R-1560: one builder for both menus
check("R-1493: the press that opened the menu is not a choice in it: neither its release nor its repeats; only an OK that began after it", "e.getRepeatCount() == 0 && (e.getDownTime() == 0 || e.getDownTime() >= opened)) fresh[0] = true;" in menu and "return !fresh[0] || e.getRepeatCount() > 0;" in menu and "v.setOnKeyListener(held);" in menu)
check("the menu stands over the card, which stays seen, and goes with the home", "OptionsFit.place(left, top, right, foot," in menu and "t - gap - high >= margin" in read("OptionsFit.java") and "cardPopup.dismiss(); cardPopup = null;" in cut(main, "protected void onPause()", "\n    }\n"))
key = cut(main, "private boolean cardKey(", "/** put down where it stands")
check("«كنبة»: OK or Back on a card in the hand puts it down, moved or not, and opens nothing", "cardUp = true;\n            putCardDown();\n            return true;" in key and "startCards" not in key and "cardAt" not in main)
check("«tvOS» too; the football look has cards of its own, and its own menu for them (R-1098)", "home.hold(target, card)" in tvos and "live.hold(t, card);" in card and "t.setOnLongClickListener(v -> { hold(key); return true; });" in foot and "@Override public void hold(View target, String which, String leagues) { sportMenu(target, which, leagues); }" in main)
check("kids mode and the family lock: as before, before anything opens", "if (cleanShown || guests != null || Parental.state(this).kids) return;\n        guarded(ParentalPolicy.MENU, null" in cut(main, "private void openCards(", "private void startCards(") and main.count("startCards(") == 3 and "guarded(ParentalPolicy.MENU, null" in hold and "if (cleanShown || guests != null || Parental.state(this).kids) return;" in hold)
wire = cut(main, "private void wireFocus()", "private void wireNudge") if "private void wireNudge" in main[main.index("private void wireFocus()"):] else main[main.index("private void wireFocus()"):][:12000]
check("three cards in the classic look: the third is under the two: down to it, up from it, up from the apps", "targets.size() == 3" in wire and "if (two && i < 2) t.setNextFocusDownId(targets.get(2).getId());" in wire and "two ? i == 2 ? targets.get(0) : null" in wire and "if (two) topId = targets.get(2).getId();" in wire)
check("the page says which place is being changed, and says it anew when another one is", 'getIntent().hasExtra(PLACE) ? S.t("هذا المكان %s من شاشتك، اختر بطاقته من تحت", Digits.of(String.valueOf(place + 1)))' in page and "place = at; which();" in page)
check("…and opens with the focus on that place, also where a view without its window refuses it (Android 13 and newer)", "places[place].setFocusedByDefault(true);" in page and page.index("setFocusedByDefault(") < page.index("places[place].requestFocus();"))
check("the football look: its widgets are its own, and the page says what a choice does there: nothing on that look, or with every card off its own come back", '"football".equals(cfg.homeLayout) && !HomeCardChoice.partOffIn(cfg.fragment, "matches") ? shown.isEmpty() ? S.t("الملعب له بطاقاته هو، وترجع إذا اخترت أي بطاقة هنا") : S.t("الملعب له بطاقاته هو، واللي تختاره هنا ما يظهر عليه")' in page)
sys.exit(1 if failed else 0)
