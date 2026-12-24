package com.foglurker.brain;

import com.foglurker.config.FogLurkerConfig;
import com.foglurker.entity.Disguise;
import com.foglurker.entity.FogLurkerEntity;
import com.foglurker.learning.PlayerBehaviorProfile;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/**
 * Imperfect impersonation: now and then a disguise gives itself away for a moment. Rare (each 20 seconds a disguise
 * is near its victim there is a {@code tellChance} in 100 of one), so a careful player can notice and a careless one
 * never will. A copy of a player can make any of these; a stolen animal or mob shape only the last three.
 * <ul>
 *   <li>WRONG_ITEM: something in its hand the real player never holds (rotten flesh, a bone...), for a few seconds</li>
 *   <li>LATE_REPLY: its next chat line comes far too late, as if it had to think about what a person would say</li>
 *   <li>OLD_LINE: something the copied player once really typed, said again where it does not fit (only their own
 *       lines it was allowed to learn: learnChat on, their chat learning on, fake chat allowed)</li>
 *   <li>WRONG_HABIT: a habit they do not have: crouch spam from someone who never does it, hopping from someone who
 *       walks, flailing from someone who stands still</li>
 *   <li>HEAD_TWIST: its head turns further round than a person's (or a cow's) can, for a second</li>
 *   <li>FLICKER: its real shape shows through for a few frames (not with reducedGlitch on that player's game)</li>
 *   <li>TRUE_SHADOW: the shadow under it is its own: long, thin, too many limbs</li>
 * </ul>
 * Nothing here changes the world, and every tell ends by itself (and at once when the mask comes off).
 */
final class MimicTells {
    enum Tell { WRONG_ITEM, LATE_REPLY, OLD_LINE, WRONG_HABIT, HEAD_TWIST, FLICKER, TRUE_SHADOW }

    /** Ticks between rolls. */
    static final int ROLL_TICKS = 400;
    /** Things a player would never carry about (the wrong item is one they never hold). */
    private static final Item[] ODD_ITEMS = {Items.ROTTEN_FLESH, Items.BONE, Items.DEAD_BUSH, Items.POISONOUS_POTATO,
            Items.SPIDER_EYE, Items.STRING, Items.INK_SAC, Items.FERMENTED_SPIDER_EYE};

    private final LurkerBrain brain;
    Tell active;
    int left;
    private int nextRollAt = ROLL_TICKS;
    private ItemStack savedHand = ItemStack.EMPTY;
    /** The wrong item it showed (its hand goes back only if that is still what it holds). */
    private Item shownItem;
    private Tell habit;
    /** The last tell made (the next one is a different kind). */
    private Tell last;
    int made;

    MimicTells(LurkerBrain brain) {
        this.brain = brain;
    }

    static boolean enabled() {
        return FogLurkerConfig.COMMON.disguiseTells.get() && FogLurkerConfig.COMMON.tellChance.get() > 0;
    }

    /** Every tick while it wears a stolen shape near its victim (STALK to LURE, and the watcher). */
    void tick(ServerPlayer t, double dist) {
        FogLurkerEntity mob = brain.mob();
        if (active != null) {
            if (--left <= 0 || mob.getDisguise() == Disguise.CRAWLER) {
                end();
            } else {
                during(mob);
            }
            return;
        }
        if (brain.age() < nextRollAt) {
            return;
        }
        nextRollAt = brain.age() + ROLL_TICKS;
        if (!enabled() || dist > 48 || mob.getDisguise() == Disguise.CRAWLER) {
            return;
        }
        RandomSource r = brain.random();
        if (r.nextInt(100) >= FogLurkerConfig.COMMON.tellChance.get()) {
            return;
        }
        start(pick(r, t), t);
    }

    /** A kind that fits this disguise, not the same as the last one. */
    Tell pick(RandomSource r, ServerPlayer t) {
        List<Tell> fit = new ArrayList<>();
        boolean copy = brain.mob().getDisguise() == Disguise.PLAYER;
        for (Tell k : Tell.values()) {
            boolean anyShape = k == Tell.HEAD_TWIST || k == Tell.FLICKER || k == Tell.TRUE_SHADOW;
            if ((copy || anyShape) && k != last) {
                fit.add(k);
            }
        }
        return fit.get(r.nextInt(fit.size()));
    }

    /** Starts one (also used by the game tests). @return true if it could be made right now */
    boolean start(Tell k, ServerPlayer t) {
        FogLurkerEntity mob = brain.mob();
        RandomSource r = brain.random();
        boolean ok = switch (k) {
            case WRONG_ITEM -> {
                Item odd = oddItem(brain.copiedProfile(), r);
                savedHand = mob.getMainHandItem().copy();
                shownItem = odd;
                mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(odd));
                left = 100 + r.nextInt(100);
                yield true;
            }
            case LATE_REPLY -> {
                brain.chatTells().delayNext(300 + r.nextInt(400));
                left = 1;
                yield true;
            }
            case OLD_LINE -> {
                left = 1;
                yield brain.chatTells().sayOld(t);
            }
            case WRONG_HABIT -> {
                habit = wrongHabit(brain.copiedProfile());
                left = 60 + r.nextInt(40);
                yield true;
            }
            case HEAD_TWIST -> {
                mob.headTwist = (r.nextBoolean() ? 1 : -1) * (150F + r.nextFloat() * 30F);
                left = 15 + r.nextInt(20);
                yield true;
            }
            case FLICKER -> {
                mob.setTell(FogLurkerEntity.TELL_FLICKER);
                left = 3 + r.nextInt(4);
                yield true;
            }
            case TRUE_SHADOW -> {
                mob.setTell(FogLurkerEntity.TELL_SHADOW);
                left = 60 + r.nextInt(60);
                yield true;
            }
        };
        if (ok) {
            active = k;
            last = k;
            made++;
        }
        return ok;
    }

    private void during(FogLurkerEntity mob) {
        if (active == Tell.WRONG_HABIT && habit != null) {
            switch (habit) {
                case WRONG_ITEM -> { // (flailing: swinging at nothing)
                    if (left % 4 == 0) {
                        mob.swing(InteractionHand.MAIN_HAND);
                    }
                }
                case HEAD_TWIST -> { // (hopping)
                    if (mob.onGround() && left % 10 == 0) {
                        mob.getJumpControl().jump();
                    }
                }
                default -> { // crouch spam (the pose too: a copy is drawn crouching from its pose)
                    if (left % 4 == 0) {
                        mob.setCrouching(!mob.isShiftKeyDown());
                    }
                }
            }
        }
    }

    /** While the wrong item shows, the copy's hand is not refreshed from the real player's (that would end it early). */
    boolean ownsHand() {
        return active == Tell.WRONG_ITEM;
    }

    /** While the wrong habit shows, nothing else sets its crouch (mirroring or its own habits would hide it). */
    boolean ownsCrouch() {
        return active == Tell.WRONG_HABIT;
    }

    /** Ends whatever tell is showing, putting everything back. */
    void end() {
        FogLurkerEntity mob = brain.mob();
        if (active == Tell.WRONG_ITEM) {
            // Put back only on a copy still holding the wrong item: once the mask is off (its hands were emptied as it
            // showed itself) the copied player's item never comes back into its real hands.
            if (mob.getDisguise() == Disguise.PLAYER && shownItem != null && mob.getMainHandItem().is(shownItem)) {
                mob.setItemSlot(EquipmentSlot.MAINHAND, savedHand);
            } else if (shownItem != null && mob.getMainHandItem().is(shownItem)) {
                mob.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            }
            savedHand = ItemStack.EMPTY;
            shownItem = null;
        }
        if (active == Tell.WRONG_HABIT) {
            mob.setCrouching(false);
            habit = null;
        }
        mob.headTwist = 0F;
        if (mob.getTell() != FogLurkerEntity.TELL_NONE) {
            mob.setTell(FogLurkerEntity.TELL_NONE);
        }
        active = null;
        left = 0;
    }

    /** Something they never hold (by what it has seen in their hands). */
    static Item oddItem(PlayerBehaviorProfile p, RandomSource r) {
        List<Item> never = new ArrayList<>();
        for (Item i : ODD_ITEMS) {
            String id = BuiltInRegistries.ITEM.getKey(i).toString();
            if (p == null || !p.heldItems.containsKey(id)) {
                never.add(i);
            }
        }
        return never.isEmpty() ? Items.DEAD_BUSH : never.get(r.nextInt(never.size()));
    }

    /**
     * The habit least like them (the tell kinds stand in for habits here): crouch spam from someone who never does it
     * (FLICKER), hopping from someone who walks (HEAD_TWIST), flailing from someone who stands still (WRONG_ITEM).
     */
    static Tell wrongHabit(PlayerBehaviorProfile p) {
        if (p == null) {
            return Tell.FLICKER;
        }
        double crouch = p.crouchSpamRate / 0.2;
        double hop = p.jumpRate / 0.15;
        double swing = p.idleSwingRate / 0.05;
        if (crouch <= hop && crouch <= swing) {
            return Tell.FLICKER;
        }
        return hop <= swing ? Tell.HEAD_TWIST : Tell.WRONG_ITEM;
    }
}
