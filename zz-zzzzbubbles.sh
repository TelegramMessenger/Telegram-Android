#!/bin/bash
python3 - <<'PY'
import re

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

BUBBLE_DP = 16
NEAR_DP = 4

B = "TMessagesProj/src/main/java/org/telegram/"

java = r'''package org.telegram.messenger;

import android.content.Context;
import android.content.SharedPreferences;

/** Telegyou: новый стиль пузырей сообщений. */
public class TelegyouBubble {

    private static Boolean enabled;

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences("telegyou_bubbles", Context.MODE_PRIVATE);
    }

    public static boolean isOn() {
        if (enabled == null) {
            try {
                enabled = prefs().getBoolean("new_style", true);
            } catch (Throwable t) {
                enabled = true;
            }
        }
        return enabled;
    }

    public static void setOn(boolean value) {
        enabled = value;
        try {
            prefs().edit().putBoolean("new_style", value).apply();
        } catch (Throwable ignored) {
        }
    }

    public static int radius() {
        return isOn() ? __R__ : SharedConfig.bubbleRadius;
    }

    public static int nearRadius() {
        return isOn() ? __N__ : Math.min(6, SharedConfig.bubbleRadius);
    }
}
'''
java = java.replace("__R__", str(BUBBLE_DP)).replace("__N__", str(NEAR_DP))
open(B + "messenger/TelegyouBubble.java", "w", encoding="ascii").write(to_ascii(java))
print("zz-bubbles: TelegyouBubble.java создан, скругление =", BUBBLE_DP, "dp")

# 1) Форма пузыря
md = B + "ui/ActionBar/MessageDrawable.java"
s = open(md, encoding="utf-8").read()
if "TelegyouBubble" in s:
    print("zz-bubbles: MessageDrawable уже подключён")
else:
    near_old = "dp(Math.min(6, SharedConfig.bubbleRadius))"
    rad_old = "dp(SharedConfig.bubbleRadius)"
    n_near = s.count(near_old)
    n_rad = s.count(rad_old)
    if n_near == 0 and n_rad == 0:
        print("WARNING zz-bubbles: в MessageDrawable не найдено ни одного места")
    else:
        s = s.replace(near_old, "dp(org.telegram.messenger.TelegyouBubble.nearRadius())")
        s = s.replace(rad_old, "dp(org.telegram.messenger.TelegyouBubble.radius())")
        open(md, "w", encoding="utf-8").write(s)
        print("zz-bubbles: MessageDrawable подключён, заменено мест: большое =", n_rad, ", малое =", n_near)

# 2) Кнопка в меню чата
c = B + "ui/ChatActivity.java"
s = open(c, encoding="utf-8").read()
if "TelegyouBubble" in s:
    print("zz-bubbles: ChatActivity уже подключён")
else:
    menu_re = re.compile(r"headerItem\.lazilyAddSubItem\(change_colors,[^;]*;")
    click_re = re.compile(r"public void onItemClick\(final int id\)\s*\{")
    if len(menu_re.findall(s)) == 1 and len(click_re.findall(s)) == 1:
        refresh = ""
        if "chatAdapter" in s and "chatListView" in s:
            refresh = r'''
                    try {
                        if (chatAdapter != null) {
                            chatAdapter.notifyDataSetChanged();
                        }
                        if (chatListView != null) {
                            chatListView.invalidate();
                        }
                    } catch (Throwable telegyouIgnored) {
                    }'''
        click = r'''
                if (id == 9002) {
                    boolean telegyouNow = !org.telegram.messenger.TelegyouBubble.isOn();
                    org.telegram.messenger.TelegyouBubble.setOn(telegyouNow);''' + refresh + r'''
                    android.widget.Toast.makeText(getParentActivity(), telegyouNow ? "Новые пузыри включены" : "Обычные пузыри включены", android.widget.Toast.LENGTH_SHORT).show();
                    return;
                }'''
        item = '\n            headerItem.lazilyAddSubItem(9002, R.drawable.msg_background, "Переключить стиль пузырей");'
        s = menu_re.sub(lambda m: m.group(0) + to_ascii(item), s, count=1)
        s = click_re.sub(lambda m: m.group(0) + to_ascii(click), s, count=1)
        open(c, "w", encoding="utf-8").write(s)
        print("zz-bubbles: кнопка в меню чата добавлена")
    else:
        print("WARNING zz-bubbles: меню не найдено, пунктов меню =", len(menu_re.findall(s)), ", обработчиков =", len(click_re.findall(s)))
PY
