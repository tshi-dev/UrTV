package sa.urtv.home;

/**
 * 4.3.5 (R7, a CVTE Android 9 set left on a black screen): when the home dies or hangs again and again right after it starts, the TV must never be
 * left with nothing. A crash within QUICK_MS of its process's start is a quick one; so is a home screen that opened and never drew its first frame
 * within FRAME_MS (a hang: counted at the next start, once, and not again when its crash was already counted). QUICK_LIMIT of them within WINDOW_MS
 * put the home in safe mode: its next start opens SafeActivity (no WebView, no other app's data) instead of the home screen, with the TV's own home
 * one press away. «حاول مرة ثانية» (or WINDOW_MS without one) clears it. Plain Java; the file is a few lines of numbers (tests/crash_loop_test.py).
 *
 * R-713 (4.4): every end of the home in front counts, whatever ended it (a crash outside Java leaves no word behind on a TV before Android 11): the home opened, was
 * not left and did not live its first minute, and the TV was not started again meanwhile (a power cut is not the home's fault). A home that stopped answering is ended
 * by StuckWatch and counted the same. Ends after the first minute are counted on their own: SLOW_LIMIT of them within SLOW_WINDOW_MS are safe mode too. EARLY_LIMIT
 * crashes before any screen opened (something that starts with the process) make the next starts bare: the home without its extras.
 */
final class CrashLoop {
    static final long QUICK_MS = 60_000L, FRAME_MS = 20_000L, WINDOW_MS = 10 * 60_000L;
    static final int QUICK_LIMIT = 2;
    static final long SLOW_WINDOW_MS = 30 * 60_000L;
    static final int SLOW_LIMIT = 4, EARLY_LIMIT = 3;
    static final String FILE = "crash-loop.txt";

    /** the last start of the process; the recent quick crashes (oldest first, at most QUICK_LIMIT); the home screen of this start: when it opened (0: not), whether it drew in time, whether its crash was counted */
    final long startedAt;
    final long[] quick;
    final long openedAt;
    final boolean drew, crashCounted;

    CrashLoop(long startedAt, long[] quick) { this(startedAt, quick, 0, false, false); }

    /** 4.3.5 review F5: the app's versionCode at the last start; a new version starts with nothing counted (an update that fixes the crash) */
    long code;

    /** 4.4 beta 3: the start before this one and whether it opened the home screen: a low-memory kill of that process is judged against them (lowMemoryKill) */
    long prevStart;
    boolean prevOpened;

    /** R-713: which start of the TV this process belongs to (-1: not known); the person left the home screen; it lived its first minute */
    long boot = -1;
    boolean left, lived;
    /** R-713: the last process was counted already, and the entry that was only concluded (no crash was written: Android 11 and newer may say it was no crash; lastEnd) */
    boolean prevCounted;
    long guess;
    /** R-713: the ends after the first minute; the crashes before any screen opened */
    long[] slow = new long[0], early = new long[0];
    /** R-713: what is added to the time the TV is on: one clock for one start of the TV, whatever its own clock does when the network sets it (baseFor) */
    long base;
    /** R-715: this start is the one try after a repair (one failed start is enough to give up), and the home stays light until then (LightStart) */
    boolean tryOut;
    long lightUntil;

    CrashLoop(long startedAt, long[] quick, long openedAt, boolean drew, boolean crashCounted) {
        this.startedAt = startedAt; this.quick = quick; this.openedAt = openedAt; this.drew = drew; this.crashCounted = crashCounted;
    }

    static CrashLoop parse(String t) {
        long start = 0, opened = 0;
        boolean drew = false, counted = false;
        long[] q = new long[0];
        if (t != null) {
            String[] lines = t.split("\n");
            start = num(lines, 0);
            if (lines.length > 1 && !lines[1].trim().isEmpty()) {
                q = list(lines[1]);
            }
            if (lines.length > 2) {
                String[] f = lines[2].trim().split(" ");
                try { opened = Long.parseLong(f[0]); } catch (NumberFormatException e) { opened = 0; }
                drew = f.length > 1 && "1".equals(f[1]);
                counted = f.length > 2 && "1".equals(f[2]);
            }
        }
        CrashLoop out = new CrashLoop(start, q, opened, drew, counted);
        if (t != null) { String[] l = t.split("\n"); if (l.length > 3) { try { out.code = Long.parseLong(l[3].trim()); } catch (NumberFormatException e) { out.code = 0; } } }
        if (t != null) {   // 4.4 beta 3: the fifth line, «prevStart prevOpened» (an older file has none: nothing to judge)
            String[] l = t.split("\n");
            if (l.length > 4) { String[] f = l[4].trim().split(" "); try { out.prevStart = Long.parseLong(f[0]); } catch (NumberFormatException e) { out.prevStart = 0; } out.prevOpened = f.length > 1 && "1".equals(f[1]); }
            if (l.length > 5) {   // R-713: «boot left lived prevCounted guess», then the two lists
                String[] f = l[5].trim().split(" ");
                try { out.boot = Long.parseLong(f[0]); out.guess = f.length > 4 ? Long.parseLong(f[4]) : 0; } catch (NumberFormatException e) { out.boot = -1; }
                out.left = f.length > 1 && "1".equals(f[1]);
                out.lived = f.length > 2 && "1".equals(f[2]);
                out.prevCounted = f.length > 3 && "1".equals(f[3]);
            }
            if (l.length > 6) out.slow = list(l[6]);
            if (l.length > 7) out.early = list(l[7]);
            if (l.length > 8) {   // «base tryOut lightUntil»
                String[] f = l[8].trim().split(" ");
                try { out.base = Long.parseLong(f[0]); out.tryOut = f.length > 1 && "1".equals(f[1]); out.lightUntil = f.length > 2 ? Long.parseLong(f[2]) : 0; } catch (NumberFormatException e) { out.base = 0; }
            }
        }
        return out;
    }

    private static long[] list(String line) {
        String[] p = line.trim().split(",");
        long[] r = new long[p.length];
        int n = 0;
        for (String s : p) { try { r[n++] = Long.parseLong(s.trim()); } catch (NumberFormatException ignored) { } }
        return java.util.Arrays.copyOf(r, n);
    }

    private static String list(long[] q) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < q.length; i++) b.append(i == 0 ? "" : ",").append(q[i]);
        return b.toString();
    }

    private static long num(String[] lines, int i) {
        try { return lines.length > i && !lines[i].trim().isEmpty() ? Long.parseLong(lines[i].trim()) : 0; } catch (NumberFormatException e) { return 0; }
    }

    String text() {
        StringBuilder b = new StringBuilder().append(startedAt).append('\n').append(list(quick));
        return b.append('\n').append(openedAt).append(drew ? " 1" : " 0").append(crashCounted ? " 1" : " 0").append('\n').append(code).append('\n')
            .append(prevStart).append(prevOpened ? " 1" : " 0").append('\n')
            .append(boot).append(left ? " 1" : " 0").append(lived ? " 1" : " 0").append(prevCounted ? " 1 " : " 0 ").append(guess).append('\n')
            .append(list(slow)).append('\n').append(list(early)).append('\n').append(base).append(tryOut ? " 1 " : " 0 ").append(lightUntil).append('\n').toString();
    }

    /**
     * R-713: the clock everything here is counted by: the time the TV is on ({@code on}) plus this. The same start of the TV keeps the one it has: a cheap TV wakes in 1970 and
     * jumps when the network answers. After another start it goes on from the last thing written down, or from the TV's own clock when that is later.
     */
    long baseFor(long bootNow, long wall, long on) {
        if (base != 0 && boot >= 0 && boot == bootNow) return base;
        long last = Math.max(startedAt, openedAt);
        for (long[] l : new long[][] {quick, slow, early}) for (long t : l) last = Math.max(last, t);
        return Math.max(wall, last + 1) - on;
    }

    /** the process started now: a home screen of the last start that never drew in time (and was not counted as a crash) is a quick one */
    CrashLoop started(long now) { return started(now, code, -1); }

    CrashLoop started(long now, long ver) { return started(now, ver, -1); }

    /**
     * the process started now, as versionCode {@code ver}: another version than the last start's begins with nothing counted (review F5). {@code bootNow}: the number of this
     * start of the TV: a home that never drew in time, or that drew, was in front and never lived its first minute died there, when the TV was on all the time (R-713)
     */
    CrashLoop started(long now, long ver, long bootNow) {
        long[] r = recent(now);
        boolean same = boot < 0 || bootNow < 0 || boot == bootNow;   // the plug pulled in the first seconds is not a hang; one that lasts StuckWatch counts by itself
        boolean hung = openedAt > 0 && !drew && !crashCounted && !left && !lived && same, gone = openedAt > 0 && drew && !crashCounted && !left && !lived && boot >= 0 && boot == bootNow;
        if (hung || gone) r = add(r, openedAt, now);
        boolean other = code != 0 && ver != code;
        if (other) r = new long[0];
        CrashLoop out = new CrashLoop(now, r, 0, false, false);
        out.boot = bootNow;
        out.prevCounted = hung || gone || crashCounted;
        out.guess = (hung || gone) && !other ? openedAt : 0;
        out.slow = other ? new long[0] : since(slow, now, SLOW_WINDOW_MS);
        out.early = other ? new long[0] : since(early, now, WINDOW_MS);
        out.base = base;
        out.tryOut = !other && tryOut;
        out.lightUntil = other ? 0 : lightUntil;
        out.code = ver;
        out.prevStart = startedAt;   // 4.4 beta 3: the start that just ended, for a low-memory kill of it (lowMemoryKill)
        out.prevOpened = openedAt > 0;
        return out;
    }

    /** the home screen opened now (not the safe page) */
    CrashLoop opened(long now) { CrashLoop n = keep(new CrashLoop(startedAt, quick, now, false, crashCounted)); n.left = false; return n; }

    /** R-713: the person left the home screen, or came back to it. Only the first minute asks */
    CrashLoop left(boolean gone) { CrashLoop n = keep(this); n.left = gone; return n; }

    /** R-713: the home lived its first minute: what ends it from now on is no failed start, and the try after a repair went well */
    CrashLoop lived() { CrashLoop n = keep(this); n.lived = true; n.tryOut = false; return n; }

    /** R-715: nothing counted; the next start is the one try after a repair, light until {@code until} */
    CrashLoop again(long until) { CrashLoop n = cleared(); n.tryOut = true; n.lightUntil = until; return n; }

    /** R-715: the home of this start is the light one (LightStart) */
    boolean light(long now) { return tryOut || now < lightUntil; }

    CrashLoop on(long newBase) { CrashLoop n = keep(this); n.base = newBase; return n; }

    /** the same version as this one (every step but started keeps it) */
    private CrashLoop keep(CrashLoop f) {
        CrashLoop n = new CrashLoop(f.startedAt, f.quick, f.openedAt, f.drew, f.crashCounted);
        n.code = code; n.prevStart = prevStart; n.prevOpened = prevOpened;
        n.boot = boot; n.left = left; n.lived = lived; n.prevCounted = prevCounted; n.guess = guess; n.slow = slow; n.early = early;
        n.base = base; n.tryOut = tryOut; n.lightUntil = lightUntil;
        return n;
    }

    /**
     * 4.4 beta 3: Android said (ApplicationExitInfo, Android 11+, read at this start) that the last process was killed for memory at {@code killedAt}, in front
     * ({@code foreground}) or not. A kill of the home screen in front within QUICK_MS of that process's start counts as a quick crash (two put the home in safe mode,
     * as crashes do); a kill in the background (normal on any TV) or of a process that never opened the home screen does not. Once per kill (the caller keeps the
     * last one it judged). R-713: a crash outside Java and a home that Android ended because it did not answer are judged the same; one that was counted at this start
     * already is not counted again, and one after the first minute is a slow one.
     */
    CrashLoop lowMemoryKill(long killedAt, boolean foreground, long now) {
        if (prevCounted) return this;
        long[] r = recent(now);
        boolean ours = foreground && prevOpened && prevStart > 0 && killedAt - prevStart >= 0 && now - killedAt >= 0;
        boolean quickOne = ours && killedAt - prevStart <= QUICK_MS && now - killedAt < WINDOW_MS;
        CrashLoop n = keep(new CrashLoop(startedAt, quickOne ? add(r, killedAt, now) : r, openedAt, drew, crashCounted));
        n.prevCounted = quickOne || prevCounted;
        if (ours && !quickOne) n.slow = addSlow(killedAt, now);
        return n;
    }

    /** R-713: Android says the last process did not fail (the person or the system closed it, an update): what this start concluded by itself is taken back */
    CrashLoop lastEndWasFine() {
        if (guess == 0) return this;
        long[] r = new long[quick.length];
        int n = 0;
        boolean gone = false;
        for (long t : quick) if (t == guess && !gone) gone = true; else r[n++] = t;
        CrashLoop out = keep(new CrashLoop(startedAt, java.util.Arrays.copyOf(r, n), openedAt, drew, crashCounted));
        out.guess = 0;
        return out;
    }

    /** the home screen drew its first frame now: in time when within FRAME_MS of its opening */
    CrashLoop drewFrame(long now) {
        boolean inTime = openedAt > 0 && now - openedAt >= 0 && now - openedAt <= FRAME_MS;
        return keep(new CrashLoop(startedAt, quick, openedAt, drew || inTime, crashCounted));
    }

    /**
     * the process is dying now: a quick crash when it is within QUICK_MS of the start AND the home screen was opened in this process
     * (4.3.5 review F3: a background service or receiver that crash-loops never takes the working home screen away). R-713: later than that it is a slow one, and before
     * any screen opened it is an early one
     */
    CrashLoop crashed(long now) { return ended(now, now, false); }

    /** {@code asked}: the home screen was being made in this process, or the door it goes through (R-713: not opened yet, and as black) */
    CrashLoop crashed(long now, boolean asked) { return ended(now, now, asked); }

    /** R-713: the home screen in front stopped answering at {@code since} and is being ended now (StuckWatch) */
    CrashLoop stuck(long since, long now) { return ended(since, now, true); }

    /** R-754: {@code dark}: and it never drew its first picture. The person looked at nothing for as long as StuckRule waits, so there is no second try like it: the page comes now */
    CrashLoop stuck(long since, long now, boolean dark) {
        CrashLoop n = ended(since, now, true);
        for (int i = 1; dark && i < QUICK_LIMIT && n.recent(now).length > 0 && n.recent(now).length < QUICK_LIMIT; i++) n = n.keep(new CrashLoop(n.startedAt, n.add(n.quick, now, now), n.openedAt, n.drew, n.crashCounted));
        return n;
    }

    private CrashLoop ended(long since, long now, boolean asked) {
        long[] r = recent(now);
        boolean known = startedAt > 0 && now - startedAt >= 0, open = known && (openedAt > 0 || asked), quickOne = open && since - startedAt <= QUICK_MS;
        CrashLoop n = keep(new CrashLoop(startedAt, quickOne ? add(r, now, now) : r, openedAt, drew, quickOne || open && drew || crashCounted));   // (one that never drew is a hang at the next start, as before)
        if (open && !quickOne) { n.slow = addSlow(now, now); n.lived = true; }
        if (known && !open) n.early = last(since(early, now, WINDOW_MS), now, EARLY_LIMIT);
        return n;
    }

    /** the home should not start its screen now: QUICK_LIMIT quick crashes or hangs within WINDOW_MS (one on the try after a repair), or SLOW_LIMIT later ones within SLOW_WINDOW_MS */
    boolean safe(long now) { return recent(now).length >= (tryOut ? 1 : QUICK_LIMIT) || since(slow, now, SLOW_WINDOW_MS).length >= SLOW_LIMIT; }

    /** R-714: a failed start is counted, or this is the try after a repair: a page that stops is given up sooner (StuckRule) */
    boolean suspect(long now) { return tryOut || recent(now).length > 0; }

    /** R-713: the process died again and again before any screen: it starts without everything that is not the home itself. R-755: a light start too: what broke may be one of those parts */
    boolean bare(long now) { return light(now) || since(early, now, WINDOW_MS).length >= EARLY_LIMIT; }

    /** «حاول مرة ثانية»: nothing counted (this start's screen is not held against it either) */
    CrashLoop cleared() {
        CrashLoop n = keep(new CrashLoop(startedAt, new long[0], 0, false, false));
        n.slow = new long[0];
        n.guess = 0;
        return n;
    }

    private long[] addSlow(long at, long now) { return now - at >= 0 && now - at < SLOW_WINDOW_MS ? last(since(slow, now, SLOW_WINDOW_MS), at, SLOW_LIMIT) : since(slow, now, SLOW_WINDOW_MS); }

    /** {@code r} with one more, in order, never longer than {@code max} (the newest stay) */
    private static long[] last(long[] r, long at, int max) {
        long[] q = java.util.Arrays.copyOf(r, r.length + 1);
        q[r.length] = at;
        java.util.Arrays.sort(q);
        return q.length > max ? java.util.Arrays.copyOfRange(q, q.length - max, q.length) : q;
    }

    private long[] add(long[] r, long at, long now) { return now - at < 0 || now - at >= WINDOW_MS ? r : last(r, at, QUICK_LIMIT); }

    private long[] recent(long now) { return since(quick, now, WINDOW_MS); }

    private static long[] since(long[] all, long now, long window) {
        int n = 0;
        long[] r = new long[all.length];
        for (long t : all) if (now - t >= 0 && now - t < window) r[n++] = t;
        return java.util.Arrays.copyOf(r, n);
    }
}
