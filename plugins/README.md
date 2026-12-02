# Telegyou + плагины

**Плагины — функция exteraGram (exteraSquad).**
Исходный код: https://github.com/exteraSquad/exteraGram (GPL-3.0-or-later).
Telegyou переносит эту систему с указанием авторов. Название и логотип exteraGram
принадлежат их авторам и не используются как бренд Telegyou.

Эта папка собирает отдельную версию «Telegyou + плагины» (workflow `build-plugins.yml`).
Обычная сборка (`build.yml`) эту папку не трогает.

## Этапы
1. (сейчас) Python 3.11 внутри приложения (Chaquopy), загрузка `.plugin`/`.py` из файла,
   страница «Плагины», базовые классы, совместимые по именам с SDK exteraGram.
2. Хуки запросов и отправки сообщений (`pre_request_hook`, `on_send_message_hook` ...).
3. Перехват методов (Xposed-стиль), меню, настройки плагинов.
4. Полный SDK exteraGram (plugins-pysdk).
