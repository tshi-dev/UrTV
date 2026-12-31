package sa.urtv.screensaver;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.provider.Settings;

import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * The screensaver's settings from ADB, for agents (people use SettingsActivity). Only the shell can send
 * these: the manifest requires android.permission.DUMP. optimize/saver.sh wraps them.
 *
 *   am broadcast -n sa.urtv.screensaver/.SaverReceiver -a sa.urtv.screensaver.GET
 *   am broadcast -n sa.urtv.screensaver/.SaverReceiver -a sa.urtv.screensaver.CITIES
 *   am broadcast -n sa.urtv.screensaver/.SaverReceiver -a sa.urtv.screensaver.SET
 *       [--es city 'الرس'] [--es lat 25.86 --es lon 43.49 --es tz Asia/Kuwait]   (tz is needed for a place that is not in the list) [--es teams '136013:Al-Hilal,150643:Al-Zulfi']
 *       [--es panel prayers] [--es panel2 hourly|none] [--es home_panel prayers,hourly,verse|none] [--es greeting on|off] [--es matchestoday on|off] [--es matchbig on|off] [--es nightline off|mid|third] [--es duaadhan on|off] [--es goldcard off|with|only] [--es teamcap 40|80|0] [--es greetingname NAME|off] [--es homephotos same|own] [--es homepacks id,id|none] [--es homeours on|off] [--es albummode seconds|ten|minute] [--es albumtitle on|off] [--es albumfit fit|fill] [--es albumsize normal|tall] [--es cleartext on|off] [--es photoplace on|off] [--es kahf on|off] [--es looksync on|off] [--es surface quick|cards|tray:30..100:look|glass|graphite] [--es accent amber|gold|green|teal|sky|violet|rose|coral|default] [--es baropacity 30..100] [--es walldim 0..90] [--es focusstyle solid|frame|glow] [--es albummode seconds|minute] [--es albumdate on|off] [--es pillshidden markets,matches,center|none] [--es listenpill on|off] [--es updatebell on|off] [--es watchnext on|off] [--es appearance dark|light|auto] [--es look glass|graphite|navy|clean] [--es homelayout classic|couch|football] [--es favbar 5|6|7|8|all] [--es pagesdark on|off] [--es adhanbar on|off] [--es yearstrip on|off] [--es minrating 7]
 *       [--es sunrise on|off] [--es prayerbar on|off] [--es wxmore on|off] [--es months default|levant] [--es verse day|3|10] [--es versekind both|verse|hadith] [--es seconds on|off] [--es backexit press|hold|three] [--es occasion on|off] [--es nightdim on|off] [--es nightpics on|off] [--es taskspill on|off] [--es backsaver on|off] [--es homepass on|off] [--es genres Drama,Comedy] [--es langs English]
 *       [--es photos 30] [--es idle 10] [--es digits hindi|latin] [--es hijrioffset -2..2] [--es hijriline on|off] [--es clock24 on|off] [--es ramtier low|mid|normal|auto] [--es lite auto|on|off] [--es lang ar|en]
 *       [--es design info|clean|big|frame|dayline] [--es bar none|prayers|slot|weather] [--es barat bottom|clock] [--es wx auto|usual|clock|corner|off]
 *       [--es cardstyle current|dark1|glass1|dark3|glass3|boxes] [--es formstyle dots|boxes|boxes-letters] [--es national auto|off] [--es scenepacks saudi,couch] [--es scenestay 10|20|60|300] [--es scenetime on|off] [--es sceneweather on|off] [--es background photos|scenes] [--es clock plain|glass] [--es appsstyle frame|zoom] [--es couch on|off]
 *       [--es markets tasi,gold,btc] [--es mkstyle arrows|prices] [--es mkbar on|off] [--es clocksize large|medium|small] [--es clockface digits|hands] [--es stocks 2222,1120,AAPL] [--es stkchg pct|amount]
 *       [--es leagues 'Saudi-Arabian Pro League,NBA']
 *       [--es prayermethod jafari|gulf|auto]   («طريقة الحساب»: auto = the country's own, gulf = the Gulf method for any place, jafari = Shia Ithna-Ashari)
 *       [--es prayeradj on|off] [--es adj_fajr +2 --es adj_dhuhr 0 --es adj_asr 0 --es adj_maghrib -1 --es adj_isha 0]   («تعديل وقت الصلاة», minutes -20..20)
 *       [--es slot matches|weather|fasting|countdown|markets|none] [--es countdown 2026-12-01|school|clear --es cdname 'رحلة الصيف'] [--es cdmore salary,citizen,school|none]
 *   am broadcast -n sa.urtv.screensaver/.SaverReceiver -a sa.urtv.screensaver.UPDATE
 *   am broadcast -n sa.urtv.screensaver/.SaverReceiver -a sa.urtv.screensaver.TASKS
 *       --es op list | add --es text 'نص' | done --ei n 1 | del --ei n 1 | clear
 *   am broadcast -n sa.urtv.screensaver/.SaverReceiver -a sa.urtv.screensaver.PHOTOS
 *       --es op list | add --ei size BYTES | add --ei size BYTES --es path /data/local/tmp/urtv-own/in.jpg | del --ei n 1 | clear | mode --es mode mix|only
 *
 * updatechannel = latest (the default), beta («النسخ التجريبية») or next: where «تحديث تلفزيوني» (the TV's screen and the phone page) and the newest-version line read the
 * version and the APKs, the apk-latest or the apk-next release. For TESTING an update only, set by agents; no screen shows it, the settings export leaves
 * it out, and every signature, newer-version and permission check is the same.
 * leagues = whole leagues (Prefs.LEAGUES, up to Prefs.MAX_LEAGUES; the English or the Arabic name; "" = none): every game of every
 * club in them joins the followed teams' games.
 * PHOTOS = «صوري», the owner's own photos (Own, up to 10; optimize/photos.sh): "add" keeps the photo the shell just wrote
 * through ConfigProvider (.../own-in), or, with path, one in /data/local/tmp/urtv-own/ (only where the app may read it);
 * mode = mix (they join ours, as always) or only.
 * appearance = «المظهر ← الإضاءة» of the home screen: dark (the default), light, or auto (light from sunrise until Maghrib in the city).
 * look = «المظهر ← الشكل» of all our screens: glass (the default), graphite, navy or clean.
 * listenpill = the «تلاوة وأذان» button on the home screen (on, the default, or off: only the button goes, the adhan and the Quran stay).
 * matchestoday = the «المباريات» card shows only today's games, in the city's day (on), or the week's as always (off, the default).
 * pagesdark = the home's markets and matches pages in the dark look (on, the default) or in the home's look (off).
 * watchnext = «كمّل المشاهدة» under the home screen's favourites (on, the default, or off); it needs the home app's TV listings permission.
 * homerows = 4.4 «صفوف تحت المفضلة»: ▼ past the favourites shows rows of the apps by kind (on or off; until chosen: on in «رَحب», off in our first look).
 * updatebell = the «جرس التحديثات» on the home screen (on, the default, or off: only the bell goes; it shows only while the Play Store has updates waiting).
 * greetingname = a name after the home's greeting («صباح الخير، علاء»), at most 30 letters on one line, or off (the default: the greeting alone).
 * greeting = the greeting and the weather line above the home screen's clock (on, the default, or off: the plain good-morning).
 * favbar = how many favourites the home's tray shows whole at once: 5 (the default) to 10, or all (every favourite, up to 10, all whole: no scrolling). 4.3.1: 9 and 10 are whole sizes again (smaller tiles).
 * yearstrip = the slim year strip under the screensaver's clock (on, or off, the default).
 * sunrise, prayerbar, wxmore = on or off (the default): the sunrise after Fajr in the prayer panel, the bar under it, the humidity and wind.
 * months = default («أكتوبر») or levant («تشرين الأول»), the Gregorian month's names on both screens.
 * occasion, nightdim, taskspill = on (the default, as always) or off: «المناسبة القادمة» at the bottom middle of the screensaver (the
 * countdown to Ramadan and the feasts), «تعتيم الليل» (the screensaver darker at night), the «المهام» button on the home screen.
 * ayah = on (the default) or off: «إظهار الآية والحديث», the ayah's and the hadith's area in the screensaver's designs (#ayah=0 when off).
 * nightpics = on or off (the default): «صور ليلية» (NightPics), dark pictures and soft words on the home and the screensaver from Isha to Fajr, in place of nightdim.
 * backtwice = on or off (the default): «رجوع مرتين يفتح شاشة التوقف», Back twice within a second on our home starts the screensaver
 * homepass = on or off (the default): «حركة فتح شاشة التوقف», from our home to the screensaver in one move: the photo stays and the clock grows into its place
 * backsaver = on or off (the default): «الرجوع يفتح شاشة التوقف», Back on our home starts the screensaver; the home follows it when it
 * changes (optimize/dock.sh backsaver sends it beside the home's own switch, so the row says what the home does).
 * verse = day (the default: a verse one day, a hadith the next) or 3 (a new one every 3 minutes): the verse-or-hadith card (QuoteEvery).
 * versekind = both (the default, as always), verse or hadith: what that card shows (VerseKind).
 * seconds = on or off (the default): «إظهار الثواني», the seconds on the screensaver's clock.
 * clockface = digits (the default) or hands: «شكل الساعة», a dial with hands on the screensaver and in «كنبة».
 * backexit = press (the default, as always), hold or three: «الخروج من تلفزيونك», how Back leaves our home where the TV keeps its own (HomeExit).
 * slot = what the bottom-left slot shows (Prefs.SLOTS). countdown = the date (YYYY-MM-DD) slot=countdown counts down to, or
 * "clear"; cdname = its name (up to 40 characters). cdmore = what the card counts to beside it: salary (the 27th; salary-25 = another day of
 * the month), citizen (the 10th), school (the next school break); "none" = nothing more.
 * national = auto (as always from now: the quiet green look on National Day, 21-25 September, and Founding Day, 20-24 February) or off.
 * cardstyle = the look of the card beside the clock (Prefs.CARD_STYLES; current is the plain card).
 * sidecards = off|a|b: «كنبة»'s side cards (4.4 beta 4, «b» by default since the owner's pick of 28 Nov 2026: Prefs.SIDE_CARDS_DEFAULT).
 * asr = «وقت العصر»: standard (the majority, the default) or hanafi.
 * nightline = «أوقات الليل»: a line under today's prayers, half of the night (mid) or its last third (third), from Maghrib to the next Fajr; off is the default.
 * iftar = «رمضان في البيت»: the countdown over the screen in the last minutes before Maghrib in Ramadan (off the default, 5 to 30); cannon = its one soft boom before that
 * adhan (off the default); suhoor = the same before the imsak, when the TV is on (off the default); taraweeh = the mosque's time, or isha.
 * duaadhan = «دعاء الوسيلة»: its card for a few minutes after the adhan, on the screensaver and the home; off is the default, never in kids mode.
 * goldcard = «الذهب بالعيار»: 24, 22, 21 and 18 in the stocks card, with the stocks (with) or alone (only), a gram in the city's currency.
 * matchbig = «تكبير مباراة فريقك»: a followed team's live game big and the card's other games under it; off (the default) shows it alone.
 * formstyle = «شكل آخر المباريات», a club's last five in the league's table (Prefs.FORM_STYLES; boxes-letters is the default).
 * cardsize = s|m|l, cardcorner = style|sharp|soft|round: «حجم البطاقات» and «زوايا البطاقات» (4.4 beta 4; m and style change nothing).
 * design = the screensaver's design (Prefs.SAVER_DESIGNS; info is the page as it always was); bar = a centred bar (none, prayers, slot: the left slot's
 * item, weather), barat = where it goes (bottom, clock: under the clock); wx = the weather's place (auto: as the design has it).
 * panel2 = «بطاقة ثانية», a second card beside the clock while it is small (SecondCard): one of the screensaver's cards but the
 * first one, or none (the default). Kept with any clock size; the page shows it only beside the small clock.
 * mkbar = the markets line at the top, on (default) or off (the weather stays; the list is kept); clocksize = the screensaver's clock.
 * markets = up to four of Prefs.MARKETS at the top left, in order; mkstyle = arrows only (as always) or the price and the day's change.
 * stocks_page = what the home's stocks page shows besides the list and the chart: line,companies (the default), one of them, or none.
 * stocks = the watchlist of the stocks card (panel stocks): up to Prefs.MAX_STOCKS Tadawul codes (4 digits) or US tickers.
 * stkchg = «تغيّر الأسهم»: every stock's change as a percentage (pct, the default) or an amount.
 * clock24 = «ساعة ٢٤»: every time of day as 24-hour (on) or 12-hour with ص and م (off, the default; ClockSetting).
 * lang = «اللغة»: ar (the default, as always) or en, the words and direction of both apps' screens, the page and the phone page (docs/ENGLISH.md).
 * digits = hindi (١٢٣, as always) or latin (123). photos = minutes between background photos, or 30s on a TV with 2 GB (PhotoInterval). idle = minutes before the TV starts the
 * screensaver (Prefs.IDLE_MINUTES): this is the system's screen_off_timeout, which a receiver (it runs as this
 * app, not as the shell) may write only when the app holds WRITE_SETTINGS; otherwise it says so and
 * optimize/saver.sh sets it from the shell instead (and then sends idlekept = the same minutes, only kept to put back at boot: IdleKeep, R-400).
 * Nothing changes unless the extra is given.
 *
 * The answer is in the "data" of am's output. Unknown values are refused with a message, nothing half-saved.
 */
public class SaverReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        Prefs p = new Prefs(c);
        String action = String.valueOf(i.getAction());
        switch (action) {
            case "sa.urtv.screensaver.GET":
                setResultData(describe(c, p));
                return;
            case "sa.urtv.screensaver.CITIES": {
                StringBuilder b = new StringBuilder();
                for (Cities.Region r : Cities.REGIONS) {
                    b.append(r.name).append(": ");
                    for (String[] city : r.cities) b.append(city[0]).append("، ");
                    b.setLength(b.length() - 2);
                    b.append('\n');
                }
                setResultData(b.toString().trim());
                return;
            }
            case "sa.urtv.screensaver.UPDATE": {
                final PendingResult pending = goAsync();   // a download: off the main thread
                final Context app = c.getApplicationContext();
                new Thread(() -> {
                    try { pending.setResultData("update: " + Updater.check(app, true)); }
                    finally { pending.finish(); }   // S5: the broadcast is finished even when the check throws
                }).start();
                return;
            }
            case "sa.urtv.screensaver.SET":
                setResultData(set(c, p, i));
                return;
            case "sa.urtv.screensaver.TASKS":
                setResultData(tasks(c, p, i));
                return;
            case "sa.urtv.screensaver.PHOTOS":
                setResultData(photos(c, p, i));
                return;
            default:
                setResultData("error: unknown action " + action);
        }
    }

    /** The name is a built-in city, in full or as the short form that fits only one. */
    private static boolean inList(String name) {
        for (Cities.Region r : Cities.REGIONS) for (String[] x : r.cities) if (x[0].equals(name)) return true;
        return CityMatch.find(name).size() == 1;
    }

    /** The one place a setting is checked and saved: the ADB receiver and the launcher's phone control (ConfigProvider.call) both come here. */
    /** R-1561: the look's five choices as the home has them, "cards=shown clock=tall..." */
    private static String roomShow(Prefs p) {
        StringBuilder b = new StringBuilder();
        for (String r : OneLook.ROWS) b.append(b.length() == 0 ? "" : " ").append(r).append('=').append(p.roomSeen(r).isEmpty() ? "look" : p.roomSeen(r));
        return b.toString();
    }

    static String set(Context c, Prefs p, Intent i) {
        // check everything first, then save: a typo never leaves half the settings changed
        String[] city = null;
        String name = i.getStringExtra("city"), lat = i.getStringExtra("lat"), lon = i.getStringExtra("lon");
        String tz = i.getStringExtra("tz");   // only for a place of your own; a built-in city is Asia/Riyadh
        String cityCountry = i.getStringExtra("country");
        if (cityCountry != null) {
            if (name == null || lat == null || lon == null || tz == null || !cityCountry.matches("(?:[A-Za-z]{2})?"))
                return "error: country is a two-letter code with city, lat, lon and tz";
            cityCountry = cityCountry.toUpperCase(java.util.Locale.ROOT);
        }
        // 4.3 R1-2: one of the two alone was dropped while the answer said «saved»
        if ((lat == null) != (lon == null)) return "error: lat and lon go together (both, with city)";
        if (tz != null && (name == null || lat == null || lon == null))
            return "error: tz goes with city, lat and lon (a built-in city is Asia/Riyadh)";
        if (tz != null && !Arrays.asList(java.util.TimeZone.getAvailableIDs()).contains(tz))
            return "error: tz is a time zone like Asia/Kuwait or Africa/Cairo";
        if (name != null) {
            if (lat != null && lon != null) {
                if (!lat.matches("-?\\d{1,2}(\\.\\d+)?") || !lon.matches("-?\\d{1,3}(\\.\\d+)?"))
                    return "error: lat/lon must be numbers like 25.86 / 43.49";
                // 4.3 R1-3: on the Earth: latitude -90..90, longitude -180..180
                if (Math.abs(Double.parseDouble(lat)) > 90 || Math.abs(Double.parseDouble(lon)) > 180)
                    return "error: lat is -90 to 90 and lon is -180 to 180";
                // a place of your own has its own time zone, and a missing one would be guessed (the TV's, Riyadh's): ask for it
                if (tz == null && !inList(name))
                    return "error: add the time zone for a place that is not in the list, e.g. --es tz Asia/Riyadh or Asia/Kuwait";
                if (tz == null) tz = CityMatch.zoneOf(name);   // a list name with coordinates of its own: its country's zone, not the TV's
                city = new String[] {name, lat, lon};
            } else {
                if (city == null) {   // a short form of a built-in name: «مكة» for «مكة المكرمة»
                    List<String[]> hits = CityMatch.find(name);
                    if (hits.size() == 1) {
                        city = hits.get(0);
                        if (city.length > 5 && Cities.find(city[0], city[1], city[2]) == null) {   // 4.3.3: a place of the search list (CitiesMore): saved as a searched place, with its zone and country
                            tz = city[3];
                            cityCountry = city[5];
                        }
                    } else if (hits.size() > 1) {
                        List<String> names = new ArrayList<>();
                        for (String[] h : hits) names.add(Cities.country(h) + "|" + (h.length > 4 && h[4] != null && !h[4].isEmpty() ? h[4] : h[0]));
                        return "error: «" + name + "» fits several cities: " + Prefs.join(names, "، ") + " — give one of them in full";
                    }
                }
                if (city == null) return "error: city not in the built-in list; give --es lat and --es lon too (CITIES lists them)";
            }
        }
        String teamCap = i.getStringExtra("teamcap");   // 4.4 the owner (R-472): 40 (the default), 80, or 0 = no limit; read first, so «teams» in the same call is held to it
        if (teamCap != null && !teamCap.matches("40|80|0")) return "error: teamcap is one of 40 80 0 (0 = no limit)";
        int ceiling = FollowLimit.teamCeiling(teamCap != null ? Integer.parseInt(teamCap) : p.teamCap());
        List<String> teams = null;
        String t = i.getStringExtra("teams");
        if (t != null) {
            teams = new ArrayList<>();
            for (String part : t.split(",")) {
                part = part.trim();
                if (part.isEmpty()) continue;
                String[] kv = part.split(":", 2);
                if (!kv[0].matches("\\d+")) return "error: teams are id:EnglishName, e.g. 136013:Al-Hilal";
                String en = kv.length > 1 ? kv[1].trim() : "";
                // the bundled list knows the club by id (its Arabic name as the screen shows it); a club outside
                // the list gets the name made from its English one
                TeamSearch.Team known = Teams.byId(c, kv[0]);
                String ar = known != null && !known.ar.isEmpty() ? known.ar
                    : en.isEmpty() ? "#" + kv[0] : Arabic.team(c, en);
                teams.add(kv[0] + "|" + ar.replace("|", " ").replace(";", " "));
            }
            if (teams.size() > ceiling) return "error: at most " + ceiling + " teams (optimize/saver.sh teamcap 80, or 0 for no limit, raises it)";
        }
        String panel = i.getStringExtra("panel"), home = i.getStringExtra("home_panel");
        if (panel != null && Prefs.homeOnly(panel)) return "error: " + panel + " is a home-screen card only (the screensaver's panel already shows it): optimize/saver.sh home-card " + panel;
        if (panel != null && !isPanel(panel)) return "error: panel is one of " + panels();
        String panel2 = i.getStringExtra("panel2");   // checked against the first card it will sit beside: this one's new one, else today's
        if (panel2 != null) {
            String why = SecondCard.refuse(panel2, panel != null ? panel : p.panel(), Prefs.SAVER_PANELS);
            if (why != null) return why;
        }
        List<String> homeCards = null;
        if (home != null) {
            homeCards = new ArrayList<>();
            for (String h : home.split(",")) {
                h = h.trim();
                if (h.isEmpty() || "none".equals(h)) continue;
                if (!isPanel(h)) return "error: home_panel is up to " + Prefs.HOME_CARDS + " of " + panels() + ", separated by commas";
                if (!homeCards.contains(h)) homeCards.add(h);
            }
            if (homeCards.size() > Prefs.HOME_CARDS) return "error: home_panel is at most " + Prefs.HOME_CARDS + " cards";
        }
        String adhanBar = i.getStringExtra("adhanbar"), adhanLead = i.getStringExtra("adhanlead");
        if (adhanLead != null && !"10".equals(adhanLead) && !"15".equals(adhanLead))
            return "error: adhanlead is one of 10 15";
        if (adhanBar != null && !"on".equals(adhanBar) && !"off".equals(adhanBar))
            return "error: adhanbar is one of on off";
        String iftar = i.getStringExtra("iftar"), cannon = i.getStringExtra("cannon"), suhoor = i.getStringExtra("suhoor"), taraweeh = i.getStringExtra("taraweeh");   // 4.5 «رمضان في البيت»
        if (IftarSetting.wrong(iftar, cannon, suhoor, taraweeh) != null) return IftarSetting.wrong(iftar, cannon, suhoor, taraweeh);
        String updateChannel = i.getStringExtra("updatechannel");
        if (updateChannel != null && !"latest".equals(updateChannel) && !"next".equals(updateChannel) && !"beta".equals(updateChannel))
            return "error: updatechannel is one of latest beta next";
        String prayerAdj = i.getStringExtra("prayeradj");
        if (prayerAdj != null && !"on".equals(prayerAdj) && !"off".equals(prayerAdj))
            return "error: prayeradj is one of on off";
        String prayerMethod = i.getStringExtra("prayermethod");
        if (prayerMethod != null && PrayerMethod.parse(prayerMethod) == null)
            return "error: prayermethod is one of " + String.join(" ", PrayerMethod.CHOICES);
        String asr = i.getStringExtra("asr");
        if (asr != null && !isChoice(Prefs.ASR, asr)) return "error: asr is one of " + choices(Prefs.ASR);
        int[] adj = null;   // «تعديل وقت الصلاة»: each given prayer is a whole number of minutes, −20..20; the rest stay
        for (int k = 0; k < PrayerAdj.COUNT; k++) {
            String v = i.getStringExtra("adj_" + PrayerAdj.KEYS[k]);
            if (v == null) continue;
            Integer n = PrayerAdj.parse(v.trim());
            if (n == null) return "error: " + PrayerAdj.KEYS[k] + " is a whole number of minutes from -" + PrayerAdj.MAX + " to " + PrayerAdj.MAX + ", like +2 or -1";
            if (adj == null) adj = p.prayerAdj();
            adj[k] = n;
        }
        Integer hijriOffset = null;   // «فرق التاريخ الهجري»: a whole number of days, -2..2
        String hijriExtra = i.getStringExtra("hijrioffset");
        if (hijriExtra != null) {
            hijriOffset = HijriOffset.parse(hijriExtra.trim());
            if (hijriOffset == null) return "error: hijrioffset is a whole number of days from -" + HijriOffset.MAX + " to " + HijriOffset.MAX + ", like -1 or +1 (0 = Umm al-Qura as it is)";
        }
        String yearStrip = i.getStringExtra("yearstrip");
        if (yearStrip != null && !"on".equals(yearStrip) && !"off".equals(yearStrip))
            return "error: yearstrip is one of on off";
        String sunrise = i.getStringExtra("sunrise"), prayerBar = i.getStringExtra("prayerbar"), wxMore = i.getStringExtra("wxmore");
        for (String[] x : new String[][] {{"sunrise", sunrise}, {"prayerbar", prayerBar}, {"wxmore", wxMore}})
            if (x[1] != null && !"on".equals(x[1]) && !"off".equals(x[1])) return "error: " + x[0] + " is one of on off";
        String months = i.getStringExtra("months");
        if (months != null && !"default".equals(months) && !"levant".equals(months)) return "error: months is one of default levant";
        String occasion = i.getStringExtra("occasion"), nightDim = i.getStringExtra("nightdim"), nightPics = i.getStringExtra("nightpics"), tasksPill = i.getStringExtra("taskspill");
        String kickoffOn = i.getStringExtra("kickoff"), kickoffGoal = i.getStringExtra("kickoffgoal"), kickoffEnd = i.getStringExtra("kickoffend"), kickoffOver = i.getStringExtra("kickoffover");
        if (kickoffOn != null && !kickoffOn.matches("on|off|silent|whistle")) return "error: kickoff is one of on off silent whistle";
        for (String[] x : new String[][] {{"kickoffgoal", kickoffGoal}, {"kickoffend", kickoffEnd}, {"kickoffover", kickoffOver}})
            if (x[1] != null && !"on".equals(x[1]) && !"off".equals(x[1])) return "error: " + x[0] + " is one of on off";
        String ayah = i.getStringExtra("ayah");
        String backSaver = i.getStringExtra("backsaver"), backTwice = i.getStringExtra("backtwice"), homePass = i.getStringExtra("homepass"), fbHide = i.getStringExtra("fbhide"), dateNum = i.getStringExtra("datenum"), searchPill = i.getStringExtra("searchpill"), hijriLine = i.getStringExtra("hijriline");
        for (String[] x : new String[][] {{"occasion", occasion}, {"ayah", ayah}, {"nightdim", nightDim}, {"nightpics", nightPics}, {"taskspill", tasksPill}, {"backsaver", backSaver}, {"backtwice", backTwice}, {"homepass", homePass}, {"fbhide", fbHide}, {"datenum", dateNum}, {"searchpill", searchPill}, {"hijriline", hijriLine}})
            if (x[1] != null && !"on".equals(x[1]) && !"off".equals(x[1])) return "error: " + x[0] + " is one of on off";
        String verse = i.getStringExtra("verse");
        if (verse != null && !QuoteEvery.valid(verse)) return "error: verse is one of day 3 10";
        String verseKind = i.getStringExtra("versekind");
        if (verseKind != null && !VerseKind.valid(verseKind)) return "error: versekind is one of both verse hadith";
        String seconds = i.getStringExtra("seconds");
        if (seconds != null && !"on".equals(seconds) && !"off".equals(seconds)) return "error: seconds is one of on off";
        String backExit = i.getStringExtra("backexit");
        if (backExit != null && !HomeExit.valid(backExit)) return "error: backexit is one of press hold three";
        String greeting = i.getStringExtra("greeting");
        if (greeting != null && !"on".equals(greeting) && !"off".equals(greeting))
            return "error: greeting is one of on off";
        String greetingName = i.getStringExtra("greetingname");   // PR #45: the name after the greeting; off clears it
        if (greetingName != null && !"off".equals(greetingName)
                && (Prefs.cleanName(greetingName).isEmpty() || Prefs.cleanName(greetingName).length() > Prefs.NAME_MAX || !Prefs.cleanName(greetingName).equals(greetingName.trim().replaceAll("\\s+", " "))))
            return "error: greetingname is a name of at most " + Prefs.NAME_MAX + " letters on one line, or off";
        String matchApp = i.getStringExtra("matchapp");   // 4.3 «تطبيق المباريات»: auto, none or an app's package
        if (matchApp != null && !Prefs.matchAppOk(matchApp)) return "error: matchapp is auto, none or an app's package name";
        String keyApp = i.getStringExtra("keyapp");   // «أزرار الريموت»: BUTTON=PKG or BUTTON=default (this remote's buttons: RemoteButtons)
        String keyAppKey = null, keyAppPkg = null;
        if (keyApp != null) {
            int eq = keyApp.indexOf('=');
            keyAppKey = eq < 0 ? keyApp : keyApp.substring(0, eq);
            keyAppPkg = eq < 0 ? "" : keyApp.substring(eq + 1);
            if ("default".equals(keyAppPkg)) keyAppPkg = "";
            if (!Prefs.remoteKeyOk(keyAppKey) || !Prefs.keyAppOk(keyAppPkg)) return "error: keyapp is BUTTON=PKG or BUTTON=default, BUTTON one of this remote's (optimize/dock.sh key)";
        }
        String pillsHidden = i.getStringExtra("pillshidden");   // the home's quick buttons to hide: markets, matches, center (comma list), or none
        if (pillsHidden != null && !"none".equals(pillsHidden)) {
            for (String k : pillsHidden.split(",")) if (!java.util.Arrays.asList(Prefs.QUICK_BUTTONS).contains(k)) return "error: pillshidden is none or a list of " + android.text.TextUtils.join(" ", Prefs.QUICK_BUTTONS);
        }
        String homePhotos = i.getStringExtra("homephotos");   // 4.3: the home's wallpaper uses the screensaver's packs (same, the default) or a set of its own (own)
        if (homePhotos != null && !"same".equals(homePhotos) && !"own".equals(homePhotos)) return "error: homephotos is one of same own";
        String homePacks = i.getStringExtra("homepacks");   // the home's own packs (ids, comma separated, or none), used while homephotos is own
        if (homePacks != null && !"none".equals(homePacks)) for (String id : homePacks.split(",")) if (!PhotoPacks.validId(id)) return "error: homepacks is none or pack ids separated by commas";
        String homeOurs = i.getStringExtra("homeours");
        if (homeOurs != null && !"on".equals(homeOurs) && !"off".equals(homeOurs)) return "error: homeours is one of on off";
        String homeMine = i.getStringExtra("homemine");   // «صوري» for the home alone: with ours (mix), only, none (off), or as the screensaver's (same, the default)
        if (homeMine != null && !"same".equals(homeMine) && !"mix".equals(homeMine) && !"only".equals(homeMine) && !"off".equals(homeMine)) return "error: homemine is one of same mix only off";
        String albumMode = i.getStringExtra("albummode");   // «ألبوم صوري»: a photo every few seconds (seconds, the default) or one a minute
        if (albumMode != null && !"seconds".equals(albumMode) && !"ten".equals(albumMode) && !"minute".equals(albumMode)) return "error: albummode is one of seconds ten minute";
        String clearText = i.getStringExtra("cleartext");   // «نص أوضح»
        if (clearText != null && !"on".equals(clearText) && !"off".equals(clearText)) return "error: cleartext is one of on off";
        String sit = i.getStringExtra("sit"), iconLook = i.getStringExtra("iconlook");   // «مكان جلوسك», «ألوان الأيقونات»
        if (sit != null && !Arrays.asList(Prefs.SITS).contains(sit)) return "error: sit is one of near usual far farther";
        if (iconLook != null && !Arrays.asList(Prefs.ICON_LOOKS).contains(iconLook)) return "error: iconlook is one of own calm";
        String cardGlass = i.getStringExtra("cardglass");   // R-1420 «زجاج البطاقات»
        if (cardGlass != null && !"look".equals(cardGlass) && GlassStyle.cardGlass(cardGlass) < 0) return "error: cardglass is one of dark clear liquid look";
        String place = i.getStringExtra("photoplace");   // 4.5 «مكان الصورة»
        if (place != null && !"on".equals(place) && !"off".equals(place)) return "error: photoplace is one of on off";
        String kahf = i.getStringExtra("kahf");   // 4.5 «تذكير سورة الكهف»
        if (kahf != null && !"on".equals(kahf) && !"off".equals(kahf)) return "error: kahf is one of on off";
        String glowMode = i.getStringExtra("glow");   // «توهّج لون التطبيق»
        if (glowMode != null && !"off".equals(glowMode) && !"light".equals(glowMode) && !"on".equals(glowMode)) return "error: glow is one of off light on";
        String albumTitle = i.getStringExtra("albumtitle");
        if (albumTitle != null && !"on".equals(albumTitle) && !"off".equals(albumTitle)) return "error: albumtitle is one of on off";
        String albumFit = i.getStringExtra("albumfit");
        if (albumFit != null && !"fit".equals(albumFit) && !"fill".equals(albumFit)) return "error: albumfit is one of fit fill";
        String albumSize = i.getStringExtra("albumsize");
        if (albumSize != null && !"normal".equals(albumSize) && !"tall".equals(albumSize)) return "error: albumsize is one of normal tall";
        String albumDate = i.getStringExtra("albumdate");
        if (albumDate != null && !"on".equals(albumDate) && !"off".equals(albumDate)) return "error: albumdate is one of on off";
        String listenPill = i.getStringExtra("listenpill");
        if (listenPill != null && !"on".equals(listenPill) && !"off".equals(listenPill))
            return "error: listenpill is one of on off";
        String watchNext = i.getStringExtra("watchnext");
        if (watchNext != null && !"on".equals(watchNext) && !"off".equals(watchNext))
            return "error: watchnext is one of on off";
        String homeRows = i.getStringExtra("homerows");
        if (homeRows != null && !"on".equals(homeRows) && !"off".equals(homeRows))
            return "error: homerows is one of on off";
        String matchesToday = i.getStringExtra("matchestoday");
        if (matchesToday != null && !"on".equals(matchesToday) && !"off".equals(matchesToday))
            return "error: matchestoday is one of on off";
        String matchBig = i.getStringExtra("matchbig"), duaAdhan = i.getStringExtra("duaadhan"), nightLine = i.getStringExtra("nightline"), goldCard = i.getStringExtra("goldcard");
        if (matchBig != null && !"on".equals(matchBig) && !"off".equals(matchBig))
            return "error: matchbig is one of on off";
        if (duaAdhan != null && !"on".equals(duaAdhan) && !"off".equals(duaAdhan))
            return "error: duaadhan is one of on off";
        if (nightLine != null && !isChoice(Prefs.NIGHT_LINES, nightLine))
            return "error: nightline is one of " + choices(Prefs.NIGHT_LINES);
        if (goldCard != null && !isChoice(Prefs.GOLD_CARDS, goldCard))
            return "error: goldcard is one of " + choices(Prefs.GOLD_CARDS);
        String pagesDark = i.getStringExtra("pagesdark");
        if (pagesDark != null && !"on".equals(pagesDark) && !"off".equals(pagesDark))
            return "error: pagesdark is one of on off";
        String updateBell = i.getStringExtra("updatebell");
        if (updateBell != null && !"on".equals(updateBell) && !"off".equals(updateBell))
            return "error: updatebell is one of on off";
        String appearance = i.getStringExtra("appearance");
        if (appearance != null && !Arrays.asList(Prefs.APPEARANCES).contains(appearance))
            return "error: appearance is one of " + Prefs.join(Arrays.asList(Prefs.APPEARANCES), " ");
        String look = i.getStringExtra("look");
        if (look != null && !Arrays.asList(GlassStyle.LOOKS).contains(look))
            return "error: look is one of " + Prefs.join(Arrays.asList(GlassStyle.LOOKS), " ");
        String accentX = i.getStringExtra("accent");   // 4.3 «اللون والتحكم»
        if (accentX != null && !"default".equals(accentX)) { boolean known = false; for (String[] a : GlassStyle.ACCENTS) known |= a[0].equals(accentX); if (!known) return "error: accent is default or one of amber gold green teal sky violet rose coral"; }
        String barX = i.getStringExtra("baropacity"), dimX = i.getStringExtra("walldim");
        if (barX != null && !barX.matches("(100|[3-9][0-9])")) return "error: baropacity is a number from 30 to 100";
        if (dimX != null && !dimX.matches("([0-9]|[1-8][0-9]|90)")) return "error: walldim is a number from 0 to 90";
        String focusX = i.getStringExtra("focusstyle");
        if (focusX != null && !Arrays.asList(GlassStyle.FOCUS_STYLES).contains(focusX)) return "error: focusstyle is one of solid frame glow";
        String syncX = i.getStringExtra("looksync"), surfaceX = i.getStringExtra("surface");   // 4.3 «توحيد المظهر»: on|off, and one surface's own "quick:70:look" (used while it is off)
        if (syncX != null && !"on".equals(syncX) && !"off".equals(syncX)) return "error: looksync is one of on off";
        String[] surfaceP = surfaceX == null ? null : surfaceX.split(":", -1);
        if (surfaceP != null && !(surfaceP.length == 3 && Arrays.asList(GlassStyle.SURFACES).contains(surfaceP[0]) && surfaceP[1].matches("(100|[3-9][0-9])") && Arrays.asList(GlassStyle.FILLS).contains(surfaceP[2])))
            return "error: surface is quick|cards|tray, a number from 30 to 100, and one of look glass graphite";
        String homeLayout = i.getStringExtra("homelayout");
        String preset = i.getStringExtra("preset");
        // 4.4 «ابدأ بـ» and «أجزاء UrTV»: start KEY (Parts.STARTS), part ID:off|on
        String start = i.getStringExtra("start"), part = i.getStringExtra("part");
        if (start != null && Parts.start(start) == null) return "error: start is one of clean, full, couch, prayer, sport, kids, simple, same";
        if ("clean".equals(start) || "simple".equals(start)) return "error: that start is «الوضع البسيط», the home's own switch: optimize/saver.sh simple on";
        String[] partP = part == null ? null : part.split(":", -1);
        if (partP != null && !(partP.length == 2 && Parts.known(partP[0]) && ("off".equals(partP[1]) || "on".equals(partP[1]))))
            return "error: part is one of prayer, tilawah, matches, markets, weather, cards, saver, games, tasks, duas, then :off or :on";
        String lookback = i.getStringExtra("lookback");
        for (String k : new String[] {"lookpanelrow", "lookundo", "smoothlook"}) {   // 4.4 beta 2: the new look items' switches
            String v = i.getStringExtra(k);
            if (v != null && !"on".equals(v) && !"off".equals(v)) return "error: " + k + " is on or off";
        }
        String align = i.getStringExtra("appsalign");
        if (align != null && !java.util.Arrays.asList(Prefs.APPS_ALIGNS).contains(align)) return "error: appsalign is one of center right left";
        String sstyle = i.getStringExtra("settingsstyle");
        if (sstyle != null && !java.util.Arrays.asList(Prefs.SETTINGS_STYLES).contains(sstyle)) return "error: settingsstyle is one of " + Prefs.join(java.util.Arrays.asList(Prefs.SETTINGS_STYLES), " ");
        String lookpanel = i.getStringExtra("lookpanel");
        if (lookpanel != null && !"open".equals(lookpanel)) return "error: lookpanel is open";
        if (lookback != null && !"restore".equals(lookback)) return "error: lookback is restore";
        String couch = i.getStringExtra("couch"), homeBg = i.getStringExtra("background"), homeClock = i.getStringExtra("clock"), appsStyle = i.getStringExtra("appsstyle");
        if ("scenes".equals(homeLayout)) { homeLayout = null; couch = "on"; }   // 4.3.3's word: the scenes with the glass clock
        if (couch != null && !"on".equals(couch) && !"off".equals(couch)) return "error: couch is on or off";
        if (homeBg != null && !Arrays.asList(Prefs.HOME_BGS).contains(homeBg)) return "error: background is photos or scenes";
        if (homeClock != null && !Arrays.asList(Prefs.HOME_CLOCKS).contains(homeClock)) return "error: clock is plain or glass";
        if (appsStyle != null && !Arrays.asList(Prefs.HOME_APPS).contains(appsStyle) && !Arrays.asList(Prefs.APPS_STORED).contains(appsStyle))
            return "error: appsstyle is banners, icons, tiles or glass (frame or zoom: tiles with that focus)";
        String glassSize = i.getStringExtra("glasssize"), glassRows = i.getStringExtra("glassrows");
        if (glassSize != null && !Arrays.asList(Prefs.GLASS_SIZES).contains(glassSize)) return "error: glasssize is 50 to 150 in steps of 10";
        if (glassRows != null && !Arrays.asList(Prefs.GLASS_ROWS).contains(glassRows)) return "error: glassrows is 1, 2 or 3";
        if (homeLayout != null && !Arrays.asList(Prefs.HOME_LAYOUTS).contains(OneLook.now(homeLayout)))
            return "error: homelayout is one of " + Prefs.join(Arrays.asList(Prefs.HOME_LAYOUTS), " ");
        String scenePacks = i.getStringExtra("scenepacks");   // 4.3.3 «حزم الآفاق»: saudi, couch, or both (comma between)
        if (scenePacks != null && !scenePacks.matches("(saudi|couch)(,(saudi|couch))?"))
            return "error: scenepacks is saudi, couch, or saudi,couch";
        String sceneStay = i.getStringExtra("scenestay"), sceneTime = i.getStringExtra("scenetime"), sceneWeather = i.getStringExtra("sceneweather");
        if (sceneStay != null && !Arrays.asList(Prefs.SCENE_STAYS).contains(sceneStay)) return "error: scenestay is one of 10 20 60 300";
        if (sceneTime != null && !"on".equals(sceneTime) && !"off".equals(sceneTime)) return "error: scenetime is on or off";
        if (sceneWeather != null && !"on".equals(sceneWeather) && !"off".equals(sceneWeather)) return "error: sceneweather is on or off";
        String favBar = i.getStringExtra("favbar");
        if (favBar != null) favBar = Prefs.favBarFix(favBar);   // kept as is since 4.3.1: 9 and 10 are whole sizes again
        if (favBar != null && !Arrays.asList(Prefs.FAV_BARS).contains(favBar))
            return "error: favbar is one of " + Prefs.join(Arrays.asList(Prefs.FAV_BARS), " ");
        String rating = i.getStringExtra("minrating");
        if (rating != null && !Arrays.asList(Prefs.MIN_RATINGS).contains(rating))
            return "error: minrating is one of " + Prefs.join(Arrays.asList(Prefs.MIN_RATINGS), " ");
        String photos = i.getStringExtra("photos");
        String photosWhy = photos == null ? null : PhotoInterval.refuse(photos, Prefs.ramMb(c));   // 30s only on a TV with 2 GB
        if (photosWhy != null) return photosWhy;
        String digits = i.getStringExtra("digits");
        if (digits != null && !isChoice(Prefs.DIGITS, digits))
            return "error: digits is one of " + choices(Prefs.DIGITS);
        String clock24 = i.getStringExtra("clock24");
        if (clock24 != null && !ClockSetting.valid(clock24))
            return "error: clock24 is one of on off";
        String ramtier = i.getStringExtra("ramtier");
        if (ramtier != null && !"auto".equals(ramtier) && Prefs.ramNamed(ramtier) < 0)
            return "error: ramtier is one of low mid normal auto";
        String lite = i.getStringExtra("lite");   // A14 «الوضع الخفيف»
        if (lite != null && !java.util.Arrays.asList(Prefs.LITE).contains(lite)) return "error: lite is one of auto on off";
        String lang = i.getStringExtra("lang");
        if (lang != null && !Tr.valid(lang))
            return "error: lang is one of ar en";
        String national = i.getStringExtra("national");
        if (national != null && !isChoice(Prefs.NATIONAL, national))
            return "error: national is one of " + choices(Prefs.NATIONAL);
        String cardStyle = i.getStringExtra("cardstyle");
        if (cardStyle != null && !isChoice(Prefs.CARD_STYLES, cardStyle))
            return "error: cardstyle is one of " + choices(Prefs.CARD_STYLES);
        String formStyle = i.getStringExtra("formstyle");
        if (formStyle != null && !isChoice(Prefs.FORM_STYLES, formStyle))
            return "error: formstyle is one of " + choices(Prefs.FORM_STYLES);
        String cardSize = i.getStringExtra("cardsize"), cardCorner = i.getStringExtra("cardcorner");
        if (cardSize != null && !java.util.Arrays.asList(Prefs.CARD_SIZES).contains(cardSize)) return "error: cardsize is one of s, m, l";
        if (cardCorner != null && !java.util.Arrays.asList(Prefs.CARD_CORNERS).contains(cardCorner)) return "error: cardcorner is one of style, sharp, soft, round";
        java.util.Map<String, String> room = new java.util.LinkedHashMap<>();   // R-1561 «شكل الشاشة»: the rows of the one look
        for (String k : new String[] {"cards", "clock", "bar", "glass", "icons", OneLook.RESET}) if (i.getStringExtra("room_" + k) != null) room.put(k, i.getStringExtra("room_" + k));
        for (java.util.Map.Entry<String, String> r : room.entrySet()) if (!OneLook.may(r.getKey(), r.getValue()))
            return "error: room_" + r.getKey() + " is one of " + Prefs.join(java.util.Arrays.asList(OneLook.VALUES[OneLook.number(r.getKey())]), " ");
        String cardsPlace = i.getStringExtra("cards_place");
        if (cardsPlace != null && !java.util.Arrays.asList(Prefs.CARDS_PLACES).contains(cardsPlace)) return "error: cards_place is one of " + Prefs.join(java.util.Arrays.asList(Prefs.CARDS_PLACES), " ");
        String sideCards = i.getStringExtra("sidecards");
        if (sideCards != null && !java.util.Arrays.asList(Prefs.SIDE_CARDS).contains(sideCards)) return "error: sidecards is one of off, a, b";
        String design = i.getStringExtra("design"), bar = i.getStringExtra("bar"), barAt = i.getStringExtra("barat"), wxAt = i.getStringExtra("wx");
        if (design != null && !isChoice(Prefs.SAVER_DESIGNS, design)) return "error: design is one of " + choices(Prefs.SAVER_DESIGNS);
        if (bar != null && !isChoice(Prefs.SAVER_BARS, bar)) return "error: bar is one of " + choices(Prefs.SAVER_BARS);
        if (barAt != null && !isChoice(Prefs.BAR_PLACES, barAt)) return "error: barat is one of " + choices(Prefs.BAR_PLACES);
        if (wxAt != null && !isChoice(Prefs.WX_PLACES, wxAt)) return "error: wx is one of " + choices(Prefs.WX_PLACES);
        String mkStyle = i.getStringExtra("mkstyle");
        if (mkStyle != null && !isChoice(Prefs.MK_STYLES, mkStyle))
            return "error: mkstyle is one of " + choices(Prefs.MK_STYLES);
        String stkChg = i.getStringExtra("stkchg");
        if (stkChg != null && !isChoice(Prefs.STK_CHG, stkChg))
            return "error: stkchg is one of " + choices(Prefs.STK_CHG);
        String mkBar = i.getStringExtra("mkbar");
        if (mkBar != null && !"on".equals(mkBar) && !"off".equals(mkBar))
            return "error: mkbar is one of on off";
        String clockSize = i.getStringExtra("clocksize");
        if (clockSize != null && !isChoice(Prefs.CLOCK_SIZES, clockSize))
            return "error: clocksize is one of " + choices(Prefs.CLOCK_SIZES);
        String clockFace = i.getStringExtra("clockface");
        if (clockFace != null && !isChoice(Prefs.CLOCK_FACES, clockFace))
            return "error: clockface is one of " + choices(Prefs.CLOCK_FACES);
        List<String> markets = codes(i.getStringExtra("markets"), Prefs.MARKETS);
        if (markets != null) {
            if (markets.contains(null)) return "error: markets are " + names(Prefs.MARKETS);
            if (markets.isEmpty() || markets.size() > Prefs.MAX_MARKETS || new java.util.HashSet<>(markets).size() != markets.size())
                return "error: markets is 1 to " + Prefs.MAX_MARKETS + " different ones of " + names(Prefs.MARKETS);
        }
        List<String> stocks = null;
        if (i.getStringExtra("stocks") != null) {
            stocks = new ArrayList<>();
            for (String s : i.getStringExtra("stocks").split(",")) {
                s = s.trim().toUpperCase(java.util.Locale.ROOT);
                if (s.isEmpty()) continue;
                if (!s.matches(Prefs.STOCK_PATTERN) || stocks.contains(s))
                    return "error: stocks are 4-digit Tadawul codes or US tickers, each once, e.g. 2222,1120,AAPL";
                stocks.add(s);
            }
            if (stocks.isEmpty() || stocks.size() > Prefs.MAX_STOCKS)
                return "error: stocks is 1 to " + Prefs.MAX_STOCKS + " codes or tickers";
        }
        String stocksPage = i.getStringExtra("stocks_page");
        if (stocksPage != null && !Prefs.stocksPageOk(stocksPage)) return "error: stocks_page is line,companies or one of them or none";
        String slot = i.getStringExtra("slot");
        if (slot != null && !isChoice(Prefs.SLOTS, slot))
            return "error: slot is one of " + choices(Prefs.SLOTS);
        String cd = i.getStringExtra("countdown"), cdName = i.getStringExtra("cdname");
        if (cd != null && !"clear".equals(cd) && !Prefs.SCHOOL.equals(cd) && !isDate(cd))
            return "error: countdown is a date like 2026-12-01, school (the next school break), or clear";
        if (cdName != null && cd == null) return "error: cdname goes with countdown DATE";
        if (cdName != null && cdName.length() > 40) return "error: cdname is at most 40 characters";
        String cdMore = i.getStringExtra("cdmore");
        if ("none".equals(cdMore)) cdMore = "";
        if (cdMore != null && (cdMore = CountdownText.more(cdMore)) == null) return "error: cdmore is none, or salary, salary-25 (a day of the month), citizen and school, each once";
        String idle = i.getStringExtra("idle");
        boolean gtv = Prefs.googleTv(c);   // 4.4 (R-474): Google TV ignores a delay under 6 minutes: raised to 6 (IdleFloor)
        if (idle != null) {
            if (!Arrays.asList(Prefs.idleMinutes(c)).contains(idle))
                return "error: idle is one of " + Prefs.join(Arrays.asList(Prefs.idleMinutes(c)), " ");
            idle = IdleFloor.clamp(idle, gtv);
            if (!Prefs.canWriteSettings(c))
                return "error: idle not allowed: this app may not change system settings on this TV"
                    + " (the TV's own screensaver settings can, or the shell: settings put system screen_off_timeout)";
        }
        String idleKept = i.getStringExtra("idlekept");   // R-400: saver.sh set the delay from the shell; only kept here, to put back at boot
        if (idleKept != null && !Arrays.asList(Prefs.idleMinutes(c)).contains(idleKept))
            return "error: idlekept is one of " + Prefs.join(Arrays.asList(Prefs.idleMinutes(c)), " ");
        if (idleKept != null) idleKept = IdleFloor.clamp(idleKept, gtv);
        List<String> genres = codes(i.getStringExtra("genres"), Prefs.GENRES);
        List<String> langs = codes(i.getStringExtra("langs"), Prefs.LANGS);
        if (genres != null && genres.contains(null)) return "error: genres are " + names(Prefs.GENRES);
        if (langs != null && langs.contains(null)) return "error: langs are " + names(Prefs.LANGS);
        List<String> events = codes(i.getStringExtra("events"), Prefs.EVENTS);
        if (events != null && events.contains(null)) return "error: events are " + names(Prefs.EVENTS);
        List<String> leagues = null;
        if (i.getStringExtra("leagues") != null) {
            leagues = new ArrayList<>();
            for (String s : i.getStringExtra("leagues").split(",")) {
                if (s.trim().isEmpty()) continue;
                if (s.trim().matches("id\\d{1,6}")) {   // 4.3 a catalogue league by its TheSportsDB id (the page names it from its games)
                    if (!leagues.contains(s.trim())) leagues.add(s.trim());
                    continue;
                }
                String[] l = Prefs.leagueByName(s);
                if (l == null) return "error: leagues are (English or Arabic name) " + names(Prefs.LEAGUES) + ", or a catalogue league's id as id4719";
                if (!leagues.contains(l[0])) leagues.add(l[0]);
            }
            if (leagues.size() > Prefs.MAX_LEAGUES) return "error: at most " + Prefs.MAX_LEAGUES + " leagues";
        }

        if (idle != null) {   // first: a refusal here leaves everything else unsaved
            try {
                if (!Settings.System.putInt(c.getContentResolver(), Settings.System.SCREEN_OFF_TIMEOUT, Integer.parseInt(idle) * 60000))
                    return "error: idle not allowed: the TV did not take the change";   // S11: putInt says false when it was not written
                IdleKeep.keep(c, idle);   // R-400: put back at boot if the firmware resets it to «never»
            } catch (SecurityException e) {
                return "error: idle not allowed: the TV refused the change";
            }
        }
        if (idleKept != null) IdleKeep.keep(c, idleKept);
        if (city != null) p.setCity(city[0], city[1], city[2], tz == null ? "" : tz, cityCountry);
        if (teamCap != null) p.setTeamCap(Integer.parseInt(teamCap));
        if (teams != null) p.setList("teams", teams);
        if (panel != null) p.setPanel(panel);
        if (panel2 != null) p.setPanel2(panel2);
        if (homeCards != null) p.setHomePanels(homeCards);
        if (greeting != null) p.setGreeting("on".equals(greeting));
        if (greetingName != null) p.setGreetingName("off".equals(greetingName) ? "" : greetingName);
        if (listenPill != null) p.setListenPill("on".equals(listenPill));
        if (pillsHidden != null) p.setPillsHidden(pillsHidden);
        if (matchApp != null) p.setMatchApp(matchApp);
        if (keyAppKey != null) p.setKeyApp(keyAppKey, keyAppPkg);
        if (homePhotos != null) p.setHomePhotosSame("same".equals(homePhotos));
        if (homePacks != null) p.setHomePacksOn("none".equals(homePacks) ? new java.util.LinkedHashSet<String>() : PhotoPacks.parseOn(homePacks));
        if (homeOurs != null) p.setHomeOursOn("on".equals(homeOurs));
        if (homeMine != null) p.setHomeMine("same".equals(homeMine) ? null : homeMine);
        if (albumMode != null) p.setAlbumMode(albumMode);
        if (albumTitle != null) p.setAlbumTitle("on".equals(albumTitle));
        if (clearText != null) p.setClearText("on".equals(clearText));
        if (sit != null) p.setSit(sit);
        if (iconLook != null) p.setIconLook(iconLook);
        if (cardGlass != null) p.setCardGlass("look".equals(cardGlass) ? "" : cardGlass);
        if (place != null) p.setPhotoPlace("on".equals(place));
        if (kahf != null) p.setFridayKahf("on".equals(kahf));
        if (glowMode != null) p.setGlowMode(glowMode);
        if (albumFit != null) p.setAlbumFit(albumFit);
        if (albumSize != null) p.setAlbumSize(albumSize);
        if (albumDate != null) p.setAlbumDate("on".equals(albumDate));
        if (updateBell != null) p.setUpdateBell("on".equals(updateBell));
        if (watchNext != null) p.setWatchNext("on".equals(watchNext));
        if (homeRows != null) p.setHomeRows("on".equals(homeRows));
        if (appearance != null) p.setAppearance(appearance);
        if (look != null) p.setLook(look);
        if (accentX != null) p.setAccent("default".equals(accentX) ? "" : accentX);
        if (barX != null) p.setBarPercent(Integer.parseInt(barX));
        if (dimX != null) p.setWallDim(Integer.parseInt(dimX));
        if (focusX != null) p.setFocusStyle(focusX);
        if (syncX != null) p.setLookSync("on".equals(syncX));
        if (surfaceP != null) { int s = Arrays.asList(GlassStyle.SURFACES).indexOf(surfaceP[0]); p.setSurfacePercent(s, Integer.parseInt(surfaceP[1])); p.setSurfaceFill(s, surfaceP[2]); }
        if (i.getStringExtra("settingsstyle") != null) p.setSettingsStyle(i.getStringExtra("settingsstyle"));
        if (i.getStringExtra("appsalign") != null) p.setAppsAlign(i.getStringExtra("appsalign"));   // 4.4 beta 2 «محاذاة التطبيقات»   // 4.4 beta 2 «شكل شاشة الإعدادات»
        if (i.getStringExtra("lookpanelrow") != null) p.setUiPanel("on".equals(i.getStringExtra("lookpanelrow")));
        if (i.getStringExtra("lookundo") != null) p.setUiUndo("on".equals(i.getStringExtra("lookundo")));
        if (i.getStringExtra("smoothlook") != null) p.setUiSmooth("on".equals(i.getStringExtra("smoothlook")));
        if ("restore".equals(i.getStringExtra("lookback"))) p.restorePreviousLook();   // 4.5 «رجّع الشكل السابق» (optimize/saver.sh lookback)
        if (start != null) p.applyStart(start);   // a start sets a look and the parts; a row given beside it then changes only that row
        if (partP != null) p.setPartOff(partP[0], "off".equals(partP[1]));   // the home is told after the flush, below
        if (preset != null) p.setPreset(preset);   // «أشكال جاهزة» before any one row given beside it (that row then makes it «مخصّص»)
        if (couch != null) p.setCouch("on".equals(couch));   // «شكل كنبة» first (it keeps or puts back the four), then any one choice given beside it
        if (homeLayout != null) p.setHomeLayout(homeLayout);
        if (homeBg != null) p.setHomeBg(homeBg);
        if (homeClock != null) p.setHomeClock(homeClock);
        if (appsStyle != null) p.setAppsStyle(appsStyle);
        if (glassSize != null) p.setGlassSize(glassSize);   // 4.5 «زجاجي»
        if (glassRows != null) p.setGlassRows(glassRows);
        if (scenePacks != null) p.setScenePacks(Arrays.asList(scenePacks.split(",")));
        if (sceneStay != null) p.setSceneStay(sceneStay);
        if (sceneTime != null) p.setSceneByTime("on".equals(sceneTime));
        if (sceneWeather != null) p.setSceneByWeather("on".equals(sceneWeather));
        if (favBar != null) p.setFavBar(favBar);
        if (pagesDark != null) p.setPagesDark("on".equals(pagesDark));
        if (matchesToday != null) p.setMatchesToday("on".equals(matchesToday));
        if (matchBig != null) p.setMatchBig("on".equals(matchBig));
        if (duaAdhan != null) p.setDuaAdhan("on".equals(duaAdhan));
        if (nightLine != null) p.setNightLine(nightLine);
        if (goldCard != null) p.setGoldCard(goldCard);
        if (adhanBar != null) p.setAdhanBar("on".equals(adhanBar));
        if (adhanLead != null) p.setAdhanLead(Integer.parseInt(adhanLead));
        if (iftar != null) p.setIftarLead(IftarSetting.number(iftar, IftarSetting.LEADS));
        if (cannon != null) p.setIftarCannon("on".equals(cannon));
        if (suhoor != null) p.setSuhoorLead(IftarSetting.number(suhoor, IftarSetting.SUHOORS));
        if (taraweeh != null) p.setTaraweehAt(IftarSetting.taraweeh(taraweeh));
        if (updateChannel != null && !updateChannel.equals(p.updateChannel())) {   // another release now: the number shown as the newest is read again
            p.setUpdateChannel(updateChannel);
            Updater.refreshLatestAsync(c);
        }
        if (yearStrip != null) p.setYearStrip("on".equals(yearStrip));
        if (sunrise != null) p.setSunrise("on".equals(sunrise));
        if (prayerBar != null) p.setPrayerBar("on".equals(prayerBar));
        if (wxMore != null) p.setWxMore("on".equals(wxMore));
        if (months != null) p.setMonths(months);
        if (verse != null) p.setQuoteEvery(verse);
        if (verseKind != null) p.setVerseKind(verseKind);
        if (seconds != null) p.setSeconds("on".equals(seconds));
        if (backExit != null) p.setHomeExit(backExit);
        if (occasion != null) p.setOccasion("on".equals(occasion));
        if (ayah != null) p.setSaverAyah("on".equals(ayah));
        if (nightDim != null) p.setNightDim("on".equals(nightDim));
        if (nightPics != null) p.setNightPics("on".equals(nightPics));
        if (tasksPill != null) p.setTasksPill("on".equals(tasksPill));
        if (backSaver != null) p.setBackSaver("on".equals(backSaver));
        if (backTwice != null) p.setBackTwice("on".equals(backTwice));
        if (homePass != null) p.setHomePass("on".equals(homePass));
        if (fbHide != null) p.setFbHideDone("on".equals(fbHide));
        if (kickoffOn != null) { if (kickoffOn.equals("on") || kickoffOn.equals("off")) p.setKickoff("on".equals(kickoffOn)); else { p.setKickoff(true); p.setKickoffWhistle("whistle".equals(kickoffOn)); } }
        if (kickoffGoal != null) p.setKickoffGoal("on".equals(kickoffGoal));
        if (kickoffEnd != null) p.setKickoffEnd("on".equals(kickoffEnd));
        if (kickoffOver != null) p.setKickoffOver("on".equals(kickoffOver));
        if (dateNum != null) p.setDateNum("on".equals(dateNum));
        if (hijriLine != null) p.setHijriShown("on".equals(hijriLine));
        if (searchPill != null) p.setSearchPill("on".equals(searchPill));
        if (prayerMethod != null) p.setPrayerMethod(PrayerMethod.parse(prayerMethod));
        if (asr != null) p.setAsr(asr);
        if (adj != null) p.setPrayerAdj(adj);
        if (hijriOffset != null) p.setHijriOffset(hijriOffset);
        if (prayerAdj != null) p.setPrayerAdjOn("on".equals(prayerAdj));
        if (rating != null) p.setMinRating(rating);
        if (photos != null) p.setPhotoMinutes(photos);
        if (digits != null) p.setDigits(digits);
        if (clock24 != null) p.setClock24("on".equals(clock24));
        if (ramtier != null) p.setRamTier(ramtier);
        if (lite != null) p.setLite(lite);
        if (lang != null) p.setLang(lang);
        if (national != null) p.setNational(national);
        if (cardStyle != null) p.setCardStyle(cardStyle);
        if (formStyle != null) p.setFormStyle(formStyle);
        if (cardSize != null) p.setCardSize(cardSize);
        if (cardCorner != null) p.setCardCorner(cardCorner);
        if ((cardsPlace != null || !room.isEmpty()) && !"couch".equals(p.homeLayout())) p.setPreset("couch");   // they are «رَحب»'s: the page says so before one is chosen
        for (java.util.Map.Entry<String, String> r : room.entrySet()) p.setRoom(r.getKey(), r.getValue());
        if (cardsPlace != null) {
            p.setCardsPlace(cardsPlace);
        }
        if (sideCards != null) p.setSideCards(sideCards);
        if (design != null) p.setDesign(design);
        if (bar != null) p.setBar(bar);
        if (barAt != null) p.setBarAt(barAt);
        if (wxAt != null) p.setWxAt(wxAt);
        if (mkStyle != null) p.setMkStyle(mkStyle);
        if (markets != null) p.setMarkets(markets);
        if (mkBar != null) p.setMarketsOn("on".equals(mkBar));
        if (clockSize != null) p.setClockSize(clockSize);
        if (clockFace != null) p.setClockFace(clockFace);
        if (stocks != null) p.setStocks(stocks);
        if (stkChg != null) p.setStkChg(stkChg);
        if (stocksPage != null) p.setStocksPage(stocksPage);
        if (slot != null) p.setSlot(slot);
        if (cd != null) {
            if ("clear".equals(cd)) p.setCountdown("", "");
            else p.setCountdown(cd, cdName == null ? "" : cdName.trim());
        }
        if (cdMore != null) p.setCountdownMore(cdMore);
        if (genres != null) p.setList("genres", genres);
        if (langs != null) p.setList("langs", langs);
        if (events != null) p.setList("events", events);
        if (leagues != null) p.setList("leagues", leagues);
        // R-305: «saved» only once the file is on the TV's storage (apply() queues the write and never says if it failed; show reads the memory, so a
        // write that never reached the disk looked saved until the next power cycle brought the older values back)
        if (!p.flush()) return "error: the settings could not be written to the TV's storage (is it full?): nothing is saved";
        // the page reads its settings once, when it starts: a screensaver (or preview) already on the screen would go on showing the old ones
        c.sendBroadcast(new Intent(Prefs.CHANGED).setPackage(c.getPackageName()));
        p.lookChanged();   // 4.5: the home reads them now too (a look, a part, the cards…), not at its next minute
        if ("open".equals(i.getStringExtra("lookpanel"))) LookPanelActivity.open(c);   // optimize/saver.sh lookpanel: «المظهر» over the home
        return "saved\n" + describe(c, p);
    }

    /** «المهام»: n is the number list shows (from 1, done ones included). */
    private static String tasks(Context c, Prefs p, Intent i) {
        String op = String.valueOf(i.getStringExtra("op"));
        switch (op) {
            case "list":
                return listing(p);
            case "add": {
                String at = i.getStringExtra("at");
                String why;
                if (at == null) why = p.addTask(i.getStringExtra("text"));
                else {
                    long due = Reminders.parse(at, Reminders.zone(p.cityTz()));   // the date and time in the TV's own city
                    if (due < 0) return "error: --at is a date and time like 2026-11-05 17:00";
                    int before = i.getIntExtra("before", 0), where = "saver".equals(i.getStringExtra("where")) ? 1 : "home".equals(i.getStringExtra("where")) ? 2 : 0;
                    if (before != Reminders.beforeOf(before)) return "error: --before is 0, 10, 30 or 60 minutes";
                    why = p.addReminder(i.getStringExtra("text"), due, before, Reminders.repeatOf(i.getStringExtra("repeat")), "on".equals(i.getStringExtra("sound")), where);
                    if (why == null) c.sendBroadcast(new Intent(Prefs.CHANGED).setPackage(c.getPackageName()));   // a screen that is up starts over with it
                }
                return why != null ? "error: " + why : "saved\n" + listing(p);
            }
            case "done":
            case "del": {
                int n = i.getIntExtra("n", 0);
                boolean ok = "done".equals(op) ? p.doneTask(n) : p.deleteTask(n);
                return !ok ? "error: no task number " + n + " (list shows the numbers)"
                    : "saved\n" + listing(p);
            }
            case "clear":
                p.clearTasks();
                return "saved\nno tasks";
            default:
                return "error: op is one of list add done del clear";
        }
    }

    /** «صوري»: n is the number list shows (from 1). */
    private static String photos(Context c, Prefs p, Intent i) {
        String op = String.valueOf(i.getStringExtra("op"));
        switch (op) {
            case "list":
                return photoListing(c, p);
            case "add": {
                String path = i.getStringExtra("path");
                java.io.File src = Own.incoming(c);
                if (path != null) {
                    if (!path.matches("/data/local/tmp/urtv-own/[A-Za-z0-9_.-]+") || path.contains(".."))
                        return "error: path must be a file in /data/local/tmp/urtv-own/";
                    src = new java.io.File(path);
                }
                // 4.3 S11: `--es size 123` is a string, which getIntExtra reads as «none» and would skip the check: refused instead
                Object given = i.getExtras() == null ? null : i.getExtras().get("size");
                if (given != null && !(given instanceof Integer)) {
                    if (src.equals(Own.incoming(c))) src.delete();
                    return "error: size must be a number (--ei size BYTES)";
                }
                int size = i.getIntExtra("size", -1);   // what the shell sent: a short or stale file is refused
                String why = size >= 0 && src.length() != size ? "the file is not the one sent (" + src.length() + " of " + size + " bytes)"
                    : Own.add(c, src);
                if (why != null && src.equals(Own.incoming(c))) src.delete();
                return why != null ? "error: " + why : "saved\n" + photoListing(c, p);
            }
            case "del": {
                int n = i.getIntExtra("n", 0);
                return !Own.delete(c, n) ? "error: no photo number " + n + " (list shows the numbers)"
                    : "saved\n" + photoListing(c, p);
            }
            case "clear":
                Own.clear(c);
                return "saved\n" + photoListing(c, p);
            case "mode": {
                String m = i.getStringExtra("mode");
                if (!Own.MIX.equals(m) && !Own.ONLY.equals(m) && !Own.ALBUM.equals(m)) return "error: mode is mix, only or album";
                p.setOwnMode(m);
                p.bumpOwnRev();
                return "saved\n" + photoListing(c, p);
            }
            default:
                return "error: op is one of list add del clear mode";
        }
    }

    private static String photoListing(Context c, Prefs p) {
        int n = Own.count(c);
        StringBuilder b = new StringBuilder("photos: " + n + " of " + Own.max(c) + "\nmode: " + p.ownMode());
        if (n == 0) b.append(" (no photos: ours only)");
        else if (Own.ALBUM.equals(Own.mode(c))) b.append(" (only the album card shows them)");
        else if (!Own.ONLY.equals(Own.mode(c))) b.append(" (they join ours)");
        else b.append(" (only theirs)");
        for (int k = 1; k <= n; k++) b.append('\n').append(k).append(". ").append(Own.describe(c, k));
        return b.toString();
    }

    /** " @ 2026-11-05 17:00 (30 min before, daily, chime)" for a task with a reminder, nothing for one without */
    private static String reminderNote(Task t, java.util.TimeZone tz) {
        if (t.due <= 0) return "";
        List<String> more = new ArrayList<>();
        if (t.before > 0) more.add(t.before + " min before");
        if (t.repeat != Reminders.NO) more.add(Reminders.repeatName(t.repeat));
        if (t.sound) more.add("chime");
        return " @ " + Reminders.format(t.due, tz) + (more.isEmpty() ? "" : " (" + Prefs.join(more, ", ") + ")");
    }

    private static String listing(Prefs p) {
        java.util.TimeZone tz = Reminders.zone(p.cityTz());
        List<Task> all = p.tasks();
        if (all.isEmpty()) return "no tasks";
        StringBuilder b = new StringBuilder();
        for (int k = 0; k < all.size(); k++)
            b.append(k + 1).append(all.get(k).done ? ". [done] " : ". ").append(all.get(k).text).append(reminderNote(all.get(k), tz)).append('\n');
        return b.toString().trim();
    }

    private static String describe(Context c, Prefs p) {
        String[] city = p.city();
        String latest = p.latestVersion();   // what Updater last saw on the release of the current channel
        int newest = Versions.buildOf(latest);
        return "version: " + Versions.displayEn(BuildConfig.MARKETING, BuildConfig.VERSION_CODE)
            + (newest >= 0 ? " (newest: " + Versions.otherEn(BuildConfig.MARKETING, newest) + ("next".equals(p.updateChannel()) ? ", on the next channel" : p.betaOn() ? ", on the beta channel" : "") + ")" : "")
            + "\ncity: " + city[0] + " (" + city[1] + ", " + city[2] + ")"
            + "\ntimezone: " + p.cityTz()
            + "\ncountry: " + p.cityCountry()
            + "\nteams: " + Prefs.join(p.teams(), ", ")
            + "\npanel: " + p.panel() + "\npanel2: " + p.panel2()
            + "\nhome_panel: " + p.homePanel()
            + "\ngreeting: " + (p.greeting() ? "on" : "off")
            + "\ngreetingname: " + (p.greetingName().isEmpty() ? "off" : p.greetingName())
            + "\nlistenpill: " + (p.listenPill() ? "on" : "off")
            + "\nhomephotos: " + (p.homePhotosSame() ? "same" : "own") + "\nhomepacks: " + (p.homePacksOn().isEmpty() ? "none" : PhotoPacks.joinOn(p.homePacksOn())) + "\nhomeours: " + (p.homeOursOn() ? "on" : "off") + "\nhomemine: " + (p.homeMine() == null ? "same" : p.homeMine()) + "\nalbummode: " + p.albumMode() + "\nalbumdate: " + (p.albumDate() ? "on" : "off") + "\nalbumtitle: " + (p.albumTitle() ? "on" : "off") + "\nalbumfit: " + p.albumFit() + "\nalbumsize: " + p.albumSize() + "\ncleartext: " + (p.clearText() ? "on" : "off") + "\nphotoplace: " + (p.photoPlace() ? "on" : "off") + "\nsit: " + p.sit() + "\niconlook: " + (p.iconsCalm() ? "calm" : "own") + "\nkahf: " + (p.fridayKahf() ? "on" : "off") + "\nglow: " + p.glowMode()
            + "\npillshidden: " + (p.pillsHidden().isEmpty() ? "none" : p.pillsHidden()) + "\nmatchapp: " + p.matchApp() + "\nkeyapps: " + p.keyApps()
            + "\nupdatebell: " + (p.updateBell() ? "on" : "off")
            + "\nwatchnext: " + (p.watchNext() ? "on" : "off")
            + "\nhomerows: " + (p.homeRows() ? "on" : "off")
            + "\nappearance: " + p.appearance()
            + "\nlook: " + p.look() + "\ncardglass: " + (p.cardGlass().isEmpty() ? "look" : p.cardGlass())
            + "\naccent: " + (p.accent().isEmpty() ? "default" : p.accent()) + "\nbaropacity: " + p.barPercent() + "\nwalldim: " + p.wallDim() + "\nfocusstyle: " + p.focusStyle()
            + "\nlooksync: " + (p.lookSync() ? "on" : "off") + "\nsurface quick: " + p.surfacePercent(0) + " " + p.surfaceFill(0) + "\nsurface cards: " + p.surfacePercent(1) + " " + p.surfaceFill(1) + "\nsurface tray: " + p.surfacePercent(2) + " " + p.surfaceFill(2)
            + "\npreset: " + p.presetShow()
            + "\ncouch: " + (!p.couchOn() ? "off" : "couch".equals(p.look3()) ? "on" : "on (custom)") + "\nhomelayout: " + p.homeLayout() + "\nsettingsstyle: " + p.settingsStyle() + "\nbackground: " + p.homeBg() + "\nclock: " + p.homeClock() + "\nappsstyle: " + p.appsStyle()
            + "\nscenepacks: " + Prefs.join(p.scenePacks(), ",") + "\nscenestay: " + p.sceneStay()
            + "\nscenetime: " + (p.sceneByTime() ? "on" : "off") + "\nsceneweather: " + (p.sceneByWeather() ? "on" : "off")
            + "\nfavbar: " + p.favBar()
            + "\nmatchestoday: " + (p.matchesToday() ? "on" : "off")
            + "\nmatchbig: " + (p.matchBig() ? "on" : "off") + "\nduaadhan: " + (p.duaAdhan() ? "on" : "off")
            + "\nnightline: " + p.nightLine() + "\ngoldcard: " + p.goldCard()
            + "\nteamcap: " + p.teamCap()
            + "\npagesdark: " + (p.pagesDark() ? "on" : "off")
            + "\nadhanbar: " + (p.adhanBar() ? "on" : "off") + "\nadhanlead: " + p.adhanLead()
            + "\niftar: " + (p.iftarLead() == 0 ? "off" : String.valueOf(p.iftarLead())) + "\ncannon: " + (p.iftarCannon() ? "on" : "off")
            + "\nsuhoor: " + (p.suhoorLead() == 0 ? "off" : String.valueOf(p.suhoorLead())) + "\ntaraweeh: " + (p.taraweehAt().isEmpty() ? "isha" : p.taraweehAt())
            + "\nupdatechannel: " + p.updateChannel()
            + "\nyearstrip: " + (p.yearStrip() ? "on" : "off")
            + "\nsunrise: " + (p.sunrise() ? "on" : "off") + "\nprayerbar: " + (p.prayerBar() ? "on" : "off")
            + "\nwxmore: " + (p.wxMore() ? "on" : "off") + "\nmonths: " + p.months() + "\nverse: " + p.quoteEvery()
            + "\nversekind: " + p.verseKind() + "\nseconds: " + (p.seconds() ? "on" : "off") + "\nbackexit: " + p.homeExit()
            + "\noccasion: " + (p.occasion() ? "on" : "off") + "\nayah: " + (p.saverAyah() ? "on" : "off") + "\nnightdim: " + (p.nightDim() ? "on" : "off") + "\nnightpics: " + (p.nightPics() ? "on" : "off") + "\ntaskspill: " + (p.tasksPill() ? "on" : "off")
            + "\nbacksaver: " + (p.backSaver() ? "on" : "off") + "\nbacktwice: " + (p.backTwice() ? "on" : "off") + "\nhomepass: " + (p.homePass() ? "on" : "off") + "\nfbhide: " + (p.fbHideDone() ? "on" : "off") + "\nkickoff: " + (!p.kickoff() ? "off" : p.kickoffWhistle() ? "on (whistle)" : "on (silent)") + "\nkickoffgoal: " + (p.kickoffGoal() ? "on" : "off") + "\nkickoffend: " + (p.kickoffEnd() ? "on" : "off") + "\nkickoffover: " + (p.kickoffOver() ? "on" : "off") + "\ndatenum: " + (p.dateNum() ? "on" : "off") + "\nsearchpill: " + (p.searchPill() ? "on" : "off")
            + "\nprayermethod: " + p.prayerMethod() + "\nasr: " + p.asr()
            + "\nprayeradj: " + (p.prayerAdjOn() ? "on" : "off") + " " + PrayerAdj.describe(p.prayerAdj())
            + "\nhijrioffset: " + HijriOffset.describe(p.hijriOffset())
            + "\nhijriline: " + (p.hijriShown() ? "on" : "off")
            + "\nminrating: " + p.minRating()
            + "\nphotos: " + p.photoMinutes() + (PhotoInterval.fast(Prefs.ramMb(c)) ? "" : " (30s needs 2 GB; " + Prefs.ramMb(c) + " MB here)")
            + "\ndigits: " + p.digits()
            + "\nclock24: " + ClockSetting.describe(p.clock24())
            + "\nramtier: " + p.ramTierSetting() + " (in use: " + new String[] {"low", "mid", "normal"}[Prefs.ramTier(c)] + ")"
            + "\nlite: " + p.lite() + " (light now: " + (Prefs.lowRam(c) ? "yes" : "no") + ")"
            + "\nlang: " + p.lang()
            + "\nnational: " + p.national()
            + "\ncardstyle: " + p.cardStyle() + "\nformstyle: " + p.formStyle()
            + "\ncardstyle: " + p.cardStyle()
            + "\ncardsize: " + p.cardSize() + "\ncardcorner: " + p.cardCorner() + "\ncards_place: " + p.cardsPlace() + "\nroom: " + roomShow(p) + "\nsidecards: " + p.sideCards() + "\nparts off: " + (p.partsOff().isEmpty() ? "none" : p.partsOff()) + "\nstart: " + (p.startSeen() ? (p.start().isEmpty() ? "same" : p.start()) : "not asked yet")
            + "\ndesign: " + p.design() + "\nbar: " + p.bar() + "\nbarat: " + p.barAt() + "\nwx: " + p.wxAt()
            + "\nmarkets: " + (p.marketsOn() ? "" : "off ") + Prefs.join(p.markets(), ",") + "\nclocksize: " + p.clockSize() + "\nclockface: " + p.clockFace() + "\nmkstyle: " + p.mkStyle()
            + "\nstocks: " + Prefs.join(p.stocks(), ",") + "\nstkchg: " + p.stkChg() + "\nstocks_page: " + p.stocksPage()
            + "\nslot: " + p.slot()
            + "\ncountdown: " + (p.countdownDate().isEmpty() ? "none" : p.countdownDate() + " " + p.countdownName()) + "\ncdmore: " + (p.countdownMore().isEmpty() ? "none" : p.countdownMore())
            + "\nidle: " + idle(Prefs.idleMs(c))
            + "\ngenres: " + Prefs.join(p.list("genres"), ",") + "\nlangs: " + Prefs.join(p.list("langs"), ",")
            + "\nevents: " + Prefs.join(p.list("events"), ",")
            + "\nleagues: " + Prefs.join(p.leagues(), ",")
            + "\nautoupdate: " + p.autoUpdate();
    }

    /** minutes the TV waits before the screensaver, "unknown" when it does not say */
    private static String idle(long ms) {
        if (ms <= 0) return "unknown";
        return ms % 60000 == 0 ? String.valueOf(ms / 60000) : (ms / 1000) + "s";
    }

    /** a real calendar date written YYYY-MM-DD */
    private static boolean isDate(String v) {
        if (!v.matches("\\d{4}-\\d{2}-\\d{2}")) return false;
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        f.setLenient(false);
        ParsePosition pos = new ParsePosition(0);
        return f.parse(v, pos) != null && pos.getIndex() == v.length();
    }

    private static boolean isChoice(String[][] all, String v) {
        for (String[] x : all) if (x[0].equals(v)) return true;
        return false;
    }

    private static String choices(String[][] all) {
        List<String> out = new ArrayList<>();
        for (String[] x : all) out.add(x[0]);
        return Prefs.join(out, " ");
    }

    private static boolean isPanel(String v) {
        for (String[] x : Prefs.PANELS) if (x[0].equals(v)) return true;
        return false;
    }

    private static String panels() {
        return names(Prefs.PANELS);
    }

    private static String names(String[][] table) {
        List<String> out = new ArrayList<>();
        for (String[] x : table) out.add(x[0]);
        return Prefs.join(out, " ");
    }

    /** "Drama,Comedy" -> the same codes, checked against the table; null entry = unknown; "" = all. */
    private static List<String> codes(String raw, String[][] table) {
        if (raw == null) return null;
        List<String> out = new ArrayList<>();
        for (String s : raw.split(",")) {
            s = s.trim();
            if (s.isEmpty()) continue;
            String hit = null;
            for (String[] x : table) if (x[0].equalsIgnoreCase(s)) hit = x[0];
            out.add(hit);
        }
        return out;
    }
}
