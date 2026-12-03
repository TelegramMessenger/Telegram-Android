#!/bin/bash
# НОВЫЙ ГОД: гирлянда вокруг названия «Telegyou» в списке чатов.
# Чтобы убрать — удалите этот файл и mod/java/TelegyouGarland.java. Больше ничего менять не нужно.
python3 - <<'PY'
import sys
sys.path.insert(0, "mod")
from _ascii import install
B = "TMessagesProj/src/main/java/org/telegram/"
install("TelegyouGarland.java", B + "ui/")
p = B + "ui/DialogsActivity.java"
s = open(p, encoding="utf-8").read()
a = "                actionBar.setTitle(ssb, statusDrawable);\n"
if "TelegyouGarland.attach" in s:
    print("newyear: уже есть")
elif s.count(a) != 1:
    print("WARNING newyear: место заголовка в DialogsActivity не найдено")
else:
    s = s.replace(a, a + "                TelegyouGarland.attach(actionBar); // telegyou:newyear\n", 1)
    open(p, "w", encoding="utf-8").write(s)
    print("newyear: гирлянда добавлена")
PY
