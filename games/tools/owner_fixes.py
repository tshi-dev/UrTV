"""The owner's decisions of 2026-11-27 (content review, docs/research/content-review/SUMMARY.md on work/44-content-review),
applied to the built data so a rebuild cannot undo them. build_all.py calls it last; games/check.py fails if one is missing.
   python3 -I games/tools/owner_fixes.py [GAMES_DIR]      apply in place (idempotent)
Every changed fact carries its source here."""
import json, os, re, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))   # so python3 -I finds question_fixes
import clear_options
from question_fixes import congo, fix_quiz_item, fix_truefalse_item

# 4. No Palestine and no Israel in any game or quiz (the owner); games/check.py BANNED holds every spelling.
# 5. The quiz: items whose answer is not settled are removed ...
REMOVE_QUIZ = {
    "geo-cap-Q983", "geo-rev-Q983",   # Equatorial Guinea: the capital is moving from Malabo to Ciudad de la Paz
    "geo-cap-Q697", "geo-rev-Q697",   # Nauru has no official capital (en.wikipedia.org/wiki/Yaren_District)
    "geo-cap-Q252",                   # Indonesia: Jakarta and Nusantara both listed (wikidata Q252 P36)
    "geo-lang-Q115",                  # Ethiopia: five federal working languages since 2020 (en.wikipedia.org/wiki/Languages_of_Ethiopia)
    "geo-lang-Q1032",                 # Niger: Hausa national, French working language since 2025 (en.wikipedia.org/wiki/Languages_of_Niger)
    "an-class-Q152",                  # «حيوان سمكة» -> «أسماك»: the answer is in the question
}
REMOVE_TRUEFALSE = {"geo-tf-Q983", "geo-tf-Q697", "geo-tf-Q252"}   # the same three capitals
# ... a wrong option that is also right is replaced ...
OPTION = {
    "hv-dhuhr": ("الجمعة", ("الوتر", "Witr")),   # Jumu'ah is also prayed between Fajr and Asr (en.wikipedia.org/wiki/Friday_prayer)
    "geo-cont-Q29": ("أفريقيا", ("أوقيانوسيا", "Oceania")),   # Spain: Ceuta, Melilla, Canaries (wikidata Q29 P30)
    "geo-cont-Q142": ("أفريقيا", ("أمريكا الجنوبية", "South America")),   # France: Réunion, Mayotte (wikidata Q142 P30; French Guiana is South America too)
    "geo-cont-Q38": ("أفريقيا", ("أوقيانوسيا", "Oceania")),   # Italy: Lampedusa (wikidata Q38 P30)
    "geo-cont-Q804": ("أمريكا الجنوبية", ("أفريقيا", "Africa")),   # Panama (wikidata Q804 P30)
    "qu-next-55": ("الرحمن", ("الملك", "Al-Mulk")),   # the surah named in the question is not an option
}
# ... wrong labels, outdated names and wording, everywhere they appear (answers, options, questions, samples)
LABEL = {
    "البلد": ("فاليتا", "Valletta"),   # only in the capitals (label()): elsewhere it is surah 90. Malta's capital (ar.wikipedia.org/wiki/فاليتا)
    "بوليفار السيادي": ("بوليفار فنزويلي", "Venezuelan bolívar"),   # redenominated 2021; the name stays true (en.wikipedia.org/wiki/Venezuelan_bolívar)
    "لاو": ("اللاوية", None), "لبلانة": ("ليوبليانا", None), "إسكوبية": ("سكوبيه", None),
    "لو ملداوي": ("ليو مولدوفي", None), "تنك قزاقستاني": ("تينغ كازاخستاني", None), "كوردبا نيكاراغوا": ("كوردوبا نيكاراغوي", None),
    "جوردة هايتية": ("غورد هايتي", None), "بوتسوانا بولا": ("بولا بوتسواني", None), "بانجا تونجي": ("بانغا تونغي", None),
    "مثقال موزنبيقي": ("مثقال موزمبيقي", None), "مونت بلانك": ("مون بلان", None),
}
QUESTION = {
    "hi-giza": ("في أي دولة تقع الهرم الأكبر في الجيزة؟", "في أي دولة يقع الهرم الأكبر في الجيزة؟"),
    "sg-oryx": ("ذو القرنين", "ذي القرنين"),
    "sg-camel-hump": (" (الهجين)", ""),
    "geo-lang-Q819": None,   # answer «لاو» -> «اللاوية», below
}
ANSWER = {"geo-lang-Q819": ("اللاوية", None)}
KHWARIZMI = {"question": {"ar": "من ألّف في بغداد كتاب المختصر في حساب الجبر والمقابلة؟",
                          "en": "Who wrote the book on algebra, Al-Jabr, in Baghdad around the year 820?"},
             "source": ["https://en.wikipedia.org/wiki/Al-Jabr"], "evidence": ["written in Baghdad around 820 by Persian mathematician Al-Khwarizmi"]}
EN = {"How many sides does a octagon have?": "How many sides does an octagon have?"}

# the family games
KHANAT = {("م", "country", "ألمانيا"): ("مالي", "Mali"), ("و", "object", "ألوان"): ("وعاء", "bowl"),
          ("ن", "saudi_city", "نيوم"): ("النماص", "Al-Namas")}
ODD_ONE_OUT = {"family": {"صديق", "جار", "ضيف", "معلم", "عريس", "عروس"}, "clothes": {"نظارة", "ساعة", "كم"},
               "farm": {"قطة", "كلب", "حمامة"}, "dishes": {"برياني"}}
ODD_ONE_ADD = {   # so each topic keeps its 20 words (games/check_words.py)
    "family": [("حفيدة", "granddaughter", 2), ("زوج", "husband", 2), ("زوجة", "wife", 2), ("ابن الخال", "cousin (maternal)", 3),
               ("بنت العم", "cousin (paternal)", 3)],
    "farm": [("جاموس", "buffalo", 3), ("تيس", "billy goat", 3)]}
CHARADE_GROUPS = dict.fromkeys(("حرباء", "سحلية", "ضب", "فأر", "ضفدع"), "wild")
ODD_ONE_REPLACE = {
    'sea': {'تمساح': ('لخمة', 'stingray'), 'ضفدع': ('إسفنج بحري', 'sea sponge')},
    'insects': {'حرباء': ('عثة', 'moth'), 'سحلية': ('نمل أبيض', 'termite'), 'فأر': ('برغوث', 'flea'), 'ضب': ('قملة', 'louse')},
    'weather': {'مظلة': ('مطر', 'rain'), 'معطف': ('ثلج', 'snow'), 'مكيف': ('صقيع', 'frost'), 'جمر': ('برق', 'lightning')},
    'school': {'مدرسة': ('آلة حاسبة', 'calculator'), 'مكتبة': ('قلم تلوين', 'coloured pencil')},
    'toys': {'مصاصة': ('يويو', 'yo-yo'), 'خيمة': ('دوامة', 'spinning top')},
    'saudi_cities': {'نيوم': ('القطيف', 'Qatif')},
}
GLOSS = {"نمر": "tiger", "ظبي": "antelope", "بلبل": "bulbul", "نسر": "vulture", "نقانق": "sausages", "صرصور": "cockroach", "برج المملكة": "Kingdom Centre"}
WORD5_DROP = {"مشرحة", "مشيمة", "طاغية", "إهانة", "أمركة", "مسكون", "تخدير"}
WORD5_HARD = {"زغاية", "ساجور", "تناضح", "كناشة", "مشاية", "ملحون", "مرسين", "مقروض"}
SAYING = {"اسأل مجرب ولا تسأل": ("طبيبا", "حكيما")}


def label(i, ar):
    """the corrected name, or None; «البلد» is Malta's capital only in a question of the capitals, in the others it is a surah"""
    return None if ar == "البلد" and not i.startswith(("geo-", "mw-geo-")) else LABEL.get(ar)


def elem(name):
    return name if name.startswith("ال") or " " in name else "ال" + name


def fix_quiz(items):
    out = []
    for it in items:
        i = it["id"]
        if i in REMOVE_QUIZ:
            continue
        for fld in ("answer",):
            v = label(i, it[fld]["ar"])
            if v:
                it[fld]["ar"] = v[0]
                it[fld]["en"] = v[1] or it[fld]["en"]
        for w in it["wrong"]:
            v = label(i, w["ar"])
            if v:
                w["ar"], w["en"] = v[0], v[1] or w["en"]
        for old, new in LABEL.items():
            if label(i, old) and it["question"]["ar"].startswith(old + " "):
                it["question"]["ar"] = new[0] + it["question"]["ar"][len(old):]
                if new[1]:
                    it["question"]["en"] = it["question"]["en"].replace(it["question"]["en"].split(" is the capital")[0], new[1], 1)
        if i in OPTION:
            old, (ar, en) = OPTION[i]
            for w in it["wrong"]:
                if w["ar"] == old:
                    w["ar"], w["en"] = ar, en
        if QUESTION.get(i):
            a, b = QUESTION[i]
            it["question"]["ar"] = it["question"]["ar"].replace(a, b)
        if i in ANSWER:
            it["answer"]["ar"] = ANSWER[i][0]
        if i == "hv-khwarizmi":
            it.update(json.loads(json.dumps(KHWARIZMI)))
        if it["question"]["en"] in EN:
            it["question"]["en"] = EN[it["question"]["en"]]
        if i.startswith("el-sym-"):
            name = it["question"]["ar"].split("لعنصر ", 1)[1].rstrip("؟")
            it["question"]["ar"] = it["question"]["ar"].replace("لعنصر " + name, "لعنصر " + elem(name))
        if i.startswith(("el-bysym-", "el-name-")):
            it["answer"]["ar"] = elem(it["answer"]["ar"])
            for w in it["wrong"]:
                w["ar"] = elem(w["ar"])
        out.append(fix_quiz_item(it))
    return out


def letter(answer, english):
    """the letter an answer is asked under, as the app counts it (HiveBank.starts): «ال» is skipped, the أل of ألمانيا is not"""
    if english:
        return next((c.upper() for c in answer if c.isalpha()), "")
    s = re.sub("[\u064b-\u065f\u0670\u0640\u06d6-\u06ed]", "", answer.strip())
    if s.startswith("ال") and len(s) > 3:
        s = s[2:]
    return re.sub("[أإآٱ]", "ا", s[:1]).replace("ة", "ه").replace("ى", "ي")


def refile(hive, answers):
    """an answer that was corrected goes to its own letter, the rows of rows_hive.py are in, and the counts are true"""
    for key, cover, english in (("index", "coverage", False), ("en_index", "en_coverage", True)):
        ix, lang = hive[key], "en" if english else "ar"
        names = [i for v in ix.values() for i in v]
        names += [i for i in answers if i.startswith("hv-") and i not in set(names)]
        for i in names:
            right = letter(answers[i][lang], english)
            if i in ix.get(right, []):
                continue
            for v in ix.values():
                if i in v:
                    v.remove(i)
            ix.setdefault(right, []).append(i)
        for L in [L for L in ix if L not in ("ABCDEFGHIJKLMNOPQRSTUVWXYZ" if english else hive["letters"])]:   # the app refuses the whole file for one letter it does not know
            del ix[L]
        hive[cover] = {L: len(v) for L, v in ix.items()}
    hive["short_letters"] = [L for L in hive["letters"] if len(hive["index"][L]) < 12]


def load(p):
    return json.load(open(p, encoding="utf-8"))


def save(p, d, indent=0):
    """indent 0 as the builders write; a final newline only where the file had one"""
    nl = open(p, encoding="utf-8").read().endswith("\n")
    with open(p, "w", encoding="utf-8") as f:
        json.dump(d, f, ensure_ascii=False, indent=0)
        if nl:
            f.write("\n")


def apply(g):
    p = os.path.join(g, "data", "quiz.json")
    quiz = clear_options.fix(fix_quiz(load(p)))
    save(p, quiz, 0)
    p = os.path.join(g, "data", "truefalse.json")
    save(p, [clear_options.spell(fix_truefalse_item(item)) for item in load(p) if item["id"] not in REMOVE_TRUEFALSE])
    ids = {x["id"] for x in quiz}
    p = os.path.join(g, "letter-hive", "index.json")
    hive = load(p)
    for key in ("index", "en_index"):
        hive[key] = {L: [i for i in v if i in ids] for L, v in hive[key].items()}
    refile(hive, {x["id"]: x["answer"] for x in quiz})
    save(p, hive, 1)
    p = os.path.join(g, "khanat", "letters.json")
    kh = load(p)
    for (L, box, old), (ar, en) in KHANAT.items():
        for s in kh["samples"].get(L, {}).get(box, []):
            if s["ar"] == old:
                s["ar"], s["en"] = ar, en
    for boxes in kh["samples"].values():
        for samples in boxes.values():
            for sample in samples:
                if sample["ar"] in ("نمر", "ظبي", "صرصور", "نقانق"):
                    sample["en"] = GLOSS[sample["ar"]]
    save(p, kh, 1)
    p = os.path.join(g, "odd-one", "topics.json")
    oo = load(p)
    for t in oo["topics"]:
        t["words"] = [w for w in t["words"] if w["ar"] not in ODD_ONE_OUT.get(t["id"], set())]
        have = {w["ar"] for w in t["words"]}
        t["words"] += [{"ar": ar, "en": en, "difficulty": d, "source": "curated"} for ar, en, d in ODD_ONE_ADD.get(t["id"], []) if ar not in have]
        for w in t["words"]:
            replacement = ODD_ONE_REPLACE.get(t["id"], {}).get(w["ar"])
            if replacement:
                w["ar"], w["en"] = replacement
            w["en"] = GLOSS.get(w["ar"], w["en"])
    save(p, oo, 1)
    p = os.path.join(g, "charades", "words.json")
    ch = load(p)
    for w in ch:
        w["category"] = CHARADE_GROUPS.get(w["ar"], w["category"])
        w["en"] = GLOSS.get(w["ar"], w["en"])
    save(p, ch, 1)
    p = os.path.join(g, "word5", "answers.json")
    w5 = [w for w in load(p) if w["display"] not in WORD5_DROP]
    for w in w5:
        if w["display"] in WORD5_HARD:
            w["difficulty"] = 3
        w["en"] = GLOSS.get(w["display"], w["en"])
    save(p, w5, 1)
    p = os.path.join(g, "missing-word", "items.json")
    mw = load(p)
    for x in mw:
        for start, (old, new) in SAYING.items():
            if x["text"]["ar"].startswith(start) and x["answer"]["ar"] == old:
                x["answer"]["ar"] = new
        congo(x["text"])
        v = label(x["id"], x["answer"]["ar"])
        if v:
            x["answer"]["ar"] = v[0]
        m = re.match("(الرمز الكيميائي لعنصر )(.+?)( هو ___)$", x["text"]["ar"])
        if m:
            x["text"]["ar"] = m.group(1) + elem(m.group(2)) + m.group(3)
    mw = [clear_options.spell(x) for x in mw if x["id"][3:] not in REMOVE_QUIZ]
    save(p, mw, 1)


def missing(g):
    """What check.py fails on: a decision that is not in the data."""
    quiz = {x["id"]: x for x in load(os.path.join(g, "data", "quiz.json"))}
    out = [i for i in REMOVE_QUIZ if i in quiz]
    out += [i for i, (old, _) in OPTION.items() if i in quiz and any(w["ar"] == old for w in quiz[i]["wrong"])]
    out += [f"label {k}" for x in quiz.values() for k in LABEL
            if label(x["id"], k) and k in (x["answer"]["ar"], *(w["ar"] for w in x["wrong"]))]
    out += [f"surah named as a capital {i}" for i, x in quiz.items() if i.startswith("qu-") and "Valletta" in (x["answer"]["en"], *(w["en"] for w in x["wrong"]))]
    hive = load(os.path.join(g, "letter-hive", "index.json"))
    out += [f"letter {L} {i}" for key, lang in (("index", "ar"), ("en_index", "en")) for L, v in hive[key].items() for i in v if i in quiz and letter(quiz[i]["answer"][lang], lang == "en") != L]
    kh = load(os.path.join(g, "khanat", "letters.json"))["samples"]
    out += [f"khanat {o}" for (L, b, o) in KHANAT if any(s["ar"] == o for s in kh.get(L, {}).get(b, []))]
    oo = {t["id"]: t for t in load(os.path.join(g, "odd-one", "topics.json"))["topics"]}
    out += [f"odd-one {t}" for t, ws in ODD_ONE_OUT.items() if t in oo and any(w["ar"] in ws for w in oo[t]["words"])]
    out += [f"word5 {w['display']}" for w in load(os.path.join(g, "word5", "answers.json")) if w["display"] in WORD5_DROP]
    return out


if __name__ == "__main__":
    root = sys.argv[1] if len(sys.argv) > 1 else os.path.join(os.path.dirname(__file__), "..")
    apply(root)
    print("owner fixes applied; left:", missing(root))
