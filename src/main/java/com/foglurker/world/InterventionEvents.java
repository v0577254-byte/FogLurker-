package com.foglurker.world;

import com.foglurker.FogLurkerMod;
import com.foglurker.brain.DivineIntervention;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Forge's hooks for the Crucifix (see DivineIntervention). */
@Mod.EventBusSubscriber(modid = FogLurkerMod.MOD_ID)
public final class InterventionEvents {
    private InterventionEvents() {
    }

    /**
     * The last moment before a hit lands: after armour and absorption, before health is taken and before a Totem of
     * Undying is looked at; and after every other mod's change to the hit (LOWEST, as on NeoForge), so what it answers
     * is the hit that really lands. A Crucifix that answers the killing blow cancels the hit, so no totem is ever used for
     * it.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDamage(LivingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && DivineIntervention.tryIntervene(p, event.getSource(), event.getAmount())) {
            event.setCanceled(true);
        }
    }

    /** A hand or cloud left over from a scene that is no longer running (a crash or a restart mid-scene) never comes back. */
    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && DivineIntervention.isOrphan(event.getEntity())) {
            event.setCanceled(true);
        }
    }
}
