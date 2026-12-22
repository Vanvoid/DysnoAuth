# Database & Migration

## Supported Databases

Configure `database.type` in `plugins/DysnoAuth/config.conf`:

| `database.type` | Backend | Notes |
|---|---|---|
| `dysnoauth-sqlite` | **SQLite** *(default)* | Stored in `plugins/DysnoAuth/user-data.db`. Zero setup required. |
| `dysnoauth-mysql` | **MySQL / MariaDB** | Uses MariaDB JDBC driver + HikariCP. Configure `database.properties.mysql`. |
| `dysnoauth-postgresql` | **PostgreSQL** | Uses PostgreSQL JDBC driver + HikariCP. Configure `database.properties.postgresql`. |

All database engines use table `dysnoauth_data` with schema auto-creation and validation on startup (including `last_password_auth` for the 5-day Smart IP Session policy).

---

## Migrating From Another Plugin

DysnoAuth includes built-in migrators so you can move existing player passwords and accounts without forcing everyone to re-register.

### Supported `migration.type` Values

- **LibreLogin**: `librelogin-sqlite`, `librelogin-mysql`
- **AuthMe / AuthMeReReloaded**: `authme-sqlite`, `authme-mysql`, `authme-postgresql`
- **FastLogin** *(run AuthMe migration first)*: `fastlogin-sqlite`, `fastlogin-mysql`
- **LoginSecurity**: `loginsecurity-sqlite`, `loginsecurity-mysql`
- **nLogin**: `nlogin-sqlite`, `nlogin-mysql`
- **JPremium**: `jpremium-mysql`
- **LimboAuth**: `limboauth-mysql`
- **Aegis**: `aegis-mysql`
- **Authy**: `authy-sqlite`, `authy-mysql`
- **DynamicBungeeAuth**: `dba-mysql`
- **LogIt**: `logit-mysql`

### Migration Steps

1. **Back up** both your old database and `plugins/DysnoAuth/`.
2. Stop your server.
3. Open `plugins/DysnoAuth/config.conf` and under `migration`:
   - Set `migration.type` to your source plugin (e.g. `"authme-sqlite"` or `"librelogin-sqlite"`).
   - Fill in `migration.old-database` connection details / file path and table name.
   - Set `migration.on-next-startup = true`.
4. Start the server. DysnoAuth will import all users automatically and reset `migration.on-next-startup` back to `false` once finished.
