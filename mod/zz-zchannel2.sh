#!/bin/bash
python3 - <<'PY'
import os, re

def find(name):
    for root, dirs, files in os.walk("TMessagesProj/src/main/java/org/telegram/ui"):
        if name in files:
            return os.path.join(root, name)
    return None

def patch(name, pattern, repl, label):
    path = find(name)
    if not path:
        print("WARNING zz-zchannel2: %s not found" % name)
        return
    s = open(path, encoding="utf-8").read()
    if "BadgeManager.decorateChat" in s:
        print("zz-zchannel2: %s already patched" % name)
        return
    s2, n = re.subn(pattern, repl, s)
    if n == 0:
        print("WARNING zz-zchannel2: anchor not found in %s (%s)" % (name, label))
        return
    open(path, "w", encoding="utf-8").write(s2)
    print("zz-zchannel2: %s patched (%d places)" % (name, n))

# список чатов
patch("DialogCell.java",
      r"nameString\s*=\s*chat\.title\s*;",
      "nameString = org.telegram.messenger.BadgeManager.decorateChat(chat, chat.title);",
      "nameString = chat.title")

# шапка чата
patch("ChatActivity.java",
      r"avatarContainer\.setTitle\(\s*currentChat\.title\s*,",
      "avatarContainer.setTitle(org.telegram.messenger.BadgeManager.decorateChat(currentChat, currentChat.title),",
      "avatarContainer.setTitle(currentChat.title")
PY
