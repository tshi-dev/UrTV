package sa.urtv.home;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

/**
 * For tests/control_center_test.py: ControlText.java on tests/control_center_cases.tsv. A line is
 *   mbps       VALUE                       -> the speed test's answer
 *   signal     RSSI                        -> the bars (0..4) of a dBm
 *   network    wired(0|1) wifi(0|1) SSID RSSI -> the network tile's two lines, joined with «|»
 *   output     TYPE,TYPE,... [NAME|NAME|...] -> the sound output tile's line (the names are the products the devices report, one per type)
 *   layout     W H DENSITY N               -> "cols rows tileW tileH panelW panelH compact tiny" of the panel's tiles on that screen
 *   today      NOW KICKOFF,KICKOFF,...      -> which of these games (hours of the TV's day, 25 = tomorrow 01:00) «المباريات» names, and «الليلة» or «اليوم»; "none"
 *   mirror     PKG,PKG,...                 -> the mirroring app «انعكاس الشاشة» opens when the TV can open those packages, or "none"
 *   bluetooth  ACTION,ACTION,...           -> the action «البلوتوث» opens when the TV can open those actions, or "none"
 *   bluetoothtries ACTION,ACTION,...       -> R-563: what OK on «البلوتوث» tries, in order, joined with ">" (the TV's settings last)
 */
public final class ControlTextRun {
    public static void main(String[] args) throws IOException {
        StringBuilder out = new StringBuilder();
        for (String line : Files.readAllLines(Paths.get(args[0]), StandardCharsets.UTF_8)) {
            if (line.isEmpty() || line.startsWith("#")) continue;
            String[] f = line.split("\t", -1);
            switch (f[0]) {
                case "mbps": out.append(ControlText.mbps(Double.parseDouble(f[1]))); break;
                case "signal": out.append(ControlText.signalLevel(Integer.parseInt(f[1]))); break;
                case "network": {
                    boolean wired = "1".equals(f[1]), wifi = "1".equals(f[2]);
                    out.append(ControlText.network(wired, wifi, f[3].equals("null") ? null : f[3])).append('|')
                            .append(ControlText.networkDetail(wired, wifi, Integer.parseInt(f[4])));
                    break;
                }
                case "output": {
                    String[] t = f[1].isEmpty() ? new String[0] : f[1].split(",");
                    int[] types = new int[t.length];
                    for (int i = 0; i < t.length; i++) types[i] = Integer.parseInt(t[i]);
                    String[] names = f[2].isEmpty() ? null : f[2].split("\\|", -1);
                    out.append(ControlText.outputs(types, names));
                    break;
                }
                case "today": {   // 4.4: hours since a midnight in Riyadh
                    java.util.TimeZone z = java.util.TimeZone.getTimeZone("Asia/Riyadh");
                    long day = 1_798_146_000_000L - Math.floorMod(1_798_146_000_000L + 3 * 3_600_000L, 86_400_000L);
                    String[] k = f[2].isEmpty() ? new String[0] : f[2].split(",");
                    long[] at = new long[k.length];
                    for (int i = 0; i < k.length; i++) at[i] = day + Math.round(Double.parseDouble(k[i]) * 3_600_000L);
                    int i = ControlText.today(at, day + Math.round(Double.parseDouble(f[1]) * 3_600_000L), z);
                    out.append(i < 0 ? "none" : i + (ControlText.night(at[i], z) ? " night" : " day"));
                    break;
                }
                case "adhan": {   // 4.3.3 «الأذان والإقامة»: f[1] now (minutes of the day), f[2] friday 0|1; today's five at 05:00 12:00 15:20 17:45 19:15 (minutes, as ms)
                    long[] t = {300 * 60_000L, 720 * 60_000L, 920 * 60_000L, 1065 * 60_000L, 1155 * 60_000L, Long.parseLong(f[2])};
                    int i = ControlText.nextPrayer(t, Long.parseLong(f[1]) * 60_000L);
                    long iq = i < 0 ? 0 : ControlText.iqamaAt(t, i);
                    out.append(i < 0 ? "none" : ControlText.adhanLine(ControlText.prayerName(i, t), "@" + (t[i] / 60_000L), iq > 0 ? "@" + (iq / 60_000L) : ""));
                    break;
                }
                case "mirror": {
                    final java.util.Set<String> has = new java.util.HashSet<>(java.util.Arrays.asList(f[1].split(",")));
                    String app = ControlText.mirrorApp(has::contains);
                    out.append(app == null ? "none" : app);
                    break;
                }
                case "bluetooth": {
                    final java.util.Set<String> has = new java.util.HashSet<>(java.util.Arrays.asList(f[1].split(",")));
                    String a = ControlText.bluetoothAction(has::contains);
                    out.append(a == null ? "none" : a);
                    break;
                }
                case "bluetoothtries": {
                    final java.util.Set<String> has = new java.util.HashSet<>(java.util.Arrays.asList(f[1].split(",")));
                    out.append(String.join(">", ControlText.bluetoothTries(has::contains)));
                    break;
                }
                case "apps": {
                    final java.util.Set<String> has = new java.util.HashSet<>(java.util.Arrays.asList(f[1].split(",")));
                    String a = ControlText.appsAction(has::contains);
                    out.append(a == null ? "none" : a);
                    break;
                }
                default: throw new IllegalArgumentException(f[0]);
            }
            out.append('\n');
        }
        System.out.write(out.toString().getBytes(StandardCharsets.UTF_8));
        System.out.flush();
    }
}
