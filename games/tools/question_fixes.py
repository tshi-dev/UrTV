"""Small bilingual corrections shared by the quiz source and its live build."""
import re

NAURU = "https://unfccc.int/sites/default/files/resource/Final_Nauru_SNC_Report_revised.pdf#page=28"
NIGER = "https://www.scpynl.org/documents/niger-charte-refondation-2025.pdf#page=3"
KYRGYZ = "https://constsot.kg/wp-content/uploads/2022/06/constitution-of-the-kyrgyz-republic.pdf#page=4"
INDONESIA = "https://www.britannica.com/place/Indonesia"
CONGO = "https://www.britannica.com/place/Republic-of-the-Congo"
MALTA = "https://www.britannica.com/place/Valletta"

QUESTIONS = {
    "geo-cap-Q697": ("في أي مقاطعة تقع مكاتب حكومة ناورو؟", "In which district are Nauru's government offices?", NAURU),
    "geo-rev-Q697": ("مقاطعة يارين التي تضم مكاتب الحكومة تقع في أي دولة؟", "Which country has its government offices in Yaren District?", NAURU),
    "geo-lang-Q1032": ("ما اللغة الوطنية للنيجر وفق ميثاق ٢٠٢٥؟", "What is Niger's national language under its 2025 charter?", NIGER),
    "geo-lang-Q813": ("ما لغة الدولة في قرغيزستان؟", "What is the state language of Kyrgyzstan?", KYRGYZ),
    "geo-cont-Q252": ("في أي قارة يقع معظم إندونيسيا؟", "On which continent is most of Indonesia located?", INDONESIA),
    "mt-unit-adb3a1": ("كم أسبوعًا كاملًا في السنة الميلادية العادية؟", "How many whole weeks are in a common Gregorian year?", "computed:365//7"),
}

COUNTRIES = "المغرب|السودان|جنوب السودان|الصومال|السنغال|النيجر|الرأس الأخضر"
CONGO_NAMES = {"DR Congo": "جمهورية الكونغو الديمقراطية", "Republic of the Congo": "جمهورية الكونغو"}   # two countries: by the English name, never by the Arabic one
GLOSS = {"نمر": "tiger", "ظبي": "antelope", "صرصور": "cockroach", "نقانق": "sausages"}


def fix_quiz_item(item):
    key = item["id"]
    q = item["question"]
    if key in QUESTIONS:
        q["ar"], q["en"], source = QUESTIONS[key]
        item["source"] = [source]
    if key == "geo-lang-Q1032":
        item["answer"] = {"ar": "الهوسا", "en": "Hausa"}
    if key == "hi-giza":
        q["ar"] = q["ar"].replace("تقع الهرم", "يقع الهرم")
    if key == "sg-oryx":
        q["ar"] = q["ar"].replace("ذو القرنين", "ذي القرنين")
    q["ar"] = re.sub(rf"تقع ({COUNTRIES})(؟|$)", r"يقع \1\2", q["ar"])
    q["en"] = re.sub(r"\b(of|is) Gambia\?", r"\1 The Gambia?", q["en"])
    if key.startswith("an-class-"):
        match = re.fullmatch(r"إلى أي مجموعة ينتمي حيوان (.+)؟", q["ar"])
        if match:
            name = match[1]
            name = name if name.startswith("ال") or name == "وحيد القرن" else "ال" + name
            verb = "تنتمي" if name in {"السمكة", "الزرافة"} else "ينتمي"
            q["ar"] = f"إلى أي مجموعة من الحيوانات {verb} {name}؟"
    if q["en"].startswith("Valletta is the capital"):
        q["ar"] = q["ar"].replace("البلد", "فاليتا")
    if key.endswith(("-Q971", "-Q974")):
        country = "جمهورية الكونغو" if key.endswith("-Q971") else "جمهورية الكونغو الديمقراطية"
        q["ar"] = re.sub(r"(?:جمهورية )?الكونغو(?: الديمقراطية)?", country, q["ar"])
        q["en"] = re.sub(r"(?<!the )Republic of the Congo", "the Republic of the Congo", q["en"])
    for pair in [item["answer"], *item["wrong"]]:
        if key.startswith("qu-") and pair["en"] == "Valletta":
            pair.update(ar="البلد", en="Al-Balad")   # surah 90: the word swap meant for Malta's capital had changed it (R-1212)
        elif pair["en"] == "Valletta":
            pair["ar"] = "فاليتا"
        if pair["en"] in CONGO_NAMES:
            pair["ar"] = CONGO_NAMES[pair["en"]]
        if key == "mt-unit-adb3a1" and pair["en"] == "51":
            pair.update(ar="٧٢", en="72")
        if pair["ar"] in GLOSS:
            pair["en"] = GLOSS[pair["ar"]]
    return item


def congo(text):
    """the two Congos by their whole names in a sentence of the missing word or true and false"""
    ar = re.sub(r"(?:جمهورية )?الكونغو(?= )", "جمهورية الكونغو", text["ar"])
    en = re.sub(r"(?<!the )Republic of the Congo", "the Republic of the Congo", text["en"])
    text.update(ar=ar, en=en)


def fix_truefalse_item(item):
    q = item["question"]
    congo(q)
    if "Valletta" in q["en"]:
        q["ar"] = q["ar"].replace("البلد", "فاليتا")
        q["en"] = q["en"].replace("of United States", "of the United States")
    return item
