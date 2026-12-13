# Fog Lurker 2.10.0 — audit report

Source of the task: the owner's audit prompt (2.10.0 beta, jar-based leads). This file holds every finding, decision,
test and metric. Player names, chat, keys and recordings never appear here; tests use synthetic data only.

## Owner decisions (asked before starting)

- Versions follow CLAUDE.md (MAJOR.FEATURES.PATCH), not the prompt's "no version bumps": fixes only → 2.10.1, any new
  feature → 2.11.0, as one release.
- Fabric 1.21.11 (legacy from Mon 14 Dec 2026 07:00 Budapest): bug fixes only, and only if done before then. No features.
- `voiceCloning` stays **on** by default (the prompt asks for off). DEVIATION, by the owner's decision: players still
  each opt in separately (`/fglurk ADVANCED`), accept terms that say they are 18+, and record a spoken consent sentence;
  `disable` deletes their copy locally and at Google.

## Resume checklist

- [x] Phase 1 BUG FIXES — B01–B11 verified; scan (5 read-only agents) triaged; fixes in Forge; tests; ported to private,
      1.21.1 and 1.21.11 (before the cut); all game tests run (commit c17b0f5)
- [x] Phase 2 CODE REMOVAL — 22 candidates classified (all retained); cleanup scan; animation dedup with equivalence check
- [x] Phase 3 FEATURES — F02, F10, F01+F05 implemented; F03/F04 deferred, F06–F09 deferred; version 2.11.0
- [x] Phase 4 FINAL VALIDATION — builds, game tests, jar checks, load test, report, commit/push, jars

## Builds in scope

| Build | Path | Status |
|---|---|---|
| Forge 1.20.1 (primary) | `/home/user/Minecraft` | in scope |
| Private (Forge + Discord) | local only | in scope (same source as Forge + private parts) |
| Fabric 1.21.1 | `foglurker-1.21.1-fabric` | in scope |
| Fabric 1.21.11 | `foglurker-1.21.11-fabric` | fixes only, before the legacy cut |

## Phase 1 — BUG FIXES

`ID | severity | confidence | location | evidence | impact | fix | regression test | status`

| ID | Sev | Conf | Location | Evidence | Impact | Fix | Test | Status |
|---|---|---|---|---|---|---|---|---|
| B01 | MEDIUM LOW | 95% | `learning/ChatMemory.onChat` | `last = new Said(uuid, text, tick, learnable)` kept the raw text even when `learnable` was false. It was never paired, saved or sent (pairing checks `learnable`), and `forget()` already cleared it on opt-out. | An opted-out player's latest chat line stayed in server memory until the next chat message. No persistence or transmission. | Keep only who/when for non-learnable lines: `learnable ? text : ""`. | game test `chatOptOutKeepsNoWords` (see below) | FIXED |
| B02 | HIGH | 95% | `chat/MimicChat.systemPrompt/userPrompt`, `brain/Hauntings` note prompt | Both Gemini prompts put the players' usernames in the request (`impersonating the player "<name>"`, `a Minecraft player called <name>`), whether or not those players had opted out of chat learning. | Usernames (identifiers) of players, including opted-out ones, reached a third-party service. | Names never leave the server: prompts use placeholders `{me}`/`{t}`; `MimicChat.named()` puts the real names back into the answer locally. The note prompt says "the player". | game test `geminiPromptsCarryNoNames` (synthetic names) | FIXED |
| B03 | — | 90% | `security/SecureStorage.root()` | `<game dir>/foglurker_secure`, shared by every world of one installation; a dedicated server has its own game dir. Consent and voice copies are keyed by player UUID. | Consent is a person's choice, not a world's: the same person on the same install keeps their choice across their own worlds. Data never crosses to another installation or server. | None: intended scope, now documented here. | existing consent tests | NOT A BUG |
| B04 | MEDIUM | 95% | `client/BigLurkerRig.load` | 2.9.2 added `pending.join()` on the render thread; it blocked only if the background read had not finished by the first draw (normally long done). | A possible one-time frame stall on very slow disks. | Never wait: until the read is done the built-in model is drawn; the result is picked up on a later frame. | showcase render run (stare scene) | FIXED |
| B05 | MEDIUM LOW | 95% | same | A failed read fell back to one synchronous read and then never retried until a resource reload. | A broken/missing file left the built-in model for the rest of the session (that is the intended fallback, but no recovery). | Up to 3 tries, 3 s and 6 s apart, then the fallback until the next reload. | code review + render run | FIXED |
| B06 | MEDIUM LOW | 85% | `client/DisguiseCache.KNOWN_PROFILES` | Plain `HashMap`, never pruned; filled from the skin lookup's callback (which in single player can run on the integrated server's thread). | Grows by one profile per player copied in a session (small); unsynchronised writes from two threads. | Synchronised LRU map, at most 256 profiles. | compile + render runs | FIXED |
| B07 | — | 85% | `DisguiseCache.clear()` | `clear()` empties the per-entity dummies but keeps `KNOWN_PROFILES` on purpose (comment: skins are the same in every world). | Keeps a copy from flashing a default skin; now bounded by B06. | None. | — | NOT A BUG |
| B08 | — | 90% | `voice/VoiceClone.deleteAtGoogle` | A copy made with another key stays in `PENDING_DELETE` (saved encrypted), with a one-time warning telling the admin to set that key again; only a SHA-256 fingerprint of the old key is kept, never the key; removed only on 2xx/404. | Already truthful and safe. | None. | existing voice-clone tests (`dropPendingForTests`, `madeWithForTests`) | ALREADY HANDLED |
| B09 | — | 90% | `/fglurk ADVANCED`, `VoiceClone` | Server switch `voiceCloning` (default on) + per-player opt-in: terms with an "I am 18 or older" confirmation, then a spoken consent sentence; `disable` deletes everything. No age data is collected. | Self-declared age cannot be verified without collecting data, which the prompt forbids. | Default kept on (owner's decision, see above). | existing consent tests | DEVIATION (owner) |
| B10 | LOW | 95% | `gradle.properties` `minecraft_version_range=[1.20.1,1.21)` | Forge 47 only exists for 1.20.1; the range claimed 1.20.2–1.20.6 too. | A wrong "compatible" claim in mods.toml. | `[1.20.1]`. Fabric 1.21.1 already `>=1.21.1 <1.21.2`; 1.21.11 checked. | jar check (`mods.toml`) | FIXED |
| B11 | — | 90% | `client/GeoAnimations.load` | Since 2.9.2 the rig reads one path, `assets/foglurker/rig/big_lurker.animation.json`; a resource pack overrides it by the normal pack order. | No multi-file semantics are intended. | None (documented). | — | NOT A BUG |

### Full-repository scan

Five read-only agents (brain core, brain scenes, entity/world/worldgen, client/assets, chat/voice/commands); every lead
verified against source before any fix. Severity/confidence are after my own check; "Test" names the regression
test added or the check used.

| ID | Sev | Conf | Location | Evidence | Impact | Fix | Test | Status |
|---|---|---|---|---|---|---|---|---|
| BC-1 | HIGH | 80% | `entity/FogLurkerEntity.onRemovedFromWorld` → `LurkerDirector.onRemoved` | The creature is never saved (`shouldBeSaved` false), so vanilla does not remove it when its chunk unloads; Forge still calls `onRemovedFromWorld`, which took it out of `ACTIVE` without ending its brain. | Target leaves alone in one step (logout on a server, portal, teleport) → when they return it hunts again unseen by the director: a second one can be sent ("never two at once" broken), bells/`stopWearing` (chat opt-out) miss it, escape not counted, entity kept in memory. | On unload (not removed) the brain counts the escape as on logout and leaves at once (no flop); the vanish and discard run on the next server task, not inside the entity manager's callback. | code path review; full game-test run (no regression) | FIXED |
| BC-2 | MEDIUM | 90% | `brain/LurkerDirector.nightSchedule` | `nightVisited` is an absolute day; `/time set` resets the day count to 0, so `nightVisited >= day` blocked every night until the count caught up. | Silent loss of all night visits for up to (old day) in-game days. | If `nightVisited > day`, forget it. | `itComesOnceOnEveryOtherNight` extended (time set back to day 0) | FIXED |
| BC-3 | LOW | 75% | `LurkerDirector.onServerTick` frozen check → `LurkerBrain.vanish` flop | A true-form creature in a non-ticking chunk was sent away with a flop that only finishes when it ticks. | Stuck "ended" creature kept counting against `maxConcurrent`, stopping natural rolls. | Frozen ones leave at once (`dismissAtOnce`, no flop); an ended one stuck in a non-ticking chunk is discarded. | full game-test run | FIXED |
| BC-4 | LOW | 85% | `LurkerDirector.plan` forced branch | `/foglurker spawn <p> player` with no friend online used the target's own name and skin even if they opted out of chat learning. | Opt-out promise broken by an op command. | Forced PLAYER on an opted-out target with nobody else to copy becomes the true form. | code review | FIXED |
| BS-1 | MEDIUM LOW | 90% | `brain/Hauntings.leaveBook` Gemini prompt | Player name in the book-note prompt. | Identifier to a third party. | Same as B02. | `geminiPromptsCarryNoNames` | FIXED (B02) |
| BS-2 | LOW | 75% | `Hauntings.ghostFriend` | A queued "friend" line could post after the fake friend's "left the game". | Broken illusion. | `left[0]` flag checked by the line callback. | code review | FIXED |
| BS-3 | LOW | 80% | `Hauntings.tick` → `newDay` | Day key from `gameTime` while the daylight cycle runs. | Fatigue reset at the wrong time after `/time set`. | Use game time only when the sun stands still. | code review | FIXED |
| BS-4 | LOW | 85% | `Hauntings.putBook` FURNACE | A book could replace an item being smelted. | Item loss. | Only into an empty input slot. | code review | FIXED |
| BS-5 | LOW | 75% | `LurkerTowerKnock.maul` + `LurkerBrain` | The maul went on after the target stepped into water or a ward. | Hit through a safe zone. | `breakOffMaul()` when warded or in water. | code review | FIXED |
| BS-6 | LOW | 45% | `LurkerDigging.canBreak`, `Omens.giveBack` | Claim mods that protect only via `BreakEvent`/`EntityPlaceEvent` are not asked. | Possible digging/placing inside claims on such servers. | Needs a FakePlayer event path in two places; no claim mod in the test setup to verify against. | — | DEFERRED (low confidence; needs real claim-mod testing) |
| BS-7 | OPTIONAL | 80% | `Hauntings.leaveBook` callback | A failed Gemini book from a command lowered fatigue that was never raised. | Slightly more frequent hauntings. | Only hauntings counted by `tick` are taken back. | code review | FIXED |
| BS-8 | OPTIONAL | 60% | `PlayerBehaviorProfile` opened-containers | Positions not keyed by dimension. | Rare false "opened by others". | — | — | DEFERRED (optional, cosmetic) |
| C1 | MEDIUM | 85% | `client/BigLurkerRig` + `GeoAnimations.load` | A resource pack missing a required animation gave a broken pose. | Visual breakage. | Required list checked; missing → warn and use the built-in model. | render run | FIXED |
| C2 | MEDIUM LOW | 70% | `client/ClientSetup.registerShaders` | A stale shader survived a failed reload; one failure skipped the other shader. | Crash/garbage after a broken pack. | Clear both first; separate try/catch. | code review | FIXED |
| C3 | MEDIUM LOW | 80% | `client/LurkerSounds.tick` | Silent apparitions still played body sounds. | Scare given away. | Skip silent entities. | code review | FIXED |
| C4 | LOW | 60% | `BigLurkerRig.load` on join | Same as B04. | — | B04. | — | FIXED (B04) |
| C5/C6 | LOW | 75% | `ClientEffects.reset`, `SleepVision` | `alwaysFog` and the sleep picture survived leaving a world. | Wrong fog / picture in the next world. | Reset both. | code review | FIXED |
| C7 | OPTIONAL | 50% | `FogWisps`/`DepthFog` draw | An exception mid-draw could leave the tesselator building. | Only after a GL/shader failure. | try/finally pairs; differs per loader API. | — | DEFERRED (hypothetical path, optional) |
| EW-1 | MEDIUM | 90% | `item/ProtectorOfTheFogItem.getXpRepairRatio` = 0 | Forge's orb repair recurses forever when the ratio gives 0 repair. | Server crash (StackOverflowError) with a Mending Protector (NBT/commands) touching XP. | Default ratio; Mending is stripped on XP pickup and in `inventoryTick`. | Protector test: orb touch with Mending, no crash, no refill, Mending gone | FIXED |
| EW-2 | MEDIUM | 85% | `ProtectorOfTheFogItem.onAnvil` | Cancelling `AnvilUpdateEvent` left the previous (renamed) result at cost 1. | Taking it destroyed the whole right-hand stack. | On cancel, empty the result and set cost 0. | Protector test: rename, then 64 diamonds → no result, cost 0 | FIXED |
| EW-3 | LOW | 60% | ship tag `#minecraft:is_ocean`, `ships_moored` set | Frozen oceans (icebergs) allowed; no exclusion from monuments. | Ship carved into an iceberg or a monument roof. | Explicit non-frozen ocean list; `exclusion_zone` 4 chunks from `minecraft:ocean_monuments`. | ship float test | FIXED |
| EW-4 | LOW | 35% | `world/PlayerEvents.onRightClickBlock` | `ChestBlock.TYPE` read without `hasProperty`. | Exception on modded chests without it. | `hasProperty` check. | code review | FIXED |
| EW-5 | OPTIONAL | 70% | lang `death.attack.foglurker.sleep_paralysis.player` | Key missing for deaths with a recent attacker. | Raw key in chat. | Added. | — | FIXED |
| SVC-1 | MEDIUM | 85% | `voice/VoiceClone.feed/send` + `VoiceConsent.generation` | The shared consent counter moved when any opted-out player left, cancelling everyone's voice-copy capture and deleting a copy Google had just made, silently. | Lost recordings / paid copies for uninvolved players. | VoiceClone compares the player's own counter (`playerGeneration`); a discarded copy now tells the player. Own opt-out, wipes and stops still cancel directly. | code review; consent game tests | FIXED |
| SVC-2 | MEDIUM | 70% | `VoiceClone.ensureLoaded` | A damaged/undecryptable `voice_clones.json` was overwritten by the next save. | Voice ids still at Google lost for good (no way to delete them). | Moved aside as `.unreadable-<ms>` (same as the consent list), loud log. | code review | FIXED |
| SVC-3 | MEDIUM LOW | 65% | `VoiceClone.create/synthesize/deleteAtGoogle` | Only the header timeout; bodies unbounded. | A stalled reply blocked that player's voice copy until restart. | `orTimeout` (150/60/40 s) and capped bodies (`GeminiClient.cappedBody(int)`). | code review | FIXED |
| SVC-4 | LOW | 85% | `/fglurk ADVANCED accept-terms` | Accepting without the snippet opt-in was silently undone later. | Confusing flow (no over-grant). | Refused with "Opt in to voice snippets first (/fglurk optin)". | code review | FIXED |
| SVC-5 | LOW | 60% | `MimicChat` prompts, stored lines | Names in prompts; names inside quoted lines. | Identifier to a third party. | B02 plus names replaced inside every quoted line (samples, greetings, pairs, earlier lines, what it heard). TTS lines for the player's own voice copy keep the name (spoken in their own voice, which they opted into). | `geminiPromptsCarryNoNames` (names in earlier lines and heard text, any case) | FIXED (prompts) |
| SVC-6 | LOW | 75% | join chat notice | Notice mentions Google only with learnChat on. | After B02/SVC-5 nothing of a player goes to Google with learnChat off (no names, no heard text, no samples). | None needed now. | `playersAreToldAboutChatAndOptInNeedsYes` | NOT A BUG (after B02) |
| SVC-7 | LOW | 55% | `VoiceConsent.TERMS` | Terms said "in this world"; storage is per server / game install. | Inaccurate terms. | Reworded (code and README). | `honest voice terms` check | FIXED |
| SVC-8 | LOW | 70% | consent/snippet file I/O on the server thread | ACL/permission calls and fsync on login/voice attempts. | Possible stalls on slow disks. | Needs an I/O-thread cache redesign. | — | DEFERRED (performance; no measured stall) |
| SVC-9 | LOW | 50% | `VoiceConsent.save` | A heartbeat racing an opt-out could re-add `lastSeen`. | An opted-out UUID's last time kept on disk. | Save only opted-in `lastSeen` entries. | code review | FIXED |
| SVC-10 | LOW | 70% | `VoiceClone.say` | Cloning turned off while a line was on its way still played it. | One line after withdrawal. | Re-check `has()` and the voice id right before playing. | code review | FIXED |
| SVC-11 | LOW | 45% | `deleteAtGoogle` 404 | Old voices with no key fingerprint count a 404 as deleted. | Only voices from before fingerprints, after a key switch. | Keeping them pending would retry truly deleted voices forever; kept as is. | — | DEFERRED (documented) |
| SVC-12 | — | — | `ChatMemory.onChat` | Same as B01. | — | B01. | — | FIXED (B01) |
| SVC-13 | OPTIONAL | 60% | `MimicChat.userPrompt` | Earlier lines not quoted. | Prompt-injection surface. | Quoted (and names replaced). | `geminiPromptsCarryNoNames` | FIXED |

### Phase 1 gate (actual results)

| Build | Command | Result |
|---|---|---|
| Forge 1.20.1 | `./gradlew runGameTestServer --offline` (JDK 17) | All 98 required tests passed |
| Private | same | All 99 required tests passed |
| Fabric 1.21.1 | `./gradlew runGametest --offline` (JDK 25) | All 98 required tests passed, 0 failures |
| Fabric 1.21.11 | same | All 99 required tests passed, 0 failures |

New/extended regression tests: `chatOptOutKeepsNoWords`, `geminiPromptsCarryNoNames` (all builds); night schedule
after `/time set`, Mending orb touch and anvil leftovers (Forge/private; Fabric already strips all enchantments in
`inventoryTick` and clears the anvil result in `AnvilMenuMixin`, so EW-1/EW-2 did not apply there).
Port notes: Fabric has no `javax.annotation`; Fabric 1.21.11 has no fog-wisp shader (C2 not applicable) and uses
`Entity.onRemoval(reason)` (BC-1 keys on `!reason.shouldDestroy()`). The `debugeverything` self-check still reports one
environment-dependent check failing, as in every run since 2.9 (not a game test).

## Phase 2 — CODE REMOVAL

### The 22 candidates

Every candidate was searched for in `src/main` and `src/gametest` (calls and method references) in all builds. None has a
production caller; **every one is used by the game tests**, which live in another source set and package (so they
cannot become package-private), and several exist to check consent/deletion (`hasGenerationEntry`, `pendingDeletes`,
`madeWithForTests`, `dropPendingForTests`) or reset ownership (`owners`). Moving them into fixtures would need
injection seams through production classes, which is worse design than a small documented hook. Decision: retain all,
as the prompt allows ("If a test hook is necessary and moving it creates worse design, retain it").

| Method | Consumers | Classification | Status |
|---|---|---|---|
| `LurkerBrain.hangForTests()` | game tests (1 call site) | CRITICAL DO NOT REMOVE (test coverage) | RETAINED |
| `LurkerBrain.standForTests()` | game tests (1 call site) | CRITICAL DO NOT REMOVE (test coverage) | RETAINED |
| `LurkerDirector.planForTests()` | game tests (1 call site) | CRITICAL DO NOT REMOVE (test coverage) | RETAINED |
| `LurkerDirector.darkShapeForTests()` | game tests (1 call site) | CRITICAL DO NOT REMOVE (test coverage) | RETAINED |
| `Omens.fakeSaveFigureForTests()` | game tests (1 call site) | CRITICAL DO NOT REMOVE (test coverage) | RETAINED |
| `VoiceClone.madeWithForTests()` | game tests (1 call site) | CRITICAL DO NOT REMOVE (test coverage) | RETAINED |
| `VoiceClone.dropPendingForTests()` | game tests (1 call site) | CRITICAL DO NOT REMOVE (test coverage) | RETAINED |
| `VoiceClone.stepForTests()` | game tests (3 call sites) | CRITICAL DO NOT REMOVE (test coverage) | RETAINED |
| `VoiceClone.startForTests()` | game tests (1 call site) | CRITICAL DO NOT REMOVE (test coverage) | RETAINED |
| `LurkerDirector.resetBells()` | game tests (3 call sites) | CRITICAL DO NOT REMOVE (test coverage) | RETAINED |
| `GeminiClient.remembersAnything()` | game tests (1 call site) | CRITICAL DO NOT REMOVE (test coverage) | RETAINED |
| `Apparitions.firstPos()` | game tests (1 call site) | CRITICAL DO NOT REMOVE (test coverage) | RETAINED |
| `ClientEffects.currentFog()` | game tests (2 call sites) | CRITICAL DO NOT REMOVE (test coverage) | RETAINED |
| `ClientEffects.fogTargetNow()` | game tests (1 call site) | CRITICAL DO NOT REMOVE (test coverage) | RETAINED |
| `ClientEffects.surgeTicksLeft()` | game tests (1 call site) | CRITICAL DO NOT REMOVE (test coverage) | RETAINED |
| `ClientOmens.showingFace()` | game tests (1 call site) | CRITICAL DO NOT REMOVE (test coverage) | RETAINED |
| `UnderBed.showing()` | game tests (2 call sites) | CRITICAL DO NOT REMOVE (test coverage) | RETAINED |
| `SnippetStore.ioRunning()` | game tests (2 call sites) | CRITICAL DO NOT REMOVE (test coverage) | RETAINED |
| `VoiceClone.pendingDeletes()` | game tests (2 call sites) | CRITICAL DO NOT REMOVE (test coverage) | RETAINED |
| `VoiceConsent.hasGenerationEntry()` | game tests (4 call sites) | CRITICAL DO NOT REMOVE (test coverage) | RETAINED |
| `AfkTracker.isManual()` | game tests (2 call sites) | CRITICAL DO NOT REMOVE (test coverage) | RETAINED |
| `ServerStateReset.owners()` | game tests (1 call site) | CRITICAL DO NOT REMOVE (test coverage) | RETAINED |

### Additional cleanup scan

| Check | Method | Result |
|---|---|---|
| Unused private methods | every `private` method name counted in its file | none (2.9.1 sweep removed them) |
| Unused private fields | same for fields | none |
| Unused imports | every single-type import counted in its file | none |
| Old animation paths | `tools/check_jar.py` rejects `animations/` and `geckolib/animations/` copies | none in the jars (2.9.2) |
| Stale config keys | config spec vs uses | none removed: every key is read; keys are kept for compatibility anyway |

Nothing else was removed: the remaining code is live or required by the rules above.

### Animation deduplication (DONE, verified equivalent)

- Path: `assets/foglurker/rig/big_lurker.animation.json` (identical in all builds before the change).
- Tool: `tools/geckolib/dedup_keys.py IN OUT` (deterministic, idempotent; noted in `big_lurker_anims.py`). The source
  stays recoverable from git history; the generator is unchanged.
- Rule: the rig samples with Catmull-Rom using the key before and the two after each segment. A key is dropped only if
  it and the two keys on each side hold exactly the same value; first/last keys, every animation, bone, duration,
  loop flag and `lerp_mode` stay. No event/sound/particle markers exist in the file.
- Check: every rotation/position channel of all 47 animations sampled old vs new at every key time, half-way between
  keys and on a 1/240 s grid, with the same interpolation as `GeoAnimations.Anim.add`; the per-bone smoothing flag is
  checked unchanged. Largest difference 4.3e-14 (floating-point noise). A second run drops nothing.

| Metric | Before | After |
|---|---|---|
| Animations | 47 | 47 |
| Keyframes | 95,306 | 62,255 (−33,051, −34.7%) |
| Raw JSON | 5,914,795 B | 3,878,848 B (−34.4%) |
| gzip | 516,131 B | 416,574 B (−19.3%) |

Phase 2 gate: Forge 98/98, private 99/99, Fabric 1.21.1 98/98 game tests passed with the new file.
Load time or FPS were not measured for this change alone (no claim made). Applied to Forge, private and Fabric 1.21.1;
Fabric 1.21.11 left unchanged (owner: fixes only).

## Phase 3 — IMPLEMENTING/FEATURES

Scope (owner): Forge, private and Fabric 1.21.1. Fabric 1.21.11 gets no features (legacy cut). Version: 2.11.0 (a
FEATURES step from 2.10.0, per CLAUDE.md), on all four builds; the 1.21.11 README says it carries the fixes only.

| ID | Rec. | Disposition | What was done / why |
|---|---|---|---|
| F02 Accessibility | 100% | IMPLEMENTED | Client config `[accessibility]`: `cameraShake` (scare shake/roll), `flashes` (red reveal pulse), `jumpscareFaces` (lunging face, window face, under-bed face), `scareVolume` 0–100 (only `foglurker:` sounds, via an optional client mixin on `SoundEngine.calculateVolume`; clamped so it can only make sounds quieter). Defaults keep today's behaviour. Existing `screenEffects`/`fogEffects`/`fogOverlay`/`fogParticles` and the server `jumpscares` switch stay. All checks are read per frame/tick, so a config reload applies at once; everything is client-side, so each player in multiplayer chooses for themselves. Test: `accessibilityVolumeOnlyTouchesItsOwnSounds`. |
| F10 Diagnostics | 99% | IMPLEMENTED | `/foglurker diagnostics` (op/host) previews the whole report in chat; `[EXPORT]` (`/foglurker diagnostics export`) writes `foglurker_diagnostics/diagnostics-<time>.txt` in the game folder. Holds versions (mod, Minecraft, loader, Java, OS), mod ids/versions, every common setting, and counters (difficulty, natural spawning, key set yes/no, voice chat active, GeckoLib, players online as a number, creatures out, average tick ms, missing mixin features, memory). Never names, UUIDs, chat, recordings, keys or coordinates; never uploaded. Test: `diagnosticsHoldNothingPersonal` (no name, no UUID pattern, no key). |
| F01 + F05 Director variety / history | 98% / 96% | IMPLEMENTED (bounded) | The director already paces visits (every-other-night schedule, roll interval, leave-alone after escapes, haunting fatigue per day). Added: each player profile keeps the last 6 haunting kinds (kind names only, saved as `recentScares`; older saves load empty). The haunting pick weighs a kind used in the last two hauntings ×¼ and earlier in the history ×½, never 0 (it may be the only one that fits). Test: `scareHistoryIsBoundedAndVariesThePicks` (bound, save/load, old saves, weights). |
| F04 Performance presets | 97% | DEFERRED | No measurement shows a client cost worth a preset system: the 2.9.x load tests were within noise, the existing toggles (`fogOverlay`, `fogParticles`, Minecraft's own particle/distortion settings) already cover the costly effects, and the animation file is now 35% smaller. Revisit with real profiling data. |
| F03 Multiplayer diversity | 93% | DEFERRED | Needs multi-client testing this environment cannot do (one headless test server; no real clients). Per-player scoping already exists for hauntings, fog and faces. |
| F06–F09 | 84–89% | DEFERRED | Not authorized for this release (expansion scope). |

Additional ideas found in code: none added (prefer few useful changes).

Phase 3 gate (2.11.0): Forge 101/101, private 102/102, Fabric 1.21.1 101/101, Fabric 1.21.11 99/99 game tests passed.

## Phase 4 — FINAL VALIDATION

### Builds (2.11.0)

| Build | Command | Result | `tools/check_jar.py` |
|---|---|---|---|
| Forge 1.20.1 | `./gradlew build -x test --offline` | OK, `FogLurker-2.11.0.jar` 4,073,870 B | OK (8 mixins, GeckoLib 4.8.6 jar-in-jar, 677 files) |
| Private | same | OK, 4,095,695 B | OK (685 files) |
| Fabric 1.21.1 | `./gradlew build -x test --offline` | OK, 3,733,692 B | OK (25 mixins, GeckoLib 4.9.6, 697 files) |
| Fabric 1.21.11 | same | OK, 3,975,710 B | OK (23 mixins, GeckoLib 5.4.6, 720 files) |

`check_jar.py` validates `mods.toml`/`fabric.mod.json` and the version, mixin configs and their classes, the refmap,
every JSON file, sounds.json against the .ogg files, the 47 required animation names, lang keys and the GeckoLib
jar-in-jar.

### Compared with the 2.10.0 jars

| Build | Size | Files | Added | Removed |
|---|---|---|---|---|
| Forge | 4,174,724 → 4,073,870 B | 673 → 677 | `Accessibility`, `Diagnostics`, `ScareVolumeMixin`, `DisguiseCache$1` (the LRU map) | none |
| Private | 4,196,563 → 4,095,695 B | 681 → 685 | same | none |
| Fabric 1.21.1 | 3,835,635 → 3,733,692 B | 693 → 697 | same | none |
| Fabric 1.21.11 | 3,971,850 → 3,975,710 B | 719 → 720 | `DisguiseCache$1` | none |

The ~100 KB drop is the smaller animation file (compressed in the jar).

### Game tests (final)

Forge 101/101, private 102/102, Fabric 1.21.1 101/101, Fabric 1.21.11 99/99 (all required tests passed). Commands:
Forge/private `./gradlew runGameTestServer --offline` (JDK 17, run/world and the common config reset first), Fabric
`./gradlew runGametest --offline --max-workers=1` (JDK 25).

### Client start and world creation

- Forge client, headless (`xvfb-run … runClient -PfoglurkerLoadTest=audit211`): title screen in 19.60 s, a new world
  created and joined in 37.35 s (2.10.0 era runs: 17.0 s / 42.2 s; within noise on this shared machine). The log shows
  `ScareVolumeMixin` applied to `SoundEngine`, the `[accessibility]` section written to `foglurker-client.toml`, and no
  animation warning (the deduplicated file loaded). The only errors are the machine having no audio device and no
  Realms login.
- Fabric 1.21.1 client, headless `runClient`: loaded all resources and reached the menu; no Fog Lurker error or
  warning (stopped by the 300 s timeout, as it has no auto-exit).

### Skipped, with reasons

- Dedicated server start: needs the Minecraft EULA accepted, which the owner forbids here. The game-test server
  covers server start-up, world creation, registries and data loading on every build.
- Multiplayer with several real clients, Simple Voice Chat with real audio, and live Gemini calls: not possible in this
  environment (no second client, no audio device; no live paid requests by rule). Covered by game tests with fakes.
- Fabric 1.21.11 client start: the build got fixes only; its game tests passed.

### Release blockers

None. Deferred items (BS-6, BS-8, C7, SVC-8, SVC-11, F03, F04, F06–F09) are documented above and do not block.

**RELEASE: READY** (2.11.0, all four builds).
