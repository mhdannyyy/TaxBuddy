package com.example.taxbuddy;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.widget.FrameLayout;

import androidx.core.content.ContextCompat;

/** The entire credential form is one coin face. Its rim turns with the fields. */
public final class SenCoinView extends FrameLayout {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int rim, glint, lettering;
    private final float density;
    private boolean reverse;

    public SenCoinView(Context context, AttributeSet attrs) {
        super(context, attrs);
        density = getResources().getDisplayMetrics().density;
        rim = ContextCompat.getColor(context, R.color.coin_rim);
        glint = ContextCompat.getColor(context, R.color.coin_glint);
        lettering = ContextCompat.getColor(context, R.color.account_muted);
        paint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        paint.setTextAlign(Paint.Align.CENTER);
        setWillNotDraw(false);
        setClipToOutline(true);
    }

    void setReverse(boolean reverse) {
        this.reverse = reverse;
        invalidate();
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int diameter = Math.min(MeasureSpec.getSize(widthSpec), Math.round(420 * density));
        // Leave a quiet band around the fields for the raised edge and denomination.
        int side = Math.round(diameter * 0.16f);
        int top = Math.round(diameter * 0.10f);
        int bottom = Math.round(diameter * 0.07f);
        if (getPaddingLeft() != side || getPaddingTop() != top || getPaddingBottom() != bottom)
            setPadding(side, top, side, bottom);
        int exact = MeasureSpec.makeMeasureSpec(diameter, MeasureSpec.EXACTLY);
        super.onMeasure(exact, exact);
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float mid = getWidth() / 2f;
        float radius = mid - 2 * density;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2 * density);
        paint.setColor(glint);
        canvas.drawCircle(mid, mid, radius, paint);
        paint.setStrokeWidth(density);
        paint.setColor(rim);
        canvas.drawCircle(mid, mid, radius - 2 * density, paint);
        canvas.drawCircle(mid, mid, radius - 8 * density, paint);
        canvas.save();
        for (int i = 0; i < 120; i++) {
            canvas.drawLine(mid, mid - radius + 4 * density, mid, mid - radius + 6 * density, paint);
            canvas.rotate(3, mid, mid);
        }
        canvas.restore();
        paint.setColor(lettering);
        paint.setStyle(Paint.Style.FILL);
        paint.setTextSize(11 * density);
        canvas.drawText(reverse ? "20 SEN" : "50 SEN", mid, getHeight() * 0.089f, paint);
    }
}
