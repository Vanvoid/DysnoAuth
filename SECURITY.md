# Security Policy

Security is a top priority for **DysnoAuth**. Because DysnoAuth handles player authentication, session verification, and credential storage on Paper/Purpur 26.x servers, we appreciate responsible disclosure of any security vulnerabilities.

## Supported Versions

Only the latest release in the active `1.0.x` series for **Paper / Purpur 26.x (Java 25)** receives security patches.

| Version | Supported | Notes |
| --- | :---: | --- |
| `1.0.2` (latest `1.0.x`) | :white_check_mark: | Active support (includes keyed HMAC-SHA256 IP hashing) |
| `1.0.0` – `1.0.1` | :warning: | Upgrade to `1.0.2+` for IP privacy hashing & Paper 26.x fixes |
| Legacy LibreLogin (`0.x`) / Proxy builds | :x: | Not supported by DysnoAuth (standalone Paper/Purpur 26.x only) |

## Reporting a Vulnerability

**Please do NOT report security vulnerabilities via public GitHub Issues, Pull Requests, or Discussions.**

Instead, report vulnerabilities privately through **GitHub Security Advisories**:

- **Private Advisory Form**: https://github.com/Vanvoid/DysnoAuth/security/advisories/new

### What to Include in Your Report

To help us reproduce and fix the issue quickly, please include:

- **Affected version**: DysnoAuth version (e.g., `1.0.2`), Paper/Purpur 26.x build, and Java version.
- **Vulnerability description**: Clear explanation of the flaw and potential security impact.
- **Reproduction steps / PoC**: Exact steps, packet sequence, or minimal configuration needed to reproduce the issue.
- **Sanitized logs/config**: Relevant console logs or `config.conf` snippets (**never** include real player passwords, `user-data.db`, `ip-hash.key`, or database credentials).

### Response & Disclosure Timeline

- **Initial acknowledgment**: Within **72 hours** of receiving your report.
- **Triage & assessment**: Within **7 days**, we will confirm whether the issue is reproducible and assess its severity.
- **Fix & coordinated disclosure**: Once a fix is verified and released, we will publish a security advisory and credit the reporter (unless anonymity is requested).

## Scope

### In Scope
- Authentication bypass (bypassing `/login`, `/register`, TOTP 2FA, or GUI Captcha while unauthorized)
- Smart IP Session bypass (circumventing the `ip-session.reverify-password-days` cycle, `last_password_auth` tracking, or IP matching)
- Premium handshake & encryption vulnerabilities (Minecraft 26.4+ X25519 / HKDF-SHA256 / `APPLY_OPTIONS` or legacy RSA-1024 spoofing, Mojang session bypass)
- Unauthorized player interaction bypasses (Inventory Hider leaks/dupes, command/movement/interaction blockers in limbo, Anti Ghost Player duplicate-session exploits)
- Cryptographic weaknesses, SQL injection in database/migrator providers, or accidental secret leakage (password hashes, TOTP secrets, `ip-hash.key`, or sensitive data written to logs)

### Out of Scope
- Server misconfigurations (e.g., exposing backend ports without a firewall, publicly leaking `user-data.db` or `ip-hash.key`, disabling `ip-session.hash-stored-ip`, or enabling `profile-conflict-resolution-strategy = OVERWRITE`)
- Weak player-chosen passwords when `minimum-password-length` or `forbidden-passwords.txt` is not enforced
- Vulnerabilities exclusively inside third-party dependencies or platforms (Paper/Purpur core, Floodgate, PlaceholderAPI, LuckPerms), unless caused by DysnoAuth's integration

## Security Design & Admin Hardening Checklist

DysnoAuth ships with the following built-in protections:
- **Password Hashing**: **Argon2id** (`Argon-2ID`) by default (16 MiB memory, 2 iterations, 16-byte random salt, 32-byte hash) with **BCrypt-2A** fallback.
- **IP Privacy**: Keyed **HMAC-SHA256** (`ip-session.hash-stored-ip = true`) using a server-local 256-bit secret key stored in `plugins/DysnoAuth/ip-hash.key` (`0600` permissions on POSIX systems).
- **Packet-Level Inventory Protection**: Unauthenticated inventories are hidden at the packet level without modifying real server-side inventory data.
- **Modern Paper 26.x Protocol**: PacketEvents 2.15+ handshake handling without fragile NMS reflection.

### Recommended Server Hardening
1. Keep `plugins/DysnoAuth/user-data.db`, `plugins/DysnoAuth/ip-hash.key`, and `plugins/DysnoAuth/config.conf` strictly private (back up `ip-hash.key` alongside your database).
2. Keep `default-crypto-provider = "Argon-2ID"` and `ip-session.hash-stored-ip = true`.
3. Keep `profile-conflict-resolution-strategy = "BLOCK"` unless you specifically accept the trade-offs of `USE_OFFLINE` / `OVERWRITE`.
4. Configure `minimum-password-length`, `max-login-attempts`, and `seconds-to-authorize` to fit your public server's threat model.
5. Keep Paper/Purpur 26.x, Java 25, and DysnoAuth updated to the latest release.
