package org.telegram.messenger;

import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.MessageStatisticActivity;

/** Telegyou: строка «N просмотров» в меню сообщения. */
public class TelegyouViews {

    public static boolean show(MessageObject m) {
        return m != null && m.messageOwner != null && m.messageOwner.views > 0;
    }

    public static String label(MessageObject m) {
        return TelegyouLang.t("Просмотров: ") + LocaleController.formatNumber(m.messageOwner.views, ',');
    }

    public static void open(BaseFragment f, MessageObject m, TLRPC.Chat chat, TLRPC.ChatFull info) {
        if (f == null || m == null) {
            return;
        }
        if (info != null && info.can_view_stats) {
            f.presentFragment(new MessageStatisticActivity(m));
            return;
        }
        StringBuilder sb = new StringBuilder();
        sb.append(TelegyouLang.t("Просмотров: ")).append(m.messageOwner.views);
        if (m.messageOwner.forwards > 0) {
            sb.append('\n').append(TelegyouLang.t("Пересылок: ")).append(m.messageOwner.forwards);
        }
        sb.append("\n\n").append(TelegyouLang.t("Полный список зрителей Telegram отдаёт только в небольших группах (до 100 участников) для ваших сообщений за последние 7 дней — там он открывается кнопкой «Просмотрели». В каналах Telegram не сообщает, кто именно смотрел, — только число. Администраторы канала видят подробную статистику."));
        AlertDialog.Builder b = new AlertDialog.Builder(f.getParentActivity());
        b.setTitle(TelegyouLang.t("Просмотры"));
        b.setMessage(sb.toString());
        b.setPositiveButton("OK", null);
        f.showDialog(b.create());
    }
}
