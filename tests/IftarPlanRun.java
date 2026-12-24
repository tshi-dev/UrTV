package sa.urtv.home;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

/** For tests/iftar_test.py: IftarPlan.java on tests/iftar_cases.tsv, a whole evening second by second, and the cannon. */
public final class IftarPlanRun {
    private static void out(String name, boolean ok) { System.out.println((ok ? "PASS " : "FAIL ") + name); }

    private static long at(LocalDate d, String clock) { return clock.equals("-") ? 0 : LocalDateTime.of(d, LocalTime.parse(clock)).toInstant(ZoneOffset.ofHours(3)).toEpochMilli(); }

    static String said(long now, long fajr, long maghrib, int month, int lead, int suhoor) {
        int p = IftarPlan.phase(now, fajr, maghrib, month, lead, suhoor);
        String[] names = {"-", "iftar", "last", "after", "suhoor"};
        if (p == IftarPlan.OFF || p == IftarPlan.AFTER) return names[p];
        return names[p] + " " + IftarPlan.digits(IftarPlan.left(now, p == IftarPlan.SUHOOR ? fajr : maghrib), p == IftarPlan.LAST);
    }

    public static void main(String[] args) throws IOException {
        for (String line : Files.readAllLines(Paths.get(args[0]), StandardCharsets.UTF_8)) {
            if (line.isEmpty() || line.startsWith("#")) continue;
            String[] f = line.split("\t", -1);
            LocalDate day = LocalDate.parse(f[0].substring(0, 10));
            String got = said(at(day, f[0].substring(11)), at(day, f[1]), at(day, f[2]), Integer.parseInt(f[3]), Integer.parseInt(f[4]), Integer.parseInt(f[5]));
            out("iftar: " + f[7] + (got.equals(f[6]) ? "" : "  -> " + got + ", wanted " + f[6]), got.equals(f[6]));
        }
        LocalDate day = LocalDate.parse("2027-02-19");
        long fajr = at(day, "05:09"), maghrib = at(day, "17:49");

        // a whole evening as the screen draws it: from one nextSecond to the next, no second is missed or said twice, and 0 is never said
        List<Integer> said = new ArrayList<>();
        long now = maghrib - 15 * 60_000L;
        while (now < maghrib) { said.add(IftarPlan.left(now, maghrib)); now += IftarPlan.nextSecond(now, maghrib); }
        boolean whole = said.size() == 900;
        for (int i = 0; i < said.size(); i++) whole &= said.get(i) == 900 - i;
        out("a whole evening: 900 seconds, each once, 15:00 to 1, and the next change is Maghrib itself", whole && now == maghrib);
        out("a tick that came late catches the clock's own second", IftarPlan.nextSecond(maghrib - 10_300, maghrib) == 300 && IftarPlan.left(maghrib - 10_300, maghrib) == 11);
        out("a clock put forward past Maghrib, or back a day: the line, or nothing", IftarPlan.phase(maghrib + 60_000, fajr, maghrib, 9, 15, 0) == IftarPlan.AFTER && IftarPlan.phase(maghrib - 86_400_000L, fajr, maghrib, 9, 15, 0) == IftarPlan.OFF);

        // the settings' words: only what is offered, and nothing without them
        String on = "city=x&iftar=15&cannon=1&suhoor=30&taraweeh=20:15";
        out("the settings' words are read", IftarPlan.lead(on) == 15 && IftarPlan.suhoor(on) == 30 && IftarPlan.cannonOn(on) && IftarPlan.taraweeh(on).equals("20:15"));
        out("no words: no screen, no suhoor, no cannon, no typed time", IftarPlan.lead("city=x") == 0 && IftarPlan.lead(null) == 0 && IftarPlan.suhoor("") == 0 && !IftarPlan.cannonOn(null) && !IftarPlan.cannonOn("cannon=0") && IftarPlan.taraweeh("x").isEmpty());
        out("a number that is not offered is off, a time that is none is «بعد العشاء»", IftarPlan.lead("iftar=600") == 0 && IftarPlan.lead("iftar=-5") == 0 && IftarPlan.suhoor("suhoor=x") == 0
                && IftarPlan.taraweeh("taraweeh=24:00").isEmpty() && IftarPlan.taraweeh("taraweeh=8:15").isEmpty() && IftarPlan.taraweeh("taraweeh=20:60").isEmpty());

        // R-826: the day that was read is kept for its minute only: a source's times that come later are in the countdown at the next one, as in the adhan's alarm
        long m = maghrib - 5 * 60_000L;
        String kept = IftarPlan.kept(m, "Asia/Riyadh", 0, on);
        out("the day is kept within its minute, and read again at the next", kept.equals(IftarPlan.kept(m + 59_000, "Asia/Riyadh", 0, on)) && !kept.equals(IftarPlan.kept(m + 60_000, "Asia/Riyadh", 0, on)));
        out("and at once with another answer, city or setting", !kept.equals(IftarPlan.kept(m, "Asia/Riyadh", 20885, on)) && !kept.equals(IftarPlan.kept(m, "Asia/Dubai", 0, on)) && !kept.equals(IftarPlan.kept(m, "Asia/Riyadh", 0, "city=y")));

        // R-827: a clock far from the network's
        out("the settings app's word about a wrong clock", IftarPlan.clockOff("city=x&clockoff=1") && !IftarPlan.clockOff("city=x&clockoff=0") && !IftarPlan.clockOff(on) && !IftarPlan.clockOff(null));

        // the boxes
        boolean juz = true;
        for (int d = 1; d <= 30; d++) juz &= IftarPlan.juz(d) == d;
        out("«ورد اليوم»: day 1 is part 1, 12 is 12, 30 is 30, never past the 30 parts", juz && IftarPlan.juz(31) == 30 && IftarPlan.juz(0) == 1);
        boolean surah = IftarPlan.surahOf(1) == 1 && IftarPlan.surahOf(30) == 78 && IftarPlan.surahOf(12) == 11;
        for (int d = 2; d <= 30; d++) surah &= IftarPlan.surahOf(d) >= IftarPlan.surahOf(d - 1);
        out("each part's surah: Al-Fatihah to An-Naba, never backwards", surah);
        out("the last evening is the one whose tomorrow is not Ramadan", IftarPlan.lastEvening(10) && !IftarPlan.lastEvening(9));

        // the cannon
        String e = IftarPlan.key("2027-02-19", false);
        out("the cannon: Maghrib in Ramadan, its switch on, the adhan sounds", IftarPlan.cannon(true, true, 4, 9, maghrib, maghrib + 40, e, ""));
        out("its switch off: none", !IftarPlan.cannon(false, true, 4, 9, maghrib, maghrib, e, ""));
        out("the adhan is silent (night, «بدون صوت», off, «شاشة التوقف فقط»): the cannon too", !IftarPlan.cannon(true, false, 4, 9, maghrib, maghrib, e, ""));
        out("no other prayer", !IftarPlan.cannon(true, true, 5, 9, maghrib, maghrib, e, "") && !IftarPlan.cannon(true, true, 0, 9, maghrib, maghrib, e, ""));
        out("no other month: not in Shaaban, not on the Eid", !IftarPlan.cannon(true, true, 4, 8, maghrib, maghrib, e, "") && !IftarPlan.cannon(true, true, 4, 10, maghrib, maghrib, e, ""));
        out("once an evening: a restart, a second alarm and a clock put back have none", !IftarPlan.cannon(true, true, 4, 9, maghrib, maghrib + 20_000, e, e) && !IftarPlan.cannon(true, true, 4, 9, maghrib, maghrib - 30_000, e, e));
        out("the next evening has its own", IftarPlan.cannon(true, true, 4, 9, maghrib + 86_400_000L, maghrib + 86_400_000L, "2027-02-20", e));
        out("a late adhan (a TV that woke two minutes after): no cannon", !IftarPlan.cannon(true, true, 4, 9, maghrib, maghrib + 120_000, e, ""));
        out("a clock that was never set, an alarm without its time: none", !IftarPlan.cannon(true, true, 4, 9, 1000, 1000, "1970-01-01", "") && !IftarPlan.cannon(true, true, 4, 9, 0, maghrib, e, ""));
        out("an evening's key is a date and nothing else", IftarPlan.validKey("2027-02-19") && IftarPlan.validKey("2027-02-19s") && !IftarPlan.validKey("2027-02-19x") && !IftarPlan.validKey("") && !IftarPlan.validKey(null) && !IftarPlan.validKey("2027-02-19&x=1"));
    }
}
