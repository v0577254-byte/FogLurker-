package com.foglurker;

import com.foglurker.brain.LurkerDirector;
import com.foglurker.command.FogLurkerCommands;
import com.foglurker.learning.BehaviorTracker;
import com.foglurker.world.AfkTracker;
import com.foglurker.world.PlayerEvents;
import com.foglurker.world.SleepParalysis;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.ServerChatEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.entity.player.Player;

/**
 * Wires NeoForge's events (and the mixins' hooks, shared with the Fabric build) to the mod's handlers. Every
 * listener here only watches, except the spared fall, the puppets' death and the crucifix (InterventionEvents).
 */
public final class ModEvents {
    private ModEvents() {
    }

    public static void register() {
        var bus = NeoForge.EVENT_BUS;
        bus.addListener((ServerAboutToStartEvent e) -> com.foglurker.world.VillageWells.onServerStarting(e.getServer()));
        bus.addListener((ServerStartedEvent e) -> {
            PlayerEvents.onServerStarted();
            com.foglurker.world.WorldSetup.onStart(e.getServer()); // (a new world waits for its setup)
        });
        bus.addListener((ServerStoppingEvent e) -> LurkerDirector.onServerStopping(e.getServer()));
        // Everything the mod keeps in memory for a running world is cleared in one place (each class registers its own).
        bus.addListener((ServerStoppedEvent e) -> com.foglurker.world.ServerStateReset.resetAll());
        // The creature left the world for any reason (killed, vanished, chunk unloaded): its encounter is over.
        bus.addListener((EntityLeaveLevelEvent e) -> {
            if (!e.getLevel().isClientSide() && e.getEntity() instanceof com.foglurker.entity.FogLurkerEntity l) {
                if ((!l.isRemoved() || !l.getRemovalReason().shouldDestroy()) && l.brain() != null && !l.brain().isEnded()) {
                    // Not removed, only unloaded (it is never saved, so vanilla keeps it in memory): it must not wake
                    // up again later, hunting, where the director can no longer see it.
                    l.brain().onUnloaded();
                }
                LurkerDirector.onRemoved(l);
            }
        });
        // Knocked off your tower by it: the blow hurt, the fall does not.
        bus.addListener((LivingIncomingDamageEvent e) -> {
            if (!e.getEntity().level().isClientSide() && e.getSource().is(net.minecraft.tags.DamageTypeTags.IS_FALL)
                    && com.foglurker.world.KnockedOff.spareFall(e.getEntity())) {
                e.setCanceled(true);
            }
        });
        // A puppet pillager killed: no body, no loot, no experience. It just comes apart.
        bus.addListener(EventPriority.HIGH, (LivingDeathEvent e) -> {
            if (!e.getEntity().level().isClientSide() && !com.foglurker.brain.Puppets.allowDeath(e.getEntity())) {
                e.setCanceled(true);
            }
        });
        com.foglurker.world.InterventionEvents.register(); // the Crucifix
        // Santa's list: innocent animals and villagers killed by a player (a death another mod stopped never gets here).
        bus.addListener(EventPriority.LOWEST, false, (LivingDeathEvent e) -> {
            if (!e.getEntity().level().isClientSide()) {
                com.foglurker.brain.NaughtyOrNice.onDeath(e.getEntity(), e.getSource());
            }
        });
        bus.addListener((ServerTickEvent.Post e) -> {
            LurkerDirector.onServerTick(e.getServer());
            AfkTracker.onServerTick(e.getServer());
        });

        bus.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) {
                AfkTracker.onLogin(p);
                PlayerEvents.onLogin(p);
            }
        });
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) {
                PlayerEvents.onLogout(p);
                com.foglurker.world.CameraModes.forget(p.getUUID());
                com.foglurker.brain.WinterOmens.forget(p.getUUID()); // (its waits: bounded by the players online)
                com.foglurker.brain.Visions.forget(p.getUUID());
                AfkTracker.onLogout(p);
                SleepParalysis.onLogout(p);
                com.foglurker.world.UnderTheBed.onLogout(p);
                BehaviorTracker.onLogout(p);
            }
        });
        bus.addListener((PlayerEvent.PlayerRespawnEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) {
                AfkTracker.onMovedByGame(p);
            }
        });
        bus.addListener((PlayerEvent.PlayerChangedDimensionEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) {
                AfkTracker.onMovedByGame(p);
            }
        });

        // (Only a message that is actually sent: one another mod cancelled never reaches here.)
        bus.addListener(EventPriority.LOWEST, false, (ServerChatEvent e) -> {
            AfkTracker.onChat(e.getPlayer());
            BehaviorTracker.onChat(e.getPlayer(), e.getRawText());
        });

        bus.addListener((PlayerInteractEvent.RightClickBlock e) -> {
            if (!e.getLevel().isClientSide()) {
                AfkTracker.onActivity(e.getEntity());
                PlayerEvents.onUseBlock(e.getEntity(), e.getLevel(), e.getHand(), e.getHitVec());
                BehaviorTracker.onUseBlock(e.getEntity(), e.getPos());
            }
        });
        bus.addListener((PlayerInteractEvent.RightClickItem e) -> {
            if (!e.getLevel().isClientSide()) {
                AfkTracker.onActivity(e.getEntity());
            }
        });
        bus.addListener((PlayerInteractEvent.EntityInteract e) -> {
            if (!e.getLevel().isClientSide()) {
                AfkTracker.onActivity(e.getEntity());
            }
        });
        // (Fabric's one entity-use callback covers both: armour stands only ever get this "interact at" one.)
        bus.addListener((PlayerInteractEvent.EntityInteractSpecific e) -> {
            if (!e.getLevel().isClientSide()) {
                AfkTracker.onActivity(e.getEntity());
            }
        });
        bus.addListener((AttackEntityEvent e) -> {
            if (!e.getEntity().level().isClientSide()) {
                AfkTracker.onActivity(e.getEntity());
            }
        });
        bus.addListener((PlayerInteractEvent.LeftClickBlock e) -> {
            if (!e.getLevel().isClientSide()) {
                AfkTracker.onActivity(e.getEntity());
            }
        });
        bus.addListener(EventPriority.LOWEST, false, (BlockEvent.BreakEvent e) -> {
            if (!e.getLevel().isClientSide() && !(e.getPlayer() instanceof net.neoforged.neoforge.common.util.FakePlayer)) {
                AfkTracker.onActivity(e.getPlayer());
                if (e.getPlayer() instanceof ServerPlayer sp) {
                    com.foglurker.brain.NaughtyOrNice.onBlockBroken(sp, e.getState()); // (a crop harvested, or torn up)
                }
            }
        });
        bus.addListener(EventPriority.LOWEST, false, (BlockEvent.FarmlandTrampleEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer sp) {
                com.foglurker.brain.NaughtyOrNice.onFarmlandTrampled(sp);
            }
        });

        bus.addListener((RegisterCommandsEvent e) -> FogLurkerCommands.register(e.getDispatcher()));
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
