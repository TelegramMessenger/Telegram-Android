package org.telegram.ui;

import android.content.Context;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONObject;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.TelegyouDeletedArchive;
import org.telegram.messenger.Utilities;

import java.util.ArrayList;

/** Telegyou: архив удалённых сообщений. */
public class TelegyouArchiveFragment extends TelegyouPage {

    private ArrayList<JSONObject> items;

    @Override
    protected String pageTitle() {
        return "Архив удалённых";
    }

    private void add(LinearLayout list, View v, int topDp) {
        LinearLayout.LayoutParams p = TelegyouUi.matchWrap();
        p.topMargin = TelegyouUi.dp(topDp);
        list.addView(v, p);
    }

    private static String mediaLabel(String kind) {
        switch (kind) {
            case "photo": return "Фото";
            case "round": return "Кружок";
            case "voice": return "Голосовое";
            case "sticker": return "Стикер";
            case "gif": return "GIF";
            case "video": return "Видео";
            case "music": return "Музыка";
            case "file": return "Файл";
            case "other": return "Вложение";
            default: return "";
        }
    }

    @Override
    public boolean onFragmentCreate() {
        Utilities.globalQueue.postRunnable(() -> {
            final ArrayList<JSONObject> r = TelegyouDeletedArchive.latest(300);
            org.telegram.messenger.AndroidUtilities.runOnUIThread(() -> {
                items = r;
                rebuild();
            });
        });
        return super.onFragmentCreate();
    }

    @Override
    protected void build(final Context c, LinearLayout list) {
        if (items == null) {
            add(list, TelegyouUi.note(c, "Загрузка..."), 4);
            return;
        }
        add(list, TelegyouUi.note(c, "Здесь хранится копия всего, что удалили собеседники: текст и уже скачанные фото, видео, голосовые и кружки. Копия не пропадает, даже если очистить кэш Telegyou. Нажми на запись, чтобы открыть чат."), 4);
        if (items.isEmpty()) {
            add(list, TelegyouUi.note(c, "Пока пусто."), 14);
            return;
        }
        LinearLayout card = TelegyouUi.card(c);
        for (int i = 0; i < items.size(); i++) {
            final JSONObject o = items.get(i);
            if (i > 0) {
                card.addView(TelegyouUi.divider(c));
            }
            LinearLayout row = new LinearLayout(c);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(TelegyouUi.dp(20), TelegyouUi.dp(12), TelegyouUi.dp(18), TelegyouUi.dp(12));
            String who = o.optString("from_name");
            String chat = o.optString("chat_name");
            String head = who.length() > 0 ? who : "?";
            if (chat.length() > 0 && !chat.equals(who)) {
                head += "  ·  " + chat;
            }
            row.addView(TelegyouUi.text(c, head, 15, Color.WHITE, true));
            String body = o.optString("text");
            String media = mediaLabel(o.optString("media"));
            if (media.length() > 0) {
                body = "[" + media + (o.has("file") ? ", сохранено" : "") + "] " + body;
            }
            if (body.length() > 400) {
                body = body.substring(0, 400) + "...";
            }
            TextView t = TelegyouUi.text(c, body, 14, 0xDDFFFFFF, false);
            t.setPadding(0, TelegyouUi.dp(5), 0, 0);
            row.addView(t);
            String date = "";
            try {
                date = LocaleController.formatDateTime(o.optLong("date"), true);
            } catch (Throwable ignored) {
            }
            TextView d = TelegyouUi.text(c, date, 12, 0x88FFFFFF, false);
            d.setPadding(0, TelegyouUi.dp(5), 0, 0);
            row.addView(d);
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    openChat(o);
                }
            });
            TelegyouUi.press(row);
            card.addView(row, TelegyouUi.matchWrap());
        }
        add(list, card, 12);
        LinearLayout danger = TelegyouUi.card(c);
        danger.addView(TelegyouUi.arrowRow(c, "Очистить архив", String.valueOf(items.size()), new TelegyouUi.OnClick() {
            @Override
            public void run() {
                askClear();
            }
        }), TelegyouUi.matchWrap());
        add(list, danger, 16);
    }

    private void openChat(JSONObject o) {
        try {
            if (o.optInt("acc") != currentAccount) {
                return;
            }
            long dialog = o.optLong("dialog");
            Bundle args = new Bundle();
            if (dialog > 0) {
                args.putLong("user_id", dialog);
            } else {
                args.putLong("chat_id", -dialog);
            }
            args.putInt("message_id", o.optInt("mid"));
            presentFragment(new ChatActivity(args));
        } catch (Throwable ignored) {
        }
    }

    private void askClear() {
        try {
            org.telegram.ui.ActionBar.AlertDialog.Builder b = new org.telegram.ui.ActionBar.AlertDialog.Builder(getParentActivity());
            b.setTitle("Очистить архив?");
            b.setMessage("Копии удалённых сообщений и файлов будут стёрты. Пометки в чатах останутся.");
            b.setPositiveButton("Очистить", new org.telegram.ui.ActionBar.AlertDialog.OnButtonClickListener() {
                @Override
                public void onClick(org.telegram.ui.ActionBar.AlertDialog dialog, int which) {
                    TelegyouDeletedArchive.clear();
                    items = new ArrayList<>();
                    rebuild();
                }
            });
            b.setNegativeButton("Отмена", null);
            showDialog(b.create());
        } catch (Throwable ignored) {
        }
    }
}
