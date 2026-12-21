package sa.urtv.screensaver;

/** For tests/backup_test.py: the screensaver's own SettingsCopyRule reads what the home's BackupRule.toCopy wrote (args[0]). */
public final class BackupCopyRun {
    public static void main(String[] args) throws Exception {
        String text = new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(args[0])), "UTF-8");
        java.util.Map<String, Object> v = SettingsCopyRule.decode(text);
        StringBuilder b = new StringBuilder();
        for (java.util.Map.Entry<String, Object> e : new java.util.TreeMap<>(v).entrySet())
            b.append(e.getKey()).append('=').append(e.getValue().getClass().getSimpleName()).append(':').append(String.valueOf(e.getValue()).replace("\n", "\\n").replace("\t", "\\t").replace("\\", "\\\\")).append('\n');
        System.out.print(b);
    }
}
