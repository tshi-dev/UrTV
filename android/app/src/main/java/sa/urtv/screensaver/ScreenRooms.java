package sa.urtv.screensaver;

import java.util.ArrayList;
import java.util.List;

/**
 * 4.4 «شاشتك» (the owner approved its three pictures, 27 Dec 2026): one place for the look of the home and of the screensaver, a door each. This says which rows of
 * the settings are in which room and how the remote's keys go; ScreenPage draws it. Six to eight rows a room: a row's choices are pictures under the large screen (its
 * {@link Row#main} row's own choices, or {@link Row#tiles}, each a row of the settings that opens as it always did), and the rare rows are behind «خيارات أكثر», last in the
 * same strip ({@link Row#more}). Nothing here has a value or a name of its own: a row is known by its FocusKey, its value and what it does are SettingsActivity's, so one
 * that serves both screens stands in both rooms and is still stored once. Plain Java: tests/ScreenRoomsRun.java walks it.
 */
final class ScreenRooms {
    private ScreenRooms() { }

    static final String HOME = "home", SAVER = "saver";

    static final class Row {
        /** its room, its key in the room, its name; {@code main}: the settings' row whose value it says and whose choices are its pictures ("" for none) */
        final String room, id, name, main;
        /** the settings' rows that are pictures of their own here, and the rare ones */
        final String[] tiles, more;
        Row(String room, String id, String name, String main, String[] tiles, String... more) { this.room = room; this.id = id; this.name = name; this.main = main; this.tiles = tiles; this.more = more; }
    }

    private static final String[] NONE = {};

    static final Row[] ROWS = {
        new Row(HOME, "look", "الشكل", "أشكال جاهزة", new String[] {"أجزاء UrTV"},
            "رتّب الشاشة بنفسك", "التخطيط", "ترتيب الشاشة", "تخصيص", "شكل رَحب", "المظهر على الرئيسية", "لوحة المظهر على الرئيسية",   // 4.5: one row (SettingsHub.GROUPS), the others on its page
            "رجّع الشكل السابق", "رجّع بطاقاتك", "ابدأ من جديد", "شكل شاشة الإعدادات", "زر رجّع الشكل السابق", "تبديل الشكل بدون وميض"),
        new Row(HOME, "bg", "الخلفية", "الخلفية", new String[] {"صوري", "أضف صوري من الجوال", "حزم الآفاق"},
            "بقاء كل أفق", "الأفق يتبع الوقت", "الأفق يتبع الطقس", "صور شاشة التوقف", "أضف من فلاشة أو التنزيلات", "احذف صورة", "صور ليلية"),
        new Row(HOME, "clock", "الساعة", "الساعة", new String[] {"شكل الساعة"}, "إظهار الثواني", "نص أوضح"),
        new Row(HOME, "cards", "البطاقات", "", new String[] {"البطاقة الأولى", "البطاقة الثانية", "البطاقة الثالثة", "بطاقاتك", "شكل البطاقة", "حجم البطاقات"},
            "زوايا البطاقات", "كمّل المشاهدة", "سرعة ألبوم صوري", "شكل صورة ألبوم صوري", "حجم ألبوم صوري", "عنوان ألبوم صوري", "تاريخ الصورة في ألبوم صوري"),
        new Row(HOME, "glass", "زجاج البطاقات", "زجاج البطاقات", NONE),   // R-1420
        new Row(HOME, "room", "شكل الشاشة", "شكل الشاشة", NONE),   // R-1561: in «رَحب» only, in the glass row's place: its five choices, the glass one of them
        new Row(HOME, "apps", "التطبيقات", "شكل التطبيقات", new String[] {"ألوان الأيقونات", "حجم الشريط الزجاجي", "تطبيقات في الشريط"},
            "محاذاة التطبيقات", "صفوف الشريط الزجاجي", "توهّج لون التطبيق", "صفوف تحت المفضلة"),
        new Row(HOME, "colors", "الألوان", "الألوان والإضاءة", new String[] {"الألوان والإضاءة"}, "صفحات الأسهم والمباريات داكنة"),
        new Row(HOME, "sit", "مكان جلوسك", "مكان جلوسك", NONE),

        new Row(SAVER, "design", "التصميم", "تصميم شاشة التوقف", NONE, "معاينة الشاشة", "مكان الطقس"),
        new Row(SAVER, "photos", "الصور", "", new String[] {"صور شاشة التوقف", "صوري", "أضف صوري من الجوال", "اعرض صورك على التلفزيون", "تبديل الصورة كل", "احذف صورة"},
            "أضف من فلاشة أو التنزيلات", "مكان الصورة", "صور ليلية", "تعتيم الليل", "سرعة ألبوم صوري", "شكل صورة ألبوم صوري", "حجم ألبوم صوري", "عنوان ألبوم صوري", "تاريخ الصورة في ألبوم صوري"),
        new Row(SAVER, "clock", "الساعة", "حجم الساعة", new String[] {"شكل الساعة"}, "إظهار الثواني", "شريط السنة تحت الساعة"),
        new Row(SAVER, "ayah", "الآية والحديث", "إظهار الآية والحديث", new String[] {"الآية والحديث"}, "تبديل الآية والحديث"),
        new Row(SAVER, "around", "حول الساعة", "", new String[] {"المحتوى", "بطاقة ثانية", "الشريط في الوسط", "الخانة اليسرى"},
            "مكان الشريط", "العدّ التنازلي", "المناسبة القادمة", "المناسبات الوطنية", "شكل البطاقة"),
        new Row(SAVER, "start", "متى تبدأ", "بدء شاشة التوقف بعد", NONE, "إذن شاشة التوقف", "حركة فتح شاشة التوقف", "الرجوع يفتح شاشة التوقف", "رجوع مرتين يفتح شاشة التوقف"),
    };

    static List<Row> of(String room) {
        List<Row> out = new ArrayList<>();
        for (Row r : ROWS) if (r.room.equals(room)) out.add(r);
        return out;
    }

    /** where a row of the settings is found here: its row, and whether it is behind «خيارات أكثر» */
    static final class Spot {
        final Row row; final boolean more; final int tile;
        Spot(Row row, boolean more, int tile) { this.row = row; this.more = more; this.tile = tile; }
    }

    /** The place of a settings' row by its key, in {@code room} first when it is in both; null for a row that is not of the two screens. */
    static Spot find(String key, String room) {
        for (int pass = 0; pass < 2; pass++) for (Row r : ROWS) {
            if (r.room.equals(room) != (pass == 0)) continue;
            if (r.main.equals(key)) return new Spot(r, false, -1);
            for (int i = 0; i < r.tiles.length; i++) if (r.tiles[i].equals(key)) return new Spot(r, false, i);
            for (String m : r.more) if (m.equals(key)) return new Spot(r, true, -1);
        }
        return null;
    }

    /** Whether the TV has a row now (an interface of our own: Android 5 and 6 have no ready one) */
    interface Has { boolean has(String key); }

    /**
     * The rare rows of a room's row as they stand now: with {@code group} null its own list, where the rows of one job are one row (SettingsHub.GROUPS), else the rows of that group.
     * {@code has}: whether the TV has a row now; a group none of whose rows is here is not shown.
     */
    static List<String> rare(Row r, String group, Has has) {
        List<String> out = new ArrayList<>();
        for (String m : r.more) {
            if (!has.has(m) || !java.util.Objects.equals(group, SettingsHub.groupOf(m))) continue;
            if (!SettingsHub.isGroup(m) || !rare(r, m, has).isEmpty()) out.add(m);
        }
        return out;
    }

    // ---- the keys. Every arrow has an answer here and the page never asks Android where to go: a key at an edge stays, so the focus is never lost and never stuck

    /** where the focus is: on the two doors, on a room's rows, on the pictures under its screen, on the rare rows */
    static final int DOORS = 0, LIST = 1, STRIP = 2, MORE = 3, OUT = 4;
    /** TOWARD: the arrow from the rows to the screen (left in Arabic); AWAY: the other one */
    static final int UP = 0, DOWN = 1, TOWARD = 2, AWAY = 3, OK = 4, BACK = 5;

    /**
     * The next place: {mode, index, 1 when OK does what the place is for}. {@code at} is the place now; {@code doors}, {@code rows}, {@code tiles}, {@code more} how many there are of each
     * ({@code tiles} counts «خيارات أكثر»); {@code row} the room's row in hand and {@code now} its choice that is set (the strip is entered there).
     */
    static int[] next(int mode, int at, int key, int doors, int rows, int tiles, int more, int row, int now) {
        switch (mode) {
            case DOORS:
                if (key == TOWARD && at + 1 < doors) return to(DOORS, at + 1);
                if (key == AWAY && at > 0) return to(DOORS, at - 1);
                return key == OK ? act(LIST, 0) : key == BACK ? to(OUT, 0) : to(DOORS, at);
            case LIST:
                if (key == UP) return to(LIST, Math.max(0, at - 1));
                if (key == DOWN) return to(LIST, Math.min(rows - 1, at + 1));
                if (key == TOWARD || key == OK) return tiles > 0 ? to(STRIP, Math.max(0, Math.min(tiles - 1, now))) : to(LIST, at);
                return key == BACK ? to(DOORS, 0) : to(LIST, at);
            case STRIP:
                if (key == TOWARD) return to(STRIP, Math.min(tiles - 1, at + 1));
                if (key == AWAY && at > 0) return to(STRIP, at - 1);
                if (key == AWAY || key == UP || key == BACK) return to(LIST, row);
                return key == OK ? act(STRIP, at) : to(STRIP, at);
            case MORE:
                if (key == UP) return to(MORE, Math.max(0, at - 1));
                if (key == DOWN) return to(MORE, Math.min(more - 1, at + 1));
                if (key == BACK) return tiles > 0 ? to(STRIP, tiles - 1) : to(LIST, row);
                return key == OK ? act(MORE, at) : to(MORE, at);
            default: return to(mode, at);
        }
    }

    private static int[] to(int mode, int at) { return new int[] {mode, at, 0}; }
    private static int[] act(int mode, int at) { return new int[] {mode, at, 1}; }
}
