package sa.urtv.screensaver;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

/** For tests/countdown_text_test.py: CountdownText.java on tests/countdown_text_cases.tsv (date, name -> the row; «more LIST» -> the list as it is kept and the salary's day). */
public final class CountdownTextRun {
    public static void main(String[] args) throws IOException {
        StringBuilder out = new StringBuilder();
        for (String line : Files.readAllLines(Paths.get(args[0]), StandardCharsets.UTF_8)) {
            if (line.isEmpty() || line.startsWith("#")) continue;
            String[] f = line.split("\t", -1);
            out.append(f[0].startsWith("more ") ? CountdownText.more(f[0].substring(5)) + "/" + (CountdownText.more(f[0].substring(5)) == null ? 0 : CountdownText.salary(CountdownText.more(f[0].substring(5)))) : CountdownText.label(f[0], f[1])).append('\n');
        }
        System.out.write(out.toString().getBytes(StandardCharsets.UTF_8));
        System.out.flush();
    }
}
