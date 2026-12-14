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

    // The sounds of its body, played on each player's own game in time with its animations (client/LurkerSounds).
    public static final RegistryObject<SoundEvent> STEP = register("lurker.step");
    public static final RegistryObject<SoundEvent> STEP_SPRINT = register("lurker.step_sprint");
    public static final RegistryObject<SoundEvent> TAIL_DRAG = register("lurker.tail_drag");
    public static final RegistryObject<SoundEvent> BREATHE = register("lurker.breathe");
    public static final RegistryObject<SoundEvent> JAW_CLACK = register("lurker.jaw_clack");
    public static final RegistryObject<SoundEvent> BONE_CRACK = register("lurker.bone_crack");
    public static final RegistryObject<SoundEvent> ALERT = register("lurker.alert");
    public static final RegistryObject<SoundEvent> STAND_CREAK = register("lurker.stand_creak");
    public static final RegistryObject<SoundEvent> DEATH_FALL = register("lurker.death_fall");
    public static final RegistryObject<SoundEvent> HANG_CREAK = register("lurker.hang_creak");

    /** The enraged chase (music, played only to the one it is chasing; see client/ChaseMusic). */
    public static final RegistryObject<SoundEvent> CHASE_MUSIC = register("music.chase");
    /** The crucifix: the rumble, the clouds parting and the chord. */
    public static final RegistryObject<SoundEvent> DIVINE_INTERVENTION = register("event.divine_intervention");
    /** The winter omens: a cracked bell tolling far away, and the sky opening for nothing. */
    public static final RegistryObject<SoundEvent> CHURCH_BELL = register("omen.church_bell");
    public static final RegistryObject<SoundEvent> FALSE_SALVATION = register("omen.false_salvation");

    /**
     * The sudden sounds of the hauntings, one sound event each ({@code foglurker:scare.*}), so they can be replaced
     * with recordings without touching code: point the event at your own .ogg in a resource pack's (or this mod's)
     * {@code assets/foglurker/sounds.json}. Every one has sounds of the mod's own (assets/foglurker/sounds/scare/). A
     * player without the mod on their game hears {@link #vanilla()} directly, a different vanilla sound for each.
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
