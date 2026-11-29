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
 * Waits for Shizuku to come online and lets the system settle before running
 * {@link RootRunner} once per kernel boot, triggering a soft reboot if enabled.
 */
public class BootService extends Service {

    private static final long SHIZUKU_WAIT_MS = 90_000L;
    private static final long SHIZUKU_POLL_MS = 2_000L;
    private static final long BOOT_SETTLE_DELAY_MS = 15_000L;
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

    private void recordLine(StringBuilder logBuf, String line) {
        if (line == null || line.isEmpty()) {
            return;
        }
        logBuf.append(line).append('\n');
        AppPrefs.saveLastBootLog(this, logBuf.toString());
    }

    private void runBootFlow() {
        StringBuilder bootLog = new StringBuilder();
        try {
            if (!AppPrefs.isStartAtBoot(this) || AppPrefs.isCurrentBootHandled(this)) {
                return;
            }
            recordLine(bootLog, "=== Start at Boot triggered ===");
            if (!waitForShizuku()) {
                recordLine(bootLog, "Shizuku not ready within 90s.");
                Notifier.notify(this,
                        "eGUNS root: Shizuku not ready at boot",
                        "Start Shizuku and grant permission, then run eGUNS root manually.",
                        Notifier.ID_AUTO);
                return;
            }
            recordLine(bootLog, "Shizuku ready. Waiting 15s for system to settle…");
            updateOngoing("Shizuku ready — waiting 15s for system to settle…");
            try {
                Thread.sleep(BOOT_SETTLE_DELAY_MS);
            } catch (InterruptedException e) {
                return;
            }

            if (RootRunner.isRootedThroughShizuku()) {
                AppPrefs.markCurrentBootHandled(this);
                recordLine(bootLog, "Already rooted on this boot; skipping.");
                Notifier.notify(this,
                        "eGUNS root: already rooted",
                        "KernelSU is already active on this boot.",
                        Notifier.ID_AUTO);
                return;
            }

            String pkg = AppPrefs.resolveManagerPackage(this);
            if (pkg.isEmpty()) {
                recordLine(bootLog, "No installed KernelSU manager found.");
                Notifier.notify(this,
                        "eGUNS root: manager not found",
                        "No installed KernelSU manager was found for Start at Boot.",
                        Notifier.ID_AUTO);
                return;
            }

            AppPrefs.markCurrentBootHandled(this);
            recordLine(bootLog, "Running with manager: " + pkg);
            updateOngoing("Running with manager " + pkg + "…");

            final boolean[] succeeded = {false};
            final String[] finalSummary = {""};

            RootRunner runner = new RootRunner(this, pkg, new RootRunner.Sink() {
                @Override
                public void onLine(String line) {
                    if (line != null && !line.isEmpty()) {
                        recordLine(bootLog, line);
                        updateOngoing(line);
                    }
                }

                @Override
                public void onDone(boolean ok, String summary) {
                    succeeded[0] = ok;
                    finalSummary[0] = summary == null ? "" : summary;
                    recordLine(bootLog, finalSummary[0]);
                }
            });
            runner.run();

            if (succeeded[0]) {
                if (AppPrefs.isAutoSoftReboot(this)) {
                    recordLine(bootLog, "Auto Soft Reboot enabled — restarting userspace…");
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
                        recordLine(bootLog, "Auto Soft Reboot error: " + out.trim());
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
                String msg = finalSummary[0];
                if (!msg.toLowerCase(java.util.Locale.ROOT).contains("reboot")) {
                    msg = msg + " Reboot and retry.";
                }
                Notifier.notify(this,
                        "eGUNS root: boot run failed",
                        msg,
                        Notifier.ID_AUTO);
            }
        } catch (Throwable t) {
            recordLine(bootLog, "Boot error: " + t);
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
