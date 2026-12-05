package org.telegram.ui;

import android.content.Context;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.GhostMode;
import org.telegram.messenger.TelegyouDesignSwitch;
import org.telegram.messenger.TelegyouTheme;
import org.telegram.messenger.browser.Browser;

/** Главная страница настроек мода Telegyou — сгруппированные блоки. */
public class TelegyouSettingsFragment extends TelegyouPage {

    private static final String CHANNEL = "https://t.me/telegyoumod";
    private static final String[] GHOST_KEYS = {"no_online", "no_typing", "no_stories", "no_read"};

    private int taps = 0;
    private long lastTap = 0;
    private TelegyouPlaneView plane;

    @Override
    protected String pageTitle() {
        return null;
    }

    private int ghostCount() {
        int n = 0;
        for (int i = 0; i < GHOST_KEYS.length; i++) {
            if (GhostMode.get(GHOST_KEYS[i])) {
                n++;
            }
        }
        return n;
    }

    private LinearLayout tile(Context c, String icon, String title, String sub, final TelegyouUi.OnClick click) {
        LinearLayout t = new LinearLayout(c);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setPadding(TelegyouUi.dp(18), TelegyouUi.dp(18), TelegyouUi.dp(14), TelegyouUi.dp(18));
        t.setBackground(TelegyouUi.glass(26));
        t.addView(TelegyouUi.iconBox(c, icon, 46));
        TextView tt = TelegyouUi.text(c, title, 18, Color.WHITE, true);
        LinearLayout.LayoutParams tl = TelegyouUi.matchWrap();
        tl.topMargin = TelegyouUi.dp(26);
        t.addView(tt, tl);
        TextView ts = TelegyouUi.text(c, sub, 13.5f, 0x99FFFFFF, false);
        LinearLayout.LayoutParams sl = TelegyouUi.matchWrap();
        sl.topMargin = TelegyouUi.dp(5);
        t.addView(ts, sl);
        t.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                TelegyouUi.tick(v);
                click.run();
            }
        });
        TelegyouUi.press(t);
        return t;
    }

    private LinearLayout row2(Context c, View a, View b) {
        LinearLayout r = new LinearLayout(c);
        r.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        ap.rightMargin = TelegyouUi.dp(6);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        bp.leftMargin = TelegyouUi.dp(6);
        r.addView(a, ap);
        r.addView(b, bp);
        LinearLayout.LayoutParams rp = TelegyouUi.matchWrap();
        rp.leftMargin = TelegyouUi.dp(16);
        rp.rightMargin = TelegyouUi.dp(16);
        rp.topMargin = TelegyouUi.dp(12);
        r.setLayoutParams(rp);
        return r;
    }

    @Override
    protected void build(final Context c, LinearLayout list) {
        TelegyouTheme.touch();

        // ---- шапка: самолётик, название, версия
        LinearLayout hero = new LinearLayout(c);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setGravity(Gravity.CENTER_HORIZONTAL);

        plane = new TelegyouPlaneView(c);
        hero.addView(plane, new LinearLayout.LayoutParams(TelegyouUi.dp(260), TelegyouUi.dp(210)));

        TextView name = TelegyouUi.text(c, "Telegyou", 38, Color.WHITE, true);
        hero.addView(name, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView ver = TelegyouUi.text(c, TelegyouTheme.VERSION, 16, 0xA0FFFFFF, false);
        ver.setPadding(TelegyouUi.dp(18), TelegyouUi.dp(8), TelegyouUi.dp(18), TelegyouUi.dp(8));
        ver.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                long now = System.currentTimeMillis();
                taps = (now - lastTap < 1400) ? taps + 1 : 1;
                lastTap = now;
                TelegyouUi.tick(v);
                if (taps >= 5) {
                    taps = 0;
                    presentFragment(new TelegyouAdminFragment());
                }
            }
        });
        hero.addView(ver, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        int streak = TelegyouTheme.streak();
        LinearLayout pill = new LinearLayout(c);
        pill.setOrientation(LinearLayout.HORIZONTAL);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        pill.setPadding(TelegyouUi.dp(16), TelegyouUi.dp(11), TelegyouUi.dp(20), TelegyouUi.dp(11));
        pill.setBackground(TelegyouUi.glass(26));
        TelegyouUi.Icon fire = new TelegyouUi.Icon(c, TelegyouUi.FIRE, streak >= 2 ? 0xFFFFB454 : 0x80FFFFFF);
        pill.addView(fire, new LinearLayout.LayoutParams(TelegyouUi.dp(20), TelegyouUi.dp(20)));
        String pt = streak >= 2 ? "Стрик: " + TelegyouTheme.daysWord(streak) : "Зайди завтра, чтобы начать стрик";
        TextView ptv = TelegyouUi.text(c, pt, 15, Color.WHITE, true);
        LinearLayout.LayoutParams ppl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ppl.leftMargin = TelegyouUi.dp(8);
        pill.addView(ptv, ppl);
        pill.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                TelegyouUi.tick(v);
                presentFragment(new TelegyouStreakListFragment());
            }
        });
        TelegyouUi.press(pill);
        LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pl.topMargin = TelegyouUi.dp(8);
        hero.addView(pill, pl);

        list.addView(hero, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // ---- группа: Защита
        View g1 = tile(c, TelegyouUi.GHOST, "Защита", "Призрак, удалённые, изменённые", new TelegyouUi.OnClick() {
            @Override
            public void run() {
                presentFragment(new TelegyouSecurityFragment());
            }
        });
        View g2 = tile(c, TelegyouUi.TRASH, "Архив", "Удалённые и изменения", new TelegyouUi.OnClick() {
            @Override
            public void run() {
                presentFragment(new TelegyouArchiveFragment());
            }
        });
        list.addView(row2(c, g1, g2));

        // ---- группа: Внешний вид
        View g3 = tile(c, TelegyouUi.PALETTE, "Внешний вид", TelegyouTheme.ACCENT_NAMES[TelegyouTheme.accentIndex()], new TelegyouUi.OnClick() {
            @Override
            public void run() {
                presentFragment(new TelegyouLookFragment());
            }
        });
        View g4 = tile(c, TelegyouUi.STAR, "Дизайн", TelegyouDesignSwitch.expressive() ? "M3 Expressive" : "Glassmorphism", new TelegyouUi.OnClick() {
            @Override
            public void run() {
                presentFragment(new TelegyouDesignFragment());
            }
        });
        list.addView(row2(c, g3, g4));

        // ---- группа: Стрики и прочее
        View g5 = tile(c, TelegyouUi.CHART, "Стрики", "Дней в моде: " + TelegyouTheme.totalDays(), new TelegyouUi.OnClick() {
            @Override
            public void run() {
                presentFragment(new TelegyouStreakListFragment());
            }
        });
        View g6 = tile(c, TelegyouUi.SEND, "Наш канал", "t.me/telegyoumod", new TelegyouUi.OnClick() {
            @Override
            public void run() {
                Browser.openUrl(getParentActivity(), CHANNEL);
            }
        });
        list.addView(row2(c, g5, g6));

        // ---- Расшифровка
        View g7 = tile(c, TelegyouUi.DASH, "Расшифровка", "Голос в текст: Telegyou", new TelegyouUi.OnClick() {
            @Override
            public void run() {
                presentFragment(new TelegyouDesignFragment.Voice());
            }
        });
        View g8 = tile(c, TelegyouUi.PALETTE, "Плагины", "exteraGram", new TelegyouUi.OnClick() {
            @Override
            public void run() {
                presentFragment(new TelegyouPluginsFragment());
            }
        });
        list.addView(row2(c, g7, g8));

        // ---- Владелец (только по профиль-айди 8512557198)
        if (TelegyouBadgeAdmin.isOwner(currentAccount)) {
            View tBadges = tile(c, "M5,16L3,5l5.5,5L12,4l3.5,6L21,5l-2,11H5zM19,19c0,0.6 -0.4,1 -1,1H6c-0.6,0 -1,-0.4 -1,-1v-1h14v1z", "Выдача бейджей", "только для владельца", new TelegyouUi.OnClick() {
                @Override
                public void run() {
                    presentFragment(new TelegyouBadgeAdmin());
                }
            });
            list.addView(row2(c, tBadges, new android.view.View(c)));
        }
    }
}
