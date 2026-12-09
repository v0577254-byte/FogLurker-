package com.foglurker.world;

import com.foglurker.FogLurkerMod;
import com.foglurker.mixin.FogWellTemplateAccessor;
import com.foglurker.mixin.PoolPieceGroundAccessor;
import com.foglurker.mixinsupport.FogLurkerMixinPlugin;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Which of the mod's optional mixins did not go in, in plain words, so nobody plays on with weaker Armour of the Fog
 * without knowing: the log says so when the server starts, /foglurker debugeverything lists it, and every op is told
 * once in chat when they join. (On Fabric the mixins that stand in for Forge's events are required: they are not
 * listed, as the game would not have started without them.)
 */
public final class MixinHealth {
    /** The armour's drifting texture is drawn on the client: not something the server can check. */
    private static final Set<String> CLIENT_ONLY = Set.of("com.foglurker.mixin.FogArmorTextureMixin");
    /** Ops already told this server run. */
    private static final Set<UUID> WARNED = ConcurrentHashMap.newKeySet();

    static {
        ServerStateReset.register("MixinHealth", WARNED::clear);
    }

    private MixinHealth() {
    }

    /** What is lost (empty when every optional mixin went in). */
    public static List<String> lost() {
        // Loading a class applies its mixins: after this, each of them has had its chance.
        loaded(LivingEntity.class, AnvilMenu.class, ItemStack.class, Structure.class, PoolElementStructurePiece.class,
                SinglePoolElement.class);
        List<String> out = new ArrayList<>(FogLurkerMixinPlugin.lost(CLIENT_ONLY));
        if (!PoolPieceGroundAccessor.class.isAssignableFrom(PoolElementStructurePiece.class)) {
            out.add("village fog wells are not levelled with the village");
        }
        if (!FogWellTemplateAccessor.class.isAssignableFrom(SinglePoolElement.class)) {
            out.add("village fog wells are not kept off water");
        }
        if (!com.foglurker.mixin.StructureTemplatePoolAccessor.class.isAssignableFrom(
                net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool.class)) {
            out.add("no fog wells are added to villages");
        }
        if (!com.foglurker.mixin.WolfInvoker.class.isAssignableFrom(net.minecraft.world.entity.animal.wolf.Wolf.class)) {
            out.add("a copied dog wears no collar colour");
        }
        if (!com.foglurker.mixin.LivingEntityAccessor.class.isAssignableFrom(LivingEntity.class)) {
            out.add("a copied player does not show the swimming pose");
        }
        return out.stream().distinct().sorted().toList();
    }

    private static void loaded(Class<?>... classes) {
        // (nothing to do: naming them loaded them)
    }

    /** At server start: one warning in the log, if anything is lost. */
    public static void logAtStart() {
        List<String> lost = lost();
        if (!lost.isEmpty()) {
            FogLurkerMod.LOGGER.warn("Fog Lurker: another mod kept part of Fog Lurker from loading. The game runs; lost: {}. "
                    + "The lines starting \"Fog Lurker: another mod changed\" (or Mixin's errors) above say which mod's change.",
                    String.join("; ", lost));
        }
    }

    /** An op joining is told once per server run, in chat, if anything is lost. Returns whether they were told. */
    public static boolean tellOp(ServerPlayer player) {
        if (!player.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER)) {
            return false;
        }
        return tellOp(player, lost());
    }

    /** The same with a given list (for the game tests). */
    public static boolean tellOp(ServerPlayer player, List<String> lost) {
        if (lost.isEmpty() || !WARNED.add(player.getUUID())) {
            return false;
        }
        player.sendSystemMessage(warning(lost));
        return true;
    }

    public static Component warning(List<String> lost) {
        return Component.literal("[Fog Lurker] ").withStyle(ChatFormatting.DARK_RED)
                .append(Component.literal("Another mod kept part of Fog Lurker from loading. Everything else works, but: "
                        + String.join("; ", lost) + ". The server log says which mod (search for \"Fog Lurker\").")
                        .withStyle(ChatFormatting.RED));
    }
}
