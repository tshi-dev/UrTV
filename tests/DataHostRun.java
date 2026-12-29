package sa.urtv.screensaver;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.util.concurrent.Executors;

/** tests/data_host_test.py: DataHost.urls on the map's datasets, get() asking the new address first, the old on a 404, and the last door */
public class DataHostRun {
    public static void main(String[] a) throws Exception {
        for (String u : new String[] {
                "https://raw.githubusercontent.com/tshi-dev/UrTV/data-leagues/leagues/saudi-arabian-pro-league.json",
                "https://raw.githubusercontent.com/tshi-dev/UrTV/data-catalogue/catalogue/catalogue.json",
                "https://raw.githubusercontent.com/tshi-dev/UrTV/data-archive/h2h/1-2.json",
                "https://raw.githubusercontent.com/tshi-dev/UrTV/data-games/quiz/quiz.json",
                "https://raw.githubusercontent.com/tshi-dev/UrTV/data-games/games/odd-one.json",
                "https://raw.githubusercontent.com/tshi-dev/UrTV/data-markets/markets/markets.json",
                "https://raw.githubusercontent.com/tshi-dev/UrTV/data-stations/stations/stations.json",
                "https://raw.githubusercontent.com/tshi-dev/UrTV/master/photos/x.jpg",
                "https://example.com/data-games/games/x.json"})
            System.out.println("URLS " + String.join(" ", DataHost.urls(u)));
        HttpServer s = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        StringBuilder asked = new StringBuilder();
        s.createContext("/", x -> {
            String p = x.getRequestURI().getPath();
            asked.append(p).append(' ');
            byte[] b = ("[\"got " + p + "\"]").getBytes("UTF-8");
            x.sendResponseHeaders(p.startsWith("/new/") && p.contains("missing") ? 404 : 200, p.contains("missing") && p.startsWith("/new/") ? -1 : b.length);
            if (!(p.startsWith("/new/") && p.contains("missing"))) x.getResponseBody().write(b);
            x.close();
        });
        s.start();
        String base = "http://127.0.0.1:" + s.getAddress().getPort();
        System.out.println("NEWFIRST " + DataHost.getWith(base + "/old/", base + "/new/", base + "/old/data-markets/markets/markets.json", 3000, 5000, 1 << 20).text());
        System.out.println("FALLBACK " + DataHost.getWith(base + "/old/", base + "/new/", base + "/old/data-games/games/missing.json", 3000, 5000, 1 << 20).text());
        System.out.println("ASKED " + asked);
        s.stop(0);
        doors();
    }

    /** a file's name says what each host does with it: <new>_<old>_<door>, a status, or slow, cut, html (a page with a 200), half (JSON cut short) */
    private static void doors() throws Exception {
        HttpServer s = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        s.setExecutor(Executors.newCachedThreadPool(r -> { Thread t = new Thread(r); t.setDaemon(true); return t; }));
        StringBuffer asked = new StringBuffer();
        s.createContext("/", x -> {
            String p = x.getRequestURI().getPath(), name = p.substring(p.lastIndexOf('/') + 1);
            int at = p.startsWith("/new/") ? 0 : p.startsWith("/old/") ? 1 : 2;
            asked.append("nod".charAt(at));
            String[] does = name.substring(0, name.indexOf('.')).split("_");
            String d = does[at];
            if (d.equals("slow")) { try { Thread.sleep(30_000); } catch (InterruptedException e) { } }
            if (d.equals("slow") || d.equals("cut")) { x.close(); return; }
            byte[] b = (d.equals("html") ? "<!doctype html><p>sign in" : d.equals("half") ? "{\"at\":" : " {\"at\":\"" + p + "\"}\n").getBytes("UTF-8");
            x.sendResponseHeaders(d.matches("[0-9]+") ? Integer.parseInt(d) : 200, b.length);
            x.getResponseBody().write(b);
            x.close();
        });
        s.start();
        String base = "http://127.0.0.1:" + s.getAddress().getPort();
        for (String c : new String[] {"200_200_200", "404_200_200", "404_404_200", "503_404_200", "404_503_200", "503_503_200", "403_403_200", "429_429_200", "500_429_200", "cut_cut_200", "html_html_200",
                "half_200_200", "html_404_200", "400_400_200", "302_302_200", "503_503_404", "503_503_html", "503_503_cut", "cut_cut_503", "html_html_html"})
            door(base, asked, "/old/data-markets/markets/" + c + ".json", 6000);
        for (String c : new String[] {"200_x_200", "404_x_200", "503_x_200", "cut_x_200"}) door(base, asked, "/new/notices/" + c + ".json", 6000);
        door(base, asked, "/old/data-games/quiz/html_x_200.txt", 6000);          // not JSON: its body is the reader's to check
        door(base, asked, "/old/master/photos/x_503_200.json", 6000);            // not of urtv-data: no copy of it
        door(base, asked, "/old/data-markets/markets/slow_slow_200.json", 6000);
        door(base, asked, "/old/data-markets/markets/slow_slow_slow.json", 6000);
        door(base, asked, "/new/notices/slow_x_slow.json", 8000);
        s.stop(0);
        String dead = "http://127.0.0.1:" + s.getAddress().getPort();   // nobody listens there now
        HttpServer t = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        t.createContext("/", x -> { byte[] b = "[1]".getBytes("UTF-8"); x.sendResponseHeaders(200, b.length); x.getResponseBody().write(b); x.close(); });
        t.start();
        System.out.println("DEAD " + DataHost.getWith(dead + "/old/", dead + "/new/", "http://127.0.0.1:" + t.getAddress().getPort() + "/", dead + "/old/data-archive/a.json", 3000, 5000, 1 << 20).text());
        t.stop(0);
        System.out.println("REAL " + DataHost.door(DataHost.OLD, DataHost.NEW, DataHost.DOOR, DataHost.OLD + "data-games/quiz/quiz.json") + " "
                + DataHost.door(DataHost.OLD, DataHost.NEW, DataHost.DOOR, DataHost.NEW + "calendar/sa-school.json") + " "
                + DataHost.door(DataHost.OLD, DataHost.NEW, DataHost.DOOR, DataHost.OLD + "master/photos/x.jpg") + " " + DataHost.urls(DataHost.NEW + "notices/a.json").length);
        String a = "{\"updated\":\"2026-12-29T09:00:00+00:00\"}", b = "{\"v\":1, \"updated\": \"2026-12-29T11:55:00+00:00\"}";
        String day = "{\"updated\":\"2026-12-20\"}", next = "{\"updated\":\"2026-12-21\"}";
        System.out.println("STALE older " + stale(true, a, b, 100) + ", newer " + stale(true, b, a, 0) + ", same " + stale(true, a, a, 0) + ", github " + stale(false, a, b, 0) + ", nothing kept " + stale(true, a, null, 0)
                + ", undated new " + stale(true, "{}", b, 2) + ", undated old " + stale(true, "{}", b, 30) + ", day new " + stale(true, day, day, 2) + ", day old " + stale(true, day, day, 30) + ", day newer " + stale(true, next, day, 2));
    }

    /** DataHost.stale for an answer against a file kept for so many hours (null: no file) */
    private static boolean stale(boolean door, String got, String kept, int hours) throws Exception {
        java.io.File f = java.io.File.createTempFile("kept", ".json");
        try {
            if (kept == null) f.delete();
            else { java.nio.file.Files.write(f.toPath(), kept.getBytes("UTF-8")); f.setLastModified(System.currentTimeMillis() - hours * 3600_000L); }
            java.util.Map<String, String> h = new java.util.HashMap<>();
            if (door) h.put(DataHost.FROM_DOOR, "1");
            return DataHost.stale(new Net.Reply(200, got.getBytes("UTF-8"), h), f);
        } finally { f.delete(); }
    }

    private static void door(String base, StringBuffer asked, String path, int deadline) {
        asked.setLength(0);
        long t = System.nanoTime();
        String got;
        try {
            Net.Reply r = DataHost.getWith(base + "/old/", base + "/new/", base + "/door/", base + path, 15000, deadline, 1 << 20);
            got = r.status + (DataHost.fromDoor(r) ? "door" : "");
        } catch (java.io.IOException e) { got = "error"; }
        System.out.println("DOOR " + path.substring(path.lastIndexOf('/') + 1) + " " + asked + " " + got + " " + (System.nanoTime() - t) / 1_000_000);
    }
}
