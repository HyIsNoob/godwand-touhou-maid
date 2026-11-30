# God Wand: Touhou Little Maid Compat

`godwand_tlm` adds the **God Wand** task to Touhou Little Maid. Select it on a tamed maid, give her a God Wand in her main hand, and set her schedule to work when you want her to fight. She targets nearby visible threats and gives priority to a valid mob that hurt her master in the last five seconds.

## Install

Install the matching addon JAR, God Wand 1.8.1 or later, and Touhou Little Maid on the server and client.

| Minecraft | Loader | Touhou Little Maid build used for compilation | Addon output |
| --- | --- | --- | --- |
| 1.20.1 | Forge 47.3.0+ | [1.5.3](https://modrinth.com/mod/touhou-little-maid/version/g1SKoGQJ) | `forge-1.20.1/build/libs/godwand-tlm-forge-1.20.1-1.1.0.jar` |
| 1.21.1 | NeoForge 21.1.72+ | [1.5.4](https://modrinth.com/mod/touhou-little-maid/version/OWz8ZVwo) | `neoforge-1.21.1/build/libs/godwand-tlm-neoforge-1.21.1-1.1.0.jar` |

## Server settings

With the **God Wand** task selected, open **Task Config** in the maid menu. The world host or a server operator can change mode, toggle terrain damage, and block or unblock individual skills. **Save** applies the three settings to all God Wand maids and writes them to the active server config. **Target rules** opens Touhou Little Maid's settings for the individual maid.

Edit `godwand_tlm-server.toml` on the host. Forge stores it under the world's `serverconfig/` directory. NeoForge loads server defaults from `config/` and supports overrides in the world's `serverconfig/` directory. [NeoForge configuration](https://docs.neoforged.net/docs/1.21.1/misc/config/)

| Setting | Default | Behavior |
| --- | --- | --- |
| `selectionMode` | `ESCALATE` | Uses stronger pools for three or more hostiles within eight blocks of the target or at least 60 max HP. Uses the ultimate pool for bosses with at least 150 max HP or recent attacks on the master. |
| `allowMaidTerrainDamage` | `false` | Requests terrain-safe casts from God Wand. Enabling it still respects God Wand's own terrain settings. |
| `normalSkillCooldownTicks` | `80` | Time until the maid can cast again after a successful normal spell. |
| `ultimateCooldownTicks` | `600` | Time until the maid can cast again after Atomic, Supernova, Sword Rain, Silent Gate, Fuga, or Purple Nuke. |
| `chargeLevel` | `2` | Charge tier from 1 to 4 for skills that use it. |
| `enabledSkills` | `[]` | Empty allows every supported skill enabled by God Wand. A nonempty list limits casting to the listed skills. |
| `disabledSkills` | `[]` | Listed skills are blocked even if they also appear in `enabledSkills`. |
| `enableChatBubbles` | `true` | Shows localized lines for signature spells. |
| `protectOwnerAndAllies` | `true` | Adds owner UUID and same-owner pet protection to God Wand's own damage rules. |
| `protectVillagers` | `true` | Includes villagers in the addon filter when protection is enabled. |
| `protectOtherTamedPets` | `false` | Includes pets and maids belonging to other players when protection is enabled. |

`WAND_MODE` follows the wand's selected skill. Spatial Path falls back to Block Dominion, then Stone Cannon. `CHAOS` rolls among all eligible entity-castable skills. Use uppercase names such as `SWORD_RAIN`, `PURPLE`, and `SUPERNOVA` in the skill lists.

To keep terrain-safe casting and block Atomic and Supernova, edit the existing keys in `godwand_tlm-server.toml` while the world or server is closed:

```toml
allowMaidTerrainDamage = false
enabledSkills = []
disabledSkills = ["ATOMIC", "SUPERNOVA"]
```

## Build and test

Install Java 17 and 21 toolchains. Place the two God Wand release JARs in `libs/` or pass `-PgodWandDir=<release directory>`. The Windows build also checks `D:/fileluu/Tools/GodWand/work/1.8.x/build/release` by default. Gradle downloads Touhou Little Maid from Modrinth Maven. Both mods remain separate runtime dependencies.

```powershell
.\gradlew.bat test build --no-daemon --max-workers=1 --console=plain
```

The shared unit tests exercise selection modes, threat thresholds, spell restrictions, cooldowns, the addon damage filter, menu buttons, and settings persistence and rollback. To smoke-test the menu, select **Follow wand**, hand the maid a wand with Stone Cannon selected, and save after blocking Stone Cannon. With a visible hostile nearby, unblock Stone Cannon and save again to let the maid cast. Reopen the world and check that the settings persisted. Test terrain damage in a disposable world where God Wand's terrain settings permit it.
