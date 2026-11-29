package com.liquidhome.tv;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;
import android.util.Log;

/** Lance la surveillance au démarrage du stick, dès que le Wi-Fi s'allume. */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        Log.i("MenuLiquid", "réveil par " + intent.getAction() + " à " + SystemClock.elapsedRealtime() + " ms");
        context.startService(new Intent(context, HomeWatcher.class));
    }
}
