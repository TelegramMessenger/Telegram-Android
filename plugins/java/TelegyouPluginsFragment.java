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
        b.setMessage("Некоторые плагины могут конфликтовать с нашим дизайном интерфейса. Вы можете отключить наш вид дизайна в любой момент в настройках мода.");
        b.setView(cell);
        b.setPositiveButton("OK", null);
        showDialog(b.create());
        TelegyouPlugins.setWarned();
    }

    @Override
    protected void build(final Context c, LinearLayout list) {
        LinearLayout master = TelegyouUi.card(c);
        master.addView(new TelegyouUi.SwitchRow(c, "Плагины включены", "Выключите, чтобы ни один плагин не запускался", TelegyouPlugins.masterOn(), new TelegyouUi.OnBool() {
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
        if (!TelegyouPlugins.warned()) {
            TelegyouPlugins.setWarned();
            org.telegram.messenger.AndroidUtilities.runOnUIThread(new Runnable() {
                @Override
                public void run() {
                    if (getParentActivity() != null) {
                        showDesignWarning(getParentActivity());
                    }
                }
            }, 400);
        }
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
            LinearLayout card = TelegyouUi.card(c);
            for (int i = 0; i < items.size(); i++) {
                final TelegyouPlugins.Info p = items.get(i);
                if (i > 0) {
                    card.addView(TelegyouUi.divider(c));
                }
                String sub = (p.author.length() > 0 ? p.author : "") + (p.version.length() > 0 ? "  v" + p.version : "");
                if (p.error.length() > 0) {
                    sub = "Ошибка: " + p.error;
                } else if (p.description.length() > 0) {
                    sub = sub.length() > 0 ? sub + "\n" + p.description : p.description;
                }
                TelegyouUi.SwitchRow row = new TelegyouUi.SwitchRow(c, p.name, sub, !TelegyouPlugins.isDisabled(p.id), new TelegyouUi.OnBool() {
                    @Override
                    public void on(boolean v) {
                        TelegyouPlugins.setEnabled(p.id, v);
                        reload();
                    }
                });
                row.setOnLongClickListener(new View.OnLongClickListener() {
                    @Override
                    public boolean onLongClick(View v) {
                        askDelete(p);
                        return true;
                    }
                });
                card.addView(row, TelegyouUi.matchWrap());
            }
            add(list, card, 6);
            add(list, TelegyouUi.note(c, "Удерживай плагин, чтобы удалить."), 6);
        }

        add(list, TelegyouUi.note(c, "Ставь плагины только от тех, кому доверяешь: плагин работает внутри приложения и видит твои чаты. Сейчас готов первый этап: загрузка и включение плагинов. Хуки и меню появятся в следующих версиях."), 18);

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
