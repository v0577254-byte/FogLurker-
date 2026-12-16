# Working on Fog Lurker

## Version numbers: MAJOR.FEATURES.PATCH

The same version goes on every active build (Forge 1.20.1, Fabric 1.21.1 and NeoForge 1.21.1, the last added on 16 Dec 2026
at the owner's request):
`mod_version` in each `gradle.properties` and the version in each README (title, install line, build line, "New in").
Retired builds keep their last version: the private build is archived at 2.11.0, and Fabric 1.21.11 is legacy from
Mon 14 Dec 2026 07:00 (Budapest). Neither gets changes or ports.

1. **MAJOR** (`x.0.0`) goes up only when the creature gets a brand new model, made from scratch and not reusing the
   old one, or when FEATURES would go past 20: the next new feature after `x.20.y` is `x+1.0.0` (1.20.8 → 2.0.0; there is never an `x.21.0`). FEATURES and PATCH go back to 0.
   Example: Fog Lurker model 1 → model 2 = 2.0.0; the 2.0.0 model then gets tweaked → 2.1.0. Reworking the existing
   model is a tweak and does not count: 2.5.0's longer body, wider shoulders, longer arms, new fingers, tail and
   GeckoLib animations were a tweak (a FEATURES step from 2.4.4).
2. **FEATURES** (`x.y.0`) goes up only when new ideas are added (new behaviour, scares, sounds, items, structures,
   commands...) or the model is tweaked. PATCH goes back to 0. It goes up to 20 at most (see MAJOR).
3. **PATCH** (`x.y.z`) goes up only for bug fixes.

Unreleased work is numbered as one release: a version is decided by everything in it since the last jar that was
handed out (a new model plus new features in the same release is one MAJOR step, not two).

`voicechat_api_version` is the Simple Voice Chat API's version, not ours: never change it with the mod's version.

## Release plan: 24 Dec 2026, 12:00 Budapest

- 14–24 Dec 2026 is one work period for one release (the Christmas batches, features 1–25), handed out on
  **24 Dec 2026 at 12:00 Budapest time (UTC+1)**. No jar with any of this work is handed out before then.
  The 2.11.0 jars (from before the Christmas batches) were already handed out on 13 Dec.
- Everything done in it is a single unreleased release (see above): `mod_version` and the READMEs stay at 2.11.0
  until release day, then the version is decided once from all of it since 2.11.0 (for example a brand new model →
  3.0.0, new features or a model tweak → 2.12.0, fixes only → 2.11.1).
- Builds in scope: Forge 1.20.1 (primary), Fabric 1.21.1 and NeoForge 1.21.1 (`foglurker-1.21.1-neoforge`, its game
  code shared with the Fabric build). Every change goes to all three; game tests on all three before each commit.
- Release day (24 Dec, before 12:00): all game tests, build the three jars, check them with `tools/check_jar.py`, bump the
  version and READMEs, commit and push, then hand out the jars at 12:00.
