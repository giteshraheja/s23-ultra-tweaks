package dev.gitesh.pokepet;

import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import java.io.File;
import java.io.FileOutputStream;

/** Yes / No from the notification or the pet's bubble -> files/ans/<id>, read by the waiting hook (as root). */
public class Answer extends BroadcastReceiver {
    static final String ACTION = "dev.gitesh.pokepet.ANSWER";

    @Override public void onReceive(Context c, Intent i) {
        send(c, i.getStringExtra("id"), i.getStringExtra("ans"));
    }

    static void send(Context c, String id, String ans) {
        if (id == null || !id.matches("[A-Za-z0-9_-]{4,40}")) return;
        if (!"allow".equals(ans) && !"deny".equals(ans) && !"terminal".equals(ans)) return;
        try {
            File d = new File(c.getFilesDir(), "ans");
            d.mkdirs();
            d.setExecutable(true, false);
            c.getFilesDir().setExecutable(true, false);
            File tmp = new File(d, id + ".tmp"), f = new File(d, id);
            try (FileOutputStream o = new FileOutputStream(tmp)) { o.write(ans.getBytes()); }
            tmp.setReadable(true, false);
            tmp.renameTo(f);
        } catch (Exception ignored) {}
        c.getSystemService(NotificationManager.class).cancel(Chip.askId(id));
        if (PetService.inst != null) PetService.inst.answered(id, ans);
    }
}
