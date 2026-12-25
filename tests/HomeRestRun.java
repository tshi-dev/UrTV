package sa.urtv.home.setup;

/** tests/safety_net_test.py: «p line» reads the file, «R t» repaired (prints the light minutes), «r t» rests, «w» woken, «l» it lived, «q t» resting?, «o» is anything open?, «t» the file's text; «d home rest trust held stock broken» is PassRule's word */
public final class HomeRestRun {
    public static void main(String[] args) {
        HomeRest r = new HomeRest(7);
        for (String a : args) {
            String[] p = a.split(" ", 2);
            switch (p[0]) {
                case "p": r = HomeRest.parse(p[1], 7); break;
                case "R": System.out.println(r.repaired(Long.parseLong(p[1])) / 60_000); break;
                case "r": r.rest(Long.parseLong(p[1])); System.out.println((r.until - r.from) / 60_000); break;
                case "w": r.wake(); break;
                case "l": r.lives(); break;
                case "q": System.out.println(r.resting(Long.parseLong(p[1])) ? "rests" : "try"); break;
                case "o": System.out.println(r.open() ? "open" : "none"); break;
                case "d": {
                    String[] v = p[1].split(" ");
                    int d = PassRule.decide(v[0].equals("1"), v[1].equals("1"), HomeTrust.of(HomeTrust.State.valueOf(v[2])), v[3].equals("1"), v[4].equals("1"), v[5].equals("1"));
                    System.out.println(new String[] {"SHOW", "PASS", "PAGE", "HELD", "ASK", "APPS"}[d]);
                    break;
                }
                default: System.out.println(r.text().trim());
            }
        }
    }
}
