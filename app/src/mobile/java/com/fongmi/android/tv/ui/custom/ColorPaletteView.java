package com.fongmi.android.tv.ui.custom;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.Nullable;

public class ColorPaletteView extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float[] hsv = new float[]{0f, 1f, 1f};
    private Runnable listener;

    public ColorPaletteView(Context context) {
        super(context);
    }

    public ColorPaletteView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
    }

    public void setColor(int color) {
        Color.colorToHSV(color, hsv);
        invalidate();
    }

    public void setValue(float value) {
        hsv[2] = Math.max(0f, Math.min(1f, value));
        invalidate();
        if (listener != null) listener.run();
    }

    public float getValue() {
        return hsv[2];
    }

    public int getColor() {
        return Color.HSVToColor(hsv);
    }

    public void setOnColorChangeListener(Runnable listener) {
        this.listener = listener;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int width = getWidth();
        int height = getHeight();
        if (width == 0 || height == 0) return;
        int[] hues = new int[7];
        for (int i = 0; i < hues.length; i++) hues[i] = Color.HSVToColor(new float[]{i * 60f, 1f, hsv[2]});
        paint.setShader(new LinearGradient(0, 0, width, 0, hues, null, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, width, height, paint);
        paint.setShader(new LinearGradient(0, 0, 0, height, Color.TRANSPARENT, Color.HSVToColor(new float[]{0f, 0f, hsv[2]}), Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, width, height, paint);
        paint.setShader(null);
        float x = hsv[0] / 360f * width;
        float y = (1f - hsv[1]) * height;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(4f);
        paint.setColor(Color.WHITE);
        canvas.drawCircle(x, y, 14f, paint);
        paint.setColor(Color.BLACK);
        paint.setStrokeWidth(2f);
        canvas.drawCircle(x, y, 16f, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_DOWN || event.getAction() == MotionEvent.ACTION_MOVE) {
            hsv[0] = Math.max(0f, Math.min(1f, event.getX() / getWidth())) * 360f;
            hsv[1] = 1f - Math.max(0f, Math.min(1f, event.getY() / getHeight()));
            invalidate();
            if (listener != null) listener.run();
            return true;
        }
        return super.onTouchEvent(event);
    }
}
