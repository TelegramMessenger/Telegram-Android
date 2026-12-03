package org.telegram.ui;

import android.content.Context;
import android.widget.LinearLayout;

import org.telegram.messenger.TelegyouLang;

/** Telegyou: меню плагинов exteraGram. */
public class TelegyouPluginsFragment extends TelegyouPage {

    @Override
    protected String pageTitle() {
        return TelegyouLang.t("Плагины");
    }

    @Override
    protected void build(final Context c, LinearLayout list) {
        LinearLayout card = TelegyouUi.card(c);
        card.addView(new TelegyouUi.SwitchRow(c, TelegyouLang.t("Поддержка плагинов"),
                TelegyouLang.t("Файлы .plugin, .elyx, .eaf открываются установкой"),
                true, new TelegyouUi.OnBool() {
            @Override
            public void on(boolean v) {
            }
        }));
        list.addView(card);

        list.addView(TelegyouUi.section(c, TelegyouLang.t("Что поддерживается")));
        LinearLayout c2 = TelegyouUi.card(c);
        c2.addView(TelegyouUi.arrowRow(c, ".plugin", TelegyouLang.t("Файл плагина exteraGram"), new TelegyouUi.OnClick() {
            @Override
            public void run() {
            }
        }));
        c2.addView(TelegyouUi.divider(c));
        c2.addView(TelegyouUi.arrowRow(c, ".elyx", TelegyouLang.t("Расширение плагина"), new TelegyouUi.OnClick() {
            @Override
            public void run() {
            }
        }));
        c2.addView(TelegyouUi.divider(c));
        c2.addView(TelegyouUi.arrowRow(c, ".eaf", TelegyouLang.t("Архив плагина"), new TelegyouUi.OnClick() {
            @Override
            public void run() {
            }
        }));
        list.addView(c2);

        list.addView(TelegyouUi.note(c, TelegyouLang.t("Плагины — функция exteraGram (exteraSquad). Для установки нужна версия «Telegyou + плагины». Файлы плагинов в чате открываются установкой и имеют специальный значок.")));
    }
}
