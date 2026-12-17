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

## Lore expansion (owner's plan, 17 Dec 2026): planning only

### 1. Canonical origin story

- [ ] Establish that the FogLurker was originally human.
- [ ] He was a mathematical prodigy with an estimated IQ exceeding 180.
- [ ] His exceptional intelligence attracted the attention of Project F.O.G., a secret research organization.
- [ ] Researchers recruited him for experimental cognitive and biological enhancement.
- [ ] The experiments caused an unexpected transformation.
- [ ] He retained his original intelligence while developing supernatural abilities.
- [ ] Researchers designated him Subject F-001.
- [ ] He was transferred to the deepest and most secure containment chamber.
- [ ] He gradually learned to imitate researchers, including their appearance, voices and behavior.
- [ ] He eventually escaped containment.
- [ ] His whereabouts remain unknown to this day.

### 2. Connect existing gameplay to the lore

Explain existing FogLurker mechanics through its backstory:

- [ ] Adaptive intelligence originates from his exceptional human intellect.
- [ ] Shapeshifting originates from biological experiments.
- [ ] Voice and chat mimicry originate from his enhanced memory and observational abilities.
- [ ] Hallucinations originate from an unexpected experimental side effect.
- [ ] Climbing, leaping and physical strength originate from his transformation.
- [ ] Imperfect disguises occur because he is still learning to replicate human behavior.

(Existing mechanics these map onto, for reference: the adaptive personality (`brain/Adaptation`), the disguises
(`entity/Disguise`), voice snippets and chat mimicry (`voice/`, `chat/MimicChat`), the hallucinations
(`brain/Visions`, `client/Hallucinations`), its leaps and climbing, and the disguise tells (`brain/MimicTells`).)

### 3. Classified documentation

Plan collectible documents containing:

- [ ] Original human identity records.
- [ ] Mathematical achievements and research papers.
- [ ] Recruitment documents.
- [ ] Experiment progress reports.
- [ ] Behavioral observations.
- [ ] Researcher correspondence.
- [ ] Security authentication records.
- [ ] Containment failure reports.
- [ ] Emergency evacuation notices.
- [ ] Unsuccessful recovery operation reports.

Do not reveal his complete identity immediately. Allow players to piece together the story.

### 4. Living storyline

FogLurker should evolve beyond a conventional horror mod into an ongoing fictional horror universe.

- [ ] Maintain a canonical chronological timeline.
- [ ] Advance the storyline with future major updates.
- [ ] Give research documents chronological dates.
- [ ] Introduce new facilities and original anomalies over time.
- [ ] Include recurring fictional researchers and organizations.
- [ ] Introduce ongoing search and containment operations.
- [ ] Update the storyline to reflect discoveries and events occurring in the present day.
- [ ] Include hidden clues, optional mysteries and opportunities for community theories.
- [ ] Keep a separate lore bible to prevent contradictions between updates.

### 5. Central unanswered mysteries

- [ ] Did Subject F-001 voluntarily participate in the experiments?
- [ ] Does he remember his original human life?
- [ ] Can his transformation be reversed?
- [ ] Why does he continue impersonating humans?
- [ ] Is Project F.O.G. still operational?
- [ ] Were the other contained anomalies created through similar experiments?
- [ ] Was his escape truly accidental?

Do not resolve every mystery in a single update.

### 6. Creative direction

- Maintain an original identity separate from the SCP universe.
- Prioritize psychological horror, mystery and atmosphere.
- Keep the lore optional for ordinary survival players.
- Avoid excessive exposition.
- Preserve all existing gameplay mechanics.
- Consider this expansion a potential future major release.

### Strict execution rules (as given)

Only update this file. Do not write implementation code, generate assets, modify existing gameplay, change
configurations or version numbers, or build, test, port or publish the mod for Project F.O.G. Wait for explicit
authorization before beginning implementation.

## Notes for when work starts (not decisions; to confirm with the owner then)

- Some lore already in the game would need squaring with the origin story (or be kept as in-world rumour):
  - the Ranger's Logbook ("It wore Tom's face today"), the Hunter's Note, the destroyed tower's note "Its weakness...";
  - the new Field Journal and Torn Pages;
  - the guide book by HIFI44_2 (its text stays unchanged).
- The lore bible (section 4) could be a separate file, e.g. `docs/LORE_BIBLE.md`, started when development is
  authorized.

- CLAUDE.md currently lists three active builds (Forge 1.20.1, Fabric 1.21.1 and NeoForge 1.21.1). Confirm whether
  NeoForge 1.21.1 gets the port too, as every other change does.
- The grace period already exists (`FogLurkerSavedData` grace timer): the broadcast would hang off the moment it ends,
  once per world, saved so a restart never repeats it.
- Existing pieces it could build on: the accessibility settings (`scareVolume`, `jumpscareVolume`, `suddenLoudSounds`),
  the structure generator in `tools/structgen` (including the `story` switch), and the written-book loot used for
  journals.
- Versioning: as a new feature set it is a FEATURES step; a brand new creature model would make it a MAJOR step
  (see CLAUDE.md).
