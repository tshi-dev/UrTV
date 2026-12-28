package sa.urtv.screensaver;

import android.content.Context;
import android.os.Bundle;

import java.util.ArrayList;

/** «دور مين؟», this app's part (the page is the home's, TurnActivity): the names this TV already has, offered for the first list. Nothing is kept here and nothing is written; with guests in the house none */
final class TurnPeople {
    private TurnPeople() { }

    /** on a binder thread */
    static Bundle names(Context c) {
        Bundle out = new Bundle();
        if (GuestsMask.on(c)) return out;
        ArrayList<String> names = new ArrayList<>();
        if (HomeStore.on(c)) for (HomePeople.Person p : HomeStore.read(c, HomePeople::all)) add(names, p.name);   // «أرقام البيت»: who is in the house was asked there already
        for (String p : GamePrefs.names(c, "players")) add(names, p);
        for (KhatmaRule.Person p : KhatmaRule.parse(c.getSharedPreferences("settings", Context.MODE_PRIVATE).getString("khatma", "")).people) add(names, p.name);
        add(names, new Prefs(c).greetingName());
        out.putStringArrayList("names", names);
        return out;
    }

    private static void add(ArrayList<String> names, String raw) {
        String n = KhatmaRule.clean(raw), same = HomePeople.same(n);
        if (n.isEmpty()) return;
        for (String o : names) if (HomePeople.same(o).equals(same)) return;
        names.add(n);
    }
}
