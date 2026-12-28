package sa.urtv.home.tilawah;

import java.util.Arrays;
import sa.urtv.home.IqamaMinutes;

/** For tests/adhan_phone_test.py: the rules of «الجوال والأذان», the iqama's minutes and «لوقت لاحق». One line per case, «name<TAB>ok|bad». */
public final class AdhanPhoneRun {
    static void out(String name, boolean ok) { System.out.println(name + "\t" + (ok ? "ok" : "bad")); }

    public static void main(String[] a) {
        String phone = "0123456789abcdef0123456789abcdef";
        out("off until somebody was asked", AdhanPhoneRule.may("", phone).equals("ask") && AdhanPhoneRule.may(null, "home").equals("ask"));
        String m = AdhanPhoneRule.with(AdhanPhoneRule.with("", phone, true), "home", false);
        out("a yes is this phone's alone; a no is kept", AdhanPhoneRule.may(m, phone).equals("yes") && AdhanPhoneRule.may(m, "home").equals("no") && AdhanPhoneRule.may(m, phone.replace('0', '1')).equals("ask"));
        out("taken back", AdhanPhoneRule.may(AdhanPhoneRule.with(m, phone, false), phone).equals("no") && AdhanPhoneRule.may(AdhanPhoneRule.with(m, phone, null), phone).equals("ask"));
        out("a name that is no phone gets nothing", AdhanPhoneRule.with("", "x;home=y", true).isEmpty() && AdhanPhoneRule.parse("home=z;=y;q").isEmpty());
        out("minutes on the prayer times", AdhanPhoneRule.minutes("0,2,0,0,-1") && AdhanPhoneRule.minutes("20,-20,0,0,0") && !AdhanPhoneRule.minutes("21,0,0,0,0") && !AdhanPhoneRule.minutes("0,0,0,0") && !AdhanPhoneRule.minutes("0,0,0,0,x") && !AdhanPhoneRule.minutes(null));
        out("volumes", AdhanPhoneRule.volumes(",tv,30,0,100") && !AdhanPhoneRule.volumes(",,,,101") && !AdhanPhoneRule.volumes(",,,"));
        out("sounds", AdhanPhoneRule.sounds("v10,v3,silent,f12,") && !AdhanPhoneRule.sounds(",v10,,,") && !AdhanPhoneRule.sounds(",v99,,,") && !AdhanPhoneRule.sounds("loud,,,,"));
        long mb = 1 << 20, free = 2000 * mb;
        out("a big file only at home", AdhanPhoneRule.size(4 * mb, true, 20 * mb, free).equals("too_big_far") && AdhanPhoneRule.size(4 * mb, false, 20 * mb, free).isEmpty() && AdhanPhoneRule.size(2 * mb, true, 20 * mb, free).isEmpty());
        out("the TV's limits", AdhanPhoneRule.size(21 * mb, false, 20 * mb, free).equals("too_big") && AdhanPhoneRule.size(2 * mb, false, 20 * mb, 151 * mb).equals("room"));
        out("a piece fits its envelope", AdhanPhoneRule.PIECE % 3 == 0 && AdhanPhoneRule.PIECE / 3 * 4 + 300 < 4096);
        out("a question goes away by itself", AdhanPhoneRule.fresh(1000, 2000) && !AdhanPhoneRule.fresh(1000, 1000 + AdhanPhoneRule.ASK_MS) && !AdhanPhoneRule.fresh(0, 5) && !AdhanPhoneRule.fresh(2000, 1000));

        out("R-1320: one press back takes only what the phone changed", "0,0,0,0,0".equals(AdhanPhoneRule.back("5,0,0,0,0", "5,0,0,0,0", "0,0,0,0,0")) && ",tv,,,".equals(AdhanPhoneRule.back("30,tv,,,", "30,40,,,", ",,,,")));
        out("and what was set on the TV since stays; nothing left to take back is nothing", AdhanPhoneRule.back("7,0,0,0,0", "5,0,0,0,0", "0,0,0,0,0") == null && AdhanPhoneRule.back("5,0,0,0,0", "", "") == null);
        int[] usual = IqamaMinutes.usual();
        out("the iqama's usual minutes", IqamaMinutes.text(usual).equals("25,20,20,10,20"));
        out("only five whole minutes, 1 to 60", Arrays.equals(IqamaMinutes.parse("30,15,15,5,60"), new int[] {30, 15, 15, 5, 60}) && IqamaMinutes.parse("0,15,15,5,20") == null && IqamaMinutes.parse("61,1,1,1,1") == null
                && IqamaMinutes.parse("1,1,1,1") == null && IqamaMinutes.parse("") == null && IqamaMinutes.parse("a,1,1,1,1") == null);
        out("a step stays inside", IqamaMinutes.step(usual, 0, 50)[0] == 60 && IqamaMinutes.step(usual, 3, -30)[3] == 1 && usual[3] == 10);
        int[] five = {30, 15, 16, 5, 17};
        out("the alarm goes by this home's minutes", IqamaPlan.at(0, 1_000_000, false, five) == 1_000_000 + 30 * 60_000L && IqamaPlan.at(5, 1_000_000, false, five) == 1_000_000 + 17 * 60_000L);
        out("a Friday's Dhuhr has none, the sunrise has none", IqamaPlan.at(2, 1_000_000, true, five) == -1 && IqamaPlan.at(1, 1_000_000, false, five) == -1);
        out("with nothing set it is as before", IqamaPlan.at(4, 1_000_000, false, usual) == IqamaPlan.at(4, 1_000_000, false) && IqamaPlan.at(4, 1_000_000, false, null) == IqamaPlan.at(4, 1_000_000, false));

        long mi = 60_000L, now = 1000 * mi;
        long[] day = {now - 600 * mi, now - 500 * mi, now - 300 * mi, now - 10 * mi, now + 60 * mi, now + 150 * mi};
        out("another city: only an iqama still ahead by its own times is set again", IqamaPlan.waiting(day, now, false, usual) == 3 && IqamaPlan.waiting(day, now + 11 * mi, false, usual) == -1 && IqamaPlan.waiting(day, now + 65 * mi, false, usual) == 4
                && IqamaPlan.waiting(new long[] {0, 0, now - 5 * mi, now + 90 * mi, 0, 0}, now, true, usual) == -1 && IqamaPlan.waiting(new long[] {now - 40 * mi, now, now + mi, now + mi, now + mi, now + mi}, now, false, usual) == -1);
        out("what may be put aside", LaterList.valid("r:maher:36") && LaterList.valid("a:5") && !LaterList.valid("r:maher:115") && !LaterList.valid("r:maher:0") && !LaterList.valid("a:0") && !LaterList.valid("r:a|b:3") && !LaterList.valid(null));
        String l = LaterList.add(LaterList.add(LaterList.add("", "r:maher:36"), "a:5"), "r:maher:36");
        out("in its order, none twice", l.equals("r:maher:36|a:5") && LaterList.first(l).equals("r:maher:36") && LaterList.without(l, "r:maher:36").equals("a:5"));
        String full = "";
        for (int i = 1; i <= 30; i++) full = LaterList.add(full, "a:" + i);
        out("at most twenty", LaterList.parse(full).size() == 20);
        out("a phone's whole list is right or refused", LaterList.whole("") && LaterList.whole("a:5|r:maher:36") && !LaterList.whole("a:5|a:5") && !LaterList.whole("a:5|x") && !LaterList.whole(null));
        out("what does not read is left out", LaterList.parse("x|a:5|r:q").size() == 1 && LaterList.first("") == null);
        out("its parts", LaterList.file("a:5") == 5 && LaterList.file("r:maher:36") == -1 && LaterList.reciter("r:maher:36").equals("maher") && LaterList.surah("r:maher:36") == 36);
    }
}
