package com.foglurker.client;

import com.foglurker.FogLurkerMod;
import com.foglurker.config.FogLurkerConfig;
import com.foglurker.entity.FogLurkerEntity;
import com.foglurker.registry.ModEntities;
import com.foglurker.util.Loader;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

/**
 * The client side: renderers, the HUD layers, the per-tick effects and what the server sends (see ClientPackets).
 * Only ever called from FogLurkerMod on a client.
 */
public final class ClientSetup {
    private ClientSetup() {
    }

    public static void init(IEventBus modBus) {
        FogLurkerConfig.CLIENT_SPEC.load(Loader.configDir().resolve("foglurker-client.toml"));
        FogLurkerEntity.clientTicker = e -> {
            DisguiseCache.tick(e);
            LurkerSounds.tick(e);
        };

        modBus.addListener((EntityRenderersEvent.RegisterLayerDefinitions e) -> {
            e.registerLayerDefinition(CrawlerModel.LAYER, CrawlerModel::createBodyLayer);
            e.registerLayerDefinition(BigLurkerModel.LAYER, BigLurkerModel::createBodyLayer);
        });
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) ->
                e.registerEntityRenderer(ModEntities.FOG_LURKER.get(), FogLurkerRenderer::new));
        // (The present's bow has see-through pixels.)
        modBus.addListener((FMLClientSetupEvent e) -> e.enqueueWork(() ->
                setCutout(com.foglurker.registry.ModBlocks.CORRUPTED_PRESENT.get())));
        modBus.addListener((RegisterShadersEvent e) -> {
            // A reload closes the old shader: never keep one that failed to load again (a deleted program).
            DepthFog.setShader(null);
            try {
                e.registerShader(new ShaderInstance(e.getResourceProvider(), FogLurkerMod.id("depth_fog"),
                        com.mojang.blaze3d.vertex.DefaultVertexFormat.POSITION), DepthFog::setShader);
            } catch (Exception ex) {
                // A graphics driver that will not compile it: the fog veil over the screen still shows the fog.
                FogLurkerMod.LOGGER.warn("Fog Lurker: its own fog shader could not be loaded ({}); using the fog veil only", ex.toString());
            }
        });

        // Over the whole HUD: the faint picture after sleep paralysis, the fog veil and the dark red pulse
        // (the veil under the HUD is drawn by GuiMixin, as on Fabric).
        NeoForge.EVENT_BUS.addListener((RenderGuiEvent.Post e) -> {
            SleepVision.render(e.getGuiGraphics(), e.getPartialTick());
            ClientEffects.renderOverlay(e.getGuiGraphics(), e.getPartialTick());
        });
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> {
            WarningScreen.tick(net.minecraft.client.Minecraft.getInstance());
            WorldSetupScreen.tick(net.minecraft.client.Minecraft.getInstance());
            ClientEffects.onClientTick(net.minecraft.client.Minecraft.getInstance());
            ClientDebug.onClientTick();
        });
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> ClientEffects.onLoggingOut());
        // The seasonal title screen's switch (see SeasonalMenu).
        NeoForge.EVENT_BUS.addListener((ScreenEvent.Init.Post e) -> {
            if (e.getScreen() instanceof net.minecraft.client.gui.screens.TitleScreen && SeasonalMenu.initialize()) {
                e.addListener(SeasonalMenu.button());
            }
            WarningScreen.onScreenInit(e.getScreen()); // (the warning before a new world is made)
        });
        NeoForge.EVENT_BUS.addListener((RenderLevelStageEvent e) -> {
            if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_WEATHER) {
                WorldFog.save(); // (the world's fog, while it is still set: Minecraft switches it off before AFTER_LEVEL)
            } else if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL) {
                // Drawn with the world's fog, as on Fabric (its last world stage still has it): the tree apparition's
                // body is meant to stand in the fog like everything else.
                WorldFog.restore();
                try {
                    DepthFog.onEndMain(e.getCamera(), e.getModelViewMatrix(), e.getProjectionMatrix(),
                            e.getPartialTick().getGameTimeDeltaPartialTick(false));
                } finally {
                    net.minecraft.client.renderer.FogRenderer.setupNoFog();
                }
            }
        });

        if (Boolean.getBoolean("foglurker.showcase")) {
            try { // dev only: the class is not in the jar
                Class.forName("com.foglurker.dev.DevShowcase").getMethod("init").invoke(null);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("showcase needs the dev classes", e);
            }
        }
    }

    @SuppressWarnings("deprecation")
    private static void setCutout(net.minecraft.world.level.block.Block block) {
        ItemBlockRenderTypes.setRenderLayer(block, RenderType.cutout());
    }
}
