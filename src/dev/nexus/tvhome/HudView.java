package dev.nexus.tvhome;

import android.app.ActivityManager;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.net.TrafficStats;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Environment;
import android.os.PowerManager;
import android.os.StatFs;
import android.os.SystemClock;
import android.view.View;

import java.util.Locale;

/** Terminal-style live telemetry read by the app itself (memory, Wi-Fi, traffic, GPU, storage, uptime). */
final class HudView extends View {

    private final Paint frame = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dim = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bar = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint spark = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final Path path = new Path();
    private int accent = 0xFF22E1FF;
    private NeonRenderer renderer;

    private final float[] rxHist = new float[48];
    private int histPos = 0;
    private long lastRx = -1, lastTx = -1, lastT = 0;
    private float rxRate = 0, txRate = 0;
    long memAvail, memTotal, storageFree;
    int rssi = 0, link = 0, freq = 0;
    String thermal = "NORMAL";

    HudView(Context c) {
        super(c);
        Typeface mono = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL);
        text.setTypeface(mono); dim.setTypeface(mono);
        text.setColor(0xFFE6FBFF); dim.setColor(0x99A8E9FF);
        frame.setStyle(Paint.Style.STROKE);
        fill.setColor(0x8C050812);
        spark.setStyle(Paint.Style.STROKE);
    }

    void setRenderer(NeonRenderer r) { renderer = r; }

    void setAccent(int c) { accent = c; invalidate(); }

    /** Sample all sources; call once a second from the UI thread. */
    void sample() {
        Context c = getContext();
        ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        am.getMemoryInfo(mi);
        memAvail = mi.availMem; memTotal = mi.totalMem;
        try {
            WifiManager wm = (WifiManager) c.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            WifiInfo wi = wm.getConnectionInfo();
            if (wi != null) { rssi = wi.getRssi(); link = wi.getLinkSpeed(); freq = wi.getFrequency(); }
        } catch (Exception ignored) { }
        long rx = TrafficStats.getTotalRxBytes(), tx = TrafficStats.getTotalTxBytes();
        long now = SystemClock.elapsedRealtime();
        if (lastRx >= 0 && rx != TrafficStats.UNSUPPORTED && now > lastT) {
            float dt = (now - lastT) / 1000f;
            rxRate = Math.max(0, (rx - lastRx) / dt);
            txRate = Math.max(0, (tx - lastTx) / dt);
        }
        lastRx = rx; lastTx = tx; lastT = now;
        rxHist[histPos] = rxRate; histPos = (histPos + 1) % rxHist.length;
        try {
            StatFs fs = new StatFs(Environment.getDataDirectory().getPath());
            storageFree = fs.getAvailableBytes();
        } catch (Exception ignored) { }
        try {
            PowerManager pm = (PowerManager) c.getSystemService(Context.POWER_SERVICE);
            int s = pm.getCurrentThermalStatus();
            thermal = s == PowerManager.THERMAL_STATUS_NONE ? "NORMAL" : s <= PowerManager.THERMAL_STATUS_MODERATE ? "TIBIO" : "CALIENTE";
        } catch (Exception ignored) { }
        invalidate();
    }

    static String rate(float bps) {
        if (bps >= 1024 * 1024) return String.format(Locale.US, "%.1f MB/s", bps / (1024f * 1024f));
        if (bps >= 1024) return String.format(Locale.US, "%.0f KB/s", bps / 1024f);
        return String.format(Locale.US, "%.0f B/s", bps);
    }

    static String uptime() {
        long s = SystemClock.elapsedRealtime() / 1000;
        long d = s / 86400, h = (s % 86400) / 3600, m = (s % 3600) / 60;
        return d > 0 ? String.format(Locale.US, "%dd %02dh %02dm", d, h, m) : String.format(Locale.US, "%02dh %02dm", h, m);
    }

    @Override protected void onDraw(Canvas cv) {
        float w = getWidth(), h = getHeight();
        float rad = h * 0.06f;
        r.set(1, 1, w - 1, h - 1);
        cv.drawRoundRect(r, rad, rad, fill);
        frame.setStrokeWidth(Math.max(1f, h * 0.008f));
        frame.setColor(accent); frame.setAlpha(150);
        cv.drawRoundRect(r, rad, rad, frame);
        // corner brackets
        frame.setAlpha(255); frame.setStrokeWidth(Math.max(2f, h * 0.014f));
        float br = h * 0.09f;
        cv.drawLine(0, br, 0, 0, frame); cv.drawLine(0, 0, br, 0, frame);
        cv.drawLine(w, h - br, w, h, frame); cv.drawLine(w, h, w - br, h, frame);

        float pad = w * 0.06f, line = h / 9.2f, ts = line * 0.56f;
        text.setTextSize(ts); dim.setTextSize(ts * 0.86f);
        float x = pad, y = line * 1.15f;
        dim.setColor(accent); dim.setAlpha(230); dim.setLetterSpacing(0.2f);
        cv.drawText("NEXUS // TELEMETRÍA", x, y, dim);
        dim.setColor(0x99A8E9FF); dim.setLetterSpacing(0f);
        long blink = (SystemClock.uptimeMillis() / 500) % 2;
        if (blink == 0) { fill.setColor(accent); cv.drawCircle(w - pad, y - ts * 0.35f, ts * 0.22f, fill); fill.setColor(0x8C050812); }

        y += line * 1.15f;
        float usedFrac = memTotal > 0 ? 1f - memAvail / (float) memTotal : 0;
        row(cv, "RAM", String.format(Locale.US, "%d / %d MB libres", memAvail >> 20, memTotal >> 20), x, y);
        y += line * 0.38f;
        drawBar(cv, x, y, w - pad * 2, line * 0.16f, usedFrac);
        y += line * 0.95f;
        String band = freq > 4900 ? "5 GHz" : freq > 0 ? "2.4 GHz" : "--";
        row(cv, "WIFI", String.format(Locale.US, "%d dBm · %d Mbps · %s", rssi, link, band), x, y);
        y += line;
        row(cv, "TRÁF", "↓ " + rate(rxRate) + "   ↑ " + rate(txRate), x, y);
        y += line * 0.3f;
        drawSpark(cv, x, y, w - pad * 2, line * 0.75f);
        y += line * 1.35f;
        String gpu = renderer != null && renderer.glRenderer != null && !renderer.glRenderer.isEmpty() ? renderer.glRenderer : "GPU";
        float fps = renderer != null ? renderer.fps : 0, fms = renderer != null ? renderer.frameMs : 0;
        row(cv, "GPU", String.format(Locale.US, "%s · %.0f fps · %.1f ms", gpu, fps, fms), x, y);
        y += line;
        row(cv, "DISCO", String.format(Locale.US, "%.1f GB libres · térmico %s", storageFree / 1e9, thermal), x, y);
        y += line;
        row(cv, "ACTIVO", uptime(), x, y);
    }

    private void row(Canvas cv, String k, String v, float x, float y) {
        cv.drawText(k, x, y, dim);
        cv.drawText(v, x + text.getTextSize() * 4.2f, y, text);
    }

    private void drawBar(Canvas cv, float x, float y, float w, float h, float frac) {
        bar.setColor(0x33FFFFFF);
        cv.drawRect(x, y, x + w, y + h, bar);
        int segs = 28; float gap = w * 0.006f, sw = (w - gap * (segs - 1)) / segs;
        for (int i = 0; i < segs; i++) {
            if ((i + 0.5f) / segs > frac) break;
            bar.setColor(i / (float) segs > 0.8f ? 0xFFFF4D6D : accent);
            float sx = x + i * (sw + gap);
            cv.drawRect(sx, y, sx + sw, y + h, bar);
        }
    }

    private void drawSpark(Canvas cv, float x, float y, float w, float h) {
        float max = 1;
        for (float v : rxHist) max = Math.max(max, v);
        path.reset();
        int n = rxHist.length;
        for (int i = 0; i < n; i++) {
            float v = rxHist[(histPos + i) % n] / max;
            float px = x + w * i / (n - 1), py = y + h - v * h;
            if (i == 0) path.moveTo(px, py); else path.lineTo(px, py);
        }
        spark.setColor(accent); spark.setStrokeWidth(Math.max(1.5f, h * 0.06f));
        cv.drawPath(path, spark);
        bar.setColor(0x22FFFFFF);
        cv.drawRect(x, y + h, x + w, y + h + 1, bar);
    }
}
