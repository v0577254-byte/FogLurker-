package com.foglurker.network;

import com.foglurker.util.Loader;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Everything the server tells a client. Each payload has its own id (a name, not a number), and the channel is
 * optional: a client or server without the mod can still connect; Loader.canSend is checked before sending, so a
 * game that does not know a payload never gets it.
 */
public final class ModNetwork {
    private ModNetwork() {
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar r = event.registrar("1").optional();
        // (The client handlers live in client.ClientPackets: only a client ever runs them.)
        r.playToClient(FogPacket.TYPE, FogPacket.CODEC, (p, ctx) -> com.foglurker.client.ClientPackets.fog(p));
        r.playToClient(ScarePacket.TYPE, ScarePacket.CODEC, (p, ctx) -> com.foglurker.client.ClientPackets.scare(p));
        r.playToClient(ApparitionPacket.TYPE, ApparitionPacket.CODEC, (p, ctx) -> com.foglurker.client.ClientPackets.apparition());
        r.playToClient(AlwaysFogPacket.TYPE, AlwaysFogPacket.CODEC, (p, ctx) -> com.foglurker.client.ClientPackets.alwaysFog(p));
        r.playToClient(SleepVisionPacket.TYPE, SleepVisionPacket.CODEC, (p, ctx) -> com.foglurker.client.ClientPackets.sleepVision(p));
        // /foglurker debugeverything (a dev tool, off unless the config turns it on)
        r.playToClient(DebugPacket.TYPE, DebugPacket.CODEC, (p, ctx) -> com.foglurker.client.ClientPackets.debug());
        r.playToClient(FogSurgePacket.TYPE, FogSurgePacket.CODEC, (p, ctx) -> com.foglurker.client.ClientPackets.fogSurge(p));
        r.playToClient(UnderBedPacket.TYPE, UnderBedPacket.CODEC, (p, ctx) -> com.foglurker.client.ClientPackets.underBed(p));
        r.playToClient(OmenPacket.TYPE, OmenPacket.CODEC, (p, ctx) -> com.foglurker.client.ClientPackets.omen(p));
        r.playToClient(ChaseMusicPacket.TYPE, ChaseMusicPacket.CODEC, (p, ctx) -> com.foglurker.client.ClientPackets.chaseMusic(p));
        // Client to server: which view they are in (only looking at it through your own eyes counts).
        r.playToServer(CameraPacket.TYPE, CameraPacket.CODEC,
                (p, ctx) -> com.foglurker.world.CameraModes.set(ctx.player().getUUID(), p.firstPerson()));
    }

    public static void send(ServerPlayer player, CustomPacketPayload msg) {
        if (Loader.canSend(player, msg.type())) {
            PacketDistributor.sendToPlayer(player, msg);
        }
    }
}
