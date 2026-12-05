package dev.gitesh.moseyfix;

import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.callbacks.XC_LoadPackage;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Mosey keeps its Wi-Fi Aware request open after a share. The next request gets a new network,
 * netd refuses mosey0 for it ("already assigned"), and every connect fails ENETUNREACH.
 * Fix: before a new Aware request, release Mosey's older open Aware requests and wait for that network to go.
 */
public class Entry implements IXposedHookLoadPackage {
    static final String TAG = "MOSEYFIX";
    static boolean loaded;
    // Aware callbacks Mosey registered and hasn't released
    static final Set<Object> open = Collections.newSetFromMap(new IdentityHashMap<>());
    // callbacks we released for Mosey; its own later unregister of them is skipped (it would throw)
    static final Set<Object> released = Collections.newSetFromMap(new IdentityHashMap<>());
    static final ThreadLocal<Boolean> ours = ThreadLocal.withInitial(() -> false);

    static void log(String m) { try { android.util.Log.i(TAG, m); } catch (Throwable ignored) {} }

    static boolean aware(Object[] a) {
        for (Object o : a) if (o instanceof NetworkRequest)
            return ((NetworkRequest) o).hasTransport(NetworkCapabilities.TRANSPORT_WIFI_AWARE);
        return false;
    }

    static Object cb(Object[] a) {
        for (Object o : a) if (o instanceof ConnectivityManager.NetworkCallback) return o;
        return null;
    }

    static int awareNetworks(ConnectivityManager cm) {
        int n = 0;
        try {
            for (Network net : cm.getAllNetworks()) {
                NetworkCapabilities c = cm.getNetworkCapabilities(net);
                if (c != null && c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI_AWARE)) n++;
            }
        } catch (Throwable ignored) {}
        return n;
    }

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam p) {
        if (!"com.google.android.mosey".equals(p.packageName) || !p.isFirstApplication) return;
        synchronized (Entry.class) { if (loaded) return; loaded = true; }

        XposedBridge.hookAllMethods(ConnectivityManager.class, "requestNetwork", new XC_MethodHook() {
            @Override protected void beforeHookedMethod(MethodHookParam p) {
                try {
                    if (!aware(p.args)) return;
                    Object nu = cb(p.args);
                    Object[] old;
                    synchronized (Entry.class) { old = open.toArray(); }
                    ConnectivityManager cm = (ConnectivityManager) p.thisObject;
                    int freed = 0;
                    for (Object o : old) {
                        if (o == nu) continue;
                        ours.set(true);
                        try { cm.unregisterNetworkCallback((ConnectivityManager.NetworkCallback) o); freed++; }
                        catch (Throwable t) { log("release failed: " + t); }
                        finally { ours.set(false); }
                        synchronized (Entry.class) { open.remove(o); released.add(o); }
                    }
                    if (freed == 0) return;
                    long t0 = System.currentTimeMillis();
                    while (awareNetworks(cm) > 0 && System.currentTimeMillis() - t0 < 2000) Thread.sleep(100);
                    log("released " + freed + " stale Aware request(s); old network gone after "
                            + (System.currentTimeMillis() - t0) + " ms (left=" + awareNetworks(cm) + ")");
                } catch (Throwable t) { log("before requestNetwork: " + t); }
            }
            @Override protected void afterHookedMethod(MethodHookParam p) {
                Object c = cb(p.args);
                if (c == null || p.getThrowable() != null || !aware(p.args)) return;
                synchronized (Entry.class) { open.add(c); released.remove(c); }
            }
        });

        XposedBridge.hookAllMethods(ConnectivityManager.class, "unregisterNetworkCallback", new XC_MethodHook() {
            @Override protected void beforeHookedMethod(MethodHookParam p) {
                if (ours.get()) return;
                Object c = cb(p.args);
                if (c == null) return;
                synchronized (Entry.class) {
                    open.remove(c);
                    if (released.remove(c)) p.setResult(null);   // already released by us
                }
            }
        });
        log("loaded pid=" + android.os.Process.myPid());
    }
}
