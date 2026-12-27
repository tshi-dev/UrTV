#!/usr/bin/env python3
"""«من قالها؟»: the checked list → the bank the app reads, and the list of sources (docs/GAMES-WHO-SAID.md).
   python3 games/tools/build_who_said.py CONTENT.json OUT.json [SOURCES.md]
   python3 games/tools/pack_bundle.py who-said OUT.json assets/games/who-said.gb
CONTENT is a list of {q, a, w: [3], k: saudi|poem|proverb|world, about, src}; it is the editable source and stays outside the public repositories (docs/LICENSE-CONTENT.md). An id is made from the words themselves, so
it stays the same when the list grows or its order changes. `ask` (WhoSaidGame): how an item is asked, by what it is."""
import hashlib, json, re, sys

KINDS = {"saudi": 1, "poem": 2, "proverb": 3, "world": 4}
SAID, VERSE, FIRST, LYRICS, WROTE = range(5)
def bare(s): return re.sub("[أإآٱ]", "ا", re.sub(r"[ً-ْٰـ]", "", s)).replace("ة", "ه").replace("ى", "ي")
def ident(q): return hashlib.sha256(" ".join(re.findall(r"\w+", bare(q))).encode()).hexdigest()[:8]
def ask(x):
    if x["k"] == "proverb": return FIRST
    if x["k"] == "saudi" and re.search("كلمات (الأغنية|النشيد)|أغنية|أغاني|الغنائية", x["about"]): return LYRICS   # the singer is not the answer
    if x["k"] == "poem" or " / " in x["q"]: return VERSE
    if x["k"] == "world" and re.search("رواية|رواياته|كتابه|مسرحية|كتبها|مقدمته", x["about"]): return WROTE
    return SAID
# Keep the original stable id when replacing the mixed lines with the opening verse.
REVIEWED_VERSE_ID = "4e4a8d5c"
REVIEWED_VERSE = "أيهذا الشاكي وما بك داء / كيف تغدو إذا غدوت عليلا"
REVIEWED_VERSE_SOURCE = "https://www.aldiwan.net/quote1079.html"


def reviewed_row(item):
    q = item["q"].strip()
    key = ident(q)
    about = item["about"].strip()
    if key == REVIEWED_VERSE_ID or key == ident(REVIEWED_VERSE):
        key, q = REVIEWED_VERSE_ID, REVIEWED_VERSE
    if key == "752ee0df":
        about = about.replace("مطلع قصيدته", "من قصيدته")
    return [key, KINDS[item["k"]], ask(item), q, item["a"].strip(), *(w.strip() for w in item["w"]), about]


def rows(items):
    return [reviewed_row(item) for item in items]


def problems(items):
    bad, seen = [], set()
    for n, x in enumerate(items):
        r = rows([x])[0]; names = r[4:8]
        if len(x["w"]) != 3 or len({bare(v) for v in names}) != 4: bad.append(f"{n}: four different names")
        if not (3 <= len(r[3]) <= 100 and all(1 <= len(v) <= 30 for v in names) and 3 <= len(r[8]) <= 70): bad.append(f"{n}: a text is too long or empty")
        if re.search("[·•\x00-\x1f]", "".join(r[3:])) or r[3].count(" / ") > 1: bad.append(f"{n}: a sign the page does not show")
        if r[0] in seen: bad.append(f"{n}: the same words twice")
        if not str(x.get("src", "")).startswith("https://"): bad.append(f"{n}: no source")
        seen.add(r[0])
    return bad
if __name__ == "__main__":
    items = json.load(open(sys.argv[1], encoding="utf-8")); bad = problems(items)
    if bad: print("\n".join(bad)); sys.exit(1)
    open(sys.argv[2], "w", encoding="utf-8").write(json.dumps({"v": 1, "w": rows(items)}, ensure_ascii=False, separators=(",", ":")))
    if len(sys.argv) > 3:
        head = ("# «من قالها؟»: where each item was checked\n\nThe words and the names are in the bundle (`assets/games/who-said.gb`), not here (docs/LICENSE-CONTENT.md): an item is named by its id. "
                "To see one: `python3 games/tools/pack_bundle.py --open who-said assets/games/who-said.gb`. Made by `games/tools/build_who_said.py`; this file is not in the APK.\n\n| Id | Kind | Source |\n|---|---|---|\n")
        open(sys.argv[3], "w", encoding="utf-8").write(head + "".join(f"| `{r[0]}` | {x['k']} | <{(REVIEWED_VERSE_SOURCE if r[0] == REVIEWED_VERSE_ID else x['src']).replace('|', '%7C')}> |\n" for r, x in zip(rows(items), items)))
    print(len(items), "items", {k: sum(x["k"] == k for x in items) for k in KINDS})
