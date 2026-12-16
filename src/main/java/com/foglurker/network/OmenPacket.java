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
    /** Footprints in the snow: {@code positions} is the trail (see world/FootprintTrails), shown for {@code ticks}. */
    public static final byte FOOTPRINTS = 2;
    /** A frozen figure standing still at {@code positions[0]} for at most {@code ticks}. */
    public static final byte FROZEN = 3;
    /** A decorated tree far off at {@code positions[0]} (its foot), for at most {@code ticks}. */
    public static final byte TREE = 4;
    /** Candles near them flicker and go out for {@code ticks} (on their screen only). */
    public static final byte CANDLES = 5;
    /** The wrong reflection on the water strip {@code positions} = [far end, near end], for {@code ticks}. */
    public static final byte REFLECTION = 6;
    /** After the Crucifix's scene: banished (golden, clearer) or broke free (darker), for at most {@code ticks}. */
    public static final byte DIVINE = 7;
    public static final byte FAILED = 8;
    /** The Crucifix is used up: it flies up and spins in front of them, as a Totem of Undying does (their screen only). */
    public static final byte CRUCIFIX_POP = 9;

    /** @param abandoned the one found in churches (its old look spins up), else the crafted one */
    public static OmenPacket crucifixPop(boolean abandoned) {
        return new OmenPacket(CRUCIFIX_POP, abandoned ? 1 : 0, new long[0]);
    }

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

    public static OmenPacket candles(int ticks) {
        return new OmenPacket(CANDLES, ticks, new long[0]);
    }

    public static OmenPacket reflection(int ticks, long[] strip) {
        return new OmenPacket(REFLECTION, ticks, strip);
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
