package sa.urtv.screensaver;

import java.nio.charset.StandardCharsets;

/**
 * The moving «طريقة اللعب» on the phones (docs/GAMES-KIT.md; no Android and no S, tests/HowToTest.java): the TV's own server puts a small «!» on the phone page it serves, and the
 * three steps are in a file of their own, `assets/quiz/howto.js`, fetched when the «!» is pressed. The words come from the same rows as the TV's (HowToScript.LINES, the panel's
 * rules). A page that comes from anywhere else (urtv.tv/play, an older version) has no such line in it, so it shows no «!».
 */
final class PhoneHowTo {
    private PhoneHowTo() {}
    static final String PATH = "/howto.js", MARK = "/*UR-HOWTO*/null";
    /**
     * The «!»: at the top end corner while there is time to read (who, join, lobby, paused, a card that waits). When the page goes on, the panel closes by itself: a question or a
     * button to press is never under it. If the file is not there the «!» goes away.
     */
    private static final String BOOT = "<script>(function(){var A=document.getElementById('app'),H=document.documentElement,B=document.createElement('button'),F=0,R=H.dir==='rtl';"
        + "B.type='button';B.id='how';B.textContent='!';B.setAttribute('aria-label',H.lang==='en'?'How to play':'\u0637\u0631\u064a\u0642\u0629 \u0627\u0644\u0644\u0639\u0628');"
        + "B.style.cssText='position:absolute;z-index:3;top:38px;top:calc(38px + env(safe-area-inset-top,0px));'+(R?'left':'right')+':14px;width:48px;height:48px;border-radius:16px;background:#E5DAC6;color:#16140F;font-size:28px;font-weight:700;line-height:44px;padding:0 0 4px;text-align:center';"
        + "function may(){return /^(who|join|lobby|paused|card-wait)$/.test(A.getAttribute('data-s')||'')}"
        + "function see(){var m=may()&&F>=0;B.style.display=m?'':'none';if(!m&&window.urHow)urHow(0)}"
        + "B.onclick=function(){if(window.urHow){urHow(1);return}if(F)return;F=1;fetch('" + PATH + "').then(function(r){if(!r.ok)throw 0;return r.text()}).then(function(t){var s=document.createElement('script');s.textContent=t;document.body.appendChild(s);F=0;if(may())urHow(1)})['catch'](function(){F=-1;see()})};"
        + "document.body.appendChild(B);if(window.MutationObserver)new MutationObserver(see).observe(A,{attributes:true,attributeFilter:['data-s']});see()})()</script>";

    /** the phone page with the «!» in it; `page` as it is when this game has no moving steps for the phones */
    static byte[] mark(byte[] page, String id) {
        if (page == null || HowToScript.lines(id, HowToScript.PHONES) == null) return page;
        String p = new String(page, StandardCharsets.UTF_8); int at = p.lastIndexOf("</body>"); if (at < 0) return page;
        return (p.substring(0, at) + BOOT + p.substring(at)).getBytes(StandardCharsets.UTF_8);
    }
    interface Words { String in(String ar); }
    /** what `howto.js` shows, in one language: the lines, the words of its pictures, the whole rules */
    static String words(String id, GameHowTo.Content c, Words w) {
        String[] l = HowToScript.lines(id, HowToScript.PHONES); if (l == null) return "null";
        StringBuilder b = new StringBuilder("{\"l\":"); list(b, w, l); b.append(",\"w\":"); list(b, w, "quiz".equals(id) ? QUIZ : HIVE); b.append(",\"n\":"); list(b, w, PANEL); b.append(",\"r\":[");
        if (c != null) {
            String[] text = {c.goal, null, c.phones, c.scoring, c.end}; boolean first = true;
            for (int i = 0; i < text.length; i++) {
                if (i != 1 && text[i].isEmpty()) continue;
                b.append(first ? "[" : ",["); first = false; b.append(QuizRoom.esc(w.in(BLOCKS[i]))).append(','); list(b, w, i == 1 ? c.steps.toArray(new String[0]) : new String[] {text[i]}); b.append(']');
            }
        }
        return b.append("]}").toString();
    }
    private static void list(StringBuilder b, Words w, String... v) { b.append('['); for (int i = 0; i < v.length; i++) b.append(i > 0 ? "," : "").append(QuizRoom.esc(w.in(v[i]))); b.append(']'); }
    /** the letters of the little hive, the one that is asked for in the middle */
    private static final String AR = "سبعمدكفحرخطلنقهوجشزيغصتضذ", EN = "SBAMDKFHRCTLPQGWJIZYEONUV";
    /** the panel's own words, marked in Words.java like the others */
    static final String[] PANEL = {"طريقة اللعب", "كل القواعد", "إغلاق", "الخطوة السابقة", "الخطوة التالية", "رجوع"}, BLOCKS = {"هدف اللعبة", "كيف تلعب", "بالجوالات", "النقاط", "النهاية"};
    static final String[] QUIZ = {"وش عاصمة السعودية؟", "جدة", "الرياض", "الدمام", "أبها", "صح", "سارة", "فهد", "نورة"}, HIVE = {"شجرة يطلع منها التمر", "نخلة", "أنا!", "أنت الأول", "جاوب بصوت عالي", "فزتوا!"};

    /** the file with its words in it, or null */
    static byte[] file(byte[] js, String id, String ar, String en) {
        if (js == null || HowToScript.lines(id, HowToScript.PHONES) == null) return null;
        String p = new String(js, StandardCharsets.UTF_8); int at = p.indexOf(MARK); if (at < 0) return null;
        return (p.substring(0, at) + "{\"id\":" + QuizRoom.esc(id) + ",\"a\":[\"" + AR + "\",\"" + EN + "\"],\"ar\":" + ar + ",\"en\":" + en + "}" + p.substring(at + MARK.length())).getBytes(StandardCharsets.UTF_8);
    }
}
