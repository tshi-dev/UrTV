"""Does an Arabic name say the same man as the Latin one?  Wikidata and Wikipedia are open to everybody: on 25 December 2026 the Arabic label of a
known player was an insult. A name we show is compared by its consonants first; one that does not fit is not shown (the Latin name is, or the other
source's)."""
import re
import unicodedata

LATIN = [("sch", "S"), ("sh", "S"), ("ch", "SK"), ("kh", "K"), ("gh", "K"), ("ph", "F"), ("th", "T"), ("ck", "K"), ("x", "KS"), ("b", "B"), ("p", "B"), ("f", "F"), ("v", "F"), ("d", "T"), ("t", "T"),
         ("k", "K"), ("q", "K"), ("g", "K"), ("j", "K"), ("c", "?"), ("s", "S"), ("z", "S"), ("m", "M"), ("n", "N"), ("l", "L"), ("r", "R")]
ARABIC = {"ب": "B", "پ": "B", "ف": "F", "ڤ": "F", "ت": "T", "ط": "T", "د": "T", "ض": "T", "ث": "T", "ذ": "T", "ك": "K", "ق": "K", "غ": "K", "ج": "K", "خ": "K", "گ": "K", "چ": "K",
          "س": "S", "ص": "S", "ز": "S", "ش": "S", "ظ": "S", "م": "M", "ن": "N", "ل": "L", "ر": "R"}
CLUB_FITS = 0.35   # a club's Arabic name may be longer or half translated («البنك الأهلي المصري» 0.42): under this it is another name
PLAIN = str.maketrans({"ø": "o", "ł": "l", "đ": "d", "ð": "d", "þ": "t", "ß": "s", "æ": "a", "œ": "o", "ı": "i", "ə": "a"})


def _latin(name):
    s = "".join(c for c in unicodedata.normalize("NFKD", name.lower().translate(PLAIN)) if not unicodedata.combining(c))
    out, i = [], 0
    while i < len(s):
        for a, b in LATIN:
            if s.startswith(a, i):
                if b == "KS":
                    out += ["K", "S"]
                else:
                    out.append("?" if b in ("?", "SK") else b)   # c and ch are said either way
                i += len(a)
                break
        else:
            i += 1
    return [c for k, c in enumerate(out) if k == 0 or out[k - 1] != c]


def _arabic(name):
    out = [ARABIC[c] for c in name if c in ARABIC]
    return [c for k, c in enumerate(out) if k == 0 or out[k - 1] != c]


def likeness(latin, arabic):
    """0 to 1: the consonants both names have in the same order"""
    a, b = _latin(latin), _arabic(arabic)
    if not a or not b:   # «Hao», «Yahya»: nothing to compare, so nothing is said to fit
        return 0.0
    row = [0] * (len(b) + 1)
    for x in a:
        new = [0]
        for j, y in enumerate(b):
            new.append(row[j] + 1 if x == y or x == "?" and y in "KS" else max(row[j + 1], new[j]))
        row = new
    return 2 * row[-1] / (len(a) + len(b))


def fits(latin, arabic, least=0.6):
    """an Arabic name we may show for this Latin one (real pairs are 0.75 and more, that insult was 0.3)"""
    return bool(arabic) and not re.search("[A-Za-z]", arabic) and likeness(latin, arabic) >= least


def pick(latin, *arabic):
    """of these Arabic names the one that is nearest and fits (the first of two as near; a title's «(لاعب)» goes), else nothing"""
    latin = re.sub(r"\s*\([^)]*\)\s*$", "", latin or "")
    some = [re.sub(r"\s*\([^)]*\)\s*$", "", a or "").strip() for a in arabic]
    some = [a for a in some if fits(latin, a)]
    return max(some, key=lambda a: likeness(latin, a)) if some else ""


NOT_A_NAME = {"نادي", "النادي", "فريق", "لكرة", "القدم", "الرياضي", "منتخب"}
KIND = re.compile(r"\b(?:national|football|soccer|sporting|sports?|athletic|association|club|team|[as]?\.?f\.?c\.?|[asrc]\.?[cf]\.?|as|cd|sv)(?=\s|$)", re.I)   # what kind of club it is, not its name


def _words(name):
    s = re.sub("[\u064b-\u065f\u0670\u0640]", "", name or "").translate(str.maketrans("پڤگچ", "بفكج"))
    return {w for w in re.findall("[ء-ي]+", s) if len(w) > 2} - NOT_A_NAME


def club_likeness(latin, arabic):
    """as likeness, with the two names whole («Sporting CP») or without the words for its kind («Al-Ahly Sporting Club», «الوداد الرياضي»), whichever is nearer"""
    short = " ".join(w for w in (arabic or "").split() if w not in NOT_A_NAME)
    return max(likeness(latin, arabic or ""), likeness(KIND.sub(" ", latin), short))


def club(latin, label, title=""):
    """a club's Arabic name of its label and its Arabic article's title: the label when both say the same name (a translation too: «النجم الأحمر» for
    Red Star), but the title when the label has words of its own and is further from the Latin name (a word somebody added); else the nearer of the
    two that fits, else nothing"""
    label, title = (a if a and not re.search("[A-Za-z]", a) else "" for a in (label, title))
    a, b = club_likeness(latin, label), club_likeness(latin, title)
    if _words(label) & _words(title):
        return title if _words(label) - _words(title) and b > a else label
    least = CLUB_FITS if len(_latin(KIND.sub(" ", latin))) > 2 else 0.6   # «Al-Ahly» has one consonant: a third of a name is nothing there
    return label if label and a >= max(b, least) else title if title and b >= least else ""
