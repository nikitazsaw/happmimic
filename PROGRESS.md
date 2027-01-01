# HappMimic — PROGRESS

Последнее обновление: 2026-12-31

## Текущее состояние

Приложение HappMimic 0.2.0 (applicationId `app.happmimic.mobile`) собирается локально и в CI, установлено на эмулятор и проверено скриншотами. Главный экран переделан под стиль Happ: список серверов по подпискам, большая кнопка питания, HWID, кнопки «Из буфера» и «QR-код», верхняя панель с ＋ и ⚙.

- Репозиторий: `nikitazsaw/happmimic` (форк `ttrroyy/RawlineMobile`, ветка `dev`).
- Рабочая ветка: `feature/happmimic-development`.
- Коммиты: `4874e5f6` (база dev), `dcf73cc6`/`ecd01e44` (диагностика), `581d312c` (свой README), `c229be5d` (ребрендинг + новый UI), `f6a7891e` (главная в стиле Happ), `0f2edf4d` (возврат исходных TURN-дефолтов после падения тестов CI).

## Выполненные этапы

- [x] Этап 0. Диагностика окружения (JDK 17, SDK 35, NDK 28.2, Rust 1.97.1 + cargo-ndk, эмулятор API 36).
- [x] Этап 1. Оригинальная сборка RawlineMobile: CI run 52803915628 успешен, APK в `releases/tag/v0.1.0-original`; локальная сборка оригинала воспроизведена (RawlineCore.aar, schema, carriers).
- [x] Этап 2. Ребрендинг HappMimic: package `app.happmimic.mobile`, имя/иконка/тема, строки локалей, APK-префикс `HappMimic-`.
- [x] Этап 3. Новый UI: HappMimicActivity (главная в стиле Happ, протоколы, профили, статистика, «Ещё»), HappProfileConfigActivity (режим WG/Raw, порты, пароль, TURN, воркеры, TCP/TLS, SNI, MASQUE), темы Midnight Green/AMOLED/Dark/Light, компактный режим, deep link `happmimic://` (служебный, не протокол).
- [x] Этап 4. THIRD_PARTY_LICENSES.md (PolyForm Noncommercial для CSQTT/CSQTTR/CSQTT-Compat отмечен).
- [x] Этап 5. Релиз HappMimic v0.2.0 опубликован: https://github.com/nikitazsaw/happmimic/releases/tag/v0.2.0 (arm64-v8a, armeabi-v7a, x86_64, universal, SHA256SUMS).
- [ ] Этап 6+. RoVS, Jorey, ToTS ×2 — интеграция и проверка реальным трафиком; расширенные функции (split tunneling, Smart Connect, виджеты, ПК-версия).

## Проверки

- Локальная сборка: `app:assembleOssDebug` успешна, APK HappMimic-0.2.0-{arm64-v8a,armeabi-v7a,universal,x86_64}-debug.apk.
- Эмулятор: установка, запуск, импорт тестового профиля qWDTT из JSON-подписки по URL, выбор сервера, запрос VPN-разрешения, старт ядра, сессии TURN/DTLS до рукопожатия, корректное сообщение об ошибке при неверном пароле («Ошибка: Failed: …» на главном экране).
- CI: run 52959649767 зелёный (718 тестов + APK, SSTP security). Ранее 2 падения (AccountLabTest, MrttLinkTest) из-за изменённых дефолтов TURN — дефолты возвращены к исходным.
- Исследования запущены параллельно (6 агентов): RoVS, Jorey, ToTS, матрица протоколов, ПК-версия, UI-чеклист. Готовы: UI-чеклист (P0: блок подписки на главной, пинг строк, сворачивание групп, «Проверить подключение»), ПК-план (форк ttrroyy/Rawline, Qt6 + sing-box, 11–21 чел.-д), Jorey (найден Endlad2/Jorey; лицензии нет — блокер для вендоринга).

## Ограничения

- Реальный трафик протоколов не проверялся (нет реального сервера/учётных данных): работоспособность подтверждается только на реальном сервере.
- RoVS, Jorey, ToTS · ВБ Чат, ToTS · VK Workspace / MAX помечены «в разработке» и не подключены к ядру.
- Версия для ПК не начата.
