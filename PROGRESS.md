# HappMimic — PROGRESS

Последнее обновление: 2026-12-30

## Текущее состояние

Этап 0 (диагностика) завершён, исходники RawlineMobile не изменялись. Идёт подготовка к оригинальной сборке RawlineMobile; для неё не хватает нескольких компонентов Android SDK/NDK и Rust-тулчейна, требуется подтверждение пользователя на установку.

- Репозиторий: `HappMimic/` (форк `https://github.com/ttrroyy/RawlineMobile`, ветка `dev`).
- Рабочая ветка: `feature/happmimic-development`.
- Базовый коммит `dev`: `4874e5f6` (`Render exit IP (with flag) and speedtest throughput directly on home server cards`).
- Коммит диагностики: `dcf73cc6` (`chore: initialize HappMimic workspace and record diagnostics`).
- Исходный код приложения пока не менялся.

## Диагностика окружения

| Компонент | Результат |
|---|---|
| ОС | Windows 11 Pro, 10.0.26100, x86_64 |
| CPU | Intel Core i5-12400, 6 ядер / 12 потоков |
| RAM | 16 ГБ (16 943 685 632 байт) |
| Диск C: | 476 ГБ всего, 112 ГБ свободно |
| Git | 2.56.1.windows.1 |
| JDK | 17.0.12 LTS (Oracle), `JAVA_HOME` не задан |
| Android SDK | `C:\Users\Юзка\AppData\Local\Android\Sdk` (`ANDROID_HOME` не задан) |
| Android Build Tools | установлены 36.0.0; проект требует 35.0.1 |
| Android Platform | установлен android-36; проект требует compileSdk 35 |
| Android NDK | установлен 27.2.12479018; CI/скрипты требуют 28.2.13676358 |
| Android Studio | не найдена |
| Gradle | wrapper 8.10.2 (в кэше только 9.1.0; 8.10.2 будет скачан wrapper'ом) |
| Kotlin / AGP | Kotlin 2.0.21, AGP 8.8.1 (в `buildSrc`) |
| Go | 1.27.4 windows/amd64 |
| Rust | toolchain 1.94.1 в `~/.rustup/toolchains/stable-x86_64-pc-windows-msvc`, `cargo`/`rustc` не в PATH, `rustup` отсутствует; скрипт CSQTT 2.6 требует Rust 1.97.1 |
| Python | 3.11.9 |
| Доп. инструменты | CMake, Ninja, pkg-config отсутствуют; Perl есть |
| WSL2 | `wsl.exe` присутствует, но `wsl --list --quiet` зависает; установленный дистрибутив не обнаружен; проверка optional features требует прав администратора; Docker отсутствует |
| MSVC / VS Build Tools | не найдены; в Rust toolchain 1.94.1 отсутствует линкер, поэтому host-сборка Rust на Windows сейчас невозможна |
| Эмулятор | WHPX доступен; system image `android-36;default;x86_64` установлен; AVD пока нет; подключённых устройств нет |
| HappMimic | папка создана клонированием RawlineMobile `dev`; исходники чистые, ветка `feature/happmimic-development` |

## Выполненные этапы

- [x] Этап 0. Диагностика компьютера и инструментов.
- [ ] Этап 1. Оригинальная сборка RawlineMobile.
- [ ] Этап 2. Исследование протоколов и лицензий.
- [ ] Этап 3. Матрица протоколов; остановка и подтверждение пользователя.
- [ ] Этапы 5–20. Ребрендинг, UI, функции, интеграции протоколов.

## Исследованные компоненты

- Структура RawlineMobile: `app/` (Kotlin/Java, 613 Kotlin-файлов), `native/` (prebuilt `.so.xz` для части carrier-клиентов), `carriers/` (Go-обёртки), `scripts/` (сборка нативных клиентов и ядра), `buildSrc/` (Gradle-конфигурация), `.github/actions/` (CI-сборка).
- CI-сборка требует: staging `native/`, сборку `RawlineCore.aar` из `ttrroyy/Rawline` (Go/gomobile, NDK 28.2), сборку `libqwdtt.so`, `libpsiphon.so`, `libfreeturn.so`, `libolcrtc.so`, `libcsqtt26.so` (NDK 28.2; для CSQTT 2.6 — Rust 1.97.1, cargo-ndk 4.1.2, CMake/Ninja), загрузку `routeprofiles` и `sing-box-dashboard`, затем Gradle-задачи `app:testOssDebugUnitTest app:assembleOssDebug`.

## Реализованные функции

Пока нет — исходники не изменялись.

## Изменённые файлы

- `PROGRESS.md` — создан для ведения журнала работ.

## Выполненные команды

- `git clone --branch dev --single-branch https://github.com/ttrroyy/RawlineMobile.git .` в `HappMimic/`.
- `git checkout -b feature/happmimic-development`.
- Диагностика: `java -version`, `git --version`, `go version`, `rustc --version`, `df -h`, `sdkmanager --list_installed`, `sdkmanager --list`, `emulator -accel-check`, `adb devices`, `wsl --list --quiet`.

## Результаты сборки

Оригинальная сборка ещё не запускалась: не хватает `platforms;android-35`, `build-tools;35.0.1`, `ndk;28.2.13676358`, CMake/Ninja, Rust 1.97.1 + rustup + cargo-ndk, gomobile, а также сборки `RawlineCore.aar` и нативных carrier-клиентов.

## Результаты тестирования

Не выполнялось.

## Найденные ошибки

- `rg` в Git Bash отсутствует — используется `grep`/`find`.
- Скрипты сборки carrier-клиентов захардкоживают путь NDK `toolchains/llvm/prebuilt/linux-x86_64/bin`; на Windows NDK содержит `windows-x86_64/bin` (там есть bash-обёртки clang и `llvm-readelf`). Нужен либо WSL/Linux, либо локальный обход через junction/симлинк `linux-x86_64 -> windows-x86_64` внутри установленного NDK.

## Нерешённые проблемы

- Нет разрешения пользователя на установку недостающих компонентов SDK/NDK/Rust/WSL2 и загрузку зависимостей сборки.
- Официальная сборка RawlineMobile идёт на Ubuntu: скрипты используют Linux-путь NDK (`linux-x86_64`) и Linux-пакеты (`gcc-multilib`, CMake, Ninja, pkg-config). Windows-native путь не поддерживается CI и требует обходов; надёжный вариант — WSL2 Ubuntu.
- Не проверена работоспособность `gomobile bind` на Windows; при невозможности потребуется WSL2 Ubuntu или Linux-среда.

## Следующий шаг

Получить подтверждение на установку недостающих компонентов, выполнить оригинальную сборку RawlineMobile (`app:assembleOssDebug` и `app:testOssDebugUnitTest`), проверить APK на эмуляторе и зафиксировать результат коммитом.

## Последний commit hash

`dcf73cc6` (`chore: initialize HappMimic workspace and record diagnostics`); базовый `dev` — `4874e5f6`.
