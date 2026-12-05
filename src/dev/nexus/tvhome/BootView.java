package dev.nexus.tvhome;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.View;

import java.util.List;

/** Short terminal boot sequence with real system facts, shown on a cold start, then faded out. */
final class BootView extends View {
    private final Paint bg = new Paint();
    private final Paint ok = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint scan = new Paint();
    private List<String> lines;
    private long start;
    static final long LINE_MS = 110, HOLD_MS = 350, FADE_MS = 450;
    private Runnable onDone;

    BootView(Context c) {
        super(c);
        Typeface mono = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL);
        ok.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        text.setTypeface(mono);
        text.setColor(0xFFDDF7FF);
        bg.setColor(0xFF02030A);
    }

    void run(List<String> l, int accent, Runnable done) {
        lines = l; onDone = done; start = SystemClock.uptimeMillis();
        ok.setColor(accent); scan.setColor(accent);
        setVisibility(VISIBLE);
        invalidate();
    }

    long total() { return lines == null ? 0 : lines.size() * LINE_MS + HOLD_MS + FADE_MS; }

    @Override protected void onDraw(Canvas cv) {
        if (lines == null) return;
        long t = SystemClock.uptimeMillis() - start;
        float fade = t > total() - FADE_MS ? 1f - (t - (total() - FADE_MS)) / (float) FADE_MS : 1f;
        if (fade <= 0f) {
            setVisibility(GONE);
            lines = null;
            if (onDone != null) onDone.run();
            return;
        }
        float w = getWidth(), h = getHeight();
        bg.setAlpha((int) (255 * fade));
        cv.drawRect(0, 0, w, h, bg);
        float ts = h * 0.03f, lh = ts * 1.7f;
        text.setTextSize(ts); ok.setTextSize(ts);
        text.setAlpha((int) (255 * fade)); ok.setAlpha((int) (255 * fade));
        float x = w * 0.08f, y = h * 0.22f;
        int shown = (int) Math.min(lines.size(), t / LINE_MS + 1);
        for (int i = 0; i < shown; i++) {
            String l = lines.get(i);
            if (i == 0) { ok.setTextSize(ts * 1.6f); cv.drawText(l, x, y, ok); ok.setTextSize(ts); y += lh * 1.6f; continue; }
            cv.drawText("[  OK  ]", x, y, ok);
            cv.drawText(l, x + ts * 6.2f, y, text);
            y += lh;
        }
        // cursor + scan line
        if ((t / 250) % 2 == 0) cv.drawRect(x, y - ts, x + ts * 0.6f, y + ts * 0.2f, ok);
        float sy = (t % 900) / 900f * h;
        scan.setAlpha((int) (40 * fade));
        cv.drawRect(0, sy, w, sy + h * 0.004f, scan);
        postInvalidateOnAnimation();
    }
}
