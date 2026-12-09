# Fog Lurker sounds: what there is, what the new body still needs, and prompts to make them

Every creature sound is a sound event of the mod's own (see "Sounds: use your own" in the README): a resource pack can
replace any of them with `.ogg` files without touching code. Export **mono** `.ogg` (Vorbis, 44.1 or 48 kHz, peaks at
about -1 dBFS, no silence at the start), so Minecraft plays them from where the creature is.

The prompts below are written for text-to-sound-effect generators (ElevenLabs Sound Effects, Stable Audio and the like).
Make 2 to 4 takes of each and use them all as variants of one event: the game picks one at random each time, so the
creature never sounds like a loop.

## 1. Already in the mod

| Event | Plays when | Default sound | Prompt for your own recording |
| --- | --- | --- | --- |
| `lurker.scream` | it dies; the night meeting; it screams before a chase | Enderman scream | "A distorted, inhuman shriek from a huge emaciated creature, starting as a strangled human gasp and tearing into a high, wet, rasping scream with a broken voice crack in the middle, ending in a long rattling exhale. Dry, close, no music, 2.5 seconds." |
| `lurker.reveal` | it sheds its stolen shape | Warden roar | "A deep, guttural roar that rises out of a wet crunching of bones and stretching skin, the jaw clicking open, a throaty growl swelling into a bellow with a faint human scream underneath. Close and dry, 3 seconds." |
| `lurker.hurt` | it is hit (the flinch animation) | Enderman hit | "A short pained shriek from a gaunt creature, sharp intake, then a cracked hiss through clenched teeth, a click of bone. Close, 0.6 seconds." |
| `lurker.attack` | the bite | Warden sonic charge | "A long jaw snapping shut with a hard clack of many teeth, a wet tearing snarl right before it, the breath hissing out after. Close, punchy, 0.8 seconds." |
| `lurker.whisper` | it idles or stalks unseen | cave ambience | "A barely audible, breathy whisper in no language, like someone exhaling words through broken teeth in a dark forest, slight reverb, 3 seconds." |
| `lurker.whisper_see` / `_scared` / `_house` | its spoken whispers | the mod's own recordings | (voice lines: "can you see me", "dont be scared", "interesting house") |
| `lurker.vanish` | it is gone | Enderman portal, pitched down | "A soft reversed whoosh that sucks inward and stops dead, with a faint wet click at the end, 1 second." |
| `lurker.heartbeat` | your heart while it hunts you | Warden heartbeat | "A slow, heavy human heartbeat heard from inside the chest, muffled, getting slightly faster, 4 seconds, seamless." |
| `scare.scream_behind`, `scare.face_scream`, `scare.face_shriek`, `scare.shriek`, `scare.roar_far`, `scare.distant_scream`, `scare.giggle`, `scare.glass_break` | the jumpscares | vanilla sounds (see the README table) | these want real recordings: a scream right behind you, a face screech, a distant roar in fog, a person screaming far off in trees, a low wrong giggle, glass shattering in a quiet house |
| `scare.heartbeat`, `scare.hum`, `scare.fog_whisper`, `scare.sniff`, `scare.wall_slam`, `scare.whisper_ear` | the other scares | the mod's own sounds | (already made by `tools/make_scare_sounds.py`) |

## 2. Needed for the new body and its animations (not in the mod yet)

These would make the new animations audible. Each would be a new sound event (`lurker.<name>`) played from the
animation at the moment shown.

| Proposed event | Animation moment | Prompt |
| --- | --- | --- |
| `lurker.step` | each hand or foot planted (walk, stalk, sprint, stand walk) | "A single bony claw step on soft ground: a dry click of long nails, then a light thud and a faint crunch of grass and soil, like a huge insect-thin creature placing its hand slowly. Close, 0.3 seconds. Several variations." |
| `lurker.step_sprint` | each footfall at a sprint | "A fast heavy footfall of a long-limbed creature galloping: claws digging into dirt, a thump, soil spraying. Close, 0.25 seconds." |
| `lurker.tail_drag` | its tail dragging behind it while it moves (looped or played every stride) | "A long bony tail dragging across forest ground: a slow dry scrape over dirt, leaves and small stones, vertebrae knocking softly, a faint hiss. Seamless loop, 3 seconds." |
| `lurker.breathe` | idle and crouch (with its breathing) | "Slow, wet, rattling breathing of a starving creature, air whistling through a long open mouth and broken teeth, a click in its throat on every breath. Close, 4 seconds, seamless loop." |
| `lurker.jaw_clack` | its jaw shifts and chatters (the twitches) | "Teeth clicking together several times fast, a dry chattering of long bony jaws, almost like a skeleton's teeth rattling. Close, 0.5 seconds." |
| `lurker.bone_crack` | a twitch, a head snap, rising to stand | "A sharp crack and pop of a bone and joint snapping into place, a wet crunch, the creak of stretched tendon. Very close, 0.4 seconds." |
| `lurker.alert` | the alert head-lift when it notices you | "A sharp intake of breath through teeth that stops dead, followed by a single click deep in a throat, then silence. Close, unsettling, 0.8 seconds." |
| `lurker.stand_creak` | rising onto its hind legs to full height | "A long creaking groan of joints and bones stretching, cracks popping one after another as something very tall slowly unfolds, a deep exhale at the end. 2.5 seconds." |
| `lurker.death_fall` | the end of the death animation | "A long thin body collapsing onto dirt: bones clattering, a heavy thud, a last rattling breath and one final twitching scrape. 1.5 seconds." |
| `lurker.hang_creak` | hanging under a branch | "Wood and leaves creaking under weight, a slow sway, tiny claw scratches on bark, a low breath. Seamless loop, 4 seconds." |

## 3. How to add them

1. Put the `.ogg` files in a resource pack under `assets/foglurker/sounds/` (for example `sounds/creature/step_1.ogg`).
2. For the events in section 1, point them at your files in the pack's `assets/foglurker/sounds.json`:
   ```json
   { "lurker.scream": { "replace": true, "sounds": ["foglurker:creature/scream_1", "foglurker:creature/scream_2"] } }
   ```
3. The events in section 2 also need a line of code each (registering the event and playing it from the animation);
   say which ones you want and they can be wired in.
