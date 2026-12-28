package sa.urtv.home;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Base64;

import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONTokener;

/**
 * R-1072: the followed team's game as the control centre's block shows it: the one under way, else the next one. The home's own card page already has it
 * (its games, and the clubs' crests it keeps); it is asked once when the control centre opens. Nothing is fetched for it and nothing is kept,
 * but the two clubs' large crests (R-1120).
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

    /** the large crests the page may keep beside its small ones (R-1120): so many clubs, so many bytes each */
    static final int LARGE_KEEP = 4, LARGE_BYTES = 150_000;

    /**
     * R-1120: the same two clubs' large pictures ({@code '/small'}, 250 px, of the address the small copy came from), for the control centre's large block. Kept in the
     * page's store beside the small ones. One that is not there yet is asked for once ({@code may}: not in the light mode; and never with no internet); the football
     * home may have shown it already, then it comes from the page's own cache. The answer: "wait" while one is on its way, else the two (data: addresses, '' for none).
     */
    static String large(boolean may) {
        return "(function(){try{if(typeof nextTeamGame!=='function')return '';var n=Date.now(),e=focusGames(n,true)[0]||nextTeamGame(n),K='crestsLarge',wait=false;if(!e)return '';"
                + "var read=function(){try{return JSON.parse(localStorage.getItem(K)||'{}')||{}}catch(x){return {}}},"
                + "keep=function(i,v){var s=read(),k;delete s[i];k=Object.keys(s);while(k.length>=" + LARGE_KEEP + ")delete s[k.shift()];s[i]=v;try{localStorage.setItem(K,JSON.stringify(s))}catch(x){}},"
                + "all=read(),asked=window.largeAsked||(window.largeAsked={});"
                + "var one=function(i){var c=CRESTS[i],u=c&&c.d&&c.u,k=all[i];if(!u||!/^https:/.test(u))return '';if(k&&k.u===u&&k.d)return k.d;"
                + "if(asked[i]===1){wait=true;return ''}if(asked[i]||!" + may + "||navigator.onLine===false||k&&k.u===u&&n-k.t<864e5)return '';asked[i]=1;wait=true;"
                + "var at=/\\/(tiny|small|medium|preview)$/.test(u)?u:u+'/small',had=performance.getEntriesByName(at).length>0,done=function(){asked[i]=2},late=setTimeout(done,10000);"
                + "var take=function(r){if(!r.ok){keep(i,{u:u,t:Date.now()});return}return r.blob().then(function(b){if(!/^image\\/(png|webp|jpeg)$/.test(b.type)||b.size>" + LARGE_BYTES + "){keep(i,{u:u,t:Date.now()});return}"
                + "return new Promise(function(ok){var f=new FileReader();f.onload=function(){keep(i,{u:u,d:f.result});ok()};f.onerror=ok;f.readAsDataURL(b)})})};"
                + "var end=function(){clearTimeout(late);done()};"
                + "fetch(at,{cache:'force-cache'}).catch(function(x){if(had)return fetch(at,{cache:'reload'});throw x}).then(take).then(end,end);return ''};"   // shown before as a plain picture: that copy may not be ours to read
                + "var h=one(String(e.idHomeTeam||'')),a=one(String(e.idAwayTeam||''));return wait?'wait':JSON.stringify({h:h,a:a})}catch(x){return ''}})()";
    }

    /** the page's answer to {@link #large}: "wait", or the two addresses' pictures as they are kept; null for none */
    static String[] largeOf(String answer) {
        try {
            Object s = answer == null || answer.length() > 3 * LARGE_BYTES ? null : new JSONTokener(answer).nextValue();
            if (!(s instanceof String) || !((String) s).startsWith("{")) return null;
            JSONObject o = new JSONObject((String) s);
            return new String[] {o.optString("h"), o.optString("a")};
        } catch (JSONException | RuntimeException e) { return null; }
    }

    /** a large crest at the size it is drawn at, filtered in steps of a half; null when it is not a picture. Off the main thread */
    static Bitmap sharp(String data, int size) {
        Bitmap b = crest(data, 1024);
        if (b == null || size <= 0) return null;
        for (int m = Math.max(b.getWidth(), b.getHeight()); m != size; m = Math.max(b.getWidth(), b.getHeight())) {
            float k = m > 2 * size ? 0.5f : size / (float) m;
            Bitmap next = Bitmap.createScaledBitmap(b, Math.max(1, Math.round(b.getWidth() * k)), Math.max(1, Math.round(b.getHeight() * k)), true);
            if (next != b) b.recycle();
            b = next;
            if (k != 0.5f) break;
        }
        return b;
    }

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
            return new ControlMatch(t, h, a, crest(o.optString("hc"), 256), crest(o.optString("ac"), 256), o.optBoolean("live"), o.optBoolean("tbd"), score(o.optInt("hs", -1)), score(o.optInt("as", -1)), st.length() > 40 ? "" : st);
        } catch (JSONException | RuntimeException e) { return null; }
    }

    private static int score(int n) { return n < 0 || n > 99 ? -1 : n; }

    private static Bitmap crest(String data, int most) {
        int at = data.indexOf(";base64,");
        if (!data.startsWith("data:image/") || at < 0) return null;
        byte[] b = Base64.decode(data.substring(at + 8), Base64.DEFAULT);
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(b, 0, b.length, o);
        if (o.outWidth <= 0 || o.outWidth > most || o.outHeight <= 0 || o.outHeight > most) return null;   // the page keeps the small ones at 48 px
        return BitmapFactory.decodeByteArray(b, 0, b.length);
    }
}
