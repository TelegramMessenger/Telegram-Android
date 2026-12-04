#!/bin/bash
# Telegyou: полная поддержка плагинов (exteraGram) в модовой сборке.
# Система плагинов — функция exteraGram (exteraSquad), github.com/exteraSquad/exteraGram, GPL-3.0.
# Переиспользует те же idempotent-этапы, что и plugins/apply.sh (05-nominify, 10-gradle, 20-java),
# чтобы обычная сборка мода получала полную поддержку плагинов: движок, мост Chaquopy,
# Python-модули, R8 off, автозапуск и пункт «Плагины» в настройках.
for f in plugins/[0-9]*.sh; do
  echo ">>> plugins: $f"
  bash "$f" || echo "WARNING plugins: $f завершился с ошибкой"
done
echo "plugins: полная поддержка плагинов в моде подключена"
