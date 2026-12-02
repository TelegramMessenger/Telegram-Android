#!/bin/bash
# Запускается ПОСЛЕ telegyou-mod.sh и telegyou-ui.sh только в сборке «Telegyou + плагины».
for f in plugins/[0-9]*.sh; do
  echo ">>> plugins: $f"
  bash "$f" || echo "WARNING: plugins: $f завершился с ошибкой"
done
