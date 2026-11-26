package com.example.taxbuddy;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Simple animated donut chart (no external library needed). */
public class DonutChartView extends View {

    public static class Slice {
        public final String label;
        public final float value;
        public final int color;

        public Slice(String label, float value, int color) {
            this.label = label;
            this.value = value;
            this.color = color;
        }
    }

    private final List<Slice> slices = new ArrayList<>();
    private final Paint arcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint percentPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint centerTopPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint centerBottomPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF oval = new RectF();

    private float progress = 1f;
    private String centerTop = "";
    private String centerBottom = "";

    public DonutChartView(Context context) {
        super(context);
        init();
    }

    public DonutChartView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public DonutChartView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        arcPaint.setStyle(Paint.Style.STROKE);

        labelPaint.setColor(ContextCompat.getColor(getContext(), R.color.tb_text_primary));
        labelPaint.setTextSize(sp(11));
        labelPaint.setTextAlign(Paint.Align.CENTER);
        labelPaint.setFakeBoldText(true);

        percentPaint.setColor(ContextCompat.getColor(getContext(), R.color.tb_text_secondary));
        percentPaint.setTextSize(sp(11));
        percentPaint.setTextAlign(Paint.Align.CENTER);

        centerTopPaint.setColor(ContextCompat.getColor(getContext(), R.color.tb_text_secondary));
        centerTopPaint.setTextSize(sp(12));
        centerTopPaint.setTextAlign(Paint.Align.CENTER);

        centerBottomPaint.setColor(ContextCompat.getColor(getContext(), R.color.tb_text_primary));
        centerBottomPaint.setTextSize(sp(18));
        centerBottomPaint.setTextAlign(Paint.Align.CENTER);
        centerBottomPaint.setFakeBoldText(true);
    }

    public void setCenterText(String top, String bottom) {
        this.centerTop = top;
        this.centerBottom = bottom;
        invalidate();
    }

    public void setData(List<Slice> data, boolean animate) {
        slices.clear();
        slices.addAll(data);
        if (animate) {
            progress = 0f;
            ValueAnimator animator = ValueAnimator.ofFloat(0f, 1f);
            animator.setDuration(900);
            animator.addUpdateListener(a -> {
                progress = (float) a.getAnimatedValue();
                invalidate();
            });
            animator.start();
        } else {
            progress = 1f;
            invalidate();
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        float stroke = dp(34);
        float labelMargin = dp(56);
        float radius = Math.min(getWidth(), getHeight()) / 2f - labelMargin - stroke / 2f;
        if (radius <= 0) return;

        arcPaint.setStrokeWidth(stroke);
        oval.set(cx - radius, cy - radius, cx + radius, cy + radius);

        float total = 0f;
        for (Slice s : slices) total += s.value;

        // Empty state
        if (total <= 0f) {
            arcPaint.setColor(ContextCompat.getColor(getContext(), R.color.tb_card_stroke));
            canvas.drawArc(oval, 0, 360, false, arcPaint);
            canvas.drawText("No expenses yet", cx, cy + dp(4), centerTopPaint);
            return;
        }

        float gap = 2f;
        float start = -90f;       // where the arcs are drawn
        float labelStart = -90f;  // where labels are placed (full size, ignores animation)

        labelPaint.setAlpha((int) (255 * progress));
        percentPaint.setAlpha((int) (255 * progress));

        for (Slice s : slices) {
            float fullSweep = s.value / total * 360f;
            float sweep = fullSweep * progress;

            arcPaint.setColor(s.color);
            canvas.drawArc(oval, start, Math.max(sweep - gap, 0.1f), false, arcPaint);
            start += sweep;

            // Label outside the ring
            double mid = Math.toRadians(labelStart + fullSweep / 2f);
            float dist = radius + stroke / 2f + dp(26);
            float lx = cx + (float) Math.cos(mid) * dist;
            float ly = cy + (float) Math.sin(mid) * dist;
            float lineH = labelPaint.getTextSize() + dp(2);
            float top = ly - lineH / 2f;

            canvas.drawText(s.label, lx, top, labelPaint);
            canvas.drawText(String.format(Locale.US, "%.1f%%", s.value / total * 100f),
                    lx, top + lineH, percentPaint);

            labelStart += fullSweep;
        }

        // Center text
        if (!centerTop.isEmpty()) {
            canvas.drawText(centerTop, cx, cy - dp(4), centerTopPaint);
        }
        if (!centerBottom.isEmpty()) {
            canvas.drawText(centerBottom, cx, cy + dp(20), centerBottomPaint);
        }
    }

    private float dp(float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                getResources().getDisplayMetrics());
    }

    private float sp(float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v,
                getResources().getDisplayMetrics());
    }
}