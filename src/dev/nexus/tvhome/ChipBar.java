package dev.nexus.tvhome;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;

/** Bottom action bar: pills drawn in the HUD style, one of them focusable at a time. */
final class ChipBar extends View {
    final String[] labels;
    int index = 0;
    boolean focused = false;
    private int accent = 0xFF22E1FF;
    private final Paint pill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();

    ChipBar(Context c, String... labels) {
        super(c);
        this.labels = labels;
        stroke.setStyle(Paint.Style.STROKE);
        text.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        text.setLetterSpacing(0.22f);
        text.setTextAlign(Paint.Align.CENTER);
        hint.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL));
        hint.setColor(0x80BFEFFF);
        hint.setLetterSpacing(0.2f);
    }

    void setAccent(int c) { accent = c; invalidate(); }
    void setFocusedState(boolean f) { focused = f; invalidate(); }
    void move(int d) { index = Math.max(0, Math.min(labels.length - 1, index + d)); invalidate(); }

    @Override protected void onDraw(Canvas cv) {
        float h = getHeight(), w = getWidth();
        float ph = h * 0.62f, top = (h - ph) / 2f;
        text.setTextSize(ph * 0.34f);
        float gap = ph * 0.35f;
        float[] widths = new float[labels.length];
        float total = 0;
        for (int i = 0; i < labels.length; i++) { widths[i] = text.measureText(labels[i]) + ph * 1.3f; total += widths[i]; }
        total += gap * (labels.length - 1);
        float x = (w - total) / 2f;
        for (int i = 0; i < labels.length; i++) {
            boolean f = focused && i == index;
            r.set(x, top, x + widths[i], top + ph);
            pill.setColor(f ? accent : 0x66070A14);
            if (f) pill.setAlpha(235);
            cv.drawRoundRect(r, ph / 2f, ph / 2f, pill);
            stroke.setStrokeWidth(Math.max(1f, ph * 0.03f));
            stroke.setColor(f ? 0xFFFFFFFF : accent);
            stroke.setAlpha(f ? 255 : 110);
            cv.drawRoundRect(r, ph / 2f, ph / 2f, stroke);
            text.setColor(f ? 0xFF05070D : 0xFFE6FBFF);
            cv.drawText(labels[i], r.centerX(), r.centerY() + text.getTextSize() * 0.36f, text);
            x += widths[i] + gap;
        }
    }
}
