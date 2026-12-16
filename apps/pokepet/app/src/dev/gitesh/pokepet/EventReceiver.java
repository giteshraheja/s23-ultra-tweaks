package dev.gitesh.pokepet;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Base64;

/** am broadcast -n dev.gitesh.pokepet/.EventReceiver --es state done|input|working --es src cc --es b64 <base64 text> --es title <project> */
public class EventReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        String askId = i.getStringExtra("ask");
        if ("cancel".equals(i.getStringExtra("state"))) {   // hook gave up waiting: the terminal asks instead
            if (askId != null) {
                c.getSystemService(android.app.NotificationManager.class).cancel(Chip.askId(askId));
                if (PetService.inst != null) PetService.inst.answered(askId, "terminal");
            }
            return;
        }
        String text = i.getStringExtra("text");
        String b64 = i.getStringExtra("b64");
        if (b64 != null) try { text = new String(Base64.decode(b64, Base64.DEFAULT), "UTF-8"); } catch (Exception ignored) {}
        String src = i.getStringExtra("src");
        String pkg = i.getStringExtra("pkg");
        if (pkg == null && "cc".equals(src)) pkg = PetService.TERMUX;
        Ev e = new Ev(i.getStringExtra("state"), src, i.getStringExtra("title"), text, pkg, null, "hook");
        if (askId != null && askId.matches("[A-Za-z0-9_-]{4,40}")) e.ask = askId;
        PetService.deliver(c, e);
    }
}
