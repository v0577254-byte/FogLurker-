package com.foglurker.config;


import java.util.List;

public final class FogLurkerConfig {
    public static final ConfigSpec COMMON_SPEC;
    public static final Common COMMON;
    public static final ConfigSpec CLIENT_SPEC;
    public static final Client CLIENT;

    static {
        ConfigSpec.Builder common = new ConfigSpec.Builder();
        COMMON = new Common(common);
        COMMON_SPEC = common.build();
        ConfigSpec.Builder client = new ConfigSpec.Builder();
        CLIENT = new Client(client);
        CLIENT_SPEC = client.build();
    }

    private FogLurkerConfig() {
    }

    public enum ChatVisibility {
        /** Only the player being lured sees the fake chat messages (most convincing). */
        TARGET_ONLY,
        /** Everyone sees them, including the player who is being impersonated. */
        EVERYONE
    }

    /** The config revision this version writes (see {@link #update}). */
    private static final int REVISION = 1;

    /**
     * Brings an older config file up to date, once (call after loading it): a setting still at an old default moves to the
     * new default (a value someone chose stays as it is). Revision 1: spawnRollMinutes 5 -> 10.
     */
    public static void update() {
        if (COMMON.configRevision.get() >= REVISION) {
            return;
        }
        if (COMMON.spawnRollMinutes.get() == 5) {
            COMMON.spawnRollMinutes.set(10);
        }
        COMMON.configRevision.set(REVISION);
        COMMON_SPEC.save();
    }

    public static final class Common {
        public final ConfigSpec.ConfigValue<String> defaultDifficulty;
        public final ConfigSpec.IntValue spawnRollMinutes;
        public final ConfigSpec.DoubleValue spawnChance;
        public final ConfigSpec.BooleanValue breakBlocks;
        public final ConfigSpec.BooleanValue hauntings;
        public final ConfigSpec.IntValue hauntingMinSeconds;
        public final ConfigSpec.IntValue hauntingMaxSeconds;
        public final ConfigSpec.BooleanValue sabotage;
        public final ConfigSpec.IntValue wardRadius;
        public final ConfigSpec.BooleanValue eyeContactRule;
        public final ConfigSpec.IntValue encounterMaxMinutes;
        public final ConfigSpec.BooleanValue overworldOnly;
        public final ConfigSpec.BooleanValue allowDoppelganger;
        public final ConfigSpec.EnumValue<ChatVisibility> chatVisibility;
        public final ConfigSpec.BooleanValue learnChat;
        public final ConfigSpec.IntValue minPlayerSeparation;
        public final ConfigSpec.BooleanValue impersonateInChat;
        public final ConfigSpec.IntValue bellCooldownMinutes;
        public final ConfigSpec.BooleanValue showChatNoticeOnJoin;
        public final ConfigSpec.BooleanValue escapeEscalation;
        public final ConfigSpec.IntValue maxConcurrent;
        public final ConfigSpec.BooleanValue afkProtection;
        public final ConfigSpec.IntValue afkMinutes;
        public final ConfigSpec.BooleanValue jumpscares;
        public final ConfigSpec.DoubleValue crucifixBanishChance;
        public final ConfigSpec.IntValue enragedChaseSeconds;
        public final ConfigSpec.IntValue enragedHeadStartSeconds;
        public final ConfigSpec.BooleanValue churchBells;
        public final ConfigSpec.IntValue churchBellCooldownMinutes;
        public final ConfigSpec.BooleanValue falseSalvation;
        public final ConfigSpec.IntValue falseSalvationCooldownMinutes;
        public final ConfigSpec.BooleanValue footprints;
        public final ConfigSpec.IntValue footprintCooldownMinutes;
        public final ConfigSpec.BooleanValue frozenApparitions;
        public final ConfigSpec.IntValue frozenApparitionCooldownMinutes;
        public final ConfigSpec.BooleanValue villagersHide;
        public final ConfigSpec.BooleanValue corruptedPresents;
        public final ConfigSpec.IntValue presentWeight;
        public final ConfigSpec.IntValue presentCooldownMinutes;
        public final ConfigSpec.BooleanValue prophecies;
        public final ConfigSpec.IntValue prophecyCooldownMinutes;
        public final ConfigSpec.BooleanValue christmasTree;
        public final ConfigSpec.IntValue christmasTreeCooldownMinutes;
        public final ConfigSpec.BooleanValue falseDeathMessages;
        public final ConfigSpec.IntValue falseDeathCooldownMinutes;
        public final ConfigSpec.ConfigValue<String> disturbedBelongings;
        public final ConfigSpec.IntValue disturbCooldownMinutes;
        public final ConfigSpec.BooleanValue naughtyOrNice;
        public final ConfigSpec.BooleanValue midnightEvent;
        public final ConfigSpec.IntValue midnightChance;
        public final ConfigSpec.BooleanValue reflections;
        public final ConfigSpec.IntValue santaWarningKills;
        public final ConfigSpec.IntValue santaFuriousKills;
        public final ConfigSpec.IntValue santaFuriousVillagers;
        public final ConfigSpec.IntValue santaRedemptionPoints;
        public final ConfigSpec.IntValue coverSearchRadius;
        public final ConfigSpec.BooleanValue alwaysFog;
        public final ConfigSpec.IntValue alwaysFogStrength;
        public final ConfigSpec.IntValue configRevision;
        public final ConfigSpec.BooleanValue debugCommand;

        public final ConfigSpec.ConfigValue<String> geminiModel;
        public final ConfigSpec.ConfigValue<List<? extends String>> geminiFallbackModels;
        public final ConfigSpec.IntValue geminiTimeoutSeconds;

        public final ConfigSpec.IntValue maxSnippetsPerPlayer;
        public final ConfigSpec.DoubleValue recordChance;
        public final ConfigSpec.IntValue voiceDistance;
        public final ConfigSpec.BooleanValue showVoiceNoticeOnJoin;
        public final ConfigSpec.BooleanValue voiceCloning;
        public final ConfigSpec.ConfigValue<String> voiceCloneModel;

        Common(ConfigSpec.Builder b) {
            b.push("creature");
            defaultDifficulty = b.comment("Mode used for new worlds: very_easy, easy, medium, hard, deathwish.",
                            "Change it in game with /foglurker difficulty <mode>.")
                    .define("defaultDifficulty", "medium", o -> o instanceof String s && LurkerDifficulty.byId(s) != null);
            spawnRollMinutes = b.comment("After the grace period it rolls whether to appear every this many minutes (10 by default:",
                            "time to take in what just happened before it can come again).",
                            "A roll that fails makes the next roll a guaranteed appearance.")
                    .defineInRange("spawnRollMinutes", 10, 1, 600);
            spawnChance = b.comment("Chance that a normal roll makes it appear (0.5 = 50/50). 0 = it never appears on its own",
                            "in any world (hauntings still happen; /foglurker naturalspawning off stops those too).")
                    .defineInRange("spawnChance", 0.5, 0.0, 1.0);
            breakBlocks = b.comment("Let its attacking form break blocks to get to you (also needs the mobGriefing gamerule).",
                            "It never breaks anything in the foglurker:unbreakable block tag (deepslate, obsidian, bedrock...),",
                            "blocks as hard as obsidian or harder, or anything with an inventory or other block data.")
                    .define("breakBlocks", true);
            hauntings = b.comment("Small scares between appearances (after the grace period): sounds only you can hear,",
                            "something at the edge of your vision, a torch going out, a message from a friend who is not online,",
                            "a book left in one of your chests.")
                    .define("hauntings", true);
            jumpscares = b.comment("Random jumpscares among the hauntings (needs hauntings on): the fog suddenly rushes in around you and",
                            "lifts again, a scream right behind you, a roar in the distance, a whisper at your ear, a heartbeat that",
                            "speeds up and stops, something running past behind you, and (very rarely) a fake \"Saving world...\" screen.",
                            "They never hurt you.")
                    .define("jumpscares", true);
            hauntingMinSeconds = b.comment("Seconds between hauntings: a random wait between these two.",
                            "If the maximum is set below the minimum, the minimum is used every time.")
                    .defineInRange("hauntingMinSeconds", 90, 10, 36000);
            hauntingMaxSeconds = b.defineInRange("hauntingMaxSeconds", 240, 10, 36000);
            sabotage = b.comment("Let hauntings change the world a little: put out a torch behind you (the torch drops as an item,",
                            "needs the mobGriefing gamerule and breakBlocks), leave a book in a chest at your base, take one common thing",
                            "from a chest at your home (and give it back out in the fog later) and leave its journal.")
                    .define("sabotage", true);
            wardRadius = b.comment("A soul torch, soul lantern or lit soul campfire protects players within this many blocks",
                            "from the attacking form (0 turns wards off).")
                    .defineInRange("wardRadius", 6, 0, 16);
            eyeContactRule = b.comment("While it hunts you: looking at it makes it charge faster, looking away slows it down.")
                    .define("eyeContactRule", true);
            encounterMaxMinutes = b.comment("An appearance gives up and fades away after this long (a watcher that only",
                            "stares leaves after 2 minutes at most). Applies from the next appearance.")
                    .defineInRange("encounterMaxMinutes", 5, 1, 60);
            villagersHide = b.comment("Villagers sense it: when it comes within 32 blocks of them (48 while it attacks), in any form, they",
                            "run into their houses and hide, like when a bell rings. So villagers running inside is a warning.")
                    .define("villagersHide", true);
            alwaysFog = b.comment("The fog that is always there, in every world that has no setting of its own (/foglurker fog sets one",
                            "for a world; /foglurker fog default goes back to this). false = no fog except while it attacks.")
                    .define("alwaysFog", true);
            alwaysFogStrength = b.comment("How thick that fog is, 0 (none) to 100 (thickest). -1 = follow the world's mode",
                            "(Very Easy 15, Easy 25, Medium 45, Hard 55, Deathwish 60).")
                    .defineInRange("alwaysFogStrength", -1, -1, 100);
            coverSearchRadius = b.comment("How far (blocks) it looks for tall grass or a bush to lie down in while it watches. The search runs",
                            "once per sighting, spread over a few ticks, and grows with the square of this: lower it on a busy server.")
                    .defineInRange("coverSearchRadius", 14, 4, 14);
            overworldOnly = b.comment("Only appear on its own in the Overworld (/foglurker spawn works everywhere).")
                    .define("overworldOnly", true);
            allowDoppelganger = b.comment("Let it copy the player it is hunting (used when nobody else is online).")
                    .define("allowDoppelganger", true);
            minPlayerSeparation = b.comment("How far (blocks) two players must be apart before it will impersonate one to the other.")
                    .defineInRange("minPlayerSeparation", 48, 16, 512);
            chatVisibility = b.comment("Who sees the creature's fake chat messages.")
                    .defineEnum("chatVisibility", ChatVisibility.TARGET_ONLY);
            learnChat = b.comment("Remember players' recent chat messages so it can copy how they type.")
                    .define("learnChat", true);
            impersonateInChat = b.comment("Let it send fake chat messages as a player (the mimic's lines and the 'friend who is not online' haunting).",
                            "Turn this off for servers where fake player chat is not okay; it still copies skins, voices and movement.")
                    .define("impersonateInChat", true);
            showChatNoticeOnJoin = b.comment("Tell each player, when they first join a world, what it does with chat: it copies how they",
                            "type (learnChat), can post fake chat and fake \"joined the game\" lines under their name (impersonateInChat),",
                            "and with a Gemini key sends recent chat lines to Google. They are told again if something they were not",
                            "told about is switched on later (a Gemini key added...). It shows them how to opt out (/fglurk chatlearning off,",
                            "which also keeps their name out of fake chat). Nothing is shown while learnChat and impersonateInChat are both off.")
                    .define("showChatNoticeOnJoin", true);
            bellCooldownMinutes = b.comment("After a bell drives it off a player, bells do not scare it away from that player again",
                            "for this many minutes (it learns). 0 = bells always work.")
                    .defineInRange("bellCooldownMinutes", 15, 0, 240);
            escapeEscalation = b.comment("Every time you escape it (water, soul fire, a bell) it gets 10% more likely to attack you next time,",
                            "up to +30%. Landing a hit on you resets it.")
                    .define("escapeEscalation", true);
            maxConcurrent = b.comment("How many players it can be after at the same time on a multiplayer server.",
                            "It never goes after the same player twice at once.")
                    .defineInRange("maxConcurrent", 2, 1, 8);
            afkProtection = b.comment("Leave AFK players alone: it never comes for or attacks a player who is away from the keyboard.",
                            "Players are AFK after afkMinutes without doing anything, or straight away with /afk.")
                    .define("afkProtection", true);
            afkMinutes = b.comment("Minutes without any activity before a player counts as AFK.")
                    .defineInRange("afkMinutes", 5, 1, 120);
            crucifixBanishChance = b.comment("When a Crucifix stops its killing blow, the chance the hands from the clouds carry it away for",
                            "good. Otherwise it breaks free and comes back enraged. (A first balance, open to tuning.)")
                    .defineInRange("crucifixBanishChance", 0.7, 0.0, 1.0);
            enragedChaseSeconds = b.comment("How long the enraged chase after a failed banishment lasts: survive this long and it gives up.")
                    .defineInRange("enragedChaseSeconds", 45, 10, 300);
            enragedHeadStartSeconds = b.comment("Seconds of warning before the enraged creature starts running at you.")
                    .defineInRange("enragedHeadStartSeconds", 3, 0, 15);
            churchBells = b.comment("Winter omen (a haunting): a cracked church bell tolls three times far away, heard by one player only.",
                            "From a church in a loaded chunk nearby if there is one, else from somewhere out in the dark.")
                    .define("churchBells", true);
            churchBellCooldownMinutes = b.comment("At most one distant bell per player in this many minutes.")
                    .defineInRange("churchBellCooldownMinutes", 30, 1, 1440);
            falseSalvation = b.comment("Winter omen (a haunting, rare): the clouds over a player part as they do for a Crucifix... and",
                            "nothing comes. It never uses a Crucifix and never saves anyone. Under a roof only the choir is heard.")
                    .define("falseSalvation", true);
            falseSalvationCooldownMinutes = b.comment("At most one False Salvation per player in this many minutes.")
                    .defineInRange("falseSalvationCooldownMinutes", 120, 5, 1440);
            footprints = b.comment("Winter omen (a haunting): a trail of footprints in the snow leads up to the player (or their home)",
                            "and stops. Drawn on that player's game only, never changes a block, gone after a minute and a half.")
                    .define("footprints", true);
            footprintCooldownMinutes = b.comment("At most one trail of footprints per player in this many minutes.")
                    .defineInRange("footprintCooldownMinutes", 20, 1, 1440);
            frozenApparitions = b.comment("Winter omen (a haunting, only while snow is falling): a figure stands still far off to one side,",
                            "and is gone when the player comes near (or after 30 s). It is not a creature: nothing there can hurt you.")
                    .define("frozenApparitions", true);
            frozenApparitionCooldownMinutes = b.comment("At most one frozen figure per player in this many minutes.")
                    .defineInRange("frozenApparitionCooldownMinutes", 20, 1, 1440);
            corruptedPresents = b.comment("Sign (a haunting, rare): a Corrupted Present is left out in the open behind a player, on natural ground",
                            "and well away from homes and builds. Opening it drops ordinary things, sometimes a note. Never a trap.",
                            "Unopened, it is gone after three in-game days.")
                    .define("corruptedPresents", true);
            presentWeight = b.comment("How often presents come, as a haunting weight (the bell is 10, a knock 16). 0 = never.")
                    .defineInRange("presentWeight", 6, 0, 100);
            presentCooldownMinutes = b.comment("At most one present per player in this many minutes (at most 2 lie unopened at once).")
                    .defineInRange("presentCooldownMinutes", 90, 5, 10080);
            prophecies = b.comment("Sign (a haunting): a Book of Prophecies by ??? turns up where the haunted books do. What it foretells",
                            "(a bell, the clouds, a present...) gets more likely for a while; nothing is ever certain. Needs sabotage on.")
                    .define("prophecies", true);
            prophecyCooldownMinutes = b.comment("At most one Book of Prophecies per player in this many minutes.")
                    .defineInRange("prophecyCooldownMinutes", 60, 5, 10080);
            christmasTree = b.comment("Sign (a haunting, at night or in falling snow): a decorated tree stands far off, drawn on that player's",
                            "game only, and is gone when they come near. Nothing is placed in the world.")
                    .define("christmasTree", true);
            christmasTreeCooldownMinutes = b.comment("At most one tree per player in this many minutes.")
                    .defineInRange("christmasTreeCooldownMinutes", 45, 5, 10080);
            falseDeathMessages = b.comment("Sign (a haunting): a death message that is not one, shown to one player only. It starts with a purple ~,",
                            "is grey and italic, names nobody real, and says it is an omen when you hover over it. Nothing is logged.")
                    .define("falseDeathMessages", true);
            falseDeathCooldownMinutes = b.comment("At most one false death message per player in this many minutes.")
                    .defineInRange("falseDeathCooldownMinutes", 40, 5, 10080);
            disturbedBelongings = b.comment("Sign (a haunting): \"rearrange\" = while nobody is near, the things in one of a player's own chests at",
                            "home are moved round inside that chest (nothing taken, added or changed; sometimes a note is left in an",
                            "empty slot). \"visual\" = only the lid lifts by itself while they are near. \"off\" = neither.")
                    .define("disturbedBelongings", "rearrange", o -> o instanceof String v
                            && java.util.List.of("rearrange", "visual", "off").contains(v.trim().toLowerCase(java.util.Locale.ROOT)));
            disturbCooldownMinutes = b.comment("At most one disturbed chest per player in this many minutes.")
                    .defineInRange("disturbCooldownMinutes", 60, 5, 10080);
            midnightEvent = b.comment("The midnight event: now and then, at Minecraft midnight, a few omens come together for each player",
                            "awake (the candles nearby go out, and two others: bells, knocking, footsteps in the snow...). Once a night",
                            "at most, never for someone it is hunting or who is asleep, and never on Peaceful.")
                    .define("midnightEvent", true);
            midnightChance = b.comment("The chance, in percent, that a night has the midnight event.")
                    .defineInRange("midnightChance", 20, 0, 100);
            reflections = b.comment("Sign (a haunting, at night or in its fog): on still water nearby, for a few seconds, the reflection of",
                            "something standing on the far side that is not there. Drawn on that player's screen only.")
                    .define("reflections", true);
            naughtyOrNice = b.comment("Naughty or nice: every 40 minutes a player plays (two in-game days), Santa looks at what they did, from",
                            "their own game statistics. Good (trading with villagers, winning raids, breeding animals, killing zombies",
                            "and raiders): a present. Bad (killing villagers, traders, golems or pets): no present, and one thing gets",
                            "a step worse for them: how often it comes, its speed or its damage (1x, 1.25x, 1.5x, 2x), or their",
                            "Crucifix's chance (1x, 0.75x, 0.5x). Good: one of those steps is undone too (never once Santa has been FURIOUS).",
                            "Off: no presents, nothing worse, never FURIOUS.")
                    .define("naughtyOrNice", true);
            santaWarningKills = b.comment("Santa is FURIOUS: killing 5 or more innocent animals in a row (with no more than 2 minutes between",
                            "kills) counts every one of them. A warning after this many such kills...")
                    .defineInRange("santaWarningKills", 125, 1, 100000);
            santaFuriousKills = b.comment("...and Santa is FURIOUS after this many: the FogLurker comes every 7.5 minutes, always",
                            "attacks, is 3x as fast and kills in one hit, and the Crucifix never works. No presents, ever again.")
                    .defineInRange("santaFuriousKills", 150, 1, 100000);
            santaFuriousVillagers = b.comment("Santa is also FURIOUS after a player kills this many villagers.")
                    .defineInRange("santaFuriousVillagers", 5, 1, 100000);
            santaRedemptionPoints = b.comment("Good-deed points (trading, raids, breeding, killing monsters) a FURIOUS player must earn to be",
                            "forgiven. The FogLurker's bonus does not count, and each kind of deed counts only so much every 40 minutes.")
                    .defineInRange("santaRedemptionPoints", 100, 1, 100000);
            configRevision = b.comment("Used to update old defaults when the mod is updated. Leave it alone.")
                    .defineInRange("configRevision", 0, 0, 1000);
            b.pop();

            b.push("gemini");
            geminiModel = b.comment("Gemini model used to write the creature's chat messages.",
                            "Set the API key in game with /foglurker setgeminiapikey <key>.")
                    .define("model", "gemini-flash-latest");
            geminiFallbackModels = b.comment("Tried in order if the main model is unavailable.")
                    .defineList("fallbackModels", List.of("gemini-2.5-flash", "gemini-flash-lite-latest"),
                            o -> o instanceof String s && !s.isBlank());
            // (A new name: the old "timeoutSeconds" default of 10 was too short for newer models and would have stayed.)
            geminiTimeoutSeconds = b.comment("How long to wait for one answer from Gemini, in seconds.")
                    .defineInRange("requestTimeoutSeconds", 20, 2, 60);
            b.pop();

            b.push("dev");
            debugCommand = b.comment("Developer tool: /foglurker debugeverything (ops only) checks the server and the client and lists",
                            "what passed and failed in chat. Leave it off on a normal server.")
                    .define("debugCommand", false);
            b.pop();

            b.push("voice");
            maxSnippetsPerPlayer = b.comment("Voice snippets kept per opted-in player (oldest are replaced).")
                    .defineInRange("maxSnippetsPerPlayer", 40, 1, 500);
            recordChance = b.comment("Chance that any one thing an opted-in player says gets saved as a snippet.")
                    .defineInRange("recordChance", 0.35, 0.0, 1.0);
            voiceDistance = b.comment("How far away the creature's stolen voice can be heard.")
                    .defineInRange("voiceDistance", 32, 4, 128);
            showVoiceNoticeOnJoin = b.comment("Tell each player once, on first join, that voice snippets are opt-in.")
                    .define("showVoiceNoticeOnJoin", true);
            voiceCloning = b.comment("Let players turn on voice cloning (/fglurk ADVANCED): with their spoken consent, Google makes a",
                            "copy of their voice (with the Gemini key: needs a paid tier) so the creature can say new things in it.")
                    .define("voiceCloning", true);
            voiceCloneModel = b.comment("Gemini text-to-speech model that makes and speaks voice copies.")
                    .define("voiceCloneModel", "gemini-3.8-flash-tts");
            b.pop();
        }

        public LurkerDifficulty parsedDefaultDifficulty() {
            LurkerDifficulty d = LurkerDifficulty.byId(defaultDifficulty.get());
            return d == null ? LurkerDifficulty.MEDIUM : d;
        }
    }

    public static final class Client {
        public final ConfigSpec.BooleanValue fogEffects;
        public final ConfigSpec.BooleanValue screenEffects;
        public final ConfigSpec.BooleanValue fogOverlay;
        public final ConfigSpec.BooleanValue fogParticles;
        public final ConfigSpec.BooleanValue winterFog;
        public final ConfigSpec.IntValue winterFogStrength;
        public final ConfigSpec.BooleanValue cameraShake;
        public final ConfigSpec.BooleanValue flashes;
        public final ConfigSpec.BooleanValue jumpscareFaces;
        public final ConfigSpec.IntValue scareVolume;
        public final ConfigSpec.IntValue splashChance;
        public final ConfigSpec.BooleanValue candles;
        public final ConfigSpec.BooleanValue reflections;
        public final ConfigSpec.BooleanValue aftermath;
        public final ConfigSpec.ConfigValue<String> seasonalMenu;
        public final ConfigSpec.BooleanValue menuFog;

        Client(ConfigSpec.Builder b) {
            fogEffects = b.comment("Thick fog rolls in while the creature is hunting you.")
                    .define("fogEffects", true);
            screenEffects = b.comment("Camera shake and the dark red flash when it reveals itself, the darkening edges and the",
                            "heartbeat while it hunts you. (The heartbeat on the reveal itself always plays.) The shake also",
                            "follows Minecraft's Distortion Effects slider.")
                    .define("screenEffects", true);
            fogOverlay = b.comment("Also draw the fog as a see-through layer over the screen. This shows even when a shader pack",
                            "or another mod replaces Minecraft's own fog.")
                    .define("fogOverlay", true);
            fogParticles = b.comment("Wisps of fog drifting around you while it hunts you: real fog in the world, which shows",
                            "even with Distant Horizons, Embeddium or a shader pack. Follows Minecraft's Particles setting.")
                    .define("fogParticles", true);
            winterFog = b.comment("Winter fog: a light, pale fog in cold places and in falling snow, coming and going slowly. Only under the",
                            "open sky, and never thicker than the creature's lightest fog. Off with fogEffects off too.")
                    .define("winterFog", true);
            winterFogStrength = b.comment("How thick the winter fog gets, in percent (0 = none, 100 = the most it ever gets).")
                    .defineInRange("winterFogStrength", 100, 0, 100);
            b.comment("Accessibility: each one only changes what you see and hear (nothing about how the creature behaves).")
                    .push("accessibility");
            cameraShake = b.comment("The camera shake and roll when it reveals itself or a jumpscare hits.")
                    .define("cameraShake", true);
            flashes = b.comment("The dark red pulse over the screen when it reveals itself.")
                    .define("flashes", true);
            jumpscareFaces = b.comment("Its face: lunging at the screen in a jumpscare, in a window at night and under the bed.")
                    .define("jumpscareFaces", true);
            scareVolume = b.comment("Volume of all of Fog Lurker's own sounds (screams, whispers, scares), in percent of",
                            "what Minecraft's sliders give them. 100 = unchanged, 0 = silent.")
                    .defineInRange("scareVolume", 100, 0, 100);
            candles = b.comment("Candles near it flicker and go out for a moment (on this screen only: the real candles never change).",
                            "With flashes off they only go out and come back slowly, never flicker.")
                    .define("candles", true);
            reflections = b.comment("The wrong reflection on still water. Off (or with a shader pack) it is never drawn.")
                    .define("reflections", true);
            aftermath = b.comment("After the Crucifix's scene: golden light and a clearer sky when it is banished; a darker sky and",
                            "distorted sounds when it breaks free. Off: neither.")
                    .define("aftermath", true);
            splashChance = b.comment("Chance of a Fog Lurker splash on a fresh title screen, in percent. Zero keeps normal splashes.")
                    .defineInRange("splashChance", 75, 0, 100);
            menuFog = b.comment("Soft mist over the winter background. Also controlled by the Fog button.")
                    .define("menuFog", true);
            seasonalMenu = b.comment("Winter title background: on, off (vanilla), or december (local calendar).")
                    .define("seasonalMenu", "on", com.foglurker.util.SeasonalMenuRule::valid);
            b.pop();
        }
    }
}
