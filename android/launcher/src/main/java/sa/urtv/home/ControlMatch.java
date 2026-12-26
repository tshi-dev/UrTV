package sa.urtv.home;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Base64;

import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONTokener;

/**
 * R-1072: the followed team's game as the control centre's block shows it: the one under way, else the next one. The home's own card page already has it
 * (its games, and the clubs' crests it keeps); it is asked once when the control centre opens. Nothing is fetched for it and nothing is kept.
 */
final class ControlMatch {
    /**
     * The question, asked in the home's card page (the page is given no interface): '' when it knows no game. A crest is the page's own small copy
     * (a data: address in its store), never an address on the network; a club without one is said by its name.
     */
    static final String ASK = "(function(){try{if(typeof nextTeamGame!=='function')return '';var n=Date.now(),e=focusGames(n,true)[0]||nextTeamGame(n);if(!e)return '';"
            + "var c=function(i){var r=CRESTS[String(i||'')],d=r&&r.d||'';return /^data:image\\/(png|webp|jpeg);base64,/.test(d)&&d.length<60000?d:''},l=!!fbLive(e,n),s=l&&!!fbScored(e);"
            + "return JSON.stringify({t:fbKick(e),tbd:!!timeTbd(e),h:teamAr(e.strHomeTeam,e.idHomeTeam),a:teamAr(e.strAwayTeam,e.idAwayTeam),hc:c(e.idHomeTeam),ac:c(e.idAwayTeam),"
            + "live:l,hs:s?+e.intHomeScore:-1,as:s?+e.intAwayScore:-1,st:l?liveStatus(e,fbClock(fbKick(e))):''})}catch(x){return ''}})()";

    final long t;
    final String h, a, status;
    final Bitmap homeCrest, awayCrest;   // both or none
    final boolean live, noTime;
    final int hs, as;   // -1: no score

    ControlMatch(long t, String h, String a, Bitmap homeCrest, Bitmap awayCrest, boolean live, boolean noTime, int hs, int as, String status) {
        this.t = t; this.h = h; this.a = a; this.live = live; this.noTime = noTime; this.hs = hs; this.as = as; this.status = status;
        boolean both = homeCrest != null && awayCrest != null;
        this.homeCrest = both ? homeCrest : null;
        this.awayCrest = both ? awayCrest : null;
    }

    /** what of it stands in the picture, without the crests */
    String said() { return h + "|" + a + "|" + t + "|" + live + "|" + noTime + "|" + hs + "|" + as + "|" + status; }

    /** the page's answer as evaluateJavascript hands it over (a JSON string with the JSON in it); null when it has no game or is not what was asked for */
    static ControlMatch read(String answer) {
        try {
            Object s = answer == null || answer.length() > 300_000 ? null : new JSONTokener(answer).nextValue();
            if (!(s instanceof String) || !((String) s).startsWith("{")) return null;
            JSONObject o = new JSONObject((String) s);
            String h = o.optString("h").trim(), a = o.optString("a").trim();
            long t = o.optLong("t");
            if (h.isEmpty() || a.isEmpty() || h.length() > 60 || a.length() > 60 || t <= 0) return null;
            String st = o.optString("st");
            return new ControlMatch(t, h, a, crest(o.optString("hc")), crest(o.optString("ac")), o.optBoolean("live"), o.optBoolean("tbd"), score(o.optInt("hs", -1)), score(o.optInt("as", -1)), st.length() > 40 ? "" : st);
        } catch (JSONException | RuntimeException e) { return null; }
    }

    private static int score(int n) { return n < 0 || n > 99 ? -1 : n; }

    private static Bitmap crest(String data) {
        int at = data.indexOf(";base64,");
        if (!data.startsWith("data:image/") || at < 0) return null;
        byte[] b = Base64.decode(data.substring(at + 8), Base64.DEFAULT);
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(b, 0, b.length, o);
        if (o.outWidth <= 0 || o.outWidth > 256 || o.outHeight <= 0 || o.outHeight > 256) return null;   // the page keeps them at 48 px
        return BitmapFactory.decodeByteArray(b, 0, b.length);
    }
}
