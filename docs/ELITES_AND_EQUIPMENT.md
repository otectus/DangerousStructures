# Elites and equipment

Mobs spawned by Dangerous Structures — as well as natural monsters that spawn inside dangerous structures — can be outfitted with randomized armor, sun-burn protection, and opt-in Elite status with 11 named affixes.

Entities listed in `#dangerousstructures:never_enhance`, `#forge:bosses`, or `#c:bosses` (by default Slimes, Magma Cubes, Ghasts, Blazes, Phantoms, Shulkers, Vexes, Silverfish, Endermites, Guardians, Elder Guardians, Ender Dragon, Wither, Warden, and tagged bosses) skip **all** armor, fire behavior, and elite enhancements (`BossGuard.mayEnhance`).

## Armor system

Enabled by default (`armor.armorEnabled = true`). Whenever a qualifying mob spawns:

![Skeleton archers and armored warriors defending a desert temple treasure room](/screenshots/docs/dangerous-structures/desert-pyramid-interior-threats.webp "Interior pyramid defenders coordinate melee and ranged attacks around treasure chambers.")

1. **Overall roll (`armorChance`):** Default `1.0` (100% of eligible mobs roll for armor).
2. **Piece count (`armorPiecesMin` to `armorPiecesMax`):** Default `4` to `4` pieces. When fewer than 4 pieces are rolled, armor slots (`HEAD`, `CHEST`, `LEGS`, `FEET`) are shuffled randomly so partial armor spreads across slots rather than always favoring helmets.
3. **Preserve existing gear (`armorOverwriteExisting`):** Default `false`. Only empty armor slots receive Dangerous Structures gear, preserving vanilla Hard-difficulty enchanted armor and equipment added by other mods. When fewer than `4` pieces are rolled, occupied slots among the randomly chosen slots are simply skipped rather than rerolled. Set to `true` to replace existing armor.
4. **Independent per-slot tier roll:** Each equipped slot independently rolls a material from enabled tiers (`allowLeather`, `allowChainmail`, `allowIron`, `allowGold`, `allowDiamond` default `true`; `allowNetherite` defaults `false`) weighted by `armor.tierWeights.*` (all `1` by default, so enabled tiers are equally likely; any tier with weight `0` is skipped).
5. **Drop chance (`armorDropChance`):** Default `0.085` (8.5%, matching vanilla). Set `0.0` to prevent mobs from dropping generated armor.

## Sunlight and fire handling

Controlled by `periodicSpawning.fireMode` (default `SUNLIGHT_ONLY`):

| Mode | Behavior |
|---|---|
| `NONE` | No fire protection; undead mobs burn in sunlight normally. Recommended if **Mob Sunscreen** is installed. |
| `SUNLIGHT_ONLY` *(default)* | Clears fire ticks on mod-spawned (`ds_periodic`) mobs when it is daytime and their eye position sees the sky, **unless** they are in lava or standing in `fire`, `soul_fire`, `lava`, `magma_block`, `campfire`, or `soul_campfire`. Lava traps, fire blocks, and indoor/night/Nether Fire Aspect work normally. *(Note: a mob standing in open daylight cannot distinguish Fire Aspect ticks from sun-burn ticks.)* |
| `FULL_FIRE_RESISTANCE` | Grants permanent `MobEffects.FIRE_RESISTANCE` (ambient, hidden particles/icon) at spawn time to enhanced mobs on both periodic and vanilla-intercepted paths. |

## Elite mobs *(opt-in)*

Elite spawns are **disabled by default** (`eliteSpawns.enabled = false`).

When enabled (and not standing down for Apotheosis under `compatMode = AUTO`), every eligible spawn rolls against `eliteSpawns.spawnChance` (default `0.02`, or a [structure profile's](PACK_AUTHORS.md#structure-profiles) `elite_chance` on **both** periodic/initial spawns and vanilla-intercepted natural spawns via `SpawnEventHandler#onFinalizeSpawn`). Mobs that already have a custom name (`mob.hasCustomName()`) are skipped so elites never overwrite boss or named-mob titles from other mods.

### Elite bonuses

- **Health (`healthMultiplier`, default `2.0`):** Applied as a permanent `MULTIPLY_BASE` `AttributeModifier` (`DS Elite Health`, UUID `2f5b8c74-9a10-4f3e-b6d1-7c0e5a9b1f01`) so it composes cleanly with Apotheosis, ApothicAttributes, Scaling Health, and similar mods instead of overwriting base health. The mob is immediately healed to its new max health.
- **Damage (`damageMultiplier`, default `1.5`):** Multiplies outgoing damage in `LivingHurtEvent` rather than altering the `ATTACK_DAMAGE` attribute — so ranged mobs (Skeletons) and explosive mobs (Creepers) deal boosted damage too.
- **Glowing (`glowingEffect`, default `true`):** Sets the Glowing outline (`mob.setGlowingTag(true)`) visible through walls.
- **Name tag (`nameMode`, default `PREFIX`):** Plain-text literal custom name (never a translation key, so vanilla clients render it cleanly) with `setCustomNameVisible(nameVisible)` (default `true`):
  - `NONE`: No custom name
  - `PREFIX`: `<namePrefix> <Mob>`, e.g., `Elite Zombie`
  - `AFFIX`: `<Affixes...> <Mob>`, e.g., `Blazing Swift Zombie`
  - `AFFIX_AND_PREFIX`: `<namePrefix> <Affixes...> <Mob>`, e.g., `Elite Blazing Zombie`
  *(If `nameMode` resolves to an empty prefix/affix combination — such as `AFFIX` with `affixesEnabled = false` or `PREFIX` with an empty `namePrefix` — no custom name is applied.)*
- **Bonus XP (`bonusXP`, default `20`):** Added to `LivingExperienceDropEvent` (which vanilla fires for player-killed mobs) so bonus XP drops as normal XP orbs (compatible with XP-merging mods such as Clumps).
- **Bonus loot (`lootTable`, default `dangerousstructures:gameplay/elite_bonus`):** Rolled when a `ServerPlayer` kills an elite mob (when the `doMobLoot` gamerule is `true`), using `LootContextParamSets.CHEST` with the killer's Luck (`killer.getLuck()`). Leave `lootTable` blank (`""`) to disable bonus drops. *(A legacy `1.2.0` config containing `dangerousstructures:entities/elite_bonus` automatically redirects to `dangerousstructures:gameplay/elite_bonus`.)*

### Default elite bonus loot table

Each player-killed elite rolls `1` entry from `dangerousstructures:gameplay/elite_bonus` (total weight `120`):

| Drop | Count | Weight | Base chance |
|---|---|---|---|
| Iron Ingot | `1–3` | `30` | `25.0%` |
| Gold Ingot | `1–3` | `20` | `16.7%` |
| Emerald | `1–2` | `20` | `16.7%` |
| Bottle o' Enchanting | `1–3` | `12` | `10.0%` |
| Diamond | `1` | `8` | `6.7%` |
| Golden Apple | `1` | `5` | `4.2%` |
| *(Nothing / empty)* | `—` | `25` | `20.8%` |

## Elite affixes *(opt-in)*

Enable affixes by setting both `eliteSpawns.enabled = true` and `eliteSpawns.affixesEnabled = true`. Each elite rolls between `affixCountMin` (`1`) and `affixCountMax` (`2`) distinct affixes using weighted selection without replacement (`EliteAffix.select`). Individual affixes can be excluded by ID via `eliteSpawns.affixBlacklist`, and all 11 affixes are listed in-game with `/ds affixes`.

Attribute modifiers use stable UUIDs and skip attributes an entity lacks (for example, `BRUTAL` skips Skeletons that lack `ATTACK_DAMAGE`). Affix membership is stored as entity scoreboard tags (`ds_affix_<path>`), so effects persist across world reloads. *(If `affixesEnabled` is later turned off in config, already-spawned elites keep their spawn-time attributes and permanent potion effects, while on-hit `Blazing`/`Venomous`/`Withering` and on-death `Volatile` triggers stop firing.)*

| Affix ID | Display name | Weight | Effect |
|---|---|---|---|
| `dangerousstructures:vigorous` | **Vigorous** | `10` | `+50%` base Max Health (`MULTIPLY_BASE +0.5`) and heals to full |
| `dangerousstructures:brutal` | **Brutal** | `10` | `+50%` base Attack Damage (`MULTIPLY_BASE +0.5`, melee attribute mobs) |
| `dangerousstructures:swift` | **Swift** | `10` | `+25%` base Movement Speed (`MULTIPLY_BASE +0.25`) |
| `dangerousstructures:armored` | **Armored** | `10` | `+8` Armor and `+4` Armor Toughness (`ADDITION`) |
| `dangerousstructures:unyielding` | **Unyielding** | `8` | `+0.6` Knockback Resistance (`ADDITION`) |
| `dangerousstructures:regenerating` | **Regenerating** | `6` | Permanent Regeneration I (`amplifier 0`) |
| `dangerousstructures:resilient` | **Resilient** | `6` | Permanent Resistance I (`amplifier 0`) |
| `dangerousstructures:blazing` | **Blazing** | `5` | Permanent Fire Resistance + sets hit targets on fire for `5` seconds |
| `dangerousstructures:venomous` | **Venomous** | `5` | Inflicts Poison I for `5` seconds (`100` ticks) on hit |
| `dangerousstructures:withering` | **Withering** | `4` | Inflicts Wither I for `4` seconds (`80` ticks) on hit |
| `dangerousstructures:volatile` | **Volatile** | `3` | Explodes on death (radius/power `2.5`, entity-only — never breaks structure blocks) |
