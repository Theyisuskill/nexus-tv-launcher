package dev.nexus.tvhome;

import android.accessibilityservice.AccessibilityService;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.accessibility.AccessibilityEvent;

import java.util.HashSet;
import java.util.Set;

/**
 * Makes NEXUS the Home screen on Google TV without replacing the stock launcher: when launcherx's home
 * activity comes to the front (Home key, wake from standby, back from an app), NEXUS is opened over it.
 * Watches window changes only and never filters keys, so the remote's held volume keeps repeating.
 * Approach adapted from CleanYourTV's stock_home_redirect (MIT, github.com/Gathin23/cleanyourtv).
 */
public final class HomeRedirectService extends AccessibilityService {

    static final String STOCK = "com.google.android.apps.tv.launcherx";
    private static final long RECHECK_MS = 1200L;
    private static final int RECHECKS = 2;
    private static final long BOOT_WINDOW_MS = 3 * 60 * 1000L;

    private final Set<String> stockHome = new HashSet<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean otherWindowSince;
    private int rechecksLeft;
    private final Runnable recheck = this::recheck;

    @Override protected void onServiceConnected() {
        stockHome.clear();
        Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setPackage(STOCK);
        for (ResolveInfo ri : getPackageManager().queryIntentActivities(home, PackageManager.MATCH_DISABLED_COMPONENTS)) {
            stockHome.add(ri.activityInfo.name);
        }
        probeAtBoot();
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        if (e.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return;
        CharSequence pkg = e.getPackageName(), cls = e.getClassName();
        if (cls != null && stockHome.contains(cls.toString())) {
            redirect();
        } else if (!isOwn(pkg) && !isStockPanel(pkg, cls)) {
            otherWindowSince = true;
        }
    }

    private boolean isOwn(CharSequence pkg) {
        return pkg != null && getPackageName().contentEquals(pkg);
    }

    /** A dialog or view of launcherx, not one of its activities: its home is still what is in front. */
    private boolean isStockPanel(CharSequence pkg, CharSequence cls) {
        if (pkg == null || cls == null || !STOCK.contentEquals(pkg)) return false;
        try {
            getPackageManager().getActivityInfo(new ComponentName(STOCK, cls.toString()), 0);
            return false;
        } catch (PackageManager.NameNotFoundException notAnActivity) {
            return true;
        }
    }

    private void redirect() {
        otherWindowSince = false;
        rechecksLeft = RECHECKS;
        openHome();
        handler.removeCallbacks(recheck);
        handler.postDelayed(recheck, RECHECK_MS);
    }

    /** launcherx sometimes restarts its home a moment after the Home key; look again while nothing else opened. */
    private void recheck() {
        if (MainActivity.inFront || otherWindowSince || rechecksLeft <= 0) return;
        rechecksLeft--;
        openHome();
        handler.postDelayed(recheck, RECHECK_MS);
    }

    /** Started like an app (CATEGORY_HOME without ACTION_MAIN) so launcherx stays Android's Home process. */
    private void openHome() {
        try {
            startActivity(new Intent(this, MainActivity.class).addCategory(Intent.CATEGORY_HOME)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED));
        } catch (ActivityNotFoundException | SecurityException ignored) { }
    }

    /** At boot launcherx is often on screen before this service binds, so no window event arrives for it. Once per
     *  boot, open an invisible activity: when it closes, whatever is in front sends a window event again. */
    private void probeAtBoot() {
        if (SystemClock.elapsedRealtime() > BOOT_WINDOW_MS) return;
        int boot = Settings.Global.getInt(getContentResolver(), Settings.Global.BOOT_COUNT, -1);
        SharedPreferences p = getSharedPreferences("boot", MODE_PRIVATE);
        if (boot < 0 || p.getInt("probe_boot", -1) == boot) return;
        p.edit().putInt("probe_boot", boot).apply();
        try {
            startActivity(new Intent(this, ProbeActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION));
        } catch (ActivityNotFoundException | SecurityException ignored) { }
    }

    @Override public void onInterrupt() { }

    @Override public void onDestroy() {
        handler.removeCallbacks(recheck);
        super.onDestroy();
    }
}
