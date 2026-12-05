package dev.nexus.tvhome;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/** A centred overlay list (used for the TV inputs), navigated with up/down/OK/back. */
final class ListPanel extends View {
    static final class Item {
        final String title, detail; final Object tag;
        Item(String title, String detail, Object tag) { this.title = title; this.detail = detail; this.tag = tag; }
    }

    final List<Item> items = new ArrayList<>();
    String header = "";
    int index = 0;
    float appear = 0f;
    private int accent = 0xFF22E1FF;
    private final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint panel = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint title = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint detail = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();

    ListPanel(Context c) {
        super(c);
        stroke.setStyle(Paint.Style.STROKE);
        title.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        detail.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL));
        detail.setLetterSpacing(0.15f);
    }

    void setAccent(int c) { accent = c; invalidate(); }
    void move(int d) { if (!items.isEmpty()) { index = Math.max(0, Math.min(items.size() - 1, index + d)); invalidate(); } }
    Item selected() { return items.isEmpty() ? null : items.get(index); }

    @Override protected void onDraw(Canvas cv) {
        float w = getWidth(), h = getHeight();
        bg.setColor(0xB0000000);
        bg.setAlpha((int) (176 * appear));
        cv.drawRect(0, 0, w, h, bg);
        float pw = w * 0.42f, rowH = h * 0.085f;
        float ph = rowH * (items.size() + 1.6f);
        float px = (w - pw) / 2f, py = (h - ph) / 2f + (1f - appear) * h * 0.05f;
        r.set(px, py, px + pw, py + ph);
        panel.setColor(0xE6070A14);
        panel.setAlpha((int) (230 * appear));
        cv.drawRoundRect(r, rowH * 0.3f, rowH * 0.3f, panel);
        stroke.setColor(accent); stroke.setStrokeWidth(2f); stroke.setAlpha((int) (200 * appear));
        cv.drawRoundRect(r, rowH * 0.3f, rowH * 0.3f, stroke);
        detail.setTextSize(rowH * 0.26f); detail.setColor(accent); detail.setAlpha((int) (255 * appear));
        cv.drawText(header, px + rowH * 0.5f, py + rowH * 0.62f, detail);
        float y = py + rowH * 1.0f;
        for (int i = 0; i < items.size(); i++) {
            Item it = items.get(i);
            boolean f = i == index;
            if (f) {
                r.set(px + rowH * 0.25f, y, px + pw - rowH * 0.25f, y + rowH * 0.9f);
                panel.setColor(accent); panel.setAlpha((int) (60 * appear));
                cv.drawRoundRect(r, rowH * 0.2f, rowH * 0.2f, panel);
                stroke.setColor(accent); stroke.setAlpha((int) (255 * appear));
                cv.drawRoundRect(r, rowH * 0.2f, rowH * 0.2f, stroke);
            }
            title.setTextSize(rowH * 0.36f);
            title.setColor(0xFFF2FCFF); title.setAlpha((int) (255 * appear));
            cv.drawText(it.title, px + rowH * 0.6f, y + rowH * 0.58f, title);
            detail.setTextSize(rowH * 0.22f); detail.setColor(0xFFA8E9FF); detail.setAlpha((int) (200 * appear));
            detail.setTextAlign(Paint.Align.RIGHT);
            cv.drawText(it.detail, px + pw - rowH * 0.6f, y + rowH * 0.56f, detail);
            detail.setTextAlign(Paint.Align.LEFT);
            y += rowH;
        }
    }
}
