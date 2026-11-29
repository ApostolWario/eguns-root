package com.pudding;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;

import java.util.concurrent.atomic.AtomicBoolean;

import rikka.shizuku.Shizuku;

/**
 * Foreground service invoked by {@link BootReceiver} when "Start at Boot" is enabled.
 * Waits for Shizuku to come online, runs {@link RootRunner} once per kernel boot,
 * and triggers a soft reboot when "Auto Soft Reboot" is enabled.
 */
public class BootService extends Service {

    private static final long SHIZUKU_WAIT_MS = 90_000L;
    private static final long SHIZUKU_POLL_MS = 2_000L;
    private static final AtomicBoolean STARTED = new AtomicBoolean(false);

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        promoteForeground("Starting at boot…");
        if (!STARTED.compareAndSet(false, true)) {
            return START_NOT_STICKY;
        }
        new Thread(this::runBootFlow, "eguns-boot").start();
        return START_NOT_STICKY;
    }

    private void promoteForeground(String text) {
        Notification n = Notifier.buildOngoing(this, "eGUNS root (Start at Boot)", text);
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(Notifier.ID_BOOT, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(Notifier.ID_BOOT, n);
        }
    }

    private void updateOngoing(String text) {
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (nm != null) {
            nm.notify(Notifier.ID_BOOT,
                    Notifier.buildOngoing(this, "eGUNS root (Start at Boot)", text));
        }
    }

    private void runBootFlow() {
        try {
            if (!AppPrefs.isStartAtBoot(this) || AppPrefs.isCurrentBootHandled(this)) {
                return;
            }
            if (!waitForShizuku()) {
                Notifier.notify(this,
                        "eGUNS root: Shizuku not ready at boot",
                        "Start Shizuku and grant permission, then run eGUNS root manually.",
                        Notifier.ID_AUTO);
                return;
            }
            if (RootRunner.isRootedThroughShizuku()) {
                AppPrefs.markCurrentBootHandled(this);
                Notifier.notify(this,
                        "eGUNS root: already rooted",
                        "KernelSU is already active on this boot.",
                        Notifier.ID_AUTO);
                return;
            }

            String pkg = AppPrefs.resolveManagerPackage(this);
            if (pkg.isEmpty()) {
                Notifier.notify(this,
                        "eGUNS root: manager not found",
                        "No installed KernelSU manager was found for Start at Boot.",
                        Notifier.ID_AUTO);
                return;
            }

            AppPrefs.markCurrentBootHandled(this);
            updateOngoing("Running with manager " + pkg + "…");

            final boolean[] succeeded = {false};
            final String[] finalSummary = {""};

            RootRunner runner = new RootRunner(this, pkg, new RootRunner.Sink() {
                @Override
                public void onLine(String line) {
                    if (line != null && !line.isEmpty()) {
                        updateOngoing(line);
                    }
                }

                @Override
                public void onDone(boolean ok, String summary) {
                    succeeded[0] = ok;
                    finalSummary[0] = summary;
                }
            });
            runner.run();

            if (succeeded[0]) {
                if (AppPrefs.isAutoSoftReboot(this)) {
                    updateOngoing("Rooted — performing Auto Soft Reboot…");
                    Notifier.notify(this,
                            "eGUNS root: Auto Soft Reboot",
                            "Root active. Restarting userspace…",
                            Notifier.ID_AUTO);
                    try {
                        Thread.sleep(1500);
                    } catch (InterruptedException ignored) {
                    }
                    String out = RootRunner.performSoftReboot();
                    if (out != null && (out.contains("NO_SU_FOUND")
                            || out.contains("denied")
                            || out.contains("Permission"))) {
                        Notifier.notify(this,
                                "eGUNS root: rooted (soft reboot failed)",
                                "Soft reboot command returned: " + out.trim(),
                                Notifier.ID_AUTO);
                    }
                } else {
                    Notifier.notify(this,
                            "eGUNS root: rooted at boot",
                            finalSummary[0],
                            Notifier.ID_AUTO);
                }
            } else {
                Notifier.notify(this,
                        "eGUNS root: boot run failed",
                        finalSummary[0] + " Reboot and retry.",
                        Notifier.ID_AUTO);
            }
        } catch (Throwable t) {
            Notifier.notify(this,
                    "eGUNS root: boot error",
                    String.valueOf(t),
                    Notifier.ID_AUTO);
        } finally {
            STARTED.set(false);
            stopForeground(STOP_FOREGROUND_REMOVE);
            stopSelf();
        }
    }

    private boolean waitForShizuku() {
        long deadline = System.currentTimeMillis() + SHIZUKU_WAIT_MS;
        updateOngoing("Waiting for Shizuku…");
        while (System.currentTimeMillis() < deadline) {
            try {
                if (Shizuku.pingBinder()
                        && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                    return true;
                }
            } catch (Throwable ignored) {
            }
            try {
                Thread.sleep(SHIZUKU_POLL_MS);
            } catch (InterruptedException e) {
                return false;
            }
        }
        return false;
    }
}
