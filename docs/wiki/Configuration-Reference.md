# Configuration Reference

DysnoAuth stores its configuration in `plugins/DysnoAuth/config.conf` (HOCON format) and localized messages in `plugins/DysnoAuth/messages.conf`.

## Core Worlds & Authentication

| Key | Default | Description |
|---|---|---|
| `limbo` | `["limbo"]` | World(s) unauthenticated players spawn into. Created automatically as a void world if missing. |
| `lobby.root` | `["world"]` | Destination world(s) once authenticated. |
| `remember-last-server` | `false` | Remember the last world a player was on. |
| `default-crypto-provider` | `"Argon-2ID"` | Password hashing algorithm: `Argon-2ID` (default), `BCrypt-2A`, `SHA-256`, `SHA-512`. |
| `auto-register` | `false` | Automatically verify and auto-login new Mojang premium accounts on first join. |
| `new-uuid-creator` | `"CRACKED"` | UUID generation strategy for new accounts: `CRACKED`, `MOJANG`, or `RANDOM`. |
| `profile-conflict-resolution-strategy` | `"BLOCK"` | How to handle username conflicts: `BLOCK`, `USE_OFFLINE`, or `OVERWRITE`. |
| `seconds-to-authorize` | `-1` | Timeout in seconds before kicking unauthenticated players (`-1` disables). |
| `max-login-attempts` | `-1` | Max failed password attempts before kick (`-1` disables). |
| `minimum-password-length` | `-1` | Minimum password length (`-1` disables). |
| `minimum-username-length` | `-1` | Minimum username length for new accounts (`-1` disables). |
| `ip-limit` | `-1` | Maximum accounts per IP (`-1` disables). |

## Smart IP Session

| Key | Default | Description |
|---|---|---|
| `ip-session.enabled` | `true` | Auto-login players reconnecting from the same IP address. |
| `ip-session.reverify-password-days` | `5` | Days before requiring password re-entry on the same IP (`0` = never expires). |
| `ip-session.hash-stored-ip` | `true` | Hash stored IPs with keyed HMAC-SHA256 using `ip-hash.key` *(v1.0.2+)*. |

## Paper 26.x UX & Anti-Bot Protections

| Key | Default | Description |
|---|---|---|
| `dialogs.enabled` | `true` | Show native Minecraft 1.21.6+ / 26.x Dialog windows for Login, Register, and 2FA. |
| `captcha.enabled` | `true` | Enable Anti-Bot GUI Inventory Captcha. |
| `captcha.mode` | `"REGISTER"` | When to require Captcha: `REGISTER`, `LOGIN`, `BOTH`, or `NONE`. |
| `captcha.max-attempts` | `3` | Max wrong Captcha clicks before kick (`0` or less = unlimited). |
| `captcha.bypass-premium` | `true` | Automatically bypass Captcha for verified premium accounts. |
| `captcha.bypass-bedrock` | `true` | Automatically bypass Captcha for Floodgate Bedrock accounts. |
| `inventory-hider.enabled` | `true` | Hide inventory & armor at the packet level while unauthenticated (never modifies real data). |
| `portal-stuck-fix.enabled` | `true` | Move players spawning inside Nether/End portals to a safe nearby spot until authenticated. |
| `anti-ghost-player.enabled` | `true` | Reject duplicate concurrent handshakes for the same username. |

## Notifications, 2FA & Email

| Key | Default | Description |
|---|---|---|
| `use-titles` | `true` | Show titles while awaiting authentication (automatically suppressed during Captcha & Native Dialogs). |
| `use-action-bar` | `false` | Show action bar prompts while awaiting authentication. |
| `milliseconds-to-refresh-notification` | `10000` | Prompt refresh interval in ms (`-1` disables). |
| `totp.enabled` | `true` | Enable TOTP 2FA with native Paper QR map projection. |
| `totp.label` | `"DysnoAuth"` | Issuer label displayed in authenticator apps. |
| `totp.delay` | `1000` | Delay in ms before projecting the QR map. |
| `mail.enabled` | `false` | Enable SMTP email verification & password recovery. |
| `debug` | `false` | Enable verbose debug logging. |
