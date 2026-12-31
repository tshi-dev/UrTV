#!/usr/bin/env python3
"""The home screen's «يُتلى الآن» card: its words (NowPlayingText.java, on tests/now_playing_cases.tsv) and how it is wired (source checks:
MusicService says when the state changes, the card listens, nothing polls; OK, ◀ ▶ and a long OK; its place in the pills row; it goes
with the playback). Needs javac for the words; without it they are skipped with a note.   Run: python3 tests/now_playing_test.py"""
import re
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
TIL = HOME / "tilawah"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok

main = (HOME / "MainActivity.java").read_text(encoding="utf-8")
card = (HOME / "NowCard.java").read_text(encoding="utf-8")
service = (TIL / "MusicService.java").read_text(encoding="utf-8")
now = (TIL / "NowPlaying.java").read_text(encoding="utf-8")

check("MusicService: announces a change to this app only, once per change (a signature of what the card shows), never on the clock's tick",
      'sendBroadcast(new Intent(NowPlaying.CHANGED).setPackage(getPackageName()))' in service and "if (now.equals(announced)) return;" in service)
check("MusicService: announce() is called from updateSession (every change goes through it) and when playback stops",
      re.search(r"private void updateSession\(\) \{\s*announce\(\);", service) is not None
      and re.search(r"sleepUntil = 0;\s*announce\(\);\s*foregroundStarted = false;", service) is not None)
check("MainActivity: the card listens for that broadcast and re-reads on resume; nothing polls (no postDelayed for it, no new timer)",
      "InternalReceivers.register(this, nowPlayingChanged, new IntentFilter(NowPlaying.CHANGED))" in main and "unregisterReceiver(nowPlayingChanged)" in main
      and "updateNowPlaying();\n        homeCard.refresh();" in main and "postDelayed" not in card and "Handler" not in card)
check("MainActivity: the sleep timer's minutes follow the clock's existing minute tick, not a timer of their own",
      "updateNowPlaying();   // the minutes left of its sleep timer" in main)
check("NowPlaying: shown only for a surah or a station, never for the adhan or nothing",
      "source != Prefs.SOURCE_SURAH && !radio) return new State(false" in now)
check("MainActivity: OK pauses or plays, a long OK opens the player",
      "nowCard.setOnClickListener(v -> NowPlaying.toggle(this))" in main
      and ("nowCard.setOnLongClickListener(v -> { startActivity(NowPlaying.player(this)); return true; })" in main
           or "nowCard.setOnLongClickListener(v -> { launchGuarded(ParentalPolicy.PILL_LISTEN, NowPlaying.player(this)" in main))   # the second once the family lock is in
check("MainActivity: the back key (4.4: Dir, ▶ in Arabic) is the previous surah and the forward key the next while the card has the focus, for a surah only (a station: ◀ goes on to the pills)",
      "NowPlaying.prev(this); else NowPlaying.next(this)" in main and "if (s.show && !s.radio) {" in main and "if (e.getKeyCode() == Dir.backKey()) NowPlaying.prev(this); else NowPlaying.next(this);" in main)
# ---- R-1515: one line, exactly as tall as the drawn bar, the bar's own glass, ink and focus, never over the clock, the greeting, the cards or the adhan bar
bar = (HOME / "PillBar.java").read_text(encoding="utf-8")
pill = (HOME / "Pill.java").read_text(encoding="utf-8")
def body(src, start):
    s = src[src.index(start):] if start in src else ""   # not there: "", and the check that asks for it says so
    return s.split("\n    }\n")[0]
def num(pat, src):
    m = re.search(pat, src)
    return float(m.group(1)) if m else -1.0
now_, bubble, draw, room = body(bar, "void now(NowCard card) {"), body(bar, "private void bubble(Canvas c) {"), body(bar, "@Override protected void dispatchDraw(Canvas c) {"), body(bar, "private void nowRoom(int spec) {")
check("R-1515 the bubble is the first child of the row, a pill's height in it, no margin over or under: the pills do not move and it hangs over nothing; hidden until something plays",
      "right.now(nowCard);" in main and "addView(card, 0, p);" in now_ and "new LayoutParams(-2, Math.round(dp * Pill.HEIGHT))" in now_ and "topMargin" not in bar and "bottomMargin" not in bar and "hang" not in now_
      and "nowCard.setVisibility(View.GONE);" in main and "NowCard.HEIGHT" not in main and "HEIGHT" not in card.replace("Pill.HEIGHT", ""))
check("R-1515 its panel is drawn by the bar: the same reach over and under what stands on it (PANEL), the same corners, the same fill and line, or the look's own round glass; focused and at rest one box",
      "now.getTop() - more" in bubble and "now.getBottom() + more" in bubble and "more = couch == null ? PANEL * dp : 0f" in bubble and "t - PANEL * dp" in draw and "b + PANEL * dp" in draw
      and "round = couch == null ? radius : CouchPlan.px(20, screenH)" in bubble and "panel = CouchPlan.px(20, screenH)" in draw and "c.drawRoundRect(r, radius, radius, fill); c.drawRoundRect(r, radius, radius, line);" in bubble
      and "nowGlass.draw(c, r, round)" in bubble and "if (now.hasFocus()) now.block(c, r, round);" in bubble and bubble.count("r.set(") == 1 and "bubble(c);" in draw and "setBackground" not in card)
check("R-1515 its colours are the bar's buttons' and no others, in the dark and in the light: the look's text at rest, its solid focus and the ink on that when focused, by Pill's own block",
      "nowCard.look(glassNow);" in main and "Pill.block(solid, look, f, d);" in card and card.count("f ? look.onFocus : look.text") == 3 and re.search(r"0x[0-9A-Fa-f]{6,8}", card) is None and "Color." not in card
      and "block(bg, l, f, density);" in pill and "bg.setColor(f ? l.focus : 0);" in body(pill, "static void block("))
NAME_SP = num(r"name\.setTextSize\(TypedValue\.COMPLEX_UNIT_SP, ([\d.]+)\)", pill)
PAD, MARK, GAP, LINE_MAX = (num(p, card) for p in (r" PAD = (\d+)", r" MARK = (\d+)", r" GAP = (\d+)", r"LINE_MAX = (\d+);"))
TSP, SSP, H = num(r"TITLE_SP = ([\d.]+)", card), num(r"TIMER_SP = ([\d.]+);", card), num(r"static final int HEIGHT = (\d+);", pill)
check("R-1515 ONE line: the mark, the title at a pill's name size, the timer smaller; no second line and no help text on the screen, focused or not",
      TSP == NAME_SP and SSP < TSP and "setOrientation(VERTICAL)" not in card and card.count("line(c, ") == 2 and "setOrientation(HORIZONTAL)" in card and "s.hint" in card and re.findall(r"\w+\(keys\)", card) == ["setHintText(keys)"])
check("R-1515 large letters (1.3) still stand inside its height: a Thmanyah line is 1.25 em", 1.25 * TSP * 1.3 <= H, 1.25 * TSP * 1.3)
# the longest station is 169 dp in Thmanyah at 14 sp (HarfBuzz; tests can't shape here); the row was 250 dp and a gap of 4 at its widest
whole = 2 * PAD + MARK + GAP + LINE_MAX
check(f"R-1515 the line ({LINE_MAX:g} dp) holds the longest real station (169); the bubble ({whole:g} dp) with its gap is no wider than the old card with its own (254); a longer name ends in «…», the timer never does",
      169 <= LINE_MAX and whole + 12 <= 254 and "t.setEllipsize(TextUtils.TruncateAt.END)" in card and "t.setSingleLine(true)" in card
      and "words -= px(GAP) + (int) Math.ceil(timer.getPaint().measureText(" in card and "title.setMaxWidth(words)" in card and "px(LINE_MAX * Math.max(1f, getResources().getConfiguration().fontScale)), most" in card and "timer.setMaxWidth" not in card, whole)
check("R-1515 a clear gap of 12 dp between the two panels as they are drawn, in the looks that draw the row larger too",
      "NOW_GAP = 12" in bar and "PANEL = 4;" in bar and "Math.round(couch == null ? (NOW_GAP + 2 * PANEL) * dp : NOW_GAP * dp / scale())" in bar
      and re.search(r"if \(m == null\) \{ lp\.resolveLayoutDirection\(Dir\.layout\(\)\); m = new int\[\] \{lp\.getMarginStart\(\)", bar) is not None and body(bar, "private void shape(View v) {").count("lp.resolveLayoutDirection(Dir.layout());") == 3)
check("R-1515 its width: what is free up to the words at the row's other end, less every button of the OPEN row (one size, focused or not); the words of the look now, asked again as they grow",
      "Math.max(Math.round(dp * Pill.HEIGHT), v.getMeasuredWidth())" in room and "NowCardRule.most(" in room and "NOW_CLEAR * dp" in room and "nowRoom(w);" in bar and "right.clearOf(left);" in main
      and "pillBar.clearOf(middle ? couch.date : want ? couch.hello : wantTv ? tv.pill : clockBlock);" in main
      and "pillBar.over(middle ? couch.hello : null);" in main and "words != null && words == date" in room and "far / 2f - CouchPlan.px(side, screenH)" in room and "this.over.setAlpha(date.getAlpha());" in bar and "addOnLayoutChangeListener(wordsMoved)" in bar)
check("R-1760: another place or size of the button (a wider clock) measures the bubble anew", "if (nowShown()) post(this::requestLayout);" in body(bar, "void at(int size, int side, int up) {"))
corner = body(bar, "private void corner() {")
check("R-1515 «كنبة»: a wide time reaches under the bubble too: the row goes up for it with the row shut as well, keeps under the adhan's strip (tests/couch_plan_test.py), and the date gives way where the bubble reaches it",
      "out = nowShown() ? 1f : open" in corner and "if (digits != null && out > 0f)" in corner and "CouchPlan.row(size, up, strip * s, top, beside)" in corner and "(open > 0f || nowShown())" in body(bar, "void digits(int[] box) {")
      and "pillBar.strip(words == null ? 0 : dp(26));" in main
      and "if (over && nowShown())" in body(bar, "private void aside() {"))
check("R-1515 what a screen reader says stays whole (the title, who recites, what failed, the minutes) and the keys are its hint",
      'setContentDescription(Digits.of(S.t("يُتلى الآن، %s، %s", s.title, s.sub)))' in card and "info.setHintText(keys);" in card)
check("R-1515 what failed or loads stands in the title's place, a recording of the person's own too; the timer beside it",
      "set(title, Digits.of(s.line()));" in card and "set(timer, Digits.of(s.timer));" in card and "return NowPlayingText.line(title, note);" in now
      and "NowPlayingText.sub(false, ownLine(), minutes, note)" in now and now.count("note, timer);") >= 2)
check("MainActivity: it goes with the playback, and the focus goes back to the first pill if it had it",
      "nowCard.hasFocus() && !pills.isEmpty()) pills.get(0).requestFocus()" in main)
check("MainActivity: it takes the focus like a pill (D-pad order: ▶ from the first pill reaches it; down goes to the cards or the dock)",
      "nowCard.setNextFocusDownId(card != null ? card.getId()" in main and "nowCard.setNextFocusLeftId(pills.isEmpty() ? View.NO_ID : pills.get(0).getId())" in main)
# the screensaver's own «يُتلى الآن» card (item 6): the launcher answers a signed-only provider, the app gives the page one read-only call
manifest_h = (ROOT / "android/launcher/src/main/AndroidManifest.xml").read_text(encoding="utf-8")
manifest_s = (ROOT / "android/app/src/main/AndroidManifest.xml").read_text(encoding="utf-8")
provider = (TIL / "NowPlayingProvider.java").read_text(encoding="utf-8")
bridge = (ROOT / "android/app/src/main/java/sa/urtv/screensaver/NowPlayingBridge.java").read_text(encoding="utf-8")
screenview = (ROOT / "android/app/src/main/java/sa/urtv/screensaver/ScreenView.java").read_text(encoding="utf-8")
check("screen card: the launcher's provider is read-only, one row only while a surah or a station PLAYS (not paused, not the adhan)",
      "if (s.show && s.playing) out.addRow" in provider and "return null;" in provider.split("getType")[1].split("}")[0]
      and "insert(Uri uri, ContentValues v) { return null; }" in provider)
check("screen card: the provider needs a signature permission only the screensaver (same key) holds",
      'android:name="sa.urtv.home.READ_NOW_PLAYING"' in manifest_h and 'android:protectionLevel="signature"' in manifest_h
      and 'android:authorities="sa.urtv.home.nowplaying"' in manifest_h and 'android:readPermission="sa.urtv.home.READ_NOW_PLAYING"' in manifest_h
      and 'uses-permission android:name="sa.urtv.home.READ_NOW_PLAYING"' in manifest_s)
check("screen card: the page gets two read-only calls, window.UrtvNative.nowPlaying() and adhan() (the adhan bar), on the screen only (not on the settings' previews); errors give an empty answer",
      '@JavascriptInterface' in bridge and bridge.count("@JavascriptInterface") == 17 and "public String adhan()" in bridge and "catch (Exception ignored)" in bridge   # pageReady, openingPhoto and openingNext (tests/saver_opening_test.py), khatmaNext (tests/iftar_khatma_test.py), eidName (tests/eid_test.py), iftarClosed (tests/iftar_test.py), nowPlaying, adhan, the reminder card's four (tests/reminders_test.py), zoneOffset (tests/zone_fix_test.py), clockOff (tests/clock_skew_test.py) photoError (tests/photo_log_test.py), school and schoolPress (tests/school_rule_test.py)
      and 'if (screen) w.addJavascriptInterface(new NowPlayingBridge(c, ' in screenview and screenview.count("addJavascriptInterface(") == 1)
check("screen card: the page asks once at the start and then once a minute, no faster",
      "nowPlayingTick();\n  setInterval(nowPlayingTick, 60*1000);" in (ROOT / "src/template.html").read_text(encoding="utf-8"))
check("NowCard: the mark says what OK does", "playing ? pause : play" in card)

if not shutil.which("javac"):
    print("SKIP now playing text: no javac here")
    sys.exit(1 if failed else 0)
cases = [l.split("\t") for l in (ROOT / "tests/now_playing_cases.tsv").read_text(encoding="utf-8").split("\n") if l and not l.startswith("#")]
with tempfile.TemporaryDirectory() as tmp:
    subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(ROOT / "tests/i18n_home_stub/S.java"), str(ROOT / "android/launcher/src/main/java/sa/urtv/home/Tr.java"), str(TIL / "NowPlayingText.java"), str(HOME / "DigitsText.java"), str(HOME / "NowCardRule.java"), str(ROOT / "tests/NowPlayingTextRun.java")], check=True, capture_output=True)
    out = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-cp", tmp, "sa.urtv.home.tilawah.NowPlayingTextRun", str(ROOT / "tests/now_playing_cases.tsv")],
                         check=True, capture_output=True).stdout
got = out.decode("utf-8").split("\n")
for c, g in zip(cases, got):
    check(f"now playing {c[0]}: {c[5]}", g == c[4], f"{g!r}, wanted {c[4]!r}")
check("every case answered", len(got) > len(cases), (len(got), len(cases)))
sys.exit(1 if failed else 0)
