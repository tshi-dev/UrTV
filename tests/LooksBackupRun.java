package sa.urtv.home;
import java.util.*;
/** For tests/looks_keep_test.py (R-1115): the home's own backup rule between two TVs' settings, as BackupActivity runs it. older: a file made before it knew a look's notes. */
public final class LooksBackupRun {
  static final String NOTES = "presetBefore|presetApplied|presetMine_[^\" ]*|settingsStyleBefore|homePanelNever|partsByLook";
  /** then, now: SettingsCopyRule's text of the TV the file is made on and of the one it comes back to; what the screensaver is sent */
  public static String copy(String then, String now, boolean older) {
    Map<String, Map<String, ?>> from = new LinkedHashMap<>(), here = new LinkedHashMap<>();
    from.put(BackupRule.SAVER, BackupRule.fromCopy(then)); here.put(BackupRule.SAVER, BackupRule.fromCopy(now));
    String file = BackupRule.encode(from, "", "4.4");
    if (older) file = file.replaceAll(",\\s*\"(" + NOTES + ")\":\\[\"[a-z]\",(\"[^\"]*\"|true|false)\\]", "").replaceAll("(?<=[ \"])(" + NOTES.replace("[^\" ]*", "\\*") + ") ", "");
    BackupRule.Read r = BackupRule.decode(file);
    if (!r.ok() || older && file.matches("(?s).*(presetBefore|presetApplied|presetMine_).*")) throw new IllegalStateException(r.error + " " + file);
    return BackupRule.toCopy(BackupRule.toWrite(BackupRule.changes(here, r), BackupRule.SAVER));
  }
  /** a value of the screensaver's settings that a file carries */
  public static boolean takes(String key, Object v) { return BackupRule.typeOf(BackupRule.SAVER, key) == 's' && BackupRule.safe('s', v); }
  /** the confirm screen's lines for the same */
  public static String lines(String then, String now) {
    Map<String, Map<String, ?>> from = new LinkedHashMap<>(), here = new LinkedHashMap<>();
    from.put(BackupRule.SAVER, BackupRule.fromCopy(then)); here.put(BackupRule.SAVER, BackupRule.fromCopy(now));
    return BackupRule.summary(BackupRule.changes(here, BackupRule.decode(BackupRule.encode(from, "", "4.4"))), true).toString();
  }
}
