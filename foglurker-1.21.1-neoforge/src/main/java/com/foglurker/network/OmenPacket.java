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
    /** Candles near them flicker and go out for {@code ticks} (on their screen only). */
    public static final byte CANDLES = 5;
    /** The wrong reflection on the water strip {@code positions} = [far end, near end], for {@code ticks}. */
    public static final byte REFLECTION = 6;
    /** After the Crucifix's scene: banished (golden, clearer) or broke free (darker), for at most {@code ticks}. */
    public static final byte DIVINE = 7;
    public static final byte FAILED = 8;
    /** The Crucifix is used up: it flies up and spins in front of them, as a Totem of Undying does (their screen only). */
    public static final byte CRUCIFIX_POP = 9;

    // Hallucinations (see brain/Visions and client/Hallucinations): drawn on one player's game only.
    /** A shadow standing still: {pos}. */
    public static final byte SHADOW = 10;
    /** An animal that is gone when you look back: {pos, which (0 cow, 1 sheep, 2 pig, 3 chicken)}. */
    public static final byte ANIMAL = 11;
    /** Footsteps that follow yours and stop when you stop (no positions). */
    public static final byte STEPS = 12;
    /** A building far off that is not there: {pos, which, facing}. */
    public static final byte STRUCTURE = 13;
    /** A second shadow trailing yours (no positions). */
    public static final byte SECOND_SHADOW = 14;
    /** Its true form, for a moment: {pos}. */
    public static final byte GLIMPSE = 15;
    /** A friend who is away, standing far off: {pos, uuid most, uuid least, name (two longs)}. */
    public static final byte FRIEND = 16;

    public static OmenPacket vision(byte kind, int ticks, long... data) {
        return new OmenPacket(kind, ticks, data);
    }

    /** A player name (at most 16 characters, [A-Za-z0-9_]) packed into two longs (zeros past the end). */
    public static long[] packName(String name) {
        byte[] b = name.getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        long[] out = new long[2];
        for (int i = 0; i < Math.min(16, b.length); i++) {
            out[i / 8] |= (b[i] & 0xFFL) << (8 * (i % 8));
        }
        return out;
    }

    public static String unpackName(long a, long b) {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < 16; i++) {
            int c = (int) (((i < 8 ? a : b) >>> (8 * (i % 8))) & 0xFF);
            if (c == 0) {
                break;
            }
            if (Character.isLetterOrDigit(c) || c == '_') {
                s.append((char) c);
            }
        }
        return s.toString();
    }

    /** @param abandoned the one found in churches (its old look spins up), else the crafted one */
    public static OmenPacket crucifixPop(boolean abandoned) {
        return new OmenPacket(CRUCIFIX_POP, abandoned ? 1 : 0, new long[0]);
    }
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

    public static OmenPacket candles(int ticks) {
        return new OmenPacket(CANDLES, ticks, new long[0]);
    }

    public static OmenPacket reflection(int ticks, long[] strip) {
        return new OmenPacket(REFLECTION, ticks, strip);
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
