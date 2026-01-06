# GijinkakunRestart Plugin

GijinkakunRestart is a Paper plugin that restarts your server on a schedule or on demand. Players see two-line title warnings with sounds and a final countdown before `/restart` is fired. Messages, colors, sounds, and languages are fully configurable.

## Features

- Daily scheduled restart at a configured time (24h).
- Two-line title warnings (per-minute + countdown) with configurable sounds.
- Forced restart command (`/gijinkakunrestart <minutes>`) with warnings.
- `/gijinkakunrestart time` shows time remaining until the scheduled restart.
- Per-language message bundles (`messages_<lang>.yml`) with hex/named colors.
- Tab completion and simple permission model.

## Commands and permissions

| Command | What it does | Permission | Default |
| --- | --- | --- | --- |
| `/gijinkakunrestart <30|15|10|5|1>` | Schedule a forced restart in N minutes (with warnings/countdown). | `gijinkakunrestart.use` | op |
| `/gijinkakunrestart time` | Show time remaining until the scheduled restart. | `gijinkakunrestart.time` | true |

## Configuration

`config.yml` (minimal):

```yaml
language: "en"          # Which messages_<lang>.yml to load (en, de, es, fr, it, ja, ko, pt_br, ru, zh_cn)
restart-time: "08:30"   # 24h clock
sound: "BLOCK_NOTE_BLOCK_PLING"  # Bukkit sound enum for warnings/countdown
```

Messages are stored in separate files by language. Example (`messages_en.yml`):

```yaml
messages:
  warning_30:
    title: "30 mins"
    subtitle: "Until Server Restart"
    color: "#FF5555"
  countdown:
    title: "%seconds% seconds"
    subtitle: "Until restart"
    color: "#FF5555"
  restart:
    title: "Server Restarting"
    subtitle: "Please reconnect shortly."
    color: "#FF0000"
  forced_restart:
    text: "Restart scheduled in %minutes% minutes."
    color: "#FF5555"
```

Edit the `messages_<lang>.yml` files in the plugin data folder to change titles, subtitles, and colors. Forced-restart feedback to the command sender uses the `text` entry.

## Installation

1) Drop the jar into `plugins/` on a Paper/Purpur 1.21.1+ server (Java 21).  
2) Start the server; `config.yml` and `messages_<lang>.yml` files will be copied.  
3) Set `language`, `restart-time`, and `sound`; tweak message files as needed.  
4) Restart or reload the plugin.

## Usage

- Automatic: server restarts daily at `restart-time` with warnings at 30/15/10/5/1 minutes and a 10-second countdown.  
- Manual: `/gijinkakunrestart <30|15|10|5|1>` schedules a forced restart in N minutes with the same warning flow.  
- Check remaining time: `/gijinkakunrestart time`.

## Building

1) Clone the repo.  
2) Ensure Java 21 is available.  
3) Run `./gradlew build` (or `gradlew.bat build` on Windows).  
4) Jar outputs to `build/libs/`.

 Built against `io.papermc.paper:paper-api:1.21.1-R0.1-SNAPSHOT`. Adjust `paperApiVersion` in `build.gradle` if your server version differs.

## Dependencies

None beyond the Spigot/Paper API.

## Troubleshooting

- Make sure the server is started via a restart-capable script and `spigot.yml` points `restart-script` to it; otherwise `/restart` will just stop the server.  
- Delete old config/message files if you want fresh defaults after updates.  
- Check console logs for color/sound errors; invalid entries fall back to defaults.

## License

GPL-3.0. See [LICENSE](LICENSE.txt).
