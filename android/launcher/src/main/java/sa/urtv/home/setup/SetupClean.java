package sa.urtv.home.setup;

/**
 * 4.6: the setup's own box «نظّف تلفزيونك مرة وحدة» (empty until the person ticks it): the temporary files and the open apps, once, after everything else and only when the remote has
 * passed. It is an extra: whatever happens here, the step it stands behind keeps its own result, so a cleaning that did not work is never a setup that did not work.
 */
final class SetupClean {
    private SetupClean() { }

    static final String DONE = "نظّفنا التلفزيون: مسحنا الملفات المؤقتة وسكّرنا التطبيقات المفتوحة.", FILES = "مسحنا الملفات المؤقتة.",
        APPS = "سكّرنا التطبيقات المفتوحة، والملفات المؤقتة ما انمسحت.",
        LATER = "ما نظّفنا التلفزيون الحين. تقدر تنظّفه متى ما بغيت من الإعدادات.";

    static SetupEngine.Result then(SetupRunner.Context c, SetupEngine.Result r) {
        if (!c.options.clean) return r;
        if (!c.engine.trust().mayTake()) { c.out.line(LATER); return r; }
        if (!c.runner.cleanUsed(c)) { c.out.line(LATER); return r; }   // R-1743
        TvClean.Result t = new TvClean(c.shell).clean(true, null, c.host.cleanable(), c.host.leaveOpen());   // a line that breaks is an end of it, not an exception
        c.out.line(t.trimmed ? t.closed > 0 ? DONE : FILES : t.closed > 0 ? APPS : LATER);
        return r;
    }
}
