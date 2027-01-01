package sa.urtv.home;

import java.security.GeneralSecurityException;
import java.util.*;
import sa.urtv.home.phone.Actions;
import sa.urtv.home.phone.Guard;
import sa.urtv.home.phone.Json;
import sa.urtv.home.phone.Schema;

/** One TV's authority. All changes, deliveries and repeats serialize here. No Android. */
final class LinkedPhones {
    interface Tv {
        long elapsed();
        long now();
        boolean kids();
        boolean pin();
        default String grant() { return ""; }
        boolean busy();
        boolean kidsOn();
        boolean stop(String id);
        boolean save(Collection<Phone> phones);
        String lan();
        /** the code of a new phone is in front of the person: on the screen, nothing over it, and the screen on */
        default boolean shown() { return true; }
        /** «قبل المغرب» (CONTRACT-45 B): null asks, else on, count, hush, back. The whole state, or the one word of a no */
        default Object maghrib(boolean[] ask) { return "bad"; }
        default String name(String suffix) { return suffix; }
    }
    static final class Phone {
        final String id;
        final LinkCrypto.Keys keys;
        String name, grant = "";
        boolean parent, away;
        long wish;
        final java.util.Set<String> states = new java.util.LinkedHashSet<>();   // the state requests that were answered
        private String session;
        private long last;
        Phone(String id, LinkCrypto.Keys keys, String name) { this.id = id; this.keys = keys; this.name = name; }
    }
    final String room;
    private final Tv tv;
    private final Actions actions;
    private final Map<String, Phone> phones = new LinkedHashMap<>();
    private final Guard.Rate rate = new Guard.Rate(25, 1000);
    private LinkCrypto offer;
    private Phone candidate, held;
    private String key;
    private boolean local;
    private long until, release, next;
    private boolean closed;

    LinkedPhones(Tv tv, Actions actions, String room, Collection<Phone> saved) {
        this.tv = tv; this.actions = actions; this.room = room;
        for (Phone p : saved) { p.session = null; p.last = 0; phones.put(p.id, p); }
    }
    synchronized List<Phone> list() { return new ArrayList<>(phones.values()); }
    synchronized String begin() {
        cancel();
        if (closed || phones.size() >= 16) return null;
        try { offer = new LinkCrypto(); } catch (GeneralSecurityException e) { return null; }
        until = tv.elapsed() + 120000;
        return offer.offer(room);
    }
    synchronized void cancel() { candidate = null; offer = null; }
    synchronized boolean offering() {
        if (offer != null && (tv.elapsed() >= until || !tv.shown())) cancel();
        return offer != null;
    }
    synchronized String code() { return offering() && candidate != null ? candidate.keys.code : null; }
    synchronized boolean approve(String code) {
        if (code == null || !code.equals(code())) return false;
        Phone p = candidate;
        cancel();
        phones.put(p.id, p);
        if (tv.save(phones.values())) return true;
        phones.remove(p.id);
        return false;
    }
    synchronized boolean remove(String id) {
        Map<String, Phone> before = new java.util.LinkedHashMap<>(phones);
        if (id == null) { phones.clear(); cancel(); } else phones.remove(id);
        held = null;
        if (tv.save(phones.values())) return true;
        phones.clear(); phones.putAll(before);   // not written: still in the list, so it is seen and tried again, never back by itself after a restart
        return false;
    }
    synchronized boolean change(String id, String name, boolean parent, boolean away) {
        Phone p = phones.get(id);
        if (p == null || closed || !Schema.plainText(name, 30, true) || parent && !tv.pin()) return false;
        String oldName = p.name, oldGrant = p.grant; boolean oldParent = p.parent, oldAway = p.away; long oldWish = p.wish;
        if (parent(id) != parent) p.wish = Math.max(p.wish, tv.now());
        p.name = name; p.parent = parent; p.grant = tv.grant(); p.away = away;
        if (held == p) held = null;
        if (tv.save(phones.values())) return true;
        p.name = oldName; p.grant = oldGrant; p.parent = oldParent; p.away = oldAway; p.wish = oldWish;
        return false;
    }
    synchronized boolean parent(String id) {
        Phone p = phones.get(id);
        return !closed && p != null && p.parent && tv.pin() && p.grant.equals(tv.grant());
    }
    synchronized void close() { closed = true; held = null; cancel(); }

    @SuppressWarnings("unchecked")
    synchronized byte[] answer(byte[] d, boolean home) {
        if (closed || d.length < 46 || d.length > 4096 || d[0] < 0 || d[0] > 2) return null;
        try {
            if (home && d[0] == 1) return null;   // an order that waits comes by the site only
            byte[] id = Arrays.copyOfRange(d, 1, 17);
            String who = LinkCrypto.hex(id);
            Phone p = phones.get(who);
            if (p == null) {
                if (d[0] != 2 || d.length < 111 || !offering() || !rate.allow("pair", tv.elapsed())) return null;
                p = candidate;
                if (p == null) p = new Phone(who, offer.derive(room, id, Arrays.copyOfRange(d, 17, 82)), tv.name(who.substring(0, 4)));
                if (!p.id.equals(who)) return null;
            }
            Map<String, Object> m = (Map<String, Object>) Json.parseEnvelope(LinkCrypto.open(d, p.keys.in));
            String visit = (String) m.get("v"), session = (String) m.get("s");
            long n = (Long) m.get("n"), at = (Long) m.get("at");
            Map<String, Object> q = (Map<String, Object>) m.get("q");
            if (!visit.matches("[0-9a-f]{32}") || session == null || n <= 0 || q == null || m.size() != (d[0] == 1 ? 6 : 5)) return null;
            Map<String, Object> r;
            if (!rate.allow(who, tv.elapsed())) r = fail("rate");
            else if (d[0] == 2) {
                if (!session.isEmpty() || !one(q, "pair", true)) return null;
                if (!phones.containsKey(who)) {
                    if (!offering()) return null;
                    candidate = p;
                    r = fail("wait");
                } else r = ok();
            } else if (d[0] == 1) {
                if (!session.isEmpty() || !one(q, "kids", true)) return null;
                r = wish(p, at, (Long) m.get("end"));
            } else if (session.isEmpty() && one(q, "state", true)) {
                if (!p.states.add(visit + n)) return null;   // the same words again (somebody kept them): the session of now goes on
                if (p.states.size() > 256) p.states.remove(p.states.iterator().next());
                if (held == p) held = null;
                p.session = LinkCrypto.hex(LinkCrypto.random(16)); p.last = n;
                r = ok();
                r.put("remote", home || p.away);
                r.put("parent", parent(who)); r.put("kids", tv.kids()); r.put("time", null);
                r.put("session", p.session); r.put("now", tv.now());
                String lan = home ? null : tv.lan();
                if (lan != null) r.put("lan", lan);
            } else {
                if (!session.equals(p.session) || n <= p.last || Math.abs(at - tv.now()) > 5000) return null;
                p.last = n;
                r = order(p, q, home);
            }
            return LinkCrypto.seal(id, p.keys.out, Json.write(map("v", visit, "n", n, "r", r)));
        } catch (GeneralSecurityException | Json.Bad | RuntimeException e) { return null; }
    }

    private Map<String, Object> wish(Phone p, long at, long end) {
        if (!parent(p.id)) return fail("no");
        long now = tv.now();   // a phone's clock may be a little ahead of the TV's
        Calendar a = Calendar.getInstance(), b = Calendar.getInstance();
        a.setTimeInMillis(at); b.setTimeInMillis(now);
        if (end != at + 86400000L || now < at - 300000 || now >= end || at <= p.wish
                || a.get(Calendar.YEAR) != b.get(Calendar.YEAR) || a.get(Calendar.DAY_OF_YEAR) != b.get(Calendar.DAY_OF_YEAR)) return fail("expired");
        p.wish = at;
        return tv.save(phones.values()) && tv.kidsOn() ? ok() : fail("failed");
    }
    @SuppressWarnings("unchecked")
    private Map<String, Object> order(Phone p, Map<String, Object> q, boolean home) {
        if (q.containsKey("kids") || q.containsKey("add") || q.containsKey("stop")) {
            if (!parent(p.id)) return fail("no");
            if (one(q, "kids", false) || one(q, "add", 15L) || one(q, "add", 30L)) return fail("later");
            if (one(q, "kids", true)) return tv.kidsOn() ? ok() : fail("failed");
            if (one(q, "stop", true)) return tv.stop(p.id) ? ok() : fail("busy");
            return fail("bad");
        }
        if (!home && !p.away) return fail("no");
        if (q.size() == 1 && q.get("maghrib") instanceof Map) return maghrib(p, (Map<String, Object>) q.get("maghrib"));   // before the busy line: asking and turning off are never refused for an adhan or a private page
        if (tv.busy()) return fail("busy");
        if (q.size() == 1 && Schema.plainText(q.get("text"), Schema.MAX_TEXT, true)) {
            if (tv.kids()) return fail("busy");
            return result(actions.text((String) q.get("text"), "append", false));
        }
        if (q.size() == 1 && q.get("adhan") instanceof Map) {   // «الجوال والأذان»: only after somebody said yes to this phone on the TV (tilawah.AdhanPhone)
            if (tv.kids() && !parent(p.id)) return fail("busy");
            Schema.Clean c = Schema.check("adhan", (Map<String, Object>) q.get("adhan"));
            return !c.ok() || c.values.containsKey("pin") ? fail("bad") : actions.adhan(p.id, true, c.values);
        }
        if (q.size() == 1 && Schema.packageName(q.get("launch"))) return result(actions.launch((String) q.get("launch")));
        if (q.size() != 2 || !(q.get("key") instanceof String)) return fail("bad");
        String k = (String) q.get("key");
        if ("volup".equals(k)) k = "vol_up";
        if ("voldown".equals(k)) k = "vol_down";
        if (!Arrays.asList(Schema.KEYS).contains(k)) return fail("bad");
        long now = tv.elapsed();
        if ("up".equals(q.get("at"))) {
            if (p == held && k.equals(key)) held = null;
        } else if ("held".equals(q.get("at"))) {
            if (p == held && k.equals(key) && now < release && home == local) release = now + 500;
        } else if ("down".equals(q.get("at"))) {
            held = null;
            if (tv.kids() && !volume(k)) return fail("busy");
            if (!actions.key(k).ok) return fail("failed");
            if (k.matches("up|down|left|right|vol_up|vol_down")) {
                held = p; key = k; local = home; release = now + 500; next = now + 320;
            }
        } else return fail("bad");
        return ok();
    }
    private Map<String, Object> maghrib(Phone p, Map<String, Object> m) {
        boolean[] ask = null;
        if (!m.isEmpty()) {
            String[] four = {"on", "count", "hush", "back"};
            ask = new boolean[4];
            if (m.size() != 4) return fail("bad");
            for (int i = 0; i < 4; i++) { if (!(m.get(four[i]) instanceof Boolean)) return fail("bad"); ask[i] = (Boolean) m.get(four[i]); }
            if (ask[0] && !ask[1] && !ask[2] || ask[3] && !ask[2]) return fail("bad");
            if (tv.kids() && !parent(p.id)) return fail("busy");
        }
        Object r = tv.maghrib(ask);
        return r instanceof Map ? map("ok", true, "maghrib", r) : fail(r instanceof String ? (String) r : "failed");
    }
    private static boolean volume(String k) { return k.equals("mute") || k.startsWith("vol_"); }
    synchronized boolean repeat() {
        long now = tv.elapsed();
        if (held == null) return false;
        if (now >= release || !local && !held.away || tv.busy() || tv.kids() && !volume(key)) held = null;
        else if (now >= next) {
            next = now + 110;
            if (!actions.key(key).ok) held = null;
        }
        return held != null;
    }
    private static boolean one(Map<String, Object> q, String name, Object value) { return q.size() == 1 && value.equals(q.get(name)); }
    private static Map<String, Object> result(Actions.Result r) { return r.ok ? map("ok", true, "code", r.code) : fail("failed"); }
    private static Map<String, Object> ok() { return map("ok", true); }
    private static Map<String, Object> fail(String e) { return map("ok", false, "e", e); }
    private static Map<String, Object> map(Object... entries) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < entries.length; i += 2) m.put((String) entries[i], entries[i + 1]);
        return m;
    }
}
