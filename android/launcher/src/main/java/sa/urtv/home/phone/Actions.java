package sa.urtv.home.phone;

import java.util.List;
import java.util.Map;

/**
 * What the phone may do on the TV, implemented by PhoneActions (Android) and by a stand-in in the tests. Everything arrives already checked
 * by Schema. A method answers with a Result: ok with a short word the page explains, or a fixed failure code; never text from the request.
 */
public interface Actions {
    final class Result {
        public final boolean ok;
        public final String code;
        private Result(boolean ok, String code) { this.ok = ok; this.code = code; }
        public static Result ok(String code) { return new Result(true, code); }
        public static Result fail(String code) { return new Result(false, code); }
    }

    /** A remote key (Schema.KEYS). */
    Result key(String key);

    /**
     * Typed text. On our own screens: "typed" (into a field), "task" (added to «المهام»), "copied" (no field was open: put on the TV's clipboard).
     * With another app in front (the accessibility service types into its field, mode "append" or "replace", and search presses the keyboard's
     * action): "typed_other", "typed_other_nosearch", "copied" (the app has no text field), or a failure: service_off, locked, password_field, failed.
     */
    Result text(String text, String mode, boolean search);

    /** The text as a new task with a reminder at `due` (epoch ms, > 0): «task», or a failure. An implementation that knows no reminders refuses. */
    default Result text(String text, String mode, boolean search, long due) { return text(text, mode, search); }

    /** What the page shows: settings and player state. Nothing secret. */
    Map<String, Object> state();

    /** The settings of Schema "set", through the same code as the TV's own settings. */
    Result set(Map<String, Object> values);

    /** The Quran player: Schema "quran". */
    Result quran(Map<String, Object> values);

    /** Built-in city names that match the words, at most twenty. */
    List<String> cities(String query);

    /** The favourites in the TV's order and the pills: {"apps": [{pkg, name, locked}], "tools": [{id, name, locked}]}. */
    Map<String, Object> apps();

    /** A favourite's icon as a PNG, or null for anything that is not one of them. */
    byte[] icon(String pkg);

    /** The glass look's small blurred backdrop of the home's photo (a PNG, 240x135), or null while there is none. */
    byte[] backdrop();

    /** Opens an app or a pill with the home screen's own parental check: ok with "opened" or "pin_on_tv" (the TV asks for the PIN), else a fixed failure. */
    Result launch(String target);

    /** «أوقف الأذان الآن»: ok with "done" (it was playing) or "nothing". */
    Result adhanStop();

    /** One of Schema.DO_OPS: "screensaver" (the home's «شاشة التوقف» pill, locked as it is) or "sleep_cancel". */
    Result doOp(String op);

    /** The family lock, read only: pin_set, kids, locked. Never the PIN. */
    Map<String, Object> family();

    /** «تحديث تلفزيونك»: op check or install; a map with a status word the page explains. */
    Map<String, Object> update(String op);

    /**
     * «محفظتي» for the phone's portfolio page (sa.urtv.home.PortfolioPhone.read): the holdings, the names and codes the search offers; null
     * when the TV is not editing them (the tab open on the TV, or «أسهل من الجوال», within its window), and the API then refuses.
     */
    default Map<String, Object> portfolio() { return null; }

    /** One holding's buys ("qty:price" each; none removes it), only while the TV is editing: ok "saved", else a fixed failure. */
    default Result portfolioSave(String code, List<String> buys) { return Result.fail("portfolio_closed"); }

    /** 4.3 #53: a short message from the phone, shown on the TV for 20 s (PhoneMessage). */
    default Result message(String text) { return Result.fail("message_off"); }

    /** 4.3 «ارسم»: a checked batch of strokes over the TV's screen (PhoneDraw), or clear = «امسح». */
    default Result draw(java.util.List<?> strokes, boolean clear) { return Result.fail("message_off"); }

    /** 4.3: one photo for «صوري», a JPEG the phone re-encoded (no camera or location data); the screensaver keeps it (Own). */
    default Result photoAdd(byte[] jpeg) { return Result.fail("failed"); }
    /** 4.4: and the day it was taken (2026-12-24, "" when the phone did not know it), for the album */
    default Result photoAdd(byte[] jpeg, String taken) { return photoAdd(jpeg); }
    /** 4.4 «صوري»: {"ids":["1:…","2:…"], "count":2, "max":50}; empty when the screensaver app does not answer */
    default Map<String, Object> photos() { return new java.util.LinkedHashMap<>(); }
    /** 4.4: a small JPEG of the picked photo, null when it names none */
    default byte[] photoThumb(String id) { return null; }
    /** 4.4: delete the picked photo; ok "photo_deleted", or fail "photo_moved" (it moved or went meanwhile) */
    default Result photoDelete(String id) { return Result.fail("failed"); }

    /** 4.4: the mask of the photo just added (white: in front of the glass clock, black: the sky); the screensaver checks and keeps it beside that photo. */
    default Result photoMask(byte[] png) { return Result.fail("failed"); }
    /** 4.4 «صوتياتي»: the list and the caps */
    default Map<String, Object> audio() { return new java.util.LinkedHashMap<>(); }
    /** one piece of a sound file: ok "more" or "done", else a refusal code */
    default Result audioPiece(long offset, long total, String name, byte[] data) { return Result.fail("failed"); }
    /** use a file (as own, own_fajr, dua, none), or delete it */
    default Result audioOp(String op, Long id, String as) { return Result.fail("failed"); }

    /** 4.4 beta 3, wireless debugging: the six digits from the phone page (only while the TV's factory page armed it): "pairing", else "not_armed", "busy", "bad_code" or "no_addon". */
    default Result adbPair(String code) { return Result.fail("not_armed"); }
    /** 4.5 «وضع الضيوف»: {"on": …, "wifi": …}: is it on, and is there a Wi-Fi for the guests; never its name or password */
    default Map<String, Object> guests() { return new java.util.LinkedHashMap<>(); }
    /** the guests' Wi-Fi typed on the phone, kept on the TV: ok "saved", else a fixed word for what is wrong; null name: forget it (ok "cleared") */
    default Result guestsWifi(String name, String password, boolean open, boolean hidden) { return Result.fail("failed"); }
    /** 4.5 «وقت المشاهدة»: how the time stands: left (seconds), ends (the TV's clock), kids, over, pin (there is a family PIN), off (the TV can be turned off), day (minutes left of the children's day, -1 without one), begin (it waits for a parent) */
    default Map<String, Object> watch() { return new java.util.LinkedHashMap<>(); }
    /** its choices (Schema "watch"): op start, until, day, more or stop; ok, or a fixed word its page explains */
    default Result watchOp(Map<String, Object> v) { return Result.fail("failed"); }
    /** 4.5 «ختمة البيت»: what there is now ({@code v} null), or a press on it and what is there after it (KhatmaPhone); {"error": …} when it cannot be had */
    default Map<String, Object> khatma(Map<String, Object> v) { Map<String, Object> m = new java.util.LinkedHashMap<>(); m.put("error", "old"); return m; }
    /**
     * 4.4 «اعرضها على التلفزيون»: photo {@code n} (from 0) of {@code total} for the screen, shown and not kept (PhotoShow). {@code phone}: its address, which its session is
     * bound to; {@code guest}: let in from the guests' screen. ok "first" or "more", else a fixed word its page explains (ShowRule)
     */
    default Result showPhoto(String phone, boolean guest, int n, int total, String name, String taken, byte[] jpeg) { return Result.fail("failed"); }
    /** how it stands for this phone: on, at, got, total, name, keep (may a photo go to the album); why (it may not show now), busy (another phone does) */
    default Map<String, Object> show(String phone, boolean guest) { return new java.util.LinkedHashMap<>(); }
    /** its presses (Schema "show"): next, prev, go to {@code n}, play and pause (they go on by themselves), end, or keep {@code n} in the album */
    default Result showOp(String phone, boolean guest, String op, int n) { return Result.fail("failed"); }
    /** one of the photos this phone sent, for its own page after a reload; null for every other phone */
    default byte[] showBack(String phone, boolean guest, int n) { return null; }
    /** a phone's session was ended by somebody: its photos leave the TV; null: every phone's */
    default void showGone(String phone) { }
    /** may a guest's phone show its photos now: guests are here, and the family allowed it */
    default boolean guestsMay() { return false; }
    /** «الجوال والأذان» (tilawah.AdhanPhone): one order of a phone, "home" or a linked phone's number; {ok, …} or {ok: false, e: …}. An implementation that has none says "old" */
    default Map<String, Object> adhan(String who, boolean linked, Map<String, Object> v) { Map<String, Object> m = new java.util.LinkedHashMap<>(); m.put("ok", false); m.put("e", "old"); return m; }
    /** 4.4 «نسخة احتياطية»: the TV's settings as a backup file: {its name, its text}, or null when they could not be read, or one word why not («guests_on») */
    default String[] backup() { return null; }
    /** 4.4: a backup file the phone sent (its text): checked, then shown on the TV for the person to confirm («on_tv»); nothing is written from here */
    default Result restore(String text) { return Result.fail("failed"); }
}
