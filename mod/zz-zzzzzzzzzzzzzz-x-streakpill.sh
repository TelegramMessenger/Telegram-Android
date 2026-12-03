#!/bin/bash
# Пилл с самолётом рядом с именем в списке чатов, если стрик активен.
python3 - <<'PY'
import sys
sys.path.insert(0, "mod")
from _ascii import install
B = "TMessagesProj/src/main/java/org/telegram/"
p = B + "ui/Cells/DialogCell.java"
s = open(p, encoding="utf-8").read()

# уникальный контекст: конец рисования nameLayout -> начало timeLayout
a = ("                    canvas.restore();\n"
     "                }\n"
     "            }\n"
     "\n"
     "            if (timeLayout != null && currentDialogFolderId == 0) {\n")
if "telegyou:streakpill" in s:
    print("streakpill: уже подключено")
elif s.count(a) != 1:
    print("WARNING streakpill: переход nameLayout->timeLayout не найден однозначно")
else:
    # после имени рисуем пилл: круг с самолётом и дни стрика
    hook = ("                    canvas.restore();\n"
            "                }\n"
            "            }\n"
            "            if (TelegyouStreak.active(TelegyouStreak.get(currentDialogId))) { // telegyou:streakpill\n"
            "                try {\n"
            "                    float _nx = nameLeft + (nameLayout != null ? nameLayout.getWidth() : 0) + dp(10);\n"
            "                    float _ny = nameTop + dp(1);\n"
            "                    float _r = dp(10);\n"
            "                    canvas.save();\n"
            "                    canvas.drawCircle(_nx + _r, _ny + _r, _r, Theme.dialogs_namePaint[paintIndex]);\n"
            "                    canvas.restore();\n"
            "                    android.graphics.Path _tp = new android.graphics.Path();\n"
            "                    _tp.moveTo(_nx + _r - dp(3), _ny + _r - dp(1));\n"
            "                    _tp.lineTo(_nx + _r - dp(6), _ny + _r + dp(2));\n"
            "                    _tp.lineTo(_nx + _r + dp(1), _ny + _r + dp(1));\n"
            "                    _tp.close();\n"
            "                    android.graphics.Paint _tp2 = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);\n"
            "                    _tp2.setColor(Theme.getColor(Theme.key_chats_name, resourcesProvider));\n"
            "                    canvas.drawPath(_tp, _tp2);\n"
            "                } catch (Throwable ignored) {}\n"
            "            }\n"
            "\n"
            "            if (timeLayout != null && currentDialogFolderId == 0) {\n")
    s = s.replace(a, hook, 1)
    open(p, "w", encoding="utf-8").write(s)
    print("streakpill: пилл самолёта подключён")
PY
