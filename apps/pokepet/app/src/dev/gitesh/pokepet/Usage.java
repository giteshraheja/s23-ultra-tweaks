package dev.gitesh.pokepet;

import android.content.Context;
import android.content.SharedPreferences;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Today's reply count drives the pet's "charge" (bolt colour); a short reply history for the settings screen. */
final class Usage {
    static final String[] LEVEL = {"Resting", "Charged", "Supercharged", "Overcharged"};
    private static final int[] DONE = {0xFFFFE14D, 0xFFFFC400, 0xFFFF8A1F, 0xFF5EC8FF};
    static final int ASK = 0xFFFF4D2E;
    static final long IDLE_MS = 30 * 60_000L;

    static String today() { return new SimpleDateFormat("yyyyMMdd", Locale.ROOT).format(new Date()); }

    static int count(Context c) {
        SharedPreferences p = Prefs.get(c);
        return today().equals(p.getString("u_day", "")) ? p.getInt("u_n", 0) : 0;
    }

    static int level(Context c) {
        int n = count(c);
        return n >= 50 ? 3 : n >= 20 ? 2 : n >= 5 ? 1 : 0;
    }

    static int color(Context c, boolean ask) { return ask ? ASK : DONE[level(c)]; }

    static void bump(Context c, Ev e) {
        SharedPreferences p = Prefs.get(c);
        int n = count(c) + 1;
        String line = new SimpleDateFormat("HH:mm", Locale.ROOT).format(new Date(e.at)) + "\t" + e.label()
            + (Ev.INPUT.equals(e.state) ? " (needs you)" : "") + "\t" + (e.text.length() > 160 ? e.text.substring(0, 160) + "…" : e.text).replace('\n', ' ');
        List<String> h = history(c);
        h.add(0, line);
        while (h.size() > 25) h.remove(h.size() - 1);
        p.edit().putString("u_day", today()).putInt("u_n", n).putLong("u_last", e.at).putString("u_hist", String.join("\n", h)).apply();
    }

    static long last(Context c) { return Prefs.get(c).getLong("u_last", 0); }

    static List<String> history(Context c) {
        List<String> out = new ArrayList<>();
        String s = Prefs.get(c).getString("u_hist", "");
        if (!s.isEmpty()) for (String l : s.split("\n")) out.add(l);
        return out;
    }

    private Usage() {}
}
