package com.foglurker.client;

import com.foglurker.config.FogLurkerConfig;
import com.foglurker.entity.FogLurkerEntity;
import com.foglurker.network.AlwaysFogPacket;
import com.foglurker.network.ApparitionPacket;
import com.foglurker.network.DebugPacket;
import com.foglurker.network.FogPacket;
import com.foglurker.network.ScarePacket;
import com.foglurker.network.SleepVisionPacket;
import com.foglurker.registry.ModEntities;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

/** The client side: renderers, the HUD layers, the per-tick effects and what the server sends. */
public final class ClientSetup implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        FogLurkerConfig.CLIENT_SPEC.load(FabricLoader.getInstance().getConfigDir().resolve("foglurker-client.toml"));
        FogLurkerEntity.clientTicker = e -> {
            DisguiseCache.tick(e);
            LurkerSounds.tick(e);
        };

        EntityModelLayerRegistry.registerModelLayer(CrawlerModel.LAYER, CrawlerModel::createBodyLayer);
        EntityModelLayerRegistry.registerModelLayer(BigLurkerModel.LAYER, BigLurkerModel::createBodyLayer);
        EntityRendererRegistry.register(ModEntities.FOG_LURKER.get(), FogLurkerRenderer::new);
        // (The present's bow has see-through pixels.)
        net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap.INSTANCE.putBlock(
                com.foglurker.registry.ModBlocks.CORRUPTED_PRESENT.get(), net.minecraft.client.renderer.RenderType.cutout());

        // Under everything (so "RUN!" and the chat stay readable): the fog veil and the dark edges (GuiMixin).
        // Over the darkening sleep screen, the faint picture after sleep paralysis; over everything, the dark red pulse
        // when it reveals itself.
        HudRenderCallback.EVENT.register((graphics, delta) -> {
            SleepVision.render(graphics, delta);
            ClientEffects.renderOverlay(graphics, delta);
        });

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            WarningScreen.tick(mc);
            WorldSetupScreen.tick(mc);
            ClientEffects.onClientTick(mc);
            ClientDebug.onClientTick();
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> ClientEffects.onLoggingOut());
        // The seasonal title screen's switch (see SeasonalMenu).
        net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (screen instanceof net.minecraft.client.gui.screens.TitleScreen && SeasonalMenu.initialize()) {
                net.fabricmc.fabric.api.client.screen.v1.Screens.getButtons(screen).add(SeasonalMenu.button());
            }
            WarningScreen.onScreenInit(screen); // (the warning before a new world is made)
        });

        WorldRenderEvents.LAST.register(ctx -> DepthFog.onEndMain(ctx.camera(), ctx.positionMatrix(), ctx.projectionMatrix(),
                ctx.tickCounter().getGameTimeDeltaPartialTick(false)));
        net.fabricmc.fabric.api.client.rendering.v1.CoreShaderRegistrationCallback.EVENT.register(ctx -> {
            // A reload closes the old shader: never keep one that failed to load again (a deleted program).
            DepthFog.setShader(null);
            try {
                ctx.register(com.foglurker.FogLurkerMod.id("depth_fog"), com.mojang.blaze3d.vertex.DefaultVertexFormat.POSITION,
                        DepthFog::setShader);
            } catch (Exception e) {
                // A graphics driver that will not compile it: the fog veil over the screen still shows the fog.
                com.foglurker.FogLurkerMod.LOGGER.warn("Fog Lurker: its own fog shader could not be loaded ({}); using the fog veil only", e.toString());
            }
        });

        // What the server sends (handled on the client thread).
        ClientPlayNetworking.registerGlobalReceiver(FogPacket.TYPE, (p, ctx) -> ctx.client().execute(() -> ClientEffects.setFogTarget(p.intensity(), p.beatGap())));
        ClientPlayNetworking.registerGlobalReceiver(ScarePacket.TYPE, (p, ctx) -> ctx.client().execute(() -> ClientEffects.scare(p.durationTicks(), p.face())));
        ClientPlayNetworking.registerGlobalReceiver(ApparitionPacket.TYPE, (p, ctx) -> ctx.client().execute(Apparitions::spawn));
        ClientPlayNetworking.registerGlobalReceiver(AlwaysFogPacket.TYPE, (p, ctx) -> ctx.client().execute(() -> ClientEffects.setAlwaysFog(p.level())));
        ClientPlayNetworking.registerGlobalReceiver(SleepVisionPacket.TYPE, (p, ctx) -> ctx.client().execute(() -> SleepVision.show(p.picture(), p.words())));
        // /foglurker debugeverything (a dev tool, off unless the config turns it on)
        ClientPlayNetworking.registerGlobalReceiver(DebugPacket.TYPE, (p, ctx) -> ctx.client().execute(ClientDebug::run));
        ClientPlayNetworking.registerGlobalReceiver(com.foglurker.network.FogSurgePacket.TYPE,
                (p, ctx) -> ctx.client().execute(() -> ClientEffects.fogSurge(p.holdTicks())));
        ClientPlayNetworking.registerGlobalReceiver(com.foglurker.network.OmenPacket.TYPE,
                (p, ctx) -> ctx.client().execute(() -> ClientOmens.handle(p.kind(), p.ticks(), p.positions())));
        ClientPlayNetworking.registerGlobalReceiver(com.foglurker.network.ChaseMusicPacket.TYPE,
                (p, ctx) -> ctx.client().execute(() -> ChaseMusic.set(p.play())));
        ClientPlayNetworking.registerGlobalReceiver(com.foglurker.network.UnderBedPacket.TYPE,
                (p, ctx) -> ctx.client().execute(() -> UnderBed.show(p.ticks())));

        if (Boolean.getBoolean("foglurker.showcase")) {
            try { // dev only: the class is not in the jar
                Class.forName("com.foglurker.dev.FabricShowcase").getMethod("init").invoke(null);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("showcase needs the dev classes", e);
            }
        }
    }
}
