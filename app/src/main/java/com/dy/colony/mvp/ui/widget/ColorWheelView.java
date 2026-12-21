package com.dy.colony.mvp.ui.widget;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.Nullable;

/**
 * 色盘取色：按下位置直接读位图像素 RGB（所见即所得），不再用 HSV 公式推颜色。
 */
public class ColorWheelView extends View {

    public interface OnColorChangedListener {
        void onColorChanged(int color, boolean fromUser);
    }

    private final Paint mWheelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mPointerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mPointerFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private Bitmap mWheelBitmap;
    private float mCenterX;
    private float mCenterY;
    private float mRadius;
    private float mPointerX;
    private float mPointerY;
    private int mColor = Color.RED;
    private OnColorChangedListener mListener;
    private boolean mTracking;

    public ColorWheelView(Context context) {
        super(context);
        init();
    }

    public ColorWheelView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public ColorWheelView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        mPointerPaint.setStyle(Paint.Style.STROKE);
        mPointerPaint.setStrokeWidth(dp(2));
        mPointerPaint.setColor(Color.WHITE);
        mPointerFillPaint.setStyle(Paint.Style.FILL);
    }

    public void setOnColorChangedListener(OnColorChangedListener listener) {
        mListener = listener;
    }

    /**
     * 外部 RGB 回写时：只更新指针大致位置与预览色，颜色以传入 RGB 为准。
     */
    public void setColor(int color, boolean notify) {
        mColor = color | 0xFF000000;
        updatePointerByRgb(mColor);
        invalidate();
        if (notify) {
            notifyColor(false);
        }
    }

    public int getColor() {
        return mColor;
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        mCenterX = w / 2f;
        mCenterY = h / 2f;
        mRadius = Math.min(w, h) / 2f - dp(8);
        mPointerX = mCenterX + mRadius;
        mPointerY = mCenterY;
        buildWheelBitmap();
        updatePointerByRgb(mColor);
    }

    /** 色盘仅作选色底图；取色一律读像素 RGB。 */
    private void buildWheelBitmap() {
        int size = Math.round(mRadius * 2);
        if (size <= 0) {
            return;
        }
        if (mWheelBitmap != null && !mWheelBitmap.isRecycled()) {
            mWheelBitmap.recycle();
        }
        mWheelBitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        int[] pixels = new int[size * size];
        float cx = size / 2f;
        float cy = size / 2f;
        // 用 RGB 扇区画盘：绕圈过渡 R→Y→G→C→B→M→R，半径越靠中心越白
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                float dx = x - cx;
                float dy = y - cy;
                float dist = (float) Math.hypot(dx, dy);
                if (dist > mRadius) {
                    pixels[y * size + x] = Color.TRANSPARENT;
                    continue;
                }
                float angle = (float) Math.toDegrees(Math.atan2(dy, dx));
                if (angle < 0f) {
                    angle += 360f;
                }
                int pure = angleToRgb(angle);
                float t = dist / mRadius; // 0=中心白, 1=边缘纯色
                int r = Math.round(255 + (Color.red(pure) - 255) * t);
                int g = Math.round(255 + (Color.green(pure) - 255) * t);
                int b = Math.round(255 + (Color.blue(pure) - 255) * t);
                pixels[y * size + x] = Color.rgb(clamp(r), clamp(g), clamp(b));
            }
        }
        mWheelBitmap.setPixels(pixels, 0, size, 0, 0, size, size);
    }

    /** 0~360° → 六段 RGB 纯色过渡（不用 HSV API）。 */
    private static int angleToRgb(float angle) {
        float a = angle % 360f;
        if (a < 0f) {
            a += 360f;
        }
        float seg = a / 60f;
        int i = (int) seg;
        float f = seg - i;
        int up = Math.round(255 * f);
        int down = 255 - up;
        switch (i) {
            case 0:
                return Color.rgb(255, up, 0);       // R -> Y
            case 1:
                return Color.rgb(down, 255, 0);     // Y -> G
            case 2:
                return Color.rgb(0, 255, up);       // G -> C
            case 3:
                return Color.rgb(0, down, 255);     // C -> B
            case 4:
                return Color.rgb(up, 0, 255);       // B -> M
            default:
                return Color.rgb(255, 0, down);     // M -> R
        }
    }

    private static int clamp(int v) {
        return Math.max(0, Math.min(255, v));
    }

    private void updatePointerByRgb(int color) {
        if (mRadius <= 0f) {
            return;
        }
        // 仅用于摆指针：按 RGB 最大通道估饱和，用色相角估方位
        int r = Color.red(color);
        int g = Color.green(color);
        int b = Color.blue(color);
        int max = Math.max(r, Math.max(g, b));
        int min = Math.min(r, Math.min(g, b));
        float sat = max == 0 ? 0f : (max - min) / (float) max;
        float angleDeg;
        if (max == min) {
            angleDeg = 0f;
        } else if (max == r) {
            angleDeg = 60f * ((g - b) / (float) (max - min));
        } else if (max == g) {
            angleDeg = 60f * (2f + (b - r) / (float) (max - min));
        } else {
            angleDeg = 60f * (4f + (r - g) / (float) (max - min));
        }
        if (angleDeg < 0f) {
            angleDeg += 360f;
        }
        float rad = (float) Math.toRadians(angleDeg);
        float dist = sat * mRadius;
        mPointerX = mCenterX + (float) Math.cos(rad) * dist;
        mPointerY = mCenterY + (float) Math.sin(rad) * dist;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (mWheelBitmap != null) {
            canvas.drawBitmap(mWheelBitmap, mCenterX - mRadius, mCenterY - mRadius, mWheelPaint);
        }
        mPointerFillPaint.setColor(mColor);
        canvas.drawCircle(mPointerX, mPointerY, dp(10), mPointerFillPaint);
        canvas.drawCircle(mPointerX, mPointerY, dp(10), mPointerPaint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        float x = event.getX() - mCenterX;
        float y = event.getY() - mCenterY;
        float dist = (float) Math.hypot(x, y);
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (dist > mRadius + dp(12)) {
                    return false;
                }
                mTracking = true;
                getParent().requestDisallowInterceptTouchEvent(true);
                pickRgbAt(x, y, dist);
                return true;
            case MotionEvent.ACTION_MOVE:
                if (mTracking) {
                    pickRgbAt(x, y, dist);
                    return true;
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                mTracking = false;
                getParent().requestDisallowInterceptTouchEvent(false);
                return true;
        }
        return super.onTouchEvent(event);
    }

    /** 触摸点 → 位图像素 RGB。 */
    private void pickRgbAt(float x, float y, float dist) {
        if (dist > mRadius && mRadius > 0f) {
            float scale = mRadius / dist;
            x *= scale;
            y *= scale;
            dist = mRadius;
        }
        mPointerX = mCenterX + x;
        mPointerY = mCenterY + y;

        int sampled = sampleBitmapRgb(x, y);
        if (sampled != 0) {
            mColor = sampled | 0xFF000000;
        }
        invalidate();
        notifyColor(true);
    }

    private int sampleBitmapRgb(float x, float y) {
        if (mWheelBitmap == null || mWheelBitmap.isRecycled()) {
            return mColor;
        }
        int bx = Math.round(x + mRadius);
        int by = Math.round(y + mRadius);
        bx = Math.max(0, Math.min(mWheelBitmap.getWidth() - 1, bx));
        by = Math.max(0, Math.min(mWheelBitmap.getHeight() - 1, by));
        int pixel = mWheelBitmap.getPixel(bx, by);
        if (Color.alpha(pixel) < 16) {
            // 透明边缘：向圆心收一点再取
            float nx = x * 0.98f;
            float ny = y * 0.98f;
            bx = Math.round(nx + mRadius);
            by = Math.round(ny + mRadius);
            bx = Math.max(0, Math.min(mWheelBitmap.getWidth() - 1, bx));
            by = Math.max(0, Math.min(mWheelBitmap.getHeight() - 1, by));
            pixel = mWheelBitmap.getPixel(bx, by);
        }
        return pixel;
    }

    private void notifyColor(boolean fromUser) {
        if (mListener != null) {
            mListener.onColorChanged(mColor, fromUser);
        }
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }
}
