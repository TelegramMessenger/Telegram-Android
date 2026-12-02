#!/bin/bash
# Кладёт Java-классы плагинов и подключает страницу «Плагины».
# Система плагинов - функция exteraGram (exteraSquad), github.com/exteraSquad/exteraGram, GPL-3.0.
python3 - <<'PY'
import os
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

M = "TMessagesProj/src/main/java/org/telegram/"
A = "TMessagesProj_App/src/main/java/org/telegram/messenger/"
for src, dst in [("TelegyouPython.java", A), ("TelegyouPlugins.java", M + "messenger/"),
                 ("TelegyouPluginsFragment.java", M + "ui/")]:
    s = open("plugins/java/" + src, encoding="utf-8").read()
    open(dst + src, "w", encoding="ascii").write(to_ascii(s))
    print("plugins-java:", dst + src)

# автозапуск плагинов при старте
f = M + "messenger/ApplicationLoader.java"
s = open(f, encoding="utf-8").read()
if "TelegyouPlugins.startAsync" in s:
    print("plugins-java: автозапуск уже есть")
else:
    a = "        IconGuard.ensureAsync(this);\n"
    if s.count(a) != 1:
        a = "        super.onCreate();\n"
    if s.count(a) != 1:
        print("WARNING plugins-java: место автозапуска не найдено")
    else:
        s = s.replace(a, a + "        try { org.telegram.messenger.TelegyouPlugins.startAsync(); } catch (Throwable ignore) { }\n", 1)
        open(f, "w", encoding="utf-8").write(s)
        print("plugins-java: автозапуск добавлен")

# плитка «Плагины» рядом с «Прокси»
f = M + "ui/TelegyouSettingsFragment.java"
s = open(f, encoding="utf-8").read()
if "TelegyouPluginsFragment" in s:
    print("plugins-java: плитка уже есть")
else:
    a = "list.addView(row2(c, t7, new android.view.View(c)));"
    if s.count(a) != 1:
        print("WARNING plugins-java: место для плитки не найдено")
    else:
        PUZZLE = "M20.5,11H19V7c0,-1.1 -0.9,-2 -2,-2h-4V3.5C13,2.12 11.88,1 10.5,1S8,2.12 8,3.5V5H4c-1.1,0 -1.99,0.9 -1.99,2v3.8H3.5c1.49,0 2.7,1.21 2.7,2.7s-1.21,2.7 -2.7,2.7H2V20c0,1.1 0.9,2 2,2h3.8v-1.5c0,-1.49 1.21,-2.7 2.7,-2.7 1.49,0 2.7,1.21 2.7,2.7V22H17c1.1,0 2,-0.9 2,-2v-4h1.5c1.38,0 2.5,-1.12 2.5,-2.5S21.88,11 20.5,11z"
        tile = '''View t8 = tile(c, "%s", "Плагины", "из exteraGram", new TelegyouUi.OnClick() {
            @Override
            public void run() {
                presentFragment(new TelegyouPluginsFragment());
            }
        });
        list.addView(row2(c, t7, t8));''' % PUZZLE
        s = s.replace(a, to_ascii(tile), 1)
        open(f, "w", encoding="utf-8").write(s)
        print("plugins-java: плитка Плагины добавлена")
PY
