# Placeholders & Integrations

## PlaceholderAPI

When **PlaceholderAPI** is installed, DysnoAuth registers the `%dysnoauth_*%` expansion automatically:

| Placeholder | Output | Description |
|---|---|---|
| `%dysnoauth_authenticated%` | `true` / `false` | Whether the player is fully authenticated (and not awaiting 2FA). |
| `%dysnoauth_premium%` | `true` / `false` | Whether Mojang premium auto-login is enabled for the player. |
| `%dysnoauth_2fa_enabled%` | `true` / `false` | Whether TOTP 2FA is enabled on the player's account. |
| `%dysnoauth_session_days_left%` | `0..N` or `unlimited` | Days remaining before the player must re-enter their password on the same IP (`unlimited` for premium/Bedrock or when `reverify-password-days <= 0`). |

## LuckPerms

When **LuckPerms** is installed, DysnoAuth automatically registers two player contexts:
- `dysnoauth-authorized` (`true` / `false`)
- `dysnoauth-awaiting2fa` (`true` / `false`)

You can use these contexts to restrict commands or permissions while a player is still in the limbo authentication world.

## Floodgate (Geyser)

When **Floodgate** is installed, verified Bedrock players are automatically authenticated and bypass Captcha by default (`captcha.bypass-bedrock = true`).

## Developer API (`dev.dysnoauth.api`)

Third-party plugins can hook into DysnoAuth via `DysnoAuthProvider` and `DysnoAuthAPI`:
- Access `AuthorizationProvider`, `DatabaseProvider`, `CryptoProvider`, `EventProvider`, and `User`.
- Subscribe to events:
  - `AuthenticatedEvent` (`LOGIN`, `REGISTER`, `PREMIUM`, `SESSION`, `FORCE`)
  - `WrongPasswordEvent`
  - `PasswordChangeEvent`
  - `PremiumLoginSwitchEvent`
  - `LimboServerChooseEvent` / `LobbyServerChooseEvent`
