#!/usr/bin/env python3
"""Checks a built Fog Lurker jar: the file players download, not the dev environment the game tests run in.

    python3 tools/check_jar.py forge  build/libs/FogLurker-2.4.2.jar 2.4.2
    python3 tools/check_jar.py fabric foglurker-1.21.11-fabric/build/libs/FogLurker-2.4.2-Fabric-1.21.11.jar 2.4.2
    python3 tools/check_jar.py neoforge foglurker-1.21.1-neoforge/build/libs/FogLurker-2.11.0-NeoForge-1.21.1.jar 2.11.0

It needs no Minecraft server (running one would mean accepting the Minecraft EULA). It fails (exit 1) when:
- the mod metadata is missing or has the wrong version;
- a mixin config named by the jar is missing, or names a mixin class that is not in the jar;
- (Forge) the refmap is missing or has no entry for a mixin that needs one: those would fail in the real game
  even though they pass in the dev environment, where names are not remapped;
- the main resources are missing (sounds, language, loot tables, structures, textures);
- GeckoLib is not packed inside the jar (jar-in-jar), or the creature's GeckoLib models are missing;
- test classes or the Discord code (private build only) were shipped.
"""
import json
import re
import sys
import zipfile


def fail(problems):
    for p in problems:
        print("FAIL:", p)
    sys.exit(1)


def main():
    if len(sys.argv) != 4 or sys.argv[1] not in ("forge", "fabric", "neoforge"):
        print(__doc__)
        sys.exit(2)
    loader, path, version = sys.argv[1:]
    problems = []
    with zipfile.ZipFile(path) as jar:
        names = set(jar.namelist())

        def text(name):
            return jar.read(name).decode("utf-8")

        # --- metadata and the mixin configs it names
        if loader == "forge":
            if "META-INF/mods.toml" not in names:
                fail(["no META-INF/mods.toml"])
            manifest = text("META-INF/MANIFEST.MF")
            m = re.search(r"Implementation-Version: (\S+)", manifest)
            if not m or m.group(1) != version:
                problems.append(f"Implementation-Version is {m.group(1) if m else None}, expected {version}")
            m = re.search(r"MixinConfigs: ([^\r\n]+)", manifest)
            configs = [c.strip() for c in m.group(1).split(",")] if m else []
            if 'modId="foglurker"' not in text("META-INF/mods.toml"):
                problems.append("mods.toml does not declare modId foglurker")
        elif loader == "neoforge":
            toml = "META-INF/neoforge.mods.toml"
            if toml not in names:
                fail(["no META-INF/neoforge.mods.toml"])
            if 'modId="foglurker"' not in text(toml):
                problems.append("neoforge.mods.toml does not declare modId foglurker")
            m = re.search(r'\[\[mods\]\][^\[]*?version="([^"]+)"', text(toml))
            if not m or m.group(1) != version:
                problems.append(f"neoforge.mods.toml version is {m.group(1) if m else None}, expected {version}")
            configs = re.findall(r'\[\[mixins\]\]\s*config="([^"]+)"', text(toml))
            if "com/foglurker/FogLurkerMod.class" not in names:
                problems.append("the @Mod class com.foglurker.FogLurkerMod is not in the jar")
        else:
            if "fabric.mod.json" not in names:
                fail(["no fabric.mod.json"])
            meta = json.loads(text("fabric.mod.json"))
            if meta.get("id") != "foglurker":
                problems.append(f"fabric.mod.json id is {meta.get('id')}")
            if meta.get("version") != version:
                problems.append(f"fabric.mod.json version is {meta.get('version')}, expected {version}")
            configs = [c if isinstance(c, str) else c.get("config") for c in meta.get("mixins", [])]
            for kind, entries in meta.get("entrypoints", {}).items():
                for e in entries:
                    cls = (e if isinstance(e, str) else e.get("value")).split("::")[0]
                    if cls.replace(".", "/") + ".class" not in names:
                        problems.append(f"entrypoint {kind} class {cls} is not in the jar")
        if not configs:
            problems.append("no mixin configs are named")
        mixin_count = 0
        for cfg_name in configs:
            if cfg_name not in names:
                problems.append(f"mixin config {cfg_name} is named but not in the jar")
                continue
            cfg = json.loads(text(cfg_name))
            package = cfg["package"].replace(".", "/")
            listed = cfg.get("mixins", []) + cfg.get("client", []) + cfg.get("server", [])
            for mixin in listed:
                mixin_count += 1
                if f"{package}/{mixin}.class" not in names:
                    problems.append(f"{cfg_name}: mixin {mixin} is not in the jar")
            if cfg.get("plugin") and cfg["plugin"].replace(".", "/") + ".class" not in names:
                problems.append(f"{cfg_name}: plugin {cfg['plugin']} is not in the jar")
            if loader == "forge":
                refmap = cfg.get("refmap")
                if not refmap or refmap not in names:
                    problems.append(f"{cfg_name}: refmap {refmap} is not in the jar (mixins would not find their targets)")
                    continue
                mapped = json.loads(text(refmap)).get("mappings", {})
                for mixin in listed:
                    if f"{cfg['package']}.{mixin}".replace(".", "/") not in mapped:
                        problems.append(f"{refmap}: no mappings for {mixin} (it would fail in the real game)")

        # --- resources
        base = "assets/foglurker/"
        for need in (base + "sounds.json", base + "lang/en_us.json"):
            if need not in names:
                problems.append(f"missing {need}")
        if base + "sounds.json" in names:
            # every sound file the definitions name is in the jar (a missing one plays nothing at all)
            for event, entry in json.loads(text(base + "sounds.json")).items():
                for sound in entry.get("sounds", []):
                    if isinstance(sound, dict):
                        if sound.get("type") == "event":
                            continue
                        sound = sound.get("name", "")
                    if sound.startswith("foglurker:") and f"{base}sounds/{sound[len('foglurker:'):]}.ogg" not in names:
                        problems.append(f"{event} plays {sound}, which is not in the jar")
        loot = "data/foglurker/loot_tables/" if loader == "forge" else None  # (1.21: loot_table/)
        loot_dirs = [loot] if loot else ["data/foglurker/loot_table/", "data/foglurker/loot_tables/"]
        if not any(n.startswith(d) and n.endswith(".json") for d in loot_dirs for n in names):
            problems.append("no loot tables")
        if not any(n.startswith("data/foglurker/structure") and n.endswith(".nbt") for n in names):
            problems.append("no structure templates")
        if not any(n.startswith(base + "textures/") and n.endswith(".png") for n in names):
            problems.append("no textures")

        # --- GeckoLib: packed inside, declared, and the models where this version's GeckoLib reads them
        if loader == "forge":
            inner = [n for n in names if re.fullmatch(r"META-INF/jarjar/geckolib-forge-[^/]+\.jar", n)]
            if not inner:
                problems.append("GeckoLib is not packed inside (META-INF/jarjar/geckolib-forge-*.jar)")
            elif "META-INF/jarjar/metadata.json" not in names or "geckolib" not in text("META-INF/jarjar/metadata.json"):
                problems.append("META-INF/jarjar/metadata.json does not list GeckoLib")
            if 'modId="geckolib"' not in text("META-INF/mods.toml"):
                problems.append("mods.toml does not depend on geckolib")
        elif loader == "neoforge":
            inner = [n for n in names if re.fullmatch(r"META-INF/jarjar/geckolib-neoforge-[^/]+\.jar", n)]
            if not inner:
                problems.append("GeckoLib is not packed inside (META-INF/jarjar/geckolib-neoforge-*.jar)")
            elif "META-INF/jarjar/metadata.json" not in names or "geckolib" not in text("META-INF/jarjar/metadata.json"):
                problems.append("META-INF/jarjar/metadata.json does not list GeckoLib")
            if 'modId="geckolib"' not in text("META-INF/neoforge.mods.toml"):
                problems.append("neoforge.mods.toml does not declare geckolib")
        else:
            inner = [n for n in names if re.fullmatch(r"META-INF/jars/geckolib-fabric-[^/]+\.jar", n)]
            if not inner:
                problems.append("GeckoLib is not packed inside (META-INF/jars/geckolib-fabric-*.jar)")
            elif not any(j.get("file") in inner for j in meta.get("jars", [])):
                problems.append("fabric.mod.json does not list the packed GeckoLib under \"jars\"")
            # (optional since 2.5.0: without it the creature falls back to the built-in model, so "recommends" is
            #  enough; the packed copy above is what players get)
            if "geckolib" not in meta.get("depends", {}) and "geckolib" not in meta.get("recommends", {}):
                problems.append("fabric.mod.json neither depends on nor recommends geckolib")
        geo_dir = base + ("geckolib/models/" if any(n.startswith(base + "geckolib/") for n in names) else "geo/")
        for model in ("fog_lurker", "big_lurker"):
            if geo_dir + model + ".geo.json" not in names:
                problems.append(f"missing {geo_dir}{model}.geo.json")
            else:
                geo = json.loads(text(geo_dir + model + ".geo.json"))
                if not geo.get("minecraft:geometry", [{}])[0].get("bones"):
                    problems.append(f"{geo_dir}{model}.geo.json has no bones")
        anim_dir = base + "rig/"  # (kept out of GeckoLib's own folders, which it reads in full at every start)
        for unused in (base + "animations/big_lurker.animation.json", base + "geckolib/animations/big_lurker.animation.json"):
            if unused in names:
                problems.append(f"{unused} would be read by GeckoLib for nothing (it belongs in {anim_dir})")
        if anim_dir + "big_lurker.animation.json" not in names:
            problems.append(f"missing {anim_dir}big_lurker.animation.json")
        else:
            anims = json.loads(text(anim_dir + "big_lurker.animation.json")).get("animations", {})
            for want in ("idle", "stalk", "walk", "sprint", "crouch", "alert", "bite", "hurt", "death", "stand_idle",
                         "stand_walk", "kick", "swipe", "hang", "lie", "look_up", "tail_drag", "tail_wag",
                         "tail_whip", "head_tilt", "sniff", "dig", "scream", "stand_up", "crawl_under",
                         "jump_start", "jump_air", "jump_land", "climb_up", "swipe_up", "maul", "ceiling_crawl",
                         "fall", "peek_left", "peek_right", "turn_in_place", "flee", "drop_from_hang",
                         "stare", "stare_tilt", "head_spin", "leap_back_up", "leap_wiggle",
                         "swim", "climb_down", "feed", "stand_stare",
                         "sky_dread", "held_struggle", "held_limp", "break_free", "enraged_glare", "frozen_stand",
                         "held_grabbed", "held_lift", "enraged_land", "enraged_calm"):
                if "animation.big_lurker." + want not in anims:
                    problems.append(f"the big one has no {want} animation")
        for tex in ("big_lurker_geo.png", "big_lurker_geo_eyes.png"):
            if base + "textures/entity/" + tex not in names:
                problems.append(f"missing textures/entity/{tex}")

        # --- what must never ship
        for n in names:
            if n.startswith("com/foglurker/test/") or "/gametest/" in n or n.startswith("com/foglurker/dev/"):
                problems.append(f"test code shipped: {n}")
                break
        if "private" not in path and any("Discord" in n for n in names):
            problems.append("Discord code in a public jar")

    if problems:
        fail(problems)
    print(f"OK: {path} ({loader} {version}, {len(configs)} mixin config(s), {mixin_count} mixins, GeckoLib {inner[0].split('/')[-1]}, {len(names)} files)")


if __name__ == "__main__":
    main()
