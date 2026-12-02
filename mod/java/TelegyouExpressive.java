package org.telegram.messenger;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.View;
import android.view.ViewOutlineProvider;

import androidx.core.graphics.ColorUtils;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.DialogCell;

/**
 * Telegyou: «наш дизайн» в окнах Telegram (можно выключить в настройках мода).
 * Список чатов в стиле Material 3 Expressive: скруглённые тональные карточки с промежутками.
 * Настройки мода и меню плагинов от этого переключателя не зависят.
 */
public class TelegyouExpressive {

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences("telegyou_theme", Context.MODE_PRIVATE);
    }

    /** Общий переключатель «Дизайн Telegyou». */
    public static boolean design() {
        return prefs().getBoolean("design_on", true);
    }

    public static void setDesign(boolean on) {
        prefs().edit().putBoolean("design_on", on).apply();
        changed();
    }

    /** Карточки Material 3 Expressive в списке чатов. */
    public static boolean cards() {
        return design() && prefs().getBoolean("m3_cards", true);
    }

    public static void setCards(boolean on) {
        prefs().edit().putBoolean("m3_cards", on).apply();
        changed();
    }

    private static void changed() {
        // список чатов сам заметит изменение при следующей отрисовке
    }

    // ---- поле ввода ----

    public static int inputAccent() {
        return design() ? TelegyouTheme.accent() : Theme.getColor(Theme.key_chat_messagePanelSend);
    }

    public static int inputOnAccent() {
        return design() ? TelegyouTheme.onAccent() : Color.WHITE;
    }

    // ---- список чатов ----

    private static final int TAG = 0x7e1e9001;

    public static void attachDialogs(RecyclerView list) {
        if (list == null || list.getTag(TAG) != null) {
            return;
        }
        list.setTag(TAG, Boolean.TRUE);
        list.addItemDecoration(new Cards());
    }

    private static final ViewOutlineProvider OUTLINE = new ViewOutlineProvider() {
        @Override
        public void getOutline(View view, Outline outline) {
            int g = AndroidUtilities.dp(GAP);
            outline.setRoundRect(0, g, view.getWidth(), view.getHeight() - g, AndroidUtilities.dp(RADIUS));
        }
    };

    private static final float SIDE = 8, GAP = 2.5f, RADIUS = 22;

    /** Тональный цвет карточки (surface container) из фона и акцента. */
    public static int cardColor() {
        int bg = Theme.getColor(Theme.key_windowBackgroundWhite);
        boolean dark = ColorUtils.calculateLuminance(bg) < 0.35;
        return ColorUtils.blendARGB(bg, TelegyouTheme.accent(), dark ? 0.10f : 0.06f);
    }

    private static class Cards extends RecyclerView.ItemDecoration {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private Boolean lastOn;

        @Override
        public void getItemOffsets(Rect out, View view, RecyclerView parent, RecyclerView.State state) {
            boolean on = cards() && view instanceof DialogCell;
            if (on) {
                int s = AndroidUtilities.dp(SIDE);
                out.set(s, 0, s, 0);
            } else {
                out.set(0, 0, 0, 0);
            }
            setClip(view, on);
        }

        private void setClip(View v, boolean on) {
            if (on) {
                if (v.getOutlineProvider() != OUTLINE) {
                    v.setOutlineProvider(OUTLINE);
                    v.setClipToOutline(true);
                }
            } else if (v.getOutlineProvider() == OUTLINE) {
                v.setOutlineProvider(ViewOutlineProvider.BACKGROUND);
                v.setClipToOutline(false);
            }
        }

        @Override
        public void onDraw(Canvas c, final RecyclerView parent, RecyclerView.State state) {
            boolean on = cards();
            if (lastOn != null && lastOn != on) {
                parent.post(new Runnable() {
                    @Override
                    public void run() {
                        parent.invalidateItemDecorations();
                    }
                });
            }
            lastOn = on;
            if (!on) {
                for (int i = 0, n = parent.getChildCount(); i < n; i++) {
                    setClip(parent.getChildAt(i), false);
                }
                return;
            }
            paint.setColor(cardColor());
            int base = paint.getAlpha();
            int g = AndroidUtilities.dp(GAP);
            float r = AndroidUtilities.dp(RADIUS);
            for (int i = 0, n = parent.getChildCount(); i < n; i++) {
                View v = parent.getChildAt(i);
                if (!(v instanceof DialogCell) || v.getVisibility() != View.VISIBLE) {
                    continue;
                }
                setClip(v, true);
                float ty = v.getTranslationY();
                rect.set(v.getLeft(), v.getTop() + ty + g, v.getRight(), v.getBottom() + ty - g);
                paint.setAlpha((int) (base * v.getAlpha()));
                c.drawRoundRect(rect, r, r, paint);
            }
            paint.setAlpha(base);
        }
    }
}
