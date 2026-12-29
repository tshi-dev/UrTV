"""The check of 30 December 2026, question by question (the owner's yes the same day): no option that gives the answer away, no second right option, one spelling of a name everywhere.
owner_fixes.apply() runs it last, so a rebuild keeps it. Running it again changes nothing."""
import hashlib
import re

# these gave the answer in the question itself, and no options repair that
DROP = {"geo-rev-Q1007", "geo-rev-Q1039", "geo-cap-Q262", "geo-cur-Q889"}

# one spelling, in questions, answers and options (not inside a longer word)
SPELL = {
    "مونتفيدو": "مونتيفيديو", "لتوانيا": "ليتوانيا", "اللتوانية": "الليتوانية", "القرغيزية": "القيرغيزية", "إرتريا": "إريتريا", "انجمينا": "إنجمينا", "أنتانانريفو": "أنتاناناريفو",
    "غرنادة": "غرينادا", "المغنسيوم": "المغنيسيوم", "فكتوريا": "فيكتوريا", "مكسيكو": "مدينة مكسيكو", "قرغيزستان": "قيرغيزستان", "ديفهي": "الديفهية",
    "لغة دزونكا": "الدزونكا", "إفريقيا الوسطى": "جمهورية أفريقيا الوسطى", "جنوب إفريقيا": "جنوب أفريقيا", "الدومينيكان": "جمهورية الدومينيكان",
    "ميكرونيسيا": "ولايات ميكرونيسيا المتحدة", "مونتغولفيه": "مونغولفييه", "زواتي": "زلوتي", "ساو تومي وبرينسيب": "ساو تومي وبرينسيبي",
}
FULL = {"ولايات ميكرونيسيا المتحدة", "جمهورية أفريقيا الوسطى", "جمهورية الدومينيكان", "مدينة مكسيكو", "ساو تومي وبرينسيبي"}
OPTION_ONLY = {("بنما", "Panama City"): "مدينة بنما", ("الكويت", "Kuwait City"): "مدينة الكويت", ("غواتيمالا", "Guatemala City"): "مدينة غواتيمالا", ("أستانة", "Astana"): "أستانا"}
OUT_CAPITALS = {"الجزائر العاصمة": ("الرباط", "Rabat"), "يارين": ("سوفا", "Suva"), "أندورا لا فيلا": ("كوبنهاغن", "Copenhagen")}   # they name their own country, or are no official capital

QUESTION = {   # ar, en
    "geo-cont-Q142": ("في أي قارة يقع الجزء الأكبر من فرنسا؟", "On which continent is most of France?"),
    "geo-cont-Q298": ("في أي قارة يقع الجزء الأكبر من تشيلي؟", "On which continent is most of Chile?"),
    "geo-cont-Q45": ("في أي قارة يقع الجزء الأكبر من البرتغال؟", "On which continent is most of Portugal?"),
    "geo-cont-Q79": ("في أي قارة يقع الجزء الأكبر من مصر؟", "On which continent is most of Egypt?"),
    "geo-cont-Q739": ("في أي قارة يقع الجزء الأكبر من كولومبيا؟", "On which continent is most of Colombia?"),
    "geo-cap-Q967": ("ما العاصمة السياسية لبوروندي؟", "What is the political capital of Burundi?"),
    "sg-oryx": ("ما اسم الظبي الأبيض ذي القرنين الطويلين الذي عاد إلى صحاري الجزيرة العربية؟", "Which pale antelope with long straight horns was brought back to the Arabian deserts?"),
    "sg-falcon": ("أي طائر يُدرَّب للصيد في الصقارة؟", "Which bird is trained to hunt in falconry?"),
    "an-giraffe": ("ما أعلى الحيوانات البرية الحية قامةً؟", "What is the tallest living land animal?"),
    "hi-wright": ("من الأخوان اللذان صنعا وطيّرا أول طائرة ناجحة بمحرك؟", "Which brothers built and flew the first successful powered airplane?"),
    "hv-dhofar": ("ما اسم أكبر محافظات سلطنة عُمان مساحةً؟", "What is the largest governorate of Oman by area?"),
    "mt-unit-db43db": ("كم مترًا في الكيلومتر؟", "How many metres are in a kilometre?"),
    "mt-unit-53533d": ("كم سنتيمترًا في المتر؟", "How many centimetres are in a metre?"),
    "mt-unit-100578": ("كم جرامًا في الكيلوجرام؟", "How many grams are in a kilogram?"),
}
ANSWER = {"sg-falcon": ("الصقر", "Falcon")}


def nums(*n):
    return [(str(x).translate(str.maketrans("0123456789", "٠١٢٣٤٥٦٧٨٩")), str(x)) for x in n]


WRONG = {
    "is-hira": [("غار ثور", "Cave of Thawr"), ("كهف الرقيم", "Cave of Ar-Raqim"), ("غار المرسلات", "Cave of Al-Mursalat")],   # three other known caves
    "sg-falcon": [("الحمامة", "Pigeon"), ("الببغاء", "Parrot"), ("البطة", "Duck")],
    "geo-cap-Q792": [("سان خوسيه", "San José"), ("سان مارينو", "San Marino"), ("سانتياغو", "Santiago")],
    "geo-cap-Q786": [("سان خوسيه", "San José"), ("سانتياغو", "Santiago"), ("بورت أو برانس", "Port-au-Prince")],
    "geo-cap-Q811": [("تيغوسيغالبا", "Tegucigalpa"), ("بوغوتا", "Bogotá"), ("مدينة بنما", "Panama City")],
    "geo-cap-Q228": [("لوكسمبورغ", "Luxembourg"), ("سان مارينو", "San Marino"), ("موناكو", "Monaco")],
    "geo-cap-Q96": [("مدينة بنما", "Panama City"), ("مدينة غواتيمالا", "Guatemala City"), ("مدينة الكويت", "Kuwait City")],
    "geo-cont-Q142": [("آسيا", "Asia"), ("أوقيانوسيا", "Oceania"), ("أمريكا الشمالية", "North America")],
    "mt-seq-arith2_3": nums(13, 15, 17), "mt-seq-arith5_5": nums(24, 30, 35), "mt-seq-geo5_2": nums(60, 70, 100), "mt-seq-pow10": nums(2000, 5000, 100000),
    "mt-seq-geo2_3": nums(108, 126, 180), "mt-seq-geo1_3": nums(54, 63, 90), "mt-seq-cubes": nums(100, 96, 128), "mt-seq-fib": nums(11, 12, 16),
    "mt-seq-tri": nums(20, 18, 25), "mt-seq-squares": nums(20, 24, 36), "mt-seq-arith1_9": nums(35, 36, 39), "mt-seq-arith7_11": nums(49, 50, 52),
    "mt-unit-e83eaa": nums(12, 20, 36), "mt-unit-fab83e": nums(5, 6, 8), "mt-unit-adb3a1": nums(48, 50, 54), "mt-unit-242832": nums(30, 100, 50),
    "mt-unit-db43db": nums(100, 500, 10000), "mt-unit-53533d": nums(10, 50, 1000), "mt-unit-100578": nums(100, 500, 10000),
}

# ---- currencies: the bare name of the money in all four options, and the wrong ones from the same part of the world
EN_BASE = {"فرنك": "franc", "شلن": "shilling", "نيرة": "naira", "سيدي": "cedi", "كواشا": "kwacha", "كوانزا": "kwanza", "أرياري": "ariary", "بولا": "pula", "دالاسي": "dalasi",
           "بير": "birr", "إسكودو": "escudo", "دينار": "dinar", "درهم": "dirham", "ريال": "riyal", "جنيه": "pound", "ليرة": "lira", "أوقية": "ouguiya", "روبية": "rupee",
           "تاكا": "taka", "بات": "baht", "دونغ": "dong", "كيات": "kyat", "وون": "won", "ين": "yen", "يوان": "yuan", "تينغ": "tenge", "سوم": "som", "مانات": "manat",
           "توغروغ": "tögrög", "درام": "dram", "يورو": "euro", "كرونة": "krone", "زلوتي": "złoty", "فورنت": "forint", "ليو": "leu", "هريفنا": "hryvnia", "روبل": "ruble",
           "ليك": "lek", "بيزو": "peso", "كولون": "colón", "كوردوبا": "córdoba", "غواراني": "guaraní", "سول": "sol", "لمبيرة": "lempira", "كتزال": "quetzal",
           "غورد": "gourde", "بوليفار": "bolívar", "بانغا": "paʻanga", "تالا": "tālā", "فاتو": "vatu", "كينا": "kina", "دولار": "dollar"}
POOL = {
    "arab": "دينار درهم ريال جنيه ليرة", "أفريقيا": "فرنك شلن نيرة سيدي كواشا كوانزا أرياري بولا دالاسي بير", "آسيا": "روبية تاكا بات دونغ كيات وون ين يوان تينغ سوم مانات",
    "أوروبا": "كرونة زلوتي فورنت ليو هريفنا روبل ليك يورو", "أمريكا الشمالية": "بيزو كولون كوردوبا لمبيرة كتزال غورد", "أمريكا الجنوبية": "بيزو غواراني سول بوليفار ريال كولون",
    "أوقيانوسيا": "بانغا تالا فاتو كينا دولار بيزو",
}
ARAB = {"Q79", "Q262", "Q398", "Q796", "Q810", "Q817", "Q822", "Q1016", "Q1028", "Q842", "Q846", "Q851", "Q1049", "Q858", "Q948", "Q878", "Q805", "Q1025"}
KEEP_FULL = {"Q30", "Q347", "Q695", "Q697", "Q702", "Q709", "Q736"}   # another country's money (or the one the question is about): the whole name is the point
FULL_WRONG = [("الدولار الأسترالي", "Australian dollar"), ("الدولار الكندي", "Canadian dollar"), ("الدولار الأمريكي", "United States dollar"), ("الدولار النيوزيلندي", "New Zealand dollar")]
NOT_THERE = {   # money that is, or was not long ago, used there: not a fair wrong option
    "Q214": "كرونة", "Q191": "كرونة", "Q917": "روبية", "Q1045": "دولار", "Q211": "روبل", "Q37": "روبل", "Q236": "دينار", "Q212": "روبل", "Q184": "يورو",
}
MORE = {"Q159": "أوروبا", "Q227": "آسيا", "Q232": "آسيا", "Q399": "آسيا", "Q43": "أوروبا", "Q685": "أوقيانوسيا", "Q686": "أوقيانوسيا", "Q712": "أوقيانوسيا", "Q929": "أفريقيا", "Q695": "أوقيانوسيا"}   # no question asks for their continent
RENAME = {"رنمينبي": "يوان", "بيسو": "بيزو", "منات": "مانات", "زواتي": "زلوتي", "روبي": "روبية", "الدولار": "دولار", "مثقال": "متكال"}


def order(key, xs):
    return sorted(xs, key=lambda x: hashlib.sha256((key + "|" + str(x)).encode()).hexdigest())


def currency(item, continent):
    q = item["id"].rsplit("-", 1)[1]
    if q in KEEP_FULL:
        if q == "Q347":
            item["answer"] = {"ar": "الفرنك السويسري", "en": "Swiss franc"}
            new = [("اليورو", "Euro"), ("الكرونة التشيكية", "Czech koruna"), ("الجنيه الإسترليني", "Pound sterling")]
        else:
            if q == "Q697":
                item["answer"] = {"ar": "الدولار الأسترالي", "en": "Australian dollar"}
            new = [w for w in FULL_WRONG if w[0] != item["answer"]["ar"]]
        item["wrong"] = [{"ar": a, "en": e} for a, e in new]
        return
    first = item["answer"]["ar"].split()[0]
    ar = RENAME.get(first, first)
    en = item["answer"]["en"].replace("pound sterling", "pound").replace("renminbi", "yuan").split()[-1]
    en = en if en[0].isupper() is False else en.lower()
    pool = POOL["arab" if q in ARAB else continent].split()
    new = []
    for w in order(item["id"], pool):
        if w != ar and w not in NOT_THERE.get(q, "").split() and EN_BASE[w] != en and len(new) < 3:
            new.append({"ar": w, "en": "real" if w == "ريال" and continent.startswith("أمريكا") else EN_BASE[w]})   # Brazil's
    item["answer"], item["wrong"] = {"ar": ar, "en": en}, new


# ---- the elements: wrong options that share the first letter
SYMBOLS = ("H He Li Be B C N O F Ne Na Mg Al Si P S Cl Ar K Ca Sc Ti V Cr Mn Fe Co Ni Cu Zn Ga Ge As Se Br Kr Rb Sr Y Zr Nb Mo Tc Ru Rh Pd Ag Cd In Sn Sb Te I Xe Cs Ba La Ce Pr Nd "
           "Sm Eu Gd Tb Dy Ho Er Yb Lu Hf Ta W Re Os Ir Pt Au Hg Tl Pb Bi Po At Rn Fr Ra Ac Th Pa U Np Pu Am").split()


def near(symbol, name):
    """the symbols a person could take for this one: the same first letter, then letters of the element's own name, then others of the same length"""
    same = [s for s in SYMBOLS if s != symbol and s[0] == symbol[0]]
    of_name = [s for s in SYMBOLS if s != symbol and s[0] != symbol[0] and all(c in name for c in s.lower())]
    return order(symbol, same)[:3] + order(symbol, of_name) + order(symbol, [s for s in SYMBOLS if s != symbol and len(s) == len(symbol)])


def elements(items):
    named = {}
    for it in items:
        if it["id"].startswith("el-bysym-"):
            named[re.search(r"\b([A-Z][a-z]?)\b(?=\?|$)", it["question"]["en"]).group(1)] = dict(it["answer"])
    for it in items:
        if it["id"].startswith("el-sym-"):
            s, name = it["answer"]["ar"], it["question"]["en"].rsplit(" ", 1)[1].rstrip("?")
            it["wrong"] = [{"ar": x, "en": x} for x in list(dict.fromkeys(near(s, name)))[:3]]
        if it["id"].startswith("el-bysym-"):
            s = next(k for k, v in named.items() if v == it["answer"])
            arabic = it["answer"]["ar"][2:3]
            close = [k for k in named if k != s and (k[0] == s[0] or named[k]["ar"][2:3] == arabic)]
            rest = [k for k in named if k != s and k not in close]
            it["wrong"] = [dict(named[k]) for k in (order(s, close) + order(s, rest))[:3]]


# ---- the numbers of verses: wrong ones on both sides, and none that another way of counting has
def verses(item):
    n = int(item["answer"]["ar"])
    steps = (3, 4, 6, 8) if n < 20 else (9, 13, 17, 22)
    low = [n - s for s in steps if n - s > 1 and not (n == 11 and n - s == 8)]
    high = [n + s for s in steps]
    k = min(len(low), int(hashlib.sha256(item["id"].encode()).hexdigest(), 16) % 4)
    got = order(item["id"], low)[:k] + order(item["id"], high)[:3 - k]
    item["wrong"] = [{"ar": str(x), "en": str(x)} for x in got]


SPELLING = re.compile(r"(?<![\u0621-\u064a])(?P<pre>[ولب]|ول|وب)?(?P<w>" + "|".join(sorted(map(re.escape, SPELL), key=len, reverse=True)) + r")(?![\u0621-\u064a])")


def spelled(text):
    """one spelling; a name that already stands in its whole form stays"""
    def new(m):
        whole = SPELL[m["w"]]
        if whole in FULL:
            a = whole.index(m["w"]) if m["w"] in whole else -1
            if a > 0 and text[max(0, m.start("w") - a):m.start("w")] == whole[:a]:
                return m[0]
            if a == 0 and text.startswith(whole, m.start("w")):
                return m[0]
            if text[:m.start("w")].endswith("جمهورية "):
                return (m["pre"] or "") + whole.replace("جمهورية ", "", 1)
        return (m["pre"] or "") + whole
    return SPELLING.sub(new, text)


def texts(item):
    for part in ("question", "answer", "text"):
        if isinstance(item.get(part), dict):
            yield item[part]
    yield from item.get("wrong") or []
    yield from item.get("options") or []


def spell(item):
    for t in texts(item):
        if isinstance(t, dict) and "ar" in t:
            t["ar"] = spelled(t["ar"])
    return item


def fix(items):
    items = [it for it in items if it["id"] not in DROP]
    continent = {**MORE, **{it["id"].rsplit("-", 1)[1]: it["answer"]["ar"] for it in items if it["id"].startswith("geo-cont-")}}
    for it in items:
        i = it["id"]
        if i in QUESTION:
            it["question"] = dict(zip(("ar", "en"), QUESTION[i]))
        if i in ANSWER:
            it["answer"] = dict(zip(("ar", "en"), ANSWER[i]))
        if i in WRONG:
            it["wrong"] = [{"ar": a, "en": e} for a, e in WRONG[i]]
        if i.startswith("geo-cur-"):
            currency(it, continent[i.rsplit("-", 1)[1]])
        if i.startswith("geo-cap-"):
            have = {it["answer"]["ar"], *(w["ar"] for w in it["wrong"])}
            for w in it["wrong"]:
                w["ar"] = OPTION_ONLY.get((w["ar"], w["en"]), w["ar"])
                if w["ar"] in OUT_CAPITALS and OUT_CAPITALS[w["ar"]][0] not in have:
                    w["ar"], w["en"] = OUT_CAPITALS[w["ar"]]
        if i.startswith("qu-next-"):
            it["question"]["ar"] = re.sub(r"^أي سورة تأتي بعد سورة (.+)؟$", r"أي سورة تأتي مباشرة بعد سورة \1 في المصحف؟", it["question"]["ar"])
        if i.startswith("qu-cnt-"):
            verses(it)
        if i.startswith("mt-perim-") and "بالسم" not in it["question"]["ar"]:
            it["question"] = {"ar": it["question"]["ar"].replace("ما محيط", "كم سنتيمترًا محيط"), "en": it["question"]["en"].replace("What is the perimeter", "What is the perimeter in cm")
                              if "in cm" not in it["question"]["en"] else it["question"]["en"]}
        spell(it)
    elements(items)
    return items
