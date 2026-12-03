package org.telegram.ui;

import android.content.Context;
import android.widget.LinearLayout;

import org.telegram.messenger.EditHistory;
import org.telegram.messenger.TelegyouLang;

/** Telegyou: страница «История изменений» — список правок сообщений. */
public class TelegyouEditsFragment extends TelegyouPage {

    @Override
    protected String pageTitle() {
        return TelegyouLang.t("Изменённые");
    }

    @Override
    protected void build(final Context c, LinearLayout list) {
        list.addView(TelegyouUi.note(c, TelegyouLang.t("Сохраняются правки собеседника. Нажмите на запись, чтобы увидеть, что менялось.")));
        LinearLayout card = TelegyouUi.card(c);
        org.telegram.messenger.EditHistory.Entries entries = EditHistory.all();
        if (entries == null || entries.items.isEmpty()) {
            card.addView(TelegyouUi.text(c, TelegyouLang.t("Пока нет изменений."), 16, 0x99FFFFFF, false));
        } else {
            for (final org.telegram.messenger.EditHistory.Entry e : entries.items) {
                card.addView(TelegyouUi.arrowRow(c, e.name, e.text, new TelegyouUi.OnClick() {
                    @Override
                    public void run() {
                        EditHistory.show(c, e.dialogId, e.msgId);
                    }
                }));
                card.addView(TelegyouUi.divider(c));
            }
        }
        list.addView(card);
    }
}
