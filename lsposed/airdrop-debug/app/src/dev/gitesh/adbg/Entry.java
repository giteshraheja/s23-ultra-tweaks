package dev.gitesh.adbg;

import android.content.Intent;
import android.net.ConnectivityManager;
import android.net.NetworkRequest;
import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;
import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** Log-only AirDrop debug hooks. Logcat tag ADBG. Changes nothing. */
public class Entry implements IXposedHookLoadPackage {
    static final String TAG = "ADBG";
    static final Pattern MATCH = Pattern.compile("(?i)mosey|nearby|sharing|sharelive|quickshare|aware|airdrop");
    static String proc = "?";
    static boolean all;
    static boolean loaded;   // hook once per process   // mosey: log every network call, not only Wi-Fi Aware ones

    // open network callbacks: identity -> "req=<id> t=<ms> <desc>"
    static final Map<Integer, String> open = new LinkedHashMap<>();
    static final Map<Integer, Long> openAt = new LinkedHashMap<>();
    static final Set<Class<?>> hookedCb = new HashSet<>();

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam p) {
        String pn = p.packageName, pr = p.processName == null ? pn : p.processName;
        boolean mosey = "com.google.android.mosey".equals(pn);
        boolean gms = "com.google.android.gms".equals(pn)
                && ("com.google.android.gms".equals(pr) || "com.google.android.gms.persistent".equals(pr));
        boolean qs = "com.samsung.android.app.sharelive".equals(pn);
        if (!(mosey || gms || qs) || !p.isFirstApplication) return;
        synchronized (Entry.class) { if (loaded) return; loaded = true; }
        proc = pr; all = mosey;
        log("loaded in " + pr + " pid=" + android.os.Process.myPid());
        hookContext();
        hookConnectivity();
        hookAware();
        if (mosey) hookConnect();
        if (gms) hookGuard(p.classLoader);
    }

    // ---------- logging ----------
    static void log(String m) {
        try { android.util.Log.i(TAG, "[" + proc + "] " + m); } catch (Throwable ignored) {}
    }

    /** Caller frames above the hooked method (skips framework and hook frames). */
    static String stack() {
        StackTraceElement[] st = Thread.currentThread().getStackTrace();
        int start = 0;
        for (int i = 0; i < st.length; i++) {   // past our frames and the framework's hook trampoline (ends in "callback")
            String c = st[i].getClassName();
            if (c.startsWith("dev.gitesh.") || c.contains("XposedBridge")) start = i + 1;
            else if (start > 0 && st[i].getMethodName().equals("callback")) { start = i + 1; break; }
        }
        while (start < st.length && (st[start].getClassName().equals("android.net.ConnectivityManager")
                || st[start].getClassName().equals("android.app.ContextImpl"))) start++;
        StringBuilder sb = new StringBuilder();
        int n = 0;
        for (int i = start; i < st.length && n < 6; i++) {
            String c = st[i].getClassName();
            if (c.startsWith("java.") || c.startsWith("libcore.") || c.startsWith("Vector_") || c.startsWith("android.app.ContextImpl") || c.startsWith("android.content.ContextWrapper")) continue;
            sb.append(n++ == 0 ? "" : " < ").append(c).append('.').append(st[i].getMethodName()).append(':').append(st[i].getLineNumber());
        }
        return sb.toString();
    }

    /** Overloads call each other: log only the outermost hooked call per thread. */
    static final ThreadLocal<int[]> depth = ThreadLocal.withInitial(() -> new int[1]);
    abstract static class Once extends XC_MethodHook {
        @Override protected final void beforeHookedMethod(MethodHookParam p) { depth.get()[0]++; }
        @Override protected final void afterHookedMethod(MethodHookParam p) {
            int[] d = depth.get();
            try { if (d[0] == 1) after(p); } catch (Throwable t) { log("hook error " + t); } finally { d[0]--; }
        }
        abstract void after(MethodHookParam p) throws Throwable;
    }

    static void hookAll(Class<?> c, String name, XC_MethodHook h) {
        try {
            if (c == null || XposedBridge.hookAllMethods(c, name, h).isEmpty()) log("miss " + (c == null ? "?" : c.getName()) + "." + name);
        } catch (Throwable t) { log("miss " + (c == null ? "?" : c.getName()) + "." + name + " " + t); }
    }

    static Class<?> cls(String n) {
        try { return Class.forName(n, false, null); } catch (Throwable t) { log("miss class " + n); return null; }
    }

    static String args(Object[] a) {
        StringBuilder sb = new StringBuilder();
        if (a != null) for (Object o : a) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(o == null ? "null" : o instanceof Intent ? ((Intent) o).toUri(0) : String.valueOf(o));
        }
        String s = sb.toString();
        return s.length() > 600 ? s.substring(0, 600) + "…" : s;
    }

    static String err(XC_MethodHook.MethodHookParam p) {
        Throwable t = p.getThrowable();
        return t == null ? "" : " THREW " + t;
    }

    // ---------- binds, broadcasts, services ----------
    static void hookContext() {
        Class<?> ci = cls("android.app.ContextImpl");
        XC_MethodHook h = new Once() {
            @Override void after(MethodHookParam p) {
                String a = args(p.args);
                if (!MATCH.matcher(a).find()) return;
                log(p.method.getName() + "(" + a + ") -> " + p.getResult() + err(p) + " | " + stack());
            }
        };
        for (String m : new String[]{"bindService", "bindServiceAsUser", "bindIsolatedService", "unbindService",
                "sendBroadcast", "sendBroadcastAsUser", "sendOrderedBroadcast", "startService", "startForegroundService", "stopService"})
            hookAll(ci, m, h);
    }

    // ---------- network requests / callbacks ----------
    static int reqId(Object cb) {
        for (String f : new String[]{"networkRequest", "mNetworkRequest"}) {
            try {
                Object r = field(cb, f);
                if (r != null) return (Integer) field(r, "requestId");
            } catch (Throwable ignored) {}
        }
        return -1;
    }

    static Object field(Object o, String n) throws Exception {
        for (Class<?> k = o.getClass(); k != null; k = k.getSuperclass()) {
            try { java.lang.reflect.Field f = k.getDeclaredField(n); f.setAccessible(true); return f.get(o); }
            catch (NoSuchFieldException ignored) {}
        }
        return null;
    }

    static Object findCb(Object[] a) {
        if (a != null) for (Object o : a) if (o instanceof ConnectivityManager.NetworkCallback) return o;
        return null;
    }

    static boolean interesting(String a) { return all || a.contains("WIFI_AWARE") || MATCH.matcher(a).find(); }

    static synchronized String openList() {
        StringBuilder sb = new StringBuilder("open=" + open.size());
        long now = System.currentTimeMillis();
        for (Map.Entry<Integer, String> e : open.entrySet())
            sb.append(" {").append(e.getValue()).append(" age=").append((now - openAt.get(e.getKey())) / 1000).append("s}");
        return sb.toString();
    }

    static void hookConnectivity() {
        XC_MethodHook reg = new Once() {
            @Override void after(MethodHookParam p) {
                String a = args(p.args);
                if (!interesting(a)) return;
                Object cb = findCb(p.args);
                if (cb != null) {
                    int id = System.identityHashCode(cb);
                    String req = "req=" + reqId(cb) + " cb=" + cb.getClass().getName() + "@" + Integer.toHexString(id)
                            + (a.contains("WIFI_AWARE") ? " AWARE" : "");
                    synchronized (Entry.class) { open.put(id, req); openAt.put(id, System.currentTimeMillis()); }
                    hookCallbackClass(cb.getClass());
                    log(p.method.getName() + " " + req + err(p) + " | " + stack());
                    log("  " + openList());
                } else log(p.method.getName() + "(" + a + ")" + err(p) + " | " + stack());
            }
        };
        XC_MethodHook unreg = new Once() {
            @Override void after(MethodHookParam p) {
                Object cb = findCb(p.args);
                String was;
                synchronized (Entry.class) {
                    int id = cb == null ? 0 : System.identityHashCode(cb);
                    was = open.remove(id); openAt.remove(id);
                }
                if (was == null && !all) return;
                log(p.method.getName() + " " + (was != null ? was : args(p.args)) + err(p) + " | " + stack());
                log("  " + openList());
            }
        };
        for (String m : new String[]{"requestNetwork", "registerNetworkCallback", "registerDefaultNetworkCallback",
                "registerBestMatchingNetworkCallback"}) hookAll(ConnectivityManager.class, m, reg);
        hookAll(ConnectivityManager.class, "unregisterNetworkCallback", unreg);
        hookAll(ConnectivityManager.class, "releaseNetworkRequest", unreg);
        hookAll(ConnectivityManager.class, "bindProcessToNetwork", new Once() {
            @Override void after(MethodHookParam p) { if (all) log("bindProcessToNetwork(" + args(p.args) + ")"); }
        });
        hookAll(android.net.Network.class, "bindSocket", new Once() {
            @Override void after(MethodHookParam p) {
                if (all) log("Network " + p.thisObject + ".bindSocket" + err(p) + " | " + stack());
            }
        });
    }

    static synchronized void hookCallbackClass(Class<?> c) {
        if (!hookedCb.add(c)) return;
        XC_MethodHook h = new XC_MethodHook() {
            @Override protected void afterHookedMethod(MethodHookParam p) { depth.get()[0]--; }
            @Override protected void beforeHookedMethod(MethodHookParam p) {
                if (++depth.get()[0] != 1) return;
                int id = System.identityHashCode(p.thisObject);
                String o; synchronized (Entry.class) { o = open.get(id); }
                if (o == null && !all) return;
                String a = args(p.args);
                if (p.method.getName().equals("onLinkPropertiesChanged") && a.length() > 400) a = a.substring(0, 400) + "…";
                log("cb " + p.method.getName() + " " + (o != null ? o : "cb@" + Integer.toHexString(id) + " (closed)") + " (" + a + ")");
            }
        };
        for (Class<?> k = c; k != null && k != ConnectivityManager.NetworkCallback.class && k != Object.class; k = k.getSuperclass())
            for (Method m : k.getDeclaredMethods()) {
                String n = m.getName();
                if (n.equals("onAvailable") || n.equals("onLost") || n.equals("onUnavailable") || n.equals("onLosing")
                        || n.equals("onLinkPropertiesChanged") || n.equals("onBlockedStatusChanged")) {
                    try { XposedBridge.hookMethod(m, h); } catch (Throwable t) { log("miss cb " + k.getName() + "." + n); }
                }
            }
    }

    // ---------- Wi-Fi Aware ----------
    static void hookAware() {
        XC_MethodHook h = new Once() {
            @Override void after(MethodHookParam p) {
                log("aware " + p.method.getDeclaringClass().getSimpleName() + "." + p.method.getName()
                        + "(" + args(p.args) + ") on " + p.thisObject + " -> " + p.getResult() + err(p) + " | " + stack());
            }
        };
        hookAll(android.net.wifi.aware.WifiAwareManager.class, "attach", h);
        hookAll(android.net.wifi.aware.WifiAwareSession.class, "close", h);
        hookAll(android.net.wifi.aware.WifiAwareSession.class, "publish", h);
        hookAll(android.net.wifi.aware.WifiAwareSession.class, "subscribe", h);
        hookAll(android.net.wifi.aware.DiscoverySession.class, "close", h);
        hookAll(android.net.wifi.aware.WifiAwareNetworkSpecifier.Builder.class, "build", h);
    }

    // ---------- Play services broadcast guard (26.45: drjg.d(Intent, List allowlist)) ----------
    static void hookGuard(ClassLoader cl) {
        try {
            Class<?> c = Class.forName("drjg", false, cl);
            hookAll(c, "d", new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam p) {
                    try {
                        Object in = p.args[0];
                        String act = in instanceof Intent ? ((Intent) in).getAction() : "?";
                        if (act == null || !MATCH.matcher(act).find()) return;
                        java.util.List<?> l = p.args.length > 1 && p.args[1] instanceof java.util.List ? (java.util.List<?>) p.args[1] : null;
                        log("guard " + act + " allowlist size=" + (l == null ? "null" : l.size())
                                + " hasTU=" + (l != null && l.contains("com.google.android.gms.nearby.sharing.TRANSFER_UPDATE"))
                                + " list=" + l + " | " + stack());
                    } catch (Throwable t) { log("guard hook error " + t); }
                }
            });
        } catch (Throwable t) { log("miss class drjg " + t); }
    }

    // ---------- outgoing connects (Mosey) ----------
    static void hookConnect() {
        hookAll(cls("libcore.io.IoBridge"), "connect", new Once() {
            @Override void after(MethodHookParam p) {
                String a = args(p.args);
                Throwable t = p.getThrowable();
                if (t == null && !a.contains("fe80")) return;
                log("connect(" + a + ")" + (t == null ? " ok" : " FAIL " + t.getMessage()) + " | " + stack());
                if (t != null) log("  " + openList());
            }
        });
    }
}
