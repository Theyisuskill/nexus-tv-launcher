package dev.nexus.tvhome;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.ActivityManager;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.media.tv.TvContract;
import android.media.tv.TvInputInfo;
import android.media.tv.TvInputManager;
import android.net.Uri;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.opengl.GLSurfaceView;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.view.Choreographer;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class MainActivity extends Activity implements CarouselView.Listener, Choreographer.FrameCallback {

    private static final List<String> PINNED = Arrays.asList(
            "com.netflix.ninja", "com.amazon.amazonvideo.livingroom", "com.google.android.youtube.tv",
            "com.wbd.stream", "com.disney.disneyplus");
    private static final Set<String> HIDDEN = new HashSet<>(Arrays.asList(
            "dev.nexus.tvhome", "com.gathin.tvhome", "com.google.android.apps.tv.launcherx",
            "com.google.android.tungsten.setupwraith", "io.github.maxhayim.standbylight",
            "com.google.android.tvlauncher"));

    private enum Mode { CAROUSEL, BAR, PANEL }

    private GLSurfaceView gl;
    private NeonRenderer renderer;
    private CarouselView carousel;
    private HudView hud;
    private ClockView clock;
    private ChipBar bar;
    private ListPanel panel;
    private BootView boot;
    private Mode mode = Mode.CAROUSEL;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private boolean running = false, longPressed = false;
    private int frameCount = 0;
    private long lastSecond = 0;
    private final long t0 = SystemClock.uptimeMillis();
    private SharedPreferences prefs;
    private static boolean bootedOnce = false;
    private int accent = 0xFF22E1FF;
    static volatile boolean inFront = false;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        prefs = getSharedPreferences("nexus", MODE_PRIVATE);
        DisplayMetrics dm = getResources().getDisplayMetrics();
        int W = dm.widthPixels, H = dm.heightPixels;

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);

        renderer = new NeonRenderer();
        gl = new GLSurfaceView(this);
        gl.setEGLContextClientVersion(2);
        gl.setRenderer(renderer);
        gl.setRenderMode(GLSurfaceView.RENDERMODE_WHEN_DIRTY);
        gl.getHolder().setFixedSize(640, 360);
        root.addView(gl, new FrameLayout.LayoutParams(-1, -1));

        clock = new ClockView(this);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams((int) (W * 0.46f), (int) (H * 0.22f));
        lp.leftMargin = (int) (W * 0.05f); lp.topMargin = (int) (H * 0.06f);
        root.addView(clock, lp);

        hud = new HudView(this);
        hud.setRenderer(renderer);
        lp = new FrameLayout.LayoutParams((int) (W * 0.31f), (int) (H * 0.33f), Gravity.TOP | Gravity.END);
        lp.rightMargin = (int) (W * 0.04f); lp.topMargin = (int) (H * 0.05f);
        root.addView(hud, lp);

        carousel = new CarouselView(this);
        carousel.setListener(this);
        lp = new FrameLayout.LayoutParams(-1, (int) (H * 0.56f));
        lp.topMargin = (int) (H * 0.22f);
        root.addView(carousel, lp);

        bar = new ChipBar(this, "ENTRADAS", "AJUSTES", "RED", "INFO APP");
        lp = new FrameLayout.LayoutParams(-1, (int) (H * 0.13f), Gravity.BOTTOM);
        lp.bottomMargin = (int) (H * 0.03f);
        root.addView(bar, lp);

        panel = new ListPanel(this);
        panel.setVisibility(View.GONE);
        root.addView(panel, new FrameLayout.LayoutParams(-1, -1));

        boot = new BootView(this);
        boot.setVisibility(View.GONE);
        root.addView(boot, new FrameLayout.LayoutParams(-1, -1));

        setContentView(root);

        List<ResolveInfo> found = queryApps();
        if (!bootedOnce) {
            bootedOnce = true;
            boot.run(bootLines(found.size()), accent, null);
        }
        loadApps(found);
    }

    // ---------------------------------------------------------------- apps

    private List<ResolveInfo> queryApps() {
        PackageManager pm = getPackageManager();
        Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER);
        List<ResolveInfo> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (ResolveInfo ri : pm.queryIntentActivities(i, 0)) {
            String p = ri.activityInfo.packageName;
            if (HIDDEN.contains(p) || !seen.add(p)) continue;
            out.add(ri);
        }
        return out;
    }

    private void loadApps(List<ResolveInfo> found) {
        final PackageManager pm = getPackageManager();
        new Thread(() -> {
            DisplayMetrics dm = getResources().getDisplayMetrics();
            int w = Math.round(dm.widthPixels * 0.255f);
            int h = Math.round(w * 9f / 16f);
            List<AppEntry> list = new ArrayList<>();
            for (ResolveInfo ri : found) {
                String p = ri.activityInfo.packageName;
                Intent launch = pm.getLeanbackLaunchIntentForPackage(p);
                if (launch == null) launch = pm.getLaunchIntentForPackage(p);
                if (launch == null) continue;
                AppEntry a = new AppEntry(p, String.valueOf(ri.loadLabel(pm)), launch);
                Bitmap art = render(ri, pm, w, h, a.label);
                CarouselView.prepare(a, art, w, h);
                art.recycle();
                list.add(a);
            }
            Collections.sort(list, (x, y) -> {
                int px = PINNED.indexOf(x.pkg), py = PINNED.indexOf(y.pkg);
                if (px >= 0 || py >= 0) return (px < 0 ? 99 : px) - (py < 0 ? 99 : py);
                long ux = prefs.getLong("used:" + x.pkg, 0), uy = prefs.getLong("used:" + y.pkg, 0);
                if (ux != uy) return Long.compare(uy, ux);
                return x.label.compareToIgnoreCase(y.label);
            });
            ui.post(() -> carousel.setApps(list));
        }, "nexus-apps").start();
    }

    /** Banner if the app has one, else its icon on a tinted card with the name. */
    private static Bitmap render(ResolveInfo ri, PackageManager pm, int w, int h, String label) {
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Drawable banner = ri.activityInfo.loadBanner(pm);
        if (banner == null) banner = ri.activityInfo.applicationInfo.loadBanner(pm);
        if (banner != null) {
            banner.setBounds(0, 0, w, h);
            banner.draw(c);
            return b;
        }
        Drawable icon = ri.loadIcon(pm);
        Bitmap ib = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
        icon.setBounds(0, 0, 64, 64);
        icon.draw(new Canvas(ib));
        int col = CarouselView.dominant(ib);
        ib.recycle();
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, 0, w, h, darken(col, 0.45f), 0xFF070A14, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        int s = (int) (h * 0.46f);
        icon.setBounds((w - s) / 2, (int) (h * 0.14f), (w + s) / 2, (int) (h * 0.14f) + s);
        icon.draw(c);
        Paint t = new Paint(Paint.ANTI_ALIAS_FLAG);
        t.setColor(Color.WHITE);
        t.setTextSize(h * 0.13f);
        t.setTextAlign(Paint.Align.CENTER);
        c.drawText(label, w / 2f, h * 0.86f, t);
        return b;
    }

    private static int darken(int c, float f) {
        return Color.rgb((int) (Color.red(c) * f), (int) (Color.green(c) * f), (int) (Color.blue(c) * f));
    }

    private static int shiftHue(int c, float deg) {
        float[] hsv = new float[3];
        Color.colorToHSV(c, hsv);
        hsv[0] = (hsv[0] + deg + 360f) % 360f;
        return Color.HSVToColor(hsv);
    }

    @Override public void onFocusChanged(AppEntry app, int index, int count) {
        accent = app.color;
        renderer.setAccent(accent);
        renderer.setSecondary(shiftHue(accent, 55f));
        renderer.pulse(0.35f);
        hud.setAccent(accent);
        clock.setAccent(accent);
        bar.setAccent(accent);
        panel.setAccent(accent);
    }

    // ---------------------------------------------------------------- boot facts

    private List<String> bootLines(int apps) {
        List<String> l = new ArrayList<>();
        ActivityManager am = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        am.getMemoryInfo(mi);
        String gles = am.getDeviceConfigurationInfo().getGlEsVersion();
        String wifi = "sin datos";
        try {
            WifiInfo wi = ((WifiManager) getApplicationContext().getSystemService(Context.WIFI_SERVICE)).getConnectionInfo();
            if (wi != null && wi.getRssi() > -127) wifi = (wi.getFrequency() > 4900 ? "5 GHz" : "2.4 GHz") + " · " + wi.getRssi() + " dBm · " + wi.getLinkSpeed() + " Mbps";
        } catch (Exception ignored) { }
        int inputs = 0;
        try { inputs = ((TvInputManager) getSystemService(Context.TV_INPUT_SERVICE)).getTvInputList().size(); } catch (Exception ignored) { }
        l.add("NEXUS OS 1.0  ::  " + Build.MODEL.toLowerCase(Locale.US));
        l.add("Android " + Build.VERSION.RELEASE + " · API " + Build.VERSION.SDK_INT + " · " + Build.HARDWARE);
        l.add("CPU " + Runtime.getRuntime().availableProcessors() + " núcleos · " + Build.SUPPORTED_ABIS[0]);
        l.add("GPU OpenGL ES " + gles + " · shader neón compilado");
        l.add("RAM " + (mi.totalMem >> 20) + " MB · libre " + (mi.availMem >> 20) + " MB");
        l.add("Red Wi-Fi " + wifi);
        l.add("Entradas de TV detectadas: " + inputs);
        l.add("Apps indexadas: " + apps + " · sin anuncios");
        return l;
    }

    // ---------------------------------------------------------------- frame loop

    @Override public void doFrame(long frameTimeNanos) {
        if (!running) return;
        frameCount++;
        if ((frameCount & 1) == 0) {
            gl.requestRender();
            carousel.tick((SystemClock.uptimeMillis() - t0) / 1000f);
        }
        long now = System.currentTimeMillis() / 1000;
        if (now != lastSecond) {
            lastSecond = now;
            clock.invalidate();
            hud.sample();
        }
        Choreographer.getInstance().postFrameCallback(this);
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (mode == Mode.PANEL) panel.setVisibility(View.GONE);
        setMode(Mode.CAROUSEL);
    }

    @Override protected void onResume() {
        super.onResume();
        inFront = true;
        gl.onResume();
        running = true;
        Choreographer.getInstance().postFrameCallback(this);
        carousel.setLaunchZoom(0f);
        renderer.pulse(1.0f);
    }

    @Override protected void onPause() {
        inFront = false;
        running = false;
        Choreographer.getInstance().removeFrameCallback(this);
        gl.onPause();
        super.onPause();
    }

    // ---------------------------------------------------------------- input

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int k = e.getKeyCode();
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
        boolean select = k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER || k == KeyEvent.KEYCODE_NUMPAD_ENTER;
        boolean nav = select || k == KeyEvent.KEYCODE_DPAD_LEFT || k == KeyEvent.KEYCODE_DPAD_RIGHT
                || k == KeyEvent.KEYCODE_DPAD_UP || k == KeyEvent.KEYCODE_DPAD_DOWN || k == KeyEvent.KEYCODE_BACK;
        if (!nav) return super.dispatchKeyEvent(e);
        if (boot.getVisibility() == View.VISIBLE) return true;

        if (select) {
            if (down) {
                if (e.getRepeatCount() == 0) longPressed = false;
                else if (e.getRepeatCount() == 1 && mode == Mode.CAROUSEL) { longPressed = true; openAppInfo(); }
            } else if (!longPressed) {
                activate();
            }
            return true;
        }
        if (!down) return true;
        boolean rep = e.getRepeatCount() > 0;
        switch (mode) {
            case CAROUSEL:
                if (k == KeyEvent.KEYCODE_DPAD_LEFT) carousel.move(-1, rep);
                else if (k == KeyEvent.KEYCODE_DPAD_RIGHT) carousel.move(1, rep);
                else if (k == KeyEvent.KEYCODE_DPAD_DOWN) setMode(Mode.BAR);
                break;
            case BAR:
                if (k == KeyEvent.KEYCODE_DPAD_LEFT) bar.move(-1);
                else if (k == KeyEvent.KEYCODE_DPAD_RIGHT) bar.move(1);
                else if (k == KeyEvent.KEYCODE_DPAD_UP || k == KeyEvent.KEYCODE_BACK) setMode(Mode.CAROUSEL);
                break;
            case PANEL:
                if (k == KeyEvent.KEYCODE_DPAD_UP) panel.move(-1);
                else if (k == KeyEvent.KEYCODE_DPAD_DOWN) panel.move(1);
                else if (k == KeyEvent.KEYCODE_BACK) closePanel();
                break;
        }
        return true;
    }

    private void setMode(Mode m) {
        mode = m;
        carousel.setFocusedState(m == Mode.CAROUSEL);
        bar.setFocusedState(m == Mode.BAR);
    }

    private void activate() {
        switch (mode) {
            case CAROUSEL: launch(carousel.current()); break;
            case BAR:
                switch (bar.index) {
                    case 0: openInputs(); break;
                    case 1: safeStart(new Intent(Settings.ACTION_SETTINGS)); break;
                    case 2: safeStart(new Intent(Settings.ACTION_WIFI_SETTINGS)); break;
                    case 3: openAppInfo(); break;
                }
                break;
            case PANEL:
                ListPanel.Item it = panel.selected();
                if (it != null) openInput((TvInputInfo) it.tag);
                break;
        }
    }

    private void launch(AppEntry a) {
        if (a == null) return;
        prefs.edit().putLong("used:" + a.pkg, System.currentTimeMillis()).apply();
        renderer.pulse(1.6f);
        ValueAnimator z = ValueAnimator.ofFloat(0f, 1f);
        z.setDuration(170);
        z.addUpdateListener(v -> carousel.setLaunchZoom((float) v.getAnimatedValue()));
        z.start();
        Intent i = new Intent(a.launch).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        ui.postDelayed(() -> safeStart(i), 150);
    }

    private void openAppInfo() {
        AppEntry a = carousel.current();
        if (a == null) return;
        safeStart(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + a.pkg)));
    }

    private void safeStart(Intent i) {
        try { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
        catch (ActivityNotFoundException ex) { renderer.pulse(0.6f); }
    }

    // ---------------------------------------------------------------- TV inputs

    private void openInputs() {
        TvInputManager tim = (TvInputManager) getSystemService(Context.TV_INPUT_SERVICE);
        panel.items.clear();
        panel.header = "ENTRADAS  //  SELECCIONA LA FUENTE";
        if (tim != null) {
            List<TvInputInfo> list = new ArrayList<>(tim.getTvInputList());
            Collections.sort(list, (a, b) -> Integer.compare(order(a), order(b)));
            for (TvInputInfo info : list) {
                if (info.isHidden(this)) continue;
                CharSequence label = info.loadCustomLabel(this);
                if (label == null || label.length() == 0) label = info.loadLabel(this);
                String state;
                switch (tim.getInputState(info.getId())) {
                    case TvInputManager.INPUT_STATE_CONNECTED: state = "● CONECTADO"; break;
                    case TvInputManager.INPUT_STATE_CONNECTED_STANDBY: state = "◐ EN ESPERA"; break;
                    default: state = "○ SIN SEÑAL";
                }
                if (info.getType() == TvInputInfo.TYPE_TUNER) state = "▣ CANALES";
                panel.items.add(new ListPanel.Item(String.valueOf(label), state, info));
            }
        }
        if (panel.items.isEmpty()) return;
        panel.index = 0;
        panel.setVisibility(View.VISIBLE);
        mode = Mode.PANEL;
        bar.setFocusedState(false);
        ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
        a.setDuration(180);
        a.addUpdateListener(v -> { panel.appear = (float) v.getAnimatedValue(); panel.invalidate(); });
        a.start();
    }

    private static int order(TvInputInfo i) {
        switch (i.getType()) {
            case TvInputInfo.TYPE_HDMI: return 0;
            case TvInputInfo.TYPE_TUNER: return 1;
            default: return 2;
        }
    }

    private void closePanel() {
        panel.setVisibility(View.GONE);
        setMode(Mode.BAR);
    }

    private void openInput(TvInputInfo info) {
        Uri uri = info.isPassthroughInput()
                ? TvContract.buildChannelUriForPassthroughInput(info.getId())
                : TvContract.buildChannelsUriForInput(info.getId());
        Intent i = new Intent(Intent.ACTION_VIEW);
        if (info.isPassthroughInput()) i.setDataAndType(uri, TvContract.Channels.CONTENT_ITEM_TYPE);
        else i.setData(uri);
        closePanel();
        setMode(Mode.CAROUSEL);
        try {
            startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (ActivityNotFoundException ex) {
            Intent tv = getPackageManager().getLeanbackLaunchIntentForPackage("com.realtek.tv");
            if (tv != null) safeStart(tv);
        }
    }

    @Override public void onBackPressed() { /* Home stays put */ }
}
