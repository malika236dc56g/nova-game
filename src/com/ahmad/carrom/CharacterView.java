package com.ahmad.carrom;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

/**
 * A little 3D-look mascot drawn with layered gradients and soft shading.
 * Variant 0 = boy with amber cap, variant 1 = girl with ponytail,
 * variant 2 = robot (computer player).
 */
public class CharacterView extends View {
    public int variant = 0;
    public boolean headOnly = false;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public CharacterView(Context ctx, int variant) {
        super(ctx);
        this.variant = variant;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float s = Math.min(getWidth(), getHeight());
        if (headOnly) {
            drawHead(canvas, paint, getWidth() / 2f, getHeight() / 2f + s * 0.04f,
                    s * 0.34f, variant);
        } else {
            drawCharacter(canvas, paint, getWidth() / 2f, getHeight() / 2f, s, variant);
        }
    }

    private static void sphere(Canvas c, Paint p, float cx, float cy, float r,
                               int light, int mid, int dark) {
        p.setStyle(Paint.Style.FILL);
        p.setAlpha(255);
        p.setShader(new RadialGradient(cx - r * 0.38f, cy - r * 0.42f, r * 1.6f,
                new int[]{light, mid, dark}, new float[]{0f, 0.55f, 1f},
                Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, r, p);
        p.setShader(null);
    }

    /** Full-body mascot centred at (cx, cy), total height about {@code size}. */
    public static void drawCharacter(Canvas c, Paint p, float cx, float cy,
                                     float size, int variant) {
        p.setAlpha(255);
        p.setShader(null);
        float u = size / 100f;
        // ground shadow
        p.setStyle(Paint.Style.FILL);
        p.setShader(null);
        p.setColor(Color.argb(90, 10, 5, 30));
        c.drawOval(new RectF(cx - 30 * u, cy + 42 * u, cx + 30 * u, cy + 52 * u), p);

        if (variant == 2) { drawRobot(c, p, cx, cy, u); return; }

        boolean girl = variant == 1;
        int skinLight = Color.parseColor("#FFF0DB");
        int skinMid = Color.parseColor("#FFCE9E");
        int skinDark = Color.parseColor("#E8A05C");
        int outfitLight = girl ? Color.parseColor("#FF8FA3") : Color.parseColor("#4DD0C4");
        int outfitMid = girl ? Color.parseColor("#EC407A") : Color.parseColor("#00897B");
        int outfitDark = girl ? Color.parseColor("#AD1457") : Color.parseColor("#004D40");

        // legs + shoes
        p.setStyle(Paint.Style.FILL);
        p.setColor(Color.parseColor("#2B2D5C"));
        c.drawRoundRect(new RectF(cx - 17 * u, cy + 24 * u, cx - 3 * u, cy + 44 * u),
                6 * u, 6 * u, p);
        c.drawRoundRect(new RectF(cx + 3 * u, cy + 24 * u, cx + 17 * u, cy + 44 * u),
                6 * u, 6 * u, p);
        sphere(c, p, cx - 12 * u, cy + 46 * u, 8.5f * u,
                Color.WHITE, Color.parseColor("#FFC24B"), Color.parseColor("#E65100"));
        sphere(c, p, cx + 12 * u, cy + 46 * u, 8.5f * u,
                Color.WHITE, Color.parseColor("#FFC24B"), Color.parseColor("#E65100"));

        // body (hoodie) with vertical shading
        p.setAlpha(255);
        p.setShader(new LinearGradient(cx - 24 * u, cy, cx + 24 * u, cy,
                new int[]{outfitLight, outfitMid, outfitDark}, null, Shader.TileMode.CLAMP));
        c.drawRoundRect(new RectF(cx - 24 * u, cy - 2 * u, cx + 24 * u, cy + 30 * u),
                15 * u, 15 * u, p);
        p.setShader(null);
        // pocket + zipper
        p.setColor(Color.argb(70, 0, 0, 0));
        c.drawRoundRect(new RectF(cx - 12 * u, cy + 16 * u, cx + 12 * u, cy + 27 * u),
                5 * u, 5 * u, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.4f * u);
        p.setColor(Color.argb(150, 255, 255, 255));
        c.drawLine(cx, cy + 2 * u, cx, cy + 16 * u, p);
        p.setStyle(Paint.Style.FILL);

        // left arm down, right arm raised holding a striker
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(11 * u);
        p.setColor(outfitMid);
        c.drawLine(cx - 21 * u, cy + 4 * u, cx - 31 * u, cy + 22 * u, p);
        c.drawLine(cx + 21 * u, cy + 4 * u, cx + 34 * u, cy - 10 * u, p);
        p.setStyle(Paint.Style.FILL);
        sphere(c, p, cx - 32 * u, cy + 25 * u, 6.5f * u, skinLight, skinMid, skinDark);
        // striker disc in raised hand
        float hx = cx + 37 * u, hy = cy - 15 * u;
        p.setColor(Color.argb(80, 0, 0, 0));
        c.drawCircle(hx + 2 * u, hy + 3 * u, 13 * u, p);
        sphere(c, p, hx, hy, 13 * u, Color.parseColor("#B3E5FC"),
                Color.parseColor("#2196F3"), Color.parseColor("#0D47A1"));
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.6f * u);
        p.setColor(Color.WHITE);
        c.drawCircle(hx, hy, 8.5f * u, p);
        c.drawCircle(hx, hy, 4.2f * u, p);
        p.setStyle(Paint.Style.FILL);
        sphere(c, p, cx + 34 * u, cy - 9 * u, 6 * u, skinLight, skinMid, skinDark);

        drawHead(c, p, cx, cy - 26 * u, 27 * u, variant);
    }

    private static void drawRobot(Canvas c, Paint p, float cx, float cy, float u) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(Color.parseColor("#37474F"));
        c.drawRoundRect(new RectF(cx - 16 * u, cy + 24 * u, cx - 3 * u, cy + 44 * u), 6 * u, 6 * u, p);
        c.drawRoundRect(new RectF(cx + 3 * u, cy + 24 * u, cx + 16 * u, cy + 44 * u), 6 * u, 6 * u, p);
        p.setAlpha(255);
        p.setShader(new LinearGradient(cx - 24 * u, cy, cx + 24 * u, cy,
                new int[]{Color.parseColor("#B0BEC5"), Color.parseColor("#607D8B"),
                        Color.parseColor("#37474F")}, null, Shader.TileMode.CLAMP));
        c.drawRoundRect(new RectF(cx - 24 * u, cy - 2 * u, cx + 24 * u, cy + 30 * u),
                14 * u, 14 * u, p);
        p.setShader(null);
        sphere(c, p, cx, cy + 13 * u, 8 * u, Color.parseColor("#B2FF59"),
                Color.parseColor("#00C853"), Color.parseColor("#1B5E20"));
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(10 * u);
        p.setColor(Color.parseColor("#546E7A"));
        c.drawLine(cx - 21 * u, cy + 4 * u, cx - 32 * u, cy + 20 * u, p);
        c.drawLine(cx + 21 * u, cy + 4 * u, cx + 33 * u, cy - 8 * u, p);
        p.setStyle(Paint.Style.FILL);
        drawHead(c, p, cx, cy - 26 * u, 27 * u, 2);
    }

    /** Head only (for score-card avatars), radius r centred at (cx, cy). */
    public static void drawHead(Canvas c, Paint p, float cx, float cy, float r, int variant) {
        p.setAlpha(255);
        p.setShader(null);
        float u = r / 27f;
        if (variant == 2) {
            // antenna
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(3.4f * u);
            p.setColor(Color.parseColor("#90A4AE"));
            c.drawLine(cx, cy - r, cx, cy - r - 11 * u, p);
            p.setStyle(Paint.Style.FILL);
            sphere(c, p, cx, cy - r - 14 * u, 5.5f * u, Color.parseColor("#FFCDD2"),
                    Color.parseColor("#E53935"), Color.parseColor("#7F1010"));
            // ears
            p.setColor(Color.parseColor("#546E7A"));
            c.drawRoundRect(new RectF(cx - r - 6 * u, cy - 8 * u, cx - r + 2 * u, cy + 8 * u), 4 * u, 4 * u, p);
            c.drawRoundRect(new RectF(cx + r - 2 * u, cy - 8 * u, cx + r + 6 * u, cy + 8 * u), 4 * u, 4 * u, p);
            // metal head
            p.setAlpha(255);
        p.setShader(new LinearGradient(cx - r, cy - r, cx + r, cy + r,
                    new int[]{Color.parseColor("#ECEFF1"), Color.parseColor("#90A4AE"),
                            Color.parseColor("#546E7A")}, null, Shader.TileMode.CLAMP));
            c.drawRoundRect(new RectF(cx - r, cy - r, cx + r, cy + r), 16 * u, 16 * u, p);
            p.setShader(null);
            // visor + glowing eyes
            p.setColor(Color.parseColor("#10222E"));
            c.drawRoundRect(new RectF(cx - r * 0.78f, cy - r * 0.42f, cx + r * 0.78f, cy + r * 0.28f),
                    12 * u, 12 * u, p);
            sphere(c, p, cx - 11 * u, cy - 2 * u, 5.5f * u, Color.WHITE,
                    Color.parseColor("#69F0AE"), Color.parseColor("#00B248"));
            sphere(c, p, cx + 11 * u, cy - 2 * u, 5.5f * u, Color.WHITE,
                    Color.parseColor("#69F0AE"), Color.parseColor("#00B248"));
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(3 * u);
            p.setColor(Color.parseColor("#37474F"));
            c.drawArc(new RectF(cx - 10 * u, cy + 8 * u, cx + 10 * u, cy + 22 * u),
                    15, 150, false, p);
            p.setStyle(Paint.Style.FILL);
            return;
        }

        boolean girl = variant == 1;
        int skinLight = Color.parseColor("#FFF0DB");
        int skinMid = Color.parseColor("#FFCE9E");
        int skinDark = Color.parseColor("#E8A05C");
        int hair = girl ? Color.parseColor("#4A2410") : Color.parseColor("#241610");

        if (girl) {
            // ponytail behind head
            p.setStyle(Paint.Style.FILL);
            p.setColor(hair);
            Path tail = new Path();
            tail.moveTo(cx + r * 0.72f, cy - r * 0.55f);
            tail.quadTo(cx + r * 1.45f, cy + r * 0.1f, cx + r * 1.05f, cy + r * 1.15f);
            tail.quadTo(cx + r * 0.72f, cy + r * 0.55f, cx + r * 0.62f, cy - r * 0.1f);
            tail.close();
            c.drawPath(tail, p);
        }
        // ears
        sphere(c, p, cx - r * 0.96f, cy + 2 * u, 7 * u, skinLight, skinMid, skinDark);
        sphere(c, p, cx + r * 0.96f, cy + 2 * u, 7 * u, skinLight, skinMid, skinDark);
        // face sphere
        sphere(c, p, cx, cy, r, skinLight, skinMid, skinDark);
        // hair cap
        p.setStyle(Paint.Style.FILL);
        p.setAlpha(255);
        p.setShader(new LinearGradient(cx, cy - r, cx, cy,
                new int[]{girl ? Color.parseColor("#7A3B16") : Color.parseColor("#4A2C17"),
                        hair}, null, Shader.TileMode.CLAMP));
        Path hairPath = new Path();
        hairPath.addArc(new RectF(cx - r, cy - r, cx + r, cy + r), 180, 180);
        hairPath.quadTo(cx + r * 0.55f, cy - r * 0.28f, cx + r * 0.18f, cy - r * 0.42f);
        hairPath.quadTo(cx - r * 0.25f, cy - r * 0.18f, cx - r * 0.62f, cy - r * 0.40f);
        hairPath.quadTo(cx - r * 0.9f, cy - r * 0.25f, cx - r, cy);
        hairPath.close();
        c.drawPath(hairPath, p);
        p.setShader(null);

        if (!girl) {
            // amber cap worn backwards: dome + brim at back
            p.setColor(Color.parseColor("#F59E0B"));
            c.drawOval(new RectF(cx - r * 1.28f, cy - r * 0.62f, cx - r * 0.35f, cy - r * 0.30f), p);
            p.setAlpha(255);
        p.setShader(new LinearGradient(cx, cy - r * 1.15f, cx, cy - r * 0.3f,
                    new int[]{Color.parseColor("#FFD54F"), Color.parseColor("#F59E0B"),
                            Color.parseColor("#D97706")}, null, Shader.TileMode.CLAMP));
            Path cap = new Path();
            cap.addArc(new RectF(cx - r * 0.92f, cy - r * 1.18f, cx + r * 0.92f, cy - r * 0.05f),
                    180, 180);
            cap.close();
            c.drawPath(cap, p);
            p.setShader(null);
            sphere(c, p, cx, cy - r * 1.14f, 4.5f * u, Color.WHITE,
                    Color.parseColor("#FFC24B"), Color.parseColor("#E65100"));
        } else {
            // pink bow
            sphere(c, p, cx + r * 0.52f, cy - r * 0.82f, 8 * u,
                    Color.parseColor("#FFCDD2"), Color.parseColor("#EC407A"),
                    Color.parseColor("#AD1457"));
            sphere(c, p, cx + r * 0.86f, cy - r * 0.98f, 7 * u,
                    Color.parseColor("#FFCDD2"), Color.parseColor("#EC407A"),
                    Color.parseColor("#AD1457"));
            sphere(c, p, cx + r * 0.69f, cy - r * 0.90f, 4.5f * u,
                    Color.WHITE, Color.parseColor("#FFD54F"), Color.parseColor("#F59E0B"));
        }

        // eyes with highlights
        float eyeY = cy + r * 0.08f;
        for (float ex : new float[]{cx - r * 0.36f, cx + r * 0.36f}) {
            p.setStyle(Paint.Style.FILL);
            p.setColor(Color.WHITE);
            c.drawOval(new RectF(ex - 6.4f * u, eyeY - 7.6f * u, ex + 6.4f * u, eyeY + 7.6f * u), p);
            sphere(c, p, ex, eyeY + 0.8f * u, 4.6f * u,
                    Color.parseColor("#6D4C41"), Color.parseColor("#2A1608"), Color.BLACK);
            p.setColor(Color.WHITE);
            c.drawCircle(ex - 1.8f * u, eyeY - 2.2f * u, 1.7f * u, p);
            // brow
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2.8f * u);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setColor(hair);
            c.drawArc(new RectF(ex - 7 * u, eyeY - 15 * u, ex + 7 * u, eyeY - 4 * u),
                    200, 140, false, p);
            p.setStyle(Paint.Style.FILL);
        }
        // nose + smile + cheeks
        p.setColor(Color.argb(120, 190, 110, 60));
        c.drawCircle(cx, cy + r * 0.34f, 2.6f * u, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(3.2f * u);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(Color.parseColor("#8D3B1F"));
        c.drawArc(new RectF(cx - 10 * u, cy + r * 0.30f, cx + 10 * u, cy + r * 0.72f),
                18, 144, false, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(Color.argb(85, 244, 114, 182));
        c.drawOval(new RectF(cx - r * 0.82f, cy + r * 0.30f, cx - r * 0.48f, cy + r * 0.52f), p);
        c.drawOval(new RectF(cx + r * 0.48f, cy + r * 0.30f, cx + r * 0.82f, cy + r * 0.52f), p);
    }
}
