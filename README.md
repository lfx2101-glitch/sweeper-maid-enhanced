# Sweeper Maid (Enhanced)

A Minecraft Forge 1.20.1 mod for optimizing by periodically sweeping dropped items and detecting chunk overloads.

Fork of [Viola-Siemens/Sweeper-Maid](https://github.com/Viola-Siemens/Sweeper-Maid), enhanced with:

- Independent **chunk-overload cleanup** that runs on its own cadence (decoupled from the scheduled sweep). When a single chunk has too many dropped item entities, that chunk is cleaned immediately.
- **Clickable teleport** in the chunk-overload chat message — click coordinates to run `/sweepermaid tp <x> <z>` and jump to the affected chunk.
- **FIFO dustbin storage** — newly swept items go to the lowest-index dustbin; when all dustbins are full, the oldest items (stored in the highest-index dustbin) are discarded to make room.
- **In-game config commands** — most config values (except message templates) can be read and modified at runtime via `/sweepermaid config`, with automatic persistence and hot-reload.

## Commands

| Command | Permission | Description |
|---|---|---|
| `/sweepermaid dustbin [index]` | `PERMISSION_LEVEL_DUSTBIN` (default 0) | Open dustbin container `index` (0..DUSTBIN_COUNT-1). |
| `/sweepermaid clean` | `PERMISSION_LEVEL_CLEAN` (default 2) | Trigger a full sweep immediately (resets the countdown). |
| `/sweepermaid tp <x> <z>` | `PERMISSION_LEVEL_TP` (default 2) | Teleport to the top of chunk center `(x, z)`. Used by the chunk-overload message's clickable text. |
| `/sweepermaid config list` | 2 (op) | List all config keys editable via command. |
| `/sweepermaid config get <key>` | 2 (op) | Show the current value of `key`. |
| `/sweepermaid config set <key> <value>` | 2 (op) | Hot-update `key` and persist to `config/sweeper_maid-common.toml`. |

### Config keys editable via command

Integer keys: `ITEM_SWEEP_INTERVAL`, `ITEM_OVERLOAD_THRESHOLD`, `DUSTBIN_COUNT`, `PERMISSION_LEVEL_DUSTBIN`, `PERMISSION_LEVEL_CLEAN`, `CHUNK_OVERLOAD_CHECK_INTERVAL`, `CHUNK_OVERLOAD_ENTITY_THRESHOLD`, `PERMISSION_LEVEL_TP`.

String key: `DUSTBIN_NAME`.

List keys (comma-separated `ResourceLocation`s): `EXTRA_ENTITY_TYPES`, `ITEM_WHITELIST`, `ITEM_BLACKLIST`.

Message templates (`MESSAGE_*`, `OVERLOAD_MESSAGE`, `CHAT_MESSAGE_AFTER_SWEEP`, `CHUNK_OVERLOAD_MESSAGE`, etc.) are **file-only** — edit `config/sweeper_maid-common.toml` directly and Forge will hot-reload them.

## Config (overview)

| Key | Default | Meaning |
|---|---|---|
| `ITEM_SWEEP_INTERVAL` | `600` | Seconds between scheduled sweeps. 0 disables the scheduled sweep. |
| `ITEM_OVERLOAD_THRESHOLD` | `640` | Per-chunk dropped-item count that triggers a warning in the scheduled sweep's report. |
| `OVERLOAD_MESSAGE` | (text) | Warning text for the scheduled sweep's overload report. `$1=x $2=z $3=count $4=item`. File-only. |
| `EXTRA_ENTITY_TYPES` | `["minecraft:arrow","minecraft:spectral_arrow"]` | Entity types also killed during sweeps. |
| `ITEM_WHITELIST` | `["minecraft:nether_star","minecraft:heavy_core"]` | Items never cleaned. |
| `ITEM_BLACKLIST` | `["minecraft:cobblestone","minecraft:sand"]` | Items cleaned but NOT stored in dustbin. |
| `DUSTBIN_NAME` | `"Dustbin "` | Prefix for dustbin container titles. |
| `DUSTBIN_COUNT` | `8` | Number of dustbins (1..64). Adjusted on next server tick. |
| `PERMISSION_LEVEL_DUSTBIN` | `0` | Op level required to open dustbin. |
| `PERMISSION_LEVEL_CLEAN` | `2` | Op level required to `/sweepermaid clean`. |
| `CHUNK_OVERLOAD_CHECK_INTERVAL` | `30` | Seconds between independent chunk-overload scans. 0 disables. |
| `CHUNK_OVERLOAD_ENTITY_THRESHOLD` | `200` | Dropped-item entities in one chunk that triggers an independent cleanup of that chunk. |
| `CHUNK_OVERLOAD_MESSAGE` | (text) | Chat message after an independent chunk-overload cleanup. `$1=x $2=z $3=count`. File-only. |
| `PERMISSION_LEVEL_TP` | `2` | Op level required to use `/sweepermaid tp` (and thus the clickable teleport). |
| `MESSAGE_BEFORE_SWEEP_15_30_60` | (text) | ActionBar text at 60/30/15s before a scheduled sweep. `$1=seconds`. File-only. |
| `MESSAGE_BEFORE_SWEEP_1_10` | (text) | ActionBar text at 1-10s before a scheduled sweep. `$1=seconds`. File-only. |
| `MESSAGE_AFTER_SWEEP` | (text) | ActionBar text after a scheduled sweep. `$1=items $2=entities $3=blacklist`. File-only. |
| `MESSAGE_WRONG_DUSTBIN` | (text) | Message for an out-of-range dustbin index. File-only. |
| `CHAT_MESSAGE_AFTER_SWEEP` | (text) | Chat message after a scheduled sweep, to which dustbin links are appended. File-only. |

## Building

This repo builds via GitHub Actions — no local dev environment required.

```bash
./gradlew build
```

The built jar will be in `build/libs/`.
