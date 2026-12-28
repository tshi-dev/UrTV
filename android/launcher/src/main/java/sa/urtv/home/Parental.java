package sa.urtv.home;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.widget.Toast;

import sa.urtv.home.tilawah.NowPlaying;

import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * «الرقابة الأبوية»: the PIN, the locks and kids mode as the home screen, its settings screen and ADB (DockReceiver) see them. All of it
 * is OFF until the owner sets a PIN and turns something on. The decisions are ParentalPolicy's, the PIN's are PinStore's; this is the
 * Android side: where they are kept (their own preferences file), the keypad, and a worker thread for the slow PIN check so the
 * screen, and the adhan on top of it, never wait for it.
 *
 * A family lock on what the UrTV home screen opens. It does not lock the TV: its own settings, the Play Store opened another way, the
 * remote's assistant button, ADB and another launcher all go around it.
 */
final class Parental {
    private static final ExecutorService WORK = Executors.newSingleThreadExecutor();
    /** What was opened with the PIN since the home screen last came to the front. */
    static final ParentalPolicy.Session SESSION = new ParentalPolicy.Session();

    private Parental() {}

    private static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences("Parental", Context.MODE_PRIVATE);
    }

    /** the rescue's process (SafeActivity): the home's process may have set a PIN or a lock since this one read them, so the file is read again */
    @SuppressWarnings("deprecation")
    static void reread(Context c) { c.getApplicationContext().getSharedPreferences("Parental", Context.MODE_MULTI_PROCESS); }

    private static PinStore store;   // one for the process, so the check on the worker thread and ADB's change share its lock

    static synchronized PinStore pin(Context c) {
        if (store == null) {
            SharedPreferences p = prefs(c);
            Context app = c.getApplicationContext();
            store = new PinStore(new PinStore.Backing() {
                @Override public String get(String key) { return p.getString(key, null); }
                @Override public void put(String key, String value) {
                    SharedPreferences.Editor edit = p.edit().putString(key, value);
                    if ("pin".equals(key)) edit.putString("linkGrant", java.util.UUID.randomUUID().toString());
                    edit.commit();
                    settleLater(store);
                }
                @Override public void remove(String key) { p.edit().remove(key).commit(); }
                @Override public String start() {
                    try { return String.valueOf(Settings.Global.getInt(app.getContentResolver(), Settings.Global.BOOT_COUNT, 0)); }
                    catch (RuntimeException e) { return ""; }
                }
            });
            settleLater(store);   // a wait from before this process (or this start of the TV)
        }
        return store;
    }

    /** R-795: looks again when the wait after wrong tries (the remote's or the phone's) is over, and writes that down (PinStore.settle): turned off and on after it, the TV does not begin the wait again */
    private static void settleLater(PinStore s) {
        long wait = s.waitLeft(SystemClock.elapsedRealtime());
        if (wait == 0 && s.fails() < PinStore.TRIES || HomeApp.rescue()) return;   // the rescue's process only reads the family's file (reread)
        new Handler(Looper.getMainLooper()).postDelayed(() -> WORK.execute(() -> s.settle(SystemClock.elapsedRealtime())), wait);
    }

    /** Replacing the PIN invalidates earlier parent grants, including after a restart. */
    static String linkGrant(Context c) { return prefs(c).getString("linkGrant", "initial"); }

    static ParentalPolicy.State state(Context c) {
        SharedPreferences p = prefs(c);
        return ParentalPolicy.stateFrom(pin(c).isSet(), p.getBoolean("kids", false), p.getString("locked", ""), p.getString("allowed", ""));
    }

    static boolean needsPin(Context c, String... targets) {
        ParentalPolicy.State s = state(c);
        if (s.pinSet && Guests.on(c)) {   // «وضع الضيوف»: the settings and the network ask for the PIN too, whatever the owner had locked (nothing is written: the lists stay theirs)
            Set<String> more = new java.util.HashSet<>(s.locked);
            more.addAll(GuestsRule.locks(targets));
            s = new ParentalPolicy.State(true, s.kids, more, s.allowed);
        }
        if (s.pinSet && WatchTime.over(c)) {   // «وقت المشاهدة» is over: whatever plays asks for the PIN until 04:00 (nothing is written: the lists stay the owner's)
            Set<String> more = new java.util.HashSet<>(s.locked);
            more.addAll(WatchTime.locks(targets));
            s = new ParentalPolicy.State(true, s.kids, more, s.allowed);
        }
        return ParentalPolicy.needsPin(s, SESSION, targets);
    }

    /** Tell a running home screen to redraw (kids mode changed what it shows). */
    static void changed(Context c) {
        PhoneApps.invalidate();   // the phone remote's list of favourites and locks follows at once
        c.sendBroadcast(new Intent(Dock.CHANGED).setPackage(c.getPackageName()));
    }

    // ---------------------------------------------------------------- what the owner set

    static void setLocked(Context c, String target, boolean on) { toggle(c, "locked", target, on); Dock.tellExtras(c); }   // 4.4: the add-on's PIN watch follows the locks

    static void setAllowed(Context c, String pkg, boolean on) {
        toggle(c, "allowed", pkg, on);
        if (prefs(c).getBoolean("kids", false)) changed(c);   // only kids mode shows by this list
    }

    static void setKids(Context c, boolean on) {
        PhoneApps.invalidate();
        prefs(c).edit().putBoolean("kids", on).commit();
        changed(c);
        WatchTime.family(c);   // 4.5 «وقت الأطفال»: their day begins or rests with it
    }

    private static void toggle(Context c, String key, String item, boolean on) {
        PhoneApps.invalidate();
        Set<String> set = ParentalPolicy.parse(prefs(c).getString(key, ""));
        if (on) set.add(item); else set.remove(item);
        prefs(c).edit().putString(key, ParentalPolicy.join(set)).commit();
    }

    // ---------------------------------------------------------------- from the computer (DockReceiver)

    /** {@code dock.sh pin set 1234}: from the computer a PIN is set or changed without asking for the old one (ADB is the owner's). */
    static String adbSet(Context c, String pin) {
        if (!PinCrypto.valid(pin)) return "error: a PIN is exactly 4 digits";
        pin(c).set(pin);
        SESSION.clear();
        Dock.tellExtras(c);
        return status(c);
    }

    /** «إيقاف الرقابة الأبوية» and {@code dock.sh pin off}: no PIN, so nothing asks and kids mode is over; the apps chosen stay for the next PIN. */
    static String turnOff(Context c) {
        pin(c).clear();
        prefs(c).edit().putBoolean("kids", false).commit();
        SESSION.clear();
        Dock.tellExtras(c);   // no PIN: the add-on watches nothing
        changed(c);
        WatchTime.family(c);
        return status(c);
    }

    /**
     * {@code dock.sh pin reset}: the PIN was forgotten. Everything goes: the PIN, its tries, the locks, the allowed apps, kids mode, and «محفظتي»
     * (docs/PROPOSALS-NOV2.md §7: a holding behind a forgotten PIN is not left on the TV for whoever resets it).
     */
    static String adbReset(Context c) {
        pin(c).clear();
        prefs(c).edit().clear().commit();
        Portfolio.wipe(c);
        WatchTime.wipe(c);
        HomeSnapshot.clear(c);   // the home's last picture may show what was wiped
        SESSION.clear();
        Dock.tellExtras(c);
        changed(c);
        return status(c);
    }

    /** {@code dock.sh pin lock|unlock TARGET}: one app (its package), a pill (@wifi...) or «قفل الإعدادات» (@urtv); from the computer, like the PIN itself. */
    static String adbLock(Context c, String target, boolean on) {
        if (!ParentalPolicy.validTarget(target)) return "error: name an app's package (com.example.app), a pill (" + String.join(" ", ParentalPolicy.PILLS) + ") or " + ParentalPolicy.OWN_SETTINGS;
        setLocked(c, target, on);
        return status(c);
    }

    /** What is set, never the PIN. */
    static String status(Context c) {
        ParentalPolicy.State s = state(c);
        PinStore store = pin(c);
        long wait = store.waitLeft(SystemClock.elapsedRealtime());
        return "pin: " + (s.pinSet ? "set" : "not set")
                + "\nlocked: " + ParentalPolicy.lockedLine(s)
                + "\nkids mode: " + (s.kids ? "on" : "off") + (s.allowed.isEmpty() ? "" : " (" + s.allowed.size() + " apps allowed" + (s.pinSet ? "" : ", kept, nothing asks while there is no PIN") + ")")
                + "\nwrong tries in a row: " + store.fails() + (wait > 0 ? ", locked for " + (wait + 999) / 1000 + " more seconds" : "");
    }

    // ---------------------------------------------------------------- asking for the PIN

    /**
     * Runs {@code allowed} now when none of the targets is locked (or all were opened with the PIN since the home screen last came to
     * the front), else after the right PIN. Back or «إلغاء» runs {@code cancelled}.
     */
    static void guard(Activity a, PinPrompt.Before before, String name, String[] targets, Runnable allowed, Runnable cancelled) {
        if (!needsPin(a, targets)) {
            allowed.run();
            return;
        }
        ask(a, before, name, targets, allowed, cancelled);
    }

    /** Asks for the PIN whatever was opened before (leaving kids mode, turning the whole lock off). */
    static void confirm(Activity a, PinPrompt.Before before, String name, Runnable ok, Runnable cancelled) {
        ask(a, before, name, new String[0], ok, cancelled);
    }

    /**
     * For a screen with no adhan rule of its own: while the adhan plays, the key that stops it (any key, with «إيقاف الأذان بأي زر») works
     * over the PIN keypad too. The home screen hands its own AdhanKeys in instead, so one press is never counted twice.
     */
    static PinPrompt.Before adhanFirst(Context c) {
        AdhanKeys keys = new AdhanKeys();
        return e -> {
            boolean adhan = NowPlaying.adhanLive();
            int stop = keys.decide(e.getKeyCode(), e.getAction(), e.getRepeatCount(), adhan, false, false, adhan && NowPlaying.adhanStopKey(c));
            if (stop == AdhanKeys.STOP) NowPlaying.stopAdhan(c);
            return stop != AdhanKeys.PASS;
        };
    }

    private static void ask(Activity a, PinPrompt.Before before, String name, String[] targets, Runnable allowed, Runnable cancelled) {
        long wait = pin(a).waitLeft(SystemClock.elapsedRealtime());
        if (wait > 0) {
            toast(a, tooMany(wait));
            cancelled.run();
            return;
        }
        // name: a screen's or an app's name; the screens pass their Arabic words (S.tv says them in «اللغة»), an app its own label
        // a build with a recovery code (PinRecovery, AGENTS.md) lets the keypad listen past four digits; the screen is the same
        String recovery = BuildConfig.PIN_RECOVERY;
        boolean longer = PinRecovery.on(recovery);
        // one owner for this keypad's tries (PinGate): its look at four digits is counted when made, so Back, a dismissed keypad or a
        // look answered after it closed is still a try, and the entry it gives up is settled once
        PinGate gate = new PinGate(pin(a), recovery);
        PinPrompt.Probe probe = !longer ? null : (four, answer) -> WORK.execute(() -> {
            boolean right = gate.look(four, SystemClock.elapsedRealtime());
            a.runOnUiThread(() -> answer.accept(right));
        });
        PinPrompt.ask(a, S.t("أدخل الرمز"), name == null || name.isEmpty() ? S.t("هذا مقفل، يحتاج الرمز") : S.t("%s مقفل، يحتاج الرمز", S.tv(name)), before,
                PinRecovery.LONGEST, probe, code ->
                WORK.execute(() -> {
                    PinStore.Result r = gate.submit(code, SystemClock.elapsedRealtime());
                    a.runOnUiThread(() -> {
                        if (a.isFinishing() || a.isDestroyed()) return;
                        if (r.kind == PinGate.RECOVER) {
                            // straight to «رمز جديد»: the locks, the allowed apps and kids mode stay, only the PIN is replaced
                            choose(a, before, () -> {
                                SESSION.unlock(targets);
                                allowed.run();
                            }, cancelled);
                        } else if (r.kind == PinStore.OK || r.kind == PinStore.NOT_SET) {
                            SESSION.unlock(targets);
                            allowed.run();
                        } else if (r.waitMs > 0) {
                            toast(a, tooMany(r.waitMs));
                            cancelled.run();
                        } else {
                            toast(a, r.triesLeft > 0 && r.triesLeft < PinStore.TRIES ? r.triesLeft == 1 ? S.t("الرمز غلط، باقي محاولة وحدة") : r.triesLeft == 2 ? S.t("الرمز غلط، باقي محاولتين") : S.t("الرمز غلط، باقي %s محاولات", Digits.of(String.valueOf(r.triesLeft))) : S.t("الرمز غلط"));
                            ask(a, before, name, targets, allowed, cancelled);
                        }
                    });
                }), cancelled);
    }

    /** A new PIN, typed twice. */
    static void choose(Activity a, PinPrompt.Before before, Runnable saved, Runnable cancelled) {
        PinPrompt.ask(a, S.t("رمز جديد"), S.t("اختر رمزاً من أربعة أرقام"), before, first ->
                PinPrompt.ask(a, S.t("تأكيد الرمز"), S.t("اكتبه مرة ثانية"), before, second -> {
                    if (!first.equals(second)) {
                        toast(a, S.t("الرمزين مو مثل بعض، ما تغيّر شي"));
                        cancelled.run();
                        return;
                    }
                    WORK.execute(() -> {
                        pin(a).set(first);
                        Dock.tellExtras(a);
                        a.runOnUiThread(() -> {
                            if (a.isFinishing() || a.isDestroyed()) return;
                            SESSION.clear();
                            saved.run();
                        });
                    });
                }, cancelled), cancelled);
    }

    /** Wrong or too many: «انتظر دقيقة». */
    static String tooMany(long waitMs) {
        long s = (waitMs + 999) / 1000;
        String t = s >= 60 ? S.t("%s دقيقة", Digits.of(String.valueOf((s + 59) / 60))) : S.t("%s ثانية", Digits.of(String.valueOf(s)));
        return S.t("محاولات كثيرة، انتظر %s", t);
    }

    static void toast(Context c, String s) { Say.make(c, s, Toast.LENGTH_LONG).show(); }
}
