package com.foglurker.client;

import com.foglurker.network.AlwaysFogPacket;
import com.foglurker.network.ChaseMusicPacket;
import com.foglurker.network.FogPacket;
import com.foglurker.network.FogSurgePacket;
import com.foglurker.network.OmenPacket;
import com.foglurker.network.ScarePacket;
import com.foglurker.network.SleepVisionPacket;
import com.foglurker.network.UnderBedPacket;

/**
 * What the server sends, on the client (NeoForge runs these on the client thread). Only reached from the handlers
 * registered in ModNetwork, which a dedicated server never calls, so this client-only class is never loaded there.
 */
public final class ClientPackets {
    private ClientPackets() {
    }

    public static void fog(FogPacket p) {
        ClientEffects.setFogTarget(p.intensity(), p.beatGap());
    }

    public static void scare(ScarePacket p) {
        ClientEffects.scare(p.durationTicks(), p.face());
    }

    public static void apparition() {
        Apparitions.spawn();
    }

    public static void alwaysFog(AlwaysFogPacket p) {
        ClientEffects.setAlwaysFog(p.level());
    }

    public static void sleepVision(SleepVisionPacket p) {
        SleepVision.show(p.picture(), p.words());
    }

    public static void debug() {
        ClientDebug.run();
    }

    public static void fogSurge(FogSurgePacket p) {
        ClientEffects.fogSurge(p.holdTicks());
    }

    public static void omen(OmenPacket p) {
        ClientOmens.handle(p.kind(), p.ticks(), p.positions());
    }

    public static void chaseMusic(ChaseMusicPacket p) {
        ChaseMusic.set(p.play());
    }

    public static void underBed(UnderBedPacket p) {
        UnderBed.show(p.ticks());
    }
}
