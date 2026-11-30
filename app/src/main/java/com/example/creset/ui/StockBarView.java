package com.example.creset.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.example.creset.R;
import com.example.creset.model.StockRules;

public class StockBarView extends View {

    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tickPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private float fraction = 0f;

    public StockBarView(Context context) {
        this(context, null);
    }

    public StockBarView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        trackPaint.setColor(ContextCompat.getColor(context, R.color.creset_track));
        fillPaint.setColor(ContextCompat.getColor(context, R.color.creset_primary));
        tickPaint.setColor(ContextCompat.getColor(context, R.color.creset_text));
        tickPaint.setAlpha(90);
    }

    public void setStock(int onHand, int reorderPoint, int fillColor) {
        fraction = StockRules.barFraction(onHand, reorderPoint);
        fillPaint.setColor(fillColor);
        setContentDescription(onHand + " units, reorder point " + reorderPoint);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float density = getResources().getDisplayMetrics().density;
        float barHeight = 6 * density;
        float w = getWidth() - getPaddingLeft() - getPaddingRight();
        float left = getPaddingLeft();
        float top = (getHeight() - barHeight) / 2f;
        float radius = barHeight / 2f;

        rect.set(left, top, left + w, top + barHeight);
        canvas.drawRoundRect(rect, radius, radius, trackPaint);

        if (fraction > 0f) {
            float fillW = Math.max(barHeight, w * fraction);
            rect.set(left, top, left + fillW, top + barHeight);
            canvas.drawRoundRect(rect, radius, radius, fillPaint);
        }

        float tickX = left + w / StockRules.BAR_SCALE;
        float tickW = 2 * density;
        canvas.drawRect(tickX - tickW / 2f, 0, tickX + tickW / 2f, getHeight(), tickPaint);
    }
}
