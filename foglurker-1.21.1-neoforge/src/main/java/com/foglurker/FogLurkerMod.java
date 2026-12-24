package com.foglurker;

import com.foglurker.config.FogLurkerConfig;
import com.foglurker.network.ModNetwork;
import com.foglurker.registry.ModEffects;
import com.foglurker.registry.ModEntities;
import com.foglurker.registry.ModItems;
import com.foglurker.registry.ModSounds;
import com.foglurker.util.Loader;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Fog Lurker: a horror creature that studies how players move, type and sound,
 * then wears their faces (or their pets) to lure their friends into the woods.
 */
@Mod(FogLurkerMod.MOD_ID)
public final class FogLurkerMod {
    public static final String MOD_ID = "foglurker";
    public static final Logger LOGGER = LogUtils.getLogger();

    /** The running server (integrated or dedicated), or null between worlds. */
    private static volatile @Nullable MinecraftServer server;
    private static boolean registered;

    public FogLurkerMod(IEventBus modBus, Dist dist) {
        FogLurkerConfig.COMMON_SPEC.load(Loader.configDir().resolve("foglurker-common.toml"));
        FogLurkerConfig.update(); // an old file still at an old default gets the new one, once
        // NeoForge keeps every registry open for the whole registration phase: the mod's own (shared with the Fabric
        // build) registers everything in one go at the first registration event, in the order it depends on.
        modBus.addListener((RegisterEvent e) -> {
            if (!registered) {
                registered = true;
                ModSounds.register();
                ModEffects.register();
                ModEntities.register();
                com.foglurker.world.DryLandStructure.register();
                com.foglurker.registry.ModBlocks.register(); // (before the items: the present's item goes with its block)
                ModItems.register();
            }
        });
        modBus.addListener((EntityAttributeCreationEvent e) -> ModEntities.attributes(e));
        modBus.addListener(com.foglurker.registry.ModItems::creativeTabs);
        modBus.addListener(com.foglurker.registry.ModBlocks::creativeTabs);
        modBus.addListener(ModNetwork::register);
        NeoForge.EVENT_BUS.addListener((ServerAboutToStartEvent e) -> server = e.getServer());
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> server = null);
        ModEvents.register();
        if (dist.isClient()) {
            com.foglurker.client.ClientSetup.init(modBus);
        }
    }

    public static @Nullable MinecraftServer server() {
        return server;
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
