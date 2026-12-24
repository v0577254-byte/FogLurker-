package com.foglurker.client;

import com.foglurker.FogLurkerMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.multiplayer.ServerData;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Set;

/**
 * The warning on a multiplayer server: a server's world is never created here, so the first time a player joins a
 * server that runs Fog Lurker, the warning shows as soon as they are in. "Continue" remembers that server (only a
 * hash of its address, in config/foglurker-warned-servers.txt); "Leave" disconnects at once, and it shows again
 * next time.
 */
final class ServerWarnings {
    private static final String FILE = "foglurker-warned-servers.txt";
    private static Set<String> warned;
    /** The file was there but could not be read: never written over then (it would lose the servers in it). */
    private static boolean loadFailed;
    /** The server already checked this connection (so Continue is not followed by a second warning). */
    private static String checkedFor;
    /** The address last hashed, and its hash (worked out once per server, not every tick). */
    private static String lastAddress;
    private static String lastKey;

    private ServerWarnings() {
    }

    static void tick(Minecraft mc) {
        if (mc.level == null || mc.player == null) {
            checkedFor = null;
            return;
        }
        ServerData server = mc.getCurrentServer();
        if (server == null || mc.isLocalServer() || mc.screen != null || mc.getConnection() == null
                || !net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.canSend(com.foglurker.network.CameraPacket.TYPE)) {
            return; // singleplayer (warned on Create New World), still loading, or a server without the mod
        }
        if (!server.ip.equals(lastAddress)) {
            lastAddress = server.ip;
            lastKey = hash(server.ip);
        }
        String key = lastKey;
        if (key.equals(checkedFor)) {
            return;
        }
        checkedFor = key;
        if (load().contains(key)) {
            return;
        }
        mc.setScreen(new WarningScreen(() -> {
            remember(key);
            mc.setScreen(null);
        }, () -> leave(mc)));
    }

    /** Off the server, as the pause menu's Disconnect does. */
    private static void leave(Minecraft mc) {
        if (mc.level != null) {
            mc.level.disconnect();
        }
        mc.disconnect();
        mc.setScreen(new JoinMultiplayerScreen(new TitleScreen()));
    }

    private static Path file() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("config").resolve(FILE);
    }

    private static Set<String> load() {
        if (warned == null) {
            warned = new HashSet<>();
            try {
                Path f = file();
                if (Files.isRegularFile(f)) {
                    // (Read byte for byte: a hand edit in another encoding only spoils its own lines, never the rest.)
                    for (String line : new String(Files.readAllBytes(f), StandardCharsets.ISO_8859_1).split("\\R")) {
                        line = line.trim();
                        if (line.matches("[0-9a-f]{64}")) {
                            warned.add(line);
                        }
                    }
                }
            } catch (IOException | RuntimeException e) {
                loadFailed = true;
                FogLurkerMod.LOGGER.warn("Fog Lurker: could not read {} ({}); the warning may show again", FILE, e.toString());
            }
        }
        return warned;
    }

    private static void remember(String key) {
        if (loadFailed) {
            // (The file could not be read before: read it again now, so what is in it is kept, then add this one.)
            Set<String> seen = warned;
            warned = null;
            loadFailed = false;
            load().addAll(seen);
        }
        if (load().add(key) && !loadFailed) {
            try {
                Path f = file();
                Files.createDirectories(f.getParent());
                Files.writeString(f, String.join("\n", warned) + "\n", StandardCharsets.UTF_8);
            } catch (IOException | RuntimeException e) {
                FogLurkerMod.LOGGER.warn("Fog Lurker: could not save {} ({})", FILE, e.toString());
            }
        }
    }

    /** SHA-256 of the address as typed (lower case, trimmed): the file never holds a server's address. */
    static String hash(String address) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(("foglurker:" + address.trim().toLowerCase(Locale.ROOT))
                    .getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(d);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
