package dev.nexus.tvhome;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.View;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/** Large clock with ticking seconds, the date and a time-of-day status line. */
final class ClockView extends View {
    private final Paint big = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sec = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint small = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint status = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int accent = 0xFF22E1FF;
    private final Locale es = new Locale("es", "VE");

    ClockView(Context c) {
        super(c);
        big.setTypeface(Typeface.create("sans-serif-thin", Typeface.NORMAL));
        big.setColor(0xFFF2FCFF);
        sec.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL));
        small.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        small.setColor(0xCCDDEFFF);
        small.setLetterSpacing(0.28f);
        status.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL));
        status.setLetterSpacing(0.3f);
    }

    void setAccent(int c) { accent = c; invalidate(); }

    static String greeting(int hour) {
        if (hour < 12) return "BUENOS DÍAS";
        if (hour < 19) return "BUENAS TARDES";
        return "BUENAS NOCHES";
    }

    @Override protected void onDraw(Canvas cv) {
        float h = getHeight();
        Date now = new Date();
        Calendar cal = Calendar.getInstance();
        status.setTextSize(h * 0.11f);
        status.setColor(accent);
        cv.drawText("● " + greeting(cal.get(Calendar.HOUR_OF_DAY)) + "  ·  SISTEMA EN LÍNEA", 0, h * 0.14f, status);
        big.setTextSize(h * 0.62f);
        String hm = new SimpleDateFormat("HH:mm", es).format(now);
        float y = h * 0.70f;
        cv.drawText(hm, -h * 0.03f, y, big);
        float hmw = big.measureText(hm);
        sec.setTextSize(h * 0.17f);
        sec.setColor(accent);
        cv.drawText(new SimpleDateFormat("ss", es).format(now), hmw + h * 0.04f, y - h * 0.30f, sec);
        small.setTextSize(h * 0.115f);
        String date = new SimpleDateFormat("EEEE d 'de' MMMM", es).format(now).toUpperCase(es);
        cv.drawText(date, 0, h * 0.93f, small);
    }
}
