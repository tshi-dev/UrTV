package sa.urtv.home;

/** tests/crash_loop_test.py: steps "s t" (the process started), "c t" (it crashed), "o t" (the home screen opened), "d t" (it drew its first frame), "V t code" (started as a version), "h pkg cls" (StockHome.real), "q t" (safe now? prints safe or home), "x" (cleared), "p TEXT" (parse); "w" prints the file */
public final class CrashLoopRun {
    public static void main(String[] args) {
        CrashLoop s = CrashLoop.parse(null);
        for (String a : args) {
            String[] p = a.split(" ", 2);
            switch (p[0]) {
                case "s": s = s.started(Long.parseLong(p[1])); break;
                case "V": { String[] v = p[1].split(" "); s = s.started(Long.parseLong(v[0]), Long.parseLong(v[1])); break; }
                case "h": { String[] v = p[1].split(" "); System.out.println(StockHome.real(v[0], v[1]) ? "real" : "not"); break; }
                case "H": { String[] v = p[1].split(" "); System.out.println(StockHome.next(java.util.Arrays.asList(v[0].split(",")), new java.util.HashSet<>(java.util.Arrays.asList(v).subList(1, v.length)))); break; }   // R-764: "H all,homes gone gone"
                case "c": s = s.crashed(Long.parseLong(p[1])); break;
                case "C": s = s.crashed(Long.parseLong(p[1]), true); break;   // R-713: while the home screen was being made
                case "o": s = s.opened(Long.parseLong(p[1])); break;
                case "d": s = s.drewFrame(Long.parseLong(p[1])); break;
                case "q": System.out.println(s.safe(Long.parseLong(p[1])) ? "safe" : "home"); break;
                // 4.4 beta 3: «k at front now»: Android said the last process was killed for memory at «at», in front (1) or not (0), read now
                case "k": { String[] v = p[1].split(" "); s = s.lowMemoryKill(Long.parseLong(v[0]), "1".equals(v[1]), Long.parseLong(v[2])); break; }
                case "x": s = s.cleared(); break;
                // R-713 to R-715: «B t code boot» started in that start of the TV; «l» / «r» the home was left / came back; «v» it lived its minute; «u since now» it stopped answering; «f» Android says the last end was
                // fine; «a until» repaired: one try, light until then; «b t» bare?, «g t» light?; «n boot wall on» the clock's base; «N base» keeps it
                case "B": { String[] v = p[1].split(" "); s = s.started(Long.parseLong(v[0]), Long.parseLong(v[1]), Long.parseLong(v[2])); break; }
                case "l": s = s.left(true); break;
                case "r": s = s.left(false); break;
                case "v": s = s.lived(); break;
                case "u": { String[] v = p[1].split(" "); s = s.stuck(Long.parseLong(v[0]), Long.parseLong(v[1])); break; }
                case "D": { String[] v = p[1].split(" "); s = s.stuck(Long.parseLong(v[0]), Long.parseLong(v[1]), true); break; }   // R-754: and it never drew
                case "f": s = s.lastEndWasFine(); break;
                case "a": s = s.again(Long.parseLong(p[1])); break;
                case "b": System.out.println(s.bare(Long.parseLong(p[1])) ? "bare" : "whole"); break;
                case "g": System.out.println(s.light(Long.parseLong(p[1])) ? "light" : "full"); break;
                case "n": { String[] v = p[1].split(" "); System.out.println(s.baseFor(Long.parseLong(v[0]), Long.parseLong(v[1]), Long.parseLong(v[2]))); break; }
                case "N": s = s.on(Long.parseLong(p[1])); break;
                case "p": s = CrashLoop.parse(p[1].replace("|", "\n")); break;
                default: System.out.println(s.text().replace("\n", "|"));
            }
        }
    }
}
