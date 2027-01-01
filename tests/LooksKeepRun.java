package sa.urtv.screensaver;
import android.content.*;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
/** For tests/looks_keep_test.py (R-1083, R-1084): the seven ready looks walked on a TV full of the person's own choices, on Prefs itself with a store in memory. args: the 4.3.8 store, an empty folder. */
public final class LooksKeepRun {
  /** what a look may write: its own twelve fields as they are stored, and its own notes. Every other key is the person's */
  static final Set<String> LOOK = new HashSet<>(Arrays.asList("homeLayout", "homeBg", "homeClock", "appsStyle", "homePanel", "greeting", "pillsHidden", "listenPill", "tasksPill", "searchPill",
      "appearance", "nightDim", "panel", "clockSize", "wallDim", "settingsStyle"));
  static final Set<String> NOTES = new HashSet<>(Arrays.asList("preset", "presetCombo", "presetBefore", "presetApplied", "lookPrev", "lookPrevAt", "couchOn", "couchBefore", "homePanelNever",
      "homePanelHidden", "homePanelMine", "fitNote", "settingsStyleBefore", "appearanceTold"));
  static final String[] MIXES = {"couch-prayers", "clean-icons", "sport-night", "tv-glass"};
  static int n;
  static String bad = "";
  static void is(String at, Object got, Object want) { n++; if (!want.equals(got) && bad.length() < 1800) bad += "\n  " + at + ": " + apart(got + "", want + ""); }
  /** from the place the two differ */
  static String apart(String a, String b) { int i = 0; while (i < a.length() && i < b.length() && a.charAt(i) == b.charAt(i)) i++; i = Math.max(0, i - 12); return a.substring(i, Math.min(a.length(), i + 90)) + ", not " + b.substring(i, Math.min(b.length(), i + 90)); }
  static void done(String name) { System.out.println((bad.isEmpty() ? "PASS " : "FAIL ") + name + " (" + n + " checks)" + bad); n = 0; bad = ""; }

  static Map<String, Object> theirs(SaverCardsRun.SP sp) {
    Map<String, Object> m = new TreeMap<>(sp.m);
    m.keySet().removeIf(k -> LOOK.contains(k) || NOTES.contains(k) || k.startsWith("presetMine_"));
    return m;
  }
  /** what both apps' pages are told, without what a look draws */
  static String told(Prefs p) { return p.fragment().replaceAll("(^|&)(panel|week|panel2|taskspill|searchpill|nightdim|clocksize|walldim|rows|islam)=[^&]*", ""); }
  static String home(Prefs p) { StringBuilder b = new StringBuilder(); for (String f : Prefs.PRESET_FIELDS) b.append(f).append('=').append(p.presetField(f)).append(' '); return b + p.settingsStyle() + " " + p.scenePacks() + " " + p.homeRows() + " " + p.fragment(); }

  static void look(String at, Prefs p, SaverCardsRun.SP sp, Map<String, Object> theirs, String told, String[] own, boolean photo, boolean cards) {
    is(at + " their settings", theirs(sp), theirs);
    is(at + " what the pages are told", told(p), told);
    String look = p.preset();
    is(at + " the screensaver's card", p.presetField("saverPanel"), own[9]);
    is(at + " the screensaver's clock", p.presetField("clockSize"), own[10]);
    if (!p.presetCombo().equals("sport-night")) is(at + " the screensaver's night", p.presetField("nightDim"), own[8]);
    is(at + " a darker photo is not made lighter" + p.wallDim(), p.wallDim() >= Integer.parseInt(own[11]), true);
    is(at + " a button they hid stays hidden " + p.pillsHidden(), Arrays.asList(p.pillsHidden().split(",")).containsAll(Arrays.asList(own[6].split("\\|")[0].split(","))), true);
    is(at + " the picture", p.homeBg(), "scenes".equals(own[1]) ? "scenes" : photo || !"couch".equals(look) ? "photos" : "scenes");
    if (cards && p.presetCombo().isEmpty() && Arrays.asList("tv", "couch", "tvos").contains(look)) is(at + " their cards", p.homePanel(), own[4]);
  }

  static void walk(String tv, SaverCardsRun.SP sp, Context c, Map<String, Object> store, boolean photo) {
    sp.m.clear(); sp.m.putAll(store);
    Prefs p = new Prefs(c);
    p.preset(); home(p); told(p);   // what a first start settles
    Map<String, Object> theirs = theirs(sp), all = new HashMap<>(sp.m);
    all.keySet().removeIf(NOTES::contains);
    String told = told(p), home = home(p);
    String[] own = new String[Prefs.PRESET_FIELDS.length];
    for (int i = 0; i < own.length; i++) own[i] = p.presetField(Prefs.PRESET_FIELDS[i]);
    for (String k : Prefs.PRESETS) { p.chooseLook(k, false); look(tv + " " + k, p, sp, theirs, told, own, photo, true); }
    List<String> keys = new ArrayList<>(Arrays.asList(Prefs.PRESETS));
    keys.addAll(Arrays.asList(MIXES));
    for (String x : keys) for (String y : keys) for (int none = 0; none < 2; none++) {
      p.chooseLook(x, none == 1 && Prefs.fullDesign(x)); look(tv + " " + x, p, sp, theirs, told, own, photo, none == 0);
      p.chooseLook(y, false); look(tv + " " + x + ", " + y, p, sp, theirs, told, own, photo, none == 0);
      p.chooseLook("tv", false);
      is(tv + " " + x + ", " + y + " and back: the home as it was", home(p), home);
      for (Map.Entry<String, Object> e : all.entrySet()) is(tv + " " + x + ", " + y + " and back: " + e.getKey(), sp.m.get(e.getKey()), e.getValue());
    }
    p.setPreset("tv");   // saver.sh and «ابدأ بـ» ← «كامل», with no look on: there is nothing to give back
    is(tv + " «تلفزيونك» again, on it already", home(p), home);
    p.setPreset("tv-glass"); p.setPreset("tv");
    is(tv + " and after a mix on it", home(p), home);
  }

  static String text(SaverCardsRun.SP sp) { return SettingsCopyRule.encode(sp.m); }
  static Prefs fill(SaverCardsRun.SP sp, Context c, Object... kv) {
    sp.m.clear(); sp.m.put("cityName", "الرياض"); sp.m.put("settings_copy_tried", true);
    for (int i = 0; i < kv.length; i += 2) sp.m.put((String) kv[i], kv[i + 1]);
    return new Prefs(c);
  }
  /** R-1935: a file of 4.4 with the cards on, restored while a look had turned them on here: they are the person's now */
  static void p0(SaverCardsRun.SP sp, Context c) {
    Prefs p = fill(sp, c, "partsOff", "duas"); p.preset(); String then = text(sp);
    p = fill(sp, c); p.applyStart("couch"); p.chooseLook("sport", false);
    SettingsCopy.applyBackup(c, sa.urtv.home.LooksBackupRun.copy(then, text(sp), true));
    p = new Prefs(c); p.chooseLook("calm", false); is("restored parts stay with any look", p.partsOff(), "duas");
  }
  /** R-1115: a backup comes back to a TV with a look on, or brings one: the restored home is what «تلفزيونك» gives back, whatever look is chosen in between */
  static void restored(SaverCardsRun.SP sp, Context c) {
    Object[] home = {"homePanel", "prayers,verse", "panel", "tasks", "greeting", false, "clockSize", "small", "appearance", "light"};
    for (int older = 0; older < 2; older++) for (String on : new String[] {"couch", "tvos", "family", "couch-prayers"}) for (String to : new String[] {"calm", "couch", "tvos", "clean", "tv-glass"}) {
      String at = (older == 1 ? "an older file, " : "") + "a TV on " + on + ", then " + to;
      Prefs p = fill(sp, c, home); p.preset(); String then = text(sp), want = home(p);
      p = fill(sp, c, "homePanel", "stocks"); p.setPreset(on); p.setPanel("verse"); p.setClockSize("medium"); p.setPreset("calm"); p.setPreset(on);
      is(at + ": taken", SettingsCopy.applyBackup(c, sa.urtv.home.LooksBackupRun.copy(then, text(sp), older == 1)) > 0, true);
      p = new Prefs(c); is(at + ": the restored home", home(p), want);
      p.setPreset(to); p.setPreset("tv"); is(at + " and back", home(p), want);
    }
    done("a backup of an ordinary home restored on a TV with a look on: that home stays theirs");
    for (int older = 0; older < 2; older++) for (String on : new String[] {"couch", "tvos", "sport"}) for (String to : new String[] {"family", "calm", "clean"}) {
      String at = (older == 1 ? "an older file " : "a file ") + "of " + on + ", then " + to;
      Prefs p = fill(sp, c, home); p.preset(); String want = home(p); p.setPreset(on); String then = text(sp), look = home(p);
      p = fill(sp, c); is(at + ": taken", SettingsCopy.applyBackup(c, sa.urtv.home.LooksBackupRun.copy(then, text(sp), older == 1)) > 0, true);
      p = new Prefs(c); is(at + ": the look it was made with", p.preset() + " " + home(p), OneLook.now(on) + " " + look);
      p.setPreset(to); p.setPreset("tv");
      if (older == 0) is(at + " and back", home(p), want);
      else is(at + " and back: the usual home, never the look's own", p.homeLayout() + " " + p.homeBg() + " " + p.homeClock() + " " + Prefs.appsWay(p.appsStyle()), "classic photos plain tiles");
    }
    p0(sp, c);
    Prefs p = fill(sp, c, home); String then = text(sp); p.setPreset("couch");
    is("the look's notes are not counted as changes", sa.urtv.home.LooksBackupRun.lines(then, text(sp)).contains("الشكل والشاشة الرئيسية"), true);
    done("a backup made with a look on, restored on a clean TV: «تلفزيونك» is the person's home, not the look's");
  }
  /** R-1116, R-1117: what an older 4.4 left on the TV */
  static void older(SaverCardsRun.SP sp, Context c) {
    for (String on : new String[] {"couch", "tvos", "family", "clean"}) {
      Prefs p = fill(sp, c, "homePanel", "verse", "presetMine_" + on, "saverPanel=tasks\nclockSize=small\nnightDim=false\n");
      p.setPreset(on);
      is(on + ": the screensaver they made on it", p.panel() + " " + p.clockSize() + " " + p.nightDim(), "tasks small false");
      p.setPreset("tv"); is(on + ", then the usual look", p.panel() + " " + p.clockSize() + " " + p.nightDim(), "tasks small false");
      p = fill(sp, c, "homePanel", "verse", "panel", "stocks", "clockSize", "medium", "presetMine_" + on, "saverPanel=tasks\nclockSize=small\n");
      p.setPreset(on); is(on + ": another chosen since", p.panel() + " " + p.clockSize(), "stocks medium");
    }
    done("a screensaver card, clock size and night an older 4.4 kept beside a look are theirs again with it, never over a newer choice");
    for (String to : new String[] {"family", "calm", "tvos", "clean"}) {
      Prefs p = fill(sp, c, "homePanel", "stocks", "panel", "tasks", "appearance", "light", "homeLayout", "couch", "homeBg", "scenes", "homeClock", "glass", "appsStyle", "icons", "couchOn", true, "couchBefore", "classic,photos,plain,tiles");
      is("the early switch reads as", p.preset(), "couch");
      p.setPreset(to); p.setPreset("tv");
      is("the early «شكل كنبة», then " + to, p.homeLayout() + " " + p.homeBg() + " " + p.homePanel() + " " + p.panel() + " " + p.appearance() + " " + p.wallDim() + " " + p.nightDim(), "classic photos stocks tasks light " + fill(sp, c).wallDim() + " true");
    }
    done("a TV of the early «شكل كنبة» keeps its cards, its screensaver and its light");
  }

  /** R-1935: a look chosen brings the parts it is made of, and takes them back when it is left */
  static void parts(SaverCardsRun.SP sp, Context c) {
    Prefs p = fill(sp, c);
    p.applyStart("couch");
    is("the start رَحب", p.partsOff(), "matches,cards");
    p.chooseLook("sport", false); is("sport has its parts", p.partsOff(), "");
    p.chooseLook("family", false); is("then family: the matches are off again", p.partsOff(), "matches");
    p.chooseLook("calm", false); is("calm", p.partsOff(), "matches");
    p.chooseLook("couch", false); is("back on رَحب: as the start left it", p.partsOff(), "matches,cards");
    p.chooseLook("sport", false); p.restorePreviousLook(); is("the look before, put back", p.partsOff(), "matches,cards");
    p.setCombo("sport-night"); is("a mix too", p.partsOff(), "");
    p.setPreset("tv"); is("and the usual look", p.partsOff(), "matches,cards");
    p.chooseLook("sport", false); p.setPartOff("cards", false); p.chooseLook("tv", false);
    is("a part the person set since stays as they set it", p.partsOff(), "matches");
    p.chooseLook("sport", false); p.setPartOff("matches", true); is("turned off on the look itself: off", p.partsOff(), "matches");
    p.chooseLook("sport", false); is("the look chosen again: whole", p.partsOff(), "");
    p = fill(sp, c, "partsOff", "prayer,markets", "preset", "tv");
    p.chooseLook("family", false); is("family brings the prayers, never the markets", p.partsOff(), "markets");
    String[] seen = p.lookOf("sport"); is("the preview of sport says the same", seen[8] + "|" + seen[7], "prayer,markets|0");
    p.chooseLook("couch", false); p.setPartsOff("matches,cards"); p.chooseLook("sport", false); p.setPartsByHand("duas"); is("the parts' page, one other part off", p.partsOff(), "duas");
    p.chooseLook("couch", false); is("the look's own parts still go with it", p.partsOff(), "matches,cards,duas");
    p.setPartsOff(""); p.chooseLook("tv", false);
    p.applyStart("sport"); is("a start sets its own parts", p.partsOff(), "markets,games,duas");
    p.chooseLook("tv", false); is("and they stay", p.partsOff(), "markets,games,duas");
    done("parts: a look is never shown without what it is made of, and leaves them as they were");
  }

  /** R-1943: the look that is on, tried in the panel, is the home as OK on it leaves it: the person's own cards and order, only its layout its own */
  static void triedNow(SaverCardsRun.SP sp, Context c) {
    Prefs p = fill(sp, c, "homePanel", "stocks");
    p.setPreset("couch"); p.setLookPart("cards", "cuppath,fasting"); p.setLookPart("clock", "plain");
    String[] v = p.lookOf("couch"); is("رَحب on, tried: the person's cards", v[5], "cuppath,fasting"); is("and clock", v[2], "plain");
    p.setLookPart("layout", "classic"); is("its own layout comes back, as with OK", p.lookOf("couch")[0], "couch");
    p.chooseLook("couch", false); v = p.lookOf("couch");
    is("OK on it changes nothing that was seen", v[0] + " " + v[2] + " " + v[5], p.homeLayout() + " " + p.homeClock() + " " + p.homePanel());
    String other = p.lookOf("family")[5]; p.chooseLook("family", false); is("another look tried is what OK on it makes", other, p.homePanel());
    is("رَحب from there: the person's cards still", p.lookOf("couch")[5], "cuppath,fasting");
    done("the look that is on, tried in the panel, keeps what the person changed");
  }

  public static void main(String[] a) throws Exception {
    final SaverCardsRun.SP sp = new SaverCardsRun.SP();
    final File files = new File(a[1]);
    Context c = new ContextWrapper(null) {
      public SharedPreferences getSharedPreferences(String n, int m) { return sp; }
      public void sendBroadcast(Intent i) { }
      public String getPackageName() { return "sa.urtv.screensaver"; }
      public Context getApplicationContext() { return this; }
      public File getFilesDir() { return files; }
      public Object getSystemService(String n) { return null; }
    };
    NetLog.logger = (m, r, h) -> { };
    Map<String, Object> old = new HashMap<>();
    Map<String, String> read = new LinkedHashMap<>();
    for (String l : Files.readAllLines(Paths.get(a[0]), StandardCharsets.UTF_8)) {
      if (l.startsWith("#")) { int eq = l.indexOf('='); if (eq > 0 && l.indexOf(' ') < 0) read.put(l.substring(1, eq), l.substring(eq + 1)); continue; }
      String[] f = l.split("\t", 3);
      String v = f[2].replace("\\n", "\n").replace("\\t", "\t").replace("\\\\", "\\");
      old.put(f[0], f[1].equals("Boolean") ? (Object) Boolean.valueOf(v) : f[1].equals("Integer") ? (Object) Integer.valueOf(v) : f[1].equals("Long") ? (Object) Long.valueOf(v) : v);
    }
    parts(sp, c); triedNow(sp, c);
    sp.m.clear();
    // the update from 4.3.8, before any look is touched
    sp.m.putAll(old);
    Prefs p = new Prefs(c);
    is("homeLayout", p.homeLayout(), read.get("homeLayout")); is("homePanel", p.homePanel(), read.get("homePanel")); is("greeting", "" + p.greeting(), read.get("greeting"));
    is("buttons", p.pillsHidden() + "|" + p.listenPill() + "|" + p.tasksPill(), read.get("buttons")); is("appearance", p.appearance(), read.get("appearance")); is("nightDim", "" + p.nightDim(), read.get("nightDim"));
    is("panel", p.panel(), read.get("panel")); is("clockSize", p.clockSize(), read.get("clockSize")); is("tweaks", p.tweaks(), read.get("tweaks"));
    is("the look", p.preset() + " " + p.homeBg() + " " + p.homeClock() + " " + p.appsStyle(), "tv photos plain frame");
    done("a TV updated from 4.3.8 reads as it was");

    File photo = new File(files, "own/1.jpg");
    Map<String, Object> football = new HashMap<>(old); football.put("homeLayout", "football");
    // a TV of 4.4, every row of the home and the screensaver chosen, its scenery the person's own choice
    Map<String, Object> now = new HashMap<>(old);
    Object[][] more = {{"homeBg", "scenes"}, {"homeClock", "glass"}, {"appsStyle", "banners"}, {"settingsStyle", "tvos"}, {"greeting_name", "نورة"}, {"scenePacks", "couch"}, {"sceneStay", "60"}, {"sceneByTime", true}, {"glassSize", "130"},
        {"glassRows", "2"}, {"appsAlign", "right"}, {"cardsPlace", "side"}, {"sideCards", "a"}, {"cardSize", "l"}, {"cardCorner", "round"}, {"homeRows", true}, {"searchPill", false}, {"pillsHidden", "center,inputs"}, {"clockFace", "hands"},
        {"nightPics", true}, {"partsOff", "duas"}, {"startSeen", true}, {"goldCard", "21"}, {"formStyle", "dots"}, {"design", "photo"}, {"bar", "prayers"}, {"events", "4668"}, {"leaguesAll", "4668"}, {"appearance", "auto"}};
    for (Object[] m : more) now.put((String) m[0], m[1]);
    now.put("panel", "none");
    Map<String, Object> scenes = new HashMap<>(now), few = new HashMap<>();
    few.put("cityName", "الرياض"); few.put("homePanel", "verse");
    for (int own = 0; own < 2; own++) {
      if (own == 1) { photo.getParentFile().mkdirs(); Files.write(photo.toPath(), new byte[] {1}); }
      String with = own == 1 ? ", with their own photos" : "";
      walk("4.3.8", sp, c, old, own == 1); done("from 4.3.8" + with + ": the seven looks, then every look after every other: nothing of theirs moves, and «تلفزيونك» is the old home exactly");
      walk("4.3.8 football", sp, c, football, own == 1); done("from 4.3.8 with its football home" + with + ": the same");
      walk("4.4", sp, c, scenes, own == 1); done("a TV of 4.4 with every row chosen and the scenery" + with + ": the same");
      Map<String, Object> f = new HashMap<>(few); if (own == 1) f.put("homeMine", "off");
      sp.m.clear(); sp.m.putAll(f); new Prefs(c).setPreset("couch");
      is("couch", new Prefs(c).homeBg() + " " + new Prefs(c).panel(), "scenes none");
      done("a TV that chose neither photos for the home nor a card for the screensaver" + (own == 1 ? " (their photos are not for the home)" : "") + ": the look comes as it is drawn");
    }

    // a change made while a look is on (R-1084)
    for (String on : new String[] {"couch", "tvos", "sport", "family", "calm", "clean", "couch-prayers"}) for (String to : Prefs.PRESETS) {
      sp.m.clear(); sp.m.putAll(few);
      p = new Prefs(c);
      p.setPreset(on);
      p.setPanel("tasks"); p.setClockSize("small"); p.setNightDim(false);
      if (!"clean".equals(on)) { p.setPillHidden("markets", true); p.setTasksPill(false); }
      if (!"clean".equals(on) && !"calm".equals(on)) p.setGreeting(false);
      p.setPreset(to);
      String at = "on " + on + ", then " + to;
      is(at + ": the screensaver they chose", p.panel() + " " + p.clockSize() + " " + p.nightDim(), "tasks small false");
      if (!"clean".equals(on)) is(at + ": the buttons they hid", p.pillHidden("markets") + " " + p.tasksPill(), "true false");
      if (!"clean".equals(on) && !"calm".equals(on)) is(at + ": the greeting", p.greeting(), false);
      if ("clean".equals(on) && "tv".equals(to)) is(at + ": the buttons «صورة وساعة» hid are back", p.pillsHidden() + "|" + p.listenPill(), "|true");
      if (!"tv".equals(to) && !on.startsWith(to)) is(at + " reads as itself", p.presetChanged(), new ArrayList<String>());
    }
    done("the screensaver's card, clock and night, the greeting and the buttons they change on a look are theirs on every look");
    sp.m.clear(); sp.m.putAll(few);
    p = new Prefs(c);
    p.setPreset("couch"); p.setPanel("verse"); p.setPreset("tv"); p.setPreset("couch");
    is("the usual card, chosen on «كنبة»", p.panel(), "verse");
    p.setPreset("tv"); p.setPanel("stocks"); p.setPreset("couch");
    is("another since", p.panel(), "stocks");
    p.setPreset("calm"); p.setHomePanels(new ArrayList<>(Arrays.asList("tasks"))); p.setPreset("tv");
    is("the home's cards of a look stay that look's", p.homePanel(), "verse");
    p.setPreset("calm");
    is("...and come back with it", p.homePanel(), "tasks");
    done("the newest choice wins, and a look's own home cards wait beside it");
    restored(sp, c);
    older(sp, c);
  }
}
