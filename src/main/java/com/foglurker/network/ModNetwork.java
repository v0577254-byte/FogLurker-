package com.foglurker.network;

import com.foglurker.FogLurkerMod;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class ModNetwork {
    /** 5: the sleep paralysis picture and the server's always-there fog (1.3.x). Both sides must match. */
    private static final String VERSION = "9"; // 9: the quieter hauntings (2.3.0)
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            FogLurkerMod.id("main"), () -> VERSION, VERSION::equals, VERSION::equals);

    private ModNetwork() {
    }

    public static void register() {
        int id = 0;
        CHANNEL.messageBuilder(FogPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(FogPacket::encode)
                .decoder(FogPacket::decode)
                .consumerMainThread(FogPacket::handle)
                .add();
        CHANNEL.messageBuilder(ScarePacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(ScarePacket::encode)
                .decoder(ScarePacket::decode)
                .consumerMainThread(ScarePacket::handle)
                .add();
        CHANNEL.messageBuilder(ApparitionPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(ApparitionPacket::encode)
                .decoder(ApparitionPacket::decode)
                .consumerMainThread(ApparitionPacket::handle)
                .add();
        CHANNEL.messageBuilder(AlwaysFogPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(AlwaysFogPacket::encode)
                .decoder(AlwaysFogPacket::decode)
                .consumerMainThread(AlwaysFogPacket::handle)
                .add();
        CHANNEL.messageBuilder(SleepVisionPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(SleepVisionPacket::encode)
                .decoder(SleepVisionPacket::decode)
                .consumerMainThread(SleepVisionPacket::handle)
                .add();
        // TEMPORARY: /foglurker debugeverything (remove before release)
        CHANNEL.messageBuilder(DebugPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(DebugPacket::encode)
                .decoder(DebugPacket::decode)
                .consumerMainThread(DebugPacket::handle)
                .add();
        CHANNEL.messageBuilder(FogSurgePacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(FogSurgePacket::encode)
                .decoder(FogSurgePacket::decode)
                .consumerMainThread(FogSurgePacket::handle)
                .add();
        CHANNEL.messageBuilder(UnderBedPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(UnderBedPacket::encode)
                .decoder(UnderBedPacket::decode)
                .consumerMainThread(UnderBedPacket::handle)
                .add();
        CHANNEL.messageBuilder(CameraPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(CameraPacket::encode)
                .decoder(CameraPacket::decode)
                .consumerMainThread(CameraPacket::handle)
                .add();
        CHANNEL.messageBuilder(OmenPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(OmenPacket::encode)
                .decoder(OmenPacket::decode)
                .consumerMainThread(OmenPacket::handle)
                .add();
    }

    public static void send(ServerPlayer player, Object msg) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), msg);
    }
}
