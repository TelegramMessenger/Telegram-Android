package org.telegram.ui;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.telegram.messenger.TelegyouPlugins;
import org.telegram.messenger.browser.Browser;

import java.util.ArrayList;

/**
 * Telegyou + плагины: страница «Плагины».
 * Система плагинов - функция exteraGram (exteraSquad), github.com/exteraSquad/exteraGram, GPL-3.0.
 */
public class TelegyouPluginsFragment extends TelegyouPage {

    private static final int PICK = 7311;

    @Override
    protected String pageTitle() {
        return "Плагины";
    }

    private void add(LinearLayout list, View v, int topDp) {
        LinearLayout.LayoutParams p = TelegyouUi.matchWrap();
        p.topMargin = TelegyouUi.dp(topDp);
        list.addView(v, p);
    }

    private void toast(String s) {
        try {
            Toast.makeText(getParentActivity(), s, Toast.LENGTH_LONG).show();
        } catch (Throwable ignored) {
        }
    }

    private void reload() {
        TelegyouPlugins.reloadAsync(new Runnable() {
            @Override
            public void run() {
                rebuild();
            }
        });
        rebuild();
    }

    private void pickFile() {
        try {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("*/*");
            startActivityForResult(i, PICK);
        } catch (Throwable t) {
            toast("Не удалось открыть выбор файла");
        }
    }

    @Override
    public void onActivityResultFragment(int requestCode, int resultCode, Intent data) {
        super.onActivityResultFragment(requestCode, resultCode, data);
        if (requestCode != PICK || resultCode != Activity.RESULT_OK || data == null || data.getData() == null) {
            return;
        }
        Uri uri = data.getData();
        String name = TelegyouPlugins.install(getParentActivity(), uri);
        if (name == null) {
            toast("Нужен файл .plugin, .py, .elyx или .eaf (до 8 МБ)");
            return;
        }
        toast("Установлен: " + name);
        reload();
    }

    /** Предупреждение про дизайн с тумблером (показывается при включении плагинов). */
    private void showDesignWarning(Context c) {
        org.telegram.ui.Cells.TextCheckCell cell = new org.telegram.ui.Cells.TextCheckCell(c);
        cell.setTextAndCheck("Дизайн Telegyou", org.telegram.messenger.TelegyouExpressive.design(), false);
        cell.setOnClickListener(new android.view.View.OnClickListener() {
            @Override
            public void onClick(android.view.View v) {
                boolean now = !cell.isChecked();
                cell.setChecked(now);
                org.telegram.messenger.TelegyouExpressive.setDesign(now);
            }
        });
        org.telegram.ui.ActionBar.AlertDialog.Builder b = new org.telegram.ui.ActionBar.AlertDialog.Builder(c);
        b.setTitle("Плагины включены");
        b.setMessage("Плагины — это разработка команды exteraGram (exteraSquad). Telegyou поддерживает их формат.\n\nНекоторые плагины могут конфликтовать с нашим дизайном интерфейса. Вы можете отключить наш вид дизайна в любой момент в настройках мода.");
        b.setView(cell);
        b.setPositiveButton("OK", null);
        showDialog(b.create());
        TelegyouPlugins.setWarned();
    }

    @Override
    protected void build(final Context c, LinearLayout list) {
        LinearLayout master = TelegyouUi.card(c);
        master.addView(new TelegyouUi.SwitchRow(c, "Плагины включены", TelegyouPlugins.masterOn() ? "Выключите, чтобы ни один плагин не запускался" : "Сейчас выключены. Включите, чтобы плагины заработали", TelegyouPlugins.masterOn(), new TelegyouUi.OnBool() {
            @Override
            public void on(boolean v) {
                TelegyouPlugins.setMaster(v);
                if (v) {
                    showDesignWarning(c);
                }
                reload();
            }
        }), TelegyouUi.matchWrap());
        add(list, master, 4);
        LinearLayout top = TelegyouUi.card(c);
        top.addView(TelegyouUi.arrowRow(c, "Установить из файла", ".plugin .elyx", new TelegyouUi.OnClick() {
            @Override
            public void run() {
                pickFile();
            }
        }), TelegyouUi.matchWrap());
        top.addView(TelegyouUi.divider(c));
        top.addView(TelegyouUi.arrowRow(c, "Перезапустить плагины", TelegyouPlugins.isLoading() ? "..." : "", new TelegyouUi.OnClick() {
            @Override
            public void run() {
                reload();
            }
        }), TelegyouUi.matchWrap());
        add(list, top, 4);

        String state;
        if (TelegyouPlugins.isLoading()) {
            state = "Загрузка Python...";
        } else if (TelegyouPlugins.lastError().length() > 0) {
            state = "Ошибка движка: " + TelegyouPlugins.lastError();
        } else if (TelegyouPlugins.engine().length() > 0) {
            state = "Движок: " + TelegyouPlugins.engine();
        } else {
            state = "Движок ещё не запускался";
        }
        add(list, TelegyouUi.note(c, state), 10);

        ArrayList<TelegyouPlugins.Info> items = TelegyouPlugins.getList();
        add(list, TelegyouUi.section(c, "Установленные"), 18);
        if (items.isEmpty()) {
            add(list, TelegyouUi.note(c, "Пока пусто. Скачай файл .plugin и нажми «Установить из файла»."), 6);
        } else {
            for (int i = 0; i < items.size(); i++) {
                add(list, pluginCard(c, items.get(i)), 8);
            }
        }

        add(list, TelegyouUi.note(c, "Ставь плагины только от тех, кому доверяешь: плагин работает внутри приложения и видит твои чаты. Установить плагин можно и прямо из чата — просто нажми на файл .plugin. Перехват методов (Xposed) пока не поддерживается, такие плагины могут работать не полностью."), 18);

        LinearLayout credit = TelegyouUi.card(c);
        credit.addView(TelegyouUi.arrowRow(c, "Плагины — функция exteraGram", "exteraSquad", new TelegyouUi.OnClick() {
            @Override
            public void run() {
                Browser.openUrl(getParentActivity(), "https://github.com/exteraSquad/exteraGram");
            }
        }), TelegyouUi.matchWrap());
        add(list, credit, 12);
        add(list, TelegyouUi.note(c, "Код системы плагинов взят из exteraGram (GPL-3.0). Telegyou распространяется под той же лицензией с открытым кодом."), 6);
    }

    private final java.util.HashSet<String> expanded = new java.util.HashSet<>();

    private View pluginCard(final Context c, final TelegyouPlugins.Info p) {
        LinearLayout card = TelegyouUi.card(c);
        String head = (p.author.length() > 0 ? p.author : "") + (p.version.length() > 0 ? "  v" + p.version : "");
        card.addView(new TelegyouUi.SwitchRow(c, p.name, head, !TelegyouPlugins.isDisabled(p.id), new TelegyouUi.OnBool() {
            @Override
            public void on(boolean v) {
                TelegyouPlugins.setEnabled(p.id, v);
                reload();
            }
        }), TelegyouUi.matchWrap());
        LinearLayout info = new LinearLayout(c);
        info.setOrientation(LinearLayout.VERTICAL);
        info.setPadding(TelegyouUi.dp(20), 0, TelegyouUi.dp(18), TelegyouUi.dp(12));
        if (p.error.length() > 0) {
            info.addView(TelegyouUi.text(c, "Ошибка: " + p.error, 13, 0xFFFF8A80, false));
        }
        if (p.description.length() > 0) {
            final boolean open = expanded.contains(p.file);
            android.widget.TextView d = TelegyouUi.text(c, p.description, 14, 0xCCFFFFFF, false);
            if (!open) {
                d.setMaxLines(2);
                d.setEllipsize(android.text.TextUtils.TruncateAt.END);
            }
            info.addView(d);
            if (p.description.length() > 80) {
                android.widget.TextView more = TelegyouUi.text(c, open ? "Свернуть" : "Подробнее", 13, org.telegram.messenger.TelegyouTheme.accent(), true);
                more.setPadding(0, TelegyouUi.dp(4), 0, 0);
                more.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        if (open) {
                            expanded.remove(p.file);
                        } else {
                            expanded.add(p.file);
                        }
                        rebuild();
                    }
                });
                info.addView(more);
            }
        }
        String src = TelegyouPlugins.source(p.file);
        long when = TelegyouPlugins.installedAt(p.file);
        String meta = "ID: " + p.id + "\n" + "Размер: " + TelegyouPlugins.sizeText(p.file)
                + (when > 0 ? "\n" + "Установлен: " + new java.text.SimpleDateFormat("dd.MM.yyyy HH:mm", java.util.Locale.getDefault()).format(new java.util.Date(when)) : "")
                + "\n" + "Откуда: " + (src.length() > 0 ? src : "Из файла")
                + "\n" + "Файл: " + p.file;
        android.widget.TextView m = TelegyouUi.text(c, meta, 12.5f, 0x99FFFFFF, false);
        m.setPadding(0, TelegyouUi.dp(8), 0, 0);
        info.addView(m);
        card.addView(info, TelegyouUi.matchWrap());
        card.addView(TelegyouUi.divider(c));
        LinearLayout btns = new LinearLayout(c);
        btns.setOrientation(LinearLayout.HORIZONTAL);
        btns.setPadding(TelegyouUi.dp(8), TelegyouUi.dp(6), TelegyouUi.dp(8), TelegyouUi.dp(6));
        if (p.enabled) {
            btns.addView(button(c, "Настройки", new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    presentFragment(new Settings(p));
                }
            }), new LinearLayout.LayoutParams(0, TelegyouUi.dp(44), 1f));
        }
        btns.addView(button(c, "Поделиться", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                TelegyouPlugins.share(getParentActivity(), p);
            }
        }), new LinearLayout.LayoutParams(0, TelegyouUi.dp(44), 1f));
        btns.addView(button(c, "Удалить", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                askDelete(p);
            }
        }), new LinearLayout.LayoutParams(0, TelegyouUi.dp(44), 1f));
        card.addView(btns, TelegyouUi.matchWrap());
        return card;
    }

    private static View button(Context c, String text, View.OnClickListener l) {
        android.widget.TextView t = TelegyouUi.text(c, text, 14, org.telegram.messenger.TelegyouTheme.accent(), true);
        t.setGravity(android.view.Gravity.CENTER);
        t.setOnClickListener(l);
        TelegyouUi.press(t);
        return t;
    }

    /** Страница настроек плагина (create_settings). */
    public static class Settings extends TelegyouPage {
        private final TelegyouPlugins.Info p;

        public Settings(TelegyouPlugins.Info p) {
            this.p = p;
        }

        @Override
        protected String pageTitle() {
            return p.name;
        }

        @Override
        protected void build(final Context c, LinearLayout list) {
            org.json.JSONArray a;
            try {
                a = new org.json.JSONArray(TelegyouPlugins.settingsJson(p.id));
            } catch (Throwable t) {
                a = new org.json.JSONArray();
            }
            if (a.length() == 0) {
                list.addView(TelegyouUi.note(c, "У этого плагина нет настроек."));
                return;
            }
            LinearLayout card = null;
            for (int i = 0; i < a.length(); i++) {
                final org.json.JSONObject o = a.optJSONObject(i);
                if (o == null) {
                    continue;
                }
                String type = o.optString("type");
                final String key = o.optString("key");
                if ("header".equals(type)) {
                    list.addView(TelegyouUi.section(c, o.optString("text")));
                    card = null;
                    continue;
                }
                if ("divider".equals(type)) {
                    if (o.optString("text").length() > 0) {
                        list.addView(TelegyouUi.note(c, o.optString("text")));
                    }
                    card = null;
                    continue;
                }
                if (card == null) {
                    card = TelegyouUi.card(c);
                    LinearLayout.LayoutParams lp = TelegyouUi.matchWrap();
                    lp.topMargin = TelegyouUi.dp(6);
                    list.addView(card, lp);
                } else {
                    card.addView(TelegyouUi.divider(c));
                }
                if ("switch".equals(type)) {
                    card.addView(new TelegyouUi.SwitchRow(c, o.optString("text"), o.optString("subtext"), o.optBoolean("value"), new TelegyouUi.OnBool() {
                        @Override
                        public void on(boolean v) {
                            TelegyouPlugins.setSetting(p.id, key, v ? "true" : "false");
                        }
                    }), TelegyouUi.matchWrap());
                } else if ("selector".equals(type)) {
                    final org.json.JSONArray items = o.optJSONArray("items");
                    final int cur = o.optInt("value", 0);
                    String val = items != null && cur >= 0 && cur < items.length() ? items.optString(cur) : "";
                    card.addView(TelegyouUi.arrowRow(c, o.optString("text"), val, new TelegyouUi.OnClick() {
                        @Override
                        public void run() {
                            if (items == null) {
                                return;
                            }
                            CharSequence[] arr = new CharSequence[items.length()];
                            for (int k = 0; k < arr.length; k++) {
                                arr[k] = items.optString(k);
                            }
                            org.telegram.ui.ActionBar.AlertDialog.Builder b = new org.telegram.ui.ActionBar.AlertDialog.Builder(getParentActivity());
                            b.setTitle(o.optString("text"));
                            b.setItems(arr, (dialog, which) -> {
                                TelegyouPlugins.setSetting(p.id, key, String.valueOf(which));
                                rebuild();
                            });
                            showDialog(b.create());
                        }
                    }));
                } else if ("input".equals(type)) {
                    final String val = o.optString("value");
                    card.addView(TelegyouUi.arrowRow(c, o.optString("text"), val.length() > 18 ? val.substring(0, 18) + "…" : val, new TelegyouUi.OnClick() {
                        @Override
                        public void run() {
                            final android.widget.EditText e = new android.widget.EditText(getParentActivity());
                            e.setText(val);
                            org.telegram.ui.ActionBar.AlertDialog.Builder b = new org.telegram.ui.ActionBar.AlertDialog.Builder(getParentActivity());
                            b.setTitle(o.optString("text"));
                            b.setView(e);
                            b.setPositiveButton("OK", (dialog, which) -> {
                                TelegyouPlugins.setSetting(p.id, key, org.json.JSONObject.quote(e.getText().toString()));
                                rebuild();
                            });
                            b.setNegativeButton("Отмена", null);
                            showDialog(b.create());
                        }
                    }));
                } else {
                    final int idx = o.optInt("i");
                    if (o.optBoolean("clickable")) {
                        card.addView(TelegyouUi.arrowRow(c, o.optString("text"), null, new TelegyouUi.OnClick() {
                            @Override
                            public void run() {
                                TelegyouPlugins.clickSetting(p.id, idx);
                            }
                        }));
                    } else {
                        android.widget.TextView t = TelegyouUi.text(c, o.optString("text"), 15, o.optBoolean("red") ? 0xFFFF8A80 : 0xE6FFFFFF, false);
                        t.setPadding(TelegyouUi.dp(20), TelegyouUi.dp(14), TelegyouUi.dp(18), TelegyouUi.dp(14));
                        card.addView(t);
                    }
                }
            }
        }
    }

    private void askDelete(final TelegyouPlugins.Info p) {
        try {
            org.telegram.ui.ActionBar.AlertDialog.Builder b = new org.telegram.ui.ActionBar.AlertDialog.Builder(getParentActivity());
            b.setTitle("Удалить плагин?");
            b.setMessage(p.name);
            b.setPositiveButton("Удалить", new org.telegram.ui.ActionBar.AlertDialog.OnButtonClickListener() {
                @Override
                public void onClick(org.telegram.ui.ActionBar.AlertDialog dialog, int which) {
                    TelegyouPlugins.delete(p.file);
                    reload();
                }
            });
            b.setNegativeButton("Отмена", null);
            showDialog(b.create());
        } catch (Throwable ignored) {
        }
    }
}
