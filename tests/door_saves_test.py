#!/usr/bin/env python3
"""4.4 What the last door (data.urtv.tv, a copy hours old) may put into a TV's files: never something older over something newer (docs/DATA-HOST.md, R-1402).
The apps' own code runs on a plain JVM (QuizBank, ContentFile and SettingsActivity.fetchCatalogue with small stand-ins for Android) against a server here that
plays the three hosts; the page's loadFx and loadMarkets run in node with a clock of their own, also for how long a card waits when nobody answers (R-1403)."""
import http.server
import json
import os
import re
import shutil
import subprocess
import sys
import tempfile
import threading
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
fails = []


def check(name, ok, detail=""):
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  [{detail}]"))
    if not ok:
        fails.append(name)


def read(p):
    return Path(p).read_text(encoding="utf-8")


# ---------------------------------------------------------------- the page
page = read(ROOT / "src/template.html")


def between(a, b):
    return a + page.split(a, 1)[1].split(b, 1)[0]


js = "\n".join(["const CONFIG = {gold: 'yes', goldCc: 'KW', queueGapMs: 0}, PEGS = {USD: 1}, CC_CUR = {KW: 'KWD'}, store = {}, localStorage = {setItem: (k, v) => { store[k] = v; }, getItem: k => store[k] || null};",
                "let clock = 1e12, id = 0; const timers = []; Date.now = () => clock;",
                "const wait = ms => new Promise(r => timers.push([clock + ms, id++, r]));",
                between("const DATA_OLD = ", "// ---- prices."), between("const MARKET_URL = ", "// GitHub drops cron runs"),
                "let FX = {};", between("async function loadFx(){", "// what a row of the card shows"),
                r"""
let does, first = 0;
globalThis.fetchT = async (u, ms) => {   // a host's answer, or null: silent for as long as it is waited for
  const h = u.startsWith(DATA_DOOR) ? 'd' : u.startsWith(DATA_NEW) ? 'n' : 'o', a = does(h, u);
  if(a === null){ await wait(ms); throw new Error('timeout'); }
  return typeof a === 'number' ? {ok: false, status: a} : {ok: true, status: 200, json: async () => a};
};
const WITH_LINE = true, TICKERS = [{fk: 'A', key: 'A', chg: 'a'}], CARD_STOCKS = [], USES = k => k === 'stocks', isGold = () => false, isSA = () => false, GOLD_SYM = 'GC=F', STOCKS = {}, LS = {stocks: 's'}, MK_LAST = {};
const keepAsking = f => f, sleep = async () => {}, fileQuote = () => null, renderPanel = () => {}, renderSlot = () => {}, saveMarkets = () => {}, paintMkUp = () => {}, paintMarket = () => {};
const directQuote = async () => { first = first || clock; return {p: 1, v: 1, at: clock}; };""",
                between("const loadMarkets = keepAsking(", "const loadStocks = "), "let SCHOOL = null; const DAY_MS = 864e5, SCHOOL_URL = DATA_NEW + 'calendar/sa-school.json', schoolNext = () => {}; CONFIG.cdSchool = 1; CONFIG.cdMore = {};", between("async function loadSchool(){", "\n}\n") + "\n}\n",
                r"""
const run = async p => { let over = false; p = Promise.resolve(p).finally(() => { over = true; }); for(;;){ for(let i = 0; i < 5; i++) await new Promise(r => setImmediate(r)); if(over) return p;
  if(!timers.length) throw new Error('stuck'); timers.sort((a, b) => a[0] - b[0] || a[1] - b[1]); const [t, , r] = timers.shift(); clock = Math.max(clock, t); r(); } };
(async () => {
  const out = {}, H = 3600e3, iso = h => new Date(clock - h * H).toISOString();
  FX = {at: clock - 13 * H, rates: {KWD: 1}}; does = h => h === 'd' ? {updated: iso(37), rates: {KWD: 2}} : 503;
  await run(loadFx()); out.fxOlder = FX.rates.KWD; out.fxOlderKept = store.goldfx || '';
  does = h => h === 'd' ? {updated: iso(1), rates: {KWD: 3}} : 503; await run(loadFx()); out.fxNewer = FX.rates.KWD;
  FX = {at: clock - 13 * H, rates: {KWD: 1}}; does = h => h === 'n' ? {updated: iso(37), rates: {KWD: 4}} : 503; await run(loadFx()); out.fxGitHub = FX.rates.KWD;
  const school = async (had, door) => { SCHOOL = null; store.school = JSON.stringify({at: clock - 49 * H, j: {updated: had, n: 1}}); does = h => h === 'd' ? {updated: door, n: 2} : 503; await run(loadSchool()); return [SCHOOL && SCHOOL.n, JSON.parse(store.school).j.n].join(); };
  out.school = [await school('2026-12-20', '2026-11-27'), await school('2026-11-27', '2026-12-20')].join(' ');
  const silent = async gold => { CONFIG.gold = gold; FX = {}; first = 0; does = () => null; const t = clock; await run(loadMarkets()); return first - t; };
  out.waitGold = await silent('yes'); out.wait = await silent('');
  console.log(JSON.stringify(out));
})().catch(e => { console.error(e); process.exit(1); });"""])
r = subprocess.run(["node", "-e", js], capture_output=True, text=True)
got = json.loads(r.stdout or "{}")
check("R-1402 page: the currencies' rates of the door, older than the ones held, are not taken and not kept", got.get("fxOlder") == 1 and got.get("fxOlderKept") == "", got or r.stderr[-900:])
check("page: newer ones of the door are, and GitHub's are taken as before", got.get("fxNewer") == 3 and got.get("fxGitHub") == 4, got)
check("R-1402 page: the school calendar, two days old here: the door's older one is not taken, its newer one is", got.get("school") == "1,1 2,2", got)
check("R-1403 page: nobody answers: the prices are asked at their own source after 24 s at most, with the currencies too (before the door: 24 s, and 48 s with them)",
      0 < got.get("wait", 0) <= 24000 and 0 < got.get("waitGold", 0) <= 24000, got)

# ---------------------------------------------------------------- the apps
# DataHost.first: the call's deadline D, at least 1 s for the second address and D / 4 for the door on top; before the door D was 24 s
D = re.search(r"DataHost\.cached\(new File\(c\.getCacheDir\(\), \"net\"\), url, TIMEOUT_MS, ([^,]+),", read(ROOT / "android/launcher/src/main/java/sa/urtv/home/MarketFile.java")).group(1)
D = 24000 if D == "2 * TIMEOUT_MS" else int(D.replace("_", ""))
check("R-1403 the home's markets page: with every host silent it goes to its own source within the 25 s it was", D + 1000 + max(2000, D // 4) <= 25000, D)

if not shutil.which("javac"):
    print("SKIP the JVM run: no javac")
else:
    files, asked = {}, []   # (host, path) -> bytes; anything else: 503 (GitHub itself fails)

    class Hosts(http.server.BaseHTTPRequestHandler):
        def do_GET(self):
            _, host, path = self.path.split("/", 2)
            asked.append(host + " " + path)
            body = files.get((host, path))
            self.send_response(404 if body == b"404" else 200 if body else 503)
            self.send_header("Content-Length", str(len(body or b"")))
            self.end_headers()
            self.wfile.write(body or b"")

        def log_message(self, *a):
            pass

    srv = http.server.ThreadingHTTPServer(("127.0.0.1", 0), Hosts)
    threading.Thread(target=srv.serve_forever, daemon=True).start()
    base = f"http://127.0.0.1:{srv.server_address[1]}/"
    SWAP = (("https://raw.githubusercontent.com/tshi-dev/UrTV/", base + "old/"), ("https://raw.githubusercontent.com/tshi-dev/urtv-data/data/", base + "new/"), ("https://data.urtv.tv/", base + "door/"))
    STUBS = {
        "android/content/Context.java": "package android.content; public class Context { public static final int MODE_PRIVATE = 0; public static java.io.File dir; static final SharedPreferences P = new SharedPreferences(); "
        "public java.io.File getFilesDir() { return dir; } public Context getApplicationContext() { return this; } public SharedPreferences getSharedPreferences(String n, int m) { return P; } public Assets getAssets() { return new Assets(); } "
        "public static class Assets { public java.io.InputStream open(String n) throws java.io.IOException { throw new java.io.IOException(n); } } }",
        "android/content/SharedPreferences.java": "package android.content; public class SharedPreferences { final java.util.Map<String, Object> m = new java.util.HashMap<>(); "
        "@SuppressWarnings(\"unchecked\") <T> T g(String k, T d) { return m.containsKey(k) ? (T) m.get(k) : d; } public long getLong(String k, long d) { return g(k, d); } public int getInt(String k, int d) { return g(k, d); } "
        "public boolean getBoolean(String k, boolean d) { return g(k, d); } public String getString(String k, String d) { return g(k, d); } public Editor edit() { return new Editor(); } "
        "public class Editor { public Editor putLong(String k, long v) { m.put(k, v); return this; } public Editor putInt(String k, int v) { m.put(k, v); return this; } public Editor putBoolean(String k, boolean v) { m.put(k, v); return this; } "
        "public Editor putString(String k, String v) { m.put(k, v); return this; } public void apply() { } } }",
        "android/os/SystemClock.java": "package android.os; public class SystemClock { public static long elapsedRealtime() { return System.nanoTime() / 1000000; } }",
        "android/os/Looper.java": "package android.os; public class Looper { public static Looper getMainLooper() { return null; } }",
        "android/os/Handler.java": "package android.os; public class Handler { public Handler(Looper l) { } public boolean post(Runnable r) { return true; } }",
        "org/json/JSONObject.java": "package org.json; public class JSONObject { final String s; public JSONObject(String s) { this.s = s; } public Object getJSONArray(String k) { if (!s.contains(k)) throw new RuntimeException(k); return s; } }",
        "sa/urtv/screensaver/GameBundles.java": "package sa.urtv.screensaver; class GameBundles { static byte[] peekBytes(android.content.Context c, String i) { return null; } }",
        "sa/urtv/screensaver/QuizRoom.java": "package sa.urtv.screensaver; class QuizRoom { static class Q { Q(Object... o) { } } }",
        "sa/urtv/screensaver/GamePackStore.java": "package sa.urtv.screensaver; import android.content.Context; class GamePackStore { static void ensureQuiz(Context c, Object o) { } static java.util.List<GamePacks.Pack> quizPacks(Context c) "
        "{ return new java.util.ArrayList<>(); } static long size(Context c, String i) { return 0; } static long version(Context c, String i) { return 0; } static byte[] read(Context c, String i) { return null; } static void touch(Context c, String i) { } }",
    }
    st = read(APP / "SettingsActivity.java")
    cut = "    static String fetchCatalogue(" + st.split("    static String fetchCatalogue(", 1)[1].split("    static List<String[]> catalogueRows(", 1)[0]
    RUN = """package sa.urtv.screensaver;
import android.content.Context;
import org.json.JSONObject;
import java.io.*;
import java.nio.file.*;
public class DoorSavesRun {
""" + cut + """
    static void quiet() throws Exception { for (int i = 0; i < 400; i++) { boolean busy = false; for (Thread t : Thread.getAllStackTraces().keySet()) busy |= t.getName().equals("quiz-bank") || t.getName().startsWith("content-"); if (!busy) return; Thread.sleep(25); } }
    public static void main(String[] a) throws Exception {
        Context.dir = new File(a[1]);
        Context c = new Context();
        if (a[0].equals("quiz")) { QuizBank.refresh(c); quiet(); System.out.println(c.getSharedPreferences("quiz", 0).getLong("rev", 0)); }
        if (a[0].equals("catalogue")) System.out.println(fetchCatalogue(new File(a[1], "catalogue.json")));
        if (a[0].equals("content")) { ContentFile.refresh(c, "calendar/sa-school.json", "s.json", 0); quiet(); }
    }
}"""
    with tempfile.TemporaryDirectory() as tmp:
        tmp = Path(tmp)
        src = {**STUBS, "sa/urtv/screensaver/DoorSavesRun.java": RUN}
        for n in ("DataHost", "Net", "NetLog", "QuizBank", "QuizBankCheck", "QuizPick", "MiniJson", "Bounded", "ContentFile", "CatalogueLeagues", "GamePacks"):
            src[f"sa/urtv/screensaver/{n}.java"] = read(APP / f"{n}.java")
        for p, t in src.items():
            for x, y in SWAP:
                t = t.replace(x, y)
            (tmp / "src" / p).parent.mkdir(parents=True, exist_ok=True)
            (tmp / "src" / p).write_text(t, encoding="utf-8")
        c = subprocess.run(["javac", "-nowarn", "-encoding", "UTF-8", "-d", str(tmp / "out"), *map(str, (tmp / "src").rglob("*.java"))], capture_output=True, text=True)
        check("the apps' code compiles with the stand-ins", c.returncode == 0, c.stderr[-1500:])

        def go(what, kept=None, age_h=0, **hosts):
            """One fetch on a TV that has `kept` ({name: text}) from age_h hours ago; hosts: {"new:path": body}. -> (what it printed, its files)"""
            d = tmp / "tv"
            shutil.rmtree(d, ignore_errors=True)
            d.mkdir()
            files.clear()
            asked.clear()
            files.update({tuple(k.split(":", 1)): v.encode() for k, v in hosts.pop("at", {}).items()})
            for n, t in (kept or {}).items():
                (d / n).parent.mkdir(parents=True, exist_ok=True)
                (d / n).write_text(t, encoding="utf-8")
                when = (d / n).stat().st_mtime - age_h * 3600
                os.utime(d / n, (when, when))
            r = subprocess.run(["java", "-cp", str(tmp / "out"), "sa.urtv.screensaver.DoorSavesRun", what, str(d)], capture_output=True, text=True, timeout=90)
            return r.stdout.strip() or r.stderr[-600:], {str(p.relative_to(d)): p.read_text(encoding="utf-8") for p in d.rglob("*") if p.is_file() and p.suffix != ".tmp" and "net" not in p.relative_to(d).parts}

        if c.returncode == 0:
            bank = read(ROOT / "assets/quiz/starter.json")
            old = {"old:data-games/quiz/rev.txt": "2027010100", "new:games/quiz/rev.txt": "404"}
            r = go("quiz", at={**old, "old:data-games/quiz/quiz-v2.json": bank})
            check("the quiz: GitHub's newer bank is kept under its revision", r[0] == "2027010100" and r[1].get("quiz-bank.json") == bank, r[0])
            r = go("quiz", at={**old, "door:games/quiz/quiz.json": bank})
            check("R-1402 the quiz: GitHub said a newer revision, both downloads failed: the door's bank, which does not say its own, is not saved under it", r[0] == "0" and "quiz-bank.json" not in r[1], (r[0], list(r[1]), asked))

            cat = lambda t: json.dumps({"updated": t, "leagues": [{"id": "1"}]})   # noqa: E731
            K, D = "2026-12-23T13:36:29Z", "door:football/catalogue/catalogue.json"
            r = go("catalogue", {"catalogue.json": cat(K)}, 48, at={D: cat("2026-12-16T13:36:29Z")})
            check("R-1402 the leagues' list: the door's older one is not taken over the kept one", r == (cat(K), {"catalogue.json": cat(K)}), r)
            r = go("catalogue", {"catalogue.json": cat(K)}, 48, at={D: cat("2026-12-30T13:36:29Z")})
            check("the door's newer one is", "12-30" in r[0] and "12-30" in r[1]["catalogue.json"], r)
            r = go("catalogue", at={D: cat("2026-12-16T13:36:29Z")})
            check("and any when the TV has none", "12-16" in r[0] and "12-16" in r[1].get("catalogue.json", ""), r)
            r = go("catalogue", {"catalogue.json": cat(K)}, 48, at={"new:football/catalogue/catalogue.json": cat("2026-12-16T13:36:29Z")})
            check("GitHub's own is taken as before", "12-16" in r[0], r)

            s = lambda t, n: json.dumps({"v": 1, "updated": t, "n": n})   # noqa: E731
            S, F = "door:calendar/sa-school.json", "content/s.json"
            r = go("content", {F: s("2026-12-20", 1)}, 72, at={S: s("2026-11-27", 2)})
            check("R-1402 a hand-edited file kept for three days, the door's older by its own date: the kept one stays", r[1] == {F: s("2026-12-20", 1)}, r)
            r = go("content", {F: s("2026-12-20", 1)}, 2, at={S: s("2026-12-20", 2)})
            check("the same day in both, the kept one two hours old: it stays", r[1] == {F: s("2026-12-20", 1)}, r)
            r = go("content", {F: json.dumps({"v": 1, "n": 1})}, 72, at={S: json.dumps({"v": 1, "n": 2})})
            check("no date in it, kept for three days: the door's is taken", '"n": 2' in r[1].get(F, ""), r)
    srv.shutdown()

print(f"\n{len(fails)} failed" if fails else "\nall passed")
sys.exit(1 if fails else 0)
