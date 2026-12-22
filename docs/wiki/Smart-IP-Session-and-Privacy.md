# Smart IP Session & IP Privacy

## How Smart IP Session Works

DysnoAuth aims to balance **player convenience** with **account safety**:

1. When a player logs in or registers with their password, DysnoAuth records:
   - Their IP address (hashed by default)
   - `last_password_auth` — the exact timestamp when the player **actually entered their password**.
2. When the player reconnects later from the **exact same IP address**:
   - If the time since `last_password_auth` is **less than `ip-session.reverify-password-days`** (default **5 days**), the player **automatically logs in** directly into their world without typing `/login`.
   - This IP-session auto-login **never resets `last_password_auth`**.
3. Once **5 days** have passed since `last_password_auth` (even on the same IP):
   - DysnoAuth prompts the player to re-enter their password with a friendly reminder explaining that this is a routine 5-day check so they don't forget their password.
   - After entering their password, `last_password_auth` resets and a fresh 5-day window begins.
4. If the player joins from a **different IP address**:
   - Password login is required immediately, regardless of how many days remain.
5. **Premium Auto-Login** and **Floodgate (Bedrock)** players always auto-login and are never forced into the 5-day password cycle.

## Configuration

In `plugins/DysnoAuth/config.conf`:

```hocon
ip-session {
  # Enable same-IP auto-login
  enabled = true

  # Days before requiring password re-verification on the same IP.
  # Set to 0 or less to never expire while the IP stays the same.
  reverify-password-days = 5

  # Hash stored IP addresses using keyed HMAC-SHA256 (recommended)
  hash-stored-ip = true
}
```

## IP Privacy: Keyed HMAC-SHA256 Hashing

When `ip-session.hash-stored-ip = true` (default in upcoming v1.0.2+):

- On first startup, DysnoAuth generates a cryptographically random **256-bit secret key** saved locally in `plugins/DysnoAuth/ip-hash.key` (with POSIX `0600` permissions on Linux/macOS).
- Before storing any player IP in `dysnoauth_data.ip`, DysnoAuth hashes it with **HMAC-SHA256** (`hmac-sha256:<base64url>`).
- **Why HMAC-SHA256 instead of plain SHA-256?** Plain SHA-256 over IPv4 (~4.3 billion addresses) can be reversed via brute-force/rainbow tables. Keyed HMAC-SHA256 with a local 256-bit pepper ensures that even if `user-data.db` leaks, raw IP addresses cannot be recovered without `ip-hash.key`.
- **Zero disruption on upgrade**: Existing plaintext IP rows continue working and are upgraded automatically to `hmac-sha256:...` on the player's next login.
- **Full feature compatibility**: Smart IP Session, `ip-limit`, `/dysnoauth user alts`, and `%dysnoauth_session_days_left%` all continue to work normally. `/dysnoauth user info` displays `<hashed>` for protected rows.

> **Backup Note**: Back up `plugins/DysnoAuth/ip-hash.key` alongside your database. If you delete `ip-hash.key`, a new key will be generated and active IP sessions will simply ask players to log in once with their password.
