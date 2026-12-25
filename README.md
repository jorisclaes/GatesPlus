<p align="center">
  <img src="Assets/Logo/gatesplus_logo.png" alt="GatesPlus" width="160">
</p>

# GatesPlus

**English** | [Nederlands](README.nl.md)

Build gates out of (almost) any block. A gate **opens and closes smoothly with redstone**: put a lever, button or pressure plate on the trigger block and the gate slides open row by row. Gates can be indestructible and fireproof, you can share them with a group, and you pay for them with real blocks from your inventory.

<p align="center">
  <img src="Assets/Media/gate.gif" alt="A gate opening and closing with a lever" width="640">
</p>

---

## Contents

1. [Requirements](#requirements)
2. [Installation](#installation)
3. [Quick start](#quick-start)
4. [The selection axe and marker blocks](#the-selection-axe-and-marker-blocks)
5. [Commands](#commands)
6. [How a gate works](#how-a-gate-works)
7. [Paying blocks and getting them back](#paying-blocks-and-getting-them-back)
8. [Broken, incomplete and repairing](#broken-incomplete-and-repairing)
9. [Protection: indestructible and fireproof](#protection-indestructible-and-fireproof)
10. [Groups](#groups)
11. [Info window and dev mode](#info-window-and-dev-mode)
12. [Permissions](#permissions)
13. [Configuration](#configuration)
14. [Storage: SQLite or MySQL](#storage-sqlite-or-mysql)
15. [Languages and custom messages](#languages-and-custom-messages)
16. [Frequently asked questions](#frequently-asked-questions)

---

## Requirements

| | Version |
|---|---|
| Minecraft | **26.3** |
| Fabric Loader | 0.20.1 or newer |
| [Fabric API](https://modrinth.com/mod/fabric-api) | for 26.3 |
| Java | 25 |

> **The mod is required on the server and optional for players.** Players without the mod (a plain vanilla client) can join and do everything. With the mod you get some nice extras:
>
> | | With the client mod | Without the client mod |
> |---|---|---|
> | Selection | transparent boxes (gold/red/green/cyan) | corners as real marker blocks (yellow "1" / red "2"), green glass = edges and diamond = trigger, as fake blocks only you can see; blocks in the way stay visible with a **red glowing outline** |
> | Info window / dev panel | HUD window at the top right | scoreboard sidebar on the right |
> | Marker blocks | GatesPlus' own marker blocks with "1"/"2" on the texture, also in your inventory and hand (the server itself keeps using concrete) | yellow/red concrete with a floating "1"/"2" |
>
> If a server admin sets `session.custom-marker-blocks: true`, GatesPlus uses its own textured marker blocks; the mod is then **required for every player** (they cannot join without it). Such players never see the in-game tip, so share the download link in your MOTD or on Discord.
>
> **Download the mod:** [GatesPlus on CurseForge](https://www.curseforge.com/minecraft/mc-mods/gatesplus). Players without the mod get this link as a chat tip at their first `/gp create` or `/gp edit` after logging in (config `client-mod.tip`).

SQLite, MySQL, YAML and the LuckPerms integration are included in the jar; there is nothing extra to install.

## Installation

1. Install Fabric Loader for Minecraft 26.3.
2. Put `gatesplus-<version>.jar` and Fabric API in the server's `mods` folder. Players may put the same jar (with Fabric API) in their own `mods` folder for the extras, but they don't have to.
3. Start the server. The first start creates `config/gatesplus/` with:
   - `config.yml` – all settings (with explanations),
   - `config.dist.yml` – the default config of the installed version, for reference only,
   - `gatesplus.db` – the database (when using SQLite),
   - `lang/nl.yml` and `lang/en.yml` – all messages.

## Quick start

```
/gp create                    start a new gate, you get the selection axe
  left click                  corner 1 (top left)
  left click                  corner 2 (bottom right)
  left click                  on the trigger block: the block that controls the gate
/gp set block stone_bricks    choose the block (optional, dirt by default)
/gp confirm frontdoor         build the gate
```

Now put a lever on (or next to) the trigger block. Lever on = gate open, lever off = gate closed.

<p align="center">
  <img src="Assets/Media/selection.png" alt="Selecting a gate with the client mod" width="640">
</p>

**Which tool?** The server admin chooses with `session.selection-tool`:

| Value | What you get with `/gp create` / `/gp edit` | Choosing the trigger |
|---|---|---|
| `both` (default) | the selection axe; get marker blocks with `/gp get markerblock` | third left click with the axe, or right click with marker "3" |
| `axe` | only the selection axe (`/gp get markerblock` is disabled) | third left click with the axe |
| `markers` | the three marker blocks right away, no axe | right click the block with marker "3" (or look at it and type `/gp set trigger`) |

With markers only, placing a marker always sets its corner immediately, and breaking it removes that corner again (there is no axe to undo with).

## A gate of existing blocks

Build your wall first, then turn it into a gate:

1. `/gp create` and **left click a corner block of your wall**. If that is an [allowed block](#configuration), the click selects the block itself and the gate takes over its material.
2. Left click the block in the other corner, then the trigger block.
3. `/gp confirm <name>`. You pay nothing.

- **All the same.** All blocks in the selection must be the same block, without holes and with the same orientation (e.g. logs). Anything that doesn't match is marked red. Double slabs and waterlogged blocks can't be used.
- **Want a new gate in the air** against such a block? **Sneak + click** for the first corner puts the corner in the air in front of it. The second corner simply follows the first.
- **With marker blocks** it works too: right click the corner block with "1" or "2". The marker is not placed then.
- **Removing** leaves the blocks where they are, so you get nothing back. If the gate is open, the blocks return first. If the opening isn't clear, `/gp remove` refuses until you clear it. An admin can always remove the gate: blocks that can't return go to the admin's inventory or into chests.
- **Changing** works with `/gp edit`, except for the corners. `/gp set block` swaps the material: you pay the new blocks and get the old ones back. Those new blocks stay as well when the gate is removed.
- **Breakable.** By default these gates can't be indestructible (`existing-blocks.allow-indestructible`), so nobody can lock someone else's wall.

> **For server admins:** a player can only make a gate of blocks they may break themselves. GatesPlus checks spawn protection and claim mods that use the Fabric block break event; other claim mods are not recognised. Without a claim mod the server doesn't know who owns a block, so someone can also use another player's wall as a gate. An admin undoes that with `/gp remove`. `existing-blocks.enabled: false` turns the feature off.

## The selection axe and marker blocks

During `/gp create` or `/gp edit` you hold a glowing **wooden axe** (the selection axe).

| Action | What happens |
|---|---|
| **Left click** a block | Sets a corner on the **air block in front of** the face you click and places that corner's **marker block** there (yellow "1" or red "2"), just as if you had placed the marker yourself. First click = corner 1, second = corner 2, third = the **trigger block** (the clicked block itself). To correct corner 2, right click first. If there is water or grass there, only you see the marker. |
| **Left click** an allowed block (first corner) | Puts the corner **on that block itself**: a [gate of existing blocks](#a-gate-of-existing-blocks). **Sneak + left click** = the air block in front after all. |
| **Left click** a marker block | Sets the corner **on the marker block itself** (see below). |
| **Right click** | Removes the last point you set: first the trigger block, then corner 2, then corner 1. That corner's marker disappears too (a marker from your inventory comes back as an item). |
| **Left click** a block of the gate you are editing (`/gp edit`) | Sets the corner **on that gate block**; the marker temporarily takes its place (this is how you put back an undone corner of a closed gate). The gate block returns on confirm/cancel. |
| **Left click** once both corners are set | Picks (or moves) the trigger block; `/gp set trigger` is not needed. The same goes for `/gp edit`. |

You see your selection immediately: corner 1 **gold**, corner 2 **red**, the edge of the gate **green**, the trigger block **bright cyan** with a thick edge and a pulsing white outline (also through walls). As soon as both corners are set you also see a **cyan frame** (lines only) around the gate: the area the trigger block must be in (`max-trigger-distance`). Without the client mod that frame is **light blue glass** on the edges, only in air. The 1-block layer **just outside** that area turns **red**: the trigger block cannot be there (or any further away). Air in that layer becomes transparent red, real blocks get a red outline like blocks in the way (the nearest 512). Blocks that prevent building are marked **red** right away (without the client mod: a red glowing outline, also through walls); remove them and the marking disappears by itself.

### Marker blocks

To set a corner in mid-air, use marker blocks:

```
/gp get markerblock
```

You get three: a **yellow "1"** (top left, corner 1), a **red "2"** (bottom right, corner 2) and a **light blue "3"** (trigger). **Right click the trigger block with the "3"** once both corners are set; that marker is not placed and stays in your inventory, so you can choose again. By default they are yellow, red and light blue concrete blocks with a glint; once placed "1" and "2" get a floating number above them. (With `session.custom-marker-blocks: true` they are custom blocks with the number on the texture.) Place "1" and "2" where the corners should be: **placing one sets the corner immediately**, just like clicking it with the axe (which also works). Each block always sets its own corner, no matter in which order you place them. A server admin can turn this off with `session.marker-sets-corner: false`; you then still have to click the marker with the axe after placing it.

- There is never more than **one "1" and one "2"**: place a marker again and the old one disappears, and the corner moves along.
- **With `/gp edit`** the corners of the gate get real marker blocks right away, just like when creating one (in a closed gate they temporarily replace the gate block).
- **With `/gp edit` on a closed gate** there are gate blocks on the corners. Right click **a block of that gate** with a marker: the gate block temporarily becomes the marker. On `/gp confirm`, `/gp cancel` or when you break the marker, the gate block returns (you pay nothing and the gate does not become broken).
- You only get marker blocks **during a session** (`/gp create` or `/gp edit`).
- Markers inside the gate disappear by themselves when the gate is built.
- When the session ends, unused markers disappear from your inventory and placed markers from the world.
- Markers cannot be moved by (sticky) pistons and survive explosions.
- Markers break in one click and drop nothing: the marker item goes **back to your inventory** (unless you still have one for that corner; a marker placed by the axe gives no item). **Breaking a marker also removes that corner from your selection** (and the trigger block, as with right click, because it is meaningless without a complete gate).

### The axe and markers are locked

You cannot drop the axe and marker blocks, put them in a chest or hopper, or place them in an item frame. They disappear by themselves on `/gp confirm`, `/gp cancel`, when you log out, when you die, or after the **session timeout** (10 minutes without activity by default).

## Commands

`/gp` and `/gatesplus` are the same. `/gp help` shows a short overview.

### Creating and changing gates

| Command | Description |
|---|---|
| `/gp create` | Starts a new gate (you get the axe). |
| `/gp edit <id \| name>` | Starts an edit session for an existing gate; everything you change with `/gp set` is only saved on `/gp confirm`. |
| `/gp confirm <name>` | Builds the gate (with `/gp edit`: `/gp confirm` or `/gp confirm <new name>`). |
| `/gp cancel` | Stops the session without changing anything. |
| `/gp get markerblock` | Gives you the three marker blocks (only in a session; not with `session.selection-tool: axe`). |

### Settings (during `/gp create` or `/gp edit`)

| Command | Description |
|---|---|
| `/gp set block <block>` | The block of the gate, e.g. `stone` or `minecraft:oak_planks`. See `/gp list blocks`. |
| `/gp set trigger` | Pick the trigger block with the axe (only after both corners). Usually not needed: the third click already does this. |
| `/gp set direction vertical` | Opens from bottom to top (default). |
| `/gp set direction horizontal` | Opens from left to right (towards positive X or Z). |
| `/gp set direction inverse-vertical` | Opens from top to bottom. |
| `/gp set direction inverse-horizontal` | Opens from right to left. |
| `/gp set animation enabled \| disabled` | Animation on or off for this gate. |
| `/gp set redstone normal \| inverted` | `inverted`: the gate is open **without** power. |
| `/gp set indestructible on \| off` | Indestructible or breakable. |
| `/gp set fireproof on \| off` | Fireproof or flammable. |
| `/gp set group <group \| none>` | Assigns the gate to a group, or makes it personal again. |

### Overview and management

| Command | Description |
|---|---|
| `/gp list` | Your gates and those of your groups. **Green** name = works, **red** = broken/incomplete/trigger missing. |
| `/gp list blocks` | Blocks you may build a gate with. |
| `/gp list all` | All gates on the server, with their owner (admin). |
| `/gp info [id \| name]` | All details of a gate. Without a name in a session: your session's data (including unconfirmed changes). |
| `/gp repair [id \| name]` | Fills in missing blocks from your inventory. Without a name: the gate you are editing. The server may disable or restrict this (`repair` config). |
| `/gp claim` | Collects stored blocks (when there was no room for chests on removal): as many chests as fit here, the rest stays stored. |
| `/gp remove [id \| name]` | Removes the gate; you get the blocks you paid back (a gate of existing blocks stays standing). Without a name: the gate you are editing (the session ends). You have to be near the gate (`remove.max-distance`). |
| `/gp remove <id \| name> <player>` | Admin: removes the gate and gives the blocks to that player, wherever they are. Choose an online player, or the owner (even when offline: the blocks then wait for `/gp claim`). |
| `/gp config reload` | Reloads `config.yml` and the language files (admin). Vanilla `/reload` does this too. |
| `/gp config export [en \| nl]` | Writes `config.yml` again with explanations in that language, keeping your values (admin). |
| `/gp devstats` | Turns dev mode on/off (admin), see [below](#info-window-and-dev-mode). |

### Group commands

| Command | Description |
|---|---|
| `/gp group create <group>` | Creates a group; you are the owner. |
| `/gp group delete <group>` | Deletes the group; its gates become personal gates of their owners again. |
| `/gp group add <group> <player>` | Adds an online player. Tab completion only shows online players who are not a member yet. |
| `/gp group remove <group> <player>` | Removes a member from the group. |
| `/gp group list` | Groups you are in. |
| `/gp group members <group>` | Members of a group (online/offline). |
| `/gp group gates <group>` | Gates of a group. |
| `/gp group info <group>` | Members and gates in one overview. |

### Names and ids

Every gate has an **id** that is unique on the whole server (`#12`) and a **name** that is unique among your own gates or within a group. Wherever it says `<id | name>`, you can also use `group:name` if the same name exists in several groups.

## How a gate works

- **Only in air**, except for a [gate of existing blocks](#a-gate-of-existing-blocks). A new gate is only built where there is air (and marker blocks). If something is in the way, you already see those blocks in red while selecting, and `/gp confirm` refuses until you have removed them yourself. GatesPlus never replaces or removes existing blocks, so you cannot use it for mining.
- **Shape.** Any rectangular box: a wall, a floor (trapdoor) or a thick block, within the limits in the config.
- **Trigger block.** Exactly one per gate, at most `max-trigger-distance` blocks (5 by default) from the gate. It can be a normal block you put a lever on, or a lever, button or pressure plate itself.
- **Closed by default.** Without power on the trigger the gate is closed; with power it opens (or the other way round with `/gp set redstone inverted`).
- **Players and mobs in the opening.** The server admin chooses what happens with `redstone.entity-in-gate`:
  - `suffocate` (default): the gate closes anyway; whoever is in it suffocates as in vanilla.
  - `push`: the gate closes anyway; whoever is in it is pushed out of the gate to the nearest side.
  - `wait`: the gate waits to close until the opening is clear.
- **Items and vehicles** in the opening always hold the gate back.
- **A block in the opening.** The gate closes **up to that block** (vertical: from the top down onto the block; inverse-vertical: from the bottom up; horizontal: up against it) and never replaces it. Once the block is removed, the gate continues closing by itself. The owner gets one message.
- **Animation.** Row by row: the next row only starts when the previous one is done.
  - Opening (vertical): from bottom to top, each row retracts upwards.
  - Closing (vertical): from top to bottom, slightly slower than opening; each row becomes a real block as soon as it is done.
  - Horizontal: opens from left to right (towards positive X or Z, so it looks mirrored from the other side of the gate).
  - `inverse-vertical` and `inverse-horizontal` do the same in the opposite direction: opening from top to bottom (each row retracts downwards) or from right to left. Closing is always the reverse of opening.
  - A server admin sets the total duration for new gates with `animation.default-ticks` (20 ticks = 1 second). Animations can also be turned off completely; nobody can then turn them on.
- **Trigger destroyed.** The gate opens. Put a block back and it works again immediately.
- **Sand and gravel** simply stay in place when they are part of a gate.
- **Changing gates** is always possible with `/gp edit`. Confirming only works in the same dimension and within `edit.max-distance` blocks (32 by default) of the gate and of its new place; admins (`gatesplus.admin.edit`) and `gatesplus.bypass.limits` can do so anywhere. A larger or smaller opening, another block or another trigger: the gate is rebuilt neatly and you pay/get back the difference.

## Paying blocks and getting them back

With `require-blocks: true` (default) a gate costs real blocks:

- **Building** takes the blocks from your inventory. If you have too few, the part you can pay for is built (from bottom to top) and the gate is **incomplete**: it only works once it is finished (`/gp repair`).
- **Removing** returns the blocks you **paid**. More than 60 blocks (`chest-threshold`)? They then go into a normal chest next to you (several if needed) that disappears by itself once it is empty. If you break the chest, its contents simply drop. If there is no more room for a chest around you (within 3 blocks), the rest is **stored** (also after a restart). Go to an open spot and type `/gp claim`: as many chests appear as fit, and the rest stays stored until you type `/gp claim` again. `/gp claim` only works in the dimension the blocks came from. You get a reminder when you log in.
  - **Being near:** you can only remove a gate in the same dimension and within `remove.max-distance` blocks (32 by default), so nobody can teleport blocks with it. Admins (`gatesplus.admin.remove`) can always remove gates. When they are not near, the blocks go into chests at the trigger block; with `/gp remove <gate> <player>` they choose who gets the blocks.
- **Creative:** with `creative-free: true` (default) you build for free in creative and therefore also get **nothing** back on removal.
- With `require-blocks: false` everything is free.

## Broken, incomplete and repairing

| Status | Meaning | What to do |
|---|---|---|
| **OK** | The gate works. | – |
| **Incomplete** | Not all blocks have been paid yet. The paid part is there, the gate does not work. | `/gp repair` |
| **Broken** | A gate block is gone (mined, explosion, fire, piston, ...). The gate **stays as it is**, with the hole, and no longer responds to redstone. | `/gp repair`, or put the right block in the hole yourself (this counts immediately). |
| **Trigger missing** | The trigger block is gone; the gate is open. | Put a block back, or pick a new one with `/gp edit`. |

When a gate breaks, the owner and all group members who are online get a message in chat: once, until the gate is repaired.

`/gp repair` fills the holes from bottom to top with blocks from your inventory. If you have too few, what you have is placed and you see how far along it is (`12 / 16`). Once everything is back, the gate works immediately.

The server admin can restrict `/gp repair`:
- `repair.max-distance` – you must be in the same dimension and within this many blocks of the gate (32 by default; `0` = anywhere in that dimension). Admins (`gatesplus.admin.edit`) and `gatesplus.bypass.limits` can always repair.
- `repair.command-enabled: false` – the command is disabled; fill the holes **by hand** with the right block (messages and status then say so).

## Protection: indestructible and fireproof

Both are on by default and can be changed per gate (`/gp set indestructible`, `/gp set fireproof`).

- **Indestructible:** players, explosions and pistons cannot break or move the gate blocks. Admins can be allowed to do so in creative (`allow-op-break`).
- **Fireproof:** the blocks do not burn, no fire can burn against the gate (lighting one fails, existing fire goes out by itself) and burning blocks next to it do not spread fire up against the gate.
- The **trigger block** is deliberately not protected.

## Groups

A group lets you share gates with other players.

- **Members** may edit (`/gp edit`) and repair the group's gates, but **not remove** them.
- Only the **owner of the gate** (or an admin) may remove it; only the **owner of the group** manages the members.
- A gate name must be unique within the group; the same name may also exist as a personal gate.

## Info window and dev mode

During `/gp create` and `/gp edit` a **window at the top right** (without the client mod: the **scoreboard sidebar**) shows everything about the gate you are working on: name and id, block, trigger block, corners and size, blocks (`12 / 16`, and how many you carry), status, protection, animation, redstone and group/owner. Everything updates immediately.

**Dev mode** (`/gp devstats`, admin) shows a second window with live server statistics: number of gates (loaded/active/broken), time per tick, checks per second, animations, sessions, database queue and errors. Without the client mod it is in the sidebar, but only when you have no create/edit session (during a session the sidebar shows the info window); the figures are also printed in chat on `/gp devstats`. In dev mode you also get extra messages, such as "gate is indestructible", and "gate is broken" for every further block of a gate that was already broken. Run `/gp devstats` again to turn it off.

## Permissions

GatesPlus works with [LuckPerms](https://luckperms.net/) (through fabric-permissions-api). Without a permissions mod the defaults apply.

| Permission | Default | Gives access to |
|---|---|---|
| `gatesplus.use` | everyone | create, edit, confirm, cancel, set, list, info, repair, claim |
| `gatesplus.remove` | everyone | removing your own gates |
| `gatesplus.group` | everyone | `/gp group ...` |
| `gatesplus.get.marker` | everyone | `/gp get markerblock` |
| `gatesplus.set.animation` | everyone | `/gp set animation` |
| `gatesplus.set.inverted` | everyone | `/gp set redstone inverted` |
| `gatesplus.set.indestructible` | everyone | `/gp set indestructible` |
| `gatesplus.set.fireproof` | everyone | `/gp set fireproof` |
| `gatesplus.bypass.limits` | operator | ignoring limits (number, size) |
| `gatesplus.admin.edit` | operator | viewing/editing other players' gates, `/gp list all` |
| `gatesplus.admin.remove` | operator | removing other players' gates, from anywhere, and choosing who gets the blocks |
| `gatesplus.admin.break` | operator | breaking indestructible gates in creative (with `allow-op-break`) |
| `gatesplus.admin.reload` | operator | `/gp config reload`, `/gp config export` |
| `gatesplus.admin.devstats` | operator | `/gp devstats` |

## Configuration

Everything is in `config/gatesplus/config.yml`. After a change: `/gp config reload` or `/reload` (except for `storage`, which needs a server restart).

**After updating GatesPlus**, new options are added to your existing `config.yml` automatically, with their default value and explanation. Your own values and comments are kept; the previous version is saved as `config.yml.bak`. The server log lists the options that were added.

**Reference file.** `config.dist.yml` always holds the complete default config of the installed version, so you can compare or look up a default value. GatesPlus does not read it and writes it again at startup and on reload; make changes only in `config.yml`. It is always in English.

**Explanations in Dutch.** GatesPlus always writes its config files in English, also the options it adds after an update. Only an export translates the explanations:

1. Set `language: nl` in `config.yml` and run `/gp config reload`.
2. Run `/gp config export`: `config.yml` is written again with Dutch explanations.

You can also name the language yourself, whatever `language` is: `/gp config export nl` (or `en` to go back to English). After an update, run the export again to translate the explanations of new options.

All your values are kept, but comments you added yourself and unknown options are not: the previous file is saved as `config.yml.bak`. The export does not change the language of the messages; `language` does that. Option names and values are never translated.

```yaml
language: en                 # en (default) | nl | auto (follows each player's language)

storage:
  type: sqlite               # sqlite | mysql
  sqlite: { file: gatesplus.db }
  mysql: { host: localhost, port: 3306, database: gatesplus, user: root, password: "", pool-size: 4 }

limits:
  max-gates-per-player: 5
  max-gate-blocks: 256       # maximum number of blocks per gate
  max-width: 16
  max-height: 16
  max-depth: 4
  max-trigger-distance: 5    # distance trigger block <-> gate
  max-groups-per-player: 5
  max-members-per-group: 20
  max-concurrent-animations: 50

allowed-blocks:              # blocks you may build a gate with
  - minecraft:dirt
  - minecraft:stone
  # ...
non-full-block-whitelist:    # non-full blocks that are allowed too (bars, panes, fences); not needed in allowed-blocks
  - minecraft:iron_bars

session:
  timeout-minutes: 10
  marker-sets-corner: true   # placing a marker block sets the corner immediately (false = click it with the axe)
  custom-marker-blocks: false # true = custom marker blocks; EVERY player then needs the client mod (restart required)
  selection-tool: both       # axe | markers | both – select with the axe, the marker blocks or either

client-mod:
  tip: session               # session | join | off – when players without the client mod get the download link

defaults:                    # default values for a new gate
  block: minecraft:dirt
  indestructible: true
  fireproof: true

animation:
  enabled: true              # false = no gate animates and nobody can turn it on
  allow-player-toggle: true
  default-enabled: true      # whether a new gate is animated
  default-ticks: 20          # total duration of the animation (20 = 1 second)
  direction: vertical        # for new gates: vertical | horizontal | inverse-vertical | inverse-horizontal

redstone:
  check-interval-ticks: 4
  allow-inverted: true
  entity-in-gate: suffocate  # suffocate | push | wait (players/mobs in the opening when closing)

existing-blocks:             # gates made of blocks that are already there
  enabled: true              # false = clicking always selects the air in front of the block
  allow-indestructible: false # true = these gates may be indestructible

protection:
  allow-op-break: false

repair:
  command-enabled: true      # false = /gp repair disabled, repair gates by hand only
  max-distance: 32           # max distance player–gate for /gp repair (0 = anywhere in the same dimension)

remove:
  max-distance: 32           # the same for /gp remove

edit:
  max-distance: 32           # the same for /gp confirm in /gp edit

materials:
  require-blocks: true
  creative-free: true
  return-on-remove: true
  chest-threshold: 60
```

**Allowed blocks.** Blocks that cannot stay stable are refused automatically (with a warning in the server log), even if they are listed in `allowed-blocks`: chests and other blocks with contents, fluids, torches/flowers/buttons, doors and beds, blocks that change by themselves (grass, leaves, ice, copper), TNT, redstone components and the marker blocks. Sand and gravel are allowed; they are held in place.

## Storage: SQLite or MySQL

- **SQLite** (default): a file `config/gatesplus/gatesplus.db`, nothing to set up.
- **MySQL**: set `storage.type: mysql`, fill in the details and restart the server. The tables are created automatically.

The database remembers the GatesPlus release that introduced its structure (e.g. `1.0.0-beta`) and is upgraded automatically on an update when needed (with SQLite a backup is made first).

**Coming from a test build from before `1.0.0-beta`:** that database is refused (and not deleted). Remove your gates with the old version first if you still need the blocks, then delete `gatesplus.db` and restart.

## Languages and custom messages

All messages are in `config/gatesplus/lang/nl.yml` and `en.yml`. You can change the texts (`&a`, `&c`, ... are colours; `{0}`, `{1}` are values) and then run `/gp config reload`. Missing texts fall back to the built-in version.

**After updating GatesPlus**, language files you never changed are overwritten with the new texts automatically. A file with your own changes is never overwritten: the new version is put next to it as `en.new.yml` or `nl.new.yml`, and the server log says **MANUAL ACTION REQUIRED** at every start or reload. Copy the texts you need into your own file and delete the `.new.yml` file, or replace your file with it to drop your changes. Leave `.shipped.properties` in place: GatesPlus uses it to see whether you changed a file.

## Frequently asked questions

**I don't get my blocks back with `/gp remove`.**
You built the gate in creative. With `creative-free: true` that is free, so you get nothing back either. Set `creative-free: false` if creative players should pay.

**`/gp list` is empty, but I made a gate.**
The gate belongs to another player (for example another account). Admins see all gates with `/gp list all`.

**The gate does not close.**
There is an item or a vehicle in the opening (or a player/animal with `entity-in-gate: wait`), the gate is broken/incomplete (red name in `/gp list`), or the trigger still has power.

**I can't build a gate: something is in the way.**
A new gate is only built in air. To turn a wall that is already there into a gate, click the blocks of that wall themselves. Otherwise remove the blocks marked in red, or use marker blocks for corners in mid-air.

## License

GatesPlus is licensed under the **GNU Lesser General Public License v3.0** (LGPL-3.0-only). See [LICENSE](LICENSE) and [COPYING](COPYING) (the GPL-3.0, which the LGPL builds on). The bundled libraries have their own licenses, see [THIRD-PARTY-LICENSES.md](THIRD-PARTY-LICENSES.md).
