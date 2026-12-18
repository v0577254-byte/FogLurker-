# Fog Lurker for Minecraft 1.21.1 (NeoForge) — 2.12.0

The whole Fog Lurker mod (the same one as the Forge 1.20.1 version in the folder above and the Fabric 1.21.1 version
in `../foglurker-1.21.1-fabric`), for **NeoForge** and **Minecraft 1.21.1**: the creature and its disguises, the fog
and mist, hauntings, sleep paralysis, the night meeting, the Protector of the Fog, the crucifix and everything else of
the Christmas update, learning, the copied chat (with an optional Gemini key) and the opt-in voice snippets. Every
command and config option works the same; see the main README for what it all does.

The game code is the Fabric 1.21.1 build's (the same Minecraft version); only the loader glue is NeoForge's:
registration, events, networking and the client set-up. Use the jar that matches your loader and Minecraft version.

## New in 2.12.0

The first NeoForge version. It has everything of Forge 2.12.0 and Fabric 2.12.0, the Christmas update (see their
READMEs).

## Installing

1. Install **NeoForge 21.1** (21.1.0 or newer) for Minecraft **1.21.1** (in Prism Launcher: a 1.21.1 instance with
   NeoForge).
2. Put `FogLurker-2.12.0-NeoForge-1.21.1.jar` in `mods/`, on the server and every client.
3. Optional, for voices: **Simple Voice Chat** (NeoForge, 1.21.1) on the server and every client.

GeckoLib (which draws the creature) is inside the jar: you do not need to download it. No other mod is needed.

The config files are the same as on Forge and Fabric: `config/foglurker-common.toml` and
`config/foglurker-client.toml`.

## What is different from the other versions

- **The same as Fabric 1.21.1** in everything Minecraft 1.21 changed (the Protector recharges with the sword anywhere
  in the grid; the fog goes into Minecraft's own fog set-up as the last step, so Sodium and Distant Horizons keep it).
- **The crucifix** answers the killing blow at the same moment as on Forge: after armour, before any Totem of Undying
  is looked at.
- **No Discord Rich Presence** in this build.

## Building and testing

Gradle runs on **Java 21 or newer**; the mod is built for Java 21.

```bash
./gradlew build                  # -> build/libs/FogLurker-2.12.0-NeoForge-1.21.1.jar
./gradlew runGameTestServer      # all the in-game tests on a game-test server
./gradlew runClient -PfoglurkerScene=menu   # dev check: the title screen at several sizes, saves screenshots
```
