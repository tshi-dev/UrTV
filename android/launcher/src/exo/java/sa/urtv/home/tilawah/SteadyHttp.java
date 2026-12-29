package sa.urtv.home.tilawah;

import android.net.Uri;

import androidx.media3.common.C;
import androidx.media3.datasource.DataSource;
import androidx.media3.datasource.DataSpec;
import androidx.media3.datasource.TransferListener;

import java.io.EOFException;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 4.5: the network under ExoPlayer. A station (not HLS, whose pieces ExoPlayer asks for one by one) is joined again under the player when its connection
 * breaks (RadioJoin). A surah's answer that ends before the length it promised is a break, not the end of the surah: ExoPlayer asks for the rest from that
 * byte, and the next surah does not begin in the middle of this one.
 */
final class SteadyHttp implements DataSource {
    private static final String ICY = "Icy-MetaData";
    private final DataSource net;
    /** the station's own address (its redirect is followed again for every new connection: it carries a token), null for anything else */
    private final String station;
    private RadioJoin join;
    private DataSpec spec;
    private long left = C.LENGTH_UNSET;

    SteadyHttp(DataSource net, String station) { this.net = net; this.station = station; }

    @Override public void addTransferListener(TransferListener l) { net.addTransferListener(l); }

    @Override public long open(DataSpec asked) throws IOException {
        join = null;
        spec = asked;
        if (station != null && asked.httpRequestHeaders.containsKey(ICY)) {   // the names of what plays are not shown anywhere; between the sound's bytes they would break the joining
            Map<String, String> h = new HashMap<>(asked.httpRequestHeaders);
            h.remove(ICY);
            spec = asked.buildUpon().setHttpRequestHeaders(h).build();
        }
        left = net.open(spec);
        if (station != null && left == C.LENGTH_UNSET && plainSound()) join = new RadioJoin(new RadioJoin.Line() {
            @Override public void join() throws IOException {
                net.open(spec.buildUpon().setUri(StreamUrl.resolve(station, 10_000)).build());
                if (!plainSound()) throw new IOException("another kind of answer");
            }
            @Override public int read(byte[] b, int at, int n) throws IOException { return net.read(b, at, n); }
            @Override public void leave() { try { net.close(); } catch (IOException ignored) { } }
        });
        return left;
    }

    /** MP3 or AAC as it comes, with nothing between: only that can be taken up again in the middle */
    private boolean plainSound() {
        String type = "";
        for (Map.Entry<String, List<String>> e : net.getResponseHeaders().entrySet()) {
            if (e.getKey() == null || e.getValue().isEmpty()) continue;
            if (e.getKey().equalsIgnoreCase("icy-metaint")) return false;
            if (e.getKey().equalsIgnoreCase("content-type")) type = e.getValue().get(0).toLowerCase(java.util.Locale.ROOT);
        }
        return type.startsWith("audio/mpeg") || type.startsWith("audio/mp3") || type.startsWith("audio/aac");
    }

    @Override public int read(byte[] b, int at, int n) throws IOException {
        if (join != null) return join.read(b, at, n);
        int k = net.read(b, at, n);
        if (k > 0 && left != C.LENGTH_UNSET) left -= k;
        if (k == C.RESULT_END_OF_INPUT && left > 0) throw new EOFException("ended " + left + " bytes early");
        return k;
    }

    @Override public Uri getUri() { return net.getUri(); }
    @Override public Map<String, List<String>> getResponseHeaders() { return net.getResponseHeaders(); }
    @Override public void close() throws IOException { net.close(); }
}
