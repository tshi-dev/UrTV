package sa.urtv.home.setup;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 4.6 «تنظيف التلفزيون», what it asks of the TV and what it takes for an answer (no Android in here: tests/TvCleanRun.java). Android lets an app clean only itself, so this goes
 * over the setup's own line to the TV (SetupSession). Three things and no more: the temporary files of every app ({@code pm trim-caches}), the open apps the person picked
 * ({@code am kill}: Android itself leaves alone what is in front or plays; the harder way to stop an app is not used, for it would also silence the app's alarms), and turning on again
 * what our setup turned off. Nothing here turns an app off, removes one or empties an app's own data.
 *
 * <p>R-1540: only what was read is said: the space before and after, never the word of the command. R-1541: {@link #never}. R-1542: {@link #turnOn}.
 */
final class TvClean {
    static final String DF = "df -k /data 2> /dev/null | tail -n 1", TRIM = "pm trim-caches 999G", RUNNING = TvCleanCmds.RUNNING, PLAYING = TvCleanCmds.PLAYING;

    /** how it ended: DONE; OLD_ADDON: the add-on is older than this home and refuses what is new here (R-1543); CUT: the line to the TV broke in the middle */
    enum End { DONE, OLD_ADDON, CUT }

    static final class Result {
        boolean trimmed;
        /** free space in kB; -1: the TV did not say */
        long before = -1, after = -1;
        /** how many of the closed apps are really closed now; -1: nobody read it */
        int closed = -1;
        /** how many were open and to be closed; -1: nobody read it */
        int wanted = -1;
        End end = End.DONE;
        /** both spaces were read and the second is larger (a rounded «0.0» is no news) */
        boolean freed() { return before >= 0 && after - before >= 1024; }
    }

    /** what our setup turned off: still off now, and how many are on again without us (a TV update does that) */
    static final class Extra {
        final List<String> off = new ArrayList<>();
        int back;
    }

    private final SetupTv tv;

    TvClean(SetupEngine.Shell sh) { tv = new SetupTv(sh); }

    // ---------------------------------------------------------------- the two lists of names

    private static final Pattern NAME = Pattern.compile("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)+");
    /** by what the name says: the remote, Bluetooth, the sound, another home, a screen reader; the maker's own names for them are not on any list */
    private static final Pattern PART = Pattern.compile("(?i)(.*[._])?(bluetooth|remote\\w*|sound|audio|volume|\\w*launcher\\w*|talkback|accessibility|input\\w*)([._].*)?");

    /**
     * R-1547: of the setup's keep list, the apps a person opens to watch, to listen or to see their files: they are closed only when the person picked them or pressed «الكل» (R-1551, the owner's
     * word of 29 Dec 2026: really all), never by the setup. The rest of
     * that list is the TV itself (its homes, the remote, the sound, the inputs, the accounts) and is never closed. The keep list stays as it is for everything the setup does.
     */
    static final String[] PICKED = {
        "com.google.android.youtube.tv", "com.google.android.apps.youtube.music", "com.netflix.ninja", "com.amazon.amazonvideo.livingroom", "com.amazon.aiv.us",
        "com.android.documentsui", "com.google.android.documentsui", "com.tcl.ui_mediaCenter", "com.xiaomi.mitv.mediaexplorer", "com.mediatek.wwtv.mediaplayer", "com.gdch.wwtv.mediaplayer",
        "com.homwee.mmp.fileexplorer", "com.homwee.mmp.imageplayer", "com.softwinner.TvdFileManager", "com.cxinventor.file.explorer", "com.alphainventor.filemanager",
        "com.apps.usbmediaplayer", "com.rtk.mediabrowser", "com.tianci.localmedia", "com.jamdeo.tv.mediacenter", "com.vt.tv.mediacenter", "com.heytap.tv.filebrowser", "com.xgimi.filemanager",
    };

    /** a package's name and nothing else */
    static boolean name(String p) { return p != null && NAME.matcher(p).matches(); }

    private static boolean picked(String p) { return java.util.Arrays.asList(PICKED).contains(p); }

    /** never closed (R-1541), but for {@link #PICKED} when the person picked it: ours, everything of the setup's keep, core and input lists, the TV's homes, and what a name says is the remote, Bluetooth or the sound */
    static boolean never(String p) {
        if (!name(p) || p.startsWith("sa.urtv.")) return true;
        for (String s : SetupLists.KEEP) if (s.equals(p)) return true;
        for (String s : SetupLists.HOME_HELPERS) if (s.equals(p)) return true;
        for (String s : SetupLists.CORE) if (p.matches(s)) return true;
        for (String s : SetupLists.INPUTS) if (p.matches(s)) return true;
        return PART.matcher(p).matches();
    }

    /** the TV's own homes and their helpers in our list: the home's switch gives them back («تراجع»), never this page, or two homes would stand on the TV */
    private static boolean homes(SetupEngine.Store store, String p) {
        String j = store.get("home-switch.json");
        Matcher m = Pattern.compile("\"stock\": \"([^/\"]+)/").matcher(j == null ? "" : j);
        if (m.find() && m.group(1).equals(p)) return true;
        for (String s : SetupLists.HOME_HELPERS) if (s.equals(p)) return true;
        return p.equals(SetupEngine.LAUNCHERX) || p.equals(SetupEngine.TVLAUNCHER) || p.equals(SetupEngine.WRAITH);
    }

    // ---------------------------------------------------------------- the files and the open apps

    /** free space in kB, -1 when the TV did not say */
    private long free() throws IOException {
        String[] w = tv.tail1(DF).trim().split("\\s+");
        try { return w.length > 3 ? Long.parseLong(w[3]) : -1; } catch (NumberFormatException e) { return -1; }
    }

    /** a list with its end marker, line by line; null when the TV did not finish it */
    private List<String> lines(String command) throws IOException {
        List<String> l = new ArrayList<>();
        for (String s : tv.text(command).split("\n")) if (!s.trim().isEmpty()) l.add(s.trim());
        return l.isEmpty() || !l.remove(l.size() - 1).equals("END_OF_LIST") ? null : l;
    }

    /** the packages that have a process now; null: the TV did not say */
    private Set<String> running() throws IOException {
        List<String> l = lines(RUNNING);
        if (l == null) return null;
        Set<String> p = new LinkedHashSet<>();
        for (String s : l) p.add(s.indexOf(':') > 0 ? s.substring(0, s.indexOf(':')) : s);
        return p;
    }

    /** the packages whose player plays or loads now; null: the TV did not say (then nothing is closed) */
    private Set<String> playing() throws IOException {
        List<String> l = lines(PLAYING);
        if (l == null) return null;
        Set<String> p = new LinkedHashSet<>();
        String at = null;
        for (String s : l) {
            if (s.startsWith("package=")) { at = s.substring(8).trim(); continue; }
            Matcher m = Pattern.compile("\\bstate=(?:[A-Z_]+\\()?(\\d+)").matcher(s.substring(s.indexOf('{') + 1));
            // 0 none, 1 stopped, 2 paused, 7 error; everything else plays, winds or loads. A state we cannot read counts as playing
            if (at != null && !(m.find() && (m.group(1).equals("0") || m.group(1).equals("1") || m.group(1).equals("2") || m.group(1).equals("7")))) p.add(at);
        }
        return p;
    }

    /** the open apps, apart: {@code open} may be closed; {@code asked} only when the person picked it or pressed «الكل»; {@code playing} plays now and is not closed */
    static final class Open { final List<String> open = new ArrayList<>(), asked = new ArrayList<>(), playing = new ArrayList<>(); }

    /** those of {@code apps} (the ones with an icon) that are open; {@code also}: more names to leave (the keyboard in use, …). null: the TV did not say */
    Open shown(Collection<String> apps, Collection<String> also) throws IOException {
        Set<String> run = running();
        Set<String> plays = run == null ? null : playing();
        if (plays == null) return null;
        Open o = new Open();
        for (String p : new LinkedHashSet<>(apps)) {
            if (!run.contains(p) || also.contains(p) || never(p) && !picked(p)) continue;
            (plays.contains(p) ? o.playing : picked(p) ? o.asked : o.open).add(p);
        }
        return o;
    }

    /** the open ones that may be closed without a word about each; null: the TV did not say */
    List<String> open(Collection<String> apps, Collection<String> also) throws IOException {
        Open o = shown(apps, also);
        return o == null ? null : o.open;
    }

    /** the temporary files alone */
    Result trim() { return clean(true, new ArrayList<>(), Collections.emptyList(), Collections.emptyList(), false, false); }

    /** {@code trim}: the files too; {@code chosen}: the apps the person picked, null for every open one (then none of {@link #PICKED}) */
    Result clean(boolean trim, List<String> chosen, Collection<String> apps, Collection<String> also) { return clean(trim, chosen, apps, also, true, false); }

    /** «الكل» (R-1551): every open one, {@link #PICKED} too; still never what plays, what is in use or a part of the TV */
    Result all(boolean trim, Collection<String> apps, Collection<String> also) { return clean(trim, null, apps, also, true, true); }

    private Result clean(boolean trim, List<String> chosen, Collection<String> apps, Collection<String> also, boolean close, boolean every) {
        Result r = new Result();
        try {
            if (trim) { r.before = free(); tv.run(TRIM); r.trimmed = true; }
            if (close) try { close(r, chosen, every, apps, also); } catch (IOException e) { if (!"not_allowed".equals(e.getMessage())) throw e; r.end = End.OLD_ADDON; }
            if (trim) r.after = free();
        } catch (IOException e) {
            r.end = End.CUT;
        }
        return r;
    }

    private void close(Result r, List<String> chosen, boolean every, Collection<String> apps, Collection<String> also) throws IOException {
        if (chosen != null && chosen.isEmpty()) { r.closed = r.wanted = 0; return; }
        Open now = shown(apps, also);
        if (now == null) return;
        List<String> open = now.open;
        if (every || chosen != null) open.addAll(now.asked);
        if (chosen != null) open.retainAll(chosen);
        r.wanted = open.size();
        if (open.isEmpty()) { r.closed = 0; return; }
        for (String p : open) tv.run(TvCleanCmds.kill(p));
        Set<String> still = running();
        if (still == null) return;
        r.closed = 0;
        for (String p : open) if (!still.contains(p)) r.closed++;
    }

    // ---------------------------------------------------------------- the extra apps

    /** null: the TV did not say; the TV is not asked while nothing of ours is off */
    Extra extra(SetupEngine.Store store) throws IOException {
        Extra x = new Extra();
        List<String> ours = SetupEngine.turnedOff(store);
        for (String p : new ArrayList<>(ours)) if (homes(store, p)) ours.remove(p);
        if (ours.isEmpty()) return x;
        Set<String> off = tv.packages("pm list packages -d"), all = off == null ? null : tv.packages("pm list packages");
        if (all == null) return null;
        for (String p : ours) if (off.contains(p)) x.off.add(p); else if (all.contains(p)) x.back++;
        return x;
    }

    /** R-1542: turns these on again (only ones of our list) and answers the ones the TV did not; one leaves our list only when the TV itself says it is on */
    List<String> turnOn(SetupEngine.Store store, Collection<String> which) throws IOException {
        List<String> want = SetupEngine.turnedOff(store);
        want.retainAll(which);
        for (String p : new ArrayList<>(want)) if (homes(store, p)) want.remove(p);
        if (want.isEmpty()) return want;
        for (String p : want) tv.run("pm enable " + p);
        Set<String> off = tv.packages("pm list packages -d");
        if (off != null && !Collections.disjoint(off, want)) {
            for (String p : want) if (off.contains(p)) tv.run("pm enable --user 0 " + p);
            off = tv.packages("pm list packages -d");
        }
        if (off == null) return want;
        for (String f : new String[] {SetupCommunity.LEDGER, SetupCommunity.APPLIED}) {
            List<String> l = SetupEngine.ledgerNames(store.get(f)), left = new ArrayList<>();
            for (String p : l) if (!want.contains(p) || off.contains(p)) left.add(p);
            if (left.size() != l.size()) store.put(f, left.isEmpty() ? "" : String.join("\n", left) + "\n");
        }
        want.retainAll(off);
        return want;
    }
}
