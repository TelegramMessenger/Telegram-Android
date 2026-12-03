#!/bin/bash
# Telegyou: во «Внешний вид» убираем меню иконок разработчика и добавляем
# пункт «Выбор иконки приложения» — перекидывает в TelegyouIconFragment (мой пункт).
set -e
python3 - <<'PY'
import sys
sys.path.insert(0, "mod")
from _ascii import to_ascii

P = "TMessagesProj/src/main/assets/telegyou/index.html"
try:
    h = open(P, encoding="utf-8").read()
except FileNotFoundError:
    print("WARNING iconpoint: нет страницы")
    raise SystemExit(0)

if "telegyou:iconpoint" in h:
    print("iconpoint: уже готово")
else:
    # 1) убираем блок меню иконок разработчика (avatar-grid) + мини-аватарку «Выбрана»
    grid = h.find('<div class="avatar-grid">')
    end = h.find('<div class="section-label">ЦВЕТ</div>')
    if grid < 0 or end < 0 or end < grid:
        print("WARNING iconpoint: место меню иконок не найдено")
    else:
        start = h.rfind('<div style="text-align:center;">', 0, grid)
        if start < 0:
            start = grid
        button = '''        <div class="card row-card" onclick="nativeOpen('icon')">
          <div class="icon-badge" style="margin:0;">🎨</div>
          <div>
            <div class="tile-title">Выбор иконки приложения</div>
            <p class="subtext">Сменить значок Telegyou на рабочем столе</p>
          </div>
        </div>

'''
        h = h[:start] + button + h[end:]
        h = h.replace("Аватар, цвет и фон — всё сразу.", "Цвет, фон и иконка приложения.")
        open(P, "w", encoding="utf-8").write(h)
        print("iconpoint: меню иконок разработчика заменено на пункт иконки")

# 2) мост: nativeOpen('icon') -> TelegyouIconFragment
p = "TMessagesProj/src/main/java/org/telegram/ui/TelegyouWebFragment.java"
s = open(p, encoding="utf-8").read()
if "telegyou:iconpoint" in s:
    print("iconpoint: мост уже есть")
else:
    a = '''                } else if ("admin".equals(page)) {
                    presentFragment(new TelegyouAdminFragment());'''
    n = '''                } else if ("admin".equals(page)) {
                    presentFragment(new TelegyouAdminFragment());
                } else if ("icon".equals(page)) { // telegyou:iconpoint
                    presentFragment(new TelegyouIconFragment());'''
    if s.count(a) != 1:
        print("WARNING iconpoint: место моста не найдено")
    else:
        s = s.replace(a, n, 1)
        open(p, "w", encoding="utf-8").write(s)
        print("iconpoint: мост добавлен")
PY
echo "iconpoint: готово"
