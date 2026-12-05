package dev.nexus.tvhome;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Camera;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import java.util.ArrayList;
import java.util.List;

/** Horizontal cover-flow of app banners with perspective, reflections and a neon focus frame. */
final class CarouselView extends View {

    interface Listener { void onFocusChanged(AppEntry app, int index, int count); }

    private final List<AppEntry> apps = new ArrayList<>();
    private Listener listener;
    private float pos = 0f;            // animated scroll position (index units)
    private int target = 0;
    private ValueAnimator anim;
    private boolean focused = true;
    private float launchZoom = 0f;     // 0..1 while an app is opening
    private float time = 0f;

    private final Camera camera = new Camera();
    private final Matrix m = new Matrix();
    private final Paint cardPaint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private final Paint framePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glowPaint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint metaPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private Bitmap glow;
    int cardW = 360, cardH = 203;

    CarouselView(Context c) {
        super(c);
        setFocusable(false);
        framePaint.setStyle(Paint.Style.STROKE);
        labelPaint.setColor(Color.WHITE);
        labelPaint.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        metaPaint.setTypeface(Typeface.MONOSPACE);
        metaPaint.setColor(0xB3BFEFFF);
        camera.setLocation(0, 0, -22);
    }

    void setListener(Listener l) { listener = l; }

    void setApps(List<AppEntry> list) {
        apps.clear();
        apps.addAll(list);
        target = Math.min(target, Math.max(0, apps.size() - 1));
        pos = target;
        notifyFocus();
        invalidate();
    }

    List<AppEntry> apps() { return apps; }

    AppEntry current() { return apps.isEmpty() ? null : apps.get(target); }

    void setFocusedState(boolean f) { focused = f; invalidate(); }

    void setLaunchZoom(float z) { launchZoom = z; invalidate(); }

    void tick(float t) { time = t; if (focused) invalidate(); }

    void move(int delta, boolean repeating) {
        if (apps.isEmpty()) return;
        int n = Math.max(0, Math.min(apps.size() - 1, target + delta));
        if (n == target) return;
        target = n;
        if (anim != null) anim.cancel();
        anim = ValueAnimator.ofFloat(pos, target);
        anim.setDuration(repeating ? 120 : 260);
        anim.setInterpolator(new DecelerateInterpolator(1.6f));
        anim.addUpdateListener(a -> { pos = (float) a.getAnimatedValue(); invalidate(); });
        anim.start();
        notifyFocus();
    }

    private void notifyFocus() {
        if (listener != null && !apps.isEmpty()) listener.onFocusChanged(apps.get(target), target, apps.size());
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        cardW = Math.round(w * 0.255f);
        cardH = Math.round(cardW * 9f / 16f);
        glow = makeGlow(cardW, cardH);
    }

    private static Bitmap makeGlow(int w, int h) {
        int pad = Math.round(h * 0.45f);
        Bitmap b = Bitmap.createBitmap(w + pad * 2, h + pad * 2, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(Color.WHITE);
        p.setMaskFilter(new BlurMaskFilter(pad * 0.55f, BlurMaskFilter.Blur.NORMAL));
        c.drawRoundRect(new RectF(pad, pad, pad + w, pad + h), h * 0.09f, h * 0.09f, p);
        return b;
    }

    /** Renders an app's rounded card and its reflection at the focused size. */
    static void prepare(AppEntry a, Bitmap banner, int w, int h) {
        Bitmap card = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(card);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        float r = h * 0.09f;
        RectF rr = new RectF(0, 0, w, h);
        p.setColor(0xFF0B0E18);
        c.drawRoundRect(rr, r, r, p);
        if (banner != null) {
            android.graphics.BitmapShader sh = new android.graphics.BitmapShader(banner, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            Matrix sm = new Matrix();
            float s = Math.max(w / (float) banner.getWidth(), h / (float) banner.getHeight());
            sm.setScale(s, s);
            sm.postTranslate((w - banner.getWidth() * s) / 2f, (h - banner.getHeight() * s) / 2f);
            sh.setLocalMatrix(sm);
            p.setShader(sh);
            c.drawRoundRect(rr, r, r, p);
            p.setShader(null);
        }
        // glass sheen
        p.setShader(new LinearGradient(0, 0, 0, h * 0.5f, 0x22FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
        c.drawRoundRect(rr, r, r, p);
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1f, h * 0.008f));
        p.setColor(0x33FFFFFF);
        c.drawRoundRect(new RectF(1, 1, w - 1, h - 1), r, r, p);
        a.card = card;

        int rh = Math.round(h * 0.42f);
        Bitmap ref = Bitmap.createBitmap(w, rh, Bitmap.Config.ARGB_8888);
        Canvas rc = new Canvas(ref);
        Matrix flip = new Matrix();
        flip.setScale(1, -1);
        flip.postTranslate(0, h);
        rc.drawBitmap(card, flip, null);
        Paint fade = new Paint();
        fade.setShader(new LinearGradient(0, 0, 0, rh, 0x66000000, 0x00000000, Shader.TileMode.CLAMP));
        fade.setXfermode(new android.graphics.PorterDuffXfermode(PorterDuff.Mode.DST_IN));
        rc.drawRect(0, 0, w, rh, fade);
        a.reflection = ref;
        a.color = dominant(card);
    }

    /** The most vivid colour of a banner, brightened so it reads as neon. */
    static int dominant(Bitmap b) {
        Bitmap s = Bitmap.createScaledBitmap(b, 24, 14, true);
        float best = -1; int bestC = 0xFF22E1FF;
        float[] hsv = new float[3];
        for (int y = 0; y < s.getHeight(); y++) for (int x = 0; x < s.getWidth(); x++) {
            int c = s.getPixel(x, y);
            Color.colorToHSV(c, hsv);
            float score = hsv[1] * hsv[2] * (hsv[2] > 0.25f ? 1f : 0.2f);
            if (score > best) { best = score; bestC = c; }
        }
        Color.colorToHSV(bestC, hsv);
        if (hsv[1] < 0.25f) return 0xFF22E1FF;
        hsv[1] = Math.min(1f, Math.max(0.65f, hsv[1]));
        hsv[2] = 1f;
        return Color.HSVToColor(hsv);
    }

    @Override protected void onDraw(Canvas canvas) {
        if (apps.isEmpty()) return;
        float cx = getWidth() / 2f, cy = getHeight() * 0.50f;
        float step1 = cardW * 1.02f, step2 = cardW * 0.56f;
        int first = Math.max(0, (int) Math.floor(pos) - 4), last = Math.min(apps.size() - 1, (int) Math.ceil(pos) + 4);

        // draw far cards first
        Integer[] order = new Integer[last - first + 1];
        for (int i = first; i <= last; i++) order[i - first] = i;
        java.util.Arrays.sort(order, (a, b) -> Float.compare(Math.abs(b - pos), Math.abs(a - pos)));

        for (int i : order) {
            AppEntry a = apps.get(i);
            if (a.card == null) continue;
            float d = i - pos, ad = Math.abs(d);
            float scale = ad < 1 ? 1f - 0.24f * ad : Math.max(0.5f, 0.76f - (ad - 1) * 0.07f);
            float x = cx + Math.signum(d) * (ad < 1 ? ad * step1 : step1 + (ad - 1) * step2);
            float rot = -Math.max(-1.4f, Math.min(1.4f, d)) * 34f;
            float alpha = Math.max(0.12f, 1f - ad * 0.26f);
            if (!focused) alpha *= 0.75f;
            boolean isFocus = ad < 0.5f;
            if (isFocus) scale *= 1f + launchZoom * 0.35f;

            int bw = a.card.getWidth(), bh = a.card.getHeight();
            camera.save();
            camera.rotateY(rot);
            camera.getMatrix(m);
            camera.restore();
            m.preTranslate(-bw / 2f, -bh / 2f);
            m.postScale(scale, scale);
            m.postTranslate(x, cy);

            if (isFocus && focused && glow != null) {
                float k = 1f - ad * 2f;
                float breathe = 0.75f + 0.25f * (float) Math.sin(time * 2.4f);
                glowPaint.setColorFilter(new PorterDuffColorFilter(a.color, PorterDuff.Mode.SRC_IN));
                glowPaint.setAlpha((int) (200 * k * breathe));
                canvas.save();
                canvas.concat(m);
                int pad = (glow.getWidth() - bw) / 2;
                canvas.drawBitmap(glow, -pad, -pad, glowPaint);
                canvas.restore();
            }

            cardPaint.setAlpha((int) (255 * alpha));
            canvas.drawBitmap(a.card, m, cardPaint);

            if (a.reflection != null) {
                canvas.save();
                canvas.concat(m);
                canvas.translate(0, bh + bh * 0.04f);
                cardPaint.setAlpha((int) (255 * alpha * 0.9f));
                canvas.drawBitmap(a.reflection, 0, 0, cardPaint);
                canvas.restore();
            }

            if (isFocus && focused) {
                float k = 1f - ad * 2f;
                canvas.save();
                canvas.concat(m);
                float r = bh * 0.09f;
                framePaint.setStrokeWidth(bh * 0.022f);
                framePaint.setColor(a.color);
                framePaint.setAlpha((int) (255 * k));
                rect.set(-bh * 0.02f, -bh * 0.02f, bw + bh * 0.02f, bh + bh * 0.02f);
                canvas.drawRoundRect(rect, r * 1.15f, r * 1.15f, framePaint);
                // running light along the frame
                float perim = 2f * (bw + bh);
                float u = (time * 0.35f % 1f) * perim;
                float px, py;
                if (u < bw) { px = u; py = 0; }
                else if (u < bw + bh) { px = bw; py = u - bw; }
                else if (u < 2 * bw + bh) { px = bw - (u - bw - bh); py = bh; }
                else { px = 0; py = bh - (u - 2 * bw - bh); }
                framePaint.setColor(Color.WHITE);
                framePaint.setAlpha((int) (230 * k));
                framePaint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(px, py, bh * 0.022f, framePaint);
                framePaint.setStyle(Paint.Style.STROKE);
                canvas.restore();
            }
        }

        // label and index above the focused card
        AppEntry f = apps.get(target);
        float topOfCard = cy - cardH * 0.5f * (1f + launchZoom * 0.35f);
        labelPaint.setTextSize(cardH * 0.30f);
        labelPaint.setTextAlign(Paint.Align.CENTER);
        labelPaint.setAlpha(focused ? 255 : 150);
        canvas.drawText(f.label, cx, topOfCard - cardH * 0.22f, labelPaint);
        metaPaint.setTextSize(cardH * 0.085f);
        metaPaint.setTextAlign(Paint.Align.CENTER);
        metaPaint.setLetterSpacing(0.25f);
        String idx = String.format(java.util.Locale.US, "%02d / %02d  ·  %s", target + 1, apps.size(), f.pkg);
        canvas.drawText(idx, cx, topOfCard - cardH * 0.08f, metaPaint);
    }
}
