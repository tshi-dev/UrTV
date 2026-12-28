package sa.urtv.screensaver;

/** tests/settings_groups_test.py: for each row name given (a line of a file), its name today, its section, its group and whether the search finds it by that name. */
public class SettingsGroupsRun {
    public static void main(String[] a) throws Exception {
        java.io.PrintStream o = new java.io.PrintStream(System.out, true, "UTF-8");
        for (String l : java.nio.file.Files.readAllLines(java.nio.file.Paths.get(a[0]), java.nio.charset.StandardCharsets.UTF_8)) {
            String key = l.split("\t")[0], now = SettingsHub.today(key), group = SettingsHub.groupOf(key);
            boolean found = false;
            for (String[] r : SettingsHub.search(key)) if (r[0].equals(now)) found = true;
            o.println(key + "\t" + now + "\t" + SettingsHub.of(key, "none") + "\t" + (group == null ? "-" : group) + "\t" + found + "\t" + SettingsHub.rank(SettingsHub.of(key, "none"), key));
        }
    }
}
