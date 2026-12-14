package com.foglurker.network;

import com.foglurker.FogLurkerMod;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * The quieter hauntings that only happen on your screen (server to client): {@link #FAKE_SAVE} the black "Saving
 * world..." screen for {@code ticks}; {@link #WINDOWS} its face in the first of these windows you look at, for the next
 * {@code ticks}.
 */
public record OmenPacket(byte kind, int ticks, long[] positions) implements CustomPacketPayload {
    public static final byte FAKE_SAVE = 0;
    public static final byte WINDOWS = 1;
    /** Footprints in the snow: {@code positions} is the trail (see world/FootprintTrails), shown for {@code ticks}. */
    public static final byte FOOTPRINTS = 2;
    /** A frozen figure standing still at {@code positions[0]} for at most {@code ticks}. */
    public static final byte FROZEN = 3;
    public static final Type<OmenPacket> TYPE = new Type<>(FogLurkerMod.id("omen"));
    /** A decorated tree far off at {@code positions[0]} (its foot), for at most {@code ticks}. */
    public static final byte TREE = 4;
    public static final StreamCodec<RegistryFriendlyByteBuf, OmenPacket> CODEC =
            CustomPacketPayload.codec(OmenPacket::write, OmenPacket::read);

    public static OmenPacket fakeSave(int ticks) {
        return new OmenPacket(FAKE_SAVE, ticks, new long[0]);
    }

    public static OmenPacket windows(int ticks, long[] windows) {
        return new OmenPacket(WINDOWS, ticks, windows);
    }

    public static OmenPacket footprints(int ticks, long[] trail) {
        return new OmenPacket(FOOTPRINTS, ticks, trail);
    }

    public static OmenPacket frozen(int ticks, long pos) {
        return new OmenPacket(FROZEN, ticks, new long[]{pos});
    }

    public static OmenPacket tree(int ticks, long pos) {
        return new OmenPacket(TREE, ticks, new long[]{pos});
    }

    private void write(FriendlyByteBuf buf) {
        buf.writeByte(kind);
        buf.writeVarInt(ticks);
        buf.writeVarInt(positions.length);
        for (long pos : positions) {
            buf.writeLong(pos);
        }
    }

    private static OmenPacket read(FriendlyByteBuf buf) {
        byte kind = buf.readByte();
        int ticks = buf.readVarInt();
        int n = buf.readVarInt();
        if (n < 0 || n > 64) {
            throw new IllegalArgumentException("too many windows: " + n);
        }
        long[] positions = new long[n];
        for (int i = 0; i < n; i++) {
            positions[i] = buf.readLong();
        }
        return new OmenPacket(kind, ticks, positions);
    }

    @Override
    public Type<OmenPacket> type() {
        return TYPE;
    }
}
