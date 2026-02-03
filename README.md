# TierSMP

**Tier-based PvP SMP** for **Paper 1.20+**. Players have Tiers 1–10; PvP kills scale by tier (killer gains more for killing higher tiers; victim loses 2 or 3). Tiers grant buffs and persist in SQLite across restarts.

---

## Documentation (start here)

| Section | What you’ll find |
|--------|-------------------|
| [What it does](#what-it-does) | How the tier system and PvP work |
| [Quick start](#quick-start) | Install, build, and run |
| [Commands](#commands) | `/tier` and `/tieradmin` |
| [TAB + PlaceholderAPI](#showing-tier-with-tab-plugin) | Show tier in tab list and nametags (colored) |
| [Placeholders](#placeholders) | `%tiersmp_tier%`, `%tiersmp_tier_color%`, etc. |
| [Config](#config) | config.yml options |
| [Buff table](#buff-table) | Tier 1–10 buffs (hearts, mining, XP, damage) |
| [PvP tier mechanics](#pvp-tier-mechanics) | Killer gain formula, victim loss (2 vs 3) |

---

## PvP tier mechanics

| Rule | Description |
|------|--------------|
| **24h cooldown (persistent)** | Only **one** kill per (killer, victim) pair per 24h gives tier to the killer. Stored in SQLite — survives server restart. Revenge works once (each side gets one tier-gaining kill per 24h); further kills = no tier for killer. |
| **Killer gain** | Drain formula: `scaled = (victim_tier − killer_tier + 1) / 2`, then `gain = max(1, scaled − 1)` (min +1, cap 10). **Exception:** if killer is **5+ tiers above** victim, gain = **0** (no reward for stomping). |
| **Victim loss** | Tiers **1–7**: lose **3**. Tiers **8–10**: lose **4**. Floor 1. |
| **No fight-back** | Killer gains on any kill; victim does not need to have damaged the killer. |

---

## What it does

- **Tiers 1–10** – Every player has a tier. PvP kill: **killer gain** (drain formula, min +1, cap 10); **victim loses 3 or 4 tiers** (tiers 8–10 lose 4, others lose 3), floor 1.
- **24h cooldown** – Only the **first** kill of a given victim by a given killer in 24h gives tier. Stored in DB; persists across restarts. Revenge works once; killing the same player 20x = tier only on the first.
- **Killer gain** – Drain: `scaled − 1`, minimum **+1** (so kills always reward). If killer is **5+ tiers above** victim, gain = **0**. Cap 10.
- **Victim loss** – Tiers **1–7** lose **3**. Tiers **8–10** lose **4** (min 1).
- **Rules** – Only the final blow counts. No fight-back required. Cooldown is per (killer, victim) and persists.
- **Buffs** – Mining speed, XP, mob drops, damage, potion duration, and extra hearts scale by tier (see [Buff table](#buff-table)).
- **Display** – Tab list and nametags can show `[Tier X]` (with [TAB + PlaceholderAPI](#showing-tier-with-tab-plugin)). Death message shows actual tier loss.
- **Data** – Stored in SQLite (`plugins/TierSMP/tiers.db`). Survives reloads and restarts.

---

## Quick start

1. **Build** – Run `build.bat` (Windows) or `mvn clean package`. JAR: `target/TierSMP-1.0.0.jar`.
2. **Install** – Copy the JAR to your server `plugins/` folder.
3. **Optional** – To show tier in **TAB** tab list / nametags: install [PlaceholderAPI](https://www.spigotmc.org/resources/placeholderapi.6245/) and add placeholders in TAB’s `groups.yml` (see [TAB + PlaceholderAPI](#showing-tier-with-tab-plugin)).

**Requirements:** Paper 1.20+, Java 17+.

---

## Commands

| Command | Description |
|--------|-------------|
| `/tier` | Your current tier and buffs |
| `/tier top` | Top tier players |
| `/tier info` | How tiers and stealing work |
| `/tier help` | Full guide |
| `/tieradmin latestkills` | Last 20 PvP kills |
| `/tieradmin player <name>` | Tier and recent kills for a player |
| `/tieradmin set <player> <tier>` | Set a player’s tier (1–10) |
| `/tieradmin reset <player>` | Reset a player to tier 1 |
| `/tieradmin log <player>` | Full tier change history |
| `/tieradmin reload` | Warn: reset all to tier 1 |
| `/tieradmin reload confirm` | **Reset all players to tier 1** (saved, persists on restart) |

**Permissions:** `tiersmp.use` (default: true), `tiersmp.admin` (default: op).

---

## Showing tier with TAB plugin

If you use **[TAB](https://github.com/NEZNAMY/TAB)** (e.g. v5.4.0 / 5.5.0), it controls the tab list and blocks other plugins from setting names. Use **PlaceholderAPI** so TAB shows tier.

1. Install **[PlaceholderAPI](https://www.spigotmc.org/resources/placeholderapi.6245/)**. TierSMP registers its placeholders when PlaceholderAPI is present.
2. In TAB’s **groups.yml** (e.g. under `_DEFAULT_` or your group), set **tabprefix** / **tagprefix** (and **tabsuffix** / **tagsuffix** if you want).

**Colored tier (recommended):**

```yaml
_DEFAULT_:
  tabprefix: "%luckperms-prefix% %tiersmp_tier_color%[Tier %tiersmp_tier%] &r"
  tagprefix: "%luckperms-prefix% %tiersmp_tier_color%[Tier %tiersmp_tier%] &r"
```

**Gray tier:**

```yaml
_DEFAULT_:
  tabprefix: "%luckperms-prefix% &7[Tier %tiersmp_tier%] &r"
  tagprefix: "%luckperms-prefix% &7[Tier %tiersmp_tier%] &r"
```

You can set these per group or per user in **users.yml**. See [TAB – Tablist name formatting](https://github.com/NEZNAMY/TAB/wiki/Feature-guide:-Tablist-name-formatting) and [Nametags](https://github.com/NEZNAMY/TAB/wiki/Feature-guide:-Nametags).

---

## Placeholders

| Placeholder | Description |
|-------------|-------------|
| `%tiersmp_tier%` | Tier number (1–10) |
| `%tiersmp_tier_color%` | Color code for that tier (e.g. `&a` for 1, `&e` for 5, `&c` for 9) |
| `%tiersmp_tier_colored%` | Colored tier number (e.g. `&e5` for tier 5 in yellow) |
| `%tiersmp_tier_PlayerName%` | Tier of another player by name |

**Tier colors (1–10):** green → dark green → aqua → dark aqua → yellow → gold/orange → red → dark red.

---

## Buff table

| Tier | Mining / XP / Drops | Potion duration | Extra hearts |
|------|---------------------|-----------------|--------------|
| 1 | — | — | 0 |
| 2 | +5% | +20% | 2 |
| 3 | +5% | +20% | 3 |
| 4–6 | +25% | +30% | 4–6 |
| 7–8 | +40% | +50% | 7–8 |
| 9–10 | +60% | +75% | 9–10 |

Damage bonus uses the same % as mining/XP/drops per tier.

---

## Config

`plugins/TierSMP/config.yml`:

| Option | Description |
|--------|-------------|
| `admin-logging` | Log tier changes and PvP to console (default: true) |
| `tab-list.show-tier` | Refresh tab names with `[Tier X]` (default: true). No effect if TAB is used; use placeholders in TAB instead. |
| `tab-list.refresh-ticks` | How often to refresh tab names, in ticks (default: 40) |

24h cooldown is fixed in code (not config). No fight-back required.

---

## Build

After every code change, build a fresh JAR:

- **Windows:** run `build.bat` in the project folder.
- **Terminal:** `mvn clean package`

Output: `target/TierSMP-1.0.0.jar`. Copy to your server’s `plugins/` folder.

---

## License

MIT.
