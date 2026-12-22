# Welcome to the DysnoAuth Wiki

**DysnoAuth** is a modernized, lightweight **Paper / Purpur 26.x** authentication plugin built for **Java 25**, forked from [kyngs/LibreLogin](https://github.com/kyngs/LibreLogin) under **MPL-2.0**.

## Documentation Pages

- **[Installation & Quick Setup](Installation-and-Setup)** — Server requirements, `server.properties`, and first-run setup.
- **[Smart IP Session & IP Privacy](Smart-IP-Session-and-Privacy)** — Same-IP auto-login, the 5-day password re-verification cycle, and HMAC-SHA256 IP hashing.
- **[Premium & Bedrock Auto-Login](Premium-and-Bedrock-Auto-Login)** — How `auto-register`, `/premium`, Paper 26.x/26.4+ encryption, and Floodgate work.
- **[Commands & Permissions](Commands-and-Permissions)** — Full list of player and staff commands with permission nodes.
- **[Configuration Reference](Configuration-Reference)** — Every major option in `plugins/DysnoAuth/config.conf` explained.
- **[Database & Migration](Database-and-Migration)** — SQLite, MySQL/MariaDB, PostgreSQL, and migrating from LibreLogin, AuthMe, FastLogin, LoginSecurity, and more.
- **[Placeholders & Integrations](Placeholders-and-Integrations)** — PlaceholderAPI expansions, LuckPerms contexts, Floodgate, and the public API.

## Highlights

- **Standalone Paper / Purpur 26.x (Java 25)**: No proxy dead code (BungeeCord/Velocity/NanoLimbo/Protocolize removed).
- **Native Minecraft Dialogs**: Built-in 1.21.6+ / 26.x Dialog UI for `/register`, `/login`, and 2FA with chat fallback.
- **Anti-Bot GUI Captcha & Packet-Level Inventory Hider**: Stop bots before registration/login without ever mutating real player inventories.
- **Slim JAR (~5.85 MB)**: Uses Paper's native `PluginLoader` (`MavenLibraryResolver`) to load Maven Central runtime libraries automatically.

## Links

- **Source Code**: https://github.com/Vanvoid/DysnoAuth
- **Issue Tracker**: https://github.com/Vanvoid/DysnoAuth/issues
- **Releases**: https://github.com/Vanvoid/DysnoAuth/releases
- **License**: Mozilla Public License 2.0 (MPL-2.0) — Fork of [kyngs/LibreLogin](https://github.com/kyngs/LibreLogin)
