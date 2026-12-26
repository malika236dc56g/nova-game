package com.ahmad.carrom;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.MotionEvent;
import android.view.View;

/** Cross & Dot board: glossy purple card, amber crosses, teal dots. */
public class TicTacToeView extends View {
    public interface Listener {
        void onCell(int cell);
    }

    public TicTacToe game;
    public Listener listener;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public TicTacToeView(Context context) {
        super(context);
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec);
        setMeasuredDimension(w, w);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth(), h = getHeight();
        float pad = w * 0.035f;
        float board = w - pad * 2;
        float cell = board / 3f;

        // board card
        paint.setAlpha(255);
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new LinearGradient(0, 0, w, h,
                Color.parseColor("#4C2A9E"), Color.parseColor("#24104F"),
                Shader.TileMode.CLAMP));
        canvas.drawRoundRect(new RectF(pad, pad, w - pad, h - pad), w * 0.06f, w * 0.06f, paint);
        paint.setShader(null);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(w * 0.006f);
        paint.setColor(Color.argb(90, 255, 255, 255));
        canvas.drawRoundRect(new RectF(pad, pad, w - pad, h - pad), w * 0.06f, w * 0.06f, paint);

        // grid
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeWidth(w * 0.012f);
        paint.setColor(Color.argb(120, 196, 181, 253));
        for (int i = 1; i <= 2; i++) {
            float p = pad + cell * i;
            canvas.drawLine(p, pad + cell * 0.18f, p, h - pad - cell * 0.18f, paint);
            canvas.drawLine(pad + cell * 0.18f, p, w - pad - cell * 0.18f, p, paint);
        }

        if (game == null) return;

        // winning cells glow
        if (game.winLine != null) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.argb(70, 255, 194, 75));
            for (int idx : game.winLine) {
                float cx = pad + cell * (idx % 3) + cell / 2f;
                float cy = pad + cell * (idx / 3) + cell / 2f;
                canvas.drawCircle(cx, cy, cell * 0.44f, paint);
            }
        }

        for (int i = 0; i < 9; i++) {
            float cx = pad + cell * (i % 3) + cell / 2f;
            float cy = pad + cell * (i / 3) + cell / 2f;
            if (game.board[i] == TicTacToe.CROSS) drawCross(canvas, cx, cy, cell * 0.27f);
            else if (game.board[i] == TicTacToe.DOT) drawDot(canvas, cx, cy, cell * 0.27f);
        }

        // strike-through line
        if (game.winLine != null) {
            int a = game.winLine[0], b = game.winLine[2];
            float ax = pad + cell * (a % 3) + cell / 2f;
            float ay = pad + cell * (a / 3) + cell / 2f;
            float bx = pad + cell * (b % 3) + cell / 2f;
            float by = pad + cell * (b / 3) + cell / 2f;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeWidth(w * 0.016f);
            paint.setColor(Color.parseColor("#FFC24B"));
            canvas.drawLine(ax, ay, bx, by, paint);
        }
    }

    private void drawCross(Canvas canvas, float cx, float cy, float r) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeWidth(r * 0.42f);
        paint.setColor(Color.argb(90, 0, 0, 0));
        canvas.drawLine(cx - r, cy - r + r * 0.12f, cx + r, cy + r + r * 0.12f, paint);
        canvas.drawLine(cx + r, cy - r + r * 0.12f, cx - r, cy + r + r * 0.12f, paint);
        paint.setAlpha(255);
        paint.setShader(new LinearGradient(cx - r, cy - r, cx + r, cy + r,
                Color.parseColor("#FFD97A"), Color.parseColor("#F59E0B"),
                Shader.TileMode.CLAMP));
        canvas.drawLine(cx - r, cy - r, cx + r, cy + r, paint);
        canvas.drawLine(cx + r, cy - r, cx - r, cy + r, paint);
        paint.setShader(null);
    }

    private void drawDot(Canvas canvas, float cx, float cy, float r) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.argb(90, 0, 0, 0));
        canvas.drawCircle(cx, cy + r * 0.14f, r, paint);
        paint.setAlpha(255);
        paint.setShader(new android.graphics.RadialGradient(
                cx - r * 0.35f, cy - r * 0.35f, r * 1.5f,
                new int[]{Color.parseColor("#99F6E4"), Color.parseColor("#2DD4BF"),
                        Color.parseColor("#0F766E")},
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, r, paint);
        paint.setShader(null);
        paint.setColor(Color.argb(200, 255, 255, 255));
        canvas.drawCircle(cx - r * 0.34f, cy - r * 0.38f, r * 0.22f, paint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        if (ev.getAction() == MotionEvent.ACTION_DOWN && listener != null) {
            float w = getWidth(), pad = w * 0.035f, cell = (w - pad * 2) / 3f;
            int col = (int) ((ev.getX() - pad) / cell);
            int row = (int) ((ev.getY() - pad) / cell);
            if (col >= 0 && col <= 2 && row >= 0 && row <= 2) {
                listener.onCell(row * 3 + col);
            }
            return true;
        }
        return super.onTouchEvent(ev);
    }
}
