package com.foglurker.test;

import com.foglurker.FogLurkerMod;
import com.foglurker.client.ClientEffects;
import com.foglurker.entity.Disguise;
import com.foglurker.entity.FogLurkerEntity;
import com.foglurker.registry.ModEntities;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Dev-only visual check (never shipped): run with -Dfoglurker.showcase=true in a world named
 * "FogShowcase". Lines up every disguise, then takes screenshots with and without the fog.
 */
@Mod.EventBusSubscriber(modid = FogLurkerMod.MOD_ID, value = Dist.CLIENT)
public final class ClientShowcase {
    private static final boolean ENABLED = Boolean.getBoolean("foglurker.showcase");
    private static int ticks;
    private static int stageX;
    private static int stageY;
    private static int stageZ;

    private ClientShowcase() {
    }

    /** "-nofog" scenes: act like a rendering mod with its fog switch off (Minecraft's fog step never reaches anyone). */
    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.HIGHEST)
    public static void onRenderFog(net.minecraftforge.client.event.ViewportEvent.RenderFog event) {
        if (ENABLED && System.getProperty("foglurker.scene", "").endsWith("-nofog")) {
            event.setNearPlaneDistance(1.0E6F);
            event.setFarPlaneDistance(2.0E6F);
            event.setCanceled(true);
        }
    }

    /** "-dh" scenes: act like Distant Horizons, which lets the fog step run and then pushes the fog out of sight. */
    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.LOWEST, receiveCanceled = true)
    public static void onRenderFogLast(net.minecraftforge.client.event.ViewportEvent.RenderFog event) {
        if (ENABLED && System.getProperty("foglurker.scene", "").contains("-dh")) {
            event.setNearPlaneDistance(1.0E6F);
            event.setFarPlaneDistance(2.0E6F);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (!ENABLED || event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if ("menu".equals(System.getProperty("foglurker.scene"))) {
            menuScene(mc);
            return;
        }
        MinecraftServer server = mc.getSingleplayerServer();
        if (mc.level == null || mc.player == null || server == null) {
            return;
        }
        ticks++;
        if ("snow".equals(System.getProperty("foglurker.scene"))) {
            snowScene(mc, server);
            return;
        }
        if ("upright".equals(System.getProperty("foglurker.scene"))) {
            uprightScene(mc, server);
            return;
        }
        if ("guide".equals(System.getProperty("foglurker.scene"))) {
            guideScene(mc);
            return;
        }
        if (System.getProperty("foglurker.scene", "").startsWith("omens")) {
            omensScene(mc, server);
            return;
        }
        if ("kick".equals(System.getProperty("foglurker.scene"))) {
            kickScene(mc, server);
            return;
        }
        if ("climbside".equals(System.getProperty("foglurker.scene"))) {
            climbSideScene(mc, server);
            return;
        }
        if ("climbdig".equals(System.getProperty("foglurker.scene"))) {
            climbDigScene(mc, server);
            return;
        }
        if ("bunkerdoor".equals(System.getProperty("foglurker.scene"))) {
            bunkerDoorScene(mc, server);
            return;
        }
        if ("armor".equals(System.getProperty("foglurker.scene"))) {
            armorScene(mc, server);
            return;
        }
        if ("sleepwords".equals(System.getProperty("foglurker.scene"))) {
            sleepWordsScene(mc, server);
            return;
        }
        if ("scares".equals(System.getProperty("foglurker.scene"))) {
            scaresScene(mc, server);
            return;
        }
        if ("structures".equals(System.getProperty("foglurker.scene"))) {
            structuresScene(mc, server);
            return;
        }
        if ("tower".equals(System.getProperty("foglurker.scene")) || "towerbig".equals(System.getProperty("foglurker.scene"))) {
            towerScene(mc, server);
            return;
        }
        if (System.getProperty("foglurker.scene", "").startsWith("wild")) {
            wildScene(mc, server);
            return;
        }
        if ("newstuff".equals(System.getProperty("foglurker.scene"))) {
            newStuffScene(mc, server);
            return;
        }
        if ("keyhistory".equals(System.getProperty("foglurker.scene"))) {
            keyHistoryScene(mc);
            return;
        }
        if ("surge".equals(System.getProperty("foglurker.scene"))) {
            surgeScene(mc, server);
            return;
        }
        String scene = System.getProperty("foglurker.scene", "");
        if (scene.equals("setup")) {
            setupScene(mc, server);
            return;
        }
        if (scene.equals("mind")) {
            mindScene(mc, server);
            return;
        }
        if (scene.equals("sword")) {
            swordScene(mc, server);
            return;
        }
        if (scene.equals("afk")) {
            afkScene(mc, server);
            return;
        }
        if (scene.equals("sleep")) {
            sleepScene(mc, server);
            return;
        }
        if (scene.equals("portrait")) {
            portraitScene(mc, server);
            return;
        }
        if (scene.equals("newmodel")) {
            newModelScene(mc, server);
            return;
        }
        if (scene.equals("gait")) {
            gaitScene(mc, server);
            return;
        }
        if (scene.equals("views")) {
            viewsScene(mc, server);
            return;
        }
        if (scene.equals("house")) {
            houseScene(mc, server);
            return;
        }
        if (scene.equals("anims")) {
            animsScene(mc, server);
            return;
        }
        if (scene.equals("leap")) {
            leapScene(mc, server);
            return;
        }
        if (scene.equals("anims3")) {
            anims3Scene(mc, server);
            return;
        }
        if (scene.equals("stare")) {
            stareScene(mc, server);
            return;
        }
        if (scene.equals("anims5")) {
            anims5Scene(mc, server);
            return;
        }
        if (scene.equals("smallcrawler")) {
            smallCrawlerScene(mc, server);
            return;
        }
        if (scene.equals("cave")) {
            caveScene(mc, server);
            return;
        }
        if (scene.startsWith("ship")) {
            shipScene(mc, server);
            return;
        }
        if (scene.startsWith("church")) {
            churchScene(mc, server);
            return;
        }
        if (scene.startsWith("crucifix")) {
            crucifixScene(mc, server, scene.contains("escape"));
            return;
        }
        if (scene.startsWith("signs")) {
            signsScene(mc, server);
            return;
        }
        if (scene.startsWith("atmos")) {
            atmosScene(mc, server);
            return;
        }
        if (scene.equals("perf")) {
            perfScene(mc, server);
            return;
        }
        if (scene.startsWith("winter")) {
            winterScene(mc, server);
            return;
        }
        if (scene.startsWith("footprints")) {
            footprintsScene(mc, server, scene.contains("snowing"));
            return;
        }
        if (scene.startsWith("false-salvation")) {
            falseSalvationScene(mc, server);
            return;
        }
        if (scene.startsWith("fogattack")) {
            // "fogattack2" ... "fogattack32": the render distance to test at (default 32).
            String digits = scene.substring("fogattack".length()).replace("-nofog", "").replace("-dh", "").replace("-night", "");
            fogRenderDistance = digits.isEmpty() ? 32 : Integer.parseInt(digits);
            fogAttackScene(mc, server);
            return;
        }
        switch (ticks) {
            case 60 -> {
                mc.options.hideGui = true;
                server.execute(() -> setUp(server));
            }
            case 220 -> shot(mc, "foglurker_disguises.png");
            case 230 -> server.execute(() -> camera(server, CRAWLER_INDEX, 2.0, -3.0, 34F, 16F));
            case 290 -> shot(mc, "foglurker_crawler_front.png");
            case 300 -> server.execute(() -> camera(server, CRAWLER_INDEX, 4.2, 0.3, 90F, 10F));
            case 360 -> shot(mc, "foglurker_crawler_side.png");
            case 370 -> server.execute(() -> camera(server, 0, -2.0, -2.5, -35F, 15F));
            case 430 -> shot(mc, "foglurker_mimic_closeup.png");
            case 440 -> server.execute(() -> swimScene(server));
            case 520 -> shot(mc, "foglurker_swim.png");
            case 530 -> server.execute(() -> sp(server).teleportTo(sp(server).serverLevel(), stageX + 0.5, stageY, stageZ - 3.5, 0F, 14F));
            case 700 -> shot(mc, "foglurker_fog.png");
            case 710 -> server.execute(() -> {
                ServerPlayer p = sp(server);
                p.teleportTo(p.serverLevel(), stageX + 0.5, stageY, stageZ - 6.5, 0F, 8F);
            });
            case 720 -> server.execute(() -> {
                ClientEffects.setFogTarget(0F);
                server.getCommands().performPrefixedCommand(sp(server).createCommandSourceStack().withPermission(2), "foglurker-macarena 2");
            });
            case 790 -> shot(mc, "foglurker_macarena_shoulders.png");
            case 815 -> shot(mc, "foglurker_macarena_head.png");
            case 855 -> shot(mc, "foglurker_macarena_back.png");
            case 878 -> shot(mc, "foglurker_macarena_wiggle.png");
            case 890 -> {
                mc.options.hideGui = false;
                mc.player.connection.sendCommand("foglurker debugeverything");
            }
            case 950 -> mc.setScreen(new net.minecraft.client.gui.screens.ChatScreen(""));
            case 970 -> shot(mc, "foglurker_debug_chat.png");
            case 990 -> mc.stop();
            default -> {
            }
        }
        if (ticks > 540 && ticks < 705) {
            ClientEffects.setFogTarget(0.7F);
        }
    }

    // ------------------------------------------------------------------ apparition, vignette, sinking

    private static FogLurkerEntity sinker;

    private static final class FogLurkerEntityCount {
        static boolean none(MinecraftServer server) {
            return com.foglurker.brain.LurkerDirector.active().isEmpty();
        }
    }

    /**
     * Exactly what a player does: survival, render distance 32, the creature stalks and then attacks, and the
     * fog has to come from the server. Logs how far you can see at each stage.
     */
    private static void fogAttackScene(Minecraft mc, MinecraftServer server) {
        switch (ticks) {
            case 40 -> {
                mc.options.renderDistance().set(fogRenderDistance);
                server.execute(() -> {
                    backToGround(server);
                    ServerPlayer p = sp(server);
                    p.serverLevel().setDayTime(System.getProperty("foglurker.scene", "").contains("-night") ? 18000 : 6000);
                    p.setGameMode(GameType.SURVIVAL);
                    p.setInvulnerable(true);
                });
            }
            case 70 -> server.execute(() -> server.getCommands().performPrefixedCommand(
                    sp(server).createCommandSourceStack().withPermission(2), "foglurker force stalk"));
            case 120, 160 -> logFog(mc, "stalking");
            case 165 -> shot(mc, "foglurker_fog_stalk_rd" + fogRenderDistance + System.getProperty("foglurker.scene", "").replaceAll("^fogattack\\d*", "") + ".png");
            case 170 -> server.execute(() -> {
                var ops = sp(server).createCommandSourceStack().withPermission(2);
                server.getCommands().performPrefixedCommand(ops, "foglurker despawn");
                server.getCommands().performPrefixedCommand(ops, "foglurker force attack");
            });
            case 180, 200, 220, 260 -> logFog(mc, "attacking");
            case 262 -> shot(mc, "foglurker_fog_attack_rd" + fogRenderDistance + System.getProperty("foglurker.scene", "").replaceAll("^fogattack\\d*", "") + ".png");
            case 300 -> mc.stop();
            default -> {
            }
        }
    }

    /** The drops and the sword in the hotbar, then a scare burst at a creature that is hunting you. */
    private static void swordScene(Minecraft mc, MinecraftServer server) {
        switch (ticks) {
            case 40 -> server.execute(() -> {
                ServerPlayer p = sp(server);
                p.serverLevel().setDayTime(18000);
                p.setGameMode(GameType.SURVIVAL);
                p.setInvulnerable(true);
                var inv = p.getInventory();
                inv.clearContent();
                inv.setItem(0, new net.minecraft.world.item.ItemStack(com.foglurker.registry.ModItems.PROTECTOR_OF_THE_FOG.get()));
                inv.setItem(1, new net.minecraft.world.item.ItemStack(com.foglurker.registry.ModItems.FOG_OF_THE_DAY.get(), 5));
                inv.setItem(2, new net.minecraft.world.item.ItemStack(com.foglurker.registry.ModItems.FOG_OF_THE_NIGHT.get(), 5));
                inv.setItem(3, new net.minecraft.world.item.ItemStack(com.foglurker.registry.ModItems.TEETH_OF_THE_LURKER.get(), 2));
                inv.setItem(4, new net.minecraft.world.item.ItemStack(com.foglurker.registry.ModItems.FOGGY_STICK.get()));
                inv.setItem(5, new net.minecraft.world.item.ItemStack(com.foglurker.registry.ModItems.INGOT_OF_THE_FOG.get()));
                inv.selected = 0;
            });
            case 60 -> server.execute(() -> server.getCommands().performPrefixedCommand(
                    sp(server).createCommandSourceStack().withPermission(2), "foglurker force attack"));
            case 110 -> server.execute(() -> {
                ServerPlayer p = sp(server);
                var l = com.foglurker.brain.LurkerDirector.active();
                if (!l.isEmpty()) {
                    var at = l.get(0).position();
                    float yaw = (float) Math.toDegrees(Math.atan2(at.z - p.getZ(), at.x - p.getX())) - 90F;
                    p.teleportTo(p.serverLevel(), p.getX(), p.getY(), p.getZ(), yaw, 0F);
                }
            });
            case 116 -> server.execute(() -> {
                ServerPlayer p = sp(server);
                int reached = com.foglurker.item.ProtectorOfTheFogItem.burst(p.serverLevel(), p, p.getMainHandItem());
                FogLurkerMod.LOGGER.info("Showcase: scare burst reached {}, charges left {}", reached,
                        com.foglurker.item.ProtectorOfTheFogItem.charges(p.getMainHandItem()));
            });
            case 119 -> shot(mc, "foglurker_scare_burst.png");
            case 150 -> FogLurkerMod.LOGGER.info("Showcase: creatures out after the burst: {}", com.foglurker.brain.LurkerDirector.active().size());
            case 200 -> shot(mc, "foglurker_drops_hotbar.png");
            case 220 -> mc.stop();
            default -> {
            }
        }
    }

    /** Types /afk like a player: "AFK" above the hotbar and "<name> went afk" in chat. */
    private static void afkScene(Minecraft mc, MinecraftServer server) {
        switch (ticks) {
            case 60 -> server.execute(() -> sp(server).serverLevel().setDayTime(6000));
            case 80 -> mc.player.connection.sendCommand("afk");
            case 150 -> FogLurkerMod.LOGGER.info("Showcase: afk={} (tick 150, after 70 ticks)", com.foglurker.world.AfkTracker.isAfk(sp(server)));
            case 152 -> shot(mc, "foglurker_afk.png");
            case 160 -> mc.player.connection.sendCommand("afk");
            case 170 -> FogLurkerMod.LOGGER.info("Showcase: afk={} after /afk again", com.foglurker.world.AfkTracker.isAfk(sp(server)));
            case 175 -> shot(mc, "foglurker_afk_back.png");
            case 200 -> mc.stop();
            default -> {
            }
        }
    }

    private static int fogRenderDistance = 32;

    private static void logFog(Minecraft mc, String what) {
        FogLurkerMod.LOGGER.info("Showcase: {} t{}: fog {} -> {}, you can see {} blocks (render distance {} chunks), creatures out: {}",
                what, ticks, String.format("%.2f", ClientEffects.currentFog()), ClientEffects.fogTargetNow(),
                String.format("%.0f", ClientEffects.lastFogFar()), mc.options.getEffectiveRenderDistance(),
                mc.level.getEntitiesOfClass(FogLurkerEntity.class, mc.player.getBoundingBox().inflate(96)).size());
        FogLurkerMod.LOGGER.info("Showcase: world fog shown {} frames, Fog Lurker's own fog {} frames (last second), wisps {}",
                com.foglurker.client.DepthFog.worldFogFramesLastSecond(), com.foglurker.client.DepthFog.framesLastSecond(),
                com.foglurker.client.DepthFog.wispCount());
    }

    private static final String[] SHOW = {"lookout_tower", "abandoned_campfire", "hunters_bunker", "fog_well",
            "abandoned_castle", "fortified_castle"};
    private static BlockPos showAt;
    private static net.minecraft.world.level.levelgen.structure.BoundingBox showBox;

    /**
     * Each structure placed out in the world for real (as world generation would), and photographed. The bunker and the
     * well are mostly underground, so they are also shown as a cut-out up in the sky.
     */
    private static void structuresScene(Minecraft mc, MinecraftServer server) {
        int i = (ticks - 40) / 160;
        int step = (ticks - 40) % 160;
        if (ticks < 40) {
            return;
        }
        if (i >= SHOW.length) {
            // Last: the Ingot of the Fog in your hand.
            switch (step) {
                case 0 -> server.execute(() -> {
                    ServerPlayer p = sp(server);
                    p.setGameMode(GameType.SURVIVAL);
                    p.getInventory().selected = 0;
                    p.getInventory().setItem(0, new ItemStack(com.foglurker.registry.ModItems.INGOT_OF_THE_FOG.get()));
                    p.getInventory().setItem(1, new ItemStack(com.foglurker.registry.ModItems.FOGGY_STICK.get()));
                    p.teleportTo(p.serverLevel(), showAt.getX() + 0.5, 200, showAt.getZ() + 0.5, 0F, 0F);
                    p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOW_FALLING, 400, 0, false, false));
                });
                case 30 -> mc.options.hideGui = false;
                case 40 -> shot(mc, "foglurker_ingot_in_hand.png");
                case 50 -> mc.stop();
                default -> {
                }
            }
            return;
        }
        String name = SHOW[i];
        boolean inSky = name.equals("hunters_bunker") || name.equals("fog_well");
        var cmds = server.createCommandSourceStack().withPermission(4);
        switch (step) {
            case 0 -> server.execute(() -> {
                ServerPlayer p = sp(server);
                ServerLevel level = p.serverLevel();
                mc.options.hideGui = true;
                level.setDayTime(6000);
                p.setGameMode(GameType.SPECTATOR);
                showAt = new BlockPos(i * 160, 0, 300); // around the spawn, which is on land
                p.teleportTo(level, showAt.getX(), 160, showAt.getZ(), 0F, 60F);
            });
            case 60 -> server.execute(() -> {
                ServerLevel level = sp(server).serverLevel();
                BlockPos best = null;
                for (int r = 0; r <= 48 && best == null; r += 8) {
                    for (int dx = -r; dx <= r && best == null; dx += 8) {
                        for (int dz = -r; dz <= r && best == null; dz += 8) {
                            int x = showAt.getX() + dx;
                            int z = showAt.getZ() + dz;
                            int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
                            if (level.getFluidState(new BlockPos(x, y - 1, z)).isEmpty() && y > level.getSeaLevel()) {
                                best = new BlockPos(x, y, z);
                            }
                        }
                    }
                }
                showAt = best != null ? best : showAt;
                if (inSky) {
                    var t = level.getStructureManager().get(FogLurkerMod.id(name)).orElseThrow();
                    BlockPos at = new BlockPos(showAt.getX(), 175, showAt.getZ());
                    showBox = net.minecraft.world.level.levelgen.structure.BoundingBox.fromCorners(at, at.offset(t.getSize()).offset(-1, -1, -1));
                    return;
                }
                // Where it will really be: /place builds it from the corner of the chunk, the same way as this. (Its box
                // includes 12 blocks round it for blending the ground in: not part of the build.)
                var structure = server.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE)
                        .get(FogLurkerMod.id(name));
                var gen = level.getChunkSource().getGenerator();
                var start = structure.generate(server.registryAccess(), gen, gen.getBiomeSource(), level.getChunkSource().randomState(),
                        level.getStructureManager(), level.getSeed(), new net.minecraft.world.level.ChunkPos(showAt), 0, level, b -> true);
                var b = start.getBoundingBox();
                showBox = new net.minecraft.world.level.levelgen.structure.BoundingBox(b.minX() + 12, b.minY() + 12, b.minZ() + 12,
                        b.maxX() - 12, b.maxY() - 12, b.maxZ() - 12);
            });
            case 70 -> server.execute(() -> {
                // (For the photo only: the trees round it out of the way.)
                ServerLevel level = sp(server).serverLevel();
                var c = showBox.getCenter();
                int rad = Math.max(showBox.getXSpan(), showBox.getZSpan()) / 2 + 14;
                for (BlockPos b : BlockPos.betweenClosed(new BlockPos(c.getX() - rad, showAt.getY() - 6, c.getZ() - rad),
                        new BlockPos(c.getX() + rad, showAt.getY() + 40, c.getZ() + rad))) {
                    var st = level.getBlockState(b);
                    if (st.is(net.minecraft.tags.BlockTags.LEAVES) || st.is(net.minecraft.tags.BlockTags.LOGS)
                            || st.is(Blocks.TALL_GRASS) || st.is(Blocks.LARGE_FERN)) {
                        level.setBlock(b, Blocks.AIR.defaultBlockState(), 2);
                    }
                }
            });
            case 80 -> server.execute(() -> {
                String command = inSky
                        ? "place template foglurker:" + name + " " + showBox.minX() + " " + showBox.minY() + " " + showBox.minZ()
                        : "place structure foglurker:" + name + " " + showAt.getX() + " " + showAt.getY() + " " + showAt.getZ();
                int r = server.getCommands().performPrefixedCommand(cmds, command);
                FogLurkerMod.LOGGER.info("Showcase: placed {} -> {} at {}", name, r, com.foglurker.world.FogStructures.box(showBox));
            });
            case 100 -> server.execute(() -> {
                ServerPlayer p = sp(server);
                ServerLevel level = p.serverLevel();
                var c = showBox.getCenter();
                int span = Math.max(showBox.getXSpan(), showBox.getZSpan());
                int height = showBox.getYSpan();
                double back = inSky ? span * 0.8 + 3 + height * 0.25 : span > 30 ? span * 0.45 + 4 : span * 0.9 + 6;
                double baseY = inSky ? showBox.minY() : level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, c.getX(), c.getZ());
                double up = inSky ? height * 0.55 : span > 30 ? span * 0.35 + 6 : span * 0.5 + 5;
                p.teleportTo(level, c.getX() - back, baseY + up, c.getZ() - back, -45F, 30F);
                double lookY = inSky ? showBox.minY() + height * 0.45 : baseY + Math.min(8, height / 3.0);
                p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,
                        new net.minecraft.world.phys.Vec3(c.getX() + 0.5, lookY, c.getZ() + 0.5));
            });
            case 150 -> shot(mc, "foglurker_structure_" + name + ".png");
            default -> {
            }
        }
    }

    /** Which to photograph: all six, or the ones listed in -Dfoglurker.wild=a,b (e.g. -PfoglurkerScene=wild:a,b). */
    private static final String[] WILD = System.getProperty("foglurker.scene", "").startsWith("wild:")
            ? System.getProperty("foglurker.scene").substring(5).split(",")
            : new String[]{"hunters_bunker", "abandoned_campfire", "lookout_tower", "fog_well", "abandoned_castle", "fortified_castle"};
    /** Somewhere new each run, so the land there has never been generated (an old run's buildings would be there). */
    private static final int WILD_FROM = 40000 + new java.util.Random().nextInt(400) * 4000;
    private static BlockPos wildAt;
    private static net.minecraft.world.level.levelgen.structure.BoundingBox wildBox;
    private static net.minecraft.world.level.block.Rotation wildTurn = net.minecraft.world.level.block.Rotation.NONE;

    /**
     * Each structure where world generation put it, in fresh land far from spawn (so the ground is shaped round it the
     * way it really is: the bunker buried in its hill, the castles' ground filled in under them).
     */
    private static void wildScene(Minecraft mc, MinecraftServer server) {
        if (ticks < 40) {
            return;
        }
        int i = (ticks - 40) / 320;
        int step = (ticks - 40) % 320;
        if (i >= WILD.length) {
            if (step == 0) {
                mc.stop();
            }
            return;
        }
        String name = WILD[i];
        switch (step) {
            case 0 -> server.execute(() -> {
                ServerPlayer p = sp(server);
                ServerLevel level = p.serverLevel();
                mc.options.hideGui = true;
                level.setDayTime(6000);
                p.setGameMode(GameType.SPECTATOR);
                var holder = server.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE)
                        .getHolderOrThrow(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.STRUCTURE,
                                FogLurkerMod.id(name)));
                var found = level.getChunkSource().getGenerator().findNearestMapStructure(level,
                        net.minecraft.core.HolderSet.direct(holder), new BlockPos(WILD_FROM + i * 3000, 64, WILD_FROM), 150, false);
                wildAt = found == null ? null : found.getFirst();
                wildBox = null;
                FogLurkerMod.LOGGER.info("Showcase wild: {} found at {}", name, wildAt);
                if (wildAt != null) {
                    p.teleportTo(level, wildAt.getX() + 0.5, 220, wildAt.getZ() + 0.5, 0F, 90F);
                }
            });
            case 120 -> server.execute(() -> {
                if (wildAt == null) {
                    return;
                }
                ServerLevel level = sp(server).serverLevel();
                var structure = server.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE)
                        .get(FogLurkerMod.id(name));
                var start = level.getChunk(wildAt.getX() >> 4, wildAt.getZ() >> 4).getStartForStructure(structure);
                if (start == null || !start.isValid()) {
                    FogLurkerMod.LOGGER.info("Showcase wild: no start for {} at {}", name, wildAt);
                    return;
                }
                var b = start.getBoundingBox();
                int pad = 12; // (every structure blends into the ground now: its box is 12 wider all round)
                wildBox = new net.minecraft.world.level.levelgen.structure.BoundingBox(b.minX() + pad, b.minY() + pad, b.minZ() + pad,
                        b.maxX() - pad, b.maxY() - pad, b.maxZ() - pad);
                wildTurn = start.getPieces().get(0) instanceof net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece pe
                        ? pe.getRotation() : net.minecraft.world.level.block.Rotation.NONE;
                for (var piece : start.getPieces()) { // make sure every piece is built before the photo
                    var pb = piece.getBoundingBox();
                    for (int cx = pb.minX() >> 4; cx <= pb.maxX() >> 4; cx++) {
                        for (int cz = pb.minZ() >> 4; cz <= pb.maxZ() >> 4; cz++) {
                            level.getChunk(cx, cz);
                        }
                    }
                }
                FogLurkerMod.LOGGER.info("Showcase wild: {} box {} turned {}", name, com.foglurker.world.FogStructures.box(wildBox), wildTurn);
            });
            case 140, 240 -> server.execute(() -> {
                if (wildBox == null) {
                    return;
                }
                ServerPlayer p = sp(server);
                ServerLevel level = p.serverLevel();
                var c = wildBox.getCenter();
                int span = Math.max(wildBox.getXSpan(), wildBox.getZSpan());
                double ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, c.getX(), c.getZ());
                if (step == 140) {
                    double back = span > 30 ? span * 0.45 + 4 : span * 0.8 + 6;
                    double up = span > 30 ? span * 0.35 + 6 : span * 0.6 + 6;
                    p.teleportTo(level, c.getX() - back, ground + up, c.getZ() - back, -45F, 30F);
                    p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,
                            new net.minecraft.world.phys.Vec3(c.getX() + 0.5, ground + Math.min(6, wildBox.getYSpan() / 3.0), c.getZ() + 0.5));
                } else {
                    // The second photo from the side the way in faces (the bunker's steps, the castle's gate), low down.
                    var out = wildTurn.rotate(net.minecraft.core.Direction.SOUTH);
                    double d = span * 0.5 + (span > 30 ? 10 : 7);
                    double x = c.getX() + 0.5 + out.getStepX() * d;
                    double z = c.getZ() + 0.5 + out.getStepZ() * d;
                    double y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) x, (int) z) + (span > 30 ? 9 : 4);
                    p.teleportTo(level, x, y, z, 0F, 0F);
                    p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,
                            new net.minecraft.world.phys.Vec3(c.getX() + 0.5, ground + 1, c.getZ() + 0.5));
                }
            });
            case 230 -> shot(mc, "foglurker_wild_" + name + ".png");
            case 315 -> shot(mc, "foglurker_wild_" + name + "_2.png");
            default -> {
            }
        }
    }

    private static BlockPos towerAt;
    private static BlockPos towerOrigin;
    private static net.minecraft.world.level.block.Rotation towerTurn = net.minecraft.world.level.block.Rotation.NONE;
    private static final int TOWER_FROM = 60000 + new java.util.Random().nextInt(300) * 4000;

    /** A point in the lookout tower's own coordinates (x east, z south: the door faces +z), in the world. */
    private static net.minecraft.world.phys.Vec3 tw(double x, double y, double z) {
        double rx;
        double rz;
        switch (towerTurn) {
            case CLOCKWISE_90 -> { rx = 1 - z; rz = x; }
            case COUNTERCLOCKWISE_90 -> { rx = z; rz = 1 - x; }
            case CLOCKWISE_180 -> { rx = 1 - x; rz = 1 - z; }
            default -> { rx = x; rz = z; }
        }
        return new net.minecraft.world.phys.Vec3(towerOrigin.getX() + rx, towerOrigin.getY() + y, towerOrigin.getZ() + rz);
    }

    private static void towerCamera(ServerPlayer p, net.minecraft.world.phys.Vec3 at, net.minecraft.world.phys.Vec3 look, boolean aboveGround) {
        ServerLevel level = p.serverLevel();
        double y = at.y;
        if (aboveGround) {
            y = Math.max(y, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(at.x), (int) Math.floor(at.z)) + 0.2);
        }
        p.teleportTo(level, at.x, y, at.z, 0F, 0F);
        p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, look);
        FogLurkerMod.LOGGER.info("Showcase tower: camera {} {} {} (asked {}) looking at {} -> yaw {} pitch {}", at.x, y, at.z, at.y, look,
                p.getYRot(), p.getXRot());
    }

    /** A few photos of the lookout tower: the whole of it, from the foot, on the deck, inside, the view out, by night. */
    private static void towerScene(Minecraft mc, MinecraftServer server) {
        if (ticks < 40) {
            return;
        }
        int t = ticks;
        if (t >= 800 && "towerbig".equals(System.getProperty("foglurker.scene"))) {
            bigByTheTower(mc, server, t);
            return;
        }
        switch (t) {
            case 40 -> server.execute(() -> {
                ServerPlayer p = sp(server);
                com.foglurker.brain.LurkerDirector.naturalSpawnsPaused = true;
                mc.options.hideGui = true;
                p.serverLevel().setDayTime(5000);
                p.setGameMode(GameType.SPECTATOR);
                p.teleportTo(p.serverLevel(), TOWER_FROM, 200, TOWER_FROM, 0F, 60F);
            });
            case 140 -> server.execute(() -> {
                // A tower the world generator built (on land, the ground shaped round it the real way).
                ServerPlayer p = sp(server);
                ServerLevel level = p.serverLevel();
                var holder = server.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE)
                        .getHolderOrThrow(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.STRUCTURE,
                                FogLurkerMod.id("lookout_tower")));
                var found = level.getChunkSource().getGenerator().findNearestMapStructure(level,
                        net.minecraft.core.HolderSet.direct(holder), new BlockPos(TOWER_FROM, 64, TOWER_FROM), 150, false);
                towerAt = found.getFirst();
                var start = level.getChunk(towerAt.getX() >> 4, towerAt.getZ() >> 4).getStartForStructure(holder.value());
                var piece = (net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece) start.getPieces().get(0);
                towerOrigin = piece.getPosition();
                towerTurn = piece.getRotation();
                var box = piece.getBoundingBox();
                for (int cx = (box.minX() >> 4) - 3; cx <= (box.maxX() >> 4) + 3; cx++) {
                    for (int cz = (box.minZ() >> 4) - 3; cz <= (box.maxZ() >> 4) + 3; cz++) {
                        level.getChunk(cx, cz);
                    }
                }
                FogLurkerMod.LOGGER.info("Showcase tower: at {} turned {}", towerOrigin, towerTurn);
                // (For the photos only: the trees round it out of the way. Not the tower's own logs.)
                var c = tw(4.5, 0, 4.5);
                for (BlockPos b : BlockPos.betweenClosed(new BlockPos((int) c.x - 36, towerOrigin.getY() - 8, (int) c.z - 36),
                        new BlockPos((int) c.x + 36, towerOrigin.getY() + 45, (int) c.z + 36))) {
                    if (box.isInside(b)) {
                        continue;
                    }
                    var st = level.getBlockState(b);
                    if (st.is(net.minecraft.tags.BlockTags.LEAVES) || st.is(net.minecraft.tags.BlockTags.LOGS)) {
                        level.setBlock(b, Blocks.AIR.defaultBlockState(), 2);
                    }
                }
                p.teleportTo(level, c.x, towerOrigin.getY() + 40, c.z, 0F, 60F);
            });
            // 1: the whole tower, from the side the door is on
            case 800 -> server.execute(() -> towerCamera(sp(server), tw(19, 8, 25), tw(4.5, 14, 4.5), true));
            case 860 -> shot(mc, "foglurker_tower_1.png");
            // 2: from the foot, looking up the legs and the ladder
            case 880 -> server.execute(() -> towerCamera(sp(server), tw(10.5, 0, 11.5), tw(4.5, 19, 4.5), true));
            case 940 -> shot(mc, "foglurker_tower_2.png");
            // 3: up on the deck, by the cabin door
            case 960 -> server.execute(() -> towerCamera(sp(server), tw(9.5, 23.5, 14.5), tw(4.5, 22, 5), false));
            case 1020 -> shot(mc, "foglurker_tower_3.png");
            // 4: inside the cabin: the maps, the "radio", the bed, the chest
            case 1040 -> server.execute(() -> towerCamera(sp(server), tw(4.5, 20.6, 5.7), tw(4.5, 21.9, 2.4), false));
            case 1100 -> shot(mc, "foglurker_tower_4.png");
            // 5: the view out from the deck, and what stands out there at the edge of the fog
            case 1120 -> server.execute(() -> {
                ServerPlayer p = sp(server);
                ServerLevel level = p.serverLevel();
                var out = tw(6.5, 0, 34.5);
                int gy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(out.x), (int) Math.floor(out.z));
                FogLurkerEntity e = ModEntities.FOG_LURKER.get().create(level);
                if (e != null) {
                    e.setNoAi(true);
                    e.setDisguise(Disguise.CRAWLER);
                    e.moveTo(out.x, gy, out.z, 0F, 0F);
                    e.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, tw(4.5, 22, 4.5));
                    e.setYBodyRot(e.getYRot());
                    e.setYHeadRot(e.getYRot());
                    level.addFreshEntity(e);
                }
                towerCamera(p, tw(4.5, 21, 7.4), new net.minecraft.world.phys.Vec3(out.x, gy + 1, out.z), false);
            });
            case 1200 -> shot(mc, "foglurker_tower_5.png");
            // 6: by night, lanterns lit
            case 1220 -> server.execute(() -> {
                ServerPlayer p = sp(server);
                p.serverLevel().setDayTime(18000);
                towerCamera(p, tw(12.5, 14, 14.5), tw(4.5, 20, 4.5), true);
            });
            case 1320 -> shot(mc, "foglurker_tower_6.png");
            case 1340 -> mc.stop();
            default -> {
            }
        }
    }

    /** The big one standing up beside the lookout tower (23 blocks tall), to compare their heights. */
    private static void bigByTheTower(Minecraft mc, MinecraftServer server, int t) {
        switch (t) {
            case 800 -> server.execute(() -> {
                ServerPlayer p = sp(server);
                ServerLevel level = p.serverLevel();
                var at = tw(-6.5, 0, 4.5);
                int gy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(at.x), (int) Math.floor(at.z));
                FogLurkerEntity e = ModEntities.FOG_LURKER.get().create(level);
                if (e != null) {
                    e.setNoAi(true);
                    e.setDisguise(Disguise.CRAWLER);
                    e.setForm(FogLurkerEntity.FORM_BIG);
                    e.moveTo(at.x, gy, at.z, 0F, 0F);
                    e.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, tw(-4, 4, 30));
                    e.setYBodyRot(e.getYRot());
                    e.setYHeadRot(e.getYRot());
                    level.addFreshEntity(e);
                    e.setStanding(true);
                }
                towerCamera(p, tw(-1, 6, 36), tw(-1, 11, 4.5), true);
            });
            case 880 -> shot(mc, "foglurker_tower_big_1.png");
            // from closer, at the foot of the tower, looking up at both
            case 900 -> server.execute(() -> towerCamera(sp(server), tw(2, 1, 20), tw(-2.5, 10, 4.5), true));
            case 960 -> shot(mc, "foglurker_tower_big_2.png");
            case 980 -> server.execute(() -> {
                sp(server).serverLevel().setDayTime(13400);
                towerCamera(sp(server), tw(-1, 6, 36), tw(-1, 11, 4.5), true);
            });
            case 1060 -> shot(mc, "foglurker_tower_big_3.png");
            case 1080 -> mc.stop();
            default -> {
            }
        }
    }

    private static BlockPos showcaseBed;

    /**
     * The new shapes standing in a row in daylight (villagers in their jobs, a horse, hostile mobs with their
     * weapons), then a night in bed: for one second your own face rises from under the foot of the bed.
     */
    private static void newStuffScene(Minecraft mc, MinecraftServer server) {
        switch (ticks) {
            case 40 -> {
                mc.options.hideGui = true;
                server.execute(() -> {
                    ServerPlayer p = sp(server);
                    ServerLevel level = p.serverLevel();
                    com.foglurker.brain.LurkerDirector.naturalSpawnsPaused = true;
                    level.setDayTime(6000);
                    p.setGameMode(GameType.CREATIVE);
                    int y = 150;
                    BlockPos c = new BlockPos(p.getBlockX(), y, p.getBlockZ());
                    for (BlockPos b : BlockPos.betweenClosed(c.offset(-12, -1, -6), c.offset(12, -1, 12))) {
                        level.setBlockAndUpdate(b, Blocks.GRASS_BLOCK.defaultBlockState());
                    }
                    for (BlockPos b : BlockPos.betweenClosed(c.offset(-12, 0, -6), c.offset(12, 6, 12))) {
                        level.setBlockAndUpdate(b, Blocks.AIR.defaultBlockState());
                    }
                    p.teleportTo(level, c.getX() + 0.5, y, c.getZ() + 0.5 - 4, 0F, 10F); // facing +Z, the row ahead
                    Disguise[] row = {Disguise.VILLAGER, Disguise.VILLAGER, Disguise.WANDERING_TRADER, Disguise.HORSE,
                            Disguise.LLAMA, Disguise.SKELETON, Disguise.CREEPER, Disguise.SPIDER, Disguise.ENDERMAN,
                            Disguise.WITCH, Disguise.PILLAGER};
                    int[] variants = {4, 9, 0, 3, 1, 0, 0, 0, 0, 0, 0};
                    for (int k = 0; k < row.length; k++) {
                        FogLurkerEntity e = ModEntities.FOG_LURKER.get().create(level);
                        e.setNoAi(true);
                        e.setDisguise(row[k]);
                        e.setVariant(variants[k]);
                        double x = c.getX() + 0.5 + (k - row.length / 2) * 2.0;
                        e.moveTo(x, y, c.getZ() + 6.5, 180F, 0F);
                        e.setYHeadRot(180F);
                        e.setYBodyRot(180F);
                        level.addFreshEntity(e);
                    }
                    // A bed behind them, head to the south.
                    showcaseBed = c.offset(0, 0, -9);
                    var bed = Blocks.RED_BED.defaultBlockState()
                            .setValue(net.minecraft.world.level.block.BedBlock.FACING, net.minecraft.core.Direction.NORTH);
                    level.setBlockAndUpdate(showcaseBed, bed.setValue(net.minecraft.world.level.block.BedBlock.PART,
                            net.minecraft.world.level.block.state.properties.BedPart.HEAD));
                    level.setBlockAndUpdate(showcaseBed.south(), bed.setValue(net.minecraft.world.level.block.BedBlock.PART,
                            net.minecraft.world.level.block.state.properties.BedPart.FOOT));
                    FogLurkerMod.LOGGER.info("Showcase: new shapes placed");
                });
            }
            case 140 -> shot(mc, "foglurker_new_shapes.png");
            case 150 -> server.execute(() -> {
                ServerPlayer p = sp(server);
                p.serverLevel().setDayTime(18000);
                p.setGameMode(GameType.SURVIVAL);
                var data = com.foglurker.world.FogLurkerSavedData.get(server);
                if (data.inGrace()) {
                    data.endGrace();
                }
                p.teleportTo(p.serverLevel(), showcaseBed.getX() + 0.5, showcaseBed.getY(), showcaseBed.getZ() + 0.5, 0F, 0F);
                p.startSleeping(showcaseBed);
            });
            case 175 -> server.execute(() -> FogLurkerMod.LOGGER.info("Showcase: under the bed sent={}",
                    com.foglurker.world.UnderTheBed.show(sp(server))));
            case 178 -> {
                FogLurkerMod.LOGGER.info("Showcase: under the bed showing={} sleeping={}",
                        com.foglurker.client.UnderBed.showing(), mc.player.isSleeping());
                shot(mc, "foglurker_under_bed.png");
            }
            case 200 -> FogLurkerMod.LOGGER.info("Showcase: under the bed after a second showing={}",
                    com.foglurker.client.UnderBed.showing());
            case 210 -> server.execute(() -> sp(server).stopSleeping());
            case 230 -> mc.stop();
            default -> {
            }
        }
    }

    /**
     * The Gemini key never stays in the chat box's history: a line typed as if setting it (a fake key, never run) is
     * gone from the up-arrow list a tick later, while an ordinary command stays.
     */
    private static void keyHistoryScene(Minecraft mc) {
        switch (ticks) {
            case 40 -> {
                mc.gui.getChat().addRecentChat("/foglurker setgeminiapikey AIzaFAKEshowcaseKEY0000000000000000000");
                mc.gui.getChat().addRecentChat("/time query daytime");
            }
            case 45 -> {
                boolean inChat = mc.gui.getChat().getRecentChat().stream().anyMatch(l -> l.contains("setgeminiapikey"));
                boolean kept = mc.gui.getChat().getRecentChat().contains("/time query daytime");
                FogLurkerMod.LOGGER.info("Showcase: key history {} (in chat {}, ordinary command kept {})",
                        !inChat && kept ? "OK" : "FAILED", inChat, kept);
            }
            case 50 -> mc.stop();
            default -> {
            }
        }
    }

    /** The fog-surge jumpscare: clear day, then the fog rushes in for no reason, then lifts. */
    private static void surgeScene(Minecraft mc, MinecraftServer server) {
        switch (ticks) {
            case 40 -> {
                mc.options.hideGui = true;
                server.execute(() -> {
                    ServerPlayer p = sp(server);
                    p.serverLevel().setDayTime(6000);
                    p.setGameMode(GameType.SURVIVAL);
                });
            }
            case 100 -> shot(mc, "foglurker_surge_before.png");
            case 110 -> server.execute(() -> FogLurkerMod.LOGGER.info("Showcase: surge sent={}",
                    com.foglurker.brain.Hauntings.fogSurge(sp(server), net.minecraft.util.RandomSource.create(7))));
            case 120, 135, 150, 200, 260, 330, 398 -> FogLurkerMod.LOGGER.info("Showcase: surge tick {} fog={} surgeLeft={}", ticks,
                    ClientEffects.currentFog(), ClientEffects.surgeTicksLeft());
            case 140 -> shot(mc, "foglurker_surge_in.png");
            case 400 -> shot(mc, "foglurker_surge_after.png");
            case 420 -> mc.stop();
            default -> {
            }
        }
    }

    private static FogLurkerEntity climber;

    /** Its real shape turned onto a wall, then upside down under a ceiling, then digging itself into the ground. */
    private static void climbDigScene(Minecraft mc, MinecraftServer server) {
        switch (ticks) {
            case 40 -> {
                mc.options.hideGui = true;
                server.execute(() -> {
                    ServerPlayer p = sp(server);
                    ServerLevel level = p.serverLevel();
                    level.setDayTime(6000);
                    p.setGameMode(GameType.SPECTATOR);
                    stageX = p.getBlockX();
                    stageZ = p.getBlockZ();
                    stageY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, stageX, stageZ);
                    for (BlockPos b : BlockPos.betweenClosed(stageX - 6, stageY - 1, stageZ - 2, stageX + 6, stageY + 8, stageZ + 10)) {
                        level.setBlock(b, b.getY() == stageY - 1 ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
                    }
                    // A stone wall to climb (north side), with a ceiling jutting out from its top.
                    for (BlockPos b : BlockPos.betweenClosed(stageX - 3, stageY, stageZ + 7, stageX + 3, stageY + 5, stageZ + 7)) {
                        level.setBlock(b, Blocks.STONE.defaultBlockState(), 2);
                    }
                    for (BlockPos b : BlockPos.betweenClosed(stageX - 3, stageY + 5, stageZ + 4, stageX + 3, stageY + 5, stageZ + 6)) {
                        level.setBlock(b, Blocks.STONE.defaultBlockState(), 2);
                    }
                    climber = ModEntities.FOG_LURKER.get().create(level);
                    climber.setNoAi(true);
                    climber.setNoGravity(true);
                    climber.moveTo(stageX - 1.5, stageY + 1.6, stageZ + 6.4, 0F, 0F); // facing the wall (north = +z here)
                    climber.setYBodyRot(0F);
                    climber.setYHeadRot(0F);
                    level.addFreshEntity(climber);
                    // the old crawler beside it, to compare
                    var old = ModEntities.FOG_LURKER.get().create(level);
                    old.setForm(FogLurkerEntity.FORM_OLD);
                    old.setNoAi(true);
                    old.setNoGravity(true);
                    old.moveTo(stageX + 3.5, stageY + 1.2, stageZ + 6.4, 0F, 0F);
                    old.setYBodyRot(0F);
                    old.setYHeadRot(0F);
                    level.addFreshEntity(old);
                    p.teleportTo(level, stageX + 9.5, stageY + 2.5, stageZ + 5.5, 90F, 5F);
                });
            }
            case 55 -> shot(mc, "foglurker_climb_none.png");
            case 60 -> setClientCling(mc, FogLurkerEntity.CLING_WALL);
            case 90 -> shot(mc, "foglurker_climb_wall.png");
            case 95 -> server.execute(() -> climber.moveTo(stageX + 1.5, stageY + 4.1 - 1.3, stageZ + 5.0, 0F, 0F));
            case 100 -> setClientCling(mc, FogLurkerEntity.CLING_CEILING);
            case 130 -> shot(mc, "foglurker_climb_ceiling.png");
            case 135 -> {
                setClientCling(mc, FogLurkerEntity.CLING_NONE);
                server.execute(() -> {
                    climber.setNoGravity(false);
                    climber.moveTo(stageX + 0.5, stageY, stageZ + 3.5, 160F, 0F);
                    climber.setYBodyRot(160F);
                });
            }
            case 160 -> server.execute(() -> climber.beginFlop());
            case 172 -> shot(mc, "foglurker_dig_1.png");
            case 186 -> shot(mc, "foglurker_dig_2.png");
            case 200 -> mc.stop();
            default -> {
            }
        }
    }

    private static FogLurkerEntity kickOld;
    private static volatile int kickSeenAt = -1;
    private static int kickShots;

    /** Dev check: the upright sighting (its normal size, risen on its hind legs) beside the player, front and side. */
    private static void uprightScene(Minecraft mc, MinecraftServer server) {
        switch (ticks) {
            case 40 -> {
                mc.options.hideGui = true;
                server.execute(() -> {
                    ServerPlayer p = sp(server);
                    ServerLevel level = p.serverLevel();
                    level.setDayTime(6000);
                    p.setGameMode(GameType.SPECTATOR);
                    int x = p.getBlockX();
                    int z = p.getBlockZ();
                    int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                    for (BlockPos b : BlockPos.betweenClosed(x - 12, y - 1, z - 12, x + 12, y + 10, z + 12)) {
                        level.setBlock(b, b.getY() == y - 1 ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
                    }
                    climber = ModEntities.FOG_LURKER.get().create(level);
                    climber.setNoAi(true);
                    climber.moveTo(x + 0.5, y, z + 6.5, 180F, 0F);
                    climber.setYBodyRot(180F);
                    climber.setYHeadRot(180F);
                    climber.setUpright(true);
                    level.addFreshEntity(climber);
                    p.teleportTo(level, x + 0.5, y + 1.0, z + 0.5, 0F, -8F);
                });
            }
            case 80 -> shot(mc, "foglurker_upright_front.png");
            case 82 -> server.execute(() -> sp(server).teleportTo(sp(server).serverLevel(), climber.getX() + 6, climber.getY() + 1.0,
                    climber.getZ(), 90F, -5F));
            case 100 -> shot(mc, "foglurker_upright_side.png");
            case 110 -> mc.stop();
            default -> {
            }
        }
    }

    private static net.minecraft.client.gui.screens.inventory.BookViewScreen guideScreen;

    /** Dev check: the guide book, open, every page photographed. */
    private static void guideScene(Minecraft mc) {
        if (ticks == 40) {
            guideScreen = new net.minecraft.client.gui.screens.inventory.BookViewScreen(
                    new net.minecraft.client.gui.screens.inventory.BookViewScreen.WrittenBookAccess(com.foglurker.world.GuideBook.create()));
            mc.setScreen(guideScreen);
        }
        int page = (ticks - 50) / 10;
        if (ticks >= 50 && (ticks - 50) % 10 == 0 && page < com.foglurker.world.GuideBook.PAGES.size()) {
            guideScreen.setPage(page);
        }
        if (ticks >= 55 && (ticks - 55) % 10 == 0 && (ticks - 55) / 10 < com.foglurker.world.GuideBook.PAGES.size()) {
            shot(mc, "foglurker_guide_page" + ((ticks - 55) / 10 + 1) + ".png");
        }
        if (ticks == 160) {
            mc.stop();
        }
    }

    private static int omensFaceShotAt = -1;
    private static int omensSaveAt = -1;

    /** Dev check: its face in the window of a little house at night, then the fake save screen and what it leaves. */
    private static void omensScene(Minecraft mc, MinecraftServer server) {
        if (ticks == 40) {
            mc.options.hideGui = true;
            server.execute(() -> {
                ServerPlayer p = sp(server);
                ServerLevel level = p.serverLevel();
                level.setDayTime(18000);
                p.setGameMode(GameType.SURVIVAL);
                int x = p.getBlockX();
                int z = p.getBlockZ();
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                for (BlockPos b : BlockPos.betweenClosed(x - 30, y - 1, z - 30, x + 30, y + 14, z + 30)) {
                    level.setBlock(b, b.getY() == y - 1 ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
                }
                // A little stone house, 7 by 7, a torch inside and one window to the south.
                for (BlockPos b : BlockPos.betweenClosed(x - 3, y, z - 3, x + 3, y + 4, z + 3)) {
                    boolean wall = Math.abs(b.getX() - x) == 3 || Math.abs(b.getZ() - z) == 3 || b.getY() == y + 4;
                    level.setBlock(b, wall ? Blocks.STONE_BRICKS.defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
                }
                level.setBlock(new BlockPos(x, y + 1, z + 3), Blocks.GLASS.defaultBlockState(), 2);
                level.setBlock(new BlockPos(x - 2, y, z - 2), Blocks.TORCH.defaultBlockState(), 2);
                p.teleportTo(level, x + 0.5, y, z + 0.5, 0F, 3F);
            });
        }
        if (ticks == 70) {
            server.execute(() -> {
                ServerPlayer p = sp(server);
                boolean ok = com.foglurker.brain.Omens.windowFace(p, com.foglurker.world.FogLurkerSavedData.get(server), p.getRandom(), true);
                FogLurkerMod.LOGGER.info("Showcase: window face sent {}", ok);
            });
        }
        if (ticks == 75) {
            shot(mc, "foglurker_window_before.png");
        }
        if (ticks == 41) {
            // omens:hold,back,drop (to tune where its face shows in the window)
            String[] tune = System.getProperty("foglurker.scene").contains(":")
                    ? System.getProperty("foglurker.scene").split(":")[1].split(",") : new String[0];
            if (tune.length == 4) {
                com.foglurker.client.ClientOmens.faceSide = Double.parseDouble(tune[3]);
            }
            if (tune.length >= 3) {
                com.foglurker.client.ClientOmens.faceHoldTicks = Integer.parseInt(tune[0]);
                com.foglurker.client.ClientOmens.faceBack = Double.parseDouble(tune[1]);
                com.foglurker.client.ClientOmens.faceDrop = Double.parseDouble(tune[2]);
            }
        }
        if (omensFaceShotAt < 0 && com.foglurker.client.ClientOmens.showingFace()) {
            omensFaceShotAt = ticks;
            FogLurkerMod.LOGGER.info("Showcase: the face showed at tick {}", ticks);
        }
        if (omensFaceShotAt > 0 && ticks == omensFaceShotAt + 1) {
            shot(mc, "foglurker_window_face.png");
        }
        if (omensFaceShotAt > 0 && ticks == omensFaceShotAt + 3) {
            shot(mc, "foglurker_window_face_gone.png");
        }
        if (ticks == 120) {
            FogLurkerMod.LOGGER.info("Showcase: face shown {}", omensFaceShotAt >= 0);
            server.execute(() -> {
                ServerPlayer p = sp(server);
                p.teleportTo(p.serverLevel(), p.getX(), p.getY(), p.getZ() - 14, 180F, 0F);
            });
        }
        if (ticks == 150) {
            server.execute(() -> {
                ServerPlayer p = sp(server);
                boolean ok = com.foglurker.brain.Omens.fakeSave(p, com.foglurker.world.FogLurkerSavedData.get(server), p.getRandom(), true);
                FogLurkerMod.LOGGER.info("Showcase: fake save sent {}", ok);
            });
        }
        if (ticks == 165) {
            shot(mc, "foglurker_fake_save.png");
            FogLurkerMod.LOGGER.info("Showcase: screen during the fake save {}", mc.screen);
        }
        if (ticks > 165 && omensSaveAt < 0 && mc.screen == null) {
            omensSaveAt = ticks;
        }
        if (omensSaveAt > 0 && ticks == omensSaveAt + 4) {
            shot(mc, "foglurker_after_fake_save.png");
            FogLurkerMod.LOGGER.info("Showcase: after the fake save, creatures near: {}", com.foglurker.brain.LurkerDirector.active().size());
        }
        if (ticks == 330) {
            mc.stop();
        }
    }

    /** Dev check: the night meeting with the kick, the camera on the two of them, shots through the kick. */
    private static void kickScene(Minecraft mc, MinecraftServer server) {
        if (ticks == 40) {
            mc.options.hideGui = true;
            server.execute(() -> {
                ServerPlayer p = sp(server);
                ServerLevel level = p.serverLevel();
                level.setDayTime(6000);
                server.setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
                p.setGameMode(GameType.SURVIVAL);
                int x = p.getBlockX();
                int z = p.getBlockZ();
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                for (BlockPos b : BlockPos.betweenClosed(x - 30, y - 1, z - 30, x + 30, y + 14, z + 30)) {
                    level.setBlock(b, b.getY() == y - 1 ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
                }
                p.teleportTo(level, x + 0.5, y, z + 0.5, 0F, 0F);
                kickOld = com.foglurker.brain.LurkerDirector.spawnNightMeeting(p, true);
                if (kickOld != null) {
                    kickOld.brain().forceKickScene(true);
                }
            });
        }
        if (ticks > 45 && ticks % 2 == 0) {
            server.execute(() -> {
                ServerPlayer p = sp(server);
                FogLurkerEntity old = kickOld;
                if (old == null) {
                    return;
                }
                p.setHealth(20F);
                FogLurkerEntity big = old.brain() == null ? null : old.brain().partner();
                net.minecraft.world.phys.Vec3 at = old.position();
                if (big != null && big.distanceTo(old) < 30) {
                    at = at.add(big.position()).scale(0.5);
                    if (kickSeenAt < 0 && big.distanceTo(old) < 3.2) {
                        kickSeenAt = ticks;
                    }
                }
                double dx = at.x - p.getX();
                double dz = at.z - p.getZ();
                float yaw = (float) (Math.atan2(dz, dx) * 180 / Math.PI) - 90F;
                p.connection.teleport(p.getX(), p.getY(), p.getZ(), yaw, -12F);
            });
        }
        if (ticks == 300) {
            shot(mc, "foglurker_kick_0_meeting.png");
        }
        int k = kickSeenAt;
        if (k > 0 && ticks - k >= 0 && ticks - k <= 40 && (ticks - k) % 3 == 0) {
            shot(mc, String.format("foglurker_kick_%02d.png", ++kickShots));
        }
        if (k > 0 && ticks - k > 42 || ticks > 900) {
            mc.stop();
        }
    }

    /** Dev check: the big one and then the old crawler on a plain wall, seen side-on, before and after they turn onto it. */
    private static void climbSideScene(Minecraft mc, MinecraftServer server) {
        switch (ticks) {
            case 40 -> {
                mc.options.hideGui = true;
                server.execute(() -> {
                    ServerPlayer p = sp(server);
                    ServerLevel level = p.serverLevel();
                    level.setDayTime(6000);
                    p.setGameMode(GameType.SPECTATOR);
                    stageX = p.getBlockX();
                    stageZ = p.getBlockZ();
                    stageY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, stageX, stageZ);
                    for (BlockPos b : BlockPos.betweenClosed(stageX - 8, stageY - 1, stageZ - 4, stageX + 12, stageY + 14, stageZ + 12)) {
                        level.setBlock(b, b.getY() == stageY - 1 ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
                    }
                    for (BlockPos b : BlockPos.betweenClosed(stageX - 2, stageY, stageZ + 7, stageX + 2, stageY + 12, stageZ + 7)) {
                        level.setBlock(b, Blocks.STONE.defaultBlockState(), 2);
                    }
                    climber = ModEntities.FOG_LURKER.get().create(level);
                    climber.setNoAi(true);
                    climber.setNoGravity(true);
                    climber.moveTo(stageX + 0.5, stageY + 2.0, stageZ + 6.3, 0F, 0F); // facing the wall (+z)
                    climber.setYBodyRot(0F);
                    climber.setYHeadRot(0F);
                    level.addFreshEntity(climber);
                    p.teleportTo(level, stageX + 9.5, stageY + 3.0, stageZ + 4.5, 90F, 5F);
                });
            }
            case 60 -> shot(mc, "foglurker_side_big_none.png");
            case 62 -> {
                setClientCling(mc, FogLurkerEntity.CLING_WALL);
                setClientWallFacingAway(mc);
            }
            case 90 -> shot(mc, "foglurker_side_big_wall.png");
            case 95 -> server.execute(() -> {
                climber.discard();
                climber = ModEntities.FOG_LURKER.get().create(sp(server).serverLevel());
                climber.setForm(FogLurkerEntity.FORM_OLD);
                climber.setNoAi(true);
                climber.setNoGravity(true);
                climber.moveTo(stageX + 0.5, stageY + 2.0, stageZ + 6.3, 0F, 0F);
                climber.setYBodyRot(0F);
                climber.setYHeadRot(0F);
                sp(server).serverLevel().addFreshEntity(climber);
            });
            case 110 -> shot(mc, "foglurker_side_old_none.png");
            case 112 -> {
                setClientCling(mc, FogLurkerEntity.CLING_WALL);
                setClientWallFacingAway(mc);
            }
            case 140 -> shot(mc, "foglurker_side_old_wall.png");
            case 150 -> mc.stop();
            default -> {
            }
        }
    }

    /** (Showcase only) the wall is to the south (+z), but its head (and so Minecraft's body turn) looks back north. */
    @SuppressWarnings("unchecked")
    private static void setClientWallFacingAway(Minecraft mc) {
        try {
            var f = FogLurkerEntity.class.getDeclaredField("DATA_WALL");
            f.setAccessible(true);
            var key = (net.minecraft.network.syncher.EntityDataAccessor<Byte>) f.get(null);
            for (var e : mc.level.entitiesForRendering()) {
                if (e instanceof FogLurkerEntity l) {
                    l.getEntityData().set(key, (byte) net.minecraft.core.Direction.SOUTH.get2DDataValue());
                    l.setYHeadRot(180F);
                    l.setYBodyRot(180F);
                }
            }
        } catch (ReflectiveOperationException e) {
            FogLurkerMod.LOGGER.warn("Showcase: could not set the wall: {}", e.toString());
        }
    }

    /** (Showcase only) what the client thinks it clings to: the server's own value never changes in this scene. */
    @SuppressWarnings("unchecked")
    private static void setClientCling(Minecraft mc, byte cling) {
        try {
            var f = FogLurkerEntity.class.getDeclaredField("DATA_CLING");
            f.setAccessible(true);
            var key = (net.minecraft.network.syncher.EntityDataAccessor<Byte>) f.get(null);
            for (var e : mc.level.entitiesForRendering()) {
                if (e instanceof FogLurkerEntity l) {
                    l.getEntityData().set(key, cling);
                }
            }
        } catch (ReflectiveOperationException e) {
            FogLurkerMod.LOGGER.warn("Showcase: could not set the cling state: {}", e.toString());
        }
    }

    /** The hunters' bunker buried in stone, seen from its top step: the way down to its door is clear. */
    private static void bunkerDoorScene(Minecraft mc, MinecraftServer server) {
        switch (ticks) {
            case 40 -> {
                mc.options.hideGui = true;
                server.execute(() -> {
                    ServerPlayer p = sp(server);
                    ServerLevel level = p.serverLevel();
                    level.setDayTime(6000);
                    p.setGameMode(GameType.SPECTATOR);
                    int gy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getBlockX(), p.getBlockZ());
                    BlockPos at = new BlockPos(p.getBlockX() - 5, gy - 14, p.getBlockZ() - 11);
                    for (BlockPos b : BlockPos.betweenClosed(at.offset(-2, 0, -2), at.offset(12, 18, 24))) {
                        level.setBlock(b, b.getY() >= gy ? Blocks.AIR.defaultBlockState() : Blocks.STONE.defaultBlockState(), 2);
                    }
                    var t = level.getStructureManager().get(FogLurkerMod.id("hunters_bunker")).orElseThrow();
                    t.placeInWorld(level, at, at, new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings(),
                            level.getRandom(), 2);
                    p.teleportTo(level, at.getX() + 5.5, at.getY() + 14.6, at.getZ() + 22.5, 180F, 38F);
                });
            }
            case 110 -> shot(mc, "foglurker_bunker_door.png");
            case 120 -> mc.stop();
            default -> {
            }
        }
    }

    /** Armour of the Fog on two stands, made from netherite (left) and from diamond (right, outlined). */
    private static void armorScene(Minecraft mc, MinecraftServer server) {
        switch (ticks) {
            case 40 -> {
                mc.options.hideGui = true;
                server.execute(() -> {
                    ServerPlayer p = sp(server);
                    ServerLevel level = p.serverLevel();
                    level.setDayTime(6000);
                    p.setGameMode(GameType.SPECTATOR);
                    int gx = p.getBlockX();
                    int gz = p.getBlockZ();
                    int gy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, gx, gz);
                    for (int x = gx - 4; x <= gx + 4; x++) {
                        for (int z = gz - 2; z <= gz + 6; z++) {
                            level.setBlock(new BlockPos(x, gy - 1, z), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
                            for (int dy = 0; dy < 4; dy++) {
                                level.setBlock(new BlockPos(x, gy + dy, z), Blocks.AIR.defaultBlockState(), 2);
                            }
                        }
                    }
                    BlockPos at = new BlockPos(gx, gy, gz);
                    for (int i = 0; i < 2; i++) {
                        var stand = net.minecraft.world.entity.EntityType.ARMOR_STAND.create(level);
                        stand.moveTo(at.getX() + 0.5 + (i == 0 ? -0.9 : 0.9), at.getY(), at.getZ() + 3.5, 180F, 0F);
                        net.minecraft.world.entity.EquipmentSlot[] slots = {net.minecraft.world.entity.EquipmentSlot.HEAD,
                                net.minecraft.world.entity.EquipmentSlot.CHEST, net.minecraft.world.entity.EquipmentSlot.LEGS,
                                net.minecraft.world.entity.EquipmentSlot.FEET};
                        for (int k = 0; k < 4; k++) {
                            stand.setItemSlot(slots[k], new net.minecraft.world.item.ItemStack(com.foglurker.armor.FogArmor.supplier(i * 4 + k).get()));
                        }
                        level.addFreshEntity(stand);
                    }
                    p.teleportTo(level, at.getX() + 0.5, at.getY() + 0.4, at.getZ() + 0.6, 0F, 10F);
                });
            }
            case 110 -> shot(mc, "foglurker_armor_worn.png");
            case 115 -> server.execute(() -> {
                ServerPlayer p = sp(server);
                p.teleportTo(p.serverLevel(), p.getX(), p.getY(), p.getZ() + 5.8, 180F, 10F);
            });
            case 170 -> shot(mc, "foglurker_armor_worn_back.png");
            case 180 -> mc.stop();
            default -> {
            }
        }
    }

    /** Lying down in a bed at night with the picture earned and the red words forced: what the sleeper sees. */
    private static void sleepWordsScene(Minecraft mc, MinecraftServer server) {
        switch (ticks) {
            case 40 -> {
                mc.options.hideGui = false;
                server.execute(() -> {
                    ServerPlayer p = sp(server);
                    ServerLevel level = p.serverLevel();
                    level.setDayTime(18000);
                    p.setGameMode(GameType.CREATIVE);
                    var data = com.foglurker.world.FogLurkerSavedData.get(server);
                    data.setNaturalSpawning(false); // (no sleep paralysis roll in the way)
                    data.profile(p.getUUID()).sawRealShape = true;
                    com.foglurker.world.SleepParalysis.forceWords(p);
                    BlockPos foot = p.blockPosition().east(2);
                    level.setBlock(foot.below(), Blocks.STONE.defaultBlockState(), 2);
                    level.setBlock(foot.below().east(), Blocks.STONE.defaultBlockState(), 2);
                    level.setBlock(foot, Blocks.RED_BED.defaultBlockState()
                            .setValue(net.minecraft.world.level.block.BedBlock.FACING, net.minecraft.core.Direction.EAST)
                            .setValue(net.minecraft.world.level.block.BedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.FOOT), 3);
                    level.setBlock(foot.east(), Blocks.RED_BED.defaultBlockState()
                            .setValue(net.minecraft.world.level.block.BedBlock.FACING, net.minecraft.core.Direction.EAST)
                            .setValue(net.minecraft.world.level.block.BedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.HEAD), 3);
                    var result = p.startSleepInBed(foot.east());
                    FogLurkerMod.LOGGER.info("Showcase: sleeping {}", result.left().map(Object::toString).orElse("ok"));
                });
            }
            case 75, 82, 90, 97 -> shot(mc, "foglurker_sleep_words_" + ticks + ".png");
            case 110 -> mc.stop();
            default -> {
            }
        }
    }

    private static void scaresScene(Minecraft mc, MinecraftServer server) {
        switch (ticks) {
            case 40 -> {
                mc.options.hideGui = true;
                server.execute(() -> {
                    ServerPlayer p = sp(server);
                    ServerLevel level = p.serverLevel();
                    level.setDayTime(6000);
                    p.setGameMode(GameType.CREATIVE);
                    stageX = p.getBlockX();
                    stageZ = p.getBlockZ();
                    stageY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, stageX, stageZ);
                    for (int x = stageX - 24; x <= stageX + 24; x++) {
                        for (int z = stageZ - 24; z <= stageZ + 24; z++) {
                            level.setBlock(new BlockPos(x, stageY - 1, z), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
                            for (int dy = 0; dy < 10; dy++) {
                                level.setBlock(new BlockPos(x, stageY + dy, z), Blocks.AIR.defaultBlockState(), 2);
                            }
                        }
                    }
                    p.teleportTo(level, stageX + 0.5, stageY, stageZ + 0.5, 0F, 5F);
                });
            }
            case 140 -> FogLurkerMod.LOGGER.info("Showcase: apparition spawned={} count={}", com.foglurker.client.Apparitions.spawn(),
                    com.foglurker.client.Apparitions.count());
            case 146 -> shot(mc, "foglurker_apparition_edge.png");
            case 150 -> {
                net.minecraft.world.phys.Vec3 at = com.foglurker.client.Apparitions.firstPos();
                FogLurkerMod.LOGGER.info("Showcase: apparition at {} still there before looking: {}", at, com.foglurker.client.Apparitions.count());
                if (at != null) {
                    float yaw = (float) Math.toDegrees(Math.atan2(at.z - mc.player.getZ(), at.x - mc.player.getX())) - 90F;
                    server.execute(() -> sp(server).teleportTo(sp(server).serverLevel(), stageX + 0.5, stageY, stageZ + 0.5, yaw, 5F));
                }
            }
            case 170 -> {
                FogLurkerMod.LOGGER.info("Showcase: apparitions left after looking straight at it: {}", com.foglurker.client.Apparitions.count());
                shot(mc, "foglurker_apparition_gone.png");
            }
            case 180 -> server.execute(() -> {
                ServerPlayer p = sp(server);
                ServerLevel level = p.serverLevel();
                p.teleportTo(level, stageX + 0.5, stageY, stageZ + 0.5, 0F, 8F);
                sinker = ModEntities.FOG_LURKER.get().create(level);
                sinker.moveTo(stageX + 0.5, stageY, stageZ + 6.5, 180F, 0F);
                sinker.setYHeadRot(180F);
                sinker.setYBodyRot(180F);
                sinker.setNoAi(true);
                level.addFreshEntity(sinker);
                // Lying in a patch of tall grass and ferns, like a dog.
                for (int x = -2; x <= 2; x++) {
                    for (int z = 4; z <= 8; z++) {
                        if (x == 0 && z == 6) {
                            continue;
                        }
                        var plant = (x + z) % 3 == 0 ? Blocks.LARGE_FERN.defaultBlockState() : Blocks.TALL_GRASS.defaultBlockState();
                        net.minecraft.world.level.block.DoublePlantBlock.placeAt(level, plant, new BlockPos(stageX + x, stageY, stageZ + z), 2);
                    }
                }
                sinker.setLying(true);
            });
            case 260 -> {
                mc.options.hideGui = true;
                shot(mc, "foglurker_lying.png");
            }
            case 270 -> server.execute(() -> {
                ServerPlayer p = sp(server);
                p.teleportTo(p.serverLevel(), stageX + 3.5, stageY, stageZ + 3.0, 45F, 22F);
            });
            case 300 -> shot(mc, "foglurker_lying_close.png");
            case 310 -> server.execute(() -> {
                ServerPlayer p = sp(server);
                p.teleportTo(p.serverLevel(), stageX + 0.5, stageY, stageZ + 0.5, 0F, 8F);
            });
            case 395 -> server.execute(() -> {
                ServerPlayer p = sp(server);
                ServerLevel level = p.serverLevel();
                for (int x = -2; x <= 2; x++) {
                    for (int z = 4; z <= 8; z++) {
                        level.setBlock(new BlockPos(stageX + x, stageY, stageZ + z), Blocks.AIR.defaultBlockState(), 2);
                        level.setBlock(new BlockPos(stageX + x, stageY + 1, stageZ + z), Blocks.AIR.defaultBlockState(), 2);
                    }
                }
                p.teleportTo(level, stageX + 2.5, stageY, stageZ + 3.5, 35F, 25F);
            });
            case 410 -> shot(mc, "foglurker_lying_open.png");
            case 412 -> server.execute(() -> {
                ServerPlayer p = sp(server);
                p.teleportTo(p.serverLevel(), stageX + 3.5, stageY, stageZ + 6.5, 90F, 15F);
            });
            case 422 -> shot(mc, "foglurker_lying_side.png");
            case 425 -> mc.options.hideGui = false;
            case 430 -> shot(mc, "foglurker_vignette.png");
            case 432 -> mc.options.hideGui = true;
            case 434 -> server.execute(() -> {
                ServerPlayer p = sp(server);
                ServerLevel level = p.serverLevel();
                sinker.setLying(false);
                for (int x = -2; x <= 2; x++) {
                    for (int z = 4; z <= 8; z++) {
                        level.setBlock(new BlockPos(stageX + x, stageY, stageZ + z), Blocks.AIR.defaultBlockState(), 2);
                        level.setBlock(new BlockPos(stageX + x, stageY + 1, stageZ + z), Blocks.AIR.defaultBlockState(), 2);
                    }
                }
                p.teleportTo(level, stageX + 0.5, stageY, stageZ + 2.0, 0F, 22F);
            });
            case 444 -> shot(mc, "foglurker_standing.png");
            case 446 -> server.execute(() -> sinker.beginFlop());
            case 456 -> shot(mc, "foglurker_flop.png");
            case 480 -> mc.stop();
            default -> {
            }
        }
        if (ticks > 190 && ticks < 435) {
            ClientEffects.setFogTarget(0.6F);
        }
    }

    // ------------------------------------------------------------------ snowy mountain scene

    private static void snowScene(Minecraft mc, MinecraftServer server) {
        switch (ticks) {
            case 40 -> {
                mc.options.hideGui = true;
                server.execute(() -> goToSnowyMountain(server));
            }
            case 200 -> server.execute(() -> placeSnowScene(server));
            case 300 -> shot(mc, "foglurker_snow_close.png");
            case 310 -> server.execute(() -> {
                ServerPlayer p = sp(server);
                p.teleportTo(p.serverLevel(), stageX - dirX * 8 + 0.5, stageY + 5, stageZ - dirZ * 8 + 0.5, sceneYaw, 22F);
            });
            case 390 -> shot(mc, "foglurker_snow_wide.png");
            case 640 -> shot(mc, "foglurker_snow_fog.png");
            case 660 -> mc.stop();
            default -> {
            }
        }
        if (ticks > 400 && ticks < 650) {
            ClientEffects.setFogTarget(0.55F);
        }
    }

    private static void goToSnowyMountain(MinecraftServer server) {
        ServerPlayer p = sp(server);
        ServerLevel level = p.serverLevel();
        level.setDayTime(5000);
        level.setWeatherParameters(6000, 0, false, false);
        p.setGameMode(GameType.CREATIVE);
        var found = level.findClosestBiome3d(b -> b.is(net.minecraft.world.level.biome.Biomes.SNOWY_SLOPES)
                        || b.is(net.minecraft.world.level.biome.Biomes.FROZEN_PEAKS) || b.is(net.minecraft.world.level.biome.Biomes.JAGGED_PEAKS),
                p.blockPosition(), 6400, 32, 64);
        if (found == null) {
            FogLurkerMod.LOGGER.warn("Showcase: no snowy mountain found");
            return;
        }
        BlockPos at = found.getFirst();
        FogLurkerMod.LOGGER.info("Showcase: snowy mountain ({}) at {}", found.getSecond().unwrapKey().map(Object::toString).orElse("?"), at);
        level.getChunk(at.getX() >> 4, at.getZ() >> 4); // generate it now
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ());
        p.teleportTo(level, at.getX() + 0.5, y + 1, at.getZ() + 0.5, 0F, 10F);
    }

    private static int dirX;
    private static int dirZ;
    private static float sceneYaw;

    private static void placeSnowScene(MinecraftServer server) {
        ServerPlayer p = sp(server);
        ServerLevel level = p.serverLevel();
        int px = p.getBlockX();
        int pz = p.getBlockZ();
        // Face uphill so the peak is the backdrop.
        int[][] dirs = {{0, 1}, {-1, 0}, {0, -1}, {1, 0}};
        float[] yaws = {0F, 90F, 180F, -90F};
        int best = 0;
        int bestH = Integer.MIN_VALUE;
        for (int i = 0; i < 4; i++) {
            int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, px + dirs[i][0] * 24, pz + dirs[i][1] * 24);
            if (h > bestH) {
                bestH = h;
                best = i;
            }
        }
        dirX = dirs[best][0];
        dirZ = dirs[best][1];
        sceneYaw = yaws[best];
        stageX = px;
        stageZ = pz;
        stageY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, px, pz);
        // Carve a flat snowy ledge 11 wide and 12 deep into the slope.
        var snow = net.minecraft.world.level.block.Blocks.SNOW_BLOCK.defaultBlockState();
        var air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        for (int f = -10; f <= 11; f++) {
            for (int side = -5; side <= 5; side++) {
                int x = px + dirX * f - dirZ * side;
                int z = pz + dirZ * f + dirX * side;
                for (int dy = -3; dy < 0; dy++) {
                    level.setBlock(new BlockPos(x, stageY + dy, z), snow, 2);
                }
                for (int dy = 0; dy < 12; dy++) {
                    level.setBlock(new BlockPos(x, stageY + dy, z), air, 2);
                }
            }
        }
        p.teleportTo(level, px + 0.5, stageY, pz + 0.5, sceneYaw, 10F);
        // Hiding form (a wolf, at home on a snowy mountain) and its real form, side by side.
        spawnAt(level, px + dirX * 5 + dirZ * 2, pz + dirZ * 5 - dirX * 2, Disguise.WOLF, false, sceneYaw + 180F);
        spawnAt(level, px + dirX * 5 - dirZ * 2, pz + dirZ * 5 + dirX * 2, Disguise.CRAWLER, true, sceneYaw + 180F);
    }

    /** The portrait scene leaves the player high in the sky: clear what it built and stand on the ground again. */
    private static void backToGround(MinecraftServer server) {
        ServerPlayer p = sp(server);
        ServerLevel level = p.serverLevel();
        int x = p.getBlockX();
        int z = p.getBlockZ();
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -6; dz <= 6; dz++) {
                for (int y = 280; y < 320; y++) {
                    level.setBlockAndUpdate(new net.minecraft.core.BlockPos(x + dx, y, z + dz),
                            net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                }
            }
        }
        p.getAbilities().flying = false;
        p.onUpdateAbilities();
        int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        p.teleportTo(level, x + 0.5, ground, z + 0.5, p.getYRot(), 0F);
    }

    /** Someone who has had sleep paralysis goes to bed at night: the faint picture, and the always-there fog. */
    private static void sleepScene(Minecraft mc, MinecraftServer server) {
        switch (ticks) {
            case 10 -> server.execute(() -> {
                backToGround(server);
                sp(server).serverLevel().setDayTime(6000);
            });
            case 50 -> shot(mc, "foglurker_ambient_fog.png");
            case 55 -> server.execute(() -> sp(server).serverLevel().setDayTime(18000));
            case 70 -> server.execute(() -> {
                ServerPlayer p = sp(server);
                ServerLevel level = p.serverLevel();
                p.setGameMode(GameType.SURVIVAL);
                var prof = com.foglurker.world.FogLurkerSavedData.get(server).profile(p.getUUID());
                prof.sleepParalysisSeen = true;
                prof.sleepParalysisForced = false;
                net.minecraft.core.BlockPos foot = p.blockPosition().north(2);
                net.minecraft.core.BlockPos head = foot.north();
                level.setBlockAndUpdate(foot, net.minecraft.world.level.block.Blocks.RED_BED.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.BedBlock.FACING, net.minecraft.core.Direction.NORTH));
                level.setBlockAndUpdate(head, net.minecraft.world.level.block.Blocks.RED_BED.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.BedBlock.FACING, net.minecraft.core.Direction.NORTH)
                        .setValue(net.minecraft.world.level.block.BedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.HEAD));
                p.startSleepInBed(head).ifLeft(problem -> FogLurkerMod.LOGGER.info("Showcase: could not sleep: {}", problem));
            });
            case 150 -> shot(mc, "foglurker_sleep_vision.png");
            case 170 -> mc.stop();
            default -> {
            }
        }
    }

    /** The crawler's face against the open sky, for the faint picture shown in bed after sleep paralysis. */
    // ------------------------------------------------------------------ the new model: crawling, standing, hanging from a tree
    private static int nmX, nmY, nmZ;

    private static void newModelScene(Minecraft mc, MinecraftServer server) {
        switch (ticks) {
            case 40 -> {
                mc.options.hideGui = true;
                mc.options.fov().set(70);
                server.execute(() -> {
                    ServerPlayer p = sp(server);
                    ServerLevel level = p.serverLevel();
                    level.setDayTime(6000);
                    level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DAYLIGHT).set(false, server);
                    p.setGameMode(GameType.SPECTATOR);
                    nmX = p.getBlockX();
                    nmZ = p.getBlockZ();
                    nmY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, nmX, nmZ);
                    for (int x = nmX - 22; x <= nmX + 22; x++) {
                        for (int z = nmZ - 22; z <= nmZ + 22; z++) {
                            level.setBlockAndUpdate(new BlockPos(x, nmY - 1, z), Blocks.GRASS_BLOCK.defaultBlockState());
                            for (int dy = 0; dy < 16; dy++) {
                                level.setBlockAndUpdate(new BlockPos(x, nmY + dy, z), Blocks.AIR.defaultBlockState());
                            }
                        }
                    }
                    // An oak: a 6 block trunk and a wide canopy from 4 blocks up.
                    int tx = nmX + 7;
                    int tz = nmZ - 6;
                    for (int dy = 0; dy < 6; dy++) {
                        level.setBlockAndUpdate(new BlockPos(tx, nmY + dy, tz), Blocks.OAK_LOG.defaultBlockState());
                    }
                    for (int dy = 4; dy <= 6; dy++) {
                        int r = dy == 6 ? 1 : 3;
                        for (int dx = -r; dx <= r; dx++) {
                            for (int dz = -r; dz <= r; dz++) {
                                BlockPos lp = new BlockPos(tx + dx, nmY + dy, tz + dz);
                                if (level.getBlockState(lp).isAir()) {
                                    level.setBlockAndUpdate(lp, Blocks.OAK_LEAVES.defaultBlockState()
                                            .setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true));
                                }
                            }
                        }
                    }
                    level.setBlockAndUpdate(new BlockPos(tx, nmY + 7, tz), Blocks.OAK_LEAVES.defaultBlockState()
                            .setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true));
                    // Crawling, side on.
                    FogLurkerEntity crawl = nmSpawn(level, nmX - 0.5, nmY, nmZ + 3.5, 90F);
                    crawl.setForm(FogLurkerEntity.FORM_BIG);
                    // The old crawler (its attacking form) and the bruised stray, for comparison.
                    nmSpawn(level, nmX + 4.5, nmY, nmZ + 3.5, 90F);
                    FogLurkerEntity stray = nmSpawn(level, nmX + 8.5, nmY, nmZ + 3.5, 90F);
                    stray.setForm(FogLurkerEntity.FORM_BRUISED);
                    stray.setAggressive(false);
                    // Standing up in the open, left of the tree: taller than it.
                    FogLurkerEntity stand = nmSpawn(level, nmX - 11.5, nmY, nmZ - 6.5, 200F);
                    stand.setForm(FogLurkerEntity.FORM_BIG);
                    stand.setStanding(true);
                    // Hanging under the edge of the canopy.
                    FogLurkerEntity hang = nmSpawn(level, tx - 1.5, nmY + 4 - FogLurkerEntity.HANGING_HEIGHT - 0.01, tz + 1.5, 170F);
                    hang.setForm(FogLurkerEntity.FORM_BIG);
                    hang.setHanging(true);
                    p.teleportTo(level, nmX + 0.5, nmY + 3.0, nmZ + 13.5, 180F, -6F);
                });
            }
            case 200 -> shot(mc, "foglurker_newmodel_wide.png");
            case 210 -> nmLook(server, nmX - 1.0, nmY + 1.0, nmZ + 9.5, nmX - 1.0, nmY + 0.9, nmZ + 3.5);
            case 260 -> shot(mc, "foglurker_newmodel_crawl.png");
            case 270 -> nmLook(server, nmX + 4.5, nmY + 0.6, nmZ + 1.5, nmX + 4.5, nmY + 2.4, nmZ - 3.5);
            case 320 -> shot(mc, "foglurker_newmodel_hang.png");
            case 330 -> nmLook(server, nmX + 1.5, nmY + 2.0, nmZ + 12.5, nmX - 3.0, nmY + 4.5, nmZ - 6.5);
            case 380 -> shot(mc, "foglurker_newmodel_stand.png");
            case 390 -> nmLook(server, nmX + 4.0, nmY + 1.0, nmZ + 12.5, nmX + 4.0, nmY + 0.8, nmZ + 3.5);
            case 440 -> shot(mc, "foglurker_newmodel_forms.png");
            case 450 -> server.execute(() -> {
                sp(server).serverLevel().setDayTime(13200);
                sp(server).teleportTo(sp(server).serverLevel(), nmX + 0.5, nmY + 3.0, nmZ + 13.5, 180F, -6F);
            });
            case 530 -> shot(mc, "foglurker_newmodel_dusk.png");
            // its face, head on (its two eyes glowing at dusk)
            case 535 -> nmLook(server, nmX - 7.0, nmY - 0.6, nmZ + 3.5, nmX - 3.0, nmY + 0.6, nmZ + 3.5);
            case 575 -> shot(mc, "foglurker_newmodel_face.png");
            case 590 -> mc.stop();
            default -> {
            }
        }
    }

    // ------------------------------------------------------------------ the big one in mid-air, from every side
    private static FogLurkerEntity viewMob;
    private static double vx, vy, vz;

    /** Puts the camera's eye at (ex, ey, ez), looking at (tx, ty, tz). */
    private static void eye(MinecraftServer server, double ex, double ey, double ez, double tx, double ty, double tz) {
        nmLook(server, ex, ey - 1.62, ez, tx, ty, tz);
    }

    /**
     * Dev check: the big one held still in the air over a grass field (no gravity, no AI, facing south), photographed
     * from above, in front, both sides and below; then risen to its full height (foglurker_views_*.png).
     */
    private static void viewsScene(Minecraft mc, MinecraftServer server) {
        switch (ticks) {
            case 40 -> {
                mc.options.hideGui = true;
                mc.options.fov().set(70);
                server.execute(() -> {
                    ServerPlayer p = sp(server);
                    ServerLevel level = p.serverLevel();
                    level.setDayTime(6000);
                    level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DAYLIGHT).set(false, server);
                    p.setGameMode(GameType.SPECTATOR);
                    int x0 = p.getBlockX();
                    int z0 = p.getBlockZ();
                    int gy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x0, z0);
                    for (int x = x0 - 24; x <= x0 + 24; x++) {
                        for (int z = z0 - 24; z <= z0 + 24; z++) {
                            level.setBlockAndUpdate(new BlockPos(x, gy - 1, z), Blocks.GRASS_BLOCK.defaultBlockState());
                            for (int dy = 0; dy < 40; dy++) {
                                level.setBlockAndUpdate(new BlockPos(x, gy + dy, z), Blocks.AIR.defaultBlockState());
                            }
                        }
                    }
                    vx = x0 + 0.5;
                    vy = gy + 20;
                    vz = z0 + 0.5;
                    viewMob = nmSpawn(level, vx, vy, vz, 0F);
                    viewMob.setForm(FogLurkerEntity.FORM_BIG);
                    viewMob.setAggressive(false);
                    viewMob.setNoGravity(true);
                    eye(server, vx, vy + 1.5, vz + 8.0, vx, vy + 0.9, vz);
                });
            }
            // in the air: from above, in front, its right side, its left side, below
            case 140 -> eye(server, vx, vy + 6.5, vz + 0.01, vx, vy + 0.5, vz);
            case 170 -> shot(mc, "foglurker_views_above.png");
            case 175 -> eye(server, vx, vy + 1.3, vz + 7.0, vx, vy + 0.9, vz);
            case 205 -> shot(mc, "foglurker_views_front.png");
            case 210 -> eye(server, vx - 7.5, vy + 1.3, vz, vx, vy + 0.9, vz);
            case 240 -> shot(mc, "foglurker_views_right.png");
            case 245 -> eye(server, vx + 7.5, vy + 1.3, vz, vx, vy + 0.9, vz);
            case 275 -> shot(mc, "foglurker_views_left.png");
            case 280 -> {
                server.execute(() -> sp(server).serverLevel().setDayTime(1000)); // (the sun low: not right behind it)
                eye(server, vx, vy - 6.5, vz + 0.01, vx, vy + 0.5, vz);
            }
            case 310 -> shot(mc, "foglurker_views_below.png");
            // standing up to its full height
            case 315 -> server.execute(() -> {
                sp(server).serverLevel().setDayTime(6000);
                viewMob.setStanding(true);
            });
            case 320 -> eye(server, vx, vy + 4.8, vz + 12.5, vx, vy + 4.8, vz);
            case 380 -> shot(mc, "foglurker_views_standing_front.png");
            case 385 -> eye(server, vx + 12.5, vy + 4.8, vz, vx, vy + 4.8, vz);
            case 415 -> shot(mc, "foglurker_views_standing_side.png");
            case 430 -> mc.stop();
            default -> {
            }
        }
    }

    // ------------------------------------------------------------------ the new animations, one by one
    private static FogLurkerEntity animMob;
    private static double ax, ay, az;
    private static int tiltShot = -1, sniffShot = -1, digStart = -1;

    /** Moves the creature (no AI) a little along +z each tick, so it walks (the rig goes by how far it really moves). */
    private static void animStep(MinecraftServer server, double x, double z0, int from, double perTick) {
        double z = z0 + (ticks - from) * perTick;
        server.execute(() -> animMob.setPos(x, ay, z));
    }

    /**
     * Dev check: each of the big one's newer animations in the game (foglurker_anims_*.png): looking up, the tail
     * dragged, lashed and swept, a scream, rising up, crawling under a low glass roof, the head tilt, sniffing, digging in.
     */
    private static void animsScene(Minecraft mc, MinecraftServer server) {
        int t = ticks;
        if (t == 40) {
            mc.options.hideGui = true;
            mc.options.fov().set(60);
            server.execute(() -> {
                ServerPlayer p = sp(server);
                ServerLevel level = p.serverLevel();
                level.setDayTime(6000);
                level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DAYLIGHT).set(false, server);
                com.foglurker.world.FogLurkerSavedData.get(server).setNaturalSpawning(false);
                p.setGameMode(GameType.CREATIVE);
                p.getAbilities().flying = true;
                p.onUpdateAbilities();
                int x0 = p.getBlockX();
                int z0 = p.getBlockZ();
                int gy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x0, z0);
                for (int x = x0 - 20; x <= x0 + 28; x++) {
                    for (int z = z0 - 16; z <= z0 + 24; z++) {
                        level.setBlockAndUpdate(new BlockPos(x, gy - 1, z), Blocks.GRASS_BLOCK.defaultBlockState());
                        for (int dy = 0; dy < 24; dy++) {
                            level.setBlockAndUpdate(new BlockPos(x, gy + dy, z), Blocks.AIR.defaultBlockState());
                        }
                    }
                }
                // a low glass roof two blocks up, to crawl under
                for (int x = x0 + 11; x <= x0 + 13; x++) {
                    for (int z = z0; z <= z0 + 12; z++) {
                        level.setBlockAndUpdate(new BlockPos(x, gy + 2, z), Blocks.GLASS.defaultBlockState());
                    }
                }
                ax = x0 + 0.5;
                ay = gy;
                az = z0 + 0.5;
                animMob = nmSpawn(level, ax, ay, az, 0F);
                animMob.setForm(FogLurkerEntity.FORM_BIG);
                animMob.setAggressive(false);
            });
        }
        if (t == 45) {
            eye(server, ax + 8, ay + 2.5, az + 1, ax, ay + 0.8, az + 1);
        }
        if (t == 100) {
            shot(mc, "foglurker_anims_0_idle.png");
        }
        // looking up: something high above it
        if (t >= 102 && t <= 165) {
            server.execute(() -> {
                animMob.setXRot(-40F);
                animMob.xRotO = -40F;
            });
        }
        if (t == 165) {
            shot(mc, "foglurker_anims_1_look_up.png");
        }
        if (t == 168) {
            server.execute(() -> {
                animMob.setXRot(0F);
                animMob.xRotO = 0F;
            });
        }
        // the tail dragged as it walks
        if (t == 190) {
            eye(server, ax + 8, ay + 2.5, az + 3, ax, ay + 0.6, az + 3);
        }
        if (t >= 190 && t <= 250) {
            animStep(server, ax, az - 1, 190, 0.07);
        }
        if (t == 246) {
            shot(mc, "foglurker_anims_2_tail_drag.png");
        }
        // it notices you: the tail lashes once, then sweeps as it waits to pounce
        if (t == 262) {
            eye(server, ax + 5, ay + 4.5, az - 5, ax, ay + 0.3, az + 1);
        }
        if (t == 280) {
            server.execute(() -> animMob.setAggressive(true));
        }
        if (t == 285) {
            shot(mc, "foglurker_anims_3_tail_whip.png");
        }
        if (t == 350) {
            shot(mc, "foglurker_anims_4_tail_wag.png");
        }
        // a scream
        if (t == 360) {
            server.execute(() -> animMob.setAggressive(false));
            eye(server, ax + 6, ay + 2.2, az + 9, ax, ay + 1.0, az + 3);
        }
        if (t == 400) {
            server.execute(() -> animMob.scream(1.0F, 1.0F));
        }
        if (t == 412) {
            shot(mc, "foglurker_anims_5_scream.png");
        }
        // rising up from still
        if (t == 440) {
            eye(server, ax + 9, ay + 2.5, az + 3, ax, ay + 1.5, az + 3);
        }
        if (t == 460) {
            server.execute(() -> animMob.setUpright(true));
        }
        if (t == 464) {
            shot(mc, "foglurker_anims_6_stand_up.png");
        }
        if (t == 490) {
            server.execute(() -> animMob.setUpright(false));
        }
        // crawling under the low roof
        if (t == 520) {
            eye(server, ax + 12 + 7, ay + 1.6, az + 5, ax + 12, ay + 0.6, az + 5);
        }
        if (t >= 520 && t <= 620) {
            animStep(server, ax + 12, az - 2, 520, 0.07);
        }
        if (t == 612) {
            shot(mc, "foglurker_anims_7_crawl_under.png");
        }
        // back out in the open, calm: when its head tilt and its sniffing come round (they go by the world's time)
        if (t == 625) {
            server.execute(() -> animMob.setPos(ax, ay, az));
            eye(server, ax + 5, ay + 2.0, az + 7, ax, ay + 0.8, az + 1.5);
        }
        if (t == 660 && mc.level != null) {
            long now = mc.level.getGameTime();
            int id = animMob.getId();
            tiltShot = t + findWindow(now + 30, id, 11, 340F, 0.12F, 0.5F, false);
            sniffShot = t + findWindow(now + 30, id, 12, 420F, 0.12F, 0.5F, true);
            FogLurkerMod.LOGGER.info("Showcase: head tilt at {}, sniff at {}", tiltShot, sniffShot);
        }
        if (t == tiltShot) {
            shot(mc, "foglurker_anims_8_head_tilt.png");
        }
        if (t == sniffShot) {
            shot(mc, "foglurker_anims_9_sniff.png");
        }
        // digging itself into the ground, last (it is gone after)
        if (t > 660 && digStart < 0 && t > Math.max(tiltShot, sniffShot) + 5) {
            digStart = t;
            server.execute(() -> animMob.beginFlop());
        }
        if (digStart > 0 && t == digStart + 12) {
            shot(mc, "foglurker_anims_10_dig.png");
        }
        if (digStart > 0 && t == digStart + 50) {
            mc.stop();
        }
    }

    /**
     * Dev check: the leap (foglurker_leap_*.png): up onto a stone ledge five blocks high, then a pounce across the grass.
     * Its height is logged every tick.
     */
    private static void leapScene(Minecraft mc, MinecraftServer server) {
        int t = ticks;
        if (t == 40) {
            mc.options.hideGui = true;
            mc.options.fov().set(70);
            server.execute(() -> {
                ServerPlayer p = sp(server);
                ServerLevel level = p.serverLevel();
                level.setDayTime(6000);
                level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DAYLIGHT).set(false, server);
                com.foglurker.world.FogLurkerSavedData.get(server).setNaturalSpawning(false);
                p.setGameMode(GameType.CREATIVE);
                p.getAbilities().flying = true;
                p.onUpdateAbilities();
                int x0 = p.getBlockX();
                int z0 = p.getBlockZ();
                int gy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x0, z0);
                for (int x = x0 - 20; x <= x0 + 20; x++) {
                    for (int z = z0 - 16; z <= z0 + 30; z++) {
                        level.setBlockAndUpdate(new BlockPos(x, gy - 1, z), Blocks.GRASS_BLOCK.defaultBlockState());
                        for (int dy = 0; dy < 24; dy++) {
                            level.setBlockAndUpdate(new BlockPos(x, gy + dy, z), Blocks.AIR.defaultBlockState());
                        }
                    }
                }
                for (int x = x0 - 1; x <= x0 + 1; x++) {
                    for (int z = z0 + 4; z <= z0 + 6; z++) {
                        for (int y = 0; y < 5; y++) {
                            level.setBlockAndUpdate(new BlockPos(x, gy + y, z), Blocks.STONE.defaultBlockState());
                        }
                    }
                }
                ax = x0 + 0.5;
                ay = gy;
                az = z0 + 0.5;
                animMob = nmSpawn(level, ax, ay, az, 0F);
                animMob.setForm(FogLurkerEntity.FORM_BIG);
                animMob.setAggressive(true);
            });
        }
        if (t == 45) {
            eye(server, ax + 13, ay + 4, az + 3, ax, ay + 3, az + 3);
        }
        if (t == 100) {
            server.execute(() -> FogLurkerMod.LOGGER.info("Showcase: leap up {}", animMob.leapAt(new Vec3(ax, ay + 5, az + 5.0))));
        }
        if (t >= 100 && t <= 150) {
            server.execute(() -> FogLurkerMod.LOGGER.info("Showcase: leap t={} y={} z={} leaping={}", t, String.format("%.2f", animMob.getY() - ay),
                    String.format("%.2f", animMob.getZ() - az), animMob.isLeaping()));
        }
        if (t == 105) {
            shot(mc, "foglurker_leap_1_crouch.png");
        }
        if (t == 112) {
            shot(mc, "foglurker_leap_2_spring.png");
        }
        if (t == 119) {
            shot(mc, "foglurker_leap_3_air.png");
        }
        if (t == 130) {
            shot(mc, "foglurker_leap_4_over_the_edge.png");
        }
        if (t == 150) {
            shot(mc, "foglurker_leap_5_landed.png");
        }
        // a pounce across the grass, from the ledge's foot
        if (t == 160) {
            server.execute(() -> animMob.setPos(ax, ay, az + 10));
            eye(server, ax + 14, ay + 4, az + 15, ax, ay + 2.5, az + 15);
        }
        if (t == 190) {
            server.execute(() -> FogLurkerMod.LOGGER.info("Showcase: pounce {}", animMob.leapAt(new Vec3(ax, ay, az + 19))));
        }
        if (t >= 190 && t <= 240) {
            server.execute(() -> FogLurkerMod.LOGGER.info("Showcase: pounce t={} y={} z={} leaping={}", t, String.format("%.2f", animMob.getY() - ay),
                    String.format("%.2f", animMob.getZ() - az), animMob.isLeaping()));
        }
        if (t == 212) {
            shot(mc, "foglurker_leap_6_pounce.png");
        }
        // the high swipe, risen (that knocks you off your tower)
        if (t == 250) {
            server.execute(() -> {
                animMob.setPos(ax, ay, az + 19);
                animMob.setUpright(true);
            });
            eye(server, ax + 7, ay + 3, az + 19, ax, ay + 2.5, az + 19);
        }
        if (t == 280) {
            server.execute(() -> animMob.startKnock());
        }
        if (t == 287) {
            shot(mc, "foglurker_leap_7_swipe_up.png");
        }
        // climbing a wall upright (the client is told it clings to the wall; it is moved up it)
        if (t == 300) {
            server.execute(() -> {
                ServerLevel level = sp(server).serverLevel();
                for (int x = (int) Math.floor(ax) - 2; x <= (int) Math.floor(ax) + 2; x++) {
                    for (int y = 0; y < 12; y++) {
                        level.setBlockAndUpdate(new BlockPos(x, (int) ay + y, (int) Math.floor(az) - 8), Blocks.STONE.defaultBlockState());
                    }
                }
                animMob.setUpright(false);
                animMob.setNoGravity(true);
                animMob.setPos(ax, ay + 1, Math.floor(az) - 8 + 1.46);
                animMob.setYRot(180F);
                animMob.setYBodyRot(180F);
                animMob.setYHeadRot(180F);
            });
            eye(server, ax + 13, ay + 6, az - 4, ax, ay + 5.5, az - 6.5);
        }
        if (t == 305) {
            setClientCling(mc, FogLurkerEntity.CLING_WALL);
        }
        if (t >= 305 && t <= 360) {
            server.execute(() -> animMob.setPos(animMob.getX(), ay + 1 + (t - 305) * 0.08, animMob.getZ()));
        }
        if (t >= 306 && t <= 360 && t % 5 == 0) {
            setClientCling(mc, FogLurkerEntity.CLING_WALL);
        }
        if (t == 340) {
            shot(mc, "foglurker_leap_8_climb_up.png");
        }
        if (t == 350) {
            shot(mc, "foglurker_leap_9_climb_up_2.png");
        }
        if (t == 370) {
            mc.stop();
        }
    }

    private static int tx, tz;

    /** Moves the showcase creature (no AI) on the server, its yaw too. */
    private static void put(MinecraftServer server, double x, double y, double z, float yaw) {
        server.execute(() -> {
            animMob.setPos(x, y, z);
            animMob.setYRot(yaw);
            animMob.setYBodyRot(yaw);
            animMob.setYHeadRot(yaw);
        });
    }

    /**
     * A still (foglurker_cave_*.png): a long, dark cave tunnel underground, lit only by a couple of torches where you
     * stand; far down it, at the edge of the light, the big one clings upside down to the ceiling, facing you.
     */
    private static int shipW;

    /** The ship at anchor (the water just under its bow signs) and its wreck run aground on the beach next to it. */
    /** The two churches side by side (Christmas update): outside, inside, and from above. */
    private static void churchScene(Minecraft mc, MinecraftServer server) {
        int t = ticks - 100;
        if (t < 0) {
            return;
        }
        if (t == 0) {
            mc.options.hideGui = true;
            mc.options.fov().set(70);
            server.execute(() -> {
                ServerPlayer p = sp(server);
                ServerLevel level = p.serverLevel();
                com.foglurker.world.FogLurkerSavedData.get(server).setNaturalSpawning(false);
                p.setGameMode(GameType.SPECTATOR);
                level.setDayTime(6000);
                int x0 = p.getBlockX();
                int z0 = p.getBlockZ();
                int w = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x0, z0);
                for (int x = x0 - 10; x <= x0 + 50; x++) {
                    for (int z = z0 - 20; z <= z0 + 40; z++) {
                        for (int y = w - 3; y <= w + 30; y++) {
                            var st = y < w - 1 ? Blocks.DIRT.defaultBlockState() : y == w - 1 ? Blocks.GRASS_BLOCK.defaultBlockState()
                                    : Blocks.AIR.defaultBlockState();
                            level.setBlock(new BlockPos(x, y, z), st, 2);
                        }
                    }
                }
                var mgr = level.getStructureManager();
                var settings = new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings();
                BlockPos a = new BlockPos(x0, w - 1, z0);
                mgr.getOrCreate(FogLurkerMod.id("abandoned_church")).placeInWorld(level, a, a, settings, level.random, 2);
                BlockPos c = new BlockPos(x0 + 26, w - 1, z0);
                mgr.getOrCreate(FogLurkerMod.id("corrupted_church")).placeInWorld(level, c, c, settings, level.random, 2);
                tx = x0;
                tz = z0;
                shipW = w;
            });
        }
        int w = shipW;
        if (t == 160) {
            eye(server, tx - 9, w + 6, tz - 14, tx + 5, w + 5, tz + 8);
        }
        if (t == 240) {
            shot(mc, "foglurker_church_1_abandoned.png");
            eye(server, tx + 5.5, w + 2.6, tz + 1.5, tx + 5.5, w + 2, tz + 19);
        }
        if (t == 280) {
            shot(mc, "foglurker_church_2_abandoned_inside.png");
            eye(server, tx + 17, w + 6, tz - 14, tx + 31, w + 5, tz + 8);
        }
        if (t == 320) {
            shot(mc, "foglurker_church_3_corrupted.png");
            eye(server, tx + 31.5, w + 2.6, tz + 1.5, tx + 31.5, w + 2, tz + 19);
        }
        if (t == 360) {
            shot(mc, "foglurker_church_4_corrupted_inside.png");
            eye(server, tx + 18, w + 34, tz - 12, tx + 18, w, tz + 11);
        }
        if (t == 400) {
            shot(mc, "foglurker_church_5_above.png");
        }
        if (t == 410) {
            mc.stop();
        }
    }

    /** The crucifix's scene, from a little way off: the clouds part, the hand comes down and lifts it (or it escapes). */
    private static void crucifixScene(Minecraft mc, MinecraftServer server, boolean escape) {
        int t = ticks - 100;
        if (t < 0) {
            return;
        }
        if (t == 0) {
            mc.options.hideGui = true;
            mc.options.fov().set(80);
            server.execute(() -> {
                ServerPlayer p = sp(server);
                ServerLevel level = p.serverLevel();
                com.foglurker.world.FogLurkerSavedData.get(server).setNaturalSpawning(false);
                level.setDayTime(6000);
                int x0 = p.getBlockX();
                int z0 = p.getBlockZ();
                int w = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x0, z0);
                // A small open field (the clouds and hands are entities: they need no air cleared for them).
                for (int x = x0 - 16; x <= x0 + 16; x++) {
                    for (int z = z0 - 20; z <= z0 + 24; z++) {
                        for (int y = w - 2; y <= w + 24; y++) {
                            var st = y < w ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.AIR.defaultBlockState();
                            level.setBlock(new BlockPos(x, y, z), st, 2);
                        }
                    }
                }
                p.setGameMode(GameType.SPECTATOR);
                tx = x0;
                tz = z0;
                shipW = w;
            });
        }
        int w = shipW;
        if (t == 40) { // (after the server has made the field: tx, tz and shipW are set by then)
            eye(server, tx + 0.5, w + 3, tz - 14, tx + 0.5, w + 14, tz + 10);
        }
        if (t == 60) { // (the client has redrawn the field by now)
            server.execute(() -> {
                ServerPlayer p = sp(server);
                FogLurkerEntity l = com.foglurker.brain.LurkerDirector.spawn(p, Disguise.CRAWLER, Boolean.TRUE);
                if (l != null) {
                    l.teleportTo(tx + 0.5, w, tz + 10.5);
                    l.brain().huntNow();
                    l.brain().interveneForTests(p, escape ? com.foglurker.brain.DivineIntervention.Outcome.ESCAPED
                            : com.foglurker.brain.DivineIntervention.Outcome.BANISHED);
                }
            });
        }
        String k = escape ? "escape" : "banish";
        // (scene ticks are t - 60: banished it cowers, is held, then goes limp; escaping it tears free, then glares)
        int[][] shots = escape ? new int[][]{{100, 1}, {160, 2}, {240, 3}, {290, 4}, {300, 5}, {320, 6}}
                : new int[][]{{100, 1}, {160, 2}, {210, 3}, {240, 4}, {300, 5}, {310, 6}};
        for (int[] at : shots) {
            if (t == at[0]) {
                shot(mc, "foglurker_crucifix_" + k + "_" + at[1] + ".png");
            }
        }
        if (t == 330) {
            mc.stop();
        }
    }

    /** Signs (Christmas features 11 and 13): a Corrupted Present close up, then the decorated tree far off at dusk. */
    private static void signsScene(Minecraft mc, MinecraftServer server) {
        int t = ticks - 100;
        if (t < 0) {
            return;
        }
        if (t == 0) {
            mc.options.hideGui = true;
            mc.options.fov().set(70);
            server.execute(() -> {
                ServerPlayer p = sp(server);
                ServerLevel level = p.serverLevel();
                com.foglurker.world.FogLurkerSavedData.get(server).setNaturalSpawning(false);
                level.setDayTime(12600); // (dusk: light enough to see the present, dark enough for the tree's lights)
                int x0 = p.getBlockX();
                int z0 = p.getBlockZ();
                int w = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x0, z0);
                for (int x = x0 - 12; x <= x0 + 12; x++) {
                    for (int z = z0 - 8; z <= z0 + 60; z++) {
                        for (int y = w - 2; y <= w + 14; y++) {
                            var st = y < w ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.AIR.defaultBlockState();
                            level.setBlock(new BlockPos(x, y, z), st, 2);
                        }
                    }
                }
                level.setBlock(new BlockPos(x0, w, z0 + 4), com.foglurker.registry.ModBlocks.CORRUPTED_PRESENT.get().defaultBlockState(), 3);
                level.setBlock(new BlockPos(x0 + 2, w, z0 + 5), com.foglurker.registry.ModBlocks.CORRUPTED_PRESENT.get().defaultBlockState(), 3);
                p.setGameMode(GameType.SPECTATOR);
                tx = x0;
                tz = z0;
                shipW = w;
            });
        }
        int w = shipW;
        if (t == 40) {
            eye(server, tx + 2.5, w + 1.6, tz + 1.5, tx + 0.5, w + 0.3, tz + 4.5);
        }
        if (t == 60) {
            shot(mc, "foglurker_signs_1_present.png");
        }
        if (t == 70) {
            mc.execute(() -> com.foglurker.client.TreeApparition.show(new BlockPos(tx, w, tz + 34), 1200));
            eye(server, tx + 0.5, w + 2.5, tz - 4, tx + 0.5, w + 4, tz + 34);
        }
        if (t == 100) {
            shot(mc, "foglurker_signs_2_tree.png");
        }
        if (t == 110) {
            server.execute(() -> server.overworld().setDayTime(18000)); // (night: only its lights)
        }
        if (t == 150) {
            shot(mc, "foglurker_signs_3_tree_night.png");
        }
        if (t == 160) {
            mc.stop();
        }
    }

    // ------------------------------------------------------------------ Christmas feature 25: frame times, measured

    /** Frame times (ms) of the scenario being measured; null: not measuring. */
    private static java.util.List<Double> frameMs;
    private static long lastFrame;
    private static final java.util.Map<String, java.util.List<Double>> PERF_FRAMES = new java.util.LinkedHashMap<>();
    private static final java.util.Map<String, java.util.List<Double>> PERF_SERVER = new java.util.LinkedHashMap<>();
    private static final java.util.Map<String, String> PERF_NOTES = new java.util.LinkedHashMap<>();
    private static long perfGcCount;
    private static long perfGcMs;
    private static net.minecraft.world.phys.Vec3 perfStart;

    @SubscribeEvent
    public static void onFrame(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.START || !ENABLED) {
            return;
        }
        long now = System.nanoTime();
        if (frameMs != null && lastFrame != 0) {
            frameMs.add((now - lastFrame) / 1e6);
        }
        lastFrame = now;
    }

    private static void perfBegin(String scenario) {
        frameMs = PERF_FRAMES.computeIfAbsent(scenario, k -> new java.util.ArrayList<>());
        lastFrame = 0;
    }

    private static void perfServerWindow(MinecraftServer server, String scenario) {
        long[] nanos = server.tickTimes.clone();
        java.util.List<Double> into = PERF_SERVER.computeIfAbsent(scenario, k -> new java.util.ArrayList<>());
        for (long n : nanos) {
            into.add(n / 1e6);
        }
    }

    private static void perfGcBaseline() {
        perfGcCount = 0;
        perfGcMs = 0;
        for (var gc : java.lang.management.ManagementFactory.getGarbageCollectorMXBeans()) {
            perfGcCount += Math.max(0, gc.getCollectionCount());
            perfGcMs += Math.max(0, gc.getCollectionTime());
        }
    }

    private static void perfEnd(Minecraft mc, String scenario) {
        frameMs = null;
        long gcCount = 0;
        long gcMs = 0;
        for (var gc : java.lang.management.ManagementFactory.getGarbageCollectorMXBeans()) {
            gcCount += Math.max(0, gc.getCollectionCount());
            gcMs += Math.max(0, gc.getCollectionTime());
        }
        long heap = java.lang.management.ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed() >> 20;
        PERF_NOTES.put(scenario, "entities " + mc.level.getEntityCount() + ", particles " + mc.particleEngine.countParticles()
                + ", own fog frames/s " + com.foglurker.client.DepthFog.framesLastSecond() + ", heap " + heap + " MB, GC +"
                + (gcCount - perfGcCount) + " (" + (gcMs - perfGcMs) + " ms)");
        perfGcCount = gcCount;
        perfGcMs = gcMs;
    }

    private static String perfRow(String kind, String scenario, java.util.List<Double> values, String note) {
        java.util.List<Double> sorted = new java.util.ArrayList<>(values);
        sorted.sort(null);
        if (sorted.isEmpty()) {
            return "\n  PERF " + kind + " | " + scenario + " | unavailable (no samples)";
        }
        double mean = sorted.stream().mapToDouble(Double::doubleValue).average().orElse(Double.NaN);
        return String.format(java.util.Locale.ROOT,
                "%n  PERF %s | %-13s | n %d | median %.2f | mean %.2f | p95 %.2f | p99 %.2f | max %.2f | %s",
                kind, scenario, sorted.size(), pct(sorted, 50), mean, pct(sorted, 95), pct(sorted, 99),
                sorted.get(sorted.size() - 1), note == null ? "" : note);
    }

    private static double pct(java.util.List<Double> sorted, double p) {
        int i = (int) Math.ceil(p / 100.0 * sorted.size()) - 1;
        return sorted.get(Math.max(0, Math.min(sorted.size() - 1, i)));
    }

    /**
     * Feature 25: frame times on the same field, view and settings: idle (daylight, nothing), fog (the creature's fog
     * at 0.7, nothing else), chase (one creature hunting you from 30 blocks off, sent back each time it gets close),
     * the crucifix's scene (clouds and hands), the enraged chase after it, then idle again (to show drift). An 18 s
     * warm-up first, then 20 s each; the integrated server's ticks are read in the same windows. Every frame between
     * two RenderTickEvents counts. Logged as "PERF client" and "PERF server" rows.
     */
    private static void perfScene(Minecraft mc, MinecraftServer server) {
        int t = ticks - 100;
        if (t < 0) {
            return;
        }
        if (t == 0) {
            // The animation file: how long one full read takes (as the worker thread does it), 5 times.
            try {
                var files = com.foglurker.client.BigLurkerRig.class.getDeclaredField("ANIM_FILES");
                var bones = com.foglurker.client.BigLurkerRig.class.getDeclaredField("BONES");
                files.setAccessible(true);
                bones.setAccessible(true);
                java.util.List<Double> ms = new java.util.ArrayList<>();
                for (int i = 0; i < 5; i++) {
                    long t0 = System.nanoTime();
                    var lib = com.foglurker.client.GeoAnimations.load(
                            (java.util.List<net.minecraft.resources.ResourceLocation>) files.get(null), (String[]) bones.get(null));
                    ms.add((System.nanoTime() - t0) / 1e6);
                    if (lib == null) {
                        FogLurkerMod.LOGGER.warn("Showcase: the animation file did not load");
                    }
                }
                FogLurkerMod.LOGGER.info("PERF animation file read (ms), 5 runs, first is cold: {}", ms);
            } catch (ReflectiveOperationException e) {
                FogLurkerMod.LOGGER.warn("PERF animation file read: unavailable ({})", e.toString());
            }
            mc.options.hideGui = false;
            mc.options.fov().set(70);
            mc.options.renderDistance().set(12);
            mc.options.framerateLimit().set(260); // (unlimited)
            mc.options.enableVsync().set(false);
            server.execute(() -> {
                ServerPlayer p = sp(server);
                ServerLevel level = p.serverLevel();
                com.foglurker.world.FogLurkerSavedData.get(server).setNaturalSpawning(false);
                level.setDayTime(6000);
                level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DAYLIGHT).set(false, server);
                int x0 = p.getBlockX();
                int z0 = p.getBlockZ();
                int w = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x0, z0);
                for (int x = x0 - 16; x <= x0 + 16; x++) {
                    for (int z = z0 - 6; z <= z0 + 40; z++) {
                        for (int y = w - 2; y <= w + 24; y++) {
                            var st = y < w ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.AIR.defaultBlockState();
                            level.setBlock(new BlockPos(x, y, z), st, 2);
                        }
                    }
                }
                p.setGameMode(GameType.SURVIVAL);
                p.setInvulnerable(true);
                tx = x0;
                tz = z0;
                shipW = w;
            });
        }
        int w = shipW;
        if (t == 40) {
            server.execute(() -> {
                ServerPlayer p = sp(server);
                p.teleportTo(p.serverLevel(), tx + 0.5, w, tz + 0.5, 0F, 5F); // (facing south, down the field)
            });
        }
        // Five scenarios after an 18 s warm-up (chunks, JIT, the first collections), then idle again to show drift.
        String[] names = {"idle", "fog", "chase", "cinematic", "enraged chase", "idle again"};
        int[] from = new int[names.length];
        for (int i = 0; i < names.length; i++) {
            from[i] = 400 + i * 430;
        }
        // Keep the chase going: back to the far end whenever it gets within 6 blocks.
        if (t >= from[2] - 30 && t < from[5] - 20 && t % 5 == 0) {
            server.execute(() -> {
                ServerPlayer p = sp(server);
                p.setHealth(p.getMaxHealth());
                for (FogLurkerEntity l : com.foglurker.brain.LurkerDirector.active()) {
                    if (perfStart != null && l.distanceTo(p) < 6 && !l.brain().inIntervention()) {
                        l.teleportTo(perfStart.x, perfStart.y, perfStart.z);
                    }
                }
            });
        }
        if (t == from[0] - 1) {
            perfGcBaseline(); // (the first window's collections are its own, not the start-up's)
        }
        if (t == from[5] - 20) {
            com.foglurker.client.AftermathEffects.clear(); // (idle again: the failed aftermath's fog would linger)
            ClientEffects.setFogTarget(0F);
        }
        for (int i = 0; i < names.length; i++) {
            if (t == from[i]) {
                perfBegin(names[i]);
            }
            if (t > from[i] && t <= from[i] + 400 && (t - from[i]) % 100 == 0) {
                String n = names[i];
                server.execute(() -> perfServerWindow(server, n));
            }
            if (t == from[i] + 400) {
                perfEnd(mc, names[i]);
            }
            if (t == from[i] + 150) {
                shot(mc, "foglurker_perf_" + (i + 1) + "_" + names[i].replace(' ', '_') + ".png");
            }
        }
        if (t >= from[1] - 20 && t < from[1] + 400) {
            ClientEffects.setFogTarget(0.7F);
        }
        if (t == from[2] - 30) {
            ClientEffects.setFogTarget(0F);
            server.execute(() -> {
                ServerPlayer p = sp(server);
                FogLurkerEntity l = com.foglurker.brain.LurkerDirector.spawn(p, Disguise.CRAWLER, Boolean.TRUE);
                if (l != null) {
                    perfStart = new net.minecraft.world.phys.Vec3(tx + 0.5, w, tz + 30.5);
                    l.teleportTo(perfStart.x, perfStart.y, perfStart.z);
                    l.brain().huntNow();
                }
            });
        }
        if (t == from[3] - 10) {
            server.execute(() -> {
                ServerPlayer p = sp(server);
                for (FogLurkerEntity l : com.foglurker.brain.LurkerDirector.active()) {
                    l.teleportTo(tx + 0.5, w, tz + 10.5);
                    l.brain().interveneForTests(p, com.foglurker.brain.DivineIntervention.Outcome.ESCAPED);
                }
            });
        }
        if (t == from[4] - 20) {
            server.execute(() -> {
                for (FogLurkerEntity l : com.foglurker.brain.LurkerDirector.active()) {
                    l.brain().stepInterventionForTests(400); // (to the end of the scene, if it has not got there)
                    FogLurkerMod.LOGGER.info("Showcase: after the scene: enraged {}", l.brain().isEnraged());
                    l.teleportTo(perfStart.x, perfStart.y, perfStart.z);
                    l.brain().huntNow();
                }
            });
        }
        if (t == from[5] - 20) {
            server.execute(() -> {
                for (FogLurkerEntity l : new java.util.ArrayList<>(com.foglurker.brain.LurkerDirector.active())) {
                    l.discard();
                }
            });
        }
        if (t == from[5] + 420) {
            StringBuilder out = new StringBuilder("Frame and tick times (ms), " + mc.getWindow().getWidth() + "x"
                    + mc.getWindow().getHeight() + ", render distance 12, GUI on, renderer "
                    + com.mojang.blaze3d.platform.GlUtil.getRenderer() + ", " + Runtime.getRuntime().availableProcessors()
                    + " cores, Java " + System.getProperty("java.version") + ":");
            for (String n : names) {
                out.append(perfRow("client", n, PERF_FRAMES.getOrDefault(n, java.util.List.of()), PERF_NOTES.get(n)));
            }
            for (String n : names) {
                out.append(perfRow("server", n, PERF_SERVER.getOrDefault(n, java.util.List.of()), "(integrated server, same machine)"));
            }
            FogLurkerMod.LOGGER.info(out.toString());
        }
        if (t == from[5] + 440) {
            mc.stop();
        }
    }

    private static double fpsSum;
    private static int fpsN;

    /** Christmas batch 4: candles going out, the wrong reflection, both aftermaths; and frames per second, effects on and off. */
    private static void atmosScene(Minecraft mc, MinecraftServer server) {
        int t = ticks - 100;
        if (t < 0) {
            return;
        }
        if (t == 0) {
            mc.options.hideGui = true;
            mc.options.fov().set(70);
            server.execute(() -> {
                ServerPlayer p = sp(server);
                ServerLevel level = p.serverLevel();
                com.foglurker.world.FogLurkerSavedData.get(server).setNaturalSpawning(false);
                level.setDayTime(18000);
                int x0 = p.getBlockX();
                int z0 = p.getBlockZ();
                int w = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x0, z0);
                for (int x = x0 - 14; x <= x0 + 14; x++) {
                    for (int z = z0 - 8; z <= z0 + 30; z++) {
                        for (int y = w - 2; y <= w + 14; y++) {
                            boolean pool = z >= z0 + 9 && z <= z0 + 24 && Math.abs(x - x0) <= 9 && y == w - 1;
                            var st = pool ? Blocks.WATER.defaultBlockState() : y < w ? Blocks.GRASS_BLOCK.defaultBlockState()
                                    : Blocks.AIR.defaultBlockState();
                            level.setBlock(new BlockPos(x, y, z), st, 2);
                        }
                    }
                }
                var candle = Blocks.CANDLE.defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT, true);
                int[][] at = {{-2, 2}, {-1, 3}, {0, 3}, {1, 3}, {2, 2}, {-1, 4}, {1, 4}};
                for (int i = 0; i < at.length; i++) {
                    level.setBlock(new BlockPos(x0 + at[i][0], w, z0 + at[i][1]),
                            candle.setValue(net.minecraft.world.level.block.CandleBlock.CANDLES, 1 + i % 4), 3);
                }
                level.setBlock(new BlockPos(x0, w, z0 + 5), Blocks.CANDLE_CAKE.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT, true), 3);
                p.setGameMode(GameType.SPECTATOR);
                tx = x0;
                tz = z0;
                shipW = w;
            });
        }
        int w = shipW;
        if (t == 40) {
            eye(server, tx + 0.5, w + 1.9, tz - 1.5, tx + 0.5, w, tz + 3.5);
        }
        if (t == 60) {
            shot(mc, "foglurker_atmos_1_candles_lit.png");
            mc.execute(() -> com.foglurker.client.CandleOmens.force(240));
        }
        if (t == 95) {
            shot(mc, "foglurker_atmos_2_candles_out.png");
            FogLurkerMod.LOGGER.info("Showcase: candles out on this screen: {}; on the server still lit: {}",
                    com.foglurker.client.CandleOmens.outCount(),
                    server.overworld().getBlockState(new BlockPos(tx, w, tz + 3)).getValue(
                            net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT));
        }
        if (t == 100) {
            eye(server, tx + 0.5, w + 2.2, tz + 3.5, tx + 0.5, w - 0.5, tz + 14.5);
            mc.execute(() -> com.foglurker.client.WaterReflection.show(new long[]{new BlockPos(tx, w - 1, tz + 18).asLong(),
                    new BlockPos(tx, w - 1, tz + 14).asLong()}, 400));
        }
        if (t == 140) {
            shot(mc, "foglurker_atmos_3_reflection.png");
            FogLurkerMod.LOGGER.info("Showcase: reflection showing: {}", com.foglurker.client.WaterReflection.showing());
        }
        // Frames per second, everything on (candles out, the reflection, the golden aftermath)...
        if (t == 150) {
            eye(server, tx + 0.5, w + 2.2, tz - 2.5, tx + 0.5, w + 3, tz + 14.5);
            mc.execute(() -> com.foglurker.client.AftermathEffects.divine(600));
            fpsSum = 0;
            fpsN = 0;
        }
        if (t > 160 && t <= 260) {
            fpsSum += mc.getFps();
            fpsN++;
        }
        if (t == 210) {
            shot(mc, "foglurker_atmos_4_divine.png");
        }
        if (t == 261) {
            FogLurkerMod.LOGGER.info("Showcase: FPS with the effects on: {} (avg of {} samples)", fpsSum / Math.max(1, fpsN), fpsN);
            var c = com.foglurker.config.FogLurkerConfig.CLIENT;
            c.candles.set(false);
            c.reflections.set(false);
            c.aftermath.set(false);
            fpsSum = 0;
            fpsN = 0;
        }
        // ...and off, the same view.
        if (t > 270 && t <= 370) {
            fpsSum += mc.getFps();
            fpsN++;
        }
        if (t == 300) {
            shot(mc, "foglurker_atmos_5_effects_off.png");
        }
        if (t == 371) {
            FogLurkerMod.LOGGER.info("Showcase: FPS with the effects off: {} (avg of {} samples)", fpsSum / Math.max(1, fpsN), fpsN);
            var c = com.foglurker.config.FogLurkerConfig.CLIENT;
            c.candles.set(true);
            c.reflections.set(true);
            c.aftermath.set(true);
            mc.execute(() -> com.foglurker.client.AftermathEffects.failed(1200));
        }
        if (t == 440) {
            shot(mc, "foglurker_atmos_6_failed.png");
        }
        if (t == 460) {
            mc.stop();
        }
    }

    /** Dev-only title check. Wait out startup and resource reload before counting frames. */
    private static void menuScene(Minecraft mc) {
        if (menuTicks < 350 && (!(mc.screen instanceof net.minecraft.client.gui.screens.TitleScreen) || mc.getOverlay() != null)) {
            return; // (from 350 on it leaves the title screen on purpose: the new-world warning)
        }
        var c = com.foglurker.config.FogLurkerConfig.CLIENT;
        switch (++menuTicks) {
            case 1 -> {
                c.menuFog.set(true);
                c.seasonalMenu.set("on");
                mc.resizeDisplay();
            }
            case 80 -> shot(mc, "foglurker_menu_1_default.png");
            case 81 -> {
                mc.options.guiScale().set(2);
                mc.resizeDisplay();
            }
            case 110 -> shot(mc, "foglurker_menu_2_gui2.png");
            case 111 -> mc.getWindow().setWindowed(854, 480);
            case 145 -> shot(mc, "foglurker_menu_3_small_window.png");
            case 146 -> {
                mc.getWindow().setWindowed(1280, 720);
                mc.options.guiScale().set(0);
                mc.resizeDisplay();
            }
            case 170, 200 -> mc.screen.children().stream()
                    .filter(net.minecraft.client.gui.components.Button.class::isInstance)
                    .map(net.minecraft.client.gui.components.Button.class::cast)
                    .filter(b -> b.getX() == 4 && b.getY() == 4)
                    .findFirst().orElseThrow().onPress();
            case 195 -> shot(mc, "foglurker_menu_4_off.png");
            case 205 -> {
                c.seasonalMenu.set("off");
                mc.resizeDisplay();
            }
            case 230 -> shot(mc, "foglurker_menu_5_vanilla.png");
            case 231 -> {
                c.seasonalMenu.set("on");
                mc.getWindow().setWindowed(1680, 720);
                mc.resizeDisplay();
            }
            case 260 -> shot(mc, "foglurker_menu_6_wide.png");
            case 261 -> mc.reloadResourcePacks();
            case 300 -> shot(mc, "foglurker_menu_7_reloaded.png");
            case 301, 345 -> mc.getWindow().toggleFullScreen();
            case 340 -> shot(mc, "foglurker_menu_8_fullscreen.png");
            // The warning before a new world is made: it comes up in front of Create New World, can be passed after a
            // moment, and goes back to it.
            case 350 -> net.minecraft.client.gui.screens.worldselection.CreateWorldScreen.openFresh(mc, mc.screen);
            case 380 -> {
                System.out.println("SHOWCASE warning shown " + (mc.screen instanceof com.foglurker.client.WarningScreen)
                        + (mc.screen instanceof com.foglurker.client.WarningScreen w ? " can continue " + w.canContinue() : " screen " + mc.screen));
                shot(mc, "foglurker_menu_9_warning.png");
            }
            case 395 -> {
                // Its accessibility settings, opened from the warning (and back to it).
                if (mc.screen instanceof com.foglurker.client.WarningScreen) {
                    mc.setScreen(new com.foglurker.client.AccessibilityScreen(mc.screen, true));
                }
            }
            case 400 -> {
                System.out.println("SHOWCASE accessibility shown " + (mc.screen instanceof com.foglurker.client.AccessibilityScreen)
                        + " calm " + com.foglurker.client.WarningScreen.isOpen()
                        + " mod volume while open " + com.foglurker.client.Accessibility.volumeFor(com.foglurker.FogLurkerMod.id("scare.shriek")));
                shot(mc, "foglurker_menu_10_accessibility.png");
            }
            case 405 -> {
                if (mc.screen != null) {
                    mc.screen.onClose();
                }
                System.out.println("SHOWCASE back from accessibility: " + (mc.screen == null ? "null" : mc.screen.getClass().getSimpleName()));
            }
            case 420 -> {
                if (mc.screen instanceof com.foglurker.client.WarningScreen w) {
                    System.out.println("SHOWCASE warning can continue " + w.canContinue());
                    w.pressContinue();
                }
            }
            case 425 -> {
                System.out.println("SHOWCASE after continue: " + (mc.screen == null ? "null" : mc.screen.getClass().getSimpleName()));
                if (mc.screen instanceof net.minecraft.client.gui.screens.worldselection.CreateWorldScreen cw) {
                    cw.popScreen();
                }
            }
            case 440 -> mc.stop();
            default -> {}
        }
    }

    private static int menuTicks;

    private static long setupActiveBefore;

    /**
     * The world setup: the world waits for it (the mod asleep), its six pages, the Gemini key box showing only dots,
     * SKIP CONFIG's question with [CANCEL] (back) and [PROCEED] (the mod starts).
     */
    private static void setupScene(Minecraft mc, MinecraftServer server) {
        int t = ticks - 100;
        if (t < 0) {
            return;
        }
        com.foglurker.world.WorldSetup.Page[] pages = com.foglurker.world.WorldSetup.Page.values();
        if (t == 0) {
            server.execute(() -> com.foglurker.world.WorldSetup.pendingForTests(true));
        }
        if (t == 20) {
            setupActiveBefore = com.foglurker.brain.LurkerDirector.activeTicksForTests;
        }
        for (int i = 0; i < pages.length; i++) {
            if (t == 40 + i * 10 && mc.screen instanceof com.foglurker.client.WorldSetupScreen w) {
                w.showPage(pages[i]);
                if (pages[i] == com.foglurker.world.WorldSetup.Page.CHAT) {
                    for (var c : w.children()) {
                        if (c instanceof net.minecraft.client.gui.components.EditBox box) {
                            box.setValue("NOT-A-REAL-KEY-ONLY-FOR-THE-PICTURE-0000"); // (shown as dots; never saved)
                        }
                    }
                }
            }
            if (t == 45 + i * 10) {
                System.out.println("SHOWCASE setup page " + pages[i] + " shown " + (mc.screen instanceof com.foglurker.client.WorldSetupScreen)
                        + " paused " + mc.isPaused());
                shot(mc, "foglurker_setup_" + (i + 1) + "_" + pages[i].name().toLowerCase(java.util.Locale.ROOT) + ".png");
            }
        }
        switch (t) {
            case 110 -> {
                if (mc.screen instanceof com.foglurker.client.WorldSetupScreen w) {
                    for (var c : w.children()) {
                        if (c instanceof net.minecraft.client.gui.components.EditBox box) {
                            box.setValue("");
                        }
                    }
                    mc.setScreen(new com.foglurker.client.SkipSetupScreen(w));
                }
            }
            case 115 -> shot(mc, "foglurker_setup_7_skip_question.png");
            case 120 -> {
                if (mc.screen != null) {
                    mc.screen.onClose(); // [CANCEL] (and Esc): back to the setup
                }
                System.out.println("SHOWCASE after cancel: " + (mc.screen == null ? "null" : mc.screen.getClass().getSimpleName())
                        + "; mod asleep meanwhile " + (com.foglurker.brain.LurkerDirector.activeTicksForTests == setupActiveBefore));
            }
            case 125 -> {
                if (mc.screen instanceof com.foglurker.client.WorldSetupScreen w) {
                    mc.setScreen(new com.foglurker.client.SkipSetupScreen(w));
                }
            }
            case 130 -> {
                if (mc.screen instanceof com.foglurker.client.SkipSetupScreen q) {
                    q.pressProceed();
                }
            }
            case 135 -> setupActiveBefore = com.foglurker.brain.LurkerDirector.activeTicksForTests;
            case 175 -> {
                System.out.println("SHOWCASE after proceed: screen " + (mc.screen == null ? "null" : mc.screen.getClass().getSimpleName())
                        + ", waiting " + com.foglurker.world.WorldSetup.waitingForSetup()
                        + ", mod running " + (com.foglurker.brain.LurkerDirector.activeTicksForTests > setupActiveBefore));
                shot(mc, "foglurker_setup_8_after_proceed.png");
            }
            case 190 -> mc.stop();
            default -> {
            }
        }
    }

    /** A snowy field: winter fog coming in, footprints walking up out of nowhere, a frozen figure far off. */
    private static void winterScene(Minecraft mc, MinecraftServer server) {
        int t = ticks - 100;
        if (t < 0) {
            return;
        }
        if (t == 0) {
            mc.options.hideGui = true;
            mc.options.fov().set(70);
            server.execute(() -> {
                ServerPlayer p = sp(server);
                ServerLevel level = p.serverLevel();
                com.foglurker.world.FogLurkerSavedData.get(server).setNaturalSpawning(false);
                level.setDayTime(4000);
                int x0 = p.getBlockX();
                int z0 = p.getBlockZ();
                int w = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x0, z0);
                for (int x = x0 - 26; x <= x0 + 26; x++) {
                    for (int z = z0 - 12; z <= z0 + 44; z++) {
                        for (int y = w - 2; y <= w + 18; y++) {
                            var st = y < w ? Blocks.GRASS_BLOCK.defaultBlockState() : y == w ? Blocks.SNOW.defaultBlockState()
                                    : Blocks.AIR.defaultBlockState();
                            level.setBlock(new BlockPos(x, y, z), st, 2);
                        }
                    }
                }
                // (fillbiome takes at most 32768 blocks at a time: in slices)
                for (int bx = x0 - 48; bx < x0 + 48; bx += 16) {
                    for (int bz = z0 - 32; bz < z0 + 64; bz += 16) {
                        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(),
                                "fillbiome " + bx + " " + (w - 16) + " " + bz + " " + (bx + 15) + " " + (w + 47) + " " + (bz + 15)
                                        + " minecraft:snowy_plains");
                    }
                }
                level.setWeatherParameters(0, 12000, true, false); // (snow, in a snowy biome)
                p.setGameMode(GameType.SPECTATOR);
                tx = x0;
                tz = z0;
                shipW = w;
            });
        }
        int w = shipW;
        if (t == 40) {
            eye(server, tx + 3.5, w + 3.5, tz - 3, tx + 0.5, w, tz + 14);
        }
        if (t == 45) {
            shot(mc, "foglurker_winter_1_fog_starting.png");
        }
        if (t == 60) {
            server.execute(() -> {
                ServerPlayer p = sp(server);
                var trail = com.foglurker.world.FootprintTrails.compute(p.serverLevel(), new Vec3(tx + 0.5, w, tz + 30),
                        new Vec3(tx + 0.5, w, tz + 5), w);
                com.foglurker.util.Ver.send(p, com.foglurker.network.OmenPacket.footprints(1800,
                        com.foglurker.world.FootprintTrails.encode(trail)));
                FogLurkerMod.LOGGER.info("Showcase: footprints, {} prints", trail.size());
            });
        }
        if (t == 110) {
            shot(mc, "foglurker_winter_2_footprints_coming.png");
        }
        if (t == 240) {
            shot(mc, "foglurker_winter_3_footprints_all.png");
            FogLurkerMod.LOGGER.info("Showcase: client has {} footprint trails; winter fog {}", com.foglurker.client.Footprints.trails(),
                    mc.player == null ? -1 : mc.level.getBiome(mc.player.blockPosition()).unwrapKey().map(Object::toString).orElse("?"));
        }
        if (t == 250) {
            server.execute(() -> com.foglurker.util.Ver.send(sp(server),
                    com.foglurker.network.OmenPacket.frozen(600, new BlockPos(tx - 9, w, tz + 30).asLong())));
        }
        if (t == 275) {
            shot(mc, "foglurker_winter_4_frozen_figure.png");
            FogLurkerMod.LOGGER.info("Showcase: frozen figure showing: {}", com.foglurker.client.Apparitions.frozenShowing());
        }
        if (t == 290) {
            eye(server, tx - 9.5, w + 2, tz + 20, tx - 9.5, w + 2, tz + 30); // (walk up to it: it is gone)
        }
        if (t == 300) {
            shot(mc, "foglurker_winter_5_frozen_gone_when_near.png");
        }
        if (t == 310) {
            mc.stop();
        }
    }

    /**
     * Dev check for the psychological horror update: a grass field at night, a shadow figure standing in it and a
     * doorway with no house far off (hallucinations, this game only); then by day a disguised cow giving itself away
     * with its true shadow (foglurker_mind_*.png).
     */
    private static FogLurkerEntity mindCow;

    private static void mindScene(Minecraft mc, MinecraftServer server) {
        int t = ticks - 100;
        if (t < 0) {
            return;
        }
        int w = shipW;
        if (t == 0) {
            mc.options.hideGui = true;
            mc.options.fov().set(70);
            server.execute(() -> {
                ServerPlayer p = sp(server);
                ServerLevel level = p.serverLevel();
                com.foglurker.world.FogLurkerSavedData.get(server).setNaturalSpawning(false);
                level.setDayTime(18000);
                int x0 = p.getBlockX();
                int z0 = p.getBlockZ();
                int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x0, z0);
                for (int x = x0 - 26; x <= x0 + 26; x++) {
                    for (int z = z0 - 12; z <= z0 + 60; z++) {
                        for (int y = top - 2; y <= top + 18; y++) {
                            level.setBlock(new BlockPos(x, y, z), y < top ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
                        }
                    }
                }
                level.setWeatherParameters(12000, 0, false, false);
                p.setGameMode(GameType.SPECTATOR);
                tx = x0;
                tz = z0;
                shipW = top;
            });
        }
        if (t == 40) {
            eye(server, tx + 0.5, w + 1.6, tz - 3, tx + 0.5, w + 1, tz + 20);
        }
        if (t == 45) {
            server.execute(() -> {
                ServerPlayer p = sp(server);
                com.foglurker.util.Ver.send(p, com.foglurker.network.OmenPacket.vision(com.foglurker.network.OmenPacket.SHADOW, 600,
                        new BlockPos(tx + 3, w, tz + 14).asLong()));
                com.foglurker.util.Ver.send(p, com.foglurker.network.OmenPacket.vision(com.foglurker.network.OmenPacket.STRUCTURE, 1200,
                        new BlockPos(tx - 5, w, tz + 30).asLong(), 0, net.minecraft.core.Direction.NORTH.get2DDataValue()));
            });
        }
        if (t == 70) {
            FogLurkerMod.LOGGER.info("Showcase: mind: {} hallucinations showing", com.foglurker.client.Hallucinations.showing());
            shot(mc, "foglurker_mind_1_shadow_and_doorway.png");
        }
        if (t == 80) {
            server.execute(() -> {
                ServerPlayer p = sp(server);
                p.serverLevel().setDayTime(6000);
                p.setGameMode(GameType.SURVIVAL);
                p.getAbilities().invulnerable = true;
                FogLurkerEntity l = com.foglurker.brain.LurkerDirector.spawn(p, com.foglurker.entity.Disguise.COW, Boolean.FALSE);
                if (l != null) {
                    l.teleportTo(tx + 1.5, w, tz + 6.5);
                    l.setYRot(90F);
                    l.setYBodyRot(90F);
                    boolean ok = l.brain().tellForTests("TRUE_SHADOW", p);
                    l.setNoAi(true); // (held still, the tell showing, for the picture)
                    mindCow = l;
                    FogLurkerMod.LOGGER.info("Showcase: mind: true shadow tell {} at {}", ok, l.position());
                }
            });
        }
        if (t == 90) {
            FogLurkerEntity cow = mindCow;
            if (cow != null) {
                FogLurkerMod.LOGGER.info("Showcase: mind: the cow is at {}, tell {}", cow.position(), cow.getTell());
                eye(server, cow.getX() - 3, cow.getY() + 4.5, cow.getZ() - 4, cow.getX(), cow.getY(), cow.getZ());
            }
        }
        if (t == 105) {
            shot(mc, "foglurker_mind_2_true_shadow.png");
        }
        if (t == 115) {
            mc.stop();
        }
    }

    /** Close up on the footprints: a snowy field in daylight, the trail walking up to the camera. */
    private static void footprintsScene(Minecraft mc, MinecraftServer server, boolean snowing) {
        int t = ticks - 100;
        if (t < 0) {
            return;
        }
        if (t == 0) {
            mc.options.hideGui = true;
            mc.options.fov().set(70);
            server.execute(() -> {
                ServerPlayer p = sp(server);
                ServerLevel level = p.serverLevel();
                com.foglurker.world.FogLurkerSavedData.get(server).setNaturalSpawning(false);
                level.setDayTime(5000);
                int x0 = p.getBlockX();
                int z0 = p.getBlockZ();
                int w = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x0, z0);
                for (int x = x0 - 20; x <= x0 + 20; x++) {
                    for (int z = z0 - 10; z <= z0 + 40; z++) {
                        for (int y = w - 2; y <= w + 14; y++) {
                            var st = y < w ? Blocks.GRASS_BLOCK.defaultBlockState() : y == w ? Blocks.SNOW.defaultBlockState()
                                    : Blocks.AIR.defaultBlockState();
                            level.setBlock(new BlockPos(x, y, z), st, 2);
                        }
                    }
                }
                for (int bx = x0 - 32; bx < x0 + 32; bx += 16) {
                    for (int bz = z0 - 16; bz < z0 + 48; bz += 16) {
                        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(),
                                "fillbiome " + bx + " " + (w - 16) + " " + bz + " " + (bx + 15) + " " + (w + 47) + " " + (bz + 15)
                                        + " minecraft:snowy_plains");
                    }
                }
                if (snowing) {
                    level.setWeatherParameters(0, 12000, true, false);
                } else {
                    level.setWeatherParameters(12000, 0, false, false);
                }
                p.setGameMode(GameType.SPECTATOR);
                tx = x0;
                tz = z0;
                shipW = w;
            });
        }
        int w = shipW;
        if (t == 40) { // low, just beside where the trail ends, looking back along it
            eye(server, tx + 2.0, w + 2.4, tz + 1.0, tx + 0.5, w, tz + 11);
        }
        if (t == 60) {
            server.execute(() -> {
                ServerPlayer p = sp(server);
                var trail = com.foglurker.world.FootprintTrails.compute(p.serverLevel(), new Vec3(tx + 0.5, w, tz + 30),
                        new Vec3(tx + 0.5, w, tz + 3), w);
                com.foglurker.util.Ver.send(p, com.foglurker.network.OmenPacket.footprints(1800,
                        com.foglurker.world.FootprintTrails.encode(trail)));
                FogLurkerMod.LOGGER.info("Showcase: footprints, {} prints", trail.size());
            });
        }
        String k = snowing ? "snowing_" : "";
        if (t == 120) {
            shot(mc, "foglurker_footprints_" + k + "1_appearing.png");
        }
        if (t == 170) {
            shot(mc, "foglurker_footprints_" + k + "2_coming_closer.png");
        }
        if (t == 220) {
            shot(mc, "foglurker_footprints_" + k + "3_whole_trail.png");
        }
        if (t == 225) { // straight down over a few of them
            eye(server, tx + 0.5, w + 2.6, tz + 6.5, tx + 0.5, w, tz + 9.0);
        }
        if (t == 245) {
            shot(mc, "foglurker_footprints_" + k + "4_close_up.png");
        }
        if (t == 255) {
            mc.stop();
        }
    }

    /** The sky opens over a field... and nothing comes. */
    private static void falseSalvationScene(Minecraft mc, MinecraftServer server) {
        int t = ticks - 100;
        if (t < 0) {
            return;
        }
        if (t == 0) {
            mc.options.hideGui = true;
            mc.options.fov().set(80);
            server.execute(() -> {
                ServerPlayer p = sp(server);
                ServerLevel level = p.serverLevel();
                com.foglurker.world.FogLurkerSavedData.get(server).setNaturalSpawning(false);
                level.setDayTime(6000);
                int x0 = p.getBlockX();
                int z0 = p.getBlockZ();
                int w = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x0, z0);
                for (int x = x0 - 16; x <= x0 + 16; x++) {
                    for (int z = z0 - 24; z <= z0 + 16; z++) {
                        for (int y = w - 2; y <= w + 24; y++) {
                            level.setBlock(new BlockPos(x, y, z), y < w ? Blocks.GRASS_BLOCK.defaultBlockState()
                                    : Blocks.AIR.defaultBlockState(), 2);
                        }
                    }
                }
                p.setGameMode(GameType.SPECTATOR);
                tx = x0;
                tz = z0;
                shipW = w;
            });
        }
        int w = shipW;
        if (t == 40) {
            server.execute(() -> {
                ServerPlayer p = sp(server);
                p.teleportTo(tx + 0.5, w, tz + 0.5);
                com.foglurker.brain.WinterOmens.clearWaitForTests(p);
                boolean ok = com.foglurker.brain.FalseSalvation.startForTests(p, true);
                FogLurkerMod.LOGGER.info("Showcase: false salvation started: {}", ok);
            });
        }
        if (t == 42) {
            eye(server, tx + 0.5, w + 2, tz - 20, tx + 0.5, w + 26, tz + 0.5);
        }
        for (int[] at : new int[][]{{70, 1}, {120, 2}, {170, 3}, {210, 4}, {250, 5}}) {
            if (t == at[0]) {
                shot(mc, "foglurker_false_salvation_" + at[1] + ".png");
            }
        }
        if (t == 260) {
            mc.stop();
        }
    }

    private static void shipScene(Minecraft mc, MinecraftServer server) {
        int t = ticks - 100;
        if (t < 0) {
            return;
        }
        if (t == 0) {
            mc.options.hideGui = true;
            mc.options.fov().set(70);
            server.execute(() -> {
                ServerPlayer p = sp(server);
                ServerLevel level = p.serverLevel();
                com.foglurker.world.FogLurkerSavedData.get(server).setNaturalSpawning(false);
                p.setGameMode(GameType.SPECTATOR);
                level.setDayTime(5000);
                int x0 = p.getBlockX();
                int z0 = p.getBlockZ();
                int w = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x0, z0) + 2;
                var sand = Blocks.SAND.defaultBlockState();
                var water = Blocks.WATER.defaultBlockState();
                var air = Blocks.AIR.defaultBlockState();
                var stone = Blocks.STONE.defaultBlockState();
                for (int x = x0 - 8; x <= x0 + 104; x++) {
                    int top = x <= x0 + 52 ? w - 9 : w - 3 + Math.min(4, (x - (x0 + 53)) / 3);
                    for (int z = z0 - 30; z <= z0 + 30; z++) {
                        for (int y = w - 14; y <= w + 30; y++) {
                            var st = y < top - 2 ? stone : y <= top ? sand : y <= w ? water : air;
                            level.setBlock(new BlockPos(x, y, z), st, 2);
                        }
                    }
                }
                var mgr = level.getStructureManager();
                var settings = new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings();
                BlockPos moored = new BlockPos(x0 + 8, w - 6, z0 - 5); // (its y 6 is the water's top: just under the bow signs)
                mgr.getOrCreate(FogLurkerMod.id("ship/ship_moored")).placeInWorld(level, moored, moored, settings, level.random, 2);
                BlockPos wreck = new BlockPos(x0 + 58, w - 3, z0 - 5);
                mgr.getOrCreate(FogLurkerMod.id("ship/ship_wreck")).placeInWorld(level, wreck, wreck, settings, level.random, 2);
                tx = x0;
                tz = z0;
                shipW = w;
            });
        }
        int w = shipW;
        if (t == 160) { // (the client needs a while to get the rebuilt chunks)
            eye(server, tx + 22, w + 6, tz - 25, tx + 23, w + 4, tz);
        }
        if (t == 240) {
            shot(mc, "foglurker_ship_1_moored.png");
            eye(server, tx + 49, w + 4, tz + 9, tx + 37, w + 2, tz);
        }
        if (t == 280) {
            shot(mc, "foglurker_ship_2_moored_bow.png");
            eye(server, tx + 73, w + 7, tz - 27, tx + 73, w + 3, tz);
        }
        if (t == 320) {
            shot(mc, "foglurker_ship_3_wreck_side.png");
            eye(server, tx + 100, w + 11, tz + 19, tx + 72, w + 3, tz);
        }
        if (t == 360) {
            shot(mc, "foglurker_ship_4_wreck_front.png");
            eye(server, tx + 62, w + 26, tz - 12, tx + 73, w + 3, tz);
        }
        if (t == 400) {
            shot(mc, "foglurker_ship_5_wreck_above.png");
            eye(server, tx + 52, w + 8, tz + 14, tx + 70, w + 4, tz);
        }
        if (t == 440) {
            shot(mc, "foglurker_ship_6_wreck_stern.png");
        }
        if (t == 450) {
            mc.stop();
        }
    }

    private static void caveScene(Minecraft mc, MinecraftServer server) {
        int t = ticks - 100;
        if (t < 0) {
            return;
        }
        if (t == 0) {
            mc.options.hideGui = true;
            mc.options.fov().set(70);
            mc.options.gamma().set(0.0); // ("Moody": what most people play with)
            server.execute(() -> {
                ServerPlayer p = sp(server);
                ServerLevel level = p.serverLevel();
                com.foglurker.world.FogLurkerSavedData.get(server).setNaturalSpawning(false);
                p.setGameMode(GameType.CREATIVE);
                p.getAbilities().flying = true;
                p.onUpdateAbilities();
                int x0 = p.getBlockX();
                int z0 = p.getBlockZ();
                int cy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x0, z0) - 34;
                var shell = Blocks.DEEPSLATE.defaultBlockState();
                var rock = Blocks.STONE.defaultBlockState();
                var tuff = Blocks.TUFF.defaultBlockState();
                var gravel = Blocks.GRAVEL.defaultBlockState();
                var air = Blocks.AIR.defaultBlockState();
                // A sealed block of rock, then the tunnel carved out of it: about 7 wide, its roof rising and falling.
                for (int x = x0 - 7; x <= x0 + 7; x++) {
                    for (int z = z0 - 6; z <= z0 + 40; z++) {
                        for (int y = cy - 1; y <= cy + 11; y++) {
                            int ax2 = Math.abs(x - x0);
                            int dz = z - z0; // (relative, so the tunnel is the same shape wherever the world spawns you)
                            double wob = 1.2 * Math.sin(dz * 0.45) + 0.8 * Math.cos(dz * 0.23 + 1.0);
                            int half = 3 + (int) Math.round(0.8 * Math.sin(dz * 0.31 + 0.5));
                            int roof = cy + 6 + (int) Math.round(wob) - (ax2 >= half ? 1 : 0);
                            if (dz >= 12 && dz <= 21 && ax2 <= 1) {
                                roof = Math.max(roof, cy + 6); // keep the line of sight to the far end open
                            }
                            boolean inside = ax2 <= half && y >= cy + 1 && y <= roof && z >= z0 - 4 && z <= z0 + 38;
                            int n = Math.floorMod(x * 31 + y * 17 + z * 13, 11);
                            level.setBlockAndUpdate(new BlockPos(x, y, z), inside ? air
                                    : y == cy ? (n < 4 ? gravel : rock) : n < 2 ? tuff : n < 7 ? rock : shell);
                        }
                    }
                }
                // Where it clings: a flat stretch of roof, 6 above the floor.
                for (int x = x0 - 3; x <= x0 + 3; x++) {
                    for (int z = z0 + 22; z <= z0 + 28; z++) {
                        level.setBlockAndUpdate(new BlockPos(x, cy + 7, z), rock);
                        for (int y = cy + 1; y <= cy + 6; y++) {
                            level.setBlockAndUpdate(new BlockPos(x, y, z), air);
                        }
                    }
                }
                // The only light: two torches where you stand, and one guttering far behind you.
                level.setBlockAndUpdate(new BlockPos(x0 - 2, cy + 1, z0 + 6), Blocks.TORCH.defaultBlockState());
                level.setBlockAndUpdate(new BlockPos(x0 + 2, cy + 1, z0 + 4), Blocks.TORCH.defaultBlockState());
                level.setBlockAndUpdate(new BlockPos(x0 - 2, cy + 1, z0 + 13), Blocks.REDSTONE_TORCH.defaultBlockState());
                level.setBlockAndUpdate(new BlockPos(x0 + 1, cy + 5, z0 + 14), Blocks.COBWEB.defaultBlockState());
                level.setBlockAndUpdate(new BlockPos(x0 - 2, cy + 4, z0 + 19), Blocks.COBWEB.defaultBlockState());
                // More webs in the upper corners and around where it clings, so from far away its thin limbs
                // read as one more web (only into open air; the middle stays clear so it is still there to find).
                int[][] webs = {
                        {-2, 5, 10}, {2, 5, 12}, {-3, 4, 16}, {2, 6, 17}, {-2, 6, 21}, {3, 5, 21},
                        {-2, 6, 23}, {2, 6, 24}, {-3, 6, 25}, {3, 6, 26}, {-2, 5, 27}, {2, 5, 28},
                        {-1, 6, 29}, {1, 6, 30}, {-3, 1, 22}, {3, 1, 27}, {-3, 2, 24}};
                for (int[] w : webs) {
                    BlockPos wp = new BlockPos(x0 + w[0], cy + w[1], z0 + w[2]);
                    if (level.getBlockState(wp).isAir()) {
                        level.setBlockAndUpdate(wp, Blocks.COBWEB.defaultBlockState());
                    }
                }
                // A faint glow where it clings (an invisible light, as if from somewhere further on), just enough to
                // make out its pale body against the dark.
                var faint = Blocks.LIGHT.defaultBlockState().setValue(net.minecraft.world.level.block.LightBlock.LEVEL, 9);
                level.setBlockAndUpdate(new BlockPos(x0, cy + 2, z0 + 27), faint);
                level.setBlockAndUpdate(new BlockPos(x0 + 2, cy + 1, z0 + 30), faint);
                tx = x0;
                tz = z0;
                ax = x0 + 0.5;
                ay = cy + 1;
                az = z0 + 25.5;
                animMob = nmSpawn(level, ax, cy + 7 - 1.3, az, 180F); // facing back down the tunnel, at you
                animMob.setForm(FogLurkerEntity.FORM_BIG);
                animMob.setAggressive(false);
                animMob.setNoGravity(true);
            });
        }
        if (t == 20) {
            eye(server, tx + 0.8, ay + 1.62, tz + 5.5, ax, ay + 4.3, az);
        }
        if (t >= 25 && t % 5 == 0) {
            setClientCling(mc, FogLurkerEntity.CLING_CEILING);
        }
        if (t == 90) {
            shot(mc, "foglurker_cave_1_far.png");
        }
        if (t == 95) {
            eye(server, tx - 0.6, ay + 1.62, tz + 12.5, ax, ay + 4.6, az);
        }
        if (t == 130) {
            shot(mc, "foglurker_cave_2_middle.png");
        }
        if (t == 135) {
            eye(server, tx + 2.5, ay + 1.62, tz + 17, ax, ay + 4.8, az);
        }
        if (t == 165) {
            shot(mc, "foglurker_cave_3_near.png");
        }
        if (t == 175) {
            mc.stop();
        }
    }

    /** Dev check (foglurker_small_*.png): the small crawler's light animations: scream, flinch, leap, swim, dying. */
    private static void smallCrawlerScene(Minecraft mc, MinecraftServer server) {
        int t = ticks - 100;
        if (t < 0) {
            return;
        }
        if (t == 0) {
            mc.options.hideGui = true;
            mc.options.fov().set(70);
            server.execute(() -> {
                ServerPlayer p = sp(server);
                ServerLevel level = p.serverLevel();
                level.setDayTime(6000);
                level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DAYLIGHT).set(false, server);
                com.foglurker.world.FogLurkerSavedData.get(server).setNaturalSpawning(false);
                p.setGameMode(GameType.CREATIVE);
                p.getAbilities().flying = true;
                p.onUpdateAbilities();
                int x0 = p.getBlockX();
                int z0 = p.getBlockZ();
                int gy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x0, z0);
                for (int x = x0 - 12; x <= x0 + 24; x++) {
                    for (int z = z0 - 12; z <= z0 + 16; z++) {
                        level.setBlockAndUpdate(new BlockPos(x, gy - 1, z), Blocks.GRASS_BLOCK.defaultBlockState());
                        for (int dy = 0; dy < 12; dy++) {
                            level.setBlockAndUpdate(new BlockPos(x, gy + dy, z), Blocks.AIR.defaultBlockState());
                        }
                    }
                }
                for (int x = x0 + 12; x <= x0 + 22; x++) { // a pool
                    for (int z = z0 - 3; z <= z0 + 5; z++) {
                        level.setBlockAndUpdate(new BlockPos(x, gy - 4, z), Blocks.STONE.defaultBlockState());
                        for (int y = gy - 3; y <= gy - 1; y++) {
                            level.setBlockAndUpdate(new BlockPos(x, y, z), Blocks.WATER.defaultBlockState());
                        }
                    }
                }
                for (int x = x0 - 1; x <= x0 + 1; x++) { // a ledge to leap onto
                    for (int y = 0; y < 3; y++) {
                        level.setBlockAndUpdate(new BlockPos(x, gy + y, z0 + 7), Blocks.STONE.defaultBlockState());
                    }
                }
                tx = x0;
                tz = z0;
                ax = x0 + 0.5;
                ay = gy;
                az = z0 + 0.5;
                animMob = nmSpawn(level, ax, ay, az, 0F);
                animMob.setForm(FogLurkerEntity.FORM_OLD);
                animMob.setAggressive(false);
            });
        }
        if (t == 20) { // (after the server has built the scene: ax and ay are set there)
            eye(server, ax + 3.5, ay + 1.4, az + 3.5, ax, ay + 0.5, az);
        }
        if (t == 60) {
            shot(mc, "foglurker_small_1_idle.png");
        }
        if (t == 70) {
            server.execute(() -> animMob.scream(1F, 1F));
        }
        if (t == 79) {
            shot(mc, "foglurker_small_2_scream.png");
        }
        if (t == 100) {
            server.execute(() -> animMob.hurt(animMob.damageSources().generic(), 1F));
        }
        if (t == 102) {
            shot(mc, "foglurker_small_3_flinch.png");
        }
        // the leap onto the ledge, from the side
        if (t == 115) {
            eye(server, ax + 7, ay + 2, az + 3.5, ax, ay + 1.5, az + 3.5);
        }
        if (t == 120) {
            server.execute(() -> animMob.leapAt(new net.minecraft.world.phys.Vec3(ax, ay + 3, tz + 7.5)));
        }
        if (t == 120 + FogLurkerEntity.LEAP_BACK_TICKS + FogLurkerEntity.LEAP_WIGGLE_TICKS + 4) {
            shot(mc, "foglurker_small_4_leap_coil.png");
        }
        if (t == 120 + FogLurkerEntity.LEAP_BACK_TICKS + FogLurkerEntity.LEAP_WIGGLE_TICKS + FogLurkerEntity.LEAP_WINDUP + 5) {
            shot(mc, "foglurker_small_5_leap_air.png");
        }
        // swimming
        if (t == 215) {
            server.execute(() -> animMob.setNoGravity(true));
            eye(server, tx + 17, ay + 2.5, tz - 4, tx + 17, ay - 1, tz + 1);
        }
        if (t >= 215 && t <= 260) {
            put(server, tx + 13 + (t - 215) * 0.15, ay - 1.0, tz + 1.5, -90F);
        }
        if (t == 250) {
            shot(mc, "foglurker_small_6_swim.png");
        }
        // dying
        if (t == 265) {
            server.execute(() -> animMob.setNoGravity(false));
            put(server, ax, ay, az, 0F);
            eye(server, ax + 3.5, ay + 1.4, az + 3.5, ax, ay + 0.5, az);
        }
        if (t == 275) {
            server.execute(() -> animMob.hurt(animMob.damageSources().generic(), 1000F));
        }
        if (t >= 276 && t <= 292 && t % 4 == 0) {
            server.execute(() -> FogLurkerMod.LOGGER.info("Showcase: small dying t={} alive={} removed={} deathTime={} pos={}",
                    ticks - 100, animMob.isAlive(), animMob.isRemoved(), animMob.deathTime, animMob.position()));
        }
        if (t == 288) {
            shot(mc, "foglurker_small_7_dying.png");
        }
        if (t == 310) {
            mc.stop();
        }
    }

    /** Dev check (foglurker_anims5_*.png): feeding on a kill, the standing stare, swimming, and climbing down head first. */
    private static void anims5Scene(Minecraft mc, MinecraftServer server) {
        int t = ticks - 100; // let the world finish loading first
        if (t < 0) {
            return;
        }
        if (t == 0) {
            mc.options.hideGui = true;
            mc.options.fov().set(70);
            server.execute(() -> {
                ServerPlayer p = sp(server);
                ServerLevel level = p.serverLevel();
                level.setDayTime(6000);
                level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DAYLIGHT).set(false, server);
                com.foglurker.world.FogLurkerSavedData.get(server).setNaturalSpawning(false);
                p.setGameMode(GameType.CREATIVE);
                p.getAbilities().flying = true;
                p.onUpdateAbilities();
                int x0 = p.getBlockX();
                int z0 = p.getBlockZ();
                int gy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x0, z0);
                for (int x = x0 - 16; x <= x0 + 36; x++) {
                    for (int z = z0 - 16; z <= z0 + 26; z++) {
                        level.setBlockAndUpdate(new BlockPos(x, gy - 1, z), Blocks.GRASS_BLOCK.defaultBlockState());
                        for (int dy = 0; dy < 16; dy++) {
                            level.setBlockAndUpdate(new BlockPos(x, gy + dy, z), Blocks.AIR.defaultBlockState());
                        }
                    }
                }
                for (int x = x0 + 18; x <= x0 + 34; x++) { // a pool to swim in
                    for (int z = z0 - 4; z <= z0 + 8; z++) {
                        level.setBlockAndUpdate(new BlockPos(x, gy - 5, z), Blocks.STONE.defaultBlockState());
                        for (int y = gy - 4; y <= gy - 1; y++) {
                            level.setBlockAndUpdate(new BlockPos(x, y, z), Blocks.WATER.defaultBlockState());
                        }
                    }
                }
                for (int x = x0 - 3; x <= x0 + 3; x++) { // a wall to climb down
                    for (int y = 0; y < 14; y++) {
                        level.setBlockAndUpdate(new BlockPos(x, gy + y, z0 + 16), Blocks.STONE.defaultBlockState());
                    }
                }
                tx = x0;
                tz = z0;
                ax = x0 + 0.5;
                ay = gy;
                az = z0 + 0.5;
                animMob = nmSpawn(level, ax, ay, az, 0F);
                animMob.setForm(FogLurkerEntity.FORM_BIG);
                animMob.setAggressive(false);
                animMob.setAct(FogLurkerEntity.ACT_FEED);
                animMob.setXRot(35F);
            });
        }
        if (t == 5) {
            eye(server, ax + 6, ay + 2.2, az + 5, ax, ay + 0.6, az + 1.5);
        }
        if (t == 50) {
            shot(mc, "foglurker_anims5_1_feed.png");
        }
        if (t == 64) {
            shot(mc, "foglurker_anims5_2_feed_tear.png");
        }
        // standing tall, staring down at you
        if (t == 70) {
            server.execute(() -> {
                animMob.setAct(FogLurkerEntity.ACT_STARE);
                animMob.setStanding(true);
                animMob.setXRot(25F);
            });
            eye(server, ax + 1.5, ay + 1.6, az + 9, ax, ay + 3.5, az);
        }
        if (t == 125) {
            shot(mc, "foglurker_anims5_3_stand_stare.png");
        }
        if (t == 140) {
            shot(mc, "foglurker_anims5_4_stand_stare_2.png");
        }
        // swimming across the pool
        if (t == 145) {
            server.execute(() -> {
                animMob.setStanding(false);
                animMob.setAct(FogLurkerEntity.ACT_NONE);
                animMob.setXRot(0F);
                animMob.setNoGravity(true);
            });
            eye(server, tx + 24, ay + 3, tz - 6, tx + 24, ay - 1, tz + 2);
        }
        if (t >= 145 && t <= 200) {
            put(server, tx + 19 + (t - 145) * 0.18, ay - 1.3, tz + 2.5, -90F);
        }
        if (t == 185) {
            shot(mc, "foglurker_anims5_5_swim.png");
        }
        if (t == 195) {
            shot(mc, "foglurker_anims5_6_swim_2.png");
        }
        // coming down a wall head first
        if (t == 205) {
            put(server, ax, ay + 11, tz + 16 - 0.46, 0F);
            eye(server, ax + 12, ay + 6, tz + 11, ax, ay + 6, tz + 15);
        }
        if (t >= 210 && t <= 270) {
            int k = t;
            server.execute(() -> animMob.setPos(ax, ay + 11 - (k - 210) * 0.08, tz + 16 - 0.46));
            if (t % 5 == 0) {
                setClientCling(mc, FogLurkerEntity.CLING_WALL);
            }
        }
        if (t == 245) {
            shot(mc, "foglurker_anims5_7_climb_down.png");
        }
        if (t == 258) {
            shot(mc, "foglurker_anims5_8_climb_down_2.png");
        }
        if (t == 275) {
            mc.stop();
        }
    }

    /**
     * Dev check (foglurker_stare_*.png): crouched in the open staring into your eyes, its head turning right round, and
     * the cat-like leap: creeping back, the shimmy, the spring, the flight and the landing on a ledge.
     */
    private static void stareScene(Minecraft mc, MinecraftServer server) {
        int t = ticks - 100; // let the world finish loading first
        if (t < 0) {
            return;
        }
        if (t == 0) {
            mc.options.hideGui = true;
            mc.options.fov().set(70);
            server.execute(() -> {
                ServerPlayer p = sp(server);
                ServerLevel level = p.serverLevel();
                level.setDayTime(6000);
                level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DAYLIGHT).set(false, server);
                com.foglurker.world.FogLurkerSavedData.get(server).setNaturalSpawning(false);
                p.setGameMode(GameType.CREATIVE);
                p.getAbilities().flying = true;
                p.onUpdateAbilities();
                int x0 = p.getBlockX();
                int z0 = p.getBlockZ();
                int gy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x0, z0);
                for (int x = x0 - 16; x <= x0 + 30; x++) {
                    for (int z = z0 - 16; z <= z0 + 24; z++) {
                        level.setBlockAndUpdate(new BlockPos(x, gy - 1, z), Blocks.GRASS_BLOCK.defaultBlockState());
                        for (int dy = 0; dy < 16; dy++) {
                            level.setBlockAndUpdate(new BlockPos(x, gy + dy, z), Blocks.AIR.defaultBlockState());
                        }
                    }
                }
                for (int x = x0 + 12; x <= x0 + 14; x++) { // a ledge five blocks up, for the leap
                    for (int z = z0 + 5; z <= z0 + 7; z++) {
                        for (int y = 0; y < 5; y++) {
                            level.setBlockAndUpdate(new BlockPos(x, gy + y, z), Blocks.STONE.defaultBlockState());
                        }
                    }
                }
                tx = x0;
                tz = z0;
                ax = x0 + 0.5;
                ay = gy;
                az = z0 + 0.5;
                animMob = nmSpawn(level, ax, ay, az, 0F);
                animMob.setForm(FogLurkerEntity.FORM_BIG);
                animMob.setAggressive(false);
                animMob.setAct(FogLurkerEntity.ACT_STARE);
                animMob.setXRot(-15F);
            });
        }
        if (t == 5) {
            eye(server, ax + 1.0, ay + 1.6, az + 6, ax, ay + 1.0, az);
        }
        if (t == 70) {
            shot(mc, "foglurker_stare_1_staring.png");
        }
        if (t == 80) {
            server.execute(() -> animMob.spinHead());
        }
        if (t == 90) {
            shot(mc, "foglurker_stare_2_spin_quarter.png");
        }
        if (t == 100) {
            shot(mc, "foglurker_stare_3_spin_half.png");
        }
        if (t == 110) {
            shot(mc, "foglurker_stare_4_spin_three_quarters.png");
        }
        if (t == 135) {
            shot(mc, "foglurker_stare_5_staring_after.png");
        }
        // the cat-like leap onto the ledge, seen from the side
        if (t == 140) {
            server.execute(() -> {
                animMob.setAct(FogLurkerEntity.ACT_NONE);
                animMob.setXRot(0F);
            });
            put(server, tx + 13.5, ay, tz + 1.5, 0F);
            eye(server, tx + 22, ay + 3, tz + 3, tx + 13.5, ay + 2, tz + 3);
        }
        if (t == 150) {
            server.execute(() -> {
                boolean ok = animMob.leapAt(new net.minecraft.world.phys.Vec3(tx + 13.5, ay + 5, tz + 6.5));
                FogLurkerMod.LOGGER.info("Showcase: stare scene leap {} {}", ok, animMob.lastLeapRefusal);
            });
        }
        if (t == 150 + FogLurkerEntity.LEAP_BACK_TICKS / 2) {
            shot(mc, "foglurker_stare_6_leap_back_up.png");
        }
        if (t == 150 + FogLurkerEntity.LEAP_BACK_TICKS + FogLurkerEntity.LEAP_WIGGLE_TICKS / 2) {
            shot(mc, "foglurker_stare_7_leap_wiggle.png");
        }
        int sprung = 150 + FogLurkerEntity.LEAP_BACK_TICKS + FogLurkerEntity.LEAP_WIGGLE_TICKS;
        if (t == sprung + 5) {
            shot(mc, "foglurker_stare_8_leap_spring.png");
        }
        if (t == sprung + 16) {
            shot(mc, "foglurker_stare_9_leap_air.png");
        }
        if (t == sprung + 50) {
            shot(mc, "foglurker_stare_10_leap_landed.png");
        }
        if (t == sprung + 70) {
            mc.stop();
        }
    }

    /**
     * Dev check: the Animations 3.0 set in the game (foglurker_anims3_*.png): peeking round a tree from both sides,
     * the maul, the flee, turning on the spot, falling, crawling along a ceiling and dropping from a branch.
     */
    private static void anims3Scene(Minecraft mc, MinecraftServer server) {
        int t = ticks - 100; // let the world finish loading first, or the first shots come out black
        if (t < 0) {
            return;
        }
        if (t == 40) {
            mc.options.hideGui = true;
            mc.options.fov().set(70);
            server.execute(() -> {
                ServerPlayer p = sp(server);
                ServerLevel level = p.serverLevel();
                level.setDayTime(6000);
                level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DAYLIGHT).set(false, server);
                com.foglurker.world.FogLurkerSavedData.get(server).setNaturalSpawning(false);
                p.setGameMode(GameType.CREATIVE);
                p.getAbilities().flying = true;
                p.onUpdateAbilities();
                int x0 = p.getBlockX();
                int z0 = p.getBlockZ();
                int gy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x0, z0);
                for (int x = x0 - 20; x <= x0 + 30; x++) {
                    for (int z = z0 - 16; z <= z0 + 30; z++) {
                        level.setBlockAndUpdate(new BlockPos(x, gy - 1, z), Blocks.GRASS_BLOCK.defaultBlockState());
                        for (int dy = 0; dy < 24; dy++) {
                            level.setBlockAndUpdate(new BlockPos(x, gy + dy, z), Blocks.AIR.defaultBlockState());
                        }
                    }
                }
                tx = x0;
                tz = z0;
                for (int y = 0; y < 6; y++) { // a tree trunk
                    level.setBlockAndUpdate(new BlockPos(tx, gy + y, tz), Blocks.OAK_LOG.defaultBlockState());
                }
                for (int x = x0 + 14; x <= x0 + 18; x++) { // a low ceiling for the ceiling crawl
                    for (int z = z0 - 2; z <= z0 + 12; z++) {
                        level.setBlockAndUpdate(new BlockPos(x, gy + 5, z), Blocks.STONE.defaultBlockState());
                    }
                }
                ax = tx + 0.5;
                ay = gy;
                az = tz + 0.5;
                // behind the trunk (seen from the south, where the camera is), a step to its left: it peeks left
                animMob = nmSpawn(level, tx + 0.5 + 0.35, gy, tz + 0.5 - 1.15, 0F);
                animMob.setForm(FogLurkerEntity.FORM_BIG);
                animMob.setAggressive(false);
            });
        }
        if (t == 45) {
            eye(server, ax, ay + 2.2, az + 9, ax, ay + 0.8, az);
        }
        if (t == 70) {
            server.execute(() -> animMob.setAct(FogLurkerEntity.ACT_PEEK_LEFT));
        }
        if (t == 130) {
            shot(mc, "foglurker_anims3_1_peek_left.png");
        }
        if (t == 135) {
            server.execute(() -> animMob.setAct(FogLurkerEntity.ACT_NONE));
            put(server, ax - 0.35, ay, az - 1.15, 0F);
        }
        if (t == 150) {
            server.execute(() -> animMob.setAct(FogLurkerEntity.ACT_PEEK_RIGHT));
        }
        if (t == 210) {
            shot(mc, "foglurker_anims3_2_peek_right.png");
        }
        // the maul, out in the open
        if (t == 215) {
            server.execute(() -> animMob.setAct(FogLurkerEntity.ACT_NONE));
            put(server, ax + 6, ay, az + 4, 0F);
            eye(server, ax + 12, ay + 2.5, az + 6, ax + 6, ay + 0.5, az + 5);
        }
        if (t == 225) {
            server.execute(() -> animMob.setAct(FogLurkerEntity.ACT_MAUL));
        }
        if (t == 250) {
            shot(mc, "foglurker_anims3_3_maul.png");
        }
        // fleeing: a fast scuttle off along the grass
        if (t == 255) {
            server.execute(() -> animMob.setAct(FogLurkerEntity.ACT_FLEE));
        }
        if (t >= 255 && t <= 290) {
            put(server, ax + 6, ay, az + 4 + (t - 255) * 0.3, 0F);
        }
        if (t == 260) {
            eye(server, ax + 13, ay + 2.5, az + 9, ax + 6, ay + 0.5, az + 9);
        }
        if (t == 278) {
            shot(mc, "foglurker_anims3_4_flee.png");
        }
        // turning on the spot
        if (t == 292) {
            server.execute(() -> animMob.setAct(FogLurkerEntity.ACT_NONE));
            eye(server, ax + 12, ay + 3, az + 18, ax + 6, ay + 0.5, az + 14.5);
        }
        if (t >= 300 && t <= 340) {
            put(server, ax + 6, ay, az + 14.5, (t - 300) * 5F);
        }
        if (t == 330) {
            shot(mc, "foglurker_anims3_5_turn_in_place.png");
        }
        // falling from high up
        if (t == 345) {
            server.execute(() -> animMob.setNoGravity(true));
            eye(server, ax + 14, ay + 6, az + 8, ax + 6, ay + 6, az + 8);
        }
        if (t >= 345 && t <= 380) {
            double y = ay + 12 - (t - 345) * 0.3;
            server.execute(() -> {
                animMob.setPos(ax + 6, y, az + 8);
                animMob.setOnGround(false);
            });
        }
        if (t == 372) {
            shot(mc, "foglurker_anims3_6_fall.png");
        }
        // along the ceiling, upside down
        if (t == 385) {
            put(server, tx + 16.5, ay + 5 - 1.3, tz, 0F);
            eye(server, tx + 23, ay + 2.5, tz + 4, tx + 16.5, ay + 3.5, tz + 4);
        }
        if (t >= 390 && t <= 440) {
            put(server, tx + 16.5, ay + 5 - 1.3, tz + (t - 390) * 0.06, 0F);
            if (t % 5 == 0) {
                setClientCling(mc, FogLurkerEntity.CLING_CEILING);
            }
        }
        if (t == 430) {
            shot(mc, "foglurker_anims3_7_ceiling_crawl.png");
        }
        // hanging from the ceiling, then letting go
        if (t == 445) {
            server.execute(() -> {
                animMob.setHanging(true);
                animMob.setPos(tx + 16.5, ay + 5 - FogLurkerEntity.HANGING_HEIGHT, tz + 8);
            });
        }
        if (t == 480) {
            shot(mc, "foglurker_anims3_8_hanging.png");
            server.execute(() -> animMob.setHanging(false));
        }
        if (t >= 481 && t <= 500) {
            double y = Math.max(ay, ay + 5 - FogLurkerEntity.HANGING_HEIGHT - (t - 481) * 0.35);
            server.execute(() -> animMob.setPos(tx + 16.5, y, tz + 8));
        }
        if (t == 487) {
            shot(mc, "foglurker_anims3_9_drop_from_hang.png");
        }
        if (t == 500) {
            shot(mc, "foglurker_anims3_10_dropped.png");
        }
        if (t == 520) {
            mc.stop();
        }
    }

    /**
     * Ticks from now to when that window of the rig (head tilt, or sniffing) is {@code at} of the way through, it not
     * dead still the while (BigLurkerRig's own timing, read through reflection: it is not public).
     */
    private static int findWindow(long from, int seed, int channel, float period, float share, float at, boolean whole) {
        try {
            Class<?> rig = Class.forName("com.foglurker.client.BigLurkerRig");
            java.lang.reflect.Method progress = rig.getDeclaredMethod("windowProgress", double.class, int.class, int.class, float.class, float.class);
            progress.setAccessible(true);
            long now = from - 30;
            for (long g = from; g < from + 6000; g++) {
                float p = (float) progress.invoke(null, (double) g, seed, channel, period, share);
                if (p < at || p > at + 0.03F) {
                    continue;
                }
                boolean ok = true;
                for (long h = g - 25; h <= g && ok; h++) {
                    if ((float) progress.invoke(null, (double) h, seed, 9, 160F, 0.45F) >= 0F) {
                        ok = false; // (dead still then)
                    }
                    if (whole && (float) progress.invoke(null, (double) h, seed, 11, 340F, 0.12F) >= 0F) {
                        ok = false; // (its head tilt then, not the sniffing)
                    }
                }
                if (ok) {
                    return (int) (g - now);
                }
            }
        } catch (ReflectiveOperationException e) {
            FogLurkerMod.LOGGER.warn("Showcase: {}", e.toString());
        }
        return 40;
    }

    // ------------------------------------------------------------------ at night, seen from the roof of a small house
    private static int hx, hy, hz;

    /**
     * Dev check: a small oak house in a grass clearing at midnight; from its roof, the true form risen up staring at
     * it, one hanging from the oak beside it, and its copy of the player (foglurker_house_*.png).
     */
    private static void houseScene(Minecraft mc, MinecraftServer server) {
        switch (ticks) {
            case 40 -> {
                mc.options.hideGui = true;
                mc.options.fov().set(60);
                mc.options.gamma().set(1.0); // ("Bright", the in-game setting: the night is still the night)
                server.execute(() -> {
                    ServerPlayer p = sp(server);
                    ServerLevel level = p.serverLevel();
                    level.setDayTime(18000); // midnight
                    level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DAYLIGHT).set(false, server);
                    com.foglurker.world.FogLurkerSavedData.get(server).setNaturalSpawning(false); // (only the three placed here)
                    // Creative and flying, not spectator: its copy of you would show your game mode (a spectator is
                    // drawn as a floating head).
                    p.setGameMode(GameType.CREATIVE);
                    p.getAbilities().flying = true;
                    p.onUpdateAbilities();
                    hx = p.getBlockX();
                    hz = p.getBlockZ();
                    hy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, hx, hz);
                    var air = Blocks.AIR.defaultBlockState();
                    for (int x = hx - 26; x <= hx + 26; x++) {
                        for (int z = hz - 14; z <= hz + 30; z++) {
                            level.setBlockAndUpdate(new BlockPos(x, hy - 1, z), Blocks.GRASS_BLOCK.defaultBlockState());
                            for (int dy = 0; dy < 16; dy++) {
                                level.setBlockAndUpdate(new BlockPos(x, hy + dy, z), air);
                            }
                        }
                    }
                    // The house: 7 x 7, oak plank walls on log corners, 4 high, a flat plank roof,
                    // windows all round, a door facing the field, torches inside.
                    var planks = Blocks.OAK_PLANKS.defaultBlockState();
                    var log = Blocks.STRIPPED_OAK_LOG.defaultBlockState();
                    var glass = Blocks.GLASS_PANE.defaultBlockState();
                    for (int x = hx - 3; x <= hx + 3; x++) {
                        for (int z = hz - 3; z <= hz + 3; z++) {
                            level.setBlockAndUpdate(new BlockPos(x, hy - 1, z), planks);
                            boolean wall = x == hx - 3 || x == hx + 3 || z == hz - 3 || z == hz + 3;
                            boolean corner = (x == hx - 3 || x == hx + 3) && (z == hz - 3 || z == hz + 3);
                            for (int dy = 0; dy < 4; dy++) {
                                if (wall) {
                                    boolean window = !corner && (dy == 1 || dy == 2) && (Math.abs(x - hx) <= 1 || Math.abs(z - hz) <= 1);
                                    level.setBlockAndUpdate(new BlockPos(x, hy + dy, z), corner ? log : window ? glass : planks);
                                }
                            }
                            level.setBlockAndUpdate(new BlockPos(x, hy + 4, z), planks);
                        }
                    }
                    var door = Blocks.OAK_DOOR.defaultBlockState().setValue(net.minecraft.world.level.block.DoorBlock.FACING,
                            net.minecraft.core.Direction.SOUTH);
                    level.setBlockAndUpdate(new BlockPos(hx, hy, hz + 3), door);
                    level.setBlockAndUpdate(new BlockPos(hx, hy + 1, hz + 3), door.setValue(
                            net.minecraft.world.level.block.DoorBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER));
                    level.setBlockAndUpdate(new BlockPos(hx - 2, hy + 2, hz - 2), Blocks.TORCH.defaultBlockState());
                    level.setBlockAndUpdate(new BlockPos(hx + 2, hy + 2, hz - 2), Blocks.TORCH.defaultBlockState());
                    level.setBlockAndUpdate(new BlockPos(hx - 2, hy + 5, hz - 2), Blocks.LANTERN.defaultBlockState());
                    // An oak out in the field, south-east of the house: a 6 block trunk, a wide canopy from 4 up.
                    int tx = hx + 9;
                    int tz = hz + 11;
                    for (int dy = 0; dy < 6; dy++) {
                        level.setBlockAndUpdate(new BlockPos(tx, hy + dy, tz), Blocks.OAK_LOG.defaultBlockState());
                    }
                    var leaves = Blocks.OAK_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true);
                    for (int dy = 4; dy <= 6; dy++) {
                        int r = dy == 6 ? 1 : 3;
                        for (int dx = -r; dx <= r; dx++) {
                            for (int dz = -r; dz <= r; dz++) {
                                BlockPos lp = new BlockPos(tx + dx, hy + dy, tz + dz);
                                if (level.getBlockState(lp).isAir()) {
                                    level.setBlockAndUpdate(lp, leaves);
                                }
                            }
                        }
                    }
                    level.setBlockAndUpdate(new BlockPos(tx, hy + 7, tz), leaves);
                    // Its true form, risen up at its normal size in the open, staring at the house (south of it).
                    FogLurkerEntity upright = nmSpawn(level, hx + 0.5, hy, hz + 14.5, 180F);
                    upright.setForm(FogLurkerEntity.FORM_BIG);
                    upright.setAggressive(false);
                    upright.setUpright(true);
                    // Hanging under the edge of the oak's canopy, facing the house.
                    FogLurkerEntity hang = nmSpawn(level, tx - 2.5, hy + 4 - FogLurkerEntity.HANGING_HEIGHT - 0.01, tz - 1.5, 150F);
                    hang.setForm(FogLurkerEntity.FORM_BIG);
                    hang.setHanging(true);
                    // Its copy of the player, standing in the grass south-west of the house, looking up at the roof.
                    FogLurkerEntity copy = ModEntities.FOG_LURKER.get().create(level);
                    copy.moveTo(hx - 6.5, hy, hz + 9.5, 210F, -20F);
                    copy.setYHeadRot(210F);
                    copy.setYBodyRot(210F);
                    copy.setNoAi(true);
                    copy.setDisguise(Disguise.PLAYER);
                    copy.setMimic(p.getUUID(), p.getGameProfile().getName());
                    copy.copyLookOf(p);
                    level.addFreshEntity(copy);
                    // Standing on the roof at its south edge, looking out over the field.
                    eye(server, hx + 0.5, hy + 6.62, hz + 3.3, hx + 0.5, hy + 1.5, hz + 12.0);
                });
            }
            case 170 -> shot(mc, "foglurker_house_wide.png");
            case 175 -> {
                mc.options.fov().set(30); // (zoomed in from the roof)
                eye(server, hx + 0.5, hy + 6.62, hz + 3.3, hx + 0.5, hy + 2.2, hz + 14.5);
            }
            case 215 -> shot(mc, "foglurker_house_standing.png");
            case 220 -> {
                mc.options.fov().set(45);
                eye(server, hx + 3.3, hy + 6.62, hz + 3.3, hx + 6.5, hy + 2.4, hz + 9.5);
            }
            case 260 -> shot(mc, "foglurker_house_hanging.png");
            case 265 -> {
                mc.options.fov().set(30);
                eye(server, hx - 2.3, hy + 6.62, hz + 3.3, hx - 6.5, hy + 1.0, hz + 9.5);
            }
            case 305 -> shot(mc, "foglurker_house_player.png");
            case 320 -> mc.stop();
            default -> {
            }
        }
    }

    private static FogLurkerEntity gaitMob;
    private static double gaitX;

    /**
     * Dev check: the big one dragged along a flat strip at a walk, a stalk (hunting) and a sprint, the camera keeping
     * level with it from the side, screenshots of each (foglurker_gait_*.png).
     */
    private static void gaitScene(Minecraft mc, MinecraftServer server) {
        if (ticks == 40) {
            mc.options.hideGui = true;
            server.execute(() -> {
                ServerPlayer p = sp(server);
                ServerLevel level = p.serverLevel();
                level.setDayTime(6000);
                level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DAYLIGHT).set(false, server);
                p.setGameMode(GameType.SPECTATOR);
                nmX = p.getBlockX();
                nmZ = p.getBlockZ();
                nmY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, nmX, nmZ);
                for (int x = nmX - 8; x <= nmX + 80; x++) {
                    for (int z = nmZ - 8; z <= nmZ + 14; z++) {
                        level.setBlock(new BlockPos(x, nmY - 1, z), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
                        for (int dy = 0; dy < 12; dy++) {
                            level.setBlock(new BlockPos(x, nmY + dy, z), Blocks.AIR.defaultBlockState(), 2);
                        }
                    }
                }
                gaitX = nmX + 0.5;
                gaitMob = nmSpawn(level, gaitX, nmY, nmZ + 0.5, -90F);
                gaitMob.setForm(FogLurkerEntity.FORM_BIG);
                gaitMob.setAggressive(false);
            });
        }
        if (ticks > 60 && gaitMob != null) {
            double v = ticks < 170 ? 0.10 : ticks < 290 ? 0.05 : 0.40;
            int t = ticks;
            server.execute(() -> {
                if (t == 170) {
                    gaitMob.setAggressive(true);
                }
                gaitX += v;
                gaitMob.setPos(gaitX, nmY, nmZ + 0.5);
                gaitMob.setYRot(-90F);
                gaitMob.setYBodyRot(-90F);
                gaitMob.setYHeadRot(-90F);
                sp(server).teleportTo(sp(server).serverLevel(), gaitX + 0.5, nmY + 0.6, nmZ + 7.5, 180F, 2F);
            });
        }
        switch (ticks) {
            case 120, 123, 126, 129 -> shot(mc, "foglurker_gait_walk_" + ticks + ".png");
            case 240, 244, 248, 252 -> shot(mc, "foglurker_gait_stalk_" + ticks + ".png");
            case 330, 332, 334, 336 -> shot(mc, "foglurker_gait_sprint_" + ticks + ".png");
            case 345 -> mc.stop();
            default -> {
            }
        }
    }

    /** Puts the camera at one point, looking at another. */
    private static void nmLook(MinecraftServer server, double x, double y, double z, double tx, double ty, double tz) {
        server.execute(() -> {
            double dx = tx - x, dy = ty - (y + 1.62), dz = tz - z;
            float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
            float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
            sp(server).teleportTo(sp(server).serverLevel(), x, y, z, yaw, pitch);
        });
    }

    private static FogLurkerEntity nmSpawn(ServerLevel level, double x, double y, double z, float yaw) {
        FogLurkerEntity l = ModEntities.FOG_LURKER.get().create(level);
        l.moveTo(x, y, z, yaw, 0F);
        l.setYHeadRot(yaw);
        l.setYBodyRot(yaw);
        l.setNoAi(true);
        l.setDisguise(Disguise.CRAWLER);
        l.setAggressive(true);
        level.addFreshEntity(l);
        return l;
    }

    private static void portraitScene(Minecraft mc, MinecraftServer server) {
        switch (ticks) {
            case 40 -> {
                mc.options.hideGui = true;
                mc.options.fov().set(50);
                server.execute(() -> {
                    ServerPlayer p = sp(server);
                    ServerLevel level = p.serverLevel();
                    level.setDayTime(6000);
                    p.setGameMode(GameType.CREATIVE);
                    int x = p.getBlockX();
                    int z = p.getBlockZ();
                    int y = 300; // above everything: nothing but sky behind it
                    var barrier = net.minecraft.world.level.block.Blocks.BARRIER.defaultBlockState();
                    level.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, y - 1, z), barrier);
                    level.setBlockAndUpdate(new net.minecraft.core.BlockPos(x, y, z - 3), barrier);
                    FogLurkerEntity l = ModEntities.FOG_LURKER.get().create(level);
                    l.moveTo(x + 0.5, y + 0.75, z - 3.2, 0F, 0F); // facing south, toward the camera
                    l.setYHeadRot(0F);
                    l.setYBodyRot(0F);
                    l.setNoAi(true);
                    l.setDisguise(Disguise.CRAWLER);
                    l.setAggressive(true);
                    level.addFreshEntity(l);
                    p.getAbilities().flying = true;
                    p.onUpdateAbilities();
                    p.teleportTo(level, x + 0.5, y, z + 0.9, 180F, 2F);
                });
            }
            case 140 -> shot(mc, "foglurker_portrait.png");
            case 160 -> mc.stop();
            default -> {
            }
        }
    }

    private static void spawnAt(ServerLevel level, int x, int z, Disguise d, boolean aggressive, float yaw) {
        int y = stageY;
        FogLurkerEntity l = ModEntities.FOG_LURKER.get().create(level);
        l.moveTo(x + 0.5, y, z + 0.5, yaw, 0F);
        l.setYHeadRot(yaw);
        l.setYBodyRot(yaw);
        l.setNoAi(true);
        l.setDisguise(d);
        l.setAggressive(aggressive);
        level.addFreshEntity(l);
    }

    private static ServerPlayer sp(MinecraftServer server) {
        return server.getPlayerList().getPlayers().get(0);
    }

    private static void shot(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, name, mc.getMainRenderTarget(),
                msg -> FogLurkerMod.LOGGER.info("Showcase: {}", msg.getString()));
    }

    private static void setUp(MinecraftServer server) {
        ServerPlayer sp = server.getPlayerList().getPlayers().get(0);
        ServerLevel level = sp.serverLevel();
        level.setDayTime(6000);
        sp.setGameMode(GameType.CREATIVE);
        int x0 = sp.getBlockX();
        int z0 = sp.getBlockZ();
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x0, z0);
        // A clean grass stage so nothing blocks the view.
        for (int x = x0 - 16; x <= x0 + 16; x++) {
            for (int z = z0 - 8; z <= z0 + 12; z++) {
                level.setBlockAndUpdate(new BlockPos(x, y - 1, z), Blocks.GRASS_BLOCK.defaultBlockState());
                for (int dy = 0; dy < 8; dy++) {
                    level.setBlockAndUpdate(new BlockPos(x, y + dy, z), Blocks.AIR.defaultBlockState());
                }
            }
        }
        stageX = x0;
        stageY = y;
        stageZ = z0;
        sp.teleportTo(level, x0 + 0.5, y, z0 - 3.5, 0F, 14F);
        Disguise[] row = {Disguise.PLAYER, Disguise.DOG, Disguise.COW, Disguise.SHEEP, Disguise.PIG,
                Disguise.CHICKEN, Disguise.ZOMBIE, Disguise.WOLF, Disguise.CRAWLER};
        for (int i = 0; i < row.length; i++) {
            Disguise d = row[i];
            int x = x0 - 9 + i * 2;
            int z = z0 + 6;
            int gy = y;
            FogLurkerEntity l = ModEntities.FOG_LURKER.get().create(level);
            l.moveTo(x + 0.5, gy, z + 0.5, 180F, 0F);
            l.setYHeadRot(180F);
            l.setYBodyRot(180F);
            l.setNoAi(true);
            l.setDisguise(d);
            switch (d) {
                case PLAYER -> {
                    l.setMimic(sp.getUUID(), sp.getGameProfile().getName());
                    l.copyLookOf(sp);
                    l.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_AXE));
                    l.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
                }
                case DOG -> {
                    l.setVariant(DyeColor.LIGHT_BLUE.getId());
                    l.setDisguiseName("Biscuit");
                    l.setFlag(FogLurkerEntity.FLAG_SITTING, true);
                }
                case SHEEP -> l.setVariant(DyeColor.PINK.getId());
                case CRAWLER -> l.setAggressive(true);
                default -> {
                }
            }
            level.addFreshEntity(l);
        }
    }

    private static final int CRAWLER_INDEX = 8;

    /** Puts the camera at an offset from the n-th creature in the row. */
    private static void camera(MinecraftServer server, int index, double dx, double dz, float yaw, float pitch) {
        ServerPlayer sp = server.getPlayerList().getPlayers().get(0);
        double x = stageX - 9 + index * 2 + 0.5;
        double z = stageZ + 6 + 0.5;
        sp.teleportTo(sp.serverLevel(), x + dx, stageY, z + dz, yaw, pitch);
    }

    /** A stolen player sprint-swimming across a pool. */
    private static void swimScene(MinecraftServer server) {
        ServerPlayer sp = server.getPlayerList().getPlayers().get(0);
        ServerLevel level = sp.serverLevel();
        int px = stageX - 4;
        int pz = stageZ - 6;
        for (int x = px - 3; x <= px + 3; x++) {
            for (int z = pz - 2; z <= pz + 2; z++) {
                level.setBlockAndUpdate(new BlockPos(x, stageY - 2, z), Blocks.SAND.defaultBlockState());
                level.setBlockAndUpdate(new BlockPos(x, stageY - 1, z), Blocks.WATER.defaultBlockState());
            }
        }
        FogLurkerEntity l = ModEntities.FOG_LURKER.get().create(level);
        l.moveTo(px + 0.5, stageY - 1.0, pz + 0.5, 90F, 0F);
        l.setYHeadRot(90F);
        l.setYBodyRot(90F);
        l.setNoAi(true);
        l.setNoGravity(true);
        l.setDisguise(Disguise.PLAYER);
        l.setMimic(sp.getUUID(), sp.getGameProfile().getName());
        l.copyLookOf(sp);
        l.setSwimming(true);
        l.setPose(Pose.SWIMMING);
        level.addFreshEntity(l);
        sp.teleportTo(level, px + 0.5, stageY, pz + 4.5, 180F, 30F);
    }
}
