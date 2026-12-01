#!/bin/bash
python3 - <<'PY'
import re, os

def to_ascii(s):
    out = []
    for ch in s:
        o = ord(ch)
        if o < 128:
            out.append(ch)
        elif o < 0x10000:
            out.append("\\u%04x" % o)
        else:
            o -= 0x10000
            out.append("\\u%04x\\u%04x" % (0xD800 + (o >> 10), 0xDC00 + (o & 0x3FF)))
    return "".join(out)

UI = "TMessagesProj/src/main/java/org/telegram/ui/"

if not os.path.exists(UI + "TelegyouPage.java"):
    print("WARNING zz-proxy: TelegyouPage.java не найден (нужен zz-zzzzzzzzui.sh)")
    raise SystemExit(0)

java = r'''package org.telegram.ui;

import android.content.ClipboardManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.TelegyouTheme;
import org.telegram.messenger.browser.Browser;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.utils.proxy.ProxySettings;

/** Telegyou: страница «Прокси». */
public class TelegyouProxyFragment extends TelegyouPage {

    private TextView statusTitle;
    private TextView statusInfo;
    private EditText input;

    private static SharedPreferences main() {
        return ApplicationLoader.applicationContext.getSharedPreferences("mainconfig", Context.MODE_PRIVATE);
    }

    public static boolean isOn() {
        try {
            SharedPreferences sp = main();
            if (!sp.getBoolean("proxy_enabled", false)) {
                return false;
            }
            ProxySettings ps = ProxySettings.fromSharedPreferences(sp);
            return ps != null && ps.isValid();
        } catch (Throwable t) {
            return false;
        }
    }

    public static String shortStatus() {
        return isOn() ? "Подключено" : "Выключено";
    }

    @Override
    protected String pageTitle() {
        return "Прокси";
    }

    private void refreshStatus() {
        try {
            if (statusTitle == null || statusInfo == null) {
                return;
            }
            if (isOn()) {
                ProxySettings ps = ProxySettings.fromSharedPreferences(main());
                statusTitle.setText("Подключено");
                statusInfo.setText(ps.getType() == ProxySettings.Type.WEB ? ps.getAddress() : ps.getAddress() + ":" + ps.getPort());
            } else {
                statusTitle.setText("Выключено");
                statusInfo.setText("Telegyou подключается напрямую");
            }
        } catch (Throwable ignored) {
        }
    }

    private static String normalize(String s) {
        if (s == null) {
            return "";
        }
        s = s.trim();
        if (s.startsWith("tg://proxy")) {
            s = "https://t.me/proxy" + s.substring("tg://proxy".length());
        } else if (s.startsWith("tg://socks")) {
            s = "https://t.me/socks" + s.substring("tg://socks".length());
        } else if (s.startsWith("tg://webproxy")) {
            s = "https://t.me/webproxy" + s.substring("tg://webproxy".length());
        }
        if (s.startsWith("http://")) {
            s = "https://" + s.substring("http://".length());
        }
        return s;
    }

    private static boolean looksLikeProxy(String s) {
        String l = s.toLowerCase();
        boolean host = l.startsWith("https://t.me/") || l.startsWith("https://telegram.me/");
        boolean kind = l.contains("/proxy?") || l.contains("/socks?") || l.contains("/webproxy?");
        return host && kind && l.contains("server=");
    }

    private void add(LinearLayout list, View v, int topDp) {
        LinearLayout.LayoutParams p = TelegyouUi.matchWrap();
        p.topMargin = TelegyouUi.dp(topDp);
        list.addView(v, p);
    }

    private View pill(Context c, String label, boolean filled, final TelegyouUi.OnClick click) {
        TextView t = TelegyouUi.text(c, label, 16, filled ? TelegyouTheme.onAccent() : Color.WHITE, true);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(TelegyouUi.dp(56));
        t.setPadding(TelegyouUi.dp(16), 0, TelegyouUi.dp(16), 0);
        t.setBackground(filled ? TelegyouUi.accentGrad(28) : TelegyouUi.glass(28));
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

    @Override
    protected void build(final Context c, LinearLayout list) {
        LinearLayout status = TelegyouUi.card(c);
        status.setOrientation(LinearLayout.VERTICAL);
        status.setPadding(TelegyouUi.dp(20), TelegyouUi.dp(18), TelegyouUi.dp(20), TelegyouUi.dp(18));
        statusTitle = TelegyouUi.text(c, "", 20, Color.WHITE, true);
        statusInfo = TelegyouUi.text(c, "", 14, 0xB3FFFFFF, false);
        status.addView(statusTitle, TelegyouUi.matchWrap());
        LinearLayout.LayoutParams ip = TelegyouUi.matchWrap();
        ip.topMargin = TelegyouUi.dp(6);
        status.addView(statusInfo, ip);
        add(list, status, 4);
        refreshStatus();

        add(list, TelegyouUi.section(c, "Добавить прокси"), 18);

        input = new EditText(c);
        input.setHint("Вставь ссылку на прокси");
        input.setHintTextColor(0x80FFFFFF);
        input.setTextColor(Color.WHITE);
        input.setTextSize(15);
        input.setMinHeight(TelegyouUi.dp(56));
        input.setMaxLines(4);
        input.setPadding(TelegyouUi.dp(18), TelegyouUi.dp(14), TelegyouUi.dp(18), TelegyouUi.dp(14));
        input.setBackground(TelegyouUi.glass(20));
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        add(list, input, 8);

        View paste = pill(c, "Из буфера", false, new TelegyouUi.OnClick() {
            @Override
            public void run() {
                try {
                    ClipboardManager cm = (ClipboardManager) c.getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm != null && cm.hasPrimaryClip() && cm.getPrimaryClip().getItemCount() > 0) {
                        CharSequence cs = cm.getPrimaryClip().getItemAt(0).coerceToText(c);
                        if (cs != null) {
                            input.setText(cs.toString().trim());
                        }
                    }
                } catch (Throwable ignored) {
                }
            }
        });
        View go = pill(c, "Подключить", true, new TelegyouUi.OnClick() {
            @Override
            public void run() {
                String link = normalize(input.getText().toString());
                if (!looksLikeProxy(link)) {
                    Toast.makeText(c, "Это не похоже на ссылку прокси", Toast.LENGTH_SHORT).show();
                    return;
                }
                Browser.openUrl(getParentActivity(), link);
                AndroidUtilities.runOnUIThread(new Runnable() {
                    @Override
                    public void run() {
                        refreshStatus();
                    }
                }, 3000);
            }
        });
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams a = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        a.rightMargin = TelegyouUi.dp(6);
        LinearLayout.LayoutParams b = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        b.leftMargin = TelegyouUi.dp(6);
        row.addView(paste, a);
        row.addView(go, b);
        add(list, row, 12);

        View off = pill(c, "Отключить прокси", false, new TelegyouUi.OnClick() {
            @Override
            public void run() {
                try {
                    main().edit().putBoolean("proxy_enabled", false).apply();
                    ConnectionsManager.setProxySettings(false, null);
                } catch (Throwable ignored) {
                }
                refreshStatus();
            }
        });
        add(list, off, 12);

        LinearLayout more = TelegyouUi.card(c);
        more.addView(TelegyouUi.arrowRow(c, "Список прокси Telegram", "", new TelegyouUi.OnClick() {
            @Override
            public void run() {
                presentFragment(new ProxyListActivity());
            }
        }), TelegyouUi.matchWrap());
        add(list, more, 18);

        add(list, TelegyouUi.note(c, "Ссылка выглядит так: https://t.me/proxy?server=...&port=...&secret=... Подключайся только к тем, кому доверяешь: владелец прокси видит, когда и с какого адреса ты заходишь, но не видит содержимое сообщений."), 12);
    }
}
'''
open(UI + "TelegyouProxyFragment.java", "w", encoding="ascii").write(to_ascii(java))
print("zz-proxy: TelegyouProxyFragment.java создан")

# Плитка «Прокси» на главной странице настроек
f = UI + "TelegyouSettingsFragment.java"
s = open(f, encoding="utf-8").read()
if "TelegyouProxyFragment" in s:
    print("zz-proxy: плитка уже есть")
else:
    pat = re.compile(r"list\.addView\(row2\(c, t5, t6\)\);")
    if len(pat.findall(s)) != 1:
        print("WARNING zz-proxy: место для плитки найдено раз:", len(pat.findall(s)))
    else:
        tile = r'''

        View t7 = tile(c, TelegyouUi.KEY, "Прокси", TelegyouProxyFragment.shortStatus(), new TelegyouUi.OnClick() {
            @Override
            public void run() {
                presentFragment(new TelegyouProxyFragment());
            }
        });
        list.addView(row2(c, t7, new android.view.View(c)));'''
        m = pat.search(s)
        s = s[:m.end()] + to_ascii(tile) + s[m.end():]
        open(f, "w", encoding="utf-8").write(s)
        print("zz-proxy: плитка Прокси добавлена")
PY
