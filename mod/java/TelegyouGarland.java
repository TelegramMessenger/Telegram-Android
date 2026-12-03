package org.telegram.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.SimpleTextView;

import java.util.Random;

/**
 * Telegyou: новогодняя гирлянда вокруг названия «Telegyou» в списке чатов.
 * Провод обвивает название и в двух местах свисает петлями, которые покачиваются.
 * Лампочки красные, зелёные и синие, светятся и переливаются.
 * При каждом запуске приложения выбирается новый режим свечения.
 *
 * Как убрать: удалить файлы mod/zz-zzzzzzzzzzzzzz-n-newyear.sh и mod/java/TelegyouGarland.java.
 */
public class TelegyouGarland extends View {

    /** 0 бегущие огни, 1 мерцание, 2 дыхание, 3 по очереди, 4 волна цвета, 5 вспышки. */
    public static final int MODE = new Random().nextInt(6);
    private static final int[] COLORS = {0xFFFF3B3B, 0xFF33E06A, 0xFF3D7BFF};
    private static final String[] MODE_NAMES = {"Бегущие огни", "Мерцание", "Дыхание", "По очереди", "Волна цвета", "Вспышки"};

    private final ActionBar bar;
    private final Paint wire = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bulb = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path back = new Path();
    private final Path front = new Path();
    private final Path loop1 = new Path();
    private final Path loop2 = new Path();
    private final float[] pos = new float[2];
    private final float[] rnd = new float[80];

    public static String modeName() {
        return MODE_NAMES[MODE];
    }

    public static void attach(ActionBar bar) {
        if (bar == null) {
            return;
        }
        for (int i = 0; i < bar.getChildCount(); i++) {
            if (bar.getChildAt(i) instanceof TelegyouGarland) {
                return;
            }
        }
        bar.addView(new TelegyouGarland(bar.getContext(), bar), new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    public TelegyouGarland(Context c, ActionBar bar) {
        super(c);
        this.bar = bar;
        setClickable(false);
        setFocusable(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        wire.setStyle(Paint.Style.STROKE);
        wire.setStrokeCap(Paint.Cap.ROUND);
        wire.setStrokeWidth(AndroidUtilities.dp(1.4f));
        wire.setColor(0xFF2E4A2E);
        Random r = new Random();
        for (int i = 0; i < rnd.length; i++) {
            rnd[i] = r.nextFloat();
        }
    }

    private static float dp(float v) {
        return AndroidUtilities.dp(v);
    }

    /** Яркость лампочки i (0..1) в момент t по текущему режиму. */
    private float level(int i, int n, float t) {
        switch (MODE) {
            case 0: {
                float head = (t * 6f) % n;
                float d = Math.abs(i - head);
                d = Math.min(d, n - d);
                return Math.max(0.25f, 1f - d / 3f);
            }
            case 1:
                return 0.35f + 0.65f * (float) Math.abs(Math.sin(t * (1.5f + rnd[i % rnd.length] * 3f) + rnd[(i + 7) % rnd.length] * 6f));
            case 2:
                return 0.35f + 0.65f * (0.5f + 0.5f * (float) Math.sin(t * 2f));
            case 3:
                return ((int) (t * 2f) % 3) == i % 3 ? 1f : 0.3f;
            case 5: {
                float ph = (t * 1.3f + rnd[i % rnd.length]) % 1f;
                return ph < 0.15f ? 1f : 0.3f + 0.2f * (float) Math.sin(t * 3 + i);
            }
            default:
                return 0.85f;
        }
    }

    private int color(int i, float t) {
        if (MODE == 4) {
            int k = (int) Math.floor(t * 1.5f + i * 0.34f);
            return COLORS[((k % 3) + 3) % 3];
        }
        return COLORS[i % 3];
    }

    @Override
    protected void onDraw(Canvas c) {
        SimpleTextView tv = bar.getTitleTextView();
        if (tv == null || tv.getVisibility() != VISIBLE || tv.getAlpha() < 0.05f || tv.getText() == null
                || !tv.getText().toString().contains("Telegyou")) {
            postInvalidateDelayed(500);
            return;
        }
        float ox = 0, oy = 0;
        View v = tv;
        while (v != null && v != bar) {
            ox += v.getLeft() + v.getTranslationX();
            oy += v.getTop() + v.getTranslationY();
            v = v.getParent() instanceof View ? (View) v.getParent() : null;
        }
        float left = ox + tv.getTextStartX() - dp(6);
        float top = oy + tv.getTextStartY() - dp(2);
        float w = tv.getTextWidth() + dp(12);
        float h = tv.getTextHeight() + dp(4);
        if (w < dp(20)) {
            postInvalidateDelayed(500);
            return;
        }
        float right = left + w, bottom = top + h;
        float t = SystemClock.uptimeMillis() / 1000f;
        int alpha = (int) (255 * tv.getAlpha());

        // провод обвивает слово: задняя часть (сверху) и передняя (снизу), по 3 витка
        back.reset();
        front.reset();
        int turns = 3;
        float seg = w / turns;
        back.moveTo(left, bottom - dp(2));
        for (int k = 0; k < turns; k++) {
            float x0 = left + seg * k;
            back.cubicTo(x0 + seg * 0.25f, top - dp(4), x0 + seg * 0.5f, top - dp(5), x0 + seg * 0.62f, top - dp(1));
            back.moveTo(x0 + seg * 0.62f, top - dp(1));
            front.moveTo(x0 + seg * 0.62f, top - dp(1));
            front.cubicTo(x0 + seg * 0.75f, top + h * 0.5f, x0 + seg * 0.9f, bottom + dp(3), x0 + seg, bottom - dp(2));
            back.moveTo(x0 + seg, bottom - dp(2));
        }
        // свисающие петли: покачиваются
        float sway1 = (float) Math.sin(t * 1.6f) * dp(4);
        float sway2 = (float) Math.sin(t * 1.3f + 1.7f) * dp(4);
        float hang = Math.min(dp(14), bar.getHeight() - bottom - dp(3));
        loop1.reset();
        loop1.moveTo(left, bottom - dp(2));
        loop1.cubicTo(left - dp(6) + sway1, bottom + hang, left - dp(20) + sway1, bottom + hang, left - dp(24), top + h * 0.3f);
        loop2.reset();
        loop2.moveTo(right, bottom - dp(2));
        loop2.cubicTo(right + dp(8) + sway2, bottom + hang, right + dp(22) + sway2, bottom + hang * 0.9f, right + dp(26), top + h * 0.35f);

        wire.setAlpha(alpha);
        c.drawPath(back, wire);
        c.drawPath(loop1, wire);
        c.drawPath(loop2, wire);
        c.drawPath(front, wire);

        int idx = 0;
        idx = bulbs(c, back, idx, t, alpha, dp(16));
        idx = bulbs(c, loop1, idx, t, alpha, dp(13));
        idx = bulbs(c, loop2, idx, t, alpha, dp(13));
        bulbs(c, front, idx, t, alpha, dp(16));
        postInvalidateOnAnimation();
    }

    private int bulbs(Canvas c, Path path, int idx, float t, int alpha, float step) {
        PathMeasure pm = new PathMeasure(path, false);
        int total = 40;
        do {
            float len = pm.getLength();
            for (float d = step * 0.5f; d < len; d += step) {
                pm.getPosTan(d, pos, null);
                int col = color(idx, t);
                float lv = level(idx, total, t);
                float r = dp(2.6f);
                float gr = dp(9) * (0.6f + lv * 0.6f);
                glow.setShader(new RadialGradient(pos[0], pos[1] + dp(2), gr, (col & 0x00FFFFFF) | ((int) (150 * lv) << 24), col & 0x00FFFFFF, Shader.TileMode.CLAMP));
                glow.setAlpha(alpha);
                c.drawCircle(pos[0], pos[1] + dp(2), gr, glow);
                bulb.setColor(col);
                bulb.setAlpha((int) (alpha * (0.45f + 0.55f * lv)));
                c.drawOval(pos[0] - r * 0.8f, pos[1], pos[0] + r * 0.8f, pos[1] + r * 2.2f, bulb);
                bulb.setColor(0xFFFFFFFF);
                bulb.setAlpha((int) (alpha * 0.8f * lv));
                c.drawCircle(pos[0] - r * 0.25f, pos[1] + r * 0.7f, r * 0.35f, bulb);
                idx++;
            }
        } while (pm.nextContour());
        return idx;
    }
}
