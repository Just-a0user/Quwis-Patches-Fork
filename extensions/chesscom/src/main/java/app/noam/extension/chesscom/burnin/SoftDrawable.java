package app.noam.extension.chesscom.burnin;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/** A rounded patch of colour that runs out softly at its edges, behind Arrows and Clear. */
final class SoftDrawable extends Drawable {
    private static final int RINGS = 8;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private int color;

    void color(int value) {
        if (value == color) return;
        color = value;
        invalidateSelf();
    }

    @Override
    public void draw(Canvas canvas) {
        float width = getBounds().width(), height = getBounds().height();
        float soft = Math.min(width, height) * 0.22f;
        // Faint layers, each a little further in, add up to a solid middle.
        paint.setColor((color & 0x00FFFFFF) | 0x30000000);
        for (int i = 0; i < RINGS; i++) {
            float inset = soft * i / RINGS;
            rect.set(getBounds().left + inset, getBounds().top + inset,
                getBounds().right - inset, getBounds().bottom - inset);
            float radius = Math.min(rect.width(), rect.height()) * 0.4f;
            canvas.drawRoundRect(rect, radius, radius, paint);
        }
    }

    @Override
    public void setAlpha(int alpha) {}

    @Override
    public void setColorFilter(ColorFilter filter) {}

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
