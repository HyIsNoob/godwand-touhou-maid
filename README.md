# God Wand: Touhou Little Maid Compat

Give your maid a God Wand and let her watch your back. She'll go after nearby enemies she can see and give priority to a mob that just hit you.

## Install

Pick the addon JAR for your Minecraft version and mod loader. Put it in your `mods` folder alongside God Wand 1.8.1 or newer and the matching Touhou Little Maid build. Ice Domain requires API 3 or later. Crimson Shrine and Event Horizon require a God Wand 1.10.0 build with API 5 or later. Enuma Elish requires God Wand 1.11.0 or later. For multiplayer, install all three mods on both the server and your game. [God Wand downloads](https://www.curseforge.com/minecraft/mc-mods/god-wand/files/all)

| Minecraft | Loader | Touhou Little Maid | Addon JAR |
| --- | --- | --- | --- |
| 1.20.1 | Forge 47.3.0 or newer | [1.5.3 or newer](https://modrinth.com/mod/touhou-little-maid/version/g1SKoGQJ) | `godwand-tlm-forge-1.20.1-1.0.7.jar` |
| 1.21.1 | NeoForge 21.1.72 or newer | [1.5.4 or newer](https://modrinth.com/mod/touhou-little-maid/version/OWz8ZVwo) | `godwand-tlm-neoforge-1.21.1-1.0.7.jar` |

## Get your maid casting

1. Tame a maid with cake, then right-click her with an empty hand to open her menu.
2. In **Switch Task**, choose **God Wand**. Put the wand in the maid's main hand.
3. Set her schedule to **All Day** if you want her ready to fight at any time.

She pauses following you and gets protection from ordinary damage while she channels a spell. Turn on Touhou Little Maid's **Home Mode** if you want her to stay near home between fights.

## Pick a casting mode

| Mode | What your maid does |
| --- | --- |
| **Escalate** (default) | She picks at random from a group of spells that fits the danger. A lone zombie might get Stone Cannon. A crowd or a tougher enemy can bring out bigger spells. A boss or a mob that just hit you can bring out an ultimate. |
| **Chaos** | She picks at random from every spell you've allowed. Even a lone zombie can get hit with I Am Atomic or Hollow Nuke. |
| **Follow wand** | She uses the spell selected on the wand you gave her. With Purple she can open Event Horizon and follow up with Hollow Purple. |

All three modes respect the skill blacklist and spell cooldowns.
In **Follow wand**, a spell that only players can cast, such as Spatial Path, makes her use Block Dominion or Stone Cannon instead. Singularity is unavailable to maids. If an older server config allows only Singularity, choose another spell in `enabledSkills`.

## Change settings in game

Open **Task Config** while your maid is on the **God Wand** task. The world host or a server operator can change the casting mode, switch terrain damage on or off, and block individual spells. Press **Save** to apply the changes to all God Wand maids in that world or server.

With a God Wand 1.8.4 build that includes the **Addons** tab, you can also open **God Wand Settings → Addons → Touhou Little Maid → Open Maid Task Config**. Stand within five blocks of a maid you own that is on the **God Wand** task. The shortcut opens Task Config for the nearest matching maid.

Terrain damage starts **off**. By default, the addon also protects you, your pets and other maids, and villagers from friendly fire. Use **Target rules** to change which enemies an individual maid goes after.

**PvP retaliation** is off by default. Turn it on in **Task Config** if you want maids to defend their owners against other players. Both the Minecraft server and God Wand must allow PvP. The attacker must have hurt the owner within the last five seconds, be within reach and in sight, and be on a different team. Maids keep their usual spell mode, blacklist, and cooldown.

Splash damage also respects both PvP settings and spares the maid's owner and teammates.

## Limit big spells

Maids share one active slot across the server for Supernova, I Am Atomic, Fuga, Silent Gate, Sword Rain, Hollow Nuke, Enuma Elish, Ice Domain, Crimson Shrine, and Event Horizon. The domains hold the slot until they end. Smaller moves can still be used while the slot is busy.

Set `maxConcurrentUltimates` in `godwand_tlm-server.toml` to change the limit. The default is `1`. Use `0` to disable maid ultimates or a higher number to let more maids cast at once. This limit applies to maid casts.

## Try Ice Domain

Select **Ice Domain** on the wand and give it to a maid in **Follow wand**. She opens the dome when the ultimate slot is available, then rotates between **Frost Aura** against close enemies, **World Slash** against groups or enemies at medium range, and **Frost Lance** against distant targets. The dome holds the slot until it fades. Its smaller moves use the normal spell cooldown and work even when maid ultimates are off.

In **Escalate**, ordinary enemies can get Frost Lance or Frost Aura. Tougher fights add World Slash, and bosses or enemies that just hurt you can bring out the dome. **Chaos** can pick any of the four moves. To block the whole group, block **Ice Domain** in **Task Config**.

## Try Crimson Shrine and Event Horizon

- In **Follow wand**, select **Crimson Shrine** on the maid's wand to open the shrine and cycle through **Rend**, **Cleave**, and **World Slash**. She can use the three attacks when the ultimate slot is busy, too.
- Select **Purple** on the wand to open **Event Horizon** when an ultimate slot is available. The maid follows up with Hollow Purple against trapped targets.
- In **Escalate**, bosses and enemies that just hit you can trigger the two domains. **Chaos** can also pick them during other fights. In **Task Config**, block **Crimson Shrine** to disable its four moves, or block **Event Horizon** to keep using Purple without opening its domain.

## Try Enuma Elish

Select **Enuma Elish** on the wand and give it to a maid in **Follow wand**. She charges Ea for about 18 seconds, then fires the beam. She stays in place the whole time, and moving her more than two blocks cancels the spell. Her cooldown starts when the spell ends.

In **Escalate**, bosses and enemies that just hit you can bring it out. **Chaos** can pick it in any fight. Ea breaks blocks only when terrain damage is on in **Task Config** and you are online in the same dimension.

## Try Hollow Nuke

1. Choose **Escalate** in **Task Config**, block every spell except **Purple**, including **Event Horizon**, then save.
2. With your maid ready to cast, put a Warden where she can see it. She'll pick Hollow Nuke for a boss. She can also use it against a mob that hit you in the last five seconds.

See what's new in the [1.0.7 changelog](CHANGELOG.md).

<details>
<summary>More server settings</summary>

`godwand_tlm-server.toml` also lets you adjust cooldowns, spell charge, the skill allow list, chat bubbles, and friendly fire protection. On Forge, look in the world's `serverconfig` folder. On NeoForge, look in the instance's `config` folder. A copy in the world's `serverconfig` folder takes priority on NeoForge.

</details>

<details>
<summary>Build from source</summary>

Install Java 17 and 21. Put `godwand-forge-1.20.1-1.11.2.jar` and `godwand-neoforge-1.11.2.jar` in `libs/`, or pass `-PgodWandDir=<directory containing both JARs>`. The build downloads Touhou Little Maid from Modrinth Maven.

```powershell
.\gradlew.bat test build --no-daemon --max-workers=1 --console=plain
```

Each loader's JAR is in its `build/libs` folder.

</details>

## CurseForge releases

Run `release.bat` with Python 3.11 or newer. The menu can build the JARs or collect existing builds into `../godwand-touhou-maid-release/<version>/` alongside the avatar, description, and changelog for that version.

Copy `.env.example` to `.env` in this repository and fill in the addon's `CURSEFORGE_PROJECT_ID` and your CurseForge Author API token. Use **Preview staged release files** to confirm the JARs, Minecraft versions, loaders, and dependencies before choosing an upload option. The script records returned file IDs in `curseforge-uploads.json` beside the staged JARs.

## License

This addon is licensed under the [MIT License](LICENSE).
