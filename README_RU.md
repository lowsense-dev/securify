# <img src=".github/assets/securify.svg" width="44" height="44" alt=""> Securify

[English](README.md) | **Русский**

Прокси-клиент для Android с TUN-режимом и подписками с HWID. Туннель поднимает [Xray](https://github.com/XTLS/Xray-core), интерфейс сделан на [Material 3 Expressive](https://m3.material.io) (Color Spec 2025).

[Скачать Securify](../../releases/latest) · [Что нового в 2.1.0](.github/release-notes/v2.1.0.md)

## Возможности

- **TUN через VpnService.** Весь трафик устройства идёт через Xray: TCP, UDP, IPv4 и IPv6.
- **Протоколы:** VLESS (Reality, Vision, XHTTP), VMess, Trojan, Shadowsocks (в том числе 2022), Hysteria2 (с port hopping), WireGuard.
- **Транспорты:** RAW/TCP, WebSocket, gRPC, HTTPUpgrade, XHTTP, mKCP. Шифрование TLS или Reality.
- **Подписки** в base64, обычным списком ссылок или в Xray JSON:
  - название берётся само из `profile-title`;
  - панель подписки показывает описание (`announce`), дату окончания и остаток трафика (`subscription-userinfo`), ссылки на поддержку и страницу подписки;
  - HWID-заголовки в формате Remnawave (`x-hwid`, `x-device-os`, `x-ver-os`, `x-device-model`), отправку можно выключить; HWID — UUID на провайдера, считается из id устройства;
  - автообновление по `profile-update-interval`;
  - выбор User-Agent: Securify, v2rayNG, Happ или INCY, с версией из последнего стабильного APK клиента, для панелей, которые отдают разным клиентам разное;
  - подмена HWID в общих настройках: свой HWID, а также подменённые id устройства, модель и версия ОС — они заменяют реальные значения в заголовках и при вычислении HWID.
- **Авто:** в каждой подписке есть пункт, который выбирает самый быстрый сервер и переключается при сбое (балансировщик Xray `leastPing` с observatory).
- **Импорт** из буфера обмена, по QR-коду или вручную. **Экспорт** ссылок подписки и серверов текстом или QR-кодом. Добавленные вручную конфиги можно переименовывать и удалять (с отменой) через меню по долгому нажатию.
- **Пинг** тремя способами: TCP, ICMP и реальная задержка через прокси. Все сервера пингуются параллельно.
- **Сортировка** как в подписке, по названию или по пингу. У каждой подписки своя страница.
- **Маршрутизация:** «весь трафик» или «RU напрямую» (`geosite:category-ru` и `geoip:ru` идут мимо прокси).
- **Обход LAN:** переключатель для прямой маршрутизации локальной сети и приватных IP-адресов (`geoip:private` в Xray и `excludeRoute` для LAN/private/link-local/multicast IPv4 и IPv6 подсетей на Android 13+).
- **Свои правила:** домены, IP, списки `geosite:` и `geoip:` через прокси, напрямую или в блок.
- **Геофайлы** встроенные или скачанные из [Loyalsoldier](https://github.com/Loyalsoldier/v2ray-rules-dat) либо [runetfreedom](https://github.com/runetfreedom/russia-v2ray-rules-dat) с проверкой SHA-256.
- **Обход DPI:** фрагментация TLS ClientHello и шум перед UDP (finalmask в Xray).
- **DNS:** свой DoH/DoT-сервер и FakeDNS; запросы приложений на порт 53 обрабатывает Xray.
- **Раздельное туннелирование по приложениям:** только выбранные или все, кроме выбранных, с фильтром пользовательских и системных приложений.
- **Внешний IP и страна** выхода на главном экране, вместе со скоростью и временем сессии.
- **Плитка в быстрых настройках** с названием сервера. Долгое нажатие открывает приложение.
- **Ярлыки на иконке** «Подключить» и «Отключить», поддержка системной «Постоянной VPN».
- **Журнал Xray** с возможностью поделиться.
- **Обновление из приложения** через GitHub Releases: APK под вашу архитектуру сверяется с `SHA256SUMS` и ставится системным установщиком. Проверка запускается только по нажатию, потому что трафик самого приложения идёт мимо VPN.
- **Material 3 Expressive и свои обои:** динамическая палитра Color Spec 2025 (из своих обоев, системного Monet или пресетов), выразительные формы и меню, кастомные обои с перемещением/масштабированием и настройкой блюра и непрозрачности контейнеров.
- **Язык:** русский и английский, выбирается по языку системы.

## Сборка

Нужны JDK 21 и Android SDK (compileSdk 37.2).

```sh
./gradlew :app:assembleRelease
```

APK появятся в `app/build/outputs/apk/release/`: под arm64-v8a, armeabi-v7a, x86_64 и universal.

При первой сборке скачивается `libv2ray.aar` из [AndroidLibXrayLite](https://github.com/2dust/AndroidLibXrayLite) v26.12.11, сборка проверяет его SHA-256.

### Подпись

Release подписывается ключом из `keystore.properties` в корне проекта (файл в git не попадает):

```properties
storeFile=release.jks
storePassword=...
keyAlias=securify
keyPassword=...
```

Вместо файла можно задать переменные окружения `SIGNING_STORE_FILE`, `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS` и `SIGNING_KEY_PASSWORD`. Если ключа нет, release подписывается debug-ключом.

## Релизы

По тегу `v*` GitHub Actions собирает подписанные APK. В релиз попадает и файл `SHA256SUMS`:

```sh
git tag v1.0.1 && git push origin v1.0.1
```

При ручном запуске (workflow_dispatch) APK сохраняются как артефакт сборки.

Нужные секреты репозитория:

| Секрет | Значение |
|---|---|
| `KEYSTORE_BASE64` | `base64 -w0 release.jks` |
| `SIGNING_STORE_PASSWORD` | пароль хранилища |
| `SIGNING_KEY_ALIAS` | `securify` |
| `SIGNING_KEY_PASSWORD` | пароль ключа |

`versionName` берётся из тега, `versionCode` считается из него же: `v1.3.0` → `10300`. Тег должен быть вида `v1.2.3`.

## Как устроено

- `shared/` (`core/`): парсер ссылок и подписок, сборка конфига Xray, хранилище, пинг, geo-файлы и обновления. Общий модуль.
- `vpn/SecurifyVpn`: поднимает TUN и передаёт его fd в Xray (`CoreController.startLoop`). Само приложение исключено из VPN, иначе исходящий трафик Xray зациклится.
- Внешний IP определяется запросом к ip-api.com через отдельный HTTP-инбаунд Xray. Инбаунд слушает unix-сокет в приватной папке приложения, поэтому сторонние приложения не могут им воспользоваться.
- `ui/`: Jetpack Compose, Material 3 Expressive, MaterialKolor (Color Spec 2025) и Haze.

## Ограничения

- Свои правила, DNS и обход DPI не применяются к подпискам в Xray JSON: у них остаётся свой конфиг. JSON-сервера не входят в «Авто».
- Shadowsocks с плагинами (obfs, v2ray-plugin) не поддерживается.
- Подписки скачиваются в обход VPN.

## Лицензия

Securify распространяется под лицензией [GPL-3.0](LICENSE).

## Лицензии сторонних компонентов

- [Xray-core](https://github.com/XTLS/Xray-core): MPL-2.0.
- [AndroidLibXrayLite](https://github.com/2dust/AndroidLibXrayLite): LGPL-3.0.
- [zxing-android-embedded](https://github.com/journeyapps/zxing-android-embedded): Apache-2.0.
