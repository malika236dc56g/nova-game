package com.ahmad.carrom;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.MotionEvent;
import android.view.View;

import java.util.Random;

public class GameView extends View {
    public interface Listener {
        boolean canShoot();
        void onStrikerMoved(double logicalX);
        void onAim(double logicalX, double angle, double power, boolean active);
        void onShoot(double logicalX, double angle, double power);
    }

    public Engine engine;
    public Listener listener;
    public boolean flip = false;

    public boolean remoteAimActive = false;
    public double remoteAimX, remoteAimAngle, remoteAimPower;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float scale;
    private float offsetX, offsetY;

    private boolean movingStriker = false;
    private boolean aiming = false;
    private double aimStartLX, aimStartLY;
    private double aimAngle = -Math.PI / 2;
    private double aimPower = 0;
    private double strikerX = 500;

    // deterministic wood grain
    private final float[][] grain = new float[46][4];

    public GameView(Context ctx) {
        super(ctx);
        Random r = new Random(7);
        for (int i = 0; i < grain.length; i++) {
            grain[i][0] = 90 + r.nextFloat() * 820;          // y
            grain[i][1] = 90 + r.nextFloat() * 300;          // x start
            grain[i][2] = 260 + r.nextFloat() * 560;         // length
            grain[i][3] = 8 + r.nextFloat() * 26;            // alpha
        }
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        int w = MeasureSpec.getSize(wSpec);
        int h = MeasureSpec.getSize(hSpec);
        int size = Math.min(w, h);
        setMeasuredDimension(size, size);
    }

    private void computeTransform() {
        scale = Math.min(getWidth(), getHeight()) / 1000f;
        offsetX = (getWidth() - 1000 * scale) / 2f;
        offsetY = (getHeight() - 1000 * scale) / 2f;
    }

    private float sx(double logicalX) {
        double x = flip ? 1000 - logicalX : logicalX;
        return offsetX + (float) x * scale;
    }

    private float sy(double logicalY) {
        double y = flip ? 1000 - logicalY : logicalY;
        return offsetY + (float) y * scale;
    }

    private double lx(float screenX) {
        double x = (screenX - offsetX) / scale;
        return flip ? 1000 - x : x;
    }

    private double ly(float screenY) {
        double y = (screenY - offsetY) / scale;
        return flip ? 1000 - y : y;
    }

    public void syncStrikerFromEngine() {
        if (engine != null) strikerX = engine.striker.x;
    }

    public double getStrikerX() { return strikerX; }

    public void setStrikerX(double logicalX) {
        strikerX = Math.max(Engine.BASE_X_MIN, Math.min(Engine.BASE_X_MAX, logicalX));
        invalidate();
    }

    private RectF rect(double x1, double y1, double x2, double y2) {
        float l = Math.min(sx(x1), sx(x2)), r = Math.max(sx(x1), sx(x2));
        float t = Math.min(sy(y1), sy(y2)), b = Math.max(sy(y1), sy(y2));
        return new RectF(l, t, r, b);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (engine == null) return;
        computeTransform();
        paint.setShader(null);
        paint.setAlpha(255);

        // ---- Outer wooden frame (rounded, gradient, bevel) ----
        RectF frame = rect(6, 6, 994, 994);
        paint.setStyle(Paint.Style.FILL);
        paint.setAlpha(255);
        paint.setShader(new LinearGradient(frame.left, frame.top, frame.right, frame.bottom,
                new int[]{Color.parseColor("#A0663A"), Color.parseColor("#7A4A26"),
                        Color.parseColor("#5A3418")}, null, Shader.TileMode.CLAMP));
        canvas.drawRoundRect(frame, 56 * scale, 56 * scale, paint);
        paint.setShader(null);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(3 * scale);
        paint.setColor(Color.argb(90, 255, 220, 170));
        canvas.drawRoundRect(rect(12, 12, 988, 988), 52 * scale, 52 * scale, paint);

        // ---- Playing surface: light polished wood ----
        RectF surface = rect(52, 52, 948, 948);
        paint.setStyle(Paint.Style.FILL);
        paint.setAlpha(255);
        paint.setShader(new LinearGradient(surface.left, surface.top, surface.left, surface.bottom,
                new int[]{Color.parseColor("#FBECC4"), Color.parseColor("#F6D99B"),
                        Color.parseColor("#EFC987")}, null, Shader.TileMode.CLAMP));
        canvas.drawRoundRect(surface, 26 * scale, 26 * scale, paint);
        paint.setShader(null);

        // wood grain
        paint.setStyle(Paint.Style.STROKE);
        for (float[] g : grain) {
            paint.setColor(Color.argb((int) g[3], 146, 96, 44));
            paint.setStrokeWidth(2.2f * scale);
            float y = sy(g[0]);
            canvas.drawLine(sx(g[1]), y, sx(Math.min(930, g[1] + g[2])), y + 3 * scale, paint);
        }

        // inner border
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(3.5f * scale);
        paint.setColor(Color.parseColor("#8A5A30"));
        canvas.drawRect(rect(72, 72, 928, 928), paint);

        // centre circles
        paint.setStrokeWidth(3.5f * scale);
        paint.setColor(Color.parseColor("#9C4A2F"));
        canvas.drawCircle(sx(500), sy(500), 152 * scale, paint);
        canvas.drawCircle(sx(500), sy(500), 48 * scale, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.parseColor("#C62828"));
        canvas.drawCircle(sx(500), sy(500), 11 * scale, paint);

        // diagonal guide lines
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(Color.argb(150, 173, 20, 87));
        paint.setStrokeWidth(4 * scale);
        double[][] diag = {{275, 275, 150, 150}, {725, 275, 850, 150},
                {275, 725, 150, 850}, {725, 725, 850, 850}};
        for (double[] d : diag) canvas.drawLine(sx(d[0]), sy(d[1]), sx(d[2]), sy(d[3]), paint);

        // baselines (all four sides, double line + red end discs)
        drawBaseline(canvas, Engine.BASE_Y1, true);
        drawBaseline(canvas, Engine.BASE_Y2, true);
        drawBaseline(canvas, 185, false);
        drawBaseline(canvas, 815, false);

        // pockets: deep hole with gold rim
        double[][] pockets = {{78, 78}, {922, 78}, {78, 922}, {922, 922}};
        for (double[] p : pockets) {
            float cx = sx(p[0]), cy = sy(p[1]);
            paint.setStyle(Paint.Style.FILL);
            paint.setAlpha(255);
            paint.setShader(new RadialGradient(cx - 14 * scale, cy - 14 * scale, 58 * scale,
                    new int[]{Color.parseColor("#3A2A20"), Color.parseColor("#120B06"),
                            Color.BLACK}, null, Shader.TileMode.CLAMP));
            canvas.drawCircle(cx, cy, 52 * scale, paint);
            paint.setShader(null);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(4.5f * scale);
            paint.setColor(Color.parseColor("#E8A93D"));
            canvas.drawCircle(cx, cy, 52 * scale, paint);
            paint.setStrokeWidth(2 * scale);
            paint.setColor(Color.argb(120, 0, 0, 0));
            canvas.drawCircle(cx, cy, 44 * scale, paint);
        }

        // aim guide
        if (engine.phase == Engine.PHASE_AIM) {
            if (aiming && aimPower > 0.03) {
                drawAim(canvas, strikerX, engine.baseY(engine.turn), aimAngle, aimPower);
            } else if (remoteAimActive) {
                drawAim(canvas, remoteAimX, engine.baseY(engine.turn),
                        remoteAimAngle, remoteAimPower);
            }
        }

        // coins
        for (Engine.Coin c : engine.coins) {
            if (c.active) drawCoin(canvas, c.x, c.y, Engine.COIN_R, c.type);
        }

        // striker: glossy blue disc
        if (engine.striker.active) {
            double drawX = (engine.phase == Engine.PHASE_AIM) ? strikerX : engine.striker.x;
            double drawY = (engine.phase == Engine.PHASE_AIM)
                    ? engine.baseY(engine.turn) : engine.striker.y;
            drawDisc(canvas, drawX, drawY, Engine.STRIKER_R,
                    Color.parseColor("#A5E3FF"), Color.parseColor("#0EA5E9"),
                    Color.parseColor("#075985"), Color.WHITE);
        }

        // power bar
        if (aiming) {
            float bw = getWidth() * 0.72f;
            float bx = (getWidth() - bw) / 2f;
            float by = getHeight() - 34 * scale;
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(null);
            paint.setColor(Color.argb(170, 20, 10, 40));
            canvas.drawRoundRect(new RectF(bx, by, bx + bw, by + 16 * scale),
                    8 * scale, 8 * scale, paint);
            int col = aimPower < 0.5 ? Color.parseColor("#43A047")
                    : aimPower < 0.8 ? Color.parseColor("#FB8C00") : Color.parseColor("#E53935");
            paint.setColor(col);
            canvas.drawRoundRect(new RectF(bx, by, bx + bw * (float) aimPower, by + 16 * scale),
                    8 * scale, 8 * scale, paint);
        }
    }

    private void drawBaseline(Canvas canvas, double pos, boolean horizontal) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(3.5f * scale);
        paint.setColor(Color.parseColor("#7A4A26"));
        if (horizontal) {
            canvas.drawLine(sx(Engine.BASE_X_MIN), sy(pos - 26), sx(Engine.BASE_X_MAX), sy(pos - 26), paint);
            canvas.drawLine(sx(Engine.BASE_X_MIN), sy(pos + 26), sx(Engine.BASE_X_MAX), sy(pos + 26), paint);
            drawBaseRing(canvas, Engine.BASE_X_MIN, pos);
            drawBaseRing(canvas, Engine.BASE_X_MAX, pos);
        } else {
            canvas.drawLine(sx(pos - 26), sy(Engine.BASE_X_MIN), sx(pos - 26), sy(Engine.BASE_X_MAX), paint);
            canvas.drawLine(sx(pos + 26), sy(Engine.BASE_X_MIN), sx(pos + 26), sy(Engine.BASE_X_MAX), paint);
            drawBaseRing(canvas, pos, Engine.BASE_X_MIN);
            drawBaseRing(canvas, pos, Engine.BASE_X_MAX);
        }
    }

    private void drawBaseRing(Canvas canvas, double x, double y) {
        paint.setShader(null);
        paint.setAlpha(255);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.parseColor("#F6D99B"));
        canvas.drawCircle(sx(x), sy(y), 30 * scale, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(6 * scale);
        paint.setColor(Color.parseColor("#C62828"));
        canvas.drawCircle(sx(x), sy(y), 27 * scale, paint);
        paint.setStrokeWidth(3.5f * scale);
        canvas.drawCircle(sx(x), sy(y), 14 * scale, paint);
        paint.setStyle(Paint.Style.FILL);
        canvas.drawCircle(sx(x), sy(y), 5 * scale, paint);
    }

    /** Realistic glossy disc: shadow, radial body, engraved rings, highlight. */
    private void drawDisc(Canvas canvas, double x, double y, double r,
                          int light, int mid, int dark, int ring) {
        float cx = sx(x), cy = sy(y), rad = (float) r * scale;
        paint.setShader(null);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.argb(80, 60, 30, 5));
        canvas.drawCircle(cx + 3 * scale, cy + 5 * scale, rad, paint);
        paint.setAlpha(255);
        paint.setShader(new RadialGradient(cx - rad * 0.38f, cy - rad * 0.42f, rad * 1.55f,
                new int[]{light, mid, dark}, new float[]{0f, 0.55f, 1f},
                Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, rad, paint);
        paint.setShader(null);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(3.2f * scale);
        paint.setColor(ring);
        canvas.drawCircle(cx, cy, rad * 0.72f, paint);
        paint.setStrokeWidth(2.4f * scale);
        canvas.drawCircle(cx, cy, rad * 0.42f, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.argb(110, 255, 255, 255));
        canvas.drawCircle(cx - rad * 0.36f, cy - rad * 0.42f, rad * 0.20f, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2.6f * scale);
        paint.setColor(Color.argb(140, 40, 20, 5));
        canvas.drawCircle(cx, cy, rad - 1.3f * scale, paint);
    }

    private void drawCoin(Canvas canvas, double x, double y, double r, int type) {
        if (type == Engine.WHITE) {
            drawDisc(canvas, x, y, r, Color.parseColor("#FFFFFF"),
                    Color.parseColor("#FFF3D6"), Color.parseColor("#E3C188"),
                    Color.parseColor("#A97C3F"));
        } else if (type == Engine.BLACK) {
            drawDisc(canvas, x, y, r, Color.parseColor("#4A4A52"),
                    Color.parseColor("#17171C"), Color.parseColor("#000000"),
                    Color.parseColor("#D8B25C"));
        } else {
            drawDisc(canvas, x, y, r, Color.parseColor("#FF9EBB"),
                    Color.parseColor("#F43F5E"), Color.parseColor("#9F1239"),
                    Color.parseColor("#FFE082"));
        }
    }

    private void drawAim(Canvas canvas, double fromX, double fromY, double angle, double power) {
        double len = 150 + power * 430;
        paint.setShader(null);
        paint.setStyle(Paint.Style.FILL);
        int dots = 16;
        for (int i = 1; i <= dots; i++) {
            double t = (double) i / dots;
            double px = fromX + Math.cos(angle) * len * t;
            double py = fromY + Math.sin(angle) * len * t;
            float rad = (float) (9 - t * 3.5) * scale;
            paint.setColor(Color.argb(235, 21, 101, 192));
            canvas.drawCircle(sx(px), sy(py), Math.max(rad, 3.5f * scale), paint);
            paint.setColor(Color.argb(160, 255, 255, 255));
            canvas.drawCircle(sx(px) - rad * 0.3f, sy(py) - rad * 0.3f, rad * 0.35f, paint);
        }
        double ex = fromX + Math.cos(angle) * len;
        double ey = fromY + Math.sin(angle) * len;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(4 * scale);
        paint.setColor(Color.parseColor("#1565C0"));
        canvas.drawCircle(sx(ex), sy(ey), 17 * scale, paint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        if (engine == null || listener == null) return true;
        computeTransform();
        double touchLX = lx(ev.getX());
        double touchLY = ly(ev.getY());
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (!listener.canShoot()) return true;
                double baseY = engine.baseY(engine.turn);
                if (Math.hypot(touchLX - strikerX, touchLY - baseY) < 115) {
                    movingStriker = true;
                    aiming = false;
                } else {
                    aiming = true;
                    movingStriker = false;
                    aimStartLX = touchLX;
                    aimStartLY = touchLY;
                    aimPower = 0;
                }
                return true;
            case MotionEvent.ACTION_MOVE:
                if (movingStriker) {
                    strikerX = Math.max(Engine.BASE_X_MIN,
                            Math.min(Engine.BASE_X_MAX, touchLX));
                    listener.onStrikerMoved(strikerX);
                    invalidate();
                } else if (aiming) {
                    double pullX = touchLX - aimStartLX;
                    double pullY = touchLY - aimStartLY;
                    double pull = Math.hypot(pullX, pullY);
                    if (pull > 8) {
                        aimAngle = Math.atan2(-pullY, -pullX);
                        aimPower = Math.min(1, pull / 380);
                        listener.onAim(strikerX, aimAngle, aimPower, true);
                    }
                    invalidate();
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (aiming && aimPower > 0.06
                        && ev.getActionMasked() == MotionEvent.ACTION_UP) {
                    listener.onShoot(strikerX, aimAngle, aimPower);
                } else if (aiming) {
                    listener.onAim(strikerX, aimAngle, 0, false);
                }
                aiming = false;
                movingStriker = false;
                aimPower = 0;
                invalidate();
                return true;
        }
        return true;
    }
}
