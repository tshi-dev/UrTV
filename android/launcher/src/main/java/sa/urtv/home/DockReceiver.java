package sa.urtv.home;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ResolveInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The favourites row from ADB, for agents and scripts. Only the shell can send these: the manifest requires
 * android.permission.DUMP, which apps can't hold.
 *
 *   am broadcast -n sa.urtv.home/.DockReceiver -a sa.urtv.home.GET_DOCK
 *   am broadcast -n sa.urtv.home/.DockReceiver -a sa.urtv.home.LIST_APPS
 *   am broadcast -n sa.urtv.home/.DockReceiver -a sa.urtv.home.SET_DOCK --es apps pkg1,pkg2,...
 *   am broadcast -n sa.urtv.home/.DockReceiver -a sa.urtv.home.RESET_DOCK
 *   am broadcast -n sa.urtv.home/.DockReceiver -a sa.urtv.home.HIDDEN                 left out, and why
 *   am broadcast -n sa.urtv.home/.DockReceiver -a sa.urtv.home.HIDE --es apps pkg1,pkg2,...
 *   am broadcast -n sa.urtv.home/.DockReceiver -a sa.urtv.home.SHOW --es apps pkg1,pkg2,...
 *   am broadcast -n sa.urtv.home/.DockReceiver -a sa.urtv.home.NAMES                  pkg | shown | own | from
 *   am broadcast -n sa.urtv.home/.DockReceiver -a sa.urtv.home.SET_NAMES --es names 'pkg|الاسم;pkg2|'   (empty: back)
 *   am broadcast -n sa.urtv.home/.DockReceiver -a sa.urtv.home.CLEAR_NAMES
 *   am broadcast -n sa.urtv.home/.DockReceiver -a sa.urtv.home.INPUT_NAMES            id | shown | the TV's name | ours   («أسماء المصادر»)
 *   am broadcast -n sa.urtv.home/.DockReceiver -a sa.urtv.home.SET_INPUT_NAME --es id com.x/.Svc/HDMI1 --es name 'PS5'   (empty: the TV's name)
 *   am broadcast -n sa.urtv.home/.DockReceiver -a sa.urtv.home.DEBUG --es flag traynoglass|nopillpanel|nowifimark|nosnapshot|nocardglass|nokeyfilter|keytrace|nolift|noglow|noshine|noscale|notitle|plainfocus|nobackdrop|all|show --es value on|off   (a tester's switch: one piece of the home's drawing off)
 *   am broadcast -n sa.urtv.home/.DockReceiver -a sa.urtv.home.RAM_TIER --es tier low|mid|normal|auto   (a test switch: the memory tier, from the next start)
 *   am broadcast -n sa.urtv.home/.DockReceiver -a sa.urtv.home.LITE_SIGNALS --es mode clear|status   4.4 beta 3: the weak-TV signs of «الوضع الخفيف» on «تلقائي»
 *   am broadcast -n sa.urtv.home/.DockReceiver -a sa.urtv.home.PIN_SET --es pin 1234   «الرقابة الأبوية»: the master PIN (never printed back)
 *   am broadcast -n sa.urtv.home/.DockReceiver -a sa.urtv.home.PIN_LOCK --es target com.example.app   (PIN_UNLOCK to open it again; a pill: @wifi...)
 *   am broadcast -n sa.urtv.home/.DockReceiver -a sa.urtv.home.PIN_STATUS            what is set
 *   am broadcast -n sa.urtv.home/.DockReceiver -a sa.urtv.home.PIN_OFF               no PIN: nothing asks, kids mode ends, the choices stay
 *   am broadcast -n sa.urtv.home/.DockReceiver -a sa.urtv.home.PIN_RESET             a forgotten PIN: everything parental back to nothing
 *   am broadcast -n sa.urtv.home/.DockReceiver -a sa.urtv.home.HOME_WANTED --es mode on|off|status   4.4: «the person's home is ours» for the add-on's watch
 *      and the home's re-apply of the role (optimize/homedoctor.py); answers "home-wanted: yes|no"
 *   am broadcast -n sa.urtv.home/.DockReceiver -a sa.urtv.home.BOOT_HOME --es mode on|off|status   4.4 (R-410): our home in front after a boot (on by default on Changhong, Skyworth)
 *   am broadcast -n sa.urtv.home/.DockReceiver -a sa.urtv.home.KEY_FILTER --es mode on|off|status   4.4 (R-408): the add-on's key filter (on by default); off for a key remapper
 *   am broadcast -n sa.urtv.home/.DockReceiver -a sa.urtv.home.HOME_KEY --es mode on|off|status   4.4 R3 (on by default on a Google TV): the add-on catches
 *      the remote's Home key itself and opens our home (docs/HOMEDOCTOR.md); answers "home-key: on|off"
 *   am broadcast -n sa.urtv.home/.DockReceiver -a sa.urtv.home.BACK_SAVER --es mode on|off|status   «الرجوع يفتح شاشة التوقف» (off by default)
 *   am broadcast -n sa.urtv.home/.DockReceiver -a sa.urtv.home.SIMPLE --es mode on|off|status [--es extras weather,match,scenes|none] [--es apps 3|5|7] [--es prayer none|line|card] [--es place center|below|opposite]
 *      4.4 «الوضع البسيط»: the switch, what stays and how many apps; answers "simple: on|off, extras …, apps N, prayer …"
 *   am broadcast -n sa.urtv.home/.DockReceiver -a sa.urtv.home.KEY_TEACH --es op list|learn|forget [--es key CODE:SCAN] [--es app PKG|@settings|@center|@inputs|@home|@none]   4.4 «علّم زر»
 *   am broadcast -n sa.urtv.home/.DockReceiver -a sa.urtv.home.KEY_APP [--es key youtube|netflix|prime --es app PKG|default]   «أزرار الريموت»:
 *      the app a remote key opens (on our home and, with the typing service on, over other apps); answers "key-apps: youtube=…, netflix=…, prime=…"
 *   am broadcast -n sa.urtv.home/.DockReceiver -a sa.urtv.home.SLEEP_TV [--ei minutes 30 | 0 = cancel]   «مؤقت النوم» for the whole TV
 *   am broadcast -n sa.urtv.home/.DockReceiver -a sa.urtv.home.FAMILY_DNS --es mode on|off|status   «حماية العائلة (DNS)»: on/off
 *      answers (the shell script depends on these exact lines):
 *        off     runs here, at once (no network call): "family-dns: RESTORED | NOTHING_TO_RESTORE | RESTORE_FAILED | CHANGED_BY_SOMEONE_ELSE"
 *                (or "family-dns: busy" while an "on" check runs)
 *        on      "family-dns: started (on)" and the ~20 s check runs on a background thread; or "family-dns: busy",
 *                "family-dns: NEEDS_GRANT", "family-dns: UNSUPPORTED"
 *        status  "family-dns: <on|off|unknown> (<us|other|none>); grant=<yes|no>; last=<RESULT or none>[; working]; supported=<yes|no>"
 *
 * The answer is in the "data" of am's output. optimize/dock.sh wraps them all. People use «ترتيب المفضلة»
 * (DockActivity) instead.
 */
public class DockReceiver extends BroadcastReceiver {
    /** KeyFilterRule: said beside the switch, which changes nothing there */
    private static final String NOT_LISTED = " (not used on this TV: the add-on never listens to its remote for this, docs/TVS.md)";

    @Override
    public void onReceive(Context c, Intent i) {
        String action = String.valueOf(i.getAction());
        Map<String, String> apps = Dock.launchable(c);
        if (Dock.gamesListed(c)) apps.put(GamesTile.PKG, S.t("الألعاب"));   // a tile of the row by its own name: `dock.sh set` can place it
        switch (action) {
            case "sa.urtv.home.LIST_APPS": {
                StringBuilder b = new StringBuilder();
                for (Map.Entry<String, String> e : apps.entrySet()) b.append(e.getKey()).append(" | ").append(e.getValue()).append('\n');
                setResultData(b.toString().trim());
                return;
            }
            case "sa.urtv.home.NAMES": {   // for the owner's agent: which names are still not Arabic, and their own name
                Map<String, String> given = AppNames.given(c);
                StringBuilder b = new StringBuilder();
                for (ResolveInfo ri : Dock.catalogue(c)) {
                    String own = String.valueOf(ri.loadLabel(c.getPackageManager()));
                    b.append(ri.activityInfo.packageName).append(" | ").append(AppNames.label(c, ri, given)).append(" | ")
                     .append(own).append(" | ").append(AppNames.source(c, ri, given)).append('\n');
                }
                setResultData(b.toString().trim());
                return;
            }
            case "sa.urtv.home.SET_NAMES": {
                String raw = i.getStringExtra("names");
                if (raw == null) { setResultData("error: add --es names 'pkg|الاسم;pkg2|الاسم'"); return; }
                Map<String, String> given = AppNames.given(c);
                List<String> done = new ArrayList<>(), skipped = new ArrayList<>();
                for (String pair : raw.split(";")) {
                    int bar = pair.indexOf('|');
                    if (bar <= 0) { if (!pair.trim().isEmpty()) skipped.add(pair.trim()); continue; }
                    String pkg = pair.substring(0, bar).trim(), name = pair.substring(bar + 1).trim();
                    if (!apps.containsKey(pkg)) { skipped.add(pkg + " (not on the home screen)"); continue; }
                    if (name.isEmpty()) { given.remove(pkg); done.add(pkg + " (its usual name again)"); continue; }
                    if (!AppNames.valid(name)) { skipped.add(pkg + " (Arabic, one line, up to " + AppNames.MAX_LEN + " characters)"); continue; }
                    given.put(pkg, name);
                    done.add(pkg + " = " + name);
                }
                AppNames.save(c, given);
                c.sendBroadcast(new Intent(Dock.CHANGED).setPackage(c.getPackageName()));
                setResultData("named: " + (done.isEmpty() ? "none" : String.join(", ", done))
                    + (skipped.isEmpty() ? "" : "\nskipped: " + String.join(", ", skipped)));
                return;
            }
            case "sa.urtv.home.CLEAR_NAMES":
                AppNames.save(c, new java.util.HashMap<String, String>());
                c.sendBroadcast(new Intent(Dock.CHANGED).setPackage(c.getPackageName()));
                setResultData("names: back to each app's usual name");
                return;
            case "sa.urtv.home.INPUT_NAMES": {   // only the inputs the TV reports now; the names are the owner's and are never logged
                Map<String, String> given = InputLabels.given(c);
                StringBuilder b = new StringBuilder();
                for (android.media.tv.TvInputInfo t : InputLabels.reported(c)) {
                    String ours = given.get(InputLabels.key(t));
                    b.append(InputLabels.key(t)).append(" | ").append(InputLabels.label(c, t, given)).append(" | ").append(InputLabels.own(c, t))
                     .append(" | ").append(ours == null ? "" : ours)
                     .append(" | ").append(InputDisplay.cecName(InputLabels.cecRaw(c, t)))   // the CEC device's own name, "" when none
                     .append(" | ").append(InputLabels.stateWord(InputLabels.state(c, t))).append('\n');
                }
                setResultData(b.length() == 0 ? "no inputs reported" : b.toString().trim());
                return;
            }
            case "sa.urtv.home.SET_INPUT_NAME": {
                String id = i.getStringExtra("id"), raw = i.getStringExtra("name");
                if (id == null || raw == null) { setResultData("error: add --es id <input id> --es name 'PS5' ('' = the TV's own name)"); return; }
                if (!InputNames.validId(id)) { setResultData("error: not an input id"); return; }
                String name = InputNames.clean(raw);
                if (name == null) { setResultData("error: one line, up to " + InputNames.MAX_LEN + " characters"); return; }
                if (!name.isEmpty()) {   // a typo in the id is refused; clearing a name of an input that is gone is always allowed
                    boolean known = false;
                    for (android.media.tv.TvInputInfo t : InputLabels.reported(c)) known |= id.equals(InputLabels.key(t));
                    if (!known) { setResultData("error: this TV does not report that input (optimize/dock.sh input-names)"); return; }
                }
                InputLabels.set(c, id, name);
                setResultData(name.isEmpty() ? "input-name: the TV's own name again" : "input-name: saved");
                return;
            }
            case "sa.urtv.home.KEY_APP": {   // «أزرار الريموت»: --es key youtube|netflix|prime --es app PKG|default; none = how they stand
                String k = i.getStringExtra("key"), a = i.getStringExtra("app");
                if (k != null || a != null) {
                    if (RemoteButtons.byId(Dock.remoteTv(), k) == null) { setResultData("error: this TV's remote has no " + k + " button we know (optimize/dock.sh key lists them)"); return; }
                    String pkg = a == null || a.equals("default") ? "" : a;
                    if (!KeyApps.validChoice(pkg)) { setResultData("error: --es app is a package name or default"); return; }
                    if (!pkg.isEmpty() && !Dock.installed(c, pkg)) { setResultData("error: " + pkg + " is not installed"); return; }
                    Dock.setKeyApp(c, k, pkg);
                }
                StringBuilder b = new StringBuilder("key-apps:");
                java.util.List<RemoteButtons.Button> all = RemoteButtons.buttons(Dock.remoteTv());
                if (all.isEmpty()) b.append(" none (no app buttons are known for this TV's remote)");
                for (RemoteButtons.Button x : all) {
                    String v = Dock.keyApp(c, x.id);
                    b.append(' ').append(x.id).append('=').append(v.isEmpty() ? "default" : v).append(x == all.get(all.size() - 1) ? "" : ",");
                }
                setResultData(b.toString());
                return;
            }
            case "sa.urtv.home.KEY_TEACH": {   // 4.4 «علّم زر»: --es op list | learn [--es key CODE:SCAN --es app PKG|@settings|@center|@inputs|@home|@none] | forget --es key CODE:SCAN|all
                String op = String.valueOf(i.getStringExtra("op")), k = i.getStringExtra("key"), a = i.getStringExtra("app");
                int[] id = TaughtKeys.ids(k);
                java.util.List<TaughtKeys.Key> keys = Dock.taught(c);
                if (op.equals("learn") && k == null) {   // the TV's own screen; only over our home (Android lets no app in the background open one)
                    setResultData(MainActivity.openTeach() ? "taught-keys: the TV waits 10 seconds: press the button on the remote, then choose on the TV what it opens"
                        : "error: UrTV's home is not in front, or kids mode is on (press Home on the TV, then again)");
                    return;
                }
                if (op.equals("learn")) {
                    if (id == null) { setResultData("error: the button is CODE:SCAN, two numbers (adb logcat -s UrTVKeys prints them at a press)"); return; }
                    if (TaughtKeys.refusal(id[0], id[1], false, RemoteButtons.homeKey(id[0], android.os.Build.MANUFACTURER, android.os.Build.BRAND)) != TaughtKeys.OK) { setResultData("error: this button is never taught (Home, Back, OK, arrows, volume, mute, power, digits, menu, voice)"); return; }
                    if (KeyButton.known(id[0], id[1])) { setResultData("error: this remote's table has this button already (optimize/dock.sh key)"); return; }
                    if (!TaughtKeys.validTarget(a)) { setResultData("error: it opens a package name, @settings, @center, @inputs, @home or @none"); return; }
                    if (TaughtKeys.isApp(a) && !Dock.installed(c, a)) { setResultData("error: " + a + " is not installed"); return; }
                    keys = TaughtKeys.with(keys, id[0], id[1], a);
                    if (keys == null) { setResultData("error: " + TaughtKeys.MAX + " buttons are taught already, the most there can be (optimize/dock.sh key forget CODE:SCAN)"); return; }
                    Dock.setTaught(c, keys);
                } else if (op.equals("forget")) {
                    if (!"all".equals(k) && (id == null || TaughtKeys.find(keys, id[0], id[1]) == null)) { setResultData("error: no such taught button (optimize/dock.sh key list)"); return; }
                    keys = "all".equals(k) ? new java.util.ArrayList<>() : TaughtKeys.without(keys, id[0], id[1]);
                    Dock.setTaught(c, keys);
                } else if (!op.equals("list")) { setResultData("error: --es op is list, learn or forget"); return; }
                StringBuilder b = new StringBuilder("taught-keys:");
                if (keys.isEmpty()) b.append(" none");
                for (TaughtKeys.Key x : keys) b.append(' ').append(x.id()).append('=').append(x.target).append(x == keys.get(keys.size() - 1) ? "" : ",");
                setResultData(b.toString());
                return;
            }
            case "sa.urtv.home.HOME_WANTED": {   // 4.4 the Home doctor (optimize/homedoctor.py, angles D and F): --es mode on|off|status, the person's chosen home is ours
                String m = String.valueOf(i.getStringExtra("mode"));
                if (!m.equals("on") && !m.equals("off") && !m.equals("status")) { setResultData("error: add --es mode on|off|status"); return; }
                setResultData("home-wanted: " + sa.urtv.home.setup.SetupHook.homeWanted(c, m));
                return;
            }
            case "sa.urtv.home.HOME_KEY": {   // 4.4 R3 (step 88; on by default on a Google TV from build 413): «إضافات تلفزيونك» catches the remote's Home key itself
                String m = String.valueOf(i.getStringExtra("mode"));
                if (!m.equals("on") && !m.equals("off") && !m.equals("status")) { setResultData("error: add --es mode on|off|status"); return; }
                Boolean on = Extras.homeKey(c, m.equals("status") ? null : m);
                setResultData(on == null ? "home-key: the add-on did not answer (install it and turn it on: optimize/dock.sh extras-setup)" : "home-key: " + (on ? "on" : "off") + (KeyButton.homeCatchSafe() ? "" : NOT_LISTED));
                return;
            }
            case "sa.urtv.home.BOOT_HOME": {   // 4.4 (R-410): «ابدأ بالرئيسية بعد التشغيل»: on | off | status (on by default on Changhong and Skyworth)
                String m = String.valueOf(i.getStringExtra("mode"));
                if (!m.equals("on") && !m.equals("off") && !m.equals("status")) { setResultData("error: add --es mode on|off|status"); return; }
                if (!m.equals("status")) BootHome.set(c, m.equals("on"));
                setResultData("boot-home: " + (BootHome.on(c) ? "on" : "off") + (BootHome.chosen(c) == null ? " (this TV's default)" : ""));
                return;
            }
            case "sa.urtv.home.SAVER_KEEP": {   // 4.4 (R-475): the screensaver keeper's «the person chose ours»: on | off | status (saver.sh on/off and install.sh saver set it)
                String m = String.valueOf(i.getStringExtra("mode"));
                if (!m.equals("on") && !m.equals("off") && !m.equals("status")) { setResultData("error: add --es mode on|off|status"); return; }
                if (!m.equals("status")) sa.urtv.home.setup.SaverKeep.setOwned(c, m.equals("on"));
                setResultData(sa.urtv.home.setup.SaverKeep.status(c));
                return;
            }
            case "sa.urtv.home.KEY_FILTER": {   // 4.4 (R-408): «فلتر أزرار الريموت»: the add-on's key filter off for a key remapper the person uses
                String m = String.valueOf(i.getStringExtra("mode"));
                if (!m.equals("on") && !m.equals("off") && !m.equals("status")) { setResultData("error: add --es mode on|off|status"); return; }
                Boolean on = Extras.keyFilter(c, m.equals("status") ? null : m);
                setResultData(on == null ? "key-filter: the add-on did not answer (an older add-on, or not installed: optimize/install.sh addon)" : "key-filter: " + (on ? "on" : "off") + (KeyButton.mayFilter() ? "" : NOT_LISTED));
                return;
            }
            case "sa.urtv.home.BACK_SAVER": {   // «الرجوع يفتح شاشة التوقف»: on | off | status; read at each Back, nothing to redraw
                String m = String.valueOf(i.getStringExtra("mode"));
                if (!m.equals("on") && !m.equals("off") && !m.equals("status")) { setResultData("error: add --es mode on|off|status"); return; }
                if (!m.equals("status")) Dock.setBackSaver(c, m.equals("on"));
                setResultData("back-saver: " + (Dock.backSaver(c) ? "on" : "off"));
                return;
            }
            case "sa.urtv.home.SIMPLE": {   // «الوضع البسيط»: everything is checked before anything is written (the home hears of it itself: MainActivity.simpleChanged)
                String m = String.valueOf(i.getStringExtra("mode")), x = i.getStringExtra("extras"), n = i.getStringExtra("apps"), y = i.getStringExtra("prayer"), w = i.getStringExtra("place"), t = i.getStringExtra("ticks"), l = i.getStringExtra("look");
                if (!m.equals("on") && !m.equals("off") && !m.equals("status")) { setResultData("error: add --es mode on|off|status"); return; }
                java.util.Set<String> keep = x == null ? null : CleanKeep.strict(x.equals("none") ? "" : x);
                if (x != null && keep == null) { setResultData("error: extras is none, or some of " + String.join(",", CleanKeep.OPTIONS)); return; }
                if (n != null && !n.matches("[357]")) { setResultData("error: apps is 3, 5 or 7"); return; }
                if (y != null && !CleanKeep.one(CleanKeep.PRAYER_MODES, y)) { setResultData("error: prayer is " + String.join(", ", CleanKeep.PRAYER_MODES)); return; }
                if (w != null && !CleanKeep.one(CleanKeep.PRAYER_PLACES, w)) { setResultData("error: place is " + String.join(", ", CleanKeep.PRAYER_PLACES)); return; }
                java.util.Set<String> ticks = t == null ? null : CleanKeep.strict(CleanKeep.TICKS, t.equals("none") ? "" : t);
                if (t != null && ticks == null) { setResultData("error: ticks is none, or some of " + String.join(",", CleanKeep.TICKS)); return; }
                if (l != null && !CleanKeep.one(CleanKeep.LOOKS, l)) { setResultData("error: look is " + String.join(", ", CleanKeep.LOOKS)); return; }
                if (l != null) CleanMode.setLook(c, l);
                if (ticks != null) CleanMode.setTicks(c, ticks);
                if (y != null) CleanMode.setPrayer(c, y);
                if (w != null) CleanMode.setPlace(c, w);
                if (keep != null) CleanMode.setKeep(c, keep);
                if (n != null) CleanMode.setApps(c, Integer.parseInt(n));
                if (!m.equals("status")) CleanMode.setOn(c, m.equals("on"));
                String now = CleanKeep.join(CleanMode.keep(c)), kept = CleanKeep.join(CleanKeep.TICKS, CleanMode.ticks(c));
                setResultData("simple: " + (CleanMode.on(c) ? "on" : "off") + ", extras " + (now.isEmpty() ? "none" : now) + ", apps " + CleanMode.apps(c)
                        + ", prayer " + CleanMode.prayer(c) + (CleanKeep.CARD.equals(CleanMode.prayer(c)) ? " " + CleanMode.place(c) : "") + ", look " + CleanMode.look(c) + ", ticks " + (kept.isEmpty() ? "none" : kept));
                return;
            }
            case "sa.urtv.home.PHONE_MESSAGE": {   // 4.3 #53 «رسائل الجوال»: --es mode on|off|status, --es overapps on|off
                String m = String.valueOf(i.getStringExtra("mode")), o = i.getStringExtra("overapps");
                if (!m.equals("on") && !m.equals("off") && !m.equals("status")) { setResultData("error: add --es mode on|off|status"); return; }
                if (o != null && !o.equals("on") && !o.equals("off")) { setResultData("error: overapps is on or off"); return; }
                if (!m.equals("status")) MessageActivity.setOn(c, m.equals("on"));
                if (o != null) MessageActivity.setOverApps(c, o.equals("on"));
                setResultData("phone-message: " + (MessageActivity.on(c) ? "on" : "off") + ", over apps: " + (MessageActivity.overApps(c) ? "on" : "off"));
                return;
            }
            case "sa.urtv.home.SLEEP_TV": {   // the sleep timer: no extra = how it stands; minutes = start it; 0 = cancel
                if (i.hasExtra("minutes")) {
                    int m = i.getIntExtra("minutes", -1);
                    if (m < 0 || m > 600) { setResultData("error: minutes is 1 to 600, or 0 to cancel"); return; }
                    SleepTimer.start(c, m);
                }
                setResultData(SleepTimer.status(c));
                return;
            }
            case "sa.urtv.home.FAMILY_DNS": {   // Private DNS -> AdGuard Family, see FamilyDns. mode: on | off | status
                String m = String.valueOf(i.getStringExtra("mode"));
                if (!m.equals("on") && !m.equals("off") && !m.equals("status")) { setResultData("error: add --es mode on|off|status"); return; }
                if (m.equals("off")) {
                    if (FamilyDnsAndroid.busy()) { setResultData("family-dns: busy"); return; }
                    setResultData("family-dns: " + FamilyDnsAndroid.disableNow(c).name());
                    return;
                }
                boolean grant = c.checkSelfPermission(android.Manifest.permission.WRITE_SECURE_SETTINGS) == android.content.pm.PackageManager.PERMISSION_GRANTED;
                boolean supported = FamilyDnsAndroid.supported(c);
                if (m.equals("on")) {
                    if (!supported) { setResultData("family-dns: UNSUPPORTED"); return; }
                    if (!grant) { setResultData("family-dns: NEEDS_GRANT"); return; }
                    setResultData(FamilyDnsAndroid.run(c, true, null) ? "family-dns: started (on)" : "family-dns: busy");
                    return;
                }
                FamilyDns.Status st = FamilyDnsAndroid.status(c);
                String last = FamilyDnsAndroid.lastResult(c);
                setResultData("family-dns: " + st + "; grant=" + (grant ? "yes" : "no") + "; last=" + (last.isEmpty() ? "none" : last)
                    + (FamilyDnsAndroid.busy() ? "; working" : "") + "; supported=" + (supported ? "yes" : "no"));
                return;
            }
            case "sa.urtv.home.PIN_SET": {   // from here only: the shell's DUMP is needed to send it, and this is where a forgotten PIN is put right
                String pin = i.getStringExtra("pin");
                setResultData(pin == null ? "error: add --es pin 1234 (4 digits)" : Parental.adbSet(c, pin));
                return;
            }
            case "sa.urtv.home.PIN_LOCK":
            case "sa.urtv.home.PIN_UNLOCK": {   // one app, pill or «قفل الإعدادات»; from here only, like the PIN
                String target = i.getStringExtra("target");
                setResultData(target == null ? "error: add --es target com.example.app" : Parental.adbLock(c, target, "sa.urtv.home.PIN_LOCK".equals(action)));
                return;
            }
            case "sa.urtv.home.PIN_STATUS":
                setResultData(Parental.status(c));
                return;
            case "sa.urtv.home.PIN_OFF":
                setResultData(Parental.turnOff(c));
                return;
            case "sa.urtv.home.PIN_RESET":
                setResultData(Parental.adbReset(c));
                return;
            case "sa.urtv.home.GET_DOCK":
                setResultData("dock: " + String.join(",", Dock.shown(c, apps)));
                return;
            case "sa.urtv.home.DEBUG": {
                String f = i.getStringExtra("flag"), v = i.getStringExtra("value");
                if ("show".equals(f)) { setResultData("debug: " + DebugFlags.describe(c)); return; }
                if (f == null || !DebugFlags.valid(f) || (v != null && !v.equals("on") && !v.equals("off"))) { setResultData("error: add --es flag traynoglass|nopillpanel|nowifimark|nosnapshot|nocardglass|nokeyfilter|keytrace|nolift|noglow|noshine|noscale|notitle|plainfocus|nobackdrop|all|show and --es value on|off"); return; }
                if (!DebugFlags.set(c, f, !"off".equals(v))) { setResultData("error: all can only be turned off"); return; }
                c.sendBroadcast(new Intent(DebugFlags.CHANGED).setPackage(c.getPackageName()));
                setResultData("debug: " + DebugFlags.describe(c) + " (the home starts over)");
                return;
            }
            case "sa.urtv.home.WHATSNEW": {   // 4.4 «الجديد في التحديث»: a tester asks for the offer once more (as after an update), or reads its state
                String m = String.valueOf(i.getStringExtra("mode"));
                android.content.SharedPreferences np = c.getSharedPreferences(MainActivity.NUDGE_PREFS, Context.MODE_PRIVATE);
                if (m.equals("again")) np.edit().putInt(WhatsNewRule.KEY, -1).remove(WhatsNewTiles.OPENED).remove(WhatsNewTiles.OPENED_AT).commit();
                else if (!m.equals("status")) { setResultData("error: add --es mode again|status"); return; }
                int seen = np.getInt(WhatsNewRule.KEY, 0);
                setResultData("whatsnew: " + (seen < 0 ? "asked again: the home offers it at its next start" : seen == 0 ? "not decided yet" : "decided for build " + seen) + ", this build " + BuildConfig.VERSION_CODE);
                return;
            }
            case "sa.urtv.home.LITE_SIGNALS": {   // 4.4 beta 3: the tester puts the TV back exactly after forcing the notice
                String m = String.valueOf(i.getStringExtra("mode"));
                if (!m.equals("clear") && !m.equals("status")) { setResultData("error: add --es mode clear|status"); return; }
                setResultData("lite-signals: " + (m.equals("clear") ? LiteAutoStore.clear(c) : LiteAutoStore.report(c)));
                return;
            }
            case "sa.urtv.home.RAM_TIER": {
                String tn = i.getStringExtra("tier");
                if (tn == null || !Ram.force(c, tn)) { setResultData("error: add --es tier low|mid|normal|auto"); return; }
                setResultData("ramtier: " + tn + " (in use now: " + new String[] {"low", "mid", "normal"}[Ram.tier(c)] + "; a forced tier counts from the next start of the home)");
                return;
            }
            case "sa.urtv.home.RESET_DOCK":
                Dock.reset(c);
                setResultData("dock: " + String.join(",", Dock.shown(c, apps)) + " (defaults)");
                return;
            case "sa.urtv.home.SET_DOCK": {
                String raw = i.getStringExtra("apps");
                if (raw == null) { setResultData("error: add --es apps pkg1,pkg2,..."); return; }
                List<String> row = new ArrayList<>(), skipped = new ArrayList<>();
                for (String p : raw.split(",")) {
                    p = p.trim();
                    if (p.isEmpty() || row.contains(p)) continue;
                    if (apps.containsKey(p) && (GamesTile.is(p) || row.size() < GamesTile.max(row, Dock.MAX))) row.add(p); else skipped.add(p);
                }
                if (row.isEmpty()) { setResultData("error: none of these apps are on this TV's home screen"); return; }
                Dock.saveExact(c, row);   // 4.4 (cause 11): exactly these, never topped up to five
                setResultData("dock: " + String.join(",", Dock.shown(c, apps))
                    + (skipped.isEmpty() ? "" : "  skipped (not installed, hidden or over " + Dock.MAX + "): "
                       + String.join(",", skipped)));
                return;
            }
            case "sa.urtv.home.HIDDEN": {
                StringBuilder b = new StringBuilder();
                for (Map.Entry<String, String> e : Dock.leftOut(c).entrySet()) b.append(e.getKey()).append(" | ").append(e.getValue()).append('\n');
                setResultData(b.length() == 0 ? "nothing left out" : b.toString().trim());
                return;
            }
            case "sa.urtv.home.HIDE":
            case "sa.urtv.home.SHOW": {
                String raw = i.getStringExtra("apps");
                if (raw == null) { setResultData("error: add --es apps pkg1,pkg2,..."); return; }
                List<String> pkgs = new ArrayList<>();
                for (String p : raw.split(",")) if (!p.trim().isEmpty()) pkgs.add(p.trim());
                boolean hide = action.endsWith("HIDE");
                Dock.hideOrShow(c, pkgs, hide);
                setResultData((hide ? "hidden: " : "shown: ") + String.join(",", pkgs));
                return;
            }
            default:
                setResultData("error: unknown action " + action);
        }
    }
}
