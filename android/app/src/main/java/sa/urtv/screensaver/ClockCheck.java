package sa.urtv.screensaver;

/**
 * 4.4 beta 4: asks the network for the time when the screensaver starts, at most once a day (the time of the last answer is kept in the app's
 * preferences, so a new process does not ask again), and keeps ClockSkew's answer for the page
 * (NowPlayingBridge.clockOff). Over plain http to the host the apps already use (raw.githubusercontent.com answers http with a redirect and its
 * «Date:»): a TV whose clock is a year off fails every https handshake (the certificates are «not yet valid»), so https could not tell. Net's own
 * socket, so the request is counted in the request log like the others; nothing is sent but the request line and Net's generic «urtv/2 (Android
 * TV)» agent: no id, no address of the TV, no setting.
 */
final class ClockCheck {
    private ClockCheck() {}

    static final String URL = "http://raw.githubusercontent.com/";
    static final long EVERY_MS = 24 * 3600_000L;
    static final long WHEN_OFF_MS = 3600_000L;   // F139: an «off» answer is asked again within the hour (a box with no battery clock asks before the network time is in)
    private static volatile int state = -1;
    private static volatile long askedAt;
    private static final String AT = "clockCheckAt", OFF = "clockCheckOff", NET = "clockCheckNet", UP = "clockCheckUp", BOOT = "clockCheckBoot";
    /** the network's time of the last answer in this start of the TV, and the TV's own count then */
    private static volatile long netAt, upAt;

    /** 1 off, 0 right, -1 not known (yet, or no network); by the clock as it is now: a TV whose clock was set since the answer is right again */
    static int state() {
        int now = ClockSkew.now(System.currentTimeMillis(), netAt, upAt, android.os.SystemClock.elapsedRealtime());
        return now < 0 ? state : now;
    }

    /** 4.5: the same word for the home (IftarPlan.clockOff), which counts nothing on a wrong clock either; only while it is off: its settings' text is what it was otherwise */
    static String fragment(android.content.Context c) {
        kept(c, prefs(c));
        return state() == 1 ? "&clockoff=1" : "";
    }

    private static android.content.SharedPreferences prefs(android.content.Context c) { return c.getApplicationContext().getSharedPreferences("clock_check", android.content.Context.MODE_PRIVATE); }

    private static int boot(android.content.Context c) {
        try { return android.provider.Settings.Global.getInt(c.getContentResolver(), android.provider.Settings.Global.BOOT_COUNT, 0); } catch (RuntimeException e) { return 0; }
    }

    /** the last answer, another process's too. «Off» from before the TV was started again says nothing of its clock now: not known, and asked again */
    private static synchronized void kept(android.content.Context c, android.content.SharedPreferences sp) {
        if (state >= 0 || sp.getLong(AT, 0) <= 0) return;
        int s = sp.getInt(OFF, -1), boot = boot(c);
        if (boot > 0 && sp.getInt(BOOT, 0) == boot) { upAt = sp.getLong(UP, 0); netAt = sp.getLong(NET, 0); } else if (s == 1) return;
        state = s;
    }

    static void start(android.content.Context c) {
        final android.content.SharedPreferences sp = prefs(c);
        final int boot = boot(c);
        long now = android.os.SystemClock.elapsedRealtime(), last = sp.getLong(AT, 0), wall = System.currentTimeMillis();
        kept(c, sp);   // the last answer, until it is asked again
        final long every = state == 1 ? WHEN_OFF_MS : EVERY_MS;
        if (askedAt != 0 && now - askedAt < every) return;
        if (state >= 0 && last > 0 && wall - last >= 0 && wall - last < every) { askedAt = now; return; }   // answered less than a day ago (another process)
        askedAt = now;
        Thread t = new Thread(() -> {
            try {
                Net.Reply r = Net.get(URL, null, 4000, 8000, 64 * 1024);
                long net = ClockSkew.parse(r.headers.get("date")), up = android.os.SystemClock.elapsedRealtime();
                int s = ClockSkew.judge(System.currentTimeMillis(), net);
                if (s >= 0) { netAt = 0; upAt = up; netAt = net; state = s; sp.edit().putLong(AT, System.currentTimeMillis()).putInt(OFF, s).putLong(NET, net).putLong(UP, up).putInt(BOOT, boot).apply(); }
                if (s == 1) android.util.Log.i("UrTVSaver", "clock: the TV's clock is more than 12 h from the network's");
            } catch (java.io.IOException | RuntimeException e) {
                askedAt = 0;   // no network now: asked again at the next start
            }
        }, "clock-check");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        t.start();
    }
}
