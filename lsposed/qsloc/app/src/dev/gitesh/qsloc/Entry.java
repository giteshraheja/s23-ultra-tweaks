package dev.gitesh.qsloc;

import android.app.Activity;
import android.app.Application;
import android.app.Notification;
import android.app.NotificationManager;
import android.content.ContentResolver;
import android.content.Context;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.os.SystemClock;
import android.os.UserHandle;
import android.provider.Settings;
import android.service.notification.StatusBarNotification;
import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * AirDrop (Mosey) needs Location on to get the Wi-Fi country code.
 * Quick Share opens: Location on if it was off. Quick Share left: back off once no transfer runs.
 * Quick Share holds WRITE_SECURE_SETTINGS, so it may switch Location itself.
 */
public class Entry implements IXposedHookLoadPackage {
    static final String TAG = "QSLOC", PKG = "com.samsung.android.app.sharelive";
    static final String MARK = "qsloc_turned_on";   // Settings.Global: 1 = we turned Location on
    static final long SETTLE = 1500, POLL = 5000, MAX_WAIT = 30 * 60 * 1000;

    static Context ctx;
    static Handler h;
    static int started;
    static long waitSince;
    static final Runnable restore = Entry::tryRestore;

    static void log(String m) { try { android.util.Log.i(TAG, m); } catch (Throwable ignored) {} }

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam p) {
        if (!PKG.equals(p.packageName) || !PKG.equals(p.processName)) return;
        XposedBridge.hookAllMethods(Application.class, "onCreate", new XC_MethodHook() {
            @Override protected void afterHookedMethod(MethodHookParam m) {
                if (ctx == null) init((Application) m.thisObject);
            }
        });
    }

    static void init(Application app) {
        ctx = app;
        h = new Handler(Looper.getMainLooper());
        app.registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
            public void onActivityStarted(Activity a) { if (++started == 1) opened(); }
            public void onActivityStopped(Activity a) {
                if (started > 0 && --started == 0) { waitSince = 0; h.removeCallbacks(restore); h.postDelayed(restore, SETTLE); }
            }
            public void onActivityCreated(Activity a, Bundle b) {}
            public void onActivityResumed(Activity a) {}
            public void onActivityPaused(Activity a) {}
            public void onActivitySaveInstanceState(Activity a, Bundle b) {}
            public void onActivityDestroyed(Activity a) {}
        });
        // process died while we held Location on: finish the job
        if (marked()) h.postDelayed(restore, 3000);
    }

    static LocationManager lm() { return ctx.getSystemService(LocationManager.class); }

    static boolean marked() { return "1".equals(Settings.Global.getString(ctx.getContentResolver(), MARK)); }

    static void mark(boolean on) {
        ContentResolver cr = ctx.getContentResolver();
        try { Settings.Global.putString(cr, MARK, on ? "1" : null); } catch (Throwable t) { log("mark failed: " + t); }
    }

    static boolean setLocation(boolean on) {
        try {
            LocationManager.class.getMethod("setLocationEnabledForUser", boolean.class, UserHandle.class)
                    .invoke(lm(), on, Process.myUserHandle());
            return true;
        } catch (Throwable t) { log("set Location " + on + " failed: " + t); return false; }
    }

    static void opened() {
        h.removeCallbacks(restore);
        try {
            if (lm().isLocationEnabled()) return;
            if (setLocation(true)) { mark(true); log("Quick Share opened: Location on"); }
        } catch (Throwable t) { log("open: " + t); }
    }

    // own ongoing notification = a transfer is still running
    static String transfer() {
        try {
            for (StatusBarNotification s : ctx.getSystemService(NotificationManager.class).getActiveNotifications()) {
                int f = s.getNotification().flags;
                if ((f & (Notification.FLAG_ONGOING_EVENT | Notification.FLAG_FOREGROUND_SERVICE)) != 0)
                    return s.getNotification().getChannelId() + "/" + s.getId();
            }
        } catch (Throwable t) { log("notifications: " + t); }
        return null;
    }

    static void tryRestore() {
        try {
            if (started > 0 || !marked()) return;
            String busy = transfer();
            long now = SystemClock.elapsedRealtime();
            if (busy != null) {
                if (waitSince == 0) { waitSince = now; log("left Quick Share, waiting for transfer " + busy); }
                if (now - waitSince < MAX_WAIT) { h.postDelayed(restore, POLL); return; }
                log("waited 30 min, restoring anyway");
            }
            if (lm().isLocationEnabled() && !setLocation(false)) return;
            mark(false);
            log("left Quick Share: Location off again");
        } catch (Throwable t) { log("restore: " + t); }
    }
}
