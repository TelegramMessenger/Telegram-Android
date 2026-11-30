#!/bin/bash
python3 - <<'PY'
import os, glob

# ===== 1) Одинаковый размер бейджей =====
p = "TMessagesProj/src/main/java/org/telegram/messenger/BadgeManager.java"
s = open(p, encoding="utf-8", errors="replace").read()
changed = False

# Размер значка = размеру текста (если мелко, поставь 1.1f)
if "size * 1.3f" in s:
    s = s.replace("size * 1.3f", "size * 1.0f", 1)
    changed = True
    print("zz-fix2: размер значка уменьшен до размера текста")
else:
    print("zz-fix2: множитель 1.3f не найден (уже изменён?)")

# Все картинки приводим к одному квадрату без пустых полей
if "normalizeBadge" in s:
    print("zz-fix2: normalizeBadge уже есть")
elif "decodeBadge(f)" not in s:
    print("WARNING zz-fix2: decodeBadge(f) не найден")
else:
    s = s.replace("decodeBadge(f)", "normalizeBadge(decodeBadge(f))", 1)
    sig = "private static Bitmap bitmapOf(String name) {"
    i = s.find(sig)
    if i < 0:
        print("WARNING zz-fix2: bitmapOf не найдена")
    else:
        method = """private static Bitmap normalizeBadge(Bitmap src) {
        try {
            if (src == null) {
                return null;
            }
            int w = src.getWidth();
            int h = src.getHeight();
            int[] px = new int[w * h];
            src.getPixels(px, 0, w, 0, 0, w, h);
            int minX = w, minY = h, maxX = -1, maxY = -1;
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    if ((px[y * w + x] >>> 24) > 16) {
                        if (x < minX) minX = x;
                        if (x > maxX) maxX = x;
                        if (y < minY) minY = y;
                        if (y > maxY) maxY = y;
                    }
                }
            }
            if (maxX < 0) {
                return src;
            }
            int cw = maxX - minX + 1;
            int ch = maxY - minY + 1;
            final int T = 192;
            float k = Math.min((float) T / cw, (float) T / ch);
            int nw = Math.max(1, Math.round(cw * k));
            int nh = Math.max(1, Math.round(ch * k));
            int left = (T - nw) / 2;
            int top = (T - nh) / 2;
            Bitmap out = Bitmap.createBitmap(T, T, Bitmap.Config.ARGB_8888);
            android.graphics.Canvas c = new android.graphics.Canvas(out);
            android.graphics.Paint pt = new android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG | android.graphics.Paint.ANTI_ALIAS_FLAG);
            c.drawBitmap(src, new android.graphics.Rect(minX, minY, maxX + 1, maxY + 1), new android.graphics.Rect(left, top, left + nw, top + nh), pt);
            return out;
        } catch (Throwable t) {
            return src;
        }
    }

    """
        s = s[:i] + method + s[i:]
        changed = True
        print("zz-fix2: все значки приводятся к одному размеру")

if changed:
    open(p, "w", encoding="utf-8").write(s)

# ===== 2) Иконка на приветственном экране =====
SIZE_DP = 200   # если иконка велика или мала, меняй это число
res = "TMessagesProj/src/main/res/drawable"
os.makedirs(res, exist_ok=True)
open(res + "/telegyou_splash.xml", "w", encoding="utf-8").write(
    '<?xml version="1.0" encoding="utf-8"?>\n'
    '<layer-list xmlns:android="http://schemas.android.com/apk/res/android">\n'
    '    <item android:width="%ddp" android:height="%ddp" android:gravity="center" android:drawable="@mipmap/telegyou_main_fg" />\n'
    '</layer-list>\n' % (SIZE_DP, SIZE_DP))
n = 0
for f in glob.glob("TMessagesProj*/src/*/res/values*/styles.xml"):
    t = open(f, encoding="utf-8").read()
    u = t.replace("@mipmap/telegyou_main_fg", "@drawable/telegyou_splash")
    if u != t:
        open(f, "w", encoding="utf-8").write(u)
        n += 1
print("zz-fix2: заставка, заменено в файлах =", n)
PY
