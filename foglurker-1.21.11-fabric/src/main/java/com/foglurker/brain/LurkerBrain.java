package com.foglurker.brain;

import com.foglurker.chat.MimicChat;
import com.foglurker.config.FogLurkerConfig;
import com.foglurker.config.LurkerDifficulty;
import com.foglurker.entity.Disguise;
import com.foglurker.entity.FogLurkerEntity;
import com.foglurker.learning.EntityBehaviorStats;
import com.foglurker.learning.PlayerBehaviorProfile;
import com.foglurker.learning.RecentChat;
import com.foglurker.network.FogPacket;
import com.foglurker.network.ModNetwork;
import com.foglurker.network.ScarePacket;
import com.foglurker.registry.ModSounds;
import com.foglurker.voice.AudioFx;
import com.foglurker.voice.VoiceBridge;
import com.foglurker.voice.VoiceClone;
import com.foglurker.world.FogLurkerSavedData;
import com.foglurker.registry.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Runs one appearance of the Fog Lurker, from the first sighting to the moment it melts back into
 * the fog. Server side only.
 */
public final class LurkerBrain {

    public enum Mode {
        /** Wears another player's face and lures the target into the woods. */
        MIMIC,
        /** Wears the target's own face (used when they are alone). Mirrors what they do. */
        DOPPELGANGER,
        /** Is the target's own dog. Leads them into the woods like a dog that "found something". */
        DOG,
        /** Hides in a herd of cows / sheep / pigs / chickens / wolves, creeping closer. */
        HERD,
        /** Shambles with the zombies at night. */
        ZOMBIE,
        /** True form, far away, just watching. Gone when you look too long or come too close. */
        WATCHER,
        /** True form, creeping closer from hiding spot to hiding spot; drops flat whenever you look. */
        STALKER,
        /**
         * Deathwish, at night: you walk right into it. It greets you by name and promises not to hurt you.
         * Half the time it means it. The other half: "just kidding", "RUN!", a 5 second head start, and
         * one bite kills. Get away and it leaves you alone for 15 minutes.
         */
        NIGHT_MEETING,
        /**
         * Deathwish, at night (rare): a beaten-up stray of a thing, the old crawler all bruised and cut, limps up to you
         * like a hungry dog. Feed it meat. Then the big one is right behind you and the stray runs off in fear.
         */
        STRAY,
        /**
         * The big one, right behind you after the stray. It follows you, close. Sprint, fall more than 5 blocks behind,
         * or hit it, and it comes for you; keep walking calmly and after a while it loses interest.
         */
        FOLLOWER,
        /** The big one at a night meeting (rare): the ground rumbles, it runs in, kicks the old one away and comes for you. */
        KICKER,
        /**
         * Rare, when you go into a lookout tower: the big one is outside, standing up, staring at you. Once it has
         * stared long enough it turns and stomps off into the fog. It never attacks.
         */
        TOWER_GAZER,
        /**
         * Its real shape out in the open, risen up on its hind legs at its normal size, perfectly still, staring at you.
         * Look straight at it (with your own eyes: not from behind or in front of yourself in third person), or let 30
         * seconds go by, and it drops onto all fours and comes for you; the kind that never attacks is simply gone.
         */
        UPRIGHT,
        /**
         * Out wandering, far from home: a pillager patrol on the move. One of them is the creature, the others its
         * puppets, which fall apart into fog when it sheds its skin (see Puppets).
         */
        PATROL
    }

    public enum Phase {
        STALK, APPROACH, GREET, LURE, CLIMAX, LURK, TRANSFORM, ATTACK, FLEE
    }

    private final FogLurkerEntity mob;
    private final Encounter enc;
    private final RandomSource random;
    private Phase phase;
    private int age;
    private int phaseAge;
    private int lifetime;
    private boolean ended;

    private Vec3 woods;
    private String woodsDir = "north";
    /** False where there are no trees at all (a desert): then it never talks about "the woods". */
    private boolean woodsHasTrees = true;
    private double woodsStartDistance = 40;
    @Nullable
    private PlayerBehaviorProfile copiedProfile;
    private EntityBehaviorStats.Stats animalStats;

    // chat
    private final List<String> said = new ArrayList<>();
    private boolean chatInFlight;
    @Nullable
    private String pendingChat;
    private int pendingChatAt;
    @Nullable
    private String heardPending;
    private int replies;
    private int nextChatAt;

    // voice / mannerisms
    private int nextVoiceAt;
    private int crouchSpam;
    private boolean sprintPref;
    private int lastRepath = -100;

    // lure / lurk
    private int stall;
    private int reapproaches;
    private int lookedAt;
    private int idleUntil;
    @Nullable
    private Vec3 wanderTarget;
    private boolean saidArrived;
    @Nullable
    private Vec3 coverSpot;
    private boolean coverSearched;
    /** A watcher picks once how it watches: from cover, standing up taller than the trees, or hanging from a tree. */
    private boolean postureChosen;
    private boolean standTall;
    /** Where it hangs under a branch (where its hitbox goes), or null. */
    @Nullable
    private Vec3 hangSpot;
    /** Chance a watcher hangs from a tree near you (if there is one), and that it stands up tall in the open. */
    public static final double HANG_CHANCE = 0.3;
    public static final double STAND_CHANCE = 0.3;
    @Nullable
    private Vec3 stalkTo;
    @Nullable
    private BlockPos fakeMine;
    /** A watcher leaves when you come this close (smaller when it started at your window or down a tunnel). */
    private double watchFleeDistance = 22;
    private double bestToWoods = Double.MAX_VALUE;
    private int lureStuck;

    // doppelganger mirroring
    private double lastTargetY;
    private boolean lastTargetOnGround;
    private boolean lastTargetSwinging;

    // attack
    private int hits;
    /** This encounter already counted as an escape. */
    private boolean escaped;
    private int attackCooldown;

    // counterplay: soul-fire wards, and whether you are looking at it
    private boolean wasWatched;

    // water: its weakness in the attacking form
    private int waterTicks;
    private int targetWaterTicks;
    /** Where it is struggling to get out of the water to (kept between the once-a-second searches). */
    @Nullable
    private Vec3 waterShore;

    // chasing you up towers and through walls
    private boolean directChase;
    private int pushTicks;
    @Nullable
    private BlockPos breaking;
    private int breakProgress;
    private int breakTotal;
    private double bestAttackDist = Double.MAX_VALUE;
    private int attackStall;

    // stuck detection while closing in
    private double bestApproach = Double.MAX_VALUE;
    private int noProgress;
    private int detours;
    @Nullable
    private Vec3 detour;

    /** Who it is hunting now, when it switched to someone else in the group during an attack. */
    @Nullable
    private UUID huntId;
    /** Most creatures go for the easiest prey in a group; a few stay fixated on their first target. */
    private boolean switchesTargets;
    private int lastSwitch = -1000;
    /** Everyone it has sent fog to, so all of it clears when it leaves. */
    private final java.util.Set<UUID> fogged = new java.util.HashSet<>();

    public LurkerBrain(FogLurkerEntity mob, Encounter enc) {
        this.mob = mob;
        this.enc = enc;
        this.random = mob.getRandom();
        this.switchesTargets = random.nextFloat() < 0.8F;
    }

    /** Tests: make it always (or never) switch to an easier target in a group. */
    public void setSwitchesTargets(boolean on) {
        this.switchesTargets = on;
    }

    public LurkerDifficulty difficulty() {
        return enc.difficulty();
    }

    public Encounter encounter() {
        return enc;
    }

    public Phase phase() {
        return phase;
    }

    public UUID targetId() {
        return huntId != null ? huntId : enc.targetId();
    }

    /** One-line state summary for debugging. */
    public String describe() {
        var nav = mob.getNavigation();
        var path = nav.getPath();
        return phase + " at " + mob.blockPosition().toShortString() + (SpotFinder.isInWaterBody(mob) ? " (in water)" : mob.isInWater() ? " (in spill)" : "")
                + ", path " + (path == null ? "none" : path.isDone() ? "done" : (path.getNextNodeIndex() + "/" + path.getNodeCount()
                + (path.canReach() ? "" : " partial"))) + ", stuck " + noProgress + ", detours " + detours;
    }

    private ServerLevel level() {
        return (ServerLevel) mob.level();
    }

    private MinecraftServer server() {
        return level().getServer();
    }

    @Nullable
    private ServerPlayer target() {
        return server().getPlayerList().getPlayer(targetId());
    }

    @Nullable
    private ServerPlayer copiedPlayer() {
        return enc.copiedId() == null ? null : server().getPlayerList().getPlayer(enc.copiedId());
    }

    // =================================================================== setup

    public void start() {
        FogLurkerSavedData data = FogLurkerSavedData.get(server());
        mob.setDisguise(enc.disguise());
        mob.setVariant(enc.variant());
        switch (enc.mode()) {
            case MIMIC, DOPPELGANGER -> {
                mob.setMimic(enc.copiedId(), enc.copiedName());
                mob.setDisguiseName(enc.copiedName());
                ServerPlayer copied = copiedPlayer();
                if (copied != null) {
                    mob.copyLookOf(copied);
                }
                copiedProfile = enc.copiedId() == null ? null : data.profileOrNull(enc.copiedId());
                holdFavouriteIfEmpty();
            }
            case DOG -> mob.setDisguiseName(enc.dogName());
            default -> mob.setDisguiseName(null);
        }
        animalStats = data.entityStats().get(enc.disguise().learnKey());
        sprintPref = copiedProfile != null ? random.nextFloat() < copiedProfile.sprintRatio : random.nextBoolean();

        ServerPlayer t = target();
        Vec3 origin = t != null ? t.position() : mob.position();
        ServerPlayer copied = copiedPlayer();
        Vec3 avoid = copied != null && copied.level() == mob.level() && copied != t ? copied.position() : null;
        SpotFinder.Woods w = SpotFinder.findWoods(level(), origin, avoid, random);
        woods = w.pos();
        woodsDir = w.direction();
        woodsHasTrees = w.canopy() > 0;
        woodsStartDistance = Math.max(8, origin.distanceTo(woods));

        int maxTicks = FogLurkerConfig.COMMON.encounterMaxMinutes.get() * 60 * 20;
        lifetime = enc.mode() == Mode.WATCHER ? Math.min(maxTicks, 20 * 120) : maxTicks;
        phase = switch (enc.mode()) {
            case MIMIC, DOG, ZOMBIE -> Phase.STALK;
            case NIGHT_MEETING -> Phase.GREET;
            default -> Phase.LURK;
        };
        switch (enc.mode()) {
            case STRAY -> mob.setForm(FogLurkerEntity.FORM_BRUISED);
            case FOLLOWER, KICKER, TOWER_GAZER, UPRIGHT -> mob.setForm(FogLurkerEntity.FORM_BIG);
            default -> mob.setForm(FogLurkerEntity.FORM_BIG); // its real shape, attacking, watching or meeting you
        }
        if (enc.mode() == Mode.STRAY) {
            lifetime = 20 * 150; // (always long enough for the wait, the meal and the big one, whatever encounterMaxMinutes says)
        }
        if (enc.mode() == Mode.TOWER_GAZER) {
            lifetime = Math.min(lifetime, GAZE_MAX + STOMP_TICKS + 40);
        }
        if (enc.mode() == Mode.UPRIGHT && !enc.willAttack()) {
            lifetime = Math.min(lifetime, UPRIGHT_TICKS + 200); // (the kind that only stares: gone after it)
        }
        // Now and then at a night meeting it means "RUN!"... and then something bigger turns up.
        kickScene = enc.mode() == Mode.NIGHT_MEETING && enc.willAttack() && random.nextFloat() < KICK_CHANCE;
        if (kickScene) {
            mob.setForm(FogLurkerEntity.FORM_OLD); // the one the big one kicks away is the old crawler
        }
        nextVoiceAt = 60;
        if (t != null) {
            lastTargetY = t.getY();
            watchFleeDistance = Math.min(22, mob.distanceTo(t) * 0.6);
        }
    }

    /** Among the mobs (shambling with the zombies at night, or walking with a pillager patrol): it acts as one. */
    private boolean withTheMobs() {
        return enc.mode() == Mode.ZOMBIE || enc.mode() == Mode.PATROL;
    }

    private void setPhase(Phase p) {
        if (p == Phase.TRANSFORM && enc.mode() == Mode.PATROL) {
            Puppets.dismiss(level(), mob); // it sheds its skin: the rest of the patrol was never real
        }
        phase = p;
        phaseAge = 0;
        if (p != Phase.LURK) {
            mob.setUpright(false); // (the upright one stands only while it stares: hit, scared off or hunting, it drops)
        }
        kickStartedAt = -1;
        mob.setFlag(FogLurkerEntity.FLAG_GRAZING, false); // a sheep never keeps its head down into the next phase
        mob.setFlag(FogLurkerEntity.FLAG_SITTING, false); // a dog never stays sitting into the next phase
        bestApproach = Double.MAX_VALUE;
        noProgress = 0;
        stall = 0;
        wanderTarget = null;
        if (p != Phase.GREET) {
            mob.setCrouching(false);
            crouchSpam = 0;
        }
        mob.setLying(false);
        mob.setStanding(false); // back on all fours for whatever comes next
        if (p != Phase.LURK) {
            mob.setHanging(false); // (dropping from the branch)
        }
        bestToWoods = Double.MAX_VALUE;
        lureStuck = 0;
        detour = null; // a side-step planned for the old phase must not steer the new one
        detours = 0; // each phase gets its own two tries at walking around an obstacle
        queuedIntent = null; // a line planned for the last phase does not belong in this one
        if (p == Phase.TRANSFORM || p == Phase.ATTACK || p == Phase.FLEE) {
            pendingChat = null; // the mask is off: a line it was still "typing" is never sent
            heardPending = null; // ...nor a reply to something said before
            chatGen++; // ...and one still being written is thrown away when it arrives
        }
        clearFakeMine();
        clearBreaking();
    }

    /** Takes down the crack marks of a block it was digging through, and forgets the progress. */
    private void clearBreaking() {
        if (breaking != null) {
            level().destroyBlockProgress(mob.getId(), breaking, -1);
            breaking = null;
            breakProgress = 0;
        }
    }

    /** Takes down the crack marks of its pretend mining. */
    private void clearFakeMine() {
        if (fakeMine != null) {
            level().destroyBlockProgress(mob.getId() + 1_000_000, fakeMine, -1);
            fakeMine = null;
        }
    }

    // =================================================================== main loop

    /** When it last thought (server tick), or -1 before its first look: see LurkerDirector's frozen-creature check. */
    private long lastTickedAt = -1;

    public long lastTickedAt() {
        return lastTickedAt;
    }

    public void noteTicked(long serverTick) {
        lastTickedAt = serverTick;
    }

    public void tick() {
        if (ended) {
            return;
        }
        lastTickedAt = server().getTickCount();
        boolean switchedBack = false;
        age++;
        phaseAge++;
        ServerPlayer t = target();
        if (huntId != null && (t == null || !t.isAlive() || t.level() != mob.level() || t.isSpectator()
                || t.isCreative() || com.foglurker.world.AfkTracker.isAfk(t))) {
            UUID lost = huntId;
            switchedBack = true;
            if (t == null && phase == Phase.ATTACK && FogLurkerConfig.COMMON.escapeEscalation.get()
                    && !lost.equals(enc.targetId())) { // (its first victim's logout is counted just below)
                // the one it switched to logged out mid-attack: that counts as getting away, for them
                PlayerBehaviorProfile gone = savedData().profile(lost);
                gone.escapes = Math.min(gone.escapes + 1, 10);
                savedData().setDirty();
            }
            huntId = null; // the one it switched to is gone: back to the first target...
            leaveVictim(lost, t);
            t = target();
            if (LurkerDirector.isHuntedByAnother(enc.targetId(), this)
                    || t != null && LurkerDirector.leftAloneTicks(t) > 0) {
                vanish(false); // ...unless another one has them by now (never two at once), or they earned their peace
                return;
            }
        }
        // (Not right after a switch back: that first victim was not being hunted when they left.)
        if (t == null && !switchedBack && (phase == Phase.ATTACK || phase == Phase.TRANSFORM || meetingChase)
                && FogLurkerConfig.COMMON.escapeEscalation.get() && !escaped) {
            // Logged out with its teeth almost in them: that counts as getting away (it comes back angrier),
            // but it is not the night meeting's earned peace.
            escaped = true;
            PlayerBehaviorProfile gone = savedData().profile(targetId());
            gone.escapes = Math.min(gone.escapes + 1, 10);
            savedData().setDirty();
        }
        // Creative counts as gone, like spectator: nothing comes for a player it could never hurt.
        if (t == null || !t.isAlive() || t.level() != mob.level() || t.isSpectator() || t.isCreative()) {
            if (t != null && (t.isSpectator() || t.isCreative())) {
                meetingChase = false; // switching game mode is not outrunning it: no 15-minute pass
            }
            vanish(false);
            return;
        }
        if (com.foglurker.world.AfkTracker.isAfk(t)) {
            // They are away from the keyboard: it leaves them alone. (Not an escape, so no 15-minute pass.)
            meetingChase = false;
            vanish(false);
            return;
        }
        double dist = mob.distanceTo(t);
        if (dist > 128 || (age > lifetime && phase != Phase.TRANSFORM && phase != Phase.ATTACK)) {
            vanish(false);
            return;
        }
        if (attackCooldown > 0) {
            attackCooldown--;
        }
        keepFogAlive(t);
        if (suffersWater()) {
            return;
        }
        deliverChat(t);
        if (queuedIntent != null && heardPending == null && !chatInFlight && pendingChat == null) {
            MimicChat.Intent next = queuedIntent;
            queuedIntent = null;
            say(t, next, null);
        }
        if (heardPending != null && !chatInFlight && pendingChat == null) {
            String heard = heardPending;
            heardPending = null;
            say(t, MimicChat.Intent.REPLY, heard);
        }
        if (enc.mode() == Mode.MIMIC && phase != Phase.TRANSFORM && phase != Phase.ATTACK && realOneWouldSee()) {
            vanish(false); // never get caught standing next to the real one
            return;
        }
        if (enc.mode() == Mode.MIMIC && age % 100 == 0 && mob.getDisguise() == Disguise.PLAYER) {
            ServerPlayer copied = copiedPlayer();
            if (copied != null) {
                mob.copyEquipmentOf(copied); // holds whatever the real one is holding right now
                holdFavouriteIfEmpty();
            }
        }

        if (kicked) {
            kickedAway(t); // sent flying: it lands, and digs itself into the ground
            return;
        }
        boolean bigOne = enc.mode() == Mode.FOLLOWER || enc.mode() == Mode.KICKER;
        if (t.getUUID().equals(enc.targetId()) && phase != Phase.FLEE
                && (enc.mode() == Mode.NIGHT_MEETING && (phase == Phase.GREET || meetingChase) && partner == null
                || bigOne && (phase == Phase.LURK || meetingChase))) {
            meetingHeartbeat(t, bigOne ? mob.distanceTo(t) : dist); // the closer it is, the faster your heart
        } else if (beatGap != 0) {
            beatGap = 0; // its heartbeat stops (running away, after someone else now, or the big one has your heart now)
            if (!(kickScene && partner != null)) {
                sendFog(t); // (not while the big one is coming: its own fog and heartbeat are what you get)
            }
        }
        switch (phase) {
            case STALK -> stalk(t, dist);
            case APPROACH -> approach(t, dist);
            case GREET -> {
                if (enc.mode() == Mode.NIGHT_MEETING) {
                    nightMeeting(t, dist);
                } else {
                    greet(t, dist);
                }
            }
            case LURE -> lure(t, dist);
            case CLIMAX -> climax(t, dist);
            case LURK -> lurk(t, dist);
            case TRANSFORM -> transform(t);
            case ATTACK -> attack(t, dist);
            case FLEE -> flee(t);
        }
        if (!ended && mob.getDisguise() == Disguise.PLAYER) {
            mannerisms(t);
        }
    }

    // =================================================================== phases

    private void stalk(ServerPlayer t, double dist) {
        fog(t, QUIET); // no extra fog: the fog that is always there hides it, so nothing gives it away
        // (Not for the shapes that keep their distance or wander on purpose: for them standing off is not being stuck.
        // Their 90 seconds still run out.)
        if (!(withTheMobs() && keepsItsDistance(mob.getDisguise()))) {
            watchProgress(t, dist);
        }
        if (ended) {
            return; // it gave up on this one (watchProgress)
        }
        double speed = switch (enc.mode()) {
            case DOG -> speedFor(5.0);
            case ZOMBIE, PATROL -> speedFor(2.3);
            default -> sprintPref ? speedFor(5.6) : speedFor(4.3);
        };
        if (withTheMobs()) {
            hostile(t, dist);
            if (phase != Phase.STALK || ended) {
                return; // it revealed itself (or left) the way that mob would
            }
        } else {
            goTo(t, speed);
        }
        if (withTheMobs()) {
            Disguise shape = mob.getDisguise();
            if (shape == Disguise.ENDERMAN || shape == Disguise.CREEPER) {
                if (phaseAge > 20 * 90) {
                    vanish(false);
                }
                return; // they reveal themselves their own way (a stare, a hiss)
            }
            if (phaseAge > 20 * 90) {
                vanish(false); // even standing right next to someone in soul fire or water, it gives up eventually
            } else if (revealDistance(t, dist) < 3.0) {
                if (canAttack(t) && enc.willAttack()) {
                    if (canRevealNow(t)) {
                        setPhase(Phase.TRANSFORM);
                    }
                } else {
                    vanish(false); // gone right before it touches you
                }
            }
            return;
        }
        // A familiar voice calling from somewhere out in the trees, before you can see anyone.
        if (enc.mode() == Mode.MIMIC && dist > 18 && phaseAge % 160 == 60) {
            speak(enc.copiedId(), AudioFx.Style.UNCANNY, false);
        }
        if (dist < 16) {
            setPhase(Phase.APPROACH);
        } else if (phaseAge > 20 * 90) {
            vanish(false);
        }
    }

    private void approach(ServerPlayer t, double dist) {
        fog(t, QUIET); // no extra fog: the fog that is always there hides it, so nothing gives it away
        watchProgress(t, dist);
        if (ended) {
            return;
        }
        if (dist < 10) {
            stare(t);
        }
        double greetDist = enc.mode() == Mode.DOG ? 2.5
                : Mth.clamp((copiedProfile != null ? copiedProfile.friendDistance : 3.5) + 0.5, 2.5, 5.0);
        if (dist <= greetDist) {
            halt();
            setPhase(Phase.GREET);
            return;
        }
        goTo(t, enc.mode() == Mode.DOG ? speedFor(5.0) : speedFor(dist > 8 && sprintPref ? 5.6 : 4.3));
        if (phaseAge > 20 * 30) {
            setPhase(Phase.LURE); // could not reach them; start walking anyway
        }
    }

    private void greet(ServerPlayer t, double dist) {
        fog(t, QUIET); // no extra fog: the fog that is always there hides it, so nothing gives it away
        halt();
        stare(t);
        if (enc.mode() == Mode.DOG) {
            if (phaseAge == 1) {
                mob.playSound(com.foglurker.entity.WolfSounds.whine(), 1.0F, 1.0F);
            }
            float sitChance = copiedProfileOfOwnerDogSit();
            if (phaseAge == 15 && random.nextFloat() < sitChance) {
                mob.setFlag(FogLurkerEntity.FLAG_SITTING, true);
            }
            if (phaseAge == 55) {
                mob.setFlag(FogLurkerEntity.FLAG_SITTING, false);
                mob.playSound(com.foglurker.entity.WolfSounds.ambient(), 1.0F, 1.0F);
            }
            if (phaseAge >= 65) {
                setPhase(Phase.LURE);
            }
            return;
        }
        // Mimic: greet like the real player would.
        if (phaseAge == 1 && (copiedProfile == null ? random.nextBoolean() : copiedProfile.likesCrouchSpam())) {
            crouchSpam = 24 + random.nextInt(24);
        }
        if (phaseAge == 8) {
            say(t, MimicChat.Intent.GREET, null);
        }
        if (phaseAge == 30) {
            speak(enc.copiedId(), AudioFx.Style.NATURAL, false);
        }
        if (phaseAge == 75) {
            say(t, MimicChat.Intent.LURE, null);
        }
        if (phaseAge >= 95) {
            nextChatAt = age + 300 + random.nextInt(200);
            setPhase(Phase.LURE);
        }
    }

    private void lure(ServerPlayer t, double dist) {
        double toWoods = mob.position().distanceTo(woods);
        float progress = (float) Mth.clamp(1.0 - t.position().distanceTo(woods) / woodsStartDistance, 0, 1);
        fog(t, QUIET); // no extra fog: the fog that is always there hides it, so nothing gives it away
        // If the way into the woods is blocked (water, cliffs), wherever it got to becomes "the spot".
        if (toWoods < bestToWoods - 0.5) {
            bestToWoods = toWoods;
            lureStuck = 0;
        } else if (dist <= (enc.mode() == Mode.DOG ? 7.0 : 9.0) + 5) {
            lureStuck++; // they are following but it cannot get closer to the woods
        }
        if (toWoods < 4.0 || lureStuck > 20 * 30) {
            setPhase(Phase.CLIMAX);
            return;
        }
        boolean dog = enc.mode() == Mode.DOG;
        double lead = dog ? 7.0 : 9.0;
        if (dist <= lead + 5) {
            clearFakeMine(); // they came closer: it stopped "mining"
        }
        if (dist <= lead) {
            stall = 0;
            double speed = dog ? speedFor(5.0) : speedFor(dist < 5 && sprintPref ? 5.6 : 4.3);
            goTo(woods, speed);
            if (age % 60 < 12) {
                stare(t); // glance back over the shoulder
            }
            if (!dog && age >= nextChatAt) {
                say(t, MimicChat.Intent.WAIT, null);
                nextChatAt = age + 400 + random.nextInt(400);
            }
        } else if (dist > lead + 5) {
            halt();
            stall++;
            if (!pretendMine(dog ? -1 : stall % 300)) {
                stare(t);
            }
            if (dog) {
                if (stall % 70 == 20) {
                    mob.playSound(random.nextBoolean() ? com.foglurker.entity.WolfSounds.ambient() : com.foglurker.entity.WolfSounds.whine(), 1.0F, 1.0F);
                }
            } else {
                if (stall % 220 == 40) {
                    say(t, stall > 400 ? MimicChat.Intent.IMPATIENT : MimicChat.Intent.WAIT, null);
                }
                if (stall % 260 == 130) {
                    speak(enc.copiedId(), AudioFx.Style.NATURAL, random.nextFloat() < 0.25F);
                }
            }
            if (stall > 20 * 45 && dist > 32) {
                if (reapproaches++ < 2) {
                    setPhase(Phase.STALK); // go and fetch them
                } else {
                    vanish(false);
                }
            }
        } else {
            // Close enough to keep them interested; inch forward.
            stare(t);
            if (age % 40 == 0) {
                goTo(woods, speedFor(dog ? 3.0 : 2.5));
            }
        }
    }

    private void climax(ServerPlayer t, double dist) {
        fog(t, QUIET); // no extra fog: the fog that is always there hides it, so nothing gives it away
        halt();
        boolean mimicking = enc.mode() == Mode.MIMIC;
        if (!(enc.willAttack() && canAttack(t))) {
            stare(t);
            if (mimicking && !saidArrived && phaseAge == 20) {
                saidArrived = true;
                say(t, MimicChat.Intent.ARRIVED, null);
            }
            if (isLookedAtBy(t)) {
                lookedAt++;
            }
            // It was never there.
            if (dist < 5 || (lookedAt > 40 && dist < 12) || phaseAge > 20 * 60) {
                vanish(false);
            }
            return;
        }
        // Stand facing deeper into the woods and let them walk up behind it.
        if (dist > 7) {
            Vec3 deeper = woods.add(woods.subtract(t.position()).normalize().scale(10));
            mob.getLookControl().setLookAt(deeper.x, deeper.y + 1.5, deeper.z);
            if (mimicking && phaseAge % 240 == 30) {
                say(t, MimicChat.Intent.ARRIVED, null);
            }
        } else {
            stare(t);
        }
        double near = revealDistance(t, dist);
        if ((near <= 6 || (phaseAge > 20 * 25 && near < 16)) && canRevealNow(t)) {
            if (mimicking && random.nextFloat() < 0.6F) {
                say(t, MimicChat.Intent.CREEPY, null);
            }
            setPhase(Phase.TRANSFORM);
        } else if (phaseAge > 20 * 70) {
            vanish(false);
        }
    }

    private void lurk(ServerPlayer t, double dist) {
        switch (enc.mode()) {
            case WATCHER -> watcher(t, dist);
            case DOPPELGANGER -> doppelganger(t, dist);
            case STALKER -> stalker(t, dist);
            case STRAY -> stray(t, dist);
            case FOLLOWER -> follower(t, dist);
            case KICKER -> kicker(t, dist);
            case TOWER_GAZER -> towerGazer(t, dist);
            case UPRIGHT -> upright(t, dist);
            default -> herd(t, dist);
        }
    }

    private void watcher(ServerPlayer t, double dist) {
        fog(t, QUIET); // no extra fog: the fog that is always there hides it, so nothing gives it away
        if (!postureChosen) {
            postureChosen = true;
            if (mob.getDisguise() == Disguise.CRAWLER) {
                double roll = mob.getRandom().nextDouble();
                if (roll < HANG_CHANCE) {
                    hangSpot = SpotFinder.findHangSpot(level(), t, FogLurkerEntity.HANGING_HEIGHT, mob.getRandom());
                }
                standTall = hangSpot == null && roll >= HANG_CHANCE && roll < HANG_CHANCE + STAND_CHANCE && mob.roomToStand();
                if (hangSpot != null || standTall) {
                    mob.setForm(FogLurkerEntity.FORM_BIG); // only the big one stands up like that, or hangs in the trees
                }
            }
        }
        if (hangSpot != null) {
            hangFromTree(t, dist);
            return;
        }
        if (standTall) {
            // Out in the open it rises up on its hind legs, taller than the trees, and just stands there, watching.
            halt();
            mob.setLying(false);
            if (!mob.isStanding() && mob.roomToStand()) {
                mob.setStanding(true);
            }
            stare(t);
            watchedFor(t, dist);
            return;
        }
        // It does not stand about in the open: it slinks to tall grass, ferns or a bush and lies down
        // in it like a dog, legs tucked under, only its head and eyes showing.
        if (!coverSearched) {
            coverSearched = true;
            coverSpot = SpotFinder.findCover(level(), mob.blockPosition(), t.position(), 14,
                    Math.min(24, Math.max(watchFleeDistance + 3, dist - 2)));
        }
        boolean goingToCover = coverSpot != null && mob.position().distanceToSqr(coverSpot) > 0.8 && phaseAge < 400;
        if (goingToCover) {
            mob.setLying(false);
            goTo(coverSpot, speedFor(2.6));
        } else {
            halt();
            mob.setLying(mob.getDisguise() == Disguise.CRAWLER);
        }
        stare(t);
        watchedFor(t, dist);
    }

    /** Looked at too long, or come too close: it attacks, or it is gone. */
    private void watchedFor(ServerPlayer t, double dist) {
        if (isLookedAtBy(t)) {
            lookedAt++;
            if (lookedAt == 1) {
                mob.playSound(ModSounds.WHISPER.get(), 1.0F, 0.7F);
            }
        } else if (age % 4 == 0 && lookedAt > 0) {
            lookedAt--; // brief glances spread over minutes do not add up
        }
        if (dist < watchFleeDistance || lookedAt > 30) {
            if (enc.willAttack() && canAttack(t) && canRevealNow(t)) {
                setPhase(Phase.TRANSFORM); // you looked for too long
            } else {
                vanish(false);
            }
        }
    }

    /**
     * Hanging upside down under the leaves or a branch of a tree near you, perfectly still, its neck hanging down. It
     * gets into place only while you are not looking that way. Walk beneath it and it drops on you.
     */
    private void hangFromTree(ServerPlayer t, double dist) {
        if (!mob.isHanging()) {
            if (isLookedAtBy(t) || looksToward(t, hangSpot)) {
                if (phaseAge > 200) {
                    hangSpot = null; // watched the whole time: it watches from cover instead
                }
                return; // it gets up there while nobody is looking
            }
            if (!level().noCollision(mob, net.minecraft.world.phys.AABB.ofSize(hangSpot.add(0, FogLurkerEntity.HANGING_HEIGHT / 2, 0),
                    0.9, FogLurkerEntity.HANGING_HEIGHT, 0.9))) {
                hangSpot = null; // something is in the way now: it watches from cover after all
                return;
            }
            halt();
            hangSince = age;
            lifetime = Math.max(lifetime, age + HANG_TICKS + 40); // (a watcher's two minutes: hanging, it waits three)
            mob.setHanging(true); // (first: growing its hitbox recentres it, so it is moved into place after)
            mob.snapTo(hangSpot.x, hangSpot.y, hangSpot.z, mob.getYRot(), 0F);
        }
        stare(t);
        double flat = Math.hypot(t.getX() - mob.getX(), t.getZ() - mob.getZ());
        if (flat < 3.0 && t.getY() < mob.getY()) {
            dropOn(t);
            return;
        }
        if (isLookedAtBy(t)) {
            if (++lookedAt == 1) {
                mob.playSound(ModSounds.WHISPER.get(), 1.0F, 0.6F);
            }
        } else if (age % 4 == 0 && lookedAt > 0) {
            lookedAt--;
        }
        if (lookedAt > 60 || dist > 48 || age - hangSince > HANG_TICKS) {
            vanish(false); // seen for too long, or they never came near
        }
    }

    /** How long it hangs in the tree waiting for them to walk beneath (three minutes). */
    public static final int HANG_TICKS = 20 * 180;
    /** When it got up into the tree (its age then). */
    private int hangSince;

    /** It lets go of the branch right above them: a scream, a jolt, and then it attacks (or runs). */
    private void dropOn(ServerPlayer t) {
        hangSpot = null;
        mob.setHanging(false);
        mob.playSound(ModSounds.SCREAM.get(), 2.0F, 0.8F);
        ModNetwork.send(t, new ScarePacket(30));
        if (enc.willAttack() && canAttack(t)) {
            huntNow();
        } else {
            setPhase(Phase.FLEE);
        }
    }

    /** Is the player looking toward this point (roughly)? */
    private static boolean looksToward(ServerPlayer p, Vec3 at) {
        Vec3 to = at.subtract(p.getEyePosition());
        double len = to.length();
        return len < 64 && len > 1e-3 && p.getViewVector(1F).dot(to.scale(1 / len)) > 0.8;
    }

    /** /foglurker force hide: it lies low in cover and watches (it never stands up or hangs from a tree). */
    public void lieLow() {
        postureChosen = true;
        standTall = false;
        hangSpot = null;
    }

    /** For the game tests: hang at this spot (its hitbox position) right away. */
    public void hangForTests(Vec3 at) {
        hangAt(at);
    }

    /** Hangs from the tree right away, at this spot (its hitbox position): /foglurker spawn tree-hang. */
    public void hangAt(Vec3 at) {
        hangSince = age;
        lifetime = Math.max(lifetime, age + HANG_TICKS + 40);
        postureChosen = true;
        mob.setForm(FogLurkerEntity.FORM_BIG);
        hangSpot = at;
        mob.setHanging(true);
        mob.snapTo(at.x, at.y, at.z, mob.getYRot(), 0F);
    }

    /** For the game tests: stand up tall right away (if there is room). */
    public void standForTests() {
        postureChosen = true;
        hangSpot = null;
        standTall = true;
        mob.setForm(FogLurkerEntity.FORM_BIG);
        if (mob.roomToStand()) {
            mob.setStanding(true);
        }
    }

    /**
     * Stalking: it creeps closer through cover while you are not looking. The moment you look its
     * way it drops flat into the grass and holds still. Close enough, it either attacks or is gone.
     */
    private void stalker(ServerPlayer t, double dist) {
        fog(t, QUIET); // no extra fog: the fog that is always there hides it, so nothing gives it away
        boolean seen = isWatchedBy(t);
        if (seen) {
            halt();
            mob.setLying(true);
            stare(t);
            if (++lookedAt > 100 && dist < 10) {
                vanish(false); // you stared it down
            }
            return;
        }
        mob.setLying(false);
        lookedAt = Math.max(0, lookedAt - 1);
        boolean arrived = stalkTo != null && mob.position().distanceToSqr(stalkTo) < 2;
        if ((stalkTo == null && phaseAge % 20 == 0) || arrived || phaseAge % 120 == 0) { // never search every tick
            double inner = Math.max(5, dist - 7);
            stalkTo = SpotFinder.findSpawn(level(), t, inner, inner + 4, mob.position().subtract(t.position()), true, true, random);
        }
        if (stalkTo != null) {
            goTo(stalkTo, speedFor(3.2 * difficulty().speedMultiplier()));
        }
        stare(t);
        if (dist < 5) {
            if (enc.willAttack() && canAttack(t) && canRevealNow(t)) {
                mob.playSound(ModSounds.SCREAM.get(), 2.0F, 1.0F);
                ModNetwork.send(t, new ScarePacket(50));
                huntNow();
            } else {
                vanish(false);
            }
        }
    }

    private void doppelganger(ServerPlayer t, double dist) {
        fog(t, QUIET); // no extra fog: the fog that is always there hides it, so nothing gives it away
        stare(t);
        // Mirror them: crouch when they crouch, hold what they hold, swing when they swing. (Never jump when they jump:
        // it only jumps when its path needs it, up a block.)
        mob.setCrouching(t.isShiftKeyDown());
        if (age % 10 == 0) {
            mob.copyEquipmentOf(t);
        }
        if (t.swinging && !lastTargetSwinging) {
            mob.swing(InteractionHand.MAIN_HAND);
        }
        lastTargetY = t.getY();
        lastTargetOnGround = t.onGround();
        lastTargetSwinging = t.swinging;

        if (dist > 40) {
            goTo(t, speedFor(4.3));
        } else if (enc.willAttack() && canAttack(t) && dist > 16 && !isLookedAtBy(t)) {
            goTo(t, speedFor(2.0)); // it means it: it creeps closer whenever you look away
        } else {
            halt();
        }
        if (phaseAge == 100 && random.nextBoolean()) {
            say(t, MimicChat.Intent.CREEPY, null);
        }
        if (age >= nextVoiceAt) {
            speak(enc.targetId(), AudioFx.Style.UNCANNY, false);
        }
        if (dist < 14) {
            if (enc.willAttack() && canAttack(t)) {
                if (canRevealNow(t)) {
                    setPhase(Phase.TRANSFORM);
                }
            } else {
                vanish(false);
            }
        }
    }

    /** When the current wander target was picked. */
    private int wanderSince;

    /** A glance at the player, like the real ones give now and then: it looks at them until this tick. */
    private int glanceUntil;
    /** Until this tick a sheep copy keeps its head down, eating. */
    private int grazeUntil;
    /** The closest an attacking herd copy has got, and when. */
    private double herdBest = Double.MAX_VALUE;
    private int herdProgressAt;
    private int herdAttackTick = -100;

    /**
     * A stolen animal or villager shape behaves like the real one: it wanders a few blocks, stands about, looks around,
     * glances at players only as often as the real ones do (it learns that by watching them), and a sheep eats grass.
     * It never walks straight at anyone: when it means to get close it only lets its wandering drift that way, while
     * nobody is looking.
     */
    private void herd(ServerPlayer t, double dist) {
        fog(t, QUIET); // no extra fog: the fog that is always there hides it, so nothing gives it away
        boolean lookedAtNow = isLookedAtBy(t);
        double walk = speedFor(Mth.clamp(animalStats.moveSpeed, 0.6F, 3.0F));
        behaveLikeTheRealOne(t, dist);
        if (wanderTarget != null) {
            // Reached it, or stuck short of it (a fence): stop trying after 3 s of no path or 20 s in all.
            if (mob.position().distanceToSqr(wanderTarget) < 1.5 || mob.getNavigation().isDone() && age - wanderSince > 60
                    || age - wanderSince > 400) {
                wanderTarget = null;
                float idle = animalStats.idleSeconds * (0.5F + random.nextFloat());
                idleUntil = age + (int) (Mth.clamp(idle, 1.5F, 20F) * 20);
            } else {
                goTo(wanderTarget, walk);
            }
        } else if (age >= idleUntil && age >= grazeUntil) {
            if (random.nextFloat() < animalStats.moveFraction + 0.25F) {
                wanderTarget = herdStep(t, dist, lookedAtNow);
            } else {
                idleUntil = age + 40 + random.nextInt(80);
                if (mob.getDisguise() == Disguise.SHEEP && random.nextInt(3) == 0) {
                    grazeUntil = age + 40; // head down, eating, like a real sheep
                }
            }
            if (wanderTarget != null) {
                BlockPos g = SpotFinder.ground(level(), Mth.floor(wanderTarget.x), Mth.floor(wanderTarget.z), mob.getBlockY());
                wanderSince = age;
                wanderTarget = g == null ? null : Vec3.atBottomCenterOf(g);
                if (wanderTarget == null) {
                    idleUntil = age + 40 + random.nextInt(60); // boxed in: stand a while instead of searching every tick
                }
            }
        }
        if (wanderTarget != null || age >= grazeUntil) {
            mob.setFlag(FogLurkerEntity.FLAG_GRAZING, false);
        } else {
            halt();
            mob.setFlag(FogLurkerEntity.FLAG_GRAZING, true);
        }

        if (enc.willAttack() && canAttack(t)) {
            if (age - herdAttackTick > 2) {
                herdBest = Double.MAX_VALUE; // it could not attack for a while (creative, AFK...): the minute starts again
                herdProgressAt = age;
            }
            herdAttackTick = age;
            if (dist < herdBest - 1) {
                herdBest = dist;
                herdProgressAt = age;
            } else if (age - herdProgressAt > 20 * 60 && dist > 5) {
                // A minute without getting any closer (water or a wall between, or you keep it in sight just out of
                // reach): it gives up rather than standing there for the rest of the visit.
                vanish(false);
                return;
            }
            boolean backTurned = !lookedAtNow && t.getViewVector(1F).dot(mob.position().subtract(t.position()).normalize()) < 0;
            double near = revealDistance(t, dist);
            if ((near < 5 || (near < 10 && backTurned && phaseAge > 20 * 20 && isolated(t))) && canRevealNow(t)) {
                mob.setFlag(FogLurkerEntity.FLAG_GRAZING, false);
                setPhase(Phase.TRANSFORM);
            }
        } else if (dist < 4) {
            mob.setFlag(FogLurkerEntity.FLAG_GRAZING, false);
            mob.playSound(ModSounds.WHISPER.get(), 1.0F, 0.6F);
            setPhase(Phase.FLEE);
        }
    }

    /**
     * Where a stolen animal or villager wanders next: a few blocks in a random direction, like the real ones. It stays
     * with the player (a long way off it drifts back), and when it means to attack, it picks the step that ends nearest
     * them, but only while they are not looking, and never more than a few blocks at a time.
     */
    private Vec3 herdStep(ServerPlayer t, double dist, boolean lookedAt) {
        boolean drift = dist > 28 || enc.willAttack() && canAttack(t) && !lookedAt && random.nextFloat() < 0.45F;
        Vec3 best = null;
        double bestD = Double.MAX_VALUE;
        for (int i = 0; i < (drift ? 4 : 1); i++) {
            double a = random.nextDouble() * Math.PI * 2;
            double r = 2 + random.nextDouble() * 5;
            Vec3 c = mob.position().add(Math.cos(a) * r, 0, Math.sin(a) * r);
            double d = c.distanceToSqr(t.position());
            if (best == null || d < bestD) {
                best = c;
                bestD = d;
            }
        }
        return best;
    }

    /** When a ranged mob shape last picked where to stand. */
    private int strafeSince = -1000;
    /** How long the player has been looking at an enderman shape. */
    private int staredAt;
    /** When a creeper shape hissed (-1: not yet). */
    private int hissedAt = -1;
    /** A ranged shape was still walking in from further than 14 blocks. */
    private boolean wasFar = true;

    /** Hostile shapes that hang back (archers, witches) or wander (endermen) instead of walking straight at you. */
    private static boolean keepsItsDistance(Disguise d) {
        return d == Disguise.SKELETON || d == Disguise.STRAY || d == Disguise.PILLAGER || d == Disguise.WITCH
                || d == Disguise.ENDERMAN;
    }

    /**
     * A stolen hostile shape moves like that mob: zombies and husks walk straight at you, skeletons, strays, pillagers
     * and witches keep their distance and circle you, spiders are quick, a creeper walks up without a sound and hisses
     * before it shows what it really is, and an enderman wanders and only comes for you once you look at it.
     */
    private void hostile(ServerPlayer t, double dist) {
        Disguise d = mob.getDisguise();
        boolean attack = enc.willAttack() && canAttack(t);
        switch (d) {
            case SKELETON, STRAY, PILLAGER, WITCH -> {
                mob.setAggressive(true);
                stare(t);
                // Up close, or after 8 seconds within range, it stops pretending.
                if (attack && (dist < 7 || dist < 14 && phaseAge > 20 * 8) && canRevealNow(t)) {
                    setPhase(Phase.TRANSFORM);
                    return;
                }
                // Keeps 8 to 14 blocks away and side-steps around you, like it is lining up a shot.
                if (dist > 14) {
                    goTo(t, speedFor(2.4));
                    wasFar = true;
                } else if (wasFar) {
                    wasFar = false;
                    halt(); // in range: stop walking at them and hold here
                    strafeSince = age;
                } else if (dist < 7) {
                    Vec3 away = mob.position().subtract(t.position()).multiply(1, 0, 1).normalize();
                    goTo(mob.position().add(away.scale(4)), speedFor(2.8));
                } else if (age - strafeSince > 40) {
                    strafeSince = age;
                    Vec3 to = t.position().subtract(mob.position()).multiply(1, 0, 1).normalize();
                    Vec3 side = new Vec3(-to.z, 0, to.x).scale(random.nextBoolean() ? 3 : -3);
                    goTo(mob.position().add(side), speedFor(2.4));
                }
            }
            case CREEPER -> {
                stare(t);
                if (hissedAt < 0) {
                    goTo(t, speedFor(2.4));
                }
                if (hissedAt < 0 && revealDistance(t, dist) < 3.0) {
                    hissedAt = age;
                    halt();
                    mob.playSound(SoundEvents.CREEPER_PRIMED, 1.0F, 0.5F); // the hiss... and then it is not a creeper
                }
                if (hissedAt >= 0 && age - hissedAt >= 15) {
                    if (attack && canRevealNow(t)) {
                        setPhase(Phase.TRANSFORM);
                    } else if (!attack || age - hissedAt > 60) {
                        vanish(false); // it cannot get at them (water, soul fire): gone instead of hissing forever
                    }
                }
            }
            case ENDERMAN -> {
                // Wanders, ignoring you, until you look at it.
                if (isLookedAtBy(t) && dist < 32) {
                    staredAt++;
                    stare(t);
                    halt();
                    if (staredAt == 10) {
                        mob.playSound(SoundEvents.ENDERMAN_STARE, 1.5F, 1.0F);
                        if (attack && canRevealNow(t)) {
                            setPhase(Phase.TRANSFORM);
                        } else {
                            mob.playSound(SoundEvents.ENDERMAN_TELEPORT, 1.0F, 1.0F);
                            vanish(false);
                        }
                    }
                } else {
                    staredAt = 0;
                    if (wanderTarget == null || mob.getNavigation().isDone() || age - wanderSince > 200) {
                        wanderSince = age;
                        Vec3 step = herdStep(t, dist, false);
                        BlockPos g = SpotFinder.ground(level(), Mth.floor(step.x), Mth.floor(step.z), mob.getBlockY());
                        wanderTarget = g == null ? null : Vec3.atBottomCenterOf(g);
                    }
                    if (wanderTarget != null) {
                        goTo(wanderTarget, speedFor(2.0));
                    }
                }
            }
            case SPIDER -> {
                mob.setAggressive(true);
                stare(t);
                goTo(t, speedFor(3.4));
            }
            default -> { // zombies and husks: straight at you, arms out
                mob.setAggressive(true);
                stare(t);
                goTo(t, speedFor(2.3));
            }
        }
    }

    /** Where it is looking around at, and until when. */
    @Nullable
    private Vec3 lookAround;
    private int lookAroundUntil;

    /**
     * The chance each tick to start a glance, so that with 2-4 s glances it spends the same share of its time looking at
     * players as the real ones it learned from: f / (D (1 - f)) for a share f and a mean glance of D ticks.
     */
    private float glanceChance() {
        float f = Mth.clamp(animalStats.lookAtPlayer, 0F, 0.6F);
        return f / (60F * (1F - f));
    }

    /** Where it is turning its body to while it stands about (null: not turning). */
    @Nullable
    private Float turnTo;

    /** Glances, looking around: what the real animal or villager does with its head. */
    private void behaveLikeTheRealOne(ServerPlayer t, double dist) {
        if (turnTo != null) {
            if (!mob.getNavigation().isDone()) {
                turnTo = null; // walking: it faces where it walks
            } else {
                float yaw = Mth.approachDegrees(mob.getYRot(), turnTo, 9F);
                mob.setYRot(yaw);
                mob.setYBodyRot(yaw);
                if (Math.abs(Mth.wrapDegrees(yaw - turnTo)) < 1F) {
                    turnTo = null;
                }
            }
        }
        if (phaseAge == 1) {
            // It turns up facing wherever, like any animal standing in a field: not towards you.
            float yaw = random.nextFloat() * 360F;
            mob.setYRot(yaw);
            mob.setYBodyRot(yaw);
            mob.setYHeadRot(yaw);
        }
        if (age < glanceUntil) {
            stare(t);
        } else if (dist < 16 && random.nextFloat() < glanceChance()) {
            glanceUntil = age + 40 + random.nextInt(41); // 2 to 4 seconds
        } else if (lookAround != null && age < lookAroundUntil) {
            mob.getLookControl().setLookAt(lookAround.x, lookAround.y, lookAround.z);
        } else if (random.nextInt(80) == 0) {
            double a = random.nextDouble() * Math.PI * 2;
            lookAround = new Vec3(mob.getX() + Math.cos(a) * 6, mob.getEyeY() + (random.nextDouble() - 0.5) * 2,
                    mob.getZ() + Math.sin(a) * 6);
            lookAroundUntil = age + 40 + random.nextInt(40);
            // Standing about, it shuffles round to face where it looks, as real animals do (otherwise its head would
            // drift back to wherever its body happened to point, which could be at you). A bit each tick, below.
            turnTo = (float) Math.toDegrees(a) - 90F;
        }
    }

    private void transform(ServerPlayer t) {
        fog(t, 0.9F);
        halt();
        stare(t);
        if (phaseAge == 1) {
            mob.setFlag(FogLurkerEntity.FLAG_TRANSFORMING, true);
            if (mob.getDisguise() == Disguise.DOG || mob.getDisguise() == Disguise.WOLF) {
                mob.setFlag(FogLurkerEntity.FLAG_ANGRY, true);
                mob.playSound(com.foglurker.entity.WolfSounds.growl(), 1.5F, 0.6F);
            }
            mob.playSound(ModSounds.REVEAL.get(), 2.0F, 1.0F);
            ModNetwork.send(t, new ScarePacket(70));
            UUID voice = enc.mode() == Mode.MIMIC ? enc.copiedId() : enc.targetId();
            nextVoiceAt = age; // the reveal is never silenced by the wait between ordinary lines
            speak(voice, AudioFx.Style.DEMONIC, true);
        }
        if (phaseAge >= 36) {
            mob.setFlag(FogLurkerEntity.FLAG_TRANSFORMING | FogLurkerEntity.FLAG_ANGRY | FogLurkerEntity.FLAG_SITTING, false);
            if (SpotFinder.isInWaterBody(mob)) {
                setPhase(Phase.FLEE); // it never shows its real shape in the water
                return;
            }
            mob.setDisguise(Disguise.CRAWLER);
            mob.clearEquipment();
            mob.setAggressive(true);
            mob.playSound(ModSounds.SCREAM.get(), 2.0F, 1.0F);
            setPhase(canAttack(t) ? Phase.ATTACK : Phase.FLEE);
        }
    }

    /** When a player last hit it (its age in ticks). */
    private long lastStruckAt = -100000;

    /** It lets go of one victim (switching to another, or the one it switched to left): everything about them reset. */
    private void leaveVictim(UUID id, @Nullable ServerPlayer player) {
        LurkerDirector.noteLeft(id); // it left this one: no new creature straight back to them
        clearFogFor(id, player); // their fog lifts (unless another creature is fogging them)
        forgetChatForVictimChange();
        directChase = false; // a straight line that worked for the last victim means nothing for this one
        leftId = id;
        leftAt = age;
        lastSwitch = age;
        windupUntil = age + DEATHWISH_WINDUP; // a new victim gets the same warning before a Deathwish bite
        bestAttackDist = Double.MAX_VALUE;
        attackStall = 0;
        targetWaterTicks = 0;
        clearBreaking(); // the wall it was clawing toward the last victim: no cracks left, no half-dug block
        pushTicks = 0;
    }

    private void attack(ServerPlayer t, double dist) {
        ServerPlayer easier = easierPrey(t, dist);
        if (easier != null) {
            leaveVictim(t.getUUID(), t);
            huntId = easier.getUUID().equals(enc.targetId()) ? null : easier.getUUID(); // (back to its first target: no switch)
            mob.playSound(ModSounds.ATTACK.get(), 1.4F, 0.6F);
            ModNetwork.send(easier, new ScarePacket(40));
            t = easier;
            dist = mob.distanceTo(easier);
        }
        fog(t, 0.85F);
        if (!canAttack(t)) {
            setPhase(Phase.FLEE);
            return;
        }
        mob.setAggressive(true);
        stare(t);
        // Eye contact: look at it and it charges; look away and it slows, so you have to run blind.
        boolean watched = isWatchedBy(t);
        double eye = !FogLurkerConfig.COMMON.eyeContactRule.get() ? 1.0 : watched ? 1.25 : 0.6;
        if (watched && !wasWatched && FogLurkerConfig.COMMON.eyeContactRule.get()) {
            mob.playSound(ModSounds.ATTACK.get(), 1.6F, 0.7F);
        }
        wasWatched = watched;
        double chase = speedFor(7.2 * difficulty().speedMultiplier() * eye);
        boolean targetInWater = SpotFinder.isInOrOnWater(t);
        boolean warded = isWarded(t);
        if (warded || targetInWater) {
            clearBreaking(); // it stopped digging toward you: no cracks left on the wall
        }
        if (warded) {
            // Soul fire: it circles just outside the light and cannot touch you.
            targetWaterTicks++;
            double keep = Wards.radius() + 2.5;
            if (dist < keep - 1) {
                Vec3 away = mob.position().subtract(t.position()).multiply(1, 0, 1);
                away = away.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : away.normalize();
                goTo(t.position().add(away.scale(keep + 1)), chase);
            } else if (dist > keep + 2) {
                goTo(t, chase);
            } else {
                halt();
            }
        } else if (targetInWater) {
            // It cannot follow you into water. It paces the closest shore and screams.
            targetWaterTicks++;
            // (Once a second, or every 5 ticks once it got there: no shore at all would otherwise mean a search every tick.)
            if (age - lastRepath >= 20 || mob.getNavigation().isDone() && age - lastRepath >= 5) {
                lastRepath = age;
                Vec3 shore = SpotFinder.nearestDryGround(level(), t.position(), mob.position(), 12);
                if (shore != null) {
                    mob.getNavigation().moveTo(shore.x, shore.y, shore.z, chase);
                } else {
                    halt();
                }
            }
        } else {
            targetWaterTicks = 0;
            chase(t, chase);
            dig(t);
        }
        if (warded || targetInWater) {
            if (targetWaterTicks % 100 == 20) {
                mob.playSound(ModSounds.SCREAM.get(), 1.5F, 0.7F);
            }
            if (targetWaterTicks > 20 * 20) {
                noteEscape(t);
                vanish(false); // it gives up... this time
                return;
            }
        }
        if (age % 30 == 0 && !meetingChase) { // (the night meeting's chase has its own heartbeat, faster as it gets closer)
            mob.playSound(ModSounds.HEARTBEAT.get(), 1.0F, 1.2F);
        }
        // Deathwish bites kill in one hit, so it always announces itself first: a screech, then 1.5 s.
        // (A night-meeting chase already gave a "RUN!" and a 5 second head start instead; but if you hit it
        // during the greeting and it lunges, that warning never came, so it still screeches and winds up.)
        boolean warned = meetingChase;
        boolean windingUp = !warned && difficulty() == LurkerDifficulty.DEATHWISH
                && (phaseAge < DEATHWISH_WINDUP || age < windupUntil);
        if (!warned && difficulty() == LurkerDifficulty.DEATHWISH && (phaseAge == 1 || age == windupUntil - DEATHWISH_WINDUP + 1)) {
            mob.playSound(ModSounds.SCREAM.get(), 2.0F, 0.55F);
        }
        // Claws still reach you from the shore if you only waded in.
        double reach = mob.isBig() ? 2.7 : 2.3; // (the big one's jaw is longer)
        double reachSqr = reach * reach;
        if (!warded && !windingUp && mob.distanceToSqr(t) <= reachSqr && attackCooldown == 0 && mob.canAttackNow() && mob.hasLineOfSight(t)
                && !Wards.isWarded(t)) { // (checked fresh: it never bites anyone who has just stepped into a ward)
            // Raised and facing it. (Vanilla checks the shield before damage immunity, so a raised, facing shield
            // is what stopped the bite.)
            net.minecraft.world.item.ItemStack shield = t.getItemBlockingWith();
            var blocks = shield == null ? null : shield.get(net.minecraft.core.component.DataComponents.BLOCKS_ATTACKS);
            boolean shielded = blocks != null && blocks.resolveBlockedDamage(mob.damageSources().mobAttack(mob), 1F,
                    facingAngle(t, mob)) > 0F;
            boolean bit = mob.doHurtTarget(level(), t);
            if (!bit && shielded) {
                // Teeth on a raised shield: it wrenches the shield aside like an axe does (5 s), so a shield buys
                // one bite, not a whole fight.
                blocks.disable(level(), t, 5F, shield);
            }
            if (bit) {
                hits++;
                escaped = false;
                PlayerBehaviorProfile caught = savedData().profile(t.getUUID());
                if (caught.escapes != 0) {
                    caught.escapes = 0; // it got you: the grudge is settled
                    savedData().setDirty();
                }
            }
            // 3 s / 2.5 s / 2 s / 1.75 s / 1.5 s between hits depending on the mode.
            attackCooldown = difficulty().attackCooldownTicks();
        }
        if (dist < bestAttackDist - 0.5) {
            bestAttackDist = dist;
            attackStall = 0;
        } else if (breaking == null && !warded && !targetInWater && dist > 3.0) {
            attackStall++; // (right next to you it is fighting, not stuck)
        }
        // While you are fighting it (you hit it in the last 90 s) it stands its ground: it does not run off after its
        // last bite, and the hunt is not cut short.
        boolean fighting = age - lastStruckAt < 20 * 90;
        if (hits >= difficulty().maxHitsPerEncounter() && !fighting) {
            setPhase(Phase.FLEE);
        } else if (phaseAge > 20 * (fighting ? 300 : 120) || attackStall > 20 * 90 || dist > 48) {
            vanish(false); // a long hunt, or a minute and a half without getting any closer
        }
    }

    /**
     * Normal pathfinding when it can reach you. When it cannot (you towered up, dug down, or walled
     * yourself in) and you are close, it heads straight for you: walls and towers get climbed, holes
     * get dropped into, and {@link #dig} handles the rest.
     */
    private void chase(ServerPlayer t, double speed) {
        // Every 5 ticks (20 while heading straight in). Never every tick: a target behind a wall leaves the path
        // "done" at once, and a full path search each tick is expensive. In between it walks straight at you.
        int every = directChase ? 20 : 5;
        if (age - lastRepath >= every) {
            lastRepath = age;
            boolean pathed = mob.getNavigation().moveTo(t, speed);
            var path = mob.getNavigation().getPath();
            boolean unreachable = !pathed || path == null || !path.canReach();
            double horizontal = Math.sqrt(Mth.square(t.getX() - mob.getX()) + Mth.square(t.getZ() - mob.getZ()));
            directChase = unreachable && horizontal < 6;
            if (directChase || !pathed) {
                mob.getNavigation().stop();
            }
        }
        // (A straight line never walks it into a body of water.)
        if ((directChase || mob.getNavigation().isDone()) && !SpotFinder.stepEntersWaterBody(level(), mob, t.position())) {
            mob.getMoveControl().setWantedPosition(t.getX(), t.getY(), t.getZ(), speed);
        }
    }

    /** It climbs a column of poured water only while it is attacking someone above it. */
    public boolean wantsClimbSpill() {
        if (ended || phase != Phase.ATTACK) {
            return false;
        }
        ServerPlayer t = target();
        return t != null && t.getY() > mob.getY() + 1.0;
    }

    /** Breaks whatever stands between it and you, except protected blocks (deepslate, obsidian, bedrock...). */
    private void dig(ServerPlayer t) {
        if (!FogLurkerConfig.COMMON.breakBlocks.get() || !level().getGameRules().get(net.minecraft.world.level.gamerules.GameRules.MOB_GRIEFING)) {
            clearBreaking(); // switched off mid-dig: no cracks left behind
            return;
        }
        ServerLevel level = level();
        if (breaking != null) {
            BlockState state = level.getBlockState(breaking);
            if (state.isAir() || mob.distanceToSqr(Vec3.atCenterOf(breaking)) > 3.5 * 3.5 || !canBreak(breaking)) {
                level.destroyBlockProgress(mob.getId(), breaking, -1);
                breaking = null;
                return;
            }
            breakProgress++;
            mob.getLookControl().setLookAt(Vec3.atCenterOf(breaking));
            if (breakProgress % 5 == 0) {
                mob.swing(InteractionHand.MAIN_HAND);
                level.playSound(null, breaking, state.getSoundType().getHitSound(), SoundSource.HOSTILE, 1.0F, 0.6F);
            }
            int stage = Math.min(9, breakProgress * 10 / breakTotal);
            if (breakProgress == 1 || stage != Math.min(9, (breakProgress - 1) * 10 / breakTotal)) {
                level.destroyBlockProgress(mob.getId(), breaking, stage); // only when the crack grows (it goes to every player)
            }
            if (breakProgress >= breakTotal) {
                level.destroyBlockProgress(mob.getId(), breaking, -1);
                level.destroyBlock(breaking, true, mob);
                breaking = null;
                pushTicks = 0;
                attackStall = 0;
            }
            return;
        }
        // Pressing against something without managing to climb it (a ceiling stops the climb).
        boolean pushing = mob.horizontalCollision && Math.abs(mob.getDeltaMovement().y) < 0.03;
        pushTicks = pushing ? pushTicks + 1 : Math.max(0, pushTicks - 1);
        double dy = t.getY() - mob.getY();
        double horizontal = Math.sqrt(Mth.square(t.getX() - mob.getX()) + Mth.square(t.getZ() - mob.getZ()));
        BlockPos feet = mob.blockPosition();
        BlockPos pick = null;
        boolean stalled = attackStall > 40 && !mob.isClimbing();
        if (dy < -1.5 && mob.onGround() && (horizontal < 1.5 || stalled && horizontal < 3)) {
            pick = solid(feet.below()) ? feet.below() : null;          // you are under it: dig down
        } else if (dy > 1.5 && !mob.isClimbing() && (horizontal < 1.5 || stalled && horizontal < 3)) {
            pick = solid(feet.above(2)) ? feet.above(2) : null;        // you are above a ceiling: dig up
        }
        if (pick == null && (pushTicks > 20 || stalled)) {
            Direction dir = Direction.getApproximateNearest(t.getX() - mob.getX(), 0, t.getZ() - mob.getZ());
            BlockPos front = feet.relative(dir);
            // tunnel two high toward you, or down at an angle if you are below
            pick = solid(front.above()) ? front.above() : solid(front) ? front
                    : dy < -1 && solid(front.below()) ? front.below() : null;
        }
        if (pick != null && canBreak(pick)) {
            float hardness = level.getBlockState(pick).getDestroySpeed(level, pick);
            breaking = pick;
            breakProgress = 0;
            int ticks = (int) Mth.clamp(6 + hardness * 6, 6, 60);
            // Anything past 1 s goes twice as fast: dirt 0.45 s, stone 0.75 s, planks 0.9 s, iron 1.4 s, at most 2 s.
            breakTotal = ticks > 20 ? 20 + (ticks - 20) / 2 : ticks;
        }
    }

    private boolean solid(BlockPos pos) {
        BlockState s = level().getBlockState(pos);
        return !s.isAir() && !s.getCollisionShape(level(), pos).isEmpty();
    }

    /** The last block a claim mod would not let it break, and until when that answer is kept. */
    @org.jetbrains.annotations.Nullable
    private BlockPos claimRefusedAt;
    private int claimRefusedUntil;

    /** Lava, or water that is part of a body of water (a poured bucket is not a reason to stop digging). */
    private static boolean blocksDiggingFluid(ServerLevel level, BlockPos pos) {
        net.minecraft.world.level.material.FluidState fluid = level.getFluidState(pos);
        return !fluid.isEmpty() && (!fluid.is(net.minecraft.tags.FluidTags.WATER) || SpotFinder.isWaterBodyBlock(level, pos));
    }

    /** Never deepslate/obsidian/bedrock (tag), nothing as hard as obsidian, nothing holding items or data. */
    public boolean canBreak(BlockPos pos) {
        ServerLevel level = level();
        BlockState s = level.getBlockState(pos);
        if (s.isAir() || s.is(ModTags.UNBREAKABLE) || s.getCollisionShape(level, pos).isEmpty() || blocksDiggingFluid(level, pos)) {
            return false;
        }
        for (Direction d : Direction.values()) {
            if (blocksDiggingFluid(level, pos.relative(d))) {
                return false; // breaking it would let lava or water pour in on you
            }
        }
        float hardness = s.getDestroySpeed(level, pos);
        if (hardness < 0 || hardness >= 50.0F || level.getBlockEntity(pos) != null) {
            return false;
        }
        if (s.is(net.minecraft.tags.BlockTags.WITHER_IMMUNE)) {
            return false;
        }
        // Claim and protection mods get their say: the same block-break check a player would cause, from a fake
        // player (which claim mods keep out of claims), as the torch haunting does. A refusal is remembered for 2 s,
        // so pressing against a claimed wall does not ask them again every tick.
        if (pos.equals(claimRefusedAt) && mob.tickCount < claimRefusedUntil) {
            return false;
        }
        boolean allowed = net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents.BEFORE.invoker().beforeBlockBreak(level,
                net.fabricmc.fabric.api.entity.FakePlayer.get(level), pos, s, level.getBlockEntity(pos));
        if (!allowed) {
            claimRefusedAt = pos.immutable();
            claimRefusedUntil = mob.tickCount + 40;
        }
        return allowed;
    }

    /** How far round from where the player faces the creature is (radians), as the shield check measures it. */
    private static double facingAngle(net.minecraft.world.entity.LivingEntity t, Entity from) {
        Vec3 view = t.calculateViewVector(0F, t.getYHeadRot());
        Vec3 to = from.position().subtract(t.position());
        to = new Vec3(to.x, 0, to.z).normalize();
        return Math.acos(Math.max(-1, Math.min(1, to.dot(view))));
    }

    private FogLurkerSavedData savedData() {
        return FogLurkerSavedData.get(server());
    }

    // ------------------------------------------------------------------ the night meeting (Deathwish)

    public static final int MEETING_HELLO = 20;
    public static final int MEETING_DONT_RUN = 70;
    public static final int MEETING_WONT_HURT = 120;
    public static final int MEETING_KIDDING = 170;
    public static final int MEETING_RUN = 200;
    /** "RUN!" ... and 5 seconds later it comes. */
    public static final int MEETING_CHASE = MEETING_RUN + 100;
    /** If it meant it, it leaves this long after its last word. */
    public static final int MEETING_LEAVE = 220;
    /** How long you are left alone after getting away from the chase. */
    public static final long MEETING_IMMUNITY_TICKS = 15L * 60 * 20;
    /** The chase has started (so getting away from it counts). */
    private boolean meetingChase;

    /** The meeting's lines already said (a bit per line), so each is said once even if a tick was skipped. */
    private int meetingSaid;

    /** True once: the first tick at or after {@code at} in the meeting. */
    private boolean due(int at) {
        int bit = switch (at) {
            case MEETING_HELLO -> 1;
            case MEETING_DONT_RUN -> 2;
            case MEETING_WONT_HURT -> 4;
            case MEETING_KIDDING -> 8;
            default -> 16;
        };
        if (phaseAge >= at && (meetingSaid & bit) == 0) {
            meetingSaid |= bit;
            return true;
        }
        return false;
    }

    private void nightMeeting(ServerPlayer t, double dist) {
        if (!(kickScene && partner != null)) {
            fog(t, 0.6F);
        }
        halt();
        mob.setLying(false);
        stare(t);
        if (due(MEETING_HELLO)) {
            meetingSay("hello " + t.getGameProfile().name());
        } else if (due(MEETING_DONT_RUN)) {
            meetingSay("please dont run");
        } else if (due(MEETING_WONT_HURT)) {
            meetingSay("i will not hurt you");
        }
        if (!enc.willAttack() || !canAttack(t)) {
            if (phaseAge >= MEETING_LEAVE) {
                meetingChase = false; // (e.g. switched to Peaceful after "RUN!": nobody outran anything)
                vanish(false); // it meant it this time
            }
            return;
        }
        if (kickScene && (meetingSaid & 16) != 0) {
            if (kickWait(t)) {
                return; // it never comes: something bigger is on its way
            }
        }
        if (due(MEETING_KIDDING)) {
            meetingSay("just kidding");
        } else if (due(MEETING_RUN)) {
            meetingSay("RUN!");
            meetingChase = true; // from here on, getting away (outrunning it, a bell, a scare burst) earns the peace
            t.displayClientMessage(Component.literal("RUN!").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD), true);
            mob.playSound(ModSounds.SCREAM.get(), 2.0F, 0.6F);
            ModNetwork.send(t, new ScarePacket(60));
        } else if (phaseAge >= MEETING_CHASE) {
            huntNow(); // 5 seconds are up
        }
    }

    // ------------------------------------------------------------------ the stray, the big one, and the kick (Deathwish rarities)

    /** Chance a night meeting that ends in "RUN!" turns into the big one kicking the old one away. */
    public static final float KICK_CHANCE = 0.2F;
    /** Ticks after "RUN!" when the ground starts rumbling (inside the 5 second head start, before it would come). */
    public static final int KICK_RUMBLE = 30;
    /** How far behind you the big one may fall before it stops following and comes for you. */
    public static final double FOLLOW_LEASH = 5.0;
    /** How long the big one follows you before it loses interest (if you never ran). */
    public static final int FOLLOW_TICKS = 20 * 45;
    /** Ticks the stray waits to be fed before the big one comes anyway. */
    public static final int STRAY_WAIT = 20 * 60;
    /** Ticks it lies there content after eating before the big one is behind you. */
    public static final int STRAY_CONTENT = 100;

    /** The other creature in the scene: the stray's or the old one's big one, or the big one's old one. */
    @Nullable
    private FogLurkerEntity partner;
    /** This night meeting ends with the big one kicking it away. */
    private boolean kickScene;
    /** The ground has started rumbling (the big one was sent for). */
    private boolean rumbled;
    /** The old one was kicked: it flies, lands and is gone. */
    private boolean kicked;
    private int kickedAt;
    /** The stray: when it was fed (or gave up waiting), or -1. */
    private int fedAt = -1;
    private int timesFed;
    private boolean hungryHinted;
    private boolean strayRunsOff;
    private int strayFleeAt = -1;
    private int farTicks;

    /** Tests and /foglurker force meet-kick: this night meeting ends with the kick (if it attacks at all). */
    public void forceKickScene(boolean on) {
        this.kickScene = on && enc.mode() == Mode.NIGHT_MEETING && enc.willAttack();
        mob.setForm(kickScene ? FogLurkerEntity.FORM_OLD : FogLurkerEntity.FORM_BIG);
    }

    public boolean isKickScene() {
        return kickScene;
    }

    public boolean wasKicked() {
        return kicked;
    }

    public int timesFed() {
        return timesFed;
    }

    @Nullable
    public FogLurkerEntity partner() {
        return partner;
    }

    /** True for meat a dog would eat (rotten flesh too). */
    public static boolean isMeat(ItemStack stack) {
        return stack.is(net.minecraft.tags.ItemTags.MEAT);
    }

    /** The stray: limps up to you like a hungry dog, lies down at your feet. Feed it, and then... */
    private void stray(ServerPlayer t, double dist) {
        fog(t, QUIET);
        if (strayRunsOff || partner != null) {
            strayFlees(t);
            return;
        }
        stare(t);
        if (fedAt < 0) {
            if (dist > 3.2) {
                mob.setLying(false);
                goTo(t, speedFor(dist > 10 ? 2.6 : 1.5)); // limping
            } else {
                halt();
                mob.setLying(true);
            }
            if (phaseAge % 90 == 30) {
                mob.playSound(SoundEvents.WOLF_SOUNDS.get(net.minecraft.world.entity.animal.wolf.WolfSoundVariants.SoundSet.CLASSIC).whineSound().value(), 0.9F, 0.55F);
            }
            if (!hungryHinted && dist < 7) {
                hungryHinted = true;
                t.displayClientMessage(Component.literal("It looks hungry.").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC), true);
            }
            if (phaseAge > STRAY_WAIT) {
                fedAt = age; // nobody fed it: the big one comes anyway
            }
            return;
        }
        halt();
        mob.setLying(true);
        if (age - fedAt >= STRAY_CONTENT) {
            partner = LurkerDirector.spawnBigBehind(t, mob);
            if (partner == null) {
                vanish(false); // nowhere for it to appear: the stray just slinks off
                return;
            }
            mob.setLying(false);
            mob.playSound(SoundEvents.WOLF_SOUNDS.get(net.minecraft.world.entity.animal.wolf.WolfSoundVariants.SoundSet.CLASSIC).whineSound().value(), 1.4F, 1.3F); // a frightened whimper
            mob.playSound(ModSounds.HURT.get(), 1.0F, 1.4F);
        }
    }

    /** Feeding the stray: it eats out of your hand. */
    private boolean feed(ServerPlayer player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!isMeat(stack) || strayRunsOff || partner != null || phase != Phase.LURK
                || !player.getUUID().equals(enc.targetId())) {
            return false; // (only the one it came to, and not once it is running off)
        }
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        timesFed++;
        if (fedAt < 0) {
            fedAt = age;
        }
        halt();
        mob.setLying(true);
        mob.playSound(SoundEvents.GENERIC_EAT.value(), 1.0F, 0.7F);
        mob.playSound(SoundEvents.WOLF_SOUNDS.get(net.minecraft.world.entity.animal.wolf.WolfSoundVariants.SoundSet.CLASSIC).pantSound().value(), 0.8F, 0.6F);
        level().sendParticles(ParticleTypes.HEART, mob.getX(), mob.getY() + 0.9, mob.getZ(), 4, 0.4, 0.2, 0.4, 0.0);
        level().sendParticles(new net.minecraft.core.particles.ItemParticleOption(ParticleTypes.ITEM, stack.isEmpty()
                        ? new ItemStack(Items.BEEF) : stack.copyWithCount(1)),
                mob.getX(), mob.getY() + 0.6, mob.getZ(), 8, 0.2, 0.1, 0.2, 0.05);
        return true;
    }

    /** It runs off in fear (from the big one, or from you after you hit it) and is gone. */
    private void strayFlees(ServerPlayer t) {
        if (strayFleeAt < 0) {
            strayFleeAt = age;
        }
        mob.setLying(false);
        Vec3 from = partner != null && !partner.isRemoved() ? partner.position() : t.position();
        Vec3 away = mob.position().subtract(from).multiply(1, 0, 1);
        away = away.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : away.normalize();
        goTo(mob.position().add(away.scale(20)), speedFor(9.0));
        if (age % 12 == 0) {
            mob.playSound(SoundEvents.WOLF_SOUNDS.get(net.minecraft.world.entity.animal.wolf.WolfSoundVariants.SoundSet.CLASSIC).whineSound().value(), 1.0F, 1.5F);
        }
        if (age - strayFleeAt > 80 || age - strayFleeAt > 25 && !SpotFinder.canSee(t, mob.getEyePosition())) {
            vanish(false);
        }
    }

    /** Behind you, it waits this long: keep perfectly still (and do not look) and it leaves you alone. */
    public static final int STILL_TICKS = 20 * 10;
    /** Once you notice it, it stares at you this long before it sinks down, smaller. */
    public static final int NOTICE_STARE = 20 * 3;
    /** Sunk down and you still have not run: after this long it charges anyway. */
    public static final int CHARGE_TICKS = 20 * 15;
    /** Moving this far (blocks) counts as moving. */
    public static final double STILL_MOVE = 0.5;
    /** Where you stood when it came up behind you. */
    @Nullable
    private Vec3 stillFrom;
    /** When you turned to face it or moved (-1: not yet), and when it sank down smaller (-1: not yet). */
    private int noticedAt = -1;
    private int shrankAt = -1;
    /** How far you may get from it before it comes (5 blocks, or a little more if it turned up further away). */
    private double leash = FOLLOW_LEASH;

    public boolean noticed() {
        return noticedAt >= 0;
    }

    public boolean shrank() {
        return shrankAt >= 0;
    }

    /**
     * The big one, right behind you, standing up and perfectly still: it only turns its head to stare. Keep still and
     * do not look for 10 seconds and it leaves you alone. Turn round to face it, or move half a block, and it has
     * noticed you: it stares a few seconds, sinks down smaller, and then runs at you if you run (or get more than 5
     * blocks away), or after 15 seconds anyway. Hitting it sets it off at once (see onHurtBy).
     */
    private void follower(ServerPlayer t, double dist) {
        fog(t, 0.5F);
        halt();
        stare(t);
        if (phaseAge == 1 || stillFrom == null) {
            stillFrom = t.position();
            leash = Math.max(FOLLOW_LEASH, dist + 0.75);
            if (mob.roomToStand()) {
                mob.setStanding(true); // you would turn around and it would be towering over you
            }
            mob.playSound(ModSounds.WHISPER.get(), 1.6F, 0.45F);
            t.displayClientMessage(Component.literal("Dont move, Dont even look. Just stay still.")
                    .withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC), true);
            return;
        }
        boolean canHunt = enc.willAttack() && canAttack(t);
        if (noticedAt < 0) {
            // (Across the ground only: jumping on the spot, stepping up or bobbing in water is not walking away.)
            boolean moved = Math.hypot(t.getX() - stillFrom.x, t.getZ() - stillFrom.z) >= STILL_MOVE;
            if (moved || facesIt(t)) {
                noticedAt = age; // it saw that
                mob.playSound(ModSounds.WHISPER.get(), 1.4F, 0.4F);
                ModNetwork.send(t, new ScarePacket(10));
            } else if (phaseAge >= STILL_TICKS) {
                vanish(false); // you kept still: it leaves you alone
            }
            return;
        }
        if (shrankAt < 0) {
            if (age - noticedAt >= NOTICE_STARE) {
                shrankAt = age;
                mob.setStanding(false); // it sinks down, smaller, onto all fours
                mob.playSound(SoundEvents.RAVAGER_STEP, 1.5F, 0.4F);
            }
            return;
        }
        // Smaller now, still, staring. Run, or get more than 5 blocks away, and it comes; or after 15 seconds anyway.
        farTicks = Math.hypot(t.getX() - mob.getX(), t.getZ() - mob.getZ()) > leash ? farTicks + 1 : 0;
        if (t.isSprinting() || farTicks > 10 || age - shrankAt >= CHARGE_TICKS) {
            if (canHunt) {
                bigChase(t);
            } else if (age - shrankAt >= CHARGE_TICKS) {
                vanish(false); // (Peaceful, Creative: it cannot come for them)
            }
        }
    }

    /** Has the player turned round to face it (roughly: within about 50 degrees, looking its way)? */
    private boolean facesIt(ServerPlayer t) {
        Vec3 to = mob.position().subtract(t.position()).multiply(1, 0, 1);
        Vec3 look = t.getViewVector(1F).multiply(1, 0, 1);
        if (to.lengthSqr() < 1e-4) {
            return true; // right on top of it
        }
        if (look.lengthSqr() < 1e-4) {
            return false; // looking straight down at your feet (or up at the sky) is not turning round
        }
        return look.normalize().dot(to.normalize()) > 0.65;
    }

    /** Night meeting with the kick: after "RUN!" it never comes. The ground rumbles, it looks to its right, confused. */
    private boolean kickWait(ServerPlayer t) {
        int since = phaseAge - MEETING_RUN;
        if (since < KICK_RUMBLE) {
            return true; // standing there after its "RUN!"
        }
        if (!rumbled) {
            rumbled = true;
            t.displayClientMessage(Component.literal("The ground is rumbling").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC), true);
            ModNetwork.send(t, new ScarePacket(80));
            mob.playSound(SoundEvents.WARDEN_DIG, 2.0F, 0.5F);
            Vec3 right = rightOf(t);
            for (double d : new double[]{18, 14, 22, 10}) {
                Vec3 at = mob.position().add(right.scale(d));
                BlockPos g = SpotFinder.ground(level(), Mth.floor(at.x), Mth.floor(at.z), mob.getBlockY());
                if (g != null && Math.abs(g.getY() - mob.getY()) <= 6 && SpotFinder.isDry(level(), g)) {
                    partner = LurkerDirector.spawnPartner(t, mob, Mode.KICKER, Vec3.atBottomCenterOf(g));
                    if (partner != null) {
                        break;
                    }
                }
            }
            if (partner == null) {
                kickScene = false; // nothing could come from there: the chase goes on as usual
                return false;
            }
        }
        if (partner == null || partner.isRemoved() || partner.brain() == null || partner.brain().isEnded()) {
            kickScene = false; // the big one never made it: the chase goes on as usual (with its heartbeat)
            partner = null;
            return false;
        }
        if (partner.brain() != null && partner.brain().phase() != Phase.LURK) {
            // The big one went for them already (they hit it) or was driven off: the old one slinks away. It was
            // never really chasing, so this is no escape and no 15 minutes of peace.
            meetingChase = false;
            vanish(false);
            return true;
        }
        // Confused: it stops, turns its head to its right, toward the rumbling.
        halt();
        fogLevel = 0F; // (the big one keeps the fog and your heartbeat now: two senders would fight over it)
        Vec3 look = partner.position();
        mob.getLookControl().setLookAt(look.x, mob.getEyeY(), look.z, 40F, 40F);
        if (since % 12 == 0) {
            mob.playSound(SoundEvents.RAVAGER_STEP, 2.0F, 0.4F);
        }
        if (since % 20 == 6) {
            mob.playSound(SoundEvents.WARDEN_DIG, 1.4F, 0.5F + random.nextFloat() * 0.1F);
        }
        return true;
    }

    /** To the old one's right, as it faces you. */
    private Vec3 rightOf(ServerPlayer t) {
        Vec3 f = t.position().subtract(mob.position()).multiply(1, 0, 1);
        f = f.lengthSqr() < 1e-4 ? Vec3.directionFromRotation(0, mob.getYRot()) : f.normalize();
        return new Vec3(-f.z, 0, f.x);
    }

    /** When the big one's kick started (its phase age), or -1. */
    private int kickStartedAt = -1;

    /**
     * The big one comes in upright, taller than the trees (on all fours only where there is no room), stomping, and
     * kicks the old one away: its leg draws back and swings through, and the old one goes flying. Then it comes for you.
     */
    private void kicker(ServerPlayer t, double dist) {
        fog(t, 0.6F);
        FogLurkerEntity old = partner;
        if (kickStartedAt >= 0) {
            kickSwing(t, old);
            return;
        }
        if (old == null || old.isRemoved() || !old.isAlive() || old.brain() == null || old.brain().isEnded()) {
            // The old one is gone without being kicked (driven off by a bell or a scare burst, or killed): the big
            // one goes too. (A kicked one comes for you from kick() below.)
            vanish(false);
            return;
        }
        if (!mob.isStanding() && mob.roomToStand()) {
            mob.setStanding(true);
        } else if (mob.isStanding() && !mob.roomToStand()) {
            mob.setStanding(false); // (ducking under the branches)
        }
        double d = Math.sqrt(mob.distanceToSqr(old.getX(), mob.getY(), old.getZ()));
        if (phaseAge % (mob.isStanding() ? 9 : 7) == 0) {
            mob.playSound(SoundEvents.RAVAGER_STEP, mob.isStanding() ? 3.0F : 2.0F, 0.45F);
            if (mob.isStanding()) {
                for (ServerPlayer p : level().players()) {
                    if (p.distanceTo(mob) < 24) {
                        ModNetwork.send(p, new ScarePacket(4)); // the ground jolts under every step
                    }
                }
            }
        }
        if (d >= 4.0 && phaseAge > 200 || phaseAge > 300 && d >= KICK_REACH + 1.0) {
            // Stuck (a river, a cliff): no kick from across the field. The old one's chase goes on as usual.
            if (old.brain() != null) {
                old.brain().cancelKick();
            }
            vanish(false);
            return;
        }
        // Close enough (and, upright, risen to its full height): it kicks.
        if (d < KICK_REACH && (!mob.isStanding() || phaseAge >= 22) || phaseAge > 200 && d < KICK_REACH + 1.0) {
            halt();
            float yaw = (float) (Mth.atan2(old.getZ() - mob.getZ(), old.getX() - mob.getX()) * Mth.RAD_TO_DEG) - 90F;
            mob.setYRot(yaw);
            mob.setYBodyRot(yaw);
            mob.setYHeadRot(yaw);
            mob.startKick();
            mob.playSound(SoundEvents.RAVAGER_ROAR, 1.6F, 0.6F);
            kickStartedAt = phaseAge;
            return;
        }
        mob.getLookControl().setLookAt(old, 30F, 30F);
        if (mob.isStanding()) {
            // Upright, too tall for a path under the trees: it strides straight at it.
            mob.getMoveControl().setWantedPosition(old.getX(), old.getY(), old.getZ(), speedFor(9.0));
        } else {
            goTo(old, speedFor(11.0));
        }
    }

    /** How close the big one comes before it kicks (its foot sweeps through about this far in front of it). */
    public static final double KICK_REACH = 2.4;

    /** The kick itself: the leg swings, the foot connects, and when the leg is back down it comes for you. */
    private void kickSwing(ServerPlayer t, @Nullable FogLurkerEntity old) {
        int since = phaseAge - kickStartedAt;
        halt();
        if (since == FogLurkerEntity.KICK_HIT && old != null && !old.isRemoved() && old.isAlive()
                && Math.sqrt(mob.distanceToSqr(old.getX(), mob.getY(), old.getZ())) <= KICK_REACH + 1.0) { // (its foot must reach it)
            kick(old);
        }
        if (since < FogLurkerEntity.KICK_TICKS) {
            return;
        }
        if (old != null && !old.isRemoved() && old.brain() != null && !old.brain().wasKicked()) {
            old.brain().cancelKick(); // (it was gone from under its foot: the old one's chase goes on as usual)
            vanish(false);
            return;
        }
        if (enc.willAttack() && canAttack(t)) {
            bigChase(t);
        } else {
            vanish(false);
        }
    }

    private void kick(FogLurkerEntity old) {
        Vec3 push = old.position().subtract(mob.position()).multiply(1, 0, 1);
        push = push.lengthSqr() < 1e-4 ? Vec3.directionFromRotation(0, mob.getYRot()) : push.normalize();
        mob.playSound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 2.0F, 0.5F);
        mob.playSound(SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, 2.0F, 0.5F);
        level().sendParticles(ParticleTypes.SWEEP_ATTACK, old.getX(), old.getY() + 0.5, old.getZ(), 1, 0, 0, 0, 0);
        for (ServerPlayer p : level().players()) {
            if (p.distanceTo(mob) < 24) {
                ModNetwork.send(p, new ScarePacket(6)); // the thud of it
            }
        }
        if (old.brain() != null) {
            // Punted: high and far (about 12 blocks), tumbling head over heels.
            old.brain().onKicked(push.scale(1.25).add(0, 0.95, 0));
            old.startTumble();
        } else {
            old.discard();
        }
    }

    /** Kicked by the big one: it goes flying with a yelp, then digs itself into the ground and is gone. */
    public void onKicked(Vec3 push) {
        if (ended) {
            return;
        }
        kicked = true;
        kickedAt = age;
        meetingChase = false; // nobody outran it: the big one has the chase now
        fogLevel = 0F; // the big one's fog and heartbeat from here on
        beatGap = 0;
        halt();
        mob.setLying(false);
        mob.setDeltaMovement(push);
        mob.hurtMarked = true;
        mob.needsSync = true;
        mob.playSound(ModSounds.HURT.get(), 2.0F, 0.8F);
        level().sendParticles(ParticleTypes.CRIT, mob.getX(), mob.getY() + 0.6, mob.getZ(), 12, 0.3, 0.3, 0.3, 0.3);
    }

    private void kickedAway(ServerPlayer t) {
        halt();
        if (age - kickedAt > 50 || age - kickedAt > 10 && mob.onGround()) {
            vanish(false);
        }
    }

    /** The night meeting goes on without the kick (the big one could not get to it). */
    public void cancelKick() {
        kickScene = false;
        partner = null;
    }

    /** At the meeting, after "RUN!", standing confused while the big one is on its way. */
    private boolean waitingForTheKick() {
        return kickScene && partner != null && !partner.isRemoved() && phase == Phase.GREET;
    }

    /** The big one comes for you: "RUN, FAST!!" (a moment to get going before it can bite). */
    private void bigChase(ServerPlayer t) {
        if (LurkerDirector.leftAloneTicks(t) > 0) {
            vanish(false); // they earned their peace (a scare burst, or they got away): it leaves them be
            return;
        }
        mob.setStanding(false);
        huntNow();
        meetingChase = true; // getting away from it earns the same 15 minutes of peace as the night meeting
        attackCooldown = 30;
        t.displayClientMessage(Component.literal("RUN, FAST!!").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD), true);
        mob.playSound(ModSounds.SCREAM.get(), 2.5F, 0.45F);
        ModNetwork.send(t, new ScarePacket(50));
    }

    // ------------------------------------------------------------------ the big one outside the lookout tower

    /** It stares at least this long, ... */
    public static final int GAZE_MIN = 100;
    /** ... and turns away once you have looked at it this long (or after GAZE_MAX). */
    public static final int GAZE_SEEN = 40;
    public static final int GAZE_MAX = 20 * 20;
    /** How long it stomps away before it is gone in the fog. */
    public static final int STOMP_TICKS = 20 * 7;
    /** When it turned to stomp off, or -1 while it still stares. */
    private int stompFrom = -1;
    private int gazedAt;
    @Nullable
    private Vec3 stompTo;

    public boolean isStompingAway() {
        return stompFrom >= 0;
    }

    /** Standing up outside the tower, taller than the trees, staring in at you. Then it stomps off. */
    private void towerGazer(ServerPlayer t, double dist) {
        fog(t, QUIET);
        if (phaseAge == 1) {
            if (mob.roomToStand()) {
                mob.setStanding(true);
            }
            mob.playSound(SoundEvents.RAVAGER_STEP, 3.0F, 0.4F); // one heavy footfall, so you look
            mob.playSound(ModSounds.WHISPER.get(), 1.5F, 0.45F);
        }
        if (stompFrom < 0) {
            halt();
            stare(t);
            if (isLookedAtBy(t) && ++gazedAt == 1) {
                ModNetwork.send(t, new ScarePacket(10)); // your heart jumps: only you feel it
            }
            if (phaseAge >= GAZE_MIN && gazedAt >= GAZE_SEEN || phaseAge >= GAZE_MAX) {
                stompFrom = age;
            }
            return;
        }
        if (stompTo == null) {
            Vec3 away = mob.position().subtract(t.position()).multiply(1, 0, 1);
            away = away.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : away.normalize();
            stompTo = mob.position().add(away.yRot((random.nextFloat() - 0.5F) * 0.8F).scale(40));
        }
        // Upright, too tall for a path under the trees: it just strides straight off.
        mob.getMoveControl().setWantedPosition(stompTo.x, mob.getY(), stompTo.z, speedFor(3.2));
        mob.getLookControl().setLookAt(stompTo.x, mob.getEyeY(), stompTo.z);
        int since = age - stompFrom;
        Vec3 ahead = mob.position().add(stompTo.subtract(mob.position()).multiply(1, 0, 1).normalize().scale(1.5));
        BlockPos aheadPos = BlockPos.containing(ahead);
        if (mob.isInLava() || mob.isInWater() || level().getFluidState(aheadPos).is(net.minecraft.tags.FluidTags.LAVA)
                || level().getFluidState(aheadPos.below()).is(net.minecraft.tags.FluidTags.LAVA)) {
            vanish(false); // never into lava or water: it is simply gone into the fog there
            return;
        }
        if (since % 11 == 0) {
            mob.playSound(SoundEvents.RAVAGER_STEP, 3.0F, 0.4F + random.nextFloat() * 0.1F);
            for (ServerPlayer p : level().players()) {
                if (p.distanceTo(mob) < 24) {
                    ModNetwork.send(p, new ScarePacket(4)); // the ground jolts under every step
                }
            }
        }
        if (since > STOMP_TICKS || since > 60 && !SpotFinder.canSee(t, mob.getEyePosition())) {
            vanish(false); // gone into the fog
        }
    }

    /** How long the upright one stands there before it comes for you (or, the kind that never attacks, is gone). */
    public static final int UPRIGHT_TICKS = 20 * 30;

    /**
     * Upright at its normal size, out in the open, staring at you. Looked at straight on (in first person only: the
     * client says which view it is in), or after 30 seconds, it drops onto all fours and comes for you with a scream;
     * the kind that never attacks is simply gone.
     */
    private void upright(ServerPlayer t, double dist) {
        fog(t, QUIET);
        mob.setLying(false);
        if (!mob.isUpright() && mob.roomToStandUpright()) {
            mob.setUpright(true);
        }
        halt();
        stare(t);
        if (phaseAge == 1) {
            mob.playSound(ModSounds.WHISPER.get(), 1.2F, 0.5F);
        }
        boolean seen = phaseAge > 10 && isLookedAtBy(t) && com.foglurker.world.CameraModes.firstPerson(t);
        if (seen || phaseAge >= UPRIGHT_TICKS) {
            mob.setUpright(false);
            if (enc.willAttack() && canAttack(t)) {
                mob.playSound(ModSounds.SCREAM.get(), 2.0F, 0.7F);
                ModNetwork.send(t, new ScarePacket(seen ? 30 : 20));
                huntNow();
            } else {
                vanish(false);
            }
            return;
        }
        if (dist > 96) {
            vanish(false); // they are long gone
        }
    }

    /** Tests: link the two creatures of a scene. */
    public void setPartner(@Nullable FogLurkerEntity other) {
        this.partner = other;
    }

    /** It speaks as itself, "FogLurker", to everyone close enough to hear. */
    private void meetingSay(String text) {
        Component line = Component.literal("FogLurker: ").withStyle(ChatFormatting.DARK_RED)
                .append(Component.literal(text).withStyle(text.equals("RUN!")
                        ? new ChatFormatting[]{ChatFormatting.RED, ChatFormatting.BOLD} : new ChatFormatting[]{ChatFormatting.GRAY}));
        for (ServerPlayer p : level().players()) {
            if (p.distanceTo(mob) < 32) {
                p.sendSystemMessage(line);
            }
        }
        mob.playSound(ModSounds.WHISPER.get(), 1.2F, 0.7F);
    }

    /** Ticks between heartbeats the meeting's victim hears (0: their game decides from the fog, as usual). */
    private int beatGap;

    /** Ticks between heartbeats at the night meeting: the closer it is, the faster (about 40 a minute far off, 200 up close). */
    public static int heartbeatGap(double dist) {
        return (int) Mth.clamp(4 + dist * 1.1, 6, 30);
    }

    /**
     * Your own heartbeat at the night meeting (and its chase), heard only by you: faster and louder the closer it is.
     * It replaces the usual fog heartbeat in your game (one heartbeat, not two), so it also follows its screenEffects option.
     */
    private void meetingHeartbeat(ServerPlayer t, double dist) {
        int gap = heartbeatGap(dist);
        if (beatGap == 0 || Math.abs(gap - beatGap) >= 2) {
            beatGap = gap;
            sendFog(t);
        }
    }

    /** Until this age it cannot bite (a Deathwish wind-up after switching to someone new). */
    private int windupUntil = -1;

    /** Ticks at the start of a Deathwish attack in which it cannot bite yet. */
    public static final int DEATHWISH_WINDUP = 30;

    /** The target got away from an attack: it remembers, and is a little more likely to attack next time. */
    private void noteEscape(@Nullable ServerPlayer t) {
        if (t != null) {
            com.foglurker.world.ModAdvancements.award(t, com.foglurker.world.ModAdvancements.STILL_BREATHING);
        }
        if (t == null || escaped || !FogLurkerConfig.COMMON.escapeEscalation.get()) {
            return;
        }
        escaped = true;
        PlayerBehaviorProfile p = savedData().profile(t.getUUID());
        p.escapes = Math.min(p.escapes + 1, 10);
        savedData().setDirty();
    }

    /**
     * The world is closing (save and quit, or the server stops) during this visit. For its target that is the
     * same as logging out: a hunt counts as getting away. Runs before the final save.
     */
    public void onServerStopping() {
        if ((phase == Phase.ATTACK || phase == Phase.TRANSFORM || meetingChase) && !escaped
                && FogLurkerConfig.COMMON.escapeEscalation.get()) {
            escaped = true;
            PlayerBehaviorProfile gone = savedData().profile(targetId());
            gone.escapes = Math.min(gone.escapes + 1, 10);
            savedData().setDirty();
        }
    }

    /** Skips straight to hunting in its attacking form (used by tests). */
    public void huntNow() {
        mob.setDisguise(Disguise.CRAWLER);
        mob.clearEquipment();
        mob.setAggressive(true);
        setPhase(Phase.ATTACK);
    }

    /** Distance that counts for "close enough to reveal": height does not help you if you only towered up. */
    private double revealDistance(ServerPlayer t, double dist) {
        double dy = t.getY() - mob.getY();
        if (dy > 2) {
            return Math.sqrt(Mth.square(t.getX() - mob.getX()) + Mth.square(t.getZ() - mob.getZ()));
        }
        return dist;
    }

    private void flee(ServerPlayer t) {
        fog(t, 0.4F);
        Vec3 away = mob.position().subtract(t.position()).multiply(1, 0, 1);
        away = away.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : away.normalize();
        double speed = mob.getDisguise().isPassive() ? speedFor(4.5) : speedFor(8.0 * difficulty().speedMultiplier());
        goTo(mob.position().add(away.scale(16)), speed);
        if (phaseAge > 60 || (phaseAge > 15 && !SpotFinder.canSee(t, mob.getEyePosition()))) {
            vanish(false);
        }
    }

    // =================================================================== reactions

    /** Hit or bumped into by its target while pretending: it shows itself (or, at the night meeting, the chase starts). */
    private void revealOnContact() {
        if (enc.mode() == Mode.NIGHT_MEETING) {
            huntNow();
        } else {
            setPhase(Phase.TRANSFORM);
        }
    }

    public void onHurtBy(Player attacker) {
        if (ended || phase == Phase.FLEE || kicked) {
            return;
        }
        if (waitingForTheKick()) {
            mob.playSound(ModSounds.HURT.get(), 1.0F, 1.2F); // it flinches, still staring off to its right
            return;
        }
        if (enc.mode() == Mode.TOWER_GAZER) {
            if (stompFrom < 0) {
                stompFrom = age; // it does not even flinch: it just turns and goes
            }
            return;
        }
        if (enc.mode() == Mode.STRAY) {
            // It yelps and limps off as fast as it can: it never comes back for food after that.
            mob.playSound(SoundEvents.WOLF_SOUNDS.get(net.minecraft.world.entity.animal.wolf.WolfSoundVariants.SoundSet.CLASSIC).hurtSound().value(), 1.2F, 0.6F);
            strayRunsOff = true;
            return;
        }
        if ((enc.mode() == Mode.FOLLOWER || enc.mode() == Mode.KICKER) && phase == Phase.LURK) {
            ServerPlayer t = target();
            if (t != null && attacker == t && enc.willAttack() && canAttack(t)) {
                lastStruckAt = age;
                bigChase(t); // you hit it
            } else if (t != null && attacker == t && enc.mode() == Mode.FOLLOWER) {
                vanish(false); // it cannot come for you (Peaceful, Creative): it just goes
            }
            return;
        }
        if (phase == Phase.TRANSFORM || phase == Phase.ATTACK) {
            lastStruckAt = age; // (while you keep fighting it, it keeps fighting you: see attack())
            return;
        }
        ServerPlayer t = target();
        if (SpotFinder.isInWaterBody(mob)) {
            setPhase(Phase.FLEE); // it will not show its real shape in the water
        } else if (t != null && enc.willAttack() && canAttack(t) && canRevealNow(t)) {
            lastStruckAt = age;
            revealOnContact();
        } else {
            // Its skin slips for a moment, then it runs.
            mob.playSound(ModSounds.SCREAM.get(), 2.0F, 1.0F);
            mob.setDisguise(Disguise.CRAWLER);
            mob.clearEquipment();
            Puppets.dismiss(level(), mob); // its skin slipped: the rest of the patrol was never real
            if (attacker instanceof ServerPlayer sp) {
                ModNetwork.send(sp, new ScarePacket(30));
            }
            setPhase(Phase.FLEE);
        }
    }

    /** @return true if the interaction was handled. */
    public boolean onInteract(ServerPlayer player, InteractionHand hand) {
        if (ended) {
            return false;
        }
        if (enc.mode() == Mode.STRAY) {
            return feed(player, hand);
        }
        if (enc.mode() == Mode.FOLLOWER || enc.mode() == Mode.KICKER || enc.mode() == Mode.TOWER_GAZER || kicked
                || waitingForTheKick()) {
            return false;
        }
        if (mob.getDisguise() == Disguise.DOG && player.getUUID().equals(enc.copiedId())) {
            // Behave like a good dog... for now.
            mob.setFlag(FogLurkerEntity.FLAG_SITTING, !mob.hasFlag(FogLurkerEntity.FLAG_SITTING));
            return true;
        }
        if (player.getUUID().equals(enc.targetId()) && enc.willAttack() && canAttack(player) && canRevealNow(player)
                && phase != Phase.TRANSFORM && phase != Phase.ATTACK && phase != Phase.FLEE) {
            revealOnContact();
            return true;
        }
        return false;
    }

    public void onTargetChat(String text) {
        if (ended || replies >= 8) {
            return;
        }
        boolean talks = enc.mode() == Mode.MIMIC || enc.mode() == Mode.DOPPELGANGER;
        if (!talks || phase == Phase.TRANSFORM || phase == Phase.ATTACK || phase == Phase.FLEE) {
            return;
        }
        replies++;
        heardPending = text;
    }

    // =================================================================== endings

    public void vanish(boolean screaming) {
        if (ended) {
            return;
        }
        ended = true;
        double tallH = mob.getBbHeight(); // (the smoke covers all of it, even standing up)
        mob.setHanging(false); // (it lets go of the branch)
        mob.setStanding(false);
        mob.setUpright(false);
        Puppets.dismiss(level(), mob);
        if (enc.mode() != Mode.TOWER_GAZER) // (a glimpse outside a tower is not a visit: the spawn clock is untouched)
        LurkerDirector.noteLeft(targetId()); // at once: a flop lies there a moment, and nothing else may roll onto them
        if (meetingChase) {
            ServerPlayer survivor = target();
            // Only someone it could really have caught got away: not after a switch to Peaceful, Creative or AFK.
            if (survivor != null && survivor.isAlive() && canAttack(survivor)) {
                LurkerDirector.leaveAlone(survivor, MEETING_IMMUNITY_TICKS); // you outran it
                survivor.displayClientMessage(Component.literal("You got away. It will leave you alone... for now.")
                        .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC), true);
            }
        }
        ServerLevel level = level();
        boolean quietly = enc.mode() == Mode.TOWER_GAZER || enc.mode() == Mode.FOLLOWER && phase == Phase.LURK
                || enc.mode() == Mode.UPRIGHT && phase == Phase.LURK; // (it just melts away)
        if (!screaming && mob.isAttackForm() && mob.onGround() && !SpotFinder.isInWaterBody(mob) && !quietly) {
            // Spotted in its real shape: it does not run. It flops flat on the ground like a pancake.
            VoiceBridge.stop(mob);
            if (breaking != null) {
                level.destroyBlockProgress(mob.getId(), breaking, -1);
            }
            if (fakeMine != null) {
                level.destroyBlockProgress(mob.getId() + 1_000_000, fakeMine, -1); // no cracks left behind
                fakeMine = null;
            }
            clearFog();
            mob.playSound(ModSounds.WHISPER.get(), 0.8F, 0.6F);
            mob.beginFlop();
            return;
        }
        double h = Math.max(tallH, mob.getBbHeight());
        level.sendParticles(ParticleTypes.LARGE_SMOKE, mob.getX(), mob.getY() + h / 2, mob.getZ(),
                40, mob.getBbWidth() / 2, h / 2, mob.getBbWidth() / 2, 0.02);
        level.sendParticles(ParticleTypes.SQUID_INK, mob.getX(), mob.getY() + h / 2, mob.getZ(),
                12, mob.getBbWidth() / 2, h / 2, mob.getBbWidth() / 2, 0.01);
        mob.playSound(screaming ? ModSounds.SCREAM.get() : ModSounds.VANISH.get(), 1.5F, 0.8F);
        VoiceBridge.stop(mob);
        if (breaking != null) {
            level.destroyBlockProgress(mob.getId(), breaking, -1);
        }
        if (fakeMine != null) {
            level.destroyBlockProgress(mob.getId() + 1_000_000, fakeMine, -1);
        }
        clearFog(); // (its victims' fog lifts, unless another creature is fogging them)
        mob.discard();
    }

    // =================================================================== helpers

    /**
     * If it has not got any closer for 10 seconds (a fence, a cliff, a river it will not cross), it
     * slips to a spot closer to you, but only when neither spot can be seen.
     */
    private void watchProgress(ServerPlayer t, double dist) {
        if (dist < bestApproach - 1.0) {
            bestApproach = dist;
            noProgress = 0;
            return;
        }
        // With no path at all it gives up on the current route twice as fast.
        noProgress += mob.getNavigation().isDone() ? 2 : 1;
        if (noProgress < 200) {
            return;
        }
        noProgress = 0;
        bestApproach = Double.MAX_VALUE;
        if (SpotFinder.canSee(t, mob.getEyePosition())) {
            // You are watching, so no tricks: walk around the obstacle, and if that fails too,
            // fade into the fog and come back another time.
            if (detours++ >= 2) {
                vanish(false);
                return;
            }
            Vec3 to = t.position().subtract(mob.position()).multiply(1, 0, 1).normalize();
            Vec3 side = new Vec3(-to.z, 0, to.x).scale(random.nextBoolean() ? 8 : -8).add(to.scale(4));
            BlockPos g = SpotFinder.ground(level(), Mth.floor(mob.getX() + side.x), Mth.floor(mob.getZ() + side.z), mob.getBlockY());
            detour = g == null ? null : Vec3.atBottomCenterOf(g);
            return;
        }
        double near = Math.max(6, Math.min(14, dist - 4));
        Vec3 spot = SpotFinder.findSpawn(level(), t, near, near + 6, mob.position().subtract(t.position()), true, false, random);
        if (spot != null && !SpotFinder.canSee(t, spot.add(0, 1.5, 0)) && spot.distanceTo(t.position()) < dist) {
            mob.teleportTo(spot.x, spot.y, spot.z);
            mob.getNavigation().stop();
            lastRepath = -100;
        } else if (detours++ >= 2) {
            vanish(false); // nowhere to go: it never just stands there forever
        }
    }

    /** It knows its weakness: it never sheds its swimming-capable skin while you or it are in water. */
    private boolean canRevealNow(ServerPlayer t) {
        return !SpotFinder.isInWaterBody(mob) && !SpotFinder.isInOrOnWater(t) && !isWarded(t);
    }

    /** Per player: [age checked, 1 if warded]. Checking a bystander does not throw away the target's answer. */
    private final java.util.Map<UUID, int[]> wardCache = new java.util.HashMap<>();

    /** Is the target standing by soul fire? Checked once a second. */
    private boolean isWarded(ServerPlayer t) {
        int[] c = wardCache.get(t.getUUID());
        if (c == null || age - c[0] >= 20) {
            c = new int[]{age, Wards.isWarded(t) ? 1 : 0};
            wardCache.put(t.getUUID(), c);
        }
        return c[1] == 1;
    }

    /** Wider than "staring straight at it": anything within about 30 degrees of where you look counts. */
    private boolean isWatchedBy(ServerPlayer p) {
        Vec3 eyePos = p.getEyePosition();
        Vec3 to = new Vec3(mob.getX(), mob.getY(0.5), mob.getZ()).subtract(eyePos);
        double len = to.length();
        if (len > 64 || len < 1e-3) {
            return false;
        }
        return p.getViewVector(1F).dot(to.scale(1 / len)) > 0.85 && p.hasLineOfSight(mob);
    }

    /** A line written for one victim is never said to another (it quotes them and uses their name). */
    private void forgetChatForVictimChange() {
        pendingChat = null;
        queuedIntent = null;
        heardPending = null;
        chatGen++;
    }

    /** Sent away by an admin command: it leaves, but nobody "got away" from it. */
    public void dismiss() {
        dismiss(false);
    }

    /** As {@link #dismiss()}, screaming (/kill). */
    public void dismiss(boolean screaming) {
        meetingChase = false;
        vanish(screaming);
    }

    /** True once it has left (vanishing, flopping away or dead): nothing reaches it any more. */
    public boolean isEnded() {
        return ended;
    }

    /** Someone else killed one of its kind: it leaves too, and nobody "got away" from it. */
    public void leaveBecauseKilled() {
        meetingChase = false;
        vanish(true);
    }

    /**
     * Hit by a scare burst from The Protector of the Fog.
     *
     * @param flee true: it shrieks and runs; false: it holds on, weakened (slower, weaker bites, bites less
     *             often, and it glows so you can see where it is) for 15 seconds
     */
    public void onScareBurst(boolean flee) {
        if (ended) {
            return;
        }
        if (flee && waitingForTheKick()) {
            meetingChase = false; // it never chased: driving it off now is no escape (the big one answers for itself)
        }
        if (flee) {
            mob.playSound(ModSounds.SCREAM.get(), 2.0F, 1.5F);
            if (phase == Phase.TRANSFORM) {
                mob.setFlag(FogLurkerEntity.FLAG_TRANSFORMING | FogLurkerEntity.FLAG_ANGRY | FogLurkerEntity.FLAG_SITTING, false);
                mob.setDisguise(Disguise.CRAWLER);
                mob.clearEquipment();
            }
            if (phase != Phase.FLEE) {
                setPhase(Phase.FLEE);
            }
            return;
        }
        mob.playSound(ModSounds.HURT.get(), 1.5F, 0.6F);
        mob.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOWNESS, 300, 1));
        mob.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.WEAKNESS, 300, 0));
        mob.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.GLOWING, 300, 0));
    }

    /** It died (a player killed it): tidy up everything it left in the world. */
    public void onDeath() {
        if (ended) {
            return;
        }
        ended = true;
        Puppets.dismiss(level(), mob);
        VoiceBridge.stop(mob);
        if (breaking != null) {
            level().destroyBlockProgress(mob.getId(), breaking, -1);
        }
        clearFakeMine();
        clearFog();
    }

    /** A bell rung nearby: whatever it was doing, it runs. */
    public void onBell() {
        if (ended || phase == Phase.FLEE) {
            return;
        }
        if (waitingForTheKick()) {
            meetingChase = false; // it never chased: no escape, no 15 minutes (the big one answers the bell for itself)
            mob.playSound(ModSounds.SCREAM.get(), 2.0F, 1.3F);
            setPhase(Phase.FLEE);
            return;
        }
        if (phase == Phase.ATTACK || phase == Phase.TRANSFORM || meetingChase) { // (a bell in the RUN! head start too)
            noteEscape(target());
        }
        mob.playSound(ModSounds.SCREAM.get(), 2.0F, 1.3F);
        if (phase == Phase.TRANSFORM) {
            mob.setFlag(FogLurkerEntity.FLAG_TRANSFORMING | FogLurkerEntity.FLAG_ANGRY | FogLurkerEntity.FLAG_SITTING, false);
            mob.setDisguise(Disguise.CRAWLER);
            mob.clearEquipment();
        }
        setPhase(Phase.FLEE);
    }

    /**
     * The attacking form cannot swim. In water it sinks, thrashes toward the shore, takes damage,
     * and after three seconds the water drives it away.
     *
     * @return true if it was driven off this tick
     */
    private boolean suffersWater() {
        if (!mob.isAttackForm() || !SpotFinder.isInWaterBody(mob)) { // (a poured bucket is no water to it)
            waterTicks = 0;
            waterShore = null;
            return false;
        }
        waterTicks++;
        mob.getNavigation().stop(); // its path is no use now: only the shore
        clearBreaking();
        if (waterTicks % 10 == 1) {
            level().sendParticles(ParticleTypes.SPLASH, mob.getX(), mob.getY() + 0.5, mob.getZ(), 20, 0.5, 0.3, 0.5, 0.2);
            mob.playSound(ModSounds.HURT.get(), 1.2F, 0.5F + random.nextFloat() * 0.3F);
        }
        if (waterTicks % 20 == 1) {
            waterShore = SpotFinder.nearestDryGround(level(), mob.position(), mob.position(), 10);
        }
        if (waterShore != null) {
            mob.getMoveControl().setWantedPosition(waterShore.x, waterShore.y, waterShore.z, speedFor(3.0)); // every tick
        } else {
            mob.getMoveControl().setWantedPosition(mob.getX(), mob.getY(), mob.getZ(), 0.0);
        }
        if (waterTicks % 20 == 0) {
            mob.hurt(mob.damageSources().generic(), 4.0F);
        }
        if (!ended && waterTicks > 60) {
            vanish(true);
        }
        return true; // (it does nothing else while it is in the water)
    }

    private boolean canAttack(ServerPlayer t) {
        return !t.isCreative() && !t.isSpectator() && t.isAlive()
                && mob.level().getDifficulty() != Difficulty.PEACEFUL
                && !com.foglurker.world.AfkTracker.isAfk(t); // never someone who is away from the keyboard
    }

    /**
     * In a group it goes for whoever is easiest: someone much closer to it than its target, or someone
     * clearly weaker (3+ hearts less) who is not much further away. Only players it could actually reach
     * (not in water, not inside a soul-fire ward) and who are with its target (within 16 blocks) count.
     *
     * @return the player to switch to, or null to keep going
     */
    @Nullable
    private ServerPlayer easierPrey(ServerPlayer t, double dist) {
        if (!switchesTargets || enc.mode() == Mode.NIGHT_MEETING || enc.mode() == Mode.FOLLOWER || enc.mode() == Mode.KICKER || age % 10 != 0 || age - lastSwitch < 60) {
            return null;
        }
        float targetHp = t.getHealth() + t.getAbsorptionAmount();
        ServerPlayer best = null;
        double bestScore = Double.MAX_VALUE;
        for (ServerPlayer p : level().players()) {
            if (p == t || !canAttack(p) || p.isCreative() || p.distanceTo(t) > 16
                    // never the friend whose face it is wearing (when it is wearing one)
                    || enc.mode() == Mode.MIMIC && !p.getUUID().equals(enc.targetId()) && p.getUUID().equals(enc.copiedId())
                    || SpotFinder.isInOrOnWater(p) || isWarded(p)
                    || LurkerDirector.isHunted(p.getUUID()) // another one already has them: never two at once
                    || LurkerDirector.leftAloneTicks(p) > 0 // they earned 15 minutes of peace
                    || (p.getUUID().equals(leftId) && age - leftAt < 1200)) { // not straight back to the one it left
                continue;
            }
            double d = mob.distanceTo(p);
            float hp = p.getHealth() + p.getAbsorptionAmount();
            boolean muchCloser = d < 10 && d < dist - 4;
            boolean muchWeaker = hp <= targetHp - 6F && d < 16 && d < dist + 4;
            if (!muchCloser && !muchWeaker) {
                continue;
            }
            double score = d + hp * 0.75; // near and hurt is best
            if (score < bestScore) {
                bestScore = score;
                best = p;
            }
        }
        return best;
    }

    private boolean isolated(ServerPlayer t) {
        for (Player other : mob.level().players()) {
            // (an AFK player or a fake player is no company)
            if (other != t && !other.isSpectator() && !(other instanceof net.fabricmc.fabric.api.entity.FakePlayer)
                    && !(other instanceof ServerPlayer sp && com.foglurker.world.AfkTracker.isAfk(sp)) && other.distanceTo(t) < 24) {
                return false;
            }
        }
        return true;
    }

    /** Is the real player it is impersonating close enough to see their double? */
    private boolean realOneWouldSee() {
        ServerPlayer real = copiedPlayer();
        if (real == null || real.level() != mob.level() || real.getUUID().equals(enc.targetId())) {
            return false;
        }
        return real.distanceTo(mob) < 40 && real.hasLineOfSight(mob);
    }

    private boolean isLookedAtBy(ServerPlayer p) {
        Vec3 eye = p.getEyePosition();
        Vec3 to = new Vec3(mob.getX(), mob.getY(0.6), mob.getZ()).subtract(eye);
        double len = to.length();
        if (len > 96 || len < 1e-3) {
            return false;
        }
        return p.getViewVector(1F).dot(to.scale(1 / len)) > 0.97 && p.hasLineOfSight(mob);
    }

    private float copiedProfileOfOwnerDogSit() {
        PlayerBehaviorProfile owner = enc.copiedId() == null ? null
                : FogLurkerSavedData.get(server()).profileOrNull(enc.copiedId());
        return owner == null ? 0.3F : owner.dogSitRatio;
    }

    /**
     * Speed modifier for a ground speed in blocks/s. Square root on purpose: Mob.setSpeed also sets the mob's
     * forward input (setZza), so vanilla mob ground speed grows with the square of the speed value. 43.17 is
     * vanilla's walk: blocks/s = 43.17 x speed x input. A player walks with speed 0.1 and input 1.0 (4.317 blocks/s);
     * a mob's input equals its speed, so for a mob blocks/s = 43.17 x speed squared.
     */
    private double speedFor(double blocksPerSecond) {
        double attr = mob.getAttributeValue(Attributes.MOVEMENT_SPEED);
        return Math.sqrt(blocksPerSecond / 43.17) / Math.max(0.01, attr);
    }

    private void goTo(Entity e, double speed) {
        if (mob.hasFlag(FogLurkerEntity.FLAG_SITTING)) {
            mob.setFlag(FogLurkerEntity.FLAG_SITTING, false); // a sitting dog gets up to walk
        }
        if (detour != null) {
            if (mob.position().distanceToSqr(detour) < 2.0 || noProgress > 120) {
                detour = null;
            } else {
                goTo(detour, speed);
                return;
            }
        }
        // Re-plan at most every 10 ticks while a path runs, and every 5 when none does (a target it cannot
        // reach would otherwise cost a full path search every tick).
        if (mob.distanceTo(e) > 40) {
            goTo(e.position(), speed); // in hops; that method throttles itself (setting lastRepath here would block it)
            return;
        }
        if (age - lastRepath < (mob.getNavigation().isInProgress() ? 10 : 5)) {
            mob.getNavigation().setSpeedModifier(speed);
            return;
        }
        lastRepath = age;
        if (!mob.getNavigation().moveTo(e, speed)
                && (!mob.isAttackForm() || !SpotFinder.stepEntersWaterBody(level(), mob, e.position()))) {
            mob.getMoveControl().setWantedPosition(e.getX(), e.getY(), e.getZ(), speed);
        }
    }

    private void goTo(Vec3 pos, double speed) {
        if (mob.hasFlag(FogLurkerEntity.FLAG_SITTING)) {
            mob.setFlag(FogLurkerEntity.FLAG_SITTING, false); // a sitting dog gets up to walk
        }
        // Re-plan at most every 10 ticks while a path runs, and every 5 when none does (a target it cannot
        // reach would otherwise cost a full path search every tick).
        if (age - lastRepath < (mob.getNavigation().isInProgress() ? 10 : 5)) {
            mob.getNavigation().setSpeedModifier(speed);
            return;
        }
        lastRepath = age;
        Vec3 dest = pos;
        double d = mob.position().distanceTo(pos);
        if (d > 40) {
            // Long trips go in hops so pathfinding stays cheap.
            Vec3 mid = mob.position().add(pos.subtract(mob.position()).normalize().scale(32));
            BlockPos g = SpotFinder.ground(level(), Mth.floor(mid.x), Mth.floor(mid.z), mob.getBlockY());
            if (g != null) {
                dest = Vec3.atBottomCenterOf(g);
            }
        }
        if (!mob.getNavigation().moveTo(dest.x, dest.y, dest.z, speed)
                && (!mob.isAttackForm() || !SpotFinder.stepEntersWaterBody(level(), mob, dest))) {
            mob.getMoveControl().setWantedPosition(dest.x, dest.y, dest.z, speed);
        }
    }

    private void halt() {
        mob.getNavigation().stop();
    }

    private void stare(Entity e) {
        mob.getLookControl().setLookAt(e, 30.0F, 30.0F);
    }

    /** How thick the fog should be for its target right now (set by whatever it is doing). */
    private float fogLevel;
    /** What was last sent, and to whom. */
    private float fogSent = -1F;
    /**
     * While it stalks, hides, lures or watches it adds no fog of its own: the light fog that is always there (on
     * every player's game) is all there is, so the fog never gives it away. It thickens only once it attacks.
     */
    private static final float QUIET = 0F;
    @Nullable
    private UUID fogSentTo;

    /**
     * Sets the fog for what it is doing now. A big change (it attacks) goes out at once; otherwise
     * {@link #keepFogAlive} repeats it every second, whatever it is doing.
     */
    private void fog(ServerPlayer t, float intensity) {
        fogLevel = intensity;
        if (Math.abs(nightFog(intensity) - fogSent) >= 0.2F || !t.getUUID().equals(fogSentTo)) {
            sendFog(t);
        }
    }

    private float nightFog(float intensity) {
        return mob.level().isDarkOutside() ? Math.min(1F, intensity * difficulty().nightFogMultiplier()) : intensity; // thicker at night
    }

    private void sendFog(ServerPlayer t) {
        float f = nightFog(fogLevel);
        ModNetwork.send(t, new FogPacket(f, beatGap));
        fogSent = f;
        fogSentTo = t.getUUID();
        fogged.add(t.getUUID());
    }

    /** Every second, even while it thrashes in water or does something without its own fog. */
    private void keepFogAlive(ServerPlayer t) {
        if (age % 20 == 1 && fogLevel > 0F) {
            sendFog(t);
        }
    }

    /** Clears one victim's fog (unless another creature is still fogging them). */
    private void clearFogFor(UUID id, @Nullable ServerPlayer player) {
        fogged.remove(id);
        if (player != null && !LurkerDirector.foggedByAnother(id, this)) {
            ModNetwork.send(player, new FogPacket(0F));
        }
    }

    /** Clears the fog for everyone it hunted this time (not for anyone another creature is still fogging). */
    private void clearFog() {
        for (UUID id : List.copyOf(fogged)) {
            clearFogFor(id, server().getPlayerList().getPlayer(id));
        }
    }

    /** With an empty hand it holds whatever the real player holds most (their pickaxe, their sword...). */
    private void holdFavouriteIfEmpty() {
        if (copiedProfile == null || !mob.getMainHandItem().isEmpty()) {
            return;
        }
        String id = copiedProfile.favoriteItem();
        Identifier key = id == null ? null : Identifier.tryParse(id);
        Item item = key == null ? null : net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(key);
        if (item != null && item != Items.AIR) {
            mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(item));
        }
    }

    /**
     * While it waits for you it "mines" a block like a player killing time, cracks and all, then
     * stops halfway, goes completely still, and stares at you.
     *
     * @param cycle position in a 300 tick cycle (negative = never)
     * @return true while it is busy mining and should not be turned to face you
     */
    private boolean pretendMine(int cycle) {
        if (cycle < 0 || cycle < 150 || cycle > 215) {
            if (fakeMine != null) {
                level().destroyBlockProgress(mob.getId() + 1_000_000, fakeMine, -1);
                fakeMine = null;
            }
            return false;
        }
        if (fakeMine == null) {
            BlockPos feet = mob.blockPosition();
            for (Direction d : Direction.Plane.HORIZONTAL) {
                for (int dy = 1; dy >= -1; dy--) {
                    BlockPos p = feet.relative(d).above(dy);
                    if (solid(p) && level().getBlockEntity(p) == null) {
                        fakeMine = p;
                        break;
                    }
                }
                if (fakeMine != null) {
                    break;
                }
            }
            if (fakeMine == null) {
                return false;
            }
        }
        int t = cycle - 150;
        if (t < 45) {
            mob.getLookControl().setLookAt(Vec3.atCenterOf(fakeMine));
            if (t % 5 == 0) {
                mob.swing(InteractionHand.MAIN_HAND);
            }
            if (t % 8 == 0) {
                level().destroyBlockProgress(mob.getId() + 1_000_000, fakeMine, Math.min(5, t / 8)); // only when the stage changes
            }
            return true;
        }
        // ...then it just stops, and looks at you.
        return false;
    }

    /** Little human habits copied from the real player: crouch spam, idle swings, looking around. */
    private void mannerisms(ServerPlayer t) {
        if (crouchSpam > 0) {
            crouchSpam--;
            if (crouchSpam % 4 == 0) {
                mob.setCrouching(!mob.isShiftKeyDown() && crouchSpam > 0);
            }
        }
        PlayerBehaviorProfile p = copiedProfile;
        float swingRate = p != null ? p.idleSwingRate : 0.05F;
        if (random.nextFloat() < swingRate / 20F * 0.5F) {
            mob.swing(InteractionHand.MAIN_HAND);
        }
        boolean moving = mob.getDeltaMovement().horizontalDistanceSqr() > 0.004;
        // (No bunny hops: it only jumps when its path needs it, up a block.)
        float jitter = p != null ? p.lookJitter : 3F;
        if (!moving && phase == Phase.LURE && random.nextFloat() < jitter / 400F) {
            Vec3 look = mob.getEyePosition().add((random.nextDouble() - 0.5) * 16, (random.nextDouble() - 0.6) * 4,
                    (random.nextDouble() - 0.5) * 16);
            mob.getLookControl().setLookAt(look.x, look.y, look.z);
        }
    }

    private void speak(@Nullable UUID owner, AudioFx.Style style, boolean splice) {
        if (owner == null || age < nextVoiceAt) {
            return;
        }
        nextVoiceAt = age + 200 + random.nextInt(240);
        // With a copy of their voice it can say new things too, not only what they once said.
        if (style != AudioFx.Style.DEMONIC && VoiceClone.has(owner) && random.nextFloat() < 0.45F) {
            ServerPlayer t = target();
            String name = t == null ? "" : t.getGameProfile().name();
            String line = SPOKEN_LURES[random.nextInt(SPOKEN_LURES.length)].replace("{t}", name).replace("  ", " ").strip();
            if (VoiceClone.say(mob, owner, line, style)) {
                return;
            }
        }
        if (VoiceBridge.canSpeakAs(owner)) {
            VoiceBridge.speak(mob, owner, style, splice);
        }
    }

    /** Short things it says out loud in a copied voice ({t}: whoever it is talking to). */
    private static final String[] SPOKEN_LURES = {"hey {t}", "{t}?", "over here", "come here", "{t}, come here",
            "wait up", "can you hear me?", "follow me", "this way", "i found something", "come look at this", "{t}, over here"};

    /** The victim it last switched away from, and when: it does not choose to switch straight back for a minute
     * (if the one it switched to disappears, it does go back to its first victim). */
    @Nullable
    private UUID leftId;
    private int leftAt;

    /** A planned line that came while another was still being written; said as soon as that one is out. */
    @Nullable
    private MimicChat.Intent queuedIntent;

    /** Bumped when the mask comes off or it switches victim: chat written before that is never sent. */
    private int chatGen;

    private void say(ServerPlayer t, MimicChat.Intent intent, @Nullable String heard) {
        if (!FogLurkerConfig.COMMON.impersonateInChat.get() || enc.copiedName() == null) {
            return;
        }
        if (chatInFlight || pendingChat != null) {
            if (heard == null) {
                queuedIntent = intent; // not lost: said after the current line
            }
            return;
        }
        chatInFlight = true;
        int gen = chatGen;
        MimicChat.Context ctx = new MimicChat.Context(enc.copiedName(), t.getGameProfile().name(), copiedProfile,
                woodsDir, woodsHasTrees, mob.level().isDarkOutside(), List.copyOf(said));
        MinecraftServer server = server();
        // Their words go to Gemini only if the server keeps chat at all (learnChat) and they did not opt out.
        boolean shareHeard = heard == null
                || (FogLurkerConfig.COMMON.learnChat.get() && !savedData().profile(t.getUUID()).chatLearningOff);
        MimicChat.compose(ctx, intent, heard, shareHeard, random).whenComplete((text, err) -> server.execute(() -> {
            chatInFlight = false;
            if (err != null || text == null || text.isBlank() || ended || gen != chatGen) {
                return; // failed, or written for a moment that has passed (it revealed itself or changed victim)
            }
            pendingChat = text;
            // Human typing time.
            pendingChatAt = age + 10 + Math.min(80, text.length() * 2);
        }));
    }

    private void deliverChat(ServerPlayer t) {
        if (pendingChat == null || age < pendingChatAt) {
            return;
        }
        String text = pendingChat;
        pendingChat = null;
        if (!FogLurkerConfig.COMMON.impersonateInChat.get()) {
            return; // turned off while the line was being written
        }
        said.add(text);
        if (said.size() > 8) {
            said.remove(0);
        }
        ServerPlayer copied = copiedPlayer();
        Component name = copied != null ? copied.getDisplayName() : Component.literal(enc.copiedName());
        Component line = Component.translatable("chat.type.text", name, Component.literal(text));
        if (FogLurkerConfig.COMMON.chatVisibility.get() == FogLurkerConfig.ChatVisibility.EVERYONE) {
            server().getPlayerList().broadcastSystemMessage(line, false);
        } else {
            t.sendSystemMessage(line);
        }
        // With a copy of their voice, it often says it out loud too, as if they had said it in voice chat.
        UUID voice = enc.copiedId();
        if (voice != null && VoiceClone.has(voice) && random.nextFloat() < 0.6F
                && mob.distanceToSqr(t) < Math.pow(FogLurkerConfig.COMMON.voiceDistance.get(), 2)
                && VoiceClone.say(mob, voice, text, AudioFx.Style.NATURAL)) {
            nextVoiceAt = age + 200 + random.nextInt(240);
        }
        // Remembered as context for the next line, unless the copied player keeps their chat out of it.
        PlayerBehaviorProfile copiedProf = enc.copiedId() == null ? null : savedData().profileOrNull(enc.copiedId());
        if (FogLurkerConfig.COMMON.learnChat.get() && (copiedProf == null || !copiedProf.chatLearningOff)) {
            RecentChat.add(enc.copiedName(), text);
        }
    }
}
