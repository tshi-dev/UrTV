package sa.urtv.home;

import android.content.*;
import android.database.Cursor;

import java.io.ByteArrayInputStream;
import java.util.*;

/** For tests/clean_update_43_test.py: 4.3's clean_mode.xml read by 4.4's own classes, both apps. A line per group: its name, how many cases, ok or the first that is wrong. */
public final class CleanUpdate43Run {
    static final class Store implements SharedPreferences {   // one preferences file
        final Map<String, Object> m = new TreeMap<>();
        @Override public Map<String, ?> getAll() { return new TreeMap<>(m); }
        @Override public String getString(String k, String d) { return m.containsKey(k) ? (String) m.get(k) : d; }
        @Override public boolean getBoolean(String k, boolean d) { return m.containsKey(k) ? (Boolean) m.get(k) : d; }
        @Override public int getInt(String k, int d) { return m.containsKey(k) ? (Integer) m.get(k) : d; }
        @Override public void registerOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l) { }
        @Override public void unregisterOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l) { }
        @Override public Editor edit() {
            final Map<String, Object> w = new TreeMap<>();
            return new Editor() {
                @Override public Editor putString(String k, String v) { w.put(k, v); return this; }
                @Override public Editor putBoolean(String k, boolean v) { w.put(k, v); return this; }
                @Override public Editor putInt(String k, int v) { w.put(k, v); return this; }
                @Override public void apply() { m.putAll(w); }
            };
        }
    }

    static final class App extends Context {
        final Map<String, Store> files = Collections.synchronizedMap(new TreeMap<>());
        App home;   // the settings app: the home it asks
        @Override public SharedPreferences getSharedPreferences(String n, int mode) { return files.computeIfAbsent(n, k -> new Store()); }
        @Override public void sendBroadcast(Intent i) { }
        @Override public ContentResolver getContentResolver() {
            return (u, a, b, c, d) -> new Cursor() {   // NowPlayingProvider «clean_on»: on, factory, prayer
                final List<String> names = Arrays.asList("on", "factory", "prayer");
                @Override public boolean moveToFirst() { return true; }
                @Override public int getColumnIndex(String n) { return names.indexOf(n); }
                @Override public int getInt(int i) { return (i == 0 ? SimpleNow.on(home) : i == 2 && SimpleNow.prayer(home)) ? 1 : 0; }
                @Override public void close() { }
            };
        }
    }

    /** the file as 4.3 leaves it on the TV; null: never chosen, so not in it */
    static String xml(boolean on, String keep, String prayer, String place) {
        StringBuilder b = new StringBuilder("<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>\n    <boolean name=\"on\" value=\"" + on + "\" />\n");
        String[][] all = {{"keep", keep}, {"prayer", prayer}, {"place", place}};
        for (String[] s : all) if (s[1] != null) b.append("    <string name=\"").append(s[0]).append("\">").append(s[1]).append("</string>\n");
        return b.append("</map>\n").toString();
    }

    static App home(String xml) throws Exception {
        App a = new App();
        a.getSharedPreferences("home", 0).edit().putString("fragment", "city=x&off=cards").putBoolean("greeting", true).putInt("dock", 9).apply();   // the person's own: never touched
        if (xml == null) return a;
        org.w3c.dom.NodeList l = javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new ByteArrayInputStream(xml.getBytes("UTF-8"))).getDocumentElement().getElementsByTagName("*");
        Store s = (Store) a.getSharedPreferences("clean_mode", 0);
        for (int i = 0; i < l.getLength(); i++) {
            org.w3c.dom.Element e = (org.w3c.dom.Element) l.item(i);
            s.m.put(e.getAttribute("name"), e.getTagName().equals("boolean") ? (Object) Boolean.valueOf(e.getAttribute("value")) : e.getTextContent());
        }
        return a;
    }

    /** what the home draws the mode from */
    static String seen(App a) {
        return CleanMode.on(a) + " " + CleanMode.look(a) + " [" + CleanKeep.join(CleanKeep.TICKS, CleanMode.ticks(a)) + "] " + CleanMode.prayer(a) + " " + CleanMode.place(a);
    }

    static final Map<String, Integer> count = new LinkedHashMap<>();
    static final Map<String, String> wrong = new HashMap<>();
    static void is(String group, String what, Object want, Object got) { if (!want.equals(got)) wrong.putIfAbsent(group, what + ": wanted " + want + ", got " + got); }
    static void one(String group) { count.merge(group, 1, Integer::sum); }

    static Map<String, Object> only43(App a) { Map<String, Object> m = new TreeMap<>(((Store) a.getSharedPreferences("clean_mode", 0)).m); m.remove("look"); m.remove("on"); return m; }

    public static void main(String[] x) throws Exception {
        String[] names = {"wifi", "greeting", "settings"};
        List<String> keeps = new ArrayList<>(); keeps.add(null);
        for (int k = 0; k < 8; k++) { StringJoiner j = new StringJoiner(","); for (int i = 0; i < 3; i++) if ((k >> i & 1) != 0) j.add(names[i]); keeps.add(j.toString()); }
        for (String keep : keeps) {
            String ticks = keep == null ? "wifi,settings" : keep;   // 4.3's answer for a TV that never opened «تخصيص»
            for (String prayer : new String[] {null, "none", "line", "card"}) for (String place : new String[] {null, "center", "below", "opposite"}) {
                String file = xml(true, keep, prayer, place), p = prayer == null ? "line" : prayer, w = place == null ? "center" : place, rest = " own [" + ticks + "] " + p + " " + w;
                App a = home(file), saver = new App(); saver.home = a;
                Map<String, ?> own = a.getSharedPreferences("home", 0).getAll(); Map<String, Object> was = only43(a);
                int mask = p.equals("none") ? 1 : 2;
                is("after", file, "true" + rest, seen(a)); is("after", file, true, CleanKeep.masks(CleanMode.look(a), "classic"));
                is("after", file, mask, sa.urtv.screensaver.Saver.state(saver)); one("after");
                CleanMode.setOn(a, false);
                is("off", file, "false" + rest, seen(a)); is("off", file, was, only43(a)); is("off", file, own, a.getSharedPreferences("home", 0).getAll()); is("off", file, 2, a.files.size());
                int s = sa.urtv.screensaver.Saver.state(saver);
                is("off", file, 0, s); is("off", file, "", sa.urtv.screensaver.Saver.link(s)); is("off", file, Collections.singleton("hub_seen"), saver.files.keySet()); one("off");
                CleanMode.setOn(a, true);
                is("again", file, "true" + rest, seen(a)); is("again", file, was, only43(a)); is("again", file, mask, sa.urtv.screensaver.Saver.state(saver)); one("again");
                for (String t : names) {
                    App b = home(file);
                    Set<String> now = new LinkedHashSet<>(CleanMode.ticks(b)), start = new LinkedHashSet<>(now);
                    if (!now.remove(t)) now.add(t);
                    CleanMode.setTicks(b, now);
                    StringJoiner j = new StringJoiner(","); for (String n : names) if (start.contains(n) != n.equals(t)) j.add(n);
                    String turned = " own [" + j + "] " + p + " " + w;
                    is("tick", file + t, "true" + turned, seen(b));
                    CleanMode.setOn(b, false); is("tick", file + t, "false" + turned, seen(b));
                    CleanMode.setOn(b, true); is("tick", file + t, "true" + turned, seen(b));
                    CleanMode.setTicks(b, start); is("tick", file + t, "true" + rest, seen(b)); one("tick");
                }
            }
            App a = home(xml(false, keep, null, null));
            is("wasoff", "" + keep, "false own [" + ticks + "] line center", seen(a)); CleanMode.setOn(a, true); is("wasoff", "" + keep, "true own [" + ticks + "] line center", seen(a)); one("wasoff");
        }
        App a = home(null);
        is("fresh", "never", "false new [] line center", seen(a)); one("fresh");
        CleanMode.setOn(a, true); is("fresh", "on", "true new [] line center", seen(a)); one("fresh");
        CleanMode.setOn(a, false); CleanMode.setOn(a, true); is("fresh", "off and on", "true new [] line center", seen(a)); one("fresh");
        CleanMode.setLook(a, "own"); is("fresh", "own", "true own [wifi,settings] line center", seen(a)); one("fresh");
        CleanMode.setLook(a, "new"); is("fresh", "back", "true new [] line center", seen(a)); one("fresh");
        CleanMode.setTicks(a, new LinkedHashSet<>(Arrays.asList("settings", "wifi"))); is("fresh", "ticks", "true new [wifi,settings] line center", seen(a)); one("fresh");
        for (String[] l : new String[][] {{"couch", "false"}, {"tvos", "false"}, {"classic", "true"}, {"football", "true"}}) { is("later", l[0], l[1], "" + CleanKeep.masks("own", l[0])); one("later"); }
        for (Map.Entry<String, Integer> e : count.entrySet()) System.out.println(e.getKey() + " " + e.getValue() + " " + (wrong.containsKey(e.getKey()) ? wrong.get(e.getKey()).replace('\n', ' ') : "ok"));
    }
}
