# EloSyncPlugin

A Paper 1.21.11 plugin that reads Elo from the **PhoenixDuelsLite** plugin's database and pushes it to your EloCrucible website automatically.

## How it works

1. On an interval (default every 60s) and on demand via `/elosync sync`, the plugin runs a SQL query against PhoenixDuelsLite's database.
2. It packages every player's `username, elo, wins, losses, win_streak` into a JSON payload.
3. It POSTs that payload to the `syncElo` backend function on your Base44 site.
4. The function upserts each player (matched by username, case-insensitive) into the `Player` entity — the leaderboard updates live via realtime subscriptions.

## Build

Requires **JDK 21** and **Gradle 8+** (the project uses the Shadow plugin to bundle the MariaDB driver).

```bash
cd plugin/EloSyncPlugin
./gradlew shadowJar
```

The compiled plugin is at `build/libs/EloSyncPlugin-1.0.0.jar`.

> If you don't have the `gradlew` wrapper, run `gradle wrapper --gradle-version 8.10` first, or just use a local Gradle install: `gradle shadowJar`.

## Install

1. Drop `EloSyncPlugin-1.0.0.jar` into your Paper 1.21.11 server's `plugins/` folder.
2. Start the server once to generate `plugins/EloSyncPlugin/config.yml`, then stop it.
3. Edit `config.yml`:
   - **`database.*`** — point at PhoenixDuelsLite's database. PhoenixDuelsLite defaults to SQLite; if so, set `type: sqlite` and `path` to the PhoenixDuelsLite `.db` file (usually `plugins/PhoenixDuelsLite/data.db`). If you configured PhoenixDuelsLite for MySQL, set `type: mysql` and the matching host/port/name/user/password.
   - **`query`** — adjust table/column names to your PhoenixDuelsLite version. The query **must** return columns aliased as `username, elo, wins, losses, win_streak` (and may include optional `country`, `favorite_weapon`). Open the PhoenixDuelsLite DB and inspect its table to confirm exact names.
   - **`website.endpoint`** — get this URL from your Base44 dashboard: **Code → Functions → `syncElo` → endpoint URL**. Paste it here.
   - **`website.api-key`** — optional. If you secure the endpoint, paste the same key here.
4. Restart the server. The first sync runs ~5s after enable; then on the configured interval.

## Commands

| Command | Permission | Description |
|---|---|---|
| `/elosync sync` | `elosync.admin` (op) | Trigger a sync immediately. |
| `/elosync reload` | `elosync.admin` (op) | Reload `config.yml`. |

## Notes

- All DB access and HTTP run on an **async** thread — never on the main server thread.
- The sync is **idempotent**: re-running it just updates the same player rows.
- If a player changes their Minecraft name, they'll appear as a new row (matched by username). Match by UUID instead by changing the query + function if you need that.
- The bundled driver is MariaDB (works for MySQL too). SQLite uses Paper's built-in driver, so no extra dependency is shaded for it.