package com.foglurker.dev;

import com.foglurker.brain.LurkerDirector;
import com.foglurker.client.ClientEffects;
import com.foglurker.client.DepthFog;
import com.foglurker.entity.FogLurkerEntity;
import com.foglurker.registry.ModEntities;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

import java.util.List;

/**
 * Dev only (never in the jar; see build.gradle): started with -Pshowcase. Makes a world, then runs the mod's own
 * commands like a player would: the always-there fog, the creature as a cow, as a copy of you and as itself (by day
 * and at night, attacking), and the debug check. Saves screenshots and prints SHOWCASE lines, then quits.
 */
public final class FabricShowcase {
    private static boolean creating;
    private static int t = -1;

    private FabricShowcase() {
    }

    public static void init() {
        ClientTickEvents.END_CLIENT_TICK.register(mc -> tick());
    }

    private static void say(String s) {
        System.out.println("SHOWCASE " + s);
    }

    private static void shot(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, name, mc.getMainRenderTarget(), 1, msg -> {
        });
        say("screenshot " + name + " (fog " + String.format("%.2f", ClientEffects.currentFog()) + ", world fog frames "
                + DepthFog.worldFogFramesLastSecond() + ", wisps " + DepthFog.wispCount() + ")");
    }

    private static void cmd(Minecraft mc, String c) {
        mc.player.connection.sendCommand(c);
    }

    private static List<? extends FogLurkerEntity> lurkers(Minecraft mc) {
        return mc.getSingleplayerServer().overworld().getEntities(ModEntities.FOG_LURKER.get(), e -> true);
    }

    /**
     * The Gemini key is never kept in the chat history or in command_history.txt: a line typed as if setting it
     * (a fake key, never run) is dropped, an ordinary command is still kept, and a key line saved in the file before
     * the game started (put there by the dev run) is gone from it.
     */
    private static String keyHistory(Minecraft mc) {
        String fake = "/foglurker setgeminiapikey AIzaFAKEshowcaseKEY0000000000000000000";
        mc.gui.getChat().addRecentChat(fake);
        mc.gui.getChat().addRecentChat("/time query daytime");
        boolean inChat = mc.gui.getChat().getRecentChat().stream().anyMatch(l -> l.contains("setgeminiapikey"));
        boolean normalKept = mc.gui.getChat().getRecentChat().contains("/time query daytime")
                && mc.commandHistory().history().contains("/time query daytime");
        boolean inHistory = mc.commandHistory().history().stream().anyMatch(l -> l.contains("setgeminiapikey"));
        String file;
        try {
            file = java.nio.file.Files.readString(mc.gameDirectory.toPath().resolve("command_history.txt"));
        } catch (java.io.IOException e) {
            file = "";
        }
        boolean inFile = file.contains("setgeminiapikey") || file.contains("AIza");
        boolean ok = !inChat && !inHistory && !inFile && normalKept;
        return (ok ? "OK" : "FAILED") + " (in chat " + inChat + ", in history " + inHistory + ", in file " + inFile
                + ", ordinary command kept " + normalKept + ", file keeps " + file.lines().count() + " lines)";
    }

    /** Armour of the Fog on two stands: made from netherite (right) and from diamond (left, outlined). */
    private static void armorScene(Minecraft mc, ServerPlayer sp) {
        switch (t) {
            case 60 -> mc.getSingleplayerServer().execute(() -> {
                mc.options.hideGui = true;
                net.minecraft.server.level.ServerLevel level = sp.level();
                level.setDayTime(6000);
                int gx = sp.getBlockX();
                int gz = sp.getBlockZ();
                int gy = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, gx, gz);
                for (int x = gx - 4; x <= gx + 4; x++) {
                    for (int z = gz - 2; z <= gz + 6; z++) {
                        level.setBlock(new net.minecraft.core.BlockPos(x, gy - 1, z), net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState(), 2);
                        for (int dy = 0; dy < 4; dy++) {
                            level.setBlock(new net.minecraft.core.BlockPos(x, gy + dy, z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
                        }
                    }
                }
                net.minecraft.world.entity.EquipmentSlot[] slots = {net.minecraft.world.entity.EquipmentSlot.HEAD,
                        net.minecraft.world.entity.EquipmentSlot.CHEST, net.minecraft.world.entity.EquipmentSlot.LEGS,
                        net.minecraft.world.entity.EquipmentSlot.FEET};
                for (int i = 0; i < 2; i++) {
                    var stand = net.minecraft.world.entity.EntityType.ARMOR_STAND.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                    stand.snapTo(gx + 0.5 + (i == 0 ? 0.9 : -0.9), gy, gz + 3.5, 180F, 0F);
                    for (int k = 0; k < 4; k++) {
                        stand.setItemSlot(slots[k], new net.minecraft.world.item.ItemStack(com.foglurker.armor.FogArmor.supplier(i * 4 + k).get()));
                    }
                    level.addFreshEntity(stand);
                }
                sp.setGameMode(GameType.SPECTATOR);
                sp.teleportTo(level, gx + 0.5, gy + 0.4, gz + 0.6, java.util.Set.of(), 0F, 10F, true);
            });
            case 150 -> shot(mc, "fabric_armor_worn.png");
            case 160 -> mc.stop();
            default -> {
            }
        }
    }

    private static int omensFaceAt = -1;
    private static int omensSaveEnd = -1;

    /** Its face in the window of a little house at night, then the fake save screen and what it leaves. */
    private static void omensScene(Minecraft mc, ServerPlayer sp) {
        var server = mc.getSingleplayerServer();
        if (t == 60) {
            server.execute(() -> {
                mc.options.hideGui = true;
                net.minecraft.server.level.ServerLevel level = sp.level();
                level.setDayTime(18000);
                sp.setGameMode(GameType.SURVIVAL);
                int x = sp.getBlockX();
                int z = sp.getBlockZ();
                int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                for (net.minecraft.core.BlockPos b : net.minecraft.core.BlockPos.betweenClosed(x - 30, y - 1, z - 30, x + 30, y + 14, z + 30)) {
                    level.setBlock(b, b.getY() == y - 1 ? net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState()
                            : net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
                }
                for (net.minecraft.core.BlockPos b : net.minecraft.core.BlockPos.betweenClosed(x - 3, y, z - 3, x + 3, y + 4, z + 3)) {
                    boolean wall = Math.abs(b.getX() - x) == 3 || Math.abs(b.getZ() - z) == 3 || b.getY() == y + 4;
                    level.setBlock(b, wall ? net.minecraft.world.level.block.Blocks.STONE_BRICKS.defaultBlockState()
                            : net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
                }
                level.setBlock(new net.minecraft.core.BlockPos(x, y + 1, z + 3), net.minecraft.world.level.block.Blocks.GLASS.defaultBlockState(), 2);
                level.setBlock(new net.minecraft.core.BlockPos(x - 2, y, z - 2), net.minecraft.world.level.block.Blocks.TORCH.defaultBlockState(), 2);
                sp.teleportTo(level, x + 0.5, y, z + 0.5, java.util.Set.of(), 0F, 3F, true);
            });
        }
        if (t == 61) {
            com.foglurker.client.ClientOmens.faceHoldTicks = 20; // (held longer, to photograph it)
            com.foglurker.client.ClientOmens.faceBack = Double.parseDouble(System.getProperty("foglurker.faceBack", "2.6"));
        }
        if (t == 90) {
            server.execute(() -> say("window face sent " + com.foglurker.brain.Omens.windowFace(sp,
                    com.foglurker.world.FogLurkerSavedData.get(server), sp.getRandom(), true)));
        }
        if (omensFaceAt < 0 && com.foglurker.client.ClientOmens.showingFace()) {
            omensFaceAt = t;
            say("the face showed at " + t);
        }
        if (omensFaceAt > 0 && t > omensFaceAt && t <= omensFaceAt + 4) {
            shot(mc, "fabric_window_face_t" + (t - omensFaceAt) + ".png");
        }
        if (omensFaceAt > 0 && t == omensFaceAt + 1) {
            shot(mc, "fabric_window_face.png");
            for (net.minecraft.world.entity.Entity e : mc.level.entitiesForRendering()) {
                if (com.foglurker.client.ClientOmens.is(e)) {
                    FogLurkerEntity f = (FogLurkerEntity) e;
                    say("face at " + e.position() + " removed " + e.isRemoved() + " upright " + f.isUpright() + " form " + f.getForm()
                            + " invisible " + e.isInvisible() + " old " + e.xOld + "," + e.yOld + "," + e.zOld + " ticks " + e.tickCount + " player at " + sp.position() + " bb " + e.getBoundingBox());
                }
            }
        }
        if (t == 140) {
            say("face shown " + (omensFaceAt >= 0));
            server.execute(() -> sp.teleportTo(sp.level(), sp.getX(), sp.getY(), sp.getZ() - 14, java.util.Set.of(), 180F, 0F, true));
        }
        if (t == 170) {
            server.execute(() -> say("fake save sent " + com.foglurker.brain.Omens.fakeSave(sp,
                    com.foglurker.world.FogLurkerSavedData.get(server), sp.getRandom(), true)));
        }
        if (t == 185) {
            say("screen during the fake save " + mc.screen);
            shot(mc, "fabric_fake_save.png");
        }
        if (t > 185 && omensSaveEnd < 0 && mc.screen == null) {
            omensSaveEnd = t;
        }
        if (omensSaveEnd > 0 && t == omensSaveEnd + 4) {
            say("after the fake save, creatures " + LurkerDirector.active().size());
            shot(mc, "fabric_after_fake_save.png");
        }
        if (t == 340) {
            mc.stop();
        }
    }

    private static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            if (!creating && mc.screen != null && mc.getOverlay() == null) {
                creating = true;
                LevelSettings settings = new LevelSettings("FogTest", GameType.CREATIVE, false, Difficulty.NORMAL, true,
                        new GameRules(WorldDataConfiguration.DEFAULT.enabledFeatures()), WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel("FogTest" + System.currentTimeMillis(), settings,
                        new WorldOptions(42L, true, false), WorldPresets::createNormalWorldDimensions, mc.screen);
            }
            return;
        }
        t++;
        ServerPlayer sp = mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);
        if ("armor".equals(System.getProperty("foglurker.showcase.scene"))) {
            armorScene(mc, sp);
            return;
        }
        if ("omens".equals(System.getProperty("foglurker.showcase.scene"))) {
            omensScene(mc, sp);
            return;
        }
        switch (t) {
            case 40 -> say("key history " + keyHistory(mc));
            case 60 -> {
                LurkerDirector.naturalSpawnsPaused = true;
                cmd(mc, "time set 6000");
                cmd(mc, "weather clear");
                cmd(mc, "foglurker endgrace");
                cmd(mc, "foglurker fog 60");
            }
            case 200 -> shot(mc, "fabric_fog_day.png");
            case 205 -> {
                cmd(mc, "gamemode survival"); // (it leaves creative players alone)
                cmd(mc, "effect give @s resistance 600 4 true");
            }
            case 210 -> cmd(mc, "foglurker spawn @s cow watch");
            case 300 -> {
                for (FogLurkerEntity e : lurkers(mc)) {
                    say("lurker as " + e.getDisguise() + " at " + e.blockPosition() + " dist " + String.format("%.1f", e.distanceTo(sp)));
                    sp.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, e.position().add(0, 0.6, 0));
                }
            }
            case 320 -> shot(mc, "fabric_cow.png");
            case 330 -> {
                cmd(mc, "foglurker despawn");
                cmd(mc, "foglurker spawn @s player watch");
            }
            case 420 -> {
                for (FogLurkerEntity e : lurkers(mc)) {
                    say("lurker as " + e.getDisguise() + " mimic " + e.getMimicName() + " dist " + String.format("%.1f", e.distanceTo(sp)));
                    sp.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, e.position().add(0, 1.4, 0));
                }
            }
            case 440 -> shot(mc, "fabric_player_copy.png");
            case 450 -> {
                cmd(mc, "foglurker despawn");
                cmd(mc, "time set 18000");
                cmd(mc, "foglurker spawn @s crawler attack");
            }
            case 470, 530, 590, 650, 710, 770, 830, 890 -> {
                for (FogLurkerEntity e : lurkers(mc)) {
                    say("t=" + t + " lurker " + e.getDisguise() + " dist " + String.format("%.1f", e.distanceTo(sp))
                            + " hp " + sp.getHealth() + " fog " + String.format("%.2f", ClientEffects.currentFog()));
                    sp.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, e.position().add(0, 0.6, 0));
                }
            }
            case 900 -> shot(mc, "fabric_crawler_night.png");
            case 920 -> {
                com.foglurker.config.FogLurkerConfig.COMMON.debugCommand.set(true); // (a dev tool: off unless turned on)
                cmd(mc, "foglurker debugeverything");
            }
            case 1020 -> shot(mc, "fabric_debug.png");
            case 1040 -> {
                cmd(mc, "time set 6000");
                cmd(mc, "kill @e[type=foglurker:fog_lurker]");
            }
            // The fog-surge jumpscare, end to end: sent by the server, received here, the fog rushes in and lifts.
            case 1060 -> mc.getSingleplayerServer().execute(() -> say("surge sent " + com.foglurker.brain.Hauntings.fogSurge(
                    mc.getSingleplayerServer().getPlayerList().getPlayers().get(0), net.minecraft.util.RandomSource.create(7))));
            case 1075, 1090, 1150, 1230, 1300 -> say("surge fog " + com.foglurker.client.ClientEffects.currentFog() + " left "
                    + com.foglurker.client.ClientEffects.surgeTicksLeft());
            case 1085 -> shot(mc, "fabric_fog_surge.png");
            // Up in the open sky, in daylight: the new shapes standing still in a row.
            case 1320 -> {
                cmd(mc, "fill ~-10 149 ~-18 ~10 149 ~10 minecraft:stone");
                cmd(mc, "tp @s ~ 150 ~ 180 12");
            }
            case 1340 -> mc.getSingleplayerServer().execute(() -> {
                ServerPlayer me = mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);
                com.foglurker.entity.Disguise[] shapes = {com.foglurker.entity.Disguise.VILLAGER, com.foglurker.entity.Disguise.WANDERING_TRADER,
                        com.foglurker.entity.Disguise.HORSE, com.foglurker.entity.Disguise.LLAMA, com.foglurker.entity.Disguise.SKELETON,
                        com.foglurker.entity.Disguise.CREEPER, com.foglurker.entity.Disguise.SPIDER, com.foglurker.entity.Disguise.PILLAGER};
                for (int k = 0; k < shapes.length; k++) {
                    FogLurkerEntity e = com.foglurker.registry.ModEntities.FOG_LURKER.get().create(me.level(),
                            net.minecraft.world.entity.EntitySpawnReason.EVENT);
                    e.setNoAi(true); // a statue: it never moves or hunts
                    e.setDisguise(shapes[k]);
                    e.setVariant(shapes[k] == com.foglurker.entity.Disguise.VILLAGER ? 4 : shapes[k] == com.foglurker.entity.Disguise.HORSE ? 3 : 0);
                    e.snapTo(me.getX() - 7.7 + k * 2.2, 150, me.getZ() - 6, 0F, 0F);
                    e.setYHeadRot(0F);
                    e.setYBodyRot(0F);
                    me.level().addFreshEntity(e);
                }
                // Behind them, its true shapes (their GeckoLib bodies): the big one crawling, and the old crawler.
                for (int k = 0; k < 2; k++) {
                    FogLurkerEntity t = com.foglurker.registry.ModEntities.FOG_LURKER.get().create(me.level(),
                            net.minecraft.world.entity.EntitySpawnReason.EVENT);
                    t.setNoAi(true);
                    t.setDisguise(com.foglurker.entity.Disguise.CRAWLER);
                    t.setForm(k == 0 ? FogLurkerEntity.FORM_BIG : FogLurkerEntity.FORM_OLD);
                    t.snapTo(me.getX() + (k == 0 ? -2 : 5), 150, me.getZ() - (k == 0 ? 14 : 10), 90F, 0F);
                    t.setYHeadRot(90F);
                    t.setYBodyRot(90F);
                    me.level().addFreshEntity(t);
                }
            });
            case 1345 -> mc.options.hideGui = true;
            case 1400 -> {
                say("statues " + lurkers(mc).size());
                shot(mc, "fabric_statues.png");
            }
            // The true shapes alone at night: their eyes glow (the eyes layer draws through the GeckoLib body too).
            case 1402 -> mc.getSingleplayerServer().execute(() -> {
                ServerPlayer me = mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);
                for (FogLurkerEntity e : me.level().getEntities(com.foglurker.registry.ModEntities.FOG_LURKER.get(), x -> true)) {
                    if (e.getDisguise() != com.foglurker.entity.Disguise.CRAWLER) {
                        e.discard();
                    }
                }
                me.level().setDayTime(18000);
            });
            case 1408 -> shot(mc, "fabric_true_forms_night.png");
            // A night in bed: for one second your own face rises from under the foot of the bed.
            case 1410 -> mc.getSingleplayerServer().execute(() -> {
                ServerPlayer me = mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);
                me.level().setDayTime(18000);
                var data = com.foglurker.world.FogLurkerSavedData.get(mc.getSingleplayerServer());
                if (data.inGrace()) {
                    data.endGrace();
                }
                net.minecraft.core.BlockPos head = me.blockPosition().offset(0, 0, 3);
                var bed = net.minecraft.world.level.block.Blocks.RED_BED.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.BedBlock.FACING, net.minecraft.core.Direction.NORTH);
                me.level().setBlockAndUpdate(head, bed.setValue(net.minecraft.world.level.block.BedBlock.PART,
                        net.minecraft.world.level.block.state.properties.BedPart.HEAD));
                me.level().setBlockAndUpdate(head.south(), bed.setValue(net.minecraft.world.level.block.BedBlock.PART,
                        net.minecraft.world.level.block.state.properties.BedPart.FOOT));
                me.teleportTo(me.level(), head.getX() + 0.5, head.getY(), head.getZ() + 0.5, java.util.Set.of(), 0F, 0F, true);
                me.startSleeping(head);
            });
            case 1435 -> mc.gui.getChat().clearMessages(false); // (lying in bed shows the chat)
            case 1440 -> mc.getSingleplayerServer().execute(() -> say("under the bed sent " + com.foglurker.world.UnderTheBed.show(
                    mc.getSingleplayerServer().getPlayerList().getPlayers().get(0))));
            case 1443 -> {
                say("under the bed showing " + com.foglurker.client.UnderBed.showing() + " sleeping " + mc.player.isSleeping());
                var fig = com.foglurker.client.UnderBed.figure();
                if (fig != null) {
                    say("under the bed figure at " + fig.position() + " old " + new net.minecraft.world.phys.Vec3(fig.xOld, fig.yOld, fig.zOld)
                            + " disguise " + fig.getDisguise() + " dummy " + com.foglurker.client.DisguiseCache.get(fig)
                            + " in level " + (mc.level.getEntity(fig.getId()) == fig) + " camera " + mc.gameRenderer.getMainCamera().position()
                            + " yaw " + mc.gameRenderer.getMainCamera().yRot() + " pitch " + mc.gameRenderer.getMainCamera().xRot());
                }
                shot(mc, "fabric_under_bed.png");
            }
            case 1465 -> say("under the bed after a second showing " + com.foglurker.client.UnderBed.showing());
            case 1470 -> {
                say("RESULT done");
                new Thread(() -> {
                    try {
                        Thread.sleep(3000);
                    } catch (InterruptedException ignored) {
                    }
                    mc.execute(mc::stop);
                }).start();
            }
            default -> {
            }
        }
    }
}
