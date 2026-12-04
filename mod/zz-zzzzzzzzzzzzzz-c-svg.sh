#!/bin/bash
# Значки в SVG: свой рисовальщик TelegyouSvg (цветной), поле "svg" в badges.json (старые версии берут "image").
python3 - <<'PY'
import sys
sys.path.insert(0, "mod")
from _ascii import install
B = "TMessagesProj/src/main/java/org/telegram/messenger/"
install("TelegyouSvg.java", B)
p = B + "BadgeManager.java"
s = open(p, encoding="utf-8").read()
n = 0
a = "Bitmap svg = SvgHelper.getBitmap(f, 192, 192, false);"
if a in s:
    s = s.replace(a, "Bitmap svg = TelegyouSvg.render(f, 192);")
    n += 1
a = 'String img = o.optString("image", "");'
if a in s:
    s = s.replace(a, 'String img = o.optString("svg", o.optString("image", ""));')
    n += 1
if "TelegyouSvg.render" not in s or 'optString("svg"' not in s:
    print("WARNING svg: места в BadgeManager не найдены")
else:
    open(p, "w", encoding="utf-8").write(s)
    print("svg: значки в SVG подключены, правок =", n)
PY
