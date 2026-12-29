#!/usr/bin/env python3
# The adhan and recitation screens (R-1624 to R-1631): nothing on them waits for the screensaver or the disk, no row leads nowhere with guests there, a held arrow is one alarm, a deletion says
# what it is, and a voice that was left is heard again. The scheduler's and the page's own methods are cut out of the source and run.   python3 tests/adhan_screens_test.py
import os, pathlib, re, shutil, subprocess, sys, tempfile

ROOT = pathlib.Path(os.environ.get('URTV_ROOT') or pathlib.Path(__file__).resolve().parent.parent)
HOME = ROOT / 'android/launcher/src/main/java/sa/urtv/home'
T = HOME / 'tilawah'
bad = 0


def check(what, ok, detail=''):
    global bad
    print(('PASS ' if ok else 'FAIL ') + what + ('' if ok else '  -> ' + str(detail)[:300]))
    bad += not ok


def src(name, folder=T):
    p = folder / (name + '.java')
    return p.read_text(encoding='utf-8') if p.exists() else ''


def bare(s):   # without the comments
    return re.sub(r'(?m)(^|\s)//.*$', '', re.sub(r'/\*.*?\*/', '', s, flags=re.S))


def method(s, head):
    i = s.find(head)
    if i < 0:
        return ''
    j = k = s.index('{', i)
    n = 0
    while True:
        n += {'{': 1, '}': -1}.get(s[k], 0)
        k += 1
        if not n:
            return s[i:k]


def run(name, code):
    d = pathlib.Path(tempfile.mkdtemp())
    try:
        (d / (name + '.java')).write_text(code, encoding='utf-8')
        c = subprocess.run(['javac', '-encoding', 'UTF-8', '-d', str(d), str(d / (name + '.java'))], capture_output=True, text=True)
        if c.returncode:
            return 'does not compile: ' + c.stderr[:300]
        r = subprocess.run(['java', '-Xmx64m', '-cp', str(d), name], capture_output=True, text=True, timeout=60)
        return (r.stdout + r.stderr[:300]).strip()
    finally:
        shutil.rmtree(d)


# ---- R-1624, R-1625, R-1626: what is known already draws the page; the asking has a thread
SCREENS = ['IqamaActivity', 'MainActivity', 'PrayerSoundActivity', 'LaterActivity']
for n in SCREENS + ['AdhanVolumeActivity']:
    s = bare(src(n))
    while 'new Thread(' in s:   # what a page does on a thread of its own may ask
        s = s.replace(method(s, 'new Thread('), '')
    asks = re.findall(r'Place\.get\(|PrayerTimes\.(?:today|next)\([^,()]*\)|AudioStore\.(?:list|get)\(|prefs\.playFor\(', s)
    check(f'{n}: neither the screensaver nor the disk is asked while it draws', s and not asks, asks)
for n in SCREENS:
    s = bare(src(n))
    check(f'{n}: asks again on a thread each time it is shown', 'Fresh.look(this,' in method(s, 'void onResume()'))
fresh = bare(src('Fresh'))
worker = fresh[fresh.find('new Thread('):fresh.find('runOnUiThread')]
check('that thread does the asking, and the page is made again only when something changed and it is still there',
      'Place.get(' in worker and 'AudioStore.look(' in worker and re.search(r'known\(app\)\.equals\(was\)\)\s*return', worker) and 'isFinishing()' in fresh and 'isDestroyed()' in fresh)
seen = method(bare(src('Place')), 'static Place seen(')
check('Place.seen: the last good read or the one in the app, nobody is asked', 'kept(' in seen and 'bundled(' in seen and 'get(' not in seen, seen)
prefs = bare(src('Prefs'))
check('Friday on a screen by the known place, at the adhan itself by the real one', 'Place.seen(' in method(prefs, 'int playSeen(') and 'Place.get(' in method(prefs, 'int playFor(Context c, int prayer)'))
store = bare(src('AudioStore'))
look = method(store, 'static List<Item> seen(')
check('AudioStore.seen: no look at a file and no lock that a copy may hold', 'false)' in look and 'synchronized' not in look and re.search(r'if \(!look \|\| file\(c, it\)\.length\(\) > 0\)', store), look)
check('and what plays still looks at the file', 'true)' in method(store, 'static List<Item> list('))

# ---- R-1627: guests
rule = src('GuestsRule', HOME)
main = bare(src('MainActivity'))
for page, kind in [('LaterActivity', 'KIND_LATER'), ('AudioActivity', 'KIND_AUDIO'), ('AdhanPhoneActivity', 'KIND_PHONE')]:
    check(f'{page} closes with guests there, and its row is not shown then',
          page in rule and re.search(r'if \(!sa\.urtv\.home\.GuestsNow\.closes\(MainActivity\.this, ' + page + r'\.class\)\) rows\.add\(new Row\(false, ' + kind + r'\b', main))
now = method(bare(src('GuestsNow', HOME)), 'static boolean closes(')
check('the rows ask the very rule that closes the pages', 'Guests.on(c)' in now and 'GuestsRule.closes(page.getName())' in now, now)
adhan = bare(src('AdhanActivity'))
check('the muezzins\' page: the same for its file row', 'closes(this, AudioActivity.class) ? 0 : 1' in adhan)

# ---- R-1628, R-1629: the phone's page
phone = bare(src('AdhanPhone'))
allow = method(phone, 'static synchronized void allow(')
check('a yes or no for a phone counts at once', re.search(r'putString\("may",.*\.apply\(\)', allow), allow)
check('and is written on a thread, not while the remote waits', re.search(r'new Thread\(.*\.commit\(\)', allow) and allow.count('.commit()') == 1, allow)
gone = phone[phone.find('AudioStore.remove(c, it.id);'):][:160]
check('a deleted recording: the words say it is deleted, not that it can come back', 'S.t("انحذفت: %s", it.name)' in gone and 'changed(' not in gone, gone)

# ---- R-1631: a full list
later = bare(src('LaterActivity'))
check('«لوقت لاحق» is full: it says so', re.search(r'if \(!LaterList\.parse\(prefs\.later\(\)\)\.contains\("a:" \+ it\.id\)\) toast\(', later))

# ---- R-1630: the scheduler's own method: an arrow held for forty steps, then one more step while the first is still at work
s = src('IqamaScheduler')
soon = method(s, 'static void againSoon(')
fields = '\n'.join(re.findall(r'(?m)^    private static final (?:long SETTLE_MS|java\.util\.concurrent\.atomic\.AtomicBoolean COMING).*$', s))
got = run('Held', '''
class Context { Context getApplicationContext() { return this; } }
class Place { static Place get(Context c) { return new Place(); } }
class SystemClock { static void sleep(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { } } }
public class Held {
    static volatile int minutes, alarm; static int runs, now, most;
    static final Object L = new Object();
    static void again(Context c, Place p) {
        int m; synchronized (L) { runs++; now++; most = Math.max(most, now); m = minutes; }
        SystemClock.sleep(m == 40 ? 400 : 5);   // the slow one is not the last
        alarm = m; synchronized (L) { now--; }
    }
''' + (fields + '\n' + soon).replace('android.os.SystemClock', 'SystemClock') + '''
    public static void main(String[] a) throws Exception {
        Context c = new Context();
        for (int i = 1; i <= 40; i++) { minutes = i; againSoon(c); Thread.sleep(3); }
        Thread.sleep(450);   // the reading of 40 is done, its alarm is not set yet
        minutes = 41; againSoon(c);
        Thread.sleep(1300);
        System.out.print(runs + " runs, " + most + " at once, alarm " + alarm);
    }
}''')
check('a held arrow: one run and one more for the later step, never two at once, and the last minutes are the alarm\'s', got == '2 runs, 1 at once, alarm 41', got)

# ---- R-1631: the muezzins' page, its own methods: the rows are gone over with the arrows
got = run('Rows', '''
public class Rows {
    interface R { void run(); }
    static class Soon { R r; void removeCallbacksAndMessages(Object o) { r = null; } void postDelayed(R x, int ms) { r = x; } void wait_() { if (r != null) { R x = r; r = null; x.run(); } } }
    static class P { boolean hearOnFocus() { return true; } }
    Soon soon = new Soon(); P prefs = new P(); int lastHeard = -1; String said = ""; int files = 1;
    void hear(int v) { said += v + " "; }
    int voiceAt(int p) { return 100 + p; }
''' + ''.join(re.findall(r'(?m)^    private static final int LEFT.*$', src('AdhanActivity'))) + '\n' + method(src('AdhanActivity'), 'private int fileRow()') + '\n' + method(src('AdhanActivity'), 'private void hearSoon(') + '''
    static String go(int... rows) { Rows r = new Rows(); for (int p : rows) { r.hearSoon(Math.abs(p)); if (p >= 0) r.soon.wait_(); } return r.said.trim(); }
    public static void main(String[] a) { System.out.print(go(3, 4, 5) + " / " + go(3, 4, 0, 4) + " / " + go(3, 4, -5, 4) + " / " + go(3, 4, 4)); }   // a minus: gone over quickly
}''')
check('the voices: the first row quiet, one that was left is heard again when the arrows come back, one that stays is not doubled', got == '104 105 / 104 104 / 104 104 / 104', got)
click = method(adhan, 'list.setOnItemClickListener(')
check('the file row opens «صوتياتي»: what was tried still counts as tried, so it stops with the page', 0 < click.find('return;') < click.find('heard = false'), click[:300])

print('all passed' if not bad else f'{bad} FAILED')
sys.exit(bool(bad))
