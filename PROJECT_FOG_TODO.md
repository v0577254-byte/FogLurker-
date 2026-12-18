# FOGLURKER — PROJECT F.O.G.: master future update plan

**RESERVED UNTIL 2026-12-25 (owner's instruction, 17 Dec 2026): do not mention this plan or its name anywhere
(chat, commits, reports, code, READMEs, changelogs) until then.**

**Status: PLANNING ONLY. Nothing here is implemented.** Do not start development until the project owner explicitly
authorizes it; 25 December 2026 ends the reservation but is **not** authorization to begin development (owner,
18 Dec 2026). This document consolidates every Project F.O.G. plan the owner has given: the first plan, the lore
expansion, the lore and secret ending expansion and the master plan (17 Dec 2026, Parts A–C), and the expansions and
owner decisions appended since (Parts D–G, 17–18 Dec 2026). Nothing from the earlier plans has been dropped. What the
master plan does not already say is kept in Part C.

This expansion is intended to transform FogLurker from a conventional Minecraft horror mod into an evolving
psychological horror experience with an interconnected storyline, original anomalies, mysteries and a secret ending.

> **Secrecy:** Part B §12 and Part C describe the secret ending. This file lives in the repository: anyone who can read
> the repository (or its history) can read them. Keep the repository private, or move those sections somewhere private
> before the repository or the source is ever shared.

---

# Part A — Development phases (dependencies and priorities)

Priorities: **P1** = do first / everything else needs it; **P2** = core of the expansion; **P3** = depth and polish;
**P4** = last, needs almost everything else. Section numbers refer to Part B.

| Phase | What | Sections | Depends on | Priority |
| --- | --- | --- | --- | --- |
| 0 | Lore bible, timeline and Project F.O.G. identity (logo, terminology, classification, researchers). Owner decisions (see "Open decisions" below) | 1, 2, 13, C1–C3 | — | P1 |
| 1 | Emergency broadcast after the grace period (text, alert sound, formatting, silence, once per world, saved) | 6 | 0 (exact text, sound) | P1 |
| 2 | Document system: dated classified documents and journals, distributed loot; mathematical books (π generated algorithmically, correct equations, the developing equation) | 8, 11, C4 | 0 | P2 |
| 3 | Remnants of his humanity and the new psychological layers: the human silhouette, his belongings, human moments, contradictory F.O.G. communications | 9, 10 | 0; builds on the existing hallucination and haunting systems | P2 |
| 4 | Facility building blocks and mechanics: reinforced metal blocks, animated blast doors, keycards 1–5, terminals, cameras, control rooms, generators, emergency lighting, lockdown, lab equipment; no way to get trapped | 4 | 0 (visual identity) | P2 |
| 5 | The facility itself, Levels 0–5, and the containment-breach storytelling (holes, bent doors, destroyed robots, damaged cells, terminal logs). Level 5 holds the hidden journal | 3, 5 | 4, 2 | P2 |
| 6 | Four-dimensional anomalies: looping corridors, bigger-inside rooms, shifting rooms, impossible views, mathematical puzzles; ambiguity about shapeshifting vs. 4D projections | 7 | 3 (illusions), 5 (facility puzzles) | P3 |
| 6b | Dimension infrastructure (added with Part G): registration, lazy generation, safe transfers, the Dimensional Anchor and the emergency exit, shared and private per-player instances, protected player-state restoration | G (see Part G's phase map and decisions) | 6, G9 | P3 |
| 7 | Original anomalies (creatures) and other facilities, with their containment and the F.O.G. units deployed against F-001 | 2, 3, 5, 13 | 4, 5 | P3 |
| 8 | Secret ending: hidden reversal potion, restoration sequence, human-form model, ending music, dialogue, persistence, multiplayer, admin reset | 12, C5 | 2, 5 (Level 5 journal), 3 (his human appearance) | P4 |
| 9 | Ongoing lore: later major updates, new facilities and anomalies, dated documents, community mysteries | 13 | lore bible (0), runs from the first release on | continuous |

**Cross-cutting, every phase:** accessibility and safety (§14), technical requirements (§15), the project's build rules
(CLAUDE.md: every change goes to every active build, game tests on all of them before each commit), privacy.

**Open decisions for the owner (before Phase 0 ends):**
- **Builds:** CLAUDE.md lists three active builds (Forge 1.20.1, Fabric 1.21.1, NeoForge 1.21.1); this plan names
  Forge and Fabric. Confirm whether NeoForge 1.21.1 gets the port too, as every other change does. *Resolved (Part G,
  decision 11): all three builds, Forge 1.20.1 first, then the other two, following CLAUDE.md.*
- **Version number:** a brand new creature model makes a release a MAJOR step (CLAUDE.md). The human form of
  Subject F-001 and the new anomalies are new models: decide whether this release counts as MAJOR (x.0.0) or FEATURES.
  *Resolved: decision A1 below (3.0.0).*
- **The broadcast's last line:** the first plan ended with "END OF TRANSMISSION", the master plan with
  "END OF TRANSMISSION." (with a full stop). The master plan's text is used below; confirm. *Resolved: decision A2.*
- **The screenshot:** the silhouette should "match the atmosphere of the supplied FogLurker screenshot", but no
  screenshot has been attached to these plans yet. It needs supplying. *Resolved: decision A3.*
- **Recipe secrecy:** a recipe kept out of the recipe book and viewers is still a data file inside the jar. Without
  obfuscation (ruled out), a determined player can find it by unpacking the jar: "possible through experimentation,
  extremely difficult" is the realistic goal. *Resolved: decision A4.*
- **Older lore to square with the origin story (or keep as in-world rumour):**
  - the Ranger's Logbook ("It wore Tom's face today");
  - the Hunter's Note;
  - the destroyed tower's note "Its weakness...";
  - the Field Journal and Torn Pages;
  - the guide book by HIFI44_2 (its text stays unchanged).

  *Resolved: decision A5.*

**Owner decisions for Part A (18 Dec 2026), final:**
- **A1. Version:** the expansion will be **FogLurker 3.0.0**. The actual version number is not changed until development
  is authorized. (This matches CLAUDE.md: new models make it a MAJOR step. The Christmas release handed out on 24 Dec 2026
  is separate and keeps its own number.)
- **A2. Emergency broadcast:** "END OF TRANSMISSION." with the full stop, and the same formatting across all official
  broadcasts (Part B §6 and the Day of Death broadcasts of Part E).
- **A3. Silhouette reference:** a motionless human silhouette, barely visible within dense nighttime fog; no glowing
  eyes, no exaggerated posture, no jumpscare. The owner will supply the original reference screenshot during
  development.
- **A4. Secret recipe:** accepted that determined players may find the recipe by inspecting the source or the jar. It is
  made exceptionally difficult to discover naturally, never with malicious obfuscation, encryption or external
  executables. The single explicit clue stays exactly as approved (Part B §12).
- **A5. Existing lore:**
  - the Ranger's Logbook, the Hunter's Note, the destroyed tower's note and the Field Journal are kept, reinterpreted as
    observations made after the original FS-19 containment breach;
  - the guide book by HIFI44_2 stays unchanged;
  - existing documents are audited against the canonical timeline during development, and genuine contradictions are
    resolved without needlessly rewriting established lore.

  - **the Torn Pages** (owner, 18 Dec 2026): fragmented excerpts from the Field Journal; both items are kept, and the
    Torn Pages stay consistent with the Field Journal's revised lore.

**Planning is complete (owner, 18 Dec 2026).** No further planning revisions unless the owner explicitly asks for them.

**Planned 3.0.0 feature list: FROZEN (owner, 18 Dec 2026).** The 3.0.0 expansion is exactly what Parts B–G plan, with
every owner decision recorded in this file. Nothing is added to or removed from it without the owner's approval.
Still pending: Dimension ∞'s entry conditions (Part G decisions 5, 12, 21, 30), and the implementation details listed
as pending development. Nothing is implemented until the owner explicitly authorizes it.

**Owner decisions (17 Dec 2026), final:**

| Issue | Decision |
| --- | --- |
| F-002 | Officially deceased. No surviving research logs. |
| FS-19 | Explorable ruins of the original destroyed facility. |
| Existing true form | Rename to Base Form. |
| Original full-power form | Name it Ascended Form. |
| Failed Crucifix banishment | Name the state FRENZIED. |
| Weekly Day of Death | Retain ENRAGED. |

What these settle:
- **The explorable facility:** it is FS-19's ruins. Part B §3 and §5's facility (Levels 0–5, the breach damage, the
  Level 5 chamber and the hidden journal of Part B §12) is FS-19 as players find it today: recovered by Project F.O.G.
  after the breach, then destroyed by the unknown force of F7.
- **The entity states:**
  - **Base Form**: the creature's own body as players meet it now, the weakened manifestation of F5; today's
    "true form" / "real shape".
  - **ENRAGED**: the weekly Day of Death (Part E).
  - **FRENZIED**: the chase after a failed Crucifix banishment; today's "enraged" chase.
  - **Ascended Form**: his original full power (F8, "TRUE FORM" in the owner's text).

  All four are separate mechanics.
- **When the renames happen:** only once development is authorized. Until then the current game, its code, texts and
  READMEs keep their present wording ("true form", "real shape", "enraged").
  - Player-facing text (README, config comments, hallucination and tell descriptions) moves to "Base Form".
  - The Crucifix chase moves to FRENZIED.
  - Existing config keys such as `enragedChaseSeconds` keep working: renamed with the old name still read once,
    following the config's existing update mechanism, so no server's settings are lost.

**Existing systems to build on (not decisions):**
- the grace timer (`FogLurkerSavedData`), which is where the broadcast would trigger;
- the haunting picker and the client-only omen/hallucination system (`brain/Hauntings`, `brain/Visions`,
  `client/Hallucinations`, including the shadow figure);
- the disguise tells and quiet spells (`brain/MimicTells`, `brain/QuietSpells`), the adaptive personality
  (`brain/Adaptation`);
- the accessibility settings and the warning screen (`client/WarningScreen`, `client/AccessibilityScreen`);
- the structure generator with its `story` switch (`tools/structgen`) and the written-book loot already used for
  journals.

The lore bible could be a separate file (e.g. `docs/LORE_BIBLE.md`), started in Phase 0.

---

# Part B — The master plan (owner's text)

## 1. SUBJECT F-001 — CANONICAL BACKSTORY

- [ ] The FogLurker was originally a human mathematical prodigy with an estimated IQ exceeding 180.
- [ ] He possessed the extraordinary ability to perceive four spatial dimensions. This fourth dimension is spatial and is NOT time.
- [ ] He could effortlessly untangle knots, comprehend impossible geometry, perceive hidden spaces and solve extraordinarily complex mathematical problems.
- [ ] His constant perception became overwhelming and interfered with everyday life.
- [ ] He voluntarily joined Project F.O.G., believing its researchers could help him control his abilities and live normally.
- [ ] Instead, the researchers amplified his abilities through experimental procedures.
- [ ] An experiment caused his physical transformation.
- [ ] He retained his original intelligence, memories and human consciousness.
- [ ] He developed extraordinary physical strength, mimicry, shapeshifting and spatial manipulation abilities.
- [ ] His official designation became Subject F-001.
- [ ] He was transferred to the deepest and most secure containment chamber.
- [ ] He eventually escaped containment.
- [ ] He remains uncontained to this day.

Do not portray his distress or intelligence alone as the reason for his hostility. Connect his transformation and
dangerous abilities to the fictional experiments.

## 2. PROJECT F.O.G. ORGANIZATION

- [ ] Establish Project F.O.G. as an original secret research and containment organization.
- [ ] Create its own logo, visual identity, personnel, terminology and classification systems.
- [ ] Introduce multiple fictional researchers with individual personalities and perspectives.
- [ ] Establish that Subject F-001 was not the facility's only anomaly.
- [ ] Introduce evidence that other research facilities remain operational.
- [ ] Maintain uncertainty over the organization's current intentions.
- [ ] Create a complete internal lore bible and chronological timeline.

The organization may take inspiration from containment horror as a genre, but must have its own original identity
rather than copying SCP Foundation content.

## 3. MULTILEVEL UNDERGROUND CONTAINMENT FACILITY

### Level 0 — Surface Research Outpost

- [ ] Administrative offices.
- [ ] Security checkpoints.
- [ ] Abandoned equipment.
- [ ] Underground facility entrance.

### Level 1 — Low-Risk Containment

- [ ] Minor anomalies.
- [ ] Unidentified objects.
- [ ] Basic research rooms.
- [ ] Initial classified documents.

### Level 2 — Biological Research

- [ ] Laboratories.
- [ ] Observation chambers.
- [ ] Experimental equipment.
- [ ] Biological anomalies.
- [ ] Research archives.

### Level 3 — High-Risk Containment

- [ ] Dangerous original anomalies.
- [ ] Reinforced containment cells.
- [ ] Damaged security systems.
- [ ] Evidence of containment failures.

### Level 4 — Restricted Experiments

- [ ] Cognitive enhancement laboratories.
- [ ] Dimensional research.
- [ ] Failed experiments.
- [ ] Classified records concerning Subject F-001.

### Level 5 — Maximum-Security Containment

- [ ] Subject F-001's original containment chamber.
- [ ] Extensive structural damage.
- [ ] Broken containment systems.
- [ ] An empty central chamber.
- [ ] Final research documents.
- [ ] The only explicit secret-ending clue.

## 4. FACILITY MECHANICS

- [ ] Custom reinforced metal blocks.
- [ ] Animated metal blast doors.
- [ ] Security keycards with clearance levels 1–5.
- [ ] Fictional biometric authentication terminals.
- [ ] Functional security cameras.
- [ ] Security control rooms.
- [ ] Backup power generators.
- [ ] Emergency lighting.
- [ ] Lockdown systems.
- [ ] Interactive computer terminals.
- [ ] Research documents.
- [ ] Original laboratory equipment.
- [ ] Optional environmental puzzles.
- [ ] Original models, textures, animations and sounds.

Ensure players cannot permanently trap themselves inside generated facilities.

## 5. CONTAINMENT BREACH — ENVIRONMENTAL STORYTELLING

The facility was not simply abandoned. Subject F-001 overcame every containment response directed against him.

- [ ] Generate enormous irregular holes through reinforced walls.
- [ ] Make structural damage appear far beyond ordinary human capabilities.
- [ ] Include bent and displaced blast doors.
- [ ] Include destroyed fictional security robots.
- [ ] Include damaged containment chambers belonging to other anomalies.
- [ ] Include abandoned equipment and non-graphic evidence of confrontations.
- [ ] Establish that Project F.O.G. deployed other powerful anomalies against Subject F-001.
- [ ] Establish that none successfully stopped him.
- [ ] Reveal his immense physical and dimensional capabilities through environmental evidence.
- [ ] Keep the actual confrontation largely unseen.

Example terminal entry:

```
CONTAINMENT RESPONSE: FAILED

ADDITIONAL ANOMALIES DEPLOYED

ALL COUNTERMEASURES FAILED

SUBJECT F-001 REMAINS UNCONTAINED
```

The player should gradually understand that the FogLurker escaped despite the facility's strongest containment
measures.

## 6. NATIONWIDE EMERGENCY BROADCAST

Trigger a server-wide, fictional emergency broadcast immediately after the initial grace period expires.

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

END OF TRANSMISSION.
```

### Requirements

- [ ] Display the broadcast through Minecraft chat.
- [ ] Deliver it simultaneously to all applicable players.
- [ ] Create an original emergency alert sound.
- [ ] Use distinctive emergency text formatting.
- [ ] Introduce an unsettling period of silence afterward.
- [ ] Prevent accidental duplicate broadcasts.
- [ ] Persist broadcast progression across restarts.
- [ ] Respect all sound and accessibility settings.
- [ ] Keep the broadcast clearly within the fictional Minecraft experience.

## 7. FOUR-DIMENSIONAL ANOMALIES

Connect the FogLurker's abilities directly to his original spatial perception and subsequent transformation.

- [ ] Impossible corridors that loop back into themselves.
- [ ] Buildings whose interiors appear larger than their exteriors.
- [ ] Temporary spatial distortions.
- [ ] Doors that appear to lead somewhere unexpected.
- [ ] Rooms that appear different upon returning.
- [ ] Objects observed from impossible perspectives.
- [ ] Unexplained entrances and exits.
- [ ] Optional mathematical puzzles.
- [ ] Hallucinations connected to dimensional anomalies.

Avoid permanently damaging player-built structures. Keep temporary illusions distinguishable from actual world
modifications internally.

Consider leaving it ambiguous whether the FogLurker truly shapeshifts or whether its disguises are different
three-dimensional projections of a four-dimensional being.

## 8. MATHEMATICAL ENCOUNTERS

- [ ] Occasionally have the FogLurker leave mathematical books for players.
- [ ] Include genuinely correct, complex mathematical equations.
- [ ] Include solved problems involving higher-dimensional geometry.
- [ ] Include diagrams of unusual spatial concepts.
- [ ] Include an exceptionally rare 50-page book filled with accurate digits of π.
- [ ] Generate π digits algorithmically rather than inventing random numbers.
- [ ] Introduce an unfinished equation that gradually develops across multiple encounters or updates.
- [ ] Include occasional handwritten personal notes.
- [ ] Establish mathematics as a familiar activity that helps Subject F-001 manage his overwhelming perception.

These encounters should be rare, mysterious and non-hostile.

## 9. REMNANTS OF HIS HUMANITY

- [ ] Rare sightings of a motionless human silhouette standing within dense nighttime fog.
- [ ] Match the atmosphere of the supplied FogLurker screenshot.
- [ ] Have the silhouette disappear when approached.
- [ ] No attack, chase, damage or jumpscare during these sightings.
- [ ] Occasionally leave ordinary belongings from his former human life.
- [ ] Introduce rare moments of recognizable human behavior.
- [ ] Gradually reveal that the FogLurker still remembers aspects of his original identity.
- [ ] Never explain every encounter directly.

The player should discover that there is more to this entity than its monstrous appearance.

## 10. PSYCHOLOGICAL HORROR EXPANSION

- [ ] Imperfect impersonations with subtle behavioral inconsistencies.
- [ ] Unpredictable periods of inactivity.
- [ ] Adaptive entity behavior.
- [ ] Non-damaging hallucinations.
- [ ] False footsteps.
- [ ] Motionless shadow figures.
- [ ] Temporary visual illusions.
- [ ] Fictional in-game multiplayer messages.
- [ ] Contradictory Project F.O.G. communications.
- [ ] Rare encounters without attacks.
- [ ] Increasingly sophisticated environmental storytelling.

Respect player consent and privacy. Do not impersonate real external communications or access unrelated personal
information.

(Already in the game from the 17 Dec overhaul, so most of these extend existing systems:
- imperfect impersonations (`MimicTells`);
- inactivity (`QuietSpells`);
- adaptive behaviour (`Adaptation`);
- hallucinations, false footsteps, shadow figures and visual illusions (`Visions`/`Hallucinations`);
- fictional multiplayer messages (false multiplayer events);
- storytelling places (abandoned shelter, sighting post).

New here: contradictory F.O.G. communications, and the rare encounters without attacks tied to the lore.)

## 11. CLASSIFIED DOCUMENTATION

Create collectible lore covering:

- [ ] Subject F-001's childhood.
- [ ] His mathematical achievements.
- [ ] His unusual dimensional perception.
- [ ] Voluntary recruitment records.
- [ ] Experimental proposals.
- [ ] Experiment progress.
- [ ] Unexpected transformation.
- [ ] Researcher disagreements.
- [ ] Containment procedures.
- [ ] Other original anomalies.
- [ ] Failed containment responses.
- [ ] Facility abandonment.
- [ ] Continued recovery attempts.
- [ ] Present-day Project F.O.G. activity.

Distribute documents throughout multiple locations. Avoid revealing the entire story in one place.

## 12. SECRET ENDING — RESTORATION

Introduce an extremely hidden secret ending that allows Subject F-001 to regain his human form.

### Discovery

- [ ] Introduce a concealed experimental reversal potion.
- [ ] Use obscure fictional ingredients and in-game conditions.
- [ ] Do not display its recipe in the recipe book or recipe-viewing interfaces.
- [ ] Do not mention the potion in public descriptions.
- [ ] Do not mention it in changelogs.
- [ ] Do not reveal it through visible advancements or ordinary quest markers.
- [ ] Make discovery through experimentation possible without requiring source-code inspection.
- [ ] Do not use suspicious obfuscation, remote code or external executables to conceal it.

### The only explicit clue

The final page of a hidden research journal inside Level 5 must contain exactly:

```
you may be able to help him.

good. luck.
```

Do not add further explicit clues about the potion, its ingredients or its recipe.

### Ending sequence

- [ ] Applying the correct potion to the FogLurker triggers a unique restoration sequence.
- [ ] Subject F-001 gradually returns to his original human form.
- [ ] His overwhelming dimensional perception stabilizes.
- [ ] The fog gradually clears.
- [ ] Include an original musical or atmospheric ending sequence.

Proposed final dialogue:

```
Three dimensions...

It's finally quiet.

Thank you.
```

- [ ] Subject F-001 peacefully departs.
- [ ] Permanently stop hostile FogLurker encounters in the completed world.
- [ ] Persist completion across restarts.
- [ ] Ensure multiplayer consistency.
- [ ] Allow administrators to intentionally reset the storyline.
- [ ] Never make ordinary survival gameplay dependent on discovering this ending.

## 13. ONGOING LORE DEVELOPMENT

Project F.O.G. should become a continually evolving fictional universe.

- [ ] Advance the storyline with future major updates.
- [ ] Add dated research documents.
- [ ] Introduce new research facilities.
- [ ] Introduce additional original anomalies.
- [ ] Establish ongoing containment and recovery operations.
- [ ] Introduce discoveries that change the interpretation of previous lore.
- [ ] Hide connections between different updates.
- [ ] Encourage community theories without revealing every answer.
- [ ] Maintain a canonical lore bible.
- [ ] Prevent contradictions between releases.
- [ ] Allow the fictional storyline to progress alongside real-world release dates.

## 14. ACCESSIBILITY AND SAFETY

- [ ] Preserve the existing photosensitivity, loud-sound and jumpscare warning screen.
- [ ] Preserve Continue and Leave options.
- [ ] Provide reduced-glitch and flashing-disabled modes.
- [ ] Provide adjustable sound volume and screen shake.
- [ ] Allow hallucinations to be independently disabled.
- [ ] Keep essential story information accessible without intense effects.
- [ ] Ensure selecting Leave safely exits without triggering an encounter.

(Already in the game: the warning screen with Continue, Leave and Accessibility settings, reduced glitch, flashing
effects, jumpscare and overall volume, screen shake, sudden loud sounds and hallucinations. Each new effect must
honour them.)

## 15. TECHNICAL REQUIREMENTS

- [ ] Prioritize Forge 1.20.1.
- [ ] Port to Fabric 1.21.1 after validation.
- [ ] Preserve existing features and configurations.
- [ ] Preserve existing world compatibility.
- [ ] Make the entire storyline optional.
- [ ] Optimize structure generation.
- [ ] Prevent unnecessary per-tick processing.
- [ ] Prevent memory and entity leaks.
- [ ] Ensure dedicated server stability.
- [ ] Use original or properly authorized assets.
- [ ] Keep player information private.
- [ ] Avoid new mod compatibility integrations.
- [ ] Thoroughly test all future implementations.

---

# Part C — Carried over from the earlier plans (not already in Part B)

## C1. Lore details from the earlier plans

- [ ] He gradually learned to imitate researchers, including their appearance, voices and behavior.
- [ ] His whereabouts remain unknown to this day.
- [ ] Reveal the story gradually through research logs, terminals and environmental storytelling.
- [ ] Do not reveal his complete identity immediately. Allow players to piece together the story.
- [ ] Give research documents chronological dates.
- [ ] Include recurring fictional researchers and organizations.
- [ ] Update the storyline to reflect discoveries and events occurring in the present day.
- [ ] Include hidden clues, optional mysteries and opportunities for community theories.
- [ ] Keep a separate lore bible to prevent contradictions between updates.

### Connect existing gameplay to the lore

- [ ] Adaptive intelligence originates from his exceptional human intellect.
- [ ] Shapeshifting originates from biological experiments.
- [ ] Voice and chat mimicry originate from his enhanced memory and observational abilities.
- [ ] Hallucinations originate from an unexpected experimental side effect.
- [ ] Climbing, leaping and physical strength originate from his transformation.
- [ ] Imperfect disguises occur because he is still learning to replicate human behavior.

## C2. Central unanswered mysteries

- [ ] Did Subject F-001 voluntarily participate in the experiments? *(The canonical backstory says yes; in the game it
  stays something players piece together.)*
- [ ] Does he remember his original human life?
- [ ] Can his transformation be reversed?
- [ ] Why does he continue impersonating humans?
- [ ] Is Project F.O.G. still operational?
- [ ] Were the other contained anomalies created through similar experiments?
- [ ] Was his escape truly accidental?

Do not resolve every mystery in a single update.

## C3. Creative direction

- Maintain an original identity separate from the SCP universe.
- Prioritize psychological horror, mystery and atmosphere.
- Keep the lore optional for ordinary survival players.
- Avoid excessive exposition.
- Preserve all existing gameplay mechanics.
- Consider this expansion a potential future major release.

## C4. Further items for documents, the facility and encounters

- [ ] Research documents **and audio logs** (facility mechanics, first plan).
- [ ] Original anomalous creatures (first plan).
- [ ] Optional story progression (first plan).
- [ ] Custom laboratory blocks and decorations (first plan).
- [ ] Mathematical encounters: keep them atmospheric and non-hostile; make them exceptionally rare and avoid
  repetitive appearances.
- [ ] Silhouette: avoid loud jumpscares or flashing effects; never explicitly explain the silhouette's identity.
- [ ] Classified documents also covering:
  - original human identity records (with his name redacted: per the Part D decision, the name appears only in the
    childhood home);
  - research papers;
  - recruitment documents;
  - behavioral observations;
  - researcher correspondence;
  - security authentication records;
  - containment failure reports;
  - emergency evacuation notices;
  - unsuccessful recovery operation reports.

## C5. Secret ending details from the earlier plan

- [ ] Do not mention the potion in public documentation, descriptions, advancements or ordinary research logs.
- [ ] Make its discovery require experimentation with obscure in-game conditions and ingredients.
- [ ] Create an original transformation animation and ending sequence.
- [ ] Have Subject F-001 briefly acknowledge the player before departing.
- [ ] The clue "you may be able to help him. / good. luck." must remain the only explicit clue that a restoration
  ending exists, placed on the final page of a hidden research journal in the deepest containment level.
- [ ] Avoid obvious spoilers in player-facing commands, menus and achievements.
- [ ] Preserve accessibility settings throughout every encounter and ending sequence.
- [ ] Maintain consistency with the Project F.O.G. lore bible.

---

# Part D — Additional lore and environmental expansion (owner's text, appended 17 Dec 2026)

**Where these fit in the phases of Part A (a note, not a change to Part A):**

| Section | Phase | Depends on |
| --- | --- | --- |
| D1 Active outposts | 7 (with the other facilities) | 4 facility blocks, 2 documents |
| D2 Conflicting documents | 2 (document system) | 0 lore bible (who believed what) |
| D3 Childhood home + its encounter | 3 (remnants of his humanity) | 0, 2 (books, letters), structure generator |
| D4 Missing personnel | 2 and 5 | 2; camera "recordings" need 4 (terminals/cameras) |
| D5 Dimensional artifacts | 6 (four-dimensional anomalies) | 6 |
| D6 Corrupted archives | 2, later | 2 (needs canonical versions to vary from) |
| D7 Earlier restoration attempts | 2 | must be checked against Part B §12 so no clue slips in |
| D8 Post-ending world | 8 (secret ending) | 8 |
| D9 Soundtrack | alongside 1, 3, 5 and 8 | each theme with the phase it belongs to |

**Owner decisions for Part D (17 Dec 2026), final:**
1. **Real name (D3):** revealed exclusively inside his extremely rare childhood home. Everywhere else (documents,
   broadcasts, terminals, encounters, the secret ending) he is referred to only as **Subject F-001**. *Widened by Part G
   decision 1: the name may also appear in the house's recreation inside the childhood memory dimension; every other
   identity record has it redacted.*
2. **Corrupted archives (D6):** the original documents are preserved. Players can collect contradictory versions and
   compare them to uncover the inconsistencies.
3. **Soundtrack (D9):** original recurring musical motifs for:
   - his human past;
   - the experiments;
   - the containment breach;
   - the ENRAGED state (Part E);
   - the ASCENDED FORM (Part F8);
   - the secret ending.

**Notes for implementation (not decisions):**
- **D3:** this fits Part C1, "do not reveal his complete identity immediately". Every other text, including the
  restoration ending, must be checked so the name never appears outside the house (and its recreation in the memory
  dimension, Part G decision 1).
- **D6:** "Never modify unrelated player books" means only the mod's own documents may change. The contradictory
  versions are separate copies made from the canonical text, never written over the original or over a player's copy,
  so the original can always be found and compared.
- **D9:** original music is a new kind of asset for the project. The current chase music and sound effects were made or
  supplied separately, so how the motifs are composed or supplied is still for the owner to decide. "Recurring" means
  each motif returns in later themes (for example the human-past motif inside the secret ending). *Resolved (Part G,
  decision 10): the owner supplies original `.ogg` files; the six motifs already rendered (D9 status) are preserved, and
  no placeholder music is made.*

## D1. Active Project F.O.G. Outposts

- [ ] Generate rare operational research outposts separate from the abandoned main facility.
- [ ] Include monitoring equipment, research terminals and observation stations.
- [ ] Reveal that Project F.O.G. continues studying Subject F-001 following his escape.
- [ ] Include records of recent sightings and unsuccessful recovery operations.
- [ ] Maintain uncertainty over the organization's intentions.

## D2. Conflicting Research Documents

- [ ] Introduce researchers with different opinions regarding Subject F-001.
- [ ] Some genuinely wanted to help him.
- [ ] Others wanted to exploit his extraordinary abilities.
- [ ] Include contradictory experiment reports, correspondence and personal journals.
- [ ] Allow players to develop their own interpretation of what happened.

## D3. Subject F-001's Childhood Home

Generate an exceptionally rare abandoned house containing:

- [ ] Mathematical competition trophies.
- [ ] Original fictional childhood photographs.
- [ ] Old mathematical textbooks.
- [ ] Chalkboards covered in correctly solved equations.
- [ ] Personal belongings.
- [ ] Childhood journals describing his extraordinary spatial perception.
- [ ] An acceptance letter from Project F.O.G.
- [ ] Documents revealing his original human name.

### Unique encounter

- [ ] Occasionally have the FogLurker visit his childhood home.
- [ ] He stands outside and silently looks through a window.
- [ ] He does not stalk, chase or attack players during this particular encounter.
- [ ] He occasionally enters his former bedroom or study.
- [ ] He may leave behind a mathematical book.
- [ ] He eventually disappears into the fog.

This encounter should communicate that Subject F-001 retains memories of his former human life without explicitly
explaining his emotions.

## D4. Missing Personnel Mysteries

- [ ] Introduce classified missing-personnel records using fictional identities.
- [ ] Include contradictory reports of the same researcher appearing in different locations.
- [ ] Include fictional security camera recordings showing impossible events.
- [ ] Suggest that impersonation began long before the containment breach was discovered.

## D5. Dimensional Artifacts

- [ ] Introduce original anomalous objects connected to four-dimensional space.
- [ ] Books containing impossible diagrams.
- [ ] Objects whose apparent shape changes when viewed from different angles.
- [ ] Cubes with unusual internal geometry.
- [ ] Mathematical instruments created by Subject F-001.
- [ ] Experimental equipment that detects temporary dimensional anomalies.

Avoid unnecessary performance overhead and permanent modifications to player structures.

## D6. Corrupted Archives

- [ ] Allow selected fictional research documents to appear different during later encounters.
- [ ] Introduce contradictory dates, missing entries and altered fictional personnel records.
- [ ] Preserve the canonical versions internally.
- [ ] Never modify unrelated player books, real files or external documents.

## D7. Earlier Restoration Attempts

- [ ] Include vague evidence that researchers investigated reversing Subject F-001's transformation.
- [ ] Do not reveal whether those attempts succeeded.
- [ ] Do not mention the secret potion, ingredients, recipe or activation conditions.
- [ ] Preserve the existing journal message as the only explicit clue to the secret ending:

```
you may be able to help him.

good. luck.
```

## D8. Post-Ending World

Following successful restoration:

- [ ] Permanently disable hostile FogLurker encounters in the completed world.
- [ ] Allow rare peaceful environmental changes.
- [ ] Gradually restore a less threatening atmosphere.
- [ ] Preserve all discovered research documents.
- [ ] Allow players to continue exploring the world normally.
- [ ] Maintain ending progression across restarts.

Do not undermine the ending by automatically returning Subject F-001 to his monstrous form.

## D9. Original Dynamic Soundtrack

- [ ] Create an original musical theme representing the FogLurker.
- [ ] Create a quieter variation representing his former humanity.
- [ ] Create an atmospheric Project F.O.G. facility theme.
- [ ] Introduce subtle musical motifs during important lore encounters.
- [ ] Create a unique restoration-ending composition.
- [ ] Respect all audio and accessibility configurations.
- [ ] Avoid copyrighted melodies or unauthorized audio assets.

**Status (17 Dec 2026):** the six recurring motifs from the Part D decisions (human past, experiments, containment
breach, ENRAGED, ASCENDED FORM, secret ending) were synthesized in code from one shared theme and rendered by the
owner. They are stored in `tools/soundtrack/` (scripts and `renders/`), **not** in the mod's assets or jars. Wiring them
into the game waits for authorization, like the rest of this plan.

### Strict execution rules for Part D (as given)

Only append these concepts to this file. Do not implement features, generate assets, modify source code, change version
numbers, build, port or publish anything. Wait for explicit authorization from the project owner before beginning
development.

---

# Part E — The Day of Death (owner's text, appended 17 Dec 2026)

**Where it fits in the phases of Part A (a note, not a change to Part A):** a phase of its own after Phase 1 (the
broadcast) and Phase 3 (hallucinations and silhouettes). Its Day 49 encounter and facility warnings come after Phase 5.
Its soundtrack goes with Part D9; switching it off after the ending goes with Phase 8.

**Owner decisions for Part E (17 Dec 2026), final:**

1. **Naming:**
   - Existing native creature appearance: **BASE FORM**.
   - Failed Crucifix banishment state: **FRENZIED**.
   - Weekly Day of Death state: **ENRAGED**.
   - Original full-power manifestation: **ASCENDED FORM**.
2. **Scheduling:**
   - Day 7 means the seventh playable Minecraft day, counting the starting day as day 1.
   - Start at midnight on days 7, 14, 21, 28, etc.
   - End at midday the following morning.
   - Duration: 12,000 ticks.

   In Minecraft's own count (which starts at 0), day N is day index N − 1. The first Day of Death runs from day time
   6 × 24000 + 18000 = **162,000** to **174,000** (midday of day 8). Then every 7 × 24000 = 168,000 ticks: day 14 at
   330,000, day 21 at 498,000, and so on.
3. **Sleeping:**
   - Prevent sleep from skipping an active Day of Death.
   - Preserve all existing sleep mechanics outside the event, including sleeping early skipping a visit night, which the
     owner asked to keep.
4. **Event priority:**
   - ASCENDED FORM takes priority over ENRAGED.
   - ENRAGED overrides ordinary midnight encounters and quiet periods: no midnight event that night, and a quiet spell
     does not stop it.
   - FRENZIED can occur during ENRAGED without stacking duplicate stat multipliers: one multiplier per stat, the
     higher of the two.
   - Keep Santa's FURIOUS mechanics independent and prevent unintended multiplier stacking.
5. **Difficulty:**
   - Preserve existing difficulty selections.
   - Apply configurable Day of Death modifiers.
   - Reduce Crucifix effectiveness without automatically making it useless.
   - Balance difficulty during future testing.
6. **Daylight:**
   - Allow hostile encounters throughout the active event, including after sunrise.
   - Restore normal daylight behavior at midday (when the event ends, matching E9).
7. **Time commands:**
   - Persist each occurrence using a unique event number.
   - Prevent duplicate events after time changes or restarts.
   - Handle skipped events without triggering multiple broadcasts.

**Still for implementation (notes, not decisions):**
- **Event numbers (7):** occurrence n covers days 7n, so its number follows from game time; saving the last number held
  works like the night schedule's `nightVisited` record. A `/time set` or `/time add` that jumps over several
  occurrences leaves the skipped ones unheld, with no broadcast for them; a jump into the middle of one starts it once,
  with a single broadcast.
- **Where the time is held still** (daylight cycle off), the count follows game time, as the quiet spells already do.
- **The stacking rule (4) needs care:** FURIOUS already makes the creature 3× as fast and kill in one hit, and the
  difficulty modes and naughty-or-nice steps change speed and damage too. "No unintended stacking" means one cap per
  stat across all of them, set in balancing.

## E1. Lore

The Day of Death commemorates the experiment that transformed Subject F-001 from a human into the FogLurker.

It represents the day he lost his humanity.

Every Minecraft week, his extraordinary dimensional abilities become unstable, causing him to enter an exceptionally
aggressive state known as ENRAGED.

## E2. Event scheduling

- [ ] Occurs every seven Minecraft days: days 7, 14, 21, 28, 35, etc.
- [ ] Begins at midnight (18,000 ticks).
- [ ] Ends at midday the following morning (6,000 ticks).
- [ ] Duration: 12,000 ticks, equivalent to 10 real-life minutes at 20 TPS.
- [ ] Repeats every 140 real-life minutes under normal conditions.
- [ ] Cannot occur during the initial grace period.
- [ ] Sleeping cannot skip the event.
- [ ] Persist event progression across server restarts.
- [ ] Prevent duplicated events caused by time changes.

## E3. Pre-event warnings

Gradually introduce warning signs before midnight:

- [ ] Increasingly dense fog.
- [ ] Unusual environmental sounds.
- [ ] Occasional distant silhouettes.
- [ ] Abnormal activity inside Project F.O.G. facilities.
- [ ] Flickering laboratory lights.
- [ ] Emergency radio transmissions.

## E4. Emergency broadcast

At midnight, broadcast the following message to all players:

```
PROJECT F.O.G.

WARNING: EXTREME ANOMALOUS ACTIVITY

Today marks the anniversary of Experiment 017.

Subject F-001 has entered an ENRAGED state.

Existing containment measures may be ineffective.

Daylight will not guarantee your safety.

Remain cautious.

END OF TRANSMISSION.
```

## E5. ENRAGED state

- [ ] Increased movement speed.
- [ ] Increased physical strength.
- [ ] Increased encounter frequency.
- [ ] Enhanced climbing and leaping abilities.
- [ ] More persistent pursuit.
- [ ] Reduced effectiveness of crucifixes.
- [ ] Unpredictable disguises and transformations.
- [ ] Exclusive original animations.
- [ ] Exclusive sound effects.
- [ ] Distinctive visual appearance.
- [ ] Daylight no longer prevents hostile encounters during the event.
- [ ] Ensure encounters remain challenging but survivable.

Determine exact difficulty multipliers during future balancing and testing.

## E6. Dimensional instability

During the event, introduce rare anomalies connected to his four-dimensional perception:

- [ ] Distorted environments.
- [ ] Impossible shadows.
- [ ] Temporary spatial illusions.
- [ ] Unexplained silhouettes.
- [ ] Hallucinations of Project F.O.G. equipment.
- [ ] Brief, non-graphic memories of Experiment 017.

These effects must not permanently damage player-built structures.

## E7. Original soundtrack

- [ ] Create an original Day of Death musical theme.
- [ ] Gradually introduce musical elements before midnight.
- [ ] Intensify the soundtrack during hostile encounters.
- [ ] Introduce a quieter aftermath theme at midday.
- [ ] Respect all audio and accessibility settings.

## E8. Special event — Day 49

The seventh occurrence of the Day of Death should feature a unique encounter rather than simply increased difficulty.

Broadcast:

```
PROJECT F.O.G.

We have detected a significant dimensional disturbance.

This time, something is different.
```

- [ ] Introduce exclusive encounters.
- [ ] Introduce new environmental anomalies.
- [ ] Reveal additional classified lore.
- [ ] Create an exceptionally memorable atmosphere.
- [ ] Do not reveal or hint at the secret restoration potion.

## E9. Aftermath

At midday:

- [ ] End the ENRAGED state.
- [ ] Restore normal difficulty and creature behavior.
- [ ] Gradually reduce fog density.
- [ ] Introduce a temporary period of reduced hostility.
- [ ] Restore normal crucifix effectiveness.
- [ ] Occasionally leave behind mathematical books or other lore-related objects.

## E10. Configuration and technical requirements

- [ ] Enable or disable the entire event.
- [ ] Configurable event frequency, duration and difficulty.
- [ ] Respect existing photosensitivity and jumpscare settings.
- [ ] Support singleplayer and dedicated servers.
- [ ] Synchronize event progression between players.
- [ ] Ensure compatibility with existing difficulty modes.
- [ ] Permanently disable the event after completing the secret restoration ending.
- [ ] Optimize performance and prevent overlapping encounters.

### Strict execution rules for Part E (as given)

Only document this feature in this file. Do not implement code, generate assets, modify configurations, change version
numbers, build, port or publish anything. Wait for explicit authorization from the project owner before beginning
development.

---

# Part F — Classified hierarchy, FS-19 and anomaly expansion (owner's text, appended 17 Dec 2026)

**Where these fit in the phases of Part A (a note, not a change to Part A):**

| Section | Phase | Depends on |
| --- | --- | --- |
| F1 FO-5 Council, F9 mysteries | 0 (lore bible, timeline, organization) | — |
| F2 Clearance hierarchy | 0 (terminology), then 4 (keycards, terminals) | 0 |
| F3 FO-5 restricted sector | 5 (facility), late; FO-5-5 cards as rare loot | 4, 5 |
| F4 F-∞, F6 F-002 | 0 (lore), 2 (classified records), 5 (evidence in the ruins) | 0, 2 |
| F5 F-001's current condition | 0 (lore); the game's creature is already this "weakened" form | 0 |
| F7 FS-19 incident | 0 (timeline), 5 (ruins and breach storytelling, Part B §5) | 0, 4, 5 |
| F8 True form ascension | a late endgame phase of its own, after 7 (original anomalies) | 7; a new model |
| F10 Requirements | cross-cutting | — |

**What this changes or refines in the earlier parts (notes, not decisions):**
- **Clearance levels:** Part B §4's "keycards with clearance levels 1–5" become the hierarchy in F2 (FO-5-1…5, FD, FST,
  FS and FSA cards).
- **F-002 "awaiting arrival":** F6 supersedes this, but no earlier part of this file describes F-002 at all. F6 simply
  becomes the canon.
- **Timeline:** F-001 escaped over 50 years before the present storyline (F7). The lore bible's timeline (Phase 0) should
  date every document against that. Part B §13 also asks for the story to move with real release dates.
- **Which facility the player explores:** Part B §3 and §5 describe an abandoned main facility with the breach damage,
  Level 5 and the hidden journal. F7 says FS-19 was recovered and later destroyed. Decide whether the explorable facility
  is FS-19's ruins or a different site; the Level 5 journal must stay where Part B §12 puts it either way.
- **Naming (owner decision, 17 Dec 2026, final):**
  - **BASE FORM**: the existing native creature appearance (today "true form" / "real shape": the crawler / big form,
    the hallucinated "glimpse of its true form", the true-shadow tell). It is F8's "Normal" state.
  - **FRENZIED**: the failed Crucifix banishment chase.
  - **ENRAGED**: the weekly Day of Death.
  - **ASCENDED FORM**: the original full-power manifestation, F8's "TRUE FORM".

  F8's state table reads Normal = BASE FORM, ENRAGED, TRUE FORM = ASCENDED FORM, with FRENZIED as a fourth, separate
  state. The renames in code and player-facing text happen only once development is authorized (see Part A).
- **Priority (owner decision):** ASCENDED FORM takes priority over ENRAGED. ENRAGED overrides ordinary midnight
  encounters and quiet periods. FRENZIED can occur during ENRAGED without stacking duplicate multipliers. Santa's
  FURIOUS stays independent, with no unintended multiplier stacking (Part E's decisions, 4).
- **Secret ending:** F10 keeps it as it is. Nothing in Part F hints at the potion.

## F1. The FO-5 Council

- [ ] Establish an anonymous council consisting of exactly 13 individuals.
- [ ] Designate council members FO-01 through FO-13.
- [ ] Keep their real names, appearances, locations and backgrounds classified.
- [ ] Establish the council as the highest authority within Project F.O.G.
- [ ] Maintain uncertainty over their intentions and knowledge.
- [ ] Create an original organizational identity inspired by containment horror without copying existing SCP characters or assets.

## F2. Security clearance hierarchy

### FO-5 personnel

| Keycard | Rank |
| --- | --- |
| FO-5-1 | Newbie |
| FO-5-2 | Solid |
| FO-5-3 | Senior |
| FO-5-4 | Professional |
| FO-5-5 | True FO-5 |

Only True FO-5 clearance grants access to the highest classified sectors.

### Other departments

- [ ] FD-1 through FD-5: FogLurker D-Class personnel.
- [ ] FST-1 through FST-5: Official FogLurker security team.
- [ ] FS-1 through FS-5: FogLurker scientists.
- [ ] FSA-(subject number)-1 through 5: Subject-specific access.

Example: FSA-001-5 grants maximum authorized access to Subject F-001 but does not grant access to unrelated subjects or
FO-5 facilities.

All authentication systems must be entirely fictional, in-game systems.

## F3. FO-5 restricted facilities

Create a maximum-security sector accessible exclusively through an FO-5-5 keycard.

- [ ] FO-5 lounge.
- [ ] FO-5 conference room containing exactly 13 seats.
- [ ] FO-5 private offices.
- [ ] FO-5 classified archives.
- [ ] FO-5 observation deck.
- [ ] FO-5 emergency bunker.
- [ ] FO-5 containment control centre.
- [ ] Restricted experimental arenas.
- [ ] Maximum-security containment chambers.

FO-5-5 keycards must be exceptionally rare.

## F4. Subject F-000 / 451208 / F-∞

These identifiers refer to the same mysterious entity.

- [ ] Primary designation: F-000.
- [ ] Alternative designation: F-∞.
- [ ] Classified numerical designation: 451208.
- [ ] Hidden meaning: 4-5-1-20-8 translates to DEATH using alphabetical positions.
- [ ] Origin: UNKNOWN.
- [ ] Appearance: UNKNOWN.
- [ ] Maximum capabilities: UNKNOWN.
- [ ] Threat classification: ∞.
- [ ] Access restricted to FO-5-5 personnel.

### Relationship with F-001

- [ ] F-∞ appears capable of permanently destroying the FogLurker.
- [ ] It deliberately chooses not to.
- [ ] It appears entertained by F-001's existence, regeneration and adaptation.
- [ ] It observes F-001's continued development.
- [ ] Its exact intentions remain unknown.
- [ ] Project F.O.G. cannot reliably control or contain F-∞.
- [ ] Even the FO-5 Council treats it with extreme caution.

Example classified report:

```
Subject F-∞ appears capable of permanently eliminating F-001.

However, it has demonstrated no intention of doing so.

It appears entertained by F-001's continued existence.

We do not contain F-∞.

It tolerates our presence.
```

Do not reveal its complete appearance, origin or capabilities during the initial expansion.

## F5. Subject F-001 — The FogLurker

Preserve his previously established human backstory, voluntary participation in experiments, extraordinary
mathematical intelligence and four-dimensional spatial perception.

### Current condition

- [ ] Establish that the FogLurker currently encountered by players is not in his true form.
- [ ] His current physical manifestation is substantially weaker than his original form.
- [ ] His regenerative capabilities are unknown.
- [ ] His biological, cognitive and dimensional adaptation limits are unknown.
- [ ] He gradually recovers from the FS-19 incident.
- [ ] Do not establish a definitive maximum power level.

## F6. Subject F-002

Supersede previous plans describing F-002 as awaiting arrival.

- [ ] Designation: Subject F-002.
- [ ] Purpose: Destroy Subject F-001.
- [ ] Origin: UNKNOWN.
- [ ] Appearance: UNKNOWN.
- [ ] Abilities: UNKNOWN.
- [ ] Mission outcome: FAILED.
- [ ] Current status: DECEASED.
- [ ] Responsible entity: F-001.
- [ ] No surviving research logs.
- [ ] No surviving surveillance recordings.
- [ ] Do not reveal the confrontation itself.
- [ ] Leave behind only non-graphic environmental evidence and minimal classification records.

F-002 was destined to destroy the FogLurker.

The FogLurker destroyed it instead.

## F7. The FS-19 Incident

FS-19 stands for FogLurker Site-19.

### Canonical chronology

- [ ] Subject F-001 escaped containment over 50 years before the present storyline.
- [ ] During the breach, F-001 manifested his true form.
- [ ] He nearly destroyed FS-19.
- [ ] Multiple containment responses failed.
- [ ] Subject F-002 was deployed against him and was defeated.
- [ ] F-001 sustained severe damage and lost approximately 60–80% of his original body mass.
- [ ] He fled to avoid complete destruction.
- [ ] Project F.O.G. subsequently recovered control of FS-19.
- [ ] FS-19 was later destroyed by an unknown force.
- [ ] The identity of that force remains classified or unknown.
- [ ] Do not confirm whether F-∞ was responsible.

### Environmental storytelling

- [ ] Enormous holes in reinforced structures.
- [ ] Displaced blast doors.
- [ ] Destroyed fictional security equipment.
- [ ] Ruined containment chambers.
- [ ] Corrupted computer records.
- [ ] Evidence of multiple extraordinary confrontations.

Keep the incident largely unseen and avoid graphic imagery.

## F8. True Form — Temporary Ascension

Although F-001 has not fully regenerated, he remains capable of temporarily accessing his original true form.

- [ ] True form is not permanently lost.
- [ ] Temporary manifestation is possible.
- [ ] Trigger requires an exceptionally powerful in-game opponent or extraordinary threat.
- [ ] F-001 has not encountered a sufficiently powerful target in over 50 years.
- [ ] True-form manifestation consumes substantial regenerative energy.
- [ ] The transformation lasts for a limited duration.
- [ ] F-001 eventually returns to his weakened form.
- [ ] Exact capabilities remain classified.
- [ ] Introduce the true form as an exceptionally rare future endgame encounter.

### Distinguish entity states

| State | Description |
| --- | --- |
| Normal | Current weakened physical manifestation. |
| ENRAGED | Aggressive state during the weekly Day of Death. |
| TRUE FORM | Temporary manifestation of his original capabilities. |

ENRAGED and TRUE FORM must remain separate mechanics.

## F9. Long-term lore mysteries

Preserve the following unanswered questions:

- [ ] What destroyed FS-19 after its recovery?
- [ ] What exactly was Subject F-002?
- [ ] Why does F-∞ find F-001 entertaining?
- [ ] What is F-∞?
- [ ] What are F-001's actual regenerative limits?
- [ ] What happens when F-001 fully recovers?
- [ ] What do the 13 council members know that remains undisclosed?

Do not resolve every mystery in a single release.

## F10. Technical and creative requirements

- [ ] Maintain an original fictional universe.
- [ ] Use original entity designs, models, textures, sounds and animations.
- [ ] Preserve the secret restoration ending.
- [ ] Do not reveal the restoration potion or its recipe.
- [ ] Maintain consistency with the existing lore bible.
- [ ] Respect existing accessibility settings.
- [ ] Maintain compatibility with existing worlds.
- [ ] Prioritize Forge 1.20.1 before porting to Fabric 1.21.1.

### Final execution rules for Part F (as given)

Only update this file. Do not write implementation code, generate assets, modify configurations, change version
numbers, build JARs, port features or publish releases. Wait for explicit authorization from the project owner before
beginning implementation.

# Part G — Dimensional anomalies and memory events (owner's text, appended 18 Dec 2026)

**Where these fit in the phases of Part A (a note, not a change to Part A):**

Part G needs one thing no earlier part does: **dimensions the player travels to** (G2, G4, G5, G6). That is new ground
for the mod (today the creature cannot change dimension, and nothing moves a player between dimensions or swaps their
inventory). It is listed here as **Phase 6b, dimension infrastructure**, under Phase 6.

| Section | Phase | Depends on |
| --- | --- | --- |
| G1 Dimensional lore, G8 the early journal | 0 (lore bible, timeline), 2 (the journal as a document) | 0; F4, F7 (canon) |
| **6b Dimension infrastructure** (registration, lazy generation, safe transfers; the Dimensional Anchor, consumed only on a successful return, with a nearest-safe-position and world-spawn fallback and an emergency return independent of it; shared instances for Dimension ∞ and the Fourth Axis, private per-player sessions for the Forgotten World and the Residual, cleaned up after completion, cancellation or expiry; no inventory loss or duplication; multiplayer and dedicated servers; `/fglurk dimension exit` and its button, always available; the 60-minute private-session expiry with a 5-minute warning, paused while disconnected; protected player-state restoration on death in private sessions, ordinary death in shared ones with a recovery route back and replacement of invalidated anchors without duplication; only designated story rewards leave a private session) | 6b, new | 6 (spatial illusions), G9; decisions 6, 7, 13, 14, 22, 23, 29, 31–33 below |
| G5 The Fourth Axis | 6 / 6b (Part B §7's anomalies as a whole place) | 6, 6b, 2 (diagrams), 4 (research equipment) |
| G7 Anomaly catalogue F-003 to F-010 | 7 (original anomalies), with records in 2 and containment in 4–5; exceptionally rare Overworld appearances of selected ones last | 2, 4, 5; F-007 also 6b; decisions 19, 27 (per-anomaly table; Overworld appearances optional and configurable) |
| G6 FS-19: The Residual | after 5 (the real FS-19 ruins exist first, so the differences mean something) | 5, 6b (private per-player sessions), D6 (contradictory versions), F7; an original dialogue interface for the interactive researchers (decisions 18, 26: choices, branches, history, leave at once, optional voice acting, no external AI), which nothing in the mod has yet; subtitles and the owner's own `.ogg` voice recordings when supplied (decision 34; all dialogue works without them); its documents kept only on a successful finish (decision 31) |
| G4 The Forgotten World (memory event) | after 3 (his human appearance) and D3 (the childhood home) | 2 (the lore book), 3, 6b, a safe player-state swap, D3; the Day of Death schedule (Part E, no memory events during it); a saved per-player completion record (decision 8); the existing sleep scares choosing first (decision 15); the night-skip count (decision 16); `/fglurk story reset` with its 30-second click-to-confirm (decisions 17, 25); the lore book and other designated rewards only on a successful finish, an emergency exit never counting as completion (decisions 31, 32); the list of events that block it (decision 24, which needs the Day of Death, midnight event, quiet spells, FRENZIED and ASCENDED FORM to say when they are active) |
| G2 Dimension ∞, G3 F-∞ encounters | late, after 7 and 6b (the rarest place in the game) | 0 (F-∞ canon), 6b, 7; a calm F-001 state like D3's that outranks ENRAGED, FRENZIED and ASCENDED FORM inside Dimension ∞ only (decision 4), so after Parts E and F8; the dimensional HUD (decisions 20, 28, 35: also in the Fourth Axis, selected disturbances, rare F-∞ manifestations and selected ASCENDED FORM encounters, so it also depends on F8; players can turn it off; exact triggers at development); entry conditions pending (decisions 12, 21) |
| G9 Technical and accessibility requirements | cross-cutting, every phase | — |

Soundtrack (G2): new motifs for Dimension ∞, the Fourth Axis and the memory event belong with D9. The six motifs
already rendered and stored in `tools/soundtrack/` stay as they are; the dimensional ambient music will be the owner's own
`.ogg` files (decision 10).

**Possible conflicts with earlier parts (notes, not decisions):**
- **The real name (Part D decision 1):** it is revealed only inside his childhood home. The memory event (G4) recreates
  his childhood, starting in his bedroom. Whether that counts as "inside his childhood home" (so the name may appear
  there) or not (so it stays hidden there too) is open. *Resolved: decision 1.*
- **Sleeping (Part E decision 3 and existing mechanics):** G4 starts from ordinary sleep. Today sleep already carries
  the sleep-paralysis scare, the sleep vision, and sleeping early skipping a visit night (kept on the owner's
  instruction); during the Day of Death sleep is blocked. The memory event must not change any of these, and the order
  between them is open. In multiplayer, a player inside the memory must not block or force the night skip for others.
  *Resolved: decision 2; the order against the sleep scares is settled by decisions 15 and 24 (existing sleep scares and
  mechanics always come first).*
- **His human appearance (Part B §12, Phase 8):** G4 shows his childhood from his own perspective and changes the
  player's appearance. If that appearance is his human form, it is shown before the secret ending's restoration. It must
  give no clue to the potion (F10, G9), and whether it shows his face at all is open. *Resolved: decision 3.*
- **F-001's states (Part F naming, Part E priorities):** in Dimension ∞ he drops all hostility (G3), like the D3 window
  encounter. How this ranks against ENRAGED (Day of Death), FRENZIED and ASCENDED FORM is open; the safe reading is that
  a calm encounter inside Dimension ∞ never starts while any of those is active. *Resolved otherwise: decision 4 (the
  calm encounter outranks them inside Dimension ∞).*
- **FS-19 (Part F decision: explorable ruins of the original):** The Residual (G6) is a second, reconstructed FS-19 with
  deliberate differences. Both must exist without either being called the "true" one; its differences fit Part D6's
  contradictory versions.
- **Part B §7 and D5:** looping corridors, bigger-inside rooms and shifting rooms are planned as Overworld illusions
  there; G5 and F-009 make them places. Both can stay: illusions in the Overworld (never touching player builds), real
  impossible geometry only inside the new dimensions.
- **Numbering:** F-000 (F-∞), F-001 and F-002 are subjects (beings). G7 gives F-003 to F-010 to objects, places and one
  entity. Whether objects share the subjects' series, or the series simply continues, is open (G7 as given continues
  it). *Resolved: decision 9.*
- **Builds:** G9 says Forge 1.20.1 first, then Fabric 1.21.1. The project's CLAUDE.md has NeoForge 1.21.1 as a third
  active build; every change goes to all three. *Resolved: decision 11.*
- **The creature and dimensions today:** the creature cannot change dimension, and `overworldOnly` keeps it in the
  Overworld by default. Its appearances inside the new dimensions would be scripted manifestations, not the normal
  hunting creature.
- **Fictional coordinate distortions (G2, optional):** only what the player is shown may change. Real positions, saves,
  the installation and the operating system are never touched, as G2 says. *Resolved: decision 20 (a separate
  dimensional HUD; the debug screen and the real coordinates are never touched).*

**Owner decisions for Part G (18 Dec 2026), final:**
1. **Subject F-001's real name:** it may appear inside his original childhood home and inside its recreation in the
   childhood memory dimension. Everywhere else he is Subject F-001, and every other identity record has his real name
   redacted. (This widens Part D decision 1 to the recreation; C4's redacted identity records stay redacted.)
2. **Sleeping and memory events:**
   - Preserve all existing sleeping mechanics and sleep-related scares.
   - Preserve the existing rule allowing early sleeping to skip a visit night.
   - Memory events cannot occur during the Day of Death.
   - Memory events must not interfere with multiplayer sleep requirements or force other players to skip the night.
   - Memory events remain independently configurable.
3. **Human appearance:** Subject F-001's original human appearance may be shown during childhood memory sequences. This
   must not reveal the secret restoration ending, potion, ingredients or recipe. The existing single explicit clue to the
   restoration ending is preserved (Part B §12).
4. **Dimension ∞ behaviour priority:** within Dimension ∞, the special calm encounter takes temporary priority over
   ENRAGED, FRENZIED, ASCENDED FORM and ordinary stalking and pursuit behaviour. Outside Dimension ∞ the normal state
   priority system applies again (Part E decision 4, Part F naming). Ongoing event timers are not permanently reset, and
   the FogLurker's behaviour toward players in other dimensions is not altered.
5. **Dimension ∞ entry conditions:** left undecided until development begins. Entry is exceptionally rare, mysterious and
   connected to the dimensional lore. Not implemented or finalized without owner approval.
6. **Guaranteed dimensional exit:** an original item, provisionally named the **Dimensional Anchor**:
   - given automatically on entering a relevant dimension;
   - returns the player to their original safe location;
   - cannot be accidentally lost for good;
   - with a fallback escape mechanism if the normal exit fails;
   - so that no player is ever permanently trapped.
7. **Dimension instances:**
   - Childhood memory dimensions: private, isolated per-player sessions.
   - Dimension ∞: shared between the players on the same server.
   - Players outside these dimensions remain unaffected by dimension-specific encounters.
   - Completed memory sessions are cleaned up (no leftover memory use, entities or loaded chunks).
8. **Childhood memory rarity:**
   - Default: 0.5% per eligible sleep (1 in 200), configurable.
   - Naturally only once per player per world.
   - Completion is saved across restarts, and only marked once the player successfully finishes it.
   - Administrators can reset it on purpose.
9. **Anomaly designations:** F-003 to F-010 stay as given (G7) and are reserved in the canonical lore bible (Phase 0) so
   no later anomaly takes them.
10. **Original soundtrack:** the owner will supply original, externally produced `.ogg` files. The six established
    motifs are preserved, and additional dimensional ambient music is planned. No placeholder music is generated and no
    soundtrack work starts without authorization.
11. **Supported builds:** all three active builds, Forge 1.20.1, Fabric 1.21.1 and NeoForge 1.21.1; Forge 1.20.1 first
    for development and validation, then ported to the other two, following CLAUDE.md.

Also recorded with these decisions: the plan stays reserved until 25 December 2026, and **25 December is not
authorization to begin development**: that waits for the owner's explicit approval.

**Owner decisions for Part G, second set (18 Dec 2026), final** (these settle the earlier open list):

12. **Dimension ∞ entry conditions** (confirms decision 5): exact entry conditions remain undecided until development
    begins; not all of them are disclosed publicly; finalizing the access mechanics needs explicit owner approval.
    *Still pending.*
13. **Dimensional Anchor** (details of decision 6):
    - given automatically on entering a dimension that needs it;
    - consumed only after a successful return;
    - cannot be accidentally destroyed, dropped, traded or duplicated;
    - if the original return position is invalid, the nearest safe position is used; if there is none, the Overworld
      spawn;
    - an emergency return option exists independently of the anchor;
    - no player is ever permanently trapped.
14. **Dimension sharing** (completes decision 7):

    | Dimension | Instance type |
    | --- | --- |
    | Dimension ∞ | Shared |
    | The Fourth Axis | Shared |
    | The Forgotten World | Private per-player session |
    | FS-19: The Residual | Private per-player session |

    Private sessions are cleaned up safely after completion, cancellation or expiry.
15. **Eligible sleeping:** a sleep attempt is eligible for the childhood memory event only when the player successfully
    starts ordinary sleep, the existing sleep scare system has not chosen an encounter, the Day of Death is inactive, no
    conflicting scripted event is active, and the player has not completed the memory sequence before. The 0.5%
    probability stays (decision 8). Existing sleep mechanics and sleep scares take priority.
16. **Multiplayer sleep calculations:** players in a childhood memory count as **absent** from ordinary sleep
    calculations; their absence never prevents the others from skipping the night; entering a memory never advances
    Overworld time; returning players are restored safely whatever the time is.
17. **Administrative reset:** proposed command `/fglurk story reset <player>`:
    - operator-only;
    - explicit confirmation before resetting progression;
    - resets only that player's personal story progression, never other players' or shared world progression;
    - recorded in the server log;
    - any active memory session is ended safely first;
    - world-wide restoration-ending resets stay separate.

    (Note: `/fglurk` is today the players' own command for their voice and chat consent; an operator-only branch under it
    is possible, as other commands of the mod already restrict single branches to operators.)
18. **FS-19 Residual researchers:** original interactive researcher NPCs, each with scripted dialogue and a distinct
    personality. They believe FS-19 is still operational and do not know it was destroyed; they may contradict documents
    found in the real FS-19 ruins and discuss ongoing experiments with Subject F-001; their dialogue gradually stops
    matching established history. Never confirmed whether they are memories, dimensional projections or independently
    existing people; they never reveal the force that destroyed FS-19, nor any further clue to the restoration potion.
    Example:

    ```
    Player: This facility was destroyed decades ago.

    Researcher: That's impossible. You're standing inside it.
    ```
19. **Anomaly distribution:** F-003 to F-010 appear mainly inside containment facilities and dimensional environments;
    selected anomalies may appear naturally in the Overworld, exceptionally rarely. Each keeps its own classification and
    properties; no uncontrolled spawning or performance loss; never any unrelated destructive change to player
    structures.
20. **Coordinate distortion:** an optional, original **dimensional HUD** showing fictional coordinate readings during
    selected anomalous encounters (for example UNKNOWN, ∞, UNDEFINED, or impossible combinations). Actual player
    coordinates are never changed for it, Minecraft's debug screen and genuine coordinate information are never
    interfered with, it is independently configurable, and it respects every accessibility setting.

**Earlier open list, now:** 1 entry conditions → still pending (decision 12); 2 Dimensional Anchor → decision 13;
3 sharing → decision 14; 4 eligible sleep and order against the sleep scares → decision 15; 5 night-skip count →
decision 16; 6 administrative reset → decision 17; 7 Residual researchers → decision 18; 8 anomalies outside the
facility → decision 19; 9 coordinate distortion → decision 20.

**Owner decisions for Part G, third set (18 Dec 2026), final technical decisions:**

21. **Dimension ∞ entry conditions** (confirms decisions 5 and 12): undecided until development begins; explicit owner
    approval required; discovery conditions confidential until the appropriate release. *Still pending.*
22. **Emergency dimensional return:** `/fglurk dimension exit`:
    - available to every player inside a Project F.O.G. dimension, with no operator permission;
    - an equivalent emergency exit button in the dimensional interface;
    - always available, also during scripted encounters;
    - returns the player to their original safe location, or uses the established fallback (decision 13);
    - no item duplication and no inventory loss.
23. **Private session expiration:**
    - default 60 real-life minutes of active participation, configurable;
    - the timer pauses while the player is disconnected;
    - a warning 5 minutes before it runs out;
    - on expiry the player is safely returned, with their original inventory and player state restored;
    - expiry does not count as storyline completion;
    - abandoned instance resources are cleaned up.
24. **Conflicting sleep events:** the childhood memory event cannot trigger during the Day of Death, midnight events,
    existing sleep scares, active FogLurker pursuits, quiet-spell return encounters, FRENZIED or ASCENDED encounters
    involving the player, or other active scripted story sequences. Existing mechanics always take priority over it.
25. **Administrator reset confirmation:** `/fglurk story reset <player>`, then an explicit confirmation: a clickable
    confirmation message in chat that expires after 30 seconds; operator permission for both stages; it shows exactly
    which progression will be reset; it never deletes player inventories, unrelated progression or world data.
26. **Researcher dialogue system:** an original interactive dialogue interface for the researchers in FS-19: The
    Residual: NPC names or classified identifiers, multiple selectable responses, optional branching conversations,
    dialogue history, researcher-specific personalities, optional original voice acting, leaving a conversation at
    once, and no reliance on Gemini or any other external AI service. Researchers first believe FS-19 is still
    operational; their answers grow more contradictory as the player investigates.
27. **Overworld anomaly distribution:**

    | Subject | Overworld appearance |
    | --- | --- |
    | F-003 | Rare |
    | F-004 | Facility exclusive |
    | F-005 | Rare |
    | F-006 | Rare |
    | F-007 | Extremely rare |
    | F-008 | Rare collectible |
    | F-009 | Facility exclusive |
    | F-010 | Extremely rare |

    Overworld encounters stay optional, configurable and performance-friendly.
28. **Dimensional HUD:** shown (when enabled) during Dimension ∞ exploration, Fourth Axis exploration, selected
    dimensional disturbances, rare F-∞ manifestations and selected ASCENDED FORM encounters; never during ordinary
    survival gameplay. It never modifies Minecraft's debug screen, never falsifies genuine server information, and its
    intense visual effects are off when the accessibility settings call for it.
29. **Death within private dimensions:** protected player-state restoration in both The Forgotten World and FS-19: The
    Residual. On death: the session ends or is safely interrupted; the player returns to their original safe location
    with their original inventory, experience and equipment; no item loss or duplication; no storyline completion; items
    collected only inside the private session are not duplicated. Shared dimensions keep ordinary Minecraft death
    mechanics unless separately configured.

**Earlier open list (after decisions 12–20), now:** 1 entry conditions → still pending (decision 21); 2 emergency return →
decision 22; 3 session expiry → decision 23; 4 conflicting events → decision 24; 5 reset confirmation → decision 25;
6 researcher dialogue → decision 26; 7 Overworld anomalies → decision 27; 8 when the HUD shows → decision 28; 9 death in
private sessions → decision 29.

**Owner decisions for Part G, fourth set (18 Dec 2026), final:**

30. **Dimension ∞ entry** (confirms decisions 5, 12 and 21): undecided until development begins; explicit owner
    approval required. *Still pending.*
31. **Private dimension rewards:**
    - ordinary items collected inside private dimensions cannot be brought back;
    - official lore documents, research records and designated storyline rewards can be kept after a successful
      completion;
    - the player's original inventory is preserved;
    - repeated sessions never give duplicate rewards;
    - cancelled or failed sessions give no completion rewards.
32. **Emergency exit progression:** an emergency exit does not count as completion; the player may experience the event
    again naturally; no permanent storyline penalty for leaving early; the player's original state is restored safely.
33. **Shared dimension deaths:**
    - ordinary Minecraft death and item-drop rules, including the keepInventory gamerule;
    - dropped items stay in their dimension;
    - the player respawns by ordinary Minecraft rules;
    - a reliable recovery route back to that dimension is provided;
    - an invalidated Dimensional Anchor is replaced automatically when needed, never duplicated.
34. **Researcher voice acting:** original recordings will be supplied externally as `.ogg` files; all dialogue works
    without voice acting; subtitles are included; audio production stays pending until the owner supplies it; no
    external AI services, and no imitation of real people's voices.
35. **Dimensional HUD triggers:** the exact encounter-specific triggers are finalized during development; the approved
    HUD rules (decisions 20 and 28) stand; players can turn the HUD off independently.

**Previous open list, now:** 1 entry conditions → still pending (decision 30); 2 rewards on a successful finish →
decision 31; 3 emergency exit and progression → decision 32; 4 death in a shared dimension → decision 33; 5 voice
acting → decision 34; 6 HUD triggers → decision 35 (finalized during development).

**Still unresolved (for the owner):**
1. **Dimension ∞'s entry conditions** (decisions 5, 12, 21, 30): pending until development begins, with explicit owner
   approval. Decided together with them, because it changes how rare the place is: what decision 33's "reliable recovery
   route" back to Dimension ∞ looks like after a death there (the Fourth Axis needs one too, but its entry is not
   restricted the same way).

**Pending development (implementation details, per the owner's rule: no further planning decision needed unless one
turns out to affect gameplay, canon or player safety):**
- which items count as "designated storyline rewards" for each private session (decision 31);
- the exact HUD triggers (decision 35) and the "selected" encounters of decision 28;
- how an invalidated anchor is detected and replaced (decision 33), and the form of the recovery route into the Fourth
  Axis;
- the emergency exit button's place in the dimensional interface (decision 22);
- the dialogue interface's layout, history and subtitle presentation (decisions 26, 34).

## G1. Dimensional Lore

- [ ] Establish four-dimensional spatial anomalies as a central component of Project F.O.G.
- [ ] Connect dimensional anomalies to Subject F-001's original human abilities.
- [ ] Preserve the distinction between four spatial dimensions and time.
- [ ] Introduce the possibility that F-001 discovered an unknown presence before joining Project F.O.G.
- [ ] Leave its possible connection to F-∞ unconfirmed.
- [ ] Maintain consistency with the existing canonical timeline.

## G2. Dimension ∞ — The Unobservable

An extraordinarily rare dimension potentially associated with Subject F-000 / 451208 / F-∞.

### Environment

- [ ] No visible sun or moon.
- [ ] No conventional day/night cycle.
- [ ] Vast, seemingly endless landscapes.
- [ ] Floating structures and isolated platforms.
- [ ] Impossible architectural geometry.
- [ ] Corridors that return players to their starting positions.
- [ ] Structures significantly larger internally than externally.
- [ ] Distant silhouettes that remain unreachable.
- [ ] Environment changes when players look away.
- [ ] Localized gravity anomalies.
- [ ] Original atmospheric soundtrack.
- [ ] Unusual environmental sounds.
- [ ] Optional fictional coordinate distortions.

The dimension should feel fundamentally different from the Overworld, Nether and End.

Do not actually corrupt coordinates, save files, Minecraft installations or operating system functionality. Simulate
impossible spatial effects safely within the game.

### Access

- [ ] Make entry exceptionally rare and mysterious.
- [ ] Avoid ordinary craftable portals.
- [ ] Connect potential entry conditions to dimensional disturbances and classified Project F.O.G. research.
- [ ] Do not reveal every access condition publicly.
- [ ] Always provide a reliable escape mechanism.
- [ ] Never permanently trap players.

Exact entry conditions remain pending owner approval.

## G3. F-∞ encounters

- [ ] Never reveal F-∞'s complete physical appearance.
- [ ] Communicate its presence primarily through environmental changes, silhouettes and occasional dialogue.
- [ ] Preserve its unknown origin and capabilities.
- [ ] Establish that Dimension ∞ may be associated with F-∞ without confirming that it is its original home.
- [ ] Do not introduce a conventional F-∞ boss fight.
- [ ] Maintain the established lore that F-∞ appears capable of destroying F-001 but chooses not to because it finds
  him entertaining.

### F-001 encounter inside Dimension ∞

- [ ] FogLurker temporarily abandons his ordinary hostile behavior.
- [ ] He does not disguise himself or pursue the player during this encounter.
- [ ] He stands motionless, observing the distant environment.
- [ ] His behavior suggests caution toward an unidentified presence.

Possible dialogue:

```
[UNKNOWN]: Fifty years.

[UNKNOWN]: And you still haven't reached your potential.

[UNKNOWN]: How entertaining.
```

Leave the speaker's identity technically unconfirmed.

## G4. The Forgotten World — Childhood Dimension

Introduce an exceptionally rare memory event accessible through ordinary sleeping.

### Entry sequence

- [ ] The player goes to sleep normally.
- [ ] Instead of immediately waking in the Overworld, they enter a recreation of Subject F-001's childhood.
- [ ] The player experiences his memories from his original human perspective.
- [ ] Temporarily change the player's appearance and inventory.
- [ ] Preserve the original player state securely.

### Environment and progression

- [ ] Subject F-001's childhood bedroom.
- [ ] Mathematical competition trophies.
- [ ] Textbooks and notebooks.
- [ ] Friendly fictional family NPCs.
- [ ] School classrooms.
- [ ] Optional mathematical puzzles.
- [ ] Early demonstrations of his extraordinary intellectual abilities.
- [ ] Gradually introduce four-dimensional spatial perception.
- [ ] Rooms begin displaying impossible geometry.
- [ ] Objects appear from otherwise inaccessible perspectives.
- [ ] Reveal his growing difficulty controlling this perception.
- [ ] Discover an invitation from Project F.O.G.

The sequence should begin peacefully before becoming increasingly mysterious.

Preserve the established rule that his original human name is revealed exclusively within his childhood home.

### Exit sequence

- [ ] Return the player to their original bed or safe location.
- [ ] Restore their original appearance, inventory, experience and equipment.
- [ ] Leave behind an original lore book containing:

```
That was my life.

Before they changed everything.
```

- [ ] Ensure disconnecting, dying or restarting during the sequence cannot cause inventory loss.
- [ ] Avoid forcing every player to experience the sequence simultaneously.

## G5. The Fourth Axis

A dimension representing an incomplete three-dimensional interpretation of four-dimensional space.

- [ ] Intersecting architectural spaces.
- [ ] Impossible corridors.
- [ ] Unusual spatial relationships.
- [ ] Objects that appear different depending on observation angle.
- [ ] Rooms connected through seemingly impossible pathways.
- [ ] Original higher-dimensional mathematical diagrams.
- [ ] Rare manifestations of F-001.
- [ ] Experimental Project F.O.G. research equipment.

Keep the dimension navigable despite its unusual geometry.

## G6. FS-19: The Residual

Introduce a mysterious reconstruction of FS-19 before its destruction.

- [ ] Reconstructed containment chambers.
- [ ] Operational laboratory equipment.
- [ ] Fictional researcher NPCs.
- [ ] Security terminals containing historical records.
- [ ] Temporarily recreated versions of destroyed facility sections.
- [ ] Contradictory differences compared with the real FS-19 ruins.
- [ ] Non-graphic environmental evidence of the original containment failure.

Never explicitly confirm whether this dimension is a memory, simulation, spatial reconstruction or something else.

Do not reveal the identity of the unknown force responsible for FS-19's eventual destruction.

## G7. Additional anomaly catalogue

Plan the following original anomalies for future implementation:

- [ ] F-003: An object occupying multiple locations simultaneously.
- [ ] F-004: A staircase without a final step.
- [ ] F-005: A mirror reflecting nonexistent rooms.
- [ ] F-006: A telephone receiving transmissions from destroyed facilities.
- [ ] F-007: A doorway occasionally connecting to another dimension.
- [ ] F-008: A mathematical book whose completed equations change.
- [ ] F-009: A room larger internally than its containing facility.
- [ ] F-010: An unidentified entity visible exclusively in reflections.

Create individual classifications, research documents and containment requirements.

Do not copy existing SCP entities, models, documents or assets.

## G8. Long-term mystery

Introduce an early handwritten journal entry from Subject F-001:

```
I thought I was observing another dimension.

Then I realized something was observing me back.
```

- [ ] Suggest that he encountered an unidentified presence before joining Project F.O.G.
- [ ] Allow the FO-5 Council to investigate a possible connection to F-∞.
- [ ] Leave the connection unresolved.
- [ ] Develop this mystery across future major updates.

## G9. Technical and accessibility requirements

- [ ] Prioritize Forge 1.20.1.
- [ ] Port to Fabric 1.21.1 after validation.
- [ ] Preserve existing worlds and configurations.
- [ ] Optimize dimension and structure generation.
- [ ] Generate dimensions lazily where practical.
- [ ] Prevent unnecessary chunk loading.
- [ ] Ensure safe dimension transfers.
- [ ] Prevent inventory duplication and loss.
- [ ] Support multiplayer and dedicated servers.
- [ ] Preserve all accessibility settings.
- [ ] Make memory events and dimensional effects independently configurable.
- [ ] Preserve the secret restoration ending.
- [ ] Do not introduce new clues revealing the secret potion or its recipe.
- [ ] Use entirely original assets and soundtracks.

### Final execution rules for Part G (as given)

Only append Part G to "PROJECT_FOG_TODO.md".

Do not implement mechanics, register dimensions, generate structures, create assets, modify source code, change version
numbers, build JARs, port features or publish anything.

Record unresolved decisions separately.

Wait for explicit authorization from the project owner before beginning development.

---

# FINAL EXECUTION RULES (as given)

DO NOT IMPLEMENT THIS EXPANSION NOW. Only consolidate and save the complete plan into this file. Do not modify Java
source files, generate assets, change version numbers, build JARs, port features, publish releases or begin
development. Wait for explicit authorization from the project owner before starting any implementation.
