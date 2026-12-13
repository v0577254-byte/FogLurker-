package com.foglurker.network;

import com.foglurker.FogLurkerMod;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class ModNetwork {
    /**
     * Both sides must match. Bump it whenever a packet is added, removed, renumbered or changes what it carries.
     * 10: fixed packet ids; /foglurker debugeverything became a dev tool behind a config flag.
     * 11: the enraged chase music (ChaseMusicPacket).
     */
    private static final String VERSION = "11";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            FogLurkerMod.id("main"), () -> VERSION, VERSION::equals, VERSION::equals);

    private ModNetwork() {
    }

    /*
     * Every packet has a fixed id. Never reuse or renumber one: a client and a server that number them differently
     * misread each other's packets (that is what VERSION protects against). A packet that is removed leaves a gap.
     */
    private static final int FOG = 0;
    private static final int SCARE = 1;
    private static final int APPARITION = 2;
    private static final int ALWAYS_FOG = 3;
    private static final int SLEEP_VISION = 4;
    private static final int DEBUG = 5;
    private static final int FOG_SURGE = 6;
    private static final int UNDER_BED = 7;
    private static final int CAMERA = 8;
    private static final int OMEN = 9;
    private static final int CHASE_MUSIC = 10;

    public static void register() {
        CHANNEL.messageBuilder(FogPacket.class, FOG, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(FogPacket::encode)
                .decoder(FogPacket::decode)
                .consumerMainThread(FogPacket::handle)
                .add();
        CHANNEL.messageBuilder(ScarePacket.class, SCARE, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(ScarePacket::encode)
                .decoder(ScarePacket::decode)
                .consumerMainThread(ScarePacket::handle)
                .add();
        CHANNEL.messageBuilder(ApparitionPacket.class, APPARITION, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(ApparitionPacket::encode)
                .decoder(ApparitionPacket::decode)
                .consumerMainThread(ApparitionPacket::handle)
                .add();
        CHANNEL.messageBuilder(AlwaysFogPacket.class, ALWAYS_FOG, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(AlwaysFogPacket::encode)
                .decoder(AlwaysFogPacket::decode)
                .consumerMainThread(AlwaysFogPacket::handle)
                .add();
        CHANNEL.messageBuilder(SleepVisionPacket.class, SLEEP_VISION, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(SleepVisionPacket::encode)
                .decoder(SleepVisionPacket::decode)
                .consumerMainThread(SleepVisionPacket::handle)
                .add();
        // /foglurker debugeverything (a dev tool, off unless the config turns it on)
        CHANNEL.messageBuilder(DebugPacket.class, DEBUG, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(DebugPacket::encode)
                .decoder(DebugPacket::decode)
                .consumerMainThread(DebugPacket::handle)
                .add();
        CHANNEL.messageBuilder(FogSurgePacket.class, FOG_SURGE, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(FogSurgePacket::encode)
                .decoder(FogSurgePacket::decode)
                .consumerMainThread(FogSurgePacket::handle)
                .add();
        CHANNEL.messageBuilder(UnderBedPacket.class, UNDER_BED, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(UnderBedPacket::encode)
                .decoder(UnderBedPacket::decode)
                .consumerMainThread(UnderBedPacket::handle)
                .add();
        CHANNEL.messageBuilder(CameraPacket.class, CAMERA, NetworkDirection.PLAY_TO_SERVER)
                .encoder(CameraPacket::encode)
                .decoder(CameraPacket::decode)
                .consumerMainThread(CameraPacket::handle)
                .add();
        CHANNEL.messageBuilder(OmenPacket.class, OMEN, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(OmenPacket::encode)
                .decoder(OmenPacket::decode)
                .consumerMainThread(OmenPacket::handle)
                .add();
        CHANNEL.messageBuilder(ChaseMusicPacket.class, CHASE_MUSIC, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(ChaseMusicPacket::encode)
                .decoder(ChaseMusicPacket::decode)
                .consumerMainThread(ChaseMusicPacket::handle)
                .add();
    }

    public static void send(ServerPlayer player, Object msg) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), msg);
    }
}
