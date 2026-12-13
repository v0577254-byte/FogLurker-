# Fog Lurker Christmas update — Batch 1/5 (features 1–5)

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

Batch 6–10 has not been started.

## Status

| # | Feature | Forge 1.20.1 | Fabric 1.21.1 |
|---|---|---|---|
| 1 | Crucifix / Divine Intervention | IMPLEMENTED | IMPLEMENTED |
| 2 | Enraged form | IMPLEMENTED | IMPLEMENTED |
| 3 | Chase music | IMPLEMENTED | IMPLEMENTED |
| 4 | Abandoned churches | IMPLEMENTED | IMPLEMENTED |
| 5 | Corrupted churches | IMPLEMENTED | IMPLEMENTED |

Nothing in 1–5 existed before this batch. No feature is DEFERRED or BLOCKED. The open items are listed under
"Not verified".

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

