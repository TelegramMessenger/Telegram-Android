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

    // ---- чаты: пузыри сообщений ----

    /** Цвет пузырька исходящего сообщения в стиле Telegyou (акцент + лёгкая затемнённая поверхность). */
    public static int outBubble() {
        if (!design()) {
            return Theme.getColor(Theme.key_chat_outBubble);
        }
        int base = Theme.getColor(Theme.key_chat_outBubble);
        return ColorUtils.blendARGB(base, TelegyouTheme.accent(), dark() ? 0.55f : 0.45f);
    }

    /** Цвет пузырька входящего сообщения: полупрозрачное стекло (surface container). */
    public static int inBubble() {
        if (!design()) {
            return Theme.getColor(Theme.key_chat_inBubble);
        }
        int bg = Theme.getColor(Theme.key_windowBackgroundWhite);
        return ColorUtils.blendARGB(bg, TelegyouTheme.accent(), dark() ? 0.06f : 0.04f);
    }

    /** Затенение под пузырем исходящего сообщения. */
    public static int outBubbleShadow() {
        if (!design()) {
            return Theme.getColor(Theme.key_chat_outBubbleShadow);
        }
        return ColorUtils.setAlphaComponent(TelegyouTheme.accent(), 70);
    }

    /** Затенение под пузырем входящего сообщения. */
    public static int inBubbleShadow() {
        if (!design()) {
            return Theme.getColor(Theme.key_chat_inBubbleShadow);
        }
        return 0x40000000;
    }

    /** Закругление пузырьков в стиле Telegyou (Material 3). */
    public static float bubbleRadius(float sizeDp) {
        return Math.max(AndroidUtilities.dp(16), sizeDp * 0.5f);
    }

    // ---- фон чата и шапка ----

    /** Фон чата в стиле Telegyou: тёмное/светлое стекло с акцентным оттенком. */
    public static void styleChatBackground(android.view.ViewGroup view) {
        if (view == null || !design()) {
            return;
        }
        try {
            int bg = Theme.getColor(Theme.key_windowBackgroundWhite);
            int color = ColorUtils.blendARGB(bg, TelegyouTheme.accent(), dark() ? 0.05f : 0.03f);
            view.setBackgroundColor(color);
        } catch (Throwable ignored) {
        }
    }

    /** Шапка чата (ActionBar) в стиле Telegyou: стекло и закруглённые углы. */
    public static void styleChatHeader(android.view.ViewGroup bar) {
        if (bar == null || !design()) {
            return;
        }
        try {
            bar.setBackgroundColor(ColorUtils.blendARGB(Theme.getColor(Theme.key_windowBackgroundWhite),
                    TelegyouTheme.accent(), dark() ? 0.08f : 0.05f));
            android.graphics.drawable.Drawable bg = bar.getBackground();
            if (bg instanceof android.graphics.drawable.GradientDrawable) {
                float r = TabsBg.squareRadius(bar.getMeasuredHeight());
                ((android.graphics.drawable.GradientDrawable) bg).setCornerRadii(
                        new float[]{r, r, 0, 0, 0, 0, 0, 0});
            }
        } catch (Throwable ignored) {
        }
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

    private static final float SIDE = 10, GAP = 1.5f, RADIUS = 26, INNER = 8;

    // форма карточки зависит от места в группе: верх / середина / низ / одиночная
    private static final int POS_SINGLE = 0, POS_TOP = 1, POS_MID = 2, POS_BOTTOM = 3;
    private static final int TAG_POS = 0x7e1e9002;

    private static final ViewOutlineProvider[] OUTLINES = new ViewOutlineProvider[4];

    static {
        for (int i = 0; i < 4; i++) {
            final int pos = i;
            OUTLINES[i] = new ViewOutlineProvider() {
                @Override
                public void getOutline(View view, Outline outline) {
                    int g = AndroidUtilities.dp(GAP);
                    int R = AndroidUtilities.dp(RADIUS);
                    int w = view.getWidth(), h = view.getHeight();
                    if (pos == POS_TOP) {
                        outline.setRoundRect(0, g, w, h + R, R);
                    } else if (pos == POS_BOTTOM) {
                        outline.setRoundRect(0, -R, w, h - g, R);
                    } else if (pos == POS_MID) {
                        outline.setRoundRect(0, g, w, h - g, AndroidUtilities.dp(INNER));
                    } else {
                        outline.setRoundRect(0, g, w, h - g, R);
                    }
                }
            };
        }
    }

    private static boolean dark() {
        return ColorUtils.calculateLuminance(Theme.getColor(Theme.key_windowBackgroundWhite)) < 0.35;
    }

    /** Тональный цвет карточки (surface container) из фона и акцента. */
    public static int cardColor() {
        int bg = Theme.getColor(Theme.key_windowBackgroundWhite);
        return ColorUtils.blendARGB(bg, TelegyouTheme.accent(), dark() ? 0.11f : 0.07f);
    }

    /** Непрочитанный чат — насыщеннее (secondary container). */
    public static int unreadColor() {
        int bg = Theme.getColor(Theme.key_windowBackgroundWhite);
        return ColorUtils.blendARGB(bg, TelegyouTheme.accent(), dark() ? 0.24f : 0.17f);
    }

    /** Закреплённый чат — промежуточный тон. */
    public static int pinnedColor() {
        int bg = Theme.getColor(Theme.key_windowBackgroundWhite);
        return ColorUtils.blendARGB(bg, TelegyouTheme.accent(), dark() ? 0.16f : 0.11f);
    }

    // ---- нижняя панель (вкладки) ----

    /** Нижняя панель в стиле M3 Expressive: тональный контейнер и акцентная «таблетка» под выбранной вкладкой. */
    public static void styleTabs(final android.view.ViewGroup tabs, android.graphics.drawable.Drawable original, int marginDp) {
        if (tabs == null || !design()) {
            return;
        }
        tabs.setBackground(new TabsBg(tabs, AndroidUtilities.dp(marginDp)));
    }

    private static class TabsBg extends android.graphics.drawable.Drawable {
        private final android.view.ViewGroup host;
        private final int margin;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        private float curX = -1, curW;

        TabsBg(android.view.ViewGroup host, int margin) {
            this.host = host;
            this.margin = margin;
        }

        /** Радиус «более квадратного, но со скруглёнными углами» для M3 Expressive. */
        public static float squareRadius(float heightDp) {
            return Math.max(AndroidUtilities.dp(10), heightDp * 0.42f);
        }

        @Override
        public void draw(Canvas c) {
            Rect b = getBounds();
            r.set(b.left + margin, b.top + margin, b.right - margin, b.bottom - margin);
            float rad = r.height() / 2f;
            p.setColor(ColorUtils.blendARGB(Theme.getColor(Theme.key_windowBackgroundWhite), TelegyouTheme.accent(), dark() ? 0.18f : 0.12f));
            p.setAlpha(250);
            p.setShadowLayer(AndroidUtilities.dp(10), 0, AndroidUtilities.dp(3), 0x40000000);
            c.drawRoundRect(r, rad, rad, p);
            p.clearShadowLayer();
            View sel = null;
            for (int i = 0; i < host.getChildCount(); i++) {
                View ch = host.getChildAt(i);
                if (ch.getVisibility() == View.VISIBLE && ch instanceof org.telegram.ui.Components.glass.GlassTabView
                        && ((org.telegram.ui.Components.glass.GlassTabView) ch).isTabSelected()) {
                    sel = ch;
                    break;
                }
            }
            if (sel != null) {
                float tx = sel.getLeft() + sel.getTranslationX() + AndroidUtilities.dp(4);
                float tw = sel.getWidth() - AndroidUtilities.dp(8);
                if (curX < 0) {
                    curX = tx;
                    curW = tw;
                } else {
                    curX += (tx - curX) * 0.25f;
                    curW += (tw - curW) * 0.25f;
                }
                float top = sel.getTop() + AndroidUtilities.dp(5), bottom = sel.getBottom() - AndroidUtilities.dp(5);
                p.setColor(ColorUtils.setAlphaComponent(TelegyouTheme.accent(), dark() ? 90 : 70));
                r.set(curX, top, curX + curW, bottom);
                c.drawRoundRect(r, r.height() / 2f, r.height() / 2f, p);
                if (Math.abs(tx - curX) > 0.5f || Math.abs(tw - curW) > 0.5f) {
                    host.postInvalidateOnAnimation();
                }
            }
        }

        @Override
        public void setAlpha(int alpha) {
        }

        @Override
        public void setColorFilter(android.graphics.ColorFilter cf) {
        }

        @Override
        public int getOpacity() {
            return android.graphics.PixelFormat.TRANSLUCENT;
        }
    }

    // ---- папки (FilterTabsView) ----

    /** Стиль M3 Expressive для строки папок: квадратные табы с закруглёнными углами. */
    public static void styleFolders(android.view.ViewGroup folders) {
        if (folders == null || !design()) {
            return;
        }
        folders.setBackground(new FoldersBg(folders));
    }

    private static class FoldersBg extends android.graphics.drawable.Drawable {
        private final android.view.ViewGroup host;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();

        FoldersBg(android.view.ViewGroup host) {
            this.host = host;
        }

        @Override
        public void draw(Canvas c) {
            Rect b = getBounds();
            float rad = TabsBg.squareRadius(b.height());
            p.setColor(ColorUtils.blendARGB(Theme.getColor(Theme.key_windowBackgroundWhite), TelegyouTheme.accent(), dark() ? 0.16f : 0.10f));
            p.setAlpha(245);
            p.setShadowLayer(AndroidUtilities.dp(8), 0, AndroidUtilities.dp(2), 0x30000000);
            r.set(b.left, b.top, b.right, b.bottom);
            c.drawRoundRect(r, rad, rad, p);
            p.clearShadowLayer();
        }

        @Override
        public void setAlpha(int alpha) {
        }

        @Override
        public void setColorFilter(android.graphics.ColorFilter cf) {
        }

        @Override
        public int getOpacity() {
            return android.graphics.PixelFormat.TRANSLUCENT;
        }
    }

    // ---- шапка (ActionBar) ----

    /** Меньше прозрачности и квадратные скруглённые углы для шапки списка чатов. */
    public static void styleHeader(android.view.ViewGroup bar) {
        if (bar == null || !design()) {
            return;
        }
        try {
            android.graphics.drawable.Drawable bg = bar.getBackground();
            if (bg instanceof android.graphics.drawable.GradientDrawable) {
                ((android.graphics.drawable.GradientDrawable) bg).setCornerRadii(
                        new float[]{TabsBg.squareRadius(bar.getMeasuredHeight()), TabsBg.squareRadius(bar.getMeasuredHeight()), 0, 0, 0, 0, 0, 0});
            }
        } catch (Throwable ignored) {
        }
    }

    private static class Cards extends RecyclerView.ItemDecoration {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint bar = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private final android.graphics.Path path = new android.graphics.Path();
        private final float[] radii = new float[8];
        private Boolean lastOn;

        @Override
        public void getItemOffsets(Rect out, View view, RecyclerView parent, RecyclerView.State state) {
            boolean on = cards() && view instanceof DialogCell;
            if (on) {
                int s = AndroidUtilities.dp(SIDE);
                out.set(s, 0, s, 0);
            } else {
                out.set(0, 0, 0, 0);
                setClip(view, -1);
            }
        }

        private void setClip(View v, int pos) {
            if (pos >= 0) {
                if (v.getOutlineProvider() != OUTLINES[pos]) {
                    v.setOutlineProvider(OUTLINES[pos]);
                    v.setClipToOutline(true);
                }
            } else {
                for (ViewOutlineProvider o : OUTLINES) {
                    if (v.getOutlineProvider() == o) {
                        v.setOutlineProvider(ViewOutlineProvider.BACKGROUND);
                        v.setClipToOutline(false);
                        break;
                    }
                }
            }
        }

        private static boolean card(View v) {
            return v instanceof DialogCell && v.getVisibility() == View.VISIBLE;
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
            int n = parent.getChildCount();
            if (!on) {
                for (int i = 0; i < n; i++) {
                    setClip(parent.getChildAt(i), -1);
                }
                return;
            }
            // дети RecyclerView идут не по порядку — сортируем по высоте
            View[] views = new View[n];
            for (int i = 0; i < n; i++) {
                views[i] = parent.getChildAt(i);
            }
            java.util.Arrays.sort(views, new java.util.Comparator<View>() {
                @Override
                public int compare(View a, View b) {
                    return Float.compare(a.getTop() + a.getTranslationY(), b.getTop() + b.getTranslationY());
                }
            });
            int g = AndroidUtilities.dp(GAP);
            float R = AndroidUtilities.dp(RADIUS), r = AndroidUtilities.dp(INNER);
            int slop = AndroidUtilities.dp(3);
            for (int i = 0; i < n; i++) {
                View v = views[i];
                if (!card(v)) {
                    continue;
                }
                float ty = v.getTranslationY();
                boolean prev = i > 0 && card(views[i - 1]) && Math.abs(views[i - 1].getBottom() + views[i - 1].getTranslationY() - (v.getTop() + ty)) < slop;
                boolean next = i < n - 1 && card(views[i + 1]) && Math.abs(views[i + 1].getTop() + views[i + 1].getTranslationY() - (v.getBottom() + ty)) < slop;
                int pos = prev && next ? POS_MID : prev ? POS_BOTTOM : next ? POS_TOP : POS_SINGLE;
                setClip(v, pos);
                float top = prev ? r : R, bot = next ? r : R;
                radii[0] = radii[1] = radii[2] = radii[3] = top;
                radii[4] = radii[5] = radii[6] = radii[7] = bot;
                rect.set(v.getLeft(), v.getTop() + ty + g, v.getRight(), v.getBottom() + ty - g);
                path.reset();
                path.addRoundRect(rect, radii, android.graphics.Path.Direction.CW);
                DialogCell dc = (DialogCell) v;
                boolean unread = dc.getHasUnread() && !dc.getIsMuted();
                paint.setColor(unread ? unreadColor() : dc.getIsPinned() ? pinnedColor() : cardColor());
                paint.setAlpha((int) (255 * v.getAlpha()));
                c.drawPath(path, paint);
                if (unread) {
                    // акцентная полоска слева у непрочитанных
                    bar.setColor(TelegyouTheme.accent());
                    bar.setAlpha((int) (255 * v.getAlpha()));
                    float cy = rect.centerY();
                    float bh = AndroidUtilities.dp(18);
                    c.drawRoundRect(rect.left + AndroidUtilities.dp(3), cy - bh, rect.left + AndroidUtilities.dp(6.5f), cy + bh, AndroidUtilities.dp(2), AndroidUtilities.dp(2), bar);
                }
            }
        }
    }
}
