package dev.gitesh.nbnews;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/** Now Brief: News card needs AI version >= 20271; force only that flag on. */
public class Entry implements IXposedHookLoadPackage {
    static final String PKG = "com.samsung.android.smartsuggestions";
    static final String RUNE = PKG + ".featureconfig.rune.Rune";
    static boolean done;

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lp) {
        if ("android".equals(lp.packageName)) { Framework.hook(lp); return; }
        if (WxAod.PKG.equals(lp.packageName)) { WxAod.hook(lp); return; }
        if (!PKG.equals(lp.packageName) || done) return;
        done = true;
        XC_MethodHook on = new XC_MethodHook() {
            @Override protected void beforeHookedMethod(MethodHookParam p) { p.setResult(Boolean.TRUE); }
        };
        try {
            Class<?> c = XposedHelpers.findClass(RUNE, lp.classLoader);
            int n = XposedBridge.hookAllMethods(c, "getSUPPORT_TABOOLA_NEWS_CARD", on).size()
                  + XposedBridge.hookAllMethods(c, "SUPPORT_TABOOLA_NEWS_CARD_delegate$lambda$0", on).size();
            XposedBridge.log("NBNews: " + n + " hooks in " + lp.processName);
        } catch (Throwable t) {
            XposedBridge.log("NBNews: hook failed: " + t);
        }
    }
}
