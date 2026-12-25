package sa.urtv.home;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

/**
 * Debug builds only: `am start -n sa.urtv.home/.DebugCleanShot --es preview off|on|factory` opens the page of «الوضع البسيط» for a picture (the real screen is behind a signature
 * permission a shell does not hold): `off` and `on` are its switch, `factory` the second step of the factory interface; `off` puts everything back.
 */
public class DebugCleanShot extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        String state = getIntent().getStringExtra("preview");
        CleanMode.setOn(this, "on".equals(state));   // every picture sets the state it shows; «off» puts it back
        Intent i = "factory".equals(state) ? new Intent().setClassName(getPackageName(), "sa.urtv.home.setup.FactoryActivity") : new Intent(this, CleanActivity.class);
        startActivity(i);
        finish();
    }
}
