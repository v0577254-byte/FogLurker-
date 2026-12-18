# Fog Lurker for Minecraft 1.21.1 (Fabric) — 2.12.0

The whole Fog Lurker mod (the same one as the Forge 1.20.1 version in the folder above, public line), ported to
**Fabric** and **Minecraft 1.21.1**: the creature and its disguises, the fog and mist, hauntings, sleep paralysis,
the night meeting, the Protector of the Fog, learning, the copied chat (with an optional Gemini key) and the
opt-in voice snippets. Every command and config option works the same; see the main README for what it all does.

For Minecraft 1.21.1, where many modpacks are. This is the maintained Fabric version: the 1.21.11 Fabric build
(`../foglurker-1.21.11-fabric`) is legacy from Monday 14 Dec 2026, 07:00 (Budapest time) and stays at 2.11.0. Use the
jar that matches your Minecraft version.

## New in 2.12.0 (same as Forge 2.12.0): the Christmas update

Everything of Forge 2.12.0 (see the main README for what it all does): a **setup menu** for every new world (nothing of
the mod runs until it is answered, or SKIP CONFIG keeps the config's values), a **warning before a new world** with
accessibility settings, **the Crucifix**, **enraged**, **chase music**, **churches**, **winter omens**, **signs**,
**naughty or nice** (`/foglurker points`, `/foglurker santa`), **atmosphere**, a **mind** that slips up, goes quiet and
learns how you get away (`/foglurker quietspell start|stop`), **leaps** up to 15 blocks up and 15 across (and up the side
of your tower), secret advancements, new animations and sounds, and a foggy title screen.

## In 2.11.0 (same as Forge 2.11.0)

- **Accessibility settings** in `config/foglurker-client.toml` under `[accessibility]`: `cameraShake`, `flashes`,
  `jumpscareFaces` and `scareVolume` (0–100%, only the mod's own sounds).
- `/foglurker diagnostics` (op): a report of versions, mods, settings and counters with nothing about any player;
  `[EXPORT]` saves it to `foglurker_diagnostics/` in the game folder (never uploaded).
- Hauntings remember the last few kinds used on each player and pick those less often.
- Fixes: a creature left behind when its chunk unloads, `/time set` stopping night visits, no player names sent to
  Gemini, voice-copy safety, ships kept off frozen oceans and monuments, and a 35% smaller animation file (same motion).

## New in 2.10.0 (same as Forge 2.10.0)

- **A moored ship** (rare, oceans): a small ship lying still at anchor, the sea right up to its bow signs, built only on open
  water deep enough for its keel: a glass bridge whose screens read "ALL SYSTEMS: DAMAGED. ABORT!", cabins, dining rooms
  and an engine room with one redstone in its hopper and one in its chest. The ship is HIFI44_2's build.
- **A shipwreck** (rare, beaches): the same ship run aground, broken in two, bow sunk in the sand, roof caved in, glass
  shattered. Its two redstones are still there.
- `/foglurker locate ship` and `/foglurker locate ship-wreck`.

## New in 2.9.2 (same as Forge 2.9.2)

- **Faster structure placement:** the flat, dry ground check stops early and never reads the same spot twice;
  structures land in exactly the same places.
- **Faster start-up, no first-sight stutter:** the animation file is out of GeckoLib's folders (GeckoLib no longer
  reads it for nothing at every start), and the mod reads it in the background while the game loads.

## New in 2.9.1 (same as Forge 2.9.1)

- **Fixes.** The pillager patrol now walks up with its puppets instead of wandering off; the tower knock-off and the
  maul only land on the player they were meant for, and a ward lit meanwhile stops them; a creature frozen with
  `{NoAI:1b}` leaves; spectators no longer roll lookout-tower loot; voice-copy and API-key edge cases fixed; the
  30-day voice clean-up can no longer be skipped by a damaged timestamp.
- **Faster and smaller.** Unused code removed; less work every tick and every frame.

## New in 2.9.0 (same as Forge 2.9.0)

- **It stares into your eyes.** Sometimes its true form comes out into the open, crouches and stares into your
  eyes for about 30 seconds, its head following yours, tipping from side to side and two or three times turning
  right round on its neck. Then it attacks, or it is gone.
- **It leaps like a cat.** Before a leap up it creeps back a step and shimmies its hindquarters, then springs off
  its back legs, stretches out long in the air and lands front paws first. It shimmies before a pounce too.
- **It feeds.** Sometimes its true form kills an animal near you (never a named, tamed or leashed one) and crouches
  over it, tearing at it. Get close or watch too long and it lifts its head and stares at you, then attacks or leaves.
- **More of it moves.** It swims like an eel, comes down walls head first, and standing tall it lifts its head and
  stares down at you.
- **The small crawler moves more too.** It sniffs, tilts its head, flinches, screams, leaps, swims, flails as it falls
  and curls up as it dies. (Fixed: one you had never kicked could look as if it was tumbling over and over.)

## New in 2.8.0 (same as Forge 2.8.0)

- **It peeks round trees.** Watching you in its true form with a tree trunk between you, it hides behind the trunk
  and leans out round it to look at you, ducking back when you look that way.
- **Its leap, its climb and its high swipe are animated.** It coils low before it leaps, flies with its limbs
  streaming behind it and reaches for the landing with its long arms, then takes the impact on buckling elbows. It
  climbs walls and pillars upright, hand over hand, knees splayed and tail hanging, looking up at you. The swipe that
  knocks you off your tower is one long arm thrown up over its head and across.
- **It mauls, flees, falls and crawls along ceilings, animated.** It tears at you with its head and both arms when it
  pins you, scuttles off low and fast when it flees, steps round to turn on the spot, flails when it falls, crawls
  upside down along ceilings, and drops from a branch twisting to land on all fours.

## New in 2.7.0 (same as Forge 2.7.0)

- **Breaking your tower out from under you does not save you.** A gap of up to 3 blocks under the part you stand on:
  it leaps the gap and climbs on up toward you. A bigger gap: it backs off and knocks you off (the big one rises to
  its full height and swipes, reaching about 11 blocks up; otherwise it leaps up at you, about 7 blocks). The blow does
  1 / 2 / 3.5 / 4.5 / 6 hearts from Very Easy to Deathwish (armour does not soften it) and the fall does no damage; on
  Deathwish it then pins you and mauls you for 10 seconds (no running or jumping, a 1-heart bite every 2 s).
- **It leaps.** In its true form it can leap about fifteen blocks up and up to fifteen blocks across (as far as it
  takes to reach you) onto the ledge, pillar or roof you are on (within about fifteen blocks, when it can see you), crouching low for a moment first as a warning; up a pillar you towered
  (even the part left above a gap you broke out under you) it springs up its side, grabs on and climbs the rest. Now and then it
  pounces across open ground in one high arc. It needs room for the whole arc, leaps at most every 8 seconds and
  takes no damage from the landing.
- **More ways it moves.** It looks up at you when you are high above it (on a roof, a tower, a hill): the neck rises,
  then the skull tips right back. Its tail drags and scrapes along the ground as it walks, sweeps from side to side
  while it crouches to pounce, and lashes once when it notices you or is hit. Alone and calm, now and then it tilts its
  head to one side, or sniffs along the ground. It rears up with its arms spread when it screams, gets up off all
  fours hips first, flattens itself to crawl under anything low (a roof two blocks up), and digs itself into the
  ground with its claws.

## New in 2.6.0 (same as Forge 2.6.0)

- **At night it comes as itself 45% of the time, as a player 20% and as a hostile mob 35%.** The player is a
  friend who is online, otherwise you; the hostile mob is a zombie, skeleton, creeper, spider, enderman, witch or
  pillager (a husk in the desert, a stray where it snows). By day it chooses as before.

## New in 2.5.1 (same as Forge 2.5.1)

- **It no longer gets trapped in boats.** In its true form it will not sit in a boat put down in its way (any mob
  narrower than a boat is seated in it otherwise, like an enderman), and if it was seated in one while disguised,
  it climbs out the moment it shows what it is. Disguised, it still does what the mob it copies does.

## New in 2.5.0 (same as Forge 2.5.0)

- **The big one has a new body**, a GeckoLib model built in Blender (`tools/geckolib/` in the folder above): longer,
  its shoulders set wide apart so its arms no longer hide its face, arms that hang to its ankles when it stands,
  jointed clawed fingers and toes, a long tail with a bony barb that drags on the ground behind it, ribs and spine, an upper and a lower jaw, even rows of teeth, a detailed texture and
  eyes that glow through the dark and the fog.
- **New GeckoLib animations, blended smoothly**: idle, stalk, crawl, sprint, crouch, alert, bite, hurt, death, and its
  standing, upright walk, kick, hanging and lying poses. Walks are played by how far it really moves (no sliding feet),
  its head follows you on its own, it leans into turns, and it twitches, shifts its jaw, clenches its fingers, goes dead
  still and then starts suddenly. Every player sees the same movements.
- **New sounds for its body and the scares**: claw steps on every footfall of its walk, quieter when it stalks, a
  gallop when it sprints and booming steps when it walks at full height; its tail dragging, slow breathing, jaw clacks,
  bone cracks with its twitches and head snaps, a hiss when it notices you, the creak of rising, the thud of falling dead
  and the creaking branch it hangs from. Every scare now has sounds of the mod's own as well.
- **GeckoLib 4.9.6 is packed inside the jar**: nothing extra to install. If GeckoLib is missing or cannot be used, the
  creature is drawn with the built-in models from before. This version reads its models from `assets/foglurker/geo/`; the big one's animations are in `assets/foglurker/rig/`, out of GeckoLib's folders (the mod plays them itself, so GeckoLib need not read them at every start).
- See the main README ("What it really looks like", "Editing the model in Blender", "Known limits").

## New in 2.4.4 (same as Forge 2.4.4)

- **You are told if another mod kept part of Fog Lurker out**: if an optional mixin did not go in (for example the one
  that makes Armour of the Fog protect properly), the log says so at start, `/foglurker debugeverything` lists it, and
  every op is told once in chat when they join.
- **Haunting gaps**: the README now says what really happens (a day usually ends at about 1.5 times the gap, not 2.5).
- **The hunt heartbeat has a subtitle** ("Your heart races"); a test now checks that every sound has one.
- **Voice shutdown**: clips still waiting when the server stops are dropped and zeroed (as before, now said correctly),
  and nothing throws if a clip or clean-up arrives while the voice thread is stopping.
- **A test now plays out the opt-out with a real second player online**: the creature never picks someone who opted out.

## New in 2.4.3 (same as Forge 2.4.3)

- **No crash in world generation if another mod blocks an accessor**: the village well checks that its ground accessor
  went in before using it.
- **More optional mixins**: Armour of the Fog's protection, anvil and texture mixins are now optional too. The ones
  that stand in for Forge's events (player tick, Mauled, AFK, bells rung by arrows, the fog and chat hooks) stay
  required: the creature does not work without them.
- **The chat opt-out now fully covers you**: after `/fglurk chatlearning off` it never copies you (no name tag, skin
  or voice, not even as your own double), a copy of you that is out right then goes away, and your name is no longer
  used in haunted books.
- **Five scares have sounds of their own** (heartbeat, rising hum, fog whisper, sniffing, wall slam), made from scratch
  by `tools/make_scare_sounds.py` in the main folder. No two scares share a sound any more.
- **The Ascension template is in 12% of the barrels at abandoned campfires** (was 4%).
- **Clean-ups**: the voice snippet thread stops with the server, Gemini's rate limits and errors are forgotten when the
  server stops, and an opt-out's voice counter is dropped when that player leaves.
- **An issue-tracker link** in the mod list.

## New in 2.4.2 (same as Forge 2.4.2)

- **The chat opt-out covers your name too**: after `/fglurk chatlearning off` it no longer uses your name in fake chat
  or fake "joined the game" lines.
- **The chat notice comes back when there is news**: a player is told again when something they were not told about
  is switched on, for example a Gemini key added later (their chat then goes to Google).
- **Hauntings no longer fade out in long sessions**: they still thin out over a day, then start over each new day.
- **The Ascension From The Fog template can also be found in the barrel at abandoned campfires** (12%), not only in the
  rare structures and from the kill.
- **Your own sounds**: every scare sound is now its own sound event (`foglurker:scare.*`) that plays the old vanilla
  sound until you replace it with an .ogg in a resource pack. The main README lists them all.
- **More of the small mixins can fail safely**: the accessors (village wells, structure ground, the copied sheep, dog
  and swimming pose) and the armour texture mixin now switch their feature off with a warning instead of crashing
  (the village well's use of its accessor was only made safe in 2.4.3).
- **Voice clean-up runs off the server thread**, so many clips can no longer cause a lag spike every 10 minutes.
- **Tidier code**: the biggest classes are split into smaller ones (no change in behaviour).

## New in 2.4.1 (same as Forge 2.4.1)

- **Players are told what it does with chat**: once per world, the first time they join, with a clickable
  `/fglurk chatlearning off`. Server owners can turn the notice off (`showChatNoticeOnJoin`).
- **Clearer voice terms**: the snippets are encrypted on disk, but the server owner can still open them; they are
  deleted on opt-out or after 30 days away. For voice cloning, the 18+ is self-declared. `/fglurk optin` now shows the
  terms and opts you in only when you click **[YES]**.
- **`/foglurker debugeverything` is a dev tool**: it only exists with `dev.debugCommand = true` (off by default), for ops.
- **New config options** (all keep today's behaviour): `alwaysFog` and `alwaysFogStrength` (the light fog for worlds
  without their own `/foglurker fog` setting), `coverSearchRadius`, `showChatNoticeOnJoin`, `dev.debugCommand`.
- **A rare Ascension From The Fog template drop** when you kill it: 0.5% on Very Easy up to 3% on Deathwish.
- **Fewer clashes with other mods**: the Armour of the Fog protection change no longer takes over the call other mods
  change too, and if another mod changes the anvil or village generation, those two small features switch off with a
  warning in the log instead of stopping the game from loading.
- **Fixes**: a dropped connection to Gemini is tried once more; the big one outside the lookout tower always stands
  clear of its walls; everything it keeps in memory for a world is cleared when the server stops (the tower timers
  were not); its search for cover is spread over a few ticks.
- **Fog wells and destroyed towers look for flatter ground**: on a slope one could stand a few blocks above the land on
  one side. The ground just round them now counts too, so they are a little rarer in hilly country.

## New in 2.4.0 (same as Forge 2.4.0)

- **The guide book "The Fog Lurker" by HIFI44_2**: every player gets it once, the first time they play in a world with
  the mod: what it is, when it comes, the signs it is near, the commands and the modes. The page on how to survive it
  has been scribbled out: only a few words can still be read. Lost it? `/foglurker guide give [player]` (for someone else: cheats / op).

## New in 2.3.1 (same as Forge 2.3.1)

- The destroyed lookout tower's chest always has its three things in the middle three slots, in this order: the
  spyglass, the note, the smithing template.

## New in 2.3.0 (same as Forge 2.3.0)

- **"Saving world..."**: very rarely, at night, your screen goes black with "Saving world..."; when it comes back, it
  is standing upright in front of you, off to one side (gone when you look straight at it).
- **A face in the window**: at night, at home, the next window you look straight at has its face pressed to the glass,
  for a split second.
- **It takes things**: one common thing (a torch if there are any) from a chest at your home, never anything valuable;
  later, at night far from home, it turns up out in the fog in front of you.
- **Its journal "Where You Have Been"** by UNKNOWN: a book that writes itself, a dated page about where you went every
  few minutes you are on the move, and when you slept, died, and what it took. The pages fill in while you carry it.
- New commands: `/foglurker force saving-world|window-face|take|give-back|journal [player]`.

## New in 2.2.0 (same as Forge 2.2.0)

- **It stands upright at its normal size** (about three blocks tall) out in the open, staring at you. Look straight at
  it (in first person: from third person, in F5, does not count) or let 30 seconds go by, and it comes for you; the kind
  that never attacks is simply gone (`/foglurker force upright`, `/foglurker force upright-passive`).
- **`/foglurker spawn tree-hang [player]`**: it hangs upside down from a tree near them ("no suitable trees found" if
  there are none).
- **Whispers in your ear**: "can you see me", "dont be scared", and near your home "interesting house". Three times
  as often at night.
- **At night it keeps a schedule**: once on every other night (the 1st, 3rd, 5th... night), at a random moment, and
  not at all on the nights between (never during the grace period). Sleep through a night it was going to come and it
  comes in the first minute of the morning instead.

## New in 2.1.1 (same as Forge 2.1.1)

- **The kick** (the ground rumbles): the big one now comes striding in upright, taller than the trees, the ground
  jolting under every step, and really kicks the old one: its leg draws back and swings through, and the old one goes
  flying about eight blocks, tumbling head over heels.
- **Climbing**: the big one no longer tips over backwards when it climbs a wall (with its back to the wall, facing
  you); its body now always faces the wall it climbs.

## New in 2.1.0 (same as Forge 2.1.0)

- **A destroyed lookout tower** (`/foglurker locate tower-destroyed`), in the same forests, taigas and windswept hills as the
  lookout tower: the stumps of its legs and a heap of dark oak thrown across the grass. Of its three chests two are
  empty; the third holds, always in its middle three slots and in this order, a spyglass, a hidden note ("Its
  weakness..." by UNKNOWN) and the Ascension From The Fog smithing template.

## New in 2.0.0 (same as Forge 2.0.0)

- **A new, bigger Fog Lurker**: longer and thinner, a longer jaw, its pale skin covered in cuts, bloody hands, and
  legs and feet red to the shins as if it walked through blood. A watcher in its real shape is sometimes the big one:
  it **stands up taller than the trees** (about 9.5 blocks) and watches you, or **hangs upside down under the trees**,
  climbing up only while you are not looking, and drops on you if you walk underneath. It is now its real shape
  everywhere (attacks, watchers, the night meeting, the force commands); the old crawler only turns up beaten up as
  the stray, and as the one the big one kicks away.
- **Deathwish, rare: the stray** (`/foglurker force stray`): the old crawler, bruised and beaten up, limps up like a
  hungry stray dog. Feed it meat (right click). Then it runs off in fear, because the big one is right behind you, standing perfectly still:
  "Dont move, Dont even look. Just stay still." Keep still 10 seconds and it leaves you alone; turn to face it or
  move half a block and it stares, sinks down smaller, and then if you run (or get 5 blocks away, or wait 15 seconds)
  "RUN, FAST!!" (one bite kills).
- **Deathwish, rare: the ground rumbles** (`/foglurker force meet-kick`): 1 in 5 night meetings that end in "RUN!"
  go differently. The old one never comes; "The ground is rumbling", it looks to its right, confused, the big one runs
  in and kicks it away, then "RUN, FAST!!": now the big one is after you. Get away and you get the usual 15 minutes of peace.
- **The big one outside the lookout tower** (`/foglurker force tower`): 5% each time you go into a lookout tower, it
  stands outside, stares in at you, then stomps off into the fog, the ground jolting under every step. It never attacks.

## New in 1.2.8 (same as Forge 1.9.0)

- **More jumpscares**: its face lunging at your screen with a shriek (dark red, never a bright flash), a shriek
  beside you, someone screaming far off, something sniffing at your neck, a low giggle behind you, something
  slamming into the wall, glass breaking and then a whisper, and a rising hum and then a scream.
- **Your heartbeat at the night meeting**: all through it, and the chase after it, you hear your own heartbeat,
  faster and louder the closer it is.
- **More sounds only you can hear**: a branch snapping behind you, a door creaking open somewhere behind you, and
  something crawling across the rock above you underground.

## New in 1.2.6 (same as Forge 1.8.1)

- **Advanced voice snippets: voice cloning** (a second opt-in, `/fglurk ADVANCED enable|disable|status|terms|record|accept-terms`):
  a player accepts the terms, then reads Google's consent sentence in voice chat and talks for about 15 seconds; with
  the server's Gemini key (paid tier) Google makes a copy of their voice, and a copy of them can then say new things
  out loud in it. `/fglurk ADVANCED disable` (or `/fglurk optout`) deletes it here and at Google. At most 3 new copies per player a day. See the main README.
- **A pillager patrol**: out wandering far from home and villages, it can come as a patrol of 3 to 5 pillagers. Only
  one is real; the rest are puppets that drop nothing and fall apart into fog when it sheds its skin
  (`/foglurker force patrol`).
- **Baby villagers**: it can copy a village child too (`/foglurker spawn baby_villager`).
- **Climbing**: in its real shape it turns onto the wall it climbs, and hangs upside down under a ceiling.
- **It digs itself away**: spotted in its real shape it claws at the ground and sinks into it, instead of flopping
  flat. It never breaks a block doing it.
- **Chat learning**: it learns how each player greets people and how they answered things, their shorthand ("idk",
  "rn"), their laugh and stretched words, and uses them when it copies them.

## New in 0.4.0 to 0.4.2 (same as Forge 1.7.4 to 1.7.6)

- **Armour of the Fog**: helmet, chestplate, leggings and boots made at a smithing table from netherite (or diamond)
  armour, an Ingot of the Fog and the **Ascension From The Fog** template (found in fortified castles, copied with fog
  items). Netherite's armour points, toughness 3, it does not burn and its mist drifts as you move; it takes 80% off
  (70% from diamond), is mended with Ingots of the Fog and cannot be enchanted. A full set stops Mauled and the bite's
  slowness, keeps sleep paralysis away and lets you see further into the fog. The pieces made from diamond have a
  light-blue outline (icon and worn).
- **Its own advancement tab**: seeing it, getting away, killing it, sleep paralysis, the Protector, the ingot, a bell,
  a scare burst, each of its six places and all of them (see the main README).
- **Structures stand level on the ground** (set at the middle height of the ground under all of it, the land shaped
  to meet the floor): no more floating over slopes or sinking into hills. The lookout tower is hand-built now, the
  hunters' bunker sometimes hides a secret chest, and village wells are never put on water.
- **Sleep**: the faint picture of it shows every time you sleep once 3 days have passed or you have seen it as itself;
  rarely, big red glitching words ask "€AN Y0UU $EE M33?" (`/foglurker force sleep-words`).
- A single poured bucket of water is a puddle, not a lake: it walks (and digs) through those; a waterfall or river
  run is still part of its water.
- `/foglurker locate <tower|tower-destroyed|campfire|castle|castle-abandoned|bunker|well>` and `/foglurker force spawn`.
- In chat it now calls itself **FogLurker** (the night meeting), and "the Fog Lurker" in replies.

## New in 0.3.2 (same as Forge 1.6.2)

- While you keep hitting it, it stands its ground instead of running off after its last bite (up to 5 minutes), and standing right next to you no longer counts as "not getting closer" (that limit is now a minute and a half).

## New in 0.3.1 (same as Forge 1.6.1)

- **No structure is ever built on water.** Before one is built, the ground under every part of it (and 3 blocks
  round) is checked; if any of it is sea, river or lake, it goes somewhere else.
- Haunted Books: where you sleep only goes in a chest by your own bed that nobody else has opened; a furnace that is
  still smelting gets no book; a book delayed by Gemini is not dropped where you no longer are.
- Your copy under the bed never shows while it hunts you or while you are AFK.
- A chest counts as one you opened only when it really opens for you (not a refused click, not sneak-placing
  something against it).
- Archer, witch, pillager and enderman copies no longer jump closer or vanish early for keeping their distance; a herd
  copy stuck 5 to 10 blocks away gives up after a minute; villager copies only come from villages.
- On Deathwish, a scare burst now takes 40% off its bite too; a sweep from hitting something next to it is not a
  Protector hit; the Protector can never keep an enchantment (so Mending cannot refill it).
- Admins cannot force sleep paralysis on an AFK player; repeating `/fglurk optout` no longer rewrites the consent file.

## New in 0.3.0 (same as Forge 1.6.0)

- **Haunted Books**: a book called "Haunted Book" (in dark red) turns up in a chest or barrel you opened, in a
  furnace's output slot, open on an empty lectern, or on the floor right behind you. Inside: your name over and over,
  things you said, how many times you died, your steps ("some of them were mine"), a tally of the nights it watched
  you, a name that will not stay still... Far more often than the old book (at most one every 4 minutes, anywhere).
  Only a book in your own chest at your base says where you sleep.
- **Knocking** on a door or a window near you. Nobody is there.
- **Under the bed**: about one sleep in three, a copy of you (your own skin) rises from under the foot of your bed and
  looks at you, for one second.
- **New shapes**: villagers (any job, dressed for the biome), the wandering trader, horses, donkeys, llamas, goats,
  rabbits, foxes, cats and mooshrooms, and in the dark skeletons, creepers, spiders, husks, strays, endermen, witches
  and pillagers.
- It **copies players more often**.
- **Stolen shapes act like the real mob**: animals and villagers wander, stand about, look around and only glance
  at you as often as the real ones do (a sheep grazes); no more creeping straight at you and staring. Hostile shapes
  move like their mob (skeletons keep their distance and circle, a creeper walks up silently and hisses, an enderman
  ignores you until you look at it).
- A **copy of a player only jumps when its path needs it**, never just because you jumped.
- **Six structures** (same as Forge 1.6.0): a lookout tower, an abandoned campfire, an abandoned castle and a warded
  fortified castle, a hunters' bunker and a fog-choked well (also inside plains, taiga and savanna villages), with
  their own loot. Its hotspots draw it at night, sleep paralysis is 25% in a hotspot bed, it shows itself at the fog
  line from up a lookout tower, and villagers by a fog well or a fortified castle's gate hide. See the main README.

## New in 0.2.1

- The line that sets the Gemini key (`/foglurker setgeminiapikey <key>`) is never kept: not in the chat box's history
  (the up arrow), and not in `command_history.txt`, where Minecraft 1.21 writes the commands you type in plain text. A
  key line already in that file from an earlier version is wiped from it the next time the game starts.

## New in 0.2.0 (same as Forge 1.5.0)

- It **rolls to appear every 10 minutes** instead of 5, so there is time to take in what just happened (an old config
  file still at 5 is moved to 10 once).
- **Jumpscares** among the hauntings: the fog rushes in around you for no reason and lifts again, a scream right behind
  you with a short jolt (the screen goes dark red for a moment, never a bright flash), a roar far off, a whisper at your
  ear, a heartbeat speeding up and stopping, something running past behind you. Config `jumpscares`.
- **Villagers sense it**: within 32 blocks (48 while it attacks), in any form, they run into their houses and hide, as
  when a bell rings. Config `villagersHide`.
- **AFK** only ends when you look around properly (45 degrees or more) or walk at least a block: a nudge does not.

## Installing

1. Install **Fabric Loader 0.20.1 or newer** for Minecraft **1.21.1** (in Prism Launcher: a 1.21.1 instance with Fabric).
2. Put **Fabric API** (0.116 or newer for 1.21.1) and `FogLurker-2.12.0-Fabric-1.21.1.jar` in `mods/`, on the server
   and every client.
3. Optional, for voices: **Simple Voice Chat** (Fabric, 1.21.1) on the server and every client.

GeckoLib (which draws the creature) is inside the jar: you do not need to download it.

The config files are the same as on Forge: `config/foglurker-common.toml` and `config/foglurker-client.toml`.

## What is different from the Forge 1.20.1 version

- **Recharging the Protector:** Minecraft 1.21 trims the crafting grid to the filled slots, so the sword no longer
  has to sit in the middle: the sword and The Fog of the Day or of the Night anywhere in the grid recharge it.
- **The fog** goes into Minecraft's own fog setup as the very last step (after other mods have had their say), so Sodium
  and Distant Horizons keep it. When a mod switches Minecraft's fog off
  (Sodium Extra's fog switch and the like), it draws the creature's fog itself over the world from the depth
  buffer, like the Forge version. Under a shader pack the fog veil over the screen shows it, as before.
- **No Discord Rich Presence** in this build.

## Building and testing

Gradle runs on **Java 25** (Fabric Loom needs it); the mod is built for Java 21.

```bash
./gradlew build               # -> build/libs/FogLurker-2.12.0-Fabric-1.21.1.jar
./gradlew runGametest         # all 88 in-game tests on a game-test server (build/gametest/junit.xml)
./gradlew runClient -Pshowcase   # dev check: makes a world, runs the commands, saves screenshots
```
