<!-- Project description for https://www.curseforge.com/minecraft/mc-mods/gatesplus: paste everything below this line (Markdown). Images load from the main branch.
Summary field: Build gates out of almost any block that smoothly open and close with redstone. -->

![GatesPlus](https://raw.githubusercontent.com/jorisclaes/GatesPlus/main/Assets/Logo/gatesplus_logo.png)

Build gates out of (almost) any block. A gate **opens and closes smoothly with redstone**: put a lever, button or pressure plate on the trigger block and the gate slides open row by row.

![A gate opening and closing with a lever](https://raw.githubusercontent.com/jorisclaes/GatesPlus/main/Assets/Media/gate.gif)

> **This is a beta.** Make a backup of your world first, and please report problems on [GitHub](https://github.com/jorisclaes/GatesPlus/issues).

## Features

- **Smooth animation**, row by row: vertical, horizontal, or reversed.
- **Turn a wall you already built into a gate**, or build a new one in the air.
- **Indestructible and fireproof**, per gate.
- **Paid with real blocks** from your inventory; you get the blocks you paid back when you remove the gate.
- **Groups** to share gates with other players.
- **Change everything later** with `/gp edit`.
- **Made for servers:** permissions (LuckPerms), limits, a list of allowed blocks, SQLite or MySQL, English and Dutch messages you can change.

## Quick start

1. `/gp create` gives you the selection axe.
2. Left click the two corners, then the trigger block.
3. `/gp set block stone_bricks` chooses the block (optional, dirt by default).
4. `/gp confirm frontdoor` builds the gate.
5. Put a lever on the trigger block and pull it.

![Selecting a gate with the client mod](https://raw.githubusercontent.com/jorisclaes/GatesPlus/main/Assets/Media/selection.png)

## Do players need the mod?

**No.** The mod is required on the server (or in singleplayer) and optional for players: a plain vanilla client can join and do everything. Players who install it as well get a clearer selection, their own marker blocks and an info window. Only when a server admin sets `session.custom-marker-blocks: true` does every player need it.

## Installation

**One jar for everything:** singleplayer, server and (optional) client.

You need Minecraft **26.3**, Java **25**, Fabric Loader **0.20.1** or newer and [Fabric API](https://www.curseforge.com/minecraft/mc-mods/fabric-api). Put both jars in the `mods` folder. The settings appear in `config/gatesplus/config.yml` after the first start.

## More

- [Full manual](https://github.com/jorisclaes/GatesPlus/blob/main/README.md) ([Nederlands](https://github.com/jorisclaes/GatesPlus/blob/main/README.nl.md))
- [Report a problem](https://github.com/jorisclaes/GatesPlus/issues)
- [Source code](https://github.com/jorisclaes/GatesPlus), LGPL-3.0-only
