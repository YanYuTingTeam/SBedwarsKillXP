# SBedwarsKillXP

击杀掠夺经验提示插件 —— 为 **ScreamingBedwars** 重写的 KillXp。

- 作者：**NanChi765**（原作者：暗淡 / LinMoyu）
- 描述：Kill XP Addon for ScreamingBedwars - Visit mc.mcyyt.cn for more info
- 适配：ScreamingBedwars + SBedwarsAddon + SBedwarsXP

## 功能

- 击杀敌人时，按 `steal-percent` 从对方身上掠夺经验并转给击杀者（经验数据来自 SBedwarsXP）
- 单次掠夺量 ≥ `golbal` 时全服播报击杀信息（变量 `{bwprefix} {killer} {victim} {xp}`）
- 可给击杀者发送 Title 提示（`{xp}`），`/kp` 可让玩家自行开关
- 掠夺时播放音效（1.12 用 `ENTITY_EXPERIENCE_ORB_PICKUP`，1.8 用 `ORB_PICKUP`）
- 玩家加入游戏时优先开启提示，开局 2 秒后全队提示“掠夺经验提示已自动开启”

## 配置（plugins/SBedwarsKillXP/config.yml）

| 键 | 默认值 | 说明 |
| --- | --- | --- |
| `golbal` | `2000` | 全服播报门槛，掠夺经验 ≥ 该值才播报；`0` = 每次都播报（保留原作者的拼写，别改成 global） |
| `steal-percent` | `100` | 掠夺比例（0-100），100 = 全部掠夺 |
| `message` | 见默认 | 播报内容，可用 `{bwprefix} {killer} {victim} {xp}`，留空则不发 |
| `title-enabled` | `true` | 是否发 Title |
| `title` / `subtitle` | | Title 文本，可用 `{xp}` |
| `sound` | `ENTITY_EXPERIENCE_ORB_PICKUP` | 音效名，找不到会自动忽略 |

## 指令

| 指令 | 别名 | 权限 | 说明 |
| --- | --- | --- | --- |
| `/killxpreload` | `/kxpreload` `/sbedwarskillxp` | `sbedwarskillxp.reload` 或 OP | 重新加载配置 |
| `/kp` | `/killxp` | 玩家 | 开关自己的击杀 Title 提示 |

## 依赖

- 必需：**ScreamingBedwars**（插件名 `BedWars`）、**SBedwarsAddon**（提供 BedwarsRel 兼容事件）
- 必需：**SBedwarsXP**（经验数据来源，没有它则只保留提示、不掠夺经验）

## 构建

```bash
# 需要 JDK 8/11/17，lib/ 下放好依赖 jar（离线构建）
gradle build --offline --no-daemon
# 产物：build/libs/SBedwarsKillXP-1.0.jar
```

`lib/` 依赖：`BedWars-API-0.2.42.2.jar`、`spigot-api-1.12.2.jar`、`SBedwarsAddon-1.0.jar`、`SBedwarsXP-1.0.jar`

## 安装

1. 把 `SBedwarsKillXP-1.0.jar` 丢进服务端 `plugins/`
2. 确保 `SBedwarsAddon`、`SBedwarsXP`、`BedWars` 已安装
3. 启动后修改 `plugins/SBedwarsKillXP/config.yml`，`/killxpreload` 重载
