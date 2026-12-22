# Installation & Quick Setup

## Requirements

- **Server Software**: **Paper 26.x** or **Purpur 26.x** (standalone mode — no BungeeCord/Velocity proxy forwarding).
- **Java Version**: **Java 25** or newer.
- **Internet Access on First Startup**: Required once so Paper's native `PluginLoader` (`MavenLibraryResolver`) can download Maven Central runtime libraries (HikariCP, JDBC drivers, Configurate, Caffeine, BouncyCastle, TOTP, etc.) into Paper's library cache.

## Step-by-Step Installation

1. **Download** the latest `DysnoAuth-<version>.jar` from [GitHub Releases](https://github.com/Vanvoid/DysnoAuth/releases) or Modrinth.
2. **Stop** your Paper/Purpur server.
3. Place `DysnoAuth-<version>.jar` into your server's `plugins/` folder.
4. Open `server.properties` and ensure:
   ```properties
   online-mode=false
   ```
   > **Important**: DysnoAuth handles Mojang authentication itself for premium accounts and refuses to start if `online-mode=true` or proxy forwarding is enabled.
5. **Start** your server. On first boot, DysnoAuth will automatically:
   - Load runtime dependencies via Paper's `PluginLoader`.
   - Generate `plugins/DysnoAuth/config.conf` and `plugins/DysnoAuth/messages.conf`.
   - Create the SQLite database `plugins/DysnoAuth/user-data.db`.
   - Create the void authentication world (`limbo`) if it does not already exist.
6. *(Optional)* Customize `plugins/DysnoAuth/config.conf` and `messages.conf`, then apply changes with:
   - `/dysnoauth reload configuration`
   - `/dysnoauth reload messages`

## Security Best Practices

- Keep `plugins/DysnoAuth/user-data.db` and `plugins/DysnoAuth/ip-hash.key` **private** (never commit or share them publicly).
- Use a firewall if your server is exposed to the internet.
- Keep `default-crypto-provider = "Argon-2ID"` (default) for strong memory-hard password hashing.
