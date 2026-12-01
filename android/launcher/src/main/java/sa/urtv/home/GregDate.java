package sa.urtv.home;

/**
 * The home's Gregorian date, with no Android in it (tests/gregdate_test.py runs it): the day and month from one pattern, the year from another,
 * joined here by one plain space. On «كنبة» (rc2, 1 December) the line read «١ ديسمبر٢٠٢٦»: the TV's ICU gave the one pattern's month and year
 * no usable space (a no-break, a narrow or a lone mark), so the space is ours and nothing the formatter puts between them is kept.
 */
final class GregDate {
    private GregDate() {}

    /** «١ ديسمبر» and «٢٠٢٦» as «١ ديسمبر ٢٠٢٦»: each part's marks and odd spaces cleaned, one ordinary space between day, month and year */
    static String line(String dayMonth, String year) {
        String a = clean(dayMonth), y = clean(year);
        return y.isEmpty() ? a : a.isEmpty() ? y : a + " " + y;
    }

    private static String clean(String s) {
        if (s == null) return "";
        return s.replaceAll("[\\u200e\\u200f\\u061c\\u202a-\\u202e\\u2066-\\u2069]", "").replaceAll("[\\s\\u00a0\\u202f\\u2009]+", " ").trim();
    }
}
