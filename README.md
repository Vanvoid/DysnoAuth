# DysnoAuth

A modernized Paper / Purpur 26.x authentication plugin forked from [kyngs/LibreLogin](https://github.com/kyngs/LibreLogin) under the **Mozilla Public License 2.0 (MPL-2.0)**.

## Features
- **Paper / Purpur 26.x Native**: Built for Java 25 and Paper 26.x (no BungeeCord/Velocity proxy dead code, no forced legacy Adventure).
- **Modern Premium Auto-Login + Floodgate**: Supports both **26.4+ X25519 + HKDF-SHA256 + `APPLY_OPTIONS` / `OPTIONS_APPLIED`** and legacy **RSA-1024** premium handshakes via PacketEvents 2.15+, plus Floodgate Bedrock auto-login.
- **Smart IP Session (5-Day Re-Verification) & HMAC-SHA256 IP Privacy**: Players joining from the same IP address auto-login without typing `/login`, and are prompted to re-enter their password once every 5 days (configurable via `ip-session.reverify-password-days`) so they never forget it. Stored IP addresses are hashed by default with keyed **HMAC-SHA256** (`ip-session.hash-stored-ip = true`) using a local `ip-hash.key` secret.
- **Argon2id + BCrypt Hashing**: Argon2id by default, BCrypt-2A fallback, plus built-in database migrators (LibreLogin, AuthMe, FastLogin, LoginSecurity, etc.).
- **Native Minecraft Dialogs**: Optional PacketEvents Dialog UI for Login, Register, and 2FA input on 1.21.6+ / 26.x clients, with `/login` and `/register` chat commands always available as fallback.
- **Anti-Bot GUI Captcha**: Configurable inventory GUI Captcha (`REGISTER`, `LOGIN`, `BOTH`, `NONE`) with automatic bypass for Premium and Bedrock players.
- **Packet-Level Inventory Hider**: Hides inventory and armor via PacketEvents while unauthenticated without mutating server-side player inventories, while seamlessly allowing the Captcha GUI and 2FA QR map.
- **TOTP 2FA with Native QR Map**: Built-in TOTP (`/2fa`, `/2faconfirm`) rendering QR maps directly via PacketEvents on Paper 26.x (no Protocolize required).
- **Protections & Integrations**: Portal Stuck Fix, Anti Ghost Player handshake guard, LuckPerms contexts (`dysnoauth-authorized`, `dysnoauth-awaiting2fa`), and PlaceholderAPI (`%dysnoauth_authenticated%`, `%dysnoauth_premium%`, `%dysnoauth_2fa_enabled%`, `%dysnoauth_session_days_left%`).

## Screenshots

### Anti-Bot GUI Captcha
![DysnoAuth Anti-Bot GUI Captcha](docs/screenshots/captcha-gui.png)

### Native Minecraft Register Dialog (Paper 26.x)
![DysnoAuth Native Register Dialog](docs/screenshots/register-dialog.jpg)

## Building
```bash
./gradlew build
```
Output JAR: `plugin/build/libs/DysnoAuth-<version>.jar` (database drivers and Maven Central runtime libraries are automatically loaded by Paper's `PluginLoader` on startup).

## AI Development Disclosure
> This project (modernization from LibreLogin to Paper 26.x, Smart IP Session, Native Dialogs, GUI Captcha, Inventory Hider, and protections) was developed with the assistance of AI, then reviewed, tested, and verified on Paper 26.x by the repository maintainer.

## Security
Please see [SECURITY.md](SECURITY.md) for supported versions, private vulnerability reporting instructions, and server hardening recommendations.

## License & Attributions
- Licensed under **MPL-2.0** (see [LICENSE](LICENSE)).
- Based on **LibreLogin** by kyngs and contributors (MPL-2.0).
- Includes FastLogin-derived protocol logic (MIT, see [licenses/FASTLOGIN_LICENSE](licenses/FASTLOGIN_LICENSE)).
