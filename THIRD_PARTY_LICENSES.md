# HappMimic — сторонние компоненты и лицензии

HappMimic распространяется под **GNU General Public License v3.0** (полный текст — [LICENSE](LICENSE)). Исходная кодовая база — форк Happ/RawlineMobile; обязательная атрибуция и лицензии сторонних компонентов сохраняются.

Полные тексты лицензий и уведомления об исходниках лежат в `app/src/main/assets/carrier-licenses/<abi>/` (файлы `*-LICENSE` и `*-SOURCES.txt`). Для сборки CI добавляет туда же лицензии CSQTT 2.6 (`CSQTT26-LICENSE`, `CSQTT26-SOURCES.txt`).

## Нативные carrier-клиенты и протоколы

| Компонент | Лицензия | Примечание |
|---|---|---|
| qWDTT | GPL-3.0 | Клиент qWDTT с VK Teams |
| WDTT Plus | GPL-3.0 | Расширенный WDTT |
| CSQTT, CSQTTR, CSQTT-Compat | **PolyForm Noncommercial 1.0.0** | Copyright 2026 amurcanov. Коммерческое использование требует отдельной письменной лицензии правообладателя |
| CSQTT 2.6 | **PolyForm Noncommercial 1.0.0** | Тот же правообладатель; лицензия и SOURCES прикладываются при сборке CI |
| MRTT | GPL-3.0 | TURN-клиент для VK/MAX |
| Soar | Apache-2.0 | DNS-транспорт |
| SSTP | MIT | Go-реализация SSTP |
| Slipstream | Apache-2.0 | DNS-транспорт |
| AIVPN | MIT | |
| CottenDNS | Уведомления об атрибуции (форк StormDNS / MasterDnsVPN) | См. `CottenDNS-LICENSE` |
| MasterDnsVPN | MIT | Copyright 2026 Amin Mahmoudi |
| VayDNS | CC0-1.0 | |
| FreeTurn | Happy Bunny License (HBL) | Условия — в `FreeTurn-LICENSE` |
| olcRTC | Apache-2.0 | |
| Psiphon | GPL-3.0 (с исключением для консольного использования) | См. `Psiphon-LICENSE` |
| OpenFlux, OpenFluxKey | GPL-3.0 | |
| Xray-fedarisha | MPL-2.0 | |

## Ядро и библиотеки приложения

| Компонент | Лицензия |
|---|---|
| RawlineCore / sing-box (AAR) | GPL-3.0 и лицензии входящих в него компонентов |
| AndroidX, Material Components, RecyclerView, WorkManager, Room, WebKit, AppCompat, Preference, Fragment, Activity | Apache-2.0 |
| Kotlin, kotlinx-coroutines | Apache-2.0 |
| OkHttp, Gson, JSch, SnakeYAML, Bouncy Castle, zxing-lite, Sora Editor, libsu, ProcessPhoenix, recyclerview-fastscroll, material-about-library | Apache-2.0 / MIT / EPL / BSD (см. уведомления зависимостей) |

## Важное ограничение

Компоненты CSQTT/CSQTTR/CSQTT-Compat/CSQTT 2.6 распространяются под **PolyForm Noncommercial 1.0.0** и не предназначены для коммерческого использования без разрешения правообладателя. HappMimic не заявляет прав на эти компоненты и не предоставляет коммерческую лицензию на них. Если планируется коммерческое распространение, вопрос необходимо решить с правообладателем CSQTT отдельно.

Этот файл — сводка для удобства; юридически значимы полные тексты лицензий в `LICENSE` и `app/src/main/assets/carrier-licenses/`.
