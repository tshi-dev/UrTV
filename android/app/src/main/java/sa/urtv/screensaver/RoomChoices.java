package sa.urtv.screensaver;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 4.4 «شاشتك»: the pictures of a room's row (ScreenRooms): what each is called, the one plain line of what it does, whether it is the one that is on, its picture, and what OK does. A choice is kept
 * through the same Prefs call its row in the settings makes, so there is one value and one way to set it.
 */
final class RoomChoices {
    private RoomChoices() { }

    static final class Choice {
        final String name, line;
        boolean now;
        Runnable pick;               // OK: null when it opens a row of the settings
        String opens;                // that row's key
        String pic;                  // a picture of ours (assets), or
        ScreenSketch.Spec sketch;    // a drawn home, or
        String word;                 // a large word, or
        int icon;                    // an icon over the picture
        String seat;                 // «مكان جلوسك»: its line is written in the very letters it gives, to be read from the seat
        String page;                 // the screensaver's page with this in its address
        Choice(String name, String line) { this.name = name; this.line = line; }
        Choice now(boolean v) { now = v; return this; }
        Choice pick(Runnable r) { pick = r; return this; }
        Choice opens(String key) { opens = key; return this; }
        Choice pic(String v) { pic = v; return this; }
        Choice sketch(ScreenSketch.Spec v) { sketch = v; return this; }
        Choice word(String v) { word = v; return this; }
        Choice icon(int v) { icon = v; return this; }
        Choice seat(String v) { seat = v; return this; }
        Choice page(String v) { page = v; return this; }
    }

    static final String MORE = "خيارات أكثر", MORE_LINE = "باقي الخيارات اللي ما تحتاجها كل يوم";
    static final String[][] DESIGN_LINES = {
        {"clean", "الصورة أول، والوقت فوقها، والباقي صغير تحت"}, {"info", "كل شي قدامك: الصلاة والطقس والأسواق وبطاقتك"}, {"big", "الساعة تملأ الشاشة، والتاريخ تحتها"},
        {"frame", "صورتك في برواز على الجدار، والوقت جنبها"}, {"dayline", "صلوات يومك على خط، والشمس وين وصلت"}};
    private static final String[] BG_NAMES = {"الصور", "الآفاق"}, BG_LINES = {"صورك وصورنا ورا الرئيسية، وتتبدل لحالها", "مناظر كبيرة ورا الرئيسية، وتتبدل لحالها"};
    private static final String[] CLOCK_LINES = {"ساعة واضحة فوق الصورة", "ساعة كبيرة من زجاج، ورا المنظر"};
    private static final String[] APPS_LINES = {"كل تطبيق بصورته العريضة", "أيقونات مربعة، وتطبيقات أكثر في الصف", "مربعات، كل تطبيق بلونه", "التطبيقات على شريط عريض من زجاج"};
    private static final String[] LIGHT_LINES = {"داكن دائمًا، وأريح للعين في الليل", "فاتح دائمًا", "فاتح في النهار، وداكن بعد المغرب"};
    private static final String[] SIZE_LINES = {"الساعة أكبر شي على الشاشة", "ساعة أصغر، ومكان أوسع للبطاقة", "ساعة صغيرة، ومكان لبطاقتين جنبها"};

    /** the line of a row whose pictures open rows of the settings */
    static String about(String id) {
        return "cards".equals(id) ? "اختر وش يظهر في كل مكان على الرئيسية" : "photos".equals(id) ? "اختر الصور اللي تمر ورا الساعة" : "وش يظهر جنب الساعة وتحتها";
    }

    static List<Choice> of(SettingsActivity a, Prefs p, ScreenPage.Host h, ScreenRooms.Row row) {
        List<Choice> out = new ArrayList<>();
        switch (row.room + "/" + row.id) {
            case "home/look":
                for (int i = 0; i < Prefs.PRESETS.length; i++) {
                    final String key = Prefs.PRESETS[i];
                    out.add(new Choice(Prefs.PRESET_NAMES[i], p.presetAbout(key)).now(key.equals(p.preset())).pic("presets/" + key + ".jpg").pick(() -> a.pickLook(key)));
                }
                // R-1922: the page with the person's own earlier looks (LooksPage) had no way to it from here; no earlier look yet, no place for it
                if (!LookKeep.shown(p, System.currentTimeMillis()).isEmpty()) out.add(new Choice("شكلك السابق", "يرجع مثل ما كان، وشكلك الحين ينحفظ").icon(R.drawable.ic_sync).pick(a::looks));
                break;
            case "home/bg": part(out, a, p, "bg", Prefs.HOME_BGS, BG_NAMES, BG_LINES, p.homeBg()); break;
            case "home/room":
                for (int i = 0; i < OneLook.ROWS.length; i++) {
                    final String key = OneLook.ROWS[i];
                    out.add(new Choice(OneLook.NAMES[i], a.roomLine(i)).word(SettingsActivity.conv(p.roomSaid(key))).pick(() -> { p.setRoom(key, OneLook.after(OneLook.number(key), p.roomSeen(key))); a.redraw(); }));
                }
                out.add(new Choice("رجّع الأصل", "كل الخيارات مثل ما جا الشكل").icon(R.drawable.ic_sync).pick(() -> { p.setRoom(OneLook.RESET, ""); a.redraw(); }));
                break;
            case "home/clock": if (OneLook.KEY.equals(p.homeLayout())) own(out, a, p, "clock"); else part(out, a, p, "clock", Prefs.HOME_CLOCKS, Prefs.HOME_CLOCK_NAMES, CLOCK_LINES, p.homeClock()); break;
            case "home/apps": if (OneLook.KEY.equals(p.homeLayout())) own(out, a, p, "icons"); else part(out, a, p, "apps", Prefs.HOME_APPS, Prefs.HOME_APPS_NAMES, APPS_LINES, Prefs.appsWay(p.appsStyle())); break;
            case "home/colors":
                for (int i = 0; i < Prefs.APPEARANCES.length; i++) {
                    final String v = Prefs.APPEARANCES[i];
                    ScreenSketch.Spec s = spec(a, p);
                    s.light = v;
                    out.add(new Choice(Prefs.appearanceLabel(v).split("، ")[0], LIGHT_LINES[i]).now(v.equals(p.appearance())).sketch(s).pick(() -> { p.setAppearance(v); a.lookSeen(); }));
                }
                break;
            case "home/glass":
                for (int i = 0; i < Prefs.CARD_GLASS.length; i++) {
                    final String v = Prefs.CARD_GLASS[i];
                    ScreenSketch.Spec s = spec(a, p);
                    s.glass = i;
                    if (s.cards.length == 0) s.cards = new String[] {SettingsActivity.conv(Prefs.panelName("prayers")), SettingsActivity.conv(Prefs.panelName("hourly"))};   // a home with no cards now still shows what the glass is
                    out.add(new Choice(Prefs.CARD_GLASS_NAMES[i], (Prefs.lowRam(a) ? Prefs.CARD_GLASS_WEAK : Prefs.CARD_GLASS_LINES)[i]).now(v.equals(p.cardGlass())).sketch(s).pick(() -> { p.setCardGlass(v); a.redraw(); }));
                }
                break;
            case "home/sit":
                for (int i = 0; i < Prefs.SITS.length; i++) {
                    final String v = Prefs.SITS[i];
                    ScreenSketch.Spec s = spec(a, p);
                    s.sit = v;
                    out.add(new Choice(Prefs.SIT_NAMES[i], Prefs.SIT_LINES[i]).now(v.equals(p.sit())).sketch(s).seat(v).pick(() -> { p.setSit(v); a.redraw(); }));
                }
                break;
            case "saver/design":
                for (String[] d : DESIGN_LINES)
                    out.add(new Choice(Prefs.labelOf(Prefs.SAVER_DESIGNS, d[0]), d[1]).now(d[0].equals(p.design())).pic("savers/" + d[0] + ".jpg").page("design=" + d[0]).pick(() -> { p.setDesign(d[0]); a.redraw(); }));
                break;
            case "saver/clock":
                for (int i = 0; i < Prefs.CLOCK_SIZES.length; i++) {
                    final String v = Prefs.CLOCK_SIZES[i][0];
                    out.add(new Choice(Prefs.CLOCK_SIZES[i][1], "info".equals(p.design()) ? SIZE_LINES[i] : "حجم الساعة لتصميم معلومات، وباقي التصاميم لها حجمها").now(v.equals(p.clockSize()))
                        .pic("savers/" + ("large".equals(v) ? "info" : v) + ".jpg").page("design=info&clocksize=" + v).pick(() -> { p.setClockSize(v); a.redraw(); }));
                }
                break;
            case "saver/ayah":
                out.add(new Choice("تظهر", "آية أو حديث مع الساعة، في كل تصميم").now(p.saverAyah()).pic("savers/clean.jpg").page("ayah=1").pick(() -> { p.setSaverAyah(true); a.redraw(); }));
                out.add(new Choice("مخفية", "الصورة والوقت بس، بدون آية ولا حديث").now(!p.saverAyah()).pic("savers/noayah.jpg").page("ayah=0").pick(() -> { p.setSaverAyah(false); a.redraw(); }));
                break;
            case "saver/start":
                boolean gtv = Prefs.googleTv(a);
                long idle = Prefs.idleMs(a);
                for (String m : Prefs.idleMinutes(a)) {
                    if (IdleFloor.unavailable(m, gtv)) continue;   // R-1220: a time this TV does not keep is not shown (five of them beside «the least is 6» asked for a press that did nothing)
                    out.add(new Choice(SettingsActivity.minutesLabel(Integer.parseInt(m)), "تبدأ لحالها إذا تركت التلفزيون هالمدة").now(Long.parseLong(m) * 60000 == idle).word(m)
                        .pick(() -> a.setIdle(m)));
                }
                break;
            default:
        }
        for (int i = 0; i < row.tiles.length; i++) {
            String key = row.tiles[i];
            if (!h.has(key)) continue;   // a part that is off, or a row this TV does not have now
            Choice c = new Choice(key, h.value(key)).opens(key);
            boolean photo = "photos".equals(row.id), around = "around".equals(row.id);
            if ("cards".equals(row.id) && i < 4) {
                ScreenSketch.Spec s = spec(a, p);
                if (s.cards.length <= i && i < Prefs.HOME_CARDS) s.cards = Arrays.copyOf(s.cards, i + 1);
                for (int k = 0; k < s.cards.length; k++) if (s.cards[k] == null) s.cards[k] = SettingsActivity.conv("بدون");
                s.lit = i < Prefs.HOME_CARDS ? i : -1;
                c.sketch(s);
            } else {   // what is set in it now, in a word; where that says nothing in a word, its sign
                if (photo || around) c.pic(photo ? PHOTO_PICS[i] : "savers/info.jpg");
                String now = ScreenPage.brief(h.value(key));
                if (now.isEmpty() || now.length() > 14 || key.startsWith("أضف") || key.startsWith("احذف")) c.icon(photo ? PHOTO_ICONS[i] : around ? AROUND_ICONS[i] : icon(key)); else c.word(now);
            }
            out.add(c);
        }
        boolean more = false;
        for (String k : row.more) more |= h.has(k);
        if (more) out.add(new Choice(MORE, MORE_LINE).opens(MORE).icon(R.drawable.ic_more));
        return out;
    }

    private static int icon(String key) {
        switch (key) {
            case "أضف صوري من الجوال": return R.drawable.ic_phone;
            case "صوري": case "حزم الآفاق": return R.drawable.ic_star;
            case "شكل الساعة": return R.drawable.ic_clock;
            case "الآية والحديث": return R.drawable.ic_info;
            default: return R.drawable.ic_category;
        }
    }

    private static final String[] PHOTO_PICS = {"backgrounds/9hWJs7iblh8.jpg", "backgrounds/XDtzu1D2P8c.jpg", "backgrounds/t3dlLOhdEzs.jpg", "backgrounds/XDtzu1D2P8c.jpg", "backgrounds/LAj90eAXOZA.jpg", "backgrounds/9hWJs7iblh8.jpg"};
    private static final int[] PHOTO_ICONS = {R.drawable.ic_eye, R.drawable.ic_star, R.drawable.ic_phone, R.drawable.ic_play, R.drawable.ic_sync, R.drawable.ic_trash};
    private static final int[] AROUND_ICONS = {R.drawable.ic_category, R.drawable.ic_info, R.drawable.ic_clock, R.drawable.ic_place};

    /** a row of «شكل الشاشة» in the place of a part that is another thing in «رَحب»: its clock, its icons */
    private static void own(List<Choice> out, SettingsActivity a, Prefs p, String row) {
        int r = OneLook.number(row);
        for (int i = 0; i < OneLook.VALUES[r].length; i++) {
            final String v = OneLook.VALUES[r][i];
            ScreenSketch.Spec s = spec(a, p);
            if ("clock".equals(row)) s.natural = "natural".equals(v); else s.wide = "wide".equals(v);
            out.add(new Choice(OneLook.SAID[r][i], OneLook.LINES[r][i]).now(v.equals(p.room(row))).sketch(s).pick(() -> { p.setRoom(row, v); a.redraw(); }));
        }
    }

    /** a part of the look (Prefs.setLookPart) */
    private static void part(List<Choice> out, SettingsActivity a, Prefs p, String field, String[] values, String[] names, String[] lines, String now) {
        for (int i = 0; i < values.length; i++) {
            final String v = values[i];
            ScreenSketch.Spec s = spec(a, p);
            if ("bg".equals(field)) s.bg = v; else if ("clock".equals(field)) { s.clock = v; s.layout = "classic"; } else { s.apps = v; s.layout = "classic"; }
            out.add(new Choice(names[i], lines[i]).now(v.equals(now)).sketch(s).pick(() -> { p.setLookPart(field, v); a.redraw(); }));
        }
    }

    /** the home as it is set now */
    static ScreenSketch.Spec spec(SettingsActivity a, Prefs p) {
        ScreenSketch.Spec s = new ScreenSketch.Spec();
        s.layout = p.homeLayout(); s.bg = p.homeBg(); s.clock = p.homeClock(); s.apps = Prefs.appsWay(p.appsStyle()); s.light = p.appearance();
        List<String> cards = new ArrayList<>();
        for (int i = 0; i < Prefs.HOME_CARDS; i++) { String v = p.homePanelAt(i); if (!"none".equals(v)) cards.add(SettingsActivity.conv(Prefs.panelName(v))); }
        if (OneLook.KEY.equals(s.layout)) {
            s.natural = "natural".equals(p.room("clock")); s.wide = "wide".equals(p.room("icons")); s.fit = "fit".equals(p.roomSeen("bar"));
            if ("hidden".equals(p.room("cards"))) cards.clear();
        }
        s.cards = cards.toArray(new String[0]);
        s.glass = GlassStyle.cardGlass(p.cardGlass());
        if (s.glass < 0 && "football".equals(s.layout)) s.glass = LiquidGlass.CLEAR;
        s.sit = p.sit(); s.calm = p.iconsCalm();
        s.time = SettingsActivity.conv("11:15");
        return s;
    }
}
