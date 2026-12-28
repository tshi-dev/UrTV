#!/usr/bin/env python3
"""4.5 «ختمة البيت», its page on the TV and its doors: who may open it, one press for each step, a press that came second is said kindly, the end comes by itself once and never over
something else, nothing of it in a log or a report, the family's names hidden from guests, and words that never blame, compare or count one person against another.

    python3 tests/khatma_page_test.py"""
import re, sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok


r = lambda p: p.read_text(encoding="utf-8")


def bare(java):   # without the comments: only what runs
    return re.sub(r"(?<![:\"])//[^\n]*", "", re.sub(r"/\*.*?\*/", "", java, flags=re.S))


def method(java, head):   # from its first line to the brace that closes it
    i = java.index(head)
    depth, j = 0, java.index("{", i)
    for k in range(j, len(java)):
        depth += {"{": 1, "}": -1}.get(java[k], 0)
        if depth == 0: return java[i:k + 1]


page, call, phone, json, rule = (bare(r(HOME / f"Khatma{n}.java")) for n in ("Activity", "Call", "Phone", "Json", "Rule"))
store, main, settings, provider = bare(r(APP / "KhatmaStore.java")), bare(r(HOME / "MainActivity.java")), bare(r(APP / "SettingsActivity.java")), bare(r(APP / "ConfigProvider.java"))
web = r(ROOT / "android/launcher/src/main/assets/phone/khatma.html")
manifest = r(ROOT / "android/launcher/src/main/AndroidManifest.xml")
ours = [page, call, phone, json, rule, store]

# ---- its doors
entry = manifest[manifest.index('".KhatmaActivity"'):]
entry = entry[:entry.index(">")]
check("the page opens for our two apps only (a permission of our signature)", 'android:permission="sa.urtv.home.OPEN_CLEAN"' in entry and "excludeFromRecents" in entry
      and re.search(r'<permission[^>]*"sa\.urtv\.home\.OPEN_CLEAN"[^>]*signature', manifest, re.S), entry)
check("a row of the settings opens it", re.search(r'row\("ختمة البيت",[^;]*?openHomePage\("KhatmaActivity"\)', settings, re.S))
check("its card on the home opens it", "KhatmaActivity.class" in bare(r(HOME / "HomeCard.java")) + main)
check("the khatma is changed at one door, and that door is for our signature", '"phone_khatma"' in provider and "KhatmaStore.call(" in provider and sum(s.count('"phone_khatma"') for s in ours) == 1)
check("kept on the disk before the person is told", ".commit()" in store and ".apply()" not in store)

# ---- one press for each step
press = method(page, "private void press(int n)")
check("one press: to the chosen name, then read, then back to who had it; with no names, read and not read",
      '"t" + me()' in press and 'state.people.isEmpty() ? "d0"' in press and 'part(n, "d" + who)' in press and 'who > 0 ? "t" + who : "f"' in press and "Ask" not in press, press)
part = method(page, "private void part(int n, String to)")
check("every press says what the person saw, so the second of two is not written over the first", '"was", was, "to", to' in part and '"id", state.id' in part)
check("and it can be turned round by one press", '"was", to, "to", was' in part and 'side(S.t("تراجع"), this::undo)' in page and '"unshare"' in page)
sorry = method(page, "private String sorry(")
check("a press that came second is told who has the part, and the fresh list is drawn", "KhatmaRule.LATE" in sorry and "صار مع" in sorry and "state = g.state" in method(page, "private void answered("))
check("starting is one press, on the empty page and on the page of the end", page.count('send("start")') == 2 and 'S.t("ابدأوا ختمة")' in page and 'S.t("ابدأوا ختمة جديدة")' in page)
check("only what cannot be taken back asks first: ending a khatma, taking a name away", ".safe()" in method(page, "private void askStop()") and "askStop()" in method(page, "private void more()")
      and page.count("new Ask(") == 6 and page.count(".warn()") == 3)   # a name, a name again, a part's choices, the khatma's choices, until when, ending it
check("taking a known name twice by a quick double press is one name", '{ if (waiting == 0) send("name", "name", k); }' in page)
check("a press too many after the last part starts nothing", "< 900) return" in page and "first(see)" in method(page, "private void whole()"))
check("nothing of it waits on the UI thread", not re.search(r"^(?!.*io\.execute).*KhatmaCall\.ask\(", method(page, "protected void onCreate"), re.M) and page.count("KhatmaCall.ask(") == 1 and "io.execute(" in method(page, "private void send("))
check("no animation and no sound in it", not re.search(r"ObjectAnimator|ValueAnimator|\.animate\(|postInvalidateOnAnimation|MediaPlayer|SoundPool|UiSound", page) and not re.search(r"@keyframes|animation:|<audio|new Audio", web))
listen = method(page, "private void listen(final int n)")
check("the listening opens at the surah where the part begins, behind the lock of the listening page", "SurahActivity.at(app, KhatmaRule.surah(n))" in listen and "ParentalPolicy.PILL_LISTEN" in listen)
check("the phone's code is behind the lock of the settings", "ParentalPolicy.OUR_SETTINGS" in method(page, "private void phone()"))

# ---- the end
end = method(main, "private void khatmaEnd(")
for what, word in {"the home is in front": "!resumed", "the simple look": "cleanShown", "guests": "guests != null", "a TV starting light": "LightStart.on()", "something over it": "!hasWindowFocus()",
                   "the adhan": "adhanLive()", "a match alert": "KickoffOverlay.showing()", "the children's time": "KidsNow.on(this)"}.items():
    check(f"the page of the end does not come by itself: {what}", word in end, end)
check("it comes once, and what was seen is kept", "khatmaSaid" in end and 'send("seen", "id", state.id)' in method(page, "private void whole()"))

check("it stands on the home's own photo, under the veil its words need, as they are on the photo itself (tests/page_photo_test.py)", "ground.words(next == WHOLE ? 1f : titled());" in method(page, "private void show(char next)")
      and "GlassSource.backdrop" not in page and "decode" not in page)

# ---- the family's own
check("no log, no report, no file and no network of its own", not any(re.search(r"\bLog\.|printStackTrace|HttpURLConnection|FileOutputStream|https?://", s) for s in ours))
check("the phone's page keeps on the phone only which name was chosen, as a number", set(re.findall(r"localStorage\.setItem\('(\w+)'", web)) <= {"urtvKhatma"} and not re.search(r"https?://(?!www\.w3\.org)", web))
for app in (HOME, APP):
    g = r(app / "GuestsRule.java")
    check(f"guests: the card, the word in the address and the page are hidden ({app.name})", g.count('{"khatma", HIDDEN') == 2 and '{"page:KhatmaActivity", HIDDEN' in g)
check("guests: the phone's page has one line and no name; the TV offers no name either", 'if (Guests.on(c)) return no("guests_on");' in phone and "GuestsMask.on(c)) return new String[0]" in store)
backup = r(HOME / "BackupRule.java")
check("in the person's backup on purpose, and an older copy takes no newer khatma away", "khatma khatmaPast" in backup and '!key.startsWith("khatma")' in backup)

# ---- its words
said = sorted({m for s in (page, call) for m in re.findall(r'S\.[tn]\("((?:[^"\\]|\\.)*)"', s)} | set(re.findall(r"'((?:[^'\\\n]|\\.)*[\u0600-\u06ff](?:[^'\\\n]|\\.)*)'", re.sub(r"/\*.*?\*/|<!--.*?-->|\s//[^\n]*", "", web, flags=re.S))))
english = dict(l.split("\t")[:2] for l in r(ROOT / "i18n/en/home.tsv").splitlines() if l.count("\t") >= 1 and not l.startswith("#"))
check(f"every sentence of the TV has its English ({len(said)} sentences seen)", len(said) > 60 and not [w for w in {m for s in (page, call) for m in re.findall(r'S\.[tn]\("((?:[^"\\]|\\.)*)"', s)} if w not in english],
      [w for w in {m for s in (page, call) for m in re.findall(r'S\.[tn]\("((?:[^"\\]|\\.)*)"', s)} if w not in english])
check("no quote marks in what a person reads", not [w for w in said if "«" in w or "»" in w])
blame = r"متأخر|تأخر|تأخّر|مقصّر|قصّر|فات(?:كم|ك)|لازم|يجب|الأول|الأسرع|ترتيب|أفضل|نقاط|نقطة|المتصدر|باقي عليك|تذكير|يكمل|اكتمل"
check("nobody is late and nobody is compared", not [w for w in said if re.search(blame, w)], [w for w in said if re.search(blame, w)])
eng = [english.get(w, "") for w in said] + [w for w in re.findall(r"'((?:[^'\\\n]|\\.)*)'", web) if not re.fullmatch(r"[a-z_]+", w)]   # a lone small word is a code between the page and the TV
check("nor in English", not [w for w in eng if re.search(r"\b(late|behind|overdue|must|rank|score|points|best|fastest|winner|hurry)\b", w, re.I)], [w for w in eng if re.search(r"\b(late|behind|overdue|must|rank|score|points|best|fastest|winner|hurry)\b", w, re.I)])
check("no count is written beside a name", "count(" not in method(page, "private void chips()") and "count" not in method(page, "private void chip("))
check("no dua is typed here", not [w for w in said if re.search(r"اللهم|ربنا|ارحمن|آمين", w)])

print("khatma page:", "all good" if not failed else f"{failed} FAILED")
sys.exit(1 if failed else 0)
