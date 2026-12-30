package sa.urtv.screensaver;
import android.content.*;
import java.io.File;
import java.util.*;
/** For tests/earlier_looks_test.py: «شكلك السابق» on Prefs itself with a store in memory (LookKeep): every way to change a look, going back, a restart, an older version's settings, a backup. args: an empty folder. */
public final class LookKeepRun {
  static int n; static String bad = "";
  static void is(String at, Object got, Object want) { n++; if (!want.equals(got) && bad.length() < 1800) bad += "\n  " + at + ": " + got + "\n    not " + want; }
  static void done(String name) { System.out.println((bad.isEmpty() ? "PASS " : "FAIL ") + name + " (" + n + " checks)" + bad); n = 0; bad = ""; }
  static final long MIN = 60_000L, HOUR = 60 * MIN, T = 1_798_560_000_000L;
  static final Set<String> MINE = new HashSet<>(Arrays.asList("homeLayout", "homeBg", "homeClock", "appsStyle", "homePanel", "greeting", "pillsHidden", "listenPill", "tasksPill", "searchPill", "appearance", "nightDim", "panel", "clockSize",
      "wallDim", "settingsStyle", "settingsStyleBefore", "preset", "presetCombo", "presetBefore", "presetApplied", "lookPrev", "lookPrevAt", "couchOn", "couchBefore", "homePanelNever", "homePanelHidden", "homePanelMine", "fitNote", "appearanceTold",
      "look", "accent", "barPercent", "cardSize", "cardsPlace", "sideCards", "homeSame", "homePacksOn", "scenePacks", "appsAlign"));
  /** what a look must never touch */
  static Map<String, Object> theirs(SaverCardsRun.SP sp) { Map<String, Object> m = new TreeMap<>(sp.m); m.keySet().removeIf(k -> MINE.contains(k) || k.startsWith("presetMine_") || k.startsWith("lookKept_")); return m; }
  static String home(Prefs p) { StringBuilder b = new StringBuilder(p.preset() + "/" + p.presetCombo() + " "); for (String f : Prefs.PRESET_FIELDS) b.append(f).append('=').append(p.presetField(f)).append(' ');
    return b + p.look() + " " + p.accent() + " " + p.barPercent() + " " + p.cardSize() + " " + p.cardsPlace() + " " + p.scenePacks() + " " + p.homePhotosSame() + " " + p.presetChanged(); }
  static Prefs fill(SaverCardsRun.SP sp, Context c, Object... kv) {
    sp.m.clear(); LookKeep.forget(); sp.m.put("cityName", "الرياض"); sp.m.put("settings_copy_tried", true); sp.m.put("cityLat", "24.7"); sp.m.put("teams", "الهلال"); sp.m.put("tasks", "[]"); sp.m.put("keyApp_netflix", "x.y"); sp.m.put("adhanLead", 5); sp.m.put("parentalNote", "locked");
    for (int i = 0; i < kv.length; i += 2) sp.m.put((String) kv[i], kv[i + 1]);
    return new Prefs(c);
  }
  static String names(Prefs p, long at) { StringBuilder b = new StringBuilder(LookKeep.name(LookKeep.now(p))); for (LookHistory.Was w : LookKeep.shown(p, at)) b.append(" ").append(LookKeep.name(w.look)); return b.toString().replace("صورة وساعة", "صورة"); }
  static LookHistory.Was at(Prefs p, int i, long t) { return LookKeep.shown(p, t).get(i); }

  public static void main(String[] a) throws Exception {
    final SaverCardsRun.SP sp = new SaverCardsRun.SP();
    final File files = new File(a[0]);
    Context c = new ContextWrapper(null) {
      public SharedPreferences getSharedPreferences(String n, int m) { return sp; } public void sendBroadcast(Intent i) { } public String getPackageName() { return "sa.urtv.screensaver"; }
      public Context getApplicationContext() { return this; } public File getFilesDir() { return files; } public Object getSystemService(String n) { return null; }
    };
    NetLog.logger = (m, r, h) -> { };

    // one, two, three changes, each by another way, and back
    Prefs p = fill(sp, c, "homePanel", "stocks,nextmatch", "greeting", false, "accent", "gold", "wallDim", 20);
    Map<String, Object> theirs = theirs(sp);
    String own = home(p); LookKeep.note(p, T);
    p.setPreset("couch"); String couch = home(p); LookKeep.note(p, T + HOUR);
    p.setLookPart("clock", "plain"); String part = home(p); LookKeep.note(p, T + 2 * HOUR);
    p.setHomePanels(new ArrayList<>(Arrays.asList("verse", "tasks"))); String cards = home(p); LookKeep.note(p, T + 3 * HOUR);   // a card held on the home (the phone page writes the same)
    is("three changes", LookKeep.shown(p, T + 3 * HOUR).size(), 3);
    LookKeep.back(p, at(p, 0, T + 4 * HOUR).look, T + 4 * HOUR); is("one back", home(p), part);
    LookKeep.back(p, at(p, 0, T + 4 * HOUR).look, T + 4 * HOUR); is("and forward", home(p), cards);
    LookKeep.back(p, at(p, 2, T + 4 * HOUR).look, T + 4 * HOUR); is("to the first", home(p), own);
    LookKeep.back(p, at(p, 0, T + 4 * HOUR).look, T + 4 * HOUR); is("and the last again", home(p), cards);
    LookKeep.back(p, at(p, 2, T + 4 * HOUR).look, T + 4 * HOUR); is("the ready look as it came", home(p), couch);
    is("nothing else on the TV moved", theirs(sp), theirs);
    p.setPreset("tv"); is("«تلفزيونك» after all that is the person's own home", home(p), own);
    done("changed one, two, three times by a ready look, a row and a card, and back each way: exactly the look it was, and the city, the teams, the adhan, the keys and the locks are not touched");

    // ten small tries in one sitting, a restart in the middle
    p = fill(sp, c, "homePanel", "stocks"); own = home(p); LookKeep.note(p, T);
    int i = 0;
    for (String k : new String[] {"couch", "tvos", "sport", "family", "calm", "clean", "couch", "couch-prayers", "sport", "family"}) { p.setPreset(k); LookKeep.note(p, T + HOUR + i++ * 5 * MIN); if (i == 5) { LookKeep.forget(); p = new Prefs(c); } }
    is("ten tries", names(p, T + 3 * HOUR), "إسلامي تلفزيونك");
    LookKeep.back(p, at(p, 0, T + 3 * HOUR).look, T + 3 * HOUR); is("and the home before them", home(p), own);
    done("ten tries five minutes apart, the app started again in the middle: one step, and the home from before them comes back");

    // a restart and a long sleep: what was changed while nobody wrote it down is found
    p = fill(sp, c); LookKeep.note(p, T); p.setPreset("sport");
    LookKeep.forget(); p = new Prefs(c); LookKeep.note(p, T + 9 * HOUR);
    is("found at the next start", names(p, T + 9 * HOUR), "الملعب تلفزيونك");
    LookKeep.forget(); is("after a restart the list is as it was", names(new Prefs(c), T + 20 * HOUR), "الملعب تلفزيونك");
    done("a process that was killed before it wrote, a restart and a night of standby lose nothing");

    // every look from every other, with the home and the screensaver changed in between
    List<String> keys = new ArrayList<>(Arrays.asList(Prefs.PRESETS)); for (String[] m : Prefs.COMBOS) keys.add(m[0]);
    for (String x : keys) for (String y : keys) for (int never = 0; never < 2; never++) {
      if (x.equals(y)) continue;
      p = never == 1 ? fill(sp, c) : fill(sp, c, "homePanel", "hourly,tasks,album", "panel", "stocks", "homeBg", "scenes");
      String at = x + " then " + y + (never == 1 ? ", no card ever chosen" : "");
      p.setPreset(x); String first = home(p), st1 = p.settingsStyle(); LookKeep.forget(); LookKeep.note(p, T);
      p.setPreset(y); String second = home(p), style2 = p.settingsStyle(); LookKeep.note(p, T + HOUR);
      LookKeep.back(p, at(p, 0, T + 2 * HOUR).look, T + 2 * HOUR); is(at + " and back", home(p), first); is(at + ": the settings screen", p.settingsStyle(), st1);
      LookKeep.back(p, at(p, 0, T + 2 * HOUR).look, T + 2 * HOUR); is(at + ", back and forward", home(p), second); is(at + ": the settings screen again", p.settingsStyle(), style2);
      LookKeep.note(p, T + 3 * HOUR); is(at + ": reading it again makes no step", LookKeep.shown(p, T + 3 * HOUR).size() <= 2, true);
      String usual = never == 1 ? "none" : "hourly,tasks,album";
      p.setPreset("tv"); is(at + ": «تلفزيونك» keeps the person's cards", p.homePanel(), usual);
      if (never == 1 && !x.equals("tv-glass") && !y.equals("tv-glass")) is(at + ": still none ever chosen, the next full design brings its own", sp.m.containsKey("homePanel"), false);
    }
    done("every look and mix from every other and back twice: the same home, and the settings screen of a full design comes and goes with it");

    // the screensaver's card, clock and night chosen since are the person's (R-1084), also in a look that comes back
    p = fill(sp, c, "homePanel", "stocks"); LookKeep.note(p, T);
    p.setPreset("couch"); LookKeep.note(p, T + HOUR); is("«كنبة» has no card on the screensaver", p.panel(), "none");
    p.setPreset("tv"); p.setPanel("tasks"); p.setClockSize("small"); LookKeep.note(p, T + 2 * HOUR);
    LookKeep.back(p, at(p, 0, T + 3 * HOUR).look, T + 3 * HOUR);
    is("back on «كنبة»", p.preset() + " " + p.panel() + " " + p.clockSize() + " " + p.presetChanged(), "couch tasks small []");
    p.setPreset("tv"); is("and at home", p.panel() + " " + p.clockSize() + " " + p.homePanel(), "tasks small stocks");
    p = fill(sp, c, "homePanel", "stocks"); LookKeep.note(p, T); p.setPreset("couch"); LookKeep.note(p, T + HOUR);
    LookKeep.back(p, at(p, 0, T + 2 * HOUR).look, T + 2 * HOUR); p.setHomePanels(new ArrayList<>(Arrays.asList("album"))); LookKeep.note(p, T + 3 * HOUR);
    LookKeep.back(p, at(p, 1, T + 4 * HOUR).look, T + 4 * HOUR); is("couch again", p.preset(), "couch");
    p.setPreset("tv"); is("the person's own home under it is the last one they made", p.homePanel(), "album");
    done("a card, a clock or a night the person chose for the screensaver since stays, and «تلفزيونك» is their newest home");

    // an older version's settings: the first update
    p = fill(sp, c, "homePanel", "stocks,verse"); own = home(p); String style = p.settingsStyle(); p.setPreset("tvos"); LookKeep.forget(); LookKeep.note(p, T);
    is("a look on, the own home under it", names(p, T), "رَحب تلفزيونك"); is("and no «when» for it", at(p, 0, T).left, 0L);
    LookKeep.back(p, at(p, 0, T).look, T); is("which comes back whole", home(p) + p.settingsStyle(), own + style);
    p = fill(sp, c, "homePanel", "stocks", "panel", "tasks", "homeLayout", "couch", "homeBg", "scenes", "homeClock", "glass", "appsStyle", "icons", "couchOn", true, "couchBefore", "classic,photos,plain,tiles");
    LookKeep.note(p, T); is("the early «شكل كنبة»", names(p, T), "رَحب تلفزيونك");
    LookKeep.back(p, at(p, 0, T).look, T); is("and the home under it", p.homeLayout() + " " + p.homeBg() + " " + p.homePanel() + " " + p.panel(), "classic photos stocks tasks");
    p = fill(sp, c); LookKeep.note(p, T); is("a TV with no look on has nothing before", LookKeep.shown(p, T).size(), 0);
    done("the first update: the look of now is the first kept, the person's own home the one before it");

    // «الصلوات» of before 29 Dec
    p = fill(sp, c, "homePanel", "stocks"); p.setPreset("family"); is("the new one", p.homePanel(), Prefs.ISLAM_CARDS);
    p.setHomePanels(new ArrayList<>(Arrays.asList("prayerrow"))); sp.m.put("presetApplied", ((String) sp.m.get("presetApplied")).replace(Prefs.ISLAM_CARDS, "prayerrow"));
    is("an updated TV keeps the prayers alone", new Prefs(c).homePanel(), "prayerrow"); p.chooseLook("family", false); is("OK on it brings the ayah and the khatma", p.homePanel(), Prefs.ISLAM_CARDS);
    p.setHomePanels(new ArrayList<>(Arrays.asList("prayerrow"))); p.chooseLook("family", false); is("the person's own change of the new one stays", p.homePanel(), "prayerrow");
    done("«إسلامي» on a TV that had «الصلوات»: nothing grows by itself, OK does it");

    // «رَحب» with its cards hidden, chosen again with «خلّ بطاقاتي داخل التصميم» (R-1675): one step back hides them again
    p = fill(sp, c, "homePanel", "stocks,verse"); p.setPreset("couch"); p.setRoom("cards", "hidden"); is("hidden", p.room("cards"), "hidden");
    p.chooseWithCards(); is("the same look again: seen", p.room("cards") + " " + p.preset(), "shown couch");
    p.restorePreviousLook(); is("one step back", p.room("cards") + " " + p.preset(), "hidden couch");
    p.setPreset("clean"); String was = p.preset() + home(p); p.chooseWithCards(); is("from another look: seen", p.room("cards") + " " + p.preset(), "shown couch");
    p.restorePreviousLook(); is("back at the other look, whole", p.preset() + home(p), was); is("and the cards still hidden for «رَحب»", p.cardsPlace(), "none");
    done("cards kept in «رَحب» after they were hidden there: one change, one step back");

    // a card this version does not have
    is("the nearest of its kind", CardFit.standIn("adhkar,stocks", new String[][] {{"stocks"}, {"verse"}, {"nextprayer"}}), "verse,stocks");
    is("no nearest: one every TV fills", CardFit.standIn("gone,stocks", Prefs.PANELS), "nextprayer,stocks");
    is("two gone, one already there", CardFit.standIn("gone,nextprayer,lost", Prefs.PANELS), "hourly,nextprayer,nextmatch");
    is("none stays none", CardFit.standIn("none", Prefs.PANELS), "none");
    p = fill(sp, c, "homePanel", "stocks,verse"); LookKeep.note(p, T); p.setPreset("clean"); LookKeep.note(p, T + HOUR);
    sp.m.put("lookKept_0", ((String) sp.m.get("lookKept_0")).replace("cards=stocks,verse", "cards=gone,verse")); LookKeep.forget();
    LookKeep.back(p, at(p, 0, T + HOUR).look, T + HOUR); is("in a look that comes back", p.homePanel(), "nextprayer,verse");
    done("a card that is gone gives its place to the nearest, never an empty place");

    // a week later, and the words
    p = fill(sp, c, "homePanel", "stocks,nextmatch"); LookKeep.note(p, T);
    String[] ks = {"couch", "tvos", "sport", "calm"}; for (int k = 0; k < ks.length; k++) { p.setPreset(ks[k]); LookKeep.note(p, T + (k + 1) * HOUR); }
    is("this week", names(p, T + 24 * HOUR), "ليل هادئ الملعب رَحب رَحب تلفزيونك"); is("eight days on", names(p, T + 9 * 24 * HOUR), "ليل هادئ الملعب رَحب");
    is("its line", LookKeep.about(at(p, 2, T + 24 * HOUR).look), "رَحب، مع الأسهم والمباريات");
    p.setPreset("clean"); is("no card", LookKeep.about(LookKeep.now(p)), "صورة وساعة، بدون بطاقات");
    p.setPreset("couch-prayers"); is("a mix by its name", LookKeep.about(LookKeep.now(p)), "رَحب + الصلوات، مع الصلوات");
    String two = "preset=tv\ncards=nextprayer,nextmatch", none = "preset=tv\ncards=none", other = "preset=tv\ncards=stocks,verse";
    is("the ready look's own picture where it shows these very cards", LookKeep.standIn(two), "presets/tv.jpg"); is("no cards: a home without any", LookKeep.standIn(none), "presets/tv-none.jpg");
    is("... also where nothing was ever chosen", LookKeep.standIn("preset=tv"), "presets/tv-none.jpg"); is("others: the photo alone", LookKeep.standIn(other), "presets/bg-tv.jpg");
    for (String key : Prefs.PRESETS) { p.setPreset(key); String say = LookKeep.about(LookKeep.now(p)), pic = LookKeep.standIn(LookKeep.now(p)); is(key + ": «no cards» never beside cards (" + pic + ")", !say.endsWith("بدون بطاقات") || pic.matches("presets/(tv-none|clean|bg-\\w+)\\.jpg"), true);
      is(key + ": the picture is there", new java.io.File(System.getProperty("assets"), pic).isFile(), true); }
    done("a week later the two last are there, and each says its look and its cards");

    // what is stored goes in a backup, small
    int most = 0; boolean ok = true;
    for (Map.Entry<String, Object> e : sp.m.entrySet()) if (e.getKey().startsWith("lookKept_")) { String v = (String) e.getValue(); most = Math.max(most, v.length()); ok &= sa.urtv.home.LooksBackupRun.takes(e.getKey(), v); }
    is("every kept look is taken by the backup, the longest " + most, ok && most < 2000, true);
    is("a picture's name says nothing", LookKeep.id(LookKeep.now(p)).matches("[0-9a-f]{16}"), true);
    is("another look, another picture", LookKeep.id(LookKeep.now(p)).equals(LookKeep.id(at(p, 0, T + HOUR).look)), false);
    done("the values go with a backup, the pictures have their own names");
  }
}
