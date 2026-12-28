package sa.urtv.home.phone;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What each request means. The order of the checks is the security design: the client's address (PhoneServer), the rate, the Host header,
 * then per endpoint: Origin and Content-Type on every POST, the session (cookie AND the X-UrTV-Session header, equal), the JSON and its
 * allow-listed keys (Schema), the PIN for protected changes. Answers are small JSON objects with fixed words; nothing from the request
 * is ever sent back, and no secret is (the session value is sent once, to the phone that was allowed, when it asks for the answer).
 */
final class PhoneApi implements PhoneServer.Handler {
    static final String COOKIE = "urtv", HEADER = "x-urtv-session";
    private static final String JSON = "application/json; charset=utf-8";
    /** The page's fonts (Thmanyah, as on the TV's screens), served from the APK's assets/fonts; nothing else from there is ever served. */
    static final List<String> FONTS = java.util.Arrays.asList("Thmanyah-Regular.woff2", "Thmanyah-Medium.woff2");

    private final PhoneControl control;
    private final String ip;
    private final int port;
    private final Guard.Rate general = new Guard.Rate(100, 5_000), pairing = new Guard.Rate(12, 60_000);
    /** 4.3 «ارسم»: the live strokes (about 20 batches a second) have their own budget, so drawing never starves the rest of the page */
    private final Guard.Rate drawing = new Guard.Rate(160, 5_000);

    PhoneApi(PhoneControl control, String ip, int port) {
        this.control = control;
        this.ip = ip;
        this.port = port;
    }

    @Override public PhoneServer.Response handle(PhoneServer.Request r) {
        long now = control.now();
        if (!(DRAW_PATH.equals(r.path) ? drawing : general).allow(r.client, now)) return json(429, err("slow_down"));
        if (!Guard.hostOk(r.header("host"), ip, port)) return json(403, err("bad_host"));   // DNS rebinding, or a stray name for this address
        boolean post = r.method.equals("POST");
        if (!post && !r.method.equals("GET")) return json(405, err("method"));

        if (r.path.equals("/p") || r.path.equals("/")) return post ? json(405, err("method")) : page();
        // «محفظتي»'s own page: words and code only, like /p; the holdings come from /api/portfolio, behind the session and the TV's window
        if (r.path.equals("/m")) return post ? json(405, err("method")) : portfolioPage();
        // 4.3 «صوري» from the phone: its own small page, words and code only like /m; the photo goes to /api/photo behind the session
        if (r.path.equals("/u")) return post ? json(405, err("method")) : photosPage();
        // 4.3 «ارسم»: the drawing's own page; the strokes go to /api/draw behind the session
        if (r.path.equals("/d")) return post ? json(405, err("method")) : drawPage();
        // 4.4 beta 3, the wireless-debugging pairing's own page (the code row): words and code only; the code goes to /api/adb_pair behind the session
        if (r.path.equals("/q")) return post ? json(405, err("method")) : adbPage();   // not /a: «صوتياتي» is /a (the first match won, so its page was dead)
        // 4.4 «صوتياتي»: its own page, words and code only; the file goes to /api/audio_piece in pieces behind the session
        if (r.path.equals("/a")) return post ? json(405, err("method")) : audioPage();
        // 4.4 beta 4 «الأذان لكل صلاة»: its own small page (the main page is at its size limit); it reads /api/state and sets adhan_prayers behind the session
        if (r.path.equals("/y")) return post ? json(405, err("method")) : prayersPage();
        // 4.5 «وضع الضيوف»: its own small page; the Wi-Fi typed there goes to /api/guests behind the session (and the family PIN)
        if (r.path.equals("/g")) return post ? json(405, err("method")) : guestsPage();
        // 4.5 «وقت المشاهدة»: its own small page; its presses go to /api/watch behind the session (and the family PIN)
        if (r.path.equals("/w")) return post ? json(405, err("method")) : watchPage();
        // 4.5 «ختمة البيت»: its own page, words and code only; the parts and the names come from /api/khatma behind the session
        if (r.path.equals("/k")) return post ? json(405, err("method")) : khatmaPage();
        // «الجوال والأذان»: its own page, words and code only; everything it shows and changes goes through /api/adhan behind the session, once the TV said yes
        if (r.path.equals("/n")) return post ? json(405, err("method")) : adhanPage();
        // 4.4 «نسخة احتياطية»: its own page, words and code only; the file comes from /api/backup and goes to /api/restore behind the session
        if (r.path.equals("/b")) return post ? json(405, err("method")) : backupPage();
        // 4.4 «اعرضها على التلفزيون»: its own page, words and code only; the photos go to /api/show behind the session
        if (r.path.equals("/s")) return post ? json(405, err("method")) : showPage();
        // the fonts are no secret, and CSS asks for them without the X-UrTV-Session header: no session, like the page itself
        if (r.path.startsWith("/fonts/")) return post ? json(405, err("method")) : font(r.path.substring("/fonts/".length()));

        if (post) {
            if (!Guard.originOk(r.header("origin"), ip, port) || !Guard.fetchSiteOk(r.header("sec-fetch-site"))) return json(403, err("bad_origin"));
            String type = r.header("content-type");
            if (r.path.equals(PhoneServer.PHOTO_PATH)) {   // 4.3: the one route that takes a JPEG, never JSON; read only as raw bytes
                if (r.raw == null || type == null || !type.toLowerCase().trim().equals("image/jpeg")) return json(415, err("jpeg_only"));
                String secret = session(r);
                if (secret == null) return json(401, err("no_session"));
                return result(control.actions().photoAdd(r.raw, taken(r)));
            }
            if (r.path.equals(PhoneServer.SHOW_PATH)) {   // 4.4: a photo to show: which of how many, whose and from which day are in its headers
                if (r.raw == null || type == null || !type.toLowerCase().trim().equals("image/jpeg")) return json(415, err("jpeg_only"));
                String secret = session(r);
                if (secret == null) return json(401, err("no_session"));
                long n = number(r.header("x-urtv-offset")), total = number(r.header("x-urtv-total"));
                if (n < 0 || n >= ShowRule.MAX || total < 1 || total > ShowRule.MAX) return json(400, err("bad_request"));
                return result(control.actions().showPhoto(r.client, control.guest(secret), (int) n, (int) total, ShowRule.name(fileName(r.header("x-urtv-name"))), taken(r), r.raw));
            }
            if (r.path.equals(PhoneServer.MASK_PATH)) {   // 4.4: the photo's mask, a PNG, read only as raw bytes; the screensaver checks it against the photo
                if (r.raw == null || type == null || !type.toLowerCase().trim().equals("image/png")) return json(415, err("png_only"));
                String secret = session(r);
                if (secret == null) return json(401, err("no_session"));
                return result(control.actions().photoMask(r.raw));
            }
            if (r.path.equals(PhoneServer.AUDIO_PATH)) {   // 4.4: a piece of a sound file, raw bytes; where it goes is in three headers
                if (r.raw == null || type == null || !type.toLowerCase().trim().equals("application/octet-stream")) return json(415, err("bytes_only"));
                String secret = session(r);
                if (secret == null) return json(401, err("no_session"));
                long offset = number(r.header("x-urtv-offset")), total = number(r.header("x-urtv-total"));
                String name = fileName(r.header("x-urtv-name"));
                if (offset < 0 || total <= 0 || name == null) return json(400, err("bad_request"));
                return result(control.actions().audioPiece(offset, total, name, r.raw));
            }
            if (r.path.equals(PhoneServer.RESTORE_PATH)) {   // 4.4: a backup file, raw bytes (UTF-8 text); shown on the TV to confirm, never written from here
                if (r.raw == null || type == null || !type.toLowerCase().trim().equals("application/octet-stream")) return json(415, err("bytes_only"));
                String secret = session(r);
                if (secret == null) return json(401, err("no_session"));
                PinGate gate = control.pinGate();
                if (gate.required()) {   // a change of every setting: the family PIN as for /api/set, in its own header (the body is the file)
                    String given = r.header("x-urtv-pin");
                    if (given == null || !given.matches("[0-9]{4}")) return json(403, err("pin_required"));
                    if (!gate.verify(given)) {
                        if (control.pinFailed(secret)) return json(401, err("no_session"));
                        return json(403, err("pin_wrong"));
                    }
                }
                return result(control.actions().restore(new String(r.raw, StandardCharsets.UTF_8)));
            }
            if (type == null || !type.toLowerCase().replace(" ", "").matches("application/json(;charset=utf-8)?")) return json(415, err("json_only"));
        }

        switch (r.path) {
            case "/api/pair": return post ? pair(r) : json(405, err("method"));
            case "/api/pair/status": return post ? pairStatus(r) : json(405, err("method"));
            default: break;
        }

        // everything below needs a phone the owner allowed
        String secret = session(r);
        if (secret == null) return json(401, err("no_session"));

        if (r.path.equals("/api/state")) return post ? json(405, err("method")) : state(secret);
        if (!post) {
            switch (r.path) {
                case "/api/apps": return ok(control.actions().apps());
                case "/api/family": return ok(control.actions().family());
                case "/api/backdrop": return backdrop();
                case "/api/photos": return ok(control.actions().photos());   // 4.4 «صوري»: the photos on the TV, each by its pick (number and file time)
                case "/api/audio": return ok(control.actions().audio());   // 4.4 «صوتياتي»: the list and the caps
                case "/api/guests": return ok(control.actions().guests());   // 4.5: on or off, and whether there is a Wi-Fi; never which
                case "/api/watch": return ok(control.actions().watch());   // 4.5 «وقت المشاهدة»: how the time stands
                case PhoneServer.SHOW_PATH: return ok(control.actions().show(r.client, control.guest(secret)));   // 4.4 «اعرضها على التلفزيون»: how it stands
                case "/api/khatma": return khatma(null);   // 4.5 «ختمة البيت»: who has which part
                case "/api/backup": {   // 4.4 «نسخة احتياطية»: the TV's settings as the file the phone saves (no secret is in it: BackupRule)
                    String[] b = control.actions().backup();
                    if (b == null || b.length < 2) return b == null ? json(503, err("failed")) : json(200, err(b[0]));   // one word: why not (guests_on)
                    Map<String, Object> out = new LinkedHashMap<>();
                    out.put("name", b[0]);
                    out.put("backup", b[1]);
                    return ok(out);
                }
                case "/api/portfolio": {
                    Map<String, Object> p = control.actions().portfolio();
                    return p == null ? json(403, err("portfolio_closed")) : ok(p);
                }
                default: break;
            }
            if (r.path.startsWith("/api/icon/")) return icon(r.path.substring("/api/icon/".length()));
            if (r.path.startsWith(THUMB_PATH)) return photoThumb(r.path.substring(THUMB_PATH.length()));
            if (r.path.startsWith(SHOWN_PATH)) return jpeg(control.actions().showBack(r.client, control.guest(secret), (int) Math.min(number(r.path.substring(SHOWN_PATH.length())), ShowRule.MAX)));
            return json(404, err("not_found"));
        }

        String endpoint;
        switch (r.path) {
            case "/api/key": endpoint = "key"; break;
            case "/api/text": endpoint = "text"; break;
            case "/api/set": endpoint = "set"; break;
            case "/api/quran": endpoint = "quran"; break;
            case "/api/cities": endpoint = "cities"; break;
            case "/api/update": endpoint = "update"; break;
            case "/api/launch": endpoint = "launch"; break;
            case "/api/adhan_stop": endpoint = "adhanstop"; break;
            case "/api/do": endpoint = "do"; break;
            case "/api/logout": endpoint = "logout"; break;
            case "/api/portfolio": endpoint = "portfolio"; break;
            case "/api/message": endpoint = "message"; break;   // 4.3 #53: a short message shown on the TV
            case "/api/photo_del": endpoint = "photodel"; break;   // 4.4 «صوري»: delete one photo (its pick)
            case "/api/audio": endpoint = "audio"; break;   // 4.4 «صوتياتي»: use a file, or delete it
            case "/api/adhan": endpoint = "adhan"; break;   // «الجوال والأذان»
            case "/api/khatma": endpoint = "khatma"; break;   // 4.5 «ختمة البيت»: a press on it; no family PIN: a child marks their own part, and every press has its way back
            case "/api/guests": endpoint = "guests"; break;   // 4.5 «وضع الضيوف»: its Wi-Fi, typed on the phone
            case "/api/show_op": endpoint = "show"; break;   // 4.4 «اعرضها على التلفزيون»: the next one, the end, or one kept in the album
            case "/api/watch": endpoint = "watch"; break;   // 4.5 «وقت المشاهدة»: a time, more of it, or an end to it
            case "/api/adb_pair": endpoint = "adbpair"; break;   // 4.4 beta 3: the wireless-debugging pairing's code (the TV's factory page armed it)
            case DRAW_PATH: endpoint = "draw"; break;   // 4.3 #53 «ارسم»: live strokes over the TV's screen
            default: return json(404, err("not_found"));
        }
        Schema.Clean c = body(endpoint, r);
        if (!c.ok()) return json(400, err("bad_request"));
        Map<String, Object> v = c.values;

        // cancelling the sleep timer is a change like the others: a child's phone must not undo a parent's bedtime timer (the screensaver, which only opens a screen, is not)
        boolean protectedChange = endpoint.equals("set") || endpoint.equals("guests") || endpoint.equals("watch") || (endpoint.equals("update") && "install".equals(v.get("op")))
            || (endpoint.equals("do") && "sleep_cancel".equals(v.get("op")))
            || endpoint.equals("adhan") && !java.util.Arrays.asList("get", "ask", "reciters").contains(v.get("op"))   // the family PIN for a change of the adhan, as for /api/set
            || endpoint.equals("photodel") || endpoint.equals("audio");   // R-788: deleting a photo or a sound, or making a sound the adhan: on the TV these pages are behind the family PIN
        PinGate gate = control.pinGate();
        if (protectedChange && gate.required()) {
            Object given = v.get("pin");
            if (given == null) return json(403, err("pin_required"));
            if (!gate.verify((String) given)) {
                if (control.pinFailed(secret)) return json(401, err("no_session"));
                return json(403, err("pin_wrong"));
            }
        }
        v.remove("pin");

        Actions a = control.actions();
        switch (endpoint) {
            case "key": return result(a.key((String) v.get("key")));
            case "text":
                if (v.get("due") instanceof Long) return result(a.text((String) v.get("text"), (String) v.get("mode"), false, (Long) v.get("due")));
                return result(a.text((String) v.get("text"), (String) v.get("mode"), Boolean.TRUE.equals(v.get("search"))));
            case "set": return result(a.set(v));
            case "launch": return result(a.launch((String) v.get("target")));
            case "adhanstop": return result(a.adhanStop());
            case "do": return result(a.doOp((String) v.get("op")));
            case "portfolio": {
                List<String> buys = new ArrayList<>();
                for (Object x : (List<?>) v.get("buys")) buys.add((String) x);
                return result(a.portfolioSave((String) v.get("code"), buys));
            }
            case "quran": return result(a.quran(v));
            case "message": return result(a.message((String) v.get("text")));
            case "photodel": return result(a.photoDelete((String) v.get("id")));
            case "audio": return result(a.audioOp((String) v.get("op"), (Long) v.get("id"), (String) v.get("as")));
            case "draw": return result(a.draw((List<?>) v.get("s"), Boolean.TRUE.equals(v.get("clear"))));
            case "watch": return result(a.watchOp(v));
            case "show": return result(a.showOp(r.client, control.guest(secret), (String) v.get("op"), v.get("n") == null ? -1 : ((Long) v.get("n")).intValue()));
            case "khatma": return khatma(v);
            case "adhan": return json(200, a.adhan("home", false, v));
            case "guests": return "clear".equals(v.get("op")) ? result(a.guestsWifi(null, null, false, false))
                : result(a.guestsWifi((String) v.get("name"), v.get("password") == null ? "" : (String) v.get("password"), Boolean.TRUE.equals(v.get("open")), Boolean.TRUE.equals(v.get("hidden"))));
            case "adbpair": return result(a.adbPair((String) v.get("code")));
            case "cities": {
                Map<String, Object> out = ok();
                out.put("cities", a.cities((String) v.get("q")));
                return json(200, out);
            }
            case "update": {
                Map<String, Object> out = ok();
                out.putAll(a.update((String) v.get("op")));
                return json(200, out);
            }
            default: {   // logout
                control.logout(secret);
                PhoneServer.Response resp = json(200, ok());
                resp.headers.put("Set-Cookie", COOKIE + "=; HttpOnly; SameSite=Strict; Path=/; Max-Age=0");
                return resp;
            }
        }
    }

    // ---- pieces

    private PhoneServer.Response pair(PhoneServer.Request r) {
        if (!pairing.allow(r.client, control.now())) return json(429, err("slow_down"));
        Schema.Clean c = body("pair", r);
        if (!c.ok()) return json(400, err("bad_request"));
        boolean isCode = c.values.containsKey("code");
        Object[] res = control.pair((String) c.values.get(isCode ? "code" : "token"), isCode, r.client);
        switch ((PhoneControl.Pair) res[0]) {
            case OK: {
                control.changed();
                Map<String, Object> out = ok();
                out.put("id", res[1]);
                return json(200, out);
            }
            case BUSY: return json(429, err("busy"));
            case LOCKED: return json(403, err("locked"));
            default: return json(403, err("wrong"));
        }
    }

    private PhoneServer.Response pairStatus(PhoneServer.Request r) {
        Schema.Clean c = body("pairstatus", r);
        if (!c.ok()) return json(400, err("bad_request"));
        String[] st = control.pairStatus((String) c.values.get("id"), r.client);
        Map<String, Object> out = ok();
        out.put("status", st[0]);
        PhoneServer.Response resp;
        if (st[1] != null) {
            out.put("session", st[1]);   // for the X-UrTV-Session header; the cookie below is the other half
            resp = json(200, out);
            resp.headers.put("Set-Cookie", COOKIE + "=" + st[1] + "; HttpOnly; SameSite=Strict; Path=/; Max-Age=" + (Sessions.MAX_MS / 1000));
        } else {
            resp = json(200, out);
        }
        return resp;
    }

    private PhoneServer.Response state(String secret) {
        Map<String, Object> out = ok();
        out.putAll(control.actions().state());
        out.put("pin_required", control.pinGate().required());
        out.put("seconds_left", control.secondsLeft(secret));
        out.put("phones", (long) control.phones().size());
        return json(200, out);
    }

    /** One favourite's icon, a PNG the browser keeps for a day; 404 for a package that is not one of them (nothing else is ever revealed). */
    /** 4.4: a small JPEG of one photo of «صوري», by its pick («3:1763300000000»); 404 when the pick names no photo now */
    static final String THUMB_PATH = "/api/photo_thumb/";

    private PhoneServer.Response photoThumb(String id) {
        if (!Schema.photoPick(id)) return json(404, err("not_found"));
        return jpeg(control.actions().photoThumb(id));
    }

    /** 4.4: a photo a phone is showing, back to its own page after a reload (its number) */
    static final String SHOWN_PATH = "/api/show_photo/";

    private static PhoneServer.Response jpeg(byte[] jpeg) {
        if (jpeg == null) return json(404, err("not_found"));
        PhoneServer.Response resp = new PhoneServer.Response(200, "image/jpeg", jpeg);
        headers(resp);
        resp.headers.put("Cache-Control", "private, no-store");
        return resp;
    }

    private PhoneServer.Response icon(String pkg) {
        if (!Schema.packageName(pkg)) return json(404, err("not_found"));
        byte[] png = control.actions().icon(pkg);
        if (png == null) return json(404, err("not_found"));
        PhoneServer.Response resp = new PhoneServer.Response(200, "image/png", png);
        headers(resp);
        resp.headers.put("Cache-Control", "private, max-age=86400");
        return resp;
    }

    /** The glass look's small blurred backdrop of the home's photo, for the page's background; 404 while there is none. */
    private PhoneServer.Response backdrop() {
        byte[] png = control.actions().backdrop();
        if (png == null) return json(404, err("not_found"));
        PhoneServer.Response resp = new PhoneServer.Response(200, "image/png", png);
        headers(resp);
        resp.headers.put("Cache-Control", "private, max-age=600");
        return resp;
    }

    /** One of the page's fonts, by its exact allow-listed name (no path, no other asset); 404 for any other name, or when the APK has none. */
    private PhoneServer.Response font(String name) {
        if (!FONTS.contains(name)) return json(404, err("not_found"));
        byte[] woff2 = control.page().font(name);
        if (woff2 == null) return json(404, err("not_found"));
        PhoneServer.Response resp = new PhoneServer.Response(200, "font/woff2", woff2);
        headers(resp);
        resp.headers.put("Cache-Control", "public, max-age=31536000");
        return resp;
    }

    private static PhoneServer.Response ok(Map<String, Object> body) {
        Map<String, Object> out = ok();
        out.putAll(body);
        return json(200, out);
    }

    /** The session value, if the cookie and the header both carry it and it is a live session; else null. */
    private String session(PhoneServer.Request r) {
        String header = r.header(HEADER);
        String cookie = cookie(r.header("cookie"));
        if (header == null || cookie == null || !header.matches("[0-9a-f]{64}") || !Pairing.same(header, cookie)) return null;
        if (!control.sessionOk(header, r.client)) return null;   // only from the address the phone was allowed from
        return control.guest(header) && !guestPath(r.path) ? null : header;
    }

    /** 4.4: all that a guest's phone may ask for: its own photos on the screen, and to be let out. For everything else it is a phone nobody let in */
    static boolean guestPath(String path) {
        return path.equals(PhoneServer.SHOW_PATH) || path.equals("/api/show_op") || path.startsWith(SHOWN_PATH) || path.equals("/api/logout");
    }

    static String cookie(String all) {
        if (all == null) return null;
        for (String part : all.split(";")) {
            String p = part.trim();
            if (p.startsWith(COOKIE + "=")) return p.substring(COOKIE.length() + 1);
        }
        return null;
    }

    private Schema.Clean body(String endpoint, PhoneServer.Request r) {
        try {
            return Schema.check(endpoint, Json.parseObject(r.body));
        } catch (Json.Bad e) {
            return Schema.check("none", new LinkedHashMap<String, Object>());
        }
    }

    private PhoneServer.Response page() { return page(control.page().html()); }

    static final String DRAW_PATH = "/api/draw";

    private PhoneServer.Response adbPage() {
        String html = control.page().adbHtml();
        return html == null ? json(404, err("not_found")) : page(html);
    }

    private PhoneServer.Response drawPage() {
        String html = control.page().drawHtml();
        return html == null ? json(404, err("not_found")) : page(html);
    }

    private PhoneServer.Response photosPage() {
        String html = control.page().photosHtml();
        return html == null ? json(404, err("not_found")) : page(html);
    }

    private PhoneServer.Response prayersPage() {
        String html = control.page().prayersHtml();
        return html == null ? json(404, err("not_found")) : page(html);
    }

    private PhoneServer.Response guestsPage() {
        String html = control.page().guestsHtml();
        return html == null ? json(404, err("not_found")) : page(html);
    }

    private PhoneServer.Response watchPage() {
        String html = control.page().watchHtml();
        return html == null ? json(404, err("not_found")) : page(html);
    }

    private PhoneServer.Response adhanPage() {
        String html = control.page().adhanHtml();
        return html == null ? json(404, err("not_found")) : page(html);
    }

    private PhoneServer.Response khatmaPage() {
        String html = control.page().khatmaHtml();
        return html == null ? json(404, err("not_found")) : page(html);
    }

    /** what is there now, or after a press; a press that came second is an answer too: its word, and who has the part */
    private PhoneServer.Response khatma(Map<String, Object> v) {
        Map<String, Object> m = control.actions().khatma(v);
        return m.containsKey("error") ? json(200, err(String.valueOf(m.get("error")))) : ok(m);
    }

    private PhoneServer.Response backupPage() {
        String html = control.page().backupHtml();
        return html == null ? json(404, err("not_found")) : page(html);
    }

    private PhoneServer.Response showPage() {
        String html = control.page().showHtml();
        return html == null ? json(404, err("not_found")) : page(html);
    }

    /** 4.4: the day the photo was taken, the one thing the page tells of it beside the picture; "" when it is no day */
    private static String taken(PhoneServer.Request r) { return ShowRule.day(r.header("x-urtv-taken"), java.time.LocalDate.now().toEpochDay()); }

    private PhoneServer.Response audioPage() {
        String html = control.page().audioHtml();
        return html == null ? json(404, err("not_found")) : page(html);
    }

    /** a whole number of at most 10 digits from a header, -1 otherwise */
    static long number(String h) {
        return h != null && h.matches("[0-9]{1,10}") ? Long.parseLong(h) : -1;
    }

    /** the file's name from its header (percent-encoded UTF-8, as encodeURIComponent makes it), at most 200 characters; null when it is not one */
    static String fileName(String h) {
        if (h == null || h.isEmpty() || h.length() > 600) return null;
        try {
            String n = java.net.URLDecoder.decode(h.replace("+", "%2B"), "UTF-8");
            return n.length() > 200 ? null : n;
        } catch (Exception e) {
            return null;
        }
    }

    private PhoneServer.Response portfolioPage() {
        String html = control.page().portfolioHtml();
        return html == null ? json(404, err("not_found")) : page(html);
    }

    private PhoneServer.Response page(String source) {
        byte[] nonceBytes = new byte[16];
        new java.security.SecureRandom().nextBytes(nonceBytes);
        StringBuilder n = new StringBuilder();
        for (byte b : nonceBytes) n.append(String.format(java.util.Locale.ROOT, "%02x", b & 0xff));
        String html = source.replace("__NONCE__", n.toString());
        PhoneServer.Response resp = new PhoneServer.Response(200, "text/html; charset=utf-8", html.getBytes(StandardCharsets.UTF_8));
        resp.headers.put("Content-Security-Policy", "default-src 'none'; script-src 'nonce-" + n + "'; style-src 'unsafe-inline'; "
            + "connect-src 'self'; img-src 'self' data:; font-src 'self'; base-uri 'none'; form-action 'none'; frame-ancestors 'none'");
        headers(resp);
        return resp;
    }

    private static void headers(PhoneServer.Response r) {
        r.headers.put("Cache-Control", "no-store");
        r.headers.put("X-Content-Type-Options", "nosniff");
        r.headers.put("X-Frame-Options", "DENY");
        r.headers.put("Referrer-Policy", "no-referrer");
        r.headers.put("Cross-Origin-Resource-Policy", "same-origin");
    }

    private static Map<String, Object> ok() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("ok", true);
        return m;
    }

    private static Map<String, Object> err(String code) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("ok", false);
        m.put("error", code);
        return m;
    }

    private static PhoneServer.Response result(Actions.Result res) {
        Map<String, Object> m = res.ok ? ok() : err(res.code);
        if (res.ok) m.put("result", res.code);
        return json(200, m);
    }

    static PhoneServer.Response json(int status, Map<String, Object> body) {
        PhoneServer.Response r = new PhoneServer.Response(status, JSON, Json.write(body).getBytes(StandardCharsets.UTF_8));
        headers(r);
        return r;
    }

    /** For tests: the endpoints that need a session. */
    static List<String> sessionPaths() {
        List<String> l = new ArrayList<>();
        for (String p : new String[] {"/api/state", "/api/key", "/api/text", "/api/set", "/api/quran", "/api/cities", "/api/update", "/api/launch", "/api/adhan_stop", "/api/do", "/api/apps", "/api/family", "/api/icon/com.example.app", "/api/backdrop", "/api/logout", "/api/portfolio", "/api/audio", PhoneServer.AUDIO_PATH, "/api/adb_pair", "/api/guests", "/api/watch", "/api/khatma", "/api/adhan", "/api/photos", "/api/photo_thumb/1:1", "/api/photo_del", "/api/backup", PhoneServer.RESTORE_PATH, PhoneServer.SHOW_PATH, "/api/show_op", SHOWN_PATH + "0"}) l.add(p);
        return l;
    }
}
