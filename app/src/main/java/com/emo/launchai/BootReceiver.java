package com.emo.launchai;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

/** Tablet açılınca ya da uygulama güncellenince, daha önce başlatıldıysa asistanı yeniden başlatır. */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        if (!c.getSharedPreferences("launchai", Context.MODE_PRIVATE).getBoolean("auto", false)) return;
        Intent s = new Intent(c, VoiceService.class);
        try {
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(s);
            else c.startService(s);
        } catch (Exception ignored) {
        }
    }
}
