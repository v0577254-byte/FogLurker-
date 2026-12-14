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
import net.minecraft.world.entity.EntityType;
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
 *   <li>Nice (more good than bad): a present goes straight into their inventory, or at their feet if it is full.</li>
 *   <li>Naughty (more bad than good): no present, and one thing gets worse for them, one step at a time: how often it
 *       comes (1x, 1.25x, 1.5x, 2x), how fast it is while it hunts them and how hard it hits them (the same steps), or
 *       how often their Crucifix banishes it (1x, 0.75x, 0.5x).</li>
 *   <li>Neither (nothing good or bad done): nothing happens.</li>
 * </ul>
 * Being good never makes anything worse, and never undoes a step either.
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

    /** The look: a present, a step worse, or nothing. @return 1 nice, -1 naughty, 0 neither */
    public static int check(ServerPlayer p, NiceList list, RandomSource r) {
        int score = score(p, list);
        int verdict = Integer.signum(score);
        if (verdict > 0) {
            givePresent(p, roll(r, isNight(p)));
        } else if (verdict < 0) {
            punish(p, list, r);
        }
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
        double from = factor(list, w);
        switch (w) {
            case SPAWNS -> list.spawnLevel++;
            case SPEED -> list.speedLevel++;
            case DAMAGE -> list.damageLevel++;
            case CRUCIFIX -> list.crucifixLevel++;
        }
        double to = factor(list, w);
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

    public static double factor(NiceList list, Worse w) {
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

    /** What they see with /foglurker santa: where they stand. */
    public static Component status(ServerPlayer p) {
        FogLurkerSavedData data = FogLurkerSavedData.get(p.server);
        NiceList list = data.profile(p.getUUID()).omens.nice;
        if (!FogLurkerConfig.COMMON.naughtyOrNice.get()) {
            return Component.literal("Santa isn't watching on this server (naughtyOrNice is off).").withStyle(ChatFormatting.GRAY);
        }
        int minutes = Math.max(0, (PERIOD_TICKS - list.playedTicks) / 1200);
        int score = list.snapshot.isEmpty() ? 0 : score(p, list);
        String leaning = score > 0 ? "nice" : score < 0 ? "naughty" : "neither, so far";
        return Component.literal("Santa's list: " + leaning + ". Next look in about " + minutes + " min. Spawn rate "
                + x(factor(list, Worse.SPAWNS)) + ", speed " + x(factor(list, Worse.SPEED)) + ", damage " + x(factor(list, Worse.DAMAGE))
                + ", crucifix " + x(factor(list, Worse.CRUCIFIX)) + ".").withStyle(ChatFormatting.GOLD);
    }
}
