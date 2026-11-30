package sa.urtv.screensaver;

/**
 * 4.4 review F141 (the owner, 1 Dec 2026): a TV with a slow processor (CpuClass.weak: 4 cores or fewer, 1.4 GHz or less) is never put in «الوضع الخفيف»
 * by itself. It is SUGGESTED once, when the settings open: «شغّله» turns it on (the row «الوضع الخفيف» says so), «مو الحين» leaves it as it was, and
 * neither is asked again. Not for a TV whose memory already makes it light, nor for a person who chose the row («مفعّل» or «مطفأ»). The rule has no Android in it.
 */
final class LiteSuggest {
    private LiteSuggest() { }

    static final String TITLE = "اقتراح: الوضع الخفيف";
    static final String WHY = "هذا التلفزيون بطيء شوي. «الوضع الخفيف» يخفف الحركات والصور حتى يمشي أسرع. تبي نشغّله؟";
    static final String WHY_SIGNS = "لاحظنا إن التلفزيون يعلّق. «الوضع الخفيف» يخفف الحركات والصور حتى يمشي أسرع. تبي نشغّله؟";
    static final String YES = "شغّله";

    /** the rule: the row is on «تلقائي», not asked before, the memory does not already make the TV light, and the processor is the weak class */
    static boolean suggest(String lite, boolean asked, boolean lightByMemory, boolean weakCpu) {
        return "auto".equals(lite) && !asked && !lightByMemory && weakCpu;
    }
}
