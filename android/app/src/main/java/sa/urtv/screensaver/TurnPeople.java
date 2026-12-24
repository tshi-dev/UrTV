package sa.urtv.screensaver;

import android.content.Context;
import android.os.Bundle;

import java.util.ArrayList;
import java.util.List;

/**
 * 4.5 «دور مين؟», this app's part (the page is the home's, TurnActivity): our drawn characters as pictures, from the one engine that draws them (GameArt), and the names this TV already has,
 * offered for the first list. A player of the games comes with the character the games draw for that seat. Nothing is kept here and nothing is written.
 */
final class TurnPeople {
    private TurnPeople() { }

    /** {@code arg} "character/face/width": "picture"; none: "names" and "looks" (-1: no character of their own). On a binder thread */
    static Bundle call(Context c, String arg) {
        Bundle out = new Bundle();
        if (arg != null) {
            String[] a = arg.split("/");
            if (a.length != 3 || !a[0].matches("\\d{1,2}") || !a[1].matches("[a-z]") || !a[2].matches("\\d{1,4}")) return out;
            out.putParcelable("picture", new GameArt(c, null, true).person(Integer.parseInt(a[0]), a[1].charAt(0), Math.min(1200, Integer.parseInt(a[2]))));
            return out;
        }
        if (GuestsMask.on(c)) return out;
        ArrayList<String> names = new ArrayList<>();
        ArrayList<Integer> looks = new ArrayList<>();
        String[] players = GamePrefs.names(c, "players");
        for (int i = 0; i < players.length; i++) add(names, looks, players[i], GamePeople.seat(i));
        for (KhatmaRule.Person p : KhatmaRule.parse(c.getSharedPreferences("settings", Context.MODE_PRIVATE).getString("khatma", "")).people) add(names, looks, p.name, -1);
        add(names, looks, new Prefs(c).greetingName(), -1);
        out.putStringArrayList("names", names);
        out.putIntegerArrayList("looks", looks);
        return out;
    }

    private static void add(List<String> names, List<Integer> looks, String raw, int look) {
        String n = KhatmaRule.clean(raw);
        if (n.isEmpty()) return;
        for (String o : names) if (o.equalsIgnoreCase(n)) return;
        names.add(n);
        looks.add(look);
    }
}
