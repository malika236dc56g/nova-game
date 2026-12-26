package com.ahmad.carrom;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;

/** Menu hero card: purple gradient, orbit rings, glossy coins, 3D mascot, title. */
public class HeroView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public HeroView(Context ctx) {
        super(ctx);
    }

    private void coin(Canvas c, float cx, float cy, float r,
                      int light, int mid, int dark, int ring) {
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(null);
        paint.setColor(Color.argb(90, 5, 0, 25));
        c.drawCircle(cx + r * 0.06f, cy + r * 0.10f, r, paint);
        paint.setAlpha(255);
        paint.setShader(new RadialGradient(cx - r * 0.38f, cy - r * 0.42f, r * 1.6f,
                new int[]{light, mid, dark}, new float[]{0f, 0.55f, 1f},
                Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, r, paint);
        paint.setShader(null);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(r * 0.07f);
        paint.setColor(ring);
        c.drawCircle(cx, cy, r * 0.70f, paint);
        paint.setStrokeWidth(r * 0.05f);
        c.drawCircle(cx, cy, r * 0.40f, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.argb(115, 255, 255, 255));
        c.drawCircle(cx - r * 0.36f, cy - r * 0.44f, r * 0.19f, paint);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth(), h = getHeight();
        paint.setAlpha(255);
        paint.setShader(null);
        float rad = h * 0.11f;
        RectF card = new RectF(0, 0, w, h);

        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new LinearGradient(0, 0, w, h,
                new int[]{Color.parseColor("#4C2A9E"), Color.parseColor("#33196E"),
                        Color.parseColor("#1E0E45")}, null, Shader.TileMode.CLAMP));
        canvas.drawRoundRect(card, rad, rad, paint);
        paint.setShader(null);

        // glow top-right
        paint.setShader(new RadialGradient(w * 0.82f, h * 0.18f, w * 0.55f,
                Color.argb(90, 167, 139, 250), Color.argb(0, 167, 139, 250),
                Shader.TileMode.CLAMP));
        canvas.drawRoundRect(card, rad, rad, paint);
        paint.setShader(null);

        // orbit rings behind coins / character
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2.2f);
        float ox = w * 0.74f, oy = h * 0.40f;
        for (float rr : new float[]{0.30f, 0.40f, 0.51f}) {
            paint.setColor(Color.argb(110, 196, 181, 253));
            canvas.drawCircle(ox, oy, h * rr, paint);
        }

        // glossy coins
        coin(canvas, w * 0.70f, h * 0.21f, h * 0.135f,
                Color.parseColor("#FF9EBB"), Color.parseColor("#F43F5E"),
                Color.parseColor("#9F1239"), Color.parseColor("#FFD54F"));
        coin(canvas, w * 0.905f, h * 0.14f, h * 0.088f,
                Color.parseColor("#FFFFFF"), Color.parseColor("#FFF3D6"),
                Color.parseColor("#E3C188"), Color.parseColor("#B08A4A"));
        coin(canvas, w * 0.585f, h * 0.44f, h * 0.078f,
                Color.parseColor("#4A4A52"), Color.parseColor("#17171C"),
                Color.parseColor("#000000"), Color.parseColor("#C9A24B"));

        // little 3D mascot
        CharacterView.drawCharacter(canvas, paint, w * 0.825f, h * 0.68f, h * 0.60f, 0);

        // title
        float tx = w * 0.075f;
        paint.setStyle(Paint.Style.FILL);
        paint.setTextAlign(Paint.Align.LEFT);
        paint.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        paint.setLetterSpacing(0.14f);
        paint.setTextSize(h * 0.052f);
        paint.setColor(Color.parseColor("#C4B5FD"));
        canvas.drawText("REAL-TIME  •  2-4 PLAYERS", tx, h * 0.20f, paint);
        paint.setLetterSpacing(0f);
        paint.setTextSize(h * 0.19f);
        paint.setColor(Color.WHITE);
        canvas.drawText("Carrom", tx, h * 0.52f, paint);
        paint.setColor(Color.parseColor("#FFC24B"));
        canvas.drawText("Board", tx, h * 0.75f, paint);
        paint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        paint.setTextSize(h * 0.058f);
        paint.setColor(Color.parseColor("#DDD6FE"));
        canvas.drawText("Wi-Fi  •  Bluetooth  •  One phone", tx, h * 0.90f, paint);
    }
}
