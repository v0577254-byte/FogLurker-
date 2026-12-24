package com.foglurker.world;

import com.foglurker.brain.DivineIntervention;
import com.foglurker.entity.FogLurkerEntity;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;

/**
 * Fabric's hooks for the Crucifix (see DivineIntervention). Fabric has no "after armour, before the totem" damage
 * event, so: the health before a Fog Lurker's hit is noted when the hit starts (ALLOW_DAMAGE), and if that hit is
 * fatal, ALLOW_DEATH (which runs before any Totem of Undying is looked at) lets the crucifix answer it, puts the health
 * back as it was and cancels the death. So, as on Forge, the blow does nothing and no totem is used for it.
 */
public final class InterventionEvents {
    /** The one hit being taken right now (hits are taken one at a time, on the server thread). */
    private static UUID hitOn;
    private static float healthBefore;
    private static float absorptionBefore;

    private InterventionEvents() {
    }

    public static void register() {
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            if (entity instanceof ServerPlayer p && source.getEntity() instanceof FogLurkerEntity) {
                hitOn = p.getUUID();
                healthBefore = p.getHealth();
                absorptionBefore = p.getAbsorptionAmount();
            }
            return true;
        });
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
            if (entity.getUUID().equals(hitOn)) {
                hitOn = null; // (it was not fatal)
            }
        });
        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
            if (!(entity instanceof ServerPlayer p)) {
                return true;
            }
            boolean noted = p.getUUID().equals(hitOn);
            hitOn = null;
            if (!DivineIntervention.tryIntervene(p, source, Float.MAX_VALUE)) { // (it has already taken all their health)
                return true;
            }
            p.setHealth(noted ? Math.max(1F, healthBefore) : 1F);
            if (noted) {
                p.setAbsorptionAmount(absorptionBefore);
            }
            return false;
        });
        // A hand or cloud left over from a scene that is no longer running (a crash or a restart mid-scene) never
        // stays. (Removed on a later server task: not from inside the entity manager's own callback.)
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (DivineIntervention.isOrphan(entity)) {
                MinecraftServer server = level.getServer();
                server.tell(new TickTask(server.getTickCount(), () -> {
                    if (!entity.isRemoved()) {
                        entity.discard();
                    }
                }));
            }
        });
    }
}
