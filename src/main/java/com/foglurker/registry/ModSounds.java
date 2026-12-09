package com.foglurker.registry;

import com.foglurker.FogLurkerMod;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, FogLurkerMod.MOD_ID);

    public static final RegistryObject<SoundEvent> SCREAM = register("lurker.scream");
    public static final RegistryObject<SoundEvent> REVEAL = register("lurker.reveal");
    public static final RegistryObject<SoundEvent> WHISPER = register("lurker.whisper");
    public static final RegistryObject<SoundEvent> VANISH = register("lurker.vanish");
    public static final RegistryObject<SoundEvent> HEARTBEAT = register("lurker.heartbeat");
    public static final RegistryObject<SoundEvent> HURT = register("lurker.hurt");
    public static final RegistryObject<SoundEvent> ATTACK = register("lurker.attack");
    /** Its whispers in your ear: "can you see me", "dont be scared", "interesting house". */
    public static final RegistryObject<SoundEvent> WHISPER_SEE = register("lurker.whisper_see");
    public static final RegistryObject<SoundEvent> WHISPER_SCARED = register("lurker.whisper_scared");
    public static final RegistryObject<SoundEvent> WHISPER_HOUSE = register("lurker.whisper_house");

    /**
     * The sudden sounds of the hauntings, one sound event each ({@code foglurker:scare.*}), so they can be replaced
     * with recordings without touching code: point the event at your own .ogg in a resource pack's (or this mod's)
     * {@code assets/foglurker/sounds.json}. Five have sounds of the mod's own (made by tools/make_scare_sounds.py: the
     * heartbeat, the hum, the fog whisper, the sniffing and the wall slam); the rest play a vanilla sound, no two the
     * same. A player without the mod on their game hears {@link #vanilla()} directly.
     */
    public enum Scare {
        SCREAM_BEHIND("scare.scream_behind", () -> SoundEvents.ENDERMAN_SCREAM),
        ROAR_FAR("scare.roar_far", () -> SoundEvents.WARDEN_ROAR),
        WHISPER_EAR("scare.whisper_ear", () -> SoundEvents.AMBIENT_CAVE.value()),
        FOG_WHISPER("scare.fog_whisper", () -> SoundEvents.AMBIENT_CAVE.value()),
        HEARTBEAT("scare.heartbeat", () -> SoundEvents.WARDEN_HEARTBEAT),
        FACE_SHRIEK("scare.face_shriek", () -> SoundEvents.GHAST_SCREAM),
        FACE_SCREAM("scare.face_scream", () -> SoundEvents.FOX_SCREECH),
        SHRIEK("scare.shriek", () -> SoundEvents.SCULK_SHRIEKER_SHRIEK),
        DISTANT_SCREAM("scare.distant_scream", () -> SoundEvents.PLAYER_HURT),
        SNIFF("scare.sniff", () -> SoundEvents.WARDEN_SNIFF),
        GIGGLE("scare.giggle", () -> SoundEvents.WITCH_CELEBRATE),
        WALL_SLAM("scare.wall_slam", () -> SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR),
        GLASS_BREAK("scare.glass_break", () -> SoundEvents.GLASS_BREAK),
        HUM("scare.hum", () -> SoundEvents.ENDERMAN_STARE);

        private final RegistryObject<SoundEvent> own;
        private final java.util.function.Supplier<SoundEvent> vanilla;

        Scare(String name, java.util.function.Supplier<SoundEvent> vanilla) {
            this.own = register(name);
            this.vanilla = vanilla;
        }

        public SoundEvent own() {
            return own.get();
        }

        public SoundEvent vanilla() {
            return vanilla.get();
        }
    }

    static {
        Scare.values(); // (registered with the rest, before the registry event)
    }

    private ModSounds() {
    }

    private static RegistryObject<SoundEvent> register(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(FogLurkerMod.id(name)));
    }
}
