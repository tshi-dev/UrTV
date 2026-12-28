package sa.urtv.home.setup;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;

/** For tests/rescue_home_test.py (4.4, R7): the rescue's fallback home (RescueHome) and the engine around it, on SetupEngineRun's fake TV. One line per scenario. */
public final class RescueHomeRun {
    static final String STOCK = "com.google.android.apps.tv.launcherx", TVL = "com.google.android.tvlauncher";

    public static void main(String[] a) throws Exception {
        SetupEngineRun.testedTvs();   // T3: these TVs count as tested firmwares
        // the pure rules
        System.out.println("ARMED " + RescueHome.armed("  sa.urtv.home/.MainActivity\n    " + RescueHome.ALIAS + "\r\n") + " " + RescueHome.armed("  sa.urtv.home/.MainActivity\n") + " " + RescueHome.armed(null));
        System.out.println("STOCKON " + RescueHome.stockHomeOn(Arrays.asList("sa.urtv.home", "sa.urtv.rescue", "com.android.tv.settings", "com.google.android.tungsten.setupwraith"))
            + " " + RescueHome.stockHomeOn(Arrays.asList("sa.urtv.rescue", STOCK)) + " " + RescueHome.stockHomeOn(Collections.<String>emptyList()) + " " + RescueHome.stockHomeOn(null));
        System.out.println("PKGS " + RescueHome.packages("2 activities found:\n  Activity #0:\n    priority=0\n    " + STOCK + "/.home.HomeActivity\n    sa.urtv.rescue/sa.urtv.home.setup.RescueHome\n"));
        LinkedHashSet<String> both = new LinkedHashSet<>(Arrays.asList(STOCK, TVL));
        System.out.println("VOICE " + StockMigration.voiceDue(true, false, null, null) + " " + StockMigration.voiceDue(false, false, null, null) + " " + StockMigration.voiceDue(true, true, null, null)
            + " " + StockMigration.voiceDue(true, false, "on 1", null) + " " + StockMigration.voiceDue(true, false, null, "told\n"));
        System.out.println("GOOGLE " + StockMigration.googleStockOff(both, both, STOCK, TVL) + " " + StockMigration.googleStockOff(both, new LinkedHashSet<>(Collections.singletonList(TVL)), STOCK, TVL)
            + " " + StockMigration.googleStockOff(both, new LinkedHashSet<String>(), STOCK, TVL) + " " + StockMigration.googleStockOff(new LinkedHashSet<>(Collections.singletonList("com.tcl.home")), new LinkedHashSet<>(Collections.singletonList("com.tcl.home")), STOCK, TVL));

        // R1: a TV where it is needed and the rescue app is there: the alias is armed and read back BEFORE the stock home goes off; Home stays ours
        SetupEngineRun.FakeTv t1 = SetupEngineRun.factoryTv(); SetupEngineRun.Mem m1 = SetupEngineRun.factoryMem();
        SetupEngine e1 = SetupEngineRun.engine(t1, m1, new SetupEngineRun.Dead(), new ArrayList<>());
        SetupEngine.Result r1 = e1.factoryOff();
        int arm = t1.log.indexOf(RescueHome.ARM), off = t1.log.indexOf("pm disable-user --user 0 " + STOCK);
        System.out.println("R1 " + r1.status + " armed=" + t1.rescueArmed + " armBeforeStockOff=" + (arm >= 0 && off > arm) + " stockOff=" + t1.off.contains(STOCK) + " homeOurs=" + t1.home().startsWith("sa.urtv.home/"));
        // R2: the one-press restore: the stock home is back and the alias is disarmed
        SetupEngine.Result r2 = e1.restoreFactory();
        System.out.println("R2 " + r2.status + " armed=" + t1.rescueArmed + " stockOn=" + !t1.off.contains(STOCK));
        // R3: no rescue app: refused with the reason, nothing changed
        SetupEngineRun.FakeTv t3 = SetupEngineRun.tv(); SetupEngine e3 = SetupEngineRun.engine(t3, SetupEngineRun.factoryMem(), new SetupEngineRun.Dead(), new ArrayList<>());
        SetupEngine.FactoryOffer o3 = e3.factoryOffer();
        SetupEngine.Result r3 = e3.factoryOff();
        System.out.println("R3 offer=" + RescueHome.NEED.equals(o3.refusal) + " " + r3.status + " changes=" + (t3.count("pm disable-user") + t3.count("pm enable") + t3.count("cmd role add")));
        // R4: the TV refuses to turn the alias on: nothing turned off, the alias left off
        SetupEngineRun.FakeTv t4 = SetupEngineRun.factoryTv(); t4.rescueRefuses = true;
        SetupEngine.Result r4 = SetupEngineRun.engine(t4, SetupEngineRun.factoryMem(), new SetupEngineRun.Dead(), new ArrayList<>()).factoryOff();
        System.out.println("R4 " + r4.status + " said=" + RescueHome.NOT_ARMED.equals(r4.message) + " disables=" + t4.count("pm disable-user") + " armed=" + t4.rescueArmed + " disarmSent=" + (t4.log.contains(RescueHome.DISARM)));
        // R5: the switch never failed here (Home opens ours with the role and the add-on): not offered
        SetupEngineRun.FakeTv t5 = SetupEngineRun.factoryTv();
        SetupEngine.FactoryOffer o5 = SetupEngineRun.engine(t5, new SetupEngineRun.Mem(), new SetupEngineRun.Dead(), new ArrayList<>()).factoryOffer();
        System.out.println("R5 notNeeded=" + RescueHome.NOT_NEEDED.equals(o5.refusal) + " changes=" + (t5.count("pm disable-user") + t5.count("pm enable")));
        // R6: a TV switched the old way from the PC (no journal here): Google's stock home off, nothing else answers Home: turned back on, ours stays Home, once
        SetupEngineRun.FakeTv t6 = SetupEngineRun.tv(); t6.off.add(STOCK); t6.roleHolder = "sa.urtv.home"; t6.stockPkg = "sa.urtv.home"; SetupEngineRun.Mem m6 = new SetupEngineRun.Mem();
        SetupEngine e6 = SetupEngineRun.engine(t6, m6, new SetupEngineRun.Dead(), new ArrayList<>());
        SetupEngine.Result r6 = e6.migrateStockNoJournal();
        SetupEngine.Result r6b = e6.migrateStockNoJournal();
        System.out.println("R6 " + (r6 == null ? "null" : r6.status) + " stockOn=" + !t6.off.contains(STOCK) + " role=" + t6.roleHolder + " mark=" + String.valueOf(m6.get(StockMigration.MARK)).startsWith("done") + " again=" + (r6b == null));
        migrations();
        olderRescue(); notAside(); refusedAgain(); loops(); byName(); stepEnds(); cutOff();
        // R7: a stock home already answers Home: nothing is done, the mark says none
        SetupEngineRun.FakeTv t7 = SetupEngineRun.tv(); SetupEngineRun.Mem m7 = new SetupEngineRun.Mem();
        SetupEngine.Result r7 = SetupEngineRun.engine(t7, m7, new SetupEngineRun.Dead(), new ArrayList<>()).migrateStockNoJournal();
        System.out.println("R7 " + (r7 == null ? "null" : r7.status) + " enables=" + t7.count("pm enable") + " mark=" + String.valueOf(m7.get(StockMigration.MARK)).startsWith("none"));
        // R8: the person chose «عطّل واجهة المصنع»: never undone at start
        SetupEngineRun.FakeTv t8 = SetupEngineRun.tv(); t8.off.add(STOCK); t8.stockPkg = "sa.urtv.home"; SetupEngineRun.Mem m8 = new SetupEngineRun.Mem(); m8.put(SetupEngine.FACTORY, "on x\n");
        SetupEngine.Result r8 = SetupEngineRun.engine(t8, m8, new SetupEngineRun.Dead(), new ArrayList<>()).migrateStockNoJournal();
        System.out.println("R8 " + (r8 == null ? "null" : r8.status) + " enables=" + t8.count("pm enable") + " stockOff=" + t8.off.contains(STOCK));
        // R-1461: Android names the TV's own home already, and it does not work: the rescue stays, whoever asks for the give-back; it goes only when that home was seen, and seen again a moment later
        for (String how : new String[] {"crashes", "flashes", "unsaid", ""}) {
            SetupEngineRun.FakeTv t = SetupEngineRun.factoryTv(); t.roleHolder = STOCK; t.rescueArmed = true; t.stockHow = how;
            SetupEngine.Result r = SetupEngineRun.engine(t, new SetupEngineRun.Mem(), new SetupEngineRun.Dead(), new ArrayList<>()).restoreFactory();
            SetupEngineRun.FakeTv u = SetupEngineRun.factoryTv(); u.roleHolder = STOCK; u.rescueArmed = true; u.stockHow = how;
            SetupEngine.Result q = SetupEngineRun.engine(u, new SetupEngineRun.Mem(), new SetupEngineRun.Dead(), new ArrayList<>()).undo();
            if (how.equals("unsaid")) unsaid();
            System.out.println("C-" + (how.isEmpty() ? "works" : how) + " " + r.status + " armed=" + t.rescueArmed + " presses=" + t.count("input keyevent KEYCODE_HOME") + " home=" + t.roleHolder.equals(STOCK) + " undo " + q.status + " armed=" + u.rescueArmed + " ours=" + u.installed.contains("sa.urtv.home"));
        }
    }

    /** R-1471: Home is with the TV's own home and the TV does not say what is in front: the switch stays open until a later look sees that home stand, and the looks press nothing */
    private static void unsaid() throws Exception {
        String stock = STOCK + "/.home.HomeActivity", on = "{\n  \"state\": \"switching\",\n  \"stock\": \"" + stock + "\",\n  \"role_holder_before\": \"\",\n  \"wizard_before\": \"\",\n  \"step\": \"armed\"\n}\n";
        for (String how : new String[] {"unsaid", "crashes"}) {
            SetupEngineRun.FakeTv t = SetupEngineRun.factoryTv(); t.roleHolder = STOCK; t.rescueArmed = true; t.stockHow = how;
            SetupEngineRun.Mem m = new SetupEngineRun.Mem(); SetupEngineRun.Dead d = new SetupEngineRun.Dead();
            m.put("home-switch.json", on); m.put("home-deadline.txt", "99\n"); m.put(SetupEngine.HOME_WANTED, "1");
            SetupEngine e = SetupEngineRun.engine(t, m, d, new ArrayList<>());
            SetupEngine.Result r = e.restoreFactory();
            String one = r.status + " " + open(m, d, t) + " wanted=" + m.get(SetupEngine.HOME_WANTED).trim();
            int presses = t.count("input keyevent KEYCODE_HOME");
            SetupEngine.Result again = e.recoverIfCutOff();
            SetupEngineRun.Mem owes = new SetupEngineRun.Mem(HomeTrust.State.FAILED); owes.put(HomeTrust.FILE, HomeTrust.of(HomeTrust.State.FAILED).with("owed", 1).text());
            String name = pays(owes, t);   // with no mark the name of a home is enough, as before (the book is asked)
            owes.put(HomeSwitch.UNSEEN, m.get(HomeSwitch.UNSEEN));
            String paid = name + "/" + pays(owes, t);
            String two = again.status + " " + open(m, d, t) + " paid=" + paid + " pressed=" + (t.count("input keyevent KEYCODE_HOME") - presses);
            t.stockHow = "";
            SetupEngine.Result now = e.recoverIfCutOff();
            System.out.println("U-" + how + " " + one + " | " + two + " | " + now.status + " " + open(m, d, t) + " pressed=" + (t.count("input keyevent KEYCODE_HOME") - presses) + " mark=" + m.get("home-unseen.txt").trim());
        }
    }
    /** HomeSwitch.pay as far as the book: "asks" when it got there, "no" when it refused */
    private static String pays(SetupEngineRun.Mem m, SetupEngineRun.FakeTv t) {
        try { return HomeSwitch.pay(m, null, new HomeSwitch.Tv() { public String home() { return t.home(); } public boolean on(String p) { return true; } }) ? "yes" : "no"; } catch (NullPointerException e) { return "asks"; }
    }
    private static String open(SetupEngineRun.Mem m, SetupEngineRun.Dead d, SetupEngineRun.FakeTv t) {
        return "deadline=" + !m.get("home-deadline.txt").trim().isEmpty() + " switching=" + m.get("home-switch.json").contains("\"switching\"") + " alarm=" + (d.disarmed == 0) + " armed=" + t.rescueArmed;
    }

    /**
     * R-1495, R-1499: the TV's own home ends and is started again without end: never done; Home goes to the rescue's screen (turned on where it was off) and that home is ended, not turned off;
     * tries of our own leave it, a press asks again. absent: no rescue app on this TV, nothing to give Home to
     */
    private static void loops() throws Exception {
        String on = "{\n  \"state\": \"switching\",\n  \"stock\": \"" + STOCK + "/.home.HomeActivity\",\n  \"role_holder_before\": \"\",\n  \"wizard_before\": \"\",\n  \"step\": \"armed\"\n}\n";
        for (String how : new String[] {"loops", "blinks"}) for (String who : new String[] {"press", "itself", "unarmed", "absent"}) {
            SetupEngineRun.FakeTv t = SetupEngineRun.factoryTv(); t.roleHolder = STOCK; t.stockHow = how; t.rescueArmed = who.equals("press") || who.equals("itself");
            if (who.equals("absent")) t.installed.remove(RescueHome.PKG);
            SetupEngineRun.Mem m = new SetupEngineRun.Mem(); SetupEngineRun.Dead d = new SetupEngineRun.Dead(); m.put("home-switch.json", on); m.put("home-deadline.txt", "99\n");
            SetupEngine e = SetupEngineRun.engine(t, m, d, new ArrayList<>());
            SetupEngine.Result r = who.equals("itself") ? e.recoverIfCutOff() : e.restoreFactory();
            String one = r.status + " " + open(m, d, t) + " home=" + t.roleHolder + " ended=" + t.stopped + " on=" + !t.off.contains(STOCK);
            int did = t.count("am start") + t.count("input keyevent");
            SetupEngine.Result again = e.recoverIfCutOff();
            String two = again.status + " did=" + (t.count("am start") + t.count("input keyevent") - did);
            t.stockHow = ""; t.stopped = false;
            System.out.println("L-" + how + "-" + who + " " + one + " | " + two + " | " + e.restoreFactory().status + " " + open(m, d, t) + " home=" + t.roleHolder);
        }
        java.util.List<String> p = java.util.Arrays.asList("", "812 \n", "812\n", "", "");
        System.out.println("L-ends " + RescueHome.ends(p) + RescueHome.ends(new ArrayList<>()) + " two=" + RescueHome.ends(Arrays.asList("", "812", "", "", "813")) + " lives=" + RescueHome.ends(Arrays.asList("812", "", "813", "813 \n", "813", "813", "813", "813"))
            + " third=" + RescueHome.ends(Arrays.asList("812", "813", "813", "813", "814")) + " gone=" + RescueHome.ends(Arrays.asList("812", "813", "813", "")));
        // R-1578: a home that works and that Android ended once meanwhile; the waits of each way, also of a real loop, in ms
        for (String who : new String[] {"", "-press"}) for (String how : new String[] {"once", "away", "loops", "blinks"}) {
            SetupEngineRun.FakeTv t = SetupEngineRun.factoryTv(); t.roleHolder = STOCK; t.stockHow = how; t.rescueArmed = true;
            SetupEngineRun.Mem m = new SetupEngineRun.Mem(); SetupEngineRun.Dead d = new SetupEngineRun.Dead(); m.put("home-switch.json", on); m.put("home-deadline.txt", "99\n");
            long[] slept = {0};
            SetupEngine e = new SetupEngine(t, m, new ArrayList<String>()::add, d, ms -> slept[0] += ms, "2026-10-27 12:00:00");
            SetupEngine.Result r = who.isEmpty() ? e.recoverIfCutOff() : e.restoreFactory();
            System.out.println("O-" + how + who + " " + r.status + " " + open(m, d, t) + " home=" + t.roleHolder + " ended=" + (t.count("am force-stop " + STOCK) > 0) + " ms=" + slept[0]);
        }
    }

    /** R-1489: a home known by its package alone is opened by its component, where the TV names it */
    private static void byName() throws Exception {
        for (String other : new String[] {"    com.other.home/.Main\n", ""}) {
            SetupEngineRun.FakeTv t = SetupEngineRun.factoryTv(); t.installed.add("com.other.home"); t.otherHomes = other;
            boolean opened = SetupEngineRun.engine(t, new SetupEngineRun.Mem(), new SetupEngineRun.Dead(), new ArrayList<>()).opens("com.other.home", STOCK + "/.home.HomeActivity");
            System.out.println("N" + (other.isEmpty() ? "-unnamed " : "-named ") + opened + " name=" + t.count("am start -a android.intent.action.MAIN -n 'com.other.home/.Main'") + " package=" + t.count("am start -a android.intent.action.MAIN -c android.intent.category.HOME -p "));
        }
    }

    /** R-1486: a rescue app from before the receiver hears nothing: said at the offer, with the way out, and nothing is touched; a TV that does not answer that question is asked the old way */
    private static void olderRescue() throws Exception {
        SetupEngineRun.FakeTv t = SetupEngineRun.factoryTv(); t.rescueOld = true;
        SetupEngine e = SetupEngineRun.engine(t, SetupEngineRun.factoryMem(), new SetupEngineRun.Dead(), new ArrayList<>());
        String offer = e.factoryOffer().refusal;
        SetupEngine.Result r = e.factoryOff();
        System.out.println("OLD " + r.status + " update=" + String.valueOf(offer).contains("نسخته قديمة") + "/" + r.message.contains("نسخته قديمة") + " changes=" + (t.count("pm disable-user") + t.count("pm enable") + t.count("cmd role add") + t.count("am broadcast")) + " stockOn=" + !t.off.contains(STOCK));
    }

    /** R-1528: «عطّل واجهة المصنع» that ends before the TV's own home went: nothing of it is left behind, and the words are for a person */
    private static void stepEnds() throws Exception {
        for (HomeTrust.State st : new HomeTrust.State[] {HomeTrust.State.NONE, HomeTrust.State.FAILED, HomeTrust.State.SAFE}) {
            SetupEngineRun.FakeTv t = SetupEngineRun.factoryTv(); SetupEngineRun.Mem m = new SetupEngineRun.Mem(st); m.put(HomeFails.FILE, "1\n");
            SetupEngine e = SetupEngineRun.engine(t, m, new SetupEngineRun.Dead(), new ArrayList<>());
            String offer = e.factoryOffer().refusal;
            SetupEngine.Result r = e.factoryOff();
            System.out.println("E-" + st + " " + r.status + " said=" + SetupEngine.NEEDS_TRIAL.equals(offer) + "/" + SetupEngine.NEEDS_TRIAL.equals(r.message) + " sent=" + (t.count("am broadcast") + t.count("pm disable-user") + t.count("cmd role add")) + " ledger=[" + String.join(",", SetupEngine.ledgerNames(m.get("disabled-by-us.txt"))) + "]");
        }
        // fresh: the TV's own home had Home; ours: ours held the role (an earlier try) and the key still opens the TV's own; armed: the rescue's screen was on before; loops: that home does not work, so the rescue's screen is needed; refuses: it cannot be turned off
        for (String how : new String[] {"fresh", "ours", "armed", "loops", "refuses"}) {
            boolean ours = how.equals("ours") || how.equals("armed"), stays = how.equals("refuses");
            SetupEngineRun.FakeTv t = SetupEngineRun.factoryTv(); t.refuseSwitch = !stays; t.nokia = stays; t.rescueArmed = how.equals("armed");
            if (how.equals("loops")) t.stockHow = "loops";
            SetupEngineRun.Mem m = SetupEngineRun.factoryMem(); SetupEngineRun.Dead d = new SetupEngineRun.Dead();
            m.put("disabled-by-us.txt", "com.some.app\n");
            if (ours) {
                t.roleHolder = "sa.urtv.home"; m.put(SetupEngine.HOME_WANTED, "1");
                m.put("home-switch.json", "{\n  \"state\": \"done\",\n  \"stock\": \"" + STOCK + "/.home.HomeActivity\",\n  \"role_holder_before\": \"" + STOCK + "\",\n  \"wizard_before\": \"enabled\",\n  \"stock_before\": \"enabled\"\n}\n");
            }
            SetupEngine e = SetupEngineRun.engine(t, m, d, new ArrayList<>());
            SetupEngine.Result r = e.factoryOff();
            System.out.println("E-" + how + " " + r.status + " plain=" + !r.message.matches("(?s).*[A-Za-z]{3}.*") + " done=" + r.message.contains("تم") + " pending=" + e.watchPending() + " " + open(m, d, t).replaceFirst("alarm=\\w+", "alarm=" + (d.armed > d.disarmed)) + " role=" + t.roleHolder
                + " stockOn=" + !t.off.contains(STOCK) + " listed=" + String.join(",", SetupEngine.ledgerNames(m.get("disabled-by-us.txt"))) + " isOff=" + e.factoryIsOff());
        }
    }

    /** the TV or the adb goes away right after the first command {@code dies} names */
    private static final class CutTv extends SetupEngineRun.FakeTv {
        String dies = "?";
        @Override public AdbClient.Result run(String command) throws RuntimeException { AdbClient.Result r = super.run(command); if (command.startsWith(dies) && !(dies.startsWith("pm disable-user") && command.contains(STOCK))) throw new IllegalStateException("cut"); return r; }
    }
    private static CutTv cutTv() { CutTv t = new CutTv(); t.installed.addAll(SetupEngineRun.factoryTv().installed); t.off.addAll(SetupEngineRun.factoryTv().off); return t; }

    /** R-1579 to R-1582: a power cut between a command and its look back, and a TV that does not answer in the middle of the factory step */
    private static void cutOff() throws Exception {
        String stock = STOCK + "/.home.HomeActivity";
        CutTv t = cutTv(); t.roleHolder = "sa.urtv.home"; t.dies = "cmd role add-role-holder";
        SetupEngineRun.Mem m = new SetupEngineRun.Mem(HomeTrust.State.FAILED); m.put(HomeTrust.FILE, HomeTrust.of(HomeTrust.State.FAILED).with("owed", 1).text());
        String cut = "";
        try { new HomeSwitch(SetupEngineRun.engine(t, m, new SetupEngineRun.Dead(), new ArrayList<>()), m).back(new HomeSwitch.Seen(m.trust(), "sa.urtv.home/.MainActivity"), stock, "", false); } catch (IllegalStateException e) { cut = "cut"; }
        String paid = pays(m, t), mark = String.valueOf(m.get("home-unseen.txt")).trim();
        t.dies = "?";
        boolean later = new HomeSwitch(SetupEngineRun.engine(t, m, new SetupEngineRun.Dead(), new ArrayList<>()), m).back(new HomeSwitch.Seen(m.trust(), ""), stock, "", false);
        System.out.println("P-home " + cut + " home=" + t.roleHolder.equals(STOCK) + " paid=" + paid + " mark=" + mark.equals(STOCK) + " | later=" + later + " mark=" + String.valueOf(m.get("home-unseen.txt")).trim() + " paid=" + pays(m, t));
        // the TV does not take it: ours still holds Home, and no mark is left
        SetupEngineRun.FakeTv n = SetupEngineRun.factoryTv(); n.roleHolder = "sa.urtv.home"; n.roleStays = true; SetupEngineRun.Mem nm = new SetupEngineRun.Mem();
        boolean took = new HomeSwitch(SetupEngineRun.engine(n, nm, new SetupEngineRun.Dead(), new ArrayList<>()), nm).back(new HomeSwitch.Seen(nm.trust(), "sa.urtv.home/.MainActivity"), stock, "", false);
        System.out.println("P-refused " + took + " mark=" + String.valueOf(nm.get("home-unseen.txt")).replace("null", "").trim());
        // the factory step: cut in the list step, which takes minutes
        CutTv f = cutTv(); f.dies = "pm disable-user"; SetupEngineRun.Mem fm = SetupEngineRun.factoryMem(); SetupEngine fe = SetupEngineRun.engine(f, fm, new SetupEngineRun.Dead(), new ArrayList<>());
        cut = "";
        try { fe.factoryOff(); } catch (IllegalStateException e) { cut = "cut"; }
        System.out.println("P-factory " + cut + " stockOff=" + f.off.contains(STOCK) + " isOff=" + fe.factoryIsOff());
        // the rescue's screen was on before, and the TV does not list its homes after we asked for it
        for (boolean before : new boolean[] {true, false}) {
            SetupEngineRun.FakeTv h = new SetupEngineRun.FakeTv() { @Override public AdbClient.Result run(String c) { if (c.equals(RescueHome.ARM)) { AdbClient.Result r = super.run(c); homesSilent = true; return r; } return super.run(c); } };
            h.installed.addAll(SetupEngineRun.factoryTv().installed); h.rescueArmed = before;
            SetupEngine.Result r = SetupEngineRun.engine(h, SetupEngineRun.factoryMem(), new SetupEngineRun.Dead(), new ArrayList<>()).factoryOff();
            System.out.println("P-net-" + before + " " + r.status + " armed=" + h.rescueArmed + " disables=" + h.count("pm disable-user"));
        }
        // the list of what is off loses its end right after the switch: not a yes
        final SetupEngineRun.Mem qm = SetupEngineRun.factoryMem(); final int[] lost = {0};
        SetupEngineRun.FakeTv q = new SetupEngineRun.FakeTv() { @Override public AdbClient.Result run(String c) {
            AdbClient.Result r = super.run(c);
            return c.startsWith("pm list packages -d") && String.valueOf(qm.get("home-switch.json")).contains("\"done\"") && lost[0]++ == 0 ? new AdbClient.Result("", 0) : r; } };
        q.installed.addAll(SetupEngineRun.factoryTv().installed); q.off.addAll(SetupEngineRun.factoryTv().off);
        SetupEngine qe = SetupEngineRun.engine(q, qm, new SetupEngineRun.Dead(), new ArrayList<>());
        SetupEngine.Result r = qe.factoryOff();
        System.out.println("P-silent " + r.status + " lost=" + (lost[0] > 0) + " disables=" + q.count("pm disable-user") + " isOff=" + qe.factoryIsOff() + " listed=" + SetupEngine.ledgerNames(qm.get("disabled-by-us.txt")).contains(STOCK) + " armed=" + q.rescueArmed);
    }

    private static boolean asked;
    /** R-1487: the TV's own home stands and the rescue's screen is not off (or the TV does not say): not done, still owed, and a later try presses nothing and ends it once it is off */
    private static void notAside() throws Exception {
        String on = "{\n  \"state\": \"switching\",\n  \"stock\": \"" + STOCK + "/.home.HomeActivity\",\n  \"role_holder_before\": \"\",\n  \"wizard_before\": \"\",\n  \"step\": \"armed\"\n}\n";
        for (String how : new String[] {"stays", "silent"}) {
            SetupEngineRun.FakeTv t = SetupEngineRun.factoryTv(); t.roleHolder = STOCK; t.rescueArmed = true; t.rescueStays = !how.equals("silent"); t.homesSilent = how.equals("silent");
            SetupEngineRun.Mem m = new SetupEngineRun.Mem(); SetupEngineRun.Dead d = new SetupEngineRun.Dead();
            m.put("home-switch.json", on); m.put("home-deadline.txt", "99\n"); m.put(SetupEngine.HOME_WANTED, "1");
            SetupEngine e = SetupEngineRun.engine(t, m, d, new ArrayList<>());
            SetupEngine.Result r = e.restoreFactory();
            int presses = t.count("input keyevent KEYCODE_HOME");
            String one = r.status + " " + open(m, d, t) + " mark=" + String.valueOf(m.get("home-unseen.txt")).trim().equals(STOCK);
            SetupEngine.Result again = e.recoverIfCutOff();
            String two = again.status + " pressed=" + (t.count("input keyevent KEYCODE_HOME") - presses);
            t.rescueStays = t.homesSilent = false;
            SetupEngine.Result now = e.recoverIfCutOff();
            System.out.println("A-" + how + " " + one + " | " + two + " | " + now.status + " " + open(m, d, t) + " pressed=" + (t.count("input keyevent KEYCODE_HOME") - presses));
        }
        // another home had Home before and gets it back; somebody chooses the TV's own one in the middle: it stays, and it is not done while the rescue's screen is not off
        for (int i = 0; i < 2; i++) {
            SetupEngineRun.FakeTv c = new SetupEngineRun.FakeTv() {
                @Override public AdbClient.Result run(String command) { AdbClient.Result r = super.run(command); if (!asked && r.output.contains("com.other.home/")) { roleHolder = STOCK; top = null; asked = true; } return r; }
            };
            c.installed.addAll(SetupEngineRun.factoryTv().installed); c.installed.add("com.other.home"); c.roleHolder = "sa.urtv.home"; c.rescueArmed = true; c.rescueStays = i == 0; asked = false;
            SetupEngineRun.Mem cm = new SetupEngineRun.Mem();
            boolean done = new HomeSwitch(SetupEngineRun.engine(c, cm, new SetupEngineRun.Dead(), new ArrayList<>()), cm).back(new HomeSwitch.Seen(cm.trust(), "sa.urtv.home/.MainActivity"), STOCK + "/.home.HomeActivity", "com.other.home", false);
            System.out.println("A-theirs" + i + " " + done + " asked=" + asked + " home=" + c.roleHolder.equals(STOCK) + " armed=" + c.rescueArmed + " mark=" + String.valueOf(cm.get("home-unseen.txt")).trim().equals(STOCK) + (String.valueOf(cm.get("home-unseen.txt")).contains("com.other.home") ? " WRONG" : ""));
        }
        // no rescue app and a TV that does not list its homes: nothing to put aside, so the give-back is done
        SetupEngineRun.FakeTv n = SetupEngineRun.factoryTv(); n.installed.remove(RescueHome.PKG); n.roleHolder = STOCK;
        n.homesSilent = true;
        HomeSwitch h = new HomeSwitch(SetupEngineRun.engine(n, new SetupEngineRun.Mem(), new SetupEngineRun.Dead(), new ArrayList<>()), new SetupEngineRun.Mem());
        System.out.println("A-none " + h.back(new HomeSwitch.Seen(new SetupEngineRun.Mem().trust(), ""), STOCK + "/.home.HomeActivity", "", false));
    }

    /** R-1488: the TV's own home was not seen yet, Home is asked for ours and the TV refuses: the mark stays, or its name alone would close the recovery. It goes when ours is read back */
    private static void refusedAgain() throws Exception {
        StringBuilder b = new StringBuilder("G");
        for (int i = 0; i < 2; i++) {
            SetupEngineRun.FakeTv t = SetupEngineRun.factoryTv(); t.roleHolder = STOCK; t.roleRejected = t.homeRejected = i == 0;
            SetupEngineRun.Mem m = new SetupEngineRun.Mem(); m.put("home-unseen.txt", STOCK + "\n");
            HomeSwitch h = new HomeSwitch(SetupEngineRun.engine(t, m, new SetupEngineRun.Dead(), new ArrayList<>()), m);
            HomeSwitch.Give g = h.give(new HomeSwitch.Seen(m.trust(), STOCK), false);
            b.append(' ').append(g).append(" mark=").append(m.get("home-unseen.txt").trim());
        }
        System.out.println(b);
    }

    /** R-1472: the two repairs of an old switch turn the TV's own home on behind ours: nobody saw it work, so the rescue's screen stays on */
    private static void migrations() throws Exception {
        SetupEngineRun.FakeTv a = SetupEngineRun.tv(); a.off.add(STOCK); a.roleHolder = "sa.urtv.home"; a.stockPkg = "sa.urtv.home"; a.installed.add(RescueHome.PKG); a.rescueArmed = true;
        SetupEngine.Result x = SetupEngineRun.engine(a, new SetupEngineRun.Mem(), new SetupEngineRun.Dead(), new ArrayList<>()).migrateStockNoJournal();
        SetupEngineRun.FakeTv b = SetupEngineRun.tv(); b.off.add(STOCK); b.roleHolder = "sa.urtv.home"; b.installed.add(RescueHome.PKG); b.rescueArmed = true;
        SetupEngineRun.Mem m = new SetupEngineRun.Mem();
        m.put("home-switch.json", "{\n  \"state\": \"done\",\n  \"stock\": \"" + STOCK + "/.home.HomeActivity\",\n  \"role_holder_before\": \"\",\n  \"wizard_before\": \"\",\n  \"stock_before\": \"enabled\"\n}\n");
        SetupEngine.Result y = SetupEngineRun.engine(b, m, new SetupEngineRun.Dead(), new ArrayList<>()).migrateStockHome();
        System.out.println("MIG " + (x == null ? "null" : x.status) + " stockOn=" + !a.off.contains(STOCK) + " armed=" + a.rescueArmed + " / " + (y == null ? "null" : y.status) + " stockOn=" + !b.off.contains(STOCK) + " armed=" + b.rescueArmed);
    }
}
