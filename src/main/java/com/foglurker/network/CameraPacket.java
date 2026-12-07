package com.foglurker.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Client to server: whether the player is looking through their own eyes (first person) or in a third-person view. */
public record CameraPacket(boolean firstPerson) {

    public void encode(FriendlyByteBuf buf) {
        buf.writeBoolean(firstPerson);
    }

    public static CameraPacket decode(FriendlyByteBuf buf) {
        return new CameraPacket(buf.readBoolean());
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        var sender = ctx.get().getSender();
        if (sender != null) {
            com.foglurker.world.CameraModes.set(sender.getUUID(), firstPerson);
        }
        ctx.get().setPacketHandled(true);
    }
}
