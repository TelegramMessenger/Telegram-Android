#!/bin/bash
# Telegyou: стиль чата в духе мода — пузыри сообщений, фон чата, шапка и поле ввода.
set -e
python3 - <<'PY'
import os
B = "TMessagesProj/src/main/java/org/telegram/"

def patch(path, old, new, what):
    s = open(path, encoding="utf-8").read()
    if new in s:
        print("chat: уже сделано:", what)
        return
    if old not in s:
        raise SystemExit("Telegyou chat: не найдено место: " + what)
    s = s.replace(old, new, 1)
    open(path, "w", encoding="utf-8").write(s)
    print("chat: сделано:", what)

# ---- MessageDrawable: цвета пузырьков ----
p = B + "ui/ActionBar/MessageDrawable.java"
s = open(p, encoding="utf-8").read()

# 1) setTop: блок цвета исходящего/входящего
a = '''        } else if (isOut) {
            color = getColor(isSelected ? Theme.key_chat_outBubbleSelected : Theme.key_chat_outBubble);
            gradientColor1 = getCurrentColor(Theme.key_chat_outBubbleGradient1);
            gradientColor2 = getCurrentColor(Theme.key_chat_outBubbleGradient2);
            gradientColor3 = getCurrentColor(Theme.key_chat_outBubbleGradient3);
            animatedGradient = getCurrentColor(Theme.key_chat_outBubbleGradientAnimated) != 0;
        } else {
            color = getColor(isSelected ? Theme.key_chat_inBubbleSelected : Theme.key_chat_inBubble);'''
b = '''        } else if (isOut) {
            color = isSelected ? getColor(Theme.key_chat_outBubbleSelected) : org.telegram.messenger.TelegyouExpressive.outBubble();
            gradientColor1 = getCurrentColor(Theme.key_chat_outBubbleGradient1);
            gradientColor2 = getCurrentColor(Theme.key_chat_outBubbleGradient2);
            gradientColor3 = getCurrentColor(Theme.key_chat_outBubbleGradient3);
            animatedGradient = getCurrentColor(Theme.key_chat_outBubbleGradientAnimated) != 0;
        } else {
            color = isSelected ? getColor(Theme.key_chat_inBubbleSelected) : org.telegram.messenger.TelegyouExpressive.inBubble();'''
if "TelegyouExpressive.outBubble()" in s and "TelegyouExpressive.inBubble()" in s and a not in s:
    print("chat: цвета пузырьков уже подключены")
else:
    patch(p, a, b, "setTop цвета пузырьков")

# 2) draw: блок цвета (cached)
a2 = '''        } else if (isSelected) {
            color = getColor(isOut ? Theme.key_chat_outBubbleSelected : Theme.key_chat_inBubbleSelected);
        } else {
            color = getColor(isOut ? Theme.key_chat_outBubble : Theme.key_chat_inBubble);
        }'''
b2 = '''        } else if (isSelected) {
            color = getColor(isOut ? Theme.key_chat_outBubbleSelected : Theme.key_chat_inBubbleSelected);
        } else {
            color = isOut ? org.telegram.messenger.TelegyouExpressive.outBubble() : org.telegram.messenger.TelegyouExpressive.inBubble();
        }'''
patch(p, a2, b2, "draw цвета пузырьков")

# 3) тень пузырька
a3 = "        int shadowColor = getColor(isOut ? Theme.key_chat_outBubbleShadow : Theme.key_chat_inBubbleShadow);"
b3 = "        int shadowColor = isOut ? org.telegram.messenger.TelegyouExpressive.outBubbleShadow() : org.telegram.messenger.TelegyouExpressive.inBubbleShadow();"
patch(p, a3, b3, "тень пузырька")

# ---- ChatActivity: фон чата, шапка, поддержка ----
p2 = B + "ui/ChatActivity.java"
s2 = open(p2, encoding="utf-8").read()

# фон чата: после создания contentView поставим фон Telegyou
anchor = "        fragmentView = contentView = new ChatActivityFragmentView(context, parentLayout);\n"
if "telegyou:chat-bg" not in s2:
    if s2.count(anchor) != 1:
        print("WARNING chat: место фона чата не найдено")
    else:
        inject = anchor + "        org.telegram.messenger.TelegyouExpressive.styleChatBackground(contentView); // telegyou:chat-bg\n"
        s2 = s2.replace(anchor, inject, 1)
        open(p2, "w", encoding="utf-8").write(s2)
        print("chat: фон чата стилизован")
else:
    print("chat: фон чата уже стилизован")

# шапка чата: после actionBar.setBackground(null)
a4 = "        actionBar.setBackground(null);\n"
if "telegyou:chat-header" not in s2:
    if s2.count(a4) != 1:
        print("WARNING chat: место шапки чата не найдено")
    else:
        inject = a4 + "        org.telegram.messenger.TelegyouExpressive.styleChatHeader(actionBar); // telegyou:chat-header\n"
        s2 = s2.replace(a4, inject, 1)
        open(p2, "w", encoding="utf-8").write(s2)
        print("chat: шапка чата стилизовано")
else:
    print("chat: шапка чата уже стилизовано")

print("Telegyou chat: чат в стиле мода подключён")
PY
echo "chat: готово"
