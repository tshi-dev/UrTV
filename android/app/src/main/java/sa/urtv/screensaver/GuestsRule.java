package sa.urtv.screensaver;

/**
 * «وضع الضيوف»: what a guest may see. THE ONE PLACE where it is decided: every card, every word the screensaver's settings send to the pages (KEYS), and every page,
 * button, row and notice of our apps (PLACES), each with STAYS, PARTLY or HIDDEN. tests/guests_rule_test.py gathers them from the code and fails when one has no line here,
 * and at run time a word with no line is left out, never shown. It is a mask over what the pages are opened with: nothing of the person's settings is read here or written,
 * so the end of the mode is the home as it was. No Android in here; the file is the same in both apps but its package.
 */
final class GuestsRule {
    private GuestsRule() { }

    static final String STAYS = "stays", PARTLY = "partly", HIDDEN = "hidden";

    /** {card, decision, why}: the page's CARD_KINDS and the settings' PANELS */
    static final String[][] CARDS = {
        {"shows", STAYS, "the week's episodes"}, {"prayers", STAYS, "prayer times"}, {"forecast", STAYS, "weather"}, {"hourly", STAYS, "weather"},
        {"prayerrow", STAYS, "prayer times"}, {"nextprayer", STAYS, "prayer times"}, {"matches", STAYS, "matches"}, {"nextmatch", STAYS, "matches"},
        {"matchday", STAYS, "matches"}, {"livenow", STAYS, "matches"}, {"minitable", STAYS, "matches"}, {"nextmatches", STAYS, "matches"},
        {"yesterday", STAYS, "matches"}, {"weekend", STAYS, "matches"}, {"cuppath", STAYS, "matches"}, {"formula", STAYS, "races"}, {"national", STAYS, "matches"},
        {"verse", STAYS, "Quran"}, {"hadith", STAYS, "hadith"}, {"wisdom", STAYS, "sayings"}, {"adhkar", STAYS, "adhkar"}, {"year", STAYS, "the year's days"},
        {"smart", STAYS, "it turns between matches, prayer times, adhkar and weather only"}, {"fasting", STAYS, "fasting days"},
        {"countdown", PARTLY, "Ramadan, the Eids and the national days stay; the salary, the citizen account, the school break and the own date go (cd, cdname, cdmore)"},
        {"khatma", HIDDEN, "the family's names"},
        {"stocks", HIDDEN, "the person's own shares"}, {"tasks", HIDDEN, "the person's tasks"}, {"today", HIDDEN, "their day, with their tasks in it"},
        {"album", HIDDEN, "their own photos"}, {"none", STAYS, "no card"},
    };

    /** {word of the page's address, decision, why}; the ones that name cards are PARTLY: the hidden cards leave the list */
    static final String[][] KEYS = {
        // whose they are
        {"tasks", HIDDEN, "the open tasks"}, {"rem", HIDDEN, "the reminders"}, {"taskspill", HIDDEN, "said again as off"}, {"stocks", HIDDEN, "the shares chosen"},
        {"stkchg", HIDDEN, "how the shares are written"}, {"own", HIDDEN, "their own photos"}, {"ownmode", HIDDEN, "their own photos"}, {"owndark", HIDDEN, "their own photos"},
        {"albummode", HIDDEN, "the album"}, {"albumdate", HIDDEN, "the album"}, {"albumtitle", HIDDEN, "the album"}, {"albumfit", HIDDEN, "the album"}, {"albumsize", HIDDEN, "the album"},
        {"cd", HIDDEN, "their own date"}, {"cdname", HIDDEN, "its name"}, {"cdmore", HIDDEN, "the salary, the citizen account, the school break"},
        {"khatma", HIDDEN, "the family's names and their parts"},
        {"school", HIDDEN, "the children's morning"},
        {"rows", STAYS, "the apps by kind under the favourites"}, {"ask", HIDDEN, "a question for the owner"}, {"citynote", HIDDEN, "a note for the owner"},
        // the cards
        {"panel", PARTLY, "a hidden card gives its place to the verse"}, {"panel2", PARTLY, "without the hidden cards"}, {"home_panel", PARTLY, "without the hidden cards"},
        // the place, the look and what is the same for everybody
        {"city", STAYS, "weather and prayer"}, {"lat", STAYS, "weather and prayer"}, {"lon", STAYS, "weather and prayer"}, {"tz", STAYS, "the clock"},
        {"teams", STAYS, "matches"}, {"events", STAYS, "matches"}, {"leagues", STAYS, "matches"}, {"lgn", STAYS, "the leagues' names"}, {"tour", STAYS, "matches"}, {"tourx", STAYS, "matches"},
        {"mtoday", STAYS, "matches"}, {"mbig", STAYS, "matches"}, {"fbhide", STAYS, "matches"}, {"ko", STAYS, "matches"}, {"kogoal", STAYS, "matches"}, {"koend", STAYS, "matches"},
        {"national", STAYS, "matches"}, {"week", STAYS, "the card beside the clock"}, {"genres", STAYS, "episodes"}, {"langs", STAYS, "episodes"}, {"shows", STAYS, "episodes"},
        {"minrating", STAYS, "episodes"}, {"photos", STAYS, "how often the photo turns"}, {"place", STAYS, "where one of our photos was taken"}, {"kahf", STAYS, "Friday's reminder"}, {"packs", STAYS, "our photo packs"}, {"ours", STAYS, "our photos"},
        {"walldim", STAYS, "look"}, {"nightdim", STAYS, "look"}, {"nightpics", STAYS, "look"}, {"digits", STAYS, "look"}, {"clock", STAYS, "look"}, {"lang", STAYS, "language"},
        {"versemin", STAYS, "verse"}, {"versekind", STAYS, "verse"}, {"seconds", STAYS, "clock"}, {"clockoff", STAYS, "a TV whose clock is far from right"}, {"clear", STAYS, "look"}, {"lowram", STAYS, "a weak TV"}, {"midram", STAYS, "a weak TV"},
        {"backexit", STAYS, "the Back key"}, {"backsaver", STAYS, "the Back key"}, {"backtwice", STAYS, "the Back key"}, {"homepass", STAYS, "how the screensaver opens"}, {"occasion", STAYS, "occasions"}, {"datenum", STAYS, "date"},
        {"searchpill", STAYS, "a button"}, {"cardstyle", STAYS, "look"}, {"formstyle", STAYS, "look"}, {"csize", STAYS, "look"}, {"islam", STAYS, "look"}, {"sit", STAYS, "the size of the words"}, {"icons", STAYS, "look"}, {"ccorner", STAYS, "look"}, {"sidecards", STAYS, "weather and matches"},
        {"off", STAYS, "the parts that are off"}, {"design", STAYS, "look"}, {"bar", STAYS, "look"}, {"barat", STAYS, "look"}, {"wx", STAYS, "weather"}, {"wxmore", STAYS, "weather"},
        {"adhanbar", STAYS, "adhan"}, {"adhanlead", STAYS, "adhan"}, {"maghribcount", STAYS, "adhan"}, {"iftar", STAYS, "the iftar's countdown"}, {"cannon", STAYS, "the iftar's cannon"}, {"suhoor", STAYS, "the countdown before the imsak"}, {"taraweeh", STAYS, "the mosque's time"}, {"duaadhan", STAYS, "adhan"}, {"prayerbar", STAYS, "prayer times"}, {"sunrise", STAYS, "prayer times"},
        {"adj", STAYS, "prayer times"}, {"pm", STAYS, "prayer times"}, {"hijri", STAYS, "date"}, {"nohijri", STAYS, "date"}, {"months", STAYS, "date"}, {"yearstrip", STAYS, "the year's days"},
        {"nline", STAYS, "the night's last third"}, {"gold", STAYS, "the price of gold"}, {"goldcc", STAYS, "the price of gold"}, {"markets", STAYS, "public prices"},
        {"mkstyle", STAYS, "public prices"}, {"mkbar", STAYS, "public prices"}, {"clocksize", STAYS, "look"}, {"clockface", STAYS, "look"}, {"slot", STAYS, "the bottom line; its countdown is an occasion then"},
        {"clean", STAYS, "the simple mode"}, {"kids", STAYS, "kids mode"}, {"videos", STAYS, "a button of the home"},
        {"eid", STAYS, "the Eid is everybody's; the greeting has no name and no photos of theirs then"}, {"eidoff", STAYS, "an Eid whose greeting was turned off"}, {"eidsaid", STAYS, "the day of the Eid"}, {"takbeer", STAYS, "the Eid's takbeer after the prayer: everybody's"},
        {"asr", STAYS, "prayer times"}, {"ayah", STAYS, "the screensaver's verse"}, {"ng", STAYS, "look"}, {"stocks_page", STAYS, "which parts the markets' page has"},
        // what the home adds to the address of its cards
        {"widget", STAYS, "the home's page"}, {"glass", STAYS, "look"}, {"pageglass", STAYS, "look"}, {"letters", STAYS, "the size of the words"}, {"tap", STAYS, "every card is a button"},
        {"sport", STAYS, "matches"}, {"open", STAYS, "matches: the table, the choice of a team"},
    };

    /**
     * {place, decision, why}. "page:" an activity (a HIDDEN one is closed as it opens: Front), "pill:" a button of the home's top row, "row:" what stands under the
     * favourites, "control:" a row of the control centre, "phone:" what the phone page may ask of the TV, "notice:" what comes over a screen by itself, "alarm:" a receiver.
     */
    static final String[][] PLACES = {
        // ---- the home app's pages
        {"page:MainActivity", PARTLY, "the guests' screen; behind it the home without what is hidden here"},
        {"page:TasksActivity", HIDDEN, "tasks"}, {"page:TaskReminderActivity", HIDDEN, "tasks"}, {"page:MarketsActivity", HIDDEN, "their shares and what they hold of them"},
        {"page:MessageActivity", HIDDEN, "messages and drawings from the phone"}, {"page:PhotoAddActivity", HIDDEN, "their own photos"}, {"page:ShowActivity", PARTLY, "a guest's own photos from their phone, after a yes on the TV; the family's never (ShowRule.closed)"}, {"page:WatchNextActivity", HIDDEN, "continue watching"},
        {"page:KhatmaActivity", HIDDEN, "the family's names and their parts; from the phone too (KhatmaPhone)"},
        {"page:TurnActivity", HIDDEN, "the family's names, and whose turn it is; the phone does not say it either (WatchPhone)"},
        {"page:RamadanActivity", STAYS, "settings"},
        {"page:SchoolActivity", HIDDEN, "the children's days, their names and when the house leaves"},
        {"page:AsleepActivity", STAYS, "the quiet of the house, nothing of the family"},
        {"page:GuestsActivity", STAYS, "the mode's own page (the family PIN when one is set)"},
        {"page:AllAppsActivity", STAYS, "the apps"}, {"page:MatchesActivity", STAYS, "matches"}, {"page:VideosActivity", STAYS, "our list, the same on every TV"}, {"page:ZadhmActivity", STAYS, "an app's page"},
        {"page:tilawah.MainActivity", STAYS, "Quran and adhan"}, {"page:tilawah.SurahActivity", STAYS, "Quran"}, {"page:tilawah.PlayerActivity", STAYS, "Quran"},
        {"page:tilawah.BlackScreenActivity", STAYS, "Quran"}, {"page:tilawah.QuietActivity", STAYS, "adhan"}, {"page:tilawah.PrayerSoundActivity", STAYS, "adhan"},
        {"page:tilawah.AdhanVolumeActivity", STAYS, "adhan"}, {"page:tilawah.IqamaActivity", STAYS, "adhan"}, {"page:tilawah.MaghribActivity", STAYS, "adhan"}, {"page:tilawah.DuaActivity", STAYS, "adhkar"},
        {"page:tilawah.AudioActivity", HIDDEN, "their own sound files"}, {"page:tilawah.AdhanPhoneActivity", HIDDEN, "the names of their phones"}, {"page:tilawah.LaterActivity", HIDDEN, "their own recordings"}, {"page:tilawah.AdhanActivity", STAYS, "adhan"},
        {"page:SafeActivity", STAYS, "the way back when the home cannot start"}, {"page:UpdateActivity", STAYS, "updates"}, {"page:ReportActivity", STAYS, "a report"},
        {"page:WhatsNewActivity", STAYS, "news of an update"}, {"page:ExtrasActivity", STAYS, "settings"}, {"page:SuggestedAppsActivity", STAYS, "apps"},
        {"page:InstallPlayerActivity", STAYS, "apps"}, {"page:InstallSaverActivity", STAYS, "apps"}, {"page:IconEditorActivity", STAYS, "settings"}, {"page:DockActivity", STAYS, "settings"},
        {"page:InputNamesActivity", STAYS, "settings"}, {"page:TeachKeyActivity", STAYS, "settings"}, {"page:FamilyDnsActivity", STAYS, "settings"}, {"page:PhoneActivity", STAYS, "settings; from the guests' screen only their own photos (guestDoor)"},
        {"page:BackupActivity", STAYS, "settings"}, {"page:CleanActivity", STAYS, "settings"}, {"page:TvCleanActivity", HIDDEN, "which apps the family opened, and it closes them"}, {"page:LayoutsActivity", STAYS, "settings"}, {"page:CountdownActivity", STAYS, "settings"}, {"page:EidActivity", STAYS, "settings"}, {"page:EidGiftsActivity", HIDDEN, "what the family wrote for its children"}, {"page:KidsTimeActivity", STAYS, "the parents' page, behind its PIN"}, {"page:WatchTimeActivity", STAYS, "how long the TV stays on (the family PIN for the children's)"},
        {"page:CardsActivity", STAYS, "settings"}, {"page:ParentalActivity", STAYS, "settings"}, {"page:setup.SetupActivity", STAYS, "settings"}, {"page:setup.TrialActivity", STAYS, "settings"},
        {"page:setup.DoorActivity", STAYS, "the TV's own home"}, {"page:setup.RescueActivity", STAYS, "the TV's own home"}, {"page:setup.FallbackHomeActivity", STAYS, "the TV's own home"},
        {"page:setup.FactoryActivity", STAYS, "settings"},
        // ---- the screensaver app's pages: the screensaver without the hidden words, the games, the settings
        {"page:HomeSaverActivity", PARTLY, "the screensaver without the hidden words"},
        {"page:YourTvHubActivity", STAYS, "the games' door"}, {"page:SettingsActivity", STAYS, "settings"}, {"page:StartActivity", STAYS, "settings"}, {"page:LookPanelActivity", STAYS, "settings"},
        {"page:PhotoPacksActivity", STAYS, "settings"}, {"page:AppearanceActivity", STAYS, "settings"}, {"page:LeaguesActivity", STAYS, "settings"}, {"page:UpdateCover", STAYS, "updates"},
        {"page:NumbersActivity", HIDDEN, "the family's names and their numbers; the games count nothing then"},
        {"page:SupportActivity", HIDDEN, "for the owner"}, {"page:QuizGamesActivity", STAYS, "games"}, {"page:PlayPickActivity", STAYS, "games"}, {"page:TakkaActivity", STAYS, "an app's page"}, {"page:GamePacksActivity", STAYS, "games"},
        {"page:QuizActivity", PARTLY, "a game: the family's kept names are not shown"}, {"page:KhanatActivity", PARTLY, "a game"}, {"page:MissingWordActivity", PARTLY, "a game"},
        {"page:EngineGameActivity", PARTLY, "a game"}, {"page:ForeheadActivity", PARTLY, "a game"}, {"page:AuthorActivity", PARTLY, "a game"}, {"page:ClosestActivity", PARTLY, "a game"},
        {"page:LiarActivity", PARTLY, "a game"}, {"page:EmojiActivity", PARTLY, "a game"}, {"page:LinkActivity", PARTLY, "a game"}, {"page:NightActivity", PARTLY, "a game"},
        {"page:GuessActivity", PARTLY, "a game"}, {"page:DrawActivity", PARTLY, "a game"}, {"page:QuranVerseActivity", PARTLY, "a game"}, {"page:QuranReciterActivity", PARTLY, "a game"},
        {"page:WhoSaidActivity", PARTLY, "a game"}, {"page:MathActivity", PARTLY, "a game"}, {"page:LogicActivity", PARTLY, "a game"}, {"page:PenaltyActivity", PARTLY, "a game"}, {"page:OddOneActivity", PARTLY, "a game"},
        {"page:CharadesActivity", PARTLY, "a game"}, {"page:LetterHiveActivity", PARTLY, "a game"}, {"page:Word5Activity", PARTLY, "a game"}, {"page:DominoActivity", PARTLY, "a game"},
        // ---- the home's top row
        {"pill:inputs", STAYS, "the TV's inputs"}, {"pill:tasks", HIDDEN, "tasks"}, {"pill:tilawah", STAYS, "Quran and adhan"}, {"pill:center", STAYS, "the control centre"}, {"pill:clean", HIDDEN, "for the owner"},
        {"pill:kidsExit", STAYS, "the way out of kids mode"}, {"pill:markets", HIDDEN, "their shares and what they hold of them"}, {"pill:matches", STAYS, "matches"}, {"pill:videos", STAYS, "our list, the same on every TV"},
        {"pill:phone", HIDDEN, "the phones' names"}, {"pill:search", STAYS, "search"}, {"pill:update", HIDDEN, "for the owner"}, {"pill:bell", HIDDEN, "for the owner"},
        // ---- under and beside the favourites
        {"row:favourites", STAYS, "the apps"}, {"row:apps", STAYS, "the apps"}, {"row:kinds", STAYS, "the apps by kind"}, {"row:watchnext", HIDDEN, "continue watching"},
        {"row:greeting", PARTLY, "without the name"}, {"row:wallpaper", PARTLY, "our photos, never their own"}, {"row:nowplaying", STAYS, "the surah that plays"},
        {"row:snapshot", HIDDEN, "the home's last picture, drawn at a start"},
        {"row:onstart", HIDDEN, "nothing opens by itself with guests there, and no box says its name"},
        // ---- the control centre
        {"control:net", STAYS, "settings"}, {"control:bluetooth", STAYS, "settings"}, {"control:sound", STAYS, "sound"}, {"control:adhan", STAYS, "adhan"}, {"control:speed", STAYS, "speed"},
        {"control:sleep", STAYS, "sleep"}, {"control:off", STAYS, "power"}, {"control:black", STAYS, "Quran"}, {"control:mirror", STAYS, "mirroring"}, {"control:saver", STAYS, "the screensaver"},
        {"control:city", STAYS, "settings"}, {"control:games", STAYS, "games"}, {"control:matches", STAYS, "matches"}, {"control:settings", STAYS, "settings"}, {"control:update", STAYS, "updates"}, {"control:tv", STAYS, "settings"},
        {"control:restart", STAYS, "power"}, {"control:apps", STAYS, "settings"}, {"control:guests", STAYS, "the mode itself"}, {"control:asleep", STAYS, "a guest's house sleeps too"},
        {"control:room", HIDDEN, "the shape of the family's home: chosen when the mode is over (MainActivity.roomy)"},
        // ---- the phone page, whose phone the owner allowed
        {"phone:@tasks", HIDDEN, "tasks on the TV"}, {"phone:@saver", STAYS, "the screensaver"}, {"phone:@inputs", STAYS, "the inputs"}, {"phone:@settings", STAYS, "settings"},
        {"phone:@listen", STAYS, "Quran and adhan"}, {"phone:@parental", STAYS, "the family lock"}, {"phone:@guests", STAYS, "the mode itself"},
        {"phone:screensaver", STAYS, "the screensaver"}, {"phone:sleep_cancel", STAYS, "sleep"}, {"phone:message", HIDDEN, "a message on the TV's screen"}, {"phone:draw", HIDDEN, "a drawing on the TV's screen"},
        // ---- what comes by itself
        {"notice:ReminderCard", HIDDEN, "a reminder: one line without its words comes instead"}, {"notice:DuaCard", STAYS, "adhkar"}, {"notice:TakbeerCard", STAYS, "the Eid's takbeer is everybody's"}, {"notice:NowCard", STAYS, "the surah that plays"}, {"notice:WatchNotice", STAYS, "how much of the time is left"},
        {"notice:AdhanBar", STAYS, "adhan"}, {"notice:KickoffOverlay", STAYS, "matches"}, {"notice:OverlayNotice", STAYS, "matches and the iqama"}, {"notice:HomeNotice", HIDDEN, "for the owner, said later"},
        {"notice:RoleNotice", HIDDEN, "for the owner, said later"}, {"notice:UpdateNotice", HIDDEN, "for the owner, said later"}, {"notice:BetaNotes", HIDDEN, "for the owner, said later"},
        {"notice:IconsNote", HIDDEN, "for the owner, said later"}, {"notice:LiteOffer", HIDDEN, "for the owner, said later"}, {"notice:ZadhmBanner", STAYS, "an app's line"},
        {"notice:HomeCard", PARTLY, "the cards above"}, {"notice:nudge", HIDDEN, "the home's strip for the owner, said later"}, {"notice:start", HIDDEN, "where to start, for the owner, said later"},
        // ---- the receivers of our apps
        {"alarm:ReminderReceiver", PARTLY, "one line without the reminder's words"}, {"alarm:KickoffReceiver", STAYS, "matches"}, {"alarm:tilawah.AdhanReceiver", STAYS, "adhan"}, {"alarm:tilawah.MaghribReceiver", STAYS, "adhan"},
        {"alarm:tilawah.IqamaReceiver", STAYS, "adhan"}, {"alarm:tilawah.DuaReceiver", STAYS, "adhkar"}, {"alarm:tilawah.MusicReceiver", STAYS, "Quran"}, {"alarm:StartApp$Later", STAYS, "counts the start, shows nothing"}, {"alarm:SleepReceiver", STAYS, "sleep"},
        {"alarm:SleepBootReceiver", STAYS, "sleep"}, {"alarm:DockReceiver", STAYS, "the computer's commands"}, {"alarm:SaverReceiver", STAYS, "the computer's commands"},
        {"alarm:A11yHeal", STAYS, "nothing on the screen"}, {"alarm:ExtrasReplaced", STAYS, "nothing on the screen"}, {"alarm:BootReceiver", STAYS, "nothing on the screen"},
        {"alarm:phone.PhoneInstallReceiver", STAYS, "updates"}, {"alarm:setup.SetupRevertReceiver", STAYS, "nothing on the screen"}, {"alarm:setup.RestOverReceiver", STAYS, "nothing on the screen"},
        {"alarm:setup.RescueBootReceiver", STAYS, "nothing on the screen"}, {"alarm:setup.SetupBootReceiver", STAYS, "nothing on the screen"}, {"alarm:setup.LedgerReceiver", STAYS, "nothing on the screen"}, {"alarm:setup.RescueHomeReceiver", STAYS, "the TV's own home"},
    };

    /** the decision for {@code key} in a table; null: nobody decided (then it is not shown) */
    static String decision(String[][] table, String key) {
        for (String[] r : table) if (r[0].equals(key)) return r[1];
        return null;
    }

    /** nobody decided, or it was decided against */
    static boolean hides(String[][] table, String key) {
        String d = decision(table, key);
        return d == null || HIDDEN.equals(d);
    }

    /** a page of ours the mode closes as it opens: {@code cls} is its class's full name; a page of another app is not ours to close */
    static boolean closes(String cls) {
        if (cls == null) return false;
        for (String app : new String[] {"sa.urtv.home.", "sa.urtv.screensaver."})
            if (cls.startsWith(app)) return HIDDEN.equals(decision(PLACES, "page:" + cls.substring(app.length())));
        return false;
    }

    /** "a,b,c" without the hidden cards; "" when nothing is left */
    static String cards(String csv) {
        StringBuilder b = new StringBuilder();
        if (csv != null) for (String k : csv.split(",")) if (!k.trim().isEmpty() && !hides(CARDS, k.trim())) b.append(b.length() > 0 ? "," : "").append(k.trim());
        return b.toString();
    }

    /** the home's cards ("a,b,c"; null: not said): without the hidden ones, "none" when that is all of them */
    static String panels(String csv) {
        if (csv == null) return null;
        String left = cards(csv);
        return left.isEmpty() ? "none" : left;
    }

    /**
     * The page's address, or its settings alone, as a guest may have them: only the words with a line in KEYS, and of those none that is hidden. A whole address keeps what
     * is before its «#». The tasks' button is said to be off, since a word left out would mean on.
     */
    static String strip(String address) {
        if (address == null) return null;
        int at = address.indexOf('#');
        StringBuilder b = new StringBuilder();
        for (String part : address.substring(at + 1).split("&")) {
            int eq = part.indexOf('=');
            String key = eq < 0 ? part : part.substring(0, eq);
            if (key.isEmpty() || hides(KEYS, key)) continue;
            if (PARTLY.equals(decision(KEYS, key))) {
                String left = cards(eq < 0 ? "" : part.substring(eq + 1));
                if (left.isEmpty()) left = "panel".equals(key) ? "verse" : "none";
                part = key + "=" + left;
            }
            b.append(b.length() > 0 ? "&" : "").append(part);
        }
        b.append(b.length() > 0 ? "&" : "").append("taskspill=0");
        return address.substring(0, at + 1) + b;
    }

    // ---------------------------------------------------------------- the morning after

    /** the question comes from six in the morning, and never sooner than four hours after the mode began (guests who came before dawn are still there) */
    static final int MORNING = 6;
    static final long STAY_MS = 4 * 3600_000L;

    /** when the one question of a mode that began at {@code since} is due: the first six in the morning at least four hours later, in the city's time */
    static long askAt(long since, java.util.TimeZone tz) {
        java.util.Calendar c = java.util.Calendar.getInstance(tz);
        c.setTimeInMillis(since + STAY_MS);
        boolean later = c.get(java.util.Calendar.HOUR_OF_DAY) >= MORNING && !(c.get(java.util.Calendar.HOUR_OF_DAY) == MORNING && c.get(java.util.Calendar.MINUTE) == 0);
        c.set(java.util.Calendar.HOUR_OF_DAY, MORNING);
        c.set(java.util.Calendar.MINUTE, 0);
        c.set(java.util.Calendar.SECOND, 0);
        c.set(java.util.Calendar.MILLISECOND, 0);
        if (later) c.add(java.util.Calendar.DAY_OF_MONTH, 1);
        return c.getTimeInMillis();
    }

    /** «الضيوف راحوا؟» now: once for a mode that is still on the next morning; a clock that was not set when it began (before 2020) is not a morning after */
    static boolean asks(boolean on, long since, boolean asked, long now, java.util.TimeZone tz) {
        return on && !asked && since > 1_577_836_800_000L && now >= askAt(since, tz);
    }

    // ---------------------------------------------------------------- the family PIN

    /** what the PIN is asked for while the mode is on, whatever the owner had locked before (ParentalPolicy's names): our settings and the TV's, its network, and our settings app's own tile */
    private static final String[] LOCKS = {"@urtv", "@tvsettings", "@wifi", "sa.urtv.screensaver"};

    /** the ones of these targets that ask for the PIN: starting the screensaver ("@saver" with its app) stays free, a guest may */
    static java.util.List<String> locks(String... targets) {
        java.util.List<String> all = java.util.Arrays.asList(targets), out = new java.util.ArrayList<>();
        for (String t : LOCKS) if (all.contains(t) && !(t.startsWith("sa.") && all.contains("@saver"))) out.add(t);
        return out;
    }
}
