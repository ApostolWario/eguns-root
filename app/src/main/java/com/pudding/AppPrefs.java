package com.pudding;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;

import java.io.BufferedReader;
import java.io.FileReader;
import java.util.Locale;

public final class AppPrefs {

    public static final String PREFS_NAME = "cfg";
    public static final String KEY_KSU_PKG = "ksu_pkg";
    public static final String KEY_START_AT_BOOT = "start_at_boot";
    public static final String KEY_AUTO_SOFT_REBOOT = "auto_soft_reboot";
    private static final String KEY_LAST_BOOT_ID = "last_boot_id";
    private static final String KEY_LAST_BOOT_LOG = "last_boot_log";
    private static final String KEY_LAST_BOOT_LOG_ID = "last_boot_log_id";

    public static final String DEFAULT_SPOOF_PKG = "kqvdie.zeykvw.hpbcyd";

    private static final String[] KNOWN_MANAGERS = {
            DEFAULT_SPOOF_PKG,
            "me.weishu.kernelsu",
            "com.rifsxd.ksunext",
            "com.sukisu.ultra",
            "com.resukisu.resukisu",
    };

    private AppPrefs() {
    }

    public static SharedPreferences get(Context ctx) {
        return ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public static String getKsuPackage(Context ctx) {
        return get(ctx).getString(KEY_KSU_PKG, "");
    }

    public static void setKsuPackage(Context ctx, String pkg) {
        get(ctx).edit().putString(KEY_KSU_PKG, pkg == null ? "" : pkg.trim()).apply();
    }

    public static boolean isStartAtBoot(Context ctx) {
        return get(ctx).getBoolean(KEY_START_AT_BOOT, false);
    }

    public static void setStartAtBoot(Context ctx, boolean enabled) {
        get(ctx).edit().putBoolean(KEY_START_AT_BOOT, enabled).apply();
    }

    public static boolean isAutoSoftReboot(Context ctx) {
        return get(ctx).getBoolean(KEY_AUTO_SOFT_REBOOT, false);
    }

    public static void setAutoSoftReboot(Context ctx, boolean enabled) {
        get(ctx).edit().putBoolean(KEY_AUTO_SOFT_REBOOT, enabled).apply();
    }

    /**
     * Unique kernel boot UUID from /proc/sys/kernel/random/boot_id.
     * Stays unchanged across a soft reboot and changes on a full hardware reboot.
     */
    public static String readBootId() {
        try (BufferedReader r = new BufferedReader(
                new FileReader("/proc/sys/kernel/random/boot_id"))) {
            String line = r.readLine();
            return line == null ? "" : line.trim();
        } catch (Throwable ignored) {
            return "";
        }
    }

    public static void markCurrentBootHandled(Context ctx) {
        String bootId = readBootId();
        if (!bootId.isEmpty()) {
            get(ctx).edit().putString(KEY_LAST_BOOT_ID, bootId).apply();
        }
    }

    public static boolean isCurrentBootHandled(Context ctx) {
        String bootId = readBootId();
        if (bootId.isEmpty()) {
            return false;
        }
        String last = get(ctx).getString(KEY_LAST_BOOT_ID, "");
        return bootId.equals(last);
    }

    public static void saveLastBootLog(Context ctx, String logText) {
        String bootId = readBootId();
        get(ctx).edit()
                .putString(KEY_LAST_BOOT_LOG, logText == null ? "" : logText)
                .putString(KEY_LAST_BOOT_LOG_ID, bootId)
                .apply();
    }

    /** Returns the saved Start-at-Boot log if it belongs to the current kernel boot. */
    public static String getCurrentBootLog(Context ctx) {
        String bootId = readBootId();
        String savedId = get(ctx).getString(KEY_LAST_BOOT_LOG_ID, "");
        if (!bootId.isEmpty() && !bootId.equals(savedId)) {
            return "";
        }
        return get(ctx).getString(KEY_LAST_BOOT_LOG, "");
    }

    public static void clearLastBootLog(Context ctx) {
        get(ctx).edit().remove(KEY_LAST_BOOT_LOG).remove(KEY_LAST_BOOT_LOG_ID).apply();
    }

    public static boolean isPackageInstalled(Context ctx, String packageName) {
        if (packageName == null || packageName.isEmpty()) {
            return false;
        }
        try {
            ctx.getPackageManager().getApplicationInfo(packageName, 0);
            return true;
        } catch (PackageManager.NameNotFoundException ignored) {
            return false;
        }
    }

    public static String resolveManagerPackage(Context ctx) {
        String saved = getKsuPackage(ctx);
        if (saved != null && saved.matches("[a-zA-Z0-9.]+") && isPackageInstalled(ctx, saved)) {
            return saved;
        }
        for (String known : KNOWN_MANAGERS) {
            if (isPackageInstalled(ctx, known)) {
                return known;
            }
        }
        try {
            for (PackageInfo pi : ctx.getPackageManager().getInstalledPackages(0)) {
                String p = pi.packageName;
                if (p == null) {
                    continue;
                }
                String low = p.toLowerCase(Locale.ROOT);
                if (low.contains("kernelsu") || low.contains("sukisu") || low.contains("ksunext")) {
                    return p;
                }
            }
        } catch (Throwable ignored) {
        }
        return "";
    }
}
