package org.telegram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.telegram.messenger.R;
import org.telegram.messenger.UserObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;

/**
 * NEXGRAM Hub 2.0.
 * Store, profile cosmetics, collectibles and plugin toggles are local previews.
 * No server-side purchases, Telegram Stars transactions or third-party code execution.
 */
public class NexgramHubActivity extends BaseFragment {
    private static final int TAB_HOME = 0, TAB_GIFTS = 1, TAB_PROFILE = 2, TAB_PLUGINS = 3, TAB_COLLECTION = 4, TAB_APPEARANCE = 5;
    private static final String PREFS = "nexgram_local_wallet";
    private SharedPreferences prefs;
    private long userId;
    private int selectedTab = TAB_HOME;
    private LinearLayout root, content, nav;
    private TextView balanceView;
    private final String[] tabNames = {"Обзор", "Подарки", "Профиль", "Плагины", "Коллекция", "Вид"};

    private String key(String suffix) { return "user_" + userId + "_" + suffix; }
    private long balance() { return prefs.getLong(key("balance"), 0); }
    private Set<String> owned() { return new HashSet<>(prefs.getStringSet(key("collectibles"), new HashSet<>())); }
    private Set<String> enabledPlugins() {
        if (!prefs.contains(key("plugins"))) {
            return new HashSet<>(java.util.Arrays.asList("nex.profile.effects", "nex.gift.shelf"));
        }
        return new HashSet<>(prefs.getStringSet(key("plugins"), new HashSet<>()));
    }

    @Override
    public View createView(Context context) {
        actionBar.setTitle("NEXGRAM Hub");
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        userId = getUserConfig().getClientUserId();
        prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);

        ScrollView scroll = new ScrollView(context);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundWhite));
        root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(14), dp(16), dp(28));
        scroll.addView(root, new ScrollView.LayoutParams(-1, -2));

        TLRPC.User user = getUserConfig().getCurrentUser();
        String account = user == null ? "Telegram не подключён" : UserObject.getUserName(user);
        addHero(context, account);
        nav = new LinearLayout(context);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setPadding(0, dp(14), 0, dp(8));
        root.addView(nav, matchWrap());
        content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        root.addView(content, matchWrap());
        render(context);
        fragmentView = scroll;
        return fragmentView;
    }

    private void addHero(Context c, String account) {
        LinearLayout hero = new LinearLayout(c);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setPadding(dp(18), dp(18), dp(18), dp(18));
        hero.setBackground(gradient(0xFF152A48, 0xFF315C91, 20));
        TextView eyebrow = text(c, "N E X G R A M   /   ECOSYSTEM", 11, 0xFFB7D7FF, true);
        hero.addView(eyebrow, matchWrap());
        TextView title = text(c, "Твой цифровой мир", 25, 0xFFFFFFFF, true);
        LinearLayout.LayoutParams tp = matchWrap(); tp.topMargin = dp(8); hero.addView(title, tp);
        TextView subtitle = text(c, account + "  ·  NEX Hub 2.0", 13, 0xFFDCE9FA, false);
        LinearLayout.LayoutParams sp = matchWrap(); sp.topMargin = dp(5); hero.addView(subtitle, sp);
        LinearLayout.LayoutParams hp = matchWrap(); hp.bottomMargin = dp(5); root.addView(hero, hp);
    }

    private void render(Context c) {
        nav.removeAllViews();
        for (int i = 0; i < tabNames.length; i++) {
            final int tab = i;
            TextView item = text(c, tabNames[i], 11, selectedTab == i ? 0xFFFFFFFF : Theme.getColor(Theme.key_windowBackgroundWhiteGrayText2), true);
            item.setGravity(Gravity.CENTER);
            item.setPadding(dp(8), dp(11), dp(8), dp(11));
            item.setBackground(gradient(selectedTab == i ? 0xFF246B86 : 0xFFE9EEF4, selectedTab == i ? 0xFF246B86 : 0xFFE9EEF4, 12));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
            lp.setMargins(dp(2), 0, dp(2), 0);
            nav.addView(item, lp);
            item.setOnClickListener(v -> { selectedTab = tab; render(c); });
        }
        content.removeAllViews();
        switch (selectedTab) {
            case TAB_GIFTS: gifts(c); break;
            case TAB_PROFILE: profile(c); break;
            case TAB_PLUGINS: plugins(c); break;
            case TAB_COLLECTION: collection(c); break;
            case TAB_APPEARANCE: appearance(c); break;
            default: home(c);
        }
    }

    private void home(Context c) {
        balanceView = text(c, formatNex(balance()), 30, Theme.getColor(Theme.key_windowBackgroundWhiteBlackText), true);
        panel(c, "NEX WALLET", balanceView, "Тестовый баланс на этом устройстве. Он пока не синхронизируется с другими устройствами.");
        section(c, "Telegram Stars");
        action(c, "⭐  Подарить Telegram Stars", "Открыть официальный выбор получателя и оплату Telegram", 0xFFE0A21B,
                () -> org.telegram.ui.Gifts.GiftRecipientSheet.openStars(null));
        action(c, "Баланс и история Stars", "Штатный экран Telegram Stars", 0xFFE0A21B,
                () -> presentFragment(new org.telegram.ui.Stars.StarsIntroActivity()));
        section(c, "Быстрый доступ");
        action(c, "🎁  Магазин подарков", "Коллекционные предметы и подарки для профиля", 0xFF8A5AD6, () -> go(c, TAB_GIFTS));
        action(c, "✨  Оформление профиля", "Баннеры, рамки и визуальные темы", 0xFF2878B8, () -> go(c, TAB_PROFILE));
        action(c, "🧩  Менеджер плагинов", "Встроенные расширения и статус совместимости", 0xFF168B78, () -> go(c, TAB_PLUGINS));
        action(c, "🖼️  Моя коллекция", "Твои предметы и выбранные украшения", 0xFFB07832, () -> go(c, TAB_COLLECTION));
        panel(c, "TELEGRAM CORE", text(c, "Аккаунт и чаты работают через Telegram", 16, Theme.getColor(Theme.key_windowBackgroundWhiteBlackText), true),
                "NEXGRAM добавляет собственные экраны поверх Telegram. Сообщения и авторизация остаются у Telegram.");
        action(c, "Developer tools", "Локальные тестовые инструменты", 0xFF65758B, () -> developer(c));
    }

    private void appearance(Context c) {
        section(c, "NEXGRAM APPEARANCE");
        panel(c, "ТВОЙ СТИЛЬ", text(c, "Оформи NEXGRAM под себя", 20,
                Theme.getColor(Theme.key_windowBackgroundWhiteBlackText), true),
                "Настоящие системные темы и обои Telegram — не демо-переключатели. Изменения применяются к интерфейсу клиента и чатам.");
        action(c, "🎨  Цветовая тема и акценты", "Цвета приложения, оформление и редактор темы",
                0xFF5266C8, () -> presentFragment(new ThemeActivity(ThemeActivity.THEME_TYPE_BASIC)));
        action(c, "🌙  Ночная тема", "Тёмное оформление и параметры автоматического переключения",
                0xFF34456F, () -> presentFragment(new ThemeActivity(ThemeActivity.THEME_TYPE_NIGHT)));
        action(c, "🖼️  Обои чатов", "Выбрать фон переписки, цвет или изображение",
                0xFF237F91, () -> presentFragment(new WallpapersListActivity(WallpapersListActivity.TYPE_ALL, 0)));
        action(c, "✨  Дополнительные параметры", "Размер текста, вид списка и другие настройки оформления",
                0xFF7C579D, () -> presentFragment(new ThemeActivity(ThemeActivity.THEME_TYPE_BASIC)));
        textLine(c, "Поддерживаются штатные механизмы Telegram для тем и фонов. Выбранные обои и цветовые настройки сохраняются средствами клиента.");
    }

    private void gifts(Context c) {
        section(c, "NEX Gifts Store");
        TextView info = text(c, "Подарки можно примерить и добавить в локальную коллекцию. Реальная отправка другому пользователю и оплата Stars пока не подключены.", 13, Theme.getColor(Theme.key_windowBackgroundWhiteGrayText2), false);
        addGap(c, info, 8);
        gift(c, "🌌", "Nebula Core", "Легендарный · Анимированный космический артефакт", 450, 0xFF6047A8);
        gift(c, "🐉", "Cyber Dragon", "Эпический · Дракон NEXGRAM", 300, 0xFF247D91);
        gift(c, "💎", "Crystal Drop", "Редкий · Кристалл коллекционера", 180, 0xFF3977B8);
        gift(c, "🌿", "Pixel Sprout", "Обычный · Маленький талисман", 75, 0xFF438B63);
        gift(c, "👑", "NEX Crown", "Эпический · Корона для витрины профиля", 350, 0xFF9A6B25);
    }

    private void gift(Context c, String emoji, String name, String description, long price, int color) {
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(13), dp(13), dp(13), dp(13));
        card.setBackground(gradient(color, darken(color), 16));
        TextView art = text(c, emoji, 34, 0xFFFFFFFF, true);
        art.setGravity(Gravity.CENTER);
        card.addView(art, new LinearLayout.LayoutParams(dp(54), dp(60)));
        LinearLayout details = new LinearLayout(c); details.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(0, -2, 1); dl.leftMargin = dp(10);
        card.addView(details, dl);
        details.addView(text(c, name, 16, 0xFFFFFFFF, true), matchWrap());
        TextView desc = text(c, description, 11, 0xFFE6EAF0, false);
        LinearLayout.LayoutParams dlp = matchWrap(); dlp.topMargin = dp(4); details.addView(desc, dlp);
        TextView buy = text(c, price + " NEX", 12, 0xFFFFFFFF, true);
        buy.setGravity(Gravity.CENTER);
        buy.setPadding(dp(10), dp(10), dp(10), dp(10));
        buy.setBackground(gradient(0x33222222, 0x33222222, 10));
        card.addView(buy, new LinearLayout.LayoutParams(-2, -2));
        buy.setOnClickListener(v -> buyGift(c, name, price));
        LinearLayout.LayoutParams cp = matchWrap(); cp.topMargin = dp(9); content.addView(card, cp);
    }

    private void buyGift(Context c, String name, long price) {
        if (owned().contains(name)) { toast(c, "Этот предмет уже есть в коллекции"); return; }
        if (balance() < price) { toast(c, "Не хватает NEX. Баланс: " + formatNex(balance())); return; }
        new AlertDialog.Builder(c).setTitle("Добавить подарок?")
                .setMessage(name + " · " + price + " NEX\nПокупка действует только в локальном демо.")
                .setNegativeButton("Отмена", null).setPositiveButton("Купить", (d, w) -> {
                    Set<String> items = owned(); items.add(name);
                    prefs.edit().putLong(key("balance"), balance() - price).putStringSet(key("collectibles"), items).apply();
                    toast(c, "Подарок добавлен в коллекцию"); render(c);
                }).show();
    }

    private void profile(Context c) {
        section(c, "Profile Studio");
        panel(c, "ПРЕДПРОСМОТР", text(c, prefs.getString(key("profile_title"), "NEXGRAM MEMBER"), 20, 0xFFFFFFFF, true),
                "Выбранная тема: " + prefs.getString(key("profile_theme"), "Midnight"));
        action(c, "Изменить подпись профиля", "Локальная подпись в NEXGRAM Studio", 0xFF315F9C, () -> {
            EditText input = new EditText(c); input.setSingleLine(true); input.setHint("Например, NEXGRAM creator");
            input.setText(prefs.getString(key("profile_title"), "NEXGRAM MEMBER"));
            new AlertDialog.Builder(c).setTitle("Подпись профиля").setView(input)
                    .setNegativeButton("Отмена", null).setPositiveButton("Сохранить", (d,w) -> {
                        String value = input.getText().toString().trim();
                        if (!value.isEmpty()) prefs.edit().putString(key("profile_title"), value).apply();
                        render(c);
                    }).show();
        });
        theme(c, "Midnight", "🌙", 0xFF17263F, 0);
        theme(c, "Aurora", "🌈", 0xFF286D75, 120);
        theme(c, "Sunset", "🌅", 0xFF9A4F55, 180);
        theme(c, "Royal", "👑", 0xFF64428D, 250);
        textLine(c, "Темы меняют оформление карточки-предпросмотра. Интеграция оформления в настоящий экран профиля — следующий этап.");
    }

    private void theme(Context c, String name, String emoji, int color, long price) {
        action(c, emoji + "  " + name + (price == 0 ? " · Бесплатно" : " · " + price + " NEX"),
                "Выбрать тему профиля", color, () -> {
                    Set<String> bought = new HashSet<>(prefs.getStringSet(key("themes"), new HashSet<>()));
                    String current = prefs.getString(key("profile_theme"), "Midnight");
                    if (!"Midnight".equals(current)) bought.add(current);
                    prefs.edit().putStringSet(key("themes"), bought).apply();
                    if (price > 0 && !bought.contains(name)) {
                        if (balance() < price) { toast(c, "Не хватает NEX"); return; }
                        new AlertDialog.Builder(c).setTitle("Открыть тему " + name + "?")
                                .setMessage(price + " NEX · локальный демо-магазин")
                                .setNegativeButton("Отмена", null).setPositiveButton("Открыть", (d,w) -> {
                                    bought.add(name);
                                    prefs.edit().putLong(key("balance"), balance()-price).putStringSet(key("themes"), bought)
                                            .putString(key("profile_theme"), name).apply();
                                    render(c);
                                }).show();
                    } else { prefs.edit().putString(key("profile_theme"), name).apply(); render(c); }
                });
    }

    private void plugins(Context c) {
        section(c, "NEXGRAM Extensions");
        panel(c, "AyuGram / ExteraGram inspired", text(c, "Центр приватности и управления", 18,
                Theme.getColor(Theme.key_windowBackgroundWhiteBlackText), true),
                "Добавлены быстрые переходы к реальным системным настройкам Telegram. Это не поддельные переключатели: каждый пункт открывает соответствующий экран клиента.");

        section(c, "Приватность и контроль");
        action(c, "👻  Приватность и безопасность", "Кто видит номер, время активности, фото профиля и кто может звонить",
                0xFF6754A5, () -> presentFragment(new PrivacySettingsActivity()));
        action(c, "🛡️  Данные и разрешения", "Управление сессиями, безопасностью и связанными параметрами аккаунта",
                0xFF3977A8, () -> presentFragment(new PrivacySettingsActivity()));

        section(c, "Медиа и хранилище");
        action(c, "📦  Загрузки и хранилище", "Автозагрузка, использование памяти и сохранение медиа",
                0xFF248777, () -> presentFragment(new DataSettingsActivity()));
        action(c, "🖼️  Темы и обои чатов", "Открыть редактор оформления и каталог фонов",
                0xFF8A5AA6, () -> presentFragment(new WallpapersListActivity(WallpapersListActivity.TYPE_ALL, 0)));

        section(c, "Встроенные модули NEXGRAM");
        textLine(c, "Эти переключатели пока управляют только локальными демонстрационными настройками. Они не загружают сторонний код и не являются совместимым ExteraGram Plugin SDK.");
        plugin(c, "nex.profile.effects", "Profile Effects", "Дополнительные визуальные эффекты профиля");
        plugin(c, "nex.gift.shelf", "Gift Shelf", "Витрина коллекционных подарков");
        plugin(c, "nex.chat.tools", "Chat Tools", "Быстрые инструменты интерфейса чатов");
        plugin(c, "nex.media.lab", "Media Lab", "Экспериментальные медиа-настройки");
        panel(c, "EXTERAGRAM COMPATIBILITY", text(c, "Manifest bridge · planned", 16, Theme.getColor(Theme.key_windowBackgroundWhiteBlackText), true),
                "Совместимость с ExteraGram требует отдельного адаптера под их реальный API. Сейчас есть только реестр встроенных модулей NEXGRAM — сторонние ExteraGram-плагины пока не запускаются.");
    }

    private void plugin(Context c, String id, String name, String desc) {
        boolean enabled = enabledPlugins().contains(id);
        LinearLayout row = new LinearLayout(c); row.setOrientation(LinearLayout.HORIZONTAL); row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(13), dp(12), dp(13), dp(12)); row.setBackground(rounded(Theme.getColor(Theme.key_windowBackgroundWhite), 14, 0x22000000));
        LinearLayout labels = new LinearLayout(c); labels.setOrientation(LinearLayout.VERTICAL);
        row.addView(labels, new LinearLayout.LayoutParams(0, -2, 1));
        labels.addView(text(c, name, 15, Theme.getColor(Theme.key_windowBackgroundWhiteBlackText), true), matchWrap());
        TextView sub = text(c, id + " · " + desc, 11, Theme.getColor(Theme.key_windowBackgroundWhiteGrayText2), false);
        LinearLayout.LayoutParams sl = matchWrap(); sl.topMargin = dp(4); labels.addView(sub, sl);
        TextView toggle = text(c, enabled ? "ВКЛ" : "ВЫКЛ", 11, 0xFFFFFFFF, true);
        toggle.setGravity(Gravity.CENTER); toggle.setPadding(dp(12), dp(9), dp(12), dp(9));
        toggle.setBackground(gradient(enabled ? 0xFF218B75 : 0xFF7C8795, enabled ? 0xFF218B75 : 0xFF7C8795, 10));
        row.addView(toggle);
        toggle.setOnClickListener(v -> {
            Set<String> set = enabledPlugins();
            if (enabled) set.remove(id); else set.add(id);
            prefs.edit().putStringSet(key("plugins"), set).apply(); render(c);
        });
        LinearLayout.LayoutParams rp = matchWrap(); rp.topMargin = dp(8); content.addView(row, rp);
    }

    private void collection(Context c) {
        section(c, "NEXGRAM Gift Showcase");
        textLine(c, "Твоя личная витрина подарков NEXGRAM. Она видна только внутри этого клиента и не меняет профиль Telegram.");
        Set<String> items = owned();
        if (items.isEmpty()) {
            panel(c, "YOUR SHOWCASE", text(c, "Здесь появятся твои подарки ✨", 18, Theme.getColor(Theme.key_windowBackgroundWhiteBlackText), true),
                    "Открой NEX Gifts и собери первую коллекцию.");
            action(c, "Открыть NEX Gifts", "Перейти в каталог подарков", 0xFF7651AD, () -> go(c, TAB_GIFTS));
            return;
        }
        String[][] catalog = {
            {"nex_fox", "NEX Fox", "🦊", "Редкий"},
            {"cyber_cat", "Cyber Cat", "🐱", "Эпический"},
            {"nex_bot", "NEX Bot", "🤖", "Эпический"},
            {"crystal_dragon", "Crystal Dragon", "🐉", "Легендарный"}
        };
        for (String[] gift : catalog) {
            if (!items.contains(gift[0])) continue;
            LinearLayout card = new LinearLayout(c);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(dp(14), dp(13), dp(14), dp(13));
            card.setBackground(gradient(0xFF1C3154, 0xFF493A83, 16));
            TextView art = text(c, gift[2], 34, 0xFFFFFFFF, true);
            art.setGravity(Gravity.CENTER);
            card.addView(art, new LinearLayout.LayoutParams(dp(58), dp(58)));
            LinearLayout details = new LinearLayout(c);
            details.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
            lp.leftMargin = dp(12);
            card.addView(details, lp);
            details.addView(text(c, gift[1], 16, 0xFFFFFFFF, true), matchWrap());
            TextView rarity = text(c, "✦ " + gift[3] + " · NEXGRAM collectible", 11, 0xFFD8E2F8, false);
            LinearLayout.LayoutParams rp = matchWrap(); rp.topMargin = dp(5); details.addView(rarity, rp);
            LinearLayout.LayoutParams cp = matchWrap(); cp.bottomMargin = dp(9); content.addView(card, cp);
        }
        textLine(c, "Это коллекционные цифровые предметы NEXGRAM, а не блокчейн-NFT и не официальные Telegram Gifts.");
    }

    private void developer(Context c) {
        EditText input = new EditText(c); input.setSingleLine(true); input.setInputType(InputType.TYPE_CLASS_NUMBER); input.setHint("Количество NEX");
        new AlertDialog.Builder(c).setTitle("Локальная выдача NEX").setMessage("Только для тестирования на этом устройстве.")
                .setView(input).setNegativeButton("Отмена", null).setPositiveButton("Выдать", (d,w) -> {
                    try {
                        long amount = Long.parseLong(input.getText().toString().trim());
                        if (amount < 1 || amount > 1000000000L || balance() > Long.MAX_VALUE-amount) { toast(c, "Недопустимая сумма"); return; }
                        prefs.edit().putLong(key("balance"), balance()+amount).apply(); render(c); toast(c, "+"+amount+" NEX локально");
                    } catch (Exception e) { toast(c, "Введи целое число"); }
                }).show();
    }

    private void go(Context c, int tab) { selectedTab = tab; render(c); }
    private void panel(Context c, String label, View title, String desc) {
        LinearLayout box = new LinearLayout(c); box.setOrientation(LinearLayout.VERTICAL); box.setPadding(dp(15), dp(14), dp(15), dp(14));
        box.setBackground(rounded(Theme.getColor(Theme.key_windowBackgroundWhite), 16, 0x22000000));
        box.addView(text(c, label, 10, 0xFF218B91, true), matchWrap());
        LinearLayout.LayoutParams tp = matchWrap(); tp.topMargin = dp(7); box.addView(title, tp);
        TextView d = text(c, desc, 12, Theme.getColor(Theme.key_windowBackgroundWhiteGrayText2), false);
        LinearLayout.LayoutParams dpv = matchWrap(); dpv.topMargin = dp(6); box.addView(d, dpv);
        addGap(c, box, 9);
    }
    private void action(Context c, String title, String desc, int color, Runnable run) {
        LinearLayout row = new LinearLayout(c); row.setOrientation(LinearLayout.VERTICAL); row.setPadding(dp(14), dp(13), dp(14), dp(13));
        row.setBackground(rounded(Theme.getColor(Theme.key_windowBackgroundWhite), 14, 0x22000000));
        row.addView(text(c, title, 15, Theme.getColor(Theme.key_windowBackgroundWhiteBlackText), true), matchWrap());
        TextView d = text(c, desc, 12, Theme.getColor(Theme.key_windowBackgroundWhiteGrayText2), false);
        LinearLayout.LayoutParams p = matchWrap(); p.topMargin = dp(4); row.addView(d, p);
        row.setOnClickListener(v -> run.run());
        addGap(c, row, 8);
    }
    private TextView section(Context c, String title) {
        TextView t = text(c, title, 20, Theme.getColor(Theme.key_windowBackgroundWhiteBlackText), true);
        addGap(c, t, 8); return t;
    }
    private void textLine(Context c, String value) {
        TextView t = text(c, value, 12, Theme.getColor(Theme.key_windowBackgroundWhiteGrayText2), false);
        addGap(c, t, 10);
    }
    private void addGap(Context c, View v, int bottom) {
        LinearLayout.LayoutParams p = matchWrap(); p.bottomMargin = dp(bottom); content.addView(v, p);
    }
    private static TextView text(Context c, String value, int size, int color, boolean bold) {
        TextView v = new TextView(c); v.setText(value); v.setTextSize(size); v.setTextColor(color);
        if (bold) v.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return v;
    }
    private static LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
    }
    private static GradientDrawable rounded(int color, int radius, int stroke) {
        GradientDrawable d = new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius));
        if (stroke != 0) d.setStroke(dp(1), stroke); return d;
    }
    private static GradientDrawable gradient(int start, int end, int radius) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{start,end});
        d.setCornerRadius(dp(radius)); return d;
    }
    private static int darken(int color) {
        return android.graphics.Color.rgb((int)(android.graphics.Color.red(color)*0.72f),
                (int)(android.graphics.Color.green(color)*0.72f), (int)(android.graphics.Color.blue(color)*0.72f));
    }
    private static String formatNex(long n) { return String.format(java.util.Locale.US, "%,d NEX", n); }
    private static void toast(Context c, String message) { Toast.makeText(c, message, Toast.LENGTH_SHORT).show(); }
}
