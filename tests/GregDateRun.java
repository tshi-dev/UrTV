package sa.urtv.home;

/** For tests/gregdate_test.py: GregDate.line on a few day-month and year pairs the TV's formatter could give. */
public final class GregDateRun {
    public static void main(String[] args) {
        String[][] cases = {
            {"١ ديسمبر", "٢٠٢٦"},
            {"١ ديسمبر‏", "٢٠٢٦"},
            {"١ ديسمبر ", "‏٢٠٢٦"},
            {"  ١   ديسمبر ", " ٢٠٢٦ "},
            {"١ ديسمبر", ""},
        };
        StringBuilder out = new StringBuilder();
        for (String[] c : cases) out.append(GregDate.line(c[0], c[1])).append('\n');
        System.out.write(out.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8), 0, out.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8).length);
        System.out.flush();
    }
}
