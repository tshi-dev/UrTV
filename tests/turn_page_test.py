#!/usr/bin/env python3
"""4.4 «دور مين؟» on the TV's side: a face of «وقت المشاهدة» and not a second timer, off until the family writes its names, the family PIN's places, guests, the one soft sound and the quiet hours, and
its words. The rule itself runs in tests/turn_rule_test.py. Run: python3 tests/turn_page_test.py"""
import re, sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
HOME, SAVER = ROOT / "android/launcher/src/main/java/sa/urtv/home", ROOT / "android/app/src/main/java/sa/urtv/screensaver"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)[:400]))
    failed += not ok
def src(n, base=HOME): return re.sub(r"(?m)(?<![:\"'])//.*$", "", re.sub(r"/\*.*?\*/", "", (base / n).read_text(encoding="utf-8"), flags=re.S))
def body(s, head):   # a method's text, by its first line
    i = s.index(head); d = 0
    for k in range(s.index("{", i), len(s)):
        d += (s[k] == "{") - (s[k] == "}")
        if d == 0: return s[i:k + 1]

page, art, rule, watch, notice = src("TurnActivity.java"), src("TurnArt.java"), src("TurnRule.java"), src("WatchTime.java"), src("WatchNotice.java")
sheet, people, provider, phone = src("WatchTimeActivity.java"), src("TurnPeople.java", SAVER), src("ConfigProvider.java", SAVER), src("WatchPhone.java")

# ---- never a second timer (R-876)
own = re.findall(r"AlarmManager|postDelayed|sendMessageDelayed|\bTimer\b|Thread\.sleep|Choreographer|startService|getSharedPreferences", page + art + rule)
check("R-876: the page, its pictures and the rule have no timer, no service and no file of their own", not own, own)
check("R-876: the watching time's one look asks the rule, and its one alarm waits for the sooner of the two", watch.count("TurnRule.look(") == 1 and "d.next = t.next" in watch and watch.count("PendingIntent.getBroadcast(") == 1)
check("R-876: it is kept in the watching time's own file, with it", '.putString("turn", TurnRule.line(turn))' in watch and 'prefs(c).getString("turn", "")' in watch)
check("R-876: nothing of it touches the time that runs", not re.search(r"\b(kept|day|s)\.(end|over|extra|left|warned)\s*=", body(watch, "static void turn(Context c, TurnDo what)")) and "WatchTime.more(" not in page and "WatchTime.start(" not in page
      and "WatchTime.stop(" not in page and not re.search(r"\.end\s*=", rule))
left = body(watch, "static synchronized int turnLeft(Context c)")
check("R-876: what is left of a turn is never more than the watching time has", "Math.min(left, end)" in left)
check("it tells and locks nothing", not any(w in page + body(notice, "static void turn(Context app, String was, String now)") for w in ("SESSION", "turnOff(", "fire(", "KEYCODE_MEDIA", "goHome")))

# ---- off until the names are written, and then small and last (R-877)
box = body(sheet, "private View turns(View up)")
check("R-877: the sheet's box is not there for guests, when the time is over, nor for the children while nobody takes turns", "if (over || Guests.on(this) || !t.on && WatchTime.theirs(this)) return null;" in box)
for name in ("private void choose()", "private void more()"):
    b = body(sheet, name) if name in sheet else ""
    check(f"R-877: it is the last thing on the sheet: {name[13:]}", b.count("turns(") == 1 and "addView(" not in b[b.index("turns("):] and "soft(" not in b[b.index("turns(") + 6:], b[-400:])
check("R-877: a family that takes no turns has no look, no alarm and no minute of it", "static boolean ticks(State t) { return t.on && t.runs && t.minutes > 0; }" in rule and "day.on || TurnRule.ticks(turn)" in watch
      and "!day.on && !TurnRule.ticks(turn)) return;" in watch and "boolean on;" in rule)
places = [p.name for p in sorted(HOME.rglob("*.java")) if re.search(r"\bTurn(Rule|Activity|Art)\b", src(p.name, p.parent))]
check("R-877: nothing on the home, in the control centre or on the screensaver knows of it", places == ["GuestsRule.java", "TurnActivity.java", "TurnArt.java", "TurnRule.java", "WatchPhone.java", "WatchTime.java", "WatchTimeActivity.java"], places)

sheet = src("WatchTimeActivity.java")
check("R-1336: the watching time's page says the new name when a turn begins; a name is never said to guests who came in that very moment",
      "whose.setText(turnWords(" in sheet and "if (Guests.on(app)) return;" in body(src("WatchNotice.java"), "static void turn(Context app, String was, String now)"))
# ---- the children and the family PIN (R-878)
check("R-878: one question decides who is asked, and it is the watching time's", "if (WatchTime.kids(this) || WatchTime.theirs(this)) Parental.confirm(this, adhan, NAME, go, not); else go.run();" in body(page, "private void parent(Runnable go, Runnable not)"))
check("R-878: the names and the length are behind it, also the first time", "if (t.on) main(); else parent(() -> house(null), this::finish);" in page and "next.setOnClickListener(v -> parent(() -> house(null), () -> { }));" in page
      and len(re.findall(r"house\(", body(page, "private void main()"))) == 1)
press = body(page, "private void press()")
check("R-878: who is on, and the next one before the time, too; a turn that waits is theirs already", "if (choosing >= 0 || t.runs) parent(() -> to(to), () -> { });" in press and press.count("to(to)") == 2)
check("R-878: a double press passes over nobody", "if (now - pressed < 700) return;" in press)
check("R-878: what the PIN opened closes when the page is left", "if (!isChangingConfigurations()) finish();" in body(page, "protected void onStop()"))
check("R-878: ▲ ▼ and a long press only look; OK changes", "WatchTime.turn(this, " not in body(page, "private void choose(int by)") and body(page, "private void choose(int by)").count("to(") == 0 and "setOnLongClickListener(v -> { choose(1); return true; })" in page)
check("R-878: the page is not there when their time is over, also when it ends while it is open", "if (Guests.on(this) || WatchTime.over(this)) { finish(); return; }" in page and "if (WatchTime.over(TurnActivity.this)) finish();" in page)
manifest = (ROOT / "android/launcher/src/main/AndroidManifest.xml").read_text(encoding="utf-8")
door = manifest[manifest.index('android:name=".TurnActivity"'):]
check("R-878: only our own settings app opens it from outside", 'android:permission="sa.urtv.home.OPEN_CLEAN"' in door[:door.index("/>")])

# ---- guests (R-879)
for base, name in ((HOME, "home"), (SAVER, "screensaver")):
    check(f"R-879: guests do not see the family's names ({name})", '{"page:TurnActivity", HIDDEN,' in src("GuestsRule.java", base))
check("R-879: nor does a phone say them then, and the settings app gives none", "boolean turns = t.on && !Guests.on(c);" in phone and phone.count('turns ? ') == 2 and "if (GuestsMask.on(c)) return out;" in people)
check("R-879: no turn is counted or told while guests are in the house", "!Guests.on(app), d.warn > 0)" in watch)
call = provider[provider.index('"turn_people".equals(method)'):]
check("R-879: the names are given to our home alone", 0 < call.index("READ_CONFIG") < call.index("SecurityException") < call.index("TurnPeople.names(c)"))

# ---- the sound and the word (R-880)
told = body(notice, "static void turn(Context app, String was, String now)")
check("R-880: the one soft sound we have, and silence in the quiet hours, over an adhan or a recitation", "if (!Whistle.quietNow(app) && !NowPlaying.playing()) ReminderCard.chime();" in told and told.count("chime") == 1)
check("R-880: it is said the watching time's own way, on a lit screen only", "say(app, " in told and "if (t.now != null && awake(app)) WatchNotice.turn(app, t.was, t.now);" in watch and "Toast" not in told)
check("R-880: the sound lets its player go", "g::release" in src("ReminderCard.java"))

# ---- the page itself
check("the names are asked for off the UI thread, and a page that is gone draws nothing", page.count("TurnArt.known(") == 1 and page.index("io.execute(") < page.index("TurnArt.known(") and page.count("if (isDestroyed()) return;") == 1)
check("no settings app, or an older one: no names are offered, and the page works", "catch (RuntimeException e) { return out; }" in body(art, "static List<TurnRule.Person> known(Context c)"))
check("the games' characters stay in the games", not re.search(r"GameArt|GamePeople|people\.json|Bitmap", page + art + people))
check("no line round a box: the focus is white, the chosen one a brighter block", "look.ring" not in page and "look.accent" not in page and "look.line" not in page)
check("what it registered is let go", page.count("registerReceiver(changed)") == 1 and page.count("InternalReceivers.register(this, changed") == 1)
check("a colour for each who can take turns", len(re.findall(r"0xFF[0-9A-F]{6}", art[art.index("TINTS = {"):art.index("};")])) == int(re.search(r"MOST = (\d+)", rule)[1]) and "LOOKS = MOST" in rule)
settings = src("SettingsActivity.java", SAVER)
check("the settings have one row for it", settings.count('openHomePage("TurnActivity")') == 1)

# ---- the words (R-881)
en = {}
for f in ("home.tsv", "saver.tsv", "page.tsv"):
    for l in (ROOT / "i18n/en" / f).read_text(encoding="utf-8").split("\n"):
        if "\t" in l: en.setdefault(l.split("\t")[0], l.split("\t")[1])
words = re.findall(r'S\.[tn]\("([^"]+)"', page + box + told)
check("every line of it has its English", len(words) > 30 and all(w in en for w in words), [w for w in words if w not in en])
loose = [w for w in re.findall(r'"([^"]*[؀-ۿ][^"]*)"', page + art + rule) if w not in words]
check("and none is written past the translation", not loose, loose)
stiff = [w for w in words if re.search(r"[«»]|جاري|\bتم\b|خلصنا|يكمل|اكتمل|انتهى|ممنوع|محظور", w)]
check("R-881: plain warm words, no quote marks", not stiff, stiff)
he = [w for w in words if re.search(r"\b(لها|له|بعدها|عندها|عنده|دورها|دوره|تشبهه|يشبهها|هي|هو)\b", w)]
check("R-881: right for a daughter and a son alike", not he, he)
feast = re.findall(r"(?i)christmas|santa|snow|ribbon|stocking|jingle|bell|كريسماس|ثلج|جرس", page + art + rule + people + " ".join(words) + " ".join(en[w] for w in words))
check("nothing of a feast that is not ours", not feast, feast)
sys.exit(1 if failed else 0)
