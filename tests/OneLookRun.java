package sa.urtv.screensaver;
import android.content.*;
import java.io.File;
import java.util.*;
/** For tests/one_look_test.py (R-1561): the look that was «tvOS» becomes «رَحب» once, a TV on «كنبة» gets nothing written, and each choice is one setting. On Prefs itself, with a store in memory. args: an empty folder */
public final class OneLookRun {
  static String bad = ""; static int n;
  static void is(String at, Object got, Object want) { n++; if (!String.valueOf(want).equals(String.valueOf(got))) bad += "\n  " + at + ": " + got + "  (wanted " + want + ")"; }
  static void done(String name) { System.out.println((bad.isEmpty() ? "PASS " : "FAIL ") + name + " (" + n + " checks)" + bad); n = 0; bad = ""; }
  static String all(Prefs p) { StringBuilder b = new StringBuilder(); for (String r : OneLook.ROWS) b.append(p.roomSeen(r)).append(' '); return b.toString().trim(); }

  public static void main(String[] a) throws Exception {
    final SaverCardsRun.SP sp = new SaverCardsRun.SP(); final File files = new File(a[0]);
    Context c = new ContextWrapper(null) {
      public SharedPreferences getSharedPreferences(String n, int m) { return sp; }
      public void sendBroadcast(Intent i) { }
      public String getPackageName() { return "sa.urtv.screensaver"; }
      public Context getApplicationContext() { return this; }
      public File getFilesDir() { return files; }
      public Object getSystemService(String n) { return null; }
    };
    NetLog.logger = (m, r, h) -> { };

    // nobody's screen changes by itself
    for (String cards : new String[] {"", "verse", "nextprayer,stocks", "nextprayer,stocks,weather"}) for (String place : new String[] {null, "row", "one", "side", "none"}) {
      sp.m.clear(); sp.m.put("homeLayout", "couch"); sp.m.put("preset", "couch"); sp.m.put("homeBg", "scenes"); sp.m.put("homeClock", "glass"); sp.m.put("appsStyle", "icons"); sp.m.put("homePanel", cards); if (place != null) sp.m.put("cardsPlace", place);
      Prefs p = new Prefs(c); p.preset(); p.homeLayout();
      is("a TV on it, cards " + cards + " at " + place + ": the home hears", p.roomLine(), "");
      is("...and has none of the new keys", Arrays.stream(OneLook.KEYS).anyMatch(sp.m::containsKey), false);
      is("...its place", p.cardsPlace(), place == null ? "row" : place);
    }
    done("a TV on «كنبة» keeps every setting and the home hears of nothing new");

    // «tvOS» of the betas, once
    for (String place : new String[] {null, "one"}) {
      sp.m.clear(); sp.m.put("homeLayout", "tvos"); sp.m.put("preset", "tvos"); sp.m.put("homeBg", "photos"); sp.m.put("homeClock", "plain"); sp.m.put("homePanel", "nextprayer,stocks"); if (place != null) sp.m.put("cardsPlace", place);
      sp.m.put("settingsStyle", "tvos");
      Prefs p = new Prefs(c);
      is("the look", p.preset() + " " + p.homeLayout(), "couch couch");
      is("the home hears", p.roomLine(), "line=1;clock=natural;bar=fit;");
      is("the rows", all(p), "hidden natural fit  square".replace("  ", "  "));
      is("their photo and cards", p.homeBg() + " " + p.homePanel(), "photos nextprayer,stocks");
      is("the settings page they had", p.settingsStyle(), "tvos");
      p.setRoom("bar", "wide"); p = new Prefs(c);
      is("moved once: what they chose after stays", p.room("bar"), "wide");
      p.setRoom("cards", "shown");
      is("the cards come back where they were", p.cardsPlace(), place == null ? "row" : place);
      is("...and nothing of the line is left", p.roomLine().contains("line"), false);
    }
    done("a TV on «tvOS» moves once: no cards, the natural clock, the fitted bar; its photo, its cards and its settings page stay");

    // R-1766: «tvOS» of the betas not as the look that is on
    final String under = "layout=tvos\nbg=photos\nclock=plain\napps=icons\ncards=nextprayer,stocks\ngreeting=true\nappearance=dark";
    sp.m.clear(); sp.m.put("homeLayout", "football"); sp.m.put("preset", "sport"); sp.m.put("homePanel", "livenow"); sp.m.put("cardsPlace", "one"); sp.m.put("presetBefore", under); sp.m.put("presetApplied", "layout=football");
    Prefs u = new Prefs(c);
    is("their own home under another look: that look stays", u.preset() + " " + u.homeLayout() + " " + u.homePanel(), "sport football livenow");
    u.setPreset("tv"); u = new Prefs(c);
    is("...and back home it has the line, the natural clock and the fitted bar, as it had", u.homeLayout() + " " + u.roomLine() + " " + u.homePanel(), "couch line=1;clock=natural;bar=fit; nextprayer,stocks");
    u.setRoom("cards", "shown"); is("...its cards where they were", u.cardsPlace(), "one");
    sp.m.clear(); sp.m.put("homeLayout", "couch"); sp.m.put("preset", "couch"); sp.m.put("homePanel", "stocks"); sp.m.put("presetBefore", under); u = new Prefs(c); u.preset();
    is("with «رَحب» itself on nothing on the screen changes", u.roomLine() + u.cardsPlace(), "row");
    for (String place : new String[] {null, "one"}) for (String key : new String[] {"tvos", "sport"}) {
      boolean on = "tvos".equals(key);
      sp.m.clear(); sp.m.put("homeLayout", on ? "tvos" : "football"); sp.m.put("preset", key); sp.m.put("homeBg", "photos"); sp.m.put("homePanel", "stocks"); if (place != null) sp.m.put("cardsPlace", place); if (!on) sp.m.put("presetBefore", under);
      StringBuilder w = new StringBuilder("layout=" + (on ? "tvos" : "football") + "\nbg=photos\ncards=stocks");
      for (String k : new String[] {"preset", "presetCombo", "presetBefore", "presetApplied", "cardGlass", "cardsPlace"}) w.append("\n#").append(k).append('=').append(sp.m.containsKey(k) ? String.valueOf(sp.m.get(k)).replace("\n", "\\n") : "\u0000");
      sp.m.put("lookPrev", w.toString());
      u = new Prefs(c); u.preset();
      is("the look before is the one that is on (" + key + ", " + place + "): no «الشكل السابق»", u.hasPreviousLook(), false);
      u.chooseLook("calm", false); sp.m.put("lookPrev", OneLook.moveBefore(w.toString())); u.restorePreviousLook(); u = new Prefs(c);
      if (!on) { u.setPreset("tv"); u = new Prefs(c); }
      is("...from another look it comes back as it was", u.homeLayout() + " " + u.roomLine(), "couch line=1;clock=natural;bar=fit;");
      u.setRoom("cards", "shown"); is("...and its cards at their place", u.cardsPlace(), place == null ? "row" : place);
    }
    done("R-1766: «tvOS» under another look, or as the look before: it comes back with its line, its clock and its bar, once each");

    // one truth for each choice
    sp.m.clear(); sp.m.put("homeLayout", "couch"); sp.m.put("preset", "couch"); sp.m.put("homePanel", "nextprayer,stocks");
    Prefs p = new Prefs(c); is("as the look comes", all(p), "shown tall wide  square"); Map<String, Object> before = new TreeMap<>(sp.m);
    p.setCardsPlace("side"); p.setRoom("cards", "hidden"); is("hidden here is hidden there", p.cardsPlace(), "none");
    p.setRoom("cards", "shown"); is("shown again at their place", p.cardsPlace(), "side");
    p.setCardsPlace("none"); is("hidden there is hidden here", p.room("cards"), "hidden");
    p.setCardsPlace("row"); is("...and back", p.room("cards"), "shown");
    for (String g : OneLook.VALUES[3]) { p.setRoom("glass", g); is("the glass is the cards' own setting", p.cardGlass() + " " + p.room("glass"), g + " " + g); }
    p.setCardGlass("dark"); is("...changed there", p.room("glass"), "dark");
    p.setRoom("clock", "natural"); p.setRoom("icons", "wide"); p.setRoom("bar", "fit"); is("the home hears", p.roomLine(), "clock=natural;bar=fit;icons=wide;glass=1;");
    for (String[] no : new String[][] {{"clock", "round"}, {"bar", ""}, {"colour", "red"}, {"cards", "none"}}) p.setRoom(no[0], no[1]);
    is("a word it does not know changes nothing", p.roomLine(), "clock=natural;bar=fit;icons=wide;glass=1;");
    p.setRoom(OneLook.RESET, "on"); is("«رجّع الأصل»", p.roomLine() + all(p), "shown tall wide  square"); is("R-1730: ...with the cards' glass", p.cardGlass(), "");
    sp.m.put("cardGlass", "clear"); p.setRoom(OneLook.RESET, ""); is("...but one that was chosen in another look stays", p.cardGlass(), "clear");
    done("each choice is one setting, whichever of the places wrote it");
  }
}
