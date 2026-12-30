package sa.urtv.home.setup;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** «تنظيف التلفزيون» (TvClean) against the setup's fake TV, on a plain JVM. Prints «name<TAB>value» for tests/tv_clean_test.py. */
public final class TvCleanRun {
    /** the fake TV with open apps, a player, a cache, and a line that may break */
    static class Tv extends SetupEngineRun.FakeTv {
        final Set<String> open = new LinkedHashSet<>(), returns = new LinkedHashSet<>();   // returns: Android opens it again at once
        String media = "";
        long cache = 700_000;
        boolean trimLies, dfMute, psMute, mediaMute, oldAddon;
        int cutAt = -1, asked;

        @Override public AdbClient.Result run(String c) {
            if (asked++ == cutAt) throw new Cut("the line to the TV broke");
            if (oldAddon && !(c.startsWith("df -k") || c.startsWith("pm "))) throw new Cut("not_allowed");
            log.add(c);
            ALL.add(c);
            return new AdbClient.Result(say(c), 0);
        }

        private String say(String c) {
            if (c.startsWith("df -k /data")) return dfMute ? "" : "/dev/block/dm-5 " + dfTotal + " 1 " + dfAvail + " 25% /data\n";
            if (c.startsWith("pm trim-caches")) { if (!trimLies) { dfAvail += cache; cache = 0; } return ""; }
            if (c.startsWith("ps -A")) { if (psMute) return "NAME\nzygote\n"; StringBuilder b = new StringBuilder("NAME\ninit\nzygote64\n/system/bin/surfaceflinger\n"); for (String p : open) b.append(p).append("\n").append(p).append(":remote\n"); return b + "END_OF_LIST\n"; }
            if (c.startsWith("dumpsys media_session")) return mediaMute ? "" : media + "END_OF_LIST\n";
            if (c.startsWith("am kill ")) { String p = c.substring(8); if (!returns.contains(p)) open.remove(p); return ""; }
            return answer(c);
        }
    }

    /** the shell's IOException, thrown from a method that declares none */
    static final class Cut extends RuntimeException { Cut(String w) { super(w); } }
    static SetupEngine.Shell line(Tv t) {
        return c -> { try { return t.run(c); } catch (Cut e) { throw new IOException(e.getMessage()); } };
    }

    static final String A = "com.shahid.example", B = "com.films.example", C = "com.game.example", MUSIC = "com.music.example";
    static final List<String> APPS = Arrays.asList(A, B, C, MUSIC, "com.google.android.inputmethod.latin", "com.google.android.apps.tv.launcherx", "sa.urtv.home");

    static Tv tv() {
        Tv t = new Tv();
        t.open.addAll(Arrays.asList(A, B, "com.google.android.inputmethod.latin", "com.google.android.apps.tv.launcherx", "sa.urtv.home", "sa.urtv.screensaver", "com.hidden.service"));
        return t;
    }
    static String say(TvClean.Result r) { return "trimmed=" + r.trimmed + " space=" + (r.before < 0 || r.after < 0 ? "?" : r.after - r.before) + " closed=" + r.closed + " end=" + r.end; }
    static List<String> kills(Tv t) { List<String> l = new ArrayList<>(); for (String c : t.log) if (c.startsWith("am kill ")) l.add(c.substring(8)); return l; }
    static void p(String n, Object v) { System.out.println(n + "\t" + v); }

    public static void main(String[] a) throws Exception {
        Tv t = tv();
        p("both", say(new TvClean(line(t)).clean(true, null, APPS, new ArrayList<>())) + " kills=" + kills(t));
        p("order", t.log.indexOf(TvClean.DF) < t.log.indexOf(TvClean.TRIM) && t.log.lastIndexOf(TvClean.DF) > t.log.lastIndexOf("am kill " + B) && t.log.indexOf(TvClean.PLAYING) < t.log.indexOf("am kill " + A));

        t = tv(); t.trimLies = true;
        p("trim_lies", say(new TvClean(line(t)).trim()));
        t = tv(); t.dfMute = true;
        p("df_mute", say(new TvClean(line(t)).trim()));
        t = tv(); t.psMute = true;
        p("ps_mute", say(new TvClean(line(t)).clean(true, null, APPS, new ArrayList<>())) + " kills=" + kills(t));
        t = tv(); t.mediaMute = true;
        p("media_mute", say(new TvClean(line(t)).clean(true, null, APPS, new ArrayList<>())) + " kills=" + kills(t));
        t = tv(); t.returns.add(B);
        p("comes_back", say(new TvClean(line(t)).clean(false, null, APPS, new ArrayList<>())) + " kills=" + kills(t));

        String was = "      package=" + MUSIC + "\n      state=PlaybackState {state=%s, position=0}\n      package=" + A + "\n      state=PlaybackState {state=2, position=9}\n";
        for (String s : new String[] {"3", "PLAYING(3)", "6", "BUFFERING(6)"}) {
            t = tv(); t.open.add(MUSIC); t.media = String.format(was, s);
            new TvClean(line(t)).clean(false, null, APPS, new ArrayList<>());
            p("playing_" + s, kills(t));
        }
        t = tv(); t.open.add(MUSIC); t.media = String.format(was, "1");
        new TvClean(line(t)).clean(false, null, APPS, new ArrayList<>());
        p("stopped", kills(t));

        t = tv();
        p("open", new TvClean(line(t)).open(APPS, Arrays.asList(B)));
        t = tv(); t.open.add(C);
        TvClean.Result r = new TvClean(line(t)).clean(false, Arrays.asList(A, "com.google.android.apps.tv.launcherx", "com.hidden.service", "x; reboot"), APPS, new ArrayList<>());
        p("chosen", say(r) + " kills=" + kills(t));
        t = tv();
        p("nothing_chosen", say(new TvClean(line(t)).clean(false, new ArrayList<>(), APPS, new ArrayList<>())) + " kills=" + kills(t));

        StringBuilder bad = new StringBuilder();
        List<String> never = new ArrayList<>(Arrays.asList(SetupLists.KEEP));
        never.addAll(Arrays.asList("sa.urtv.home", "sa.urtv.screensaver", "sa.urtv.extras", "sa.urtv.rescue", "android", "com.android.systemui", "com.android.bluetooth", "com.maker.bluetooth.pair", "com.maker.remote", "com.maker.tv.sound",
            "com.maker.audio.effect", "com.maker.tvinput.x", "com.maker.hdmi.y", "com.maker.keyboard", "com.maker.launcher", "com.google.android.tungsten.setupwraith", "com.google.android.leanbacklauncher.recommendations", "com.google.android.marvin.talkback"));
        for (String n : never) {
            t = tv(); t.open.add(n);
            if (!Arrays.asList(TvClean.PICKED).contains(n)) new TvClean(line(t)).clean(false, Arrays.asList(n), Arrays.asList(n), new ArrayList<>());
            new TvClean(line(t)).clean(false, null, Arrays.asList(n), new ArrayList<>());   // the setup and the home's button: nobody picked it
            if (!kills(t).isEmpty()) bad.append(n).append(' ');
        }
        p("never", never.size() > 60 && bad.length() == 0 ? "none closed" : bad);

        // R-1547: the keep list's own apps for watching, listening and files: only when the person picked them, never while they play
        String yt = "com.google.android.youtube.tv", nf = "com.netflix.ninja", pv = "com.amazon.amazonvideo.livingroom", remote = "com.tcl.autopair";
        List<String> with = new ArrayList<>(APPS); with.addAll(Arrays.asList(yt, nf, pv, remote));
        t = tv(); t.open.addAll(Arrays.asList(yt, nf, pv, remote, MUSIC));
        t.media = "      package=" + nf + "\n      state=PlaybackState {state=3, position=0}\n      package=" + MUSIC + "\n      state=PlaybackState {state=3, position=0}\n";
        TvClean.Open o = new TvClean(line(t)).shown(with, new ArrayList<>());
        p("shown", "open=" + o.open + " asked=" + o.asked + " playing=" + o.playing);
        new TvClean(line(t)).clean(true, null, with, new ArrayList<>());
        p("kept_unpicked", kills(t));
        t.log.clear();
        new TvClean(line(t)).clean(false, Arrays.asList(yt, nf, remote), with, new ArrayList<>());
        p("kept_picked", kills(t));
        t = tv(); t.open.add(yt); t.log.clear();
        new TvClean(line(t)).clean(false, Arrays.asList(yt), with, Arrays.asList(yt));
        p("kept_in_use", kills(t));
        bad.setLength(0);
        for (String n : TvClean.PICKED) if (!Arrays.asList(SetupLists.KEEP).contains(n)) bad.append(n).append(' ');
        p("kept_list", TvClean.PICKED.length > 4 && bad.length() == 0 ? "all on the keep list" : bad);

        // R-1548, R-1549: the last time
        List<String> mine = TvCleanLast.read(TvCleanLast.write(Arrays.asList(nf, yt, A, yt, "x; reboot", "")));
        p("last_kept", mine + " " + TvCleanLast.read(null) + TvCleanLast.read(""));
        t = tv(); t.open.addAll(Arrays.asList(yt, nf, MUSIC, C));
        t.media = "      package=" + nf + "\n      state=PlaybackState {state=3, position=0}\n";
        o = new TvClean(line(t)).shown(with, new ArrayList<>());
        p("last_now", TvCleanLast.now(mine, o.open, o.asked));
        r = new TvClean(line(t)).clean(false, mine, with, new ArrayList<>());
        p("last_closes", say(r) + " wanted=" + r.wanted + " kills=" + kills(t));
        t = tv();
        r = new TvClean(line(t)).clean(false, Arrays.asList(yt, C), with, new ArrayList<>());
        p("last_none_open", say(r) + " wanted=" + r.wanted + " kills=" + kills(t) + " " + TvCleanLast.now(Arrays.asList(yt, C), Arrays.asList(A, B), new ArrayList<>()));
        t = tv();
        r = new TvClean(line(t)).clean(false, Arrays.asList(remote, "com.tcl.tv", "sa.urtv.home"), with, new ArrayList<>());
        p("last_never", "wanted=" + r.wanted + " kills=" + kills(t));
        p("way", TvCleanLast.way(null) + " " + TvCleanLast.way("") + " " + TvCleanLast.way("all") + " " + TvCleanLast.way("picks"));
        // R-1681, the owner's word of 29 Dec 2026: «الكل» is really all
        t = tv(); t.open.addAll(Arrays.asList(yt, nf, pv, remote, MUSIC));
        t.media = "      package=" + nf + "\n      state=PlaybackState {state=3, position=0}\n";
        r = new TvClean(line(t)).all(false, with, Arrays.asList(MUSIC));
        p("all", say(r) + " wanted=" + r.wanted + " kills=" + kills(t));
        t = tv();
        for (String n : never) t.open.add(n);
        List<String> icons = new ArrayList<>(never); icons.add(A);
        new TvClean(line(t)).all(true, icons, new ArrayList<>());
        List<String> own = kills(t); own.removeAll(Arrays.asList(TvClean.PICKED));
        p("all_never", own + " trimmed=" + t.log.contains(TvClean.TRIM) + " kept=" + (kills(t).size() - own.size() == TvClean.PICKED.length));

        StringBuilder cuts = new StringBuilder();
        for (int i = 0; i < 9; i++) { t = tv(); t.cutAt = i; r = new TvClean(line(t)).clean(true, null, APPS, new ArrayList<>()); cuts.append(r.trimmed ? 1 : 0).append(r.closed).append(r.end == TvClean.End.DONE ? 'd' : r.end == TvClean.End.CUT ? 'c' : '?').append(r.after < 0 ? "" : "s").append(' '); }
        p("cuts", cuts.toString().trim());
        t = tv(); t.oldAddon = true;
        p("old_addon", say(new TvClean(line(t)).clean(true, null, APPS, new ArrayList<>())));

        // ---- the extra apps: only turned on again
        SetupEngineRun.Mem m = new SetupEngineRun.Mem();
        m.files.put(SetupCommunity.LEDGER, "com.ads.example\ncom.stuck.example\ncom.maker.home\ncom.tcl.tv.tclhome_passive\ncom.came.back\n");
        m.files.put(SetupCommunity.APPLIED, "com.more.example\ncom.ads.example\n");
        m.files.put("home-switch.json", "{\n  \"state\": \"done\",\n  \"stock\": \"com.maker.home/.Main\",\n}\n");
        t = tv();
        for (String s : new String[] {"com.ads.example", "com.stuck.example", "com.maker.home", "com.tcl.tv.tclhome_passive", "com.more.example", "com.other.off"}) { t.installed.add(s); t.off.add(s); }
        t.installed.add("com.came.back");
        t.stuck.add("com.stuck.example");
        TvClean c = new TvClean(line(t));
        TvClean.Extra e = c.extra(m);
        p("extra", "off=" + e.off + " back=" + e.back);
        p("on", c.turnOn(m, Arrays.asList("com.ads.example")) + " ledger=" + names(m, SetupCommunity.LEDGER) + " applied=" + names(m, SetupCommunity.APPLIED));
        p("on_refused", c.turnOn(m, Arrays.asList("com.stuck.example")) + " ledger=" + names(m, SetupCommunity.LEDGER));
        p("on_not_ours", c.turnOn(m, Arrays.asList("com.other.off", "com.maker.home", "com.tcl.tv.tclhome_passive")) + " off=" + t.off.contains("com.other.off") + t.off.contains("com.maker.home") + t.off.contains("com.tcl.tv.tclhome_passive"));
        p("all_on", c.turnOn(m, c.extra(m).off) + " ledger=" + names(m, SetupCommunity.LEDGER) + " applied=" + names(m, SetupCommunity.APPLIED));
        m.files.put(SetupCommunity.LEDGER, "com.stuck.example\n");
        t.cutAt = t.asked + 1;
        String cut;
        try { cut = c.turnOn(m, Arrays.asList("com.stuck.example")).toString(); } catch (IOException x) { cut = "cut"; }
        p("on_cut", cut + " ledger=" + names(m, SetupCommunity.LEDGER));
        SetupEngineRun.Mem none = new SetupEngineRun.Mem();
        t = tv();
        p("extra_none", new TvClean(line(t)).extra(none).off + " asked=" + t.log.size());
        t = tv();
        t.silent = true;
        StringBuilder all = new StringBuilder();
        for (String s : SetupEngineRun.FakeTv.ALL) if (s.contains("uninstall") || s.contains("force-stop") || s.contains("disable") || s.contains("pm clear") || s.contains("pm hide")) all.append(s).append(';');
        p("hurts", all.length() == 0 ? "none" : all);
    }

    static List<String> names(SetupEngineRun.Mem m, String f) { return SetupEngine.ledgerNames(m.get(f)); }
}
