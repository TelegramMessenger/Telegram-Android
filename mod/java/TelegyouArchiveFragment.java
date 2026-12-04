package org.telegram.ui;

import android.content.Context;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONObject;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.TelegyouDeletedArchive;
import org.telegram.messenger.TelegyouTheme;
import org.telegram.messenger.Utilities;

import java.util.ArrayList;

/** Telegyou: архив удалённых и изменённых сообщений. */
public class TelegyouArchiveFragment extends TelegyouPage {

    private ArrayList<JSONObject> items;
    private String filter = "all";

    @Override
    protected String pageTitle() {
        return "Архив удалённых и изменений";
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

    private boolean match(JSONObject o) {
        if ("all".equals(filter)) {
            return true;
        }
        if ("edited".equals(filter)) {
            return o.optInt("edited", 0) != 0;
        }
        if ("photo".equals(filter)) {
            return "photo".equals(o.optString("media"));
        }
        if ("text".equals(filter)) {
            String m = o.optString("media");
            return m.length() == 0;
        }
        return true;
    }

    private View chip(Context c, String id, String label, boolean on) {
        TextView t = TelegyouUi.text(c, label, 15, on ? TelegyouTheme.onAccent() : Color.WHITE, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(TelegyouUi.dp(16), TelegyouUi.dp(11), TelegyouUi.dp(16), TelegyouUi.dp(11));
        t.setBackground(on ? TelegyouUi.accentGrad(20) : TelegyouUi.round(0x1AFFFFFF, 20));
        final String fid = id;
        t.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                TelegyouUi.tick(v);
                filter = fid;
                rebuild();
            }
        });
        TelegyouUi.press(t);
        return t;
    }

    private static int activeAccounts() {
        try {
            return org.telegram.messenger.UserConfig.getActivatedAccountsCount();
        } catch (Throwable t) {
            return 1;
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
        add(list, TelegyouUi.note(c, "Здесь хранится копия всего, что удалили или изменили собеседники: текст и уже скачанные фото, видео, голосовые и кружки. Копия не пропадает, даже если очистить кэш Telegyou. Нажми на запись, чтобы открыть чат."), 4);

        // фильтры
        LinearLayout chips = new LinearLayout(c);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        chips.setPadding(TelegyouUi.dp(4), TelegyouUi.dp(4), TelegyouUi.dp(4), TelegyouUi.dp(4));
        for (String[] ch : new String[][]{{"all", "Все"}, {"photo", "Фото"}, {"text", "Текст"}, {"edited", "Изменённые"}}) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = TelegyouUi.dp(6);
            chips.addView(chip(c, ch[0], ch[1], filter.equals(ch[0])), lp);
        }
        LinearLayout cardFilters = TelegyouUi.card(c);
        cardFilters.addView(chips);
        add(list, cardFilters, 8);

        ArrayList<JSONObject> shown = new ArrayList<>();
        for (JSONObject o : items) {
            if (match(o)) {
                shown.add(o);
            }
        }
        if (shown.isEmpty()) {
            add(list, TelegyouUi.note(c, "По этому фильтру пусто."), 14);
            return;
        }
        LinearLayout card = TelegyouUi.card(c);
        boolean multi = activeAccounts() > 1;
        for (int i = 0; i < shown.size(); i++) {
            final JSONObject o = shown.get(i);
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
            if (multi) {
                String acc = o.optString("acc_name");
                if (acc.length() == 0) {
                    acc = "аккаунт " + o.optInt("acc");
                }
                head += "  ·  сохранено с " + acc;
            }
            row.addView(TelegyouUi.text(c, head, 15, Color.WHITE, true));
            String body = o.optString("text");
            String media = mediaLabel(o.optString("media"));
            if (o.optInt("edited", 0) != 0) {
                body = "[изменено] " + body;
            }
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
            b.setMessage("Копии удалённых и изменённых сообщений и файлов будут стёрты. Пометки в чатах останутся.");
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
