package app.template.extension.firsty;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

/**
 * Patched in as the superclass of Google's AdActivity (instead of android.app.Activity).
 * Swallows every attempt by the ad to leave the app: Google Play (store page / install overlay),
 * deep links that open other installed apps, browser landing pages. Only launches that target
 * this app's own package are allowed, because the ad SDK needs those internally.
 */
@SuppressWarnings("unused")
public class GuardedActivity extends Activity {
    private static final String TAG = "GuardedActivity";

    @Override
    public void startActivity(Intent intent) {
        if (blocked(intent)) return;
        super.startActivity(intent);
    }

    @Override
    public void startActivity(Intent intent, Bundle options) {
        if (blocked(intent)) return;
        super.startActivity(intent, options);
    }

    @Override
    public void startActivityForResult(Intent intent, int requestCode) {
        if (blocked(intent)) { cancelResult(requestCode); return; }
        super.startActivityForResult(intent, requestCode);
    }

    @Override
    public void startActivityForResult(Intent intent, int requestCode, Bundle options) {
        if (blocked(intent)) { cancelResult(requestCode); return; }
        super.startActivityForResult(intent, requestCode, options);
    }

    /** The ad may wait for the launched app to report back; tell it the user cancelled so it carries on. */
    private void cancelResult(final int requestCode) {
        new Handler(Looper.getMainLooper()).post(new Runnable() {
            @Override public void run() {
                onActivityResult(requestCode, RESULT_CANCELED, null);
            }
        });
    }

    private boolean blocked(Intent i) {
        if (i == null) return false;
        String me = getPackageName();
        ComponentName cn = i.getComponent();
        String pkg = i.getPackage();

        boolean internal = (cn != null && me.equals(cn.getPackageName()))
                || (cn == null && me.equals(pkg));
        if (internal) return false;

        Log.i(TAG, "Blocked external launch from ad: " + i);
        return true;
    }
}
