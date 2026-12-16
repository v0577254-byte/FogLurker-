package com.foglurker.world;

import com.foglurker.brain.DivineIntervention;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/** NeoForge's hooks for the Crucifix (see DivineIntervention): as on Forge. */
public final class InterventionEvents {
    private InterventionEvents() {
    }

    public static void register() {
        // The last moment before a hit lands: after armour (and after every other mod's change to it: LOWEST), before
        // health is taken and before a Totem of Undying is looked at. NeoForge takes absorption hearts off only after
        // this event, so they are taken off here: a hit they soak up is no killing blow. A Crucifix that answers the
        // killing blow takes the whole hit away, so no totem is ever used for it.
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (LivingDamageEvent.Pre e) -> {
            if (e.getEntity() instanceof ServerPlayer p
                    && DivineIntervention.tryIntervene(p, e.getSource(), Math.max(0F, e.getNewDamage() - p.getAbsorptionAmount()))) {
                e.setNewDamage(0F);
            }
        });
        // A hand or cloud left over from a scene that is no longer running (a crash or a restart mid-scene) never comes back.
        NeoForge.EVENT_BUS.addListener((EntityJoinLevelEvent e) -> {
            if (!e.getLevel().isClientSide() && DivineIntervention.isOrphan(e.getEntity())) {
                e.setCanceled(true);
            }
        });
    }
}
