package ci.urtv.downloader;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URL;

/** am start -n ci.urtv.downloader/.Main --es url http://10.0.2.2:8123/x.apk : fetched into this app's own files, then the TV's installer is opened on it */
public final class Main extends Activity {
    @Override protected void onCreate(Bundle b) { super.onCreate(b); get(getIntent()); }
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); get(i); }

    private void get(Intent i) {
        final String url = i.getStringExtra("url");
        if (url == null) return;
        new Thread(new Runnable() { @Override public void run() {
            try {
                File f = new File(getFilesDir(), url.substring(url.lastIndexOf('/') + 1));
                try (InputStream in = new URL(url).openStream(); OutputStream out = new FileOutputStream(f)) {
                    byte[] buf = new byte[65536];
                    for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
                }
                Log.i("CIDownloader", "got " + f.getName() + " " + f.length());
                startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse("content://ci.urtv.downloader.files/" + f.getName()), "application/vnd.android.package-archive")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
            } catch (Exception e) { Log.e("CIDownloader", "failed", e); }
        } }).start();
    }
}
