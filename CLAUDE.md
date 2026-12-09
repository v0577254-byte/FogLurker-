# Working on Fog Lurker

## Version numbers: MAJOR.FEATURES.PATCH

The same version goes on all four builds (Forge 1.20.1, the private build, Fabric 1.21.1, Fabric 1.21.11):
`mod_version` in each `gradle.properties` and the version in each README (title, install line, build line, "New in").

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
