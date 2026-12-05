package com.pudding;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentResolver;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ArrayAdapter;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.FileReader;
import java.lang.reflect.Method;
import java.util.ArrayList;

import rikka.shizuku.Shizuku;

public class MainActivity extends Activity {

    /** Kernel prefix for the supported build (HyperOS 4.0.1.0.XPCMIXM.D01). */
    static final String EXPECT_KERNEL_PREFIX = "6.12.69-android16-6-g0a1dc0413ec7";
    /** Build id is set at boot and is NOT spoofable by KernelSU. */
    static final String EXPECT_BUILD = "4.0.1.0";

    /** Kernel the active GLOBAL payload was built against (shared Global offsets). */
    static final String EXPECT_KERNEL_GLOBAL =
            "6.12.69-android16-6-g0a1dc0413ec7-ab16271006-4k";
    /** Kernel the active CN payload was built against (shared CN offsets). */
    static final String EXPECT_KERNEL_CN =
            "6.12.69-android16-6-g43b5ab7e247d-abogki561813157-4k";

    /**
     * Supported device codenames (Global & CN builds share kernel & offsets):
     * - myron    : POCO F8 Ultra / Redmi K90 Pro / K90 Pro Max (Global / CN)
     * - pudding  : Xiaomi 17 (Global / CN)
     * - pandora  : Xiaomi 17 Pro (Global / CN)
     * - popsicle : Xiaomi 17 Pro Max (Global / CN)
     * - nezha    : Xiaomi 17 Ultra (Global / CN)
     */
    private static final String[] SUPPORTED_CODENAMES = {
            "pudding",
            "pandora",
            "popsicle",
            "nezha",
            "myron",
    };

    private ScrollView mainScroll;
    private TextView heroBadge;
    private TextView heroRootState;
    private TextView statusView;
    private TextView pillShizuku;
    private TextView pillKernel;
    private View cardShizuku;
    private TextView cardShizukuSub;
    private View cardChecker;
    private View cardUpdates;
    private TextView cardUpdatesSub;
    private View cardCompat;
    private ImageButton headerUpdatesBtn;
    private ImageButton dockHomeBtn;
    private ImageButton dockLogsBtn;
    private ImageButton dockRootBtn;
    private ImageButton dockCheckerBtn;
    private ImageButton dockUpdatesBtn;
    private View runLogHeader;
    private TextView logView;
    private ScrollView logScroll;
    private View powerButtonsRow;
    private Button rootBtn;
    private Button copyRunLogBtn;
    private Button rebootBtn;
    private Button shutdownBtn;
    private Button softBootBtn;
    private Button clearRunLogBtn;
    private EditText pkgEdit;
    private Spinner managerSpinner;
    private SharedPreferences prefs;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private volatile boolean running = false;
    private volatile boolean rooted = false;
    private volatile boolean rootChecked = false;
    private volatile boolean rootChecking = false;
    private volatile boolean checkingUpdates = false;

    private static final String CURRENT_SPOOF = "kqvdie.zeykvw.hpbcyd";
    private String[] managerLabels = new String[0];
    private String[] managerPackages = new String[0];

    private final Shizuku.OnRequestPermissionResultListener permListener =
            (requestCode, grantResult) -> ui.post(this::refreshStatus);

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_main);
        TextView subtitleView = findViewById(R.id.subtitle);
        if (subtitleView != null) {
            subtitleView.setText("v" + BuildConfig.VERSION_NAME + " Port basado en Pudding Root");
        }
        mainScroll = findViewById(R.id.main_scroll);
        heroBadge = findViewById(R.id.hero_badge);
        heroRootState = findViewById(R.id.hero_root_state);
        statusView = findViewById(R.id.status);
        pillShizuku = findViewById(R.id.pill_shizuku);
        pillKernel = findViewById(R.id.pill_kernel);
        cardShizuku = findViewById(R.id.card_shizuku);
        cardShizukuSub = findViewById(R.id.card_shizuku_sub);
        cardChecker = findViewById(R.id.card_checker);
        cardUpdates = findViewById(R.id.card_updates);
        cardUpdatesSub = findViewById(R.id.card_updates_sub);
        cardCompat = findViewById(R.id.card_compat);
        headerUpdatesBtn = findViewById(R.id.header_updates_btn);
        dockHomeBtn = findViewById(R.id.dock_home);
        dockLogsBtn = findViewById(R.id.dock_logs);
        dockRootBtn = findViewById(R.id.dock_root);
        dockCheckerBtn = findViewById(R.id.dock_checker);
        dockUpdatesBtn = findViewById(R.id.dock_updates);
        runLogHeader = findViewById(R.id.run_log_header);
        logView = findViewById(R.id.log);
        logScroll = findViewById(R.id.log_scroll);
        powerButtonsRow = findViewById(R.id.power_buttons_row);
        rootBtn = findViewById(R.id.root);
        rebootBtn = findViewById(R.id.reboot);
        shutdownBtn = findViewById(R.id.shutdown);
        softBootBtn = findViewById(R.id.soft_boot);
        copyRunLogBtn = findViewById(R.id.copy_run_log);
        clearRunLogBtn = findViewById(R.id.clear_run_log);
        pkgEdit = findViewById(R.id.pkg);
        managerSpinner = findViewById(R.id.manager_spinner);
        logView.setTextIsSelectable(false);
        if (logScroll != null) {
            logScroll.setOnTouchListener((v, event) -> {
                if (event.getAction() == MotionEvent.ACTION_UP
                        || event.getAction() == MotionEvent.ACTION_CANCEL) {
                    v.getParent().requestDisallowInterceptTouchEvent(false);
                } else {
                    v.getParent().requestDisallowInterceptTouchEvent(true);
                }
                return false;
            });
        }

        prefs = getSharedPreferences("cfg", MODE_PRIVATE);
        Notifier.ensureChannel(this);
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
        setupManagerChoices();
        ArrayAdapter<String> managerAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_dropdown_item, managerLabels);
        managerSpinner.setAdapter(managerAdapter);
        selectManager(prefs.getString("ksu_pkg", detectManagerPackage()));
        managerSpinner.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(android.widget.AdapterView<?> parent, android.view.View view,
                                       int position, long id) {
                boolean custom = position == managerPackages.length - 1;
                pkgEdit.setEnabled(custom);
                if (!custom) {
                    pkgEdit.setText(managerPackages[position]);
                }
            }

            @Override
            public void onNothingSelected(android.widget.AdapterView<?> parent) {
            }
        });

        Shizuku.addRequestPermissionResultListener(permListener);
        rootBtn.setOnClickListener(v -> startRoot());
        dockRootBtn.setOnClickListener(v -> startRoot());
        cardShizuku.setOnClickListener(v -> requestShizuku());
        cardChecker.setOnClickListener(v -> openBootimgChecker());
        dockCheckerBtn.setOnClickListener(v -> openBootimgChecker());
        cardUpdates.setOnClickListener(v -> checkForUpdates());
        headerUpdatesBtn.setOnClickListener(v -> checkForUpdates());
        dockUpdatesBtn.setOnClickListener(v -> checkForUpdates());
        cardCompat.setOnClickListener(v -> showCompatibleDevicesDialog());
        dockHomeBtn.setOnClickListener(v -> {
            if (mainScroll != null) {
                mainScroll.smoothScrollTo(0, 0);
            }
        });
        dockLogsBtn.setOnClickListener(v -> {
            if (mainScroll != null) {
                if (runLogHeader != null) {
                    mainScroll.smoothScrollTo(0, runLogHeader.getTop());
                } else {
                    mainScroll.fullScroll(View.FOCUS_DOWN);
                }
            }
        });
        copyRunLogBtn.setOnClickListener(v -> copyLog());
        clearRunLogBtn.setOnClickListener(v -> clearLog());
        rebootBtn.setOnClickListener(v -> rebootDevice());
        shutdownBtn.setOnClickListener(v -> shutdownDevice());
        softBootBtn.setOnClickListener(v -> softRebootDevice());

        refreshStatus();
        if (deviceStatus() != 0) {
            appendLog("Note: this build is not verified (supported Global / CN models: "
                    + "POCO F8 Ultra, Redmi K90 Pro / K90 Pro Max, Xiaomi 17 / 17 Pro / "
                    + "17 Pro Max / 17 Ultra). Running may fail or crash the kernel — "
                    + "proceed at your own risk.");
        }
        int km = kernelMatch();
        if (km == 1) {
            appendLog("⚠ KERNEL MISMATCH: payload was built for " + expectedKernel()
                    + " but this device is running " + kernelVersion()
                    + ". The exploit offsets will not line up. Do not run — "
                    + "extract this build's offsets first (see exploit/src/devices).");
        } else if (km == 0) {
            appendLog("kernel matches payload offsets (" + kernelVersion() + ")");
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshStatus();
        checkRootedAsync();
        ui.postDelayed(this::refreshStatus, 500);
        ui.postDelayed(this::refreshStatus, 1500);
    }

    @Override
    protected void onDestroy() {
        Shizuku.removeRequestPermissionResultListener(permListener);
        super.onDestroy();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        // Notification click brings the existing instance to front; don't recreate.
        setIntent(intent);
    }

    /** Boot-time kernel release from the read-only property (KSU can't spoof it). */
    private String readSystemProperty(String key) {
        try {
            Class<?> cls = Class.forName("android.os.SystemProperties");
            Method get = cls.getMethod("get", String.class);
            Object result = get.invoke(null, key);
            return result == null ? null : result.toString();
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** Kernel release from /proc/version ("Linux version <release> (...)" ). */
    private String readProcVersion() {
        try (BufferedReader r = new BufferedReader(new FileReader("/proc/version"))) {
            String line = r.readLine();
            if (line != null) {
                String[] parts = line.trim().split("\\s+");
                if (parts.length >= 3) {
                    return parts[2];
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private String[] kernelCandidates() {
        return new String[]{
                readSystemProperty("ro.kernel.version"),
                System.getProperty("os.version", ""),
                readProcVersion(),
        };
    }

    private String kernelVersion() {
        // Prefer the most complete kernel version string (longest).
        String best = null;
        for (String v : kernelCandidates()) {
            if (v != null && !v.isEmpty()) {
                String t = v.trim();
                if (best == null || t.length() > best.length()) {
                    best = t;
                }
            }
        }
        return best != null ? best : "?";
    }

    /** Kernel the currently-selected payload was compiled against. */
    private String expectedKernel() {
        return isCnBuild() ? EXPECT_KERNEL_CN : EXPECT_KERNEL_GLOBAL;
    }

    /** CN vs global payload selection, mirrors RootRunner.isCnBuild(). */
    private boolean isCnBuild() {
        for (String s : buildSources()) {
            if (s != null && s.contains("CNXM")) {
                return true;
            }
        }
        return false;
    }

    /**
     * Does the device kernel match the payload's offsets?
     * 0 = match, 1 = mismatch, 2 = unreadable.
     *
     * The exploit's kallsyms addresses and call-site values are compile-time
     * constants baked into the native payload, so a kernel string mismatch
     * means the offsets will not line up -- the write will miss, or hit the
     * wrong address and panic. A match is a strong positive signal; it is not
     * a guarantee, since two builds can share a release string but differ.
     */
    private int kernelMatch() {
        String live = kernelVersion();
        String expected = expectedKernel();
        if (live.isEmpty() || live.equals("?")) {
            return 2;
        }
        return live.equals(expected) ? 0 : 1;
    }

    /** 0 = verified build, 1 = experimental (supported device / HyperOS 4), 2 = unsupported. */
    private int deviceStatus() {
        if (isVerifiedBuild()) {
            return 0;
        }
        if (isSupportedFamily()) {
            return 1;
        }
        return 2;
    }

    private boolean isSupportedFamily() {
        return deviceCodename() != null && isHyperOs4();
    }

    /**
     * Verified builds (Global and CN):
     * - POCO F8 Ultra / Redmi K90 Pro / K90 Pro Max (myron),
     *   Xiaomi 17 (pudding), Xiaomi 17 Pro (pandora), Xiaomi 17 Pro Max (popsicle),
     *   and Xiaomi 17 Ultra (nezha) matching EXPECT_KERNEL_GLOBAL or EXPECT_KERNEL_CN,
     *   plus known verified build IDs.
     */
    private boolean isVerifiedBuild() {
        String code = deviceCodename();
        if (code == null) {
            return false;
        }
        // Exact Global or CN kernel match on any supported device codename.
        int km = kernelMatch();
        if (km == 0) {
            return true;
        }
        // Known verified builds (also covers when KSU spoofs /proc/version).
        if (isCnBuild() && km != 1) {
            return true;
        }
        for (String s : buildSources()) {
            if (s == null) {
                continue;
            }
            if ("pudding".equals(code) && (s.contains(EXPECT_BUILD) || s.contains("4.0.3.0"))) {
                return true;
            }
            if ("myron".equals(code) && s.contains("OS4.0.2.0.XPMMIXM")) {
                return true;
            }
        }
        return false;
    }

    private String deviceCodename() {
        String[] candidates = {Build.DEVICE, Build.PRODUCT};
        for (String c : candidates) {
            if (c == null) {
                continue;
            }
            String low = c.toLowerCase(java.util.Locale.ROOT);
            for (String code : SUPPORTED_CODENAMES) {
                if (low.contains(code)) {
                    return code;
                }
            }
        }
        return null;
    }

    private String targetDeviceLabel() {
        String code = deviceCodename();
        String region = isCnBuild() ? "CN" : "Global";
        if ("myron".equals(code)) {
            String brandModel = ((Build.BRAND != null ? Build.BRAND : "") + " "
                    + (Build.MODEL != null ? Build.MODEL : "")).toLowerCase(java.util.Locale.ROOT);
            if (brandModel.contains("redmi") || brandModel.contains("k90")) {
                return "Redmi K90 Pro / K90 Pro Max (" + region + ")";
            }
            if (brandModel.contains("poco") || brandModel.contains("f8")) {
                return "POCO F8 Ultra (" + region + ")";
            }
            return "POCO F8 Ultra / Redmi K90 Pro Max (" + region + ")";
        }
        if ("nezha".equals(code)) {
            return "Xiaomi 17 Ultra (" + region + ")";
        }
        if ("popsicle".equals(code)) {
            return "Xiaomi 17 Pro Max (" + region + ")";
        }
        if ("pandora".equals(code)) {
            return "Xiaomi 17 Pro (" + region + ")";
        }
        if ("pudding".equals(code)) {
            return "Xiaomi 17 (" + region + ")";
        }
        return "POCO F8 Ultra / Redmi K90 Pro / Xiaomi 17 Series (Global/CN)";
    }

    private boolean isHyperOs4() {
        for (String s : buildSources()) {
            if (s != null && (s.startsWith("OS4") || s.contains("OS4."))) {
                return true;
            }
        }
        return false;
    }

    private String[] buildSources() {
        return new String[]{
                Build.DISPLAY,
                Build.ID,
                Build.FINGERPRINT,
                Build.VERSION.INCREMENTAL,
                readSystemProperty("ro.mi.os.version.incremental"),
        };
    }

    /** The Xiaomi/HyperOS build string for display (prefer one containing "OS"). */
    private String xiaomiBuild() {
        for (String s : buildSources()) {
            if (s != null && (s.contains("OS4") || s.contains("XM"))) {
                return s;
            }
        }
        return Build.DISPLAY != null ? Build.DISPLAY : "?";
    }

    /** Fast app-side check; may be hidden by KernelSU's hide features. */
    private boolean isKsuLoaded() {
        try (BufferedReader r = new BufferedReader(new FileReader("/proc/modules"))) {
            String line;
            while ((line = r.readLine()) != null) {
                if (line.contains("kernelsu") || line.contains("sukisu")) {
                    return true;
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    /**
     * Reliable root detection through Shizuku: KSU hide features filter
     * /proc/modules for apps, but a shell-issued {@code su -c id} still tells
     * the truth. Runs off the UI thread.
     */
    private boolean detectRooted() {
        if (isKsuLoaded()) {
            return true;
        }
        try {
            if (!Shizuku.pingBinder()
                    || Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                return false;
            }
            String out = RootRunner.runShizukuCommand("/system/bin/su -c id 2>&1");
            if (out != null && out.contains("uid=0")) {
                return true;
            }
            out = RootRunner.runShizukuCommand("su -c id 2>&1");
            if (out != null && out.contains("uid=0")) {
                return true;
            }
            out = RootRunner.runShizukuCommand("/data/adb/ksu/bin/su -c id 2>&1");
            if (out != null && out.contains("uid=0")) {
                return true;
            }
            String mods = RootRunner.runShizukuCommand(
                    "grep -i -E 'kernelsu|sukisu' /proc/modules 2>&1");
            return mods != null && (mods.contains("kernelsu") || mods.contains("sukisu"));
        } catch (Throwable t) {
            return false;
        }
    }

    private void checkRootedAsync() {
        if (rootChecking || running) {
            return;
        }
        rootChecking = true;
        new Thread(() -> {
            boolean r = detectRooted();
            ui.post(() -> {
                rooted = r;
                rootChecked = true;
                rootChecking = false;
                refreshStatus();
            });
        }).start();
    }

    private void refreshStatus() {
        String dev = android.os.Build.DEVICE;
        String build = xiaomiBuild();
        String kernel = kernelVersion();
        int st = deviceStatus();

        String shizukuPillText;
        int shizukuColor;
        String shizukuCardSub;
        boolean shizukuReady = false;
        try {
            if (!Shizuku.pingBinder()) {
                shizukuPillText = "● Shizuku Off";
                shizukuCardSub = "Not running";
                shizukuColor = Color.parseColor("#FCA5A5");
            } else if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                shizukuPillText = "● Shizuku Ready";
                shizukuCardSub = "Access granted";
                shizukuColor = Color.parseColor("#4ADE80");
                shizukuReady = true;
            } else {
                shizukuPillText = "● Grant Shizuku";
                shizukuCardSub = "Tap to grant";
                shizukuColor = Color.parseColor("#FCD34D");
            }
        } catch (Throwable t) {
            shizukuPillText = "● Shizuku N/A";
            shizukuCardSub = "Unavailable";
            shizukuColor = Color.parseColor("#FCA5A5");
        }

        String badgeText = st == 0
                ? (isCnBuild() ? "VERIFIED CN" : "VERIFIED GLOBAL")
                : st == 1 ? "EXPERIMENTAL"
                : "UNSUPPORTED";
        int badgeColor = st == 0
                ? Color.parseColor("#4ADE80")
                : st == 1 ? Color.parseColor("#FCD34D")
                : Color.parseColor("#FCA5A5");

        boolean ksuLoaded = isKsuLoaded();
        if (ksuLoaded) {
            rooted = true;
            rootChecked = true;
        }
        String heroStateText;
        int heroStateColor;
        if (!rootChecked) {
            heroStateText = "Checking…";
            heroStateColor = Color.WHITE;
        } else if (rooted) {
            heroStateText = "ROOTED · KernelSU";
            heroStateColor = Color.parseColor("#4ADE80");
        } else {
            heroStateText = "NOT ROOTED";
            heroStateColor = Color.WHITE;
        }

        int km = kernelMatch();
        String kernelPillText;
        int kernelColor;
        String kernelDetail;
        if (km == 0) {
            kernelPillText = "✓ Kernel Match";
            kernelColor = Color.parseColor("#4ADE80");
            kernelDetail = "Payload  " + expectedKernel();
        } else if (km == 1) {
            kernelPillText = "⚠ Kernel Mismatch";
            kernelColor = Color.parseColor("#FCA5A5");
            kernelDetail = "Payload  " + expectedKernel()
                    + "\nDevice   " + kernel + " (mismatch)";
        } else {
            kernelPillText = "? Kernel Unknown";
            kernelColor = Color.parseColor("#FCD34D");
            kernelDetail = "Payload  " + expectedKernel();
        }

        if (heroBadge != null) {
            heroBadge.setText(badgeText);
            heroBadge.setTextColor(badgeColor);
        }
        if (heroRootState != null) {
            heroRootState.setText(heroStateText);
            heroRootState.setTextColor(heroStateColor);
        }
        if (pillShizuku != null) {
            pillShizuku.setText(shizukuPillText);
            pillShizuku.setTextColor(shizukuColor);
        }
        if (pillKernel != null) {
            pillKernel.setText(kernelPillText);
            pillKernel.setTextColor(kernelColor);
        }
        if (cardShizukuSub != null) {
            cardShizukuSub.setText(shizukuCardSub);
            cardShizukuSub.setTextColor(shizukuColor);
        }

        statusView.setHorizontallyScrolling(false);
        statusView.setSingleLine(false);
        statusView.setText(
                "Target   " + targetDeviceLabel() + " (" + dev + ")\n"
                        + "Build    " + build + "\n"
                        + kernelDetail);
        boolean canRoot = shizukuReady && !running;
        rootBtn.setText(running ? "RUNNING… (reboot if stuck)" : "ROOT THIS BOOT");
        rootBtn.setEnabled(canRoot);
        if (dockRootBtn != null) {
            dockRootBtn.setEnabled(canRoot);
            dockRootBtn.setAlpha(canRoot ? 1.0f : 0.45f);
        }
        int rootOnlyVis = rooted ? View.VISIBLE : View.GONE;
        if (powerButtonsRow != null) {
            powerButtonsRow.setVisibility(rootOnlyVis);
        }
        rebootBtn.setEnabled(rooted && shizukuReady);
        shutdownBtn.setEnabled(rooted && shizukuReady);
        softBootBtn.setVisibility(rootOnlyVis);
        softBootBtn.setEnabled(rooted && !running);
        copyRunLogBtn.setEnabled(logView.length() > 0);
    }

    private boolean packageInstalled(String packageName) {
        try {
            getPackageManager().getApplicationInfo(packageName, 0);
            return true;
        } catch (PackageManager.NameNotFoundException ignored) {
            return false;
        }
    }

    private void setupManagerChoices() {
        java.util.Set<String> installed = installedPackages();
        ArrayList<String> labels = new ArrayList<>();
        ArrayList<String> packages = new ArrayList<>();
        addManagerIfInstalled(labels, packages, installed, CURRENT_SPOOF, "KernelSU Next (spoofed)");
        addManagerIfInstalled(labels, packages, installed, "me.weishu.kernelsu", "KernelSU (stock)");
        addManagerIfInstalled(labels, packages, installed, "com.rifsxd.ksunext", "KernelSU Next (stock)");
        addManagerIfInstalled(labels, packages, installed, "com.sukisu.ultra", "SukiSU Ultra");
        addManagerIfInstalled(labels, packages, installed, "com.resukisu.resukisu", "ReSukiSU");
        // Any other installed package whose name looks like a KSU manager.
        for (String p : installed) {
            String low = p.toLowerCase();
            if ((low.contains("kernelsu") || low.contains("sukisu") || low.contains("ksunext"))
                    && !packages.contains(p)) {
                labels.add(p);
                packages.add(p);
            }
        }
        appendLog("managers detected: " + packages);
        labels.add("Custom package");
        packages.add("");
        managerLabels = labels.toArray(new String[0]);
        managerPackages = packages.toArray(new String[0]);
    }

    private java.util.Set<String> installedPackages() {
        java.util.Set<String> set = new java.util.HashSet<>();
        try {
            for (android.content.pm.PackageInfo pi : getPackageManager().getInstalledPackages(0)) {
                set.add(pi.packageName);
            }
        } catch (Throwable ignored) {
        }
        return set;
    }

    private void addManagerIfInstalled(ArrayList<String> labels, ArrayList<String> packages,
                                       java.util.Set<String> installed,
                                       String packageName, String label) {
        if (installed.contains(packageName)) {
            labels.add(label);
            packages.add(packageName);
        }
    }

    private String detectManagerPackage() {
        for (String packageName : managerPackages) {
            if (!packageName.isEmpty() && packageInstalled(packageName)) {
                return packageName;
            }
        }
        return CURRENT_SPOOF;
    }

    private void selectManager(String packageName) {
        for (int i = 0; i < managerPackages.length - 1; i++) {
            if (managerPackages[i].equals(packageName)) {
                managerSpinner.setSelection(i);
                pkgEdit.setEnabled(false);
                pkgEdit.setText(packageName);
                return;
            }
        }
        managerSpinner.setSelection(managerPackages.length - 1);
        pkgEdit.setEnabled(true);
        pkgEdit.setText(packageName);
    }

    private void requestShizuku() {
        try {
            if (!Shizuku.pingBinder()) {
                toast("Start Shizuku first, then return here");
                try {
                    android.content.Intent intent = getPackageManager().getLaunchIntentForPackage(
                            "moe.shizuku.privileged.api");
                    if (intent != null) {
                        startActivity(intent);
                    }
                } catch (Throwable ignored) {
                }
                return;
            }
            if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                Shizuku.requestPermission(0);
                ui.postDelayed(this::refreshStatus, 500);
                ui.postDelayed(this::refreshStatus, 1500);
            } else {
                toast("Shizuku access is already granted");
                refreshStatus();
            }
        } catch (Throwable t) {
            toast("Shizuku error: " + t.getClass().getSimpleName());
        }
    }

    private void startRoot() {
        if (running) {
            return;
        }
        if (rooted) {
            new AlertDialog.Builder(this)
                    .setTitle("Already rooted")
                    .setMessage("KernelSU is already loaded. Re-running the exploit is "
                            + "usually unnecessary and can crash the kernel. Continue anyway?")
                    .setPositiveButton("Continue", (d, w) -> runRoot())
                    .setNegativeButton("Cancel", null)
                    .show();
            return;
        }
        runRoot();
    }

    private void runRoot() {
        if (running) {
            return;
        }
        String pkg = pkgEdit.getText().toString().trim();
        if (pkg.isEmpty()) {
            toast("Select or enter a KernelSU manager package first");
            return;
        }
        // Package names are only [a-zA-Z0-9.]. Reject anything else up front so
        // the value can never be interpolated into a shell command as code.
        if (!pkg.matches("[a-zA-Z0-9.]+")) {
            toast("Invalid package name: " + pkg);
            return;
        }
        if (!packageInstalled(pkg)) {
            new AlertDialog.Builder(this)
                    .setTitle("Manager not installed")
                    .setMessage("'" + pkg + "' is not installed. Install a KernelSU-family "
                            + "manager (KernelSU / KernelSU-Next / SukiSU / ReSukiSU) first, "
                            + "or pick the right one above.")
                    .setPositiveButton("OK", null)
                    .show();
            return;
        }
        try {
            if (!Shizuku.pingBinder()
                    || Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                toast("Grant Shizuku access first");
                return;
            }
        } catch (Throwable t) {
            toast("Shizuku error: " + t);
            return;
        }

        prefs.edit().putString("ksu_pkg", pkg).apply();

        running = true;
        rootBtn.setEnabled(false);
        rootBtn.setText("RUNNING… (reboot if stuck)");
        if (dockRootBtn != null) {
            dockRootBtn.setEnabled(false);
            dockRootBtn.setAlpha(0.45f);
        }
        appendLog("=== starting · KSU package: " + pkg + " ===");

        final String finalPkg = pkg;
        new Thread(new RootRunner(this, finalPkg, new RootRunner.Sink() {
            @Override
            public void onLine(String line) {
                ui.post(() -> appendLog(line));
            }

            @Override
            public void onDone(boolean ok, String summary) {
                Notifier.notify(MainActivity.this,
                        ok ? "eGUNS root: rooted" : "eGUNS root: failed",
                        ok ? summary : summary + " Reboot and retry.",
                        Notifier.ID_AUTO);
                ui.post(() -> {
                    appendLog(summary);
                    if (ok) {
                        rooted = true;
                        rootChecked = true;
                    }
                    running = false;
                    rootBtn.setEnabled(true);
                    refreshStatus();
                });
            }
        })).start();
    }

    private void appendLog(String s) {
        logView.append(s + "\n");
        copyRunLogBtn.setEnabled(logView.length() > 0);
        if (logScroll != null) {
            logScroll.post(() -> logScroll.fullScroll(View.FOCUS_DOWN));
        }
    }

    private void copyLog() {
        ClipboardManager clipboard = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        clipboard.setPrimaryClip(ClipData.newPlainText("eGUNS root log", logView.getText()));
        toast("Log copied");
    }

    private void clearLog() {
        logView.setText("");
        copyRunLogBtn.setEnabled(false);
    }

    private void rebootDevice() {
        issuePowerCommand("svc power reboot 2>&1 || setprop sys.powerctl reboot 2>&1",
                "Reboot", "Rebooting…", "reboot");
    }

    private void shutdownDevice() {
        // HyperOS maps `svc power shutdown` to a quick shutdown that reboots
        // right after turning off. Use the raw init power-off instead (like the
        // power button); it needs root, so try setprop first, then reboot -p.
        issuePowerCommand(
                "/system/bin/su -c 'setprop sys.powerctl shutdown' 2>&1 "
                        + "|| /system/bin/su -c 'reboot -p' 2>&1",
                "Shutdown", "Shutting down…", "shutdown");
    }

    private void softRebootDevice() {
        if (!rooted) {
            toast("Root first, then soft reboot");
            return;
        }
        // This ROM doesn't support userspace reboot, so hand off to the
        // KernelSU manager, whose soft-reboot option is known to work.
        String pkg = pkgEdit.getText().toString().trim();
        if (pkg.isEmpty()) {
            pkg = "me.weishu.kernelsu";
        }
        try {
            android.content.Intent intent = getPackageManager().getLaunchIntentForPackage(pkg);
            if (intent != null) {
                intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(intent);
                appendLog("opened manager (" + pkg + ") — use its soft reboot");
            } else {
                toast("Manager not found: " + pkg);
            }
        } catch (Throwable t) {
            toast("Can't open manager: " + t.getClass().getSimpleName());
        }
    }

    private void issuePowerCommand(String command, String action, String toastMsg, String logLabel) {
        try {
            if (!Shizuku.pingBinder()
                    || Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                toast("Grant Shizuku access first");
                return;
            }
        } catch (Throwable t) {
            toast("Shizuku error: " + t.getClass().getSimpleName());
            return;
        }
        toast(toastMsg);
        appendLog("--- " + logLabel + " requested ---");
        new Thread(() -> {
            String out = RootRunner.runShizukuCommand(command);
            String o = out == null ? "" : out.trim();
            ui.post(() -> {
                if (!o.isEmpty()) {
                    appendLog(o);
                }
                if (o.contains("SecurityException") || o.contains("denied")
                        || o.contains("Permission") || o.contains("not permitted")
                        || o.contains("not found") || o.contains("No such file")) {
                    appendLog(action + " didn't run (needs root or is blocked). "
                            + "Do it manually or root first.");
                    toast(action + " needs root / blocked — do it manually");
                }
            });
        }).start();
    }

    private void openBootimgChecker() {
        Intent intent = new Intent(this, BootimgCheckerActivity.class);
        startActivity(intent);
    }

    private void showCompatibleDevicesDialog() {
        String msg = "Supported models (Global / CN):\n"
                + "• POCO F8 Ultra (myron)\n"
                + "• Redmi K90 Pro / K90 Pro Max (myron)\n"
                + "• Xiaomi 17 (pudding)\n"
                + "• Xiaomi 17 Pro (pandora)\n"
                + "• Xiaomi 17 Pro Max (popsicle)\n"
                + "• Xiaomi 17 Ultra (nezha)\n\n"
                + "Expected Global kernel:\n"
                + EXPECT_KERNEL_GLOBAL + "\n\n"
                + "Expected CN kernel:\n"
                + EXPECT_KERNEL_CN;
        new AlertDialog.Builder(this)
                .setTitle("Supported Devices (Global / CN)")
                .setMessage(msg)
                .setPositiveButton("OK", null)
                .show();
    }

    private void setUpdatesUiBusy(boolean busy) {
        if (cardUpdates != null) {
            cardUpdates.setEnabled(!busy);
            cardUpdates.setAlpha(busy ? 0.6f : 1.0f);
        }
        if (cardUpdatesSub != null) {
            cardUpdatesSub.setText(busy ? "Checking…" : "Check GitHub");
        }
        if (headerUpdatesBtn != null) {
            headerUpdatesBtn.setEnabled(!busy);
            headerUpdatesBtn.setAlpha(busy ? 0.5f : 1.0f);
        }
        if (dockUpdatesBtn != null) {
            dockUpdatesBtn.setEnabled(!busy);
            dockUpdatesBtn.setAlpha(busy ? 0.5f : 1.0f);
        }
    }

    private void checkForUpdates() {
        if (checkingUpdates) {
            return;
        }
        checkingUpdates = true;
        setUpdatesUiBusy(true);
        appendLog("checking GitHub for new eGUNS root releases…");

        new Thread(() -> {
            try {
                UpdateChecker.ReleaseInfo info =
                        UpdateChecker.checkLatest(BuildConfig.VERSION_NAME);
                ui.post(() -> {
                    checkingUpdates = false;
                    setUpdatesUiBusy(false);
                    if (info.isNewer) {
                        appendLog("update available: " + info.tagName
                                + " (current: v" + BuildConfig.VERSION_NAME + ")");
                        StringBuilder msg = new StringBuilder();
                        msg.append("Current: v").append(BuildConfig.VERSION_NAME)
                                .append("\nLatest: ").append(info.tagName);
                        if (!info.notes.isEmpty()) {
                            String trimmed = info.notes.length() > 400
                                    ? info.notes.substring(0, 400) + "…"
                                    : info.notes;
                            msg.append("\n\n").append(trimmed);
                        }
                        AlertDialog.Builder dlg = new AlertDialog.Builder(this)
                                .setTitle("New version available")
                                .setMessage(msg.toString())
                                .setNegativeButton("Close", null);
                        if (info.apkUrl != null) {
                            dlg.setPositiveButton("Download APK",
                                    (d, w) -> openUrl(info.apkUrl));
                            dlg.setNeutralButton("Open Release",
                                    (d, w) -> openUrl(info.htmlUrl));
                        } else {
                            dlg.setPositiveButton("Open Release",
                                    (d, w) -> openUrl(info.htmlUrl));
                        }
                        dlg.show();
                    } else {
                        appendLog("up to date (current: v" + BuildConfig.VERSION_NAME
                                + ", latest: " + info.tagName + ")");
                        new AlertDialog.Builder(this)
                                .setTitle("Up to date")
                                .setMessage("You already have the latest version of eGUNS root ("
                                        + "v" + BuildConfig.VERSION_NAME + ").")
                                .setPositiveButton("OK", null)
                                .setNeutralButton("GitHub Releases",
                                        (d, w) -> openUrl(UpdateChecker.RELEASES_PAGE_URL))
                                .show();
                    }
                });
            } catch (Throwable t) {
                ui.post(() -> {
                    checkingUpdates = false;
                    setUpdatesUiBusy(false);
                    String err = t.getMessage() != null
                            ? t.getMessage()
                            : t.getClass().getSimpleName();
                    appendLog("update check failed: " + err);
                    toast("Update check failed: " + err);
                });
            }
        }, "eguns-update-check").start();
    }

    private void openUrl(String url) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            startActivity(intent);
        } catch (Throwable t) {
            toast("Could not open link: " + t.getClass().getSimpleName());
        }
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }
}
