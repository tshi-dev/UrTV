package sa.urtv.screensaver;

import android.content.Context;
import android.content.SharedPreferences;

import java.security.SecureRandom;

/**
 * «أرقام البيت» on this TV (docs/GAMES-NUMBERS.md): the switch, the one offer, and HomePeople in a preferences file of its own. Off until somebody says yes; off keeps what is there and
 * counts nothing, and the games are then exactly as before. No network class may use this one: the home's own phones read a person's name and character from the room, over the TV's own Wi-Fi, and nobody else does.
 * The rooms' server asks from its thread: every step on the people holds the lock.
 */
final class HomeStore {
    private HomeStore() { }

    private static final SecureRandom RND = new SecureRandom();
    private static HomePeople people;

    private static SharedPreferences sp(Context c) { return c.getApplicationContext().getSharedPreferences("homepeople", Context.MODE_PRIVATE); }

    /** the numbers as the home chose them; only the settings and this store ask that */
    static boolean chosen(Context c) { return sp(c).getBoolean("on", false); }
    /** the same, and off while guests are here («وضع الضيوف»): no names of the home, on the TV or on a phone, and nothing counted (R-1226) */
    static boolean on(Context c) { return chosen(c) && !GuestsMask.on(c); }
    /** the first yes takes over the players' names this TV has kept already, with their characters */
    static synchronized void setOn(Context c, boolean on) {
        SharedPreferences.Editor e = sp(c).edit().putBoolean("on", on).putBoolean("asked", true);
        if (on && !sp(c).getBoolean("carried", false)) { of(c).carry(GamePrefs.names(c, "players"), GamePrefs.faces(c, "players"), RND); e.putBoolean("carried", true).putString("people", of(c).save()); }
        e.apply();
        if (on) seats(c);
    }
    /** the offer is made once, whatever the answer */
    static boolean asked(Context c) { return sp(c).getBoolean("asked", false); }
    static void setAsked(Context c) { sp(c).edit().putBoolean("asked", true).apply(); }
    /** two rounds were played to their end: only then is the offer made (NumbersActivity.askNow). Counted while the numbers are off and nobody was asked. */
    static boolean played(Context c) { return sp(c).getInt("rounds", 0) >= 2; }
    static void ended(Context c) { if (!chosen(c) && !asked(c) && !GuestsMask.on(c)) sp(c).edit().putInt("rounds", sp(c).getInt("rounds", 0) + 1).apply(); }
    /** «keep the same name»: said once on the TV */
    static boolean told(Context c) { return sp(c).getBoolean("told", false); }
    static void setTold(Context c) { sp(c).edit().putBoolean("told", true).apply(); }

    private static HomePeople of(Context c) { if (people == null) people = HomePeople.load(sp(c).getString("people", "")); return people; }

    interface Read<T> { T of(HomePeople h); }
    static synchronized <T> T read(Context c, Read<T> r) { return r.of(of(c)); }
    /** a change, kept at once */
    static synchronized <T> T change(Context c, Read<T> r) {
        T v = r.of(of(c)); sp(c).edit().putString("people", of(c).save()).apply(); return v;
    }

    /** kids mode or the family lock is on: the people of the home stay as they are (the home app's last answer) */
    static boolean closed(Context c) { return !AdGate.last(c).free; }
    /** null while the home is closed for changes */
    static synchronized HomePeople.Person add(Context c, String name, String look) { if (closed(c)) return null; return change(c, h -> h.add(name, look, RND)); }
    /** the places of the remote are the names and characters the games read (GamePrefs), so every game shows the people as they are now; a guest's place is empty there */
    static synchronized void seats(Context c) {
        String[] n = new String[GameNames.SLOTS], f = new String[GameNames.SLOTS];
        for (int i = 0; i < n.length; i++) { HomePeople.Person p = of(c).slot(i); n[i] = p == null ? "" : p.name; f[i] = p == null ? "" : p.look; }
        GamePrefs.setNames(c, "players", n); GamePrefs.setFaces(c, "players", f);
    }
    /** the join page's list, "" while the numbers are off */
    static String json(Context c) { return on(c) ? read(c, HomePeople::json) : ""; }
    /** what a room asks when a phone joins; null while the numbers are off: everybody is a guest */
    static PhoneRoom.Homes homes(Context context) {
        final Context c = context.getApplicationContext();
        return !on(c) ? null : new PhoneRoom.Homes() {
            @Override public String[] of(String id) { return !on(c) ? null : read(c, h -> { HomePeople.Person p = h.byId(id); return p == null ? null : new String[] {p.name, p.look}; }); }
            @Override public String add(String name, String look) { HomePeople.Person p = !on(c) ? null : HomeStore.add(c, name, look); return p == null ? "" : p.id; }
        };
    }
    static long evening() { long now = System.currentTimeMillis(); return HomePeople.evening(now, ZoneFix.tvZone().getOffset(now)); }
}
