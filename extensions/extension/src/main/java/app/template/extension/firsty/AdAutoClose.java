package app.template.extension.firsty;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.media.AudioManager;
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
    private static int savedVolume = -1;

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
                if (a == adActivity) {
                    adActivity = null;
                    restoreVolume(a);
                }
            }
        });
    }

    private static void track(Activity a) {
        if (AD_ACTIVITY.equals(a.getClass().getName())) {
            adActivity = a;
            muteVolume(a);
        }
    }

    // The SDK's setAppMuted is only a hint that some ad creatives ignore, so also silence the
    // music stream while the ad is on screen and put it back afterwards.
    private static void muteVolume(Activity a) {
        if (savedVolume >= 0) return;
        try {
            AudioManager am = (AudioManager) a.getSystemService(Context.AUDIO_SERVICE);
            savedVolume = am.getStreamVolume(AudioManager.STREAM_MUSIC);
            am.setStreamVolume(AudioManager.STREAM_MUSIC, 0, 0);
        } catch (Throwable ignored) {
            savedVolume = -1;
        }
    }

    private static void restoreVolume(Activity a) {
        if (savedVolume < 0) return;
        try {
            AudioManager am = (AudioManager) a.getSystemService(Context.AUDIO_SERVICE);
            am.setStreamVolume(AudioManager.STREAM_MUSIC, savedVolume, 0);
        } catch (Throwable ignored) {
        }
        savedVolume = -1;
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
