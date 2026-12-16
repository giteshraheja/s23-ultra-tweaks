package dev.gitesh.pokepet;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;

/** Status bar text: an Android 16+ Live Update (promoted ongoing) with short critical text. */
final class Chip {
    static final String CH = "reply_chip", CH_ASK = "ask";
    static final int ID = 7;

    static int askId(String id) { return 1000 + (id.hashCode() & 0xFFFF); }

    static void channel(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm.getNotificationChannel(CH) == null) {
            NotificationChannel ch = new NotificationChannel(CH, "Status bar reply text", NotificationManager.IMPORTANCE_LOW);
            ch.setDescription("Shows the first letters of a Claude reply in the status bar for a few seconds");
            ch.setShowBadge(false);
            nm.createNotificationChannel(ch);
        }
        if (nm.getNotificationChannel(CH_ASK) == null) {
            NotificationChannel ch = new NotificationChannel(CH_ASK, "Yes / No questions", NotificationManager.IMPORTANCE_HIGH);
            ch.setDescription("Claude Code asks for permission: answer Yes or No from the pop-up");
            ch.setShowBadge(false);
            ch.setSound(null, null);
            ch.enableVibration(true);
            ch.setVibrationPattern(new long[]{0, 40, 60, 40});
            nm.createNotificationChannel(ch);
        }
    }

    static String shortText(Ev ev, int n) {
        String t = ev.text.isEmpty() ? ev.label() : ev.text;
        if (Ev.INPUT.equals(ev.state)) t = "! " + t;
        t = t.trim();
        return t.length() <= n ? t : t.substring(0, n).trim() + "…";
    }

    static void post(Context c, Ev ev, Drawable sprite, PendingIntent tap) {
        SharedPreferences p = Prefs.get(c);
        if (!p.getBoolean(Prefs.CHIP, true)) return;
        channel(c);
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        int sec = p.getInt(Prefs.CHIP_SEC, 30);
        String head = Pets.name(p.getInt(Prefs.DEX, 25)) + " · " + ev.label() + (Ev.INPUT.equals(ev.state) ? " needs you" : "");
        String body = ev.text.isEmpty() ? (Ev.INPUT.equals(ev.state) ? "Waiting for your answer" : "Reply ready") : ev.text;
        boolean choice = ev.hasChoice();
        Notification.Builder b = new Notification.Builder(c, choice ? CH_ASK : CH)
            .setSmallIcon(R.drawable.ic_ball)
            .setContentTitle(head)
            .setContentText(body)
            .setStyle(new Notification.BigTextStyle().bigText(body))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(true)
            .setTimeoutAfter(choice ? 10 * 60_000L : sec * 1000L)
            .setCategory(Notification.CATEGORY_STATUS)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setPublicVersion(new Notification.Builder(c, CH).setSmallIcon(R.drawable.ic_ball)
                .setContentTitle(ev.label()).setContentText("New reply").build())
            .setContentIntent(tap)
            .setAutoCancel(true);
        if (ev.ask != null) {
            b.addAction(new Notification.Action.Builder(null, "Yes", answer(c, ev.ask, "allow")).build());
            b.addAction(new Notification.Action.Builder(null, "No", answer(c, ev.ask, "deny")).build());
            b.addAction(new Notification.Action.Builder(null, "In terminal", answer(c, ev.ask, "terminal")).build());
        } else if (ev.actions != null) {
            int k = 0;
            for (Notification.Action a : ev.actions) if (a.getRemoteInputs() == null && k++ < 3) b.addAction(a);
        }
        Bitmap big = bitmap(sprite);
        if (big != null) b.setLargeIcon(big);
        String st = shortText(ev, p.getInt(Prefs.CHIP_LEN, 10));
        try { Notification.Builder.class.getMethod("setShortCriticalText", String.class).invoke(b, st); } catch (Throwable ignored) {}
        try { Notification.Builder.class.getMethod("setRequestPromotedOngoing", boolean.class).invoke(b, true); } catch (Throwable ignored) {}
        Notification n = b.build();
        n.extras.putBoolean("android.requestPromotedOngoing", true);
        n.extras.putString("android.shortCriticalText", st);
        try { nm.notify(ev.ask != null ? askId(ev.ask) : ID, n); } catch (Throwable ignored) {}
    }

    static PendingIntent answer(Context c, String id, String ans) {
        Intent i = new Intent(Answer.ACTION).setClass(c, Answer.class).putExtra("id", id).putExtra("ans", ans);
        return PendingIntent.getBroadcast(c, (id + ans).hashCode(), i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    static void clear(Context c) {
        try { c.getSystemService(NotificationManager.class).cancel(ID); } catch (Throwable ignored) {}
    }

    /** "promotable=true canPost=true" for the settings screen. */
    static String status(Context c) {
        StringBuilder s = new StringBuilder();
        try {
            NotificationManager nm = c.getSystemService(NotificationManager.class);
            Object can = NotificationManager.class.getMethod("canPostPromotedNotifications").invoke(nm);
            s.append("live updates allowed: ").append(can);
        } catch (Throwable t) { s.append("live updates: not on this Android"); }
        return s.toString();
    }

    static Bitmap bitmap(Drawable d) {
        if (d == null) return null;
        try {
            int w = Math.max(1, d.getIntrinsicWidth()), h = Math.max(1, d.getIntrinsicHeight());
            Bitmap bm = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas cv = new Canvas(bm);
            d.setBounds(0, 0, w, h);
            d.draw(cv);
            return bm;
        } catch (Throwable t) { return null; }
    }

    static PendingIntent launch(Context c, String pkg) {
        Intent i = pkg == null ? null : c.getPackageManager().getLaunchIntentForPackage(pkg);
        if (i == null) i = new Intent(c, SettingsActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return PendingIntent.getActivity(c, pkg == null ? 0 : pkg.hashCode(), i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    private Chip() {}
}
