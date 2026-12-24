package com.gokhan.sesbutonu;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.provider.Settings;

public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        if (Prefs.get(c).getBoolean("enabled", false) && Prefs.get(c).getBoolean("boot", true)
                && Settings.canDrawOverlays(c)) {
            start(c);
        }
    }

    static void start(Context c) {
        Intent s = new Intent(c, FloatService.class);
        if (Build.VERSION.SDK_INT >= 26) {
            try {
                Context.class.getMethod("startForegroundService", Intent.class).invoke(c, s);
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        } else {
            c.startService(s);
        }
    }
}
