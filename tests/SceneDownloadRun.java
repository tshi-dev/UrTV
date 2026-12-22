package sa.urtv.home;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.TreeSet;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** tests/scene_home_test.py: the real SceneDownload against a host of our own (the stubs beside it): a TV that has an older Saudi pack takes the new one once, and never loses the old one on the way */
public final class SceneDownloadRun {
    static byte[] zip(String... names) throws Exception {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        try (ZipOutputStream z = new ZipOutputStream(b)) { for (String n : names) { z.putNextEntry(new ZipEntry(n)); z.write(n.getBytes("UTF-8")); } }
        return b.toByteArray();
    }

    static void host(String pack, int v, byte[] zip) throws Exception {
        Net.files.put(pack + ".json", ("{\n \"v\": " + v + ",\n \"sha256\": \"" + SceneDownload.hex(MessageDigest.getInstance("SHA-256").digest(zip)) + "\",\n \"bytes\": " + zip.length + "\n}").getBytes("UTF-8"));
        Net.files.put(pack + ".zip", zip);
    }

    /** a TV with these folders, one fetch: what is there after it, which folder the scenes are read from, whether the home was told */
    static String run(File root, String name, String pack, String... had) throws Exception {
        File files = new File(root, name);
        for (String h : had) { File d = new File(files, "scenes/" + h); d.mkdirs(); Files.write(new File(d, "scenes.tsv").toPath(), h.getBytes("UTF-8")); }
        return again(files, pack);
    }

    static String again(File files, String pack) throws Exception {
        java.lang.reflect.Field here = SceneDownload.class.getDeclaredField("here");
        here.setAccessible(true);
        ((java.util.Set<?>) here.get(null)).clear();   // the app opened again
        android.content.Context c = new android.content.Context(files);
        final boolean[] told = {false};
        java.util.Set<Thread> before = Thread.getAllStackTraces().keySet();
        SceneDownload.fetchIfNeeded(c, pack, () -> told[0] = true);
        for (Thread t : Thread.getAllStackTraces().keySet()) if (!before.contains(t) && t.getName().equals("scene-pack")) t.join();
        String[] l = new File(files, "scenes").list();
        return String.join(",", new TreeSet<>(java.util.Arrays.asList(l == null ? new String[0] : l))) + "\t" + (SceneDownload.have(c, pack) ? SceneDownload.dir(c, pack).getName() : "-") + "\t" + told[0];
    }

    public static void main(String[] a) throws Exception {
        File root = new File(a[0]);
        byte[] z = zip("scenes.tsv", "CREDITS.txt", "najran.jpg", "najran-glass.jpg");
        host("saudi", 6, z);
        System.out.println("empty\t" + run(root, "empty", "saudi"));
        System.out.println("old\t" + run(root, "old", "saudi", "saudi.2"));
        System.out.println("again\t" + again(new File(root, "old"), "saudi"));
        System.out.println("first\t" + run(root, "first", "saudi", "saudi"));
        host("saudi", 5, z);
        System.out.println("stale\t" + run(root, "stale", "saudi", "saudi.2"));
        host("saudi", 6, zip("scenes.tsv", "../x.jpg"));
        System.out.println("badname\t" + run(root, "badname", "saudi", "saudi.2"));
        host("couch", 4, z);
        System.out.println("couch\t" + run(root, "couch", "couch", "couch.2"));
        Net.files.clear();
        System.out.println("offline\t" + run(root, "offline", "saudi", "saudi.2"));
    }
}
