package com.foglurker.util;

import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.level.BlockEvent;

import java.nio.file.Path;

/** The few loader calls the shared game code makes, NeoForge's way (the Fabric build calls Fabric directly). */
public final class Loader {
    private Loader() {
    }

    public static boolean isFakePlayer(Entity e) {
        return e instanceof FakePlayer;
    }

    /** Their game has the mod and knows this packet (a vanilla client, or an older Fog Lurker, does not). */
    public static boolean canSend(ServerPlayer p, CustomPacketPayload.Type<?> type) {
        return !(p instanceof FakePlayer) && p.connection != null && p.connection.hasChannel(type); // (a fake player's has no channel)
    }

    public static boolean isModLoaded(String id) {
        return ModList.get() != null && ModList.get().isLoaded(id);
    }

    public static Path gameDir() {
        return FMLPaths.GAMEDIR.get();
    }

    public static Path configDir() {
        return FMLPaths.CONFIGDIR.get();
    }

    /** Whether this file is in the mod's own jar (or dev resources). */
    public static boolean modHasFile(String modId, String path) {
        var info = ModList.get().getModFileById(modId);
        return info != null && java.nio.file.Files.exists(info.getFile().findResource(path));
    }

    /**
     * The block-break check a player would cause, from a fake player (which claim and protection mods keep out of
     * their claims): false when anything refuses it.
     */
    public static boolean mayBreak(ServerLevel level, BlockPos pos, BlockState state) {
        FakePlayer fake = FakePlayerFactory.getMinecraft(level);
        return !NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, pos, state, fake)).isCanceled();
    }
}
