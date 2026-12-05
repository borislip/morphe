package app.template.extension.firsty;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.media.AudioManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;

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

    private static final String TAG = "AdAutoClose";
    private static final long POLL_MS = 700;
    private static final long CANDIDATE_VISIBLE_MS = 1000;
    private static final long CLICK_GAP_MS = 2500;
    private static final long[] DUMP_AT_MS = {3000, 8000, 15000, 30000};

    private static long adStart;
    private static int dumps;
    private static long lastClick;
    private static View lastCandidate;
    private static long candidateSince;
    private static boolean polling;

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
            boolean isNew = adActivity != a;
            adActivity = a;
            muteVolume(a);
            if (isNew) {
                adStart = SystemClock.uptimeMillis();
                dumps = 0;
                lastClick = 0;
                lastCandidate = null;
                startPolling();
            }
        }
    }

    // Ad pods show several ads in a row, each ended by a small "next" control in the top-right
    // corner, and the reward only fires after the last one. Tap that control when it appears.
    private static void startPolling() {
        if (polling) return;
        polling = true;
        HANDLER.postDelayed(new Runnable() {
            @Override public void run() {
                Activity a = adActivity;
                if (a == null) {
                    polling = false;
                    return;
                }
                try {
                    tick(a);
                } catch (Throwable t) {
                    Log.w(TAG, "tick failed", t);
                }
                HANDLER.postDelayed(this, POLL_MS);
            }
        }, POLL_MS);
    }

    private static void tick(Activity a) {
        long now = SystemClock.uptimeMillis();
        View decor = a.getWindow().getDecorView();

        View c = findCandidate(decor, decor.getWidth(), decor.getHeight(), a.getResources().getDisplayMetrics().density);
        if (c == null) {
            lastCandidate = null;
        } else if (c != lastCandidate) {
            lastCandidate = c;
            candidateSince = now;
            Log.i(TAG, "Candidate next control: " + describe(c));
        } else if (now - candidateSince >= CANDIDATE_VISIBLE_MS && now - lastClick >= CLICK_GAP_MS) {
            lastClick = now;
            Log.i(TAG, "Tapping next control: " + describe(c));
            tap(decor, c);
        }

        if (dumps < DUMP_AT_MS.length && now - adStart >= DUMP_AT_MS[dumps]) {
            dumps++;
            Log.i(TAG, "View tree dump #" + dumps + ":");
            dump(decor, 0);
        }
    }

    /** Small, clickable, visible view in the top-right corner of the screen. */
    private static View findCandidate(View v, int w, int h, float density) {
        if (v == null || w <= 0 || v.getVisibility() != View.VISIBLE || v.getAlpha() < 0.1f) return null;
        int max = (int) (72 * density);
        int min = (int) (16 * density);
        int vw = v.getWidth();
        int vh = v.getHeight();
        if (v.isShown() && v.isClickable() && vw >= min && vw <= max && vh >= min && vh <= max) {
            int[] loc = new int[2];
            v.getLocationInWindow(loc);
            float cx = loc[0] + vw / 2f;
            float cy = loc[1] + vh / 2f;
            if (cx > 0.75f * w && cy < 0.2f * h) return v;
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = g.getChildCount() - 1; i >= 0; i--) {
                View found = findCandidate(g.getChildAt(i), w, h, density);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static void tap(final View decor, View target) {
        int[] loc = new int[2];
        target.getLocationInWindow(loc);
        final float x = loc[0] + target.getWidth() / 2f;
        final float y = loc[1] + target.getHeight() / 2f;
        long t = SystemClock.uptimeMillis();
        final MotionEvent down = MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, x, y, 0);
        decor.dispatchTouchEvent(down);
        down.recycle();
        HANDLER.postDelayed(new Runnable() {
            @Override public void run() {
                long t2 = SystemClock.uptimeMillis();
                MotionEvent up = MotionEvent.obtain(t2, t2, MotionEvent.ACTION_UP, x, y, 0);
                decor.dispatchTouchEvent(up);
                up.recycle();
            }
        }, 60);
    }

    private static String describe(View v) {
        int[] loc = new int[2];
        v.getLocationInWindow(loc);
        return v.getClass().getName() + " id=" + v.getId() + " at " + loc[0] + "," + loc[1]
                + " size " + v.getWidth() + "x" + v.getHeight()
                + " clickable=" + v.isClickable() + " shown=" + v.isShown();
    }

    private static void dump(View v, int depth) {
        StringBuilder pad = new StringBuilder();
        for (int i = 0; i < depth; i++) pad.append("  ");
        Log.i(TAG, pad + describe(v));
        if (v instanceof ViewGroup && depth < 12) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) dump(g.getChildAt(i), depth + 1);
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
