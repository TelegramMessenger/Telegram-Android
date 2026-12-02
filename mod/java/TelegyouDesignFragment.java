package org.telegram.ui;

import android.content.Context;
import android.widget.LinearLayout;

import org.telegram.messenger.TelegyouExpressive;
import org.telegram.messenger.TelegyouLang;
import org.telegram.messenger.TelegyouTranscribe;

/** Telegyou: «Дизайн» — включение нашего вида в окнах Telegram. */
public class TelegyouDesignFragment extends TelegyouPage {

    @Override
    protected String pageTitle() {
        return TelegyouLang.t("Дизайн");
    }

    public static String shortStatus() {
        return TelegyouExpressive.design() ? "Material 3 Expressive" : TelegyouLang.t("Обычный Telegram");
    }

    @Override
    protected void build(Context c, LinearLayout list) {
        LinearLayout card = TelegyouUi.card(c);
        card.addView(new TelegyouUi.SwitchRow(c, TelegyouLang.t("Дизайн Telegyou"),
                TelegyouLang.t("Наш вид в окнах Telegram: карточки в списке чатов и цвет поля ввода"),
                TelegyouExpressive.design(), new TelegyouUi.OnBool() {
            @Override
            public void on(boolean v) {
                TelegyouExpressive.setDesign(v);
                rebuild();
            }
        }));
        if (TelegyouExpressive.design()) {
            card.addView(TelegyouUi.divider(c));
            card.addView(new TelegyouUi.SwitchRow(c, TelegyouLang.t("Карточки в списке чатов"),
                    TelegyouLang.t("Скруглённые карточки в стиле Material 3 Expressive"),
                    TelegyouExpressive.cards(), new TelegyouUi.OnBool() {
                @Override
                public void on(boolean v) {
                    TelegyouExpressive.setCards(v);
                }
            }));
        }
        list.addView(card, TelegyouUi.matchWrap());
        list.addView(TelegyouUi.note(c, TelegyouLang.t("Если какой-то плагин конфликтует с нашим дизайном, выключите его здесь. Настройки мода и меню плагинов всегда остаются в стиле Telegyou.")));
    }

    /** Страница «Расшифровка»: спрашивать / Telegram / Telegyou. */
    public static class Voice extends TelegyouPage {

        @Override
        protected String pageTitle() {
            return TelegyouLang.t("Расшифровка");
        }

        public static String shortStatus() {
            int m = TelegyouTranscribe.mode();
            return m == TelegyouTranscribe.LOCAL ? TelegyouLang.t("Бесплатно") : m == TelegyouTranscribe.TELEGRAM ? "Telegram" : TelegyouLang.t("Спрашивать");
        }

        private void row(Context c, LinearLayout card, final int mode, String title, String sub) {
            card.addView(new TelegyouUi.SwitchRow(c, title, sub, TelegyouTranscribe.mode() == mode, new TelegyouUi.OnBool() {
                @Override
                public void on(boolean v) {
                    TelegyouTranscribe.setMode(v ? mode : TelegyouTranscribe.ASK);
                    rebuild();
                }
            }));
        }

        @Override
        protected void build(Context c, LinearLayout list) {
            LinearLayout card = TelegyouUi.card(c);
            row(c, card, TelegyouTranscribe.LOCAL, TelegyouLang.t("Всегда Telegyou (бесплатно)"),
                    TelegyouLang.t("Распознавание прямо на телефоне, без Premium"));
            card.addView(TelegyouUi.divider(c));
            row(c, card, TelegyouTranscribe.TELEGRAM, TelegyouLang.t("Всегда Telegram"),
                    TelegyouLang.t("Серверная расшифровка: Premium или пробные попытки"));
            list.addView(card, TelegyouUi.matchWrap());
            list.addView(TelegyouUi.note(c, TelegyouLang.t("Если оба выключены — при нажатии «Расшифровать» появится меню выбора. Бесплатный способ использует встроенный распознаватель Telegram: при первом запуске он скачает модель языка.")));
        }
    }
}
