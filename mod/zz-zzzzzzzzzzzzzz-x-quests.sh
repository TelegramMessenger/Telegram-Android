#!/bin/bash
# Telegyou: система квестов и инвентаря косметики.
# Устанавливает TelegyouQuests и подключает подсчёт действий для автоматических квестов.
set -e
python3 - <<'PY'
import sys
sys.path.insert(0, "mod")
from _ascii import install

B = "TMessagesProj/src/main/java/org/telegram/"
install("TelegyouQuests.java", B + "messenger/")
print("quests: TelegyouQuests установлен")

# ---------- 1. Отправка моего сообщения (SendMessagesHelper.sendMessage) ----------
p = B + "messenger/SendMessagesHelper.java"
s = open(p, encoding="utf-8").read()
if "TelegyouQuests.count(0)" in s:
    print("quests: отправка уже подключена")
else:
    a = "        if (peer > 0 && !DialogObject.isEncryptedDialog(peer)) { // telegyou:streak-send\n"
    if s.count(a) == 1:
        hook = a
        hook += "            try { org.telegram.messenger.TelegyouQuests.count(0); org.telegram.messenger.TelegyouQuests.countTotal(); } catch (Throwable ignored) {}\n"
        hook += "        }\n"
        s = s.replace(a, hook, 1)
        open(p, "w", encoding="utf-8").write(s)
        print("quests: отправка подключена")
    else:
        print("WARNING quests: место streak-send не найдено")

# ---------- 2. Получение сообщения (MessagesController.processUpdates) ----------
p = B + "messenger/MessagesController.java"
s = open(p, encoding="utf-8").read()
if "TelegyouQuests.count(1)" in s:
    print("quests: получение уже подключено")
else:
    a = "                if (!message.out && message.peer_id != null && message.peer_id.user_id != 0 && !DialogObject.isEncryptedDialog(message.dialog_id)) { // telegyou:streak-recv\n"
    if s.count(a) == 1:
        hook = a
        hook += "                    try { org.telegram.messenger.TelegyouQuests.count(1); org.telegram.messenger.TelegyouQuests.countTotal(); } catch (Throwable ignored) {}\n"
        hook += "                }\n"
        s = s.replace(a, hook, 1)
        open(p, "w", encoding="utf-8").write(s)
        print("quests: получение подключено")
    else:
        print("WARNING quests: место streak-recv не найдено")

print("Telegyou quests: подсчёт действий подключён")
PY
echo "quests: готово"
