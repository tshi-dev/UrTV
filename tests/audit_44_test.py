#!/usr/bin/env python3
"""The owner's standard, «ما تخلي شيء مكرر ولا متكرر ولا صعب. كلش بسيط. كلش مضبوط. كلش حلو.» (docs/ui/SIMPLE.md): the fixes of the
one-pass audit of 4.4 (docs/ui/AUDIT-44.md), each pinned so it cannot come back. Run: python3 tests/audit_44_test.py"""
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok
def read(p): return Path(p).read_text(encoding="utf-8")

sa, games, hub = read(APP / "SettingsActivity.java"), read(APP / "GameActivity.java"), read(APP / "QuizGamesActivity.java")
main, card, choice, greet = read(HOME / "MainActivity.java"), read(HOME / "HomeCard.java"), read(HOME / "HomeCardChoice.java"), read(HOME / "Greeting.java")
til, page, tpl = read(HOME / "tilawah/MainActivity.java"), read(ROOT / "android/launcher/src/main/assets/phone/index.html"), read(ROOT / "src/template.html")

# ---- settings
row_text = read(APP / "RowText.java")   # R-836: nothing of a row is cut (tests/settings_rows_whole_test.py)
check("settings: a row's name is whole (it takes what it needs) and the value wraps beside it in the rest, or under it over the whole width",
      "new RowText(this, name, full == null ? null : val, dp(16), 0)" in sa and "name.measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.AT_MOST), any);" in row_text
      and "int left = w - gap - name.getMeasuredWidth();" in row_text and "val.setMaxWidth(" not in sa and "name.setMaxWidth(" not in sa)
check("settings: no hint over the first row on every screen", "hint.setVisibility(View.GONE);" in sa and 'hint.setText(Words.of("اختيار يفتح' not in sa)
check("settings: the buttons hub has one title", 'title.setText(Words.of(screen == null ? "الإعدادات" : SettingsHub.name(screen)));' in sa and 'Words.of("تلفزيونك")' not in sa)
check("settings: no photos is said once (by «صوري»), not again by «احذف صورة»", 'row("احذف صورة", Own.count(this) == 0 ? null : "اختر من صورك",' in sa)
check("settings: the city's note on the categories only, not over the city's own row in «اللغة والموقع»",
      "if (screen == null && prefs.cityNoteDue()) line(Location.note(" in sa and "if (screen == null || on(SettingsHub.LANG))" not in sa)
rows = re.findall(r'row\("([^"]+)", ([^;]*?), R\.drawable', sa)
values = [v for _, x in rows for v in re.findall(r'"([^"]*)"', x)]
mixed = [v for v in values if re.match(r"(يعمل|تعمل|مفعّلة|متوقفة|مطفأ)(\s|،|$)", v)]
check("settings: on and off are «مفعّل» and «متوقف» on every row (not يعمل, تعمل, مفعّلة, متوقفة, مطفأ); «ظاهر/مخفي» stays for what is shown on the screen",
      not mixed, mixed[:5])
def words_after_state(v):
    v = re.sub(r"^(مفعّل|متوقف|ظاهرة?|مخفية?)[،,]?\s*", "", v)
    return len(v.split())
for name in ("تنبيه قبل الأذان", "الشروق بعد الفجر", "تعتيم الليل", "النسخ التجريبية", "المناسبة القادمة", "الأذان", "الجوالات المسموح لها",
             "بطاقة المباريات لليوم فقط", "شريط السنة تحت الساعة"):
    lines = [v for n, x in rows if n == name for v in re.findall(r'"([^"]*)"', x)]
    long = [v for v in lines if words_after_state(v) > 8]
    check(f"settings: «{name}»'s second line is at most 8 words after its state", lines and not long, long or "row not found")
check("settings: «النسخ التجريبية» says its state and, in both, that beta updates come first with small bugs sometimes (said before it is turned on)",
      'prefs.betaOn() ? "مفعّل، تجيك التحديثات قبل الكل، وفيها أخطاء أحيانًا" : "متوقف، تحديثات قبل الكل، وفيها أخطاء أحيانًا"' in sa)

# ---- the games
lob = games[games.index("protected final void drawPhoneLobby"):]
check("games: the room's code once, in Latin digits: inside the address only (the games' new room, after the audit), no code box of its own",
      'centered("\\u2066" + phones.code' not in lob and "latinBox" not in lob and lob.count("inCard(qr, addr, ") == 1
      and 'String url = link.replace("http://", "");' in lob and lob.count("phones.url") == 1)   # one drawing for every room («الأسرع» too): the address comes in as `link`
check("games: the list's header says no sentence, and the big scene says how the game is played in a few words («ريموت» / «جوالات» / «ريموت أو جوالات»)",
      "بدون جوالات" not in hub and 'S.t("ريموت واحد يدور بينكم' not in hub and "GameActivity.wayWord(way)" in hub)

# ---- تلاوة وأذان
check("تلاوة: the adhan switch says on or off; the time left is on the next prayer's row only",
      "toggle += sa.urtv.home.S.sep()" not in til and "if (isNext) detail += sa.urtv.home.S.sep() + PrayerTimes.remaining(" in til)
check("تلاوة: the surah grid has its own hint (no «الأقسام» on a screen without them)",
      'android:text="@string/hint_surah"' in read(ROOT / "android/launcher/src/main/res/layout/activity_surah.xml")
      and '<string name="hint_surah">اختيار يشغّل السورة، ومطوّل يضيفها لوقت لاحق، رجوع للقرّاء</string>' in read(ROOT / "android/launcher/src/main/res/values/strings.xml"))

# ---- the phone page
check("phone page: the login says the one thing to do", '<p id="loginInfo">اكتب الرمز الظاهر على التلفزيون.</p>' in page)
check("phone page: one way to the settings (the bottom bar), no gear in the header", 'id="hSet"' not in page and "$('hSet')" not in page)
check("phone page: the adhan's switch on one tab («الإعدادات»), «يعمل الآن» says the next adhan",
      'id="aOn2"' not in page and "$('aOn2')" not in page and page.count('id="aOn"') == 1 and 'id="nextA"' in page)

check("phone page P7 (the owner): the numbers it shows in Arabic-Indic digits as on the TV, on the Arabic page only; what is typed (the login code, any field) and [data-latin] stay",
      "function indic(r) { if (document.documentElement.lang !== 'ar' || !r) return;" in page and "e.closest('input,textarea,script,[data-latin]')" in page
      and "String.fromCharCode(1632 + +d)" in page and ".observe(a, { childList: true, subtree: true, characterData: true }); indic(a);" in page)
check("phone page P2: the update card says it in one line, no signatures and no Android installer", "<p>ننزّل التحديث ونتأكد منه، وأنت تثبّته بالريموت.</p>" in page and "موقّعة بنفس توقيع" not in page)

# ---- the home
check("home H1: the football home's cards start under the top line (the clock's column with its zone line is not shown there), and the home is laid again when the zone line comes or goes",
      "Math.max(bar(176), head.getTop() + pillRow.getBottom() + bar(24));" in main and "clockBlock.setVisibility(want || stage() != null ? View.INVISIBLE : View.VISIBLE);" in main
      and "if (zoneWas != other && homeCard != null) handler.post(homeCard::fit);" in main)
check("home H2: under a tall header the football weather card's padding is less, so its last row stays inside it",
      "document.documentElement.classList.toggle('fb-short', FB.top > 280);" in tpl and "html.fb-short #fb-wx .fbc{padding-block:calc(var(--u)*10)}" in tpl)
check("home H11: the focused football widget grows with a shadow, no ring",
      ".fbw.f .fbc{transform:scale(1.03);" in tpl and "inset" not in tpl.split(".fbw.f .fbc{")[1].split("}")[0] and "box-shadow" not in tpl.split(".fcd.sel{")[1].split("}")[0])
check("home H5: with today's prayer times on the screen (a prayer card, or the football home), «الغروب» is not said beside «المغرب»",
      "static boolean hasPrayerTimes(String[] choice)" in choice and '"prayers".equals(k) || "prayerrow".equals(k) || "nextprayer".equals(k)' in choice
      and "prayerTimes = football || HomeCardChoice.hasPrayerTimes(choice);" in card
      and 'if (!("الغروب".equals(d.sunLabel) && prayersShown.getAsBoolean())) line += ' in greet
      and "greetingLine.prayersShown(() -> homeCard != null && homeCard.prayerTimes());" in main)

raise SystemExit(1 if failed else 0)
