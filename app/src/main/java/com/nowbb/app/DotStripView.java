package com.nowbb.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;

public class DotStripView extends View {

    // 0 = empty, 1 = logged (espresso), 2 = sleep (warm taupe), 3 = now (terracotta)
    private final int[] states = new int[24];
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public DotStripView(Context context) {
        super(context);
        init();
    }

    public DotStripView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public DotStripView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        fillPaint.setStyle(Paint.Style.FILL);
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeWidth(dp(1.2f));
        strokePaint.setColor(0xFFCFC4B4);
    }

    public void setStates(int[] hourStates) {
        if (hourStates == null) return;
        for (int i = 0; i < 24 && i < hourStates.length; i++) {
            states[i] = hourStates[i];
        }
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int w = MeasureSpec.getSize(widthMeasureSpec);
        int h = Math.round(dp(18));
        setMeasuredDimension(w, h);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float rBase = dp(4.2f);
        float rNow = dp(5.4f);
        float pad = rNow + dp(1);
        float span = Math.max(1f, w - pad * 2f);
        float cy = h / 2f;

        for (int i = 0; i < 24; i++) {
            float cx = pad + (i / 23f) * span;
            int st = states[i];
            if (st == 3) {
                fillPaint.setColor(0xFFB84A2E);
                canvas.drawCircle(cx, cy, rNow, fillPaint);
            } else if (st == 1) {
                fillPaint.setColor(0xFF2C2520);
                canvas.drawCircle(cx, cy, rBase, fillPaint);
            } else if (st == 2) {
                fillPaint.setColor(0xFFB8AB98);
                canvas.drawCircle(cx, cy, rBase, fillPaint);
            } else {
                canvas.drawCircle(cx, cy, rBase, strokePaint);
            }
        }
    }

    private float dp(float v) {
        return TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }
}
