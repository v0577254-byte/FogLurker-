package com.foglurker.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/**
 * The Crucifix: held in either hand, it answers the Fog Lurker's killing blow once (see brain/DivineIntervention).
 * It does nothing against anything else, so a Totem of Undying still saves you from the rest. Found in churches only.
 */
public class CrucifixItem extends Item {
    public CrucifixItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    /** The hand it is held in (the main hand first), or null. */
    @Nullable
    public static InteractionHand heldIn(Player p) {
        if (p.getMainHandItem().getItem() instanceof CrucifixItem) {
            return InteractionHand.MAIN_HAND;
        }
        if (p.getOffhandItem().getItem() instanceof CrucifixItem) {
            return InteractionHand.OFF_HAND;
        }
        return null;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.foglurker.crucifix.desc").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }
}
