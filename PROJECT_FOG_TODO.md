# Project F.O.G. (future major update): TODO

**Status: planning only. Nothing here is implemented.** Do not start development until the owner explicitly
authorizes it. (Written 17 Dec 2026, at the owner's request.)

## Project F.O.G.: lore

- [ ] Create an original secret research organization called Project F.O.G.
- [ ] Establish that the FogLurker was captured and experimented on.
- [ ] Explain how experiments enhanced its shapeshifting, intelligence and mimicry.
- [ ] Establish that it escaped containment and continues roaming the world.
- [ ] Reveal the story gradually through research logs, terminals and environmental storytelling.

## Underground containment facility

- [ ] Level 0: Surface research outpost.
- [ ] Level 1: Low-risk anomalies.
- [ ] Level 2: Biological research.
- [ ] Level 3: High-risk containment.
- [ ] Level 4: Restricted experiments.
- [ ] Level 5: Maximum-security FogLurker containment chamber, now empty.

## Facility mechanics

- [ ] Reinforced metal blast doors.
- [ ] Security keycards with clearance levels 1–5.
- [ ] Fictional biometric authentication terminals.
- [ ] Functional security cameras.
- [ ] Backup power generators.
- [ ] Emergency lockdown systems.
- [ ] Custom laboratory blocks and decorations.
- [ ] Original anomalous creatures.
- [ ] Research documents and audio logs.
- [ ] Optional story progression.

## Emergency broadcast

Immediately after the grace period expires, broadcast the following message to every player through Minecraft chat
(the owner's text, to be used exactly as written):

```
PROJECT F.O.G.

WARNING: CONTAINMENT FAILURE

THE FOGLURKER HAS ESCAPED.

LOCK ALL DOORS AND WINDOWS.

HIDE IN AN ENCLOSED ROOM WITHOUT WINDOWS.

STAY SILENT.

KEEP YOUR PROTECTIVE EQUIPMENT READY.

IT CAN LOOK LIKE SOMEONE YOU KNOW.

IT CAN SOUND LIKE SOMEONE YOU KNOW.

DO NOT TRUST ANYONE.

STAY SAFE.

END OF TRANSMISSION
```

- [ ] Create an original emergency broadcast sound.
- [ ] Display the message using emergency-style text formatting.
- [ ] Respect existing accessibility and volume settings.
- [ ] Introduce a short period of silence following the broadcast.
- [ ] Prevent accidental duplicate broadcasts.

## Future implementation requirements

- [ ] Prioritize Forge 1.20.1.
- [ ] Port to Fabric 1.21.1 after testing.
- [ ] Keep storyline participation optional.
- [ ] Maintain existing world and configuration compatibility.
- [ ] Optimize structure generation.
- [ ] Use original models, textures, sounds and lore.
- [ ] Preserve all existing FogLurker functionality.

## Notes for when work starts (not decisions; to confirm with the owner then)

- CLAUDE.md currently lists three active builds (Forge 1.20.1, Fabric 1.21.1 and NeoForge 1.21.1). Confirm whether
  NeoForge 1.21.1 gets the port too, as every other change does.
- The grace period already exists (`FogLurkerSavedData` grace timer): the broadcast would hang off the moment it ends,
  once per world, saved so a restart never repeats it.
- Existing pieces it could build on: the accessibility settings (`scareVolume`, `jumpscareVolume`, `suddenLoudSounds`),
  the structure generator in `tools/structgen` (including the `story` switch), and the written-book loot used for
  journals.
- Versioning: as a new feature set it is a FEATURES step; a brand new creature model would make it a MAJOR step
  (see CLAUDE.md).
