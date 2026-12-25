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

    static byte[] jpg() throws Exception {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(64, 36, java.awt.image.BufferedImage.TYPE_INT_RGB), "jpg", b);
        return b.toByteArray();
    }

    static String scene(String id, String mask, String credit) { return id + "\tاسم\tName\t266\t542\t" + mask + "\t0\t" + credit + "\t\t960\t-\t-\n"; }

    /** two scenes as the real pack has them (one with a cut-out), with {@code changes}: a file's name and its bytes, or null: it is not in the zip */
    static byte[] pack(Object... changes) throws Exception {
        java.util.Map<String, byte[]> m = new java.util.LinkedHashMap<>();
        m.put("scenes.tsv", ("# id\tname\n" + scene("najran", "-", "Someone, CC BY 2.0") + scene("fog", "0,486,1920,292", "Someone else, MIT")).getBytes("UTF-8"));
        m.put("CREDITS.txt", "najran  Someone. CC BY 2.0.\nfog  Someone else. MIT.\n".getBytes("UTF-8"));
        for (String n : new String[] {"najran.jpg", "najran-glass.jpg", "fog.jpg", "fog-glass.jpg"}) m.put(n, jpg());
        m.put("fog-fg.webp", "RIFFxxxxWEBP".getBytes("UTF-8"));   // (the stub's BitmapFactory opens this one by its head)
        for (int i = 0; i < changes.length; i += 2) if (changes[i + 1] == null) m.remove(changes[i]); else m.put((String) changes[i], (byte[]) changes[i + 1]);
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        try (ZipOutputStream z = new ZipOutputStream(b)) { for (java.util.Map.Entry<String, byte[]> e : m.entrySet()) { z.putNextEntry(new ZipEntry(e.getKey())); z.write(e.getValue()); } }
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

    /** a folder as the app itself unpacked it */
    static void fill(File root, String name, String folder, byte[] zip) throws Exception {
        File d = new File(root, name + "/scenes/" + folder); d.mkdirs();
        try (java.util.zip.ZipInputStream z = new java.util.zip.ZipInputStream(new java.io.ByteArrayInputStream(zip))) {
            for (ZipEntry e; (e = z.getNextEntry()) != null; ) Files.copy(z, new File(d, e.getName()).toPath());
        }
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
        byte[] z = pack();
        host("saudi", 6, z);
        System.out.println("empty\t" + run(root, "empty", "saudi"));
        System.out.println("old\t" + run(root, "old", "saudi", "saudi.2"));
        System.out.println("again\t" + again(new File(root, "old"), "saudi"));
        System.out.println("first\t" + run(root, "first", "saudi", "saudi"));
        host("saudi", 5, z);
        System.out.println("stale\t" + run(root, "stale", "saudi", "saudi.2"));
        host("saudi", 6, zip("scenes.tsv", "../x.jpg"));
        System.out.println("badname\t" + run(root, "badname", "saudi", "saudi.2"));
        byte[] bad = "not a picture".getBytes("UTF-8");
        String good = scene("najran", "-", "Someone, CC BY 2.0");
        Object[][] broken = {{"no list", pack("scenes.tsv", null)}, {"an empty list", pack("scenes.tsv", "# id\n".getBytes("UTF-8"))}, {"a line that is not a scene", pack("scenes.tsv", (good + "fog\tx\n").getBytes("UTF-8"))},
            {"a scene twice", pack("scenes.tsv", (good + good).getBytes("UTF-8"))}, {"a scene with no credit", pack("scenes.tsv", scene("najran", "-", " ").getBytes("UTF-8"))},
            {"no credits", pack("CREDITS.txt", null)}, {"empty credits", pack("CREDITS.txt", "\n".getBytes("UTF-8"))}, {"a photo missing", pack("fog.jpg", null)}, {"a glass copy missing", pack("najran-glass.jpg", null)},
            {"a cut-out missing", pack("fog-fg.webp", null)}, {"a photo that does not open", pack("najran.jpg", bad)}, {"a glass copy that does not open", pack("fog-glass.jpg", bad)}, {"a cut-out that does not open", pack("fog-fg.webp", bad)},
            {"the unpacking stops half way", java.util.Arrays.copyOf(z, z.length / 2)}};
        for (int i = 0; i < broken.length; i++) {
            host("saudi", 6, (byte[]) broken[i][1]);
            System.out.println("broken " + broken[i][0] + "\t" + run(root, "broken" + i, "saudi", "saudi.2"));
        }
        host("saudi", 6, z);
        fill(root, "unplugged", "saudi.3", z);
        System.out.println("unplugged\t" + run(root, "unplugged", "saudi", "saudi.part"));
        host("couch", 4, z);
        fill(root, "couch", "couch.2", z);
        System.out.println("couch\t" + run(root, "couch", "couch"));
        fill(root, "hurt", "saudi.3", pack("fog.jpg", null));   // a version that looked at the list only kept it
        System.out.println("hurt\t" + run(root, "hurt", "saudi", "saudi.2"));
        Net.files.clear();
        fill(root, "hurtoff", "saudi.3", pack("najran.jpg", bad));
        System.out.println("hurtoff\t" + run(root, "hurtoff", "saudi", "saudi.2"));
        System.out.println("offline\t" + run(root, "offline", "saudi", "saudi.2"));
    }
}
