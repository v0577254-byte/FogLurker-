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
import net.minecraft.world.level.GameRules;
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
        if ("crucifix".equals(System.getProperty("foglurker.scene"))) {
            net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.LAST.register(ctx -> crucifixFrame(
                    ctx.tickCounter().getGameTimeDeltaPartialTick(false)));
        }
    }

    // ---- the crucifix scene: is what is drawn of the hands and clouds smooth from one frame to the next?
    private static final java.util.Map<Integer, org.joml.Vector3f> LAST_DRAWN = new java.util.HashMap<>();
    private static int frames;
    private static int jumps;
    private static int recordFrom = Integer.MAX_VALUE;

    private static void crucifixFrame(float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || t < recordFrom) {
            return;
        }
        frames++;
        int n = 0;
        for (var e : mc.level.entitiesForRendering()) {
            if (!(e instanceof net.minecraft.world.entity.Display.BlockDisplay d) || d.renderState() == null) {
                continue;
            }
            float progress = d.calculateInterpolationProgress(partial);
            org.joml.Vector3f at = new org.joml.Vector3f(d.renderState().transformation().get(progress).getTranslation());
            org.joml.Vector3f before = LAST_DRAWN.put(d.getId(), at);
            if (before != null && before.distance(at) > 2.5F) {
                jumps++;
                if (jumps <= 25) {
                    say("JUMP frame " + frames + " tick " + t + " display " + d.getId() + " from " + before + " to " + at
                            + " progress " + progress + " age " + d.tickCount);
                }
            }
            if (n++ == 0 && frames % 20 == 0) {
                say("frame " + frames + " tick " + t + " display " + d.getId() + " at " + at + " progress " + progress);
            }
        }
    }

    private static void crucifixScene(Minecraft mc, ServerPlayer sp) {
        switch (t) {
            case 40 -> {
                LurkerDirector.naturalSpawnsPaused = true;
                cmd(mc, "time set 6000");
                cmd(mc, "weather clear");
                cmd(mc, "gamemode survival");
                cmd(mc, "tp @s ~ 160 ~ 0 -20");
                cmd(mc, "fill ~-20 159 ~-20 ~20 159 ~20 minecraft:grass_block");
            }
            case 80 -> mc.getSingleplayerServer().execute(() -> {
                ServerPlayer me = mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);
                FogLurkerEntity l = LurkerDirector.spawn(me, com.foglurker.entity.Disguise.CRAWLER, Boolean.TRUE);
                if (l != null) {
                    l.teleportTo(me.getX(), me.getY(), me.getZ() + 2.5); // at melee range, like a real killing blow
                    l.brain().huntNow();
                    // A real killing blow with a Crucifix in hand: it pops like a Totem of Undying, and the scene starts.
                    me.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,
                            new net.minecraft.world.item.ItemStack(com.foglurker.registry.ModItems.CRUCIFIX.get()));
                    me.setHealth(1F);
                    me.invulnerableTime = 0;
                    l.doHurtTarget(me);
                    say("scene started: " + l.brain().inIntervention() + " alive " + me.isAlive() + " crucifix left "
                            + me.getMainHandItem().getCount() + " at distance " + String.format("%.1f", l.distanceTo(me)));
                }
            });
            case 83 -> shot(mc, "fabric_crucifix_pop_1.png");
            case 87 -> shot(mc, "fabric_crucifix_pop_2.png");
            case 90 -> recordFrom = 90;
            case 200 -> shot(mc, "fabric_crucifix_1.png");
            case 260 -> shot(mc, "fabric_crucifix_2.png");
            case 330 -> say("RESULT frames " + frames + " jumps " + jumps + " lurkers " + lurkers(mc).size());
            case 335, 395, 455 -> {
                for (FogLurkerEntity e : lurkers(mc)) {
                    say("t=" + t + " after: enraged " + e.isEnraged() + " dist " + String.format("%.1f", e.distanceTo(sp)));
                }
                if (lurkers(mc).isEmpty()) {
                    say("t=" + t + " after: no creature");
                }
            }
            case 470 -> mc.stop();
            default -> {
            }
        }
    }

    private static void say(String s) {
        System.out.println("SHOWCASE " + s);
    }

    private static void shot(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, name, mc.getMainRenderTarget(), msg -> {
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
                say("warning shown " + (mc.screen instanceof com.foglurker.client.WarningScreen)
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
                say("accessibility shown " + (mc.screen instanceof com.foglurker.client.AccessibilityScreen)
                        + " calm " + com.foglurker.client.WarningScreen.isOpen()
                        + " mod volume while open " + com.foglurker.client.Accessibility.volumeFor(com.foglurker.FogLurkerMod.id("scare.shriek")));
                shot(mc, "foglurker_menu_10_accessibility.png");
            }
            case 405 -> {
                if (mc.screen != null) {
                    mc.screen.onClose();
                }
                say("back from accessibility: " + (mc.screen == null ? "null" : mc.screen.getClass().getSimpleName()));
            }
            case 420 -> {
                if (mc.screen instanceof com.foglurker.client.WarningScreen w) {
                    say("warning can continue " + w.canContinue());
                    w.pressContinue();
                }
            }
            case 425 -> {
                say("after continue: " + (mc.screen == null ? "null" : mc.screen.getClass().getSimpleName()));
                if (mc.screen instanceof net.minecraft.client.gui.screens.worldselection.CreateWorldScreen cw) {
                    cw.popScreen();
                }
            }
            case 440 -> mc.stop();
            default -> {}
        }
    }

    private static int menuTicks;

    private static void tick() {
        if ("menu".equals(System.getProperty("foglurker.scene"))) {
            menuScene(Minecraft.getInstance());
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            if (!creating && mc.screen != null && mc.getOverlay() == null) {
                creating = true;
                LevelSettings settings = new LevelSettings("FogTest", GameType.CREATIVE, false, Difficulty.NORMAL, true,
                        new GameRules(), WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel("FogTest" + System.currentTimeMillis(), settings,
                        new WorldOptions(42L, true, false), WorldPresets::createNormalWorldDimensions, mc.screen);
            }
            return;
        }
        t++;
        ServerPlayer sp = mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);
        if ("crucifix".equals(System.getProperty("foglurker.scene"))) {
            crucifixScene(mc, sp);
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
            // Up in the open sky, in daylight: still statues of the true form and three disguises, side by side.
            case 1320 -> {
                cmd(mc, "fill ~-10 149 ~-18 ~10 149 ~8 minecraft:stone");
                cmd(mc, "tp @s ~ 150 ~ 180 12");
            }
            case 1340 -> mc.getSingleplayerServer().execute(() -> {
                ServerPlayer me = mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);
                com.foglurker.entity.Disguise[] shapes = {com.foglurker.entity.Disguise.CRAWLER, com.foglurker.entity.Disguise.COW,
                        com.foglurker.entity.Disguise.PLAYER, com.foglurker.entity.Disguise.DOG, com.foglurker.entity.Disguise.VILLAGER,
                        com.foglurker.entity.Disguise.HORSE, com.foglurker.entity.Disguise.SKELETON, com.foglurker.entity.Disguise.PILLAGER};
                for (int k = 0; k < shapes.length; k++) {
                    FogLurkerEntity e = com.foglurker.registry.ModEntities.FOG_LURKER.get().create(me.serverLevel());
                    e.setNoAi(true); // a statue: it never moves or hunts
                    e.setDisguise(shapes[k]);
                    e.setVariant(shapes[k] == com.foglurker.entity.Disguise.VILLAGER ? 4 : shapes[k] == com.foglurker.entity.Disguise.HORSE ? 3 : 0);
                    if (shapes[k] == com.foglurker.entity.Disguise.PLAYER) {
                        e.setMimic(me.getUUID(), me.getGameProfile().getName());
                    }
                    e.moveTo(me.getX() - 7.7 + k * 2.2, 150, me.getZ() - 6, 0F, 0F);
                    e.setYHeadRot(0F);
                    e.setYBodyRot(0F);
                    me.serverLevel().addFreshEntity(e);
                }
                // Behind them, the big one (its GeckoLib body), crawling.
                FogLurkerEntity big = com.foglurker.registry.ModEntities.FOG_LURKER.get().create(me.serverLevel());
                big.setNoAi(true);
                big.setDisguise(com.foglurker.entity.Disguise.CRAWLER);
                big.setForm(FogLurkerEntity.FORM_BIG);
                big.moveTo(me.getX() + 1, 150, me.getZ() - 14, 90F, 0F);
                big.setYHeadRot(90F);
                big.setYBodyRot(90F);
                me.serverLevel().addFreshEntity(big);
            });
            case 1345 -> mc.options.hideGui = true;
            case 1400 -> {
                say("statues " + lurkers(mc).size());
                shot(mc, "fabric_statues.png");
            }
            // A night in bed: for one second your own face rises from under the foot of the bed.
            case 1410 -> mc.getSingleplayerServer().execute(() -> {
                ServerPlayer me = mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);
                me.serverLevel().setDayTime(18000);
                var data = com.foglurker.world.FogLurkerSavedData.get(mc.getSingleplayerServer());
                if (data.inGrace()) {
                    data.endGrace();
                }
                net.minecraft.core.BlockPos head = me.blockPosition().offset(0, 0, 3);
                var bed = net.minecraft.world.level.block.Blocks.RED_BED.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.BedBlock.FACING, net.minecraft.core.Direction.NORTH);
                me.serverLevel().setBlockAndUpdate(head, bed.setValue(net.minecraft.world.level.block.BedBlock.PART,
                        net.minecraft.world.level.block.state.properties.BedPart.HEAD));
                me.serverLevel().setBlockAndUpdate(head.south(), bed.setValue(net.minecraft.world.level.block.BedBlock.PART,
                        net.minecraft.world.level.block.state.properties.BedPart.FOOT));
                me.teleportTo(me.serverLevel(), head.getX() + 0.5, head.getY(), head.getZ() + 0.5, 0F, 0F);
                me.startSleeping(head);
            });
            case 1435 -> mc.gui.getChat().clearMessages(false); // (lying in bed shows the chat)
            case 1440 -> mc.getSingleplayerServer().execute(() -> say("under the bed sent " + com.foglurker.world.UnderTheBed.show(
                    mc.getSingleplayerServer().getPlayerList().getPlayers().get(0))));
            case 1443 -> {
                say("under the bed showing " + com.foglurker.client.UnderBed.showing() + " sleeping " + mc.player.isSleeping());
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
