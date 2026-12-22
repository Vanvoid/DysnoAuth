# Premium & Bedrock Auto-Login

DysnoAuth natively supports **Mojang Premium Auto-Login** on Paper/Purpur 26.x as well as **Floodgate (Geyser)** Bedrock auto-login.

## Why Did My Premium Account Still Need to `/register` First?

By default, `auto-register` is set to **`false`** in `plugins/DysnoAuth/config.conf`.

This is intentional for semi-premium (mixed premium + offline/cracked) servers:

### Mode 1: Opt-In Premium (`auto-register = false`, Default)
- New players register once with `/register <password> <password>` (or via the Native Dialog).
- Premium players then run:
  1. `/premium <password>`
  2. `/premiumconfirm`
- On every future join, DysnoAuth authenticates them directly via Mojang encryption and **auto-logs them in** without asking for a password or Captcha.
- **Advantage**: Cracked players can still use usernames that happen to exist on Mojang if the real owner does not play on your server.

### Mode 2: Automatic First-Join Premium (`auto-register = true`)
- Set `auto-register = true` in `plugins/DysnoAuth/config.conf` and reload/restart.
- Any **new** player whose username exists in Mojang's database (with exact capitalization) is immediately verified via Mojang session encryption and **auto-logged in on their very first join** without `/register` or `/login`.
- **Trade-off**: Cracked players will not be able to join using any Mojang-registered username.
- **Existing database accounts**: Changing `auto-register = true` only affects *newly created* accounts. If an account was already registered while `auto-register = false`, enable premium on it using `/premium <password>` (as the player) or `/dysnoauth user premium <player>` (as staff).

## Minecraft 26.x & 26.4+ Encryption Support

DysnoAuth uses **PacketEvents 2.15+** with zero fragile NMS reflection:
- **Minecraft 26.4+ clients**: X25519 key exchange + Java 25 `HKDF-SHA256` + `APPLY_OPTIONS` / `OPTIONS_APPLIED` + directional Netty AES-CFB8 ciphers.
- **Minecraft 26.1 – 26.3 clients**: Standard RSA-1024 encryption handshake + Netty AES-CFB8 ciphers.

## Bedrock (Floodgate / Geyser) Support

- Install **Geyser-Spigot** and **Floodgate** on your Paper server.
- DysnoAuth detects Floodgate automatically on startup and logs verified Bedrock players in automatically (bypassing password prompts, Native Dialogs, and Captcha when `captcha.bypass-bedrock = true`).

## Profile Conflict Resolution

Configure `profile-conflict-resolution-strategy` in `config.conf` to decide what happens when a premium player changes their username to match an existing offline player:
- `BLOCK` *(default, safest)* — Blocks conflicting logins until staff resolves it.
- `USE_OFFLINE` — Keeps the offline profile; requires the offline password.
- `OVERWRITE` *(use with caution)* — Overwrites the offline profile with the premium profile.
