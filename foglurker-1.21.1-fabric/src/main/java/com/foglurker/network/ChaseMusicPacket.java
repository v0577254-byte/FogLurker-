package com.foglurker.network;

import com.foglurker.FogLurkerMod;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Starts (fading in) or stops (fading out) the enraged chase music, for the one player being chased only. */
public record ChaseMusicPacket(boolean play) implements CustomPacketPayload {
    public static final Type<ChaseMusicPacket> TYPE = new Type<>(FogLurkerMod.id("chase_music"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ChaseMusicPacket> CODEC =
            CustomPacketPayload.codec(ChaseMusicPacket::write, ChaseMusicPacket::read);

    private void write(FriendlyByteBuf buf) {
        buf.writeBoolean(play);
    }

    private static ChaseMusicPacket read(FriendlyByteBuf buf) {
        return new ChaseMusicPacket(buf.readBoolean());
    }

    @Override
    public Type<ChaseMusicPacket> type() {
        return TYPE;
    }
}
