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
import android.view.accessibility.AccessibilityManager;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityNodeProvider;
import android.webkit.ValueCallback;
import android.webkit.WebView;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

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

    // "Watch another ad" chain
    private static final int MAX_CHAIN = 40;
    private static final long WATCH_START_DELAY_MS = 2500;
    private static final long WATCH_POLL_MS = 1200;
    private static final long WATCH_WINDOW_MS = 40000;
    private static final String WATCH_LABEL = "watch ad";
    private static Activity hostActivity;
    private static boolean rewardPending;
    private static int chain;
    private static long watchDeadline;
    private static boolean watchRunning;
    private static boolean semanticsForced;

    private static String webCandidate;
    private static long webCandidateSince;
    private static long lastWebTap;

    // Finds the smallest visible, clickable element in the top-right corner of the page (main
    // document and same-origin iframes). Returns "x,y,dpr,tag" in CSS pixels or "".
    private static final String FIND_JS =
            "(function(){var best=null;var W=window.innerWidth,H=window.innerHeight;"
            + "function scan(doc,ox,oy){var win=doc.defaultView||window;var els=doc.querySelectorAll('*');"
            + "for(var i=0;i<els.length;i++){var el=els[i];"
            + "if(el.tagName==='IFRAME'){try{if(el.contentDocument){var f=el.getBoundingClientRect();"
            + "scan(el.contentDocument,ox+f.left,oy+f.top);}}catch(e){}continue;}"
            + "var r=el.getBoundingClientRect();if(r.width<14||r.height<14||r.width>110||r.height>110)continue;"
            + "var cs=win.getComputedStyle(el);if(cs.visibility==='hidden'||cs.display==='none'||parseFloat(cs.opacity)<0.1)continue;"
            + "var cx=ox+r.left+r.width/2,cy=oy+r.top+r.height/2;if(cx<0.7*W||cy>0.22*H)continue;"
            + "var clk=el.tagName==='BUTTON'||el.tagName==='A'||el.getAttribute('role')==='button'||!!el.onclick||cs.cursor==='pointer';"
            + "if(!clk)continue;var a=r.width*r.height;if(!best||a<best.a)best={x:cx,y:cy,a:a,t:el.tagName};}}"
            + "scan(document,0,0);"
            + "return best?(Math.round(best.x)+','+Math.round(best.y)+','+window.devicePixelRatio+','+best.t):'';})()";

    // Diagnostic: lists elements in the top quarter of the page and every iframe.
    private static final String DUMP_JS =
            "(function(){var out=[];var W=window.innerWidth,H=window.innerHeight;"
            + "out.push('viewport '+W+'x'+H+' dpr='+window.devicePixelRatio);"
            + "function walk(doc,ox,oy,depth){var win=doc.defaultView||window;var els=doc.querySelectorAll('*');"
            + "for(var i=0;i<els.length;i++){var el=els[i];var r=el.getBoundingClientRect();"
            + "if(el.tagName==='IFRAME'){var ok=false;try{ok=!!el.contentDocument;}catch(e){}"
            + "out.push('IFRAME d'+depth+' '+(ok?'same-origin':'CROSS-ORIGIN')+' src='+String(el.src).slice(0,80)+' rect='+Math.round(ox+r.left)+','+Math.round(oy+r.top)+' '+Math.round(r.width)+'x'+Math.round(r.height));"
            + "if(ok)walk(el.contentDocument,ox+r.left,oy+r.top,depth+1);continue;}"
            + "if(r.width<8||r.height<8||r.width>220||r.height>220)continue;"
            + "var cy=oy+r.top+r.height/2;if(cy>0.3*H)continue;var cs=win.getComputedStyle(el);"
            + "if(cs.visibility==='hidden'||cs.display==='none')continue;"
            + "out.push(el.tagName+' id='+el.id+' cls='+String(el.className&&el.className.baseVal!==undefined?el.className.baseVal:el.className).slice(0,40)+' at '+Math.round(ox+r.left)+','+Math.round(cy)+' '+Math.round(r.width)+'x'+Math.round(r.height)+' cur='+cs.cursor);}}"
            + "walk(document,0,0,0);return out.join('\\n');})()";

    /** Called right before the ad is shown. Registers lifecycle tracking once. */
    public static void prepare(Activity host) {
        if (host == null) return;
        hostActivity = host;
        if (registered) return;
        registered = true;
        host.getApplication().registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
            @Override public void onActivityCreated(Activity a, Bundle b) { track(a); }
            @Override public void onActivityStarted(Activity a) { track(a); }
            @Override public void onActivityResumed(Activity a) {
                if (!AD_ACTIVITY.equals(a.getClass().getName())) hostActivity = a;
                track(a);
            }
            @Override public void onActivityPaused(Activity a) { }
            @Override public void onActivityStopped(Activity a) { }
            @Override public void onActivitySaveInstanceState(Activity a, Bundle b) { }
            @Override public void onActivityDestroyed(Activity a) {
                if (a == adActivity) {
                    adActivity = null;
                    restoreVolume(a);
                    onAdClosed();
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

        WebView web = findWebView(decor);
        if (web != null) webTick(web, now);

        if (dumps < DUMP_AT_MS.length && now - adStart >= DUMP_AT_MS[dumps]) {
            dumps++;
            Log.i(TAG, "View tree dump #" + dumps + ":");
            dump(decor, 0);
            if (web != null) web.evaluateJavascript(DUMP_JS, new ValueCallback<String>() {
                @Override public void onReceiveValue(String value) {
                    logLong("DOM summary: " + value);
                }
            });
        }
    }

    private static WebView findWebView(View v) {
        if (v == null || v.getVisibility() != View.VISIBLE) return null;
        WebView best = null;
        if (v instanceof WebView) best = (WebView) v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                WebView c = findWebView(g.getChildAt(i));
                if (c != null && (best == null || c.getWidth() * c.getHeight() > best.getWidth() * best.getHeight())) best = c;
            }
        }
        return best;
    }

    /** Looks inside the ad's web page for a "next" control and taps it once it has been there ~1s. */
    private static void webTick(final WebView web, final long now) {
        web.evaluateJavascript(FIND_JS, new ValueCallback<String>() {
            @Override public void onReceiveValue(String value) {
                try {
                    String r = value == null ? "" : value.replace("\"", "");
                    if (r.isEmpty() || r.equals("null")) {
                        webCandidate = null;
                        return;
                    }
                    String[] p = r.split(",");
                    String key = p[0] + "," + p[1];
                    long t = SystemClock.uptimeMillis();
                    if (!key.equals(webCandidate)) {
                        webCandidate = key;
                        webCandidateSince = t;
                        Log.i(TAG, "Web candidate next control: " + r);
                    } else if (t - webCandidateSince >= CANDIDATE_VISIBLE_MS && t - lastWebTap >= CLICK_GAP_MS) {
                        lastWebTap = t;
                        float dpr = Float.parseFloat(p[2]);
                        float x = Float.parseFloat(p[0]) * dpr;
                        float y = Float.parseFloat(p[1]) * dpr;
                        Log.i(TAG, "Tapping web control at " + x + "," + y + " (" + r + ")");
                        tapAt(web, x, y);
                    }
                } catch (Throwable th) {
                    Log.w(TAG, "web candidate parse failed: " + value, th);
                }
            }
        });
    }

    private static void tapAt(final View target, final float x, final float y) {
        long t = SystemClock.uptimeMillis();
        MotionEvent down = MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, x, y, 0);
        target.dispatchTouchEvent(down);
        down.recycle();
        HANDLER.postDelayed(new Runnable() {
            @Override public void run() {
                long t2 = SystemClock.uptimeMillis();
                MotionEvent up = MotionEvent.obtain(t2, t2, MotionEvent.ACTION_UP, x, y, 0);
                target.dispatchTouchEvent(up);
                up.recycle();
            }
        }, 60);
    }

    private static void logLong(String text) {
        String t = text.replace("\\n", "\n");
        for (int i = 0; i < t.length(); i += 3000) Log.i(TAG, t.substring(i, Math.min(t.length(), i + 3000)));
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
        rewardPending = true;
        HANDLER.postDelayed(new Runnable() {
            @Override public void run() {
                Activity a = adActivity;
                if (a != null && !a.isFinishing()) a.finish();
            }
        }, CLOSE_DELAY_MS);
    }

    // ---------------------------------------------------------------------------------------
    // After a rewarded ad that paid out, go back to the "Watch ad" button on the Flutter screen
    // and press it again. Flutter only builds its accessibility (semantics) tree when a screen
    // reader is on, so switch it on briefly, find the node labelled "Watch ad", and tap it
    // through the accessibility bridge, exactly as TalkBack would.
    // ---------------------------------------------------------------------------------------

    private static void onAdClosed() {
        if (!rewardPending) return;
        rewardPending = false;
        if (chain >= MAX_CHAIN) {
            Log.i(TAG, "Watch-again chain limit reached (" + MAX_CHAIN + ")");
            return;
        }
        watchDeadline = SystemClock.uptimeMillis() + WATCH_WINDOW_MS;
        if (watchRunning) return;
        watchRunning = true;
        HANDLER.postDelayed(new Runnable() {
            @Override public void run() {
                boolean done = false;
                try {
                    done = watchAgainTick();
                } catch (Throwable t) {
                    Log.w(TAG, "watch-again tick failed", t);
                }
                if (done || SystemClock.uptimeMillis() > watchDeadline || adActivity != null) {
                    watchRunning = false;
                    scheduleSemanticsRestore();
                } else {
                    HANDLER.postDelayed(this, WATCH_POLL_MS);
                }
            }
        }, WATCH_START_DELAY_MS);
    }

    /** @return true once the button was pressed. */
    private static boolean watchAgainTick() throws Exception {
        Activity host = hostActivity;
        if (host == null || host.isFinishing()) return false;
        View flutterView = findFlutterView(host.getWindow().getDecorView());
        if (flutterView == null) return false;
        Object bridge = getField(flutterView, "accessibilityBridge");
        if (bridge == null) return false;

        forceSemantics(host, bridge, true);

        Object treeObj = getField(bridge, "flutterSemanticsTree");
        if (!(treeObj instanceof Map)) return false;
        List<String> labels = new ArrayList<String>();
        for (Object node : ((Map<?, ?>) treeObj).values()) {
            Object labelObj = getField(node, "label");
            if (labelObj == null) continue;
            String label = labelObj.toString().trim();
            if (label.isEmpty()) continue;
            labels.add(label.replace('\n', ' '));
            if (!label.toLowerCase().startsWith(WATCH_LABEL)) continue;

            int id = ((Integer) getField(node, "id")).intValue();
            long flags = ((Long) getField(node, "flags")).longValue();
            int actions = ((Integer) getField(node, "actions")).intValue();
            boolean hasEnabledState = (flags & 0x40L) != 0;   // HAS_ENABLED_STATE
            boolean enabled = (flags & 0x80L) != 0;           // IS_ENABLED
            boolean tappable = (actions & 0x1) != 0;          // Action.TAP
            Log.i(TAG, "Found '" + label.replace('\n', ' ') + "' id=" + id + " flags=" + flags
                    + " actions=" + actions + " tappable=" + tappable
                    + " enabled=" + (!hasEnabledState || enabled));
            if (!tappable || (hasEnabledState && !enabled)) return false;

            chain++;
            Log.i(TAG, "Pressing 'Watch ad' (#" + chain + ")");
            boolean ok = ((AccessibilityNodeProvider) bridge)
                    .performAction(id, AccessibilityNodeInfo.ACTION_CLICK, null);
            Log.i(TAG, "performAction result: " + ok);
            return ok;
        }
        if (SystemClock.uptimeMillis() > watchDeadline - WATCH_WINDOW_MS + 8000) {
            Log.i(TAG, "No 'Watch ad' node yet; labels on screen: " + labels);
        }
        return false;
    }

    /** Turns Flutter's semantics on (as if a screen reader started) unless the system already has one. */
    private static void forceSemantics(Activity host, Object bridge, boolean enable) throws Exception {
        AccessibilityManager am = (AccessibilityManager) host.getSystemService(Context.ACCESSIBILITY_SERVICE);
        if (am != null && am.isEnabled()) return;           // a real service is on; leave things alone
        if (enable == semanticsForced) return;
        Object listener = getField(bridge, "accessibilityStateChangeListener");
        if (!(listener instanceof AccessibilityManager.AccessibilityStateChangeListener)) return;
        ((AccessibilityManager.AccessibilityStateChangeListener) listener).onAccessibilityStateChanged(enable);
        semanticsForced = enable;
        Log.i(TAG, "Flutter semantics " + (enable ? "forced on" : "restored to off"));
    }

    private static void scheduleSemanticsRestore() {
        HANDLER.postDelayed(new Runnable() {
            @Override public void run() {
                if (!semanticsForced || watchRunning) return;
                try {
                    Activity host = hostActivity;
                    if (host == null) return;
                    View fv = findFlutterView(host.getWindow().getDecorView());
                    Object bridge = fv == null ? null : getField(fv, "accessibilityBridge");
                    if (bridge != null) forceSemantics(host, bridge, false);
                } catch (Throwable t) {
                    Log.w(TAG, "restore semantics failed", t);
                }
            }
        }, 4000);
    }

    private static View findFlutterView(View v) {
        if (v == null) return null;
        for (Class<?> c = v.getClass(); c != null; c = c.getSuperclass()) {
            if ("io.flutter.embedding.android.FlutterView".equals(c.getName())) return v;
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                View f = findFlutterView(g.getChildAt(i));
                if (f != null) return f;
            }
        }
        return null;
    }

    private static Object getField(Object o, String name) {
        if (o == null) return null;
        for (Class<?> c = o.getClass(); c != null; c = c.getSuperclass()) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                return f.get(o);
            } catch (NoSuchFieldException e) {
                // try the superclass
            } catch (Throwable t) {
                return null;
            }
        }
        return null;
    }
}
