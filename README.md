# <img src=".github/assets/securify.svg" width="44" height="44" alt=""> Securify

**English** | [Русский](README_RU.md)

A proxy client with TUN mode and HWID subscriptions for Android. It uses [Xray](https://github.com/XTLS/Xray-core) for the tunnel and [Material 3 Expressive](https://m3.material.io) (Color Spec 2025) for the interface.

[Download Securify](../../releases/latest) · [What's new in 2.1.0](.github/release-notes/v2.1.0.md#english)

## Features

- **TUN via VpnService.** All device traffic goes through Xray: TCP, UDP, IPv4 and IPv6.
- **Protocols:** VLESS (Reality, Vision, XHTTP), VMess, Trojan, Shadowsocks (including 2022), Hysteria2 (with port hopping), WireGuard.
- **Transports:** RAW/TCP, WebSocket, gRPC, HTTPUpgrade, XHTTP, mKCP. Security is TLS or Reality.
- **Subscriptions** as base64, a plain list of links, or Xray JSON:
  - the name is detected from `profile-title`;
  - the subscription panel shows the description (`announce`), expiry date, remaining traffic (`subscription-userinfo`), and support and subscription page links;
  - HWID headers in the Remnawave format (`x-hwid`, `x-device-os`, `x-ver-os`, `x-device-model`), which can be turned off; the HWID is a per-provider UUID derived from the device id;
  - auto-update on `profile-update-interval`;
  - User-Agent preset: Securify, v2rayNG, Happ or INCY, with the version each client's latest stable APK sends, for panels that serve each client differently;
  - HWID spoof in the global settings: a custom HWID value, plus a spoofed device id, model and OS version that replace the real ones in the headers and in the HWID derivation.
- **Auto:** each subscription has an entry that picks the fastest server and switches over when it fails (Xray balancer `leastPing` with the observatory).
- **Import** from the clipboard, a QR code, or by hand. **Export** of subscription and server links as text or a QR code. Manually added configs can be renamed and deleted (with Undo) from the long-press menu.
- **Ping** in three ways: TCP, ICMP, and real delay through the proxy. All servers are pinged in parallel.
- **Sorting** in subscription order, by name, or by ping. Each subscription has its own page.
- **Routing:** "everything" or "RU direct" (`geosite:category-ru` and `geoip:ru` bypass the proxy).
- **LAN bypass:** toggle to route local network and private IP ranges directly (`geoip:private` in Xray, plus `excludeRoute` for LAN/private/link-local/multicast IPv4 and IPv6 CIDRs on Android 13+).
- **Custom rules:** domains, IPs, `geosite:` and `geoip:` lists sent through the proxy, direct or blocked.
- **Geo files** built in, or downloaded from [Loyalsoldier](https://github.com/Loyalsoldier/v2ray-rules-dat) or [runetfreedom](https://github.com/runetfreedom/russia-v2ray-rules-dat) with a SHA-256 check.
- **Anti-DPI:** TLS ClientHello fragmentation and UDP noise (Xray finalmask).
- **DNS:** your own DoH/DoT server and FakeDNS; apps' port 53 queries are handled by Xray.
- **Per-app split tunneling:** only the selected apps, or all except the selected ones, with user and system app filters.
- **Exit IP and country** on the home screen, along with speed and session time.
- **Quick Settings tile** showing the server name. Long-press opens the app.
- **Launcher shortcuts** to connect and disconnect, and support for the system "Always-on VPN".
- **Xray log** viewer with sharing.
- **In-app updates** from GitHub Releases: the APK for your ABI is checked against `SHA256SUMS` and installed through the system installer. The check runs only when you tap it, since the app's own traffic bypasses the VPN.
- **Material 3 Expressive & Custom Wallpaper:** Color Spec 2025 dynamic palettes (from custom wallpaper, system Monet, or curated presets), expressive shapes and menus, plus custom wallpaper pan/zoom and adjustable frosted-glass blur and container opacity.
- **Languages:** English and Russian, picked from the system language.

## Building

Requires JDK 21 and the Android SDK (compileSdk 37.2).

```sh
./gradlew :app:assembleRelease
```

The APKs land in `app/build/outputs/apk/release/`: arm64-v8a, armeabi-v7a, x86_64 and universal.

The first build downloads `libv2ray.aar` from [AndroidLibXrayLite](https://github.com/2dust/AndroidLibXrayLite) v26.12.11 and checks its SHA-256.

### Signing

Release builds are signed with the key from `keystore.properties` in the project root (the file is not committed to git):

```properties
storeFile=release.jks
storePassword=...
keyAlias=securify
keyPassword=...
```

Instead of the file, you can set the environment variables `SIGNING_STORE_FILE`, `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS` and `SIGNING_KEY_PASSWORD`. Without a key, release builds are signed with the debug key.

## Releases

A tag matching `v*` triggers `.github/workflows/release.yml`. The workflow builds signed APKs and publishes them with `SHA256SUMS`:

```sh
git tag v1.0.1 && git push origin v1.0.1
```

A manual run uploads the builds to the workflow without publishing a release.

Required repository secrets:

| Secret | Value |
|---|---|
| `KEYSTORE_BASE64` | `base64 -w0 release.jks` |
| `SIGNING_STORE_PASSWORD` | keystore password |
| `SIGNING_KEY_ALIAS` | `securify` |
| `SIGNING_KEY_PASSWORD` | key password |

`versionName` comes from the tag and `versionCode` is derived from it: `v1.3.0` → `10300`. Tags must look like `v1.2.3`.

## How it works

- `shared/` (`core/`): link and subscription parsing, Xray config building, storage, ping, geo files and updates. The app uses it.
- `vpn/SecurifyVpn`: brings up the TUN interface and hands its fd to Xray (`CoreController.startLoop`). The app itself is excluded from the VPN, otherwise Xray's outbound traffic would loop back into the tunnel.
- The exit IP is looked up from ip-api.com through a separate Xray HTTP inbound. That inbound listens on a unix socket in the app's private directory, so other apps can't use it.
- `ui/`: Jetpack Compose with Material 3 Expressive, MaterialKolor (Color Spec 2025), and Haze backdrop blur.

## Limitations

- Custom rules, DNS and anti-DPI don't apply to Xray JSON subscriptions, which keep their own config. JSON servers are also left out of Auto.
- Shadowsocks plugins (obfs, v2ray-plugin) are not supported.
- Subscriptions are downloaded outside the VPN.

## License

Securify is licensed under [GPL-3.0](LICENSE).

## Third-party licenses

- [Xray-core](https://github.com/XTLS/Xray-core): MPL-2.0.
- [AndroidLibXrayLite](https://github.com/2dust/AndroidLibXrayLite): LGPL-3.0.
- [zxing-android-embedded](https://github.com/journeyapps/zxing-android-embedded): Apache-2.0.
