package sa.urtv.home;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.widget.TextView;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

import sa.urtv.home.tilawah.DayParts;

/**
 * The greeting above the home screen's clock («صباح الخير» from Fajr to Dhuhr, «طاب يومك» to Asr, «مساء الخير» to Isha,
 * «تصبح على خير» after) and under it the weather of the screensaver's city and the next sunrise or sunset.
 *
 * Settings come from the screensaver's ConfigProvider (city, digits and «التحية والطقس»). The weather is asked of
 * Open-Meteo at most once every 30 minutes (the current temperature and weather code, and the air's dust as the screensaver's page asks it: two requests), and only while the greeting is on; the last answer is kept, so a TV that
 * is offline shows the greeting alone. With the setting off the line is the plain good-morning it always was.
 */
final class Greeting {
    static final long REFRESH_MS = 30 * 60 * 1000L;
    /** an answer older than this is not shown: «٣١°» from yesterday is worse than nothing */
    private static final long STALE_MS = 3 * 60 * 60 * 1000L;

    private final Context context;
    private final TextView greeting, weather;
    private final Handler main = new Handler(Looper.getMainLooper());
    private boolean fetching;

    private final java.util.function.BooleanSupplier inFront;   // the home screen is resumed (NetGate)

    /** the audit (H5, «ما تخلي شيء مكرر»): with today's prayer times on the screen, its «المغرب» is the sunset, and «الغروب» is not said again */
    private java.util.function.BooleanSupplier prayersShown = () -> false;
    void prayersShown(java.util.function.BooleanSupplier shown) { prayersShown = shown; }

    Greeting(Context context, TextView greeting, TextView weather, java.util.function.BooleanSupplier inFront) {
        this.inFront = inFront;
        this.context = context;
        this.greeting = greeting;
        this.weather = weather;
    }

    /** the greeting of the day's part ({@code d} null: by the hour alone), with the person's name */
    private static String words(DayParts d, int hour, ConfigSnapshot snap) {
        return GreetingText.withName(d == null ? (hour < 4 || hour >= 22 ? S.t("تصبح على خير") : hour < 12 ? S.t("صباح الخير") : hour < 15 ? S.t("طاب يومك") : S.t("مساء الخير"))
                : GreetingText.greeting(GreetingText.part(System.currentTimeMillis(), d.fajr, d.dhuhr, d.asr, d.isha)), snap.greetingName);
    }

    /** the greeting as the home says it now, for a picture of it (HomeMini) */
    static String words(Context c, ConfigSnapshot snap, int hour) {
        DayParts d = null;
        if (Config.of(snap).on) try { d = DayParts.now(c, snap.placeFragment(), snap.placeTicket()); } catch (RuntimeException ignored) { }
        return words(d, hour, snap);
    }

    /** Called with the clock (every minute, and on resume). hour: the TV's hour, for the plain greeting. */
    void update(int hour, ConfigSnapshot snap) {
        Config s = Config.of(snap);
        if (!s.on) {
            greeting.setText(words(null, hour, snap));
            weather.setVisibility(android.view.View.GONE);
            return;
        }
        DayParts d = null;
        try { d = DayParts.now(context, snap.placeFragment(), snap.placeTicket()); } catch (RuntimeException ignored) { }
        greeting.setText(words(d, hour, snap));

        SharedPreferences sp = prefs();
        long at = sp.getLong("at", 0);
        boolean sameCity = s.lat.equals(sp.getString("lat", "")) && s.lon.equals(sp.getString("lon", ""));
        if (snap.partOff("weather")) {   // 4.4 «أجزاء UrTV»: «الطقس» off, the greeting alone (nothing asked of the network either)
            weather.setVisibility(android.view.View.GONE);
            return;
        }
        if (sameCity && sp.contains("code") && Math.abs(System.currentTimeMillis() - at) < STALE_MS && d != null) {
            String line = GreetingText.weather(sp.getInt("code", -1), GreetingText.seenDust(sp.getFloat("dust", 0), sp.getFloat("vis", -1)), S.tv(s.city), sp.getFloat("temp", 0), s.latin);
            if (!("الغروب".equals(d.sunLabel) && prayersShown.getAsBoolean())) line += "\n" + GreetingText.sun(S.tv(d.sunLabel), d.sunClock, s.latin, s.clock24);   // «الشروق» / «الغروب»: DayParts keeps the Arabic (MainActivity compares it)
            weather.setText(line);
            weather.setVisibility(android.view.View.VISIBLE);
            showIcon(GreetingText.icon(sp.getInt("code", -1), "الشروق".equals(d.sunLabel)));   // the next sun is the sunrise: it is night
        } else {
            weather.setVisibility(android.view.View.GONE);   // offline, or not asked yet: the greeting alone
        }
        // once every 30 minutes; a new city is asked at once, but only once (a failed answer is not asked again at once)
        boolean triedHere = s.lat.equals(sp.getString("triedLat", "")) && s.lon.equals(sp.getString("triedLon", ""));
        // only with the home in front and the display on (NetGate); the next minute tick or the return to the front asks again
        long now = System.currentTimeMillis();
        boolean front = inFront.getAsBoolean(), on = NetGateAndroid.displayOn(context);
        if (!fetching && (triedHere ? NetGate.due(front, on, sp.getLong("tried", 0), REFRESH_MS, now) : NetGate.allowed(front, on))) fetch(s);
    }

    /** «tvOS» (TvosHome): {the temperature, a short word, the city}, by the same rules as the line: null when it is turned off, not known or too old. The digits are the clock's beside it (Digits) */
    String[] now(ConfigSnapshot snap) { return now(context, snap); }

    /** the same for a page that has no greeting (CleanActivity's preview): the last answer that is kept, nothing asked */
    static String[] now(Context c, ConfigSnapshot snap) {
        double[] a = air(c, snap);
        return a == null ? null : new String[] {GreetingText.digits(Math.round(a[0]) + "°", Digits.latin()), GreetingText.brief((int) a[1], a[2]), S.tv(Config.of(snap).city)};
    }

    /** its numbers: {the temperature, the sky's code, the dust that is seen}; null as above */
    static double[] air(Context c, ConfigSnapshot snap) {
        Config s = Config.of(snap);
        SharedPreferences sp = c.getSharedPreferences("greeting", Context.MODE_PRIVATE);
        boolean here = s.lat.equals(sp.getString("lat", "")) && s.lon.equals(sp.getString("lon", ""));
        if (!s.on || snap.partOff("weather") || !here || !sp.contains("code") || System.currentTimeMillis() - sp.getLong("at", 0) >= STALE_MS) return null;
        return new double[] {sp.getFloat("temp", 0), sp.getInt("code", -1), GreetingText.seenDust(sp.getFloat("dust", 0), sp.getFloat("vis", -1))};
    }

    private void fetch(final Config s) {
        fetching = true;
        // counted when asked, not when answered: a TV with no network does not ask again before 30 minutes
        prefs().edit().putLong("tried", System.currentTimeMillis()).putString("triedLat", s.lat).putString("triedLon", s.lon).apply();
        new Thread(() -> {
            try {
                String url = "https://api.open-meteo.com/v1/forecast?latitude=" + s.lat + "&longitude=" + s.lon
                        + "&timezone=" + URLEncoder.encode(s.tz, "UTF-8") + "&current=temperature_2m,weather_code,visibility";
                HttpURLConnection con = (HttpURLConnection) new URL(url).openConnection();
                NetLog.count(String.valueOf(con.getURL()));   // G3: the request log (NetLog)
                con.setConnectTimeout(6000);
                con.setReadTimeout(8000);
                con.setRequestProperty("User-Agent", "urtv-home");
                StringBuilder body = new StringBuilder();
                try (BufferedReader in = new BufferedReader(
                        new InputStreamReader(con.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = in.readLine()) != null) body.append(line);
                } finally {
                    con.disconnect();
                }
                JSONObject cur = new JSONObject(body.toString()).getJSONObject("current");
                SharedPreferences sp = prefs();
                float dust = dust(s);
                long now = System.currentTimeMillis();
                long dustAt = now;
                if (dust < 0) {   // the air-quality request failed: the last good reading of this place stands, not a clear sky
                    boolean sameCity = s.lat.equals(sp.getString("lat", "")) && s.lon.equals(sp.getString("lon", ""));
                    dustAt = sp.getLong("dustAt", 0);
                    dust = sameCity && now - dustAt < STALE_MS ? sp.getFloat("dust", 0) : 0;
                }
                prefs().edit().putLong("dustAt", dustAt).putLong("at", System.currentTimeMillis())
                        .putString("lat", s.lat).putString("lon", s.lon)
                        .putFloat("temp", (float) cur.getDouble("temperature_2m"))
                        .putFloat("dust", dust)
                        .putFloat("vis", (float) cur.optDouble("visibility", -1))
                        .putInt("code", cur.getInt("weather_code")).apply();
                final ConfigSnapshot again = ConfigSnapshot.read(context);   // on this thread: the posted code never asks the screensaver's provider on the UI thread
                main.post(() -> { fetching = false; update(java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY), again); });
            } catch (Exception e) {
                main.post(() -> fetching = false);   // offline or Open-Meteo is down: the last answer, if fresh, stays
            }
        }, "greeting-weather").start();
    }

    /** The larger of the air's pm10 and dust (µg/m³), as the page reads them to say «غبار»; -1 when the request fails. */
    private static float dust(Config s) {
        try {
            String url = "https://air-quality-api.open-meteo.com/v1/air-quality?latitude=" + s.lat + "&longitude=" + s.lon
                    + "&timezone=" + URLEncoder.encode(s.tz, "UTF-8") + "&current=pm10,dust";
            HttpURLConnection con = (HttpURLConnection) new URL(url).openConnection();
            NetLog.count(String.valueOf(con.getURL()));   // G3: the request log (NetLog)
            con.setConnectTimeout(6000);
            con.setReadTimeout(8000);
            con.setRequestProperty("User-Agent", "urtv-home");
            StringBuilder body = new StringBuilder();
            try (BufferedReader in = new BufferedReader(new InputStreamReader(con.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = in.readLine()) != null) body.append(line);
            } finally {
                con.disconnect();
            }
            JSONObject cur = new JSONObject(body.toString()).getJSONObject("current");
            return (float) Math.max(cur.optDouble("pm10", 0), cur.optDouble("dust", 0));
        } catch (Exception e) {
            return -1;   // no answer: the caller keeps the last good reading
        }
    }

    /** 4.3.3: the sky's drawing beside the weather line (GreetingText.icon), in the line's own colour; none for a code we do not know */
    private void showIcon(String key) {
        android.graphics.drawable.Drawable icon = null;
        try {
            int id = key == null ? 0 : ICONS.getOrDefault(key, 0);
            if (id != 0) {
                icon = context.getDrawable(id).mutate();
                int size = Math.round(weather.getTextSize() * 1.6f);
                icon.setBounds(0, 0, size, size);
                icon.setTint(weather.getCurrentTextColor());
            }
        } catch (RuntimeException ignored) { icon = null; }   // a TV that cannot draw the vector: the line alone, as before
        weather.setCompoundDrawablesRelative(icon, null, null, null);
        weather.setCompoundDrawablePadding(icon == null ? 0 : Math.round(weather.getTextSize() * .5f));
    }

    private static final java.util.Map<String, Integer> ICONS = new java.util.HashMap<>();
    static {
        ICONS.put("sun", R.drawable.wx_sun); ICONS.put("moon", R.drawable.wx_moon); ICONS.put("part", R.drawable.wx_part);
        ICONS.put("partnight", R.drawable.wx_partnight); ICONS.put("cloud", R.drawable.wx_cloud); ICONS.put("fog", R.drawable.wx_fog);
        ICONS.put("rain", R.drawable.wx_rain); ICONS.put("snow", R.drawable.wx_snow); ICONS.put("storm", R.drawable.wx_storm);
    }

    private SharedPreferences prefs() {
        return context.getSharedPreferences("greeting", Context.MODE_PRIVATE);
    }

    /** The screensaver's settings this line needs. */
    private static final class Config {
        boolean on = true;   // an older screensaver does not say: on, the default
        String city = S.t("الرياض"), lat = "24.6877", lon = "46.7219", tz = "Asia/Riyadh";
        boolean latin, clock24;

        static Config of(ConfigSnapshot snap) {
            Config s = new Config();
            s.on = snap.greetingOn;
            try {
                String frag = snap.fragment;
                s.latin = snap.latin();   // R-1390: one rule with the clock beside it: English that says nothing is 0123
                if (frag == null) return s;
                for (String part : frag.split("&")) {
                    int eq = part.indexOf('=');
                    if (eq < 0) continue;
                    String key = part.substring(0, eq), value = URLDecoder.decode(part.substring(eq + 1), "UTF-8");
                    switch (key) {
                        case "city": if (!value.trim().isEmpty()) s.city = value.trim(); break;
                        case "lat": if (value.matches("-?\\d+(\\.\\d+)?")) s.lat = value; break;
                        case "lon": if (value.matches("-?\\d+(\\.\\d+)?")) s.lon = value; break;
                        case "tz": if (!value.trim().isEmpty()) s.tz = value.trim(); break;
                        case "clock": s.clock24 = ClockText.isOn(value); break;
                        default: break;
                    }
                }
            } catch (Exception e) {
                // the screensaver is missing or signed with another key: the defaults (Riyadh, on)
            }
            return s;
        }
    }
}
