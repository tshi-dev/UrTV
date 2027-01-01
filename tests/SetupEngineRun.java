package sa.urtv.home.setup;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/** Runs SetupEngine against a fake TV (packages, settings, the HOME role) on a plain JVM. Prints one line per scenario for tests/setup_engine_test.py. */
public class SetupEngineRun {
    /** T3: the fake TVs' firmware counts as a tested one, whatever Android they say (tested-tvs.txt is empty: on any other TV nothing is turned off) */
    static void testedTvs() {
        List<String> all = new ArrayList<>();
        for (int s = 21; s < 40; s++) all.add("sdk=" + s);
        HomeKeep.tested = all.toArray(new String[0]);
    }

    /** A fake Android TV: the commands the engine sends, with the answers the real ones give. */
    static final String GOOGLE_TV = "com.google.android.apps.tv.launcherx";
    static class FakeTv implements SetupEngine.Shell {
        final Set<String> installed = new LinkedHashSet<>(), off = new LinkedHashSet<>();
        /** R-1444: in the system image and removed for the user (pm uninstall --user 0); {@code keepsGone}: the TV will not bring it back */
        final Set<String> gone = new LinkedHashSet<>();
        boolean keepsGone;
        final Map<String, String> settings = new HashMap<>(), appops = new HashMap<>();
        String roleHolder = "com.google.android.apps.tv.launcherx";
        String stockPkg = "com.google.android.apps.tv.launcherx";
        String webview = "Current WebView package (name, version): (com.google.android.webview, 120.0.6099.144)";
        String sdk = "34";
        final Map<String, String> props = new HashMap<>();   // T3: other properties home-keep.txt asks for
        String device = "testdevice", buildId = "TEST.1234";   // R-560: home-keep.txt matches these
        boolean stockNeverShows;   // 4.4: the TV's own home does not come up
        boolean silent, dashFailsMarker, wizardAnswersHome, wizardOwnsWifi, castInWizard, nokia, refuseSwitch, noRoleManager, emptyResolve;
        String rolesTail = "";   // more of `dumpsys role` after the HOME role: the next role, another profile
        boolean roleRejected, homeRejected, ignoreRoleBack, roleStays, oldRoleCmd, appopRefused;
        String exactAlarm = "default";
        String maker = "Google", adbPort = "", bucket = "10", bootId = "boot-1";
        int reboots;
        long memAvailKb = 1024000;
        boolean autoStartOps;
        boolean makerNamesService;  // a maker's Android that writes the component; plain Android (every fake Google TV) writes only the label
        int refuseBinds;            // 4.4: how many times the TV refuses to bind «إضافات تلفزيونك» (a TCL's TclAppBoot); a put of the list with it is one try
        int extrasListPuts;
        int emptyLists;   // R-1000: the list's question gets an empty answer this many times
        boolean muteSettings;   // ... and every «settings get» says nothing at all
        // the Wi-Fi (read only by the setup): connected, how many networks are saved; lost when the wizard goes off (wifiGoesWithWizard)
        boolean wifiConnected = true, wifiGoesWithWizard, homeNotInFront, wifiSilent;
        int savedNetworks = 1;
        int wizardNets = 1, otherNets = 0;   // 4.3 A3: how many saved networks the wizard owns (when wizardOwnsWifi), and others'
        boolean rescueArmed, rescueRefuses, rescueOld, rescueStays, homesSilent;  // 4.4 (R7): the rescue app's fallback home (RescueHome), turned on by the rescue itself when adb asks (R-1477); a TV may refuse it. Old: an app from before the receiver; stays: the broadcast to turn it off is not delivered; silent: the TV does not list its homes
        String otherHomes = "";              // 4.3 A3: more lines of query-activities (another maker's home, a FallbackHome)
        /** R-1461: the TV's own home is named by Android and does not work: "crashes" (never seen), "flashes" (seen for a moment after each press), "unsaid" (the TV says nothing about its screen), "loops" (in front at every look, and another process each time: R-1495), "blinks" (R-1499: the same, and each look misses it: another screen, mostly no process); "" it works. The last two end only by «am force-stop» while Home is not theirs */
        String stockHow = "";
        boolean flashed;
        int pids;
        boolean stopped;
        String top;                 // what `am start` put in front (null: what Home shows)
        long dfTotal = 16777216, dfAvail = 12582912;
        final Set<String> stuck = new LinkedHashSet<>();   // a package the TV will not turn on again (factory_test)
        final List<String> log = new ArrayList<>();
        int slowBind, bindReads;    // R-1497: Android binds the add-on only so many looks after it was turned on
        boolean holdsHome; int homeReads = 9;   // R-1497: Android 11 and older hold ours back 5 s after Home: the first look after the key still sees the TV's own home

        boolean extrasBound() {
            String list = settings.getOrDefault("secure/enabled_accessibility_services", "");
            return list.contains("sa.urtv.extras/sa.urtv.home.ExtrasA11yService") && installed.contains("sa.urtv.extras") && extrasListPuts > refuseBinds;
        }

        String home() {
            if (emptyResolve) return "";
            String h = roleHolder;
            if (ignoreRoleBack && h.equals("sa.urtv.home") && refuseSwitch) return "com.google.android.tungsten.setupwraith/.RecoveryActivity";   // stuck on the setup wizard's recovery screen
            if (h.equals("sa.urtv.home") && !off.contains("sa.urtv.home")) return refuseSwitch && !extrasBound() ? stockPkg + "/.home.HomeActivity" : "sa.urtv.home/.MainActivity";   // 4.4: the add-on's watch brings ours back
            if (off.contains(h)) return "com.google.android.tungsten.setupwraith/.RecoveryActivity";
            return h + "/.home.HomeActivity";
        }

        /** 4.4 beta 3: every command any scenario sends, for tests/pair_commands_test.py (URTV_CMDLOG names the file; nothing is written without it) */
        static final java.util.Set<String> ALL = java.util.Collections.synchronizedSet(new java.util.TreeSet<String>());
        static {
            final String to = System.getenv("URTV_CMDLOG");
            if (to != null) Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                try (java.io.PrintWriter w = new java.io.PrintWriter(new java.io.OutputStreamWriter(new java.io.FileOutputStream(to, true), java.nio.charset.StandardCharsets.UTF_8))) {
                    synchronized (ALL) { for (String c : ALL) w.println(c.replace("\\", "\\\\").replace("\n", "\\n")); }
                } catch (java.io.IOException ignored) { }
            }));
        }

        public AdbClient.Result run(String command) {
            log.add(command);
            ALL.add(command);
            String body = command.contains("\necho URTV_RC=") ? command.substring(0, command.indexOf("\necho URTV_RC=")) : command;
            if (silent) return new AdbClient.Result("", 0);
            String out = answer(body);
            int code = 0;
            if (roleRejected && body.startsWith("cmd role add-role-holder") && body.endsWith("sa.urtv.home")) code = 1;
            if (homeRejected && body.startsWith("cmd package set-home-activity") && body.contains("sa.urtv.home")) code = 1;
            return new AdbClient.Result(out, code);
        }

        /** 4.4: ClearGuard's timers: {when, the trial's number, the apps}. They live in the TV's shell: a lost adb does not end them, a start of the TV does */
        java.util.function.LongSupplier clock = () -> 0;
        final List<Object[]> timers = new ArrayList<>();
        final Map<String, String> backFiles = new java.util.TreeMap<>();   // a list's file: the number in it
        String backFile() { return String.join(",", backFiles.values()); }
        boolean noTimer;   // the TV does not take it
        boolean forgetsHome;   // R-1035, Android 8 and 9: a new home on the TV, and the chosen one is forgotten (a chooser of «android» answers Home)
        void tick() {
            for (Object[] t : new ArrayList<>(timers)) if (clock.getAsLong() >= (Long) t[0]) { timers.remove(t); if (t[1].equals(backFiles.get(t[3]))) for (String p : ((String) t[2]).split(" ")) if (!stuck.contains(p)) off.remove(p); }
        }

        String answer(String c) {
            if (c.equals(ClearGuard.TAKE)) { backFiles.clear(); return ""; }
            if (c.contains("; setsid sh -c 'echo ")) {
                if (noTimer) return "";
                String num = c.replaceAll("(?s).*setsid sh -c 'echo (\\d+) > .*", "$1"), bf = c.replaceAll("(?s).*setsid sh -c 'echo \\d+ > (\\S+); .*", "$1");
                if (!c.startsWith("rm -f " + bf + "; setsid")) throw new IllegalStateException("the timer of another list goes: " + c);
                backFiles.put(bf, num);
                timers.add(new Object[] {clock.getAsLong() + ClearGuard.SECONDS * 1000L, num, c.replaceAll("(?s).*for p in (.*); do pm enable.*", "$1"), bf});
                return num + "\n";
            }
            if (c.equals(InputGuard.HANDLERS)) return "== settings\n    com.android.tv.settings/.MainSettings\n== tv\nEND_OF_LIST\n";   // disable.sh's handler guard (4.4): the stock Settings answers, nothing in the safe list does
            if (c.startsWith("s=$(getprop ro.build.version.sdk); for p in ")) return "END_OF_LIST\n";   // disable.sh's input guard (InputGuard): no input driver here
            if (!c.endsWith("; echo END_OF_LIST") && c.contains("; ")) {   // a line of several commands (the backup's, autostart's): each one's answer in turn
                StringBuilder b = new StringBuilder();
                for (String part : c.split("; ")) b.append(answer(part));
                return b.toString();
            }
            c = c.replace(" 2> /dev/null", "").replace(" 2>&1", "");
            if (c.startsWith("dumpsys package com.google.android.tungsten.setupwraith"))   // a Chromecast: the cast credentials are in the wizard
                return castInWizard ? "    x/com.google.android.libraries.tv.setupwraith.libs.castinfo.CastInfoProvider\n" : "";
            if (c.startsWith("echo '")) return c.substring(6, c.lastIndexOf('\'')) + "\n";
            if (c.equals("true") || c.equals("appops write-settings") || c.startsWith("pm trim-caches")) return "";
            if (c.startsWith("dumpsys activity settings")) return "";
            if (c.startsWith("getprop ") && props.containsKey(c.substring(8))) return props.get(c.substring(8)) + "\n";
            if (c.startsWith("getprop ro.product.model")) return "Test TV\n";
            if (c.startsWith("getprop ro.product.manufacturer") || c.startsWith("getprop ro.product.brand")) return maker + "\n";
            if (c.startsWith("getprop ro.product.device")) return device + "\n";
            if (c.startsWith("getprop ro.build.id")) return buildId + "\n";
            if (c.startsWith("getprop ro.build.version.release")) return "14\n";
            if (c.startsWith("getprop ro.build.type")) return "user\n";
            if (c.startsWith("getprop persist.adb.tcp.port")) return adbPort + "\n";
            if (c.startsWith("device_config get activity_manager ")) return settings.getOrDefault("dc/" + c.substring(c.lastIndexOf(' ') + 1), "null") + "\n";
            if (c.startsWith("device_config put activity_manager ")) { String[] w = c.split(" "); settings.put("dc/" + w[3], w[4]); return ""; }
            if (c.startsWith("device_config delete activity_manager ")) { settings.remove("dc/" + c.substring(c.lastIndexOf(' ') + 1)); return ""; }
            if (c.startsWith("am get-standby-bucket ")) return bucket + "\n";
            if (c.startsWith("am set-standby-bucket ")) { String b = c.substring(c.lastIndexOf(' ') + 1); bucket = b.equals("restricted") ? "45" : b.equals("rare") ? "40" : b.equals("active") ? "10" : bucket; return ""; }
            if (c.startsWith("appops get com.android.vending ")) { String op = c.substring(c.lastIndexOf(' ') + 1); return appops.containsKey("ps/" + op) ? op + ": " + appops.get("ps/" + op) + "\n" : "No operations.\n"; }
            if (c.startsWith("cmd appops set com.android.vending ")) { String[] w = c.split(" "); if (w[5].equals("default")) appops.remove("ps/" + w[4]); else appops.put("ps/" + w[4], w[5]); return ""; }
            if (c.matches("(cmd )?appops (get|set) sa\\.urtv\\.[a-z]+ ((APP_)?AUTO_START|ASSOC_START).*")) {
                String[] w = c.replaceFirst("^cmd ", "").split(" ");
                if (!autoStartOps) return "Error: Unknown operation string: " + w[3] + "\n";
                if (w[1].equals("set")) { appops.put(w[2] + "/" + w[3], w[4]); return ""; }
                return appops.containsKey(w[2] + "/" + w[3]) ? w[3] + ": " + appops.get(w[2] + "/" + w[3]) + "\n" : "No operations.\n";
            }
            if (c.startsWith("df -k /data")) return "/dev/block/dm-5 " + dfTotal + " 1 " + dfAvail + " 25% /data\n";
            if (c.equals("pm list packages") || c.equals("pm list packages -d")) {
                String a = answer(c + "; echo END_OF_LIST");
                return a.endsWith("END_OF_LIST\n") ? a.substring(0, a.length() - "END_OF_LIST\n".length()) : a;
            }
            if (c.matches("pm list packages [A-Za-z0-9_.]+")) {
                String q = c.substring(c.lastIndexOf(' ') + 1);
                StringBuilder b = new StringBuilder();
                for (String p : installed) if (p.contains(q)) b.append("package:").append(p).append('\n');
                return b.toString();
            }
            if (c.equals("cat /proc/sys/kernel/random/boot_id")) return bootId + "\n";
            if (c.equals("reboot")) { reboots++; return ""; }
            if (c.equals("sync")) return "";
            if (c.startsWith("input keyevent")) { top = null; flashed = false; homeReads = 0; return ""; }
            if (c.startsWith("grep -E 'MemTotal")) return "MemTotal:        2048000 kB\nMemAvailable:     " + memAvailKb + " kB\nSwapTotal:        512000 kB\nSwapFree:         500000 kB\n";
            if (c.startsWith("dumpsys meminfo")) return "Total RAM: 2,048,000K\nFree RAM: 900,000K\n";
            if (c.startsWith("ps -A")) return "312\n";
            if (c.startsWith("top -b")) return "Tasks: 300 total\n400%cpu  10%user   0%nice  10%sys 380%idle\n";
            if (c.startsWith("pm list packages -d | wc -l")) return off.size() + "\n";
            if (c.startsWith("dumpsys package ")) {
                String p = c.split(" ")[2];
                return installed.contains(p) ? "    versionCode=151 minSdk=26 targetSdk=30\n    versionName=4.0\n" : "";
            }
            if (c.startsWith("pm uninstall ")) { String p = c.substring(c.lastIndexOf(' ') + 1); installed.remove(p); off.remove(p); return "Success\n"; }
            if (c.startsWith("getprop ro.product.cpu.abi")) return "arm64-v8a,armeabi-v7a,armeabi\n";
            if (c.startsWith("getprop ro.build.display.id")) return "TEST.1234\n";
            if (c.startsWith("getprop ro.build.version.sdk")) return sdk + "\n";
            if (c.equals("pm list features")) return "feature:android.hardware.touchscreen\nfeature:android.software.leanback\n";
            if (c.equals("pm list packages; echo END_OF_LIST")) {
                StringBuilder b = new StringBuilder("package:android\n");
                for (String p : installed) b.append("package:").append(p).append('\n');
                return b.append("END_OF_LIST\n").toString();
            }
            if (c.equals("pm list packages -d; echo END_OF_LIST")) {
                StringBuilder b = new StringBuilder();
                for (String p : off) b.append("package:").append(p).append('\n');
                return dashFailsMarker ? b.toString() : b.append("END_OF_LIST\n").toString();
            }
            if (c.equals("pm list packages -s -u; echo END_OF_LIST")) {
                StringBuilder b = new StringBuilder("package:android\n");
                for (String p : gone) b.append("package:").append(p).append('\n');
                for (String p : installed) if (!p.startsWith("sa.urtv.")) b.append("package:").append(p).append('\n');
                return b.append("END_OF_LIST\n").toString();
            }
            if (c.startsWith("cmd package install-existing --user 0 ")) {
                String p = c.substring(c.lastIndexOf(' ') + 1);
                if (keepsGone || !gone.remove(p)) return "Package " + p + " doesn't exist\n";
                installed.add(p);
                if (forgetsHome && p.equals(stockPkg)) roleHolder = "android";
                return "Package " + p + " installed for user: 0\n";
            }
            if (c.startsWith("pm disable-user --user 0 ")) {
                String p = c.substring(c.lastIndexOf(' ') + 1);
                if (nokia && p.equals(stockPkg)) return "java.lang.SecurityException: This command is illegal\n";
                if (installed.contains(p) && !p.equals("sa.urtv.home")) off.add(p);
                if (p.equals("com.google.android.tungsten.setupwraith") && wifiGoesWithWizard) { savedNetworks = 0; wifiConnected = false; }   // Android removes the wizard's networks
                return "Package " + p + " new state: disabled-user\n";
            }
            if (c.startsWith("am broadcast ") && c.contains(" -n sa.urtv.rescue/sa.urtv.home.setup.RescueHomeReceiver ")) {   // the rescue turns its own alias on and off
                if (installed.contains(RescueHome.PKG) && !rescueOld && !(rescueStays && c.contains(".HOME_OFF")) && c.contains(" --include-stopped-packages ") && !(rescueRefuses && c.contains(".HOME_ON"))) rescueArmed = c.contains(" -a sa.urtv.rescue.HOME_ON");
                return "Broadcasting: Intent\nBroadcast completed: result=0\n";
            }
            if (c.matches("pm (enable|disable|disable-user|default-state) .*[A-Za-z0-9_]/[A-Za-z0-9_.].*")) return "java.lang.SecurityException: Shell cannot change component state for " + RescueHome.ALIAS + " to 1\n";   // R-1477: Android 7.1 and later, every app that is not a test build
            if (c.startsWith("pm enable ")) { String p = c.substring(c.lastIndexOf(' ') + 1); if (forgetsHome && off.contains(p) && p.equals(stockPkg)) roleHolder = "android"; if (!stuck.contains(p)) off.remove(p); return "Package " + p + " new state: enabled\n"; }
            if (c.startsWith("pm grant ")) return "";
            if (c.startsWith("appops get sa.urtv.home SCHEDULE_EXACT_ALARM")) return "SCHEDULE_EXACT_ALARM: " + exactAlarm + "; time=+1d\n";
            if (c.startsWith("appops set sa.urtv.home SCHEDULE_EXACT_ALARM ")) { if (!appopRefused) exactAlarm = c.substring(c.lastIndexOf(' ') + 1); return ""; }
            if (c.startsWith("appops get sa.urtv.home REQUEST_INSTALL_PACKAGES")) return appops.containsKey("REQUEST_INSTALL_PACKAGES") ? "REQUEST_INSTALL_PACKAGES: " + appops.get("REQUEST_INSTALL_PACKAGES") + "\n" : "No operations.\n";
            if (c.startsWith("appops set sa.urtv.home REQUEST_INSTALL_PACKAGES ")) { if (!appopRefused) appops.put("REQUEST_INSTALL_PACKAGES", c.substring(c.lastIndexOf(' ') + 1)); return ""; }
            if (c.startsWith("dumpsys webviewupdate")) return webview + "\n";
            if (muteSettings && c.startsWith("settings get ")) return "\n";
            if (c.equals("settings get secure enabled_accessibility_services") && emptyLists > 0) { emptyLists--; return "\n"; }
            if (c.startsWith("settings get ")) { String[] w = c.split(" "); return settings.getOrDefault(w[2] + "/" + w[3], "null") + "\n"; }
            if (c.startsWith("settings put ")) { String[] w = c.split(" "); settings.put(w[2] + "/" + w[3], w[4].replace("'", "")); if (c.contains("ExtrasA11yService")) { extrasListPuts++; bindReads = 0; } return ""; }
            if (c.startsWith("dumpsys accessibility") && bindReads++ < slowBind) return "     Bound services:{}\n";
            if (c.startsWith("dumpsys accessibility")) return extrasBound() ? (makerNamesService ? "  Bound services:{Service[label=x, component=ComponentInfo{sa.urtv.extras/sa.urtv.home.ExtrasA11yService}]}\n" : "     Bound services:{Service[label=إضافات تلفزيونك, feedbackType[FEEDBACK_GENERIC], capabilities=1, eventTypes=TYPE_WINDOW_STATE_CHANGED, notificationTimeout=0, requestA11yBtn=false]}\n") : "  Bound services:{}\n";
            if (c.startsWith("am start -a android.settings.SETTINGS")) { top = "com.android.tv.settings/.MainSettings"; return ""; }
            if (c.startsWith("settings delete ")) { String[] w = c.split(" "); settings.remove(w[2] + "/" + w[3]); return ""; }
            if (c.startsWith("dumpsys role")) return noRoleManager ? "" : "        name=android.app.role.HOME\n        fallback_enabled=true\n        holders=" + roleHolder + "\n" + rolesTail;
            if (oldRoleCmd && c.startsWith("cmd role get-role-holders")) return "Unknown command: get-role-holders\n";   // Android 10 to 13
            if (c.startsWith("cmd role get-role-holders")) return noRoleManager ? "" : roleHolder + "\n";
            if (c.startsWith("cmd role add-role-holder")) {
                String who = c.substring(c.lastIndexOf(' ') + 1);
                if (roleRejected && who.equals("sa.urtv.home")) return "Error\n";
                if ((ignoreRoleBack || roleStays) && !who.equals("sa.urtv.home")) return "";
                roleHolder = who;
                return "";
            }
            if (c.startsWith("cmd package set-home-activity")) {   // Android 9 and older have no role: the home activity is who answers Home (R-560's give-back)
                if (Integer.parseInt(sdk) < 29) { String comp = c.substring(c.lastIndexOf(' ') + 1).replace("'", ""); roleHolder = comp.substring(0, comp.indexOf('/')); }
                return "";
            }
            if (c.startsWith("cmd package resolve-activity")) return home() + "\n";
            if (c.startsWith("cmd package query-receivers") && c.contains("sa.urtv.rescue.HOME_ON")) return installed.contains(RescueHome.PKG) && !rescueOld ? "1 receivers found:\n  Receiver #0:\n    priority=0\n    sa.urtv.rescue/sa.urtv.home.setup.RescueHomeReceiver\n" : "No receivers found\n";
            if (homesSilent && c.startsWith("cmd package query-activities")) return "";
            if (c.startsWith("cmd package query-activities")) return "2 activities found:\n  Activity #0:\n    priority=0\n" + (off.contains(stockPkg) || gone.contains(stockPkg) ? "" : "    " + stockPkg + "/.home.HomeActivity\n")   // Android leaves out what is off
                + (wizardAnswersHome ? "  Activity #1:\n    com.google.android.tungsten.setupwraith/.RecoveryActivity\n" : "") + otherHomes
                + (rescueArmed ? "    " + RescueHome.ALIAS + "\n" : "");
            if (c.equals("cmd wifi status")) return wifiSilent ? "" : wifiConnected ? "Wifi is enabled\nWifi is connected to \"net\"\n" : "Wifi is enabled\nWifi is not connected\n";
            if (c.equals("cmd wifi list-networks")) {
                if (wifiSilent) return "";
                if (savedNetworks == 0) return "No networks\n";
                StringBuilder b = new StringBuilder("Network Id      SSID                         Security type\n");
                for (int i = 0; i < savedNetworks; i++) b.append(i).append("            net").append(i).append("                         wpa2-psk\n");
                return b.toString();
            }
            if (c.equals("echo W_END")) return "W_END\n";
            if (c.equals("echo L_END")) return wifiSilent ? "" : "L_END\n";
            if (c.startsWith("am start -a android.intent.action.MAIN -n '")) {   // 4.4: the TV's own home opened by its name (stockSeen)
                String comp = c.substring(c.indexOf('\'') + 1, c.lastIndexOf('\''));
                if (!stockNeverShows && installed.contains(comp.substring(0, comp.indexOf('/'))) && !off.contains(comp.substring(0, comp.indexOf('/')))) top = comp;
                return "Starting: Intent { act=android.intent.action.MAIN }\n";
            }
            if (c.startsWith("am start -a android.intent.action.MAIN -c android.intent.category.HOME -p ")) {   // the same, when only the package is known (the home that held Home before)
                String p = c.substring(c.lastIndexOf(' ') + 1);
                if (!stockNeverShows && installed.contains(p) && !off.contains(p)) top = p + "/.Home";
                return "";
            }
            if (c.startsWith("am start -W")) {
                if (!homeNotInFront) top = "sa.urtv.home/.MainActivity";
                return "Starting: Intent { act=android.intent.action.MAIN }\nStatus: ok\nLaunchState: COLD\n";
            }
            if (c.startsWith("dumpsys wifi")) {
                if (!wizardOwnsWifi) return "  cname=android.uid.system\n";
                StringBuilder w = new StringBuilder();
                for (int i = 0; i < wizardNets; i++) w.append("  cname=com.google.android.tungsten.setupwraith\n");
                for (int i = 0; i < otherNets; i++) w.append("  cname=android.uid.system\n");
                return w.toString();
            }
            if (c.equals("am force-stop " + stockPkg)) { stopped = !roleHolder.equals(stockPkg); return ""; }
            if (c.startsWith("pidof ") && c.endsWith(" " + stockPkg) && stopped) return "\n";
            if (c.startsWith("pidof ") && c.endsWith(" " + stockPkg) && stockHow.equals("blinks")) return ++pids % 3 == 0 ? pids + "\n" : "\n";
            if (c.startsWith("pidof ") && c.endsWith(" " + stockPkg) && (stockHow.equals("once") || stockHow.equals("away"))) return ++pids <= (stockHow.equals("once") ? 1 : 4) ? "812\n" : "813\n";   // R-1578: Android ended it once and it lives since: in front, or behind the app a person watches
            if (c.startsWith("pidof ")) return stockHow.equals("loops") && c.endsWith(" " + stockPkg) ? ++pids + "\n" : "812\n";
            if (c.startsWith("dumpsys activity") && !stockHow.isEmpty() && !stockHow.equals("loops") && !stockHow.equals("once") && (top != null ? top : home()).startsWith(stockPkg + "/")) {
                if (stockHow.equals("unsaid")) return "";
                boolean seen = stockHow.equals("flashes") && !flashed;
                flashed = true;
                if (!seen) return "  mResumedActivity: ActivityRecord{abc u0 " + RescueHome.ALIAS + " t6}\n";
            }
            if (holdsHome && top == null && c.startsWith("dumpsys activity activities") && homeReads++ == 0) return "  mResumedActivity: ActivityRecord{abc u0 " + stockPkg + "/.home.HomeActivity t5}\n";
            if (c.startsWith("dumpsys activity")) return "  mResumedActivity: ActivityRecord{abc u0 " + (top != null ? top : home()) + " t5}\n";
            if (c.startsWith("input keyevent") || c.startsWith("am force-stop") || c.startsWith("cmd notification")) return "";
            return "unknown command: " + c + "\n";
        }

        int count(String prefix) { int n = 0; for (String l : log) if (l.startsWith(prefix)) n++; return n; }
    }

    static class Mem implements SetupEngine.Store {
        final Map<String, String> files = new HashMap<>();
        /** 4.4 (HomeTrust): a TV whose remote has proved itself, so the switch, its safety switch and its undo are tested as they were; any other state is given by name */
        Mem() { this(HomeTrust.State.PASSED); }
        Mem(HomeTrust.State s) { if (s != null) files.put(HomeTrust.FILE, HomeTrust.of(s).text()); }
        public String get(String name) { return files.get(name); }
        public void put(String name, String text) { files.put(name, text); }
        /** what the engine wrote (without the state above, which was there) */
        Set<String> names() { Set<String> n = new java.util.TreeSet<>(files.keySet()); n.remove(HomeTrust.FILE); return n; }
    }

    static final class Dead implements SetupEngine.Deadman {
        int armed = 0, disarmed = 0;
        boolean works = true, exact = true;
        public boolean arm(int seconds) { if (works) armed++; return works; }
        public void disarm() { disarmed++; }
        public boolean exact() { return exact; }
    }

    /** 4.4 (R7): a TV where «عطّل واجهة المصنع» is offered: the rescue app installed, and the home switch failed once (HomeFails) */
    static FakeTv factoryTv() { FakeTv t = tv(); t.installed.add(RescueHome.PKG); return t; }
    static Mem factoryMem() { Mem m = new Mem(); m.put(HomeFails.FILE, "1\n"); return m; }

    static FakeTv tv() {
        FakeTv t = new FakeTv();
        t.installed.addAll(Arrays.asList(SetupLists.SAFE));
        t.installed.addAll(Arrays.asList("com.google.android.apps.tv.launcherx", "com.android.vending", "com.tcl.airplay2", "sa.urtv.home", "sa.urtv.screensaver",
            "com.google.android.tungsten.setupwraith", "com.google.android.leanbacklauncher.recommendations", "com.tcl.tv.tclhome_passive"));
        t.off.add("com.tcl.bi");            // already off before UrTV: never ours
        t.settings.put("secure/screensaver_components", "com.google.android.apps.tv.dreamx/.service.Dream");
        t.settings.put("secure/screensaver_enabled", "1");
        return t;
    }

    static SetupEngine engine(FakeTv t, Mem m, Dead d, List<String> said) {
        return new SetupEngine(t, m, said::add, d, ms -> { }, "2026-10-27 12:00:00");
    }

    static String snapshot(FakeTv t) {
        return new TreeSet<>(t.off) + "|" + roleHolderOf(t) + "|" + new TreeSet<>(t.settings.entrySet().stream().map(e -> e.getKey() + "=" + e.getValue()).collect(java.util.stream.Collectors.toList()))
            + "|" + t.exactAlarm + "|" + (t.appops.getOrDefault("REQUEST_INSTALL_PACKAGES", "default").equals("default") ? "" : t.appops);   // Android's own default is the same as never set
    }

    static String roleHolderOf(FakeTv t) { return t.roleHolder; }

    static String notice(SetupEngine.Result result) {
        return notice(result, new Mem());
    }

    static String notice(SetupEngine.Result result, Mem store) {
        SetupRunner.Step step = new SetupRunner.Step("home");
        step.state = SetupRunner.State.valueOf(result.status.name());
        step.reason = result.message;
        return SetupRunner.homeNotice(Arrays.asList(step), store, text -> text);
    }

    static void line(String s) { System.out.println(s); }

    /** home-switch.json as 4.3.8 writes it (SetupEngine.journalWrite of v4.3.737) */
    static String journal438(String state, String holder, String stockBefore) {
        return "{\n  \"nonce\": \"app\",\n  \"state\": \"" + state + "\",\n  \"stock\": \"" + GOOGLE_TV + "/.home.HomeActivity\",\n  \"role_holder_before\": \"" + holder
            + "\",\n  \"wizard_before\": \"enabled\",\n  \"stock_before\": \"" + stockBefore + "\",\n  \"safety_switch\": \"armed\",\n  \"written\": \"2026-10-27 12:00:00\",\n  \"step\": \"verify\"\n}\n";
    }

    /** Google's home is on it and off, its maker's own is in use; ours holds Home now */
    static FakeTv makerTv() { FakeTv t = tv(); t.stockPkg = "com.maker.desk"; t.installed.add("com.maker.desk"); t.off.add(GOOGLE_TV); t.roleHolder = "sa.urtv.home"; return t; }

    public static void main(String[] a) throws Exception {
        testedTvs();
        SetupEngine.KEEP_STOCK_ON = false;   // these scenarios are the OLD switch's rules (the safe order, the wizard asked about the Wi-Fi); 4.3.2's keep-the-stock-home switch has its own scenarios (stockhome_test.py)
        // A: a healthy TV, the whole run, then the undo puts everything back
        FakeTv t = tv(); Mem m = new Mem(); Dead d = new Dead(); List<String> said = new ArrayList<>();
        String before = snapshot(t);
        SetupEngine e = engine(t, m, d, said);
        SetupEngine.Result pre = e.precheck(), gr = e.grants(), de = e.debloat(), ss = e.screensaver(), ho = e.home();
        line("A_steps " + pre.status + " " + gr.status + " " + de.status + " " + ss.status + " " + ho.status);
        TreeSet<String> ledger = new TreeSet<>(SetupEngine.ledgerNames(m.get("disabled-by-us.txt")));
        line("A_ledger " + String.join(",", ledger));
        line("A_journal " + m.get("home-switch.json").replace("\n", "|").replaceAll("\"written\": \"[^\"]*\"", "\"written\": \"W\""));
        line("A_home " + t.roleHolder + " " + t.home() + " armed=" + d.armed + " disarmed=" + d.disarmed + " helpersOff=" + (t.off.contains("com.tcl.tv.tclhome_passive") && t.off.contains("com.google.android.leanbacklauncher.recommendations")));
        line("A_after_off_stock " + t.off.contains("com.google.android.apps.tv.launcherx"));
        line("A_screensaver " + t.settings.get("secure/screensaver_components"));
        SetupEngine.Result un = e.undo();
        line("A_undo " + un.status + " " + t.roleHolder + " " + t.home() + " " + t.settings.get("secure/screensaver_components") + " ledger=[" + m.get("disabled-by-us.txt").trim() + "]");
        line("A_same " + (snapshot(t).equals(before)) + " " + new TreeSet<>(t.off));
        line("A_journal_state " + e.journal("state"));
        // A2: running it twice changes nothing more (the ledger keeps once each; Home is already ours)
        FakeTv t2 = tv(); Mem m2 = new Mem(); Dead d2 = new Dead(); List<String> said2 = new ArrayList<>();
        SetupEngine e2 = engine(t2, m2, d2, said2);
        e2.precheck(); e2.grants(); e2.debloat(); e2.screensaver(); e2.home();
        String ledger1 = m2.get("disabled-by-us.txt");
        e2.precheck(); e2.grants(); e2.debloat(); e2.screensaver(); SetupEngine.Result again = e2.home();
        line("A2 " + ledger1.equals(m2.get("disabled-by-us.txt")) + " " + again.status + " " + again.message.startsWith("تلفزيونك هو الشاشة الرئيسية أصلاً"));
        // B: the TV does not end the list of disabled packages: nothing is turned off, nothing remembered
        FakeTv tb = tv(); tb.dashFailsMarker = true; Mem mb = new Mem();
        SetupEngine.Result rb = engine(tb, mb, new Dead(), new ArrayList<>()).debloat();
        line("B " + rb.status + " disables=" + tb.count("pm disable-user") + " ledger=" + mb.get("disabled-by-us.txt"));
        // Kheal (report row 765, R-362): an earlier setup turned com.tcl.partnercustomizer off; it is protected now: the next run turns it back on and drops it from the ledger,
        // and leaves alone what the ledger does not hold (a package the maker had off) and what is still on the safe list
        FakeTv tk = tv(); tk.installed.add("com.tcl.partnercustomizer"); tk.off.add("com.tcl.partnercustomizer"); tk.installed.add("com.maker.off"); tk.off.add("com.maker.off");
        Mem mk = new Mem(); mk.put("disabled-by-us.txt", "com.tcl.partnercustomizer\ncom.tcl.messagebox\n");
        SetupEngine.Result rk = engine(tk, mk, new Dead(), new ArrayList<>()).debloat();
        line("Kheal " + rk.status + " partnerOff=" + tk.off.contains("com.tcl.partnercustomizer") + " makerOff=" + tk.off.contains("com.maker.off")
            + " ledgerHas=" + SetupEngine.ledgerNames(mk.get("disabled-by-us.txt")).contains("com.tcl.partnercustomizer") + " healed=" + SetupEngine.healed(Arrays.asList("com.tcl.partnercustomizer", "com.tcl.bi", "x.y"), new LinkedHashSet<>(Arrays.asList("com.tcl.partnercustomizer", "com.tcl.bi"))));
        // Kacct (4.4, a TCL on Android 12: the accounts page showed errors after the setup): Google's partner setup and the TCL account an earlier setup
        // turned off (the safe list had them), and a sync adapter a community list turned off, are turned back on and leave the ledger
        FakeTv ta = tv(); for (String p : new String[]{"com.google.android.partnersetup", "com.tcl.usercenter", "com.google.android.syncadapters.calendar"}) { ta.installed.add(p); ta.off.add(p); }
        Mem ma = new Mem(); ma.put("disabled-by-us.txt", "com.google.android.partnersetup\ncom.tcl.usercenter\ncom.google.android.syncadapters.calendar\ncom.tcl.messagebox\n");
        SetupEngine.Result ra = engine(ta, ma, new Dead(), new ArrayList<>()).debloat();
        line("Kacct " + ra.status + " off=" + ta.off.contains("com.google.android.partnersetup") + ta.off.contains("com.tcl.usercenter") + ta.off.contains("com.google.android.syncadapters.calendar")
            + " ledger=" + SetupEngine.ledgerNames(ma.get("disabled-by-us.txt")).contains("com.google.android.partnersetup") + " disables=" + ta.count("pm disable-user --user 0 com.google.android.partnersetup"));
        // C: a TV that answers nothing at all: nothing counts as done, nothing is changed
        FakeTv tc = tv(); tc.silent = true; Mem mc = new Mem(); Dead dc = new Dead();
        SetupEngine ec = engine(tc, mc, dc, new ArrayList<>());
        line("C " + ec.precheck().status + " " + ec.debloat().status + " " + ec.screensaver().status + " " + ec.home().status + " " + ec.undo().status
            + " changes=" + (tc.count("pm disable-user") + tc.count("settings put") + tc.count("cmd role add") + tc.count("pm enable")) + " files=" + mc.names()
            + " armed=" + dc.armed);
        // D: Home does not open ours: the stock home is put back, the safety switch is disarmed, the journal says restored
        FakeTv td = tv(); td.refuseSwitch = true; Mem md = new Mem(); Dead dd = new Dead();
        SetupEngine ed = engine(td, md, dd, new ArrayList<>());
        SetupEngine.Result rd = ed.home();
        line("D " + rd.status + " " + td.roleHolder + " stockOff=" + td.off.contains(td.stockPkg) + " wizOff=" + td.off.contains("com.google.android.tungsten.setupwraith")
            + " armed=" + dd.armed + " disarmed=" + dd.disarmed + " state=" + ed.journal("state"));
        // E: a box that answers «illegal» to disabling its own home (Nokia): skipped, as before
        FakeTv te = tv(); te.nokia = true; Mem me = new Mem(); Dead de2 = new Dead();
        SetupEngine ee = engine(te, me, de2, new ArrayList<>());
        SetupEngine.Result re = ee.home();
        line("E " + re.status + " " + te.roleHolder + " stockOff=" + te.off.contains(te.stockPkg) + " state=" + ee.journal("state") + " disarmed=" + de2.disarmed);
        // F: the WebView is too old, or unknown: the screensaver is left alone
        FakeTv tf = tv(); tf.webview = "Current WebView package (name, version): (com.google.android.webview, 53.0.2785.124)"; Mem mf = new Mem();
        SetupEngine.Result rf = engine(tf, mf, new Dead(), new ArrayList<>()).screensaver();
        FakeTv tg = tv(); tg.webview = ""; SetupEngine.Result rg = engine(tg, new Mem(), new Dead(), new ArrayList<>()).screensaver();
        FakeTv th = tv(); th.installed.remove("sa.urtv.screensaver"); SetupEngine.Result rh = engine(th, new Mem(), new Dead(), new ArrayList<>()).screensaver();
        FakeTv t58 = tv(); t58.webview = "Current WebView package (name, version): (com.android.webview, 58.0.3029.125)";
        line("F58 " + engine(t58, new Mem(), new Dead(), new ArrayList<>()).screensaver().status);   // R-1002: the first Android 8 brings 58, and the page is whole there
        line("F " + rf.status + " " + rg.status + " " + rh.status + " puts=" + (tf.count("settings put") + tg.count("settings put") + th.count("settings put")));
        // G: the wizard answers Home and owns the saved Wi-Fi: it is left on
        FakeTv tw = tv(); tw.wizardAnswersHome = true; tw.wizardOwnsWifi = true;
        SetupEngine.Result rw = engine(tw, new Mem(), new Dead(), new ArrayList<>()).home();
        line("G " + rw.status + " wizardDisabled=" + tw.count("pm disable-user --user 0 com.google.android.tungsten.setupwraith"));
        FakeTv tx = tv(); tx.wizardAnswersHome = true; tx.wizardOwnsWifi = false;
        engine(tx, new Mem(), new Dead(), new ArrayList<>()).home();
        line("G2 wizardDisabled=" + tx.count("pm disable-user --user 0 com.google.android.tungsten.setupwraith"));
        // G3: a Chromecast (the wizard holds the cast credentials), the Wi-Fi not the wizard's: the wizard stays on; G4: the person chose our home first
        FakeTv tcc = tv(); tcc.wizardAnswersHome = true; tcc.wizardOwnsWifi = false; tcc.castInWizard = true;
        SetupEngine.Result rcc = engine(tcc, new Mem(), new Dead(), new ArrayList<>()).home();
        line("G3 " + rcc.status + " wizardDisabled=" + tcc.count("pm disable-user --user 0 com.google.android.tungsten.setupwraith"));
        FakeTv tco = tv(); tco.wizardAnswersHome = true; tco.wizardOwnsWifi = false; tco.castInWizard = true; Mem mco = new Mem(); mco.put("cast.txt", "off\n");
        engine(tco, mco, new Dead(), new ArrayList<>()).home();
        line("G4 wizardDisabled=" + tco.count("pm disable-user --user 0 com.google.android.tungsten.setupwraith"));
        FakeTv tca = tv(); tca.wizardAnswersHome = true; tca.wizardOwnsWifi = true; tca.castInWizard = true;
        line("G5 asks=" + engine(tca, new Mem(), new Dead(), new ArrayList<>()).wizardOwnsWifi());
        // G6: a TCL whose wizard has the same provider (tester 4.2, a G07): not a Google cast device, the wizard goes as before
        FakeTv tct = tv(); tct.wizardAnswersHome = true; tct.wizardOwnsWifi = false; tct.castInWizard = true; tct.maker = "TCL";
        engine(tct, new Mem(), new Dead(), new ArrayList<>()).home();
        line("G6 wizardDisabled=" + tct.count("pm disable-user --user 0 com.google.android.tungsten.setupwraith")
            + " rule=" + SetupEngine.castDevice("Google\nsabrina\n x/castinfo.CastInfoProvider") + SetupEngine.castDevice("TCL\ng07\n x/castinfo.CastInfoProvider")
            + SetupEngine.castDevice("unknown\nkirkwood\n x/castinfo.CastInfoProvider") + SetupEngine.castDevice("Google\nsabrina\n"));
        // A3 (4.3): the wizard owns 3 of 4 saved networks: the ask says so and says «forget them all»; the count is in wifi-ask.txt
        FakeTv ta3 = tv(); ta3.wizardAnswersHome = true; ta3.wizardOwnsWifi = true; ta3.wizardNets = 3; ta3.otherNets = 1;
        List<String> sa3 = new ArrayList<>(); Mem ma3 = new Mem();
        boolean asked3 = engine(ta3, ma3, new Dead(), sa3).askWifi();
        line("A3wifi asked=" + asked3 + " file=" + ma3.get("wifi-ask.txt").trim().replaceAll("^asked .* owned=", "owned=") + " said=" + String.join("|", sa3).contains("3 من 4 شبكات واي فاي محفوظة باسم وسيط الإعداد. انسَ كل الشبكات المحفوظة")
            + " one=" + SetupEngine.ownersLine(1, 1).startsWith("شبكة الواي فاي المحفوظة باسم وسيط الإعداد. انسَ كل الشبكات المحفوظة")
            + " oneOfTwo=" + SetupEngine.ownersLine(1, 2).startsWith("شبكة من 2 شبكات واي فاي محفوظة") + " count=" + java.util.Arrays.toString(SetupEngine.owners("cname=com.google.android.tungsten.setupwraith x\n cname=android.uid.system\n")));
        // A3 (4.3): a CVTE TV (no Google home; its own com.cvte.tv.launcher answers Home): the switch is made with it as the stock home, and the undo gives it back
        FakeTv tcv = tv(); tcv.installed.remove("com.google.android.apps.tv.launcherx"); tcv.installed.add("com.cvte.tv.launcher");
        tcv.stockPkg = "com.cvte.tv.launcher"; tcv.roleHolder = "com.cvte.tv.launcher";
        tcv.otherHomes = "  Activity #2:\n    com.android.tv.settings/.FallbackHome\n  Activity #3:\n    com.android.settings/.FallbackHome\n";
        Mem mcv = new Mem(); SetupEngine ecv = engine(tcv, mcv, new Dead(), new ArrayList<>());
        SetupEngine.Result rcv = ecv.home();
        String afterCv = tcv.roleHolder + " stockOff=" + tcv.off.contains("com.cvte.tv.launcher");
        SetupEngine.Result ucv = engine(tcv, mcv, new Dead(), new ArrayList<>()).undo();
        line("A3cvte " + rcv.status + " stock=" + ecv.journal("stock") + " " + afterCv + " undo=" + ucv.status + " back=" + tcv.roleHolder + " stockOff=" + tcv.off.contains("com.cvte.tv.launcher")
            + " two=" + SetupEngine.otherHome("a.b/.H\nc.d/.H\n", new java.util.HashSet<>(java.util.Arrays.asList("a.b", "c.d")))
            + " notInstalled=" + SetupEngine.otherHome("com.cvte.tv.launcher/.L\n", new java.util.HashSet<>()));
        // L: no alarm could be set: the home switch does not start, nothing on the TV changes
        FakeTv tl = tv(); Mem ml = new Mem(); Dead dl = new Dead(); dl.works = false;
        SetupEngine el = engine(tl, ml, dl, new ArrayList<>());
        SetupEngine.Result rl = el.home();
        line("L " + rl.status + " state=" + el.journal("state") + " changes=" + (tl.count("cmd role add") + tl.count("pm disable-user") + tl.count("cmd package set-home")) + " deadline=[" + ml.get("home-deadline.txt") + "]");
        // M: the TV rejects the role (or the home activity): the stock home is never disabled, and it is put back and checked
        FakeTv tm = tv(); tm.roleRejected = true; Mem mm = new Mem(); Dead dm = new Dead();
        SetupEngine em = engine(tm, mm, dm, new ArrayList<>());
        SetupEngine.Result rm = em.home();
        line("M " + rm.status + " stockDisabled=" + tm.count("pm disable-user --user 0 com.google.android.apps.tv.launcherx") + " " + tm.roleHolder + " state=" + em.journal("state") + " disarmed=" + dm.disarmed);
        FakeTv tm2 = tv(); tm2.homeRejected = true; Mem mm2 = new Mem();
        SetupEngine.Result rm2 = engine(tm2, mm2, new Dead(), new ArrayList<>()).home();
        line("M2 " + rm2.status + " stockDisabled=" + tm2.count("pm disable-user --user 0 com.google.android.apps.tv.launcherx") + " " + tm2.roleHolder);
        // N: the stock home cannot be CONFIRMED back: not «restored», the safety switch is not disarmed, the journal stays «switching»; a later recovery finishes it
        FakeTv tn = tv(); tn.refuseSwitch = true; tn.ignoreRoleBack = true; Mem mn = new Mem(); Dead dn = new Dead();
        SetupEngine en = engine(tn, mn, dn, new ArrayList<>());
        SetupEngine.Result rn = en.home();
        line("N " + rn.status + " state=" + en.journal("state") + " disarmed=" + dn.disarmed + " deadlineSet=" + (en.deadline() > 0));
        tn.ignoreRoleBack = false; tn.refuseSwitch = false; tn.roleHolder = "com.google.android.tungsten.setupwraith";
        SetupEngine.Result rn2 = en.recoverIfCutOff();
        line("N2 " + (rn2 == null ? "null" : rn2.status) + " state=" + en.journal("state") + " disarmed=" + dn.disarmed + " deadline=" + en.deadline() + " " + tn.roleHolder);
        if (!notice(rn, mn).contains("رجّعنا الشاشة السابقة") || notice(rn, mn).contains("5 دقائق"))
            throw new AssertionError("restored Home");
        mn.put("home-switch.json", "{\n  \"state\": \"done\",\n}\n");
        if (!notice(rn, mn).startsWith("تلفزيونك صار الشاشة الرئيسية.")) throw new AssertionError("confirmed Home");
        // O: a journal value is never a shell word: a holder that is not a package name falls back to the stock home; a `$Inner` component is quoted
        FakeTv to = tv(); Mem mo = new Mem(); Dead dno = new Dead(); SetupEngine eo = engine(to, mo, dno, new ArrayList<>());
        eo.home();
        mo.put("home-switch.json", mo.get("home-switch.json").replace("\"role_holder_before\": \"com.google.android.apps.tv.launcherx\"", "\"role_holder_before\": \"x; reboot #\""));
        to.log.clear();
        eo.undo();
        boolean evil = false; for (String l : to.log) if (l.contains("reboot")) evil = true;
        line("O holderOk=" + !evil + " " + to.roleHolder);
        FakeTv tq = tv(); Mem mq = new Mem(); mq.put("screensaver-before.txt", "a.b/.C$Inner\n1\nnull\n");
        engine(tq, mq, new Dead(), new ArrayList<>()).undo();
        boolean quoted = false; for (String l : tq.log) if (l.contains("screensaver_components 'a.b/.C$Inner'")) quoted = true;
        line("O2 quoted=" + quoted);
        // Q: the permissions are read back; the exact-alarm mode is given back only when it was changed, as it was
        FakeTv tg1 = tv(); tg1.appopRefused = true; Mem mg1 = new Mem();
        SetupEngine eg1 = engine(tg1, mg1, new Dead(), new ArrayList<>());
        eg1.precheck();
        SetupEngine.Result rg1 = eg1.grants();
        FakeTv tg2 = tv(); tg2.exactAlarm = "allow"; Mem mg2 = new Mem(); SetupEngine eg2 = engine(tg2, mg2, new Dead(), new ArrayList<>());
        eg2.precheck(); eg2.grants(); eg2.undo();
        FakeTv tg3 = tv(); tg3.exactAlarm = "ignore"; Mem mg3 = new Mem(); SetupEngine eg3 = engine(tg3, mg3, new Dead(), new ArrayList<>());
        eg3.precheck(); eg3.grants(); String during = tg3.exactAlarm; eg3.undo();
        line("Q " + rg1.status + " alreadyAllow=" + tg2.exactAlarm + "/" + tg2.count("appops set sa.urtv.home SCHEDULE_EXACT_ALARM") + " ignore->" + during + "->" + tg3.exactAlarm);
        // O3 (R-611): the TV opens its own home while the role is still ours (Android 12 and later): the give-back takes the role from us too
        FakeTv tk31 = tv(); tk31.refuseSwitch = true; tk31.roleHolder = "sa.urtv.home"; Mem mk31 = new Mem(); mk31.put(HomeTrust.FILE, HomeTrust.of(HomeTrust.State.FAILED).text());
        line("O3 opens=" + tk31.home() + " " + engine(tk31, mk31, new Dead(), new ArrayList<>()).rescueBack().status + " role=" + tk31.roleHolder);
        FakeTv tk34 = tv(); tk34.refuseSwitch = true; tk34.oldRoleCmd = true; tk34.roleHolder = "sa.urtv.home"; Mem mk34 = new Mem(); mk34.put(HomeTrust.FILE, HomeTrust.of(HomeTrust.State.FAILED).text());
        line("O3b " + engine(tk34, mk34, new Dead(), new ArrayList<>()).rescueBack().status + " role=" + tk34.roleHolder);
        // O6 (R-615): Google's home is on the TV and off, the maker's own answers Home: that one is the TV's own. A TV where we turned Google's off, or where ours holds Home: as it was
        FakeTv tk35 = tv(); tk35.stockPkg = "com.maker.desk"; tk35.roleHolder = "com.maker.desk"; tk35.installed.add("com.maker.desk"); tk35.installed.add("com.google.android.apps.tv.launcherx"); tk35.off.add("com.google.android.apps.tv.launcherx");
        Mem mk35 = new Mem(); SetupEngine ek35 = engine(tk35, mk35, new Dead(), new ArrayList<>());
        String own35 = ek35.stockHome(); mk35.put("home-switch.json", "{\"state\": \"done\", \"stock\": \"\", \"stock_before\": \"\"}");
        tk35.off.remove("com.google.android.apps.tv.launcherx");
        line("O6 " + own35 + " personsOwn=" + ek35.stockHome());
        // O7 (R-620): the same TV with ours chosen by hand (nothing written down): the maker's home comes back, never the Google home nor the wizard its maker turned off
        FakeTv tk36 = tv(); tk36.stockPkg = "com.maker.desk"; tk36.roleHolder = "sa.urtv.home"; tk36.installed.add("com.maker.desk"); tk36.installed.add(GOOGLE_TV); tk36.off.add(GOOGLE_TV);
        tk36.installed.add("com.google.android.tungsten.setupwraith"); tk36.off.add("com.google.android.tungsten.setupwraith");
        Mem mk36 = new Mem(); mk36.put(HomeTrust.FILE, HomeTrust.of(HomeTrust.State.FAILED).text());
        line("O7 " + engine(tk36, mk36, new Dead(), new ArrayList<>()).rescueBack().status + " role=" + tk36.roleHolder + " googleOff=" + tk36.off.contains(GOOGLE_TV) + " wizardOff=" + tk36.off.contains("com.google.android.tungsten.setupwraith"));
        // O7b: Google TV's home turned off by the maker, Android TV's own in use. O7c: turned off by OUR list: it is the TV's own and comes back
        FakeTv tk37 = tv(); tk37.stockPkg = "com.google.android.tvlauncher"; tk37.roleHolder = "com.google.android.tvlauncher"; tk37.installed.add("com.google.android.tvlauncher"); tk37.installed.add(GOOGLE_TV); tk37.off.add(GOOGLE_TV);
        String own37 = engine(tk37, new Mem(), new Dead(), new ArrayList<>()).stockHome(); tk37.roleHolder = "sa.urtv.home";
        own37 += " " + engine(tk37, new Mem(), new Dead(), new ArrayList<>()).stockHome();
        FakeTv tk38 = tv(); tk38.roleHolder = "sa.urtv.home"; tk38.off.add(GOOGLE_TV); tk38.otherHomes = "    com.persons.home/.Main\n"; tk38.installed.add("com.persons.home"); tk38.stockPkg = "com.persons.home";
        Mem mk38 = new Mem(); mk38.put("disabled-by-us.txt", GOOGLE_TV + "\n");
        line("O7b " + own37 + " byUs=" + engine(tk38, mk38, new Dead(), new ArrayList<>()).stockHome());
        // O7c (R-1035): a computer's old setup turned Google TV's home off, nothing is written down and no other home is there, only first-run helpers and a tvlauncher that answers nothing: Google's is given back
        FakeTv tk41 = tv(); tk41.roleHolder = "sa.urtv.home"; tk41.off.add(GOOGLE_TV); tk41.installed.add("com.google.android.tvlauncher"); tk41.installed.add("com.android.provision"); tk41.installed.add("com.android.sdksetup");
        tk41.otherHomes = "    com.android.provision/.DefaultActivity\n"; Mem mk41 = new Mem(HomeTrust.State.FAILED);
        SetupEngine e41 = engine(tk41, mk41, new Dead(), new ArrayList<>());
        String own41 = e41.stockHome(); SetupEngine.Result r41 = e41.rescueBack();
        line("O7c " + own41 + " " + r41.status + " home=" + tk41.home() + " off=" + tk41.off.contains(GOOGLE_TV));
        // O8 (R-620): «تراجع» on a TV whose HOME role does not leave us is not called done. O8b: a role nobody holds is not the next one's holder
        FakeTv tk39 = tv(); tk39.refuseSwitch = true; tk39.roleStays = true; tk39.roleHolder = "sa.urtv.home"; Mem mk39 = new Mem();
        FakeTv tk40 = tv(); tk40.oldRoleCmd = true; tk40.roleHolder = ""; tk40.rolesTail = "      }\n      {\n        name=android.app.role.HOME\n        holders=sa.urtv.home\n";
        line("O8 " + engine(tk39, mk39, new Dead(), new ArrayList<>()).undo().status + " role=" + tk39.roleHolder + " noHolder=[" + engine(tk40, new Mem(), new Dead(), new ArrayList<>()).roleNow() + "]");
        // O8c (#89): set up from a computer: no list and no backup here, and an app of our list is off: «تراجع» gives the home back and never says the TV is as it was
        String o8c = "";
        for (String has : new String[] {"nothing", "backup", "ledger", "allOn"}) {
            FakeTv tk8 = tv(); tk8.roleHolder = "sa.urtv.home"; Mem mk8 = new Mem(); tk8.installed.add(SetupLists.SAFE[0]);
            if (!has.equals("allOn")) tk8.off.add(SetupLists.SAFE[0]); else tk8.off.removeAll(java.util.Arrays.asList(SetupLists.SAFE));
            if (has.equals("backup")) mk8.put(SetupPrep.BACKUP, "== disabled packages\n" + SetupLists.SAFE[0] + "\n");
            if (has.equals("ledger")) mk8.put("disabled-by-us.txt", SetupLists.SAFE[0] + "\n");
            SetupEngine.Result rk8 = engine(tk8, mk8, new Dead(), new ArrayList<>()).undo();
            o8c += " " + has + "=" + rk8.status + "," + rk8.message.contains(RescuePlan.NO_RECORD) + "," + rk8.message.contains("كما كان") + "," + tk8.off.contains(SetupLists.SAFE[0]);
        }
        line("O8c" + o8c);
        // O9 (R-622): a TV whose maker turned Google's home off, set up by 4.3.8 (its journal, word for word): the rescue, a cut switch, «تراجع» and «رجّع واجهة المصنع» give the maker's home back, Google's stays off
        String o9 = "";
        for (String way : new String[] {"rescue", "cut", "undo", "factory", "holder"}) {
            FakeTv t9 = makerTv(); Mem m9 = new Mem(way.equals("rescue") || way.equals("holder") ? HomeTrust.State.FAILED : HomeTrust.State.PASSED);
            m9.put("home-switch.json", journal438(way.equals("cut") ? "switching" : "done", way.equals("holder") ? GOOGLE_TV : "", "disabled"));
            if (way.equals("cut")) t9.refuseSwitch = true;   // the TV opens its own home, the role is still ours
            SetupEngine e9 = engine(t9, m9, new Dead(), new ArrayList<>());
            SetupEngine.Result r9 = way.equals("cut") ? e9.recoverIfCutOff() : way.equals("undo") ? e9.undo() : way.equals("factory") ? e9.restoreFactory() : e9.rescueBack();
            o9 += " " + way + "=" + r9.status + "," + t9.roleHolder + "," + t9.off.contains(GOOGLE_TV);
        }
        line("O9" + o9);
        // O9b: the same words, but our own list turned Google's off, or it is on now: it is the TV's own
        FakeTv t9b = makerTv(); Mem m9b = new Mem(); m9b.put("home-switch.json", journal438("done", "", "disabled")); m9b.put("disabled-by-us.txt", GOOGLE_TV + "\n");
        String own9 = engine(t9b, m9b, new Dead(), new ArrayList<>()).stockHome(); m9b.put("disabled-by-us.txt", ""); t9b.off.remove(GOOGLE_TV);
        line("O9b " + own9.startsWith(GOOGLE_TV + "/") + " " + engine(t9b, m9b, new Dead(), new ArrayList<>()).stockHome().startsWith(GOOGLE_TV + "/"));
        // O10 (R-623): the home the person had before was taken off the TV since: the TV's own comes back
        FakeTv t10 = tv(); t10.roleHolder = "sa.urtv.home"; Mem m10 = new Mem(); m10.put("home-switch.json", journal438("done", "com.persons.home", "enabled"));
        line("O10 " + engine(t10, m10, new Dead(), new ArrayList<>()).undo().status + " role=" + t10.roleHolder);
        // O11 (R-623): it is there, the TV opens its own home while the role is still ours: the role leaves us all the same
        FakeTv t11 = tv(); t11.refuseSwitch = true; t11.roleHolder = "sa.urtv.home"; t11.installed.add("com.persons.home"); Mem m11 = new Mem(HomeTrust.State.FAILED); m11.put("home-switch.json", journal438("done", "com.persons.home", "enabled"));
        line("O11 " + engine(t11, m11, new Dead(), new ArrayList<>()).rescueBack().status + " role=" + t11.roleHolder);
        // O12 (R-624): a give-back that did not work promises a try by itself only where one comes: never on a finished switch with no debt
        String o12 = "";
        for (String how : new String[] {"done", "owed", "gaveUp"}) for (boolean factory : new boolean[] {false, true}) {
            FakeTv t12 = tv(); t12.refuseSwitch = true; t12.roleStays = true; t12.roleHolder = "sa.urtv.home"; Mem m12 = new Mem();
            m12.put("home-switch.json", journal438("done", "", "enabled"));
            if (!how.equals("done")) m12.put(HomeTrust.FILE, HomeTrust.of(HomeTrust.State.FAILED).with("owed", 1).text());
            if (how.equals("gaveUp")) m12.put(HomeBook.Tries.FILE, HomeBook.Tries.CAP + "\n");
            SetupEngine e12 = engine(t12, m12, new Dead(), new ArrayList<>());
            SetupEngine.Result r12 = factory ? e12.restoreFactory() : e12.undo();
            o12 += " " + how + "=" + r12.status + "," + r12.message.contains("ونعيد المحاولة");
        }
        line("O12" + o12);
        // O4: a role that does not move is not called given back. O5: the TV's own home does not come up: the apps come on all the same, and it is tried again
        FakeTv tk32 = tv(); tk32.refuseSwitch = true; tk32.roleStays = true; tk32.roleHolder = "sa.urtv.home"; Mem mk32 = new Mem(); mk32.put(HomeTrust.FILE, HomeTrust.of(HomeTrust.State.FAILED).text());
        line("O4 opens=" + tk32.home() + " " + engine(tk32, mk32, new Dead(), new ArrayList<>()).rescueBack().status + " role=" + tk32.roleHolder);
        FakeTv tk33 = tv(); tk33.roleHolder = "sa.urtv.home"; tk33.stockNeverShows = true; tk33.top = "com.example/.Other"; tk33.installed.add("com.tcl.vendor"); tk33.off.add("com.tcl.vendor");
        Mem mk33 = new Mem(); mk33.put(HomeTrust.FILE, HomeTrust.of(HomeTrust.State.FAILED).text()); mk33.put("disabled-by-us.txt", "com.tcl.vendor\n");
        line("O5 " + engine(tk33, mk33, new Dead(), new ArrayList<>()).rescueBack().status + " off=" + tk33.off.contains("com.tcl.vendor") + " role=" + tk33.roleHolder);
        // Q2 (R-608): Android 11 ends our app when its install permission changes: never sent there, by the setup nor by the undo (each of a new engine: a run that went on after a restart)
        String kills = "";
        for (String v : new String[] {"29", "30", "31"}) {
            FakeTv tk30 = tv(); tk30.sdk = v; Mem mk30 = new Mem();
            engine(tk30, mk30, new Dead(), new ArrayList<>()).grants(); int set = tk30.count("appops set sa.urtv.home REQUEST_INSTALL_PACKAGES"), exact = tk30.count("appops set sa.urtv.home SCHEDULE_EXACT_ALARM allow");
            mk30.put("install-appop.txt", "default\n"); engine(tk30, mk30, new Dead(), new ArrayList<>()).undo();
            kills += " " + v + "=" + set + "," + (tk30.count("appops set sa.urtv.home REQUEST_INSTALL_PACKAGES") - set) + "," + exact;
        }
        line("Q2" + kills);
        // R: Android 12+ without the exact-alarm permission: the screen is told it can be late
        FakeTv tx2 = tv(); Dead dx = new Dead(); dx.exact = false; List<String> saidX = new ArrayList<>();
        engine(tx2, new Mem(), dx, saidX).home();
        boolean late = false; for (String l : saidX) if (l.contains("قد يتأخر")) late = true;
        line("R late=" + late);
        // H: a switch cut off in the middle (the journal says switching, Home is the stock one): recovered; ours is home: left alone
        FakeTv tr = tv(); Mem mr = new Mem(); Dead dr = new Dead();
        SetupEngine er = engine(tr, mr, dr, new ArrayList<>());
        tr.settings.put("secure/x", "1");
        er.home();      // a good switch first
        tr.roleHolder = tr.stockPkg; tr.off.remove(tr.stockPkg);                   // ... then pretend the TV went back to the stock home with the journal at «switching»
        mr.put("home-switch.json", mr.get("home-switch.json").replaceAll("(?m)^  \"state\": \".*\",", "  \"state\": \"switching\","));
        SetupEngine.Result rr = er.recoverIfCutOff();
        line("H " + (rr == null ? "null" : rr.status) + " " + er.journal("state") + " " + tr.roleHolder);
        FakeTv ts = tv(); Mem ms = new Mem(); SetupEngine es = engine(ts, ms, new Dead(), new ArrayList<>());
        line("H2 " + (es.recoverIfCutOff() == null));
        // H3: the journal says switching but ours is Home (it took): confirmed done, the alarm is cancelled
        FakeTv t3 = tv(); Mem m3 = new Mem(); Dead d3 = new Dead(); SetupEngine e3 = engine(t3, m3, d3, new ArrayList<>());
        e3.home();
        m3.put("home-switch.json", m3.get("home-switch.json").replaceAll("(?m)^  \"state\": \".*\",", "  \"state\": \"switching\","));
        SetupEngine.Result r3 = e3.recoverIfCutOff();
        line("H3 " + r3.status + " " + e3.journal("state") + " disarmed=" + d3.disarmed);
        // I: no role holder named (an older Android): the app that answers Home is the «before» only when it is the stock home; nothing readable stops the switch
        FakeTv ti = tv(); ti.noRoleManager = true; Mem mi = new Mem();
        engine(ti, mi, new Dead(), new ArrayList<>()).home();
        FakeTv tj = tv(); tj.noRoleManager = true; tj.emptyResolve = true; Mem mj = new Mem();
        SetupEngine.Result rj = engine(tj, mj, new Dead(), new ArrayList<>()).home();
        line("RoleNotice " + notice(rm));
        line("RollbackNotice " + notice(rd));
        line("SkipNotice " + notice(re));
        line("UnknownNotice " + notice(rn));
        line("MissingNotice " + notice(rj));
        FakeTv retry = tv();
        retry.wizardAnswersHome = retry.wizardOwnsWifi = retry.refuseSwitch = true;
        SetupEngine attempts = engine(retry, new Mem(), new Dead(), new ArrayList<>());
        line("OwnedNotice " + notice(attempts.home()));
        retry.wizardOwnsWifi = false;
        line("RetryNotice " + notice(attempts.home()));
        retry.refuseSwitch = false;
        line("SuccessNotice [" + notice(attempts.home()) + "]");
        line("I " + new SetupEngine(ti, mi, s -> { }, new Dead(), ms2 -> { }, "x").journal("role_holder_before") + " " + rj.status + " changes=" + (tj.count("cmd role add") + tj.count("pm disable-user")) + " files=" + mj.names());
        line("S " + SetupEngine.backoffSeconds(0) + " " + SetupEngine.backoffSeconds(1) + " " + SetupEngine.backoffSeconds(3) + " " + SetupEngine.backoffSeconds(5) + " " + SetupEngine.backoffSeconds(50));
        // T: a quick TV is checked at once: putStockBack waits for nothing when Home is already the stock one
        final StringBuilder sleeps = new StringBuilder();
        FakeTv tt = tv(); tt.roleRejected = true;
        new SetupEngine(tt, new Mem(), x -> { }, new Dead(), waitMs -> sleeps.append(' ').append(waitMs), "x").home();
        line("T sleeps:" + sleeps);
        // J: the lists: the safe list never holds a package of keep.txt or core.txt
        int bad = 0;
        for (String p : SetupEngine.filterSafe(SetupLists.SAFE)) {
            for (String k : SetupLists.KEEP) if (k.equals(p)) bad++;
            for (String re2 : SetupLists.CORE) if (p.matches(re2)) bad++;
        }
        line("J " + bad + " " + SetupEngine.filterSafe(SetupLists.SAFE).size() + " " + SetupLists.SAFE.length);
        // K: parsing
        line("K " + (SetupEngine.packagesOf("package:a\npackage:b\n") == null) + " " + (SetupEngine.packagesOf("package:a\r\nEND_OF_LIST\r\n").size()) + " " + (SetupEngine.packagesOf("") == null)
            + " " + SetupEngine.webviewMajor("Current WebView package (name, version): (com.google.android.webview, 120.0.6099.144)") + " " + SetupEngine.webviewMajor("nothing") + " " + SetupEngine.ledgerNames("a.b\n# no\na.b\n\nc d\ne.f\r\n"));
        // ---- 4.3.2 (tests/stockhome_test.py): the switch keeps the stock home, the wizard and the helpers ON; a TV switched the old way gets them back once
        SetupEngine.KEEP_STOCK_ON = true;
        String WR = "com.google.android.tungsten.setupwraith", LX = "com.google.android.apps.tv.launcherx", HELP = "com.google.android.leanbacklauncher.recommendations";
        FakeTv s1 = tv(); s1.wizardAnswersHome = true; s1.wizardOwnsWifi = true; Mem sm1 = new Mem(); Dead sd1 = new Dead(); List<String> ss1 = new ArrayList<>();
        SetupEngine se1 = engine(s1, sm1, sd1, ss1);
        boolean asked = se1.askWifi();
        SetupEngine.Result sr1 = se1.home();
        line("S1 " + sr1.status + " asked=" + asked + " role=" + s1.roleHolder + " home=" + s1.home() + " stockOff=" + s1.off.contains(LX) + " wizardOff=" + s1.off.contains(WR)
            + " helperOff=" + s1.off.contains(HELP) + " disables=" + s1.count("pm disable-user") + " journal=" + se1.journal("state") + " armed=" + sd1.armed + " disarmed=" + sd1.disarmed);
        SetupEngine.Result su1 = se1.undo();
        line("S1_undo " + su1.status + " role=" + s1.roleHolder + " home=" + s1.home());
        // S2: the old switch happened (the stock home, the helpers and the wizard off): the migration turns on what the journal says we turned off, once; ours stays Home
        SetupEngine.KEEP_STOCK_ON = false;
        FakeTv s2 = tv(); Mem sm2 = new Mem(); SetupEngine se2 = engine(s2, sm2, new Dead(), new ArrayList<>());
        se2.home();
        s2.off.add(WR);   // the old switch also turned the wizard off (on a TV where it answered Home and the Wi-Fi was not its)
        SetupEngine.KEEP_STOCK_ON = true;
        String offBefore = new TreeSet<>(s2.off).toString();
        SetupEngine.Result m2a = se2.migrateStockHome();
        line("S2 before=" + offBefore + " status=" + (m2a == null ? "null" : m2a.status) + " notice=" + (m2a != null && m2a.message.equals(StockMigration.NOTICE)) + " off=" + new TreeSet<>(s2.off) + " role=" + s2.roleHolder + " home=" + s2.home()
            + " mark=" + (sm2.get(StockMigration.MARK) != null && sm2.get(StockMigration.MARK).startsWith("done")));
        int enables = s2.count("pm enable");
        SetupEngine.Result m2b = se2.migrateStockHome();
        line("S2_twice " + (m2b == null) + " extra_enables=" + (s2.count("pm enable") - enables));
        // S3: «تخلّص من واجهة المصنع» is on: the person's own choice, nothing is turned on; a switch still «switching» is the recovery's; a TV that had them off itself: untouched
        SetupEngine.KEEP_STOCK_ON = false;
        FakeTv s3 = tv(); Mem sm3 = new Mem(); SetupEngine se3 = engine(s3, sm3, new Dead(), new ArrayList<>());
        se3.home(); sm3.put(SetupEngine.FACTORY, "on 2026-11-16 10:00\n");
        SetupEngine.KEEP_STOCK_ON = true;
        int en3 = s3.count("pm enable");
        SetupEngine.Result mig3 = se3.migrateStockHome();
        line("S3_factory " + (mig3 == null) + " enables=" + (s3.count("pm enable") - en3) + " stockOff=" + s3.off.contains(LX));
        FakeTv s4 = tv(); s4.off.add(LX); s4.off.add(WR); Mem sm4 = new Mem(); SetupEngine se4 = engine(s4, sm4, new Dead(), new ArrayList<>());
        sm4.put("home-switch.json", "{\n  \"nonce\": \"app\",\n  \"state\": \"done\",\n  \"stock\": \"" + LX + "/.home.HomeActivity\",\n  \"role_holder_before\": \"" + LX + "\",\n  \"wizard_before\": \"disabled\",\n  \"stock_before\": \"disabled\",\n  \"safety_switch\": \"armed\"\n}\n");
        line("S4_off_before_us " + (se4.migrateStockHome() == null) + " off=" + new TreeSet<>(s4.off) + " enables=" + s4.count("pm enable"));
        FakeTv s5 = tv(); s5.off.add(LX); Mem sm5 = new Mem(); SetupEngine se5 = engine(s5, sm5, new Dead(), new ArrayList<>());
        sm5.put("home-switch.json", "{\n  \"state\": \"switching\",\n  \"stock\": \"" + LX + "/.home.HomeActivity\",\n  \"wizard_before\": \"enabled\",\n  \"stock_before\": \"enabled\"\n}\n");
        line("S5_switching " + (se5.migrateStockHome() == null) + " enables=" + s5.count("pm enable"));
        // the pure rules
        line("S6 " + StockMigration.due("done", "enabled", "enabled", null, null) + " " + StockMigration.due("done", "enabled", "enabled", "on x", null) + " " + StockMigration.due("done", "enabled", "enabled", null, "done x")
            + " " + StockMigration.due("switching", "enabled", "enabled", null, null) + " " + StockMigration.due("done", "disabled", "absent", null, null) + " " + StockMigration.due("done", "absent", "enabled", "off x", null));
        // 4.4 (HomeFails; step 88 T1: never skipped any more): the switch fails twice on this TV, the third try is still made (the add-on path), a success starts the count again
        FakeTv thf = tv(); thf.refuseSwitch = true; Mem mhf = new Mem();
        SetupEngine ehf1 = engine(thf, mhf, new Dead(), new ArrayList<>());
        SetupEngine.Result f0 = ehf1.home();
        boolean pending = ehf1.watchPending();
        line("HF0 " + f0.status + " pending=" + pending + " role=" + thf.roleHolder + " fails_after_first=" + mhf.get(HomeFails.FILE));
        SetupEngine.Result f1 = ehf1.finishWatch(false);   // the add-on could not be set up (SetupRunner): the stock home back, counted
        SetupEngine ehf2 = engine(thf, mhf, new Dead(), new ArrayList<>());
        ehf2.home();
        SetupEngine.Result f2 = ehf2.finishWatch(false);
        int roleAsks = thf.count("cmd role add-role-holder --user 0 android.app.role.HOME sa.urtv.home");
        SetupEngine.Result f3 = engine(thf, mhf, new Dead(), new ArrayList<>()).home();
        line("HF " + f1.status + " " + f2.status + " " + f3.status + " count=" + mhf.get(HomeFails.FILE).trim() + " third_line=" + f3.message.startsWith(HomeFails.LINE)
            + " third_asked=" + (thf.count("cmd role add-role-holder --user 0 android.app.role.HOME sa.urtv.home") - roleAsks));
        FakeTv thg = tv(); Mem mhg = new Mem(); mhg.put(HomeFails.FILE, "1\n");
        SetupEngine.Result g1 = engine(thg, mhg, new Dead(), new ArrayList<>()).home();
        line("HF2 " + g1.status + " count=" + mhg.get(HomeFails.FILE).trim() + " " + HomeFails.givenUp("2") + " " + HomeFails.givenUp("1") + " " + HomeFails.givenUp(null) + " " + HomeFails.after(null, false, false).isEmpty());
        // 4.3.3 (A17): the wizard owns the saved Wi-Fi: nothing says so on the start screen, and «تخلّص من واجهة المصنع» is offered (the wizard is never turned off)
        FakeTv s7 = factoryTv(); s7.wizardAnswersHome = true; s7.wizardOwnsWifi = true; SetupEngine se7 = engine(s7, factoryMem(), new Dead(), new ArrayList<>());
        SetupEngine.FactoryOffer fo7 = se7.factoryOffer();
        // R-560: a TV of home-keep.txt: the switch is never made; where ours holds Home already, it stays; another device is switched; R-1034: the TCL Percee OTT box too, after a trial that passed (its trial: HomeTrialRun, PERCEE)
        boolean keptStock = SetupEngine.KEEP_STOCK_ON; SetupEngine.KEEP_STOCK_ON = true;   // the switch every build makes
        FakeTv pk = tv(); pk.device = "R3_GTV"; Dead pd = new Dead();
        SetupEngine.Result pr = engine(pk, new Mem(), pd, new ArrayList<>()).home();
        line("PK " + pr.status + " " + pr.message.equals(HomeKeep.LINE) + " home=" + pk.home() + " armed=" + pd.armed + " off=" + pk.off.contains("com.google.android.apps.tv.launcherx"));
        FakeTv pb = tv(); pb.device = "R3_GTV"; pb.roleHolder = "sa.urtv.home";
        SetupEngine.Result pbr = engine(pb, new Mem(), new Dead(), new ArrayList<>()).home();
        line("PB " + pbr.status + " home=" + pb.home());
        FakeTv po = tv(); po.sdk = "26"; po.device = "tcl_eu"; po.buildId = "OTT1.180130.001";
        SetupEngine.Result por = engine(po, new Mem(), new Dead(), new ArrayList<>()).home();
        line("PO " + por.status + " home=" + po.home());
        // T3: a CVTE board that starts its home before the first unlock, and a set whose own home is on the list: no switch; and the factory step refuses there too
        FakeTv cv = tv(); cv.props.put("ro.CVT_EN_COMMON_HOME_INTENT", "1"); Dead cd = new Dead();
        SetupEngine.Result cvr = engine(cv, new Mem(), cd, new ArrayList<>()).home();
        FakeTv xg = tv(); xg.installed.add("com.xgimi.home"); SetupEngine.Result xgr = engine(xg, new Mem(), new Dead(), new ArrayList<>()).home();
        FakeTv cf = factoryTv(); cf.props.put("ro.CVT_EN_COMMON_HOME_INTENT", "1");
        SetupEngine.Result cfr = engine(cf, factoryMem(), new Dead(), new ArrayList<>()).factoryOff();
        line("PC " + cvr.status + " armed=" + cd.armed + " " + xgr.status + " factory=" + cfr.status + " " + cfr.message.equals(HomeKeep.NO_FACTORY) + " off=" + cf.off.contains(cf.stockPkg)
            + " changes=" + cv.log.stream().filter(x -> x.startsWith("cmd role add") || x.startsWith("cmd package set-home") || x.startsWith("pm disable")).count());
        // T3 (correction 6): a TV whose firmware was not tested: the safe list and the factory step turn nothing off, and the start screen counts none
        String[] was = HomeKeep.tested; HomeKeep.tested = SetupLists.TESTED_TVS;
        FakeTv nt = tv(); Mem ntm = new Mem(); ntm.put("disabled-by-us.txt", "com.tcl.partnercustomizer\n"); nt.installed.add("com.tcl.partnercustomizer"); nt.off.add("com.tcl.partnercustomizer");
        SetupEngine nte = engine(nt, ntm, new Dead(), new ArrayList<>()); SetupEngine.Result ntr = nte.debloat();
        FakeTv nf = factoryTv(); SetupEngine.Result nfr = engine(nf, factoryMem(), new Dead(), new ArrayList<>()).factoryOff();
        line("NT " + ntr.status + " disables=" + nt.log.stream().filter(x -> x.startsWith("pm disable")).count() + " healed=" + !nt.off.contains("com.tcl.partnercustomizer")
            + " left=" + nte.safeToTurnOff().size() + " factory=" + nfr.status + " " + nf.off.contains(nf.stockPkg));
        HomeKeep.tested = was;
        SetupEngine.KEEP_STOCK_ON = keptStock;
        String[] hk = {"tcl_eu@26@OTT1", "bad", "@26@X", "x@26@"};
        line("PR " + HomeKeep.listed(hk, "tcl_eu", 26, "OTT1.180130.001") + " " + HomeKeep.listed(hk, "tcl_eu", 28, "OTT1.180130.001") + " " + HomeKeep.listed(hk, "tcl_eu", 26, "PPR1.1")
            + " " + HomeKeep.listed(hk, "tcl_eu2", 26, "OTT1.1") + " " + HomeKeep.listed(hk, "", 26, "X") + " " + HomeKeep.listed(hk, "x", 26, "") + " " + HomeKeep.listed(null, "tcl_eu", 26, "OTT1")
            + " " + HomeKeep.listed(SetupLists.HOME_KEEP, " tcl_eu ", 26, "OTT1.180130.001 "));
        String[] kv = {"maker=huawei", "model=Redmi_Projector", "maker=vision+sdk=33", "app=com.xgimi.home", "nokey=1", "maker=", "board=titanite"};
        String[] base = {"d", "28", "PPR1", "Any", "Brand", "Model X", "", ""}, hu = base.clone(), rp = base.clone(), vi = base.clone(), v3 = base.clone(), bo = base.clone();
        hu[4] = "HUAWEI"; rp[5] = "Redmi Projector 4"; vi[3] = "Vision"; v3[3] = "Vision"; v3[1] = "33"; bo[6] = "titanite";
        Set<String> xh = Collections.singleton("com.xgimi.home");
        line("PV " + HomeKeep.listed(kv, base, null) + " " + HomeKeep.listed(kv, hu, null) + " " + HomeKeep.listed(kv, rp, null) + " " + HomeKeep.listed(kv, vi, null) + " " + HomeKeep.listed(kv, v3, null)
            + " " + HomeKeep.listed(kv, base, xh) + " " + HomeKeep.listed(kv, bo, null) + " " + HomeKeep.listed(kv, new String[] {"", "", "", "", "", "", "", ""}, Collections.<String>emptySet()));
        // R-1000: Android 8 and 9 leave an EMPTY list («», not «null») where an app with an accessibility service was removed: that is «none». Never read so when the TV did not say
        final String A11Y = "secure/enabled_accessibility_services", OURS = sa.urtv.home.ExtrasWords.SERVICE;
        FakeTv e8 = tv(); e8.installed.add("sa.urtv.extras"); e8.settings.put(A11Y, ""); e8.settings.put("secure/accessibility_enabled", "0"); Mem me8 = new Mem();
        SetupEngine.Result r8 = engine(e8, me8, new Dead(), new ArrayList<>()).enableWatch();
        line("E8 " + r8.status + " " + OURS.equals(e8.settings.get(A11Y)) + " " + e8.settings.get("secure/accessibility_enabled"));
        FakeTv o8 = tv(); o8.installed.add("sa.urtv.extras"); o8.settings.put(A11Y, "com.example.keys/.Svc:" + OURS); o8.settings.put("secure/accessibility_enabled", "1"); o8.emptyLists = 2;
        engine(o8, new Mem(), new Dead(), new ArrayList<>()).undo();   // read as «none», the undo would leave ours on
        line("E8o " + o8.settings.get(A11Y));
        FakeTv k8 = tv(); k8.installed.add("sa.urtv.extras"); k8.settings.put(A11Y, "com.example.keys/.Svc:com.other.reader/com.other.reader.Talk"); k8.settings.put("secure/accessibility_enabled", "1");   // R-1021: a key mapper and a reader are on
        SetupEngine.Result keys8 = engine(k8, new Mem(), new Dead(), new ArrayList<>()).enableWatch();
        line("E8k " + keys8.status + " " + k8.settings.get(A11Y).equals("com.example.keys/.Svc:com.other.reader/com.other.reader.Talk:" + OURS));
        // R-1497: a loaded TV binds the add-on after more than 2.5 s; and Android 11 holds ours back for 5 s after the Home key: looked at again before the next press
        FakeTv b11 = tv(); b11.installed.add("sa.urtv.extras"); b11.slowBind = 6; b11.autoStartOps = true;
        line("B11 " + engine(b11, new Mem(), new Dead(), new ArrayList<>()).enableWatch().status);
        // R-1937: TCL's three auto-start ops for the add-on, all of them and before its service goes on
        int opsAt = -1, onAt = -1;
        for (int i = 0; i < b11.log.size(); i++) { String l = b11.log.get(i); if (opsAt < 0 && l.contains("sa.urtv.extras") && l.contains("AUTO_START allow")) opsAt = i; if (onAt < 0 && l.startsWith("settings put secure enabled_accessibility_services")) onAt = i; }
        line("B11ops " + (opsAt >= 0 && opsAt < onAt) + " " + b11.appops.get("sa.urtv.extras/AUTO_START") + " " + b11.appops.get("sa.urtv.extras/APP_AUTO_START") + " " + b11.appops.get("sa.urtv.extras/ASSOC_START"));
        FakeTv h11 = tv(); h11.sdk = "30"; h11.holdsHome = true; h11.roleHolder = "sa.urtv.home";
        boolean opens11 = engine(h11, new Mem(), new Dead(), new ArrayList<>()).homeKeyOpensOurs();
        FakeTv h14 = tv(); h14.holdsHome = true; h14.roleHolder = "sa.urtv.home";
        line("H11 " + opens11 + " presses=" + h11.count("input keyevent") + " newer=" + engine(h14, new Mem(), new Dead(), new ArrayList<>()).homeKeyOpensOurs() + " presses=" + h14.count("input keyevent"));
        FakeTv m8 = tv(); m8.installed.add("sa.urtv.extras"); m8.settings.put(A11Y, "com.example.keys/.Svc"); m8.muteSettings = true;
        SetupEngine.Result mute8 = engine(m8, new Mem(), new Dead(), new ArrayList<>()).enableWatch();
        line("E8m " + mute8.status + " " + m8.settings.get(A11Y) + " puts=" + (m8.count("settings put") + m8.count("settings delete")));
        line("S7 owns=" + se7.wizardOwnsWifi() + " refusal=" + (fo7.refusal == null ? "none" : "yes") + " wizardInPlan=" + fo7.packages.contains(WR) + " wizardOff=" + s7.off.contains(WR));
    }
}
