# Fog Lurker

<img src="docs/images/split_head.png" alt="Half creature, half player" width="256" align="right">

A horror mod for Minecraft. Three versions are maintained, with the same features; a fourth is legacy:

| Minecraft | Loader | Jar | Source |
| --- | --- | --- | --- |
| **1.20.1** | Forge 47.x | `FogLurker-<version>.jar` | this folder (what this README describes) |
| **1.21.1** | Fabric (with Fabric API) | `FogLurker-<version>-Fabric-1.21.1.jar` | [`foglurker-1.21.1-fabric/`](foglurker-1.21.1-fabric/README.md) |
| **1.21.1** | NeoForge 21.1 | `FogLurker-<version>-NeoForge-1.21.1.jar` | [`foglurker-1.21.1-neoforge/`](foglurker-1.21.1-neoforge/README.md) |
| **1.21.11** (legacy) | Fabric (with Fabric API) | `FogLurker-2.11.0-Fabric-1.21.11.jar`, its last release | [`foglurker-1.21.11-fabric/`](foglurker-1.21.11-fabric/README.md) |

**Fabric 1.21.11 is legacy from Monday 14 Dec 2026, 07:00 (Budapest time).** It gets no more changes or ports and
stays at its last release, 2.11.0 (`FogLurker-2.11.0-Fabric-1.21.11.jar`, which has 2.11.0's bug fixes but not its
new features). New work goes to Forge 1.20.1, Fabric 1.21.1 and NeoForge 1.21.1 only.

Every command and config option works the same on the maintained versions; the Fabric and NeoForge READMEs list the few
differences and how to install them. (The folders `foglurker-1.21.11-crawler`, `-forms` and `-forms-fabric` are old experiments, not
releases.)

Something in the fog has been watching you play. It learns how you move and how you type. It learns what your friends sound like and what your dog is called. Then it uses all of that to lure you into the woods.

![Every disguise, lined up](docs/images/disguises.jpg)
*Left to right: the Fog Lurker itself (its real shape), a wolf, a zombie, a chicken, a pig, a sheep, a cow, **your dog** (collar and name copied) and **your friend** (skin, armour and held item copied).*

## New in 2.12.0: the Christmas update

- **A setup menu for every new world.** The first time you enter a new singleplayer world, **Fog Lurker: set up this
  world** opens, with the game paused. Six pages cover the creature (difficulty, whether it comes on its own, its spawn
  chance and timer...), the rules, the scares, its mind, Christmas, and chat and voice (paste a Gemini key, switch chat
  learning and voice snippets). Nothing of the mod runs in that world until you answer it: **Done** applies your
  choices, **SKIP CONFIG** keeps the config file's values (you then set things with commands or in the config).
- **A warning before a new world** (and the first time you join a server running the mod), with an **Accessibility
  settings...** button: reduced glitch, flashing effects, jumpscare volume, screen shake, sudden loud sounds,
  hallucinations, all its sounds and its face.
- **The Crucifix:** a rare relic from old churches, or crafted (an iron ingot above and below, a copper ingot either
  side, a copper or iron block in the middle). Held when its blow would end you, it answers once. What happens next is
  not always mercy.
- **Enraged:** what tears free of the light hunts faster, and one blow ends everything. **Chase music** plays only for
  the one being hunted. **Churches**, abandoned and corrupted, out in the world.
- **Winter omens:** bells where no bell should be, a salvation that is not one, winter fog, footprints in the snow,
  figures that are not there when you come close.
- **Signs:** presents nobody left, a book that knows what comes, a decorated tree far off, deaths that did not happen,
  belongings that are not quite where you left them.
- **Naughty or nice** (`/foglurker points`, `/foglurker santa`), and what happens when Santa is furious.
- **Atmosphere:** candles that die at the wrong moment, a reflection that is not yours, something at midnight, and what
  the sky leaves behind.
- **Its mind:** it slips up now and then when it wears a friend's face; quiet spells when nothing comes, and nights you
  cannot count on (`/foglurker quietspell start|stop`, op); it learns how you get away; you may see and hear things that
  are not there, and players who are not on the server; places where something has happened.
- **It leaps** up to 15 blocks up and 15 across, and up the side of your tower, even the part left above a gap you
  broke out under you.
- **Secret advancements**, new animations, new sounds, and a foggy title screen (the button in its top-left corner, or
  `seasonalMenu` in `config/foglurker-client.toml`).
- Most of these have their own switches in `config/foglurker-common.toml` and `config/foglurker-client.toml`, and
  many are in the setup menu.
- **A third build: NeoForge 1.21.1** ([`foglurker-1.21.1-neoforge/`](foglurker-1.21.1-neoforge/README.md)).

## What it does

- **It wears your friend's face.** Two of you are playing and one goes off to chop wood. The creature takes the absent player's skin, armour and held item, plus their name tag and team colour. It walks up to the other player from the direction the real friend went, so it looks like them coming back.
- **It talks like them.** It writes in chat as `<YourFriend> ...`, copying how that person types: lowercase or not, punctuation, slang, their shorthand ("idk", "rn", "u" for "you"), their own laugh ("lmao", "xd"), stretched words ("nooo"), and sometimes word-for-word things they really said. It learns how each player greets people ("yooo", "wassup") and how they answered things other players said, so a copy greets you their way and, asked something like what they were asked before, answers the way they did. With a Gemini API key it holds a real conversation: ask "where are you?" and it answers in their style.
- **It sounds like them.** With [Simple Voice Chat](https://modrinth.com/plugin/simple-voice-chat) installed, it plays short snippets of the friend's real voice from where it stands. It also splices snippets into sentences they never said. This only happens for players who opted in (see [Voice snippets](#voice-snippets-opt-in)).
- **It kills time like them.** While it waits for you it holds the tool they use most and "mines" a block, cracks and all. Then it stops halfway, goes completely still, and stares. Before you can even see it, you may hear their voice calling from the trees.
- **It behaves like them.** It copies their crouch-spam greeting, sprint habits, idle swings, how far they stand from friends and how much they look around. All of this is learned by quietly watching each player.
- **It lures you into the woods.** It finds the thickest tree cover nearby (away from the real friend), walks you there and waits when you fall behind. If you stop following, it gets impatient in chat.
- **It hides among animals and villagers.** It copies whatever is most common around you: a cow, sheep, pig, chicken, horse, donkey, llama, goat, rabbit, fox, cat or mooshroom in a real herd, or a villager in a village (any job, dressed for the biome), a baby villager, or a wandering trader. Wolves in forests, horses on plains, goats in the mountains. It acts like the real thing: it wanders a few blocks, stands about, looks around, a sheep puts its head down to eat grass, and it only glances at you as often as the real ones do (it learns all of that by watching them). When it means to get close, its wandering just happens to drift your way while you are not looking.
- **In the dark it is a monster.** A zombie, skeleton (with its bow), creeper (silent, like a real one), spider, enderman, witch or pillager (with its crossbow), and a husk in the desert or a stray where it snows. It moves like one: zombies walk straight at you, skeletons, strays, pillagers and witches keep their distance and circle, spiders are quick, a creeper walks up without a sound and hisses before it shows what it really is, and an enderman wanders, ignoring you, until you look at it.
- **It marches with a patrol.** While you wander far from home and from any village, it can come as a pillager patrol of 3 to 5. Only one of them is real. The others are puppets: they walk and shoot like any patrol, but killing one gives nothing (no loot, no experience, no Bad Omen), and when it sheds its skin (or leaves) they all fall apart into fog. Try it with `/foglurker force patrol [player]`.
- **It can be your dog.** It copies your tamed wolf's collar colour and name tag. It runs up to you, whines, then runs toward the trees and looks back, the way a dog that "found something" would.
- **It watches.** Sometimes it is just itself, in its real shape, crouched at the edge of your vision and staring. Look at it too long and it is gone.
- **The fog rolls in** while it hunts you. When it reveals itself the screen shakes and you hear a heartbeat.

![Fog while it hunts](docs/images/fog.jpg)

It can be killed, but it takes a lot (see Killing it below), and then it is gone for 30 minutes.

## What it really looks like

When the Fog Lurker stops pretending, its stolen shape flickers and peels away into **its real shape**. It is pale and albino with gray accents. It moves on all fours, with arms long enough to reach more than a block past its shoulders and grasshopper legs whose knees sit up by its ribs. Its long jaw hangs open, showing a blood-red mouth full of teeth with blood on them, and its eyes are pure white and glow in the dark.

| Front | Side |
|---|---|
| ![The Fog Lurker, front](docs/images/crawler_front.jpg) | ![The Fog Lurker, side](docs/images/crawler_side.jpg) |

That was the old pale crawler. Now its real shape is **a bigger one**, and that is what watches you, meets you and comes to attack you: even longer and thinner, its jaw longer, its pale skin covered in cuts as if something attacked it, its hands bloody and its legs and feet red to the shins as if it walked through blood. And it does things the old crawler never did:

- **It stands up** on its hind legs and stretches until it is **taller than the trees** (about 9 and a half blocks), and just stands there, watching you.
- **It hangs under the trees**: upside down from the underside of the leaves or a branch near you, perfectly still, its neck hanging down. It only climbs up there while you are not looking that way. Walk underneath it and it drops on you (`/foglurker spawn tree-hang [player]`; with no trees near them it says "no suitable trees found").
- **It stands upright at its normal size** (about five blocks tall with the new body; three with the built-in one), out in the open, perfectly still, staring at you. **Look straight at it** (through your own eyes: looking at it from third person, in F5, does not count) **or let 30 seconds go by**, and it drops onto all fours and comes for you with a scream. The kind that was never going to attack is simply gone instead. It is one of the commonest ways it comes now (`/foglurker force upright [player]`, `/foglurker force upright-passive [player]`).

The old crawler only turns up in two rare Deathwish scenes: **beaten up**, all bruises, cuts and dried blood, as the stray, and as the one the big one kicks away when the ground rumbles (see below).

**The big one has a new body and new movement (2.5.0).** It is a GeckoLib model built in Blender: a longer body that bends in three places, shoulders set wide apart (its arms no longer hide its face), arms so long that standing up its hands hang to its ankles, four jointed and clawed fingers on each hand, three clawed toes on each foot, ribs, spine, shoulder blades, a brow, cheekbones, an upper jaw that gapes as well as the lower one, two even rows of teeth, a long tail of seven segments ending in a bony barb that drags along the ground behind it (and streams out behind it when it sprints), and a detailed texture (four texels to every model pixel) with eyes that glow through the dark and the fog.

It moves with **GeckoLib animations**: idle, a slow stalk (one paw held in the air before it is placed), a crawl, a bounding sprint, a crouch, an alert head-lift when it notices you, the bite, a flinch when hurt, a death, and its standing, upright-walking, kicking, hanging and lying poses. They blend smoothly into each other, the walks are played by how far it really moves (its feet are planted, they do not slide), it speeds up and slows down, its head follows you on its own, it leans into turns, and it moves wrongly: a head that snaps sideways, a jaw that shifts, fingers that clench and tremble, a dead stillness where even its breathing stops, and then a sudden start. Every player sees the same movements: they come from its synced position, the world's time and its id.

**You hear it move (2.5.0).** Its claws click and thud on every footfall of its walk (barely a sound when it stalks you, a heavy gallop when it sprints, booming steps when it walks at full height), its tail scrapes along behind it, it breathes slowly while it holds still (and goes silent in its dead-still moments), its jaw clacks and its bones crack with its twitches and when its head turns right over, it hisses the moment it notices you, its joints creak as it rises, it hits the ground dead with a thud, and the branch it hangs from creaks. These play on each player's own game in time with the animations, so you hear them even when it is behind you. See [Sounds: use your own](#sounds-use-your-own).

**More ways it moves (2.7.0).** When you are high above it (on a roof, a tower, a hill) its neck rises and its skull tips right back to look up at you, jaw hanging open, and it eases back down when you come down. Walking, its tail drags and scrapes along the ground behind it; crouched and waiting to pounce, the tail sweeps slowly from side to side; the moment it notices you, or is hit, the tail lashes once. Alone and calm, now and then it tilts its head to one side and holds it there, or lowers its snout and sniffs along the ground. When it screams it rears up with its arms and fingers spread and both jaws gaping. It gets up off all fours hips first, the spine unfolding and the head coming up last. Under anything low (a roof two blocks up) it flattens its belly to the ground, splays its elbows and pulls itself along. And when it digs itself into the ground it does it with its claws, raking the dirt back with its hind feet kicking, then plunging its hands and face in as it sinks.

**It leaps (2.7.0).** In its true form it can leap about fifteen blocks up: when it is hunting you and you are on a ledge, a pillar or a roof within about fifteen blocks and it can see you, it crouches low for a moment (your only warning), then springs straight up past the edge and comes down just short of you. Up a pillar you towered (or the part of it you left above a gap you broke out under you) it steps out beside it, springs straight up its side as high as it can toward you, grabs on and climbs the rest. Now and then it crosses open ground the same way, in one high pounce, from any distance its bite does not reach. It leaps up to fifteen blocks across, and no further than it takes to reach you. It needs room for the whole arc (it will not leap with a roof over it), leaps at most every 8 seconds, and takes no damage from its own landing. It never breaks blocks to do it.

**Its leap, its climb and its high swipe are animated (2.8.0).** It coils down low over its claws before it leaps, flies with its limbs streaming behind it, folds them in at the top of the arc and reaches for the landing with its long arms, then takes the impact on its buckling elbows with a shudder down to its tail. It climbs walls and pillars upright, hand over hand, its knees splayed and its tail hanging below it, looking up at you. And the swipe that knocks you off your tower is one long arm thrown up over its head and across.

**It peeks round trees (2.8.0).** Watching you in its true form, with a tree trunk between you, it hides right behind the trunk and leans out round it to look at you, and when you look that way it ducks back behind it.

**It stares into your eyes (2.9.0).** Sometimes its true form comes out into the open instead of hiding, crouches and stares into your eyes for about 30 seconds. Its head follows yours the whole time, up and down as well as side to side; it tips slowly from one side to the other, and two or three times its head turns right round on its neck, the bones clicking, still staring. Then it attacks, or it is gone (walk right up to it and it decides there and then).

**It leaps like a cat (2.9.0).** Before a leap up onto something it creeps back a step, eyes on the spot, crouches with its hindquarters shimmying from side to side, then springs off its back legs, flies stretched out long, tucks its back legs under, and lands front paws first. Before pouncing at you across the ground it gives the same shimmy first.

**It feeds (2.9.0).** Sometimes, instead of hiding, its true form kills an animal near you (never a named, tamed or leashed one) and crouches over it, tearing at it, bones cracking. Get close, or watch it too long, and it stops, lifts its head from the kill and stares at you. Then it attacks, or it is gone.

**More of it moves (2.9.0).** It swims long and low, its body and tail undulating like an eel's, raking through the water with its long arms; it comes down walls head first, like a lizard down a tree; and standing at its full height it lifts its head and stares down into your eyes instead of letting it hang.

**The small crawler moves more too (2.9.0).** The pale crawler now sniffs along the ground and tips its head over when it is calm, flinches when you hit it, rears its head back to scream, coils, stretches out and lands like the big one when it leaps, paddles with its long arms in water, claws at the air when it falls, and curls up as it dies. (Fixed: one you had never kicked could look as if it was tumbling over and over.)

**Gentler settings, a diagnostics file and more varied hauntings (2.11.0).** Four new client settings under `[accessibility]` in `config/foglurker-client.toml`: `cameraShake`, `flashes` (the red pulse), `jumpscareFaces` (its face in a jumpscare, in a window and under the bed) and `scareVolume` (0–100%, only the mod's own sounds). `/foglurker diagnostics` (op) shows a report of versions, mods, settings and a few counters, with nothing about any player (no names, UUIDs, chat, recordings, keys or coordinates); `[EXPORT]` saves it to `foglurker_diagnostics/` in the game folder, and it is never uploaded. Hauntings now remember the last few kinds used on each player and pick those less often. Plus a round of fixes (a creature left behind when its chunk unloads, `/time set` stopping night visits, the Protector of the Fog with Mending, no player names sent to Gemini, voice-copy safety) and a 35% smaller animation file with the same motion.

**Two ships (2.10.0).** A small ship lies still at anchor out at sea, the water right up to its bow signs, its screens reading "ALL SYSTEMS: DAMAGED. ABORT!" (the ship is HIFI44_2's build); and on beaches lies its wreck, broken in two and run aground. See Structures below (`/foglurker locate ship` and `ship-wreck`).

**Faster structure placement and start-up (2.9.2).** The mod's structures check for flat, dry ground much faster (the steep corners and the shore are looked at first, and no spot of ground is read twice); they still land in exactly the same places. The big one's animation file moved out of GeckoLib's folders, so GeckoLib no longer reads all of it for nothing at every start, and the mod reads it in the background while the game loads instead of the first time the creature is drawn (no more stutter at first sight).

**Fixes and clean-up (2.9.1).** The pillager patrol now acts like a patrol: the creature walks up with its puppet pillagers instead of wandering off like a farm animal. The tower knock-off and the maul after it land only on the player they were meant for, and a soul-fire ward lit meanwhile now stops the swipe and the bites. A creature frozen with `{NoAI:1b}` now leaves instead of holding its hunt forever, and a spectator looking into a lookout-tower chest no longer rolls its loot. Your voice copy no longer sends a paid request with no voice in it, a damaged API key can no longer end up in the log, and a damaged voice timestamp no longer stops the 30-day clean-up. Unused code was removed and the render and per-tick code does less work.

**It mauls, flees, falls and crawls along ceilings, animated (2.8.0).** Pinning you down it tears at you over and over with its head and both arms; it scuttles away low and fast when it flees; it turns on the spot by stepping its feet round instead of sliding; it flails when it falls from high up; it crawls along a ceiling upside down, tail hanging; and when it lets go of a branch it drops, twists and lands on all fours.

GeckoLib comes packed inside the mod's jar, so there is nothing extra to install; if you already have GeckoLib, the game uses the newer of the two. **If GeckoLib is missing or cannot be used** (or a resource pack removes its files), the creature is drawn with the built-in models from before, moving as before, and the log says so once. The old crawler's GeckoLib body is its old shape.

## The guide book

Every player gets a book called **"The Fog Lurker" by HIFI44_2** once, the first time they play in a world with the mod (players who already played before this version get it the next time they join). Ten pages: what it is, when it comes, the signs that it is near, the commands and the modes. The page on how to survive it has been scribbled out: only a few words can still be read. Lost it? `/foglurker guide give` gives you another (`/foglurker guide give <player>` gives one to someone else: cheats / op).

## Hauntings

Between appearances (after the grace period) one player gets a small scare every minute and a half to four minutes. They get a little rarer as each in-game day goes on (15% further apart for each one after the third; with the default timings a day usually ends at about 1.5 times the gap, rarely more than 1.6), then start over the next day, so they stay unsettling instead of routine. None of these can hurt you.

- **Sounds only you can hear.** Footsteps coming up behind you. A branch snapping behind you, then one more step. Footsteps crossing your roof. A chest in your base opening and closing. A door creaking slowly open somewhere behind you, and shut (none of yours moved). Something mining in the wall beside you underground, or something many-legged crawling across the rock above you.
- **The edge of your vision.** It crouches at the edge of your screen. The moment you turn to look straight at it, it is gone without a sound. (It only ever exists on your own screen.)
- **A torch goes out.** An ordinary torch you are not looking at is put out and drops as an item. Never a soul torch.
- **A friend who is not online.** "Alex joined the game", a line of chat in Alex's typing style, and later "Alex left the game". Alex was never there. (Check the player list.) Off when the server sets `impersonateInChat = false`.
- **Haunted Books.** A book called "Haunted Book" (in dark red) turns up in a chest or barrel you have opened yourself, in the output slot of a furnace you used, open on an empty lectern, or on the floor right behind you (with a page turning). Inside: your name over and over, things you said in chat, how many times you have died, how many steps you have taken ("some of them were mine"), what you were holding, a tally of the nights it watched you, a name that will not stay still, and lines like "do not look under the bed" or "every chest you open, i opened first". Only a book in a chest by your own bed, that nobody else has opened, says where you sleep (a book on the floor, or in a shared chest, could be read by anyone). Signed with your own name, or by "the fog". With a Gemini key its last page is written in your own typing style. At most one every 4 minutes.
- **Whispers in your ear.** A voice right at your ear (only you hear it): *"can you see me"*, *"dont be scared"*, and when you are near your home, *"interesting house"*. Three times as often at night.
- **"Saving world..."** Very rarely, at night, out in the open: your screen goes black with "Saving world...", as if the game were saving. A few seconds later it comes back, and it is standing upright a little way in front of you, off to one side. It never attacks: look straight at it and it is gone. (At most once every two in-game days; needs the mod in your game; off with `jumpscares = false`.)
- **A face in the window.** At night, while you are inside at your home: for the next minute, the first of your windows you look straight at has its face pressed to the glass from outside, for a split second. Only on your screen.
- **It takes things.** One thing quietly goes missing from a chest or barrel at your home (one you opened yourself, that nobody else has): a torch if there are any, otherwise one of something common. Never anything named, enchanted, one-of-a-kind or valuable (no diamonds, emeralds, netherite or gold), never while anyone is near the chest, and at most once every half day. Later, at night, out in the open far from home, it turns up again 10 to 22 blocks away, usually ahead of you: a torch or lantern stands lit on the ground, anything else lies there waiting (it never despawns). It holds at most three of your things at once. Off with `sabotage = false`.
- **Its journal.** Once it has a few things to write about, a book called "Where You Have Been" by UNKNOWN is left in a chest at your home that only you open (or on the floor behind you). It writes itself: every few minutes you are on the move it adds a dated page about where you went ("you went down into the dark under 120, -340. i followed you down."), the biome, roughly where (to the nearest ten blocks), and when you slept, died, and what it took and where it left it. The pages fill in while the book is in your inventory or ender chest (it keeps your newest 60). Lose it, and after three in-game days without it a new one turns up. Off with `sabotage = false`.
- **Knocking.** Someone knocks on a door or a window near you: three knocks, two and two, slow ones, or five that wait for an answer. Sometimes again a few seconds later. Nobody is there.
- **Jumpscares, for no reason at all** (config `jumpscares`):
  - **The fog pulls in.** Out of nowhere the fog rushes in around you within a second, something whispers right beside you in it, your heartbeat picks up, and a few seconds later it lifts again as if nothing happened.
  - **A scream right behind you**, and your view jolts (a short shake, and the screen goes dark red for a moment: never a bright flash).
  - **Its roar, far off**, from somewhere you are not looking.
  - **A whisper at your ear.**
  - **Your heartbeat**, faster and faster... then it stops.
  - **Something running past behind you**, fast, and gone.
  - **Its face.** It lunges at your screen for a split second with a shriek: dark red and shaking, over a darkened screen (never a bright flash; off with the client option `screenEffects`).
  - **A shriek right beside you**, out of nowhere.
  - **Someone screaming**, far off in the trees... then it stops.
  - **Something sniffing** at the back of your neck.
  - **A low giggle** behind you.
  - **Something slamming into the wall** behind you, three times.
  - **Glass breaking** somewhere behind you, and a moment later a whisper at your ear.
  - **A low hum rising** in your ears... then a scream right behind you.

![At the edge of your vision](docs/images/apparition_edge.jpg)

## Under the bed

Only while you sleep (about one sleep in three, after the grace period): a moment after you lie down, a copy of you, wearing your own skin, rises from under the foot of your bed. Only its head shows above the mattress, looking at you. One second later it is gone. It is only on your screen. (Never while it is hunting you, or while you are AFK.)

## Structures

Seven places in the world belong to it, and since 2.10.0 two ships lie off its coasts (below). The seven's chests hold the mod's own items. **None of the seven is ever built on water:** before one is built, the ground under every part of it (and 3 blocks round) is checked, and if any of it is sea, river or lake, it is built somewhere else instead. **They also stand level on the ground:** each is set at the middle height of the ground under all of it (not just the spot under its middle), a little way off if the ground there is too steep (for the small fog well and destroyed tower, the ground just round them counts too, as the land is only reshaped a few blocks), and the land round it is shaped to meet its floor, so nothing floats over a slope or sinks into a hill. A cave or ravine can still open up right beside one: those are cut into the land after it is built.

| Structure | Where | What is there |
| --- | --- | --- |
| **Lookout tower** (uncommon) | forests, taigas, windswept hills | A tall ranger tower: four splayed legs grown over with vines, cross-braced, a ladder up the middle past a halfway landing, lanterns hung under the deck, and a cabin on top under a steep roof with an aerial: broken windows, shutters, a bed, a "radio" and a chest with food, an old iron sword and chainmail, a Foggy Stick and an Ingot of the Fog (always in the middle slot). From up there you see it standing out at the edge of the fog. |
| **Abandoned campfire** (common) | forests, taigas | A trampled clearing with a cold campfire in a ring of stones, log benches, a tent still standing (a bed and a barrel inside), another fallen in over someone's bones, a drying rack, a woodpile, a lamp post someone keeps lit, and a ward ring never finished. Food, coal, iron, sometimes a Fog of the Day or Night, and in about one barrel in eight (12%) the Ascension From The Fog template. |
| **Abandoned castle** (rare) | dark forests, plains, taigas | A ruined keep with a deepslate crypt under it, its roof fallen in to the beams, broken turrets, a gatehouse with a broken portcullis, two curtain walls and corner towers with jagged broken tops, crumbling, mossy and full of cobwebs. Ingots of the Fog, its teeth, a worn Protector of the Fog, enchanted books, iron and diamond gear. |
| **Fortified castle** (very rare) | plains, meadows, forests | The same castle kept up and warded: a stepped roof over the hall, roofed corner turrets, towers with pointed roofs and spires, wide arched doors, soul lanterns along the walls, banners, a lord's seat and long tables, armour stands, villagers and an iron golem living in it. A full Protector of the Fog, diamond and iron gear, golden apples, emeralds. |
| **Hunters' bunker** (uncommon) | hills, mountains, taigas | A dugout deep under the grass: a stone-lined, railed trench of twelve steps down to an arched door, a lantern post and a skull on a stake at the top, a hearth whose chimney pokes out of the ground, and inside a bunk, books, a workbench - and a hole clawed through one wall. Its teeth, a Protector of the Fog nearly spent, and a note on how to recharge it. |
| **Fog-choked well** (rare) | plains, taigas, savannas, and now and then in their villages | A roofed well with a winch and its rope hanging into the dark, lantern posts and a bench, whose shaft is choked with cobwebs and grey powder, and a hidden chamber at the bottom with someone's bones. Fog of the Night, a Foggy Stick, bones. |
| **Destroyed lookout tower** (uncommon) | forests, taigas, windswept hills | What it left of a lookout tower: the stumps of its legs still standing, the tallest 7 blocks high, and the rest of it a heap of dark oak logs, planks and beams thrown across the grass. Three chests lie in the wreck; two are empty. The third holds, always in the middle three slots and in this order, a spyglass, a note someone managed to hide from it ("Its weakness..." by UNKNOWN), and the Ascension From The Fog smithing template. |
| **Moored ship** (rare, new in 2.10.0) | oceans, on open water only | A small ship lying still at anchor, sitting in the sea right up to its bow signs (built by HIFI44_2): an oak hull, a round glass bridge with the radar, sonar and captain's seats, its screens reading "ALL SYSTEMS: DAMAGED. ABORT!", "FUEL EMPTY!" and both engines "DAMAGED, UNUSABLE", a black box and its backup, cabins full of bunks, dining rooms, and an engine room marked "STAFF ONLY" and "DO NOT ENTER". It is only ever built where the sea is open all round it and deep enough for its keel. One redstone in the engine room's hopper, one in its chest. |
| **Shipwreck** (rare, new in 2.10.0) | beaches | The same ship run aground: broken in two behind the bridge, its bow half sunk into the sand, its side torn open, the cabin roof caved in onto the bunks, the bridge glass shattered, its lights out and sand drifted through its lower decks. The signs still say all systems are damaged. The redstone is still there: one in the hopper, one in the chest. |

What they change:
- The lookout tower, the abandoned castle and the hunters' bunker are its **hotspots**: at night it is half again as likely to come when someone is in one, picks them first, and stalks more. Sleep in a bed in one and the chance of sleep paralysis is **25%** instead of 5%.
- Up a lookout tower it shows itself out at the edge of the fog, 60 to 80 blocks away.
- **Rarely (5% each time you go into a lookout tower), the big one is outside.** It stands up, nearly half as tall as the tower, and stares in at you until you have looked back at it for a couple of seconds. Then it turns and **stomps off into the fog**, the ground jolting under every step. It never attacks (`/foglurker force tower [player]`).
- At night, while it is about, the villagers by a fog well, and those at a fortified castle's gate, run inside.
- `/foglurker debugeverything` (the dev tool, see below) lists them, checks their loot and tells you where you are and the nearest of each.

The templates are generated by `tools/structgen` (Python, `nbtlib`), so they can be rebuilt or replaced with hand-built ones.

## It knows where you are

- **Out in the open** it uses the woods, as before.
- **In a cave or mine** it waits in the darkest spots it can find, away from your torchlight, and a watcher stands at the end of the tunnel rather than far away.
- **At home** it learns where you live (your bed, or wherever you open chests the most). When you are indoors, a watcher appears right outside, 5 to 16 blocks away, where you can see it through a window or an open door.
- **It hides in tall grass and bushes.** When it watches you as itself it slinks to the thickest tall grass, ferns or leafy bush nearby and lies down in it like a dog, legs tucked under, with only its eyes showing. Its hitbox lies down too.
- **Spotted in its real shape, it does not run.** It drops low, claws at the ground in a spray of dirt and digs itself away into it until it is gone. The ground is left as it was: it never breaks a block doing it.

| Lying in the grass | Lying down (grass cleared) | Digging away |
|---|---|---|
| ![Hiding in tall grass](docs/images/lying.jpg) | ![Lying like a dog](docs/images/lying_open.jpg) | ![Digging away](docs/images/flop.jpg) |

## Killing it

It can be killed. Its health depends on the mode:

| Mode | Health |
|---|---|
| Very Easy | 50 hearts |
| Easy | 75 hearts |
| Medium | 100 hearts |
| Hard | 125 hearts |
| Deathwish | 175 hearts |

It has 4 armour points (2 armour icons), and it does not take fall, suffocation, drowning, fire, lava, cactus or freezing damage. Swords, arrows, tridents, explosions and Harming potions hurt it normally (it is not undead, so Healing heals it). A raised shield stops one bite, then its teeth wrench the shield aside for 5 seconds, like an axe (the Deathwish bite goes straight through shields). When it dies it falls in its real shape, and **for 30 minutes nothing happens** (world time: on a server it keeps counting while nobody is online, like the fear, peace and bell timers below): nothing appears on its own and nothing haunts anyone on the server (`/foglurker spawntimer` shows how long; admin spawn commands still work). Any other creature that was out leaves too. `/kill` still just makes it vanish (no drops, no rest).

### What it drops (only when a player lands the killing blow)

| Mode | The Fog of the Day / Night | Teeth of the Lurker | Foggy Stick | Ingot of the Fog | Ascension template |
|---|---|---|---|---|---|
| Very Easy | 25% | 15% | 4% | 1% | 0.5% |
| Easy | 40% | 25% | 7% | 2% | 1% |
| Medium | 60% | 40% | 10% | 3% | 1.5% |
| Hard | 75% | 60% | 14% | 4% | 2% |
| Deathwish | 75% | 75% | 18% | 6% (1.5x Hard) | 3% |

No drop is ever more than 75% likely.

It drops **The Fog of the Day** if it died in daylight and **The Fog of the Night** if it died at night (1-2 of them, 2-3 on Deathwish).

### The Protector of the Fog

Crafted in a crafting table:

| | | |
|---|---|---|
| Teeth of the Lurker | Ingot of the Fog | Teeth of the Lurker |
| Teeth of the Lurker | Ingot of the Fog | Teeth of the Lurker |
| Teeth of the Lurker | Foggy Stick | Teeth of the Lurker |

A spiky black, grey and white blade wrapped in a slowly drifting mist. **It cannot be enchanted** (not at a table, not with books).

- Against anything else it is just a wooden sword.
- Against the Fog Lurker a fully charged hit does **10 damage**, a critical hit **15**, straight through its armour (even a copy of your own enchanted armour it is wearing while it pretends to be you). Strength and Weakness change it like any weapon (Strength I: 17.5; Weakness I: the hit does nothing).
- **Right-click: a scare burst** (once every 2 seconds; it uses a charge and makes it fear you even if nothing is in reach). A blue sonic boom like the Warden's. It reaches every creature that is hunting you or is within 96 blocks, **wherever you aim**. 3 times in 4 it shrieks and flees. Otherwise it holds on but is weakened for 15 seconds: slower, its bites do 40% less and the gaps between them are 50% longer, and it glows so you can see it.
- After a scare burst it **fears you for 20 minutes**: it is half as likely to attack you, and if you are with a friend (within 16 blocks) it almost never attacks (a tenth as likely). Friends standing with you when you use it are feared too.
- It holds **10 scare bursts** (the durability bar). Hitting things never wears it out, and it cannot be repaired with planks or merged with another Protector on an anvil (renaming is fine).
- **Recharging:** put the sword in the **middle** of a crafting table and The Fog of the Day or The Fog of the Night in the slots around it. **Each fog item gives back one burst**, so you can put them in one at a time; day and night both work. One item per slot is used per craft (a stack in one slot gives one burst and the rest stays in the grid). If you put in more fog than it is missing, nothing is crafted until you take the extra out, and Mending (only possible with commands) does not refill it.

### Armour of the Fog

Made at a **smithing table**: the **Ascension From The Fog** smithing template, a piece of **netherite** (or **diamond**) armour, and an **Ingot of the Fog** give the Helmet, Chestplate, Leggings or Boots of the Fog. Enchantments on the piece carry over.

- **The template** is found in fortified castle chests (rarely), always in the destroyed lookout tower's chest, and in about one in eight (12%) barrels at the common abandoned campfires. Killing the Fog Lurker can also drop one, rarely (0.5% on Very Easy up to 3% on Deathwish, see the drops table). Copy it in a crafting table: Foggy Stick, Ingot of the Fog, Foggy Stick / Teeth, the template, Teeth / The Fog of the Day, The Fog of the Night, The Fog of the Day gives **two**.
- **Protection:** the same armour points as netherite, toughness 3, a little knockback resistance, and it does not burn. Each piece made from netherite takes away 4% of the damage per armour point (a full set: **80%**), one made from diamond 3.5% (a full set: **70%**). Protection IV adds 1.25% per piece. Holding the Protector of the Fog costs 10% of it. Damage that goes through armour (starving, the void, `/kill`) still goes through.
- **It cannot be enchanted** (not at a table, not with books on an anvil). Repair it on an anvil with **Ingots of the Fog**: each one mends a quarter, so four mend it fully.
- A faint mist drifts around you while you wear it (more with more pieces).
- The pieces made from diamond are the **Diamond** Helmet (Chestplate, Leggings, Boots) of the Fog, and have a **light-blue outline**, on their icons and as worn.
- **A full set:** its bites never slow you or **maul** your leg, **sleep paralysis never happens to you**, and the fog clears a little for you (you see about half again as far). Putting on a full set for the first time earns the advancement **The Ascension From The Fog**.

## Advancements

The Fog Lurker has its own advancement tab:

| Advancement | How |
|---|---|
| **The Fog Lurker** | Join a world with the mod |
| **Did You See That?** | See the Fog Lurker as it really is (its pale shape, not a disguise) |
| **Still Breathing** | Get away from it while it hunts you (water, soul fire, a bell, a scare burst...) |
| **The Fog Lifts** (challenge) | Kill it |
| **Teeth in the Leg** | Be Mauled by its bite |
| **For Whom the Bell Tolls** | Drive it away by ringing a bell |
| **Hmm Did I Do That?** | Wake up from sleep paralysis |
| **€AN Y0UU $EE M33?** (hidden challenge) | See the red words in your sleep |
| **Pressed Fog** | Get an Ingot of the Fog |
| **Forged in Fog** | Craft the Protector of the Fog |
| **Begone!** | Make it flee with a scare burst |
| **The Ascension From The Fog** (challenge) | Wear a full set of Armour of the Fog |
| **Off the Map** | Find any of the places it haunts |
| **Lookout**, **Cold Ashes**, **Fallen Keep**, **Last Light**, **Dug In**, **Something in the Well** | Find a lookout tower, abandoned campfire, abandoned castle, fortified castle, hunters' bunker, fog-choked well |
| **Mapped the Fog** (challenge) | Find all six of those (the destroyed tower is not needed) |

They are written by `tools/advancements.py` (the same tab for every Minecraft version).

## How to survive it

Ordinary armour maths does not apply to its bite. Only good armour helps, by its own table (below). You can kill it (see above), but mostly you survive by knowing its rules.

**Armour against its bite** (a full set; a mixed set gives the average of its four pieces):

| Armour | Bite blocked |
|---|---|
| none, leather, chainmail | 0% |
| copper (from mods / newer versions) | 10% |
| iron (and a turtle helmet) | 25% |
| gold | 30% |
| diamond | 45% |
| diamond, Protection IV | 50% |
| netherite | 65% |
| netherite, Protection IV | 70% |

Protection IV adds 5% only on diamond and netherite; lower Protection levels, and Protection on any other armour, do nothing against it. Resistance potions still help as normal, except against the Deathwish bite, which no potion stops (a Totem of Undying still does).

**Its bite goes into your leg.** Every bite gives **Slowness I for 10 seconds** on every mode. On **Hard and Deathwish** it also gives **Mauled** for 10 seconds: **you cannot jump (no riptide launches either) and you cannot get into a boat**, and if it bites you while you sit in a boat on land it drags you out (a boat that is afloat is left alone: water is still your way out). Run *before* it reaches you; once it has your leg, boats and pillar-jumping are off the table until Mauled wears off (walking into water still works). A horse you are already riding can still jump for you. Milk clears both.

| What | Effect |
|---|---|
| **Water** | It cannot swim. Get in water or a boat and it can only pace the shore; after 20 seconds it gives up. (In its true form it will not sit in a boat either: one put down in its way does not trap it.) |
| **Soul fire** | A soul torch, soul lantern or lit soul campfire protects everyone within 6 blocks. It will not shed its disguise there, will not come inside the circle, and cannot hit you. It circles outside and gives up after 20 seconds. (Soul sand comes from the Nether, so this is something you earn.) |
| **Bells** | Ring a bell (by hand, or by hitting it with an arrow, snowball or other projectile) and anything within 32 blocks flees. **It learns:** for 15 minutes after a bell drives it away from you, bells do nothing against it ("The bell rings out... nothing runs this time."). |
| **Do not look at it** | While it hunts you, looking at it makes it charge 25% faster. Looking away slows it to walking pace (a fast walk on Deathwish), so you can outrun it, if you can stand running blind and listening to it behind you. |
| **Deepslate and obsidian** | It cannot break them. |
| **Totem of Undying** | Still works, even on Deathwish. |

**Every escape makes it angrier.** Each time you get away from an attack (water, soul fire, a bell, or logging out or closing the world mid-attack) it becomes 10% more likely to attack you the next time it appears, up to +30%. The grudge resets the moment it lands a bite on you.

![The screen closes in as it gets near](docs/images/vignette.jpg)

The edges of your screen darken and a heartbeat gets faster and louder the closer it is.

## You cannot hide from it on a tower or in a bunker

- **It climbs.** In its attacking form it climbs any wall it runs into, like a spider but about 65% faster, turned to the wall (and upside down under a ceiling). If you pillar up, it climbs your tower and gets you at the top.
- **Breaking your tower out from under you does not save you (2.7.0).** If you pillar up and break blocks out of the tower below you, it looks at what is left. A gap of up to 3 blocks: it climbs what is left below (or stands on the ground under it), leaps the gap onto the part you are standing on and climbs on up toward you, however high you keep towering. A bigger gap, or a block with nothing under it: it backs off a few blocks, then knocks you off. The big one rises to its full height and swipes you off the top (it reaches about 11 blocks up); otherwise it leaps up at you (about 7 blocks up). The blow does **1 heart on Very Easy, 2 on Easy, 3.5 on Medium, 4.5 on Hard and 6 on Deathwish** (armour does not soften it), and the fall that follows does no damage at all. On **Deathwish** it then pins you where you land and **mauls you for 10 seconds**: you cannot run or jump, and it bites you every 2 seconds for 1 heart (5 hearts in all). Out of its reach, higher still, it waits below as before.
- **It follows you down.** It takes no fall damage, so it drops straight into the hole you dug.
- **It breaks in.** If you wall yourself in or seal the hole above you, it claws through: forward (two blocks high), down or up toward you. You see crack marks while it works, and harder blocks take longer (dirt about 0.5 s, stone about 0.75 s, iron about 1.4 s, never more than 2 s).
- **Except protected blocks.** It never breaks anything in the `foglurker:unbreakable` block tag: all deepslate (bricks, tiles, ores, stairs and so on), obsidian, crying obsidian, bedrock, reinforced deepslate, netherite blocks, ancient debris, respawn anchors, portals and portal frames, spawners, barriers and command blocks. It also skips anything as hard as obsidian or harder, and anything with an inventory or other data (chests, furnaces, beds, shulker boxes...). **A deepslate or obsidian bunker keeps it out.** Server owners can add blocks to the tag with a data pack.
- It respects the `mobGriefing` gamerule and the `breakBlocks` config option, plus claim/protection mods that block mobs from breaking blocks through Forge's `LivingDestroyBlockEvent` (the torch-snuffing haunting asks them with a block-break event from a fake player, which claim mods keep out too).

## Water is its weakness

- **It never appears in, on or next to water.** Every spawn spot, and the "woods" it leads you to, is checked to be dry ground.
- **In human form it swims like a player**, sprint-swimming flat through the water to cross rivers.
- **In its real shape it cannot swim.** It will not path into a body of water (one poured bucket of water is only a puddle: it walks through those, and may dig through the block under one). If it ends up in water it sinks, thrashes toward the shore, takes damage, and after three seconds the water drives it away.
- **Jump in water to escape.** If you are swimming, wading out of reach or in a boat, the Fog Lurker can only pace the nearest shore and scream. After 20 seconds it gives up. It also never sheds its human skin while you or it are in water, because it knows.

![A stolen player sprint-swimming](docs/images/swim.jpg)

## Groups

When players are together (within 24 blocks of each other) it picks its victim inside the group: usually the one with the **least health** (about half the time), otherwise usually the one on the **edge of the group**, furthest from the others (about 40%), and now and then anyone.

Once it is attacking, most of the time it switches to whoever is easiest: someone **much closer** to it than its target, or someone **3+ hearts weaker** who is not much further away. It only switches to players it could actually reach (not in water, not inside a soul-fire ward). A few are fixated and never switch.

## AFK

It leaves players who are away from the keyboard alone: it never comes for them, never attacks them, and no hauntings happen to them. If it is already out there when its target goes AFK, it leaves.

- **Automatic:** 5 minutes without doing anything (config `afkMinutes`) and you are AFK.
- **A nudge does not count.** To come back (or to count as active) you have to look around properly, **45 degrees or more** in any direction, or **walk at least a block**. Bumping the mouse or tapping a key does not end AFK. (Typing in chat, hitting, mining, placing or using things also counts.)
- **`/afk`** (or `/AFK`): AFK right now, without waiting. Type it again to come back. It is refused while it is already hunting you, so it cannot be used to escape.
- **Coming back:** anything you do ends it: looking around, walking, swimming, climbing, steering a horse or boat, sneaking, chatting, breaking, placing, using items or attacking. Things that happen *to* you do not count: knockback, water currents, riding a minecart, respawning or being teleported.
- When you go AFK, everyone sees **"*name* went afk"** in chat, and **AFK** stays above your hotbar until you are back. AFK players also show **[AFK]** after their name in the player list (Tab).
- Operators cannot send it after an AFK player with `/foglurker spawn` or `force` either; the command says so.
- Server owners can turn all of this off with `afkProtection = false`.

## The fog

**There is always a light fog in the Overworld**, with a few wisps of mist: you can still see the land through it: on Medium about 55 blocks (or half your view if that is shorter), more on the easier modes and less on Hard and Deathwish. The mist lies low on the ground, in an even layer. It does **not** thicken while the creature stalks you, hides, lures you or watches you, so the fog never gives it away. It closes in only when it shows itself. It works the same at **every render distance from 2 to 32 chunks**:

| What it is doing | How far you can see |
|---|---|
| nothing, or stalking, hiding, luring, watching | the fog that is always there: on Medium about 55 blocks, or half your view |
| the night meeting (Deathwish, at night) | about 10 blocks |
| attacking | about 11 blocks (7 at a 2-chunk render distance) |

So a long render distance cannot push the fog out of sight, and a short one still gets visibly foggier when it attacks. The attack fog closes in over about 2 seconds. How thick the always-there fog is depends on the mode: **Very Easy 15, Easy 25, Medium 45, Hard 55, Deathwish 60** (out of 100). `/foglurker fog <0-100>` sets it for everyone in the world instead (0 turns it off) and `/foglurker fog default` goes back to the mode's own; it is saved with the world. **Real mist, too:** soft wisps of fog drift around you while it hunts you, more and closer the thicker the fog, lit like the world around them (a pale moonlit grey at night, not black). They fade into the distance like everything else. `fogParticles` in the client config switches them off, and they follow Minecraft's Particles setting.

If a rendering mod switches Minecraft's fog off or pushes it out of sight (Distant Horizons, Embeddium/Sodium Extra's fog option, OptiFine's fog off), Fog Lurker notices and draws the same distance fog itself over the world, so it looks the same at every render distance either way. Only when nothing else can show it (a shader pack) does a soft see-through veil cover the screen (under your hotbar and chat; it hides with F1). `/foglurker debugeverything` (the dev tool) says which way your game shows it.

## Sleep paralysis

A rare encounter in **every mode**: each time you lie down to sleep there is a **5% chance** of sleep paralysis. A moment after you lie down you are thrown out of bed, take **half a heart** of damage, and the Fog Lurker says in chat:

> FogLurker: Hmm Did I Do That?

It does **not** appear afterwards, and you can go straight back to bed and sleep normally. But from then on, **whenever you go to bed, a faint picture of it shows** while you fall asleep. Try it with `/foglurker force sleep-paralysis [player]`.

The same faint picture also shows **every time you sleep** once **3 days have passed** for you (played, or slept through) or once you have **seen the creature itself**: its own pale shape, not one of its disguises, looked at straight on.

And rarely (**1 sleep in 25**), as you fall asleep, big red letters tear and flicker across the dark:

> €AN Y0UU $EE M33?

Try it with `/foglurker force sleep-words [player]`. A full set of Armour of the Fog keeps sleep paralysis away, but not the pictures.

## Night

**It keeps to a schedule at night.** Instead of the usual rolls it comes **once on every other night**: on the 1st, 3rd, 5th... night of the world (counting from the world's first night) it comes once, at a random moment in the night; on the 2nd, 4th, 6th... night it does not come at all. Sleep through a night it was going to come and it comes in the first minute of the morning instead. **At night it comes as itself 45% of the time, as a player 20%** (a friend who is online, otherwise you) **and as a hostile mob 35%** (a zombie, skeleton, creeper, spider, enderman, witch or pillager; a husk in the desert, a stray where it snows). With nobody it can copy, its own shape and the hostile mobs share the player's part. Not during the grace period, and where the daylight cycle is switched off the usual rolls go on. By day the rolls go on as before.

**The fog is thicker at night:** +10% on Very Easy, +15% Easy, +25% Medium, +35% Hard, +50% Deathwish. (Once it attacks, the fog is already close to as thick as it gets, so at night it can only thicken up to that limit.)

**Deathwish only: the night meeting.** On Deathwish, at night, out in the open, about 3 in 10 of its appearances are a meeting: you walk straight into it. It stands a few steps in front of you, stares, and says:

> FogLurker: hello *yourname*
> FogLurker: please dont run
> FogLurker: i will not hurt you

All through the meeting, and the chase after it, **you hear your own heartbeat**: the closer it is, the faster and louder it beats.

It is a coin flip whether it means it. It is less likely to mean it for each time you got away from it before (+10% per escape, up to +30%, like any attack), more likely if it fears you after a scare burst, and on Peaceful it always means it. If it does, it sinks flat into the ground and is gone. If not:

> FogLurker: just kidding
> FogLurker: **RUN!**

**RUN!** also flashes above your hotbar. You get a **5 second head start**, then it comes, and **if it catches you, the bite takes a whole health bar** (good armour leaves you a little; a Totem of Undying saves you). If you get away (outrun it, water, soul fire, a bell, a scare burst from the Protector, or through a portal), it leaves you alone: **nothing comes for you on its own for 15 minutes**. Like the scare-burst fear and the bell cooldown, this is saved with the world, so quitting and coming back does not reset it. Try it with `/foglurker force meet [player]`.

**Deathwish only, rare: the ground rumbles.** About 1 in 5 of the meetings that end in "RUN!" go differently. It never comes. Inside your head start **the ground starts rumbling** (it says so above your hotbar, and your screen shakes); the old one stops, confused, and turns its head to its right. Then **the big one comes striding in** from that side, risen up to its full height (taller than the trees, the ground jolting under every step), draws back its leg and **kicks the old one away**: it goes flying, tumbling head over heels, about eight blocks through the air, and digs itself into the ground where it lands. Then the big one drops onto all fours and **"RUN, FAST!!"** flashes above your hotbar: now the big one is after you. If it catches you, the bite takes a whole health bar, like the meeting's; if you get away, it stops, and you get the same 15 minutes of peace. Try it with `/foglurker force meet-kick [player]`.

**Deathwish only, rare: the stray.** At night, out in the open, now and then (about 1 appearance in 16) it is not hunting at all: **the old crawler limps out of the fog, bruised and beaten up**, like a stray dog. It whines, lies down at your feet, and looks hungry. **Feed it meat** (right click with any meat, even rotten flesh): it eats out of your hand, and hearts float up. (Hit it and it yelps and runs off, and that is the end of it.) Then, fed or not, after a while it whimpers and **runs off in fear**, because **the big one is right behind you**, standing up, perfectly still, only its head turning to stare at you. *"Dont move, Dont even look. Just stay still."* **Keep perfectly still for 10 seconds** (don't move, don't turn round) **and it leaves you alone.** Turn round to face it, or move half a block, and it has noticed you: it stares at you for a few seconds, then sinks down, smaller. Now **if you run** (sprint), get more than 5 blocks away, or hit it, "RUN, FAST!!" and it comes for you (one bite kills); and if you don't, **after 15 seconds it charges anyway**. Try it with `/foglurker force stray [player]`.

## The five modes

| Mode | Attacks on | Damage per hit | Time between hits | Grace period (first start) | Notes |
|---|---|---|---|---|---|
| **Very Easy** | rarely (1 in 10 appearances) | 1 heart | 3 s | 45 minutes | mostly only watches |
| **Easy** | rarely (1 in 5) | 3 hearts | 2.5 s | 30 minutes | |
| **Medium** *(default)* | 1 in 3 | 5 hearts | 2 s | 20 minutes (one Minecraft day) | |
| **Hard** | 1 in 2 | 6 hearts | 1.75 s | 10 minutes | |
| **Deathwish** | 3 in 4 | **a full health bar** (kills you unless your armour blocks some of it) | 1.5 s | 5 minutes | **50% faster** than every other mode; it screams and gives you 1.5 s before its first bite |

- It can never spam attacks: the time between hits is enforced on the creature itself.
- After a set number of hits in one appearance it leaves: 1 on Very Easy, 2 on Easy, 3 on Medium, 4 on Hard, no limit on Deathwish. **Not while you fight back:** as long as you keep hitting it (within 10 seconds of your last hit) it stands its ground and keeps fighting, up to 5 minutes. A hunt that gets no closer to you for a minute and a half ends. So on Hard, an appearance can deal up to 24 hearts, enough to kill you from full health if you stand and take it.
- Without armour "5 hearts" really is 5 hearts; good armour blocks part of it (see the armour table). On Deathwish a bite deals a whole health bar: unarmoured you die, in iron you are left with 2.5 hearts. A Totem of Undying still saves you.
- Every bite gives Slowness I for 10 s. On Hard and Deathwish it also gives Mauled for 10 s: no jumping, no boats.
- Deathwish kills in one bite, so it always announces itself: a deep scream when it starts hunting, then 1.5 seconds before it can bite.
- The grace period counts real play time from the very first time a world starts with the mod. Nothing appears during it, but it is already learning how everyone plays.
- **After the grace period it rolls every 10 minutes** (so you have time to take in what just happened):
  1. 10 minutes after the grace period ends there is a **50/50** chance it appears.
  2. If it did **not** appear, it is **guaranteed** to appear at the next roll 10 minutes later.
  3. If it **did** appear, the next roll is a normal 50/50 again.

  On a multiplayer server it can be after up to two players at once (`maxConcurrent`), but never two at once for the same player, and never straight back to someone it just left. With one player online the timer pauses while it is out hunting, and the next roll comes 10 minutes after it leaves. It also pauses while nobody it could visit is free (everyone AFK, being hunted, in their 15-minute peace, or outside the Overworld). `/foglurker spawntimer` shows the time to the next roll and whether that roll is guaranteed.
- On vanilla Peaceful difficulty it never attacks, it only watches.
- `/foglurker naturalspawning off` stops it appearing on its own in that world, and stops the hauntings too; it then only comes when summoned.
- **Villagers sense it.** When it comes within 32 blocks of a village (48 while it attacks), in any form, even disguised, the villagers run into their houses and hide, as when a bell rings, and come back out after it has gone. Villagers suddenly running inside is a warning. (Config `villagersHide`.)

## Commands

Minecraft commands use spaces, so `foglurker→spawn` is typed `/foglurker spawn`.

"op" means permission level 2 or higher (the singleplayer host counts too). Admin spawn and force commands are not limited by the rules for natural appearances: they work during the rest after a kill and can send a second creature to someone already hunted.

| Command | Who | What it does |
|---|---|---|
| `/foglurker spawn [player] [disguise] [attack\|watch]` | cheats / op | Spawns it now. Disguises: `player`, `dog`, `cow`, `sheep`, `pig`, `chicken`, `wolf`, `horse`, `donkey`, `llama`, `goat`, `rabbit`, `fox`, `cat`, `mooshroom`, `villager`, `baby_villager`, `wandering_trader` (also `merchant`), `zombie`, `skeleton`, `creeper`, `spider`, `husk`, `stray`, `enderman`, `witch`, `pillager`, `crawler` (itself), `random` |
| `/foglurker spawn tree-hang [player]` | cheats / op | Its real shape, hanging upside down from a tree near them (5 to 14 blocks away). With no trees near them: "no suitable trees found". Not for someone in Creative or spectator mode |
| `/foglurker force spawn [disguise] [attack\|watch\|random] [player]` | cheats / op | The same as `spawn`, with the other `force` commands |
| `/foglurker locate <tower\|tower-destroyed\|campfire\|castle\|castle-abandoned\|bunker\|well\|ship\|ship-wreck>` | op | Finds the nearest of the mod's structures, like `/locate` (click the coordinates to teleport there) |
| `/foglurker gracetimer` | everyone | Time left in the grace period |
| `/foglurker guide give [player]` | everyone (for someone else: cheats / op) | Gives the guide book "The Fog Lurker" by HIFI44_2 (every player gets one, once, the first time they play in a world with the mod). Also `/foglurker guide` |
| `/foglurker endgrace` | cheats / op | Ends the grace period right now (stays ended even if you switch to a mode with a longer one). The first spawn roll comes `spawnRollMinutes` (10 by default) later |
| `/foglurker force hide [player]` | cheats / op | The Fog Lurker appears in its real shape, finds tall grass or a bush and lies down in it, watching. Never attacks |
| `/foglurker force stalk [player]` | cheats / op | The Fog Lurker creeps closer from hiding spot to hiding spot. Whenever you look at it, it drops flat and freezes. Stare it down and it leaves |
| `/foglurker force patrol [player]` | cheats / op | It comes as one of a pillager patrol: the others are puppets that fall apart when it sheds its skin |
| `/foglurker force attack [player]` | cheats / op | The Fog Lurker appears nearby in its real shape and hunts you immediately |
| `/foglurker fog [0-100\|default]` | view: everyone · set: op / host | How thick the fog that is always there is, for everyone in this world (0 = none, 100 = thickest). A world without a setting of its own uses the server config (`alwaysFog`, `alwaysFogStrength`); by default that follows the mode: Very Easy 15, Easy 25, Medium 45, Hard 55, Deathwish 60. `default` goes back to that. Saved with the world |
| `/foglurker force sleep-paralysis [player]` | cheats / op | The next time that player goes to sleep they get sleep paralysis: "Done! the next time you go to sleep you will experience sleep paralysis" |
| `/foglurker force sleep-words [player]` | cheats / op | The next time that player goes to sleep, the red words show |
| `/foglurker force meet [player]` | cheats / op | The Deathwish night meeting, right now: "hello", "please dont run", "i will not hurt you"... and a coin flip whether it means it |
| `/foglurker force meet-kick [player]` | cheats / op | The night meeting that ends with the ground rumbling and the big one kicking the old one away |
| `/foglurker force tower [player]` | cheats / op | The big one standing outside, staring at them, then stomping off (as in a lookout tower) |
| `/foglurker force upright [player]` | cheats / op | Its real shape standing upright at its normal size, staring: look straight at it (first person) or wait 30 seconds and it comes for them. Not for someone in Creative or spectator mode |
| `/foglurker force upright-passive [player]` | cheats / op | The same, the kind that never attacks: looked at, or after 30 seconds, it is gone |
| `/foglurker force saving-world [player]` | cheats / op | The fake "Saving world..." screen now; when it comes back, it stands in front of them (they need the mod, and must be on open ground) |
| `/foglurker force window-face [player]` | cheats / op | For the next minute, the first window (to the outside, within 12 blocks) they look straight at has its face in it. They have to be inside |
| `/foglurker force take [player]` | cheats / op | It takes something from a chest at their home now |
| `/foglurker force give-back [player]` | cheats / op | It puts back the oldest thing it took, out in front of them |
| `/foglurker force journal [player]` | cheats / op | Puts its journal "Where You Have Been" in their inventory |
| `/foglurker force stray [player]` | cheats / op | The bruised stray: feed it... and then the big one is right behind you |
| `/foglurker naturalspawning [on\|off]` | view: everyone · set: op / host | Whether it appears on its own. `off`: it only comes when you summon it with `spawn` or `force`, and the hauntings stop too. Saved with the world. Turning it back `on` starts a fresh 10-minute countdown |
| `/foglurker spawntimer` | cheats / op | Time until the next spawn roll and whether it is guaranteed (or who it is hunting right now) |
| `/foglurker setgeminiapikey <key>` | op / singleplayer host | Saves the Gemini API key (encrypted, with the key to decrypt it in the same folder: see below) and tests it. `clear` removes it |
| `/foglurker difficulty [mode]` | view: everyone · set: op / host | `very_easy`, `easy`, `medium`, `hard`, `deathwish` (clickable) |
| `/foglurker geministatus` | op / host | Shows the masked key and tests it |
| `/foglurker diagnostics` | op / host | Shows a report for bug reports (versions, mods, settings, counters; nothing about any player). `[EXPORT]` saves it to `foglurker_diagnostics/` in the game folder; it is never uploaded |
| `/foglurker despawn` | cheats / op | Sends it away (this never counts as you getting away) |
| `/foglurker-macarena [loops]` | cheats / op | The Fog Lurker appears in front of you and does the Macarena (default 3 loops, max 20), then vanishes. Harmless and invulnerable, never counts as a hunt. Also `/foglurker macarena` |
| `/foglurker debugeverything` | op, only with `dev.debugCommand = true` | Dev tool, off by default. Checks everything on the server *and* in your game, and lists what passed and failed in chat (see below) |
| `/flurk voicesnippets terms` | everyone | Shows the voice snippet terms with **[YES] [NO]** buttons |
| `/fglurk optin` | everyone | Shows the voice snippet terms with **[YES] [NO]**; you are opted in only after clicking **[YES]** |
| `/fglurk optout` | everyone | Opt out **and delete every stored snippet** |
| `/fglurk voicesnippets status` | everyone | Whether you are opted in and how many snippets exist |
| `/afk` (or `/AFK`) | everyone | Go AFK now: it leaves you alone until you move or look around. Again to come back. Not while it is hunting you |
| `/fglurk ADVANCED enable\|disable\|status\|terms\|record\|accept-terms` | everyone | Advanced voice snippets (voice cloning): the terms, accepting them, recording the consent sentence, enabling or disabling, and a status line it (disable deletes the copy here and at Google) |
| `/fglurk chatlearning [on\|off]` | everyone | Whether it may learn how you type. `off` forgets every message, greeting and answer it kept from you and keeps your chat out of what it sends to Gemini |

`/flurk` and `/fglurk` both work for every voice command.

### `/foglurker-macarena`

![The Fog Lurker doing the Macarena](docs/images/macarena.png)

The Fog Lurker rears up on its hind legs and does the full 16-count dance with its far-too-long arms (its jaw chomps to the beat): arms out palm down, palms up, hands to the shoulders, behind the head, to the hips and to the back pockets, then a hip wiggle and a hop with a quarter turn, bouncing on every beat. The music is an original note-block groove, not the song.

### `/foglurker debugeverything` (dev tool, off by default)

![debugeverything output](docs/images/debug_chat.jpg)

It runs dozens of checks and lists each one in chat with ✔ or ✘. It also plays a two-second fog and heartbeat test so you can see and hear the effects. The server results are also written to the server log.
- **Server side:** registration, damage types and tags, mod files, every mode's numbers (damage, time between hits, grace), a dry-run spawn of every shape near you (nothing actually spawns), refusal of nearby water, the hit cooldown, water rules, what it has learned about you, chat-style copying, voice chat status, the secure folder and its encryption, snippet storage, voice effects, and Gemini (with a live test if a key is set).
- **Your game:** renderer, crawler model, textures, sounds, language file, every disguise puppet and the swim animation.

It is a developer tool: the command does not exist unless the server config turns it on (`dev.debugCommand = true`, off by default), and then only ops can run it.

## Chat: what players are told

The first time a player joins a world (once per player per world), they are told in plain words what the mod does with chat: it remembers what they type to copy how they write (`learnChat`), it can post fake chat messages and fake "joined the game" lines under their name or a friend's (`impersonateInChat`), and, when the server has a Gemini key, their recent chat lines are sent to Google to write those messages. The message has a clickable **`/fglurk chatlearning off`**, which stops it learning from their chat and forgets what it kept. Fake messages under player names can only be switched off by the server owner (`impersonateInChat = false`). Server owners can turn the notice off with `showChatNoticeOnJoin = false`.

## Voice snippets (opt-in)

Nobody is ever recorded without opting in. `/flurk voicesnippets terms` (and `/fglurk optin`, which shows the same terms and the same buttons: nothing is recorded until you click **[YES]**) shows exactly:

> If you agree, the mod records short snippets of your voice from voice chat so the Fog Lurker can play them back in any world this server (or, in singleplayer and LAN, this game install) runs. The snippets are kept on this server, encrypted on disk, but the server owner can still open and listen to them (the key is kept on the same server). They are deleted when you opt out (/fglurk optout) or after 30 days without you playing on it.

- **YES:** *great! you have now opted in use the command `/fglurk optout` to cancel it NOTE: this will delete all your voice snippets that have been stored*
- **NO:** *we are sad that you chose this if you want to opt in then use `/fglurk optin`*

How it works:
- Only while Simple Voice Chat is running. Each player sees a one-time notice on their first join pointing them to the terms.
- About a third of what an opted-in player says (configurable) is kept as a 0.6–6 second clip. Up to 40 clips per player are kept; new ones mostly replace the oldest.
- **Snippets expire.** If an opted-in player has not been online for 30 days (for example, they removed the mod and so can no longer join the server), their snippets are deleted automatically. If the whole mod goes unused for 30 days and is then started again, it deletes every snippet before doing anything else. A mod that has been removed cannot run any code, so the secure folder also contains a `READ_ME.txt` saying it is safe to delete by hand.
- **Opting out deletes right away.** If a clip cannot be deleted at that moment (for example, a virus scanner has the file open), the mod keeps trying: it is gone at the next check, within 10 minutes while anyone is playing, or at the next start.
- Clips play back through Simple Voice Chat from the creature's position, under their own **"Fog Lurker"** volume slider. They sound natural while it pretends, uncanny when it slips, and deep and distorted when it reveals itself.
- The voice is "replicated" by replaying and splicing your real recorded words with audio effects, and **voice clips never leave the server**. Gemini only ever sees chat text, unless you turn on voice cloning (below).

### Advanced voice snippets: voice cloning (a second opt-in)

On top of voice snippets, a player can let it make a **synthetic copy of their voice** with Gemini's voice replication. A copy of them can then say *new* things out loud, in their voice: its chat lines, and things like "hey Alex, come here". Without it, it can only replay what they once said.

- It needs the server's Gemini key on a **paid tier** (Google's rule for voice replication), Simple Voice Chat, and the player opted in to voice snippets.
- `/fglurk ADVANCED terms` shows the terms. Click **[ACCEPT]** (`/fglurk ADVANCED accept-terms`), then **[RECORD]** (`/fglurk ADVANCED record`), and read Google's consent sentence aloud in voice chat, word for word:
  > I am the owner of this voice and I consent to Google using this voice to create a synthetic voice model.

  then talk normally for about 15 seconds. Google checks that both recordings are the same adult person reading that sentence, and refuses otherwise. **Only agree if you are 18 or older and it is your own voice.** (The age is self-declared: nobody checks it.)
- Only then are the two recordings sent to Google (24 kHz WAV, nothing that names you), once. They are not kept on the server. What is kept is the id of the voice Google made, encrypted.
- `/fglurk ADVANCED disable` (or `/fglurk optout`) deletes the voice copy here and at Google and withdraws the accepted terms. If Google cannot be reached right then, the delete is retried until it works. `/fglurk ADVANCED enable` starts it again (the terms first if needed, then a new recording).
- `/fglurk ADVANCED status` shows whether it is on, whether you accepted the terms, and where your voice copy is.
- Each player can make at most 3 new voice copies a day, because each one is paid for with the server's key. For this limit, only the times are kept (for a day). Nothing of your voice is kept.
- A voice copy can only be deleted with the Gemini key that made it. If the server owner changes to a key from another Google project, deleting older copies waits until the old key is set again, and the server log says so. They are never just counted as deleted.
- Server owners can switch it off for everyone with the `voiceCloning` config option. All speech Google makes carries Google's inaudible SynthID watermark.

## Gemini (optional)

Without a key the creature uses a built-in phrase system that still copies each player's typing style. With a key it writes its own messages and can answer when you talk to it.

1. Get a key at [aistudio.google.com/apikey](https://aistudio.google.com/apikey).
2. In game (as op, or the host of a singleplayer/LAN world): `/foglurker setgeminiapikey <your key>`.
3. It tests the key and tells you whether it works.

You can also set the `FOGLURKER_GEMINI_API_KEY` environment variable on a server (a key saved with the command takes priority). `/foglurker geministatus` shows the masked key, where it comes from, the models in use, whether Gemini is paused and why, and tests it.

How the key is handled:
- It is stored AES-256-GCM encrypted in `foglurker_secure/`, never in a world save, never sent to players, and never logged. Chat only ever shows a masked preview (`AIza…k3Fq`).
- **The key that decrypts it (`.master.key`) is in the same folder.** The encryption keeps the API key out of world saves, backups of a world, screenshots and a quick look through the files; it does not keep it from anyone who can read that folder (for example someone with access to the server's files). Treat `foglurker_secure/` like a password file.
- It is sent only to Google, in the `x-goog-api-key` header (never in a URL), over HTTPS.
- The line you type to set it is never kept in the chat box's history (the up arrow), so nobody who uses the computer afterwards can bring the key back on screen. On a server, the `FOGLURKER_GEMINI_API_KEY` environment variable avoids typing it at all.
- If every model rejects the key it stops asking for 10 minutes (or until you set a key again) and uses the built-in phrases, so a bad key never slows the game down or spams requests. If a model is rate limited it skips that model for as long as Google asks (up to 10 minutes, from the reply or its Retry-After header) and uses the next one; a model that is missing, broken or refuses the request is skipped too.
- Every request has a time limit; if Google is slow or unreachable the creature simply uses a built-in phrase.
- Models are configurable (default `gemini-flash-latest`, falling back to `gemini-2.5-flash` and `gemini-flash-lite-latest`). Names like `models/gemini-2.5-flash` work too; anything that is not a valid model id is ignored with a warning.

What is sent to Google: the names of the two players involved, recent chat lines and the impersonated player's recent chat messages, to write each line in their style. Anyone can keep their chat out of it with `/fglurk chatlearning off`. Server owners can turn fake chat off entirely with `impersonateInChat = false`. Voice snippets are never sent anywhere. With voice cloning turned on (its own opt-in), the two recordings made for it are sent to Google once, and the lines it speaks in that voice are sent to Google as text.

## The secure folder

Everything sensitive lives in `foglurker_secure/` next to the game or server files. In singleplayer that is your `.minecraft` folder; on a server it is the server folder. It is **never inside a world save**, so sharing a world never shares it:

```
foglurker_secure/
  .master.key              random AES-256 key generated on first use
  gemini_api_key.enc       your Gemini key, AES-GCM encrypted
  voice_consent.json       who opted in (encrypted)
  voice_snippets/<uuid>/   each clip AES-GCM encrypted
  last_active.txt          when the mod last ran (for the 30-day cleanup)
  READ_ME.txt              says the folder is safe to delete by hand
```

On Linux and macOS the folder is restricted to the account running Minecraft (`chmod 700/600`). This protects against snooping, world downloads and accidental sharing. It does not protect against someone who already controls the machine, or who can read this folder: `.master.key` opens everything in it.

What it learns about play style (movement habits, recent chat lines, your dog's name) is saved per world in `world/data/foglurker.dat`.

## Installing

(For Fabric 1.21.1, NeoForge 1.21.1 or Fabric 1.21.11, see the README in that version's folder.)

1. Install **Minecraft Forge 1.20.1** (47.x).
2. Put `FogLurker-2.12.0.jar` in `mods/` on the **server and every client**. It adds an entity with its own renderer, so clients need it too.
3. Optional, for voices: install **Simple Voice Chat** for Forge 1.20.1 on the server and every client.

GeckoLib (which draws the creature) is inside the jar: you do not need to download it.

## Sounds: use your own

Every sound the creature and its scares make is a sound event of the mod's own, so you can swap any of them for a
recording without touching code. Put your `.ogg` files (mono, so they come from where the scare is) in a resource
pack under `assets/foglurker/sounds/`, and point the event at them in the pack's `assets/foglurker/sounds.json`:

```json
{
  "scare.giggle": { "replace": true, "sounds": ["foglurker:my_giggle"] }
}
```

| Sound event | When |
| --- | --- |
| `lurker.scream` / `lurker.reveal` / `lurker.vanish` | it screams, sheds its disguise, is gone |
| `lurker.whisper` / `lurker.heartbeat` / `lurker.hurt` / `lurker.attack` | whispers, your heartbeat while hunted, hit, bite |
| `lurker.whisper_see` / `_scared` / `_house` | "can you see me", "dont be scared", "interesting house" |
| `lurker.step` / `lurker.step_sprint` | each hand or foot coming down as it crawls, stalks (quieter), walks risen (booming, at full height) / each footfall of its gallop |
| `lurker.tail_drag` | its tail scraping along behind it while it moves |
| `lurker.breathe` | slow breathing while it holds still (except its dead-still moments: then nothing at all) |
| `lurker.jaw_clack` / `lurker.bone_crack` | its jaw twitching / its neck jerking, and its head turning right over and snapping back |
| `lurker.alert` | the moment it notices you |
| `lurker.stand_creak` / `lurker.death_fall` / `lurker.hang_creak` | rising onto its hind legs / hitting the ground dead / the branch it hangs from |
| `scare.scream_behind` | a scream right behind you (also after the rising hum) |
| `scare.face_scream`, `scare.face_shriek` | the face lunging at your screen |
| `scare.shriek` | a shriek beside you |
| `scare.roar_far`, `scare.distant_scream` | its roar far off / someone screaming in the trees |
| `scare.whisper_ear` | a whisper at your ear |
| `scare.giggle`, `scare.glass_break` | a low giggle / glass breaking behind you |
| `scare.heartbeat`, `scare.hum`, `scare.fog_whisper`, `scare.sniff`, `scare.wall_slam` | your racing heart, a hum rising in your ears, a whisper drifting past in the fog surge, sniffing at your neck, something slamming into the wall |

Every event plays sounds of the mod's own, and no two scares share a sound. All of them except the chase music are the
owner's set, made for the mod with a local sound-effect model from the prompts in `tools/sfx/prompts.txt` (mono Ogg,
one to four takes each so they never sound like a loop; each take's seed and prompt are in `tools/sfx/out/manifest.json`). The body sounds come from each player's own game in time with the
animations (the footfalls land on the beats of its walk, stalk, sprint and risen walk), so everyone hears the same thing
and nothing extra goes over the network; you hear them even when it is behind you.

[`docs/SOUND_PROMPTS.md`](docs/SOUND_PROMPTS.md) lists every sound, when it plays, and the prompt each was made from, if you want to make your own.

A player without the mod on their game hears vanilla sounds for the scares and none of the body sounds. Footsteps, knocking, doors and chests use the sound
of the block they come from and are not replaced.

## Version numbers

Versions read **MAJOR.FEATURES.PATCH**: the first number changes only when the creature gets a brand new model made
from scratch (or when the second would go past 20: 1.20.8 → 2.0.0), the second when new things are added or the model is tweaked, the third for bug fixes.
For example, a new model makes it 2.0.0, and tweaking that model afterwards makes it 2.1.0.

## Configuration

`config/foglurker-common.toml` (server side):

| Option | Default | |
|---|---|---|
| `defaultDifficulty` | `medium` | Mode for new worlds |
| `spawnRollMinutes` | 10 | Minutes between spawn rolls (a missed roll makes the next one guaranteed). A config file from an older version that still has the old default of 5 is moved to 10 once |
| `spawnChance` | 0.5 | Chance a normal roll makes it appear. 0 = it never appears on its own in any world (no "guaranteed next roll" either) |
| `breakBlocks` | true | Let the attacking form break blocks to reach you (never the protected list) |
| `hauntings` | true | Small scares between appearances |
| `jumpscares` | true | Random jumpscares among the hauntings: the fog rushing in, a scream behind you, a roar far off, a whisper, a heartbeat, something running past, and (very rarely) the fake "Saving world..." screen |
| `villagersHide` | true | Villagers run into their houses and hide when it comes near (32 blocks, 48 while it attacks) |
| `hauntingMinSeconds` / `MaxSeconds` | 90 / 240 | How often a haunting happens |
| `sabotage` | true | Let hauntings put out torches (also needs `breakBlocks` and mobGriefing), leave books in chests, take a thing from a chest at your home (and give it back later), and leave its journal |
| `wardRadius` | 6 | How far soul fire protects (0 turns wards off) |
| `eyeContactRule` | true | Looking at it speeds it up, looking away slows it down |
| `encounterMaxMinutes` | 5 | An appearance gives up after this long (a watcher that only stares leaves after 2 minutes at most) |
| `overworldOnly` | true | Only appear on its own in the Overworld |
| `allowDoppelganger` | true | When you are alone it can copy *you* |
| `minPlayerSeparation` | 48 | Players must be this far apart before it impersonates one to the other |
| `chatVisibility` | `TARGET_ONLY` | `EVERYONE` lets the impersonated player see their own fake messages too |
| `learnChat` | true | Remember recent chat lines to copy typing style (players can opt out with `/fglurk chatlearning off`). Off: nothing players type is kept or sent to Gemini |
| `impersonateInChat` | true | Let it send fake chat as a player (the mimic's lines and the "friend who is not online" haunting). Off: it still copies skins, voices and movement |
| `alwaysFog` | true | The fog that is always there, in every world without its own `/foglurker fog` setting. false: no fog except while it attacks |
| `alwaysFogStrength` | -1 | How thick that fog is (0-100). -1 follows the world's mode (Very Easy 15 ... Deathwish 60) |
| `coverSearchRadius` | 14 | How far (4-14 blocks) it looks for tall grass or a bush to lie down in while it watches. The search runs once per sighting, spread over about 5 ticks; lower it on a busy server |
| `showChatNoticeOnJoin` | true | Tell each player once per world, on first join, what it does with chat (copies how they type, fake chat and fake "joined the game" lines under their name, and with a Gemini key sends recent chat lines to Google), with a clickable `/fglurk chatlearning off`. Not shown while `learnChat` and `impersonateInChat` are both off |
| `bellCooldownMinutes` | 15 | After a bell drives it off a player, bells do not work against it for that player for this long (0 = bells always work) |
| `escapeEscalation` | true | Each escape makes the next appearance 10% more likely to attack (up to +30%); a bite resets it |
| `maxConcurrent` | 2 | How many players it can hunt at the same time on a server |
| `afkProtection` | true | Leave AFK players alone (never comes for or attacks them) |
| `afkMinutes` | 5 | Minutes without activity before a player counts as AFK |
| `gemini.model` | `gemini-flash-latest` | Plus `fallbackModels`, `requestTimeoutSeconds` (20) |
| `voice.maxSnippetsPerPlayer` | 40 | |
| `voice.recordChance` | 0.35 | |
| `voice.voiceDistance` | 32 | |
| `voice.showVoiceNoticeOnJoin` | true | |
| `dev.debugCommand` | false | Turns on the dev tool `/foglurker debugeverything` (ops only). Leave it off on a normal server |
| `voice.voiceCloning` | true | Players may turn on voice cloning (each still has to record the consent sentence) |
| `voice.voiceCloneModel` | gemini-3.8-flash-tts | The Gemini text-to-speech model that makes and speaks voice copies |

`config/foglurker-client.toml`: `fogEffects` (the fog), `screenEffects` (shake and vignette), `fogOverlay` (also draw the fog as a see-through layer over the screen when nothing else can show it, for example with a shader pack; on by default), `fogParticles` (the drifting wisps of mist; on by default). Accessibility, under `[accessibility]`: `cameraShake`, `flashes` (the red pulse when it reveals itself), `jumpscareFaces` (its face in a jumpscare, in a window and under the bed) and `scareVolume` (0–100, the volume of only the mod's own sounds); all on / 100 by default. `/foglurker debugeverything` (the dev tool) checks whether the world fog is working on your game.

## Versioning

Jars are named `FogLurker-<version>.<features>.<patch>.jar`, for example `FogLurker-1.8.0.jar`:
- **version** (the first number) is 1;
- **features** goes up by one whenever something new is added (and patch starts again at 0);
- **patch** goes up by one for every release that only fixes bugs.

The number lives in `mod_version` in `gradle.properties`.

## Building from source

Requires Java 17.

```bash
./gradlew build               # -> build/libs/FogLurker-2.12.0.jar
./gradlew runGameTestServer   # boots a real server and runs the in-game tests
```

`build/libs/FogLurker-<version>.jar` is the one to install: it has GeckoLib packed inside it. `FogLurker-<version>-slim.jar` next to it is the same mod without GeckoLib.

### Editing the model in Blender

Everything about the big one's GeckoLib body is made by three scripts in `tools/geckolib/` (Python 3 with numpy and Pillow, and Blender 4.x):

- `big_lurker_geo.py`: its bones and boxes (limbs are given as directions and aimed; hands and feet are placed on the ground), and its texture. It also writes the skeleton the animation code moves into `BigLurkerRig.java`.
- `big_lurker_anims.py`: every animation, built with forward and inverse kinematics on that skeleton (feet placed on the ground and the legs solved to reach them), written as a GeckoLib `.animation.json`.
- `preview_anims.py`: renders frames of any animation from several angles in Blender, to check them before the game.

```bash
python3 tools/geckolib/big_lurker_geo.py src/main/resources/assets/foglurker/textures/entity src/main/java/com/foglurker/client/BigLurkerRig.java
python3 tools/geckolib/spec.py /tmp/spec.json                    # both bodies as data
(cd tools/geckolib && python3 big_lurker_anims.py ../../src/main/resources/assets/foglurker/rig/big_lurker.animation.json)
blender --background --factory-startup --python tools/geckolib/build_blend.py -- /tmp/spec.json TEXTURES tools/geckolib/FogLurker.blend PREVIEWS
blender --background tools/geckolib/FogLurker.blend --python tools/geckolib/export_geo.py -- /tmp/geo
cp /tmp/geo/*.geo.json src/main/resources/assets/foglurker/geo/
python3 tools/geckolib/check_geo.py /tmp/spec.json src/main/resources/assets/foglurker/geo   # every corner where the skeleton puts it
blender --background tools/geckolib/FogLurker.blend --python tools/geckolib/preview_anims.py -- \
    src/main/resources/assets/foglurker/rig/big_lurker.animation.json /tmp/frames "walk:0,0.25,0.5,0.75;bite:0,0.3,0.6"
```

(`TEXTURES` is a folder with the `crawler*.png` and `big_lurker_geo*.png` textures.) In `FogLurker.blend` each body is an armature with one bone per moving part and every box a separate cube mesh weighted to its bone, UV-mapped the Minecraft way onto the real texture: you can move, resize or add boxes there and export again (keep boxes square to their bone, and keep the bone names, which the animations use). The animation files are ordinary GeckoLib/Blockbench animations, so they can be edited in Blockbench too. Fabric 1.21.11 uses GeckoLib 5, which reads the models from `assets/foglurker/geckolib/models/` instead. The big one's animation file is in `assets/foglurker/rig/` in every version: the mod plays it itself, so it is kept out of GeckoLib's folders (GeckoLib would read the whole file at every start for nothing).

`./gradlew runClient -PfoglurkerShowcase -PfoglurkerScene=gait` (dev only, a world named `FogShowcase`) drags the big one along at a walk, a stalk and a sprint and photographs it from the side; `-PfoglurkerScene=newmodel` photographs its shapes.

GitHub Actions (`.github/workflows/build.yml`) builds the mod and runs the game tests on every push and pull request, for this Forge build and for both Fabric ports.

**Mixins and other mods.** The armour's damage reduction changes only the protection argument of one call (`@ModifyArg`), which other mods can change as well. On Forge **every** mixin of the mod is optional (the Armour of the Fog rules, its drifting texture, and the village fog wells): if another mod's changes keep one out, the game still loads, the log says which feature is lost (look for "Fog Lurker: another mod changed", or Mixin's own error for a whole mixin), `/foglurker debugeverything` lists it, every op is told once in chat when they join, and everything else works. Code that uses an optional mixin checks that it went in first, so a missing one can never crash the game later (for example while a village generates). On Fabric the same ones are optional; the few that stand in for Forge's events (the player tick, Mauled, AFK, bells rung by arrows, the fog and chat hooks) are still required, because the creature does not work without them.

The in-game tests (`src/gametest`, never shipped in the jar) check:
- every disguise spawns and its AI runs
- a mimic copies the far-away friend's skin and name, walks up, greets and starts luring
- a zombie disguise stalks, transforms, chases and lands exactly 5 hearts on Medium
- each mode's damage is exact without armour, every armour type blocks exactly its share (leather/chainmail 0, iron 25, gold 30, diamond 45, netherite 65, Protection IV only on diamond/netherite), and a Deathwish bite kills unarmoured but not in iron
- grace times, commands, encryption, tamper detection, consent and opt-out deletion
- typing-style copying
- hits are spaced exactly by the mode's cooldown (Very Easy: blocked at 1.5 s, allowed at 3 s)
- water: spawn spots refuse water, the Fog Lurker will not path into it, and one thrown in is driven off
- the spawn rolls: 50/50, a miss guarantees the next, a hit resets to 50/50; a 0% chance never spawns; `/foglurker naturalspawning off|on` is op-only, survives a save and restarts the countdown
- it climbs a 6-block deepslate tower to reach you, digs into a stone shelter, and cannot get into a deepslate one
- soul fire keeps it out of reach until the torch is removed; a bell makes it flee
- AFK: 5 minutes of nothing makes you AFK (4:58 does not), knockback does not end it, a nudge of the mouse (under 45 degrees) or half a block of walking does not, but looking around 45 degrees or walking a block does, /afk and /AFK work at once and survive the jiggle of closing chat, /afk is refused mid-hunt, an AFK player is never picked, force commands refuse AFK players, and respawning does not end AFK
- the fog at every render distance from 2 to 32 chunks: always visibly closer than your normal view, never further for thicker fog, attack fog within about 12 blocks, and it eases in without popping
- a summoned Fog Lurker stays in its real shape, a flopped one has a flat hitbox, looking for dry ground never loads a chunk, a grace period that has run out stays over, and voice snippets with no opt-in on record are deleted at start-up
- the bite: Slowness I for 10 s on Easy; on Hard also Mauled, which cancels jumps, refuses boats and drags you out of the one you sit in, and both work again once it wears off
- Deathwish cannot bite during its 1.5 s wind-up, then kills
- a second bell within the cooldown does nothing, escaping with a bell adds +10% (capped at +30%), and a bite resets it
- it never hunts one player twice at once and does not come straight back to the player it just left
- groups: it picks the hurt player about half the time and the one at the edge about 40% of the time; mid-attack it switches to a much closer player and bites them, not the far one
- the big one: standing it is 9.5 blocks tall (taller than an oak); it hangs under a branch without falling; the stray is the bruised old one, eats only meat (rotten flesh yes, bread no) and never attacks; after it eats the big one appears right behind you and the stray runs off; keeping still for 10 seconds makes it leave, facing it makes it stare, sink down and then running sets it off, and hitting it sets it off at once; at the rumbling meeting the old one never chases, the big one comes, kicks it flying and then hunts you; outside a lookout tower it stands outside the tower, stares, stomps off when hit or looked at, never hurts anyone and is gone
- night: the fog multipliers per mode; the night meeting waits out "RUN!" and the full 5 second head start, then kills in one bite; when it means it, it leaves without a scratch; getting away gives 15 minutes of peace, which is saved with the world
- killing it: 50/75/100/125/175 hearts per mode; ordinary hits are softened by its hide; the Protector does 10 (15 on a critical hit, with no potion effects), even through Protection armour it copied; a kill sends every other creature away and rests it for 30 minutes, which survives a restart; nothing drops unless a player lands the killing blow; while it flops away not even a creative player can hurt it; each mode's drop rates come out as listed (the stick never rarer than the ingot, the Deathwish ingot 1.5x Hard, the fog matching day or night) and none passes 75%
- the Protector: hits like a wooden sword and never wears out from hitting; a scare burst uses one charge, reaches the creature hunting you, and either scares it off or weakens it; you and friends next to you are feared, a far player is not; an empty sword cannot burst; recharging works one fog item at a time, only with the sword in the middle, and never takes more fog than it is missing; it cannot be enchanted or merged on an anvil (renaming works); the 3x3 sword recipe is exact
- `/fglurk chatlearning off` forgets your messages, drops them from the Gemini context, stops learning, and survives a restart
- the Gemini client against a fake Gemini server: falls back past missing (404), forbidden (403), refusing (400), broken (502) and rate-limited (429) models; only pauses the key when every model refuses it; retries without the thinking budget once and remembers it; stops at once on an invalid key and pauses (10 minutes, or until a key is set again); waits as long as Google asks after a rate limit; reports safety blocks and empty replies; never sends a malformed key; times out on a hung server; the key is only ever in the header; replies are cleaned of formatting codes, invisible characters and split emoji
- hauntings: only the unseen ordinary torch goes out, a signed book lands in your chest once, an offline friend "joins", home tracking follows beds and chests; every jumpscare runs, and none happen with `jumpscares` off
- villagers: a villager near it senses it and goes into hiding (the bell's signal)
- indoors at home the watcher appears outside your roof; spotted in its real shape it flops flat
- `/foglurker endgrace` and `/foglurker force hide|stalk|attack` work and are cheats-only; it finds tall grass, lies down with a low hitbox, drops flat when looked at while stalking, and attacks on command
- voice snippets of a player unseen for 31 days are deleted, a player seen yesterday keeps theirs, and a mod unused for 31 days wipes everything on start
- `/foglurker-macarena` is cheats-only, spawns one harmless dancer that turns on count 16 and leaves after its loops
- `/foglurker debugeverything` runs end to end

`./gradlew runClient -PfoglurkerShowcase` (with a world named `FogShowcase`) lines up every shape and saves screenshots (the ones in this README) to the game's `screenshots` folder. Add `-PfoglurkerScene=snow` to find a snowy mountain and photograph it hiding as a wolf next to its real form (`foglurker_snow_*.png`). The textures and the split-head logo are generated by the scripts in `tools/`.

![A stolen face and a stolen dog](docs/images/mimic_closeup.jpg)

## Known limits

- **GeckoLib animations, played by the mod.** The animations are standard GeckoLib files, but the mod plays them with its own small controller instead of GeckoLib's: GeckoLib's controllers need the creature itself to be a GeckoLib entity, which would make GeckoLib required on servers too and would rule out falling back to the built-in model; the mod's controller also blends many animations at once, plays walks by distance and works the same on GeckoLib 4 and 5.
- The new body is the big one's. The old crawler (the stray, and the one the big one kicks) keeps its old shape and animations, drawn through GeckoLib.

- Information mods such as Jade or WTHIT will name it "Fog Lurker" when you look at it.
- If the impersonated player comes close enough to see their double, it disappears. It is never caught standing next to the original.
- Fake chat lines are server messages formatted like player chat. Players who look very closely at chat-trust indicators may notice.
