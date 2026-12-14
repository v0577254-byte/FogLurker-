# Fog Lurker Christmas update — report (batch 1/5: features 1–5; batch 2/5: features 6–10)

Private development toward the release handed out on 24 Dec 2026 at 12:00 Budapest time. Nothing here is published or released; the version stays
2.11.0 until the owner decides the release version (CLAUDE.md, "Release plan").

**Targets:** Forge 1.20.1 (primary) and Fabric 1.21.1. Not Fabric 1.21.11 (legacy) and not the archived private build.
NeoForge is out of scope for this batch.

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

Batch 11–15 has not been started.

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

Nothing in 1–10 existed before these batches (8 extends the existing fog, 10 the existing apparitions, 6 and 9 the
existing hauntings). No feature is DEFERRED or BLOCKED. The open items are listed under each batch's "Not verified".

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
