# Changelog

## 1.0.0
- Initial DysnoAuth fork from LibreLogin modernized for Paper/Purpur 26.x and Java 25.
- Removed Velocity, BungeeCord, RedisBungee, NanoLimbo, Protocolize, and legacy Adventure 4.14.0 constraints.
- Added Minecraft 26.4+ X25519 / HKDF-SHA256 / `APPLY_OPTIONS` premium handshake and Netty AES-CFB8 cipher handlers.
- Added Smart IP Session with configurable 5-day periodic password re-verification (`last_password_auth`).
- Added Native Minecraft Dialogs, GUI Captcha Anti-Bot, PacketEvents Inventory Hider, Portal Stuck Fix, Anti Ghost Player guard, native PacketEvents 2FA QR map projector, and PlaceholderAPI expansion.
