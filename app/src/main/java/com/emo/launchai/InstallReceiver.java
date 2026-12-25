package com.emo.launchai;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.widget.Toast;

public class InstallReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        int st = i.getIntExtra(PackageInstaller.EXTRA_STATUS, -1);
        if (st == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            Intent confirm = (Intent) i.getParcelableExtra(Intent.EXTRA_INTENT);
            if (confirm != null) {
                confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                try {
                    c.startActivity(confirm);
                } catch (Exception e) {
                    show(c, "Güncelleme onayı açılamadı: " + e.getMessage());
                }
            }
        } else if (st == PackageInstaller.STATUS_SUCCESS) {
            show(c, "Güncelleme başarıyla kuruldu.");
        } else {
            show(c, "Android kurulumu reddetti (" + st + "): " + i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE));
        }
    }
    private void show(Context c, String text) { Reader.caption(text); Toast.makeText(c, text, Toast.LENGTH_LONG).show(); }
}
