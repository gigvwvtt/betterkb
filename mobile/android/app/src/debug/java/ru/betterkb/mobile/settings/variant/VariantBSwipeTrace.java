package ru.betterkb.mobile.settings.variant;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

import ru.betterkb.mobile.R;

/** Decorative coral swipe corridor glyph for the tuning example. */
public final class VariantBSwipeTrace extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final float density;

    public VariantBSwipeTrace(Context context, int color) {
        super(context);
        density = context.getResources().getDisplayMetrics().density;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(3f * density);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setColor(color);
        setContentDescription(context.getString(R.string.variant_b_example_swipe_title));
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return;
        path.reset();
        path.moveTo(w * 0.12f, h * 0.66f);
        path.cubicTo(w * 0.28f, h * 0.16f, w * 0.42f, h * 0.88f, w * 0.58f, h * 0.46f);
        path.cubicTo(w * 0.70f, h * 0.16f, w * 0.82f, h * 0.66f, w * 0.88f, h * 0.34f);
        canvas.drawPath(path, paint);
        paint.setStyle(Paint.Style.FILL);
        canvas.drawCircle(w * 0.88f, h * 0.34f, 4f * density, paint);
        paint.setStyle(Paint.Style.STROKE);
    }
}
