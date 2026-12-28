package sa.urtv.screensaver;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;

/** A single match. The screen reads a snapshot and queues a press. A background thread owns
 * the cards, the clock and all writes. Leaving the screen also interrupts a blocked socket. */
final class HomesGame implements RelayLink.Peer {
    enum Mode { INVITE, JOIN, FIND }
    enum Page { CONNECT, CODE, SEARCH, EMPTY, QUESTION, REVEAL, END, LEFT, FAILED, OLD }
    interface Bank { byte[] read(); }
    static final String PAGE = "https://urtv.tv/homes#";
    private static final int READY = 1, START = 2, PRESS = 3, RESULT = 4, HEART = 5;
    private final String relay;
    private final Mode mode;
    private final Bank bank;
    private final HomeRound score = new HomeRound();
    private final ArrayBlockingQueue<byte[]> inbox = new ArrayBlockingQueue<>(16);
    private volatile RelayLink link, phone;
    private volatile byte[] offered;
    private volatile boolean closed, lost;
    private final Thread worker;
    private HomeWire wire;
    private QuizRoom.Q[] questions;
    private int fingerprint, choice = -1;
    private boolean first, paired, ready;
    private long start, last, beat, deadline;
    private String url;
    private Page page = Page.CONNECT;

    final class View {
        final Page state = page;
        final String qr = url;
        final boolean host = first;
        final int card = score.index, one = score.first, two = score.second, winner = score.winner, picked = choice;
        final QuizRoom.Q question = questions == null ? null : questions[card];
        final long until = deadline;
    }
    private volatile View view = new View();
    View view() { return view; }
    private void show(Page next) { page = next; view = new View(); }
    private static long now() { return System.nanoTime() / 1_000_000L; }

    HomesGame(String relay, Mode mode, Bank bank) {
        this.relay = relay; this.mode = mode; this.bank = bank;
        worker = new Thread(this::run, "homes");
        worker.setDaemon(true);
    }

    void start() { worker.start(); }
    void stop() {
        closed = true;
        worker.interrupt();
        RelayLink l = link, p = phone;   // the worker may put them away between the question and the call
        if (l != null) l.stop();
        if (p != null) p.stop();
    }

    void answer(int card, int option) {
        if (!closed && view.state == Page.QUESTION && option >= 0 && option < 4)
            inbox.offer(ByteBuffer.allocate(10).put((byte) card).put((byte) option).putLong(now()).array());
    }

    @Override public void receive(byte[] data) {
        // The only ten-byte event is a local key. An incoming packet can never act as this TV.
        if (data.length != 1 && data.length != 91 && data.length != 23 || !inbox.offer(data)) lost = true;
    }
    @Override public void disconnected() { lost = true; }

    /** Only a friend's key from the QR beside the second TV. No phone APIs in this room. */
    private synchronized String offer(boolean get, String path, String text) {
        if (closed || get || offered != null || !path.equals("/offer") || !text.startsWith("k=")) return null;
        offered = HomeWire.parse(text.substring(2));
        return offered == null ? null : "{\"ok\":true}";
    }

    private void connect() throws Exception {
        byte[] invitation;
        if (mode == Mode.JOIN) {
            phone = new RelayLink(relay, this::offer);
            if (closed) return;
            phone.start();
            long end = now() + 10_000;
            while (!closed && !phone.up() && now() < end) Thread.sleep(50);
            if (!phone.up()) throw new IOException();
            url = PAGE + "join-" + phone.key;
            deadline = now() + 120_000;
            show(Page.CODE);
            while (!closed && offered == null && now() < deadline) Thread.sleep(50);
            if (offered == null) throw new IOException();
            invitation = offered;
            url = null;
            show(Page.CONNECT);
            Thread.sleep(500); // let the encrypted acknowledgement reach the phone
            phone.stop(); phone = null;
        } else invitation = mode == Mode.FIND ? new byte[0] : HomeWire.invite();
        String id = RelayLink.hex(RelayLink.part("homes1 room", invitation));
        String path = mode == Mode.FIND ? "/homes/v1/find/" + String.format(java.util.Locale.ROOT, "%08x", fingerprint) :   // only a home with the same questions
                 "/homes/v1/" + id + (mode == Mode.INVITE ? "/host" : "/join");
        wire = new HomeWire(invitation);
        link = new RelayLink(relay, null, path, this);
        if (closed) return;
        link.start();
        deadline = now() + 10_000;
        while (!closed && !lost && !link.up() && now() < deadline) Thread.sleep(40);
        if (!link.up()) throw new IOException();
        if (mode == Mode.FIND) {
            deadline = now() + 30_000;
            show(Page.SEARCH);
        } else if (mode == Mode.INVITE) {
            deadline = now() + 120_000;
            url = PAGE + "play-" + RelayLink.b64(invitation, "-_");
            show(Page.CODE);
        }
    }

    private void run() {
        try {
            byte[] raw = bank.read();
            List<QuizPick.Item> items = QuizBankCheck.parse(raw);
            if (items == null) throw new IOException();
            items = QuizPick.forLang(items, true);
            fingerprint = ByteBuffer.wrap(RelayLink.part("homes1 bank", raw)).getInt();
            connect();
            while (!closed) {
                byte[] d = inbox.poll(30, TimeUnit.MILLISECONDS);
                if (d == null && lost) break;   // what came before the end still counts
                long t = now();
                if (d != null) {
                    if (!paired) {
                        if (page == Page.SEARCH && (t >= deadline || d.length == 1 && d[0] == 0)) { show(Page.EMPTY); return; }
                        if (d.length != 1 || (d[0] != 1 && d[0] != 2) || mode != Mode.FIND && d[0] != (mode == Mode.INVITE ? 1 : 2)) throw new IOException();
                        paired = true; first = d[0] == 1;
                        deadline = t + 10_000;
                        url = null; show(Page.CONNECT);
                        link.send(wire.hello());
                    } else if (questions == null) {
                        Random random = new Random(wire.agree(d, first));
                        List<QuizPick.Item> picks = QuizPick.pick(items, QuizPick.MIX, 0, false, HomeRound.COUNT, null, random);
                        if (picks.size() != HomeRound.COUNT) throw new IOException();
                        questions = new QuizRoom.Q[HomeRound.COUNT];
                        for (int i = 0; i < questions.length; i++) questions[i] = QuizPick.toQ(picks.get(i), random);
                        send(READY, 0, fingerprint);
                    } else if (d.length == 10) local(ByteBuffer.wrap(d));
                    else { message(wire.open(d), t); last = t; }
                }
                if (page == Page.SEARCH && t >= deadline) { show(Page.EMPTY); return; }
                if (!ready) { if (t >= deadline) throw new IOException(); continue; }
                if (t - last > 6500) throw new IOException();
                if (t - beat >= 2000) { send(HEART, 0, 0); beat = t; }
                if (first && page == Page.QUESTION && score.judge(t)) {
                    send(RESULT, score.winner, 0);
                    reveal(t);
                }
                if (page == Page.REVEAL && t >= deadline) {
                    if (score.index + 1 == questions.length) { show(Page.END); return; }
                    if (first) { score.index++; begin(t); }
                }
                if (t > deadline + 6500) throw new IOException();
            }
        } catch (Exception ignored) { /* fail closed, no private link or peer input in a log */ }
        finally {
            if (!closed && page != Page.END && page != Page.EMPTY && page != Page.OLD) {
                boolean done = page == Page.REVEAL && score.index == HomeRound.COUNT - 1;
                show(page == Page.SEARCH && now() >= deadline - 300 ? Page.EMPTY : done ? Page.END : ready ? Page.LEFT : Page.FAILED);
            }
            if (link != null) link.stop();
            if (phone != null) phone.stop();
        }
    }

    private void send(int kind, int value, int ms) throws IOException, GeneralSecurityException {
        link.send(wire.seal(kind, score.index, value, ms));
    }
    private void begin(long t) throws Exception {
        if (first) send(START, 0, 0);
        score.begin(t, questions[score.index].correct);
        start = t; deadline = t + HomeRound.TIME; choice = -1;
        show(Page.QUESTION);
    }
    private void reveal(long t) { deadline = t + 4000; show(Page.REVEAL); }

    private void local(ByteBuffer key) throws Exception {
        int card = key.get(), opt = key.get();
        long at = key.getLong();
        if (page != Page.QUESTION || choice != -1 || card != score.index || at < start || at >= deadline) return;
        int ms = (int) (at - start);
        choice = opt;
        if (first) score.press(0, card, opt, ms, at);
        else send(PRESS, opt, ms);
        show(Page.QUESTION);
    }

    private void message(ByteBuffer m, long t) throws Exception {
        int kind = m.get(), card = m.get(), value = m.get(), ms = m.getInt();
        if (!ready) {
            if (kind != READY) throw new IOException();
            if (ms != fingerprint) { show(Page.OLD); throw new IOException(); }   // another version of UrTV has other questions
            ready = true;
            if (first) begin(t);
        } else if (kind == START && !first) {
            int next = page == Page.CONNECT ? 0 : score.index + 1;
            if (page != Page.CONNECT && page != Page.REVEAL || card != next || card >= questions.length) throw new IOException();
            score.index = card;
            begin(t);
        } else if (kind == PRESS && first) score.press(1, card, value, ms, t);
        else if (kind == RESULT && !first && page == Page.QUESTION && card == score.index && value >= 0 && value <= HomeRound.TIE) {
            score.award(value);
            reveal(t);
        } else if (kind != HEART) throw new IOException();
    }
}
