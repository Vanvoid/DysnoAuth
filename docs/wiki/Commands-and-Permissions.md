# Commands & Permissions

## Player Commands

| Command | Aliases | Description |
|---|---|---|
| `/register <password> <password>` | `/reg` | Register a new account (also available via Native Dialog). |
| `/login <password> [2fa]` | `/l`, `/log` | Log in to your account (also available via Native Dialog). |
| `/changepassword <old> <new> <new>` | `/changepass`, `/passwd`, `/passch` | Change your account password (also updates `last_password_auth`). |
| `/premium <password>` | `/autologin` | Request enabling Mojang premium auto-login on your account. |
| `/premiumconfirm` | `/confirmpremium` | Confirm enabling premium auto-login. |
| `/cracked` | `/manuallogin` | Disable premium auto-login and return to password login. |
| `/2fa` | `/2fauth`, `/2fauthcode` | Start TOTP 2FA setup (gives a native QR map to scan). |
| `/2faconfirm <code>` | — | Confirm and enable TOTP 2FA with your 6-digit authenticator code. |
| `/setemail <email> <password>` | — | Link a recovery email address (requires `mail.enabled = true`). |
| `/verifyemail <token>` | — | Verify your linked recovery email. |
| `/resetpassword` | — | Request a password reset email token. |
| `/confirmpasswordreset <token> <new> <new>` | — | Complete password reset using the emailed token. |

---

## Staff Commands (`/dysnoauth` or `/da`)

| Command | Permission | Description |
|---|---|---|
| `/dysnoauth about` | *(none)* | Show DysnoAuth version and platform info. |
| `/dysnoauth reload configuration` | `dysnoauth.reload.configuration` | Reload `config.conf`. |
| `/dysnoauth reload messages` | `dysnoauth.reload.messages` | Reload `messages.conf`. |
| `/dysnoauth dump` | `dysnoauth.dump` | Generate a diagnostic dump. |
| `/dysnoauth email test <email>` | `dysnoauth.email.test` | Send a test email to verify SMTP settings. |
| `/dysnoauth user info <player>` | `dysnoauth.user.info` | View account details (UUID, premium status, 2FA, last seen, IP). |
| `/dysnoauth user alts <player>` | `dysnoauth.user.alts` | List accounts registered/logged in from the same IP. |
| `/dysnoauth user login <player>` | `dysnoauth.user.login` | Force-authenticate an online player. |
| `/dysnoauth user register <player> <password>` | `dysnoauth.user.register` | Register an account for a player manually. |
| `/dysnoauth user unregister <player>` | `dysnoauth.user.unregister` | Clear a player's password/session (keeps UUID record). |
| `/dysnoauth user delete <player>` | `dysnoauth.user.delete` | Permanently delete a player's database entry. |
| `/dysnoauth user pass-change <player> <password>` | `dysnoauth.user.pass-change` | Change another player's password. |
| `/dysnoauth user premium <player>` | `dysnoauth.user.premium` | Force-enable premium auto-login for a player. |
| `/dysnoauth user cracked <player>` | `dysnoauth.user.cracked` | Force-disable premium auto-login for a player. |
| `/dysnoauth user migrate <oldName> <newName>` | `dysnoauth.user.migrate` | Migrate a user profile to a new nickname. |
| `/dysnoauth user 2faoff <player>` | `dysnoauth.user.2faoff` | Disable TOTP 2FA for a player. |
| `/dysnoauth user emailoff <player>` | `dysnoauth.user.emailoff` | Remove a player's linked email. |
| `/dysnoauth user setemail <player> <email>` | `dysnoauth.user.setemail` | Set a player's linked email directly. |
