package com.pudding;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * Starts {@link BootService} once per kernel boot when "Start at Boot" is enabled.
 * Skips Safe Mode and boots already handled (including after a soft reboot).
 */
public class BootReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || !Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
            return;
        }
        if (!AppPrefs.isStartAtBoot(context)) {
            return;
        }
        if (context.getPackageManager().isSafeMode()) {
            return;
        }
        if (AppPrefs.isCurrentBootHandled(context)) {
            return;
        }
        if (RootRunner.isKsuModuleLoaded() || RootRunner.isRunning()) {
            AppPrefs.markCurrentBootHandled(context);
            return;
        }
        try {
            context.startForegroundService(new Intent(context, BootService.class));
        } catch (Throwable t) {
            Notifier.notify(context,
                    "eGUNS root: Start at Boot blocked",
                    "Could not start background service on boot ("
                            + t.getClass().getSimpleName()
                            + "). Open eGUNS root manually or enable Autostart.",
                    Notifier.ID_AUTO);
        }
    }
}
