package org.telegram.ui;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import org.json.JSONArray;

public class OfflineDemoActivity extends Activity {
    private static final String PREFS = "nexogram_offline_demo";
    private static final int BG = Color.rgb(15, 19, 29), PANEL = Color.rgb(27, 34, 49),
            ACCENT = Color.rgb(125, 108, 255), TEXT = Color.rgb(244, 246, 255),
            MUTED = Color.rgb(164, 173, 195);
    private String nickname;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        nickname = prefs().getString("nickname", "");
        if (nickname.trim().isEmpty()) showSetup(); else showHome("chats");
    }

    private android.content.SharedPreferences prefs() {
        return getSharedPreferences(PREFS, MODE_PRIVATE);
    }
    private int dp(int n) { return (int)(n * getResources().getDisplayMetrics().density + .5f); }
    private GradientDrawable shape(int color, int radius) {
        GradientDrawable d = new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius)); return d;
    }
    private LinearLayout column() { LinearLayout l = new LinearLayout(this); l.setOrientation(1); return l; }
    private LinearLayout row() { LinearLayout l = new LinearLayout(this); l.setOrientation(0); l.setGravity(Gravity.CENTER_VERTICAL); return l; }
    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD); return t;
    }
    private Button button(String value, Runnable action) {
        Button b = new Button(this); b.setText(value); b.setAllCaps(false); b.setTextColor(TEXT);
        b.setBackground(shape(ACCENT, 14)); b.setOnClickListener(v -> action.run()); return b;
    }
    private LinearLayout card() {
        LinearLayout c = column(); c.setPadding(dp(16), dp(14), dp(16), dp(14)); c.setBackground(shape(PANEL, 18));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2); p.bottomMargin = dp(12); c.setLayoutParams(p); return c;
    }
    private void showSetup() {
        LinearLayout page = column(); page.setGravity(Gravity.CENTER_VERTICAL); page.setPadding(dp(24), dp(28), dp(24), dp(28)); page.setBackgroundColor(BG);
        page.addView(text("NexoGram", 32, TEXT, true));
        TextView subtitle = text("Оффлайн-демо мессенджера", 17, MUTED, false);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2); sp.topMargin = dp(8); page.addView(subtitle, sp);
        EditText input = new EditText(this); input.setSingleLine(true); input.setHint("Ваш ник");
        input.setTextColor(TEXT); input.setHintTextColor(MUTED); input.setTextSize(17); input.setPadding(dp(16), dp(13), dp(16), dp(13)); input.setBackground(shape(PANEL, 14));
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(-1, -2); ip.topMargin = dp(24); page.addView(input, ip);
        Button start = button("Войти в демо", () -> {
            String name = input.getText().toString().trim();
            if (name.length() < 2 || name.length() > 24) { input.setError("Ник: от 2 до 24 символов"); return; }
            nickname = name; prefs().edit().putString("nickname", nickname).apply(); showHome("chats");
        });
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, dp(54)); bp.topMargin = dp(16); page.addView(start, bp);
        page.addView(text("Всё хранится только на этом устройстве. Это демо, оно не подключается к Telegram.", 14, MUTED, false));
        setContentView(page);
    }
    private JSONArray notes() {
        try { return new JSONArray(prefs().getString("notes", "[]")); } catch (Exception e) { return new JSONArray(); }
    }
    private void saveNote(String s) { JSONArray a = notes(); a.put(s); prefs().edit().putString("notes", a.toString()).apply(); }
    private void showHome(String tab) {
        LinearLayout page = column(); page.setBackgroundColor(BG); page.setPadding(dp(18), dp(16), dp(18), dp(8));
        LinearLayout header = row(); header.addView(text("NexoGram", 24, TEXT, true), new LinearLayout.LayoutParams(0, -2, 1));
        TextView badge = text("ОФФЛАЙН", 11, TEXT, true); badge.setPadding(dp(10), dp(6), dp(10), dp(6)); badge.setBackground(shape(ACCENT, 30)); header.addView(badge); page.addView(header);
        page.addView(text("Привет, " + nickname, 14, MUTED, false));
        ScrollView scroll = new ScrollView(this); LinearLayout content = column(); scroll.addView(content); page.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        if ("chats".equals(tab)) {
            content.addView(text("Чаты", 23, TEXT, true));
            LinearLayout chat = card(); chat.addView(text("Заметки", 18, TEXT, true));
            JSONArray a = notes(); for (int i = 0; i < a.length(); i++) chat.addView(text(a.optString(i), 15, MUTED, false));
            EditText note = new EditText(this); note.setSingleLine(true); note.setHint("Новая заметка"); note.setTextColor(TEXT); note.setHintTextColor(MUTED); chat.addView(note);
            chat.addView(button("Сохранить", () -> { String s = note.getText().toString().trim(); if (!s.isEmpty()) saveNote(s); showHome("chats"); }));
            content.addView(chat);
            content.addView(text("Локальный чат-бокс: сообщения никуда не отправляются.", 14, MUTED, false));
        } else if ("gifts".equals(tab)) {
            content.addView(text("Подарки", 23, TEXT, true));
            for (String key : new String[]{"rose", "star", "trophy"}) {
                LinearLayout c = card(); c.addView(text(key + " · " + prefs().getInt(key, 0), 17, TEXT, true));
                c.addView(button("Добавить", () -> { prefs().edit().putInt(key, prefs().getInt(key, 0) + 1).apply(); showHome("gifts"); })); content.addView(c);
            }
        } else {
            content.addView(text("Профиль", 23, TEXT, true));
            LinearLayout c = card(); c.addView(text("Ник: " + nickname, 18, TEXT, true));
            c.addView(text("Всё локально в демо-приложении.", 14, MUTED, false));
            c.addView(button(prefs().getBoolean("premium_demo", false) ? "Демо-Premium: включён" : "Включить демо-Premium", () -> { prefs().edit().putBoolean("premium_demo", !prefs().getBoolean("premium_demo", false)).apply(); showHome("profile"); })); content.addView(c);
            c.addView(button("Изменить ник", this::showSetup));
        }
        LinearLayout nav = row(); nav.setBackground(shape(PANEL, 18));
        for (String[] item : new String[][]{{"Чаты","chats"},{"Подарки","gifts"},{"Профиль","profile"}}) {
            Button b = button(item[0], () -> showHome(item[1])); nav.addView(b, new LinearLayout.LayoutParams(0, dp(48), 1));
        }
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(-1, -2); np.topMargin = dp(8); page.addView(nav, np); setContentView(page);
    }
    @Override public void onBackPressed() { showHome("chats"); }
}