#!/usr/bin/env python3
"""src/template.html -> three pages in dist/:

urtv.html           stand-alone: fonts and the bundled photos inlined, works offline from a double-click. Not committed:
                    it carries Thmanyah, whose licence allows the font only inside a built product.
tv.html             for the Android app: same page, but fonts and bundled photos are URLs the app serves from
                    its own assets (PhotoCache.java). 2.2 MB less to parse, so the screensaver starts faster.
tv-en.html          tv.html in English, for «اللغة» English (docs/ENGLISH.md): the template with EN_CODE below, laid out left to right
                    (en_css), through i18n/tr.py with i18n/en/page.tsv. tv.html is written exactly as before. The verses, hadith,
                    adhkar and sayings stay Arabic (right to left in their cards); team names are the English names the data has.
"""
import base64
import json
import os
import re
import sys
import unicodedata
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "i18n"))
import tr   # noqa: E402  (i18n/tr.py: the table and the hook that writes the English copy)
FONTS = {
    "__F_LIGHT__": "Thmanyah-Light.woff2",
    "__F_REGULAR__": "Thmanyah-Regular.woff2",
    "__F_MEDIUM__": "Thmanyah-Medium.woff2",
    "__F_DISPLAY__": "ThmanyahDisplay-Bold.woff2",
    "__F_HAFS__": "UthmanicHafs-v30.woff2",   # the whole font, unmodified: its licence forbids changing it (see UthmanicHafs-NOTICE.txt)
}
# tv.html points here for fonts and bundled photos; the app answers from its assets, a browser from GitHub.
REPO = "https://raw.githubusercontent.com/tshi-dev/UrTV/master/"


def tafsir_for_screen(text):
    """«التفسير الميسر» whole, only its spaces made single: its terms of publication allow no cut, no addition (QuranEnc.com's,
    for this King Fahd Complex text). A long one is shown in pages by the page (fitTafsir), never ended with «…»."""
    return " ".join((text or "").split())


def tafsir_file():
    """{"<surah name as the card shows it>:<ayah>": tafsir} for every verse of the deck: dist/tafsir.json, read by the page only with
    #tafsir=1 (the whole tafsir is about 200 KB, four times what the page may grow). The key is the card's own words, so a newer page
    with another deck still finds the right text, or none."""
    return {f"{v['surah']}:{v['ayah']}": v["tafsir"] for v in verses_for_screen(with_tafsir=True) if v.get("tafsir")}


def verses_for_screen(with_tafsir=False):
    """assets/shared/verses.json as fetched by .github/tools/fetch_verses.py. The text shown is the `uthmani` one, the
    KFGQPC text the Uthmanic Hafs font is made for, kept exactly as fetched (waqf signs included, the font draws them;
    its code points are not normalised or re-ordered) except the ۞ hizb sign the data puts in front of a word. A verse without it is left out: this font gets no other text.
    The basmala is not part of that text. Surah names are shown plain, without harakat, in Thmanyah."""
    path = ROOT / "assets/shared/verses.json"
    if not path.is_file():
        return []
    out = []
    for v in json.loads(path.read_text(encoding="utf-8")):
        if not v.get("uthmani"):
            continue
        # NFC first: the API writes آ as ا + madda, which stripping the harakat would turn into ا (ال عمران)
        name = re.sub("[\u064B-\u065F\u0670\u06D6-\u06ED]", "", unicodedata.normalize("NFC", v["surah"]))
        name = name.replace("\u0671", "ا")   # ٱ: no glyph in Thmanyah
        e = {"text": " ".join(v["uthmani"].replace("\u06DE", "").split()), "surah": name, "ayah": v["ayah"]}
        if v.get("page"):   # 4.4 the tafsir card: «التفسير الميسر، صفحة N» (the Madinah mushaf page, fetch_verses.py --pages)
            e["page"] = v["page"]
        if with_tafsir and v.get("tafsir"):   # not in the page itself: dist/tafsir.json (tafsir_file)
            e["tafsir"] = tafsir_for_screen(v["tafsir"])
        out.append(e)
    return out


HADITH_MAX_WORDS = 70   # a longer hadith does not fit the card beside the clock; it stays in the data
ISNAD_MAX_WORDS = 35    # nor is one shown whose chain of narrators runs longer (.github/tools/verify_hadith.py)
HARAKAT = "[\u064B-\u0652\u0670]*"
SAW = re.compile(r"\s+".join(HARAKAT.join(w) + HARAKAT for w in "صلى الله عليه وسلم".split()))


def narration_parts(text):
    """A full narration as the book has it -> [["n", narration], ["q", the Prophet's words], ...].

    The books put his words between straight quotes; everything else (the isnad, who asked what, the compiler's
    note) is narration. Only typography changes: direction marks and the tatweel used as a dash go, «صلى الله
    عليه وسلم» becomes ﷺ, {verse} becomes ﴿verse﴾, and no space before a comma or full stop."""
    t = re.sub("[\u200e\u200f]", "", text)
    t = re.sub(r"\s+ـ\s+", " ", t)
    t = SAW.sub("ﷺ", t).replace("{", "﴿").replace("}", "﴾")
    t = re.sub(r"\s+([،,.:؛])", r"\1", t)
    parts = []
    for i, piece in enumerate(t.split('"')):
        piece = " ".join(piece.split()).strip(" .")
        if piece and piece not in ".،:":
            parts.append(["q" if i % 2 else "n", piece])
    return parts


LINK = re.compile(r"(?:^|(?<=[\s،,:]))(?:عن|سمعت|سمع|سمعا|حدثني|حدثنا|أخبرني|أخبرنا|أن|أنه|إن|يحدث|(?<=قال )قال)(?=[\s،,:])")
TRAIL = re.compile(r"(?:[\s،,:.]|\b(?:قال|قالت|يقول|سمعت|سمع|عن|أن|أنه|إن|أخبره|حدثه|لي|لنا)\b)+$")
SECOND_CHAIN = re.compile(r"ﷺ\s*\.\s*و?(?:عن|حدثنا|حدثني)\s")
NOT_A_NAME = {"أبيه", "أبيها", "جده", "أذناى", "أذناي", "أذني", "رجل", "رجلا"}
NOTE = re.compile(r"قال أبو عيسى|وفي الباب|حدثنا|حدثني|أخبرنا|وفي رواية|وفي حديث|وبهذا الإسناد|وزاد|نحوه|قال أبو داود|قال أبو معاوية")
PROPHET = re.compile(r"رسول الله|النبي")


def bare_map(text):
    """text without harakat, and for each of its characters the index in text (to cut the original there)."""
    keep = [(c, i) for i, c in enumerate(text) if not re.match(HARAKAT[:-1], c)]
    return "".join(c for c, _ in keep), [i for _, i in keep] + [len(text)]


def simple_parts(parts):
    """The «Riyad as-Salihin» form: from the companion who narrated it, «عن أبي هريرة …», then the hadith as the book
    has it. The narrators before the companion, and the compiler's notes after the Prophet's last words, go."""
    if not parts or parts[0][0] != "n":
        return parts
    head = parts[0][1]
    bare, at = bare_map(head)
    second = list(SECOND_CHAIN.finditer(bare))   # «… عن النبي ﷺ. وحدثنا …»: the book gives a second chain, use it
    if second:
        head = head[at[second[-1].end()]:]
        bare, at = bare_map(head)
    m = PROPHET.search(bare)
    if not m:
        return None
    pre = TRAIL.sub("", bare[:m.start()].rstrip())
    links = list(LINK.finditer(pre))
    if not links:
        return None
    pick = -1   # «عن أبيه», «عن جده», «سمعت أذناي», «قال رجل»: start a narrator earlier until it says who
    while pre[links[pick].end():].strip(" ،,:").split(" ")[0].strip("،,") in NOT_A_NAME and len(links) > -pick:
        pick -= 1
    start = links[pick].end()
    while start < len(bare) and bare[start] in " ،,:":
        start += 1
    rest = head[at[start]:].strip()
    rest = re.sub("^" + HARAKAT.join("أبا") + "|^" + HARAKAT.join("أبو"), "أبي", rest)   # after «عن»: أبي هريرة
    rest = re.sub(r"\s" + HARAKAT.join("أخبره") + HARAKAT + "(?:" + HARAKAT.join("ما") + "|م)?" + HARAKAT + r"(?=\s)", "", rest)   # «… أخبره أن …»
    rest = re.sub("^([^\\s،,]{3,}?)" + "ا" + "[\u064B\u064E]*" + r"(?=[\s،,])", r"\1", rest)   # «سمعت أنسا» -> «عن أنس»
    out = [["n", "عن " + rest]]
    for k, t in parts[1:]:   # stop at the compiler's notes or a further chain between his words
        if k == "n" and NOTE.search(re.sub(HARAKAT, "", t)):
            break
        out.append([k, t])
    while out and out[-1][0] == "n":
        out.pop()
    return out


WEAK = re.compile(r"da.?if|weak|munkar|mawdu|fabricat|shadh|mudtarib", re.I)   # as .github/tools/verify_hadith.py
ALBANI_OK = {"sahih", "hasan", "hasan sahih"}   # as .github/tools/verify_hadith.py
GRADE_AR = {"sahih": "صحيح", "hasan": "حسن", "hasan sahih": "حسن صحيح", "sahih lighairihi": "صحيح لغيره",
            "hasan lighairihi": "حسن لغيره"}


def scholars(grades):
    """The four Sunan: Al-Albani's grade decides when the scholars differ; with no Al-Albani, all of them."""
    albani = [g for g in grades or [] if "albani" in g.get("name", "").lower()]
    return albani or grades or []


def weak_by_scholars(grades):
    return any(WEAK.search(g.get("grade", "")) for g in scholars(grades))


def albani_accepts(book, grades):
    """Bukhari and Muslim: yes. The four Sunan: only if Al-Albani grades the narration Sahih, Hasan or Hasan Sahih;
    one he grades weak in any form, or does not grade, is never shown."""
    if book in ("صحيح البخاري", "صحيح مسلم"):
        return True
    albani = [g.get("grade", "") for g in grades or [] if "albani" in g.get("name", "").lower()]
    return bool(albani) and all(" ".join(re.sub(r"[^a-z ]", " ", a.lower()).split()) in ALBANI_OK for a in albani)


def albani_grade(grades):
    for g in grades or []:
        if "albani" in g.get("name", "").lower():
            ar = GRADE_AR.get(re.sub(r"[^a-z ]", "", g.get("grade", "").lower()).strip())
            return f"{ar} عند الألباني" if ar else ""
    return ""


RECOGNISED = [("albani", "الألباني"), ("arnaut", "شعيب الأرنؤوط"), ("shakir", "أحمد شاكر"), ("bashar", "بشار عواد")]
ACCEPTS = {"sahih", "hasan", "hasan sahih", "sahih lighairihi", "hasan lighairihi"}   # a grade of the hadith, not «… isnaad»


def accepted_grade(book, grades, text):
    """The owner's rule (2026-11-27): a hadith stays when a recognised scholar grades it صحيح or حسن, and the screen
    says who. Bukhari and Muslim: "" (their own standard). al-Tirmidhi: his own «حسن/صحيح» first. Then Al-Albani, Shuaib
    al-Arnaut, Ahmad Shakir, Bashar Awad, in that order: the first who grades it Sahih or Hasan ("صحيح عند الألباني").
    None: no recognised scholar accepts it, or al-Tirmidhi says it is a companion's own words (موقوف): not shown."""
    if book in ("صحيح البخاري", "صحيح مسلم"):
        return ""
    bare = re.sub(HARAKAT, "", text)
    if "قال أبو عيسى" in bare and ("ولم يرفعه" in bare or "موقوفا" in bare):   # as weak_in_tirmidhi
        return None
    if book == "جامع الترمذي" and not weak_in_tirmidhi(text):
        own = tirmidhi_grade(text)
        if own:
            return own
    for key, name in RECOGNISED:
        for g in grades or []:
            grade = " ".join(re.sub(r"[^a-z ]", " ", g.get("grade", "").lower()).split())
            if key in g.get("name", "").lower() and grade in ACCEPTS:
                return f"{GRADE_AR[grade]} عند {name}"
    return None


def tirmidhi_grade(text):
    bare = re.sub(HARAKAT, "", text)
    if "قال أبو عيسى" not in bare:
        return ""
    g = re.search("حسن صحيح|صحيح حسن|حسن غريب|صحيح غريب|حسن|صحيح", bare[bare.index("قال أبو عيسى"):])
    return g.group(0) if g else ""


def weak_in_tirmidhi(text):
    """al-Tirmidhi grades each hadith after it («قال أبو عيسى …»). Not shown: one he grades only غريب or ضعيف,
    or says is more correctly a companion's own words (موقوف, «ولم يرفعه»)."""
    bare = re.sub(HARAKAT, "", text)
    if "قال أبو عيسى" not in bare:
        return False
    note = bare[bare.index("قال أبو عيسى"):]
    return not re.search("حديث حسن|حديث صحيح|حسن صحيح", note) or "ولم يرفعه" in bare or "موقوفا" in bare


def excerpt(narration, words):
    """`words` as the book writes them inside `narration` (harakat and all): the owner's short form of a hadith."""
    pattern = HARAKAT.join(re.escape(c) if c != " " else r"\s+" for c in words) + HARAKAT
    m = re.search(pattern, narration)
    if not m:
        raise SystemExit(f"src/build.py: «{words}» is not in its narration")
    return m.group(0)


def hadith_for_screen():
    """assets/shared/hadith.json -> each hadith from its companion on (simple_parts) if it fits the card, with the
    book, its number and the grade of the scholar who accepts it (accepted_grade); one no recognised scholar grades
    Sahih or Hasan is not shown. An entry with "show": "text" (the owner's choice) shows only its words (`text`, an
    exact excerpt of the narration) with the same source line."""
    digits = str.maketrans("0123456789", "٠١٢٣٤٥٦٧٨٩")
    out = []
    for h in json.loads((ROOT / "assets/shared/hadith.json").read_text(encoding="utf-8")):
        full = h.get("full")
        if not (h.get("found") and full):
            continue
        whole = narration_parts(full["text"])
        if whole and whole[0][0] == "n" and len(whole[0][1].split()) > ISNAD_MAX_WORDS:
            continue
        parts = simple_parts(whole)
        if not parts:
            continue
        if h.get("show") == "text":
            parts = [["q", excerpt(full["text"], h["text"])]]
        words = sum(len(p[1].split()) for p in parts)
        grade = accepted_grade(full["book"], full.get("grades"), full["text"])
        if grade is None:
            continue
        if any(k == "q" for k, _ in parts) and words <= HADITH_MAX_WORDS:
            source = f"{full['book']}، {str(full['number']).translate(digits)}" + (f"، {grade}" if grade else "")   # 4.4: «،», never «·»
            out.append({"parts": parts, "source": source})
    return out


def data_uri(path, mime):
    return f"data:{mime};base64," + base64.b64encode(path.read_bytes()).decode("ascii")


def js_json(value):
    """json.dumps for a <script>: a "</script>" inside a text would end it, "<\\/" is the same string in JSON."""
    return json.dumps(value, ensure_ascii=False, separators=(",", ":")).replace("</", "<\\/")


ADHKAR_MAX_WORDS = 70   # a longer dhikr does not fit the card beside the clock


def adhkar_for_screen():
    """assets/shared/adhkar.json -> only the adhkar .github/tools/verify_adhkar.py found (and apply_adhkar_report.py marked
    `checked`) in the six books or the Quran, in file order. A Quranic one is shown in the Uthmanic Hafs font with its `uthmani` text, as in verses_for_screen."""
    path = ROOT / "assets/shared/adhkar.json"
    out = []
    for d in json.loads(path.read_text(encoding="utf-8")) if path.is_file() else []:
        if not d.get("checked") or d["when"] not in ("morning", "evening", "night", "both"):
            continue
        if d.get("quran"):
            if not d.get("uthmani"):
                continue
            text = " ".join(d["uthmani"].split())
        else:
            text = " ".join(re.sub("[\u06D6-\u06DE\u06E9]", "", d["text"]).replace("\u0671", "\u0627").split())
        if len(text.split()) > ADHKAR_MAX_WORDS:
            continue
        e = {"when": d["when"], "text": text, "count": d["count"], "source": d["source"]}
        if d.get("quran"):
            e["quran"] = True
        if d.get("virtue"):   # the hadith's own words, shown as the source line
            e["virtue"] = d["virtue"]
        out.append(e)
    return out


# NBA and NFL teams are «city nickname»; two games side by side may need the nickname alone («ليكرز × ووريورز»).
# The city takes as many Arabic words as English ones, but for the few written as one word.
US_SPORTS = ("Basketball", "American Football")
CITY_ONE_WORD = {"New York"}
NICK_TWO_WORDS = {"Trail Blazers"}


def us_short(clubs):
    out = {}
    for c in clubs:
        ar, en = c.get("ar", ""), c.get("en", "").split()
        if c.get("sport") not in US_SPORTS or not ar or "(" in ar or len(en) < 2:
            continue
        nick = 2 if " ".join(en[-2:]) in NICK_TWO_WORDS else 1
        city = " ".join(en[:-nick])
        drop = 1 if city in CITY_ONE_WORD else len(city.split())
        words = ar.split()
        if len(words) > drop:
            out[ar] = " ".join(words[drop:])
    return out


# ---- the English page (tv-en.html). The words are i18n/en/page.tsv (tr.translate); what a table cannot do is here: each pair is a
# piece of the template's code, exactly as it is there (the times it must be found), and what the English page has instead. A template
# change that moves one of them stops the build, so the English page never silently keeps an Arabic line.
HIJRI_EN = ["Muharram", "Safar", "Rabi al-Awwal", "Rabi al-Thani", "Jumada al-Awwal", "Jumada al-Thani",
            "Rajab", "Shaban", "Ramadan", "Shawwal", "Dhul Qadah", "Dhul Hijjah"]
EN_CODE = [
    # Latin digits unless Arabic-Indic ones are asked for; the dates and numbers in English
    ("digits: _Q.get('digits') === 'latin' ? 'latin' : 'hindi',", "digits: _Q.get('digits') === 'hindi' ? 'hindi' : 'latin',", 1),
    # 4.4: the Arabic page joins two parts with «، » (never «·»); the English one keeps its « · »
    ("const SEP = '، ';", "const SEP = ' · ';", 1),
    # the Gregorian words from fixed English names, never from Intl's en-GB (its commas and order differ between ICU versions, so between
    # WebViews): Intl gives only the numbers of the day in the zone. «Monday, 2 November 2026», «Monday 2 November», «2 November», «Mon»
    ("const GREG = 'ar-SA-u-ca-gregory-nu-' + NU;", """const GREG = 'en-u-ca-gregory-nu-latn';
const EN_DAYS = ['Sunday','Monday','Tuesday','Wednesday','Thursday','Friday','Saturday'];
const EN_MONTHS = ['January','February','March','April','May','June','July','August','September','October','November','December'];
const EN_YMD = {};
function enDay(d, tz){   // {y, m, d, wd} of the day d is in, in that zone (the numbers only from Intl)
  tz = tz || 'UTC';
  const f = EN_YMD[tz] || (EN_YMD[tz] = new Intl.DateTimeFormat('en-US', {timeZone: tz, year:'numeric', month:'numeric', day:'numeric'}));
  const p = f.formatToParts(d).reduce((a, x) => (a[x.type] = x.value, a), {});
  const y = parseInt(p.year, 10), m = parseInt(p.month, 10), dd = parseInt(p.day, 10);
  return {y, m, d: dd, wd: new Date(Date.UTC(y, m - 1, dd)).getUTCDay()};
}
function enDate(d, o){
  const p = enDay(d, o.timeZone);
  const wd = o.weekday === 'short' ? EN_DAYS[p.wd].slice(0, 3) : o.weekday ? EN_DAYS[p.wd] : '';
  const dm = o.day ? ar(p.d) + (o.month ? ' ' + EN_MONTHS[p.m - 1] : '') : o.month ? EN_MONTHS[p.m - 1] : '';
  const date = [dm, o.year ? ar(p.y) : ''].filter(Boolean).join(' ');
  return wd && date ? wd + (o.year ? ', ' : ' ') + date : wd || date;
}""", 1),
    ("const gregFmt = opts => { const f = dtf(GREG, opts); return {format: d => gm(f.format(d))}; };",
     "const gregFmt = opts => ({format: d => enDate(d, opts)});", 1),
    ("const FMT_WEEKDAY = new Intl.DateTimeFormat(GREG,{timeZone:CONFIG.timezone,weekday:'long'});",
     "const FMT_WEEKDAY = gregFmt({timeZone:CONFIG.timezone,weekday:'long'});", 1),
    ("const dayName = d => dtf(GREG, {timeZone:'UTC', weekday:'long'}).format(d);",
     "const dayName = d => enDate(d, {timeZone:'UTC', weekday:'long'});", 1),
    ("dtf(GREG,{timeZone:CONFIG.timezone,weekday:'short'}).format(new Date(o.date+'T12:00:00Z'))",
     "enDate(new Date(o.date+'T12:00:00Z'), {timeZone:CONFIG.timezone, weekday:'short'})", 1),
    ("new Intl.NumberFormat('ar-SA-u-nu-' + NU,", "new Intl.NumberFormat('en-US-u-nu-' + NU,", 1),
    ("const arDigits = s => String(s).replace(/[0-9]/g, d => AR[+d]);", "const arDigits = s => ar(s);", 1),
    # #digits=hindi still gives Arabic-Indic digits (the table makes ٠…٩ of the code 0…9: here they are not literals it sees)
    ("const AR = ['٠','١','٢','٣','٤','٥','٦','٧','٨','٩'];", "const AR = [" + ",".join(f"'\\u{0x660 + k:04x}'" for k in range(10)) + "];", 1),
    # «التاريخ بالأرقام» (#datenum=1): the weekday's comma and the Hijri mark in English
    ("const wd = dtf(GREG, {timeZone: CONFIG.timezone, weekday:'long'}).format(now) + '، ';\n    setText(document.getElementById('hijri'), wd + n('hijri') + ' هـ');",
     "const wd = EN_DAYS[enDay(now, CONFIG.timezone).wd] + ', ';\n    setText(document.getElementById('hijri'), wd + n('hijri') + ' AH');", 1),
    ("if(nat) setText(nl, nat.name + ' ' + ar(nat.n) + nat.unit);", "if(nat) setText(nl, nat.name + ' · ' + ar(nat.n) + ' years');", 1),
    # one day, 2 days; «2 hours, 15 min» (the parts are joined with ' و ' → ', ', which the code also splits on)
    ("""const UNIT = {
  day: {one:'يوم', two:'يومين', few:'أيام', many:'يوم', mid:'يومًا'},
  hour:{one:'ساعة', two:'ساعتين', few:'ساعات', many:'ساعة'},
  min: {one:'دقيقة', two:'دقيقتين', few:'دقائق', many:'دقيقة'},
  task:{one:'مهمة', two:'مهمتان', few:'مهام', many:'مهمة', mid:'مهمة'},
  point:{one:'نقطة', two:'نقطتان', few:'نقاط', many:'نقطة'},
  game:{one:'مباراة', two:'مباراتان', few:'مباريات', many:'مباراة'}
};
// the counted noun as Arabic says it: «يوم», «يومين», «٥ أيام», «١١ يومًا», «١٠٠ يوم», «١٠٥ أيام» (by the last two digits)
const unitOf = (n, u) => { const r = n % 100; return r >= 3 && r <= 10 ? u.few : r >= 11 && u.mid || u.many; };
function qty(n,u){
  if(n === 1) return u.one;
  if(n === 2) return u.two;
  return `${ar(n)} ${unitOf(n, u)}`;
}""", """const UNIT = {day: {one:'day', many:'days'}, hour: {one:'hour', many:'hours'}, min: {one:'min', many:'min'}, task: {one:'task', many:'tasks'}, point: {one:'point', many:'points'}, game: {one:'match', many:'matches'}};
const unitOf = (n, u) => n === 1 ? u.one : u.many;
const qty = (n, u) => `${ar(n)} ${unitOf(n, u)}`;""", 1),
    # «Maghrib adhan in 8 min», «Maghrib iqama in 12 min», «Maghrib adhan · Any button stops the adhan»
    ("return (n ? 'أذان ' + n : 'الأذان') + SEP", "return (n ? n + ' adhan' : 'Adhan') + SEP", 1),
    ("return 'أذان ' + prayerName(x) + ' بعد ' + untilAdhan(toAdhan);", "return prayerName(x) + ' adhan in ' + untilAdhan(toAdhan);", 1),
    ("return 'إقامة ' + prayerName(x) + ' بعد ' + humanRemaining(", "return prayerName(x) + ' iqama in ' + humanRemaining(", 1),
    ("'الإقامة بعد <b>'", "'Iqama in <b>'", 1),
    ("'بعد <b>'", "'in <b>'", 3),
    ("'قبل <b>' + humanRemaining(Math.max(60, Math.floor(ago) * 60)) + '</b>'", "'<b>' + humanRemaining(Math.max(60, Math.floor(ago) * 60)) + '</b> ago'", 1),
    ("ramadanDay:n => 'اليوم ' + ar(n) + ' من رمضان',", "ramadanDay:n => 'Ramadan day ' + ar(n),", 1),
    # team and people's names as the data has them, in English (no Arabic table, no transliteration, no Wikidata lookup)
    ("const teamAr = (s, id) => arName(s, 'team', id);", "const teamAr = (s, id) => String(s || '').trim();", 1),
    # 4.5 a name the data has in both: the English one first (the Arabic only when the data has no English)
    ("const clubNm = (a, en, id) => a || teamAr(en, id);", "const clubNm = (a, en, id) => teamAr(en, id) || a;", 1),
    ("const plNm = x => x.ar || x.en || '';", "const plNm = x => x.en || x.ar || '';", 1),
    ("const lgNm = (a, id, en) => a || leagueName({idLeague: id, strLeague: en});", "const lgNm = (a, id, en) => leagueName({idLeague: id, strLeague: en}) || a;", 1),
    ("function translit(en){\n", "function translit(en){ return String(en || ''); }\nfunction translitAr(en){\n", 1),
    ("'morocco':'المغرب'}", "'morocco':'Morocco'}", 1),
    # the games
    ("`<div class=\"sub\">النتيجة النهائية${SEP}${day}</div></div>`", "`<div class=\"sub\">Final${SEP}${day}</div></div>`", 1),
    ("`بعد ${shortRemaining(diff)}</div>", "`In ${shortRemaining(diff)}</div>", 1),
    ("`بدأت ${clk}` : `الدقيقة ${ar(m)}`", "`Since ${clk}` : `${ar(m)}'`", 1),
    ("${SEP}بدأ ${clk}`", "${SEP}started ${clk}`", 1),
    # «Saudi Arabian Grand Prix», short «Saudi Arabian GP»: the event's own name
    ("const gpName = gp ? 'جائزة ' + (GP_AR[place] || trl(gp[1].trim())) + ' الكبرى' : trl(name);",
     "const gpName = gp ? gp[1].replace(/\\bformula\\s*1\\b/i,'').replace(/\\b20\\d\\d\\b/,'').trim() + ' Grand Prix' : name;", 1),
    ("gpName.replace(/ الكبرى$/, '')", "gpName.replace(/ Grand Prix$/, ' GP')", 1),
    # the cards
    ("`الموسم ${ar(e.season)}` : `الموسم ${ar(e.season)}${SEP}ح ${ar(e.number)}`", "`Season ${ar(e.season)}` : `S${ar(e.season)} E${ar(e.number)}`", 1),
    ("`اليوم <b>${ar(day)}</b> من ${ar(total)}${SEP}", "`Day <b>${ar(day)}</b> of ${ar(total)}${SEP}", 1),
    ("m: `اليوم ${ar(y.day)} من ${ar(y.total)}`", "m: `Day ${ar(y.day)} of ${ar(y.total)}`", 1),
    ("\">بعد ${left}</span>`", "\">in ${left}</span>`", 1),
    ("`${prayerName(n)} بعد ${shortHM(", "`${prayerName(n)} in ${shortHM(", 1),
    # «Surah Aal-Imran · verse 145» (SURAH_EN, below)
    ("esc(v.surah) + SEP + 'الآية' + ' ' + ar(v.ayah)", "esc(surahEn(v.surah)) + SEP + 'verse ' + ar(v.ayah)", 2),
    ("return m < 1 ? 'الآن' : m < 60 ? 'قبل ' + ar(m) + ' د' : 'قبل ' + ar(Math.floor(m / 60)) + ' س';",
     "return m < 1 ? 'now' : m < 60 ? ar(m) + ' min ago' : ar(Math.floor(m / 60)) + ' h ago';", 1),
]


def en_css(html):
    """The style block laid out left to right: every left is a right and back (text-align, left:, margin-left, …), the gold rules fade
    the other way, and the prayer bar fills from the left; the Arabic content stays right to left. What only centres (left:50% with translateX(-50%)) stays, and so does the gap
    between the clock's digits (the clock is left to right in both). The clock's AM/PM goes after the digits, as English writes it."""
    a, b = html.index("<style>"), html.index("</style>")
    keep = ["left:50%", "i + i{margin-left:"]
    css = html[a:b]
    for k, w in enumerate(keep):
        css = css.replace(w, f"\0{k}\0")
    css = re.sub(r"\b(left|right)\b", lambda m: "right" if m.group(1) == "left" else "left", css)
    css = re.sub(r"(radial-gradient\([^,)]*? at )(\d+)(% \d+%)", lambda m: m.group(1) + str(100 - int(m.group(2))) + m.group(3), css)   # a radial gradient's centre goes with its side (the top veil's darkest corner sat on its inner edge in English: a seam at x = 44vw)
    css = css.replace("linear-gradient(90deg", "linear-gradient(270deg").replace("direction:rtl", "direction:ltr")
    for k, w in enumerate(keep):
        css = css.replace(f"\0{k}\0", w)
    css += "  .clock .ampm{order:1;margin-inline-end:0;margin-inline-start:.25em}\n"
    # the Arabic content keeps its own direction on the left-to-right page: the verse, hadith, dhikr and saying, their sources, the tafsir
    css += "  .week li.quote,.week li.src,.week li.tafsir,.week li.adf .s{direction:rtl}\n"
    return html[:a] + css + html[b:]


def english(template, table=None):
    """The template as the English page's source (still with the build tokens): EN_CODE, en_css, then every Arabic literal through the
    table. Raises when a piece of EN_CODE is not where it was, or a literal has no entry (tests/i18n_test.py says which)."""
    html = template
    for old, new, times in EN_CODE:
        if html.count(old) != times:
            raise SystemExit(f"src/build.py EN_CODE: found {html.count(old)} times, not {times}: {old[:80]!r}")
        html = html.replace(old, new)
    html = html.replace("const AR = [", "const HIJRI_EN = " + json.dumps(HIJRI_EN, separators=(",", ":")) + ";\nconst AR = [", 1)
    html = en_css(html)
    out, left = tr.translate(html, tr.load() if table is None else table)
    if left:
        raise SystemExit("i18n/en/page.tsv has no entry for: " + " | ".join(left[:10]))
    names = json.loads((ROOT / "android/launcher/src/main/assets/quran/surahs.json").read_text(encoding="utf-8"))["surahs"]
    return out.replace("const HIJRI_EN = ", "const SURAH_EN = " + json.dumps({x["name"]: x["en"] for x in names}, ensure_ascii=False, separators=(",", ":"))
                       + ";\nconst surahEn = s => { const n = String(s || '').replace(/\\u0640/g, '').replace(/^\\S+ /, ''); return SURAH_EN[n] ? 'Surah ' + SURAH_EN[n] : s; };\nconst HIJRI_EN = ", 1)


def us_short_en(clubs):
    """us_short for the English page: «Los Angeles Lakers» → «Lakers»."""
    out = {}
    for c in clubs:
        en = c.get("en", "").split()
        if c.get("sport") not in US_SPORTS or len(en) < 2:
            continue
        nick = 2 if " ".join(en[-2:]) in NICK_TWO_WORDS else 1
        out[c["en"]] = " ".join(en[-nick:])
    return out


def build_stamp():
    """UTC YYYYMMDDHHMMSS of the newest commit that touched the page's sources (else of HEAD, else now): the same for every build of one
    commit, never going back as commits are added. URTV_BUILD overrides it. The app compares these, so a page older than its own is never used."""
    import os, subprocess, time
    if os.environ.get("URTV_BUILD", "").isdigit():
        return os.environ["URTV_BUILD"]
    for args in (["--", "src", "assets"], []):
        try:
            t = subprocess.run(["git", "log", "-1", "--format=%ct"] + args, cwd=ROOT, capture_output=True, text=True, timeout=30).stdout.strip()
        except Exception:
            t = ""
        if t.isdigit():
            return time.strftime("%Y%m%d%H%M%S", time.gmtime(int(t)))
    return time.strftime("%Y%m%d%H%M%S", time.gmtime())


def fill(html, clubs, english_page):
    """The build tokens of the data, the same for both languages but the team tables: the English page shows the English names."""
    # 2 KB, so inlined in both pages
    html = html.replace("__F_MARKS__", data_uri(ROOT / "assets/fonts/NotoNaskhArabic-Marks.woff2", "font/woff2"))
    if english_page:
        html = html.replace("__TEAMS_AR__", "{}").replace("__TEAMS_BY_ID__", "{}").replace("__TEAMS_SHORT__", js_json(us_short_en(clubs)))
    else:
        teams = json.loads((ROOT / "assets/shared/teams-ar.json").read_text(encoding="utf-8"))
        html = html.replace("__TEAMS_AR__", js_json(teams))
        # by TheSportsDB id: "Al-Faisaly" and "Al Faisaly" are different clubs under one name key
        by_id = {c["id"]: c["ar"] for c in clubs if c.get("id") and c.get("ar")}
        html = html.replace("__TEAMS_BY_ID__", re.sub(r'"(\d+)":', r"\1:", js_json(by_id)))
        html = html.replace("__TEAMS_SHORT__", js_json(us_short(clubs)))
    # leagues of Formula 1, UFC, boxing and tennis, found by CI (.github/tools/team_ids.py); {} until a run delivers them
    html = html.replace("__EVENTS__", js_json(json.loads((ROOT / "assets/shared/events.json").read_text(encoding="utf-8"))))
    # «مباريات اليوم»'s marks: the rows only (the page shows a row while it is high, whole, verified and in season; broadcast_check.py)
    html = html.replace("__BROADCAST__", js_json(json.loads((ROOT / "assets/shared/broadcast.json").read_text(encoding="utf-8"))["rows"]))
    # __VERSES__, __HADITH__ and __QUOTES_FULL__: per page in main() (quotes_inline), the whole lists only in urtv.html
    html = html.replace("__ADHKAR__", js_json(adhkar_for_screen()))   # checked by CI
    html = html.replace("__DUA__", js_json(dua_after_adhan())).replace("__SOUNDS__", js_json(sounds()))
    html = html.replace("__WISDOM__", js_json(json.loads((ROOT / "assets/shared/wisdom.json").read_text(encoding="utf-8"))))
    return html


def dua_after_adhan():
    """«دعاء الوسيلة»: the dua itself, cut out of the app's own hadith (al-Bukhari 614) from its first word to its last, harakat and all: never typed"""
    h = next(h for h in json.loads((ROOT / "assets/shared/hadith.json").read_text(encoding="utf-8"))
             if h.get("found") and h["full"]["book"] == "صحيح البخاري" and h["full"]["number"] == 614)
    text = h["full"]["text"]
    bare = re.sub("[\u064b-\u0652\u0670]", "", text)
    if bare.count("النداء اللهم رب") != 1 or bare.count("الذي وعدته،") != 1:
        raise SystemExit("src/build.py: al-Bukhari 614 is not the text the dua is cut from")
    # the same places in the text with its harakat: the n-th letter of the one is the n-th letter of the other
    at = [i for i, c in enumerate(text) if not re.match("[\u064b-\u0652\u0670]", c)]
    start, end = bare.index("النداء اللهم رب") + len("النداء "), bare.index("الذي وعدته،") + len("الذي وعدته")
    return {"text": text[at[start]:at[end]], "number": 614}


def sounds():
    """assets/recordings/<name>.mp3, the recordings we may use (docs/SOUNDS.md, «Recordings»): none, and no sound button shows"""
    return {f.stem: "file:///android_asset/recordings/" + f.name for f in sorted((ROOT / "assets/recordings").glob("*.mp3"))}


QUOTES_STARTER = 20   # verses and hadith each kept in tv.html for when dist/quotes.json cannot be read (template.html quotes())


def quotes_file():
    """dist/quotes.json: the verse and hadith lists the pages read beside them (4.5: 397 KB out of tv.html), the same for both languages"""
    return {"verses": verses_for_screen(), "hadith": hadith_for_screen()}


def starter(items, size):
    """the shortest few, in the list's own order (any card can take one): the page's lists until quotes.json is read"""
    keep = set(sorted(range(len(items)), key=lambda i: (size(items[i]), i))[:QUOTES_STARTER])
    return [x for i, x in enumerate(items) if i in keep]


def quotes_inline(html, whole):
    """the page's own lists: whole (urtv.html, stand-alone) or the starter, with dist/quotes.json read when a verse or hadith is drawn"""
    q = quotes_file()
    if not whole:
        q = {"verses": starter(q["verses"], lambda v: len(v["text"])), "hadith": starter(q["hadith"], lambda h: sum(len(t) for _, t in h["parts"]))}
    return (html.replace("__VERSES__", js_json(q["verses"])).replace("__HADITH__", js_json(q["hadith"]))
            .replace("__QUOTES_FULL__", "true" if whole else "false"))


def strip_css_comments(html):
    """The pages' <style> blocks without their /* comments */ and their lines' indentation (about 11 KB of the 740 KB budget; the template keeps them for the people who read it)"""
    return re.sub(r"(<style[^>]*>)(.*?)(</style>)", lambda m: m.group(1) + re.sub(r"\s*\n\s*(\}?)", r"\n\1", re.sub(r"/\*.*?\*/", "", m.group(2), flags=re.S)).replace(";}", "}").replace("}\n", "}") + m.group(3), html, flags=re.S)


REGEX_AFTER = set("(,=:[!&|?{};+-*%<>~^")
REGEX_WORDS = ("return", "typeof", "case", "in", "of", "delete", "void", "new", "throw", "else", "do", "yield", "await")


def strip_js_comments(js):
    """A script without its // and /* */ comments (about 50 KB of the page: the template keeps them for the people who read it). Strings,
    template literals (and the code in their ${...}) and regex literals are read past, never cut. A comment alone on its line goes with its
    line; one after code goes with the spaces before it, and its line break stays (so no two statements are joined).
    The indentation and the empty lines go too. tests/js_strip_test.mjs
    parses the script before and after with acorn and checks the two trees are the same, so nothing the page does changes."""
    out, i, n = [], 0, len(js)
    stack, depth, last, word = [], 0, "", ""   # stack: the brace depth of each open ${; last: the last code character; word: the last identifier
    def template(i):   # js[i] is inside a template's text: up to its end (`) or a ${
        start = i
        while i < n:
            if js[i] == "\\":
                i += 2
            elif js[i] == "`":
                out.append(js[start:i + 1]); return i + 1, False
            elif js.startswith("${", i):
                out.append(js[start:i + 2]); return i + 2, True
            else:
                i += 1
        out.append(js[start:]); return n, False
    while i < n:
        c = js[i]
        if js.startswith("//", i) or js.startswith("/*", i):
            end = (js.find("\n", i) if js.startswith("//", i) else js.find("*/", i + 2) + 2)
            if end < (0 if js.startswith("//", i) else 2): end = n
            line_start = js.rfind("\n", 0, i) + 1
            before = js[line_start:i]
            if not before.strip() and js.startswith("//", i):   # alone on its line: the line goes
                while out and out[-1] and out[-1][-1] in " \t":
                    out[-1] = out[-1].rstrip(" \t")
                    if out[-1]: break
                    out.pop()
                i = end + 1 if end < n else n
                continue
            while out and out[-1] and out[-1][-1] in " \t":
                out[-1] = out[-1].rstrip(" \t")
                if out[-1]: break
                out.pop()
            if js.startswith("/*", i) and "\n" not in js[i:end]: out.append(" ")   # a /* */ between tokens keeps them apart
            elif js.startswith("/*", i): out.append("\n")
            i = end
            continue
        if c in "'\"":
            j = i + 1
            while j < n and js[j] != c and js[j] != "\n":
                j += 2 if js[j] == "\\" else 1
            out.append(js[i:j + 1]); i = j + 1; last = "a"; word = ""
            continue
        if c == "`":
            out.append("`")
            i, inside = template(i + 1)
            if inside: stack.append(depth); depth = 0
            last = "a"; word = ""
            continue
        if c == "/" and (last == "" or last in REGEX_AFTER or word in REGEX_WORDS):
            j, cls = i + 1, False
            while j < n and js[j] != "\n" and (cls or js[j] != "/"):
                if js[j] == "\\": j += 1
                elif js[j] == "[": cls = True
                elif js[j] == "]": cls = False
                j += 1
            j += 1
            while j < n and (js[j].isalpha()): j += 1   # the flags
            out.append(js[i:j]); i = j; last = "a"; word = ""
            continue
        if c == "{":
            depth += 1
        elif c == "}":
            if depth == 0 and stack:   # the end of a ${...}: back into the template's text
                depth = stack.pop()
                out.append("}")
                i, inside = template(i + 1)
                if inside: stack.append(depth); depth = 0
                last = "a"; word = ""
                continue
            depth -= 1
        if c.isalnum() or c in "_$":
            j = i
            while j < n and (js[j].isalnum() or js[j] in "_$"): j += 1
            word = js[i:j]; out.append(word); i = j; last = "a"
            continue
        if c in " \t\n" and "".join(out[-1:])[-1:] == "\n":   # the indentation and the empty lines (about 12 KB): out here, never inside a string or a template
            i += 1
            continue
        if c == " ":   # beside punctuation it says nothing; between two words, or + + and - -, it does
            p, q = "".join(out[-1:])[-1:], js[i + 1:i + 2]
            if q == " " or q == "\n" or js.startswith("//", i + 1) or not (p.isalnum() or p in "_$") and p not in "+-/" or not (q.isalnum() or q in "_$") and q not in "+-/.":
                i += 1
                continue
        if not c.isspace():
            last = c; word = ""
        out.append(c); i += 1
    return "".join(out)


def sports_js(stamp, english_page, part="sports"):
    """4.4 dist/sports.js (and sports-en.js through the table): the sports cards' and the kick-off alert's code, read by the page only when
    it needs them; it carries the page's build stamp, and the page runs only the one of its own build. 4.5: part="iftar" the same for src/iftar.js (Ramadan's countdown), part="eid" for src/eid.js (the Eid's greeting), part="school" for src/school.js (the school morning)"""
    import os
    js = (ROOT / f"src/{part}.js").read_text(encoding="utf-8").replace("__BUILD__", stamp)
    if english_page:
        js, left = tr.translate(js, tr.load())
        if left:
            raise SystemExit("i18n/en/page.tsv has no entry for (src/" + part + ".js): " + " | ".join(left[:10]))
    js = js.replace("__TAKBEER__", js_json(json.loads((ROOT / "assets/shared/takbeer.json").read_text(encoding="utf-8"))["text"].replace("، ", "،\n")))   # after the table: its words are the same in every language
    return js if os.environ.get("URTV_JS_COMMENTS") == "keep" else strip_js_comments(js)


def strip_page_js(html):
    """strip_js_comments on each inline <script> of a page"""
    return re.sub(r"(<script>)(.*?)(</script>)", lambda m: m.group(1) + strip_js_comments(m.group(2)) + m.group(3), html, flags=re.S)


def main():
    stamp = build_stamp()
    template = (ROOT / "src/template.html").read_text(encoding="utf-8").replace("__BUILD__", stamp)
    clubs = json.loads((ROOT / "assets/shared/teams.json").read_text(encoding="utf-8"))
    html = fill(template, clubs, False)
    html_en = fill(english(template), clubs, True)

    bg_dir = ROOT / "assets/backgrounds"
    bgs = json.loads((bg_dir / "backgrounds.json").read_text(encoding="utf-8"))
    for name, inline, src in (("urtv.html", True, html), ("tv.html", False, html), ("tv-en.html", False, html_en)):
        page = quotes_inline(src, inline)
        for token, font in FONTS.items():
            path = ROOT / "assets/fonts" / font
            if inline and not path.is_file():   # Thmanyah comes from the private urtv-fonts repo (CI, or a copy you have):
                page = page.replace(token, "data:,")   # without it this page falls back to the system's Arabic font
            else:
                page = page.replace(token, data_uri(path, "font/woff2") if inline else REPO + "assets/fonts/" + font)
        entries = []
        for bg in bgs:
            u = data_uri(bg_dir / bg["file"], "image/jpeg") if inline else REPO + "assets/backgrounds/" + bg["file"]
            where = f', p:{js_json(bg["place"])}, pe:{js_json(bg["place_en"])}' if bg.get("place") else ""   # 4.5: its place, only when its own page says it (photos/index.json has the same)
            entries.append(f'  {{u:"{u}", c:{js_json(bg["credit"])}, d:{bg["brightness"]}{where}}}')
        nights = [f'  {{u:"{REPO}assets/night/{n["file"]}", c:{js_json(n["credit"])}, d:{n.get("page", 1)}}}'   # «صور ليلية», "page": how much of its light the screensaver keeps, so its words read at 4.5 to 1 over the brightest part: never inline (the one-file page has no such setting)
                  for n in json.loads((ROOT / "assets/night/night.json").read_text(encoding="utf-8"))]
        page = page.replace("__NIGHT_SET__", ",\n".join(nights))
        out = Path(os.environ.get("URTV_DIST") or ROOT / "dist") / name   # URTV_DIST, URTV_JS_COMMENTS=keep: tests/js_strip_test.mjs's copy with the comments
        out.parent.mkdir(exist_ok=True)
        keep = os.environ.get("URTV_JS_COMMENTS") == "keep"
        out.write_text((lambda h: h if keep else strip_page_js(h))(strip_css_comments(page.replace("__BG_SET__", ",\n".join(entries)))), encoding="utf-8")
        print(f"wrote {out.relative_to(ROOT) if out.is_relative_to(ROOT) else out} ({out.stat().st_size / 1e6:.1f} MB)")
    for name, js in (("sports.js", sports_js(stamp, False)), ("sports-en.js", sports_js(stamp, True)), ("eid.js", sports_js(stamp, False, "eid")), ("eid-en.js", sports_js(stamp, True, "eid")),
                     ("iftar.js", sports_js(stamp, False, "iftar")), ("iftar-en.js", sports_js(stamp, True, "iftar")), ("school.js", sports_js(stamp, False, "school")), ("school-en.js", sports_js(stamp, True, "school"))):
        out = Path(os.environ.get("URTV_DIST") or ROOT / "dist") / name
        out.write_text(js, encoding="utf-8")
        print(f"wrote {out.relative_to(ROOT) if out.is_relative_to(ROOT) else out} ({out.stat().st_size / 1e3:.1f} KB)")
    quotes = Path(os.environ.get("URTV_DIST") or ROOT / "dist") / "quotes.json"
    quotes.write_text(json.dumps(quotes_file(), ensure_ascii=False, separators=(",", ":")) + "\n", encoding="utf-8")
    print(f"wrote {quotes.relative_to(ROOT) if quotes.is_relative_to(ROOT) else quotes} ({quotes.stat().st_size / 1e3:.1f} KB)")
    dua = Path(os.environ.get("URTV_DIST") or ROOT / "dist") / "dua.json"   # the same words for the home's own card (DuaAfter.java)
    dua.write_text(json.dumps(dua_after_adhan(), ensure_ascii=False, separators=(",", ":")) + "\n", encoding="utf-8")
    print(f"wrote {dua.relative_to(ROOT) if dua.is_relative_to(ROOT) else dua} ({dua.stat().st_size} bytes)")
    tafsir = Path(os.environ.get("URTV_DIST") or ROOT / "dist") / "tafsir.json"
    tafsir.write_text(json.dumps(tafsir_file(), ensure_ascii=False, separators=(",", ":"), sort_keys=True) + "\n", encoding="utf-8")
    print(f"wrote {tafsir.relative_to(ROOT) if tafsir.is_relative_to(ROOT) else tafsir} ({tafsir.stat().st_size / 1e6:.2f} MB)")

if __name__ == "__main__":
    main()
