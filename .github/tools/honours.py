#!/usr/bin/env python3
"""4.5 honours, weekly (docs/HONOURS-STUDY.md): each league's champions season by season, and its top scorers, for the league and club pages.

  champions/<leagueId>.json  every season we can name: our archive's champion (sports/<id>.json "champs", computed from the games), Wikidata's
                             winner (P1346, CC0), and for a season Wikidata has no winner of, its Wikipedia article's infobox (CC BY-SA 4.0).
                             Two sources that name a season must agree, or the season is left out and written to the report. "complete" is
                             true only when every season from the first is named (no gap, no disagreement): only then does "titles" (a club's
                             count) mean anything, and the page shows a count only then.
  scorers/<leagueId>.json    (4.4: a lone scorer's "team", the archive's club id, when the English article names his club and it is one club of
                             that season's table in the archive; else none)
  scorers/<leagueId>.json    the top scorer(s) of the last 8 seasons: Wikidata's P3279 (with its goals), the season article's infobox (ar
                             «هداف الدوري», en "league topscorer"). Published only when every source that has the season agrees on the number
                             of players and their goals, or one source alone has a plain field (names and a number). CC BY-SA 4.0, each
                             season with its articles' addresses.
  report.json                the seasons left out and why, for a person (never shown on a screen).
  LICENSE.md                 the terms: champions CC BY 4.0 (ours) with Wikidata's CC0, scorers CC BY-SA 4.0 (Wikipedia's).

    python3 .github/tools/honours.py --archive DIR --prev DIR --out DIR

The archive DIR holds sports/<id>.json and sports/<id>/<season>.json (the match archive's own files). A source that does not answer keeps
the previous file: a league's file is never emptied by a failed run. Wikidata through its API (the query service refuses a busy client).
"""
import argparse
import datetime as dt
import json
import re
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from honours_study import same_club, season_keys, words   # noqa: E402
import name_ar   # noqa: E402
import team_ids   # noqa: E402  (our own list of Arabic names)

V = 1
UA = "UrTV-honours/1.0 (https://github.com/tshi-dev/UrTV; weekly, a few hundred requests)"
SCORER_SEASONS = 8
PACE = 1.5   # seconds between two requests to Wikimedia (it answers a fast client 429)
# TheSportsDB's league id -> its Wikidata item (the item every season item names with P3450)
LEAGUES = {"4328": "Q9448", "4331": "Q82595", "4332": "Q15804", "4334": "Q13394", "4335": "Q324867", "4337": "Q167541", "4339": "Q485568",
           "4344": "Q182994", "4346": "Q18543", "4480": "Q18756", "4483": "Q483794", "4484": "Q212412", "4490": "Q15980635", "4520": "Q570246",
           "4663": "Q60681", "4668": "Q255633", "4678": "Q5334350", "4719": "Q193041", "4829": "Q680619", "5056": "Q248512", "5627": "Q2656109",
           "5649": "Q1187210"}
WDAPI = "https://www.wikidata.org/w/api.php"
OURS, SAUDI = None, {"4668", "5627", "5649"}
BLANK = re.compile(r"^(?:n/?a|none|tb[ad]|to be .*|-+|–|—|(?:لم|لا|سوف|س)\s*ي?حدد.*|غير محدد.*|ي?حدد لاحق.*)$", re.I)   # an infobox nobody filled: it says nothing against the other article
NO_CHAMPION = re.compile(r"^(?:no title.*|not awarded.*|abandoned.*|cancel.*)$|إلغاء|ألغي|لم يكتمل|بدون بطل", re.I)
CHAMP_FIELD = {"ar": r"البطل(?:_آخر)?|الفائز|حامل اللقب", "en": r"champions?(?:_other)?|winners?"}   # «champions_other»: a club written by hand, not a country's template (the Asian champions of 2019)
# R-957 whole lists of winners where Wikidata has holes (the King's Cup of 2018 to 2023, the Super Cup, the second league, MLS): honours_lists.json
LISTS = json.loads((Path(__file__).parent / "honours_lists.json").read_text(encoding="utf-8"))
# titles the federations took away and gave to no one: Marseille's of 1993, Juventus's of 2005 (Wikipedia's lists of the French and the Italian champions)
STRUCK = {("4334", "1992-1993"), ("4332", "2004-2005")}
SETTLED = {("4520", "2020-2021"): "136402"}   # the Arabic article names the champion of the season before; Wydad won it (the English article, the league's own table)
# a champion's name on Wikidata that is no name of its club in our archive: by the English label, or the league and the Arabic one
ALIAS = {"Olympique Lyonnais": "133713", "Stade Rennais F.C.": "133719", "FC Sochaux-Montbéliard": "133708", "Nottingham Forest F.C.": "133720",
         "Raja CA": "136404", "Raja Club Athletic": "136404", "Wydad Athletic Club": "136402", "KACM": "136407", "MC Oujda": "136416", "Maccabi Tel Aviv F.C.": "134315",
         "4678 الأهلي": "137828", "4678 النصر": "137831", "4829 الأهلي": "138995"}
# a cup's or a lower league's clubs are those of the country's first league too
WORLD = {"4480", "4490", "4719"}   # clubs of many lands
KIN = {"5627": "4668", "5649": "4668", "5650": "4668", "4482": "4328", "4483": "4335", "4484": "4334", "4485": "4331", "4506": "4332"}
SCORER_FIELD = {"ar": r"هداف الدوري|هداف البطولة|هداف المسابقة|أفضل هداف|الهداف|الهدافون",
                "en": r"league[ _]topscorers?|top[ _]goal[ _]?scorers?|top[ _]?scorers?|topscorer"}
GOAL_WORD = r"(?:goals?|هدف(?:ًا|اً|ا)?|أهداف)"
UNWRAP = r"nowrap|nobr|small|صغير|لا لف"


# ---- the network (one place; the tests give their own)
def http(url, tries=6):
    for i in range(tries):
        try:
            return urllib.request.urlopen(urllib.request.Request(url, headers={"User-Agent": UA, "Accept": "application/json"}), timeout=90).read()
        except urllib.error.HTTPError as e:
            if e.code in (429, 503) and i < tries - 1:
                wait = min(int(e.headers.get("retry-after") or 0), 120) + 5 * (i + 1)   # a «come back in 1000 s» is not waited for: the run fails, the files stay
                print(f"  {e.code}, again in {wait} s: {url[:80]}", flush=True)
                time.sleep(wait)
                continue
            raise
        except OSError:
            if i == tries - 1:
                raise
            time.sleep(5 * (i + 1))
    raise OSError("no answer: " + url)


def ask(fetch, url, tries=6):
    """the answer's JSON. An answer that says «error» («Search is currently too busy») is asked again; after the last try the run ends and the
    published files stay. R-970: such an answer was read as «no seasons», and a league lost its whole history"""
    for i in range(tries):
        j = json.loads(fetch(url))
        code = (j.get("error") or {}).get("code")
        if not code:
            return j
        print(f"  «{code}», again: {url[:80]}", flush=True)
        time.sleep(PACE * 8 * (i + 1))
    raise OSError(f"no answer but «{code}»: {url[:80]}")


def query_seasons(fetch):
    """every season item of our leagues: [{q, lg, start, end, win:[Q], ts:[(Q, goals)], ar, en}], from the Wikidata API (its search by statement,
    then the items): the query service limits a client to about one query a minute and refuses more for many minutes"""
    by_q = {}
    for lg, league in LEAGUES.items():
        j = ask(fetch, WDAPI + "?" + urllib.parse.urlencode({"action": "query", "list": "search", "srsearch": f"haswbstatement:P3450={league}",
                                                                   "srnamespace": 0, "srlimit": 500, "format": "json"}))
        for r in (j.get("query") or {}).get("search", []):
            if re.fullmatch(r"Q\d+", r.get("title", "")):
                by_q[r["title"]] = lg
        time.sleep(PACE)
    ents = {}
    qs = sorted(by_q)
    for i in range(0, len(qs), 50):
        j = ask(fetch, WDAPI + "?" + urllib.parse.urlencode({"action": "wbgetentities", "ids": "|".join(qs[i:i + 50]), "props": "claims|sitelinks|labels",
                                                                   "languages": "en",
                                                                   "sitefilter": "arwiki|enwiki", "format": "json"}))
        ents.update(j.get("entities") or {})
        time.sleep(PACE)
    return seasons_from_entities(ents, by_q)


def _value(snak):
    return ((snak or {}).get("datavalue") or {}).get("value") if (snak or {}).get("snaktype") == "value" else None


def dates_of_title(title):
    """a season item's title as (start, end) dates: «2008–09 …» or «2008-2009 …» a season over two years (August to May), «1977 …» one year
    (March to November); ("", "") when the title names no season"""
    m = re.search(r"(?<!\d)(1[89]\d\d|20\d\d)(?:\s*[–\-/]\s*(\d{4}|\d{2}))?(?!\d)", title or "")
    if not m:
        return "", ""
    y1 = int(m.group(1))
    if m.group(2):
        y2 = int(m.group(2)) if len(m.group(2)) == 4 else y1 // 100 * 100 + int(m.group(2))
        if y2 != y1 + 1:
            return "", ""
        return f"{y1}-08-01", f"{y2}-05-31"
    return f"{y1}-03-01", f"{y1}-11-30"


PART = re.compile(r"knockout (?:phase|stage)|group stage|league phase|qualifying|play-?offs?$|Nations League [A-D]$", re.I)


def season_of(it, archive_seasons):
    """the season an item is, as the archive writes it: what its title says before its dates. R-970: a date with only a year («1959-00-00») put
    the season one year early, half of the old champions of Portugal and Morocco and Al-Hilal's 2009-10 stood under another year"""
    start, end = it.get("said") or ("", "")
    return season_key(start, end, archive_seasons) if start else season_key(it["start"], it["end"], archive_seasons)


def seasons_from_entities(ents, by_q):
    out = []
    for q, e in ents.items():
        cl = e.get("claims") or {}
        lg = by_q.get(q)
        if not lg or LEAGUES[lg] not in {(_value(c.get("mainsnak")) or {}).get("id") for c in cl.get("P3450", [])}:
            continue

        def first_time(p):
            for c in cl.get(p, []):
                v = _value(c.get("mainsnak"))
                if v and v.get("time"):
                    return v["time"].lstrip("+")[:10]
            return ""
        win = []
        for c in cl.get("P1346", []):
            v = _value(c.get("mainsnak"))   # «unknown value» is no one
            if v and v.get("id") and v["id"] not in win and c.get("rank") != "deprecated":
                win.append(v["id"])
        ts = []
        for c in cl.get("P3279", []):
            v = _value(c.get("mainsnak"))
            if not v or not v.get("id") or c.get("rank") == "deprecated":
                continue
            amount = next((x.get("amount") for x in (_value(g) for g in (c.get("qualifiers") or {}).get("P1351", [])) if x and x.get("amount")), None)
            ts.append((v["id"], int(float(amount)) if amount and re.fullmatch(r"[+-]?\d+(\.0+)?", amount) else None))
        sl = e.get("sitelinks") or {}
        start, end = first_time("P580"), first_time("P582")
        if not start:   # most older season items have no start date: their English title says the season («2008–09 Süper Lig», «1977 Copa…»)
            start, end = dates_of_title((sl.get("enwiki") or {}).get("title") or ((e.get("labels") or {}).get("en") or {}).get("value", ""))
        title = (sl.get("enwiki") or {}).get("title") or ((e.get("labels") or {}).get("en") or {}).get("value", "")
        if PART.search(title):   # «… knockout phase», «… Nations League B»: a part of a season, its season has an item of its own
            continue
        out.append({"q": q, "lg": lg, "start": start, "end": end, "win": win, "ts": ts, "said": dates_of_title(title),
                    "ar": (sl.get("arwiki") or {}).get("title", ""), "en": (sl.get("enwiki") or {}).get("title", "")})
    return sorted(out, key=lambda s: (s["lg"], s["start"]))


def labels(fetch, qids):
    """{Q: {"en", "ar"}} (a club's Arabic label without «نادي»)"""
    out = {}
    qids = sorted(set(qids))
    for i in range(0, len(qids), 50):
        j = ask(fetch, WDAPI + "?" + urllib.parse.urlencode({"action": "wbgetentities", "ids": "|".join(qids[i:i + 50]), "props": "labels|sitelinks",
                                                                    "languages": "en|ar", "sitefilter": "arwiki", "format": "json"}))
        for q, e in (j.get("entities") or {}).items():
            lab = e.get("labels") or {}
            en, ar = (lab.get("en") or {}).get("value", ""), ar_club((lab.get("ar") or {}).get("value", ""))
            title = re.sub(r"\s*\([^)]*\)\s*$", "", ar_club(((e.get("sitelinks") or {}).get("arwiki") or {}).get("title", "")))
            out[q] = {"en": en, "ar": name_ar.club(en, ar, title) if en else ar}   # R-970 open to everybody: another name (an insult) is not shown
        time.sleep(PACE)
    return out


def ar_labels_of_titles(fetch, titles):
    """{en article title: the player's name in Arabic}: his item's Arabic label or the Arabic article's title, whichever says the same name (R-970)"""
    out, real = {}, {}   # real: {the article's own title: the titles the season articles link it by} (Wikidata does not follow a redirect)
    titles = sorted(set(titles))
    for i in range(0, len(titles), 50):
        q = ask(fetch, "https://en.wikipedia.org/w/api.php?" + urllib.parse.urlencode({"action": "query", "titles": "|".join(titles[i:i + 50]), "redirects": 1, "format": "json"})).get("query") or {}
        to = {x["from"]: x["to"] for k in ("normalized", "redirects") for x in q.get(k, [])}
        for t in titles[i:i + 50]:
            end = to.get(t, t)
            real.setdefault(to.get(end, end), []).append(t)
        time.sleep(PACE)
    titles = sorted(real)
    for i in range(0, len(titles), 50):
        j = ask(fetch, WDAPI + "?" + urllib.parse.urlencode({"action": "wbgetentities", "sites": "enwiki", "titles": "|".join(titles[i:i + 50]),
                                                                    "props": "labels|sitelinks", "languages": "ar", "sitefilter": "enwiki|arwiki",
                                                                    "format": "json"}))   # no "normalize": Wikidata refuses it for more than one title (every name came back empty, R-970)
        for e in (j.get("entities") or {}).values():
            t = ((e.get("sitelinks") or {}).get("enwiki") or {}).get("title")
            a = name_ar.pick(t or "", ((e.get("labels") or {}).get("ar") or {}).get("value", ""), ((e.get("sitelinks") or {}).get("arwiki") or {}).get("title", ""))
            if t and a:
                out.update({x: a for x in real.get(t, [t])})
    return out


def wikitexts(fetch, wiki, titles):
    """{title: the article's wikitext (its first 20000 characters)}, 10 titles a request, 3 s apart"""
    out = {}
    titles = sorted(set(t for t in titles if t))
    for i in range(0, len(titles), 10):
        part = titles[i:i + 10]
        j = ask(fetch, f"https://{wiki}.wikipedia.org/w/api.php?" + urllib.parse.urlencode(
            {"action": "query", "prop": "revisions", "rvprop": "content", "rvslots": "main", "titles": "|".join(part), "format": "json",
             "formatversion": 2, "redirects": 1}))
        back = {r["to"]: r["from"] for r in (j.get("query") or {}).get("redirects", [])}
        for n in (j.get("query") or {}).get("normalized", []):
            back.setdefault(n["to"], n["from"])
        for p in (j.get("query") or {}).get("pages", []):
            try:
                out[back.get(p["title"], p["title"])] = p["revisions"][0]["slots"]["main"]["content"][:20000]
            except (KeyError, IndexError):
                pass
        if i + 10 < len(titles):
            time.sleep(2 * PACE)
    return out


# ---- reading an infobox (no network: the tests read these)
def ar_club(s):
    return re.sub(r"^(?:نادي|النادي)\s+", "", (s or "").strip())


def field(wt, names):
    """the first infobox parameter called one of names, with a value: (name, its raw value) or (None, "")"""
    for m in re.finditer(r"\n\s*\|\s*([^=\n|]{2,40}?)\s*=\s*([^\n]*)", "\n" + (wt or "")):
        v = re.split(r"\s\|\s*[^=|\[\]{}<>]{2,40}?\s*=", m.group(2))[0]   # «| champions = | relegated = …» on one line: the next field is not the value
        if re.fullmatch(f"(?:{names})", m.group(1).strip(), re.I) and v.strip() and not v.strip().startswith("|"):
            return m.group(1).strip(), v
    return None, ""


def _plain(v):
    v = re.sub(r"<ref[^>]*/>|<ref[^>]*>.*?</ref>|<!--.*?-->", "", v, flags=re.S)
    for _ in range(6):   # templates from the inside out: the wrappers keep their text, the rest (flags, notes) goes
        v2 = re.sub(r"\{\{\s*(?:" + UNWRAP + r")\s*\|([^{}]*)\}\}", r"\1", v, flags=re.I)
        v2 = re.sub(r"\{\{[^{}]*\}\}", "", v2)
        if v2 == v:
            break
        v = v2
    return re.sub(r"<br\s*/?>|<[^>]+>|'''|''", " ", v)


def links(v):
    """the [[target|text]] of a value, outside parentheses (a club in brackets after a player is not a player): [(target, text)]"""
    v = _plain(v)
    depth, keep = 0, []
    for ch in v:
        depth += ch == "("
        if depth == 0:
            keep.append(ch)
        depth -= ch == ")" and depth > 0
    return [(m.group(1).strip(), (m.group(2) or m.group(1)).strip()) for m in re.finditer(r"\[\[([^|\]]+)(?:\|([^\]]+))?\]\]", "".join(keep))]


def scorer_value(v):
    """an infobox's top-scorer value -> {"names": [(target, text)], "goals": n} or None when it is not plain (no player, or two goal counts)"""
    if not v:
        return None
    p = _plain(v)
    nums = {int(n) for n in re.findall(r"(\d{1,3})\s*" + GOAL_WORD, p)} or {int(n) for n in re.findall(r"\(\s*(\d{1,3})\s*\)", p)}
    names = [x for x in links(v) if not re.search(r"\d{4}|F\.C\.|\bFC\b|نادي", x[0])]
    if not names or len(nums) != 1:
        return None
    return {"names": names, "goals": nums.pop()}


def scorer_club(v):
    """4.4 the club after a top scorer in an infobox, «[[Player]] ([[Club FC|Club]])»: [(target, text)] of the links inside the brackets"""
    p, out, depth, cur = _plain(v or ""), [], 0, []
    for ch in p:
        if ch == "(":
            depth += 1
            continue
        if ch == ")" and depth:
            depth -= 1
            if not depth:
                out += [(m.group(1).strip(), (m.group(2) or m.group(1)).strip()) for m in re.finditer(r"\[\[([^|\]]+)(?:\|([^\]]+))?\]\]", "".join(cur))]
                cur = []
            continue
        if depth:
            cur.append(ch)
    return out


def champion_value(v):
    """an infobox's champion value -> its club's name (the first link's text, else the plain text) or ''"""
    ls = links(v)
    if ls:
        return ls[0][1]
    t = re.sub(r"\s+", " ", re.sub(r"\(.*?\)|\[|\]", "", _plain(v))).strip()
    return t if 0 < len(t) < 60 and not re.search(r"[=|{}]", t) else ""


AR_STOP = {"نادي", "النادي", "سبورت", "الرياضي", "السعودي", "لكرة", "القدم", "إف", "سي", "اف", "إس"}


def plain(s):   # Arabic without its small marks: «أُلغيت» is «ألغيت»
    return re.sub("[ً-ْـ]", "", s or "").strip()


def ar_key(s):
    s = re.sub(r"^منتخب\s+(.+?)(?:\s+لكرة القدم.*)?$", r"\1", plain(ar_club(plain(s))))
    return re.sub("[أإآ]", "ا", s).replace("ى", "ي").replace("ة", "ه")


def ar_same(a, b):
    w = lambda s: {x for x in re.sub(r"[^؀-ۿ ]", " ", s or "").split() if x not in AR_STOP and len(x) > 1}
    return bool(w(a) & w(b))


# ---- a season's key, as the archive writes it
def season_key(start, end, archive_seasons):
    """a Wikidata season (start, end dates) as the archive's key: one the archive has when it matches, else «y-y+1» (a season over two
    years) or «y» (a season in one calendar year)"""
    if not start:
        return ""
    y = int(start[:4])
    own = str(y) if end and end[:4] == start[:4] else season_keys(start)[0]
    for k in [own] + season_keys(start) + [f"{y}-{y + 1}", str(y)]:
        if k in archive_seasons:
            return k
    return own


def club_id(en, arn, names, lg=""):
    """R-957 the archive's id of a champion: by its Latin names, else by its Arabic name when one club alone of these has exactly that one
    («Paris Saint-Germain FC» shares one word of five with «Paris SG»; both are «باريس سان جيرمان»)"""
    cid = next((ALIAS[x] for x in list(en) + [f"{lg} {a}" for a in arn] if x in ALIAS), None) or (unique_id(en, names) if en else None)
    if cid:
        return cid
    keys = {ar_key(x) for x in arn if x} - {""}
    hit = [c for c, n in names.items() if n[1] and ar_key(n[1]) in keys]
    return hit[0] if len(hit) == 1 else None


def ids_by_item(items, lab, names_of):
    """({Wikidata item of a club: its id}, when every league that knows it says the same one; {item: the lands whose leagues know it})"""
    got, lands = {}, {}
    for it in items:
        for w in it["win"]:
            cid = w in lab and club_id([lab[w]["en"]], [lab[w]["ar"]], names_of.get(it["lg"], {}), it["lg"])
            if cid:
                got.setdefault(w, set()).add(cid)
                if it["lg"] not in WORLD and cid in names_of.get(it["lg"], {}):   # a name of ALIAS is known everywhere: that says no land
                    lands.setdefault(w, set()).add(KIN.get(it["lg"], it["lg"]))
    return {w: next(iter(s)) for w, s in got.items() if len(s) == 1}, lands


def stranger(it, lands):
    """a season whose winner on Wikidata is a club of another land (Real Madrid stood there as America's champion of 2011): that item is wrong"""
    return it["lg"] not in WORLD and len(it["win"]) == 1 and it["win"][0] in lands and KIN.get(it["lg"], it["lg"]) not in lands[it["win"][0]]


def season_over(it, today=None):
    """the season has ended: its end date passed, or with no end date it began more than 330 days ago"""
    today = today or dt.date.today()
    if it.get("end"):
        return it["end"] < today.isoformat()
    return bool(it.get("start")) and it["start"] < (today - dt.timedelta(days=330)).isoformat()


def year_of(s):
    return int(s[:4]) if re.match(r"\d{4}", s or "") else 0


def ours(en, lg):
    """a club's name in our own list (assets/shared/teams-ar.json): for a champion no source names in Arabic («Al-Riyadh», named by its article alone)"""
    global OURS
    if OURS is None:
        try:
            OURS = team_ids.curated()
        except OSError:   # the list is not beside the tools: the Latin name, as before
            OURS = ({}, {})
    return OURS[0 if lg in SAUDI else 1].get(team_ids.team_key(en), "")


# ---- a league's champions
def champions(lg, items, archive, lab, wp, names, by_item=None):
    """(the league's champions file body, its report lines). items: its Wikidata seasons; archive: its sports/<id>.json (or None);
    lab: Wikidata labels; wp: {wiki: {title: wikitext}}; names: {club id: (en, ar)} from the archive's tables; by_item: {a club's item: its id}"""
    by_item = by_item or {}
    undated = False   # an item the list cannot place (no date, or two items for one season): never complete
    arch = {c["s"]: c for c in ((archive or {}).get("champs") or [])}
    arch_seasons = set((archive or {}).get("seasons") or [])
    seasons, report, void = {}, [], set()   # void: the years whose season ended with no champion (stopped, no title given)
    for it in items:
        s = season_of(it, arch_seasons)
        if not s:   # an item no date and no title places: the list cannot be called complete
            report.append({"lg": lg, "why": "a season item with no date", "item": it["q"]})
            undated = True
            continue
        if s in seasons:   # two items read as one season (a league that changed its calendar): the first kept, said so
            report.append({"lg": lg, "s": s, "why": "two Wikidata items for one season", "items": [seasons[s].get("q"), it["q"]]})
            undated = True   # which one is right is not known: the list is not called complete
            continue
        src, en, arn, wd = [], [], [], None
        none = blank = split = False   # split: one article says no champion, the other names a club
        wins = [w for w in it["win"] if w in lab]
        if len(wins) > 1 and all(same_club(lab[w]["en"], lab[wins[0]]["en"]) for w in wins[1:]):
            wins = wins[:1]   # one club said twice (Paris Saint-Germain the club and its football section)
        if len(wins) == 1:
            wd = wins[0]
            src.append("wikidata"); en.append(lab[wd]["en"]); arn.append(lab[wd]["ar"])
        elif len(wins) != 1 and season_over(it):   # a season under way has no champion, whatever its article's infobox says
            for wiki in ("en", "ar"):
                v = champion_value(field(wp.get(wiki, {}).get(it[wiki]), CHAMP_FIELD[wiki])[1]) if it[wiki] else ""
                if BLANK.search(plain(v)):
                    blank = True
                elif NO_CHAMPION.search(plain(v)):
                    none = True
                elif v and (wiki == "en" or re.search("[ء-ي]", v)):
                    src.append("wikipedia-" + wiki)
                    (en if wiki == "en" else arn).append(v if wiki == "en" else ar_club(v))
            if none and src:   # stopped, says one article; the other names who led that day: no champion is said, and it is no void year either
                split, src, en, arn = en + arn, [], [], []
            elif not src and (none or blank):
                void.add(year_of(s))
        seasons[s] = {"s": s, "start": it["start"], "src": src, "en": [x for x in en if x], "ar": [x for x in arn if x], "wd": wd, "item": True, "split": split, "q": it["q"],
                      "url": [f"https://{w}.wikipedia.org/wiki/" + urllib.parse.quote(it[w].replace(" ", "_")) for w in ("ar", "en") if it[w]]}
    for s, c in arch.items():
        e = seasons.setdefault(s, {"s": s, "start": "", "src": [], "en": [], "ar": [], "wd": None, "item": False, "url": []})
        e["src"].insert(0, "archive"); e["en"].insert(0, c.get("n") or ""); e["arch"] = c
        if c.get("ar"):
            e["ar"].insert(0, c["ar"])
    whole = LISTS.get(lg)
    if whole:   # the list's word stands: over an item that names another club, and for a season written twice (1990-1991 beside 1991)
        void |= set(whole["void"])
        years = {year_of(s) for s in whole["seasons"]}
        for s in [s for s in seasons if s not in whole["seasons"] and (year_of(s) in years | void or year_of(s) < min(years))]:
            report.append({"lg": lg, "s": s, "why": "not in the whole list", "names": seasons.pop(s)["en"]})
        for s, (en, arn, cid) in whole["seasons"].items():
            e = seasons.setdefault(s, {"s": s, "start": "", "src": [], "en": [], "ar": [], "wd": None, "item": False, "url": []})
            if not e["src"] or (club_id(e["en"], e["ar"], names, lg) or by_item.get(e["wd"])) != (cid or None) or not cid and not any(ar_same(x, arn) for x in e["ar"]):
                if e["src"]:
                    report.append({"lg": lg, "s": s, "why": "the whole list names another club", "names": e["en"][:1] + [en]})
                e.update(src=["wikipedia"], en=[en], ar=[arn], wd=None, split=False, url=[whole["url"]], id=cid, arch=None if e.get("arch", {}).get("id") != cid else e.get("arch"))
            else:
                e.update(en=[en], ar=[arn], split=False)   # one source with last year's name does not hold a season the list has
    out, complete = [], True
    for s, e in sorted(seasons.items(), key=lambda kv: (year_of(kv[0]), kv[0]), reverse=True):
        if (lg, s) in STRUCK:
            void.add(year_of(s))
            report.append({"lg": lg, "s": s, "why": "the title was taken away", "names": e["en"]})
            continue
        en = [x for x in e["en"] if x]
        bad = next(((a, b) for i, a in enumerate(en) for b in en[i + 1:] if not same_club(a, b)), None)
        arn = [x for x in e["ar"] if x]
        # every source with its English name: those are compared, a club has more than one Arabic name; the results and the English article together
        # are sure, one Arabic article that names last year's champion does not undo them (R-1013, Raja's title of 2023-24)
        if len(en) < len(e["src"]) and not ("archive" in e["src"] and len(en) > 1):
            bad = bad or next(((a, b) for i, a in enumerate(arn) for b in arn[i + 1:] if not ar_same(a, b)), None)
        cid0 = unique_id(en, names) if en and arn and not e["wd"] else None   # one item's two labels are one club's
        if cid0 and "archive" not in e["src"] and names[cid0][1] and not ar_same(names[cid0][1], arn[0]) and any(ar_same(n[1], arn[0]) for c0, n in names.items() if c0 != cid0):
            bad = bad or (en[0], arn[0])   # the English article names one club, the Arabic one another
        if bad and (lg, s) in SETTLED:
            bad, en, arn = None, [x for x in en if club_id([x], [], names, lg) == SETTLED[(lg, s)]] or en[:1], []
        if bad:
            report.append({"lg": lg, "s": s, "why": "sources disagree", "names": list(bad), "src": e["src"]})
            complete = False
            continue
        if not e["src"]:
            if e["item"]:
                report.append({"lg": lg, "s": s, "why": "sources disagree", "names": e["split"], "src": ["wikipedia"]} if e.get("split") else {"lg": lg, "s": s, "why": "no source names a champion"})
                complete = complete and not e.get("split") and (year_of(s) > dt.date.today().year - 1 or year_of(s) in void)   # the season under way is not a gap, nor one with no champion
            continue
        c = e.get("arch")
        cid = c["id"] if c else e.get("id") or club_id(en, arn, names, lg) or by_item.get(e["wd"])
        row = {"s": s, "en": en[0] if en else "", "ar": (c or {}).get("ar") or (names.get(cid, ("", ""))[1] if cid else "") or (ar_club(arn[0]) if arn else "") or (ours(en[0], lg) if en else ""),
               "src": "+".join(sorted(set(x.split("-")[0] for x in e["src"])))}
        if cid:
            row["id"] = cid
        if e["wd"]:
            row["wd"] = e["wd"]
        if e["url"] and any(x.startswith("wikipedia") for x in e["src"]):
            row["url"] = e["url"]
        for k in ("pts", "gap", "vs", "var", "vn", "score", "legs"):
            if c and k in c:
                row[k] = c[k]
        out.append(row)
    have = {r["s"] for r in out}
    for r in [r for r in out if re.fullmatch(r"\d{4}", r["s"]) and r["src"] == "wikidata" and {f"{year_of(r['s']) - 1}-{r['s']}", f"{r['s']}-{year_of(r['s']) + 1}"} <= have]:
        out.remove(r)   # a year between two seasons is another country's cup (Brazil's Primeira Liga of 2016 and 2017 in Portugal's)
        report.append({"lg": lg, "s": r["s"], "why": "a year between two seasons", "en": r["en"]})
    for r in [r for r in out if re.fullmatch(r"\d{4}", r["s"])]:   # one cup, once under its season and once under the year of its last games (the Nations League's finals)
        two = next((x for x in out if x["s"] == f"{year_of(r['s']) - 1}-{r['s']}"), None)
        if two and ar_key(two["ar"]) and ar_key(two["ar"]) == ar_key(r["ar"]):
            out.remove(r)
            report.append({"lg": lg, "s": r["s"], "why": "the same cup under two seasons", "en": r["en"]})
    years = sorted({year_of(r["s"]) for r in out} | void)
    if any(b - a > 1 for a, b in zip(years, years[1:])):
        complete = False
        report.append({"lg": lg, "why": "a gap in the seasons", "years": [f"{a}-{b}" for a, b in zip(years, years[1:]) if b - a > 1]})
    # a history, not the archive's last seasons: the oldest season named is Wikidata's first item of the league, and older than the archive's
    first_item = min((it["start"] for it in items if it["start"]), default="")
    oldest_arch = min((year_of(s) for s in arch_seasons), default=9999)
    if whole:
        complete = bool(out) and complete and int(out[0]["s"][-4:]) >= dt.date.today().year - 1
    elif undated or not out or not first_item or year_of(out[-1]["s"]) > year_of(first_item) or year_of(out[-1]["s"]) >= oldest_arch:
        complete = False
    body = {"v": V, "id": lg, "complete": complete, "seasons": out}
    held = sorted({r["s"] for r in report if r.get("why") == "sources disagree"}, reverse=True)
    if held:
        body["held"] = held   # the page does not put the archive's champion back for these
    if out:
        body["first"] = out[-1]["s"]
    if complete:
        titles = {}
        for r in out:
            if r.get("id"):
                titles[r["id"]] = titles.get(r["id"], 0) + 1
        # a season whose champion has no id could be one of these clubs under an older name: that club's count is not said
        for r in out:
            if not r.get("id"):
                for cid in [c for c in titles if names.get(c) and r.get("en") and same_club(names[c][0], r["en"])]:
                    titles.pop(cid, None)
        body["titles"] = titles
        if any(not r.get("id") for r in out):   # a champion the archive does not know (a club of long ago): its club's count is still right
            body["unnamed"] = sum(1 for r in out if not r.get("id"))
    return body, report


def _jaccard(a, b):
    wa, wb = words(a), words(b)
    return len(wa & wb) / len(wa | wb) if wa and wb else 0.0


def unique_id(en_names, names):
    """the archive's club id whose name matches these names best: the clubs that share a word are scored by how much of their names they
    share («Real Madrid» is Real Madrid, not Real Betis or Real Sociedad); one club alone with the best score, at least half, else none"""
    scores = {}
    for cid, (n, _) in names.items():
        sc = max((_jaccard(n, x) for x in en_names if n and x), default=0.0)
        if sc > 0:
            scores[cid] = sc
    if not scores:
        return None
    best = max(scores.values())
    top = [cid for cid, sc in scores.items() if sc == best]
    return top[0] if len(top) == 1 and best >= 0.5 else None


# ---- a league's top scorers
# R-1013 top scorers whose one name the sources leave out (an Arabic page then showed Latin letters, an English page Arabic ones)
SCORER_NAMES = {"Mbaye Diagne": "مباي دياني", "Kike García": "كيكي غارسيا", "Esteban Lepaul": "إستيبان لوبول", "Pizzi": "بيتزي",
                "Carnejy Antoine": "كارنيجي أنطوان", "Ibrahim Diomandé": "إبراهيم ديومانديه", "Karim Benzema": "كريم بنزيما",
                "Kylian Mbappé": "كيليان مبابي", "Wissam Ben Yedder": "وسام بن يدر", "Ludovic Blas": "لودوفيتش بلاس",
                "Arkadiusz Milik": "أركاديوش ميليك", "Soufiane Benjdida": "سفيان بنجديدة", "Mabululu": "مابولولو",
                "Wessam Abou Ali": "وسام أبو علي", "Emam Ashour": "إمام عاشور", "Ahmed Yasser Rayan": "أحمد ياسر ريان"}


def scorers(lg, items, archive, lab, wp, ar_of_title, names=None, season_clubs=None):
    """(the league's scorers file body, report lines): the last SCORER_SEASONS seasons that have begun. 4.4: a lone top scorer's club
    («team», the archive's id) when the English season article names one club after him and it is exactly one club of that season's table in
    our archive (season_clubs: {season: {club ids}}; names: {club id: (en, ar)}); else no team"""
    arch_seasons = set((archive or {}).get("seasons") or [])
    recent = [it for it in items if it["start"] and season_over(it)][-SCORER_SEASONS:]   # finished seasons: a top scorer «so far» goes stale in a week
    seasons, report = {}, []
    for it in recent:
        s = season_of(it, arch_seasons)
        found = {}
        if it["ts"] and all(g is not None for _, g in it["ts"]) and len({g for _, g in it["ts"]}) == 1:
            found["wikidata"] = {"n": len(it["ts"]), "goals": it["ts"][0][1],
                                 "top": [{"en": lab.get(q, {}).get("en", ""), "ar": lab.get(q, {}).get("ar", "")} for q, _ in it["ts"]]}
        for wiki in ("en", "ar"):
            v = scorer_value(field(wp.get(wiki, {}).get(it[wiki]), SCORER_FIELD[wiki])[1]) if it[wiki] else None
            if v:
                found[wiki] = {"n": len(v["names"]), "goals": v["goals"],
                               "top": [{"en": t, "ar": ar_of_title.get(t, "")} if wiki == "en" else {"en": "", "ar": x} for t, x in v["names"]]}
        if not found:
            continue
        if len({(f["n"], f["goals"]) for f in found.values()}) > 1:
            report.append({"lg": lg, "s": s, "why": "scorer sources disagree", "found": {k: [f["n"], f["goals"]] for k, f in found.items()}})
            continue
        best = found.get("wikidata") or found.get("en") or found["ar"]
        top = [dict(x) for x in best["top"]]
        if "ar" in found:
            if len(top) == 1 and not top[0]["ar"]:
                top[0]["ar"] = found["ar"]["top"][0]["ar"]
            for x, y in zip(top, found["ar"]["top"]) if len(top) == 1 else ():
                x["ar"] = x["ar"] or y["ar"]
        if "en" in found and best is not found["en"]:
            for x, y in zip(top, found["en"]["top"]):
                x["en"] = x["en"] or y["en"]
        for x in top:
            x["ar"] = name_ar.pick(x["en"], x["ar"]) if x["en"] else x["ar"]   # R-970
            x["goals"] = best["goals"]
        ev = scorer_value(field(wp.get("en", {}).get(it["en"]), SCORER_FIELD["en"])[1]) if it["en"] else None
        cl = scorer_club(field(wp.get("en", {}).get(it["en"]), SCORER_FIELD["en"])[1]) if it["en"] else []
        pool = {c: (names or {})[c] for c in (season_clubs or {}).get(s, ()) if c in (names or {})}
        if len(top) == 1 and ev and len(ev["names"]) == 1 and len(cl) == 1 and pool:
            team = unique_id([cl[0][0], cl[0][1]], pool)
            if team:
                top[0]["team"] = team
        seasons[s] = {"top": [x for x in top if x["en"] or x["ar"]],
                      "src": [f"https://{w}.wikipedia.org/wiki/" + urllib.parse.quote(it[w].replace(" ", "_")) for w in ("ar", "en") if w in found]
                      + ([f"https://www.wikidata.org/wiki/{it['q']}"] if "wikidata" in found else [])}
    known = {**{x["en"]: name_ar.pick(x["en"], x["ar"]) for x in lab.values() if x.get("en") and x.get("ar")}, **ar_of_title,
             **{x["en"]: x["ar"] for e in seasons.values() for x in e["top"] if x["en"] and x["ar"]}}
    for e in seasons.values():
        for x in e["top"]:
            x["ar"] = x["ar"] or known.get(x["en"], "") or SCORER_NAMES.get(x["en"], "")   # the same player, named in another season or league
            x["en"] = x["en"] or next((en for en, ar in SCORER_NAMES.items() if ar == x["ar"]), "")
    return {"v": V, "id": lg, "lic": "CC BY-SA 4.0", "seasons": seasons}, report


LICENSE = """# Terms of these files

- `champions/`: UrTV's own selection (CC BY 4.0; credit "UrTV data, CC BY 4.0"), from our match archive's results (TheSportsDB's data,
  credit TheSportsDB) and Wikidata (CC0). A season named from a Wikipedia article (`"src"` has `wikipedia`, its address in `"url"`) is
  CC BY-SA 4.0, as the article is.
- `scorers/`: **CC BY-SA 4.0** (https://creativecommons.org/licenses/by-sa/4.0/), from Wikipedia's season articles (each season's
  addresses in `"src"`) and Wikidata (CC0). Changes: the names and goals were read from the articles' infoboxes; an Arabic name may come
  from Wikidata. Reuse them under the same licence, with the same credit.
- `report.json`: the seasons left out and why.
"""


def load_json(p):
    try:
        return json.loads(Path(p).read_text(encoding="utf-8"))
    except (OSError, ValueError):
        return None


def archive_names(adir, lg):
    """{club id: (its English name, its Arabic name)}: the archive's index (every club it keeps, with its leagues), then the league's tables; a cup's or a
    second league's: the first league's clubs too (KIN)"""
    names = archive_names(adir, KIN[lg]) if lg in KIN else {}
    for cid, t in (((load_json(Path(adir) / "index.json") or {}).get("teams")) or {}).items():
        if isinstance(t, dict) and lg in (t.get("leagues") or []) and t.get("en"):
            names[str(cid)] = (t["en"], t.get("ar") or "")
    files = [Path(adir) / f"sports/{lg}.json"] + sorted((Path(adir) / f"sports/{lg}").glob("*.json"))
    for f in files:
        for r in ((load_json(f) or {}).get("table") or []):
            if r.get("id") and r["id"] not in names:
                names[r["id"]] = (r.get("n") or "", r.get("ar") or "")
    return names


def run(args, fetch=http):
    adir, prev, out = Path(args.archive), Path(args.prev), Path(args.out)
    stamp = dt.datetime.now(dt.timezone.utc).replace(microsecond=0).isoformat().replace("+00:00", "Z")
    try:
        items = query_seasons(fetch)
    except (OSError, ValueError, KeyError) as e:
        print("Wikidata's query did not answer: nothing written, the published files stay:", e)
        return 1
    lab = labels(fetch, [w for it in items for w in it["win"]] + [q for it in items for q, _ in it["ts"]])
    today = dt.date.today().isoformat()
    want = {"en": set(), "ar": set()}
    by_lg, names_of = {}, {lg: archive_names(adir, lg) for lg in list(LEAGUES) + [x for x in LISTS if x.isdigit()]}
    by_item, lands = ids_by_item(items, lab, names_of)
    report = [{"lg": it["lg"], "why": "a champion of another land", "item": it["q"], "en": lab[it["win"][0]]["en"]} for it in items if stranger(it, lands)]
    items = [it for it in items if not stranger(it, lands)]
    for it in items:
        by_lg.setdefault(it["lg"], []).append(it)
    for lg, its in by_lg.items():
        recent = [it for it in its if it["start"] and it["start"] <= today][-SCORER_SEASONS - 1:]
        for it in its:
            if it in recent or len(it["win"]) != 1:
                for w in ("en", "ar"):
                    if it[w]:
                        want[w].add(it[w])
    wp = {w: wikitexts(fetch, w, sorted(t)) for w, t in want.items()}
    en_titles = [t for it in items for t, _ in (scorer_value(field(wp["en"].get(it["en"]), SCORER_FIELD["en"])[1]) or {}).get("names", [])]
    ar_of_title = ar_labels_of_titles(fetch, en_titles)
    for lg in sorted(set(LEAGUES) | {x for x in LISTS if x.isdigit()}):
        archive = load_json(adir / f"sports/{lg}.json")
        names = names_of[lg]
        season_clubs = {}   # 4.4 each season's clubs in our archive (its table), for a top scorer's club
        for f in [adir / f"sports/{lg}.json"] + sorted((adir / f"sports/{lg}").glob("*.json")):
            j = load_json(f) or {}
            if j.get("season"):
                season_clubs[str(j["season"])] = {str(r["id"]) for r in (j.get("table") or []) if r.get("id")}
        for kind, (body, rep) in (("champions", champions(lg, by_lg.get(lg, []), archive, lab, wp, names, by_item)),
                                  ("scorers", scorers(lg, by_lg.get(lg, []), archive, lab, wp, ar_of_title, names, season_clubs))):
            report += rep
            old = load_json(prev / f"{kind}/{lg}.json")
            empty = not (body.get("seasons"))
            if empty and old:
                body = old   # nothing found this time: the last good file stays
            elif empty:
                continue
            body = dict(body, updated=stamp)
            if old and {k: v for k, v in old.items() if k != "updated"} == {k: v for k, v in body.items() if k != "updated"}:
                body["updated"] = old.get("updated", stamp)
            p = out / f"{kind}/{lg}.json"
            p.parent.mkdir(parents=True, exist_ok=True)
            p.write_text(json.dumps(body, ensure_ascii=False, separators=(",", ":")) + "\n", encoding="utf-8")
    (out / "report.json").write_text(json.dumps({"updated": stamp, "left_out": report}, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
    (out / "LICENSE.md").write_text(LICENSE, encoding="utf-8")
    print(f"honours: {len(items)} Wikidata seasons, {len(report)} left out (report.json)")
    return 0


def main():
    a = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    a.add_argument("--archive", required=True)
    a.add_argument("--prev", required=True)
    a.add_argument("--out", required=True)
    return run(a.parse_args())


if __name__ == "__main__":
    sys.exit(main())
