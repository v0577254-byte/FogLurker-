package com.foglurker;

import com.foglurker.brain.LurkerDirector;
import com.foglurker.command.FogLurkerCommands;
import com.foglurker.learning.BehaviorTracker;
import com.foglurker.world.AfkTracker;
import com.foglurker.world.PlayerEvents;
import com.foglurker.world.SleepParalysis;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.entity.player.Player;

/**
 * Wires Fabric's callbacks (and the mixins' hooks) to the mod's handlers: what Forge's event bus did. Every
 * callback here only watches; none of them cancels anything (the mixins do the few refusals: Mauled, the anvil).
 */
public final class ModEvents {
    private ModEvents() {
    }

    public static void register() {
        ServerLifecycleEvents.SERVER_STARTING.register(com.foglurker.world.VillageWells::onServerStarting);
        ServerLifecycleEvents.SERVER_STARTED.register(s -> {
            PlayerEvents.onServerStarted();
            com.foglurker.world.WorldSetup.onStart(s); // (a new world waits for its setup)
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(LurkerDirector::onServerStopping);
        // Everything the mod keeps in memory for a running world is cleared in one place (each class registers its own).
        ServerLifecycleEvents.SERVER_STOPPED.register(s -> com.foglurker.world.ServerStateReset.resetAll());
        // The creature left the world for any reason (killed, vanished, chunk unloaded): its encounter is over.
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents.ENTITY_UNLOAD.register((entity, world) -> {
            if (entity instanceof com.foglurker.entity.FogLurkerEntity l) {
                if ((!l.isRemoved() || !l.getRemovalReason().shouldDestroy()) && l.brain() != null && !l.brain().isEnded()) {
                    // Not removed, only unloaded (it is never saved, so vanilla keeps it in memory): it must not wake
                    // up again later, hunting, where the director can no longer see it.
                    l.brain().onUnloaded();
                }
                LurkerDirector.onRemoved(l);
            }
        });
        // A puppet pillager killed: no body, no loot, no experience. It just comes apart.
        // Knocked off your tower by it: the blow hurt, the fall does not.
        net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
                !(source.is(net.minecraft.tags.DamageTypeTags.IS_FALL) && com.foglurker.world.KnockedOff.spareFall(entity)));
        net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.ALLOW_DEATH.register(
                (entity, source, amount) -> com.foglurker.brain.Puppets.allowDeath(entity));
        com.foglurker.world.InterventionEvents.register(); // the Crucifix
        // Santa's list: innocent animals and villagers killed by a player (a death another mod stopped never gets here).
        net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DEATH.register(
                com.foglurker.brain.NaughtyOrNice::onDeath);
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            LurkerDirector.onServerTick(server);
            AfkTracker.onServerTick(server);
        });

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayer p = handler.getPlayer();
            AfkTracker.onLogin(p);
            PlayerEvents.onLogin(p);
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            ServerPlayer p = handler.getPlayer();
            PlayerEvents.onLogout(p);
            com.foglurker.world.CameraModes.forget(p.getUUID());
            com.foglurker.brain.WinterOmens.forget(p.getUUID()); // (its waits: bounded by the players online)
            com.foglurker.brain.Visions.forget(p.getUUID());
            AfkTracker.onLogout(p);
            SleepParalysis.onLogout(p);
            com.foglurker.world.UnderTheBed.onLogout(p);
            BehaviorTracker.onLogout(p);
        });
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> AfkTracker.onMovedByGame(newPlayer));
        ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, from, to) -> AfkTracker.onMovedByGame(player));

        ServerMessageEvents.CHAT_MESSAGE.register((message, sender, params) -> {
            String text = message.signedContent();
            AfkTracker.onChat(sender);
            BehaviorTracker.onChat(sender, text);
        });

        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            if (!world.isClientSide()) {
                AfkTracker.onActivity(player);
                PlayerEvents.onUseBlock(player, world, hand, hit);
                BehaviorTracker.onUseBlock(player, hit.getBlockPos());
            }
            return InteractionResult.PASS;
        });
        UseItemCallback.EVENT.register((player, world, hand) -> {
            if (!world.isClientSide()) {
                AfkTracker.onActivity(player);
            }
            return net.minecraft.world.InteractionResultHolder.pass(player.getItemInHand(hand));
        });
        UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (!world.isClientSide()) {
                AfkTracker.onActivity(player);
            }
            return InteractionResult.PASS;
        });
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (!world.isClientSide()) {
                AfkTracker.onActivity(player);
            }
            return InteractionResult.PASS;
        });
        AttackBlockCallback.EVENT.register((player, world, hand, pos, direction) -> {
            if (!world.isClientSide()) {
                AfkTracker.onActivity(player);
            }
            return InteractionResult.PASS;
        });
        PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, blockEntity) -> {
            AfkTracker.onActivity(player);
            if (player instanceof net.minecraft.server.level.ServerPlayer sp) {
                com.foglurker.brain.NaughtyOrNice.onBlockBroken(sp, state); // (a crop harvested, or torn up)
            }
        });

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> FogLurkerCommands.register(dispatcher));
    }

    // ------------------------------------------------------------------ called by the mixins

    /** The end of every player's tick on the server (PlayerMixin), like Forge's PlayerTickEvent END. */
    public static void onServerPlayerTick(ServerPlayer p) {
        if (com.foglurker.world.WorldSetup.dormant()) {
            return; // (the world is not set up yet)
        }
        BehaviorTracker.onPlayerTick(p);
        SleepParalysis.onPlayerTick(p);
        com.foglurker.world.UnderTheBed.onPlayerTick(p);
    }

    /** A block was placed by a player (BlockItemMixin): counts as activity. */
    public static void onPlaced(Player player) {
        AfkTracker.onActivity(player);
    }

    /** A menu opened for a player (ServerPlayerMixin). */
    public static void onMenuOpened(ServerPlayer p, AbstractContainerMenu menu) {
        BehaviorTracker.onContainer(p, menu);
    }
}
