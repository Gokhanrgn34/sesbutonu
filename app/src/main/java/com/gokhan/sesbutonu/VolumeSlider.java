package com.gokhan.sesbutonu;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.view.MotionEvent;
import android.view.View;

/** Dikey hap şeklinde ses sürgüsü. */
class VolumeSlider extends View {
    interface Listener {
        void onChange(int value);
        void onMore();
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Path clip = new Path();
    private final Drawable icon;
    private final int[] colors;
    private final boolean more;
    private int min, max = 100, value;
    private boolean moreTouch;
    Listener listener;

    VolumeSlider(Context c, int iconRes, int[] colors, boolean more) {
        super(c);
        this.icon = c.getDrawable(iconRes).mutate();
        this.colors = colors;
        this.more = more;
    }

    void set(int min, int max, int value) {
        this.min = min;
        this.max = Math.max(max, min + 1);
        this.value = value;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas cv) {
        float w = getWidth(), h = getHeight();
        rect.set(0, 0, w, h);
        clip.reset();
        clip.addRoundRect(rect, w / 2, w / 2, Path.Direction.CW);
        cv.save();
        cv.clipPath(clip);
        paint.setShader(null);
        paint.setColor(Prefs.skin(getContext()).card & 0x00FFFFFF | 0xCC000000);
        cv.drawRect(rect, paint);
        paint.setColor(0x55000000);
        cv.drawRect(rect, paint);
        float top = h - h * (value - min) / (float) (max - min);
        paint.setColor(0xFFFFFFFF);
        paint.setShader(new LinearGradient(0, h, 0, 0, colors, null, Shader.TileMode.CLAMP));
        cv.drawRect(0, top, w, h, paint);
        paint.setShader(null);
        cv.restore();

        paint.setColor(0xFFFFFFFF);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setFakeBoldText(true);
        paint.setTextSize(Ui.dp(getContext(), 13));
        paint.setShadowLayer(4, 0, 0, 0xAA000000);
        int percent = Math.round(100f * value / max);
        float ty = Ui.dp(getContext(), more ? 40 : 24);
        cv.drawText(String.valueOf(percent), w / 2, ty, paint);
        if (more) {
            for (int i = -1; i <= 1; i++) {
                cv.drawCircle(w / 2 + i * Ui.dp(getContext(), 8), Ui.dp(getContext(), 18), Ui.dp(getContext(), 2.6f), paint);
            }
        }
        paint.clearShadowLayer();

        int s = Ui.dp(getContext(), 24);
        int l = (int) (w - s) / 2;
        int t = (int) h - s - Ui.dp(getContext(), 14);
        // Dolgunun üstünde simge koyu, boşta beyaz görünsün.
        icon.setTint(top < t + s / 2 ? 0xFF3A1838 : 0xFFFFFFFF);
        icon.setBounds(l, t, l + s, t + s);
        icon.draw(cv);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int action = e.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            getParent().requestDisallowInterceptTouchEvent(true);
            moreTouch = more && e.getY() < Ui.dp(getContext(), 46);
        }
        if (moreTouch) {
            if (action == MotionEvent.ACTION_UP && listener != null) listener.onMore();
            return true;
        }
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE || action == MotionEvent.ACTION_UP) {
            float f = 1f - e.getY() / getHeight();
            f = Math.max(0, Math.min(1, f));
            int v = min + Math.round(f * (max - min));
            if (v != value) {
                value = v;
                invalidate();
                if (listener != null) listener.onChange(v);
            }
        }
        return true;
    }
}
