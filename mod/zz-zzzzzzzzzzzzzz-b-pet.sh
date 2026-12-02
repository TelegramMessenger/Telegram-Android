#!/bin/bash
# Питомец «Пипа»: нельзя смахнуть, кнопка «Покормить», больше эмоций, страница настроек.
python3 - <<'PY'
import sys
sys.path.insert(0, "mod")
from _ascii import to_ascii, install
B = "TMessagesProj/src/main/java/org/telegram/"
print("pet: файлы")
install("NotificationsService.java", B + "messenger/")
install("TelegyouPetFragment.java", B + "ui/")

f = B + "ui/TelegyouSettingsFragment.java"
s = open(f, encoding="utf-8").read()
PAW = "M4.5,9.5m-2.5,0a2.5,2.5 0,1 1,5 0a2.5,2.5 0,1 1,-5 0M9,5.5m-2.5,0a2.5,2.5 0,1 1,5 0a2.5,2.5 0,1 1,-5 0M15,5.5m-2.5,0a2.5,2.5 0,1 1,5 0a2.5,2.5 0,1 1,-5 0M19.5,9.5m-2.5,0a2.5,2.5 0,1 1,5 0a2.5,2.5 0,1 1,-5 0M17.34,14.86c-0.87,-1.02 -1.6,-1.89 -2.48,-2.91 -0.46,-0.54 -1.05,-1.08 -1.75,-1.32 -0.36,-0.12 -0.73,-0.13 -1.11,-0.13s-0.75,0.01 -1.12,0.14c-0.7,0.24 -1.28,0.78 -1.75,1.32 -0.87,1.02 -1.6,1.89 -2.48,2.91 -1.31,1.31 -2.92,2.76 -2.62,4.79 0.29,1.02 1.02,2.03 2.33,2.32 0.73,0.15 3.06,-0.44 5.54,-0.44h0.18c2.48,0 4.81,0.58 5.54,0.44 1.31,-0.29 2.04,-1.31 2.33,-2.32 0.31,-2.04 -1.3,-3.49 -2.61,-4.8z"
if "TelegyouPetFragment" in s:
    print("pet: плитка уже есть")
else:
    a = "list.addView(row2(c, t7, new android.view.View(c)));"
    if s.count(a) != 1:
        print("WARNING pet: место для плитки не найдено")
    else:
        tile = '''

        View tPet = tile(c, "%s", "Питомец", TelegyouPetFragment.shortStatus(), new TelegyouUi.OnClick() {
            @Override
            public void run() {
                presentFragment(new TelegyouPetFragment());
            }
        });
        list.addView(row2(c, tPet, new android.view.View(c)));''' % PAW
        s = s.replace(a, a + to_ascii(tile), 1)
        open(f, "w", encoding="utf-8").write(s)
        print("pet: плитка «Питомец» добавлена")
PY
