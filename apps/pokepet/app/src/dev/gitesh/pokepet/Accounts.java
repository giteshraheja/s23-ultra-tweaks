package dev.gitesh.pokepet;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Plan usage per Claude account (5-hour and weekly %), fed by the Claude Code status line. */
final class Accounts {
    static final class U {
        final String name; final int h5, d7; final long r5, r7, at;
        U(String name, int h5, int d7, long r5, long r7, long at) { this.name = name; this.h5 = h5; this.d7 = d7; this.r5 = r5; this.r7 = r7; this.at = at; }
        boolean fresh() { return System.currentTimeMillis() - at < 6 * 3600_000L && (r5 == 0 || r5 * 1000 > System.currentTimeMillis()); }
    }

    private static final String P = "acct:";

    static void update(Context c, String name, int h5, int d7, long r5, long r7) {
        if (name == null || name.isEmpty()) name = "default";
        Prefs.get(c).edit().putString(P + name, h5 + "," + d7 + "," + r5 + "," + r7 + "," + System.currentTimeMillis())
            .putString("acct_current", name).apply();
    }

    static List<U> all(Context c) {
        List<U> out = new ArrayList<>();
        for (Map.Entry<String, ?> e : Prefs.get(c).getAll().entrySet()) {
            if (!e.getKey().startsWith(P) || !(e.getValue() instanceof String)) continue;
            try {
                String[] f = ((String) e.getValue()).split(",");
                out.add(new U(e.getKey().substring(P.length()), Integer.parseInt(f[0]), Integer.parseInt(f[1]),
                    Long.parseLong(f[2]), Long.parseLong(f[3]), Long.parseLong(f[4])));
            } catch (Exception ignored) {}
        }
        out.sort((a, b) -> Long.compare(b.at, a.at));
        return out;
    }

    static U current(Context c) {
        String n = Prefs.get(c).getString("acct_current", null);
        for (U u : all(c)) if (u.name.equals(n)) return u;
        return null;
    }

    /** Remember which account an event came from (labels show it only when there is more than one). */
    static void seen(Context c, String name) {
        if (name == null || name.isEmpty()) return;
        SharedPreferences p = Prefs.get(c);
        if (!p.contains(P + name)) p.edit().putString(P + name, "-1,-1,0,0," + System.currentTimeMillis()).apply();
        p.edit().putString("acct_current", name).apply();
    }

    static boolean many(Context c) { return all(c).size() > 1; }

    /** 80 % / 95 % of the 5-hour limit: warn once per window. Returns the level just crossed, or 0. */
    static int crossed(Context c, U u) {
        if (u == null || u.h5 < 80) return 0;
        int lvl = u.h5 >= 95 ? 95 : 80;
        String k = "warn:" + u.name + ":" + u.r5;
        SharedPreferences p = Prefs.get(c);
        if (p.getInt(k, 0) >= lvl) return 0;
        SharedPreferences.Editor ed = p.edit().putInt(k, lvl);
        for (String old : p.getAll().keySet()) if (old.startsWith("warn:" + u.name + ":") && !old.equals(k)) ed.remove(old);
        ed.apply();
        return lvl;
    }

    static String resetText(Context c, long epochSec) {
        if (epochSec <= 0) return "";
        return android.text.format.DateFormat.getTimeFormat(c).format(new java.util.Date(epochSec * 1000));
    }

    private Accounts() {}
}
