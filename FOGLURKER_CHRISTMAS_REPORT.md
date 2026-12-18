# Fog Lurker Christmas update — report (batches 1–5: features 1–25, plus the owner's additions)

Private development toward the release handed out on 24 Dec 2026 at 12:00 Budapest time. Nothing here is published or released; the version stays
2.11.0 until the owner decides the release version (CLAUDE.md, "Release plan").

**Targets:** Forge 1.20.1 (primary), Fabric 1.21.1 and, from 16 Dec, NeoForge 1.21.1 (feature 24: the owner asked for it
then). Not Fabric 1.21.11 (legacy) and not the archived private build.

## Resume checklist

- [x] 1. Divine Intervention (Crucifix) — Forge
- [x] 2. Enraged form — Forge
- [x] 3. Chase music — Forge
- [x] 4. Abandoned churches — Forge
- [x] 5. Corrupted churches — Forge
- [x] Forge game tests
- [x] Port 1–5 to Fabric 1.21.1, game tests
- [ ] Builds packaged — not done for this batch (the 1–25 jar is held until 24 Dec 12:00 Budapest; see "Not done")
- [x] Owner playtest checklist written

Batch 2/5 (features 6–10, "Winter Omens"): see the second half of this report, from "Batch 2/5" on.

- [x] 6. Church bells — Forge
- [x] 7. False Salvation — Forge
- [x] 8. Winter fog — Forge
- [x] 9. Mysterious footprints — Forge
- [x] 10. Frozen apparitions — Forge
- [x] Forge game tests
- [x] Port 6–10 to Fabric 1.21.1, game tests
- [x] Owner playtest checklist for 6–10 written

Batch 3/5 (features 11–15, "Signs and Paranoia"): see "Batch 3/5" near the end of this report.

- [x] 11. Corrupted Presents — Forge
- [x] 12. Book of Prophecies — Forge
- [x] 13. Christmas Tree Apparition — Forge
- [x] 14. False Player Death Messages — Forge
- [x] 15. Disturbed Belongings — Forge
- [x] Forge game tests
- [x] Port 11–15 to Fabric 1.21.1, game tests
- [x] Owner's additions during batch 3: naughty or nice, more detailed hands, hand animation kit
- [x] Owner's addition: good deeds undo a step (before any fury)
- [x] Owner's expansion "Santa Is FURIOUS": killstreaks, warning, fury, forgiveness, FogLurker bonus — Forge
- [x] Santa Is FURIOUS: port to Fabric 1.21.1, game tests on both

Batch 4/5 (features 16–20, "Atmosphere and Aftermath"): see "Batch 4/5" at the end of this report.

- [x] 16. Candle mechanic — Forge
- [x] 17. Corrupted reflections — Forge
- [x] 18. Midnight event — Forge
- [x] 19. Divine aftermath — Forge
- [x] 20. Failed intervention aftermath — Forge
- [x] Forge game tests, Forge client showcase (`atmos`: screenshots and frames per second, effects on and off)
- [x] Port 16–20 to Fabric 1.21.1, game tests

Batch 5/5 (features 21–25, "Polish and Release Gates"): see "Batch 5/5" at the end of this report.

- [x] 21. Secret advancements — Forge
- [x] 22. Creature animation expansion — Forge
- [x] 23. Optional seasonal title screen — Forge (seen on screen)
- [x] 24. NeoForge 1.21.1 — IMPLEMENTED on 16 Dec, when the owner asked for it (see feature 24)
- [x] 25. Performance — measured (server, client, profile, loading); one demonstrated hotspot fixed
- [x] Port 21–25 to Fabric 1.21.1, game tests on both
- [x] Final gates: status audit, builds, `check_jar.py`, secret scan, owner checklist, draft changelog, asset manifest
- [ ] Jars handed out — not before 24 Dec 2026, 12:00 Budapest (built and checked locally only)

## Status

| # | Feature | Forge 1.20.1 | Fabric 1.21.1 |
|---|---|---|---|
| 1 | Crucifix / Divine Intervention | IMPLEMENTED | IMPLEMENTED |
| 2 | Enraged form | IMPLEMENTED | IMPLEMENTED |
| 3 | Chase music | IMPLEMENTED | IMPLEMENTED |
| 4 | Abandoned churches | IMPLEMENTED | IMPLEMENTED |
| 5 | Corrupted churches | IMPLEMENTED | IMPLEMENTED |
| 6 | Church bells | IMPLEMENTED | IMPLEMENTED |
| 7 | False Salvation | IMPLEMENTED | IMPLEMENTED |
| 8 | Winter fog | IMPLEMENTED | IMPLEMENTED |
| 9 | Mysterious footprints | IMPLEMENTED | IMPLEMENTED |
| 10 | Frozen apparitions | IMPLEMENTED | IMPLEMENTED |
| 11 | Corrupted Presents | IMPLEMENTED | IMPLEMENTED |
| 12 | Book of Prophecies | IMPLEMENTED (extends the haunted books) | IMPLEMENTED |
| 13 | Christmas Tree Apparition | IMPLEMENTED (client drawing seen on Forge only) | IMPLEMENTED (client drawing not seen) |
| 14 | False Player Death Messages | IMPLEMENTED | IMPLEMENTED |
| 15 | Disturbed Belongings | IMPLEMENTED (new kind beside the existing TAKE) | IMPLEMENTED |
| + | Naughty or nice (owner's request) | IMPLEMENTED | IMPLEMENTED |
| + | More detailed divine hands (owner's request) | IMPLEMENTED (procedural gestures; kit sent) | IMPLEMENTED |
| + | Santa Is FURIOUS (owner's expansion) | IMPLEMENTED | IMPLEMENTED |
| 16 | Candle mechanic | IMPLEMENTED (client-only, seen in game) | IMPLEMENTED (client drawing not seen) |
| 17 | Corrupted reflections | IMPLEMENTED (a flat textured shape, seen in game) | IMPLEMENTED (client drawing not seen) |
| 18 | Midnight event | IMPLEMENTED (reuses the hauntings) | IMPLEMENTED |
| 19 | Divine aftermath | IMPLEMENTED (seen in game) | IMPLEMENTED (client drawing not seen) |
| 20 | Failed intervention aftermath | IMPLEMENTED (seen in game) | IMPLEMENTED (client drawing not seen) |
| 21 | Secret advancements | IMPLEMENTED | IMPLEMENTED |
| 22 | Creature animation expansion | IMPLEMENTED (4 new clips; 2 existing reused) | IMPLEMENTED (client drawing not seen) |
| 23 | Optional seasonal title screen | IMPLEMENTED: winter painting, mist, Fog Lurker splashes (seen on screen) | IMPLEMENTED (seen on screen) |
| 24 | NeoForge 1.21.1 | IMPLEMENTED 16 Dec: `foglurker-1.21.1-neoforge`, the Fabric 1.21.1 game code on NeoForge (141/141 game tests, client seen) | (shares the Fabric code) |
| 25 | Performance overhaul | IMPLEMENTED (measured; one hotspot fixed) | IMPLEMENTED (server measured; client not measurable) |

Nothing in 1–10 existed before these batches (8 extends the existing fog, 10 the existing apparitions, 6 and 9 the
existing hauntings). **Deferred:** none (24, NeoForge, was deferred until the owner asked for it on 16 Dec). **Blocked:** none. **Placeholders:** none (every
asset is original and final; see the asset manifest in "Batch 5/5"). The open items are listed under each batch's
"Not verified" and in the owner test checklist.

---

## 1. Crucifix / Divine Intervention — IMPLEMENTED

**The item.** `foglurker:crucifix`: a Rare item that stacks to 1, with a tooltip and an original 16×16 texture
(a wooden cross with a gold rim, drawn by `tools/textures/crucifix.py`). It has no recipe and is found only in church
chests (features 4 and 5). It appears in the creative Combat tab after the Protector of the Fog.

**When it answers.** All of these must hold:
- The hit's source is a Fog Lurker whose brain can still intervene.
- The hit would kill: the final damage, after armour and absorption, is at least the player's health.
- The player is not in creative or spectator mode.
- A Crucifix is held in either hand. The main hand is checked first.

When it answers:
- The hit does nothing: no health is lost.
- Exactly one Crucifix is used up. A Totem of Undying in the other hand is not touched: the crucifix wins over the totem.
- The scene starts.

It never answers twice in one visit. It doesn't answer while the creature is in a scene of its own, already enraged,
or kicked.

Damage that is not the Lurker's killing blow is left to vanilla. Falls, arrows, other mobs and the Lurker's non-fatal
hits all behave as before, and a totem still saves you from them.

**The hooks:**
- **Forge:** `LivingDamageEvent` at HIGH priority, cancelled (`world/InterventionEvents.java`). It runs after armour and
  absorption and before the totem check.
- **Fabric:** Fabric has no event between armour and the totem. `ALLOW_DAMAGE` notes the player's health and absorption
  when a Lurker's hit starts. `ALLOW_DEATH`, which runs before totems, then lets the crucifix answer, puts health and
  absorption back as they were, and cancels the death (`world/InterventionEvents.java`). The result is the same as on
  Forge.

**The scene** (`brain/DivineIntervention.java`, server-driven; everything is vanilla block-display entities, so a
client needs nothing new to see it). Ticks are counted from the start; 20 ticks = 1 s.

| Tick | What happens |
|---|---|
| 0 | The ground rumbles: block particles and a low debris sound. The original `event.divine_intervention` sound starts. A ring of 10 cloud displays forms 30 blocks above. |
| 80 | Thunder; the clouds part. Light motes (END_ROD particles) fall. |
| 120 | Two huge hands (6 smooth-quartz parts each, scaled ×2.6) come down. |
| 170 | They close on the creature. |
| 185 | One hand lifts it. While it is held, nothing can hurt it, and it has no gravity. |
| 225 | **Escape:** it tears free. Explosion and cloud particles, a scream. |
| 265 | **Banish:** it is carried away and gone. |

Every display is moved by interpolated transformation updates every 4 ticks, so the motion is smooth on the client.

**The outcome.** It is rolled once when the scene starts: `crucifixBanishChance`, default 0.7 (70% banish / 30%
escape), in `foglurker-common.toml`. `DivineIntervention.chooseOutcome(chance, roll)` is pure and deterministic, so the
tests check it directly.

- **Banished:** these players get exactly `FogLurker was slain by "UNKNO??" with CRUCIFIX`:
  - the player who was saved;
  - every player within 64 blocks.

  The creature is removed, and the saved player is left alone for twice the usual post-meeting immunity.
- **Escaped:** it lands about 50 blocks away, then feature 2 starts:
  - `SpotFinder.findSpawn` is tried at 45–55 blocks;
  - then at 25–45 blocks;
  - then the ground under where it stood.

  The landing spot is checked to have no collision.

**Caves and roofs.** Before the scene starts, the sky is checked: no ceiling, sky light, and sky visible above. If any
of these fails, a short fallback runs instead (6 s):
- a column of light;
- the creature rises slowly, and only where there is room;
- the same outcome as the full scene.

No hand is ever spawned through rock.

**Cleanup.** On every way out, every display is discarded:
- banish;
- escape;
- the creature vanishing for any reason;
- the saved player dying, leaving, or changing dimension;
- the chunk unloading;
- the server stopping.

Displays are tracked in a static `LIVE` set (reset when the server stops) and tagged `foglurker_intervention`. A
tagged display that is not in `LIVE` (left over from a crash or a restart mid-scene) is refused when it joins the world
(Forge), or discarded on the next server task (Fabric).

**Bug found and fixed during verification.** Running the cinematic in a real client crashed the integrated server with
a `ConcurrentModificationException` in `PersistentEntitySectionManager.updateChunkStatus`. The showcase switched the
player to spectator mid-scene, and the chunks unloaded.

The cause was older than this batch: `LurkerBrain.onUnloaded` used `server.execute(...)` to put off its clean-up.
`execute` runs the task immediately when it is called on the server thread outside a task, and the entity manager's
unload callback is exactly there. So the clean-up discarded entities while the manager was walking that entity list.

The fix: both places that need a real deferral now queue a `TickTask` (`LurkerBrain.later`). Fabric's orphan discard
does the same. A regression test checks that unloading mid-scene removes nothing at once and leaves nothing behind
after the next task.

## 2. Enraged form — IMPLEMENTED

It starts only after an escape (`LurkerBrain.brokeFree`).

- **Red eyes:** a synced `DATA_ENRAGED` flag. The eye layer is tinted red, steadily, with no flashing:
  - Forge: RGB (1, 0.12, 0.08);
  - Fabric: ARGB `0xFFFF1F14`.
- **Speed ×2:** one transient MULTIPLY_TOTAL / ADD_MULTIPLIED_TOTAL +1.0 modifier with a fixed id. It is added only if
  absent, so it never stacks (tested by applying it twice).
- **Head start:** `enragedHeadStartSeconds`, default 3 s. It stares and waits, red-eyed. The player sees "It broke
  free. RUN!", and a scare pulse plays (respecting the accessibility settings).
- **The killing blow:** its hit is a one-shot that ignores armour entirely (tested through full netherite).
  - A raised shield facing it still blocks it.
  - A Totem of Undying still saves you. A totem is not armour, and the prompt asks only that armour not reduce the blow.
  - A crucifix does not answer it: one intervention per visit, and an enraged creature can't trigger one.
- **Only the one who held the cross:** while enraged, it never switches to easier prey.
- **Chase length:** `enragedChaseSeconds`, default 45 s, counted after the head start. The player who survives it sees
  "It gave up. You survived." and is left alone for 15 minutes.
- **Clean exits:** every way the visit ends goes through `vanish`, which calls `endEnraged()`:
  - survived;
  - killed the player;
  - the player left, died, or changed dimension;
  - the creature was killed;
  - the chunk unloaded;
  - `/foglurker` dismiss;
  - the server stopping.

  `endEnraged()` removes the modifier, clears the flag, and stops the music.

## 3. Chase music — IMPLEMENTED

**The track:** `assets/foglurker/sounds/music/chase.ogg`. It's an original procedural piece made by
`tools/sounds/make_christmas_sounds.py`:
- numpy synthesis, encoded with ffmpeg libvorbis;
- no samples and nothing from DOORS or any other game;
- drone, pulse and dissonant stabs at 140 bpm;
- a seamless 47.9 s loop.

Measured: mean −16.1 dB, peak −0.9 dB, 384 KB. The scene's sound `event/divine_intervention.ogg` comes from the same
script: 12.5 s, mean −17.3 dB, peak −1.2 dB, 86 KB.

**Playback** (`client/ChaseMusic.java`):
- It plays only for the chased player: `ChaseMusicPacket` is sent to that player alone, and the server remembers who in
  `musicFor`.
- It's on the Music slider and goes through the mod's `scareVolume` cap.
- It fades in over 1 s and out over 1 s.
- Only one instance plays at a time.
- Minecraft's own music is held back while it plays.
- It's never played in any state except enraged.

**Stopping:** every exit that ends the enraged state sends the stop packet. The client also stops the music at once
when it leaves the world (`ClientEffects.reset`).

**Network:**
- Forge: the channel version went 10 → 11, with packet id 10.
- Fabric: a named payload `foglurker:chase_music`. A client without it is never sent it (`canSend`).

## 4. Abandoned churches — IMPLEMENTED

**The building** (`tools/structgen/churches.py`, original, generated as NBT for both versions): 11 × 19 × 22 blocks,
1,114 blocks.
- Weathered stone-brick walls (mossy and cracked), glass windows, and a spruce gable roof with holes.
- A bell tower with its bell.
- Pews on both sides of the aisle.
- An altar with lit candles, and a lectern.
- Wall candles along the nave, cobwebs, and a sign: "Keep the / candles lit".

**The chest:**
- An original written book, "Parish Register", always.
- 2–4 rolls of church things: candles, paper, bread, gold nuggets, a rare bell, and a Foggy Stick.
- A separate pool with a 8 / 92 weight for one Crucifix: 8% of chests, and never two in one chest. The test checks
  this over 400 rolls.

**Rarity:** data-driven, so a datapack can tune it.
- Set `foglurker:churches`: random spread, spacing 64 chunks, separation 24, its own salt.
- Kept 5 chunks from villages.
- Weighted 12 : 1 against the corrupted church.
- Biomes: plains, sunflower plains, meadow, snowy plains, forests, taigas.
- Placed on dry land with the existing `foglurker:dry_land` check (max slope 6).

`/foglurker locate church` finds one.

## 5. Corrupted churches — IMPLEMENTED

Extremely rare: 1 in 13 of the already-rare church placements. It is the same footprint (1,072 blocks) with an altered
layout:
- dark oak roof and pews, some pews missing or overturned;
- the bell fallen from the tower into the nave;
- blackstone claw marks on the walls;
- soul lanterns and soul soil, an ash-grey carpet path;
- every candle is black and **extinguished**. The test reads the template to confirm that no candle is lit in the
  corrupted church and some are lit in the abandoned one.

**Ominous messages:**
- Signs:
  - "THE CANDLES / WENT OUT / ONE BY ONE"
  - "WE RANG THE / BELL FOR HELP // IT CAME INSTEAD"
  - "DO NOT / PRAY ALOUD // IT LISTENS"
- An original written book in the chest: "The Last Sermon".

**The chest:** black candles, soul lanterns, bones, gold nuggets, Fog of the Night, Teeth of the Lurker, and a
15 / 85 Crucifix pool (better odds, for the greater danger of finding the place).

`/foglurker locate church-corrupted` finds one.

---

## Tests

New game tests. All are deterministic: the outcome is forced, and the scene is stepped tick by tick.

| Test | Checks |
|---|---|
| `crucifixAnswersOnlyTheLurkersKillingBlowOnce` | totem still used for other damage and the crucifix kept; a non-fatal hit is not answered; the killing blow does not land; one crucifix used; totem untouched; never twice; the creature can't be hurt while held; vanish removes all displays; an orphaned display is refused or removed |
| `banishmentCarriesItAwayAndCleansUp` | `chooseOutcome` boundaries (0.69 / 0.7 / 0 / 1); banish removes the creature and all displays; immunity granted; the director forgets it |
| `escapeEnragesItOnceAndTheChaseEnds` | escape leaves no display; lands without collision; speed exactly ×2 and not stacking; music for the chased player only; no second crucifix; enraged blow kills through full netherite |
| `survivingTheEnragedChaseEndsItCleanly` | head start holds still; chase end vanishes it; speed modifier removed; flag cleared; music stopped; immunity granted |
| `unloadingMidInterventionLeavesNothingAndChangesNoEntityListAtOnce` | the regression for the bug above |
| `churchesAreRegisteredWithTheirLootAndTemplates` | both structures, the set, templates, loot tables; crucifix in some chests and never two (400 rolls each); lit vs extinguished candles |

The game tests run in a sealed room deep underground, so a real scene there always takes the no-sky fallback.
`crucifixAnswersOnly…` and `escapeEnrages…` cover that fallback. `banishment…` and `unloading…` force the full scene
(`interveneUnderSkyForTests`), so the clouds and hands are really spawned, counted and cleaned up.

**Results:** see "Test runs" at the end.

**Visual check (Forge client, xvfb):** `-PfoglurkerScene=church` rendered both churches outside and inside
(`run/screenshots/foglurker_church_*.png`): the layout, the pews, the altar and the corrupted variant looked right.
The `crucifix` scene found the crash above. After the fix, `crucifix` and `crucifix-escape` ran with no exception.
Their 6 frames each (`run/screenshots/foglurker_crucifix_{banish,escape}_1..6.png`, not committed) show:
- the cloud ring forming and parting;
- both hands coming down;
- one hand closing on the creature and lifting it into the clouds (banish);
- after the escape, the sky empty again: every hand and cloud removed.

## Decisions and deviations

- **A totem still saves from the enraged blow.** The prompt says "regardless of armor". A totem is not armour, and
  taking that away would quietly change a vanilla item. Same for a raised shield. Owner can ask to change it.
- **The crucifix has no recipe**; churches are the only source. It is unknown whether the owner wants a recipe; none
  was asked for.
- **"Slain" message recipients:** the saved player and players within 64 blocks, not the whole server, so it does not
  spam other dimensions.
- **Fabric hook design** differs from Forge (described above). The behaviour is the same, and the same tests pass on
  both.
- **Fabric orphan clean-up** is one server task later than Forge's refusal. The test waits for it.

## Not verified

- **Dedicated server:** not started. That would need accepting the Minecraft EULA, which is not allowed here. The game
  test server covers the server-side logic.
- **Multiplayer:**
  - Two real clients were not tested: the slain message to bystanders, and music for only the chased player.
  - The logic is tested with mock players.
- **Hearing the music and the scene sound:**
  - The container has no audio device (OpenAL fails to open).
  - The files were measured (length, loudness) and are registered and loaded, but nobody has listened to them in game.
- **The full cinematic seen by a person:** only the screenshots above (Forge). Whether the hands look good enough is
  the owner's call; they are blocky smooth-quartz shapes in the Minecraft style.
- **Fabric client visuals:** not run in a Fabric client this batch: red eyes, music, hands. The code is the same apart
  from the colour API.
- **Natural world generation:** structure placement in fresh worlds was not surveyed this batch. Placement uses the
  same proven `dry_land` code as the other structures, and the registration and template tests pass.

## Not done

- **Jars:** no jars were built for this batch. The owner holds the 1–25 jar until 24 Dec 12:00 Budapest time, and the prompt does
  not ask for a build. The tests ran against the dev builds.
- The church and crucifix showcase scenes exist for Forge only (dev tool, not shipped).

## Owner playtest checklist (Forge 1.20.1, then Fabric 1.21.1)

Survival world, Normal difficulty, cheats on:

1. `/give @s foglurker:crucifix`. Check the icon, the tooltip, and that it does not stack.
2. Crucifix in either hand, a totem in the other. Take fall damage to death: the totem pops, and the crucifix stays.
3. `/foglurker spawn @s crawler attack`. Let it kill you while holding the crucifix:
   - you do not die;
   - the crucifix is gone and the totem stays;
   - the ground rumbles, the clouds part, the hands come down and lift it.
4. Watch the outcome:
   - **Banish:** it is carried up and gone, and chat shows `FogLurker was slain by "UNKNO??" with CRUCIFIX`.
   - **Escape:** it lands about 50 blocks away with red eyes; "It broke free. RUN!"; about 3 s of waiting, then a fast
     chase with music. Survive 45 s: "It gave up. You survived." The music fades.
   - Set `crucifixBanishChance` to 0.0 or 1.0 in `config/foglurker-common.toml` to force either outcome.
5. Enraged and in full netherite: one hit kills you. A raised shield blocks it. Holding a second crucifix does nothing.
6. Do step 3 underground or under a roof: a short column of light instead of the hands, then the same outcome.
7. Mid-scene: log out and back in, or `/kill` yourself, or fly far away. No hands or clouds may be left in the sky.
8. Mid-chase: die, change dimension, or log out. The music must stop.
9. `/foglurker locate church` and `/foglurker locate church-corrupted`:
   - walk inside;
   - read the book;
   - open the chest a few times in new worlds;
   - check the corrupted church's candles are out and its signs read right.
10. Check that the music volume follows the Music slider and the accessibility `scareVolume`.
11. Repeat 1–9 on Fabric 1.21.1.

## Files

**New:**
- **Code:**
  - `item/CrucifixItem.java`
  - `brain/DivineIntervention.java`
  - `world/InterventionEvents.java`
  - `network/ChaseMusicPacket.java`
  - `client/ChaseMusic.java`
- **Tools:**
  - `tools/structgen/churches.py`
  - `tools/sounds/make_christmas_sounds.py`
  - `tools/textures/crucifix.py`
- **Assets:**
  - `models/item/crucifix.json`
  - `textures/item/crucifix.png`
  - `sounds/music/chase.ogg`
  - `sounds/event/divine_intervention.ogg`
- **Data** (`structures/` on Forge, `structure/` on Fabric):
  - both church `.nbt` templates
  - structure, template pool and structure set JSON
  - biome tags
  - two chest loot tables

**Changed:**
- `LurkerBrain`: the scene hook, the enraged state, clean exits, `later()`.
- `FogLurkerEntity`: the enraged flag, the enraged blow, no damage while held.
- `FogLurkerConfig`: three settings.
- `ModItems`, `ModSounds`.
- `ModNetwork`: Forge v11.
- `ClientEffects`.
- `BigLurkerBody` and `BigLurkerRenderer`: the eye tint.
- `FogStructures`.
- `FogLurkerCommands`: locate aliases.
- `lang/en_us.json`, `sounds.json`.
- `tools/structgen/builder.py`: nested NBT for sign text.
- The game tests, and Forge `ClientShowcase` (dev only).

Fabric 1.21.1 only: `ModEvents` (registers the hooks), `ClientSetup` (the payload receiver).

## Test runs

| Run | Result |
|---|---|
| Forge 1.20.1, first full run with all features | 106/106 passed |
| Forge 1.20.1, after the unload fix and its regression test | 2 failed: the banish test expected removal at once (the old, buggy timing), and the new test found no hands underground. Tests corrected as above. |
| Forge 1.20.1, final | **All 107 required tests passed** |
| Fabric 1.21.1, first run (before the test corrections) | 105/107, the same two tests |
| Fabric 1.21.1, final | **All 107 required tests passed** |
| Forge client, `church`, `crucifix`, `crucifix-escape` showcases | ran clean after the fix (exit 0, no exception), screenshots reviewed |

Commands:
- Forge: `./gradlew runGameTestServer` (Java 17).
- Fabric: `./gradlew runGametest` (Java 25).

Each run started from a fresh test world and config. The Minecraft EULA was not accepted:
`build/gametest/eula.txt` stays `eula=false`.


---

# Batch 2/5 (features 6–10): Winter Omens

The prerequisites were checked first. Batch 1 is complete (above), and its APIs are reused here:
- the Crucifix scene's cloud ring;
- the live-display bookkeeping and orphan clean-up;
- the hauntings scheduler and its per-player variety;
- the omen packet;
- the client apparitions;
- the fog curve.

Nothing is duplicated.

The four server omens (6, 7, 9, 10) are new kinds of **haunting**: `Hauntings.Kind` BELL, FALSE_SALVATION, FOOTPRINTS
and FROZEN. So they come only between appearances, only to players who are:
- not AFK;
- not being hunted;
- not in creative or spectator mode;
- not left alone after an escape.

They come at the hauntings' usual spacing and with their variety rule. Each also has its own on/off switch and its own
per-player wait (`WinterOmens`, cleared when the player leaves or the server stops).

A switched-off omen is skipped and the next kind is picked. That is the same rule the existing kinds use, so with all four
off the hauntings behave exactly as before. A test checks this. Weights: BELL 10, FALSE_SALVATION 3 (rare by
design), FOOTPRINTS 12, FROZEN 14. The two snow omens only fit where there is snow, so in practice they are rarer still.

New common config (`foglurker-common.toml`), each independently switchable:

| Setting | Default | Range |
|---|---|---|
| `churchBells` | true | |
| `churchBellCooldownMinutes` | 30 | 1–1440 |
| `falseSalvation` | true | |
| `falseSalvationCooldownMinutes` | 120 | 5–1440 |
| `footprints` | true | |
| `footprintCooldownMinutes` | 20 | 1–1440 |
| `frozenApparitions` | true | |
| `frozenApparitionCooldownMinutes` | 20 | 1–1440 |

New client config (`foglurker-client.toml`):

| Setting | Default | Range |
|---|---|---|
| `winterFog` | true | |
| `winterFogStrength` | 100 | 0–100 |

## 6. Church bells — IMPLEMENTED

A cracked church bell tolls three times, far away. Only the chosen player hears it.

**Where it comes from:**
- If a church (feature 4/5) has its start in a chunk that is **already loaded**, 24–160 blocks away, the sound comes
  from up in its tower.
- Otherwise it comes from a random direction 70–100 blocks out in the dark.

**No chunk is loaded to look:** `getChunkNow` returns null for an unloaded chunk, and that chunk is skipped. The test
checks that the loaded chunk count does not change.

**The sound** (`omen.church_bell`, 15 s, original, made by `tools/sounds/make_christmas_sounds.py`):
- three slow tolls of a low bell (98 Hz strike, well below a village bell's bright ring);
- every partial split in two so it beats, as a cracked bell does;
- a short buzzing rattle;
- the third toll flat ("wrong");
- the highs filtered off and a long hall reverb: far away.

Its subtitle reads "A distant, cracked bell tolls" (vanilla's is "Bell rings"). Its range is 160 blocks
(`attenuation_distance`), so it is heard quietly and from the right direction.

**Volume:** it is on the Ambient slider and is the mod's own sound, so `scareVolume` (and 0%) reaches it too.

Measured: mean −14.9 dB, peak −0.3 dB, 61 KB.

## 7. False Salvation — IMPLEMENTED

The same ring of ten clouds as the Crucifix forms over the player. It opens (ticks 40–70), light gathers in the gap
high up and never comes lower, then it closes (from tick 140) and is gone at tick 190. **Nothing descends**: there are
no hands, and the test checks that every display is wool.

**Sound:** `omen.false_salvation`, 9.5 s, original. A choir-like chord swells, then sags a semitone while the voices
drop out one by one.

**Under a roof** (no open sky over their eyes): only the choir, muffled and from above. Nothing is placed in the world.

**Safety:**
- It never answers a hit, never touches a Crucifix and never fakes a save. The test checks that the crucifix is still
  held and that a real intervention is still possible.
- A real Divine Intervention starting within 128 blocks ends it at once.
- It never starts while a real one is showing.
- At most one per player and 4 in all.
- It ends if the player leaves, dies or changes world, moves more than 64 blocks off, or a cloud is unloaded with its
  chunk.
- The clouds are the Crucifix scene's own live, tagged displays, so the batch-1 orphan clean-up covers crashes and
  restarts.

**Camera:** no camera movement of any kind.

## 8. Winter fog — IMPLEMENTED (client)

It extends the existing fog: `ClientEffects` sets Minecraft's fog distances through the same `FogCurve` as the
creature's fog.

**When it applies:**
- in cold biomes (`coldEnoughToSnow`);
- more in falling snow (scaled by the rain level);
- only under the sky: it is scaled by sky light, so there is none in caves or under roofs;
- overworld only.

**How strong:** at most 0.40 on the fog scale, which leaves about 60+ blocks of view at long render distances and at
least 30 at 4 chunks (tested). Its colour is the current fog colour shifted paler and bluer, with the same brightness,
so night stays dark.

**Gradual:** it moves 1.2% of the way each tick. That is about 190 ticks to 90% (tested: 100–400). It lifts the same
way.

**What it leaves alone:**
- It is not added to the screen veil, the depth-fog fallback or the wisps. So a shader pack's own fog is not
  overwritten, and **no particles** are spawned.
- It is off with `fogEffects` off, with `winterFog` off, or at `winterFogStrength` 0.
- No weather is changed.

**Quality presets:** it is only two fog distances and a colour, so it costs the same at any setting.

## 9. Mysterious footprints — IMPLEMENTED

A trail of 6–32 prints, 0.85 blocks apart, left and right feet alternating. It leads from 16–26 blocks beyond toward
the player (or their home, if they are within 48 blocks of it) and stops 4–7 blocks short.

**Rules for the trail:**
- Prints lie only on snow (a snow layer, or snow or powder snow blocks).
- It stops at:
  - the first spot that is not snow;
  - water;
  - a step of more than one block;
  - an unloaded chunk.
- The ground is looked for near the player's height, so overhangs and the heightmap don't confuse it.
- It's never shown if fewer than 6 prints fit.

**Visibility:** sent with the existing omen packet (kind FOOTPRINTS) to **the target player only**. That is intentional
and documented: it is a private clue, like the other hauntings.

**On the client** (`client/Footprints`):
- flat, original 16×16 prints (`textures/misc/footprint.png`, drawn by `tools/textures/footprint.py`), lying just on
  the snow surface;
- one appears every 5 ticks, as if something walked up just now;
- shown for 90 s, fading over the last 5 s.

**Limits:**
- 3 trails at once (oldest dropped);
- 32 prints each;
- life clamped 10–120 s;
- drawn within 48 blocks;
- cleared on world or dimension change and on leaving.

No block is ever changed, and the trail is synthetic, not a record of anyone's movement.

## 10. Frozen apparitions — IMPLEMENTED

Only while **snow is falling on the player**, out under the sky. A figure (the existing client-only apparition entity,
the real model) stands upright and perfectly still: its animation clock is frozen.

**Where it stands:**
- 22–34 blocks away;
- 15–55° to one side of where they look, never straight ahead or behind;
- on loaded dry ground with room to stand;
- in plain sight (a visual ray from their eyes);
- if there's no such spot, nothing appears.

**When it goes:**
- when they come within 14 blocks;
- after 30 s;
- on dimension or world change.

**Limits:** one at a time on a client, plus a per-player wait. No server entity, no AI, and nothing that can hurt
anyone.

## Tests (batch 2)

| Test | Checks |
|---|---|
| `churchBellTollsFarAwayForOnePlayerWithItsOwnWait` | for p1 only, 70–100 blocks away; 200 more tolls all in range; per-player wait; a second player's own wait; **loaded chunk count unchanged**; the mod's own sound (scareVolume applies); switched off → none |
| `falseSalvationOpensForNothingAndNeverTouchesTheCrucifix` | ten clouds, one at a time per player; only wool (no hand); crucifix untouched and a real intervention still possible; everything gone at the end; enclosed → sound only |
| `falseSalvationGivesWayToTheRealThingAndEndsOnUnloadAndLeaving` | real intervention ends it (only its 22 parts left); none starts over a real one; a cloud unloaded → all gone; player leaves → all gone |
| `footprintsLeadUpOnSnowOnlyAndFade` | 20 trails: sensible length, every print in snow, leading up and stopping short; packet round trip within 1/32 block; stops at water; stops at a 2-block step; no snow → none; client store bounded to 3, reveals one print at a time, fades, gone after its life; life clamped; per-player wait |
| `frozenFigureOnlyInSnowfallInPlainSightAndToOneSide` | none without snowfall; 30 spots all 22–34 away, 12–58° off the view and in plain sight; wait; walled in → none; switched off → none |
| `winterFogComesSlowlyOnlyWhereItIsColdAndKeepsTheView` | none when warm, in caves, or at strength 0; cold/snow/half-strength values; gradual (100–400 ticks to 90%), never overshoots, lifts completely; view ≥ 50 blocks at 32 chunks and ≥ 30 at 4 |
| `winterOmensRespectTheirSwitchesAndStayCheap` | a world without snow: no footprints, no figure; all four off → none runs as a haunting and nothing is left; repeated encounters measured (below); 50 whole False Salvation scenes leave nothing behind |

**Visual check (Forge client, xvfb), dev showcase scenes `winter` and `false-salvation`** (screenshots in
`run/screenshots/`, not committed):

- **winter:**
  - a snowy-plains field in falling snow;
  - the winter fog comes in over the first seconds (frame 1 clear, later frames hazy, pale and blue);
  - a 29-print trail of clawed footprints appears and leads up the field;
  - a frozen upright figure stands still in the snow 35 blocks off;
  - when the camera comes within 14 blocks it is gone.
  - The client logged 1 trail received and the figure showing.
- **false-salvation:** the ring forms closed, opens wide, closes again and is gone. No hand appears.
- Neither scene threw an exception.

## Decisions and deviations (batch 2)

- **All four server omens are hauntings, not a new scheduler.** They reuse the existing spacing, AFK and hunted rules,
  variety and "switched off → pick another", so a disabled omen leaves the old behaviour exactly as it was.
- **Footprints and the frozen figure are seen by the target player only.** They are private omens, like every other
  haunting. False Salvation's clouds are real display entities, so anyone nearby sees them too. Its sound goes to the
  target only.
- **The bell only rings from a church that is already loaded.** Otherwise it rings from "somewhere out in the dark".
  That is the "no church nearby" case the prompt asks for.
- **Winter fog is client-only and goes through Minecraft's fog only.** It is never added to the screen veil or to
  Fog Lurker's own depth fog, so shader packs keep their own fog. It adds no particles: snowfall already has
  Minecraft's.
- **The frozen figure is the existing client-only apparition entity**, with its animation clock frozen. There is no
  server entity and no AI.

## Not verified (batch 2)

- **Hearing the bell and the choir:** the container has no audio device. Length and loudness were measured, and the
  sounds are registered and load, but nobody has listened to them.
- **Shader packs:** none are installed here. The winter fog deliberately does not touch the shader fallback paths,
  which is checked in code, not in game.
- **Two real clients:**
  - not tested: footprints and figure seen by the target only, and the clouds seen by everyone nearby;
  - tested with stand-in players: per-player waits and targeting.
- **Fabric client visuals:** the showcase scenes are Forge-only (a dev tool). The Fabric client code is the same apart
  from the render and fog APIs, and it compiles.
- **Dedicated server:** not started (EULA). The game-test server is a dedicated-server environment and loaded no client
  class for these features: the omens send packets, and all drawing is in `client/`.
- **A natural haunting firing each omen in a long session:** not observed. Run through `Hauntings.run` in the tests.

## Owner playtest checklist (batch 2)

Survival, cheats on. To skip the waits, set each `...CooldownMinutes` to 1, and `hauntingMinSeconds` and
`hauntingMaxSeconds` low.

1. Bells:
   - stand in the open at night and wait for a distant cracked bell (three tolls, the last one flat);
   - its subtitle should read "A distant, cracked bell tolls";
   - set `scareVolume` to 0: it must be silent.
2. Near a church (`/foglurker locate church`, stay within about 150 blocks): the bell should come from its direction.
3. False Salvation:
   - out in the open, a ring of clouds forms overhead, opens, nothing comes down, and it closes;
   - with a Crucifix in hand it stays in your hand;
   - under a roof: only a faint choir.
4. Hold a Crucifix and let a Fog Lurker land a killing blow while a False Salvation is up. The real scene must take over
   cleanly.
5. Winter fog:
   - walk from plains into a snowy biome: a light pale fog comes in over a few seconds, thicker while it snows;
   - go into a cave: it fades;
   - `winterFog=false` or `winterFogStrength=0`: none.
6. Footprints:
   - in snow, a trail of prints appears one after another, leading up to you (or your home), then fades after about
     90 s;
   - none on grass, sand or water.
7. Frozen figure:
   - while it snows, a still figure stands far off to one side;
   - walk toward it: it is gone at about 14 blocks;
   - change dimension: it is gone.
8. Turn each of the four off in `foglurker-common.toml`: that omen never happens, and the rest is unchanged.
9. Repeat on Fabric 1.21.1.

## Files (batch 2)

**New:**
- `brain/WinterOmens.java`
- `brain/FalseSalvation.java`
- `world/FootprintTrails.java`
- `util/WinterFog.java`
- `client/Footprints.java`
- `tools/textures/footprint.py`
- `textures/misc/footprint.png`
- `sounds/omen/church_bell.ogg`
- `sounds/omen/false_salvation.ogg`

**Changed:**
- `brain/Hauntings.java`: four kinds, `FalseSalvation` ticking, `home()` visible to the package.
- `brain/DivineIntervention.java`: cloud ring and display helpers shared; ends a False Salvation near it.
- `network/OmenPacket.java`: kinds FOOTPRINTS and FROZEN.
- `client/ClientOmens.java`, `client/Apparitions.java` (the frozen figure), `client/ClientEffects.java` (winter fog),
  `client/DepthFog.java` (the footprint draw hook), `client/BigLurkerBody.java` (frozen animation clock).
- `entity/FogLurkerEntity.java`: `clientFrozenAt`.
- `config/FogLurkerConfig.java`, `registry/ModSounds.java`, `sounds.json`, `lang/en_us.json`.
- `world/PlayerEvents.java` (Forge) and `ModEvents.java` (Fabric): forget waits on logout.
- `tools/sounds/make_christmas_sounds.py`: two more sounds; the batch-1 files are regenerated byte-identical (md5
  checked).
- The game tests (7 new) and the Forge `ClientShowcase` scenes `winter` and `false-salvation` (dev only).

## Test runs (batch 2)

| Run | Result |
|---|---|
| Forge 1.20.1, first run | 112/114: the two footprint tests failed. A snow *layer* was skipped when scanning down for the floor, so a trail never started on layered snow. Fixed in `FootprintTrails.snowTop` on both builds. |
| Forge 1.20.1, after the fix | **All 114 required tests passed** |
| Fabric 1.21.1 (with the fix) | **All 114 required tests passed** |
| Forge client showcases `winter`, `false-salvation` | exit 0, no exceptions, screenshots reviewed (above) |

**Measured on the server**, from `winterOmensRespectTheirSwitchesAndStayCheap`: 500 runs each, in the test server on
this container's CPU.

| | Forge 1.20.1 | Fabric 1.21.1 |
|---|---|---|
| bell (incl. the loaded-chunk church scan) | 71 µs | 54 µs |
| footprints (trail search + packet) | 23 µs | 42 µs |
| frozen figure (spot search + packet) | 11 µs | 40 µs |
| a whole 190-tick False Salvation scene | 8.9 ms | 10.2 ms |

The scene figure is about 47–54 µs per tick. A tick's budget is 50 ms, and a haunting runs at most once every
1–3 minutes.

Client-side cost (the footprint quads and the winter fog) was not measured in frames per second. It is at most 3 × 32
quads, and two fog distances.

The EULA was not accepted (`eula=false`).

---

# Christmas animations (returned kit)

The animation kit sent on 14 Dec (`FogLurker_Christmas_Animations_Kit.zip`) came back with the 6 requested
animations. They are wired into both active builds (Forge 1.20.1 and Fabric 1.21.1).

## What came back, and how it was checked

- `big_lurker_anims.py` (the generator), `big_lurker.animation.json`, `ANIMATIONS.md`, `check.txt` and previews.
- The generator's new code (the 6 animations only) was read before it was run: it is pose maths only, with no file
  or network access.
- It was regenerated here from our own model file. The returned JSON matched the regenerated one exactly.
- The kit's checker gave `RESULT: OK`:
  - 53 animations: the 47 existing ones are unchanged, and there are 6 new ones.
  - Every loop joins up.
  - `frozen_stand` is still.
- The shipped file goes through the same key de-duplication as before (`tools/geckolib/dedup_keys.py`).
  - 129,214 keys became 83,067.
  - The file is 5.18 MB.
  - The largest difference in the curves is 4e-14.

## When each one plays

| Animation | Length | Plays when | Server act |
|---|---|---|---|
| `sky_dread` | 2.0 s loop | Crucifix scene, before the hand closes (full scene: tick 0–169; fallback: 0–39) | `ACT_SKY_DREAD` (9) |
| `held_struggle` | 1.2 s loop | Held in the hand, or by the column of light | `ACT_HELD` (10) |
| `held_limp` | 2.0 s loop | Banished: the last 30 ticks before it is carried off | `ACT_HELD_LIMP` (11) |
| `break_free` | 1.0 s, holds its last frame | Escape: from the break to the escape, 20 ticks | `ACT_BREAK_FREE` (12) |
| `enraged_glare` | 3.0 s loop | Enraged: through the head start, before the chase | `ACT_GLARE` (13) |
| `frozen_stand` | 2.0 s, still | The frozen figure (feature 10) | client only (the figure's frozen clock) |

- The acts are synced with the creature's existing act byte. The client blends each one in and out with the same
  easing as the other acts.
  - `sky_dread` and `enraged_glare` only show when it is on the ground.
  - `frozen_stand` replaces the old frozen-clock pose of the idle animation when the figure is frozen.
- **One timing change in the escape.**
  - Before, it escaped at the break tick. Now it drops (gravity on) at the break tick, plays `break_free` for 20
    ticks (its length), then escapes.
  - The escape is therefore 1 s later: full scene tick 245 instead of 225; fallback tick 140 instead of 120.
  - The hand no longer lifts it during those 20 ticks.
  - A banishment's timing is unchanged.
- When the scene is cleaned up (ended, unloaded or killed) its act goes back to none. The glare is cleared when the
  head start ends and when the enraged chase ends.

## Tests

The existing crucifix and enraged tests now also check the act in each phase:
- `banishmentCarriesItAwayAndCleansUp`: dread, then held, then limp.
- `escapeEnragesItOnceAndTheChaseEnds`: held, then breaking free (still in the scene), then enraged.
- `survivingTheEnragedChaseEndsItCleanly`: glaring through the head start, and the glare gone when the chase ends.

The animation-file test checks:
- the 6 names are in the shipped file
- `break_free` is exactly as long as the break (`DivineIntervention.BREAK_TICKS`)

`tools/check_jar.py` now requires the 6 names.

## Not verified

- The Forge crucifix scenes were seen in game (see "Test runs (animations)"). The glare and the frozen stand were
  not photographed.
- How the blends look when it changes act quickly (for example, killed while held) has only been reasoned about, not
  seen.

## Test runs (animations)

| Run | Result |
|---|---|
| Forge 1.20.1 | **All 114 required tests passed** |
| Fabric 1.21.1 | **All 114 required tests passed** |
| Forge client showcases `crucifix`, `crucifix-escape` | exit 0, no exceptions (only the usual headless ones: no sound device). In the screenshots: cowering under the parting sky, struggling in the hand, hanging limp as it is carried off, and falling as it tears free. |

The client showcase is Forge only (a dev tool). On Fabric, the animations were checked only by its game tests and by
the shared animation file.

---

# Batch 3/5 (features 11–15): Signs and Paranoia

All five run as hauntings, like the winter omens: `brain/SignsOmens.java` (new), started from `Hauntings.run` with
the new kinds `PRESENT`, `PROPHECY`, `TREE`, `FALSE_DEATH` and `DISTURB`.

Each one:
- can be switched off on its own
- has its own wait per player, **saved with the player** (`OmenNotes.signsAt`), so a restart never resets it
- also keeps the usual haunting rules: not while hunted, AFK, in creative or spectator, during grace, or with natural
  spawning off

Prerequisites: batch 2 was checked complete (report and 114/114 on both builds), and its APIs were reused:
`WinterOmens.snowingOn`, `everyoneHasModForTests`, `OmenPacket`, and the client render stage of the footprints.

## 11. Corrupted Presents — IMPLEMENTED

- **The block:** `foglurker:corrupted_present` (`block/CorruptedPresentBlock`, `registry/ModBlocks`), the mod's first
  block.
  - Original 16×16 textures from `tools/textures/corrupted_present.py`: faded red paper with little pale "eyes", grey
    stains, and a black ribbon fraying into grey.
  - A smaller box with a bow on top.
  - Wool sound. Pistons break it.
- **Opening:** a click unwraps it. The block is removed *first* (`destroyBlock`), and only then do its contents drop, so
  it opens exactly once, whoever clicks and however fast. Breaking it drops the same contents.
- **What is inside:**
  - The block's loot table points at `gameplay/corrupted_present`: 1–2 ordinary things (coal, cookies, torches, bread,
    iron nuggets, string, snowballs, berries, sticks, bones, candles, pie, a lantern, iron, rarely a Foggy Stick), and
    sometimes nothing.
  - Half the time, also a note ("A Note" by ???).
  - Never a trap, never anything taken from anyone.
- **As a haunting:**
  - Behind the player (they turn round and it is there), 8–20 blocks off, in the open only.
  - Only in air, never replacing a block, and only on natural ground: dirt, grass, sand, snow, gravel or stone.
  - Never on a floor or a roof, never within 32 blocks of anyone's home, never within 6 of any block entity (someone's
    build), never in unloaded chunks, and never where the player could not build themselves (`mayInteract`: spawn
    protection and the world border).
  - A faint chime behind them, and a journal note.
- **Limits:**
  - At most 2 unopened per player.
  - An unopened one is quietly taken away (nothing drops) after 3 in-game days.
  - Rarity is a setting (`presentWeight`, 0 = never), and the wait is `presentCooldownMinutes`.
- **Existing loot systems:** the churches' chests sometimes hold one (abandoned 2/20, corrupted 3/20).

## 12. Book of Prophecies — IMPLEMENTED (extends the haunted books)

- **The book:** "Book of Prophecies" by ???. A cover page, 2–3 things foretold, and a last page (at most 5 pages).
- **The templates are curated and local.**
  - No Gemini, no chat, no names, no real-world events.
  - Every page fits a book page (at most 19 characters a line, 14 lines; tested).
  - It foretells only hauntings that are switched on: the bell, the clouds opening for nothing, footprints, the frozen
    figure, a present, the tree, a knock, a false death message, disturbed belongings.
  - It never promises: the cover says "some of it may not", and the last pages say "none of this is certain" or speak
    of ???.
- **Deterministic event tags:**
  - What it foretold is saved (`OmenNotes.prophecies`, at most 4, each for 2 in-game days).
  - While a tag waits, that haunting's weight is ×3: likelier, never certain.
  - When it happens, the tag is used up and the journal writes "it was written".
- **Limits:**
  - It goes where haunted books go, under their own limit of one book every 4 minutes (saved).
  - Its own wait is `prophecyCooldownMinutes`.
  - It needs `sabotage` on, like the other books.

## 13. Christmas Tree Apparition — IMPLEMENTED

- **On the server:** at night, or in falling snow, it picks a clearing 30–46 blocks off and sends its spot to that
  player only (`OmenPacket.TREE`).
  - The clearing is to one side of where they look, open to the sky, with room for a tree 5 wide and 8 tall, and in
    plain sight.
  - Nothing else is sent, placed or spawned.
- **On the client** (`client/TreeApparition`): a dark spruce drawn with block models, with a few small lights and a
  cold blue lantern on top.
  - Its leaves are as dark as the night round it.
  - The lights flicker slowly, or glow steadily with the `flashes` accessibility setting off.
  - No collision and no entity: nothing to touch.
  - One at a time. Gone when they come within 20 blocks, after a minute, or when they change world.
  - Never drawn from further than 128 blocks.

## 14. False Player Death Messages — IMPLEMENTED

- **Who it is about:** nobody real. It names one of the faces it wears ("The Shepherd", "The Wandering Trader",
  "A Lost Traveller"...), never a player name, so there is nothing to opt out of and no private data.
- **How it looks:** it starts with a purple "~", the line is grey italics (real death messages are plain white), and
  hovering says "A Fog Lurker omen. Nobody died." It cannot be taken for a real death or a moderation notice.
- **Where it goes:** sent to that one player only, as a system message. It is never broadcast and never logged.
  - Nothing real changes: no death, no stat, no scoreboard (all tested).
- **Limits:** a setting and a wait per player.

## 15. Disturbed Belongings — IMPLEMENTED (beside the existing TAKE)

The existing TAKE omen (2.3.0, an owner feature) still takes one common item and gives it back later; it is
unchanged. DISTURB is new, and never takes anything.

- **`rearrange` (default):** the stacks in one container are moved round *inside that container*, in one go on the
  server thread.
  - Every stack goes to exactly one slot, and it is the same object, so its count and every tag stay exactly as they
    were. Nothing is copied, split, merged or dropped.
  - Three ways: reversed, a few swaps, or pulled into a "face" (two eyes and a mouth in a 27-slot chest).
  - Sometimes a note is left in an empty slot. That is the only thing ever added.
  - Half the time, a journal note: "nothing is missing. check."
- **`visual`:** the lid lifts and falls by itself while they watch, 3–14 blocks away. Nothing inside is touched.
- **`off`:** neither.
- **Which containers:** only their own chests at home. That means:
  - one they opened themselves, which no other player has opened (as far as anyone's list goes)
  - within 16 of their home
  - a vanilla chest, trapped chest or barrel only: never an ender chest, a shulker box or another mod's storage
  - not locked
  - not an unopened loot chest
  - not open now
  - no hopper or hopper minecart next to it
  - where they may build (`mayInteract`)
  - and with nobody within 12 blocks
- **Protection mods:** there is no claim or protection integration in the mod, so unknown ownership is handled
  conservatively by the rules above.

## Tests (batch 3; both builds)

| Test | Checks |
|---|---|
| `corruptedPresentsLandAwayFromBuildsAndOpenOnlyOnce` | spots behind, on natural ground, in air, not by a chest, a home or on planks; once per wait, at most 2; opens once (2 players, 2 clicks); old ones removed without drops; loot table ordinary and at most 2 stacks; churches sometimes; switches off |
| `booksOfProphecyFitTheirPagesAndMakeOmensLikelierNotCertain` | every page fits; book, author, 2–5 pages, no names; only enabled kinds foretold; placed, waits, the books' 4-minute limit; ×3 while waiting, not after; came true once; save and load (and an old save) |
| `theChristmasTreeStandsFarOffInSightAndOnlyInTheDark` | 29–47 blocks, to one side, room, in sight; only in the dark or snow; wait; no entity; walled in: nowhere; off |
| `falseDeathMessagesAreMarkedPrivateAndChangeNothingReal` | mark, colours, hover, alias only; sent to them alone (the other player got nothing); alive, no death stat, no scoreboard death; wait; off |
| `disturbedBelongingsAreMovedButNeverLostCopiedOrChanged` | full stacks, a named enchanted damaged sword, a written book, a filled shulker box, a potion: exactly conserved by every arrangement; never a chest they did not open, an open one, one with a hopper, someone else's, with anyone near, an ender chest or a shulker box; the haunting conserves (only a note may be added); visual changes no slot; off |
| `signsAreRegisteredAsHauntingsAndRespectTheirSwitches` | block and item registered; the present's weight is its setting (each switch is checked in its own test) |

The test players now record the system chat they are sent (used to check who saw what).

## Owner's addition: naughty or nice — IMPLEMENTED

> **Superseded on 16 Dec:** the scoring below was replaced by the owner's points slider; see "Owner requests (16 Dec, evening)" at the end.

`brain/NaughtyOrNice.java` and `learning/NiceList.java` (saved with the player). Setting: `naughtyOrNice` (on).

### The look

Every **40 minutes of play (two in-game days)**, counted per player while they are online, Santa looks at what they
did since the last look.
- **Source:** their own game statistics, compared with a snapshot taken at the last look. Nothing new is recorded about
  them.
- **Good:**
  - trading with villagers: +1 each, up to 8
  - winning a raid: +10
  - breeding animals: +1 each, up to 5
  - killing zombies, husks, drowned, pillagers, vindicators, evokers, ravagers and witches (defending villages):
    +1 or +2, each capped
- **Bad:**
  - killing a villager: -10
  - killing a wandering trader or an iron golem: -5
  - killing a snow golem, a cat, a wolf or a parrot: -3
  - killing a fox: -2

### The outcome

**More good than bad: a present.**
- It goes straight into their inventory: "Santa saw you being good! You got 2 × Diamond. Happy holidays!"
- If it does not fit, it drops at their feet: "Hey! You've gotten 2 × Diamond, but your inventory was full. It was
  dropped at your feet. Happy holidays!"
- The odds are exactly the owner's:

  | Present | Amount | Chance |
  |---|---|---|
  | Foggy Stick | 1–3 | 25% |
  | Diamond | 1–2 | 25% |
  | Fog of the Day or of the Night | 1–2 | 10% (Night at night) |
  | Iron Ingot | 1–3 | 30% |
  | Ingot of the Fog | 1 | 5% |
  | Ascension smithing template | 1 | 5% |

**More bad than good: no present, and one thing gets a step worse.**
- The thing is picked at random among those not yet at the worst:
  - how often it comes, its speed while hunting them, its damage to them: 1x → 1.25x → 1.5x → 2x
  - their Crucifix's chance to banish it: 1x → 0.75x → 0.5x
- They are told what changed: "Santa didn't like that you've been bad. No present for you. Santa increased speed:
  1x → 1.25x".
- At the worst: "It can't get any worse than this."

**Also for nice (owner's request, 14 Dec: "if you do good deeds make it go up"):** if being bad had made anything
worse, one of those things (picked at random) goes one step back towards normal, never better than normal. They are
told: "Santa forgave you a little: decreased speed: 1.5x → 1.25x" (the crucifix: "increased crucifix chance").

**Neither:** nothing happens.

Each look moves at most one thing by one step: up when naughty, down when nice.

### What each step changes

- **How often it comes:** the server-wide roll's chance × the highest step among the players it could visit (never
  above 1). The every-other-night visit is unchanged.
- **Speed:** a non-stacking speed modifier on the creature while its target is that player. It is removed for anyone
  else.
- **Damage:** its blow against that player × the step. The enraged one-shot is unchanged.
- **Crucifix:** `crucifixBanishChance` × the step.

`/foglurker santa` (anyone) shows where they stand: leaning nice or naughty, minutes to the next look, and the four
factors.

### Decisions

- "Helped villagers or something" was turned into the statistics above, because they work the same on both builds and
  need no new tracking. Curing a zombie villager has no statistic, so it does not count yet.
- **Owner's clarification (14 Dec), as implemented:** each 40-minute naughty look raises exactly ONE penalty by one
  step, picked at random among those not yet at their worst (the others are never touched). A nice look gives one
  present (and, since the owner's later request, undoes one step). `santaMakesItWorseAStepAtATimeForBadDeeds` checks the naughty side: with three
  at their worst, only the fourth can go up, and a look is never more than one step.
- At first nothing lowered a step ("being good doesn't alter them"). The owner then asked for good deeds to make it
  go back up, and chose: a nice look undoes one step (see above). Switching the setting off removes every effect.

## Owner's addition: more detailed divine hands — IMPLEMENTED (procedural); animation kit sent

**The rig** (`brain/DivineHand.java`): each hand is now 28 jointed parts instead of 6.
- a sleeve of light (white wool) and a gold cuff
- the palm and the ball of the thumb
- four fingers of three joints each, tapering, the middle finger longest
- four knuckles and five nails (calcite)
- a thumb of three joints

Every bone turns about its own joint, so the fingers really curl round what they hold. The left hand is the right one
mirrored (its thumb on the other side).

**The gestures** (in `DivineIntervention`), now sent every 2 ticks instead of 4:
- **Coming down:** loose fingers, each breathing on its own.
- **Reaching:** opening wide and flexing.
- **The grab:** a breath of a curl, then closing from the little finger, the thumb last.
- **Banished:** a fist that squeezes now and then as it turns away.
- **Escaping:** the grip forced open bit by bit while the wrist shakes, then torn open past straight with a recoil.
- **The other hand:** breathes, tenses at the grab, flinches at the escape, and opens over a banishment.

**The kit:** `FogLurker_Divine_Hand_Animation_Kit.zip` asks for the same 13 moments as hand-made keyframed clips.
- It holds the rig, a preview renderer, a checker, the current gestures as a working example, and the prompt
  (`ANIMATION_PROMPT.md`).
- When the clips come back, they replace the built-in gestures at the same moments.
- The kit's tools are also in `tools/divine_hand/`.

## Tests (owner's additions; both builds)

| Test | Checks |
|---|---|
| `santaGivesPresentsForGoodDeedsAtTheOwnersOdds` | 40,000 rolls within 1.2 points of 25/25/10/30/5/5, every amount in range, Fog of the Night at night; good deeds give a present into the inventory and a message, and undo exactly one step of one that was worse; back to normal step by step, never better; full inventory drops at the feet with the "inventory was full" message; neither = nothing; save and load, clamped |
| `santaMakesItWorseAStepAtATimeForBadDeeds` | a killed villager outweighs 3 trades; no present; one step; the message with "1x → 1.25x" (or 0.75x); to the worst and no further; 2x / 0.5x; twice as fast hunting them, not stacking, normal for others; the spawn chance only goes up; off = all normal and not counting |
| `theHandsAreJointedAndTheirFingersReallyClose` | 28 named bones; closed, every fingertip curls up and towards the palm; sizes and turns kept in any pose; the left hand is the exact mirror; in the scene 10 clouds + 2 × 28 parts, and nothing left after |

## Animations for batch 3

The creature needs none for features 11–15: it is never seen in any of them. The owner's request for more detailed hand
animations is covered by the hand kit (`FogLurker_Divine_Hand_Animation_Kit.zip`, sent; see above).

## Decisions and deviations (batch 3)

- **Prophecies:** extends the haunted-book placement (same spots, same 4-minute limit) instead of a second book
  system.
- **TAKE (an owner feature) is unchanged.** It does take one common item and give it back later. Feature 15's "never
  steal" applies to the new DISTURB kind, which never takes anything.
- **False death messages:** a separate setting from `impersonateInChat`, since they name nobody real.
- **The tree:** drawn with block models in the world's render pass, not as entities.
  - It was first placed 36–56 blocks off, but in the mod's own fog it could not be seen.
  - It is now 30–46 blocks off and gone at 20.
  - Its lights are drawn outside the fog, so at night the lights show in the dark.
- **Presents:** never placed in builds. Without claim mods to ask, "a build" is judged by nearby block entities, homes
  and the ground's material.

## Not verified (batch 3 and the additions)

- **Fabric client drawing:** the tree, the presents' cutout bow and the new hands were seen in game on Forge only. On
  Fabric they are compile- and test-checked only.
- **Multiplayer:** two real players opening one present at once was tested with two test players on the server only.
- **Feel:** the 40-minute Santa period and the present odds were checked by tests, not in a long real session. Nobody
  has yet judged in play whether the escalation steps feel fair.
- **Network cost:** the hand displays now update every 2 ticks (66 displays). The extra traffic in multiplayer was not
  measured.
- **Dedicated server:** not started (the EULA is never accepted). The game-test server covers the server side.
- **Server cost:** not measured for batch 3. Each sign runs at most once per player per wait (40+ minutes). Santa's
  list only adds to each player's play time once a second, and reads their statistics (about 20) once every 40
  minutes.

## Files (batch 3 and the additions)

**New** (both builds unless noted):
- `brain/SignsOmens.java`, `brain/NaughtyOrNice.java`, `brain/DivineHand.java`
- `block/CorruptedPresentBlock.java`, `registry/ModBlocks.java`
- `client/TreeApparition.java`, `learning/NiceList.java`
- Resources:
  - the present's blockstate, block and item models
  - its four textures (`tools/textures/corrupted_present.py`)
  - `loot_tables|loot_table/blocks/corrupted_present.json`, `.../gameplay/corrupted_present.json`
- Tools: `tools/divine_hand/` (rig, preview, checker, reference clips, prompt).

**Changed:**
- `Hauntings` (5 kinds, prophecy boost, `cameTrue`, `leaveBook(book)`)
- `Omens` (helpers, Santa's tick)
- `OmenNotes` (signs, presents, prophecies, Santa's list)
- `OmenPacket` (TREE = 4), `ClientOmens`, `ClientEffects`, `DepthFog` (tree drawing)
- `FogLurkerConfig` (12 settings)
- `FogLurkerMod` / `ModItems` (Forge) and `FogLurkerMod` / `ClientSetup` (Fabric): registration, creative tab, cutout
- `LurkerDirector` (spawn chance), `LurkerBrain` (naughty speed), `FogLurkerEntity` (naughty damage)
- `DivineIntervention` (crucifix factor, the new hands)
- `FogLurkerCommands` (`/foglurker santa`)
- the churches' loot, `en_us.json`
- the game tests, and the Forge showcase (scene `signs`)

## Test runs (batch 3 and the additions)

| Run | Result |
|---|---|
| Forge, batch 3 only | **All 120 required tests passed** |
| Forge, with naughty or nice and the hands | 121/123: two False Salvation tests expected the old hand (22 displays; now 10 + 2 × 28 = 66). The count was updated. |
| Forge, again | 122/123: the hand test found the left hand was not the exact mirror of the right (its turn was not mirrored). Fixed. |
| Fabric 1.21.1 | **All 123 required tests passed** |
| Forge client showcases `signs`, `crucifix`, `crucifix-escape` | exit 0. The presents showed. **The tree did not show at first**: it was drawn with the camera's turn applied twice. Fixed as the footprints do it. Then it was invisible at night in the fog, so its lights are now drawn outside the fog. Seen again: a pale tree at dusk, and only its lights in the dark. The new hands were seen: jointed, mirrored, closing round it, torn open. |
| Forge, after the tree changes | 122/123: the tree test found the tree switched off. A config file reload in the background had brought back an "off" from another test. The tests now start from the defaults, and the registration test no longer flips every switch. |
| **Forge 1.20.1, final** | **All 123 required tests passed** |
| **Fabric 1.21.1, final** | **All 123 required tests passed** |

The EULA was not accepted (`eula=false`). No jar was built or handed out: the 1–25 jar waits for 24 Dec, 12:00
Budapest.

---

# Owner's expansion: Santa Is FURIOUS

From the owner's prompt `FogLurker_Santa_Furious_Expansion.md` (14 Dec). It extends the naughty-or-nice list above
(`NaughtyOrNice` + `NiceList`) rather than adding a second system. The present table, the 40-minute look and the
one-random-step punishment are unchanged.

**The owner's answer on a conflict (14 Dec):** the prompt says penalty stages must never go down through good deeds,
while the owner had just asked for a nice look to undo a step. Asked, the owner chose:
- Before Furious: keep the existing undo (a nice look undoes one step).
- During Furious: penalties cannot go down.
- After forgiveness: the saved stages come back; gifts and step reduction are both disabled for good; any later step
  up is permanent.

## 1. Innocent-animal killstreaks

- **Counted:** an animal (`Animal`) that is not a monster (`Enemy`), not tameable (cats, wolves, parrots...) and not a
  fox, killed by the player's own blow, arrow or trident (`source.getEntity()` is that player).
  - Cats, wolves, parrots and foxes are left out because Santa already counts them from the statistics (-3 / -2).
    Counting them twice is what the prompt forbids.
  - Falls, lava, other mobs, `/kill`, fake players, monsters, crops and breeding never count.
- **The streak:** kills 1–4 count nothing. The 5th counts all five once (5 naughty points). Each kill after that counts
  itself (1 point).
- **Expiry:** a streak ends after 2,400 ticks (2 minutes) of the player's play with no counted kill. The points and the
  lifetime count stay.
- **The clock:** a per-player play clock (`NiceList.clock`, +20 a second while online, like the 40-minute look). Logging
  out, changing dimension or restarting the server neither ends a streak nor lets anything run out.
- **The look:** streak points are taken off the next 40-minute look's score, so a spree can make a look naughty.
- **Villagers:** counted on their own (`lifetimeVillagers`), never in a streak. Their -10 still comes from the
  statistics as before, so it is not counted twice.
- **Hooks:**
  - Forge: `LivingDeathEvent` at the lowest priority, skipping cancelled deaths (puppets cancel theirs).
  - Fabric: `ServerLivingEntityEvents.AFTER_DEATH`, which never fires for a death `ALLOW_DEATH` stopped.

## 2. Warning and fury

- **125 counted kills:** the owner's warning, once, to that player only (verbatim):
  "WARNING: / youve been VERY bad. / after killing 25 innocent animals. / santa will not forgive you. / nor will the
  FogLurker."
- **150:** SANTA IS FURIOUS.
  - If one kill crosses both, the warning comes first, then the fury.
- **Also Furious after:**
  - 5 villagers killed by the player (`santaFuriousVillagers`, provisional), or
  - a naughty look when all four steps are already at their worst.
- **Normal punishment is unchanged:** one random step not yet at its worst, per naughty look.

## 3. SANTA IS FURIOUS!

> **Superseded on 16 Dec:** the scoring below was replaced by the owner's points slider; see "Owner requests (16 Dec, evening)" at the end.

Only they are told (verbatim): "santa is FURIOUS! // even the FogLurker is impressed." They also hear a wither's cry
that only they hear.

**For that player only:**

| Override | How |
|---|---|
| Speed 3x | `factor(SPEED)` returns 3.0 (absolute; the saved step is not multiplied in) |
| One-hit kill | its blow against them takes the enraged one-shot path, through armour. A raised shield and a Totem still work (tested). |
| A visit every 7.5 minutes | every 9,000 ticks of their play, an attempt within the usual limits (see below) |
| 100% attack | `attackChance` returns 1 for them; the visit is also spawned as an attack |
| Crucifix 0% | `factor(CRUCIFIX)` = 0. The crucifix still answers, and the scene plays and always fails (ESCAPED) |
| No presents | permanently (`everFurious`) |

**The visit attempts** (`LurkerDirector.furiousVisit`):
- Online players only.
- They must be one it could visit anyway: alive, survival, not AFK, in the overworld when `overworldOnly`, not
  left alone.
- No more out than `maxConcurrent`.
- Somewhere it can appear (nothing is force-loaded).
- If one is already hunting them, the next attempt is 7.5 minutes later. If it can't come now, it tries again in
  30 seconds.

**What does not change:**
- The spawn-rate step is not used while Furious (the cadence replaces it).
- The saved steps are kept apart and can still go up on naughty looks, never down.

## 4. Forgiveness

- **Earning it:** while Furious, each nice look's points from good deeds are saved towards forgiveness, instead of a
  present.
  - Points from good deeds are trading, raids, breeding and defending villages, minus that look's streak points.
  - Default: **100** (`santaRedemptionPoints`, provisional).
- **Why it is hard but possible:** every deed is capped per look (8 trades, 2 raids, 5 breedings...), so a look gives
  at most about 60. Repeating one action never farms it, and forgiveness takes at least two looks (80 minutes) of real
  good deeds. The FogLurker's +10 never counts towards it.
- **On forgiveness:** the owner's text (verbatim): "Santa has forgiven you. / But he hasn't forgotten. / Your punishment
  has ended. Your consequences remain."
  - The overrides end, and the saved steps are back exactly.
  - Presents stay off for good, and no step is ever undone again (the owner's answer).
- **New baseline:** the kill and villager counts start again from where they are. Old kills never make him Furious
  again, but 150 new counted kills (or 5 new villagers) can. A repeated fury never touches the saved steps or the
  permanent flags.

## 5. The FogLurker's defeat

- **Who gets it:** a player's own killing blow (the same attribution as its loot). It is credited once:
  - a second death call does nothing
  - a duplicate event does nothing (recent defeats are remembered by the creature's UUID)
  - despawning, vanishing or another cause of death gives nothing
- **Neutral:** no naughty points and nothing towards a streak. A streak in progress goes on.
- **+10 nice points** at the next look. They never count towards forgiveness.
- **Next streak x2:**
  - Lasts 24,000 ticks of the player's play, so sleeping does not end it.
  - It applies to the next streak that reaches 5, the first five included, for as long as that streak lasts within
    the day. Then it is used up.
  - Streaks of 4 or fewer don't use it.
  - The lifetime count is never doubled, so the 125/150 thresholds count real kills. Villagers are never doubled.
  - Another defeat restarts the day and adds another +10. The multiplier never goes above 2x.
- **Message** (the optional text, verbatim): "Santa acknowledges your victory. / +10 Nice points. / Your next
  qualifying killstreak will be judged more harshly for one Minecraft day."
- **Loot and respawn:** unchanged (`dropCustomDeathLoot` and `LurkerDirector.onKilled` are untouched).

## Settings (all new, Forge and Fabric)

| Setting | Default | |
|---|---|---|
| `santaWarningKills` | 125 | the warning |
| `santaFuriousKills` | 150 | Furious |
| `santaFuriousVillagers` | 5 | provisional, as the prompt says |
| `santaRedemptionPoints` | 100 | provisional, as the prompt says |

The streak (5 kills, 2 minutes), the 7.5-minute cadence, 3x, +10 and the 24,000-tick day are fixed constants in
`NaughtyOrNice`. `naughtyOrNice = false` switches all of it off.

`/foglurker santa` now shows Furious and the forgiveness progress, and the saved steps separately.

## Save data (migration)

New fields in `NiceList`, saved inside each player's profile:
- the clock, streak points and bonus points
- the streak, when its last kill was, and its doubling
- the next-streak doubling
- the lifetime and baseline counts (kills and villagers)
- the warned, furious and everFurious flags
- forgiveness progress and the next visit attempt

An older save has none of these and loads as nothing counted and not Furious; the existing steps are kept. Loading is
clamped: a baseline never above its count, and `furious` implies `everFurious`. The recent-defeat UUIDs live only while
the server runs (a dead creature never comes back), and are cleared on stop.

## Tests (both builds)

| Test | Checks |
|---|---|
| `santaCountsKillingSpreesNotFood` | real kills: 4 cows = 0, the 5th = 5, the 6th = +1; zombie, creeper, wolf, cat, fox, a cow's fall or lava death and harvested wheat count nothing; a 2-minute gap ends the streak (exactly 2 minutes still continues); the per-second clock ends it too; a villager is counted apart; the points make the next look naughty (one step) and are used up |
| `santaWarnsThenIsFurious` | no warning at 124; the exact warning at 125, once; not Furious at 149; Furious at 150 with the exact text, only that player told; both in one spree (warning, then fury); 4 villagers no, the 5th (a real kill) yes, never as animals; all at the worst + naughty = Furious, steps kept; a neutral player untouched at 1x |
| `santaFuriousIsOnlyForThem` | activating twice keeps the saved steps; 3x speed and crucifix 0 for them, 1x for the neutral player; its speed follows who it hunts; 100% attack (20 planned visits all attack) and the usual chance for the other; the crucifix answers and fails; one hit through diamond armour, a Totem still saves, the neutral player in the same armour lives; the cadence: hunted already = 7.5 minutes, too many out = none comes and it retries, otherwise one comes and attacks, not before its time, nothing for the neutral player |
| `santaForgivesButNeverForgets` | Furious: 45/100 per look (1,000 trades count as 8), no present, nothing better; the +10 bonus is not redemption; a naughty look still raises one saved step; at 135 forgiven with the exact text, steps back exactly; then no present and no step undone; 5 old-baseline kills do not retrigger; 145 more = warning + Furious again, steps untouched |
| `santaCountsTheFogLurkersDefeat` | a real killing blow: +10 once, the message once, neutral, the streak goes on, the day set; a second death call or a duplicate event changes nothing; vanished or lava-killed gives nothing; nothing for the other player; 4 kills don't use it; the next 5 = 10 points (lifetime 5), the 6th = 2; when the day runs out mid-streak, 1; the streak after is normal; the sky's time is not the clock; expired after 24,000 ticks; refreshed without stacking (2x, never 4x); +10 per defeat |
| `santaFuriousOutlastsSavesDeathsAndTravel` | an old save loads with nothing new; every field round-trips through the whole profile (a restart); hand edits clamped; in the Nether still Furious, the streak kept, no visit there when overworld-only, the clock still running; after death and after respawning still Furious; logged out, the clock stops and nothing runs out; off = never Furious |

The two earlier Santa tests still pass unchanged (presents, undoing a step before any fury, one step per naughty look).

## Decisions

- **Points model:** the prompt's "Naughty points" and "Nice points" are the existing look's score. Streak points count
  against the next look, and the FogLurker's +10 for it. One system, as asked.
- **Redemption counts net good deeds.** A look's good-deed points minus its streak points, never below zero. Doing
  good and killing animals in the same 40 minutes earns little.
- **During Furious the spawn-rate step is ignored**, so it is not stacked with the 7.5-minute cadence ("absolute
  overrides").
- **Pets and foxes stay with the statistics** (see 1). Every other passive or neutral animal counts: cows, sheep,
  pigs, chickens, rabbits, horses, llamas, goats, bees, turtles, axolotls, polar bears, ocelots...
- **Messages that are not the owner's** (short, new): the forgiveness progress ("Santa saw you being good. He is still
  FURIOUS. (45/100)"), and after forgiveness "Santa saw you being good. But there are no more presents for you."

## Not verified

- **In play:** not played in a real session. The 7.5-minute visits, the 3x chase and the one-hit kill were checked by
  tests, not judged for feel.
- **Pathing at 3x:** whether its pathing keeps up at 3x speed over rough ground was not watched.
- **Multiplayer:** isolation was checked with three test players on one server, not real clients.

## Test runs (Santa Is FURIOUS)

| Run | Result |
|---|---|
| Forge, first run | 127/129. `santaGivesPresents...` still expected the steps from before the owner's undo was added: the test now sets them before its save check. `santaFuriousIsOnlyForThem` hit a player who had just joined (3 seconds of spawn protection), so the crucifix never answered: the test now waits 4 seconds first. |
| Fabric, first run | 126/129: the same two, plus a death right after a dimension change (a player still arriving cannot be hurt on 1.21.1): the test now dies before it travels. |
| Forge, second run | **All 129 required tests passed** |
| Forge, third run | 128/129: the tree test found an experience orb from the animals a Santa test killed. The tests now clear drops and orbs. |
| **Forge 1.20.1, final** | **All 129 required tests passed** |
| **Fabric 1.21.1, final** | **All 129 required tests passed** |

The EULA was not accepted (`eula=false`). No jar was built or handed out.

---

# Batch 4/5 (features 16–20): Atmosphere and Aftermath

Prerequisites checked: batch 3 is complete (its tests pass), and so are the Crucifix's outcomes (batch 1), the
hauntings, the omen packet and the fog these features build on. Nothing new needed a second system: the screen effects
use the existing omen packet (four new kinds, 5–8), the midnight event uses the existing hauntings and their queue, and
the aftermath uses the existing fog and fog-colour hooks.

## 16. Candle mechanic — IMPLEMENTED (`client/CandleOmens`, `util/CandleFlicker`)

- **When:** while the creature is within 24 blocks, or the server says it is close (its fog), or at the midnight event
  (the `CANDLES` omen).
- **What:** lit candles and candle cakes within 10 blocks of the player go out with a puff of smoke and the vanilla
  snuff sound, then light again 3–8 seconds later. With flashes on, some only flicker for 3–7 ticks.
- **Only on that player's screen:** the client's copy of the block is put out and lit again.
  - The server's candle never changes, so there is nothing to protect, save or restore after a crash, and another
    player sees nothing.
  - The opt-in server-side variant the prompt allows was not made. No real block ever changes.
- **Lit again only if unchanged:** if anything changed the block meanwhile (relit, another candle added, broken, a
  server update), it is left exactly as it now is.
- **Bounded:**
  - at most 8 out at once
  - a scan of the area every 2 seconds, only while active (at most 32 candles kept)
  - a candle never flickers again within 2 seconds (no strobe)
  - client block updates without neighbour or shape updates (only what is drawn, and its light, changes)
- **Accessibility:** `flashes` off = never a flicker, only a slow going out and coming back. New client setting
  `candles` (off = never, and anything out is lit again at once).
- **Waterlogged candles** are never touched (they cannot be lit anyway).

## 17. Corrupted reflections — IMPLEMENTED (`brain/WaterOmens`, `client/WaterReflection`)

- **A new haunting kind, `REFLECTION`** (weight 8), at night or in rain, in the overworld, at most once per player
  every 25 minutes.
- **Finding the water:** the server looks for still water 6–20 blocks ahead, within 40° of where they look. A strip of
  3 blocks of water source, open to the sky, must point at them. The search is bounded: 40 samples of at most 13 blocks
  each, never loading a chunk.
- **The drawing:** for 7 seconds that player's screen shows the reflection.
  - It is one flat textured quad lying on the water's surface: a tall, thin figure with arms past its knees, upside
    down, its feet on the far side where nothing stands.
  - It ripples, fades in and out, and goes at once if they come within 4 blocks or the water goes.
- **What it is not:** no reflection rendering, no entity, no camera change. The texture is original:
  `tools/textures/reflection_silhouette.py`.
- **Skipped** with a shader pack (Iris or Oculus: it would not match their water), and with the new settings
  `reflections` (server) or `reflections` (client) off.
- **Performance:** it costs one quad a frame while it shows (see the measurements), so it is not tied to the graphics
  setting.
- **Full reflections:** DEFERRED. They are expensive, and nothing measured here justifies them.

## 18. Midnight event — IMPLEMENTED (`brain/MidnightEvent`)

- **When:** once a night at most, rolled at Minecraft midnight (day time 17800–18700, about 45 seconds).
  - It goes by the overworld's clock, never the real one.
  - Default chance 20% (`midnightChance`). `midnightEvent` switches it off.
- **What:** for each player it can come to, the candles near them go out (feature 16), then two omens follow about 4
  and 18 seconds later.
  - They are picked at random from: bells, knocking, a whisper, its face in a window, footprints, a frozen figure, a
    sound.
  - Each must fit. If one does not, the next is tried, and never the same one twice.
  - A few are combined. Never all at once.
- **Who:** awake (not sleeping), playing (not spectating, not creative, not AFK), not being hunted, not left alone
  after a banishment, and in the overworld when that is set.
  - Each player gets their own picks.
  - Someone who falls asleep, is hunted or leaves before an omen is due gets nothing more.
- **Never:** on Peaceful, with hauntings off, with natural spawning off, during the grace period or while it rests
  after being killed. The game tests' pause on natural spawns also pauses it.
- **Duplicates:** the night it was rolled for is saved (`midnightNight`, `midnightAt` in the world's data). It is
  marked rolled at once, whatever the roll gives.
  - Two events are always at least 12,000 ticks of game time apart. So `/time set` back or forward, reloads and
    restarts never bring a second one.
  - A night slept through never reaches midnight, so it has none.

## 19. Divine aftermath — IMPLEMENTED (`brain/Aftermath`, `client/AftermathEffects`, `util/AftermathMix`)

- **Trigger:** only when the Crucifix banishes it, the saved player (and only they) get 20 seconds of aftermath on
  their screen:
  - golden motes round them
  - a quiet amethyst chime
  - under open sky in the overworld, the mod's fog thinned by up to 80% (the light fog, the winter fog, a leftover
    chase fog) and a slight golden tint to the fog's colour
- **Fallback under a roof or in another dimension:** only the motes and the chime.
- **Fades:** in over 2 seconds, out over 5.
- **Nothing is changed:**
  - not the world's weather
  - nobody else's screen or encounter
  - no stored state, since the fog and colour are only adjusted while drawn
  So when it ends there is nothing to restore and nothing later can be overwritten.

## 20. Failed intervention aftermath — IMPLEMENTED (same classes)

- **Trigger:** when it breaks free, the saved player's screen gets darker fog for the chase, and the creature's own
  breath and creak sounds, slowed to half speed and far off, every 6–11 seconds.
- **Ends:** when the chase music stops (after the chase began), or after a minute at most. Also on death, on leaving
  the world, or when switched off.
- **Never harder to escape:** the fog gets a floor of 0.45 (about 46 blocks of view at 12 chunks, 15 at 2 chunks). It is
  never thicker than the chase's own, so it never reduces the view the chase leaves.
- **The chase is unchanged:** the head start and the enraged chase are exactly as before.
- **Accessibility:** the mod's sounds follow `scareVolume` and Minecraft's sliders. Nothing flashes or moves the camera.
  The new client setting `aftermath` switches both aftermaths off, and `fogEffects` off leaves the fog alone.

**Fog priority** (`util/AftermathMix`, highest first):
1. the creature's own fog (its chase included): never thinned while it hunts, never thickened by this
2. broke free: a floor of 0.45, darker colour
3. banished: clears the mod's fogs, a warm tint; ignored while a broke-free aftermath runs (danger first)
4. the winter fog
5. the light fog that is always there

Minecraft's own weather and fog are never touched. Two scenes at once (two creatures): each player gets only their
own outcome.

## Settings (new)

| Setting | Side | Default |
|---|---|---|
| `midnightEvent`, `midnightChance` | server | on, 20% |
| `reflections` | server | on |
| `candles`, `reflections`, `aftermath` | client | on |

## Tests (both builds)

| Test | Checks |
|---|---|
| `candlesOnlyGoOutOnTheirScreen` | a lit candle and a candle cake can go out, an unlit or waterlogged candle or anything else never; out keeps the candle count; lit again only if unchanged (relit, a candle added or broken: left alone); bounded (8, 10 blocks, 2-second rest); flashes off = no flicker. (That the server's candle stays lit was checked in the showcase, not in a game test: the candle change is on the client.) |
| `theWrongReflectionNeedsStillWaterAhead` | no water = none; 20 tries all find still water at both ends, the feet on the far side, 5–21 blocks ahead; none in daylight; at night once, then it waits; no entity, the water untouched; looking away from the water = none; flowing water is not still |
| `midnightComesOnceANightToThoseAwake` | not at noon or dusk; midnight once; not twice a night; a night slept through has none; the next midnight yes; `/time set` back or on: not again within half a day of play; saved and loaded, not again after a restart; never on Peaceful; of three players only the one awake and not hunted gets it (asleep and hunted get nothing); 1–2 omens follow, never the same twice, all from the midnight set |
| `theAftermathFollowsEachPlayersOwnOutcome` | two scenes at once: the banished player gets the golden one, the other the dark one, a bystander nothing; nothing before the end; nothing to someone who left; the mix: the chase fog unchanged, the 0.45 floor, 40+ blocks of view at 12 chunks and 14+ at 2, banished clears the mod's and winter fog, ignored while broke free, darker never black, no gold under a roof, smooth fade in, holds, nothing left at the end, never NaN |

## Client showcase (Forge, `-PfoglurkerScene=atmos`)

Night, a field with 7 candles, a candle cake and a pool. Screenshots in `run/screenshots/foglurker_atmos_*.png`:
- **Candles:** lit, then 8 out on screen while the server's candle was still lit (logged). With the effects switched
  off they were lit again at once.
- **The reflection:** first too small and faint to see from the shore, so it was made longer, wider and darker. Seen
  again: a dark figure lying on the water.
- **Banished:** the fog thinned (the far trees showed) and the golden motes showed.
- **Broke free:** darker fog. At night the change is small, since the fog is already dark.

**Frames per second, the same view** (software rendering under xvfb, ~100 samples each):

| Run | Effects on | Effects off |
|---|---|---|
| 1 | 10.16 | 10.63 |
| 2 | 8.61 | 9.40 |

- "On" was 8 candles out, the reflection and the golden motes; "off" was all three client settings off.
- The difference (4–8%) is within this machine's run-to-run noise (the two "off" runs differ by 12%). It is not a
  measurement of a real GPU.

## Decisions and deviations (batch 4)

- **Candles on the client only:** the prompt allows real block changes only if opt-in and protection-aware. Doing it
  all on screen avoids every risk (protection, saves, other players, crashes mid-way) and looks the same to the player.
- **The reflection is server-chosen** (a haunting kind, with its cooldown): the client only draws where it was told, so
  rarity and fairness stay server-authoritative.
- **The midnight window and the 20% chance** are this batch's choices: rare, but a player who plays several nights a
  session will meet it.
- **The failed aftermath follows the chase music** to know when the chase ends, rather than adding a new packet.

## Not verified (batch 4)

- **Fabric client drawing:** compile- and test-checked only (as for batch 3).
- **Shader packs:** with Iris or Oculus the reflection is skipped by design. Candles and aftermath with a shader pack
  were not seen.
- **Real GPU performance:** measured only with software rendering (see above).
- **Multiplayer:** with real clients not tested. Server-side isolation was tested with three test players.
- **Dedicated server:** not started (the EULA is never accepted). The new client classes are only reached from the
  omen packet's client handler, and the dedicated-server class-loading path was not separately run.

## Files (batch 4)

**New** (both builds):
- `brain/MidnightEvent.java`, `brain/WaterOmens.java`, `brain/Aftermath.java`
- `util/CandleFlicker.java`, `util/AftermathMix.java`
- `client/CandleOmens.java`, `client/WaterReflection.java`, `client/AftermathEffects.java`
- `textures/misc/reflection_silhouette.png` (`tools/textures/reflection_silhouette.py`)

**Changed:**
- `OmenPacket` (kinds 5–8), `ClientOmens`, `ClientEffects` (tick, fog, colour, reset), `DepthFog` (drawing)
- `Hauntings` (`REFLECTION`), `Omens` (midnight tick), `DivineIntervention` (aftermath on both outcomes)
- `FogLurkerSavedData` (midnight night and time), `FogLurkerConfig` (6 settings)
- `LurkerBrain` (a test seam for the intervention's outcome)
- the game tests, and the Forge showcase (`atmos`)

## Test runs (batch 4)

| Run | Result |
|---|---|
| Forge, first run | 129/133. Found two real bugs, now fixed: the reflection checked `isNight()`, which lags a tick behind `/time set` (it now reads the clock itself); and an aftermath could still be sent to a player who had just left (it now checks they are still in the player list). Also found: the midnight event could fire on its own while other tests set the time to night, disturbing them (it now pauses with the tests' natural-spawn pause). The 4th failure was a config file being re-read mid-write; the reflection test no longer changes a setting. |
| Forge, second run | 132/133: the new tests all passed; the voice consent test failed once on a real-clock timing step it has nothing to do with (it passed in every run before and after) |
| **Forge 1.20.1, final** | **All 133 required tests passed** |
| Fabric 1.21.1 | **All 133 required tests passed** (before the reflection was made larger) |
| **Fabric 1.21.1, final** | **All 133 required tests passed** |
| Forge client showcase `atmos` | twice, exit 0 (screenshots and frames per second above) |

The EULA was not accepted (`eula=false`). No jar was built or handed out: the jar waits for 24 Dec, 12:00 Budapest.

---

# Batch 5/5 (features 21–25, "Polish and Release Gates")

Batch 4 was complete before this started (commit a1579e0: all 133 tests passed on both builds). Everything here
reuses what is already there: the advancements generator and its existing `impossible`-criterion pattern, the
big one's animation generator and rig, the client config, the omen and intervention state machines, and the
existing dev showcase and load-time probe for measuring.

## 21. Secret advancements — IMPLEMENTED

Six hidden advancements in the mod's own tab, made by `tools/advancements.py` (a new `CHRISTMAS` table) for both
builds, with original names and descriptions in `en_us.json`:

| Advancement | Parent | Icon | Frame | Given when |
|---|---|---|---|---|
| Divine Intervention — "A Crucifix answered the blow that would have ended you" | the mod's root | Crucifix | goal | the crucifix's scene starts for you (`LurkerBrain.startIntervention`) |
| A Christmas Miracle — "Watch the light carry it away" | Divine Intervention | | challenge, 50 XP | the hand carries it off (`DivineIntervention.banish`) |
| God Has Abandoned Us — "Watch it tear free of the light" | Divine Intervention | | goal | it breaks free (`DivineIntervention.escape`) |
| Against All Odds — "Survive its rage" | God Has Abandoned Us | | challenge, 100 XP | the enraged chase ends with you alive (`LurkerBrain.survivedEnraged`), or you kill it while it is enraged (`FogLurkerEntity.die`) |
| Silent Night — "Hear bells where no bell should ring" | the mod's root | | task | a mysterious bell actually tolls for you (`WinterOmens.bell`, after every check has passed) |
| He Was Watching — "Live through something a Book of Prophecies foretold" | the mod's root | | goal | a prophecy you were given comes true and its note is written (`SignsOmens.cameTrue`) |

- **Server-side only, on the real event.** Each uses an `impossible` criterion, awarded by
  `ModAdvancements.award` exactly where the event has already happened (not when it is attempted). Nothing is given
  for a scene that is refused, a bell that is skipped, or a prophecy that never came true.
- **No duplicates.** Vanilla advancement progress: awarding one already done does nothing, and it is saved with the
  player, so a reload never gives it again (tested after saving and reading the progress back).
- **Hidden** until earned; none of them is needed for anything else.
- **Valid data:** the test loads all six from the running server, checks they are hidden and that every name and
  description key exists.

## 22. Creature animation expansion — IMPLEMENTED

The scene already had **held_struggle** (resisting) and **break_free** (escaping) from batch 1. This batch adds the
four transitions that were still cuts:

| Clip | Length | Loops | From → to |
|---|---|---|---|
| `held_grabbed` | 0.8 s | no | the dread of the sky → a jolt as the hand closes → `held_struggle` |
| `held_lift` | 2.0 s | yes | hanging, swaying as it is carried up (the banishment) |
| `enraged_land` | 0.9 s | no | falling → hits the ground (jaw open) → the enraged glare |
| `enraged_calm` | 1.5 s | no | the enraged glare → sagging → idle (the rage ends) |

- **Made by the existing generator** (`tools/geckolib/big_lurker_anims.py`, new section "Christmas batch 5"), same
  bones, pivots and naming, then the existing de-duplication pass (`tools/geckolib/dedup_keys.py`). The 53 existing
  clips were regenerated and are unchanged (largest sampled difference 4.3e-14).
- **Curves kept:** every key is a Catmull-Rom key; only keys that change nothing were dropped, and that was checked
  by sampling.
- **Rig** (`client/BigLurkerRig`, both builds): the one-shot clips are faded in and out over their first and last
  frames, by the creature's state (grabbed, lifted, landed, calming). A new `enraged` input comes from the entity.
- **A bug found and fixed:** some angles in the new clips are written a full turn apart from the clip they join
  (for example a leg at 206.7° against −153.3°). Blending those the long way round spins the limb. The new clips now
  blend the short way (`overShort`, only used by the four new clips; the old clips are untouched), and the join test
  compares angles modulo 360°.
- **Fallback:** without GeckoLib the built-in model is drawn as before; the new clips only exist in the GeckoLib
  path. The animation file is still read on a worker thread (since 2.9.2), never on the render thread.

| Animation file | Before | After |
|---|---|---|
| clips | 53 | 57 |
| keyframes | 83,067 | 95,144 (+12,077) |
| size | 5,184,256 bytes (gzip 563,742) | 5,933,482 bytes (gzip 646,759) |
| one full read (dev client, see 25) | — | 75–259 ms, median 170 ms (worker thread) |

`tools/check_jar.py` now fails a jar that lacks any of the four new clips.

## 23. Optional seasonal title screen — IMPLEMENTED (client only)

- **What it draws:** fog rising from the bottom of the title screen's background, with soft wisps drifting slowly
  across, and now and then a tall dark figure standing in it at either edge, fading in and out over about half a
  minute. No flashing, no sound, nothing loaded from the network.
- **Where:** `mixin/TitleScreenMixin` draws it just before the logo (`require = 0`: if another mod replaces the
  title screen, nothing is drawn and nothing breaks). The logo, splash text, buttons and anything other mods add
  stay on top and work as before (the Forge "Mods" button and the Realms button were checked on screen).
- **Switch:** a small "Fog: on / Fog: off" button in the top-left corner of the title screen, before any world is
  loaded, with a tooltip. It is the client setting `seasonalMenu` (default `on`): `on`, `off`, or `december` (only in
  December, by the computer's own calendar; the date is read on that computer and never sent anywhere).
- **Accessibility:** with the existing `screenEffects` setting off, the fog holds still.
- **A bug found and fixed:** the fog gradient is drawn through a render type whose clean-up turns blending off; the
  wisps after it came out as solid pale blocks. Blending is now switched back on after the gradient (seen fixed in
  the screenshots).
- **Seen on screen (Forge, `-PfoglurkerScene=menu`):** 1280×720 at the default GUI scale, at GUI scale 2, in a
  small 854×480 window, and switched off (`foglurker_menu_1_default`, `_2_gui2`, `_3_small_window`, `_4_off`).

## 24. NeoForge 1.21.1 — IMPLEMENTED (16 Dec, at the owner's request)

Deferred through batch 5 because NeoForge had not been approved. On 16 Dec the owner asked for it ("get me the
neoforge 1.21.1, one"), so it is now the third active build (CLAUDE.md updated): `foglurker-1.21.1-neoforge`.

- **What it is:** the Fabric 1.21.1 game code, unchanged where the game is concerned, on NeoForge 21.1 (ModDevGradle
  2.0, NeoForge 21.1.268), with GeckoLib 4.9.6 for NeoForge packed inside (jar-in-jar) and the Simple Voice Chat API
  as an optional compile-only dependency. NeoForge 1.21.1 runs with Mojang's names, so the Fabric build's mixins apply
  as they are (two mixin configs, 28 mixins; the optional one stays optional).
- **What differs:** only the loader glue. Registration runs once from the first `RegisterEvent` (NeoForge unfreezes
  every registry for the whole registration phase, so the shared registration code is called as it is). Networking
  uses NeoForge's payload registrar (optional, so a vanilla client is not refused). Server, player, block and chat
  events use their NeoForge equivalents. The crucifix stops the killing blow at the same moment as on Forge
  (`LivingDamageEvent.Pre`, damage set to 0). The loader calls (fake players, loaded mods, the config folder, block
  breaking permission) go through one small `util/Loader` class.
- **Tests:** the same 141 game tests as the other two builds, in a separate dev-only test mod (`foglurker_gametest`),
  all passing. Three of them needed loader-neutral rewrites: resources are read through the main mod's own class
  (each mod has its own module on NeoForge), and the leftover-hand check looks for the entity being absent (NeoForge
  refuses it before it is added; Fabric adds and then removes it).
- **On screen:** the dev showcase ran the whole client script on NeoForge: the fog, the disguises, the creature
  hunting at night (from 53 to 19 blocks), the in-game self-check (server 76 passed, 0 failed; on the client only
  the dev account's missing Mojang skin failed, as on every dev run), the fog surge, the statues and the face under
  the bed (eight screenshots).
- **Jar:** `FogLurker-2.11.0-NeoForge-1.21.1.jar` passes `tools/check_jar.py neoforge` (which now knows NeoForge:
  `META-INF/neoforge.mods.toml`, its mixin entries, GeckoLib inside) and the secret scan.

## 25. Performance — IMPLEMENTED (measured; one demonstrated hotspot fixed, nothing else changed)

### How it was measured

All on this machine: 4 cores, 16 GB, no GPU (Mesa llvmpipe software rendering, 1280×720), Java 17 (Forge) and
Java 21 (Fabric). The same world copy (seed 20261211), the same field, view and settings for every scenario. Frame
time is the time between two frames (every frame counted); tick time is Minecraft's own record of each whole server
tick. Median and tail (p95, p99, max) are reported; nothing is turned into a percentage.

- **Server, headless** (`serverTickTimesAreMeasuredForEachScenario`, batch `perf25`, both builds; part of the normal
  test run): one player on a sealed field; 200 ticks of warm-up, then 200 ticks each of: idle, one creature stalking,
  one hunting, three players each hunted, the crucifix scene with its 10 clouds and two 28-part hands, the enraged
  chase, and idle again. A hunting creature is put back at the far end whenever it gets within 8 blocks, so the
  chase (and its pathfinding) never stops. The test fails only if a scenario was not measured or its median tick is
  over 50 ms.
- **Client** (Forge dev showcase, `./gradlew runClient -PfoglurkerShowcase -PfoglurkerScene=perf`): 18 s of warm-up,
  then 20 s each of idle, the creature's fog (0.7), a chase (one creature hunting you from 30 blocks off, sent back
  when it gets within 6), the crucifix scene, the enraged chase, and idle again; GUI on, render distance 12, frame
  limit off, vsync off. The integrated server's ticks are read in the same windows. Screenshots
  `foglurker_perf_1_idle` … `_6_idle_again` confirm each scenario was on screen.
- **Profile:** the same client scene once more with Java Flight Recorder (`-PfoglurkerJfr=FILE`, profile settings):
  where the CPU time and the allocations go, by method.
- **Loading:** the animation file read (5 times in the running client) and the existing load-time probe
  (`-PfoglurkerLoadTest=NAME`: game start to title screen, new world to standing in it), compared with 2.11.0.

### Results: server ticks (ms, headless game-test server, 200 ticks each)

**Forge 1.20.1** (the fourth Forge run, alone on the machine; Java 17; the test server also holds what earlier tests left
loaded, about 70 entities):

| Scenario | median | mean | p95 | p99 | max | entities, creatures, GC |
|---|---|---|---|---|---|---|
| idle | 1.98 | 2.07 | 2.55 | 3.18 | 6.39 | entities 70, creatures 0, GC +0 (0 ms) |
| stalking | 2.28 | 2.51 | 3.60 | 4.23 | 7.45 | entities 72, creatures 1, GC +0 (0 ms) |
| hunting | 3.60 | 3.73 | 4.83 | 5.35 | 6.67 | entities 72, creatures 1, GC +0 (0 ms) |
| three hunted | 2.35 | 2.62 | 4.03 | 4.42 | 4.53 | entities 76, creatures 3, GC +0 (0 ms) |
| cinematic | 2.12 | 2.47 | 3.22 | 8.34 | 24.51 | entities 138, creatures 1, GC +0 (0 ms) |
| enraged chase | 2.79 | 2.69 | 3.43 | 4.88 | 8.52 | entities 72, creatures 1, GC +0 (0 ms) |
| idle again | 2.09 | 2.15 | 2.87 | 3.91 | 5.40 | entities 71, creatures 0, GC +0 (0 ms) |

**Fabric 1.21.1** (the third Fabric run, alone on the machine; Java 21):

| Scenario | median | mean | p95 | p99 | max | entities, creatures, GC |
|---|---|---|---|---|---|---|
| idle | 0.72 | 0.83 | 1.18 | 1.71 | 11.99 | entities 1, creatures 0, GC +3 (19 ms) |
| stalking | 1.41 | 1.43 | 1.89 | 2.20 | 2.96 | entities 2, creatures 1, GC +0 (0 ms) |
| hunting | 1.58 | 1.69 | 2.42 | 4.01 | 5.42 | entities 2, creatures 1, GC +0 (0 ms) |
| three hunted | 1.39 | 1.52 | 2.41 | 3.20 | 3.78 | entities 6, creatures 3, GC +0 (0 ms) |
| cinematic | 1.16 | 1.31 | 1.72 | 2.99 | 19.90 | entities 68, creatures 1, GC +0 (0 ms) |
| enraged chase | 1.09 | 1.13 | 1.60 | 2.11 | 2.74 | entities 2, creatures 1, GC +0 (0 ms) |
| idle again | 0.48 | 0.52 | 0.73 | 1.07 | 4.52 | entities 1, creatures 0, GC +0 (0 ms) |

**Reading it:** every scenario stays far inside the 50 ms tick budget: medians 1.98–3.60 ms (Forge) and 0.48–1.58 ms
(Fabric), p99 at most 8.34 ms. A creature that stalks or hunts adds about 0.3–1.6 ms to the median tick; three
creatures hunting three players measured no more than one. The crucifix scene's single worst tick (19.9 ms Fabric,
24.5 ms Forge) is most likely the tick its 66 cloud and hand parts are spawned (not isolated further); its median is
as low as a chase's. The Forge server's own idle varies from run to run by about as much as these differences (an earlier run, before the warm-up was
added, had idle at 4.1 ms and the creature scenarios at 2.1–3.3 ms).

### Results: client frames (ms, Forge, software rendering; about 130–160 frames each)

| Scenario | median | mean | p95 | p99 | max | notes |
|---|---|---|---|---|---|---|
| idle | 146.57 | 148.51 | 210.40 | 242.58 | 290.62 | 164 entities, 84 particles, GC 4 (121 ms) |
| fog 0.7 | 138.82 | 140.34 | 163.68 | 182.57 | 200.48 | GC 1 (9 ms) |
| chase | 150.75 | 149.92 | 183.30 | 204.03 | 211.06 | GC 1 (5 ms) |
| crucifix scene | 129.72 | 134.90 | 174.19 | 240.51 | 242.70 | 100 particles; GC 1 (6 ms) |
| enraged chase | 123.91 | 127.24 | 156.86 | 168.41 | 172.29 | GC 1 (6 ms) |
| idle again | 125.84 | 127.57 | 152.03 | 171.37 | 171.74 | GC 1 (11 ms) |

Integrated server in the same run (same machine, so it competes with software rendering for the CPU): median
11.8–18.1 ms, p95 24.2–37.0 ms in every scenario; the highest values are in the first (idle) window.

**Reading it:** with software rendering the frame is almost all drawing the world, and the scenarios differ by less
than the run-to-run noise (an earlier run of the same scene had idle 135.3, fog 155.5, chase 144.5, crucifix 152.3, enraged
150.2, idle again 128.3 ms median). No scenario is measurably slower than idle here. Real GPU frame times were not
measurable on this machine (owner checklist item 12).

### Profile (Java Flight Recorder, one client run of about 2 minutes)

- **CPU** (stacks recorded 64 frames deep): 6,438 Java samples; 23 of them (0.4%) had any Fog Lurker method on the stack, and of those most were the
  measurement itself (the 5 extra animation-file reads). On the render thread, the creature's rendering, the fog
  wisps and the depth fog together were under 2% of samples. The rest is Minecraft: chunk generation and lighting
  (noise, aquifers, palettes) on the worker threads, and the server tick.
- **Allocation:** the one Fog Lurker hotspot: `DivineIntervention.setPose`, about 154 MB in the sampled allocations
  during the crucifix scene (15 s in that recording), the largest by far of any mod method. Each of the scene's 66 parts was moved every
  2 ticks by saving the whole entity to NBT, editing the tag and loading it back.
- Nothing else of the mod's showed up: the director's scans, pathfinding, the new title screen (not drawn in a world),
  the animation rig and the network packets were all below the noise.

### The one change: moving the crucifix scene's parts directly

- `brain/DivineIntervention.setPose` now sets the transformation and interpolation directly, through a small optional
  mixin invoker (`mixin/DisplayInvoker`: Minecraft's own private setters; on Forge 1.20.1 `setTransformation`,
  `setInterpolationDuration`, `setInterpolationDelay`; on Fabric 1.21.1 `setTransformationInterpolationDuration` and
  `…Delay`). If the mixin does not apply, it falls back to the old NBT way (logged once). The False Salvation sky
  uses the same code and gets the same gain.
- **Same result:** `theCrucifixPartsMoveDirectlyExactlyAsTheNbtWayDid` poses one display each way and compares the
  saved `transformation`, `interpolation_duration` and `start_interpolation`: identical. It also checks that the direct
  way is the one in use.
- **Measured** (the same test; one whole scene's worth of moves, 66 parts × 330 rounds = 21,780, after warm-up):

| Build | Direct (new) | NBT (old) |
|---|---|---|
| Forge 1.20.1 | 8.6 ms, 7.1 MB allocated | 274.4 ms, 391.3 MB allocated |
| Fabric 1.21.1 | 2.4 ms, 7.1 MB allocated | 199.9 ms, 329.6 MB allocated |

(An earlier Forge run: 5.4 ms / 6.3 MB against 376.2 ms / 390.0 MB.) Per scene, that is about 0.2–0.37 s of server time and 0.33–0.39 GB of garbage saved; spread over
the scene's ticks, from about 0.3–0.6 ms a tick to under 0.02 ms.

- The scene's visuals are unchanged (same values, same 2-tick glide); the existing crucifix tests (banish, escape,
  cleanup, unload mid-scene) pass unchanged.

### Loading

- Animation file (5,933,482 bytes, 57 clips), one full read on the running client: 75–259 ms (15 reads over three client runs, median 170 ms; the first read of each run 170–259 ms). It is read on a worker
  thread when resources load (since 2.9.2), never on the render thread; until it is ready the built-in model is drawn.
  The file grew by 14% this release (four clips); not a hotspot, so not changed.
- Game start and world creation (`-PfoglurkerLoadTest`, same seed as before): title screen in 17.00 s, a new world created and joined in 39.12 s, then 30 s in it at an average tick of
  20.5 ms and 9.6 frames a second (2.11.0 on the same machine: 19.60 s, 37.35 s, 19.25 ms, 8.8 fps). Within the
  noise of this shared machine: no change shown.

### Not measured / unavailable

- Real GPU frame times (no GPU here); Fabric client frame times (the Fabric dev build has no scene harness; its
  client code is the same as Forge's apart from loader calls); several real clients at once (simulated with three
  test players on the server); a dedicated server (the EULA is never accepted).

## Builds, jar checks and secret scan

| Jar (local only, `scratchpad/xmas-candidate/`) | `tools/check_jar.py` | Secret scan |
|---|---|---|
| Forge 1.20.1 (metadata still 2.11.0; 5,064,864 bytes) | OK: 1 mixin config, 10 mixins (refmap entries for `DisplayInvoker` and `TitleScreenMixin` present), GeckoLib 4.8.6 inside, 774 files | clean |
| Forge 1.20.1, slim (no GeckoLib inside) | not a release artifact | clean |
| Fabric 1.21.1 (4,723,726 bytes) | OK: 2 mixin configs, 27 mixins (the invoker remapped to intermediary names), GeckoLib 4.9.6 inside, 793 files | clean |

- The jars keep `mod_version` 2.11.0 because the version is decided on release day (CLAUDE.md). They are named
  "xmas-candidate" so they can never be mistaken for the 2.11.0 jars already handed out; those are untouched in
  `scratchpad/deliver-2.11.0`, and the build folders' 2.11.0 files were put back to the handed-out ones.
- Not committed, not handed out. The release jars are built again on 24 Dec after the version bump.
- **Secret scan** (`scratchpad/secret_scan.py`, every file in each jar and in the jars inside it): Google API keys,
  private keys, common token formats, e-mail addresses, local paths (`/home/user/`, `/root/`), password-like
  assignments, and any trace of the private jar-access tool. Clean for all three. The scanner itself was checked
  against a test jar with planted samples (it found all three).

## Test runs (batch 5)

| Run | Result |
|---|---|
| Forge, first run (before the title-screen test was added) | 134/135: `held_grabbed ends on held_struggle: leg_r rotation`. Real: angles a full turn apart (see 22); fixed with short-way blending and a modulo-360° comparison |
| Fabric, first run (compiled before that fix) | 134/135, the same failure |
| Forge, second | **136/136** |
| Fabric, second | **136/136** |
| Forge, third (performance tests added) | **138/138** |
| Fabric, third (alone on the machine: the Fabric performance numbers) | **138/138** |
| Forge, fourth (alone: the Forge performance numbers) | 137/138: the batch 3 belongings test hit Forge's config re-read race (see Tests); fixed in the test |
| **Forge 1.20.1, final** | **All 138 required tests passed** |
| **Fabric 1.21.1, final** | **All 138 required tests passed** |
| Forge showcase `menu` | twice: the first showed the fog wisps as solid blocks (fixed); the second as intended |
| Forge showcase `perf` | three times: with the flight recorder, then twice without (the last is the one reported) |
| Forge load-time probe `xmas25` | exit 0 (numbers above) |
| Builds, `check_jar.py`, secret scan | all OK (above) |

The EULA was not accepted (`eula=false`). No jar was handed out.

## Release readiness

**READY FOR OWNER TESTING.** Every automated gate passes on both active builds: all 138 game tests each, both
jars built and checked, no secrets in them. Feature 24 (NeoForge) followed on 16 Dec (now 141 tests on all three builds); nothing is blocked; there are
no placeholder assets. What remains is the owner's: the manual playtest below (the whole cinematic, the sound mix,
visibility, balance, real-GPU performance, both church variants, multiplayer, an old world), choosing the version, and
confirming the 24 Dec 12:00 release. No public beta, nothing published.

## Tests (batch 5; both builds)

| Test | What it proves |
|---|---|
| `theSecretChristmasAdvancementsComeOnlyFromWhatHappened` | all six load, hidden, with names; none is given for nothing; each comes from its real event (scene starts, banished, escaped, rage survived or the creature killed in its rage, a real bell, a prophecy come true); a bystander gets none; never twice, also after the progress is saved and read back |
| `theNewCrucifixAnimationsJoinTheClipsAroundThem` | 57 clips; the four new ones have their lengths, loop flags and whole-body tracks; every key is Catmull-Rom; each starts on the pose it comes from and ends on the pose it goes to (angles compared modulo 360°) |
| `theSeasonalTitleScreenFollowsItsSetting` | `on` / `off` / `december` (each month), unreadable values fall back to `on`, the validator, and the button's toggle |
| `serverTickTimesAreMeasuredForEachScenario` | feature 25's server measurement (see the tables); every scenario measured and inside a tick |
| `theCrucifixPartsMoveDirectlyExactlyAsTheNbtWayDid` | the optimisation gives exactly the old result, is in use, and allocates far less |

Also changed: `disturbedBelongingsAreMovedButNeverLostCopiedOrChanged` (batch 3) now picks the belongings mode through
a test override (`SignsOmens.modeForTests`) instead of rewriting the config file mid-test. In one Forge run it failed
("the lid lifts") at the moment Forge was re-reading `foglurker-common.toml` while the neighbouring tests were
rewriting it, so the mode it had just set was read back as the default. This is the same Forge config race seen in
batch 4; the game's behaviour is unchanged.

## Final gates (all 25 features)

- **Feature statuses:** audited above (Status table). 24 IMPLEMENTED, 1 DEFERRED (24, not authorized), none BLOCKED, no
  placeholders. Dependencies: every batch reuses the earlier ones' state machines (the crucifix's scene → enraged →
  chase music → aftermaths → advancements); no missing dependency.
- **Builds and tests:** see "Test runs (batch 5)". Both jars built locally, checked with `tools/check_jar.py`,
  scanned for secrets; kept in the scratchpad, not committed, not handed out.
- **Old worlds:** this batch adds no saved data (advancements are vanilla, per player; the title screen setting is
  a client config key that is added with its default). Every Christmas field in `FogLurkerSavedData` is read with
  a default when missing, so a 2.11.0 world loads unchanged (`damagedSaveKeepsTheRest` and the save tests of each
  batch); impossible-criterion advancements cannot be granted retroactively. A 2.11.0 world was not opened in the
  client (owner checklist item 14).
- **New worlds:** generation with the churches is covered by `churchesAreRegisteredWithTheirLootAndTemplates`,
  `structuresSitOnTheGround` and `structuresAssembleAndPlace`, and the load-time probe created a new world.
- **Both intervention outcomes and all chase clean-up:** `banishmentCarriesItAwayAndCleansUp`,
  `escapeEnragesItOnceAndTheChaseEnds`, `survivingTheEnragedChaseEndsItCleanly`,
  `unloadingMidInterventionLeavesNothingAndChangesNoEntityListAtOnce`, `crucifixAnswersOnlyTheLurkersKillingBlowOnce`.
- **Multiplayer isolation** (with test players, not real clients): the batch 2–4 tests that check a second player gets
  nothing, plus the advancement bystander check above.
- **Inventory conservation:** `disturbedBelongingsAreMovedButNeverLostCopiedOrChanged` (exact contents, NBT included).
- **Accessibility settings:** `accessibilityVolumeOnlyTouchesItsOwnSounds` and the client settings `screenEffects`,
  `cameraShake`, `flashes`, `scareVolume`; the new title screen holds still with `screenEffects` off.
- **Secrets in packages and diagnostics:** the jar scan below; `diagnosticsHoldNothingPersonal` for the diagnostics
  export.

## Decisions and deviations (batch 5)

- **24 was DEFERRED without asking**, as the prompt instructs when NeoForge has not been approved; it was done on
  16 Dec when the owner asked for it.
- **The title screen is on by default** (`seasonalMenu = "on"`), because the prompt asks to avoid real-world dates
  unless configured; `december` is there for owners who want it seasonal only.
- **Two of the six requested animations already existed** (resisting = `held_struggle`, escaping = `break_free`, from
  batch 1). They were reused rather than duplicated; the four missing transitions were added.
- **Only one optimisation**, because only one hotspot was demonstrated. The animation file grew 14% and reads in about
  0.1–0.26 s on a worker thread; it was left as it is.
- **Client frame times on Fabric were not measured**: its dev build has no scene harness, and its client code is the
  same as Forge's apart from loader calls.
- **The perf harness is dev-only:** the server measurement is a game test, the client one a showcase scene, and the
  flight recording a dev Gradle flag. None of it ships in the jar (`check_jar.py` rejects test classes).

## Not verified (batch 5)

- Real GPU frame rates, a real 2.11.0 world opened in the client, several real clients, a dedicated server (EULA never
  accepted), Simple Voice Chat with real audio, live Gemini calls: none were possible here. All are on the owner
  checklist.
- The Fabric client's drawing of the new animations and title screen (compile- and test-checked only).
- The new advancements' toasts and tab were seen in the client once (the perf run showed "Divine Intervention" being
  reached), not each one.

## Files (batch 5)

**New** (both builds):
- `client/SeasonalMenu.java`, `util/SeasonalMenuRule.java`, `mixin/TitleScreenMixin.java`, `mixin/DisplayInvoker.java`
- six advancement files (`data/foglurker/advancements/` on Forge, `advancement/` on Fabric)

**Changed:**
- `world/ModAdvancements` (the six names, `hidden`), and the award points in `LurkerBrain`, `DivineIntervention`,
  `FogLurkerEntity`, `WinterOmens`, `SignsOmens`
- `client/BigLurkerRig`, `client/BigLurkerBody` (the four new clips, short-way blending, the `enraged` input)
- `brain/DivineIntervention` (parts moved directly, NBT fallback, test seam), `brain/SignsOmens` (test override)
- `config/FogLurkerConfig` (`seasonalMenu`), Forge `client/ClientEffects` and Fabric `client/ClientSetup` (the button)
- the mixin configs (Forge `foglurker.optional.mixins.json`; Fabric `foglurker.mixins.json` and
  `foglurker.optional.mixins.json`), `lang/en_us.json`, `rig/big_lurker.animation.json`
- `tools/advancements.py`, `tools/geckolib/big_lurker_anims.py`, `tools/check_jar.py`
- tests: `FogLurkerGameTests` (5 new, 1 changed), Forge `ClientShowcase` (scenes `menu`, `perf`), Forge
  `build.gradle` (scene `menu` without a world; `-PfoglurkerJfr`)

## Owner test checklist — the whole Christmas release (private; Forge 1.20.1 first, then Fabric 1.21.1)

Survival, cheats on, a new world and a copy of an old 2.11.0 world. The per-batch checklists above hold the details;
this is the full pass. Nothing below has been seen by a person yet: every item is open until the owner ticks it.

**The cinematic (features 1–3, 19–22)**
1. Hold a Crucifix (from a church chest, or `/give @s foglurker:crucifix`) and let a Fog Lurker land a killing blow.
   - The ground rumbles, clouds gather overhead and part, two large hands come down, one closes on it.
   - The grab is a jolt, then a struggle (`held_grabbed` → `held_struggle`); no limb spins on the way.
   - Banished (about 70%): it is lifted, swaying (`held_lift`), into the clouds; the death message reads
     `FogLurker was slain by "UNKNO??" with CRUCIFIX`; a warm golden calm follows for a while; advancements
     Divine Intervention and A Christmas Miracle appear (hidden until then).
   - Escaped (about 30%): it tears free, lands about 50 blocks away (`enraged_land`), eyes red, twice as fast; the
     chase music starts for you only; the fog turns colder; God Has Abandoned Us appears.
   - Survive 45 s: it calms (`enraged_calm`) and leaves; Against All Odds appears. Or kill it while enraged: the same.
2. Repeat both outcomes in a cave and under a roof: the simpler scene, no hands through the ceiling.
3. During the scene: log out, die, change dimension. Nothing is left behind (no hands, clouds, music, red eyes).
4. Client settings: `cameraShake=false`: the camera is never shaken or turned; `flashes=false`: no flashes;
   `screenEffects=false`: no tint, and the title-screen fog holds still.

**Sound mix**
5. Chase music, divine-intervention sound, church bells, False Salvation choir, against the game's own music and
   ambience. Check the Music and Hostile sliders and `scareVolume` (0 = silent). Is anything too loud or too quiet?

**Churches (features 4–5)**
6. `/foglurker locate church` (both variants): sits on the ground, not over water, loot has the crucifix rarely;
   the corrupted one feels wrong but is not gory.

**Winter, signs, atmosphere (features 6–20)**
7. Bells, False Salvation, winter fog, footprints, frozen figures, presents, prophecy book, tree apparition, false
   death messages, disturbed belongings, candles, reflections, the midnight event: each once, each switched off once
   in the config (it must then never happen). Silent Night appears after a real bell; He Was Watching after a
   prophecy comes true.
8. Disturbed belongings: count a chest's items before and after: same items, same counts, same names/enchantments.

**Title screen (feature 23)**
9. Start the game: fog along the bottom of the title screen, the odd figure at the edges. The logo, buttons, splash
   and the Mods button work as before. Click "Fog: on" → off, restart: still off. Try a small window and GUI scale 4.
10. With a menu mod or resource pack that changes the title screen (if you use one): nothing breaks.

**Balance**
11. Is 70/30 right for banish/escape? Is 45 s of rage too long? Is the crucifix too common in church chests?

**Performance (feature 25)**
12. On your own PC (real GPU), F3 open: frames per second standing still, in the creature's fog, in a chase, during
    the cinematic. Any stutter when the hands appear? (Measured here only with software rendering.)

**Multiplayer**
13. Two players: only the saved player sees the scene's camera effects, hears the chase music and gets the
    advancements; the other sees the hands and clouds but nothing is forced on them.

**Old world**
14. Open a 2.11.0 world: it loads, nothing is reset, no advancement is given for something that happened before.

**Fabric 1.21.1**
15. Repeat 1, 6, 9 and 12 on Fabric (its client drawing has only been compile- and test-checked).

## Draft changelog (private, for the owner's release notes; not published)

Version to be chosen by the owner on 24 Dec under CLAUDE.md (new features → 2.12.0; 3.0.0 only for a brand new
model, which this release does not have).

- **The Crucifix:** a rare relic from old churches. Held when the Fog Lurker's blow would end you, it answers once,
  with a scene in the sky. What happens next is not always mercy.
- **Enraged:** what tears free of the light hunts faster, and one blow ends everything. Survive it.
- **Chase music** that plays only for the one being hunted.
- **Churches:** abandoned and corrupted, out in the world.
- **Winter omens:** bells where no bell should be, a sky that opens for nothing, cold fog, footprints in the snow,
  figures that are not there when you come close.
- **Signs:** wrapped presents nobody left, a book that knows what comes, a decorated tree far off, deaths that did
  not happen, belongings that are not quite where you left them.
- **Atmosphere:** candles that die at the wrong moment, a reflection that is not yours, something at midnight, and
  what the sky leaves behind after the crucifix.
- **Naughty or nice**, and what happens when Santa is furious.
- **Six secret advancements.**
- **New animations** for being grabbed, lifted, landing in rage and calming.
- **A foggy title screen** (switch it off with the button in the corner).
- **Performance:** the sky scene's parts are moved far more cheaply.

(Teaser wording above is a draft: the owner decides how much to reveal.)

## Asset manifest (everything new in the Christmas release; all original)

| Asset | Bytes | sha256 (first 12) | Made by |
|---|---|---|---|
| `sounds/music/chase.ogg` | 384,096 | a9cdfe398dfa | `tools/sounds/make_christmas_sounds.py` (numpy synthesis, no samples) |
| `sounds/event/divine_intervention.ogg` | 85,829 | 976d1f5b390a | same script |
| `sounds/omen/church_bell.ogg` | 61,209 | 0d8d7a2b5131 | same script |
| `sounds/omen/false_salvation.ogg` | 52,239 | ba743ac18d38 | same script |
| `textures/item/crucifix.png` | 224 | 77a64503e460 | `tools/textures/crucifix.py` |
| `textures/block/corrupted_present_{top,side,bottom,bow}.png` | 628 / 651 / 631 / 280 | 4c37fc1f1c1f / bc9abcb3bd7f / b846315ff3e8 / cde7f76376d1 | `tools/textures/corrupted_present.py` |
| `textures/misc/footprint.png` | 154 | 1d47953e33ce | `tools/textures/footprint.py` |
| `textures/misc/reflection_silhouette.png` | 2,343 | a97ce6c6ffec | `tools/textures/reflection_silhouette.py` (also the title screen's figures) |
| `structures/abandoned_church.nbt`, `corrupted_church.nbt` (Forge; Fabric has its own copies for 1.21.1) | 4,242 / 4,499 | 99dcbd202346 / dfc36aa7dc5d | `tools/structgen/churches.py` (vanilla blocks only) |
| `rig/big_lurker.animation.json` (10 Christmas clips added in batches 1–5) | 5,933,482 | cd71974f12ea | `tools/geckolib/big_lurker_anims.py` + `dedup_keys.py` |
| Divine hands and clouds | — | — | no files: vanilla block displays posed in code (`brain/DivineHand`, `brain/DivineIntervention`) |
| Advancements (6), lang strings, loot tables, worldgen JSON | — | — | `tools/advancements.py` and hand-written data |

No DOORS assets, no assets from any other game, no third-party samples, no placeholders. The owner-supplied
texts listed in CLAUDE.md's rules are unchanged.

## Winter menu update • Fog Lurker splash texts

Private work on Forge 1.20.1 and Fabric 1.21.1, both still 2.11.0. This supersedes the older title-screen description above. The winter view now has a single stationary creature. The Fog button controls mist, and seasonalMenu selects the background. See FOGLURKER_PANORAMA_REPORT.md for the background checks.

### Splash selection

In the client config under `[accessibility]`, `splashChance` is an integer percentage. The default 75 leaves a 25% chance for Minecraft's normal selection, including resource packs and holiday messages. Zero always defers to the existing selection. At 100 a loaded custom pool always wins unless an earlier mod handles the request. The setting is independent of fog and background preferences. Vanilla still controls splash visibility, position, color, scaling and animation.

Each active project adds the following files or changes.

- `src/main/resources/assets/foglurker/texts/splashes.txt` contains the exact 50-line UTF-8 input. No vanilla file is replaced.
- `src/main/java/com/foglurker/client/SplashPool.java` reads a new snapshot on reload. Blank lines and repeated entries are skipped. Missing, unreadable, malformed or empty resources clear the pool, so a failed reload cannot leave stale text.
- `src/main/java/com/foglurker/mixin/SplashManagerMixin.java` hooks the typed resource apply method and fresh getSplash requests. It returns a vanilla SplashRenderer only for a custom choice. There is no frame hook, player lookup, network call or external service. An already selected line stays on the current screen.
- `src/main/resources/foglurker.optional.mixins.json` registers this as an optional client mixin. `src/main/java/com/foglurker/config/FogLurkerConfig.java` defines the range and default.

### Automated splash checks

`tools/SplashPoolTest.java` ran against each project's real pool and file. Both matched the original SHA-256 `e1e40bfe6313c3e9be5bd38edfeb141675000035e9aa79f152c6326ae0509c7c`. Both selected all 50 distinct entries and exactly 7,552 custom results in 10,000 seeded requests at 75%. Both passed 0%, 100%, replacement, missing file, recovery, empty file, malformed UTF-8 and duplicate/blank handling.

To repeat from the repository root with a JDK 17 or newer, run

```sh
testfile="$PWD/tools/SplashPoolTest.java"
for target in . foglurker-1.21.1-fabric; do
    (cd "$target" && out=$(mktemp -d) &&
     javac -encoding UTF-8 -d "$out" src/main/java/com/foglurker/client/SplashPool.java "$testfile" &&
     java -ea -cp "$out" SplashPoolTest)
done
```

### Builds and visual review

Both Gradle builds and both dev client runs passed. `tools/check_jar.py` passed on both local JARs. The text files inside both JARs matched the supplied bytes. The Forge refmap includes both SplashManager methods. No version changes, public uploads or releases.

The temporary client profiles used 100% for reliable screenshots, then were restored. Forge showed “Go outside.” and Fabric showed “That wasn't there yesterday.” in the normal animated yellow splash. The choice stayed stable through GUI-scale and window changes, fog off/on, the vanilla background, resource reload and fullscreen. The private review archive contains eight new captures per loader under `screenshots/splashes`. The two title screens passed `tools/panorama/check.py`. Comparing rows 300–659 of the 1280 × 720 fog-off view against pre-splash captures gave identical pixels on Fabric. Forge differed only at the 24 × 24 Mods notification icon. The panorama assets, fog rendering and controls were unchanged by the splash addition.

The selection code is called from getSplash only. The client runs exercised a real resource reload with the current text retained. Resource replacement, missing files, the probability endpoints and seeded distribution were checked in the standalone test. No third-party menu replacement was installed. Earlier server-side panorama regression runs are separate from these client tests. Those Forge runs reported world-dependent tree, structure-height or ship-placement failures. No gameplay or server test assertions were changed for this work.

### Integration into the repository (16 Dec)

The winter menu and splash work above arrived as a set of changed files on top of e14a8c2 and was applied unchanged,
after a review of every file (client-only mixins in the optional configs with `require = 0`, no network, no new
saved data; the tool scripts only read and write local images). The painting shows the mod's own creature in an
original blocky forest.

- **Splash test** (`tools/SplashPoolTest.java`): passed on both builds (50 lines, 7,552 of 10,000 custom at 75%).
- **Game tests:** Fabric 1.21.1 passed 138/138 with the menu files alone. Forge 1.20.1 failed one,
  `theChristmasTreeStandsFarOffInSightAndOnlyInTheDark` ("no entity was made for it"), the same world-dependent
  failure reported above. The check asserted that no non-player entity at all stood within 60 blocks, so any mob
  in a freshly generated test world failed it whatever the tree did. It now compares the entities before and after
  the tree calls (they run in the same tick), which is what it means to check; the tree code is unchanged. After
  that: **Forge 138/138, Fabric 138/138**.
- **On screen** (dev showcase `menu`, both clients, eight screenshots each): the painting with the creature to the
  right of the buttons, a Fog Lurker splash, the Fog button switching the mist, `seasonalMenu=off` giving the vanilla
  panorama with no extra button, a wide window, after a resource reload, and full screen. `tools/panorama/check.py`
  passed on the Forge captures.
- The structure-height and ship-placement failures reported above did not occur in these runs.

## Owner playtest fixes (16 Dec)

The owner's Fabric 1.21.1 playtest (a video of a failed banishment on a beach) found two bugs. Both were in code shared
by all three builds, so all three are fixed.

- **"When the creature was dropped it just despawned."** After it breaks free it lands 45 to 55 blocks away, enraged.
  The attack phase gives up on anything more than 48 blocks away (and on a creature that has used up its bites), so
  as soon as its 3 s head start ended it usually vanished. On Forge the owner's landing spot was simply closer. The
  enraged chase now has only its own ends: the configured chase length, more than 128 blocks away, a minute and a
  half without getting any closer, or the target escaping into water.
- **"The clouds are bugging."** The scene's 66 parts are moved every 2 ticks. A part that had not moved (the closed
  cloud ring before the sky parts, a waiting hand) was sent again anyway. Each send restarts the client's
  interpolation, and when the shape itself has not changed Minecraft does not make a new starting point, so the part
  replayed its last move from the beginning. For the clouds that move was the flight up from the ground where they
  were made, so every 2 ticks they jumped between there and the sky. A dev-client log of every frame showed 529 such
  jumps in one scene before and none after (the 8 left are the hand's real, fast break-free gesture at about 15 fps).
  Now a part is sent only when it moves, and its first pose is set at once.
- **The hand passing through the camera.** The killing blow comes from arm's length, and the scene used to play out
  where the creature stood, so the giant hand closed around the player too. The light now first throws the creature
  back to 9 blocks away, onto ground it fits on (straight back, or a little to either side; where nothing fits it
  stays put).
- **Tests:** three new game tests (a still part is not sent again and its first pose is immediate; a blow at arm's
  length throws it clear of the hand; the enraged chase is not called off by its landing distance) and a fix to the
  presents test (other players' saved homes from earlier tests are set aside for all of its present calls, not just
  the first). **Forge 141/141, Fabric 141/141, NeoForge 141/141.**
- **Dev showcase:** Fabric has a `crucifix` scene (`-Pshowcase -PfoglurkerScene=crucifix`) that plays the escape at
  arm's length and logs any part that jumps more than 2.5 blocks between frames.

## Owner requests (16 Dec, evening)

All in Forge 1.20.1, Fabric 1.21.1 and NeoForge 1.21.1.

### "When it gets dropped it disappears without a trace"
The previous fix kept the enraged chase going, but the drop itself still looked like a despawn. Torn free of the hand,
the creature falls from about 16 blocks up; one second later, while it was still in the air, it was teleported 45 to 55
blocks away. Now it comes down where it was dropped: on the dry ground below it, falling in sight, and the fall does not
hurt it. Only if that ground is unsafe (water, where it would scream and vanish) does it go to the nearest dry ground
within 12 blocks; the far spot is the last resort. A game test plays the whole escape with real ticks and checks that it
lands within a few blocks of where it was taken, unhurt and enraged.

### Crucifix recipe
Shaped, iron down the middle and copper across (the owner's second version, the same evening): nothing, iron ingot,
nothing / copper ingot, copper block or iron block, copper ingot / nothing, iron ingot, nothing. One Crucifix. It shows
in the recipe book once the player has a copper ingot, a copper block or an iron block. A game test checks every slot.

### Naughty or nice: one points slider (replaces the earlier scoring)
- **Points, at once, as the owner set them:** killing a passive mob -2, an aggressive mob +2, a villager -5, an iron
  golem -5, the FogLurker +10 (with its consequence kept: the next killstreak is judged twice as harshly for a day);
  harvesting a grown crop +2; tearing up an unripe crop -2; trampling farmland -2. Trading, raids and breeding still count
  at each 40-minute look, from the statistics, as before. Kills only count when they are the player's own.
- **One slider:** nice points above 0, naughty below; never both. Good deeds pay off naughty points first.
- **`/foglurker points`** (anyone): "You currently have 52 naughty points and 0 nice points".
- **Killstreaks:** 5 bad kills (passive mobs, villagers, iron golems) with no more than 1 minute between them. At the 5th:
  "You're on a killstreak! Stop killing things or santa will be mad!!". A minute after the last kill it ends with what it
  cost, e.g. "You've lost: 4 nice points now: 0 and gained 16 naughty points now: 16" / "currently: 0 nice points and 16
  naughty points". Fewer than 5 kills: no message.
- **Santa's mood:** the owner's warning at 200 naughty points, FURIOUS at 250 (`santaWarningPoints`,
  `santaFuriousPoints`; they replace `santaWarningKills`, `santaFuriousKills`, `santaFuriousVillagers` and
  `santaRedemptionPoints`). Forgiven when good deeds bring them back under 200. The 40-minute look now judges how the
  points moved: up is a present (and a step undone), down is a step worse, as before. The owner's texts are unchanged.
- **Saves:** older lists load with 0 points and nothing else lost.
- **Hooks:** crop breaking uses each loader's break event; trampling uses Forge's and NeoForge's farmland event and, on
  Fabric (no such event), an optional mixin on `FarmBlock.turnToDirt`.
- **Tests:** the eight Santa tests were rewritten for the slider, among them one that walks through every deed with real
  kills, breaks and a real trample, the killstreak messages and `/foglurker points`.

### NeoForge review (two waves of reviewers)
Wave 1 read the NeoForge port area by area (events, client and network, registration and packaging, mixins and
integrations); wave 2 tried to disprove each finding against the NeoForge, Fabric and Forge sources.
- **Fixed:**
  - **Crucifix and absorption hearts (NeoForge):** NeoForge takes absorption off after the damage event the Crucifix
    listens to, so a hit the golden hearts would soak up counted as a killing blow and used the Crucifix up. Absorption
    is now taken off first, and the hook runs last (LOWEST) on NeoForge and on Forge, so all three agree on what a
    killing blow is. Game test added (all three).
  - **Scare volume (all three builds):** the `scareVolume` setting only reached the chase music; screams, whispers,
    bells and heartbeats started at full volume. Their starting volume is now capped too (one sound had its own cap,
    removed so it is not applied twice).
  - **The tree apparition in the fog (NeoForge):** what the mod draws at the end of the world was drawn after Minecraft
    had switched the fog off, so the tree stood out sharply through thick fog. The world's fog is now kept for it, as
    on Fabric.
  - **NeoForge menus:** the "where you live" hook now sits on the `openMenu` every menu goes through (NeoForge has two).
  - **Anvil (NeoForge, and Fabric to match):** the Protector of the Fog's anvil block now runs on every return, so
    another mod's anvil recipe cannot get round it.
  - **NeoForge activity:** right-clicking an armour stand counts as activity (not being AFK); sending to a fake player is
    refused safely.
- **Found and left (low impact):**
  - On Forge and NeoForge a server crash skips the shutdown bookkeeping (an escape mid-chase is not counted, and the
    spawn countdown is not floored), as before; Fabric runs it. Fixing it means a new mixin into server shutdown.
  - On Forge and NeoForge crop points are counted just before the block breaks, on Fabric just after; in vanilla the
    two only differ in the debug world.

**Game tests after all of this: Forge 144/144, Fabric 144/144, NeoForge 144/144.**

### The Crucifix: a metal look, and a totem pop
- **New texture** (the owner asked for something metal, then for a silver body with copper accents): 64x64, drawn by
  `tools/textures/crucifix.py` (rewritten). An old cast-metal Latin cross: a silver (iron) upright, side arms of copper
  gone slightly green in the groove and hollows (as it is crafted: iron down the middle, copper across), short arms
  above and to the sides and a long foot, budded three-lobed ends, a recessed silver disc behind the crossing with a
  copper rim, a copper rivet at the heart, a raised border and a cast groove along the beams, lit from the upper left,
  with a fixed-seed wear pattern.
  Original: drawn from shapes in the script, nothing copied from any game or picture. The model is unchanged (a
  handheld item), so it shows in the hand, the inventory and the hotbar.
- **Totem pop:** when the Crucifix answers the killing blow it is used up the way a Totem of Undying is: the totem's
  particle burst around the player (everyone sees it), the totem sound (as before), and on their own screen the
  Crucifix rushes up and spins (Minecraft's own totem animation, `displayItemActivation`, given the Crucifix). Sent with
  the existing omen packet (a new kind), so no new network channel. Seen in the Fabric dev client: a real killing blow
  with a Crucifix in hand (`-PfoglurkerScene=crucifix`) showed the Crucifix spinning up the screen in the burst.
- **Two Crucifixes, one use** (the owner's request): the **Crucifix** made at a crafting table looks new (clean iron,
  bright copper: no rust, no patina); the **Abandoned Crucifix** (`foglurker:abandoned_crucifix`) is what the churches'
  chests now hold, and looks old (rusted iron, copper gone green, pitted all over). Both are drawn by the same script from
  the same shapes, both answer the killing blow exactly the same way, and the totem pop shows the one that was used. Game
  tests: the churches' loot gives the old one, and the old one answers a killing blow.
- **Game tests after the two Crucifixes: Forge 144/144 (one run first failed the known world-dependent ship-placement
  test, "the moored ship was built on land", and passed on a fresh world), Fabric 144/144, NeoForge 144/144.**

### A warning before a new world (owner request, 17 Dec)
- Pressing **Create New World** now shows a warning first: "WARNING" in red, then "This mod (Fog Lurker) contains:
  loud sounds, jumpscares, flashing and photosensitive parts. If you have epilepsy or are sensitive to flashing lights,
  please leave.", and where the sounds can be turned down (`scareVolume`) and the screen effects turned off
  (`screenEffects`) in `config/foglurker-client.toml`.
- Two buttons: **I understand, continue** (it unlocks after 1.5 seconds, so it is read rather than clicked through) goes
  on to the Create New World screen; **Leave** (or Esc) goes back to the world list without making anything.
- It is shown every time a new world is started, not when an existing world is opened. The texts are in `en_us.json`
  (`foglurker.warning.*`), so they can be translated. Client-only: servers are unaffected.
- Checked in the Forge and Fabric dev clients (the showcase's menu scene opens Create New World, finds the warning with
  continue still locked, waits, presses continue and lands on Create New World; screenshot `foglurker_menu_9_warning.png`).
- A test fix found on the way: `theWrongReflectionNeedsStillWaterAhead` checked that nothing at all stood within 30 blocks,
  so it failed once on Forge when a neighbouring test had left something nearby. It now checks that the reflection makes
  no *new* entity, which is what it is about (all three builds).

## Psychological horror overhaul and new sounds (owner request, 17 Dec)

Audited first, then built on what was there instead of beside it: the haunting picker (Hauntings), the client-only
omen packet (OmenPacket), the ghost friend, the apparitions, the behaviour profile, the night schedule, the
structure generator and the client accessibility settings. Every change is in all three builds. Version: unchanged
at 2.11.0 until release day (CLAUDE.md); with new features and a model unchanged, the release will be **2.12.0**.

### 1. Imperfect impersonation (`brain/MimicTells`)
- Each 20 seconds a disguise is near its victim (stalking, approaching, greeting, luring, watching) there is a
  `tellChance` (8 by default) in 100 that it gives itself away once, a different kind each time:
  - **wrong item** (something the copied player has never been seen holding, then its hand is put back);
  - **late reply** (its next chat line comes 15 to 35 s too late);
  - **old line** (something the copied player once really typed, said again out of place);
  - **wrong habit** (crouch spam, hopping or flailing from someone who does not);
  - **head twist** (150 to 180 degrees past its body, for a second);
  - **flicker** (its real shape for a few frames);
  - **true shadow** (a long, thin, many-limbed shadow under the stolen shape: `textures/misc/true_shadow.png`, drawn
    by `tools/textures/mind.py`).
- A copied player can make every kind; an animal or mob shape only the last three.
- The old line respects every privacy rule: `impersonateInChat`, `learnChat`, and the copied player's own chat-learning
  opt-out.
- No tell outlives the disguise: the moment the mask comes off, everything is put back.
- Settings: `disguiseTells`, `tellChance`.

### 2. False security (`brain/QuietSpells`)
- Each new in-game day (after at least two visits since the last spell) there is a `quietSpellChance` (12%) of a quiet
  spell:
  - first it **wanes** for a day or two (spawn chance halved, waits between scares doubled, half its visit nights
    skipped);
  - then it is **quiet** for 2 to 4 days (`quietSpellMinDays`/`MaxDays`): no visits and no scares;
  - then it **returns**: a roar far off at dusk, and it comes that night whatever the rhythm.
- The every-other-night rhythm is also jittered (`scheduleJitter`, 20%): a night can break it, and which nights do is
  fixed per world and day (a restart never re-rolls them).
- Intentional, not a fault: the spell is saved with the world, written to the log when it starts and ends
  ("planned, not a fault"), and shown first by `/foglurker spawntimer`.
- `/foglurker quietspell start|stop` lets an op try it.
- Settings: `quietSpells`, `quietSpellChance`, `quietSpellMinDays`, `quietSpellMaxDays`, `scheduleJitter`.

### 3. Adaptive personality (`brain/Adaptation`, more in `PlayerBehaviorProfile`)
- **Escape strategies are counted per kind** (water, soul-fire ward, bell). From the second time a way works, it waits
  15 s longer at the water's edge or outside the ward, up to 45 s. After the second bell, a bell keeps it off them for
  longer (up to 3x `bellCooldownMinutes`) before it learns to ignore bells.
- **Hiding places**: where they got away is remembered (6 places, the least used forgotten). Hiding in one used twice,
  it waits another 20 s, and knocks and noises come there twice as often.
- **Routine**: every 30 s at night it notes whether they are out (away from home, under the sky), per sixth of the
  night. Once it knows enough, its night visit is planned for when they are usually out.
- **Disguise**: as them, its chat replies take as long as theirs usually do. That reply speed is learned only from chat
  it may learn (learnChat on, not opted out) and forgotten with their chat when they opt out.
- Everything is saved in the profile; older saves simply start with nothing learned.
- Setting: `adaptive`.

### 4. Hallucinations (`brain/Visions`, `client/Hallucinations`)
- A new kind of haunting (weight `hallucinationWeight`, 14), at most one per player every 3 minutes, drawn on that
  player's game only:
  - a **shadow figure** standing still in a dark place (a flat black person with two dim red eyes:
    `textures/entity/shadow_figure.png`); stared at, it is gone the moment you look away;
  - an **animal** (cow, sheep, pig or chicken) that is gone when you look back;
  - **footsteps** a few blocks behind you, in time with yours, that stop when you stop and end for good if you turn
    round;
  - a **building far off** that is not there (a doorway with no house, a marker cross, a lone wall with a window), gone
    when you come within 24 blocks or look away and back;
  - a **second shadow** trailing yours by a second and a half;
  - a **glimpse of its true form** for a few frames (40 ticks, steady, with reducedGlitch).
- Nothing is placed, spawned on the server, damaged or saved. The figures and animals are client-side copies, the
  building is drawn block by block, the steps are local sounds.
- Settings: `hallucinations` and `hallucinationWeight` on the server; `hallucinations` on each client (that player sees
  none, whatever the server sends).

### 5. False multiplayer events (`brain/Visions`)
- A new kind of haunting (needs `impersonateInChat`), at most one per player every `falseMultiplayerCooldownMinutes`
  (45):
  - two friends who are away "join", exchange a few short made-up lines (written for the mod, e.g. "stop following me"
    / "i'm not even on"), and "leave";
  - or one friend "joins" and "leaves" without a word;
  - or (with the mod on the client) a friend who is away stands far off in their own skin and is gone when you come
    near.
- Only players seen in the last 30 days who have not opted out (`/fglurk chatlearning off` keeps their name and look
  out). Only the haunted player sees it: never broadcast, never written to the server log, nothing sent outside the
  game. Every fake "joined" always gets its "left".
- Setting: `falseMultiplayer`.

### 6. Environmental storytelling
- Two new rare structures in their own set (`storytelling`, spacing 38 chunks, kept 3 chunks from the wilderness camps).
  Both are built by `tools/structgen` (`gen.py --only` writes just these, so the hand-tuned files of the others stay as
  they are). `/foglurker locate shelter`, `/foglurker locate sighting-post`.
  - **Abandoned shelter** (forests, taiga, meadows): a lean-to against a fallen spruce, a cold fire, a bedroll, a sign
    "DO NOT / ANSWER / WHEN IT / CALLS", and a chest that always holds a journal: "Field Journal" by A. Wren (six days:
    the footprints that stop at the water, the brother gone a year, the wrong shadow, "it stopped coming... I think it
    wants me to think that", "it learns") or "Torn Pages".
  - **Sighting post** (plains, forests, taiga, savanna, snowy plains): a post hung with waxed signs ("IT WAS HERE /
    night 41", a tally "SEEN: IIII IIII IIII II", "it wore / his face", "DON'T / FOLLOW / THE FOG"), a cairn, a skull,
    and burnt-out torches.
- Generated only in new chunks, so never on anything already built. `storytelling = false` stops new ones (an optional
  `"story": true` on the dry-land structure type).
- Not done: footprints off the snow. The unexplained footprints stay the winter omen's: on other ground they would need
  a new way of finding and drawing the trail.

### 7. Accessibility (`client/AccessibilityScreen`, the warning screen)
- The warning has a third button, **Accessibility settings...**: reduced glitch, flashing effects, jumpscare volume,
  screen shake, sudden loud sounds, hallucinations, all Fog Lurker sounds, and its face. Each is saved to
  `foglurker-client.toml` at once.
- New client settings:
  - `reducedGlitch`: the glitching words in your sleep are drawn still, a disguise never flickers, a glimpse is steady;
  - `jumpscareVolume`: the scare sounds, on top of `scareVolume`;
  - `suddenLoudSounds`: off, the screams, shrieks, slams and breaking glass play at a fifth of their volume;
  - `screenShake`: 0 to 100%;
  - `hallucinations`.
- Continue and Leave are unchanged.
- On a multiplayer server, which never shows Create New World, the warning now shows the first time a player joins one
  running the mod (only a SHA-256 of the address is remembered, in `config/foglurker-warned-servers.txt`). There,
  **Leave disconnects**.
- While the warning (or the settings opened from it) is open, nothing frightening starts: the mod's sounds are silent,
  and no scare, omen, vision, sleep picture or hallucination begins.

### 8. Performance and safety
- Nothing new scans the world every tick:
  - tells roll every 20 s;
  - the routine is sampled every 30 s per player;
  - tonight's answer is worked out once per night (cached until the night, the spell or the setting changes; cleared
    when the server stops);
  - the server-warning hash is worked out once per server, not every client tick;
  - visions and false players only run as hauntings.
- The per-player waits are forgotten on logout.
- The client-only figures are removed when they vanish and when the world changes.
- Server and client code stay apart: the server sends kinds and positions, and only the client draws anything.

### New sounds (the owner's For-claude.zip)
- Every sound except the chase music is replaced by the owner's set: 70 mono Ogg takes, made with a local Stable Audio
  model in Mirli from the prompts in `tools/sfx/prompts.txt`.
- The generator and each take's seed and prompt are now in `tools/sfx/`. The zip was extracted on its own, and its
  Python was read but not run.
- `sounds.json` keeps every subtitle, the streaming of the long ones and the bell's range. The face shriek and the
  distant scream keep their pitch compensation, which undoes the low pitch they are played at for the vanilla fallback.
- The old files (the ElevenLabs recordings and the old whispers) are removed; the sound test now checks the new takes.
- Loudness is close to the old set, except `scare.whisper_ear`, which is about 8 dB louder on average (as delivered).

### Checks
- **New game tests (all three builds), 150 in all:**
  - `aDisguiseGivesItselfAwayNowAndThen`: the wrong item is one they never hold and is put back; the head turns ≥140
    degrees; the flicker and true-shadow flags are set and cleared; an old line is never used for someone opted out or
    with learnChat off.
  - `aQuietSpellWanesKeepsAwayAndReturns`: the phases and their factors, the return night, saving, switched off, and
    jitter at 50% breaking about half the nights, always the same ones.
  - `itLearnsHowAndWhereYouGetAway`: waits of 0, 15 and 45 s; the hideout bonus; bells 2x; the routine night time;
    saving; forgetChat; off.
  - `hallucinationsAreOnlyOnTheirScreen`: five kinds sent, each in sight 10 to 30 blocks off; no entity made; nobody hurt;
    one per 3 minutes; off.
  - `falseFriendsTalkOnlyToTheOneHaunted`: the opted-out friend is never named, no other player sees anything, and
    every "joined" gets its "left".
  - `theStoryPlacesAreRareAndCanBeSwitchedOff`: the templates load; both are story structures; the shelter always holds
    a journal; the post's signs are waxed; the set's spacing is ≥32.
- **Changed tests:**
  - the night schedule test turns the jitter off for its strict rhythm;
  - the sound test checks the new takes;
  - `brokenFreeItDropsInSightAndStays` now gives the enraged creature up to 2 s to land before checking it is on the
    ground. It failed once on Fabric because the creature was mid-jump on that tick; the height was right.
- **Forge dev client:**
  - Create New World shows the warning with its new third button; the settings screen opens from it and goes back.
    While it is open the mod's own sounds are at 0 ("mod volume while open 0.0"); continue still leads to Create New
    World (`foglurker_menu_9_warning.png`, `foglurker_menu_10_accessibility.png`).
  - The mind scene (`-PfoglurkerScene=mind`, needs a FogShowcase world) showed the shadow figure standing in a night
    field (`foglurker_mind_1_shadow_and_doorway.png`). The client reported both hallucinations showing, but the doorway
    was hidden by the night fog at 30 blocks.
  - The true-shadow tell reached the client (flag 2), but the screenshot missed it: the cow had gone in its smoke. So
    the true shadow and the phantom building are **not yet seen in a picture**: worth a look in the owner's playtest.
- Not checked in a client: the multiplayer first-join warning and its Leave (needs a real server and a second
  connection); the footsteps and the second shadow (they need a moving player).
- **Game tests, final round: Forge 150/150, Fabric 150/150, NeoForge 150/150** (144 before, plus the six new ones).
  Earlier rounds caught two things, both fixed:
  - the test room has no sky (fixed with a test switch, as for the water reflection);
  - the broken-free check could land on a jumping tick.

## Testing round: bugs found and fixed (17 Dec)
Full game tests on all three builds, my own review of the overhaul, and two waves of four read-only reviewers
(quiet spells and the schedule; hallucinations and false multiplayer; tells and chat; the warning and accessibility
screens; then port drift between the builds, the story structures, config/commands/lang, and the tests themselves).
Every finding was checked against the code before fixing; all fixes are in all three builds.
- **Disguise tells:**
  - the copy refreshed what it holds from the real player every 5 seconds, so the wrong item was swapped back early;
  - after it showed itself (empty hands), ending the tell put the copied player's item back into its real hands;
  - a tell's wrong item could be saved with it if its chunk unloaded;
  - the "wrong habit" crouch-spam never showed (it set the sneak flag, but a copy is drawn crouching from its pose),
    and the copy's own mirroring could override it.
- **Quiet spells:**
  - the last day it looked at was not saved, so every restart on the same day rolled for a spell again;
  - switching the daylight cycle on or off mid-spell ended the spell at once or scrambled its days (the two clocks count
    differently): the spell now moves onto the other clock as if no time passed, and the night schedule asks about it
    on its own clock.
- **False multiplayer:**
  - if the second friend's "joined" was dropped (the player went AFK, or the creature was killed), their "left" still
    showed, with no "joined" before it;
  - a friend who opted out of chat learning mid-conversation was still named in the closing "left".
- **Chat:**
  - a planned late reply could carry over to an unrelated line (another victim's first line);
  - the copied player's reply pace was used even with `learnChat` off on the server.
- **Client:**
  - turning hallucinations off did not remove ones already showing, and footsteps and the second shadow followed the
    player through a portal;
  - a failed read of the warned-servers file meant the next "Continue" wrote over it with one server;
  - the accessibility sliders saved the config file on every step of a drag (now when let go);
  - on Forge the fog wisps were missing the Armour of the Fog's clearer view (1.21.1 had it).
- **Docs:** the config and code named a `/foglurker status` command that does not exist (`/foglurker spawntimer` is the
  one); the locate aliases and the quiet-spell range rule were updated.
- **Tests:** a new test (`aTellIsNotUndoneByTheCopyItself`) checks the tells for their whole window. Its first version
  crashed the test server (it scheduled 150 steps from inside a step); fixed, and it runs in its own batch.
- Checked and left as they are (by design, or loader differences): the night visit's time is re-planned after a
  restart (which nights is fixed, not the minute); a spell that returns while the server is off ends unseen; a few
  event-timing and fog-API differences between Forge and 1.21.1.
- Committed after Forge 151/151, Fabric 151/151, NeoForge 151/151.

## The world setup menu (owner request, 17 Dec)
- The first time a new singleplayer world is entered, **Fog Lurker: set up this world** opens. The game is paused, Esc
  does not close it, and **nothing of the mod runs** in that world until it is answered: no grace timer, no spawn
  countdown, no hauntings, omens, quiet spells, sleep scares or learning.
- Six pages, two columns each (switches and sliders with tooltips):
  - **Creature:** difficulty, comes on its own, spawn chance, spawn timer, hunts at once, visit length, breaks blocks,
    sabotage, Overworld only, always fog;
  - **Rules:** copies of you, eye contact, learns escapes, AFK protection and minutes, villagers hide, bell cooldown,
    enraged chase;
  - **Scares:** hauntings, jumpscares, haunting waits, footprints, frozen figures, false deaths, reflections, the
    midnight event and its chance;
  - **Mind:** adapts to you, story places, disguise mistakes and their chance, hallucinations and their rate, false
    players, night jitter, quiet spells and their chance;
  - **Christmas:** naughty or nice, the tree, corrupted presents, prophecies, false salvation, church bells, the
    Crucifix's banish chance;
  - **Chat & voice:** fake chat, chat learning, chat and voice notices, voice cloning, snippet chance, snippets kept,
    voice distance, and a box for the **Gemini API key**.
- **The key box:** shows only dots, the narrator never reads it out, Done refuses anything that cannot be a key (20 to
  256 characters, no spaces), and an empty box keeps the key already saved. It is handed to this game's own server
  directly (no network packet) and saved with the existing encrypted key store (AES-GCM, the secure folder); nothing
  logs it. The line above the box only says whether a key is saved (none of its characters), or that its file is busy.
  Copy and cut do nothing in the box (they would put the real key on the clipboard); paste works.
- **Done** saves the choices with the world: its difficulty and natural spawning as before, and every other value as
  the world's own. They are put in place whenever that world is opened and taken out again when it closes, so the
  config file and other worlds keep their own values. (Forge writes config changes to the file at once, so while such
  a world is open the config's own values are kept in `config/foglurker-world-values-to-restore.properties`; if the game
  stops without closing the world, the next start puts them back.)
- **Accessibility...** opens the accessibility settings (the same screen as from the warning).
- **SKIP CONFIG** asks first: **"Are you sure?"** / "you will have to configure the mod in either the code or with
  commands", with **[CANCEL]** (back to the setup; Esc too) and **[PROCEED]** (the mod starts with the config file's
  values, as every world did before).
- Existing worlds are not asked (they already have the mod's data). A world closed before answering asks again next
  time. Dedicated servers never show it: their config file and commands decide (a world moved there unanswered simply
  starts).
- Checked in the Forge dev client (`-PfoglurkerScene=setup`): all six pages shown with the game paused, the key box as
  dots, the question with its two buttons, [CANCEL] back to the setup with the mod still asleep, [PROCEED] closed it and
  the mod started (`foglurker_setup_1..8_*.png`). The first pictures showed the last tab's name clipped; the tabs are
  wider now.
- New game test `aNewWorldWaitsForItsSetup` (all three builds): the mod does not run while the world waits; Done puts
  the world's values in place, saves them all with the world and its difficulty, and the config's own values come back
  when it closes (and the restore file goes); SKIP CONFIG starts it too; every setting has a name and a tip, none is on
  the menu twice, and the owner's words are exactly as given.

### Two waves of five reviewers on the setup menu (owner request, 10:50 pm)
Read-only reviewers, one wave after the other; each finding checked against the code before it was fixed, in all three
builds.
- **Wave 1** (the server logic, the screens, what still runs while the world waits, the key's safety, the builds side by
  side):
  - still running before the setup was answered: chat, sleep and storage learning, Santa's naughty-or-nice list (which
    could also send a chat line), and the join notices about chat and voice: all wait for the setup now;
  - the key: copy/cut put the real key on the clipboard (now blocked); the status line showed 8 of its characters (now
    none); a key typed before SKIP CONFIG was thrown away (now saved); a failed save went unnoticed (now the menu stays
    open with a message); the status read the encrypted file every frame (now once);
  - the menu cleared the server's "waiting" flag before the server had saved the answer, so the mod could run a tick
    on the wrong values (now a separate flag for the menu; the server ends the wait itself, always, even if saving
    fails);
  - putting the config's own values back: a value changed by hand while the world was open (or after a crash) was
    overwritten (now kept); an unreadable restore file could make the next world write wrong "originals" (now that
    start uses the config file's values and keeps its hands off); a chance left untouched was rounded to a whole
    percent and written back (now its exact value);
  - the last tab's name did not fit (tabs are now as wide as their names).
- **Wave 2** (the revised logic and screens again, regressions from the testing round's fixes, the new tests, every
  text against what the code does):
  - an unreadable restore file would have kept every later world from its own values (now set aside as
    `.unreadable`, once); one setting that could not be put back could stop the server starting or stopping (now
    guarded); the shared state is now thread-safe;
  - the key status said "none yet" while its file was locked (now says it is busy); SKIP CONFIG dropped a malformed key
    without a word (now says so, as Done does); clicking a tab left the keyboard focus on a button already gone;
  - regressions: a failed chat line could cancel a planned late reply; slider changes made with the arrow keys were only
    saved on close; after one bad read of the warned-servers file, newly warned servers were not saved;
  - texts: ten tooltips now say what the settings really do (the torch needs mobGriefing, the tree also comes in falling
    snow, reflections at night or in rain, the midnight event never on Peaceful...), and the four chances in percent
    show "%". The owner's words are unchanged.
  - the setup test now flips natural spawning and the difficulty and checks both, checks the config's real values fit
    the menu, and that SKIP CONFIG leaves the config's values alone.
- Left as they are: a damaged mod data file shows the setup again (its data is lost anyway); the tell test's timing (it
  passed on all three builds); voice-clip housekeeping still runs while the world waits (it is not a scare).
- Checked after both waves: game tests **Forge 152/152, Fabric 152/152, NeoForge 152/152**; the Forge dev client's
  setup scene again showed all six pages (tabs now fit), the chances with "%", the key box as dots, [CANCEL] back with
  the mod still asleep, and [PROCEED] starting it.

## Leaping up your tower (owner's bug report and request, 18 Dec)

- **The bug** (from the owner's video): a tower six blocks high with three blocks broken out under the part you stand
  on. It should leap the gap onto that part and climb to you, but it only hopped about under it. Two causes, both
  reproduced in a test:
  - it kept walking straight at you, so under the part you stand on it kept bumping into it and hopping, and it was
    almost never on the ground when it looked for the leap;
  - the spot it aimed for beside the tower was in your direction from it, and from any diagonal its body cut into the
    tower's corner there, so the leap was refused (only from straight in line did it fit).
- **The fix**: up a pillar you stand on (your whole tower, or the part of it left above a gap), it steps out beside the
  pillar onto the nearest flat side with ground, springs straight up it as high as it can toward you, comes across onto
  that side at the top, grabs on and climbs the rest. From the top of what is left of the tower under the gap it leaps
  the way it did before. A ledge or a roof (not a pillar) it leaps onto as before.
- **Leap height 15 blocks** (owner request; was 5): anything up to 15 blocks above it. It can now knock you off a tower
  from up to about 17 blocks below you (was 7.5). A gap bigger than 3 blocks under you still means it knocks you off
  rather than leaping the gap. Its launch speed was raised to reach that height; it still takes no damage landing.
- Tests: three new ones (six blocks over a gap of three, three over three, a 14-block pillar: it must leap and get to
  you), and the climbing test now uses a 16-block tower (too tall to leap, under the test room's ceiling at 20). Both
  tests put the player up on the tower only after the creature has appeared (from up there no spot to appear within
  reach is found).
- README (Forge and Fabric): the leap now says about fifteen blocks and describes leaping up a pillar.
- **Leaps up to 10 blocks across** (owner request, after the above; was 12 at most): a pounce over open ground and a leap
  up onto a ledge, roof or pillar both reach 10 blocks across, and it now leaps up at you from up to 10 blocks away (was 7).
  New test: it refuses a leap 10.5 blocks across and lands one 9.5 blocks across on the spot. README (Forge and Fabric)
  updated.
- **Then 15 blocks across, and no set least distance** (owner request: "max for both is 15, minimum is what it takes to
  reach you"): a leap goes up to 15 blocks up and 15 across. It leaps up at you from anywhere within 15 blocks across
  (it used to need you at least a block out to the side), and pounces across open ground from any distance its bite does
  not reach (it used to need 6 blocks). It still only leaps up at you when you are higher than it can step or jump
  (1.8 blocks). The test now refuses 15.5 blocks across and lands one of 14.5 on the spot.

## Release 2.12.0 prepared (18 Dec; handed out 24 Dec 12:00 Budapest)

- The owner chose to prepare the release now and hand the jars out at the planned time, **24 Dec 2026 12:00 Budapest**.
- **Version 2.12.0** under CLAUDE.md: everything since the 2.11.0 jars (13 Dec) is new features and fixes with the
  same creature model, so one FEATURES step. `mod_version` is 2.12.0 on Forge 1.20.1, Fabric 1.21.1 and NeoForge
  1.21.1 (`voicechat_api_version` unchanged).
- READMEs: the main README now lists the three maintained builds (NeoForge added), has a "New in 2.12.0: the Christmas
  update" section, and its install and build lines say 2.12.0; the Fabric README's title, "New in", install and build
  lines likewise (2.11.0's notes kept below as "In 2.11.0"); the NeoForge README's title, install and build lines, and
  "New in 2.12.0" (its first release). The new section is written as teasers: secret advancements and story details are
  not spelled out.
- Any fix found in playtesting before the 24th: fix, game tests on all three builds, rebuild and check the jars (still
  2.12.0, as nothing has been handed out).
