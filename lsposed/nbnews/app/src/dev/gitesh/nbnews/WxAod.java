package dev.gitesh.nbnews;

import android.os.Handler;
import android.os.Looper;
import java.lang.ref.WeakReference;
import java.lang.reflect.Method;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/** Weather effect keeps playing while AOD shows the wallpaper (Samsung pauses it when not interactive). */
final class WxAod {
    static final String PKG = "com.samsung.android.wallpaper.live";
    static volatile boolean aod;
    static volatile WeakReference<Object> eng = new WeakReference<>(null);
    static final ThreadLocal<int[]> inWx = ThreadLocal.withInitial(() -> new int[1]); // nesting depth
    static Handler main;
    static boolean done;

    static void hook(XC_LoadPackage.LoadPackageParam lp) {
        if (!PKG.equals(lp.packageName) || done) return;
        done = true;
        main = new Handler(Looper.getMainLooper());
        ClassLoader cl = lp.classLoader;
        int n = 0;
        try {
            // AOD state, reported to every engine in this process
            n += XposedBridge.hookAllMethods(XposedHelpers.findClass(PKG + ".sdk.service.LiveWallpaperService$BaseEngine", cl),
                "onDisplayStateChanged", new XC_MethodHook() {
                    @Override protected void afterHookedMethod(MethodHookParam p) {
                        boolean now = "AOD_WITH_WALLPAPER".equals(String.valueOf(p.args[0]));
                        if (now == aod) return;
                        aod = now;
                        XposedBridge.log("WxAod: aod=" + now);
                        if (now) start();
                        else if (!"ON".equals(String.valueOf(p.args[0]))) stop(); // AOD timed out: never animate in the dark
                    }
                }).size();
            Class<?> wx = XposedHelpers.findClass("u3.p", cl);
            // onResume: Samsung skips startAnimation when asleep
            n += XposedBridge.hookAllMethods(wx, "h", new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam p) {
                    if (p.args.length != 0) return;
                    eng = new WeakReference<>(p.thisObject);
                    if (aod) start();
                }
            }).size();
            XC_MethodHook mark = new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam p) { inWx.get()[0]++; }
                @Override protected void afterHookedMethod(MethodHookParam p) { inWx.get()[0]--; }
            };
            n += XposedBridge.hookAllMethods(wx, "E", mark).size();            // shouldTriggerUpdate
            n += XposedBridge.hookAllMethods(wx, "F", mark).size();            // startAnimation (lock-disabled check)
            // KeyguardUtil: no lock screen in use; during AOD act as if it were enabled and showing
            Class<?> kg = XposedHelpers.findClass("m3.i", cl);
            n += XposedBridge.hookAllMethods(kg, "a", force(Boolean.FALSE)).size(); // isLockScreenDisabled
            n += XposedBridge.hookAllMethods(kg, "c", force(Boolean.TRUE)).size();  // keyguard showing
            n += XposedBridge.hookAllMethods(XposedHelpers.findClass("u3.c", cl), "run", mark).size(); // 10 s check
            // PowerUtil.isInteractive: true only inside the weather checks, only during AOD
            n += XposedBridge.hookAllMethods(XposedHelpers.findClass("m3.k", cl), "b", new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam p) {
                    if (aod && inWx.get()[0] > 0) p.setResult(Boolean.TRUE);
                }
            }).size();
            XposedBridge.log("WxAod: " + n + " hooks in " + lp.processName);
        } catch (Throwable t) {
            XposedBridge.log("WxAod: hook failed: " + t);
        }
    }

    static XC_MethodHook force(Boolean v) {
        return new XC_MethodHook() {
            @Override protected void beforeHookedMethod(MethodHookParam p) {
                if (aod && inWx.get()[0] > 0) p.setResult(v);
            }
        };
    }

    static void stop() {
        main.post(() -> {
            Object e = eng.get();
            if (e == null || aod) return;
            try {
                Method h = e.getClass().getDeclaredMethod("H"); // stopAnimation
                h.setAccessible(true);
                h.invoke(e);
                XposedBridge.log("WxAod: stopAnimation (AOD off)");
            } catch (Throwable t) {
                XposedBridge.log("WxAod: stop failed: " + t);
            }
        });
    }

    static void start() {
        main.post(() -> {
            Object e = eng.get();
            if (e == null || !aod) return;
            try {
                Method f = e.getClass().getDeclaredMethod("F");
                f.setAccessible(true);
                XposedBridge.log("WxAod: startAnimation -> " + f.invoke(e));
            } catch (Throwable t) {
                XposedBridge.log("WxAod: start failed: " + t);
            }
        });
    }
}
