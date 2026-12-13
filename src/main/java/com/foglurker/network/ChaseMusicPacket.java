package com.foglurker.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Starts (fading in) or stops (fading out) the enraged chase music, for the one player being chased only. */
public record ChaseMusicPacket(boolean play) {

    public void encode(FriendlyByteBuf buf) {
        buf.writeBoolean(play);
    }

    public static ChaseMusicPacket decode(FriendlyByteBuf buf) {
        return new ChaseMusicPacket(buf.readBoolean());
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.foglurker.client.ChaseMusic.set(play));
        ctx.get().setPacketHandled(true);
    }
}
