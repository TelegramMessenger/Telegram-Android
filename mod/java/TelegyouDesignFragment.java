package org.telegram.ui;

import android.content.Context;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.TelegyouDesignSwitch;
import org.telegram.messenger.TelegyouExpressive;
import org.telegram.messenger.TelegyouLang;
import org.telegram.messenger.TelegyouTheme;

/** Telegyou: «Дизайн» — переключение дизайна и включение нашего вида в окнах Telegram. */
public class TelegyouDesignFragment extends TelegyouPage {

    @Override
    protected String pageTitle() {
        return TelegyouLang.t("Дизайн");
    }

    public static String shortStatus() {
        return TelegyouDesignSwitch.expressive() ? "M3 Expressive" : TelegyouLang.t("Дизайн разработчика");
    }

    private View designOption(Context c, final String mode, String title, String sub, String icon, boolean on) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.START);
        box.setPadding(TelegyouUi.dp(20), TelegyouUi.dp(18), TelegyouUi.dp(18), TelegyouUi.dp(18));
        box.setBackground(on ? TelegyouUi.accentGrad(24) : TelegyouUi.glass(24));
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        View ic = TelegyouUi.iconBox(c, icon, 40);
        row.addView(ic);
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tl.leftMargin = TelegyouUi.dp(14);
        row.addView(TelegyouUi.text(c, title, 18, on ? TelegyouTheme.onAccent() : Color.WHITE, true), tl);
        if (on) {
            row.addView(new TelegyouUi.Icon(c, TelegyouUi.CHECK, TelegyouTheme.onAccent()),
                    new LinearLayout.LayoutParams(TelegyouUi.dp(24), TelegyouUi.dp(24)));
        }
        box.addView(row);
        LinearLayout.LayoutParams sl = TelegyouUi.matchWrap();
        sl.topMargin = TelegyouUi.dp(10);
        box.addView(TelegyouUi.text(c, sub, 13.5f, on ? TelegyouUi.withAlpha(TelegyouTheme.onAccent(), 210) : 0x99FFFFFF, false), sl);
        box.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                TelegyouUi.tick(v);
                TelegyouDesignSwitch.setMode(mode);
                TelegyouDesignSwitch.apply();
                rebuild();
            }
        });
        TelegyouUi.press(box);
        return box;
    }

    @Override
    protected void build(Context c, LinearLayout list) {
        list.addView(TelegyouUi.section(c, TelegyouLang.t("Дизайн интерфейса")));
        LinearLayout card = TelegyouUi.card(c);
        boolean ex = TelegyouDesignSwitch.expressive();
        card.addView(designOption(c, TelegyouDesignSwitch.EXPRESSIVE,
                TelegyouLang.t("Мой дизайн"),
                TelegyouLang.t("Material 3 Expressive: карточки, нижняя панель и цвет поля ввода"),
                TelegyouUi.STAR, ex));
        card.addView(TelegyouUi.divider(c));
        card.addView(designOption(c, TelegyouDesignSwitch.LOOK,
                TelegyouLang.t("Дизайн разработчика"),
                TelegyouLang.t("Чёрное стекло, тема Black, перетаскиваемый пузырь"),
                TelegyouUi.FIRE, !ex));
        list.addView(card);
        list.addView(TelegyouUi.note(c, TelegyouLang.t("Выбранный дизайн применяется по всей приложению. Настройки мода и меню плагинов всегда остаются в стиле Telegyou.")));

        list.addView(TelegyouUi.section(c, TelegyouLang.t("Мой дизайн")));
        LinearLayout card2 = TelegyouUi.card(c);
        card2.addView(new TelegyouUi.SwitchRow(c, TelegyouLang.t("Дизайн Telegyou"),
                TelegyouLang.t("Карточки в списке чатов и цвет поля ввода"),
                TelegyouExpressive.design(), new TelegyouUi.OnBool() {
            @Override
            public void on(boolean v) {
                TelegyouExpressive.setDesign(v);
                rebuild();
            }
        }));
        if (TelegyouExpressive.design()) {
            card2.addView(TelegyouUi.divider(c));
            card2.addView(new TelegyouUi.SwitchRow(c, TelegyouLang.t("Карточки в списке чатов"),
                    TelegyouLang.t("Скруглённые карточки в стиле Material 3 Expressive"),
                    TelegyouExpressive.cards(), new TelegyouUi.OnBool() {
                @Override
                public void on(boolean v) {
                    TelegyouExpressive.setCards(v);
                }
            }));
        }
        list.addView(card2);
    }

    /** Страница «Расшифровка»: спрашивать / Telegram / Telegyou. */
    public static class Voice extends TelegyouPage {

        @Override
        protected String pageTitle() {
            return TelegyouLang.t("Расшифровка");
        }

        public static String shortStatus() {
            int m = org.telegram.messenger.TelegyouTranscribe.mode();
            return m == org.telegram.messenger.TelegyouTranscribe.LOCAL ? TelegyouLang.t("Бесплатно")
                    : m == org.telegram.messenger.TelegyouTranscribe.TELEGRAM ? "Telegram" : TelegyouLang.t("Спрашивать");
        }

        private void row(Context c, LinearLayout card, final int mode, String title, String sub) {
            card.addView(new TelegyouUi.SwitchRow(c, title, sub, org.telegram.messenger.TelegyouTranscribe.mode() == mode, new TelegyouUi.OnBool() {
                @Override
                public void on(boolean v) {
                    org.telegram.messenger.TelegyouTranscribe.setMode(v ? mode : org.telegram.messenger.TelegyouTranscribe.ASK);
                    rebuild();
                }
            }));
        }

        @Override
        protected void build(Context c, LinearLayout list) {
            LinearLayout card = TelegyouUi.card(c);
            row(c, card, org.telegram.messenger.TelegyouTranscribe.LOCAL, TelegyouLang.t("Всегда Telegyou (бесплатно)"),
                    TelegyouLang.t("Распознавание прямо на телефоне, без Premium"));
            card.addView(TelegyouUi.divider(c));
            row(c, card, org.telegram.messenger.TelegyouTranscribe.TELEGRAM, TelegyouLang.t("Всегда Telegram"),
                    TelegyouLang.t("Серверная расшифровка: Premium или пробные попытки"));
            list.addView(card);
            list.addView(TelegyouUi.note(c, TelegyouLang.t("Если оба выключены — при нажатии «Расшифровать» появится меню выбора.")));
        }
    }
}
