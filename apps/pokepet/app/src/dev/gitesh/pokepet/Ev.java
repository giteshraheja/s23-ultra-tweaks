package dev.gitesh.pokepet;

import android.app.Notification;
import android.app.PendingIntent;

/** One thing the pet reacts to. */
final class Ev {
    static final String WORKING = "working", DONE = "done", INPUT = "input";
    final String state, src, title, text, pkg, key;
    final PendingIntent open;
    final long at = System.currentTimeMillis();
    /** Permission request id from the Claude Code hook (answered with Yes/No), or null. */
    String ask;
    /** Buttons copied from the source notification (e.g. Claude app Allow / Deny). */
    Notification.Action[] actions;

    boolean hasChoice() { return ask != null || (actions != null && actions.length > 0); }

    Ev(String state, String src, String title, String text, String pkg, PendingIntent open, String key) {
        this.state = state == null ? DONE : state;
        this.src = src == null ? "?" : src;
        this.title = title == null ? "" : title;
        this.text = clean(text);
        this.pkg = pkg;
        this.open = open;
        this.key = key;
    }

    /** Markdown-ish reply -> one plain line. */
    static String clean(String s) {
        if (s == null) return "";
        s = s.replaceAll("(?s)```.*?```", " [code] ")
             .replaceAll("[*_`#>|]+", "")
             .replaceAll("\\[([^\\]]*)\\]\\([^)]*\\)", "$1")
             .replaceAll("\\s+", " ").trim();
        return s.length() > 400 ? s.substring(0, 400) : s;
    }

    String label() {
        switch (src) {
            case "cc": return "Claude Code";
            case "chat": return "Claude";
            case "code": return "Code session";
            case "duet": return "Duet";
            case "task": return "Scheduled task";
            case "research": return "Research";
            case "dispatch": return "Dispatch";
            default: return "Claude";
        }
    }
}
