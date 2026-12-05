package app.template.extension.firsty;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

/**
 * Patched in as the superclass of Google's AdActivity (instead of android.app.Activity).
 * Swallows any attempt by the ad to open Google Play (store page or the in-app install overlay),
 * so ads can't pop install prompts that need manual dismissal.
 */
@SuppressWarnings("unused")
public class GuardedActivity extends Activity {
    private static final String TAG = "GuardedActivity";
    private static final String VENDING = "com.android.vending";

    @Override
    public void startActivity(Intent intent) {
        if (isPlayIntent(intent)) return;
        super.startActivity(intent);
    }

    @Override
    public void startActivity(Intent intent, Bundle options) {
        if (isPlayIntent(intent)) return;
        super.startActivity(intent, options);
    }

    @Override
    public void startActivityForResult(Intent intent, int requestCode) {
        if (isPlayIntent(intent)) { cancelResult(requestCode); return; }
        super.startActivityForResult(intent, requestCode);
    }

    @Override
    public void startActivityForResult(Intent intent, int requestCode, Bundle options) {
        if (isPlayIntent(intent)) { cancelResult(requestCode); return; }
        super.startActivityForResult(intent, requestCode, options);
    }

    /** The ad waits for Play to report back; tell it the user cancelled so it carries on. */
    private void cancelResult(final int requestCode) {
        new Handler(Looper.getMainLooper()).post(new Runnable() {
            @Override public void run() {
                onActivityResult(requestCode, RESULT_CANCELED, null);
            }
        });
    }

    private static boolean isPlayIntent(Intent i) {
        if (i == null) return false;
        boolean play = false;

        String pkg = i.getPackage();
        ComponentName cn = i.getComponent();
        String action = i.getAction();
        Uri data = i.getData();

        if (pkg != null && pkg.startsWith(VENDING)) play = true;
        else if (cn != null && cn.getPackageName().startsWith(VENDING)) play = true;
        else if (action != null && (action.contains("finsky") || action.contains("vending"))) play = true;
        else if (data != null) {
            String scheme = data.getScheme();
            String host = data.getHost();
            if ("market".equals(scheme)) play = true;
            else if (host != null && (host.equals("play.google.com") || host.equals("market.android.com"))) play = true;
        }

        if (play) Log.i(TAG, "Blocked Play Store launch: " + i);
        return play;
    }
}
