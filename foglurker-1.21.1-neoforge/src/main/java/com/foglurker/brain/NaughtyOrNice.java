package com.foglurker.brain;

import com.foglurker.config.FogLurkerConfig;
import com.foglurker.learning.NiceList;
import com.foglurker.registry.ModItems;
import com.foglurker.util.Ver;
import com.foglurker.world.FogLurkerSavedData;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stat;
import net.minecraft.stats.Stats;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import org.jetbrains.annotations.Nullable;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Naughty or nice (Christmas update): every {@link #PERIOD_TICKS} a player plays (40 minutes, two in-game days), Santa
 * looks at what they did since the last look, from their own game statistics (nothing new is recorded about them).
 * <ul>
 *   <li>Nice (more good than bad): a present goes straight into their inventory, or at their feet if it is full; and
 *       if being bad made anything worse, one of those things (picked at random) gets a step better again, never better
 *       than normal.</li>
 *   <li>Naughty (more bad than good): no present, and one thing gets worse for them, one step at a time: how often it
 *       comes (1x, 1.25x, 1.5x, 2x), how fast it is while it hunts them and how hard it hits them (the same steps), or
 *       how often their Crucifix banishes it (1x, 0.75x, 0.5x).</li>
 *   <li>Neither (nothing good or bad done): nothing happens.</li>
 * </ul>
 * Each look moves at most one thing by one step, either way.
 *
 * <p><b>Santa is FURIOUS</b> (see {@link #onKill}): killing innocent animals five or more in a row counts, and a player
 * who has counted 150 such kills (or killed 5 villagers, or is as bad as it gets and is bad again) makes Santa FURIOUS.
 * Then, for that player only, the FogLurker comes every 7.5 minutes, always attacks, is 3x as fast, kills in one hit
 * and no Crucifix banishes it; their steps above stay saved as they were (and can still get worse, never better).
 * Good deeds can earn Santa's forgiveness: the fury ends and those saved steps come back exactly. But once FURIOUS,
 * never again a present, and never again a step undone.
 */
public final class NaughtyOrNice {
    /** 40 minutes of play: two in-game days. */
    public static final int PERIOD_TICKS = 48000;
    /** The steps for how often it comes, its speed and its damage... */
    public static final double[] STEPS = {1.0, 1.25, 1.5, 2.0};
    /** ...and for the chance a Crucifix banishes it. */
    public static final double[] CRUCIFIX_STEPS = {1.0, 0.75, 0.5};

    public enum Worse {
        SPAWNS("spawn rate"), SPEED("speed"), DAMAGE("damage"), CRUCIFIX("crucifix chance");

        public final String label;

        Worse(String label) {
            this.label = label;
        }
    }

    /** What they did, from their statistics: a stat's name, and how many points each one is worth (and the most it counts). */
    private record Deed(String name, Supplier<Stat<?>> stat, int points, int cap) {
    }

    private static final Deed[] DEEDS = {
            // Good: helping villagers, and looking after animals.
            new Deed("traded", () -> Stats.CUSTOM.get(Stats.TRADED_WITH_VILLAGER), 1, 8),
            new Deed("raid_won", () -> Stats.CUSTOM.get(Stats.RAID_WIN), 10, 20),
            new Deed("bred", () -> Stats.CUSTOM.get(Stats.ANIMALS_BRED), 1, 5),
            new Deed("killed_zombie", () -> Stats.ENTITY_KILLED.get(EntityType.ZOMBIE), 1, 4),
            new Deed("killed_husk", () -> Stats.ENTITY_KILLED.get(EntityType.HUSK), 1, 2),
            new Deed("killed_drowned", () -> Stats.ENTITY_KILLED.get(EntityType.DROWNED), 1, 2),
            new Deed("killed_pillager", () -> Stats.ENTITY_KILLED.get(EntityType.PILLAGER), 1, 4),
            new Deed("killed_vindicator", () -> Stats.ENTITY_KILLED.get(EntityType.VINDICATOR), 1, 4),
            new Deed("killed_evoker", () -> Stats.ENTITY_KILLED.get(EntityType.EVOKER), 2, 4),
            new Deed("killed_ravager", () -> Stats.ENTITY_KILLED.get(EntityType.RAVAGER), 2, 4),
            new Deed("killed_witch", () -> Stats.ENTITY_KILLED.get(EntityType.WITCH), 1, 2),
            // Bad: hurting the ones who live there, and their protectors and pets.
            new Deed("killed_villager", () -> Stats.ENTITY_KILLED.get(EntityType.VILLAGER), -10, 100),
            new Deed("killed_trader", () -> Stats.ENTITY_KILLED.get(EntityType.WANDERING_TRADER), -5, 50),
            new Deed("killed_iron_golem", () -> Stats.ENTITY_KILLED.get(EntityType.IRON_GOLEM), -5, 50),
            new Deed("killed_snow_golem", () -> Stats.ENTITY_KILLED.get(EntityType.SNOW_GOLEM), -3, 30),
            new Deed("killed_cat", () -> Stats.ENTITY_KILLED.get(EntityType.CAT), -3, 30),
            new Deed("killed_wolf", () -> Stats.ENTITY_KILLED.get(EntityType.WOLF), -3, 30),
            new Deed("killed_parrot", () -> Stats.ENTITY_KILLED.get(EntityType.PARROT), -3, 30),
            new Deed("killed_fox", () -> Stats.ENTITY_KILLED.get(EntityType.FOX), -2, 20)};

    private NaughtyOrNice() {
    }

    // =================================================================== every second

    /** Counts their play time, and looks at them when a period is up. Called once a second. */
    public static void tickSecond(MinecraftServer server, FogLurkerSavedData data) {
        if (!FogLurkerConfig.COMMON.naughtyOrNice.get()) {
            return;
        }
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (Ver.fake(p) || p.isSpectator()) {
                continue;
            }
            NiceList list = data.profile(p.getUUID()).omens.nice;
            if (list.snapshot.isEmpty()) {
                takeSnapshot(p, list); // their first time: only what they do from now counts
                data.setDirty();
            }
            list.playedTicks += 20;
            list.clock += 20;
            if (list.streak > 0 && list.clock - list.streakLastAt > STREAK_GAP_TICKS) {
                endStreak(list);
            }
            if (list.furious) {
                furiousTick(p, list);
            }
            if (list.playedTicks >= PERIOD_TICKS && p.isAlive()) {
                check(p, list, p.getRandom());
                data.setDirty();
            }
        }
    }

    public static void takeSnapshot(ServerPlayer p, NiceList list) {
        list.snapshot.clear();
        for (Deed d : DEEDS) {
            list.snapshot.put(d.name(), p.getStats().getValue(d.stat().get()));
        }
    }

    /** Points for what they did since the last look: more than 0 is nice, less is naughty. */
    public static int score(ServerPlayer p, NiceList list) {
        int score = 0;
        for (Deed d : DEEDS) {
            int was = list.snapshot.getOrDefault(d.name(), 0);
            int times = Math.max(0, p.getStats().getValue(d.stat().get()) - was);
            int counted = Math.min(times, Math.max(1, d.cap() / Math.max(1, Math.abs(d.points()))));
            score += counted * d.points();
        }
        return score;
    }

    /**
     * The look: a present, a step worse, or nothing. While FURIOUS, good deeds count towards being forgiven instead
     * (and nothing gets better); once ever FURIOUS, no present and no step undone, ever again.
     * @return 1 nice, -1 naughty, 0 neither
     */
    public static int check(ServerPlayer p, NiceList list, RandomSource r) {
        int deeds = score(p, list) - list.streakPoints; // (what earns forgiveness: not the FogLurker's bonus)
        int verdict = Integer.signum(deeds + list.bonusPoints);
        if (verdict > 0) {
            if (list.furious) {
                redeem(p, list, Math.max(0, deeds));
            } else if (list.everFurious) {
                p.sendSystemMessage(Component.literal("Santa saw you being good. But there are no more presents for you.")
                        .withStyle(ChatFormatting.GRAY));
            } else {
                givePresent(p, roll(r, isNight(p)));
                forgive(p, list, r);
            }
        } else if (verdict < 0) {
            if (punish(p, list, r) == null && !list.furious) {
                makeFurious(p, list); // as bad as it gets, and bad again
            }
        }
        list.streakPoints = 0;
        list.bonusPoints = 0;
        list.playedTicks = 0;
        list.checks++;
        list.lastVerdict = verdict;
        takeSnapshot(p, list);
        return verdict;
    }

    private static boolean isNight(ServerPlayer p) {
        return Ver.night(p.level());
    }

    // =================================================================== nice

    /** The present's odds (out of 100), as Santa set them. */
    public static final Map<String, Integer> ODDS = new LinkedHashMap<>();

    static {
        ODDS.put("foggy_stick", 25);
        ODDS.put("diamond", 25);
        ODDS.put("fog_of_the_day_or_night", 10);
        ODDS.put("iron_ingot", 30);
        ODDS.put("ingot_of_the_fog", 5);
        ODDS.put("smithing_template", 5);
    }

    /** One present: what it is and how many. Fog of the Day in daylight, Fog of the Night at night. */
    public static ItemStack roll(RandomSource r, boolean night) {
        int roll = r.nextInt(100);
        for (Map.Entry<String, Integer> e : ODDS.entrySet()) {
            roll -= e.getValue();
            if (roll < 0) {
                return switch (e.getKey()) {
                    case "foggy_stick" -> new ItemStack(ModItems.FOGGY_STICK.get(), 1 + r.nextInt(3));
                    case "diamond" -> new ItemStack(Items.DIAMOND, 1 + r.nextInt(2));
                    case "fog_of_the_day_or_night" -> new ItemStack(night ? ModItems.FOG_OF_THE_NIGHT.get() : ModItems.FOG_OF_THE_DAY.get(),
                            1 + r.nextInt(2));
                    case "iron_ingot" -> new ItemStack(Items.IRON_INGOT, 1 + r.nextInt(3));
                    case "ingot_of_the_fog" -> new ItemStack(ModItems.INGOT_OF_THE_FOG.get(), 1);
                    default -> new ItemStack(ModItems.ASCENSION_FROM_THE_FOG_SMITHING_TEMPLATE.get(), 1);
                };
            }
        }
        return new ItemStack(Items.IRON_INGOT); // (never reached: the odds add up to 100)
    }

    /** Into their inventory; at their feet if it does not all fit. */
    public static void givePresent(ServerPlayer p, ItemStack gift) {
        String what = gift.getCount() + " × " + gift.getHoverName().getString();
        ItemStack copy = gift.copy();
        boolean fitted = p.getInventory().add(copy) && copy.isEmpty();
        if (!copy.isEmpty()) {
            p.drop(copy, false); // (what did not fit)
        }
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.5F, 1.6F);
        p.sendSystemMessage(fitted
                ? Component.literal("Santa saw you being good! You got " + what + ". Happy holidays!").withStyle(ChatFormatting.GREEN)
                : Component.literal("Hey! You've gotten " + what + ", but your inventory was full. It was dropped at your feet. Happy holidays!")
                        .withStyle(ChatFormatting.GREEN));
    }

    /**
     * Good deeds undo one step: one of the things that being bad made worse (picked at random among those not normal),
     * one step back towards normal. @return which, or null if nothing was worse
     */
    @Nullable
    public static Worse forgive(ServerPlayer p, NiceList list, RandomSource r) {
        if (list.everFurious) {
            return null; // (once FURIOUS, never again: what being bad made worse stays worse)
        }
        java.util.List<Worse> can = new java.util.ArrayList<>();
        if (list.spawnLevel > 0) {
            can.add(Worse.SPAWNS);
        }
        if (list.speedLevel > 0) {
            can.add(Worse.SPEED);
        }
        if (list.damageLevel > 0) {
            can.add(Worse.DAMAGE);
        }
        if (list.crucifixLevel > 0) {
            can.add(Worse.CRUCIFIX);
        }
        if (can.isEmpty()) {
            return null;
        }
        Worse w = can.get(r.nextInt(can.size()));
        double from = stepFactor(list, w);
        switch (w) {
            case SPAWNS -> list.spawnLevel--;
            case SPEED -> list.speedLevel--;
            case DAMAGE -> list.damageLevel--;
            case CRUCIFIX -> list.crucifixLevel--;
        }
        String verb = w == Worse.CRUCIFIX ? "increased" : "decreased";
        p.sendSystemMessage(Component.literal("Santa forgave you a little: " + verb + " " + w.label + ": " + x(from) + " → "
                + x(stepFactor(list, w))).withStyle(ChatFormatting.GREEN));
        return w;
    }

    // =================================================================== naughty

    /** One thing gets a step worse (one that can still get worse); and they are told which, and by how much. */
    @Nullable
    public static Worse punish(ServerPlayer p, NiceList list, RandomSource r) {
        java.util.List<Worse> can = new java.util.ArrayList<>();
        if (list.spawnLevel < 3) {
            can.add(Worse.SPAWNS);
        }
        if (list.speedLevel < 3) {
            can.add(Worse.SPEED);
        }
        if (list.damageLevel < 3) {
            can.add(Worse.DAMAGE);
        }
        if (list.crucifixLevel < 2) {
            can.add(Worse.CRUCIFIX);
        }
        Component first = Component.literal("Santa didn't like that you've been bad. No present for you. ").withStyle(ChatFormatting.RED);
        if (can.isEmpty()) {
            p.sendSystemMessage(first.copy().append(Component.literal("It can't get any worse than this.").withStyle(ChatFormatting.DARK_RED)));
            return null;
        }
        Worse w = can.get(r.nextInt(can.size()));
        double from = stepFactor(list, w);
        switch (w) {
            case SPAWNS -> list.spawnLevel++;
            case SPEED -> list.speedLevel++;
            case DAMAGE -> list.damageLevel++;
            case CRUCIFIX -> list.crucifixLevel++;
        }
        double to = stepFactor(list, w);
        String verb = w == Worse.CRUCIFIX ? "decreased" : "increased";
        p.sendSystemMessage(first.copy().append(Component.literal("Santa " + verb + " " + w.label + ": " + x(from) + " → " + x(to))
                .withStyle(ChatFormatting.DARK_RED)));
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.WITHER_AMBIENT, SoundSource.PLAYERS, 0.3F, 0.6F);
        return w;
    }

    /** "1x", "1.25x", "0.5x". */
    public static String x(double f) {
        String s = String.format(Locale.ROOT, "%.2f", f);
        s = s.replaceAll("0+$", "").replaceAll("\\.$", "");
        return s + "x";
    }

    /** Their factor, FURIOUS included (absolute, not on top of their steps: those stay saved as they were). */
    public static double factor(NiceList list, Worse w) {
        if (list.furious) {
            return switch (w) {
                case SPAWNS -> 1.0; // (it comes every 7.5 minutes instead, see furiousTick)
                case SPEED -> FURIOUS_SPEED;
                case DAMAGE -> 1.0; // (one hit instead, see FogLurkerEntity.doHurtTarget)
                case CRUCIFIX -> 0.0;
            };
        }
        return stepFactor(list, w);
    }

    /** Their saved step alone, FURIOUS or not. */
    public static double stepFactor(NiceList list, Worse w) {
        return switch (w) {
            case SPAWNS -> STEPS[list.spawnLevel];
            case SPEED -> STEPS[list.speedLevel];
            case DAMAGE -> STEPS[list.damageLevel];
            case CRUCIFIX -> CRUCIFIX_STEPS[list.crucifixLevel];
        };
    }

    // =================================================================== what it changes

    /** This player's factor for one of them (1 if switched off, or unknown). */
    public static double factor(@Nullable ServerPlayer p, Worse w) {
        if (p == null || !FogLurkerConfig.COMMON.naughtyOrNice.get()) {
            return 1.0;
        }
        FogLurkerSavedData data = FogLurkerSavedData.get(p.server);
        var prof = data.profileOrNull(p.getUUID());
        return prof == null ? 1.0 : factor(prof.omens.nice, w);
    }

    /** Santa is FURIOUS with this player right now (never while naughty or nice is switched off). */
    public static boolean furious(@Nullable ServerPlayer p) {
        if (p == null || !FogLurkerConfig.COMMON.naughtyOrNice.get()) {
            return false;
        }
        var prof = FogLurkerSavedData.get(p.server).profileOrNull(p.getUUID());
        return prof != null && prof.omens.nice.furious;
    }

    /** What they see with /foglurker santa: where they stand. */
    public static Component status(ServerPlayer p) {
        FogLurkerSavedData data = FogLurkerSavedData.get(p.server);
        NiceList list = data.profile(p.getUUID()).omens.nice;
        if (!FogLurkerConfig.COMMON.naughtyOrNice.get()) {
            return Component.literal("Santa isn't watching on this server (naughtyOrNice is off).").withStyle(ChatFormatting.GRAY);
        }
        int minutes = Math.max(0, (PERIOD_TICKS - list.playedTicks) / 1200);
        int score = (list.snapshot.isEmpty() ? 0 : score(p, list)) - list.streakPoints + list.bonusPoints;
        String leaning = score > 0 ? "nice" : score < 0 ? "naughty" : "neither, so far";
        String steps = "Spawn rate " + x(stepFactor(list, Worse.SPAWNS)) + ", speed " + x(stepFactor(list, Worse.SPEED)) + ", damage "
                + x(stepFactor(list, Worse.DAMAGE)) + ", crucifix " + x(stepFactor(list, Worse.CRUCIFIX)) + ".";
        if (list.furious) {
            return Component.literal("SANTA IS FURIOUS! Forgiveness: " + list.redemption + "/"
                    + FogLurkerConfig.COMMON.santaRedemptionPoints.get() + " good-deed points. Next look in about " + minutes
                    + " min. Saved for after: " + steps).withStyle(ChatFormatting.DARK_RED);
        }
        return Component.literal("Santa's list: " + leaning + ". Next look in about " + minutes + " min. " + steps
                + (list.everFurious ? " No more presents." : "")).withStyle(ChatFormatting.GOLD);
    }

    // =================================================================== Santa is FURIOUS

    /** Kills in a row before a spree counts (and then all of them count), and the most time between two of them. */
    public static final int STREAK_MIN = 5;
    public static final int STREAK_GAP_TICKS = 2400;
    /** How often it comes for a FURIOUS player (7.5 minutes of their play), and how fast it is then. */
    public static final int FURIOUS_SPAWN_TICKS = 9000;
    public static final double FURIOUS_SPEED = 3.0;
    /** Beating the FogLurker: nice points, and how long the next spree is judged twice as harshly (a Minecraft day). */
    public static final int LURKER_BONUS = 10;
    public static final int DOUBLE_TICKS = 24000;

    /** An innocent animal: farm animals and the like. Not monsters, and not pets and foxes (Santa counts those already). */
    public static boolean innocent(LivingEntity e) {
        return e instanceof Animal && !(e instanceof Enemy) && !(e instanceof TamableAnimal)
                && !(e instanceof net.minecraft.world.entity.animal.Fox) && !(e instanceof net.minecraft.world.entity.animal.Parrot);
    }

    /** The player whose own hit (or arrow, or trident) killed it; null for anything else (falls, lava, other mobs...). */
    @Nullable
    public static ServerPlayer killer(DamageSource source) {
        return source.getEntity() instanceof ServerPlayer sp && !Ver.fake(sp) ? sp : null;
    }

    /** Something died. Called once per real death (not a puppet coming apart: that death is cancelled). */
    public static void onDeath(LivingEntity victim, DamageSource source) {
        ServerPlayer p = killer(source);
        if (p == null || victim.level().isClientSide || !FogLurkerConfig.COMMON.naughtyOrNice.get()) {
            return;
        }
        FogLurkerSavedData data = FogLurkerSavedData.get(p.server);
        NiceList list = data.profile(p.getUUID()).omens.nice;
        if (victim.getType() == EntityType.VILLAGER) {
            onVillagerKilled(p, list);
            data.setDirty();
        } else if (innocent(victim)) {
            onInnocentKilled(p, list);
            data.setDirty();
        }
    }

    /** One innocent animal killed. @return the naughty points it added (0 until the spree reaches 5) */
    public static int onInnocentKilled(ServerPlayer p, NiceList list) {
        if (list.streak > 0 && list.clock - list.streakLastAt > STREAK_GAP_TICKS) {
            endStreak(list);
        }
        list.streak++;
        list.streakLastAt = list.clock;
        int counted = list.streak == STREAK_MIN ? STREAK_MIN : list.streak > STREAK_MIN ? 1 : 0;
        if (counted == 0) {
            return 0; // (just food, so far)
        }
        if (list.streak == STREAK_MIN && list.doubleUntil > list.clock) {
            list.streakDoubled = true; // the FogLurker's victory: this spree is judged twice as harshly...
            list.streakDoubleUntil = list.doubleUntil; // ...until the day it gave runs out
            list.doubleUntil = 0; // (used up)
        }
        int points = counted * (doubledNow(list) ? 2 : 1);
        list.streakPoints += points;
        list.lifetimeQualifying += counted;
        int since = list.lifetimeQualifying - list.baseQualifying;
        if (since >= FogLurkerConfig.COMMON.santaWarningKills.get() && !list.warned) {
            list.warned = true;
            p.sendSystemMessage(Component.literal("WARNING:\nyouve been VERY bad.\nafter killing 25 innocent animals.\n"
                    + "santa will not forgive you.\nnor will the FogLurker.").withStyle(ChatFormatting.RED));
        }
        if (since >= FogLurkerConfig.COMMON.santaFuriousKills.get() && !list.furious) {
            makeFurious(p, list);
        }
        return points;
    }

    /** This spree is still judged twice as harshly. */
    public static boolean doubledNow(NiceList list) {
        return list.streakDoubled && list.clock < list.streakDoubleUntil;
    }

    private static void endStreak(NiceList list) {
        list.streak = 0;
        list.streakDoubled = false;
        list.streakDoubleUntil = 0;
    }

    /** A villager killed (Santa's -10 for it comes from their statistics, as before: this only counts them). */
    public static void onVillagerKilled(ServerPlayer p, NiceList list) {
        list.lifetimeVillagers++;
        if (list.lifetimeVillagers - list.baseVillagers >= FogLurkerConfig.COMMON.santaFuriousVillagers.get() && !list.furious) {
            makeFurious(p, list);
        }
    }

    /** SANTA IS FURIOUS! Their saved steps are left exactly as they are. */
    public static void makeFurious(ServerPlayer p, NiceList list) {
        if (list.furious) {
            return;
        }
        list.furious = true;
        list.everFurious = true; // (no presents, and no step undone, ever again)
        list.redemption = 0;
        list.nextFuriousSpawnAt = list.clock + FURIOUS_SPAWN_TICKS;
        p.sendSystemMessage(Component.literal("santa is FURIOUS!\n\neven the FogLurker is impressed.").withStyle(ChatFormatting.DARK_RED,
                ChatFormatting.BOLD));
        p.playNotifySound(SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 0.5F, 0.6F); // (only they hear it)
        FogLurkerSavedData.get(p.server).setDirty();
    }

    /** Good deeds while FURIOUS: towards forgiveness. */
    static void redeem(ServerPlayer p, NiceList list, int points) {
        list.redemption += points;
        int need = FogLurkerConfig.COMMON.santaRedemptionPoints.get();
        if (list.redemption < need) {
            p.sendSystemMessage(Component.literal("Santa saw you being good. He is still FURIOUS. (" + list.redemption + "/" + need + ")")
                    .withStyle(ChatFormatting.GRAY));
            return;
        }
        list.furious = false; // the saved steps are back, exactly as they were
        list.redemption = 0;
        list.baseQualifying = list.lifetimeQualifying; // (what was already counted never makes him FURIOUS again...)
        list.baseVillagers = list.lifetimeVillagers;
        list.warned = false; // (...but new kills can)
        p.sendSystemMessage(Component.literal("Santa has forgiven you.\nBut he hasn't forgotten.\nYour punishment has ended. "
                + "Your consequences remain.").withStyle(ChatFormatting.GOLD));
    }

    /** FURIOUS: a visit every 7.5 minutes of their play, within the usual limits (see LurkerDirector.furiousVisit). */
    public static void furiousTick(ServerPlayer p, NiceList list) {
        if (list.clock < list.nextFuriousSpawnAt) {
            return;
        }
        switch (LurkerDirector.furiousVisit(p)) {
            case SPAWNED, BUSY -> list.nextFuriousSpawnAt = list.clock + FURIOUS_SPAWN_TICKS; // (busy: counted from now)
            case NOT_NOW -> list.nextFuriousSpawnAt = list.clock + 600; // (AFK, too many out, nowhere to appear...: in 30 s)
        }
    }

    /** Recently beaten FogLurkers, so one is never counted twice. */
    private static final java.util.Set<java.util.UUID> BEATEN = java.util.Collections.newSetFromMap(
            new java.util.LinkedHashMap<>(16, 0.75F, false) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<java.util.UUID, Boolean> eldest) {
                    return size() > 64;
                }
            });

    /** A player really killed the FogLurker: +10 nice points, and the next spree is judged twice as harshly for a day. */
    public static boolean onLurkerBeaten(ServerPlayer p, java.util.UUID lurker) {
        if (Ver.fake(p) || !FogLurkerConfig.COMMON.naughtyOrNice.get() || !BEATEN.add(lurker)) {
            return false;
        }
        FogLurkerSavedData data = FogLurkerSavedData.get(p.server);
        NiceList list = data.profile(p.getUUID()).omens.nice;
        list.bonusPoints += LURKER_BONUS;
        list.doubleUntil = list.clock + DOUBLE_TICKS; // (another victory starts the day again: never more than 2x)
        data.setDirty();
        p.sendSystemMessage(Component.literal("Santa acknowledges your victory.\n+10 Nice points.\nYour next qualifying killstreak "
                + "will be judged more harshly for one Minecraft day.").withStyle(ChatFormatting.GOLD));
        return true;
    }

    static {
        com.foglurker.world.ServerStateReset.register("NaughtyOrNice", BEATEN::clear);
    }
}
