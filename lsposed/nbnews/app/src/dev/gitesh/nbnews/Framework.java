package dev.gitesh.nbnews;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/** system_server: let Now Brief 7.4 run its PCC services (text classifier, autofill); turn off AI notification parts the S23 can't run. */
final class Framework {
    static final String NB = "com.samsung.android.smartsuggestions";
    static boolean done;

    static void hook(XC_LoadPackage.LoadPackageParam lp) {
        if (done) return;
        done = true;
        int n = 0;
        try {
            Class<?> c = XposedHelpers.findClass("com.android.server.privatecompute.PccSandboxManagerInternal", lp.classLoader);
            // Same as "cmd pcc_sandbox add-allowed-package": no role holds Now Brief on the S23.
            final Method add = c.getDeclaredMethod("addTestAllowedPackage", String.class);
            add.setAccessible(true);
            XC_MethodHook allow = new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam p) {
                    try { add.invoke(p.thisObject, NB); } catch (Throwable t) { XposedBridge.log("NBNews: PCC allow failed: " + t); }
                }
            };
            for (Constructor<?> k : c.getDeclaredConstructors()) { XposedBridge.hookMethod(k, allow); n++; }
            // Fallback if the constructor ran before the module loaded.
            n += XposedBridge.hookAllMethods(c, "isPccAllowedPackage", new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam p) {
                    if (!Boolean.TRUE.equals(p.getResult()) && NB.equals(p.args[1])) p.setResult(Boolean.TRUE);
                }
            }).size();
        } catch (Throwable t) { XposedBridge.log("NBNews: PCC hook failed: " + t); }
        try {
            Class<?> r = XposedHelpers.findClass("com.android.server.notification.NmRune", lp.classLoader);
            // Only NmRune.<clinit> calls it: 1st = priority (left as is), 2nd = summary, 3rd = Now Nudge.
            // S23: no on-device summary model, no PersonalContext service; those two only waste work.
            n += XposedBridge.hookAllMethods(r, "isSupportedLlmVersion", new XC_MethodHook() {
                int calls;
                @Override protected void afterHookedMethod(MethodHookParam p) {
                    if (++calls < 2 || !Boolean.TRUE.equals(p.getResult())) return;
                    p.setResult(Boolean.FALSE);
                    XposedBridge.log("NBNews: AI notification " + (calls == 2 ? "summary" : "nudge") + " off");
                }
            }).size();
        } catch (Throwable t) { XposedBridge.log("NBNews: NmRune hook failed: " + t); }
        XposedBridge.log("NBNews: framework " + n + " hooks in system_server");
    }
}
