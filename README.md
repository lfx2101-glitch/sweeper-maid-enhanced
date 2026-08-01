# Sweeper Maid (Enhanced) · 清洁女仆（增强版）

[English](#english) · [中文](#中文)

---

<a name="english"></a>
## English

A Minecraft Forge 1.20.1 mod for optimizing servers by periodically sweeping dropped items, cleaning unnamed living entities, and detecting chunk overloads.

Fork of [Viola-Siemens/Sweeper-Maid](https://github.com/Viola-Siemens/Sweeper-Maid), enhanced with:

- **Independent chunk-overload cleanup** that runs on its own cadence (decoupled from the scheduled sweep). When a single chunk has too many dropped item entities, that chunk is cleaned immediately.
- **Clickable teleport** in the chunk-overload chat message — click the coordinates to run `/sweepermaid tp <x> <z>` and jump to the affected chunk.
- **FIFO dustbin storage** — newly swept items go to the lowest-index dustbin; when all dustbins are full, the oldest items (stored in the highest-index dustbin) are discarded to make room.
- **Unnamed living-entity cleanup** — every living entity (animals, monsters, water creatures, ambient) without a custom name is cleared during a scheduled or manual full sweep. Named entities, players, and armor stands are preserved. Non-living entities (minecarts, boats, item frames, paintings, etc.) are left untouched.
- **Entity whitelist for cleanup** — `ENTITY_WHITELIST` lets you protect specific entity types (by `EntityType` id, e.g. `minecraft:villager`) from being swept, in addition to the named/player/armor-stand carve-outs. Applied to all non-item entities; useful for remedying an entity that gets wrongly cleaned.
- **In-game config commands with hot-reload** — most config values (except message templates) can be read and modified at runtime via `/sweepermaid config`, with automatic persistence. List-type configs (`ITEM_WHITELIST`, `ITEM_BLACKLIST`, `ENTITY_WHITELIST`) support per-element `add`/`remove`. Tab-completion is available on the `key` argument and on list-element removal.

### Commands

| Command | Permission | Description |
|---|---|---|
| `/sweepermaid dustbin [index]` | `PERMISSION_LEVEL_DUSTBIN` (default 0) | Open dustbin container `index` (0..DUSTBIN_COUNT-1). |
| `/sweepermaid clean` | `PERMISSION_LEVEL_CLEAN` (default 2) | Trigger a full sweep immediately (resets the countdown). |
| `/sweepermaid clear-dustbin [index]` | `PERMISSION_LEVEL_CLEAR_DUSTBIN` (default 2) | Manually empty dustbin `index` (0..DUSTBIN_COUNT-1). Omit `index` to clear **all** dustbins. Contents are discarded (not restored to the world). |
| `/sweepermaid tp <x> <z>` | `PERMISSION_LEVEL_TP` (default 2) | Teleport to the top of chunk center `(x, z)`. Used by the chunk-overload message's clickable text. |
| `/sweepermaid config list` | 2 (op) | List all config keys editable via command. |
| `/sweepermaid config get <key>` | 2 (op) | Show the current value of `key`. Tab-completion on `key`. |
| `/sweepermaid config set <key> <value>` | 2 (op) | Hot-update a non-list `key` and persist to `config/sweeper_maid-common.toml`. Tab-completion on `key` (int + string keys only). |
| `/sweepermaid config add <key> <id>` | 2 (op) | Append `id` to a list-typed `key` (validated as a `ResourceLocation`). Tab-completion on `key`. |
| `/sweepermaid config remove <key> <id>` | 2 (op) | Remove `id` from a list-typed `key`. Tab-completion on `key` and on `id` (suggests existing elements). |

### Config keys editable via command

- **Integer keys** (via `set`): `ITEM_SWEEP_INTERVAL`, `DUSTBIN_COUNT`, `PERMISSION_LEVEL_DUSTBIN`, `PERMISSION_LEVEL_CLEAN`, `PERMISSION_LEVEL_CLEAR_DUSTBIN`, `CHUNK_OVERLOAD_CHECK_INTERVAL`, `CHUNK_OVERLOAD_ENTITY_THRESHOLD`, `PERMISSION_LEVEL_TP`.
- **String key** (via `set`): `DUSTBIN_NAME`.
- **List keys** (via `add` / `remove`): `ITEM_WHITELIST`, `ITEM_BLACKLIST`, `ENTITY_WHITELIST`.

Message templates (`MESSAGE_*`, `CHAT_MESSAGE_AFTER_SWEEP`, `CHUNK_OVERLOAD_MESSAGE`, etc.) are **file-only** — edit `config/sweeper_maid-common.toml` directly and Forge will hot-reload them. Interval configs (`ITEM_SWEEP_INTERVAL`, `CHUNK_OVERLOAD_CHECK_INTERVAL`) hot-reload with a "min(newInterval, currentRemaining)" clamp so a smaller new value bites immediately.

### Config overview

| Key | Type | Default | Meaning |
|---|---|---|---|
| `ITEM_SWEEP_INTERVAL` | int | `600` | Seconds between scheduled sweeps. 0 disables the scheduled sweep. |
| `ITEM_WHITELIST` | list | `["minecraft:nether_star","minecraft:heavy_core"]` | Items never cleaned. |
| `ITEM_BLACKLIST` | list | `["minecraft:cobblestone","minecraft:sand"]` | Items cleaned but NOT stored in dustbin. |
| `ENTITY_WHITELIST` | list | `["minecraft:villager","minecraft:allay"]` | Entity types (by `EntityType` id) never cleaned. Applies to all non-item entities; supplements the named/player/armor-stand carve-outs. Use it to whitelist entities that turn out to be wrongly swept. |
| `DUSTBIN_NAME` | string | `"Dustbin "` | Prefix for dustbin container titles. |
| `DUSTBIN_COUNT` | int | `8` | Number of dustbins (1..64). Adjusted on next server tick. |
| `PERMISSION_LEVEL_DUSTBIN` | int | `0` | Op level required to open dustbin. |
| `PERMISSION_LEVEL_CLEAN` | int | `2` | Op level required to `/sweepermaid clean`. |
| `PERMISSION_LEVEL_CLEAR_DUSTBIN` | int | `2` | Op level required to `/sweepermaid clear-dustbin [index]`. |
| `CHUNK_OVERLOAD_CHECK_INTERVAL` | int | `30` | Seconds between independent chunk-overload scans. 0 disables. |
| `CHUNK_OVERLOAD_ENTITY_THRESHOLD` | int | `200` | Dropped-item entities in one chunk that triggers an independent cleanup of that chunk. |
| `CHUNK_OVERLOAD_MESSAGE` | string | (text) | Chat message after an independent chunk-overload cleanup. `$1=x $2=z $3=count`. The `$1` and `$2` fragments are made clickable (run `/sweepermaid tp`). File-only. |
| `PERMISSION_LEVEL_TP` | int | `2` | Op level required to use `/sweepermaid tp` (and thus the clickable teleport). |
| `MESSAGE_BEFORE_SWEEP_15_30_60` | string | (text) | ActionBar text at 60/30/15s before a scheduled sweep. `$1=seconds`. File-only. |
| `MESSAGE_BEFORE_SWEEP_1_10` | string | (text) | ActionBar text at 1-10s before a scheduled sweep. `$1=seconds`. File-only. |
| `MESSAGE_AFTER_SWEEP` | string | (text) | ActionBar text after a scheduled sweep. `$1=items $2=entities $3=blacklist`. File-only. |
| `MESSAGE_WRONG_DUSTBIN` | string | (text) | Message for an out-of-range dustbin index. File-only. |
| `CHAT_MESSAGE_AFTER_SWEEP` | string | (text) | Chat message after a scheduled sweep, to which dustbin links are appended. File-only. |

### Building

This repo builds via GitHub Actions — no local dev environment required.

```bash
./gradlew build
```

The built jar will be in `build/libs/`.

---

<a name="中文"></a>
## 中文

一个 Minecraft Forge 1.20.1 模组，通过定期清扫掉落物、清理未命名的生物实体和检测区块过载来优化服务器性能。

本项目 Fork 自 [Viola-Siemens/Sweeper-Maid](https://github.com/Viola-Siemens/Sweeper-Maid)，增强功能如下：

- **独立的区块过载清理**：与定时清扫解耦，按独立周期运行。当某个区块的掉落物实体过多时，立即清理该单区块。
- **可点击传送**：区块过载的聊天消息中坐标可点击，点击后执行 `/sweepermaid tp <x> <z>` 传送过去。
- **FIFO 垃圾箱存储**：新清扫的物品进入低 index 的垃圾箱；当所有垃圾箱都满时，把最高 index（最旧）的物品彻底删除腾出空间。
- **未命名生物实体清理**：每次定时或手动完整清扫时，所有没有自定义名称的生物实体（动物、怪物、水中生物、环境生物）都会被清除；玩家、盔甲架、已命名实体保留。矿车、船、画、物品展示框等非生物实体不受影响。
- **实体白名单**：`ENTITY_WHITELIST` 可指定不会被清理的实体类型（按 `EntityType` id，如 `minecraft:villager`）。对除掉落物以外的所有实体生效，在命名/玩家/盔甲架豁免之外再加一层保护；便于在发现有实体被误清时进行补救。
- **游戏内配置命令 + 热加载**：除消息模板外，大部分配置项可在运行时通过 `/sweepermaid config` 读写并自动持久化。列表类型（`ITEM_WHITELIST`、`ITEM_BLACKLIST`、`ENTITY_WHITELIST`）支持逐条 `add`/`remove`，并配备 key 参数 Tab 补全和已有元素补全。

### 命令

| 命令 | 权限 | 说明 |
|---|---|---|
| `/sweepermaid dustbin [index]` | `PERMISSION_LEVEL_DUSTBIN`（默认 0） | 打开索引为 `index` 的垃圾箱（0..DUSTBIN_COUNT-1）。 |
| `/sweepermaid clean` | `PERMISSION_LEVEL_CLEAN`（默认 2） | 立即触发一次完整清扫（重置倒计时）。 |
| `/sweepermaid clear-dustbin [index]` | `PERMISSION_LEVEL_CLEAR_DUSTBIN`（默认 2） | 手动清空索引为 `index` 的垃圾箱（0..DUSTBIN_COUNT-1）；不传 `index` 则清空**全部**垃圾箱。物品会被丢弃，不会回放到世界。 |
| `/sweepermaid tp <x> <z>` | `PERMISSION_LEVEL_TP`（默认 2） | 传送到区块中心 `(x, z)` 的顶部。区块过载消息中的可点击文字会用这条命令。 |
| `/sweepermaid config list` | 2（op） | 列出所有可通过命令修改的配置键。 |
| `/sweepermaid config get <key>` | 2（op） | 查询 `key` 的当前值。`key` 支持 Tab 补全。 |
| `/sweepermaid config set <key> <value>` | 2（op） | 热修改非列表型 `key` 并持久化到 `config/sweeper_maid-common.toml`。`key` 仅补全整型和字符串键。 |
| `/sweepermaid config add <key> <id>` | 2（op） | 向列表型 `key` 添加一个 `id`（按 `ResourceLocation` 校验）。`key` 仅补全列表键。 |
| `/sweepermaid config remove <key> <id>` | 2（op） | 从列表型 `key` 移除一个 `id`。`key` 与 `id` 都有补全（`id` 会提示已有元素）。 |

### 可通过命令修改的配置键

- **整型键**（通过 `set`）：`ITEM_SWEEP_INTERVAL`、`DUSTBIN_COUNT`、`PERMISSION_LEVEL_DUSTBIN`、`PERMISSION_LEVEL_CLEAN`、`PERMISSION_LEVEL_CLEAR_DUSTBIN`、`CHUNK_OVERLOAD_CHECK_INTERVAL`、`CHUNK_OVERLOAD_ENTITY_THRESHOLD`、`PERMISSION_LEVEL_TP`。
- **字符串键**（通过 `set`）：`DUSTBIN_NAME`。
- **列表键**（通过 `add` / `remove`）：`ITEM_WHITELIST`、`ITEM_BLACKLIST`、`ENTITY_WHITELIST`。

消息模板（`MESSAGE_*`、`CHAT_MESSAGE_AFTER_SWEEP`、`CHUNK_OVERLOAD_MESSAGE` 等）**仅能通过文件修改**——直接编辑 `config/sweeper_maid-common.toml`，Forge 会自动热加载。间隔型配置（`ITEM_SWEEP_INTERVAL`、`CHUNK_OVERLOAD_CHECK_INTERVAL`）热加载时按"取 min(新间隔, 当前剩余)"策略缩短计时器，新值立即生效。

### 配置总览

| 键 | 类型 | 默认 | 含义 |
|---|---|---|---|
| `ITEM_SWEEP_INTERVAL` | int | `600` | 定时清扫间隔（秒）。0 = 禁用定时清扫。 |
| `ITEM_WHITELIST` | list | `["minecraft:nether_star","minecraft:heavy_core"]` | 永远不会被清除的物品。 |
| `ITEM_BLACKLIST` | list | `["minecraft:cobblestone","minecraft:sand"]` | 会被清除但不存入垃圾箱的物品。 |
| `ENTITY_WHITELIST` | list | `["minecraft:villager","minecraft:allay"]` | 不会被清理的实体类型（按 `EntityType` id）。对除掉落物外的所有实体生效；在命名/玩家/盔甲架豁免之上再加一层。用于补救被误清的实体。 |
| `DUSTBIN_NAME` | string | `"Dustbin "` | 垃圾箱容器标题前缀。 |
| `DUSTBIN_COUNT` | int | `8` | 垃圾箱数量（1..64），下个 tick 生效。 |
| `PERMISSION_LEVEL_DUSTBIN` | int | `0` | 打开垃圾箱所需权限等级。 |
| `PERMISSION_LEVEL_CLEAN` | int | `2` | 执行 `/sweepermaid clean` 所需权限等级。 |
| `PERMISSION_LEVEL_CLEAR_DUSTBIN` | int | `2` | 执行 `/sweepermaid clear-dustbin [index]` 所需权限等级。 |
| `CHUNK_OVERLOAD_CHECK_INTERVAL` | int | `30` | 独立区块过载检查间隔（秒）。0 = 禁用。 |
| `CHUNK_OVERLOAD_ENTITY_THRESHOLD` | int | `200` | 单区块掉落物实体阈值，超过则独立清理该区块。 |
| `CHUNK_OVERLOAD_MESSAGE` | string | (文本) | 区块过载独立清理后的聊天消息。`$1=x $2=z $3=count`。模板中的 `$1` / `$2` 坐标段会被设为可点击（执行 `/sweepermaid tp`）。仅文件改。 |
| `PERMISSION_LEVEL_TP` | int | `2` | 使用 `/sweepermaid tp`（即点击传送）所需权限等级。 |
| `MESSAGE_BEFORE_SWEEP_15_30_60` | string | (文本) | 定时清扫前 60/30/15 秒的 ActionBar 文本。`$1=seconds`。仅文件改。 |
| `MESSAGE_BEFORE_SWEEP_1_10` | string | (文本) | 定时清扫前 1-10 秒的 ActionBar 文本。`$1=seconds`。仅文件改。 |
| `MESSAGE_AFTER_SWEEP` | string | (文本) | 定时清扫后的 ActionBar 文本。`$1=items $2=entities $3=blacklist`。仅文件改。 |
| `MESSAGE_WRONG_DUSTBIN` | string | (文本) | 垃圾箱索引越界时的提示。仅文件改。 |
| `CHAT_MESSAGE_AFTER_SWEEP` | string | (文本) | 定时清扫后的聊天消息（后追加拉级箱链接）。仅文件改。 |

### 构建

本仓库通过 GitHub Actions 自动构建，无需本地配置 Forge 开发环境。

```bash
./gradlew build
```

构建产物在 `build/libs/`。
