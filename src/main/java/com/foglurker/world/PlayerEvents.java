package com.foglurker.world;

import com.foglurker.FogLurkerMod;
import com.foglurker.command.FogLurkerCommands;
import com.foglurker.config.FogLurkerConfig;
import com.foglurker.voice.VoiceBridge;
import com.foglurker.voice.VoiceConsent;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = FogLurkerMod.MOD_ID)
public final class PlayerEvents {
    private PlayerEvents() {
    }

    /** Voice snippet retention: wipe anything that outlived its 30 days before the world even loads. */
    /** Santa's list: innocent animals and villagers killed by a player (after every other mod: a cancelled death is no death). */
    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.LOWEST)
    public static void onLivingDeath(net.minecraftforge.event.entity.living.LivingDeathEvent event) {
        com.foglurker.brain.NaughtyOrNice.onDeath(event.getEntity(), event.getSource());
    }

    /** Santa's list: a crop harvested, or torn up before it was ripe (after every other mod: a cancelled break is none). */
    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.LOWEST)
    public static void onBlockBroken(net.minecraftforge.event.level.BlockEvent.BreakEvent event) {
        if (event.getPlayer() instanceof ServerPlayer p) {
            com.foglurker.brain.NaughtyOrNice.onBlockBroken(p, event.getState());
        }
    }

    /** Santa's list: farmland trampled back to dirt by a player. */
    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.LOWEST)
    public static void onFarmlandTrampled(net.minecraftforge.event.level.BlockEvent.FarmlandTrampleEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) {
            com.foglurker.brain.NaughtyOrNice.onFarmlandTrampled(p);
        }
    }

    @SubscribeEvent
    public static void onServerStarted(net.minecraftforge.event.server.ServerStartedEvent event) {
        com.foglurker.voice.VoiceRetention.onStart(System.currentTimeMillis());
        com.foglurker.world.WorldSetup.onStart(event.getServer()); // (a new world waits for its setup)
        MixinHealth.logAtStart(); // (an optional mixin another mod kept out: said once, plainly)
    }

    /** Knocked off your tower by it: the blow hurt, the fall does not. */
    @SubscribeEvent
    public static void onAttacked(net.minecraftforge.event.entity.living.LivingAttackEvent event) {
        if (event.getSource().is(net.minecraft.tags.DamageTypeTags.IS_FALL) && KnockedOff.spareFall(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        com.foglurker.voice.VoiceConsent.touch(event.getEntity().getUUID(), System.currentTimeMillis());
        com.foglurker.voice.VoiceConsent.left(event.getEntity().getUUID());
        CameraModes.forget(event.getEntity().getUUID());
        com.foglurker.brain.WinterOmens.forget(event.getEntity().getUUID()); // (its waits: bounded by the players online)
        com.foglurker.brain.Visions.forget(event.getEntity().getUUID());
    }

    /** Ringing a bell drives the Fog Lurker away. Opening the lookout tower's chest puts its Ingot of the Fog in the middle. */
    @SubscribeEvent
    public static void onRightClickBlock(net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock event) {
        if (event.getLevel() instanceof net.minecraft.server.level.ServerLevel level
                && event.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND) {
            var state = level.getBlockState(event.getPos());
            if (state.getBlock() instanceof net.minecraft.world.level.block.BellBlock) {
                // Only a bell that really rang counts (sneak-clicking with a block in hand, or the wrong face, does not
                // ring it). The click is handled first; the bell's state is checked right after.
                net.minecraft.core.BlockPos pos = event.getPos().immutable();
                ServerPlayer ringer = event.getEntity() instanceof ServerPlayer sp ? sp : null;
                checkRungAfter(level, pos, ringer);
            } else if (state.getBlock() instanceof net.minecraft.world.level.block.ChestBlock && !event.getEntity().isSpectator()) {
                // (not for a spectator: like vanilla, looking in must not roll the loot)
                ServerPlayer sp = event.getEntity() instanceof ServerPlayer p ? p : null;
                pinLookoutIngot(level, event.getPos(), sp);
                if (state.hasProperty(net.minecraft.world.level.block.ChestBlock.TYPE) // (a modded chest may not have it)
                        && state.getValue(net.minecraft.world.level.block.ChestBlock.TYPE) != net.minecraft.world.level.block.state.properties.ChestType.SINGLE) {
                    pinLookoutIngot(level, event.getPos().relative(net.minecraft.world.level.block.ChestBlock.getConnectedDirection(state)), sp);
                }
            }
        }
    }

    /** The lookout tower's chest, filled on first opening, with its Ingot of the Fog moved to the middle slot. */
    private static void pinLookoutIngot(net.minecraft.server.level.ServerLevel level, net.minecraft.core.BlockPos pos,
                                        @javax.annotation.Nullable ServerPlayer player) {
        if (level.getBlockEntity(pos) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity chest
                && "foglurker:chests/lookout_tower".equals(chest.saveWithoutMetadata().getString("LootTable"))) {
            chest.unpackLootTable(player);
            for (int i = 0; i < chest.getContainerSize(); i++) {
                net.minecraft.world.item.ItemStack st = chest.getItem(i);
                if (st.is(com.foglurker.registry.ModItems.INGOT_OF_THE_FOG.get())) {
                    if (i != 4) {
                        net.minecraft.world.item.ItemStack prev = chest.getItem(4);
                        chest.setItem(4, st);
                        chest.setItem(i, prev);
                        chest.setChanged();
                    }
                    break;
                }
            }
        }
    }

    /**
     * The click (or hit) event comes before the bell rings, so the bell is checked once this has been handled:
     * it counts only if it really rang just now (it started shaking, or its swing restarted).
     * {@code tell} always queues; {@code execute} would run at once on the server thread, before the ring.
     */
    private static void checkRungAfter(net.minecraft.server.level.ServerLevel level, net.minecraft.core.BlockPos pos,
                                       @javax.annotation.Nullable ServerPlayer ringer) {
        int before = level.getBlockEntity(pos) instanceof net.minecraft.world.level.block.entity.BellBlockEntity b && b.shaking
                ? b.ticks : -1;
        var server = level.getServer();
        int clickedAt = server.getTickCount();
        server.tell(new net.minecraft.server.TickTask(clickedAt, () -> {
            // A swing that was already going has only counted on since the click (before + ticks passed); a new
            // ring restarted it from 0, so it is lower than that, whenever this check gets to run.
            int passed = server.getTickCount() - clickedAt;
            if (level.getBlockEntity(pos) instanceof net.minecraft.world.level.block.entity.BellBlockEntity bell
                    && bell.shaking && bell.ticks <= 5 && (before < 0 || bell.ticks < before + passed)) {
                com.foglurker.brain.LurkerDirector.onBell(level, pos, ringer);
            }
        }));
    }

    /** A bell rung by an arrow or trident counts too (its shooter is the ringer). */
    @SubscribeEvent
    public static void onProjectileHit(net.minecraftforge.event.entity.ProjectileImpactEvent event) {
        if (event.getRayTraceResult() instanceof net.minecraft.world.phys.BlockHitResult hit
                && event.getProjectile().level() instanceof net.minecraft.server.level.ServerLevel level
                && level.getBlockState(hit.getBlockPos()).getBlock() instanceof net.minecraft.world.level.block.BellBlock) {
            net.minecraft.core.BlockPos pos = hit.getBlockPos().immutable();
            ServerPlayer ringer = event.getProjectile().getOwner() instanceof ServerPlayer sp ? sp : null;
            checkRungAfter(level, pos, ringer);
        }
    }

    /** How thick this world's always-there fog is (the mode's own, or /foglurker fog). */
    public static void sendAlwaysFog(ServerPlayer player) {
        com.foglurker.network.ModNetwork.send(player, new com.foglurker.network.AlwaysFogPacket(
                FogLurkerSavedData.get(player.server).alwaysFog() / 100F));
    }

    /** ...to everyone, after it changed. */
    public static void sendAlwaysFogToAll(net.minecraft.server.MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            sendAlwaysFog(p);
        }
    }

    /**
     * Tells a player what it does with chat, and how to opt out: the first time they join a world, and again whenever
     * something they were not told about is switched on (a Gemini key added later, fake chat turned on...). Not while
     * the server has both chat learning and fake chat switched off (nothing to tell).
     */
    public static void chatNotice(ServerPlayer player) {
        boolean learn = FogLurkerConfig.COMMON.learnChat.get();
        boolean fake = FogLurkerConfig.COMMON.impersonateInChat.get();
        boolean gemini = learn && com.foglurker.chat.GeminiClient.available();
        int what = (learn ? FogLurkerSavedData.CHAT_LEARN : 0) | (fake ? FogLurkerSavedData.CHAT_FAKE : 0)
                | (gemini ? FogLurkerSavedData.CHAT_GEMINI : 0);
        if (player instanceof net.minecraftforge.common.util.FakePlayer || !FogLurkerConfig.COMMON.showChatNoticeOnJoin.get()
                || what == 0 || !FogLurkerSavedData.get(player.server).markChatNoticeShown(player.getUUID(), what)) {
            return;
        }
        for (Component line : chatNoticeLines(learn, fake, gemini)) {
            player.sendSystemMessage(line);
        }
    }

    /** Everyone online is told what is new (after a Gemini key is added). */
    public static void chatNoticeForEveryone(net.minecraft.server.MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            chatNotice(p);
        }
    }

    /** The chat notice, in plain words (what is switched on on this server decides what it says). */
    public static java.util.List<Component> chatNoticeLines(boolean learn, boolean fake, boolean gemini) {
        java.util.List<Component> lines = new java.util.ArrayList<>();
        StringBuilder what = new StringBuilder("This world's horror creature uses chat.");
        if (learn) {
            what.append(" It remembers what you type so it can copy how you write.");
        }
        if (fake) {
            what.append(" It can post fake chat messages, and fake \"joined the game\" lines, under your name or a friend's.");
        }
        if (learn && gemini) {
            what.append(" This server has a Gemini key: your recent chat lines are sent to Google to write those messages.");
        }
        lines.add(Component.literal("[Fog Lurker] ").withStyle(ChatFormatting.DARK_GRAY)
                .append(Component.literal(what.toString()).withStyle(ChatFormatting.GRAY)));
        String stop = learn && fake ? "To stop it learning from your chat (and forget what it kept) and using your name in fake chat: "
                : learn ? "To stop it learning from your chat (and forget what it kept): "
                : "To stop it using your name in fake chat: ";
        lines.add(Component.literal(stop).withStyle(ChatFormatting.GRAY)
                .append(Component.literal("/fglurk chatlearning off").withStyle(net.minecraft.network.chat.Style.EMPTY
                        .withColor(ChatFormatting.AQUA).withUnderlined(true)
                        .withClickEvent(new net.minecraft.network.chat.ClickEvent(
                                net.minecraft.network.chat.ClickEvent.Action.RUN_COMMAND, "/fglurk chatlearning off"))
                        .withHoverEvent(new net.minecraft.network.chat.HoverEvent(net.minecraft.network.chat.HoverEvent.Action.SHOW_TEXT,
                                Component.literal("Click to opt out"))))));
        return lines;
    }

    /** Tell every player once that voice snippets exist and are strictly opt-in. */
    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        MixinHealth.tellOp(player); // an op is told once if another mod kept part of the mod out (weaker armour...)
        sendAlwaysFog(player);
        VoiceConsent.touch(player.getUUID(), System.currentTimeMillis());
        if (com.foglurker.world.WorldSetup.dormant()) {
            return; // (the world is not set up yet: the notices come at their next join, once it is)
        }
        chatNotice(player);
        if (!VoiceBridge.isActive() || !FogLurkerConfig.COMMON.showVoiceNoticeOnJoin.get()
                || !VoiceConsent.isReadable() // cannot tell whether they opted in: try at the next join
                || VoiceConsent.isOptedIn(player.getUUID())) {
            return;
        }
        if (FogLurkerSavedData.get(player.server).markVoiceNoticeShown(player.getUUID())) {
            player.sendSystemMessage(Component.literal("[Fog Lurker] ").withStyle(ChatFormatting.DARK_GRAY)
                    .append(Component.literal("This world can save short snippets of your voice for its horror creature, "
                            + "but only if you opt in. Read the terms: ").withStyle(ChatFormatting.GRAY))
                    .append(FogLurkerCommands.termsLink()));
        }
    }
}
