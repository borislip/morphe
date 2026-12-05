package app.template.extension.firsty;

import android.app.Activity;
import android.app.Application;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

/**
 * Closes the AdMob full-screen ad activity shortly after the reward has been earned, so the ad
 * plays normally (and the real server-side verification fires) but needs no user interaction.
 */
@SuppressWarnings("unused")
public class AdAutoClose {
    private static final String AD_ACTIVITY = "com.google.android.gms.ads.AdActivity";
    private static final long CLOSE_DELAY_MS = 800;

    private static final Handler HANDLER = new Handler(Looper.getMainLooper());
    private static boolean registered;
    private static Activity adActivity;

    /** Called right before the ad is shown. Registers lifecycle tracking once. */
    public static void prepare(Activity host) {
        if (registered || host == null) return;
        registered = true;
        host.getApplication().registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
            @Override public void onActivityCreated(Activity a, Bundle b) { track(a); }
            @Override public void onActivityStarted(Activity a) { track(a); }
            @Override public void onActivityResumed(Activity a) { track(a); }
            @Override public void onActivityPaused(Activity a) { }
            @Override public void onActivityStopped(Activity a) { }
            @Override public void onActivitySaveInstanceState(Activity a, Bundle b) { }
            @Override public void onActivityDestroyed(Activity a) {
                if (a == adActivity) adActivity = null;
            }
        });
    }

    private static void track(Activity a) {
        if (AD_ACTIVITY.equals(a.getClass().getName())) adActivity = a;
    }

    /** Called when the reward has been earned. */
    public static void onRewardEarned() {
        HANDLER.postDelayed(new Runnable() {
            @Override public void run() {
                Activity a = adActivity;
                if (a != null && !a.isFinishing()) a.finish();
            }
        }, CLOSE_DELAY_MS);
    }
}
