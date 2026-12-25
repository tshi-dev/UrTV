package sa.urtv.home.setup;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * 4.4: the way back for the apps that go off inside the remote's trial. Only adb can turn an app on again, so when the connection is lost right after they went off, on a TV whose
 * remote needs one of them, nobody could give the remote back. So before the first of them goes off, the TV's own shell gets a timer that turns them on again by itself; a trial
 * that passed takes it back. The timer lives in a process of the TV's adb: it goes on when the connection or our process is lost. A start of
 * the TV, or «USB debugging» switched off, ends it; then the rescue's own tries over adb are what is left (RescueBootReceiver, SetupRecovery), so the person is told to keep it on.
 * It reads the trial's number when it wakes up: a timer of an older trial does nothing in a newer one. No Android in here.
 */
final class ClearGuard {
    /** longer than everything after the apps went off: the stages of HomeTrial (900 s with the extra time) and the clearing itself (240 s for each of the two lists) */
    static final int SECONDS = 1500;
    /** each list has its own timer and file, so the second one's start never leaves the first one's apps without a way back */
    static final int SAFE = 1, COMMUNITY = 2;
    static final String FILE = "/data/local/tmp/urtv-apps-back-", TAKE = "rm -f " + FILE + SAFE + " " + FILE + COMMUNITY;

    private ClearGuard() { }

    /**
     * The number is written by the timer itself, once it has a session of its own, and the line waits for it: before (R-612) a slow TV closed the line first and took the timer with it.
     * One fixed shape for every TV (PairGuard.shape: numbers and a run of names), or the add-on's route would refuse it: the trial's number in digits, and never one name alone
     */
    static String command(String trial, int list, List<String> apps) {
        String id = number(trial), file = FILE + list;
        List<String> pkgs = new ArrayList<>(apps);
        if (pkgs.size() == 1) pkgs.add(pkgs.get(0));
        return "rm -f " + file + "; setsid sh -c 'echo " + id + " > " + file + "; sleep " + SECONDS + "; if [ \"$(cat " + file + ")\" = " + id + " ]; then for p in " + String.join(" ", pkgs)
            + "; do pm enable --user 0 $p; done; fi' > /dev/null 2>&1 < /dev/null & for i in 1 2 3 4 5 6; do if [ \"$(cat " + file + " 2> /dev/null)\" = " + id + " ]; then break; fi; sleep 1; done; cat " + file;
    }

    static String number(String trial) { return String.valueOf(trial.hashCode() & 0x7fffffff); }

    /** the number of the trial that goes on, "" none */
    static String trial(HomeTrust t) { return t.state == HomeTrust.State.TRIAL ? t.get("id") : ""; }

    /** false: the TV did not take the timer, so nothing may go off */
    static boolean set(SetupEngine.Shell sh, String id, int list, List<String> pkgs) throws IOException {
        for (String p : pkgs) if (!p.matches("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)+")) return false;
        try {
            return number(id).equals(sh.run(command(id, list, pkgs)).output.trim());
        } catch (IOException e) {   // an add-on of before 4.4 refuses the line, or adb is gone: nothing is off yet, and it stays so
            return false;
        }
    }

    /**
     * The apps go off, inside a trial only while it goes on: another process may end it (the rescue) between two of these commands, pay the debt and empty the list, and an app that
     * went off after that would stay off with nobody knowing. false: the trial is over and all of these were turned on again.
     */
    static boolean off(SetupEngine.Shell sh, SetupEngine.Store store, List<String> pkgs, List<String> mine) throws IOException {
        String id = trial(store.trust());
        boolean live = true;
        for (String p : pkgs) {
            if (!id.isEmpty() && !(live = store.trust().live(id))) break;
            sh.run("pm disable-user --user 0 " + p);
        }
        if (id.isEmpty() || live && store.trust().live(id)) return true;
        for (String p : mine) sh.run("pm enable --user 0 " + p);
        return false;
    }

    static final String NOT_SET = "ما قدرنا نضبط الرجوع التلقائي للتطبيقات، فتركناها كلها شغّالة.", OVER = "انتهت تجربة الريموت، فرجّعنا التطبيقات كلها.";
}
