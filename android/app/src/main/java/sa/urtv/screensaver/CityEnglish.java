package sa.urtv.screensaver;

/**
 * R-1469: the English name of a place of the search list (assets/cities-more.txt, about ten thousand lines), kept with the choice. The home asks for the city before its first frame,
 * on the thread that draws: there only the kept name is read, never the list. A choice from before this, or one that came by another way, is looked up once on a thread of its own and is
 * there at the next look. The kept line names the place it is for, so another city never gets it. No Android in here (tests/CityEnglishRun.java).
 */
final class CityEnglish {
    private CityEnglish() { }

    /** one small line that stays on the TV */
    interface Keep { String get(); void put(String line); }

    private static String place(String[] city) { return city[0] + "\t" + city[1] + "\t" + city[2] + "\t"; }

    private static volatile String looking = "";   // the place a thread of this process is reading the list for, or could not read it for

    /** its English name, null when it has none or it is not known yet: then the list is read once, later and elsewhere */
    static String of(Keep k, String[] city) {
        String line = k.get(), at = place(city);
        if (line != null && line.startsWith(at)) return line.length() > at.length() ? line.substring(at.length()) : null;
        if (!looking.equals(at)) {
            looking = at;
            try { new Thread(() -> find(k, city), "city-english").start(); } catch (RuntimeException | OutOfMemoryError ignored) { }
        }
        return null;
    }

    /** the name that came with the choice itself */
    static void chosen(Keep k, String[] city, String english) { if (english != null && !english.isEmpty()) k.put(place(city) + english); }

    /** the list is read, never on the thread that draws. One it does not have is kept as such; a list that could not be read keeps nothing */
    static void find(Keep k, String[] city) {
        String line = k.get(), at = place(city);
        if (line != null && line.startsWith(at)) return;
        String en = CitiesMore.english(city[0], city[1], city[2]);
        if (en != null) k.put(at + en);
    }
}
