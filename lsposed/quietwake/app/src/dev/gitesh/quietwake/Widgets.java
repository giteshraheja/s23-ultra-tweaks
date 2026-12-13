// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Gitesh Raheja
package dev.gitesh.quietwake;

import android.appwidget.AppWidgetProviderInfo;

import java.lang.reflect.Field;
import java.util.Set;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

/**
 * system_server: widgets of the apps below get no periodic update alarm. That alarm (updatePeriodMillis, a wakeup alarm) wakes
 * the phone and starts the app every period, screen on or off. Without it the widget still changes whenever the app itself
 * pushes an update (while it is open / playing). AppWidgetServiceImpl.registerForBroadcastsLocked(provider, ids) schedules
 * the alarm only when info.updatePeriodMillis > 0: it is 0 for the length of that call, then put back.
 */
final class Widgets {
    /** Owner's choice 2026-12-13: YouTube Music Now Playing (30 min) refreshes only while the app runs. */
    static final Set<String> NO_PERIODIC = Set.of("com.google.android.apps.youtube.music");

    private static boolean done;
    private static Field info;
    private static final ThreadLocal<Object[]> saved = new ThreadLocal<>();

    static void hook(ClassLoader cl) {
        if (done) return;
        done = true;
        try {
            Class<?> svc = XposedHelpers.findClass("com.android.server.appwidget.AppWidgetServiceImpl", cl);
            int n = XposedBridge.hookAllMethods(svc, "registerForBroadcastsLocked", new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam p) {
                    try {
                        AppWidgetProviderInfo i = info(p.args[0]);
                        if (i == null || i.updatePeriodMillis <= 0 || i.provider == null
                                || !NO_PERIODIC.contains(i.provider.getPackageName())) return;
                        saved.set(new Object[]{i, i.updatePeriodMillis});
                        XposedBridge.log("QuietWake: no periodic update for " + i.provider.flattenToShortString()
                                + " (was " + i.updatePeriodMillis / 60000 + " min)");
                        i.updatePeriodMillis = 0;
                    } catch (Throwable t) { XposedBridge.log("QuietWake: widget before: " + t); }
                }
                @Override protected void afterHookedMethod(MethodHookParam p) {
                    Object[] s = saved.get();
                    if (s == null) return;
                    saved.remove();
                    ((AppWidgetProviderInfo) s[0]).updatePeriodMillis = (Integer) s[1];   // the launcher etc. still see the real value
                }
            }).size();
            XposedBridge.log("QuietWake: widgets " + n + " hook(s)");
        } catch (Throwable t) {
            XposedBridge.log("QuietWake: widgets hook failed: " + t);
        }
    }

    /** Provider.info, found once (the first argument is AppWidgetServiceImpl$Provider). */
    private static AppWidgetProviderInfo info(Object provider) throws ReflectiveOperationException {
        if (provider == null) return null;
        if (info == null) {
            Field f = provider.getClass().getDeclaredField("info");
            f.setAccessible(true);
            info = f;
        }
        Object o = info.get(provider);
        return o instanceof AppWidgetProviderInfo ? (AppWidgetProviderInfo) o : null;
    }
}
