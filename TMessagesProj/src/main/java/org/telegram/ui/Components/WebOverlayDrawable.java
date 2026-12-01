package org.telegram.ui.Components;

import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.telegram.messenger.AndroidUtilities;

/**
 * Cobweb overlay for deleted messages. Draw it on the message bubble BEFORE the text,
 * so the text stays on top of the web. animateIn() grows the strands from the corner and then draws the rings.
 */
public class WebOverlayDrawable extends Drawable {

    private static final int STRANDS = 7;
    private static final int RINGS = 6;

    private final Paint strandPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tintPaint = new Paint();
    private final Path path = new Path();
    private Path clipPath;
    private float progress = 1f;
    private ValueAnimator animator;

    public WebOverlayDrawable() {
        strandPaint.setStyle(Paint.Style.STROKE);
        strandPaint.setStrokeCap(Paint.Cap.ROUND);
        strandPaint.setColor(0xFFB48CFF);
        arcPaint.setStyle(Paint.Style.STROKE);
        arcPaint.setStrokeCap(Paint.Cap.ROUND);
        arcPaint.setColor(0xFFB48CFF);
        tintPaint.setColor(0xFF2A0F4D);
    }

    /** Optional: clip to the rounded bubble shape so the web does not leak past the corners. */
    public void setClipPath(@Nullable Path clip) {
        clipPath = clip;
    }

    public void setProgress(float p) {
        progress = Math.max(0f, Math.min(1f, p));
        invalidateSelf();
    }

    public void animateIn() {
        if (animator != null) {
            animator.cancel();
        }
        progress = 0f;
        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(900);
        animator.addUpdateListener(a -> setProgress((Float) a.getAnimatedValue()));
        animator.start();
    }

    public boolean isAnimating() {
        return animator != null && animator.isRunning();
    }

    @Override
    public void draw(@NonNull Canvas canvas) {
        Rect b = getBounds();
        if (b.isEmpty() || progress <= 0f) {
            return;
        }
        float density = AndroidUtilities.density;
        strandPaint.setStrokeWidth(Math.max(1f, density * 1.1f));
        arcPaint.setStrokeWidth(Math.max(1f, density * 0.8f));
        tintPaint.setAlpha((int) (progress * 70));

        canvas.save();
        if (clipPath != null) {
            canvas.clipPath(clipPath);
        } else {
            canvas.clipRect(b);
        }
        canvas.drawRect(b, tintPaint);
        float len = (float) Math.hypot(b.width(), b.height());
        drawWeb(canvas, b.right, b.top, -1, 1, len);
        drawWeb(canvas, b.left, b.bottom, 1, -1, len * 0.65f);
        canvas.restore();
    }

    private void drawWeb(Canvas c, float ax, float ay, int sx, int sy, float len) {
        float[] dx = new float[STRANDS];
        float[] dy = new float[STRANDS];
        for (int i = 0; i < STRANDS; i++) {
            double phi = Math.PI / 2 * (i + 0.5f) / STRANDS;
            dx[i] = (float) (sx * Math.cos(phi));
            dy[i] = (float) (sy * Math.sin(phi));
            float p = clamp(progress * 1.5f - i * 0.06f);
            p = 1f - (1f - p) * (1f - p);
            strandPaint.setAlpha(170);
            c.drawLine(ax, ay, ax + dx[i] * len * p, ay + dy[i] * len * p, strandPaint);
        }
        for (int k = 1; k <= RINGS; k++) {
            float r = len * k / (RINGS + 0.5f);
            float a = clamp((progress - 0.25f - k * 0.08f) / 0.25f);
            if (a <= 0f) {
                continue;
            }
            arcPaint.setAlpha((int) (150 * a));
            for (int i = 0; i < STRANDS - 1; i++) {
                float x1 = ax + dx[i] * r, y1 = ay + dy[i] * r;
                float x2 = ax + dx[i + 1] * r, y2 = ay + dy[i + 1] * r;
                float mx = (x1 + x2) / 2f, my = (y1 + y2) / 2f;
                path.reset();
                path.moveTo(x1, y1);
                path.quadTo(mx + (ax - mx) * 0.14f, my + (ay - my) * 0.14f, x2, y2);
                c.drawPath(path, arcPaint);
            }
        }
    }

    private static float clamp(float v) {
        return Math.max(0f, Math.min(1f, v));
    }

    @Override
    public void setAlpha(int alpha) {
    }

    @Override
    public void setColorFilter(@Nullable ColorFilter colorFilter) {
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
