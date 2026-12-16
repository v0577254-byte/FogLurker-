package com.foglurker.network;

import com.foglurker.FogLurkerMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Whether the player is looking through their own eyes (first person) or in a third-person view. (Client to server.) */
public record CameraPacket(boolean firstPerson) implements CustomPacketPayload {
    public static final Type<CameraPacket> TYPE = new Type<>(FogLurkerMod.id("camera"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CameraPacket> CODEC =
            StreamCodec.composite(ByteBufCodecs.BOOL, CameraPacket::firstPerson, CameraPacket::new);

    @Override
    public Type<CameraPacket> type() {
        return TYPE;
    }
}
