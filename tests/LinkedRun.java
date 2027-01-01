package sa.urtv.home;

import java.io.*;
import java.lang.reflect.Proxy;
import java.util.*;
import sa.urtv.home.phone.Actions;
import sa.urtv.home.phone.Json;
import sa.urtv.home.phone.Guard;
import java.net.InetAddress;

/** Pure JVM checks and a TV for the loopback relay test. No device, keys or settings on disk. */
public final class LinkedRun implements LinkedPhones.Tv {
    long elapsed;
    boolean pin = true, kids, busy;
    String grant = "first";
    public String grant() { return grant; }
    volatile int presses, stops, enables;
    volatile String adhan = "";
    String room = LinkCrypto.hex(LinkCrypto.random(16)), owner = LinkCrypto.hex(LinkCrypto.random(32));
    Actions actions = (Actions) Proxy.newProxyInstance(Actions.class.getClassLoader(), new Class<?>[]{Actions.class}, (p, m, a) -> {
        if (m.getName().equals("key")) presses++;
        if (m.getName().equals("adhan")) { adhan = a[0] + " " + a[1] + " " + ((Map<?, ?>) a[2]).get("op"); return new LinkedHashMap<String, Object>(Collections.singletonMap("ok", (Object) true)); }
        return Actions.Result.ok(m.getName().equals("text") ? "typed" : "opened");
    });
    LinkedPhones phones = new LinkedPhones(this, actions, room, Collections.emptyList());
    LinkedSocket socket;
    public long elapsed() { return elapsed; }
    public long now() { return System.currentTimeMillis(); }
    public boolean pin() { return pin; }
    public boolean kids() { return kids; }
    public boolean busy() { return busy; }
    public boolean kidsOn() { enables++; kids = true; return true; }
    public boolean stop(String id) { stops++; return true; }
    public boolean save(Collection<LinkedPhones.Phone> p) { return true; }
    public String lan() { return null; }
    boolean olderTv; Object said; int asked; String got = "";
    public Object maghrib(boolean[] ask) { if (olderTv) return "bad"; asked++; got = Arrays.toString(ask); return said; }

    static void check(boolean ok) { if (!ok) throw new AssertionError(); }
    String session = "";
    final byte[] id = LinkCrypto.random(16);
    final LinkCrypto.Keys keys = new LinkCrypto.Keys(LinkCrypto.random(32), LinkCrypto.random(32), null);
    byte[] ask(int n, String order, boolean home) throws Exception {
        String text = "{\"v\":\"" + room + "\",\"n\":" + n + ",\"at\":" + now() + ",\"s\":\"" + session + "\",\"q\":" + order + "}";
        return phones.answer(LinkCrypto.seal(id, keys.in, text), home);
    }
    @SuppressWarnings("unchecked")
    Map<String,Object> result(byte[] d) throws Exception {
        return (Map<String,Object>) ((Map<?,?>) Json.parseEnvelope(LinkCrypto.open(d, keys.out))).get("r");
    }
    void test() throws Exception {
        String who = LinkCrypto.hex(id);
        LinkedPhones.Phone p = new LinkedPhones.Phone(who, keys, "one");
        phones = new LinkedPhones(this, actions, room, Collections.singleton(p));
        Map<String,Object> state = result(ask(1, "{\"state\":true}", false));
        session = (String) state.get("session");
        String down = "{\"key\":\"left\",\"at\":\"down\"}", held = down.replace("down", "held");
        check(!((Boolean) state.get("remote")) && "no".equals(result(ask(2, down, false)).get("e")));
        check("no".equals(result(ask(3, "{\"stop\":true}", true)).get("e")));
        check(ask(4, down, true) != null && presses == 1);
        check(ask(4, down, true) == null && presses == 1);
        elapsed = 330;
        check(phones.repeat() && presses == 2);
        check(ask(5, held, true) != null);
        elapsed = 830;
        check(!phones.repeat() && presses == 2);
        check(ask(6, held, true) != null && !phones.repeat());
        check(phones.change(who, "one", true, true));
        check(ask(7, down, false) != null && presses == 3);
        busy = true;
        check(!phones.repeat() && "busy".equals(result(ask(8, down, false)).get("e")));
        busy = false;
        check(ask(9, "{\"stop\":true}", false) != null && stops == 1);
        pin = false;
        check("no".equals(result(ask(10, "{\"stop\":true}", false)).get("e")) && stops == 1);
        pin = true;
        grant = "new";
        check(!phones.parent(who));
        LinkedPhones.Phone other = new LinkedPhones.Phone(LinkCrypto.hex(LinkCrypto.random(16)), keys, "other");
        phones = new LinkedPhones(this, actions, room, Arrays.asList(p, other));
        check(ask(11, down, false) == null);
        session = "";
        check(ask(1, "{\"state\":true}", false) == null);   // the very first request once more: nobody's session ends by it
        state = result(ask(12, "{\"state\":true}", false));
        check((Boolean) state.get("remote") && !(Boolean) state.get("parent"));
        phones.remove(who);
        check(phones.list().size() == 1 && phones.list().get(0) == other);
        phones.remove(null);
        check(phones.list().isEmpty());
        byte[] address = {10, 0, 1, 1};
        InetAddress here = InetAddress.getByAddress(address);
        address[3] = 2;
        check(Guard.onSubnet(here, InetAddress.getByAddress(address), 24));
        address[2]++;
        check(!Guard.onSubnet(here, InetAddress.getByAddress(address), 24));
        check(ask(11, down, true) == null);
        phones.begin(); elapsed += 120000;
        check(!phones.offering() && !phones.approve(null));
        System.out.println("PASS JVM permissions, replay, 500 ms release, expired pairing, revocation");
    }
    /** «الجوال والأذان»: one flat order, checked as the network's is, said to be this phone's and from outside; never with a PIN in it; a whole piece fits an envelope */
    void adhanTest() throws Exception {
        String who = LinkCrypto.hex(id), get = "{\"adhan\":{\"op\":\"get\"}}";
        phones = new LinkedPhones(this, actions, room, Collections.singleton(new LinkedPhones.Phone(who, keys, "one")));
        session = "";
        session = (String) result(ask(1, "{\"state\":true}", false)).get("session");
        check("no".equals(result(ask(2, get, false)).get("e")) && adhan.isEmpty());   // no «allow from anywhere» yet
        check(phones.change(who, "one", false, true));
        check((Boolean) result(ask(3, get, false)).get("ok") && adhan.equals(who + " true get"));
        int n = 4;
        for (String wrong : new String[] {"{\"op\":\"save\",\"iqama\":\"25,20,20,10,20\",\"pin\":\"1234\"}", "{\"op\":\"erase\"}", "{\"op\":\"get\",\"name\":\"x\"}", "{\"op\":\"piece\",\"at\":0}"})
            check("bad".equals(result(ask(n++, "{\"adhan\":" + wrong + "}", false)).get("e")));
        StringBuilder name = new StringBuilder(), data = new StringBuilder();
        for (int i = 0; i < 44; i++) name.append('\u0627');
        for (int i = 0; i < 3600; i++) data.append('A');
        String piece = "{\"adhan\":{\"op\":\"piece\",\"at\":3000000,\"size\":3145728,\"name\":\"" + name + "\",\"d\":\"" + data + "\"}}";
        check((Boolean) result(ask(n++, piece, false)).get("ok") && adhan.endsWith("piece"));   // answer() refuses an envelope over 4096 bytes
        kids = true;
        check("busy".equals(result(ask(n, get, false)).get("e")));   // the children's time: only a parent's phone
        kids = false;
        System.out.println("PASS JVM the adhan's orders of a linked phone");
    }
    /** «قبل المغرب» (CONTRACT-45 B2): asking is always answered; what is wrong, whose phone it is and the children's time are ours to say, the rest the TV's */
    void maghribTest() throws Exception {
        String who = LinkCrypto.hex(id), get = "{\"maghrib\":{}}", on = "{\"maghrib\":{\"on\":true,\"count\":true,\"hush\":true,\"back\":false}}", off = on.replace("\"on\":true", "\"on\":false");
        phones = new LinkedPhones(this, actions, room, Collections.singleton(new LinkedPhones.Phone(who, keys, "one")));
        session = ""; session = (String) result(ask(1, "{\"state\":true}", false)).get("session");
        Map<String, Object> state = new LinkedHashMap<>(); state.put("on", false); state.put("at", null); said = state;
        int n = 2;
        check("no".equals(result(ask(n++, get, false)).get("e")) && asked == 0);   // away, and nobody allowed it
        check((Boolean) result(ask(n++, get, true)).get("ok") && got.equals("null"));
        check(phones.change(who, "one", false, true));
        for (boolean b : new boolean[] {false, true}) {   // an adhan or a private page: the TV is told of it by its own hand (LinkedControl), never refused here
            busy = b;
            Map<String, Object> r = result(ask(n++, get, false));
            check((Boolean) r.get("ok") && r.size() == 2 && ((Map<?, ?>) r.get("maghrib")).containsKey("at") && ((Map<?, ?>) r.get("maghrib")).get("at") == null);
            check((Boolean) result(ask(n++, off, false)).get("ok") && got.equals("[false, true, true, false]"));
        }
        busy = false;
        int before = asked;
        for (String wrong : new String[] {"{\"on\":true}", "{\"on\":true,\"count\":false,\"hush\":false,\"back\":false}", "{\"on\":false,\"count\":true,\"hush\":false,\"back\":true}", "{\"on\":1,\"count\":true,\"hush\":true,\"back\":true}",
            "{\"on\":true,\"count\":true,\"hush\":true,\"back\":true,\"over\":true}", "{\"on\":true,\"count\":true,\"hush\":true,\"over\":true}", "{\"on\":true,\"count\":true,\"hush\":true,\"back\":null}", "true", "[]"})
            check("bad".equals(result(ask(n++, "{\"maghrib\":" + wrong + "}", false)).get("e")));
        check("bad".equals(result(ask(n++, "{\"maghrib\":{},\"text\":\"x\"}", false)).get("e")));
        kids = true;
        check("busy".equals(result(ask(n++, on, false)).get("e")) && "busy".equals(result(ask(n++, off, false)).get("e")) && asked == before);   // the children's time: only a parent's phone changes it
        check((Boolean) result(ask(n++, get, false)).get("ok"));
        kids = false;
        for (String e : new String[] {"city", "clock", "busy", "failed"}) { said = e; check(e.equals(result(ask(n++, on, false)).get("e"))); }
        olderTv = true;
        check("bad".equals(result(ask(n, get, false)).get("e")));
        System.out.println("PASS JVM the order before Maghrib of a linked phone");
    }
    void connect(String url) throws Exception {
        socket = new LinkedSocket(url, room, owner, b -> phones.answer(b, false));
        socket.start();
        for (int i = 0; i < 200 && !socket.up(); i++) Thread.sleep(20);
        check(socket.up());
    }
    public static void main(String[] args) throws Exception {
        LinkedRun tv = new LinkedRun();
        if (args.length == 0) { tv.test(); new LinkedRun().adhanTest(); new LinkedRun().maghribTest(); return; }
        tv.connect(args[0]);
        System.out.println(tv.phones.begin());
        BufferedReader input = new BufferedReader(new InputStreamReader(System.in));
        for (String cmd; (cmd = input.readLine()) != null;) {
            String out = "ok";
            if (cmd.startsWith("approve ")) check(tv.phones.approve(cmd.substring(8)));
            else if (cmd.equals("grant")) check(tv.phones.change(tv.phones.list().get(0).id, "local", true, true));
            else if (cmd.equals("remove")) check(tv.phones.remove(null));
            else if (cmd.equals("disconnect")) tv.socket.stop();
            else if (cmd.equals("connect")) tv.connect(args[0]);
            else if (cmd.equals("enables")) out = Integer.toString(tv.enables);
            else if (cmd.equals("kids")) out = Boolean.toString(tv.kids);
            else if (cmd.equals("count")) out = Integer.toString(tv.presses);
            else if (cmd.equals("tick")) { tv.elapsed += 500; out = Boolean.toString(tv.phones.repeat()); }
            else throw new AssertionError();
            System.out.println(out);
        }
    }
}
