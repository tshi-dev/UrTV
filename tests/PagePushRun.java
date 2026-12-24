package sa.urtv.screensaver;

/** For tests/page_push_test.py: arguments in pairs (shown, now); for each pair PagePush.script's answer, «-» for null, one per line; after «khatma» each address as PagePush.screen makes it, and after «only» in pairs whether nothing but the khatma changed. */
public final class PagePushRun {
    public static void main(String[] args) {
        if (args.length > 0 && args[0].equals("khatma")) { for (int i = 1; i < args.length; i++) System.out.println(PagePush.screen(args[i])); return; }
        if (args.length > 0 && args[0].equals("only")) { for (int i = 1; i + 1 < args.length; i += 2) System.out.println(PagePush.khatmaOnly(args[i], args[i + 1])); return; }
        for (int i = 0; i + 1 < args.length; i += 2) {
            String s = PagePush.script(args[i], args[i + 1]);
            System.out.println(s == null ? "-" : s);
        }
    }
}
