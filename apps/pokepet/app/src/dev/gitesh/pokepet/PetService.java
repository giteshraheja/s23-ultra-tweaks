package dev.gitesh.pokepet;

import android.app.Notification;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.os.Bundle;
import android.os.Parcelable;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

/** Kept alive by the system (notification access), so no foreground service is needed. Hosts the overlay. */
public class PetService extends NotificationListenerService implements SharedPreferences.OnSharedPreferenceChangeListener {
    static final String CLAUDE = "com.anthropic.claude", DUET = "com.anthropic.aibo", TERMUX = "com.termux";
    static PetService inst;
    static Ev pending;
    static boolean pendingBring;

    private Overlay ov;
    private SharedPreferences p;
    private long lastCc;
    private String lastSig;

    @Override public void onListenerConnected() {
        inst = this;
        p = Prefs.get(this);
        p.registerOnSharedPreferenceChangeListener(this);
        if (ov == null) ov = new Overlay(this);
        if (p.getBoolean(Prefs.SHOW, true) && android.provider.Settings.canDrawOverlays(this)) ov.attach();
        Ev e = pending; pending = null;
        if (e != null) handle(e);
        if (pendingBring) { pendingBring = false; bringBack(); }
    }

    @Override public void onListenerDisconnected() {
        requestRebind(new ComponentName(this, PetService.class));
    }

    @Override public void onDestroy() {
        if (ov != null) ov.detach();
        if (p != null) p.unregisterOnSharedPreferenceChangeListener(this);
        if (inst == this) inst = null;
        super.onDestroy();
    }

    @Override public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        if (ov != null) ov.onConfig();
    }

    @Override public void onSharedPreferenceChanged(SharedPreferences sp, String k) {
        if (ov == null || k == null) return;
        switch (k) {
            case Prefs.SHOW:
                if (sp.getBoolean(Prefs.SHOW, true) && android.provider.Settings.canDrawOverlays(this)) ov.attach(); else ov.detach();
                break;
            case Prefs.DEX: case Prefs.SHINY: case Prefs.REV:
                ov.setPet(sp.getInt(Prefs.DEX, 25), sp.getBoolean(Prefs.SHINY, false));
                ov.play(2000);
                break;
            case Prefs.SIZE: ov.rebuildIfSizeChanged(); break;
            case Prefs.LANDSCAPE_HIDE: ov.onConfig(); break;
        }
    }

    /** From EventReceiver (Claude Code hooks) or the settings test buttons. */
    static void deliver(Context c, Ev e) {
        if (inst != null) inst.handle(e);
        else {
            pending = e;
            try { requestRebind(new ComponentName(c, PetService.class)); } catch (Throwable ignored) {}
        }
    }

    void handle(Ev e) {
        if (!Prefs.src(this, e.src)) return;
        if ("cc".equals(e.src) && !Ev.WORKING.equals(e.state)) lastCc = System.currentTimeMillis();
        if (ov != null && !ov.isAttached() && p.getBoolean(Prefs.SHOW, true) && android.provider.Settings.canDrawOverlays(this)) ov.attach();
        if (Ev.WORKING.equals(e.state)) { if (ov != null) ov.react(e, false); return; }
        Usage.bump(this, e);
        boolean quiet = e.ask == null && p.getBoolean(Prefs.QUIET, true) && looking(e);
        if (ov != null) ov.react(e, quiet);
        if (!quiet) Chip.post(this, e, Pets.load(this, p.getInt(Prefs.DEX, 25), p.getBoolean(Prefs.SHINY, false)),
            e.open != null ? e.open : Chip.launch(this, e.pkg));
    }

    void answered(String id, String ans) {
        if (ov != null) ov.answered(id);
    }

    void bringBack() {
        if (!p.getBoolean(Prefs.SHOW, true)) p.edit().putBoolean(Prefs.SHOW, true).apply();
        if (ov != null) ov.bringBack();
    }

    /** Is the user already looking at Termux / a Claude app? */
    private boolean looking(Ev e) {
        String fg = foreground();
        if (fg == null) return false;
        if (fg.equals(e.pkg)) return true;
        return "cc".equals(e.src) && (fg.equals(TERMUX) || fg.equals(CLAUDE));
    }

    private String foreground() {
        try {
            UsageStatsManager um = getSystemService(UsageStatsManager.class);
            long now = System.currentTimeMillis();
            UsageEvents ue = um.queryEvents(now - 3 * 3600_000L, now);
            UsageEvents.Event ev = new UsageEvents.Event();
            String fg = null;
            while (ue.hasNextEvent()) {
                ue.getNextEvent(ev);
                int t = ev.getEventType();
                if (t == UsageEvents.Event.ACTIVITY_RESUMED) fg = ev.getPackageName();
                else if (t == UsageEvents.Event.ACTIVITY_PAUSED && ev.getPackageName().equals(fg)) fg = null;
            }
            if (!((android.os.PowerManager) getSystemService(POWER_SERVICE)).isInteractive()) return null;
            return fg;
        } catch (Throwable t) { return null; }
    }

    // ---- Claude app / Duet notifications ----
    @Override public void onNotificationPosted(StatusBarNotification sbn) {
        String pkg = sbn.getPackageName();
        if (!CLAUDE.equals(pkg) && !DUET.equals(pkg)) return;
        Notification n = sbn.getNotification();
        String ch = n.getChannelId() == null ? "" : n.getChannelId();
        String src = source(pkg, ch);
        if (src == null) return;
        if ((n.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return;
        Bundle x = n.extras;
        String title = str(x.getCharSequence(Notification.EXTRA_TITLE));
        String text = lastMessage(x);
        if (text == null) text = str(x.getCharSequence(Notification.EXTRA_BIG_TEXT));
        if (text == null || text.isEmpty()) text = str(x.getCharSequence(Notification.EXTRA_TEXT));
        boolean ongoing = (n.flags & Notification.FLAG_ONGOING_EVENT) != 0;
        String sig = sbn.getKey() + "|" + text;
        if (sig.equals(lastSig)) return;               // updates of the same notification
        lastSig = sig;
        if (ongoing) { handle(new Ev(Ev.WORKING, src, title, text, pkg, n.contentIntent, sbn.getKey())); return; }
        // Remote Control mirrors this Termux session: the hook already reacted.
        if ("code".equals(src) && System.currentTimeMillis() - lastCc < 20_000) return;
        boolean hasButtons = false;
        if (n.actions != null) for (Notification.Action a : n.actions) if (a.getRemoteInputs() == null) hasButtons = true;
        String state = looksLikeQuestion(title, text) ? Ev.INPUT : Ev.DONE;
        Ev e = new Ev(state, src, title, text, pkg, n.contentIntent, sbn.getKey());
        if (Ev.INPUT.equals(state) && hasButtons) e.actions = n.actions; // e.g. Allow / Deny from a remote session
        handle(e);
    }

    @Override public void onNotificationRemoved(StatusBarNotification sbn) {
        String pkg = sbn.getPackageName();
        if ((CLAUDE.equals(pkg) || DUET.equals(pkg)) && ov != null) ov.clearIf(sbn.getKey());
    }

    static String source(String pkg, String ch) {
        if (DUET.equals(pkg)) return ch.startsWith("voice") || ch.equals("downloads") ? null : "duet";
        switch (ch) {
            case "completion": return "chat";
            case "bogosort": return "code";
            case "routines": return "task";
            case "compass": return "research";
            case "dispatch": return "dispatch";
            default: return null; // marketing, voice, tts, artifacts
        }
    }

    private static boolean looksLikeQuestion(String title, String text) {
        String s = ((title == null ? "" : title) + " " + (text == null ? "" : text)).toLowerCase();
        return s.contains("needs your") || s.contains("permission") || s.contains("waiting for") || s.contains("approve");
    }

    private static String lastMessage(Bundle x) {
        Parcelable[] m = x.getParcelableArray(Notification.EXTRA_MESSAGES, Parcelable.class);
        if (m == null || m.length == 0) return null;
        Object last = m[m.length - 1];
        if (last instanceof Bundle) return str(((Bundle) last).getCharSequence("text"));
        return null;
    }

    private static String str(CharSequence c) { return c == null ? null : c.toString(); }

    Overlay overlay() { return ov; }
}
