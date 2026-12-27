# Changelog

## 1.0.7

- Maids can cast Enuma Elish with God Wand 1.11.0 or newer. It counts as an ultimate and can be blocked in **Task Config**.
- If the wand is set to a spell only players can cast, the maid uses Block Dominion or Stone Cannon instead of standing still.

## 1.0.6

- Fixed maids not casting Event Horizon when Purple was turned off in **Task Config**. Event Horizon now works on its own toggle.
- If Event Horizon is the only skill left on, the maid also uses it against ordinary enemies in Escalate mode.

## 1.0.5

- Maids can open Crimson Shrine and use Rend, Cleave, and World Slash.
- Maids with Purple can open Event Horizon and fire Hollow Purple at trapped enemies from outside the room.
- Both domains share the maid ultimate limit. Task Config lets you block Crimson Shrine and Event Horizon separately.
- The two new domains require God Wand 1.10.0 with Addon API 5 or newer. Existing maid skills remain available on compatible older versions.

## 1.0.4

- With God Wand 1.9.0 and API 3, maids can open Ice Domain and use Frost Lance, Frost Aura, and World Slash.
- The dome takes an ultimate slot until it fades. The three follow-up moves can be used while the dome is up or when maid ultimates are off.
- The **Ice Domain** entry in **Task Config** blocks all four moves. The existing terrain damage toggle applies to them too.

## 1.0.3

- Maids rise into the air during Sword Rain and land safely when the spell ends or is interrupted. Low ceilings limit how high they can rise.
- The **Addons** tab in God Wand Settings now has a shortcut to **Task Config** for your nearest God Wand maid when the tab is available.

## 1.0.2

- Maids share a server-wide limit of one active ultimate by default. While the slot is busy, maids in Escalate or Chaos can use a lighter spell if one is available.
- Server owners can raise the limit or turn maid ultimates off. Players can still cast with their own wands.

## 1.0.1

- Fuga aims at the enemy your maid started charging for, using its current position when she fires. If the enemy dies, leaves range, or gets out of sight, she cancels the shot.
- Maids use their usual idle and combat voice lines while on the **God Wand** task.
- Removed Singularity from the spells maids can use.

## 1.0.0

First release for **Forge 1.20.1** and **NeoForge 1.21.1**.

- Added the **God Wand** task. A maid holding the wand will fight nearby enemies and prioritize mobs that just hit you.
- Three casting modes. **Escalate** picks spells based on the threat, **Chaos** picks a random allowed spell, and **Follow wand** uses the spell selected on the wand.
- Maids can cast ten spells, including I Am Atomic, Fuga, Sword Rain, and Hollow Purple. Purple can also fire as Hollow Nuke.
- Maids pause following you and get protection from ordinary damage while channeling a spell.
- **Task Config** lets the world host or a server operator change the mode, block spells, and toggle terrain damage in game. Terrain damage starts off.
- Added optional **PvP retaliation**. When enabled, a maid can defend her owner against a recent player attacker on a server with PvP enabled. This starts off.
- Maid spells respect the server's PvP setting and spare teammates, even when the maid is aiming at a mob.
- Friendly fire protection covers the maid's owner, their other maids and pets, and villagers by default.
- Added chat bubbles for signature spells, with English, Vietnamese, and Simplified Chinese translations.
