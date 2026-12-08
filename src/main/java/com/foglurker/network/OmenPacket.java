package com.foglurker.network;

import com.foglurker.client.ClientOmens;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * The quieter hauntings that only happen on your screen (server to client): {@link #FAKE_SAVE} the black "Saving
 * world..." screen for {@code ticks}; {@link #WINDOWS} its face in the first of these windows you look at, for the next
 * {@code ticks}.
 */
public record OmenPacket(byte kind, int ticks, long[] positions) {
    public static final byte FAKE_SAVE = 0;
    public static final byte WINDOWS = 1;

    public static OmenPacket fakeSave(int ticks) {
        return new OmenPacket(FAKE_SAVE, ticks, new long[0]);
    }

    public static OmenPacket windows(int ticks, long[] windows) {
        return new OmenPacket(WINDOWS, ticks, windows);
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeByte(kind);
        buf.writeVarInt(ticks);
        buf.writeLongArray(positions);
    }

    public static OmenPacket decode(FriendlyByteBuf buf) {
        return new OmenPacket(buf.readByte(), buf.readVarInt(), buf.readLongArray(null, 64));
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientOmens.handle(kind, ticks, positions));
        ctx.get().setPacketHandled(true);
    }
}
