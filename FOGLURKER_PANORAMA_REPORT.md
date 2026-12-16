# Divine Intervention • Christmas menu

Private development based on e14a8c2. Both active trees retain 2.11.0. No publication, push, version change, EULA acceptance, or edits to archived targets.

## Design

The supplied file has two rigs, packed textures and no actions. The Blender script hides the smaller crawler, keeps the big rig on all fours, and aims the head bone using the upper jaw's local axes. Both eye highlights come from the supplied emissive map. Block terrain, snow, spruce, ground cover, lighting and mist are generated locally. No third-party artwork.

One fixed 2560 × 1024 perspective view keeps the eyes trained on the player. A single projection avoids cube joins, face conventions and a rotating view of an empty forest. Uniform scaling covers the window and places the eyes to the right of the controls. Extreme narrow windows may place the controls over the figure. On Forge, the existing optional title hook draws over the vanilla panorama immediately before the logo and widgets. Fabric draws its widgets before the logo. Its TitleScreenMixin now redirects the panorama call itself, passing through to vanilla when disabled. This ordering was checked against both clients’ bytecode and screenshots. No custom screen, entity, world, microphone, audio or network code is needed.

The existing seasonalMenu client setting selects on, off (vanilla with no extra widget), or december. The calendar is read at title initialization. Fog toggles menuFog, saved in the client config. Off removes all three drifting layers. Distant depth shading is part of the forest artwork. screenEffects=false or vanilla panorama speed zero stops drift. Vanilla controls and focus remain in their normal rendering order. Both textures are static resource identifiers handled by Minecraft's texture manager, including reload and shutdown. No frame-by-frame mesh, buffer or texture creation in mod code.

## Files

- Both active trees change client/SeasonalMenu.java, config/FogLurkerConfig.java, lang/en_us.json and textures/menu/{winter,mist}.png with texture metadata.
- Forge ClientEffects.java and Fabric ClientSetup.java register the button only when the seasonal background is enabled.
- Forge ClientShowcase.java and Fabric dev/FabricShowcase.java plus the Fabric Gradle dev run add reproducible screenshot checks. These harnesses stay out of distribution jars.
- tools/panorama contains the scene generator, depth grade and screenshot checks. The edited Winter.blend and captures are separate private review files.

## Reproduction

Use an empty working directory with a copy named work.blend and the scripts from tools/panorama. The source must retain its packed images. With Blender 4.3.2, Python, NumPy, SciPy and Pillow, run

```sh
blender -t 2 -b -Y work.blend -P forest.py
python finish.py
```

Copy winter.png and mist.png to the two textures/menu directories alongside the supplied metadata. The 12-sample Cycles render also writes Winter.blend, light.png, depth0001.exr and depth.npy. The source file stays untouched.

The textures use 10 MiB plus 1 MiB at RGBA8 before driver overhead, estimated from dimensions. Actual VRAM, previous-menu memory and comparative frame times were not measured.

The winter texture is 1,367,734 bytes and the mist texture is 42,319 bytes. Each target has identical copies.

## Validation

Both Gradle builds passed and tools/check_jar.py passed for each 2.11.0 jar. The private development JARs remain local. The screenshot check verifies byte-for-byte packaged resources, absence of dev classes and scene files, transparent mist borders, separated eye highlights and image changes on fog toggle.

| Client | Forge 1.20.1 | Fabric 1.21.1 |
| --- | --- | --- |
| Build JVM / game JVM | 17 / 17 | 25 / 21 |
| Title 1280 × 720, auto and GUI 2 | Pass | Pass |
| Window 854 × 480 | Pass | Pass |
| Fog off then on via widget | Pass | Pass |
| Vanilla fallback via config | Pass | Pass |
| 1680 × 720 before and after reload | Pass | Pass |
| Fullscreen 1920 × 1080 | Pass | Pass |
| Lower-right mean absolute RGB change, on vs off | 4.90 | 8.31 |

The first Fabric capture exposed missing button backgrounds with the old hook. The retained captures are from the corrected run. Visual review shows the eyes, full silhouette and controls together. Screenshots are from the actual clients in a virtual X display with software rendering. No online multiplayer connection or interactive navigation of every vanilla submenu was tested. No gameplay, keyboard or vanilla widget handlers were replaced.

Run these in the relevant project directory with a fresh dev profile, accessibility onboarding completed and a working display. The harness changes the dev window and GUI scale and toggles the dev fog preference.

```sh
# Forge
bash gradlew build runClient -PfoglurkerShowcase -PfoglurkerScene=menu
python tools/panorama/check.py
bash gradlew runGameTestServer

# Fabric, from foglurker-1.21.1-fabric
bash gradlew build runClient -Pshowcase -PfoglurkerScene=menu
python ../tools/panorama/check.py
bash gradlew runGametest
```

A second local test harness created a fresh single-player world in each client, waited for gameplay, disconnected and captured the restored title at 1280 × 720. Both passed. The one-off harness was removed after testing. Each screenshots directory contains eight menu checks and the ninth world-return capture. The packaged repository directory contains only the changed files, relative to the project root. The Blender input and its copy matched SHA-256 53eecf4ce51ae3642d85a032c5812a3c43cfc5ec46a596d4f8bfc49301140fa1.

Fabric passed 138 of 138 game tests. The first Forge run passed 136 of 138. The Christmas tree check found a non-player entity within 60 blocks, and the structure-height check measured the abandoned castle outside its tolerance (90th percentile 14 blocks, worst 20). Neither assertion exercises the menu. The first run used the same dev directory as client testing. A second Forge run used an isolated project copy with a fresh world and configuration. Gameplay and test assertions were unchanged.

The isolated Forge run passed 137 of 138. The tree check still failed, while the castle check passed. A separate underground test run using Forge's spawnPos option passed the tree check but reported a ship on land. There is no verified all-green Forge server suite. No menu check failed in these runs. The later splash-text update and its client captures are documented in FOGLURKER_CHRISTMAS_REPORT.md.
