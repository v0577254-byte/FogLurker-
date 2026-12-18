package com.foglurker.test;

import com.foglurker.FogLurkerMod;
import com.foglurker.brain.LurkerBrain;
import com.foglurker.brain.LurkerDirector;
import com.foglurker.chat.ChatStyle;
import com.foglurker.chat.MimicChat;
import com.foglurker.config.LurkerDifficulty;
import com.foglurker.entity.Disguise;
import com.foglurker.entity.FogLurkerEntity;
import com.foglurker.security.ApiKeyStore;
import com.foglurker.security.SecureStorage;
import com.foglurker.voice.SnippetStore;
import com.foglurker.voice.VoiceConsent;
import com.foglurker.world.FogLurkerSavedData;
import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelOutboundHandlerAdapter;
import io.netty.channel.ChannelPromise;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.commands.CommandSourceStack;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/** Run with: ./gradlew runGameTestServer */
public final class FogLurkerGameTests implements FabricGameTest {
    public FogLurkerGameTests() {
    }

    /** Logs the full stack trace of anything a test throws, then rethrows it so the test still fails. */
    private static void logged(GameTestHelper h, ThrowingRunnable body) {
        try {
            body.run();
        } catch (GameTestAssertException e) {
            throw e;
        } catch (Throwable t) {
            FogLurkerMod.LOGGER.error("Fog Lurker game test crashed", t);
            throw new GameTestAssertException(t.toString());
        }
    }

    @FunctionalInterface
    private interface ThrowingRunnable {
        void run() throws Exception;
    }

    /** Saved entity data, as the game would read it back. */
    private static net.minecraft.nbt.CompoundTag valueInput(ServerLevel level, net.minecraft.nbt.CompoundTag tag) {
        return tag;
    }

    /** The attack damage an item adds in the main hand. */
    private static double attackBonus(ItemStack stack) {
        double[] sum = {0};
        stack.forEachModifier(EquipmentSlot.MAINHAND, (attr, mod) -> {
            if (attr.is(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE)) {
                sum[0] += mod.amount();
            }
        });
        return sum[0];
    }

    private static void check(boolean ok, String message) {
        if (!ok) {
            throw new GameTestAssertException(message);
        }
    }

    private static int playerCounter;
    /** The system chat lines each test player was sent (by name), for the tests that check who saw what. */
    private static final java.util.Map<String, List<net.minecraft.network.chat.Component>> SYSTEM_CHAT =
            new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * A logged-in survival player with a real (discarding) network channel. Forge 1.20.1's own
     * GameTestHelper.makeMockServerPlayerInLevel() crashes because its connection has no channel.
     */
    private static ServerPlayer player(GameTestHelper h, double x, double z) {
        LurkerDirector.naturalSpawnsPaused = true; // tests spawn what they need themselves
        // (A config value a test flipped off and on again can be saved in the wrong order and come back off on the
        // next run: every test starts with them on.)
        if (!com.foglurker.config.FogLurkerConfig.COMMON.hauntings.get()) {
            com.foglurker.config.FogLurkerConfig.COMMON.hauntings.set(true);
        }
        if (!com.foglurker.config.FogLurkerConfig.COMMON.jumpscares.get()) {
            com.foglurker.config.FogLurkerConfig.COMMON.jumpscares.set(true);
        }
        ServerLevel level = h.getLevel();
        var cookie = net.minecraft.server.network.CommonListenerCookie.createInitial(
                new GameProfile(UUID.randomUUID(), "fogtest" + (++playerCounter)), false);
        ServerPlayer p = new ServerPlayer(level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        String name = cookie.gameProfile().getName();
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        EmbeddedChannel channel = new EmbeddedChannel(connection);
        channel.pipeline().addFirst("discard", new ChannelOutboundHandlerAdapter() {
            @Override
            public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) {
                if (msg instanceof net.minecraft.network.protocol.game.ClientboundSystemChatPacket chat) {
                    SYSTEM_CHAT.computeIfAbsent(name, k -> new ArrayList<>()).add(chat.content());
                }
                ReferenceCountUtil.release(msg);
                promise.setSuccess();
            }
        });
        level.getServer().getPlayerList().placeNewPlayer(connection, p, cookie);
        p.setGameMode(GameType.SURVIVAL); // game-test worlds default to creative
        p.teleportTo(level, h.absoluteVec(new Vec3(x, 0, z)).x, h.absoluteVec(new Vec3(x, 0, z)).y,
                h.absoluteVec(new Vec3(x, 0, z)).z, java.util.Set.of(), 0F, 0F);
        // A real player's moves keep the chunks around them running; a mock player never ticks, so tell the
        // chunk map ourselves. Otherwise a creature that appears on the far side of the field sits frozen
        // in a chunk outside the world-spawn area.
        level.getChunkSource().move(p);
        // ...and keep the chunks around them running, for tests that do not build their own field.
        int cx = p.getBlockX() >> 4;
        int cz = p.getBlockZ() >> 4;
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                level.setChunkForced(cx + dx, cz + dz, true);
            }
        }
        // (They had the guide book already: it never turns up in an inventory a test looks at.)
        FogLurkerSavedData.get(level.getServer()).profile(p.getUUID()).omens.guideGiven = true;
        return p;
    }

    /**
     * The test world has real terrain and pits dug for other tests. Behaviour tests flatten a field
     * around the player so they test the creature, not the scenery.
     */
    /** A written book called "Haunted Book" with an opener, two to four middle pages and a last page. */
    private static void checkHauntedBook(ItemStack book, String where) {
        check(book.is(Items.WRITTEN_BOOK), "no written book " + where + ": " + book);
        var content = book.get(net.minecraft.core.component.DataComponents.WRITTEN_BOOK_CONTENT);
        check(content != null && content.title().raw().equals(com.foglurker.brain.Hauntings.BOOK_TITLE)
                && book.getHoverName().getString().equals(com.foglurker.brain.Hauntings.BOOK_TITLE), "the book " + where + " is not a Haunted Book");
        int pages = content.pages().size();
        check(pages >= 4 && pages <= 6, "the book " + where + " has " + pages + " pages");
        check(!content.author().isEmpty(), "the book " + where + " has no author");
    }

    private static void flatten(GameTestHelper h, int radius) {
        // The test world is ordinary generated terrain and the tests run deep underground, so a fresh
        // world brings its own caves, aquifers, lava and gravel. Carve a sealed room (stone walls, ceiling
        // and sub-floor) so nothing can flow or fall into the field while a test runs.
        int r = Math.max(radius, 24); // room for spawn spots 15+ blocks away
        ServerLevel level = h.getLevel();
        net.minecraft.core.BlockPos c = h.absolutePos(net.minecraft.core.BlockPos.ZERO);
        var grass = net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState();
        var dirt = net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState();
        var air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        var stone = net.minecraft.world.level.block.Blocks.STONE.defaultBlockState();
        for (int x = -r - 1; x <= r + 1; x++) {
            for (int z = -r - 1; z <= r + 1; z++) {
                boolean wall = Math.abs(x) == r + 1 || Math.abs(z) == r + 1;
                level.setBlock(c.offset(x, -3, z), stone, 2);
                level.setBlock(c.offset(x, -2, z), wall ? stone : dirt, 2);
                level.setBlock(c.offset(x, -1, z), wall ? stone : grass, 2);
                for (int y = 0; y < 20; y++) {
                    level.setBlock(c.offset(x, y, z), wall ? stone : air, 2);
                }
                level.setBlock(c.offset(x, 20, z), stone, 2);
            }
        }
        // Keep the whole field running like chunks next to a real player (mock players do not load chunks).
        for (int cx = (c.getX() - r - 1) >> 4; cx <= (c.getX() + r + 1) >> 4; cx++) {
            for (int cz = (c.getZ() - r - 1) >> 4; cz <= (c.getZ() + r + 1) >> 4; cz++) {
                level.setChunkForced(cx, cz, true);
            }
        }
        // Anything that fell or flowed in before the walls went up.
        for (var e : level.getEntitiesOfClass(net.minecraft.world.entity.item.FallingBlockEntity.class,
                new net.minecraft.world.phys.AABB(c).inflate(r + 2, 24, r + 2))) {
            e.discard();
        }
    }

    /**
     * The test world is persistent and its clock keeps running, so real zombies and creepers show
     * up at night and kill the test players. Make it noon, stop mob spawning and clear monsters.
     */
    private static void calm(MinecraftServer server) {
        ServerLevel level = server.overworld();
        level.setDayTime(6000);
        level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING).set(false, server);
        level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DAYLIGHT).set(false, server);
        List<net.minecraft.world.entity.Entity> everything = new ArrayList<>();
        level.getAllEntities().forEach(everything::add); // copy first: discarding while iterating corrupts the map
        for (net.minecraft.world.entity.Entity e : everything) {
            if (e instanceof net.minecraft.world.entity.monster.Enemy && !(e instanceof FogLurkerEntity)) {
                e.discard();
            }
        }
    }

    /** Leftover mock players from earlier tests would otherwise be picked as "friends" to copy. */
    private static void kickOtherPlayers(MinecraftServer server, ServerPlayer... keep) {
        calm(server);
        // Every batch runs in the same spot, so clear what earlier tests left behind: creatures still out
        // (a failed test never sends its own away), boats, dropped items and falling blocks.
        for (FogLurkerEntity l : LurkerDirector.active()) {
            l.discard();
        }
        List<net.minecraft.world.entity.Entity> leftovers = new ArrayList<>();
        server.overworld().getAllEntities().forEach(leftovers::add); // copy first: discarding while iterating corrupts the map
        for (net.minecraft.world.entity.Entity e : leftovers) {
            if (e instanceof FogLurkerEntity || e instanceof net.minecraft.world.entity.vehicle.Boat
                    || e instanceof net.minecraft.world.entity.item.ItemEntity
                    || e instanceof net.minecraft.world.entity.ExperienceOrb // (from animals a test killed)
                    || e instanceof net.minecraft.world.entity.item.FallingBlockEntity) {
                e.discard();
            }
        }
        List<ServerPlayer> all = new ArrayList<>(server.getPlayerList().getPlayers());
        for (ServerPlayer p : all) {
            if (Arrays.stream(keep).noneMatch(k -> k == p)) {
                server.getPlayerList().remove(p);
            }
        }
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "commands", timeoutTicks = 100)
    public void commandsAndModes(GameTestHelper h) {
        logged(h, () -> commandsAndModesImpl(h));
    }

    private static void commandsAndModesImpl(GameTestHelper h) throws Exception {
        MinecraftServer server = h.getLevel().getServer();
        CommandDispatcher<CommandSourceStack> d = server.getCommands().getDispatcher();
        for (String root : List.of("foglurker", "flurk", "fglurk")) {
            check(d.getRoot().getChild(root) != null, "/" + root + " is not registered");
        }
        CommandSourceStack console = server.createCommandSourceStack().withSuppressedOutput();
        FogLurkerSavedData data = FogLurkerSavedData.get(server);
        LurkerDifficulty before = data.difficulty();
        try {
        d.execute("foglurker difficulty deathwish", console);
        check(data.difficulty() == LurkerDifficulty.DEATHWISH, "difficulty command did not set deathwish");
        d.execute("foglurker difficulty very easy", console);
        check(data.difficulty() == LurkerDifficulty.VERY_EASY, "'very easy' was not understood");
        d.execute("foglurker difficulty", console);
        d.execute("foglurker gracetimer", console);
        d.execute("foglurker spawntimer", console);

        check(LurkerDifficulty.VERY_EASY.graceTicks() == 45 * 1200, "very easy grace must be 45 min");
        check(LurkerDifficulty.EASY.graceTicks() == 30 * 1200, "easy grace must be 30 min");
        check(LurkerDifficulty.MEDIUM.graceTicks() == 24000, "medium grace must be 20 min / one Minecraft day");
        check(LurkerDifficulty.HARD.graceTicks() == 10 * 1200, "hard grace must be 10 min");
        check(LurkerDifficulty.VERY_EASY.damagePerHit() == 2F, "very easy must deal 1 heart");
        check(LurkerDifficulty.EASY.damagePerHit() == 6F, "easy must deal 3 hearts");
        check(LurkerDifficulty.MEDIUM.damagePerHit() == 10F, "medium must deal 5 hearts");
        check(LurkerDifficulty.HARD.damagePerHit() == 12F, "hard must deal 6 hearts");
        check(LurkerDifficulty.DEATHWISH.isOneShot(), "deathwish must one-shot");
        check(Math.abs(LurkerDifficulty.MEDIUM.attackChance() - 1 / 3D) < 1e-9, "medium attacks 1/3 spawns");
        check(LurkerDifficulty.DEATHWISH.attackChance() == 0.75, "deathwish attacks 3/4 spawns");
        check(LurkerDifficulty.DEATHWISH.speedMultiplier() == 1.5, "deathwish is 50% faster");
        int[] cooldowns = {60, 50, 40, 35, 30}; // 3 s, 2.5 s, 2 s, 1.75 s, 1.5 s
        for (LurkerDifficulty m : LurkerDifficulty.values()) {
            check(m.attackCooldownTicks() == cooldowns[m.ordinal()], m + " has the wrong time between hits");
        }
        check(LurkerDifficulty.byId("medium") == LurkerDifficulty.MEDIUM, "byId");
        } finally {
            data.setDifficulty(before); // never leave later tests on Deathwish
        }
        h.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "disguises", timeoutTicks = 600)
    public void everyDisguiseSpawnsAndThinks(GameTestHelper h) {
        logged(h, () -> everyDisguiseSpawnsAndThinksImpl(h));
    }

    private static void everyDisguiseSpawnsAndThinksImpl(GameTestHelper h) throws Exception {
        ServerPlayer p = player(h, 1.5, 1.5);
        kickOtherPlayers(h.getLevel().getServer(), p);
        // Give the server a few seconds to load the chunks around the new player, as in real play.
        h.runAfterDelay(100, () -> logged(h, () -> spawnAll(h, p)));
    }

    private static void spawnAll(GameTestHelper h, ServerPlayer p) {
        List<FogLurkerEntity> spawned = new ArrayList<>();
        for (Disguise d : Disguise.values()) {
            FogLurkerEntity l = LurkerDirector.spawn(p, d, Boolean.FALSE);
            check(l != null && l.brain() != null, "could not spawn as " + d);
            check(l.getDisguise() == d, "expected disguise " + d + " but got " + l.getDisguise());
            check(Math.abs(l.getBbHeight() - d.dimensions().height()) < 0.01F, d + " has the wrong hitbox height");
            spawned.add(l);
        }
        FogLurkerEntity mimic = spawned.get(Disguise.PLAYER.ordinal());
        check(mimic.brain().encounter().mode() == LurkerBrain.Mode.DOPPELGANGER, "alone, a player disguise copies the target");
        check(p.getUUID().equals(mimic.getMimicUuid()), "doppelganger must wear the target's own skin");
        // Let them all think for 10 seconds; any exception in their AI fails the run.
        h.runAfterDelay(200, () -> {
            for (FogLurkerEntity l : spawned) {
                if (!l.isRemoved()) {
                    l.brain().vanish(false);
                }
            }
            // Its real shape takes a second to sink into the ground; everything else is gone at once.
            h.runAfterDelay(40, () -> {
                check(LurkerDirector.active().isEmpty(), "vanished creatures are still tracked");
                h.succeed();
            });
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "mimic", timeoutTicks = 1400)
    public void mimicWalksUpGreetsAndLures(GameTestHelper h) {
        logged(h, () -> mimicWalksUpGreetsAndLuresImpl(h));
    }

    private static void mimicWalksUpGreetsAndLuresImpl(GameTestHelper h) throws Exception {
        flatten(h, 44);
        ServerPlayer target = player(h, 1.5, 1.5);
        ServerPlayer friend = player(h, 121.5, 1.5); // "went to get wood"
        kickOtherPlayers(h.getLevel().getServer(), target, friend);
        h.runAfterDelay(100, () -> logged(h, () -> startMimic(h, target, friend)));
    }

    private static void startMimic(GameTestHelper h, ServerPlayer target, ServerPlayer friend) {
        FogLurkerEntity l = LurkerDirector.spawn(target, Disguise.PLAYER, Boolean.FALSE);
        check(l != null && l.brain() != null, "mimic did not spawn");
        check(l.brain().encounter().mode() == LurkerBrain.Mode.MIMIC, "with a friend online it must mimic the friend");
        check(friend.getUUID().equals(l.getMimicUuid()), "it must wear the friend's skin");
        check(friend.getGameProfile().getName().equals(l.getMimicName()), "it must use the friend's name");
        h.succeedWhen(() -> {
            check(!l.isRemoved(), "the mimic vanished before luring (" + l.brain().describe() + ")");
            check(l.brain().phase().ordinal() >= LurkerBrain.Phase.LURE.ordinal(),
                    "still " + l.brain().describe() + ", " + l.distanceTo(target) + " blocks from the target at "
                            + target.blockPosition().toShortString() + " [onGround " + l.onGround() + ", pos " + l.position()
                            + ", motion " + l.getDeltaMovement() + ", feet " + l.level().getBlockState(l.blockPosition())
                            + ", below " + l.level().getBlockState(l.blockPosition().below()) + ", noAi " + l.isNoAi()
                            + ", dims " + l.getBbWidth() + "x" + l.getBbHeight() + ", flags lying " + l.isLying()
                            + ", spawn-rel " + h.relativePos(l.blockPosition()).toShortString() + ", target alive " + target.isAlive()
                            + ", tickCount " + l.tickCount + ", entityTicking " + h.getLevel().isPositionEntityTicking(l.blockPosition())
                            + ", targetChunkTicking " + h.getLevel().isPositionEntityTicking(target.blockPosition())
                            + ", chunk " + new net.minecraft.world.level.ChunkPos(l.blockPosition()) + " vs " + new net.minecraft.world.level.ChunkPos(target.blockPosition())
                            + ", spawn " + h.getLevel().getSharedSpawnPos().toShortString() + "]");
            l.brain().vanish(false);
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "damage", timeoutTicks = 200)
    public void damageMatchesEachMode(GameTestHelper h) {
        logged(h, () -> damageMatchesEachModeImpl(h));
    }

    private static void damageMatchesEachModeImpl(GameTestHelper h) throws Exception {
        flatten(h, 24); // its own field: never depend on what an earlier test left here
        MinecraftServer server = h.getLevel().getServer();
        List<ServerPlayer> players = new ArrayList<>();
        for (int i = 0; i < LurkerDifficulty.values().length; i++) {
            ServerPlayer p = player(h, 1.5 + i, 1.5);
            // No armour: "5 hearts" means 5 hearts (armour is tested in armourStopsPartOfTheBite).
            players.add(p);
        }
        kickOtherPlayers(server, players.toArray(new ServerPlayer[0]));
        // New players are protected for 3 seconds after joining.
        h.runAfterDelay(80, () -> logged(h, () -> {
            FogLurkerSavedData data = FogLurkerSavedData.get(server);
            LurkerDifficulty before = data.difficulty();
            int i = 0;
            try {
            for (LurkerDifficulty mode : LurkerDifficulty.values()) {
                data.setDifficulty(mode);
                ServerPlayer p = players.get(i++);
                p.setHealth(20F);
                FogLurkerEntity l = LurkerDirector.spawn(p, Disguise.COW, Boolean.TRUE);
                check(l != null, "no spawn for damage test");
                check(l.difficulty() == mode, "creature did not take the world's mode");
                l.doHurtTarget(p);
                if (mode.isOneShot()) {
                    check(p.isDeadOrDying(), "deathwish must one-shot (health " + p.getHealth() + ")");
                } else {
                    float expected = 20F - mode.damagePerHit();
                    check(Math.abs(p.getHealth() - expected) < 0.01F,
                            mode + ": expected " + expected + " health, got " + p.getHealth());
                }
                l.brain().vanish(false);
            }
            } finally {
                data.setDifficulty(before);
            }
            h.succeed();
        }));
    }

    private static void wear(ServerPlayer p, net.minecraft.world.item.Item head, net.minecraft.world.item.Item chest,
                             net.minecraft.world.item.Item legs, net.minecraft.world.item.Item feet, int protection) {
        net.minecraft.world.item.Item[] items = {head, chest, legs, feet};
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        for (int i = 0; i < 4; i++) {
            ItemStack piece = new ItemStack(items[i]);
            if (protection > 0) {
                piece.enchant(p.level().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT).getOrThrow(net.minecraft.world.item.enchantment.Enchantments.PROTECTION), protection);
            }
            p.setItemSlot(slots[i], piece);
        }
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "armour", timeoutTicks = 300)
    public void armourStopsPartOfTheBite(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 24);
            MinecraftServer server = h.getLevel().getServer();
            server.setDifficulty(Difficulty.NORMAL, true);
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(server, p);
            h.runAfterDelay(80, () -> logged(h, () -> {
                // {helmet, chestplate, leggings, boots, protection level, expected reduction}
                Object[][] sets = {
                        {Items.LEATHER_HELMET, Items.LEATHER_CHESTPLATE, Items.LEATHER_LEGGINGS, Items.LEATHER_BOOTS, 0, 0.0F},
                        {Items.CHAINMAIL_HELMET, Items.CHAINMAIL_CHESTPLATE, Items.CHAINMAIL_LEGGINGS, Items.CHAINMAIL_BOOTS, 0, 0.0F},
                        {Items.LEATHER_HELMET, Items.LEATHER_CHESTPLATE, Items.LEATHER_LEGGINGS, Items.LEATHER_BOOTS, 4, 0.0F},
                        {Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS, 0, 0.25F},
                        {Items.GOLDEN_HELMET, Items.GOLDEN_CHESTPLATE, Items.GOLDEN_LEGGINGS, Items.GOLDEN_BOOTS, 0, 0.30F},
                        {Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS, 0, 0.45F},
                        {Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS, 0, 0.65F},
                        {Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS, 4, 0.70F},
                        {Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS, 4, 0.50F},
                        {Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS, 3, 0.45F},
                        {Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS, 4, 0.25F},
                        {Items.GOLDEN_HELMET, Items.GOLDEN_CHESTPLATE, Items.GOLDEN_LEGGINGS, Items.GOLDEN_BOOTS, 4, 0.30F},
                        // mixed: two iron, two netherite = the average
                        {Items.IRON_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.IRON_BOOTS, 0, 0.45F},
                };
                FogLurkerSavedData data = FogLurkerSavedData.get(server);
                LurkerDifficulty before = data.difficulty();
                try {
                    for (Object[] set : sets) {
                        wear(p, (net.minecraft.world.item.Item) set[0], (net.minecraft.world.item.Item) set[1],
                                (net.minecraft.world.item.Item) set[2], (net.minecraft.world.item.Item) set[3], (int) set[4]);
                        float want = (float) set[5];
                        float got = com.foglurker.entity.LurkerArmor.reduction(p);
                        String what = set[1] + (((int) set[4]) > 0 ? " with Protection " + set[4] : "");
                        check(Math.abs(got - want) < 1e-4, what + ": expected " + Math.round(want * 100) + "% reduction, got " + got);
                        // A real Medium bite (5 hearts) through that armour.
                        data.setDifficulty(LurkerDifficulty.MEDIUM);
                        p.setHealth(20F);
                        p.invulnerableTime = 0;
                        FogLurkerEntity l = LurkerDirector.spawn(p, Disguise.COW, Boolean.TRUE);
                        check(l != null, "no spawn");
                        l.doHurtTarget(p);
                        float expected = 20F - 10F * (1F - want);
                        check(Math.abs(p.getHealth() - expected) < 0.01F, what + ": a 5-heart bite should leave " + expected
                                + " health, left " + p.getHealth());
                        l.brain().vanish(true);
                    }
                    // Deathwish: a whole health bar. Unarmoured you die; in iron you live.
                    data.setDifficulty(LurkerDifficulty.DEATHWISH);
                    wear(p, Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS, 0);
                    p.setHealth(20F);
                    p.invulnerableTime = 0;
                    FogLurkerEntity dw = LurkerDirector.spawn(p, Disguise.COW, Boolean.TRUE);
                    dw.doHurtTarget(p);
                    check(p.isAlive() && Math.abs(p.getHealth() - 5F) < 0.01F,
                            "iron armour should survive a Deathwish bite with 2.5 hearts, health " + p.getHealth());
                    dw.brain().vanish(true);
                    wear(p, Items.AIR, Items.AIR, Items.AIR, Items.AIR, 0);
                    p.setHealth(20F);
                    p.invulnerableTime = 0;
                    FogLurkerEntity dw2 = LurkerDirector.spawn(p, Disguise.COW, Boolean.TRUE);
                    dw2.doHurtTarget(p);
                    check(p.isDeadOrDying(), "unarmoured, a Deathwish bite still kills (health " + p.getHealth() + ")");
                    dw2.brain().vanish(true);
                } finally {
                    data.setDifficulty(before);
                }
                h.succeed();
            }));
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "attack", timeoutTicks = 1200)
    public void stalksTransformsAndAttacks(GameTestHelper h) {
        logged(h, () -> stalksTransformsAndAttacksImpl(h));
    }

    private static void stalksTransformsAndAttacksImpl(GameTestHelper h) throws Exception {
        flatten(h, 36);
        MinecraftServer server = h.getLevel().getServer();
        server.setDifficulty(Difficulty.NORMAL, true);
        ServerPlayer p = player(h, 1.5, 1.5);
        kickOtherPlayers(server, p);
        FogLurkerSavedData data = FogLurkerSavedData.get(server);
        LurkerDifficulty before = data.difficulty();
        h.runAfterDelay(100, () -> logged(h, () -> {
            data.setDifficulty(LurkerDifficulty.MEDIUM);
            p.setHealth(20F);
            FogLurkerEntity l = LurkerDirector.spawn(p, Disguise.ZOMBIE, Boolean.TRUE);
            data.setDifficulty(before);
            check(l != null, "zombie disguise did not spawn");
            check(l.brain().encounter().mode() == LurkerBrain.Mode.ZOMBIE, "wrong mode");
            h.succeedWhen(() -> {
                check(!l.isRemoved(), "it left without attacking (phase " + l.brain().phase() + ")");
                check(l.getDisguise() == Disguise.CRAWLER, "it has not become the crawler yet (phase " + l.brain().phase()
                        + ", " + l.distanceTo(p) + " blocks away)");
                check(p.getHealth() <= 10.01F, "no 5-heart hit landed yet (health " + p.getHealth() + ")");
                l.brain().vanish(false);
            });
        }));
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "cooldown", timeoutTicks = 260)
    public void hitsAreSpacedOut(GameTestHelper h) {
        logged(h, () -> hitsAreSpacedOutImpl(h));
    }

    private static void hitsAreSpacedOutImpl(GameTestHelper h) throws Exception {
        flatten(h, 24);
        MinecraftServer server = h.getLevel().getServer();
        FogLurkerSavedData data = FogLurkerSavedData.get(server);
        LurkerDifficulty before = data.difficulty();
        ServerPlayer p = player(h, 1.5, 1.5);
        kickOtherPlayers(server, p);
        h.runAfterDelay(80, () -> logged(h, () -> {
            data.setDifficulty(LurkerDifficulty.VERY_EASY); // 3 seconds between hits
            FogLurkerEntity l = LurkerDirector.spawn(p, Disguise.COW, Boolean.TRUE);
            data.setDifficulty(before);
            check(l != null, "no spawn");
            p.setHealth(20F);
            check(l.doHurtTarget(p), "first hit should land");
            p.invulnerableTime = 0;
            check(!l.doHurtTarget(p), "a second hit straight away must be blocked");
            check(Math.abs(p.getHealth() - 18F) < 0.01F, "only one heart should be gone, health " + p.getHealth());
            h.runAfterDelay(30, () -> {
                p.invulnerableTime = 0;
                check(!l.doHurtTarget(p), "1.5 s later it must still be waiting (very easy = 3 s)");
            });
            h.runAfterDelay(65, () -> {
                p.invulnerableTime = 0;
                check(l.doHurtTarget(p), "after 3 s it may hit again");
            });
            h.runAfterDelay(140, () -> logged(h, () -> {
                // A raised shield, facing it, stops the bite.
                p.invulnerableTime = 0;
                p.setHealth(20F);
                p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
                float yaw = (float) Math.toDegrees(Math.atan2(l.getZ() - p.getZ(), l.getX() - p.getX())) - 90F;
                p.setYRot(yaw);
                p.setYHeadRot(yaw);
                p.setYBodyRot(yaw);
                p.setXRot(35F); // (looking down at it: it is low, on all fours)
                p.startUsingItem(net.minecraft.world.InteractionHand.OFF_HAND);
                java.lang.reflect.Field remaining = net.minecraft.world.entity.LivingEntity.class.getDeclaredField("useItemRemaining");
                remaining.setAccessible(true);
                remaining.setInt(p, p.getUseItem().getUseDuration(p) - 10); // (raised for half a second)
                check(p.isBlocking(), "the shield should be up");
                boolean bit = l.doHurtTarget(p);
                check(!bit && p.getHealth() == 20F, "a raised shield facing it must stop the bite: bit=" + bit + ", health " + p.getHealth() + ", blocked=" + p.isDamageSourceBlocked(l.damageSources().mobAttack(l)));
                l.brain().vanish(false);
                h.succeed();
            }));
        }));
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "water", timeoutTicks = 300)
    public void waterIsItsWeakness(GameTestHelper h) {
        logged(h, () -> waterIsItsWeaknessImpl(h));
    }

    private static void waterIsItsWeaknessImpl(GameTestHelper h) throws Exception {
        flatten(h, 24);
        ServerLevel level = h.getLevel();
        ServerPlayer p = player(h, 1.5, 1.5);
        kickOtherPlayers(level.getServer(), p);
        // A pool 6 blocks away.
        net.minecraft.core.BlockPos pool = h.absolutePos(new net.minecraft.core.BlockPos(7, -1, 1));
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                level.setBlockAndUpdate(pool.offset(dx, -1, dz), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
                level.setBlockAndUpdate(pool.offset(dx, 0, dz), net.minecraft.world.level.block.Blocks.WATER.defaultBlockState());
                level.setBlockAndUpdate(pool.offset(dx, 1, dz), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            }
        }
        // It never chooses a spot on or next to water.
        check(com.foglurker.brain.SpotFinder.ground(level, pool.getX(), pool.getZ(), pool.getY(), true) == null,
                "a water column was accepted as a spawn spot");
        check(!com.foglurker.brain.SpotFinder.isDry(level, pool.above()), "water was reported as dry");
        // ...but dry ground right next to you is accepted (otherwise the checks above prove nothing).
        check(com.foglurker.brain.SpotFinder.isDry(level, p.blockPosition()), "dry ground was reported as wet");
        check(com.foglurker.brain.SpotFinder.ground(level, p.getBlockX(), p.getBlockZ(), p.getBlockY(), true) != null,
                "dry ground was refused as a spawn spot");

        h.runAfterDelay(80, () -> logged(h, () -> {
            FogLurkerEntity l = LurkerDirector.spawn(p, Disguise.CRAWLER, Boolean.FALSE);
            check(l != null, "no spawn");
            check(l.getPathfindingMalus(net.minecraft.world.level.pathfinder.PathType.WATER) < 0,
                    "the crawler must refuse to path through water");
            // The debug command (a dev tool): not there unless the config turns it on...
            boolean refused = false;
            try {
                level.getServer().getCommands().getDispatcher().execute("foglurker debugeverything",
                        p.createCommandSourceStack().withPermission(4));
            } catch (com.mojang.brigadier.exceptions.CommandSyntaxException expected) {
                refused = true;
            }
            check(refused, "/foglurker debugeverything must not exist while dev.debugCommand is off");
            // ...and then it runs end to end next to real water (results go to the server log), for ops only.
            com.foglurker.config.FogLurkerConfig.COMMON.debugCommand.set(true);
            try {
                boolean notForPlayers = false;
                try {
                    level.getServer().getCommands().getDispatcher().execute("foglurker debugeverything",
                            p.createCommandSourceStack().withPermission(0));
                } catch (com.mojang.brigadier.exceptions.CommandSyntaxException expected) {
                    notForPlayers = true;
                }
                check(notForPlayers, "debugeverything is for ops only");
                level.getServer().getCommands().getDispatcher().execute("foglurker debugeverything",
                        p.createCommandSourceStack().withPermission(4));
            } finally {
                com.foglurker.config.FogLurkerConfig.COMMON.debugCommand.set(false);
            }
            l.teleportTo(pool.getX() + 0.5, pool.getY(), pool.getZ() + 0.5);
            // Thrown in the water, the attacking form is driven away within a few seconds.
            h.succeedWhen(() -> check(l.isRemoved(), "the crawler is still in the water ("
                    + (l.isInWater() ? "in water" : "not in water") + ", health " + l.getHealth() + ")"));
        }));
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "commands", timeoutTicks = 100)
    public void spawnRollsEveryTenMinutes(GameTestHelper h) {
        logged(h, () -> {
            // 10 minutes (a config file from before, still at the old default of 5, is moved up to 10 once).
            check(com.foglurker.config.FogLurkerConfig.COMMON.spawnRollMinutes.get() == 10, "rolls must be 10 minutes apart, are "
                    + com.foglurker.config.FogLurkerConfig.COMMON.spawnRollMinutes.get());
            check(com.foglurker.config.FogLurkerConfig.COMMON.configRevision.get() >= 1, "the config should be marked as updated");
            check(LurkerDirector.rollInterval() == 10 * 60 * 20, "roll interval in ticks");
            // The always-there fog: a world with no setting of its own takes the config's default (by default, the mode's).
            var cfg = com.foglurker.config.FogLurkerConfig.COMMON;
            check(cfg.alwaysFog.get() && cfg.alwaysFogStrength.get() == -1, "the fog defaults are unchanged (on, follow the mode)");
            check(FogLurkerSavedData.defaultFog(LurkerDifficulty.HARD) == LurkerDifficulty.HARD.alwaysFog(), "by default it follows the mode");
            try {
                cfg.alwaysFogStrength.set(30);
                check(FogLurkerSavedData.defaultFog(LurkerDifficulty.HARD) == 30, "the config's strength wins over the mode");
                FogLurkerSavedData fogWorld = new FogLurkerSavedData();
                check(fogWorld.alwaysFog() == 30, "a world with no setting of its own uses it");
                fogWorld.setAlwaysFog(70);
                check(fogWorld.alwaysFog() == 70, "a world's own /foglurker fog still wins");
                cfg.alwaysFog.set(false);
                check(FogLurkerSavedData.defaultFog(LurkerDifficulty.HARD) == 0, "alwaysFog off: no fog by default");
            } finally {
                cfg.alwaysFogStrength.set(-1);
                cfg.alwaysFog.set(true);
            }
            FogLurkerSavedData d = new FogLurkerSavedData();
            check(!d.rollSpawn(0.9, 0.5), "a 0.9 roll on a 50/50 must not spawn");
            check(d.nextIsGuaranteed(), "after a miss the next roll is guaranteed");
            check(d.rollSpawn(0.99, 0.5), "a guaranteed roll spawns whatever the dice say");
            check(!d.nextIsGuaranteed(), "after it spawned it goes back to 50/50");
            check(d.rollSpawn(0.1, 0.5), "a 0.1 roll on a 50/50 spawns");
            check(!d.rollSpawn(0.7, 0.5), "and the one after that is a normal 50/50 again");
            check(d.rollSpawn(0.7, 0.5), "...which, having missed, guarantees the next");
            // Once the grace period has run out it stays over, even after switching to a mode with a longer one...
            FogLurkerSavedData g = new FogLurkerSavedData();
            g.setDifficulty(LurkerDifficulty.DEATHWISH);
            for (int i = 0; i <= LurkerDifficulty.DEATHWISH.graceTicks(); i++) {
                g.tickGrace();
            }
            check(!g.inGrace(), "5 minutes of Deathwish grace should be over");
            g.setDifficulty(LurkerDifficulty.VERY_EASY);
            check(!g.inGrace(), "once it has run out, a longer mode must not bring the grace period back");
            // ...but while it is still running, a longer mode does give you its longer grace.
            FogLurkerSavedData early = new FogLurkerSavedData();
            early.setDifficulty(LurkerDifficulty.DEATHWISH);
            early.tickGrace();
            early.setDifficulty(LurkerDifficulty.VERY_EASY);
            check(early.inGrace() && early.graceRemainingTicks() == LurkerDifficulty.VERY_EASY.graceTicks() - 1,
                    "a longer mode chosen during the grace period should extend it");
            // A chance of 0 really is never: misses must not turn into guaranteed appearances.
            FogLurkerSavedData never = new FogLurkerSavedData();
            for (int i = 0; i < 10; i++) {
                check(!never.rollSpawn(0.0, 0.0), "a 0% chance must never spawn (roll " + i + ")");
            }
            check(!never.nextIsGuaranteed(), "a 0% chance must not owe a guaranteed spawn");
            // Natural spawning can be switched off per world, survives a save, and starts fresh when switched back on.
            check(d.naturalSpawning(), "natural spawning is on by default");
            d.setNaturalSpawning(false);
            check(!FogLurkerSavedData.load(d.save(new net.minecraft.nbt.CompoundTag())).naturalSpawning(), "off must survive a save");
            check(FogLurkerSavedData.load(new net.minecraft.nbt.CompoundTag()).naturalSpawning(), "old worlds load with it on");
            d.setNextSpawnTicks(5);
            d.setGuaranteedNext(true);
            d.setNaturalSpawning(true);
            check(d.nextSpawnTicks() < 0 && !d.nextIsGuaranteed(), "switching back on should restart the countdown");
            // The command: anyone can view, only operators can change it.
            MinecraftServer server = h.getLevel().getServer();
            FogLurkerSavedData live = FogLurkerSavedData.get(server);
            boolean was = live.naturalSpawning();
            var cmds = server.getCommands().getDispatcher();
            try {
                cmds.execute("foglurker naturalspawning off", server.createCommandSourceStack().withPermission(4));
                check(!live.naturalSpawning(), "/foglurker naturalspawning off did not turn it off");
                check(cmds.execute("foglurker naturalspawning", server.createCommandSourceStack().withPermission(0)) == 0,
                        "viewing should report off");
                boolean refused = false;
                try {
                    cmds.execute("foglurker naturalspawning on", server.createCommandSourceStack().withPermission(0));
                } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
                    refused = true;
                }
                check(refused && !live.naturalSpawning(), "a non-operator must not be able to turn it on");
                cmds.execute("foglurker naturalspawning on", server.createCommandSourceStack().withPermission(4));
                check(live.naturalSpawning(), "/foglurker naturalspawning on did not turn it on");
            } finally {
                live.setNaturalSpawning(was);
            }
            h.succeed();
        });
    }

    // ------------------------------------------------------------------ killing it, its drops, the sword

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "kill", timeoutTicks = 400)
    public void healthPerModeSwordDamageAndDeath(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 24);
            MinecraftServer server = h.getLevel().getServer();
            server.setDifficulty(Difficulty.NORMAL, true);
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(server, p);
            h.runAfterDelay(80, () -> logged(h, () -> {
                FogLurkerSavedData data = FogLurkerSavedData.get(server);
                LurkerDifficulty before = data.difficulty();
                try {
                    // 50 / 75 / 100 / 125 / 175 full hearts.
                    int[] hearts = {50, 75, 100, 125, 175};
                    for (int i = 0; i < hearts.length; i++) {
                        data.setDifficulty(LurkerDifficulty.values()[i]);
                        FogLurkerEntity l = hunter(h, p, 12.5, 1.5);
                        check(l.getMaxHealth() == hearts[i] * 2F && l.getHealth() == hearts[i] * 2F,
                                LurkerDifficulty.values()[i] + ": expected " + hearts[i] + " hearts, has " + l.getMaxHealth() / 2F);
                        l.brain().vanish(true);
                    }
                    data.setDifficulty(LurkerDifficulty.MEDIUM);
                    FogLurkerEntity l = hunter(h, p, 12.5, 1.5);
                    // Bare hands go through its armour like any weapon...
                    float hp = l.getHealth();
                    l.hurt(p.damageSources().playerAttack(p), 4F);
                    check(l.getHealth() < hp && hp - l.getHealth() < 4F, "its armour should soak part of an ordinary hit");
                    // ...the Protector does 10, and 15 on a critical hit, straight through it.
                    p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,
                            new ItemStack(com.foglurker.registry.ModItems.PROTECTOR_OF_THE_FOG.get()));
                    l.invulnerableTime = 0;
                    hp = l.getHealth();
                    l.hurt(p.damageSources().playerAttack(p), 4F);
                    check(Math.abs(hp - l.getHealth() - 10F) < 0.01F, "a full Protector hit should do 10, did " + (hp - l.getHealth()));
                    l.invulnerableTime = 0;
                    hp = l.getHealth();
                    l.hurt(p.damageSources().playerAttack(p), 6F);
                    check(Math.abs(hp - l.getHealth() - 15F) < 0.01F, "a critical Protector hit should do 15, did " + (hp - l.getHealth()));
                    // ...even while it wears a copy of someone's Protection IV armour (a mimic copies yours).
                    ItemStack plate = new ItemStack(net.minecraft.world.item.Items.DIAMOND_CHESTPLATE);
                    plate.enchant(h.getLevel().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT).getOrThrow(net.minecraft.world.item.enchantment.Enchantments.PROTECTION), 4);
                    l.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, plate);
                    l.invulnerableTime = 0;
                    hp = l.getHealth();
                    l.hurt(p.damageSources().playerAttack(p), 4F);
                    check(Math.abs(hp - l.getHealth() - 10F) < 0.01F,
                            "Protection on copied armour must not soften the Protector, it did " + (hp - l.getHealth()));
                    l.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, ItemStack.EMPTY);
                    check(!l.isDeadOrDying(), "it should still be standing");
                    // It can be killed now. Every other creature leaves, and it rests for 30 minutes.
                    FogLurkerEntity other = hunter(h, p, 1.5, 12.5);
                    for (int i = 0; i < 40 && !l.isDeadOrDying(); i++) {
                        l.invulnerableTime = 0;
                        l.hurt(p.damageSources().playerAttack(p), 6F);
                    }
                    check(l.isDeadOrDying(), "it should die (health " + l.getHealth() + ")");
                    check(LurkerDirector.isResting(server), "after it dies it should rest");
                    long rest = LurkerDirector.restTicksLeft(server);
                    check(rest > LurkerDirector.REST_TICKS - 40 && rest <= LurkerDirector.REST_TICKS, "it should rest 30 minutes, rests " + rest);
                    check(other.isRemoved() || other.isFlopped(), "the other creature should leave too");
                    check(FogLurkerSavedData.load(data.save(new net.minecraft.nbt.CompoundTag())).restUntil() == data.restUntil(),
                            "the rest must survive a restart");
                    // The 15-minute peace is saved with the world too.
                    LurkerDirector.leaveAlone(p, 1);
                    net.minecraft.nbt.ListTag peace = com.foglurker.util.Nbt.getListOrEmpty(com.foglurker.util.Nbt.getCompoundOrEmpty(
                            data.save(new net.minecraft.nbt.CompoundTag()), "timers"), "leftAlone");
                    boolean savedPeace = false;
                    for (int k = 0; k < peace.size(); k++) {
                        net.minecraft.nbt.CompoundTag entry = com.foglurker.util.Nbt.getCompoundOrEmpty(peace, k);
                        savedPeace |= entry.hasUUID("id") && entry.getUUID("id").equals(p.getUUID());
                    }
                    check(savedPeace, "the 15 minutes of peace must be saved with the world");
                    // Drops only come from a player's killing blow: a player hit it, then a cactus finished it: no drops.
                    data.setRestUntil(0);
                    p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    FogLurkerEntity burnt = hunter(h, p, 1.5, 14.5);
                    burnt.hurt(p.damageSources().playerAttack(p), 2F);
                    burnt.invulnerableTime = 0;
                    var area = burnt.getBoundingBox().inflate(4);
                    // It shrugs off fire, cactus and fall damage, so something else (not a player) finishes it.
                    float hpBefore = burnt.getHealth();
                    burnt.hurt(p.damageSources().cactus(), 10000F);
                    check(burnt.getHealth() == hpBefore, "a cactus must not hurt it");
                    burnt.invulnerableTime = 0;
                    burnt.hurt(p.damageSources().generic(), 10000F);
                    check(burnt.isDeadOrDying(), "generic damage should kill it");
                    check(h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, area).isEmpty(),
                            "nothing should drop when a player did not land the killing blow");
                    // ...while a player's killing blow does drop its loot through the real death path. On Deathwish
                    // five kills without a single drop is about a 1 in 5,000,000 chance.
                    data.setDifficulty(LurkerDifficulty.DEATHWISH);
                    int drops = 0;
                    for (int k = 0; k < 5; k++) {
                        data.setRestUntil(0);
                        FogLurkerEntity prey = hunter(h, p, 1.5 + k * 4, 19.5);
                        var spot = prey.getBoundingBox().inflate(4);
                        prey.invulnerableTime = 0;
                        prey.hurt(p.damageSources().playerAttack(p), 100000F);
                        check(prey.isDeadOrDying(), "a huge player hit should kill it");
                        drops += h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, spot).size();
                    }
                    check(drops > 0, "five Deathwish kills by a player dropped nothing");
                    data.setDifficulty(LurkerDifficulty.MEDIUM);
                    // Flopping away or dancing, nothing hurts it, not even a creative player.
                    data.setRestUntil(0);
                    FogLurkerEntity flop = hunter(h, p, 8.5, 8.5);
                    flop.beginFlop();
                    p.setGameMode(GameType.CREATIVE);
                    float before2 = flop.getHealth();
                    flop.hurt(p.damageSources().playerAttack(p), 50F);
                    p.setGameMode(GameType.SURVIVAL);
                    check(flop.getHealth() == before2, "a flopping creature must not be hurt, even by a creative player");
                    // The anvil cannot merge two Protectors (that would recharge it) or add books; renaming is fine.
                    ItemStack prot = new ItemStack(com.foglurker.registry.ModItems.PROTECTOR_OF_THE_FOG.get());
                    prot.setDamageValue(7);
                    var anvil = new net.minecraft.world.inventory.AnvilMenu(0, p.getInventory(),
                            net.minecraft.world.inventory.ContainerLevelAccess.NULL);
                    anvil.getSlot(0).set(prot.copy());
                    anvil.getSlot(1).set(prot.copy());
                    anvil.createResult();
                    check(anvil.getSlot(2).getItem().isEmpty(), "the anvil must not merge two Protectors");
                    anvil.getSlot(1).set(ItemStack.EMPTY);
                    anvil.setItemName("Fang");
                    anvil.createResult();
                    check(!anvil.getSlot(2).getItem().isEmpty(), "renaming it should still work");
                } finally {
                    data.setDifficulty(before);
                    data.setRestUntil(0);
                }
                h.succeed();
            }));
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "kill", timeoutTicks = 100)
    public void dropRatesFollowTheMode(GameTestHelper h) {
        logged(h, () -> {
            RandomSource r = RandomSource.create(1234);
            int n = 4000;
            float lastFog = 0F;
            for (LurkerDifficulty d : LurkerDifficulty.values()) {
                float[] c = com.foglurker.entity.LurkerLoot.chances(d);
                check(c[2] >= c[3], d + ": the foggy stick must never be rarer than the ingot");
                check(c[0] >= lastFog, d + ": drops should get more likely with harder modes");
                lastFog = c[0];
                int fog = 0, teeth = 0, stick = 0, ingot = 0;
                for (int i = 0; i < n; i++) {
                    for (ItemStack s : com.foglurker.entity.LurkerLoot.roll(d, i % 2 == 0, r)) {
                        if (s.is(com.foglurker.registry.ModItems.FOG_OF_THE_DAY.get())) {
                            fog++;
                            check(i % 2 != 0, "a night kill dropped The Fog of the Day");
                        } else if (s.is(com.foglurker.registry.ModItems.FOG_OF_THE_NIGHT.get())) {
                            fog++;
                            check(i % 2 == 0, "a day kill dropped The Fog of the Night");
                        } else if (s.is(com.foglurker.registry.ModItems.TEETH_OF_THE_LURKER.get())) {
                            teeth++;
                        } else if (s.is(com.foglurker.registry.ModItems.FOGGY_STICK.get())) {
                            stick++;
                        } else if (s.is(com.foglurker.registry.ModItems.INGOT_OF_THE_FOG.get())) {
                            ingot++;
                        }
                    }
                }
                check(Math.abs(fog / (float) n - c[0]) < 0.04F, d + ": fog dropped " + fog + "/" + n + ", expected " + c[0]);
                check(Math.abs(teeth / (float) n - c[1]) < 0.04F, d + ": teeth dropped " + teeth + "/" + n);
                check(Math.abs(stick / (float) n - c[2]) < 0.025F, d + ": foggy stick dropped " + stick + "/" + n);
                check(Math.abs(ingot / (float) n - c[3]) < 0.015F, d + ": ingot dropped " + ingot + "/" + n);
            }
            float[] hard = com.foglurker.entity.LurkerLoot.chances(LurkerDifficulty.HARD);
            float[] dw = com.foglurker.entity.LurkerLoot.chances(LurkerDifficulty.DEATHWISH);
            check(Math.abs(dw[3] - hard[3] * 1.5F) < 1e-6, "Deathwish ingot should be 1.5x Hard");
            for (LurkerDifficulty d : LurkerDifficulty.values()) {
                for (float c : com.foglurker.entity.LurkerLoot.chances(d)) {
                    check(c <= com.foglurker.entity.LurkerLoot.MAX_CHANCE, d + ": no drop may be more than 75% likely, got " + c);
                }
            }
            check(dw[0] == 0.75F && dw[1] == 0.75F, "Deathwish fog and teeth should be at the 75% maximum");
            // The Ascension template: a rare drop (half the Ingot's chance), the way to it without finding a structure.
            for (LurkerDifficulty d : LurkerDifficulty.values()) {
                float[] c = com.foglurker.entity.LurkerLoot.chances(d);
                check(c.length == 5 && c[4] > 0 && Math.abs(c[4] - c[3] / 2) < 1e-6, d + ": the template is half as likely as the ingot");
            }
            int templates = 0;
            RandomSource tr = RandomSource.create(99);
            for (int i = 0; i < 4000; i++) {
                for (ItemStack s : com.foglurker.entity.LurkerLoot.roll(LurkerDifficulty.DEATHWISH, true, tr)) {
                    if (s.is(com.foglurker.registry.ModItems.ASCENSION_FROM_THE_FOG_SMITHING_TEMPLATE.get())) {
                        templates++;
                    }
                }
            }
            check(templates > 60 && templates < 200, "about 3% of Deathwish kills drop the template, got " + templates + "/4000");
            h.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "sword", timeoutTicks = 300)
    public void protectorScareBurstAndRecharge(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 24);
            MinecraftServer server = h.getLevel().getServer();
            server.setDifficulty(Difficulty.NORMAL, true);
            ServerPlayer p = player(h, 1.5, 1.5);
            ServerPlayer friend = player(h, 4.5, 1.5);
            ServerPlayer far = player(h, 1.5, 22.5);
            kickOtherPlayers(server, p, friend, far);
            h.runAfterDelay(80, () -> logged(h, () -> {
                var sword = (com.foglurker.item.ProtectorOfTheFogItem) com.foglurker.registry.ModItems.PROTECTOR_OF_THE_FOG.get();
                ItemStack stack = new ItemStack(sword);
                // A wooden sword against everything else, and it never wears from hitting.
                double bonus = attackBonus(stack);
                double woodBonus = attackBonus(new ItemStack(Items.WOODEN_SWORD));
                check(bonus == woodBonus, "it should hit like a wooden sword, bonus " + bonus + " vs " + woodBonus);
                check(stack.getMaxDamage() == 10 && com.foglurker.item.ProtectorOfTheFogItem.charges(stack) == 10, "it should hold 10 scare bursts");
                stack.hurtEnemy(friend, p);
                stack.postHurtEnemy(friend, p);
                check(stack.getDamageValue() == 0, "hitting things must not use up scare bursts");
                check(!stack.getItem().isValidRepairItem(stack, new ItemStack(Items.OAK_PLANKS)), "nothing but the fog may repair it");
                // A scare burst reaches the creature hunting you wherever you aim: it flees or is weakened.
                FogLurkerSavedData data = FogLurkerSavedData.get(server);
                LurkerDifficulty before = data.difficulty();
                data.setDifficulty(LurkerDifficulty.MEDIUM);
                FogLurkerEntity l;
                try {
                    l = hunter(h, p, 14.5, 1.5);
                } finally {
                    data.setDifficulty(before);
                }
                p.setYRot(180F); // looking the other way
                int reached = com.foglurker.item.ProtectorOfTheFogItem.burst(h.getLevel(), p, stack);
                check(reached == 1, "the burst should reach the creature hunting you, reached " + reached);
                check(com.foglurker.item.ProtectorOfTheFogItem.charges(stack) == 9, "one burst should use one charge");
                boolean fled = l.isRemoved() || l.brain().phase() == LurkerBrain.Phase.FLEE;
                boolean weakened = l.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN)
                        && l.hasEffect(net.minecraft.world.effect.MobEffects.WEAKNESS);
                check(fled ^ weakened, "it should either flee or be weakened (fled " + fled + ", weakened " + weakened + ")");
                // And it fears you (and the friend standing with you) for 20 minutes.
                var profile = data.profile(p.getUUID());
                profile.escapes = 0;
                check(LurkerDirector.isFeared(p) && LurkerDirector.isFeared(friend) && !LurkerDirector.isFeared(far),
                        "you and the friend next to you should be feared, the far player not");
                double base = LurkerDirector.attackChance(LurkerDifficulty.MEDIUM, profile);
                check(Math.abs(LurkerDirector.attackChance(LurkerDifficulty.MEDIUM, profile, p) - base * 0.1) < 1e-9,
                        "with a friend next to you it should almost never attack");
                friend.teleportTo(friend.getX() + 40, friend.getY(), friend.getZ());
                check(Math.abs(LurkerDirector.attackChance(LurkerDifficulty.MEDIUM, profile, p) - base * 0.5) < 1e-9,
                        "alone, a scared creature should be half as likely to attack");
                // Empty: it does nothing.
                stack.setDamageValue(10);
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack);
                var result = sword.use(h.getLevel(), p, net.minecraft.world.InteractionHand.MAIN_HAND);
                check(result.getResult() == net.minecraft.world.InteractionResult.FAIL, "an empty sword must not burst");
                // Recharge: the sword in the middle of a crafting table, fog items around it, one charge each.
                var recipe = new com.foglurker.item.ProtectorRechargeRecipe(net.minecraft.world.item.crafting.CraftingBookCategory.EQUIPMENT);
                var grid = new net.minecraft.world.inventory.TransientCraftingContainer(
                        net.minecraft.world.inventory.ChestMenu.threeRows(0, p.getInventory()), 3, 3);
                ItemStack day = new ItemStack(com.foglurker.registry.ModItems.FOG_OF_THE_DAY.get());
                ItemStack night = new ItemStack(com.foglurker.registry.ModItems.FOG_OF_THE_NIGHT.get());
                grid.setItem(4, stack.copy());
                grid.setItem(0, day.copy());
                check(recipe.matches(grid.asCraftInput(), h.getLevel()), "one fog item at a time should recharge");
                check(com.foglurker.item.ProtectorOfTheFogItem.charges(recipe.assemble(grid.asCraftInput(), server.registryAccess())) == 1,
                        "one fog item should give one charge");
                for (int slot : new int[]{1, 2, 3, 5, 6, 7, 8}) {
                    grid.setItem(slot, (slot % 2 == 0 ? day : night).copy());
                }
                ItemStack out = recipe.assemble(grid.asCraftInput(), server.registryAccess());
                check(com.foglurker.item.ProtectorOfTheFogItem.charges(out) == 8, "8 fog items (day and night mixed) should give 8 charges, got "
                        + com.foglurker.item.ProtectorOfTheFogItem.charges(out));
                var offCentre = new net.minecraft.world.inventory.TransientCraftingContainer(
                        net.minecraft.world.inventory.ChestMenu.threeRows(0, p.getInventory()), 3, 3);
                offCentre.setItem(0, stack.copy());
                offCentre.setItem(1, day.copy());
                // (1.21 trims the crafting grid to the filled slots: the sword works anywhere in it)
                check(recipe.matches(offCentre.asCraftInput(), h.getLevel()), "the sword should recharge anywhere in the grid");
                ItemStack nearlyFull = stack.copy();
                nearlyFull.setDamageValue(1);
                grid.setItem(4, nearlyFull);
                check(!recipe.matches(grid.asCraftInput(), h.getLevel()), "more fog than it is missing must not be wasted");
                // It cannot be enchanted at all.
                var enchantments = h.getLevel().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);
                check(!stack.isEnchantable() && stack.getItem().getEnchantmentValue() == 0
                        && !enchantments.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.SHARPNESS).value().isSupportedItem(stack)
                        && !enchantments.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.MENDING).value().isSupportedItem(stack),
                        "the Protector must not be enchantable");
                // The sword recipe: teeth / ingot / teeth, teeth / ingot / teeth, teeth / foggy stick / teeth.
                var swordRecipe = server.getRecipeManager().byKey(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("foglurker", "protector_of_the_fog"));
                check(swordRecipe.isPresent() && swordRecipe.get().value() instanceof net.minecraft.world.item.crafting.ShapedRecipe,
                        "the sword recipe should be a shaped recipe");
                var shaped = (net.minecraft.world.item.crafting.ShapedRecipe) swordRecipe.get().value();
                var ing = shaped.getIngredients();
                var T = com.foglurker.registry.ModItems.TEETH_OF_THE_LURKER.get();
                var I = com.foglurker.registry.ModItems.INGOT_OF_THE_FOG.get();
                var S = com.foglurker.registry.ModItems.FOGGY_STICK.get();
                net.minecraft.world.item.Item[] want = {T, I, T, T, I, T, T, S, T};
                check(shaped.getWidth() == 3 && shaped.getHeight() == 3, "the sword recipe should fill the 3x3 grid");
                for (int k = 0; k < 9; k++) {
                    ItemStack wanted = new ItemStack(want[k]);
                    check(ing.get(k).test(wanted), "sword recipe slot " + k + " should be " + want[k]);
                }
                var recipes = server.getRecipeManager();
                check(recipes.byKey(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("foglurker", "protector_of_the_fog")).isPresent()
                        && recipes.byKey(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("foglurker", "protector_recharge")).isPresent(),
                        "the sword and recharge recipes should be loaded");
                h.succeed();
            }));
        });
    }

    // ------------------------------------------------------------------ villagers

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "villagers", timeoutTicks = 200)
    public void villagersRunInsideWhenItIsNear(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 24);
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(h.getLevel().getServer(), p);
            net.minecraft.world.entity.npc.Villager near = h.spawn(net.minecraft.world.entity.EntityType.VILLAGER, 8, 1, 8);
            FogLurkerEntity l = hunter(h, p, 14.5, 1.5);
            // Within 32 blocks (any form): the bell's signal, so they run home and hide.
            h.succeedWhen(() -> {
                check(near.getBrain().getMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.HEARD_BELL_TIME).isPresent(),
                        "the villager should have sensed it");
                check(near.getBrain().isActive(net.minecraft.world.entity.schedule.Activity.HIDE), "the villager should be hiding");
                l.brain().vanish(true);
            });
        });
    }

    // ------------------------------------------------------------------ AFK

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "afk", timeoutTicks = 400)
    public void afkAutomaticallyAndWithTheCommand(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 24);
            MinecraftServer server = h.getLevel().getServer();
            ServerPlayer p = player(h, 1.5, 1.5);
            ServerPlayer other = player(h, 6.5, 1.5);
            kickOtherPlayers(server, p, other);
            h.runAfterDelay(30, () -> logged(h, () -> {
                long now = server.getTickCount();
                long wait = com.foglurker.world.AfkTracker.afkTicks();
                check(wait == 5L * 60 * 20, "AFK should take 5 minutes by default, takes " + wait + " ticks");
                com.foglurker.world.AfkTracker.check(p, now);
                check(!com.foglurker.world.AfkTracker.isAfk(p), "a player who just joined is not AFK");
                com.foglurker.world.AfkTracker.check(p, now + wait - 40);
                check(!com.foglurker.world.AfkTracker.isAfk(p), "4 min 58 s of nothing is not yet AFK");
                com.foglurker.world.AfkTracker.check(p, now + wait + 20);
                check(com.foglurker.world.AfkTracker.isAfk(p), "5 minutes of nothing should make them AFK");
                check(!com.foglurker.world.AfkTracker.isManual(p), "that was automatic, not /afk");
                check(!LurkerDirector.freeCandidates(server).contains(p), "nothing should come for an AFK player");
                check(LurkerDirector.freeCandidates(server).contains(other), "the other player is still fair game");
                // Being pushed is not "being back": knocked 3 blocks while hurt.
                p.hurtTime = 10;
                p.teleportTo(p.getX() + 3, p.getY(), p.getZ());
                com.foglurker.world.AfkTracker.check(p, now + wait + 40);
                check(com.foglurker.world.AfkTracker.isAfk(p), "being knocked back must not end AFK");
                p.hurtTime = 0;
                // Respawning or being teleported far away is not walking either.
                p.teleportTo(p.getX() + 40, p.getY(), p.getZ());
                com.foglurker.world.AfkTracker.check(p, now + wait + 50);
                check(com.foglurker.world.AfkTracker.isAfk(p), "a 40 block jump (respawn, /tp) must not end AFK");
                com.foglurker.world.AfkTracker.onMovedByGame(p);
                com.foglurker.world.AfkTracker.check(p, now + wait + 60);
                check(com.foglurker.world.AfkTracker.isAfk(p), "respawning must not end AFK");
                // A nudge of the mouse is not "back": less than 45 degrees, even over a few seconds.
                p.setYRot(p.getYRot() + 20F);
                com.foglurker.world.AfkTracker.check(p, now + wait + 60);
                p.setXRot(p.getXRot() + 15F);
                com.foglurker.world.AfkTracker.check(p, now + wait + 80);
                check(com.foglurker.world.AfkTracker.isAfk(p), "a nudge of the mouse (under 45 degrees) must not end AFK");
                // Looking around is: 45 degrees or more from where they looked when they went quiet.
                p.setYRot(p.getYRot() + 30F);
                com.foglurker.world.AfkTracker.check(p, now + wait + 100);
                check(!com.foglurker.world.AfkTracker.isAfk(p), "looking around (45 degrees or more) should end AFK");

                // /afk: AFK at once, and the jiggle of closing the chat does not undo it.
                var cmds = server.getCommands().getDispatcher();
                check(cmds.execute("afk", p.createCommandSourceStack()) == 1, "/afk should work");
                check(com.foglurker.world.AfkTracker.isAfk(p) && com.foglurker.world.AfkTracker.isManual(p), "/afk should make them AFK now");
                long t0 = server.getTickCount();
                p.setYRot(p.getYRot() + 5F);
                com.foglurker.world.AfkTracker.check(p, t0 + 5);
                check(com.foglurker.world.AfkTracker.isAfk(p), "a twitch right after /afk must not undo it");
                p.setYRot(p.getYRot() + 45F);
                com.foglurker.world.AfkTracker.check(p, t0 + 60);
                check(!com.foglurker.world.AfkTracker.isAfk(p), "looking around after /afk should bring them back");
                // /AFK works too, and typing it again comes back.
                check(cmds.execute("AFK", p.createCommandSourceStack()) == 1 && com.foglurker.world.AfkTracker.isAfk(p), "/AFK should work");
                check(cmds.execute("afk", p.createCommandSourceStack()) == 1 && !com.foglurker.world.AfkTracker.isAfk(p),
                        "/afk again should bring them back");
                // Walking: half a block is a nudge; a whole block from where they stood is back.
                check(cmds.execute("afk", p.createCommandSourceStack()) == 1 && com.foglurker.world.AfkTracker.isAfk(p),
                        "/afk for the walking check");
                long t1 = server.getTickCount();
                p.hurtTime = 0;
                p.invulnerableTime = 0;
                p.teleportTo(p.getX() + 0.5, p.getY(), p.getZ());
                p.setOnGround(true);
                com.foglurker.world.AfkTracker.check(p, t1 + 60);
                check(com.foglurker.world.AfkTracker.isAfk(p), "half a block of walking must not end AFK");
                p.teleportTo(p.getX() + 0.6, p.getY(), p.getZ());
                p.setOnGround(true);
                com.foglurker.world.AfkTracker.check(p, t1 + 80);
                check(!com.foglurker.world.AfkTracker.isAfk(p), "walking a block should end AFK");

                // No hiding behind /afk once it is already after you.
                FogLurkerEntity l = hunter(h, p, 14.5, 1.5);
                check(cmds.execute("afk", p.createCommandSourceStack().withSuppressedOutput()) == 0, "/afk must be refused mid-hunt");
                check(!com.foglurker.world.AfkTracker.isAfk(p), "/afk mid-hunt must not make them AFK");
                l.brain().vanish(true);
                h.succeed();
            }));
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "afk2", timeoutTicks = 400)
    public void itLeavesSomeoneWhoGoesAfk(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 24);
            MinecraftServer server = h.getLevel().getServer();
            server.setDifficulty(Difficulty.NORMAL, true);
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(server, p);
            h.runAfterDelay(80, () -> logged(h, () -> {
                p.setHealth(20F);
                FogLurkerSavedData data = FogLurkerSavedData.get(server);
                LurkerDifficulty before = data.difficulty();
                data.setDifficulty(LurkerDifficulty.MEDIUM);
                FogLurkerEntity l;
                try {
                    l = hunter(h, p, 12.5, 1.5);
                } finally {
                    data.setDifficulty(before);
                }
                // They stood still for 5 minutes while it closed in.
                com.foglurker.world.AfkTracker.check(p, server.getTickCount() + com.foglurker.world.AfkTracker.afkTicks() + 20);
                check(com.foglurker.world.AfkTracker.isAfk(p), "test setup: the player should be AFK");
                // ...and operators cannot send it after them either.
                int before2 = LurkerDirector.active().size();
                check(server.getCommands().getDispatcher().execute("foglurker force attack " + p.getGameProfile().getName(),
                        server.createCommandSourceStack().withPermission(2).withSuppressedOutput()) == 0
                        && LurkerDirector.active().size() == before2, "force attack must refuse an AFK player");
                h.succeedWhen(() -> {
                    check(l.isRemoved() || l.isFlopped(), "it should leave an AFK player alone (" + l.brain().describe() + ")");
                    check(p.getHealth() >= 20F, "it hurt an AFK player");
                    check(LurkerDirector.leftAloneTicks(p) == 0, "going AFK is not 'getting away'");
                    com.foglurker.world.AfkTracker.comeBack(p);
                });
            }));
        });
    }

    // ------------------------------------------------------------------ night

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "night", timeoutTicks = 100)
    public void fogIsThickerAtNight(GameTestHelper h) {
        logged(h, () -> {
            float[] want = {1.10F, 1.15F, 1.25F, 1.35F, 1.50F};
            LurkerDifficulty[] modes = LurkerDifficulty.values();
            for (int i = 0; i < modes.length; i++) {
                check(Math.abs(modes[i].nightFogMultiplier() - want[i]) < 1e-6, modes[i] + " night fog should be x" + want[i]);
            }
            h.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "night", timeoutTicks = 100)
    public void summonedShapeFlatFlopAndUnloadedGround(GameTestHelper h) {
        logged(h, () -> {
            ServerLevel level = h.getLevel();
            // /summon gives no shape: it must stay the pale crawler, not turn into a blank player.
            FogLurkerEntity summoned = com.foglurker.registry.ModEntities.FOG_LURKER.get().create(level);
            summoned.readAdditionalSaveData(valueInput(level, new net.minecraft.nbt.CompoundTag()));
            check(summoned.getDisguise() == Disguise.CRAWLER, "a summoned creature became " + summoned.getDisguise());
            net.minecraft.nbt.CompoundTag cow = new net.minecraft.nbt.CompoundTag();
            cow.putInt("Disguise", Disguise.COW.ordinal());
            summoned.readAdditionalSaveData(valueInput(level, cow));
            check(summoned.getDisguise() == Disguise.COW, "a saved shape must still be read");
            // Flopped flat, its hitbox is flat too.
            summoned.setDisguise(Disguise.CRAWLER);
            float standing = summoned.getBbHeight();
            summoned.beginFlop();
            check(summoned.getBbHeight() < 0.3F && standing > 1F, "flopped, it should have a flat hitbox, got " + summoned.getBbHeight());
            summoned.discard();
            // Looking for dry ground never loads a chunk: far, unloaded ground is simply "not a spot".
            net.minecraft.core.BlockPos far = new net.minecraft.core.BlockPos(1_000_000, 64, 1_000_000);
            check(!level.hasChunk(far.getX() >> 4, far.getZ() >> 4), "test setup: that chunk should not be loaded");
            check(!com.foglurker.brain.SpotFinder.isDry(level, far), "unloaded ground must not count as a dry spot");
            check(!level.hasChunk(far.getX() >> 4, far.getZ() >> 4), "checking for water loaded a chunk");
            h.succeed();
        });
    }

    /** The fog must do its job at every render distance a player can pick: 2 to 32 chunks. */
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "night", timeoutTicks = 100)
    public void fogWorksFromTwoToThirtyTwoChunks(GameTestHelper h) {
        logged(h, () -> {
            float[] stages = {0.15F, 0.3F, 0.6F, 0.85F, 1.0F}; // watching, stalking, luring, attacking, thickest
            for (int chunks = 2; chunks <= 32; chunks++) {
                float view = chunks * 16F;
                String rd = chunks + " chunks: ";
                check(com.foglurker.util.FogCurve.far(0F, view) == view, rd + "no fog must leave the view alone");
                check(com.foglurker.util.FogCurve.far(0.01F, view) > view * 0.9F, rd + "the fog must ease in, not pop");
                float startNear = com.foglurker.util.FogCurve.near(0.01F, com.foglurker.util.FogCurve.far(0.01F, view), view - 4F);
                check(startNear > (view - 4F) * 0.9F, rd + "where the fog starts must ease in too, not jump (" + startNear + ")");
                float last = view;
                for (float f : stages) {
                    float far = com.foglurker.util.FogCurve.far(f, view);
                    float near = com.foglurker.util.FogCurve.near(f, far, view - 4F);
                    check(far < view * 0.85F, rd + "fog " + f + " should be clearly visible, but you still see " + far + " of " + view);
                    check(far <= last + 1e-4F, rd + "thicker fog must never let you see further (" + far + " after " + last + ")");
                    check(far >= Math.min(view, com.foglurker.util.FogCurve.MIN_VIEW) - 1e-4F, rd + "fog " + f + " leaves only " + far + " blocks");
                    check(near >= 0F && near < far, rd + "the fog must start in front of where it ends (" + near + " / " + far + ")");
                    last = far;
                }
                float stalk = com.foglurker.util.FogCurve.far(0.3F, view);
                float attack = com.foglurker.util.FogCurve.far(0.85F, view);
                check(stalk <= 85F, rd + "stalking fog must not be pushed out of sight by a long render distance (" + stalk + ")");
                check(attack <= 12F, rd + "attack fog should close in to about 12 blocks or less, got " + attack);
            }
            // Odd inputs never produce nonsense.
            check(com.foglurker.util.FogCurve.far(Float.NaN, 192F) == 192F, "NaN fog must be ignored");
            check(com.foglurker.util.FogCurve.far(0.5F, 0F) == 0F, "a zero view must stay zero");
            check(com.foglurker.util.FogCurve.far(5F, 192F) == com.foglurker.util.FogCurve.far(1F, 192F), "fog above 1 is treated as 1");
            check(com.foglurker.util.FogCurve.far(1F, 1024F) <= 12F, "64 chunks works too");
            h.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "meet", timeoutTicks = 1200)
    public void nightMeetingRunThenItKills(GameTestHelper h) {
        logged(h, () -> {
            // Your heartbeat at the meeting: the closer it is, the faster.
            check(LurkerBrain.heartbeatGap(2) < LurkerBrain.heartbeatGap(10) && LurkerBrain.heartbeatGap(10) < LurkerBrain.heartbeatGap(20)
                    && LurkerBrain.heartbeatGap(2) >= 6, "the heartbeat should speed up as it gets closer");
            flatten(h, 24);
            MinecraftServer server = h.getLevel().getServer();
            server.setDifficulty(Difficulty.NORMAL, true);
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(server, p);
            h.runAfterDelay(80, () -> logged(h, () -> {
                p.setHealth(20F);
                FogLurkerEntity l = LurkerDirector.spawnNightMeeting(p, true);
                check(l != null, "no spot for the night meeting");
                l.brain().forceKickScene(false); // (the rare kick ending is tested on its own)
                check(l.brain().encounter().mode() == LurkerBrain.Mode.NIGHT_MEETING && l.getDisguise() == Disguise.CRAWLER,
                        "it should be the pale crawler, meeting them");
                check(l.distanceTo(p) <= 14, "it should be right in front of them, it is " + l.distanceTo(p) + " away");
                h.runAfterDelay(LurkerBrain.MEETING_RUN + 2, () -> logged(h, () -> {
                    check(l.brain().phase() == LurkerBrain.Phase.GREET && p.getHealth() >= 20F,
                            "it must not touch them before the head start is over (" + l.brain().describe() + ")");
                }));
                h.runAfterDelay(LurkerBrain.MEETING_CHASE - 10, () -> logged(h, () -> {
                    check(l.brain().phase() == LurkerBrain.Phase.GREET && p.getHealth() >= 20F,
                            "5 seconds after RUN! it should only just be setting off");
                }));
                h.runAfterDelay(LurkerBrain.MEETING_CHASE + 5, () -> h.succeedWhen(() -> {
                    check(p.isDeadOrDying(), "once it catches them they die instantly (" + l.brain().describe() + ")");
                    l.brain().vanish(true);
                }));
            }));
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "meet2", timeoutTicks = 800)
    public void nightMeetingSometimesMeansIt(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 24);
            MinecraftServer server = h.getLevel().getServer();
            server.setDifficulty(Difficulty.NORMAL, true);
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(server, p);
            h.runAfterDelay(80, () -> logged(h, () -> {
                p.setHealth(20F);
                FogLurkerEntity l = LurkerDirector.spawnNightMeeting(p, false);
                check(l != null, "no spot for the night meeting");
                h.runAfterDelay(LurkerBrain.MEETING_LEAVE + 40, () -> logged(h, () -> {
                    check(l.isRemoved() || l.isFlopped(), "when it means it, it leaves after talking (" + l.brain().describe() + ")");
                    check(p.getHealth() >= 20F, "it promised not to hurt them");
                    check(LurkerDirector.leftAloneTicks(p) == 0, "no chase, so no 15 minute pass");
                    h.succeed();
                }));
            }));
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "meet3", timeoutTicks = 800)
    public void outrunTheNightMeetingAndItLeavesYouAlone(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 24);
            MinecraftServer server = h.getLevel().getServer();
            server.setDifficulty(Difficulty.NORMAL, true);
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(server, p);
            h.runAfterDelay(80, () -> logged(h, () -> {
                p.setHealth(20F);
                FogLurkerEntity l = LurkerDirector.spawnNightMeeting(p, true);
                check(l != null, "no spot for the night meeting");
                l.brain().forceKickScene(false); // (the rare kick ending is tested on its own)
                h.runAfterDelay(LurkerBrain.MEETING_CHASE + 3, () -> logged(h, () -> {
                    check(l.brain().phase() == LurkerBrain.Phase.ATTACK, "the chase should have started");
                    l.brain().vanish(false); // as if it lost them
                    long left = LurkerDirector.leftAloneTicks(p);
                    check(left > LurkerBrain.MEETING_IMMUNITY_TICKS - 40 && left <= LurkerBrain.MEETING_IMMUNITY_TICKS,
                            "getting away should mean 15 minutes of peace, got " + left + " ticks");
                    check(!LurkerDirector.freeCandidates(server).contains(p), "nothing should come for them for 15 minutes");
                    h.succeed();
                }));
            }));
        });
    }

    // ------------------------------------------------------------------ the big one, the stray and the kick

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "bigone", timeoutTicks = 400)
    public void theBigOneStandsTallerThanTreesAndHangsUnderThem(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 24);
            MinecraftServer server = h.getLevel().getServer();
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(server, p);
            h.runAfterDelay(20, () -> logged(h, () -> {
                FogLurkerEntity stander = LurkerDirector.spawnPale(p, LurkerDirector.Forced.HIDE);
                check(stander != null, "no spot for a watcher");
                check(stander.getForm() == FogLurkerEntity.FORM_BIG, "/foglurker force calls up the big one");
                stander.brain().standForTests();
                check(stander.isBig() && stander.isStanding(), "only the big one stands up tall");
                check(Math.abs(stander.getBbHeight() - FogLurkerEntity.STANDING_HEIGHT) < 0.01F,
                        "standing it should be " + FogLurkerEntity.STANDING_HEIGHT + " blocks tall, is " + stander.getBbHeight());
                check(FogLurkerEntity.STANDING_HEIGHT > 8F, "taller than an oak");
                stander.brain().vanish(true);
                // Everything that shows its real shape is the big one now (only the stray and the kicked one are old).
                FogLurkerEntity plain = LurkerDirector.spawn(p, Disguise.CRAWLER, Boolean.FALSE);
                check(plain != null && plain.getForm() == FogLurkerEntity.FORM_BIG, "a plain appearance should be the big one");
                plain.discard();
                FogLurkerEntity meet = LurkerDirector.spawnNightMeeting(p, true);
                check(meet != null, "no spot for a night meeting");
                meet.brain().forceKickScene(false);
                check(meet.getForm() == FogLurkerEntity.FORM_BIG, "the night meeting is the big one (unless it ends with the kick)");
                meet.discard();

                // A branch 6 blocks up, 6 blocks from them: it hangs under it, upside down, and stays there.
                net.minecraft.core.BlockPos leaf = h.absolutePos(new net.minecraft.core.BlockPos(7, 6, 1));
                h.getLevel().setBlock(leaf, net.minecraft.world.level.block.Blocks.OAK_LEAVES.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true), 3);
                FogLurkerEntity hanger = LurkerDirector.spawnPale(p, LurkerDirector.Forced.HIDE);
                check(hanger != null, "no spot for a second watcher");
                Vec3 spot = new Vec3(leaf.getX() + 0.5, leaf.getY() - FogLurkerEntity.HANGING_HEIGHT - 0.01, leaf.getZ() + 0.5);
                hanger.brain().hangForTests(spot);
                h.runAfterDelay(40, () -> logged(h, () -> {
                    check(hanger.isBig() && hanger.isHanging(), "the big one should be hanging (" + hanger.brain().describe() + ")");
                    check(Math.abs(hanger.getY() - spot.y) < 0.05, "it should not fall: y " + hanger.getY() + " vs " + spot.y);
                    check(Math.abs(hanger.getBbHeight() - FogLurkerEntity.HANGING_HEIGHT) < 0.01F, "hanging hitbox");
                    hanger.brain().vanish(true);
                    h.succeed();
                }));
            }));
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "stray", timeoutTicks = 800)
    public void feedTheStrayThenTheBigOneFollowsAndSprintingSetsItOff(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 24);
            MinecraftServer server = h.getLevel().getServer();
            server.setDifficulty(Difficulty.NORMAL, true);
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(server, p);
            h.runAfterDelay(40, () -> logged(h, () -> {
                p.setHealth(20F);
                FogLurkerEntity stray = LurkerDirector.spawnStray(p);
                check(stray != null, "no spot for the stray");
                check(stray.getForm() == FogLurkerEntity.FORM_BRUISED, "the stray is the old one, bruised and beaten up");
                check(stray.brain().encounter().mode() == LurkerBrain.Mode.STRAY && !stray.brain().encounter().willAttack(),
                        "the stray itself never attacks");
                p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
                check(!stray.brain().onInteract(p, InteractionHand.MAIN_HAND), "it only eats meat");
                p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BEEF, 3));
                check(stray.brain().onInteract(p, InteractionHand.MAIN_HAND), "it should eat the beef");
                check(stray.brain().timesFed() == 1 && p.getMainHandItem().getCount() == 2, "one piece of beef eaten");
                check(LurkerBrain.isMeat(new ItemStack(Items.ROTTEN_FLESH)) && !LurkerBrain.isMeat(new ItemStack(Items.BREAD)),
                        "meat like a dog: rotten flesh yes, bread no");
                h.runAfterDelay(LurkerBrain.STRAY_CONTENT + 5, () -> logged(h, () -> {
                    FogLurkerEntity big = stray.brain().partner();
                    check(big != null && !big.isRemoved(), "after it ate, the big one should be behind them");
                    check(big.isBig() && big.brain().encounter().mode() == LurkerBrain.Mode.FOLLOWER, "the big one, following");
                    check(big.distanceTo(p) < 8, "right behind them, " + big.distanceTo(p) + " away");
                    h.runAfterDelay(70, () -> logged(h, () -> {
                        check(stray.isRemoved() || stray.brain().isEnded() || stray.distanceTo(p) > 5,
                                "the stray should have run off in fear");
                        check(big.brain().phase() == LurkerBrain.Phase.LURK && p.getHealth() >= 20F,
                                "while they keep still it only stands there (" + big.brain().describe() + ")");
                        check(big.isStanding() && !big.brain().noticed(), "it stands tall behind them, waiting");
                        p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, big.getEyePosition());
                        h.runAfterDelay(3, () -> logged(h, () -> {
                            check(big.brain().noticed() && big.isStanding(), "turning round to face it: it noticed (and still stares)");
                            h.runAfterDelay(LurkerBrain.NOTICE_STARE + 3, () -> logged(h, () -> {
                                check(big.brain().shrank() && !big.isStanding() && big.brain().phase() == LurkerBrain.Phase.LURK,
                                        "after staring a few seconds it sinks down smaller, still waiting (" + big.brain().describe() + ")");
                                p.setSprinting(true);
                                h.runAfterDelay(3, () -> logged(h, () -> {
                                    check(big.brain().phase() == LurkerBrain.Phase.ATTACK, "running sets it off (" + big.brain().describe() + ")");
                                    p.setSprinting(false);
                                    big.brain().vanish(true);
                                    h.succeed();
                                }));
                            }));
                        }));
                    }));
                }));
            }));
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "stray2", timeoutTicks = 600)
    public void hitTheBigOneAndItComesForYou(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 24);
            MinecraftServer server = h.getLevel().getServer();
            server.setDifficulty(Difficulty.NORMAL, true);
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(server, p);
            h.runAfterDelay(40, () -> logged(h, () -> {
                FogLurkerEntity stray = LurkerDirector.spawnStray(p);
                check(stray != null, "no spot for the stray");
                FogLurkerEntity big = LurkerDirector.spawnBigBehind(p, stray);
                check(big != null, "no room behind them");
                h.runAfterDelay(60, () -> logged(h, () -> {
                    check(big.brain().phase() == LurkerBrain.Phase.LURK, "it should still be following");
                    big.hurt(big.damageSources().playerAttack(p), 1F);
                    check(big.brain().phase() == LurkerBrain.Phase.ATTACK, "hitting it sets it off");
                    big.brain().vanish(true);
                    stray.brain().vanish(true);
                    h.succeed();
                }));
            }));
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "meetkick", timeoutTicks = 1200)
    public void theGroundRumblesAndTheBigOneKicksTheOldOneAway(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 24);
            MinecraftServer server = h.getLevel().getServer();
            server.setDifficulty(Difficulty.NORMAL, true);
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(server, p);
            h.runAfterDelay(80, () -> logged(h, () -> {
                p.setHealth(20F);
                FogLurkerEntity old = LurkerDirector.spawnNightMeeting(p, true);
                check(old != null, "no spot for the night meeting");
                old.brain().forceKickScene(true);
                check(old.brain().isKickScene() && old.getForm() == FogLurkerEntity.FORM_OLD, "the old one, at the meeting");
                h.runAfterDelay(LurkerBrain.MEETING_RUN + LurkerBrain.KICK_RUMBLE + 3, () -> logged(h, () -> {
                    FogLurkerEntity big = old.brain().partner();
                    check(big != null && big.isBig() && big.brain().encounter().mode() == LurkerBrain.Mode.KICKER,
                            "the ground rumbles: the big one should be on its way (" + old.brain().describe() + ")");
                    check(old.brain().phase() == LurkerBrain.Phase.GREET && p.getHealth() >= 20F, "the old one stops: it never chases");
                    h.runAfterDelay(LurkerBrain.MEETING_CHASE - LurkerBrain.MEETING_RUN, () -> logged(h, () -> {
                        check(old.brain().phase() == LurkerBrain.Phase.GREET || old.brain().wasKicked(),
                                "past the usual head start the old one still must not chase");
                    }));
                    Vec3[] kickedFrom = {null};
                    boolean[] stoodToKick = {false};
                    h.succeedWhen(() -> {
                        if (kickedFrom[0] == null && old.brain().wasKicked()) {
                            kickedFrom[0] = old.position();
                            stoodToKick[0] = big.isStanding();
                        }
                        check(old.brain().wasKicked(), "the big one should have kicked the old one away");
                        check(stoodToKick[0], "it kicks standing up, taller than the trees");
                        check(old.brain().isEnded() || old.isRemoved(), "the old one flies, lands and digs itself away");
                        double flown = Math.sqrt(old.position().subtract(kickedFrom[0]).horizontalDistanceSqr());
                        check(flown >= 6.0, "kicked, not shoved: it should fly at least 6 blocks, went " + String.format("%.1f", flown));
                        check(big.brain().phase() == LurkerBrain.Phase.ATTACK, "then it comes for them");
                        com.foglurker.FogLurkerMod.LOGGER.info("Kicked {} blocks", String.format("%.1f", flown));
                        big.brain().vanish(true);
                        old.brain().vanish(true);
                    });
                }));
            }));
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "towergaze", timeoutTicks = 600)
    public void theBigOneStaresInAtTheTowerThenStompsOff(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 24);
            MinecraftServer server = h.getLevel().getServer();
            server.setDifficulty(Difficulty.NORMAL, true);
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(server, p);
            h.runAfterDelay(40, () -> logged(h, () -> {
                p.setHealth(20F);
                check(LurkerDirector.TOWER_SIGHTING_CHANCE == 0.05F, "5% per tower");
                var box = net.minecraft.world.level.levelgen.structure.BoundingBox.fromCorners(
                        p.blockPosition().offset(-4, -1, -4), p.blockPosition().offset(4, 20, 4));
                // From high up the tower too (standing on its deck, 12 blocks over the ground).
                net.minecraft.core.BlockPos deck = p.blockPosition().above(11);
                h.getLevel().setBlock(deck, net.minecraft.world.level.block.Blocks.OAK_PLANKS.defaultBlockState(), 3);
                p.teleportTo(p.getX(), deck.getY() + 1, p.getZ());
                FogLurkerEntity high = LurkerDirector.spawnTowerGazer(p, box);
                check(high != null, "it should find ground outside the tower even from up on the deck");
                check(high.getY() < deck.getY() - 5, "on the ground, not up by the deck: y " + high.getY() + " at " + high.blockPosition().toShortString() + ", deck " + deck.toShortString() + ", player " + p.blockPosition().toShortString() + ", box " + box + ", below " + h.getLevel().getBlockState(high.blockPosition().below()));
                high.discard();
                p.teleportTo(p.getX(), deck.getY() - 11, p.getZ());
                h.getLevel().setBlock(deck, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                FogLurkerEntity big = LurkerDirector.spawnTowerGazer(p, box);
                check(big != null, "no spot outside the tower");
                check(big.isBig() && !big.brain().encounter().willAttack(), "the big one, and it never attacks");
                check(!box.inflatedBy(2).isInside(big.blockPosition()), "it stands outside the tower, not in it");
                h.runAfterDelay(30, () -> logged(h, () -> {
                    check(big.isStanding(), "it should stand up tall, staring (" + big.brain().describe() + ")");
                    check(!big.brain().isStompingAway(), "it stares a while first");
                    Vec3 was = big.position();
                    big.hurt(big.damageSources().playerAttack(p), 1F); // hitting it only makes it go
                    h.runAfterDelay(60, () -> logged(h, () -> {
                        check(big.isRemoved() || big.brain().isStompingAway(),
                                "it should be stomping off (" + big.brain().describe() + ")");
                        check(p.getHealth() >= 20F, "it never touches them");
                        h.succeedWhen(() -> check(big.isRemoved(), "it is gone into the fog after a while"));
                    }));
                }));
            }));
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "stray3", timeoutTicks = 600)
    public void keepStillAndTheBigOneLeavesYouAlone(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 24);
            MinecraftServer server = h.getLevel().getServer();
            server.setDifficulty(Difficulty.NORMAL, true);
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(server, p);
            h.runAfterDelay(40, () -> logged(h, () -> {
                p.setHealth(20F);
                FogLurkerEntity stray = LurkerDirector.spawnStray(p);
                check(stray != null, "no spot for the stray");
                FogLurkerEntity big = LurkerDirector.spawnBigBehind(p, stray);
                check(big != null, "no room behind them");
                h.runAfterDelay(LurkerBrain.STILL_TICKS / 2, () -> logged(h, () ->
                        check(!big.isRemoved() && !big.brain().noticed(), "halfway through it is still waiting behind them")));
                h.runAfterDelay(LurkerBrain.STILL_TICKS + 10, () -> logged(h, () -> {
                    check(big.isRemoved() || big.brain().isEnded(), "they kept perfectly still: it should leave them alone (" + big.brain().describe() + ")");
                    check(p.getHealth() >= 20F, "and never touch them");
                    check(LurkerDirector.leftAloneTicks(p) == 0, "keeping still is not outrunning it: no 15 minute pass");
                    if (!stray.isRemoved()) {
                        stray.brain().vanish(true);
                    }
                    h.succeed();
                }));
            }));
        });
    }

    /** Points the player's eyes straight at the creature's middle. */
    private static void lookStraightAt(ServerPlayer p, net.minecraft.world.entity.Entity e) {
        Vec3 to = new Vec3(e.getX(), e.getY(0.6), e.getZ()).subtract(p.getEyePosition());
        double flat = Math.sqrt(to.x * to.x + to.z * to.z);
        p.setYRot((float) (Math.atan2(to.z, to.x) * 180 / Math.PI) - 90F);
        p.setYHeadRot(p.getYRot());
        p.setXRot((float) (-Math.atan2(to.y, flat) * 180 / Math.PI));
    }

    /** A command source that keeps what it is told, for checking a command's answer. */
    private static final class Heard implements net.minecraft.commands.CommandSource {
        final List<String> lines = new ArrayList<>();

        @Override
        public void sendSystemMessage(net.minecraft.network.chat.Component c) {
            lines.add(c.getString());
        }

        @Override
        public boolean acceptsSuccess() {
            return true;
        }

        @Override
        public boolean acceptsFailure() {
            return true;
        }

        @Override
        public boolean shouldInformAdmins() {
            return false;
        }
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "treehang", timeoutTicks = 200)
    public void treeHangNeedsATreeThenHangsFromIt(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 24);
            MinecraftServer server = h.getLevel().getServer();
            server.setDifficulty(Difficulty.NORMAL, true);
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(server, p);
            h.runAfterDelay(40, () -> logged(h, () -> {
                ServerLevel level = h.getLevel();
                // No trees in the field: the command says so.
                Heard heard = new Heard();
                var ops = server.createCommandSourceStack().withSource(heard).withPermission(2);
                server.getCommands().performPrefixedCommand(ops, "foglurker spawn tree-hang " + p.getGameProfile().getName());
                check(heard.lines.contains("no suitable trees found"), "with no trees about it should say \"no suitable trees found\", said " + heard.lines);
                // A canopy of leaves 6 blocks up, all round them (not right over their head).
                net.minecraft.core.BlockPos base = p.blockPosition();
                for (int dx = -14; dx <= 14; dx++) {
                    for (int dz = -14; dz <= 14; dz++) {
                        if (Math.max(Math.abs(dx), Math.abs(dz)) >= 5) {
                            level.setBlock(base.offset(dx, 6, dz), net.minecraft.world.level.block.Blocks.OAK_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true), 2);
                        }
                    }
                }
                heard.lines.clear();
                server.getCommands().performPrefixedCommand(ops, "foglurker spawn tree-hang " + p.getGameProfile().getName());
                FogLurkerEntity big = null;
                for (FogLurkerEntity l : LurkerDirector.active()) {
                    if (l.brain() != null && l.brain().targetId().equals(p.getUUID())) {
                        big = l;
                    }
                }
                check(big != null, "under the trees it should appear: " + heard.lines);
                FogLurkerEntity hung = big;
                h.runAfterDelay(5, () -> logged(h, () -> {
                check(hung.isBig() && hung.isHanging(), "the big one, hanging upside down");
                check(Math.abs(hung.getY() + FogLurkerEntity.HANGING_HEIGHT - (base.getY() + 6)) < 0.1,
                        "its top against the leaves: y " + hung.getY());
                double flat = Math.hypot(hung.getX() - p.getX(), hung.getZ() - p.getZ());
                check(flat >= 4.5 && flat <= 15, "near them, not over their head: " + flat);
                hung.brain().vanish(true);
                for (int dx = -14; dx <= 14; dx++) {
                    for (int dz = -14; dz <= 14; dz++) {
                        level.setBlock(base.offset(dx, 6, dz), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
                    }
                }
                h.succeed();
                }));
            }));
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "upright", timeoutTicks = 400)
    public void theUprightOneComesWhenLookedAtThroughYourOwnEyes(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 36); // (it stands up to 32 blocks off: all of it inside the field)
            MinecraftServer server = h.getLevel().getServer();
            server.setDifficulty(Difficulty.NORMAL, true);
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(server, p);
            h.runAfterDelay(80, () -> logged(h, () -> {
                p.setHealth(20F);
                p.setYRot(0F);
                FogLurkerEntity big = LurkerDirector.spawnUpright(p, true);
                check(big != null, "no spot for it");
                check(big.isBig() && big.brain().encounter().mode() == LurkerBrain.Mode.UPRIGHT, "the big one, upright");
                h.runAfterDelay(15, () -> logged(h, () -> {
                    check(big.isUpright() && !big.isStanding(), "risen up at its normal size, not taller than the trees");
                    check(Math.abs(big.getBbHeight() - FogLurkerEntity.UPRIGHT_HEIGHT) < 0.01, "about three blocks tall: " + big.getBbHeight());
                    // In F5 (third person), looking at it does not count.
                    com.foglurker.world.CameraModes.set(p.getUUID(), false);
                    lookStraightAt(p, big);
                    h.runAfterDelay(20, () -> logged(h, () -> {
                        check(big.brain().phase() == LurkerBrain.Phase.LURK && big.isUpright(),
                                "looked at from third person: it should still stand there (" + big.brain().describe() + ")");
                        com.foglurker.world.CameraModes.set(p.getUUID(), true);
                        lookStraightAt(p, big);
                        h.runAfterDelay(10, () -> logged(h, () -> {
                            Vec3 to = new Vec3(big.getX(), big.getY(0.6), big.getZ()).subtract(p.getEyePosition());
                            check(big.brain().phase() == LurkerBrain.Phase.ATTACK, "looked straight at: it comes for them (" + big.brain().describe()
                                    + "; dot " + String.format("%.3f", p.getViewVector(1F).dot(to.normalize())) + ", sight " + p.hasLineOfSight(big)
                                    + ", yaw " + p.getYRot() + "/" + p.getYHeadRot() + ", pitch " + p.getXRot() + ", dist " + String.format("%.1f", to.length()) + ")");
                            check(!big.isUpright(), "down onto all fours");
                            big.brain().vanish(true);
                            com.foglurker.world.CameraModes.forget(p.getUUID());
                            h.succeed();
                        }));
                    }));
                }));
            }));
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "upright2", timeoutTicks = 900)
    public void theUprightOneThatNeverAttacksIsGoneAfterThirtySeconds(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 36); // (it stands up to 32 blocks off: all of it inside the field)
            MinecraftServer server = h.getLevel().getServer();
            server.setDifficulty(Difficulty.NORMAL, true);
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(server, p);
            h.runAfterDelay(80, () -> logged(h, () -> {
                p.setHealth(20F);
                FogLurkerEntity big = LurkerDirector.spawnUpright(p, false);
                check(big != null, "no spot for it");
                // They never look at it.
                lookStraightAt(p, big);
                p.setYRot(p.getYRot() + 180F);
                p.setYHeadRot(p.getYRot());
                h.runAfterDelay(LurkerBrain.UPRIGHT_TICKS - 40, () -> logged(h, () ->
                        check(!big.brain().isEnded() && big.isUpright(), "it stands there the whole 30 seconds")));
                h.runAfterDelay(LurkerBrain.UPRIGHT_TICKS + 30, () -> logged(h, () -> {
                    check(big.isRemoved() || big.brain().isEnded(), "after 30 seconds it is gone (" + big.brain().describe() + ")");
                    check(p.getHealth() >= 20F, "and it never touched them");
                    h.succeed();
                }));
            }));
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "nights", timeoutTicks = 200)
    public void itComesOnceOnEveryOtherNight(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 24);
            MinecraftServer server = h.getLevel().getServer();
            server.setDifficulty(Difficulty.NORMAL, true);
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(server, p);
            h.runAfterDelay(80, () -> logged(h, () -> {
                check(LurkerDirector.isVisitNight(0) && !LurkerDirector.isVisitNight(1) && LurkerDirector.isVisitNight(2)
                        && !LurkerDirector.isVisitNight(3), "nights 1 and 3 it comes, nights 2 and 4 it does not");
                ServerLevel ow = server.overworld();
                long time = ow.getDayTime();
                boolean cycle = ow.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DAYLIGHT);
                FogLurkerSavedData data = FogLurkerSavedData.get(server);
                long visited = data.nightVisited();
                boolean owed = data.nextIsGuaranteed();
                ow.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DAYLIGHT).set(true, server);
                // (The strict rhythm: no jitter and no quiet spell, which have tests of their own.)
                com.foglurker.brain.QuietSpells.jitterForTests = 0;
                com.foglurker.brain.QuietSpells.stop(data);
                try {
                    java.util.function.Supplier<Long> mine = () -> LurkerDirector.active().stream()
                            .filter(l -> l.brain() != null && !l.brain().isEnded() && l.brain().targetId().equals(p.getUUID())).count();
                    // Late on the 11th night (a visit night): it comes at once, once.
                    ow.setDayTime(24000L * 10 + 22500);
                    data.setNightVisited(-1);
                    check(LurkerDirector.nightSchedule(server, data), "at night it keeps its schedule");
                    check(data.nightVisited() == 10 && mine.get() == 1, "on a visit night it should come: visited " + data.nightVisited() + ", " + mine.get());
                    LurkerDirector.active().forEach(l -> {
                        if (l.brain() != null) {
                            l.brain().vanish(true);
                        }
                    });
                    LurkerDirector.leaveAlone(p, 0);
                    check(LurkerDirector.nightSchedule(server, data) && mine.get() == 0, "once a night: not again the same night");
                    // The 12th night: never.
                    ow.setDayTime(24000L * 11 + 22500);
                    check(LurkerDirector.nightSchedule(server, data) && mine.get() == 0 && data.nightVisited() == 10,
                            "on the nights between it does not come");
                    // By day the usual rolls go on.
                    ow.setDayTime(24000L * 11 + 6000);
                    check(!LurkerDirector.nightSchedule(server, data) && mine.get() == 0, "by day: the usual rolls (and nothing from the schedule)");
                    // /time set takes the day count back to 0: the record of night 10 must not block every night until
                    // the count catches up again.
                    ow.setDayTime(22500);
                    check(LurkerDirector.nightSchedule(server, data) && data.nightVisited() < 10,
                            "after /time set the old night is forgotten: visited " + data.nightVisited());
                    LurkerDirector.active().forEach(l -> {
                        if (l.brain() != null) {
                            l.brain().vanish(true);
                        }
                    });
                } finally {
                    com.foglurker.brain.QuietSpells.jitterForTests = -1;
                    ow.setDayTime(time);
                    ow.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DAYLIGHT).set(cycle, server);
                    data.setNightVisited(visited);
                    data.setGuaranteedNext(owed);
                }
                h.succeed();
            }));
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "whispers", timeoutTicks = 200)
    public void itWhispersInYourEar(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 24);
            MinecraftServer server = h.getLevel().getServer();
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(server, p);
            h.runAfterDelay(40, () -> logged(h, () -> {
                check(com.foglurker.registry.ModSounds.WHISPER_SEE.get() != null && com.foglurker.registry.ModSounds.WHISPER_SCARED.get() != null
                        && com.foglurker.registry.ModSounds.WHISPER_HOUSE.get() != null, "the three whispers are registered");
                check(com.foglurker.brain.Hauntings.run(com.foglurker.brain.Hauntings.Kind.WHISPER, p, FogLurkerSavedData.get(server),
                        RandomSource.create(5)), "the whisper haunting runs for someone who can hear it");
                h.succeed();
            }));
        });
    }

    // ------------------------------------------------------------------ the quieter hauntings (2.3.0)

    /** Puts back what a test changed in a player's profile: their home, the chests they opened, the omens. */
    private static Runnable keepProfile(com.foglurker.learning.PlayerBehaviorProfile prof) {
        net.minecraft.nbt.CompoundTag omens = prof.omens.save();
        boolean known = prof.homeKnown;
        int x = prof.homeX;
        int y = prof.homeY;
        int z = prof.homeZ;
        String dim = prof.homeDim;
        boolean bed = prof.homeFromBed;
        List<Long> opened = new ArrayList<>(prof.openedContainers);
        return () -> {
            prof.omens.load(omens);
            prof.homeKnown = known;
            prof.homeX = x;
            prof.homeY = y;
            prof.homeZ = z;
            prof.homeDim = dim;
            prof.homeFromBed = bed;
            prof.openedContainers.clear();
            prof.openedContainers.addAll(opened);
        };
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "journal", timeoutTicks = 200)
    public void theJournalWritesWhereYouHaveBeen(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 24);
            MinecraftServer server = h.getLevel().getServer();
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(server, p);
            h.runAfterDelay(20, () -> logged(h, () -> {
                FogLurkerSavedData data = FogLurkerSavedData.get(server);
                var prof = data.profile(p.getUUID());
                Runnable restore = keepProfile(prof);
                try {
                    prof.omens.load(new net.minecraft.nbt.CompoundTag());
                    RandomSource r = RandomSource.create(7);
                    long now = h.getLevel().getGameTime();
                    // Not enough to write about yet: no journal on its own.
                    check(!com.foglurker.brain.Omens.journal(p, data, r, false), "no journal before there is anything in it");
                    // Where they are: written down once, and not again until they move on or go somewhere new.
                    check(com.foglurker.brain.Omens.noteWhere(p, prof, now, r), "the first note about where they are");
                    check(prof.omens.notes.size() == 1 && prof.omens.notes.getLast().startsWith("day "), "a dated note");
                    check(prof.omens.notes.getLast().contains("under"), "deep in the test pocket it says they were underground: "
                            + prof.omens.notes.getLast());
                    check(!com.foglurker.brain.Omens.noteWhere(p, prof, now, r), "nothing new to write while they stand still");
                    // The journal: theirs, with the cover and every note, rewritten as notes come in.
                    check(com.foglurker.brain.Omens.journal(p, data, r, true), "the journal is handed over");
                    ItemStack book = ItemStack.EMPTY;
                    for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
                        if (p.getUUID().equals(com.foglurker.util.Ver.journalOwner(p.getInventory().getItem(i)))) {
                            book = p.getInventory().getItem(i);
                        }
                    }
                    check(!book.isEmpty() && book.is(net.minecraft.world.item.Items.WRITTEN_BOOK), "their journal is in their inventory");
                    check(com.foglurker.util.Ver.journalRev(book) == prof.omens.rev, "written up to the newest note");
                    prof.omens.note("day 1, night.\n\ntest note");
                    check(com.foglurker.util.Ver.journalRev(book) != prof.omens.rev, "a new note it has not got yet");
                    check(com.foglurker.brain.Omens.syncJournal(p, prof.omens, now), "it is found on them");
                    check(com.foglurker.util.Ver.journalRev(book) == prof.omens.rev, "and gets the new note");
                    check(com.foglurker.brain.Omens.journalPages(prof.omens).size() == prof.omens.notes.size() + 1, "a cover and every note");
                    // Someone else's journal is never written in.
                    ItemStack other = com.foglurker.util.Ver.journal("x", "y", UUID.randomUUID(), -5, List.of("a"));
                    p.getInventory().setItem(30, other);
                    com.foglurker.brain.Omens.syncJournal(p, prof.omens, now);
                    check(com.foglurker.util.Ver.journalRev(p.getInventory().getItem(30)) == -5, "another player's journal is left alone");
                    // It survives a restart.
                    var copy = new com.foglurker.learning.OmenNotes();
                    copy.load(prof.omens.save());
                    check(new ArrayList<>(copy.notes).equals(new ArrayList<>(prof.omens.notes)) && copy.rev == prof.omens.rev && copy.journalGiven, "saved and loaded again");
                    // The new kinds of haunting all run (or politely decline) without trouble for someone without the mod.
                    for (var kind : List.of(com.foglurker.brain.Hauntings.Kind.FAKE_SAVE, com.foglurker.brain.Hauntings.Kind.WINDOW_FACE,
                            com.foglurker.brain.Hauntings.Kind.TAKE, com.foglurker.brain.Hauntings.Kind.GIVE_BACK,
                            com.foglurker.brain.Hauntings.Kind.JOURNAL)) {
                        com.foglurker.brain.Hauntings.run(kind, p, data, r);
                    }
                    check(!com.foglurker.brain.Omens.fakeSave(p, data, r, true), "no fake save screen for a game without the mod");
                    check(!com.foglurker.brain.Omens.windowFace(p, data, r, true), "no faces for a game without the mod");
                } finally {
                    p.getInventory().clearContent();
                    restore.run();
                }
                h.succeed();
            }));
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "takes", timeoutTicks = 200)
    public void itTakesSomethingFromYourChestAndGivesItBackInTheFog(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 36);
            MinecraftServer server = h.getLevel().getServer();
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(server, p);
            h.runAfterDelay(20, () -> logged(h, () -> {
                ServerLevel level = h.getLevel();
                FogLurkerSavedData data = FogLurkerSavedData.get(server);
                var prof = data.profile(p.getUUID());
                Runnable restore = keepProfile(prof);
                net.minecraft.core.BlockPos chestPos = h.absolutePos(new net.minecraft.core.BlockPos(4, 1, 4));
                try {
                    prof.omens.load(new net.minecraft.nbt.CompoundTag());
                    prof.sleptAt(com.foglurker.util.Ver.dim(level), h.absolutePos(new net.minecraft.core.BlockPos(2, 1, 2)));
                    level.setBlockAndUpdate(chestPos, net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState());
                    var chest = (net.minecraft.world.level.block.entity.ChestBlockEntity) level.getBlockEntity(chestPos);
                    chest.setItem(0, new ItemStack(net.minecraft.world.item.Items.DIAMOND, 3));
                    chest.setItem(1, new ItemStack(net.minecraft.world.item.Items.DIAMOND_SWORD));
                    chest.setItem(2, new ItemStack(net.minecraft.world.item.Items.TORCH, 5));
                    RandomSource r = RandomSource.create(3);
                    // A chest they never opened themselves is never touched.
                    check(!com.foglurker.brain.Omens.take(p, data, r, true), "not from a chest they never opened");
                    prof.openedContainer(chestPos);
                    // Never while they could see it happen.
                    check(!com.foglurker.brain.Omens.take(p, data, r, false), "not while they stand right by it");
                    check(com.foglurker.brain.Omens.take(p, data, r, true), "it takes something");
                    check(chest.getItem(2).getCount() == 4, "one torch is gone: " + chest.getItem(2));
                    check(chest.getItem(0).getCount() == 3 && !chest.getItem(1).isEmpty(), "the diamonds and the sword are never taken");
                    check(prof.omens.taken.size() == 1 && prof.omens.taken.peekFirst().equals("minecraft:torch"), "it remembers the torch");
                    check(prof.omens.notes.getLast().contains("torch"), "and writes it down: " + prof.omens.notes.getLast());
                    // Not given back before it is dark, far from home and some time has passed.
                    check(!com.foglurker.brain.Omens.giveBack(p, data, r, false), "not back at once, at their own home");
                    check(com.foglurker.brain.Omens.giveBack(p, data, r, true), "it gives the torch back");
                    check(prof.omens.taken.isEmpty(), "it holds nothing of theirs now");
                    int torches = 0;
                    for (net.minecraft.core.BlockPos pos : net.minecraft.core.BlockPos.betweenClosed(p.blockPosition().offset(-24, -3, -24),
                            p.blockPosition().offset(24, 3, 24))) {
                        if (level.getBlockState(pos).is(net.minecraft.world.level.block.Blocks.TORCH)) {
                            torches++;
                        }
                    }
                    check(torches == 1, "the torch stands lit out there (" + torches + ")");
                    check(prof.omens.notes.getLast().contains("come and get it"), "and the journal says where: " + prof.omens.notes.getLast());
                } finally {
                    level.setBlockAndUpdate(chestPos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                    restore.run();
                }
                h.succeed();
            }));
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "fakesave", timeoutTicks = 200)
    public void afterTheFakeSaveScreenItStandsInFrontOfYou(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 36);
            MinecraftServer server = h.getLevel().getServer();
            server.setDifficulty(Difficulty.NORMAL, true);
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(server, p);
            h.runAfterDelay(40, () -> logged(h, () -> {
                p.setYRot(0F); // looking along +z, across the field
                p.setYHeadRot(0F);
                p.setXRot(0F);
                FogLurkerEntity big = com.foglurker.brain.Omens.fakeSaveFigureForTests(p, RandomSource.create(11));
                check(big != null, "no spot in front of them for it");
                Vec3 to = big.position().subtract(p.position()).multiply(1, 0, 1);
                double dot = to.normalize().dot(new Vec3(0, 0, 1));
                check(dot >= 0.5 && dot <= 0.985, "in front of them, off to one side (" + dot + ")");
                check(to.length() >= 8 && to.length() <= 17, "a little way off (" + to.length() + ")");
                check(!big.brain().encounter().willAttack(), "it never attacks after the fake save screen");
                h.runAfterDelay(5, () -> logged(h, () -> {
                    check(big.isUpright(), "it stands upright");
                    big.discard();
                    h.succeed();
                }));
            }));
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "windows", timeoutTicks = 100)
    public void facesOnlyLookInThroughWindowsToTheOutside(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 24);
            ServerLevel level = h.getLevel();
            // The field is sealed deep underground: a pane of glass with air on both sides here is not a window to the
            // outside (no sky beyond it), so nothing looks in through it.
            net.minecraft.core.BlockPos glass = h.absolutePos(new net.minecraft.core.BlockPos(5, 2, 5));
            level.setBlockAndUpdate(glass, net.minecraft.world.level.block.Blocks.GLASS.defaultBlockState());
            // "Can it see the sky" goes by the sky light, which the light engine works out a little later: let it catch
            // up with the room just carved before looking (in the same tick the old light can still say "sky").
            h.runAfterDelay(20, () -> logged(h, () -> {
                try {
                    check(com.foglurker.brain.Omens.windowsNear(level, glass).isEmpty(), "no sky outside it: not a window to look in through");
                } finally {
                    level.setBlockAndUpdate(glass, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                }
                h.succeed();
            }));
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "guide", timeoutTicks = 100)
    public void theGuideBookComesOnceAndOnRequest(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 24);
            MinecraftServer server = h.getLevel().getServer();
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(server, p);
            var prof = FogLurkerSavedData.get(server).profile(p.getUUID());
            try {
                prof.omens.guideGiven = false;
                p.getInventory().clearContent();
                check(com.foglurker.world.GuideBook.PAGES.size() == 10, "ten pages");
                check(com.foglurker.world.GuideBook.PAGES.get(3).startsWith("HOW TO SURVIVE")
                        && com.foglurker.world.GuideBook.PAGES.get(3).contains("#$@&"), "page 4 is scribbled out");
                check(com.foglurker.world.GuideBook.PAGES.get(0).contains("/foglurker guide")
                        && com.foglurker.world.GuideBook.PAGES.get(9).contains("HIFI44_2"), "how to get it back, and signed at the end");
                check(com.foglurker.world.GuideBook.giveOnce(p, prof), "given the first time they play");
                check(!com.foglurker.world.GuideBook.giveOnce(p, prof), "and only once");
                check(guides(p) == 1, "one guide book in their inventory, got " + guides(p));
                server.getCommands().performPrefixedCommand(p.createCommandSourceStack(), "foglurker guide give");
                check(guides(p) == 2, "/foglurker guide give hands them another, got " + guides(p));
                var copy = new com.foglurker.learning.OmenNotes();
                copy.load(prof.omens.save());
                check(copy.guideGiven, "it remembers after a restart that they had it");
            } finally {
                p.getInventory().clearContent();
                prof.omens.guideGiven = true;
            }
            h.succeed();
        });
    }

    private static int guides(ServerPlayer p) {
        int n = 0;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (s.is(net.minecraft.world.item.Items.WRITTEN_BOOK)
                    && s.getHoverName().getString().equals(com.foglurker.world.GuideBook.TITLE)) {
                n += s.getCount();
            }
        }
        return n;
    }

    // ------------------------------------------------------------------ haunting fatigue

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "fatigue", timeoutTicks = 40)
    public void hauntingsThinOutButStartOverEachDay(GameTestHelper h) {
        logged(h, () -> {
            com.foglurker.brain.Hauntings.setCountForTests(15, 7, 7);
            check(com.foglurker.brain.Hauntings.fatigue() == 2.5, "after a dozen scares in a day they come 2.5x further apart");
            com.foglurker.brain.Hauntings.newDay(7, 7);
            check(com.foglurker.brain.Hauntings.fatigue() == 2.5, "the same day: still thinned out");
            com.foglurker.brain.Hauntings.newDay(8, 7);
            check(com.foglurker.brain.Hauntings.fatigue() == 1.0, "a new in-game day: as often as at the start again");
            com.foglurker.brain.Hauntings.setCountForTests(15, 8, 7);
            com.foglurker.brain.Hauntings.newDay(8, 8);
            check(com.foglurker.brain.Hauntings.fatigue() == 1.0, "20 minutes on with the sun standing still: the same");
            com.foglurker.brain.Hauntings.reset();
            h.succeed();
        });
    }

    // ------------------------------------------------------------------ privacy and consent

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "privacy", timeoutTicks = 100)
    public void playersAreToldAboutChatAndOptInNeedsYes(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 24);
            MinecraftServer server = h.getLevel().getServer();
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(server, p);
            // The chat notice says what it does, offers the opt-out as a click, and is shown once per player per world.
            String all = com.foglurker.world.PlayerEvents.chatNoticeLines(true, true, true).stream()
                    .map(net.minecraft.network.chat.Component::getString).reduce("", String::concat);
            check(all.contains("copy how you write") && all.contains("joined the game") && all.contains("Google")
                    && all.contains("/fglurk chatlearning off"), "the notice says it all: " + all);
            boolean clickable = com.foglurker.world.PlayerEvents.chatNoticeLines(true, false, false).stream().anyMatch(c ->
                    c.toFlatList().stream().anyMatch(part -> part.getStyle().getClickEvent() != null
                            && part.getStyle().getClickEvent().getValue().equals("/fglurk chatlearning off")));
            check(clickable, "the opt-out can be clicked");
            check(!com.foglurker.world.PlayerEvents.chatNoticeLines(false, true, true).stream()
                    .map(net.minecraft.network.chat.Component::getString).reduce("", String::concat).contains("Google"),
                    "without chat learning nothing goes to Google, and it does not say it does");
            check(com.foglurker.world.PlayerEvents.chatNoticeLines(false, true, false).stream()
                    .map(net.minecraft.network.chat.Component::getString).reduce("", String::concat)
                    .contains("using your name in fake chat"), "the opt-out keeps their name out of fake chat, and it says so");
            FogLurkerSavedData data = FogLurkerSavedData.get(server);
            com.foglurker.world.PlayerEvents.chatNotice(p);
            int told = FogLurkerSavedData.CHAT_LEARN | FogLurkerSavedData.CHAT_FAKE;
            check(!data.markChatNoticeShown(p.getUUID(), told), "after it was shown it is marked as shown");
            // A Gemini key added later is news: they are told again, once.
            check(data.markChatNoticeShown(p.getUUID(), told | FogLurkerSavedData.CHAT_GEMINI), "told again when chat starts going to Google");
            check(!data.markChatNoticeShown(p.getUUID(), told | FogLurkerSavedData.CHAT_GEMINI), "and only once");
            check(!data.markChatNoticeShown(p.getUUID(), FogLurkerSavedData.CHAT_FAKE), "something switched off is not news");
            // Someone who opted out is never the "friend who is not online": no fake join, chat or leave line in their name.
            java.util.Map<UUID, Long> seenBefore = new java.util.HashMap<>();
            data.profiles().forEach((id, other) -> {
                seenBefore.put(id, other.lastSeenMillis);
                other.lastSeenMillis = 0; // (only the one below is a recent player who is offline now; put back after)
            });
            UUID friendId = UUID.randomUUID();
            var friend = data.profile(friendId);
            friend.lastKnownName = "OptedOutFriend";
            friend.lastSeenMillis = System.currentTimeMillis();
            friend.chatLearningOff = true;
            check(!com.foglurker.brain.Hauntings.ghostFriend(p, data, RandomSource.create(3)), "an opted-out player must never be used");
            check(com.foglurker.brain.Hauntings.friendName(data, p.getUUID(), RandomSource.create(3)) == null,
                    "nor named in a haunted book");
            check(LurkerDirector.optedOut(data, friendId), "nor copied (name, skin and voice) while online");
            friend.chatLearningOff = false;
            check(com.foglurker.brain.Hauntings.ghostFriend(p, data, RandomSource.create(3)), "(the same friend, not opted out, is)");
            check("OptedOutFriend".equals(com.foglurker.brain.Hauntings.friendName(data, p.getUUID(), RandomSource.create(3))),
                    "(and can be named in a book)");
            check(!LurkerDirector.optedOut(data, friendId), "(and copied)");
            friend.lastSeenMillis = 0;
            seenBefore.forEach((id, t) -> data.profile(id).lastSeenMillis = t);
            // The real choice, with a real second player online far away: never them once they opt out.
            ServerPlayer far = player(h, 2.5, 2.5);
            try {
                far.teleportTo(p.getX() + 300, p.getY(), p.getZ());
                var farProfile = data.profile(far.getUUID());
                boolean picked = false;
                for (int seed = 0; seed < 200 && !picked; seed++) {
                    picked = LurkerDirector.pickFriend(p, RandomSource.create(seed)) == far;
                }
                check(picked, "a far-away friend who has not opted out can be copied (pickFriend never chose them)");
                farProfile.chatLearningOff = true;
                for (int seed = 0; seed < 200; seed++) {
                    check(LurkerDirector.pickFriend(p, RandomSource.create(seed)) != far,
                            "pickFriend chose a player who opted out (seed " + seed + ")");
                }
            } finally {
                server.getPlayerList().remove(far);
            }
            // The voice terms are honest about who can listen, and when the clips go.
            check(com.foglurker.voice.VoiceConsent.TERMS.contains("server owner can still open")
                    && com.foglurker.voice.VoiceConsent.TERMS.contains("30 days")
                    && com.foglurker.voice.VoiceConsent.TERMS.contains("encrypted"), "honest voice terms");
            check(com.foglurker.voice.VoiceClone.TERMS.contains("you confirm it yourself"), "the age is self-declared");
            // /fglurk optin shows the terms: nobody is opted in until they click [YES].
            server.getCommands().performPrefixedCommand(p.createCommandSourceStack(), "fglurk optin");
            check(!VoiceConsent.isOptedIn(p.getUUID()), "/fglurk optin alone must not opt anyone in");
            server.getCommands().performPrefixedCommand(p.createCommandSourceStack(), "flurk voicesnippets terms accept");
            check(VoiceConsent.isOptedIn(p.getUUID()), "clicking [YES] opts in");
            VoiceConsent.optOut(p.getUUID());
            check(!VoiceConsent.isOptedIn(p.getUUID()), "and opting out works");
            // The counter an opt-out leaves goes when they leave the game, and nothing older can match again.
            long whileHere = VoiceConsent.generation(p.getUUID());
            check(VoiceConsent.hasGenerationEntry(p.getUUID()), "an opt-out leaves a counter while they are here");
            VoiceConsent.left(p.getUUID());
            check(!VoiceConsent.hasGenerationEntry(p.getUUID()), "the counter goes when they leave");
            check(VoiceConsent.generation(p.getUUID()) != whileHere, "and a recording from before can never match again");
            // Once someone's snippets expire (30 days away) their counter is dropped, and nothing older can match again.
            UUID away = UUID.randomUUID();
            long now = System.currentTimeMillis();
            check(VoiceConsent.optIn(away), "opt in");
            VoiceConsent.optOut(away);
            VoiceConsent.optIn(away);
            VoiceConsent.touch(away, now - 40L * 24 * 60 * 60 * 1000);
            long before = VoiceConsent.generation(away);
            check(VoiceConsent.hasGenerationEntry(away), "an opt-out leaves a counter while it may be needed");
            check(VoiceConsent.expireStale(now, 30L * 24 * 60 * 60 * 1000) >= 1 && !VoiceConsent.isOptedIn(away), "expired after 30 days");
            check(!VoiceConsent.hasGenerationEntry(away), "the expired player's counter is dropped");
            check(VoiceConsent.generation(away) != before, "and a recording from before can never match again");
            h.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "mixins", timeoutTicks = 40)
    public void theOptionalMixinsGoInAndAreChecked(GameTestHelper h) {
        logged(h, () -> {
            // Loading the classes applies their mixins; the plugin then reports which optional handlers went in.
            Class.forName("net.minecraft.world.inventory.AnvilMenu");
            Class.forName("net.minecraft.world.level.levelgen.structure.Structure");
            var plugin = com.foglurker.mixinsupport.FogLurkerMixinPlugin.class;
            check(com.foglurker.mixinsupport.FogLurkerMixinPlugin.MISSING.isEmpty(),
                    "an optional mixin did not go in: " + com.foglurker.mixinsupport.FogLurkerMixinPlugin.MISSING);
            check(com.foglurker.mixinsupport.FogLurkerMixinPlugin.APPLIED.containsAll(java.util.List.of("foglurker$checkVillageWells",
                    "foglurker$finishFourthIngot", "foglurker$absorbDamage", "foglurker$adjustProtection", "foglurker$tickFogArmor")),
                    "the plugin should see every optional mixin go in, saw " + com.foglurker.mixinsupport.FogLurkerMixinPlugin.APPLIED
                            + " (" + plugin.getSimpleName() + ")");
            // The accessors are in their own, optional mixin config: here (nothing kept them out) they went in.
            check(com.foglurker.mixin.PoolPieceGroundAccessor.class.isAssignableFrom(
                    net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece.class), "the ground accessor went in");
            check(com.foglurker.mixin.FogWellTemplateAccessor.class.isAssignableFrom(
                    net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement.class), "the well accessor went in");
            check(com.foglurker.mixin.StructureTemplatePoolAccessor.class.isAssignableFrom(
                    net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool.class), "the village pool accessor went in");
            check(com.foglurker.mixin.WolfInvoker.class.isAssignableFrom(net.minecraft.world.entity.animal.Wolf.class),
                    "the collar invoker went in");
            check(com.foglurker.mixin.LivingEntityAccessor.class.isAssignableFrom(net.minecraft.world.entity.LivingEntity.class),
                    "the swim accessor went in");
            // Nothing is lost here, so nobody is warned...
            check(com.foglurker.world.MixinHealth.lost().isEmpty(), "nothing should be lost: " + com.foglurker.world.MixinHealth.lost());
            ServerPlayer op = player(h, 1.5, 1.5);
            check(!com.foglurker.world.MixinHealth.tellOp(op), "with nothing lost, no op is warned");
            // ...but a whole mixin that never went in (a @Shadow another mod removed) is reported in plain words, as is
            // one handler that did not.
            java.util.Set<String> all = com.foglurker.mixinsupport.FogLurkerMixinPlugin.optionalMixins();
            java.util.Set<String> noDefense = new java.util.HashSet<>(all);
            noDefense.remove("com.foglurker.mixin.FogArmorDefenseMixin");
            List<String> lost = com.foglurker.mixinsupport.FogLurkerMixinPlugin.lost(java.util.Set.of(), noDefense, java.util.Set.of());
            check(lost.contains("Armour of the Fog protects like ordinary armour of its tier"), "a missing armour mixin is reported: " + lost);
            check(com.foglurker.mixinsupport.FogLurkerMixinPlugin.lost(java.util.Set.of(), all, java.util.Set.of("foglurker$finishFourthIngot"))
                    .equals(List.of("the fourth Ingot of the Fog does not always mend Armour of the Fog fully")), "a missing handler is reported alone");
            // An op is told once per server run, with what is lost.
            check(com.foglurker.world.MixinHealth.tellOp(op, lost), "the op is told");
            check(!com.foglurker.world.MixinHealth.tellOp(op, lost), "but only once");
            check(com.foglurker.world.MixinHealth.warning(lost).getString().contains("protects like ordinary armour"),
                    "the warning says what is lost");
            com.foglurker.util.Ver.server(op).getPlayerList().remove(op);
            h.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "reset", timeoutTicks = 40)
    public void everyStatefulClassRegistersItsReset(GameTestHelper h) {
        logged(h, () -> {
            // Each class registers when it is first loaded (one never loaded holds nothing): load them all first.
            List<String> classes = List.of("brain.LurkerDirector", "world.UnderTheBed", "world.AfkTracker", "world.SleepParalysis",
                    "learning.BehaviorTracker", "brain.Hauntings", "brain.Omens", "learning.RecentChat", "learning.ChatMemory",
                    "voice.VoiceClone", "voice.VoiceConsent", "world.CameraModes", "chat.GeminiClient");
            for (String c : classes) {
                try {
                    Class.forName("com.foglurker." + c, true, FogLurkerGameTests.class.getClassLoader());
                } catch (ClassNotFoundException e) {
                    throw new GameTestAssertException("no class " + c);
                }
            }
            List<String> owners = com.foglurker.world.ServerStateReset.owners();
            for (String c : classes) {
                String simple = c.substring(c.indexOf('.') + 1);
                check(owners.contains(simple), simple + " keeps world state but does not clear it when the server stops: " + owners);
                check(owners.indexOf(simple) == owners.lastIndexOf(simple), simple + " registered twice");
            }
            // And a reset really clears it (its own batch: nothing else is running while everything is cleared).
            ServerPlayer p = player(h, 1.5, 1.5);
            com.foglurker.world.CameraModes.set(p.getUUID(), false);
            com.foglurker.learning.RecentChat.add("Steve", "is anyone there");
            com.foglurker.world.ServerStateReset.resetAll();
            LurkerDirector.naturalSpawnsPaused = true; // (the reset turned it back on; the other tests want it off)
            check(com.foglurker.world.CameraModes.firstPerson(p), "the view each player is in should be forgotten");
            check(com.foglurker.learning.RecentChat.last(16).isEmpty(), "the recent chat should be forgotten");
            check(!com.foglurker.chat.GeminiClient.remembersAnything(), "Gemini's limits and problems should be forgotten");
            check(!com.foglurker.voice.SnippetStore.ioRunning(), "the voice snippet thread should stop with the server");
            check(com.foglurker.voice.SnippetStore.io() != null && com.foglurker.voice.SnippetStore.ioRunning(),
                    "and start again when the next world needs it");
            h.succeed();
        });
    }

    // ------------------------------------------------------------------ groups

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "group", timeoutTicks = 200)
    public void inAGroupItPicksTheWeakestOrTheEdge(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 24);
            MinecraftServer server = h.getLevel().getServer();
            // Steve 1, Steve 2 and Alex 1 stand together; Alex 2 is at the edge; Steve 2 is hurt.
            ServerPlayer steve1 = player(h, 1.5, 1.5);
            ServerPlayer steve2 = player(h, 3.5, 1.5);
            ServerPlayer alex1 = player(h, 2.5, 3.5);
            ServerPlayer alex2 = player(h, 12.5, 2.5);
            kickOtherPlayers(server, steve1, steve2, alex1, alex2);
            for (ServerPlayer p : List.of(steve1, steve2, alex1, alex2)) {
                p.setHealth(20F);
            }
            steve2.setHealth(7F);
            List<ServerPlayer> group = List.of(steve1, steve2, alex1, alex2);
            java.util.Map<ServerPlayer, Integer> picks = new java.util.HashMap<>();
            RandomSource r = RandomSource.create(42);
            for (int i = 0; i < 1000; i++) {
                picks.merge(LurkerDirector.pickInGroup(group, r), 1, Integer::sum);
            }
            int weak = picks.getOrDefault(steve2, 0);
            int edge = picks.getOrDefault(alex2, 0);
            check(weak > 420, "the hurt one should be picked about half the time, got " + weak + "/1000");
            check(edge > 360, "the one at the edge should be picked about 40% of the time, got " + edge + "/1000");
            check(weak + edge > 850, "the weakest or the edge should be its pick most of the time, got " + (weak + edge));
            h.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "group2", timeoutTicks = 600)
    public void midAttackItSwitchesToTheEasierOne(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 24);
            MinecraftServer server = h.getLevel().getServer();
            server.setDifficulty(Difficulty.NORMAL, true);
            ServerPlayer far = player(h, 1.5, 1.5);      // its target, 14 blocks from it
            ServerPlayer near = player(h, 12.5, 1.5);    // in the group, right next to it
            kickOtherPlayers(server, far, near);
            h.runAfterDelay(80, () -> logged(h, () -> {
                far.setHealth(20F);
                near.setHealth(20F);
                FogLurkerSavedData data = FogLurkerSavedData.get(server);
                LurkerDifficulty before = data.difficulty();
                data.setDifficulty(LurkerDifficulty.MEDIUM);
                FogLurkerEntity l;
                try {
                    l = hunter(h, far, 15.5, 1.5);
                } finally {
                    data.setDifficulty(before);
                }
                l.brain().setSwitchesTargets(true);
                check(l.brain().targetId().equals(far.getUUID()), "it should start on its own target");
                h.succeedWhen(() -> {
                    check(l.brain().targetId().equals(near.getUUID()), "it should switch to the much closer player ("
                            + l.brain().describe() + ")");
                    check(near.getHealth() < 20F, "it should bite the closer player");
                    check(far.getHealth() >= 20F, "the far one should be untouched");
                    check(!LurkerDirector.freeCandidates(server).contains(near), "the one it now hunts counts as hunted");
                    l.brain().vanish(true);
                });
            }));
        });
    }

    // ------------------------------------------------------------------ Gemini

    /** One request the fake Gemini server saw. */
    private record SeenRequest(String model, String path, String key, String body) {
    }

    /**
     * Runs the real Gemini client against a fake Gemini server on this machine (nothing reaches Google):
     * fallbacks, the thinking retry, a rejected key, rate limits, safety blocks, garbage replies, a hung
     * server, and that the key only ever travels in the header.
     */
    // The game-test server ticks far faster than 20/s, so this waits on wall-clock work with a big tick budget.
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "gemini", timeoutTicks = 100000)
    public void geminiClientHandlesEverything(GameTestHelper h) {
        LurkerDirector.naturalSpawnsPaused = true;
        java.util.concurrent.atomic.AtomicReference<String> outcome = new java.util.concurrent.atomic.AtomicReference<>();
        Thread runner = new Thread(() -> {
            try {
                geminiScenarios();
                outcome.set("OK");
            } catch (Throwable t) {
                outcome.set(t.getMessage() == null ? t.toString() : t.getMessage());
            }
        }, "FogLurker-GeminiTest");
        runner.setDaemon(true);
        runner.start();
        h.succeedWhen(() -> {
            String o = outcome.get();
            check(o != null, "the Gemini scenarios are still running");
            check(o.equals("OK"), o);
        });
    }

    private static void geminiScenarios() throws Exception {
        List<SeenRequest> seen = java.util.Collections.synchronizedList(new ArrayList<>());
        java.util.concurrent.atomic.AtomicInteger dropped = new java.util.concurrent.atomic.AtomicInteger();
        // Bound to 127.0.0.1, the address the client is given (the "loopback address" is ::1 on machines that prefer
        // IPv6, such as GitHub's: the client was then refused, which Java reports as a ClosedChannelException).
        com.sun.net.httpserver.HttpServer server = com.sun.net.httpserver.HttpServer.create(
                new java.net.InetSocketAddress("127.0.0.1", 0), 0);
        server.setExecutor(java.util.concurrent.Executors.newCachedThreadPool(r -> {
            Thread t = new Thread(r, "FakeGemini");
            t.setDaemon(true);
            return t;
        }));
        server.createContext("/models/", ex -> {
            String path = ex.getRequestURI().toString();
            String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            String model = path.substring("/models/".length(), path.indexOf(':'));
            if (!model.startsWith("gemini-") || model.contains("fake")) { // (a real model name: some other test's line, not ours)
                seen.add(new SeenRequest(model, path, ex.getRequestHeaders().getFirst("x-goog-api-key"), body));
            }
            int status = 200;
            String reply;
            if (model.equals("dropper") && dropped.getAndIncrement() == 0) {
                ex.close(); // hang up without an answer, like a kept-alive connection the other end already closed
                return;
            }
            switch (model) {
                case "dropper" -> reply = "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"ok\"}]}}]}";
                case "gone", "gone2" -> {
                    status = 404;
                    reply = "{\"error\":{\"code\":404,\"message\":\"models/gone is not found\",\"status\":\"NOT_FOUND\"}}";
                }
                case "ok-model" -> reply = "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"let me think\",\"thought\":true},"
                        + "{\"text\":\"hey come here\"}]},\"finishReason\":\"STOP\"}]}";
                case "thinker" -> {
                    if (body.contains("thinkingBudget")) {
                        status = 400;
                        reply = "{\"error\":{\"code\":400,\"message\":\"Budget 0 is invalid. This model only works in thinking mode.\","
                                + "\"status\":\"INVALID_ARGUMENT\"}}";
                    } else {
                        reply = "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"ok\"}]}}]}";
                    }
                }
                case "gemini-3-fake" -> {
                    if (body.contains("\"thinkingLevel\":\"minimal\"") && !body.contains("thinkingBudget")) {
                        reply = "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"ok\"}]}}]}";
                    } else {
                        status = 400;
                        reply = "{\"error\":{\"code\":400,\"message\":\"Thinking budget is not supported for this model.\","
                                + "\"status\":\"INVALID_ARGUMENT\"}}";
                    }
                }
                case "older-latest" -> {
                    if (body.contains("thinkingLevel")) {
                        status = 400;
                        reply = "{\"error\":{\"code\":400,\"message\":\"Thinking level is not supported for this model.\","
                                + "\"status\":\"INVALID_ARGUMENT\"}}";
                    } else {
                        reply = "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"ok\"}]}}]}";
                    }
                }
                case "badkey" -> {
                    status = 400;
                    reply = "{\"error\":{\"code\":400,\"message\":\"API key not valid. Please pass a valid API key.\","
                            + "\"status\":\"INVALID_ARGUMENT\",\"details\":[{\"@type\":\"type.googleapis.com/google.rpc.ErrorInfo\","
                            + "\"reason\":\"API_KEY_INVALID\",\"domain\":\"googleapis.com\"}]}}";
                }
                case "busy" -> {
                    status = 429;
                    reply = "{\"error\":{\"code\":429,\"message\":\"You exceeded your current quota\",\"status\":\"RESOURCE_EXHAUSTED\","
                            + "\"details\":[{\"@type\":\"type.googleapis.com/google.rpc.RetryInfo\",\"retryDelay\":\"37s\"}]}}";
                }
                case "private" -> {
                    status = 403;
                    reply = "{\"error\":{\"code\":403,\"message\":\"Permission denied on this model\",\"status\":\"PERMISSION_DENIED\"}}";
                }
                case "flaky" -> {
                    status = 502;
                    reply = "<html><body>Bad Gateway</body></html>";
                }
                case "picky" -> {
                    status = 400;
                    reply = "{\"error\":{\"code\":400,\"message\":\"Developer instruction is not enabled for this model\","
                            + "\"status\":\"INVALID_ARGUMENT\"}}";
                }
                case "safety" -> reply = "{\"candidates\":[{\"finishReason\":\"SAFETY\",\"index\":0}]}";
                case "blocked" -> reply = "{\"promptFeedback\":{\"blockReason\":\"PROHIBITED_CONTENT\"}}";
                case "overthink" -> reply = "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"hmm\",\"thought\":true}]},"
                        + "\"finishReason\":\"MAX_TOKENS\"}]}";
                case "garbage" -> reply = "{\"candidates\":\"what\"}";
                case "hang", "hang2" -> {
                    try {
                        Thread.sleep(12_000); // longer than the 8 s test timeout
                    } catch (InterruptedException ignored) {
                    }
                    reply = "{}";
                }
                default -> {
                    status = 500;
                    reply = "{}";
                }
            }
            byte[] out = reply.getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().add("Content-Type", "application/json");
            ex.sendResponseHeaders(status, out.length);
            ex.getResponseBody().write(out);
            ex.close();
        });
        server.start();
        String previous = ApiKeyStore.storedKey();
        String key = "AIzaFAKE_test_key_0123456789abcdefXYZ";
        try {
            com.foglurker.chat.GeminiClient.setBaseUrlForTests("http://127.0.0.1:" + server.getAddress().getPort() + "/models/");
            com.foglurker.chat.GeminiClient.clearBackoff();
            ApiKeyStore.set(key);

            // Fallback past a missing model; thought parts are not part of the answer; the key is in the header only.
            var r = gem(List.of("gone", "ok-model"), key);
            check(r.text().orElse("").equals("hey come here"), "fallback/thought filtering gave " + r);
            check(seen.size() == 2 && seen.get(0).model().equals("gone") && seen.get(1).model().equals("ok-model"),
                    "expected gone then ok-model, saw " + seen.stream().map(SeenRequest::model).toList());
            for (SeenRequest q : seen) {
                check(key.equals(q.key()), "the key must be sent in the x-goog-api-key header");
                check(!q.path().contains(key) && !q.path().contains("key="), "the key leaked into the URL: " + q.path());
                check(q.body().contains("\"thinkingBudget\":0") && q.body().contains("\"maxOutputTokens\":1024"),
                        "unexpected request body " + q.body());
                check(!q.body().contains(key), "the key leaked into the request body");
            }

            // A connection dropped before any answer: sent once more, not given up on.
            seen.clear();
            var again = gem(List.of("dropper"), key);
            check(again.text().orElse("").equals("ok") && dropped.get() == 2,
                    "a dropped connection should be retried once, gave " + again + " after " + dropped.get() + " tries");

            // A model that must think: retried once without the budget, and remembered.
            seen.clear();
            check(gem(List.of("thinker"), key).text().orElse("").equals("ok"), "thinking retry failed");
            check(seen.size() == 2 && !seen.get(1).body().contains("thinkingBudget") && seen.get(1).body().contains("4096"),
                    "the retry should drop the budget and allow room to think");
            seen.clear();
            check(gem(List.of("thinker"), key).text().isPresent() && seen.size() == 1, "it should remember the model must think");

            // Gemini 3 (and the "-latest" names): thinking kept low with thinkingLevel, right from the first request.
            seen.clear();
            check(gem(List.of("gemini-3-fake"), key).text().orElse("").equals("ok") && seen.size() == 1,
                    "a Gemini 3 model should get thinkingLevel first, saw " + seen.size() + " requests");
            // A "-latest" name that still points at an older model: back to thinkingBudget 0, and remembered.
            seen.clear();
            check(gem(List.of("older-latest"), key).text().orElse("").equals("ok") && seen.size() == 2
                    && seen.get(1).body().contains("\"thinkingBudget\":0"), "an older model should get the budget after refusing the level");
            seen.clear();
            check(gem(List.of("older-latest"), key).text().isPresent() && seen.size() == 1
                    && seen.get(0).body().contains("\"thinkingBudget\":0"), "it should remember the budget works");

            // A model the project cannot use (403) is skipped; a 502 HTML page is skipped.
            seen.clear();
            check(gem(List.of("private", "flaky", "ok-model"), key).text().isPresent() && seen.size() == 3,
                    "403 and 502 should fall through to the next model");
            check(com.foglurker.chat.GeminiClient.available(List.of("ok-model")), "a model-specific 403 must not disable the key");
            // A model that refuses this kind of request (a plain 400) is skipped too.
            seen.clear();
            check(gem(List.of("picky", "ok-model"), key).text().isPresent() && seen.size() == 2,
                    "a plain 400 should fall through to the next model, saw " + seen.size());
            // One busy model, then one the project cannot use: that is not "the key is refused", so no pause.
            seen.clear();
            check(gem(List.of("flaky", "private"), key).text().isEmpty(), "both models failed, so no text");
            check(com.foglurker.chat.GeminiClient.available(List.of("ok-model")),
                    "a 403 after an unrelated failure must not pause a key that may be fine");
            // Every model refusing the key does pause it.
            seen.clear();
            check(gem(List.of("private", "private"), key).text().isEmpty(), "every model refused");
            check(!com.foglurker.chat.GeminiClient.available(List.of("ok-model")), "every model refusing the key should pause it");
            com.foglurker.chat.GeminiClient.clearBackoff();

            // Rate limit: tries the next model, and skips the limited one for as long as Google asked.
            seen.clear();
            check(gem(List.of("busy", "ok-model"), key).text().isPresent(), "a 429 should fall through to the next model");
            check(com.foglurker.chat.GeminiClient.available(List.of("busy", "ok-model")), "one limited model must not pause Gemini");
            seen.clear();
            check(gem(List.of("busy", "ok-model"), key).text().isPresent() && seen.size() == 1
                    && seen.get(0).model().equals("ok-model"), "the limited model should be skipped, saw "
                    + seen.stream().map(SeenRequest::model).toList());
            check(!com.foglurker.chat.GeminiClient.available(List.of("busy")), "with every model limited it should wait");
            String paused = com.foglurker.chat.GeminiClient.pausedReason(List.of("busy"));
            check(paused != null && paused.matches("rate limited by Google; retrying in 3[0-8]s"),
                    "it should wait the 37 s Google asked for: " + paused);
            seen.clear();
            var limited = gem(List.of("busy"), key);
            check(limited.status() == 429 && !limited.text().isPresent() && seen.isEmpty(),
                    "while limited it should not ask at all");
            com.foglurker.chat.GeminiClient.clearBackoff();
            check(com.foglurker.chat.GeminiClient.available(List.of("busy")), "clearBackoff should lift the limit");

            // A bad key: stops at once (no point asking other models), pauses, and says why without the key.
            seen.clear();
            var bad = gem(List.of("badkey", "ok-model"), key);
            check(!bad.text().isPresent() && seen.size() == 1, "an invalid key should not be tried on every model");
            check(!com.foglurker.chat.GeminiClient.available(List.of("ok-model")), "a rejected key should pause Gemini");
            String why = com.foglurker.chat.GeminiClient.pausedReason(List.of("ok-model"));
            check(why != null && why.contains("API key not valid") && !why.contains(key), "pause reason: " + why);
            String other = "AIzaOTHER_test_key_0123456789abcdefXYZ";
            ApiKeyStore.set(other);
            check(com.foglurker.chat.GeminiClient.available(List.of("ok-model")), "setting a different key should work straight away");
            ApiKeyStore.set(key);
            check(gem(List.of("ok-model"), key).text().isPresent(), "an explicit test of the key still runs while paused");
            check(com.foglurker.chat.GeminiClient.available(List.of("ok-model")), "a key that works again un-pauses Gemini");

            // Empty answers say why.
            check(gem(List.of("safety"), key).error().contains("SAFETY"), "safety block should be reported");
            check(gem(List.of("blocked"), key).error().contains("PROHIBITED_CONTENT"), "prompt block should be reported");
            check(gem(List.of("overthink"), key).error().contains("token limit"), "MAX_TOKENS should be reported");
            check(gem(List.of("garbage"), key).error().contains("Unreadable"), "garbage should be reported");
            check(gem(List.of("nope-500"), key).status() == 500, "a 500 on the last model should be reported");

            // A key that could never be sent is refused before any request.
            seen.clear();
            var weird = gem(List.of("ok-model"), "AIza key with spaces 0123456789");
            check(!weird.text().isPresent() && seen.isEmpty(), "an impossible key must not be sent");
            check(!ApiKeyStore.isPlausible("short") && !ApiKeyStore.isPlausible("AIzaéabcdefghijklmnopqrstu")
                    && ApiKeyStore.isPlausible(key), "key format check");
            check(ApiKeyStore.masked("shortkey12345").equals("****"), "short keys must be fully masked");

            // A hung server: the request times out and the future still completes.
            long t0 = System.currentTimeMillis();
            var hung = gem(List.of("hang"), key);
            long took = System.currentTimeMillis() - t0;
            check(!hung.text().isPresent() && took < com.foglurker.chat.GeminiClient.overallTimeoutSeconds() * 1000L,
                    "a hung server should fail within the time limit (" + took + " ms, " + hung + ")");

            // A model that times out: straight on to the backup, and skipped while it is slow.
            seen.clear();
            var backup = gem(List.of("hang2", "ok-model"), key);
            check(backup.text().orElse("").equals("hey come here"), "a timed-out model should fall back to the next, gave " + backup);
            seen.clear();
            check(gem(List.of("hang2", "ok-model"), key).text().isPresent() && seen.size() == 1
                    && seen.get(0).model().equals("ok-model"), "a model that just timed out should be skipped for a while");
            // Every model failing: the message says which ones were tried, with one full stop.
            var both = gem(List.of("gone", "gone2"), key);
            check(both.error() != null && both.error().endsWith("(tried gone, gone2)") && !both.error().contains(".."),
                    "the failure should name the models tried: " + both.error());

            // Model names from the config are cleaned up; a bad one can never change the URL.
            check(com.foglurker.chat.GeminiClient.cleanModels(java.util.Arrays.asList("models/gemini-2.5-flash", " gemini-2.5-flash ",
                    "../evil", "a/b", "x?key=1", "", null)).equals(List.of("gemini-2.5-flash")), "model name cleaning");

            // What Gemini writes is cleaned before it reaches chat.
            var ctx = new MimicChat.Context("Steve", "Alex", null, "north", false, List.of());
            String clean = MimicChat.sanitize("**<Steve> hey​ come‮ here§c!**\nsecond line", ctx);
            check(clean.equals("hey come here!"), "sanitize gave \"" + clean + "\"");
            String emoji = MimicChat.clip("a".repeat(119) + "😀", 120);
            check(emoji.equals("a".repeat(119)), "clip split an emoji");
            check(MimicChat.sanitize("\"\u0007\"", ctx).isEmpty(), "control characters should be removed");

            // parse() never throws on nonsense.
            for (String junk : new String[]{"", "null", "[]", "{\"candidates\":[1]}", "{\"candidates\":[{\"content\":{\"parts\":[5]}}]}", "<html>"}) {
                var p = com.foglurker.chat.GeminiClient.parse(200, junk);
                check(!p.text().isPresent(), "junk reply produced text: " + junk);
            }
        } finally {
            com.foglurker.chat.GeminiClient.setBaseUrlForTests(null);
            com.foglurker.chat.GeminiClient.clearBackoff();
            ApiKeyStore.set(previous);
            server.stop(0);
        }
    }

    private static com.foglurker.chat.GeminiClient.Result gem(List<String> models, String key) throws Exception {
        var f = com.foglurker.chat.GeminiClient.generate(models, key, "system", "user", 1.0F);
        var r = f.get(com.foglurker.chat.GeminiClient.overallTimeoutSeconds() + 5L, java.util.concurrent.TimeUnit.SECONDS);
        check(r != null, "no result");
        return r;
    }

    // ------------------------------------------------------------------ the bite

    private static net.minecraft.world.entity.vehicle.Boat boatAt(GameTestHelper h, double rx, double rz) {
        Vec3 at = h.absoluteVec(new Vec3(rx, 0, rz));
        var boat = net.minecraft.world.entity.EntityType.BOAT.create(h.getLevel());
        boat.setPos(at.x, at.y, at.z);
        h.getLevel().addFreshEntity(boat);
        return boat;
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "bite", timeoutTicks = 200)
    public void theBiteSlowsAndMauls(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 16);
            MinecraftServer server = h.getLevel().getServer();
            ServerPlayer easy = player(h, 1.5, 1.5);
            ServerPlayer hard = player(h, 1.5, 5.5);
            ServerPlayer rower = player(h, 1.5, 9.5);
            kickOtherPlayers(server, easy, hard, rower);
            var rowboat = boatAt(h, 1.5, 9.5);
            h.runAfterDelay(80, () -> logged(h, () -> {
                FogLurkerSavedData data = FogLurkerSavedData.get(server);
                LurkerDifficulty before = data.difficulty();
                var mauled = com.foglurker.registry.ModEffects.MAULED;
                var slow = net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN;
                try {
                    // Every mode: Slowness I for 10 seconds, but you can still jump and row away.
                    data.setDifficulty(LurkerDifficulty.EASY);
                    easy.setHealth(20F);
                    FogLurkerEntity a = hunter(h, easy, 3.5, 1.5);
                    check(a.doHurtTarget(easy), "the easy bite did not land");
                    var s1 = easy.getEffect(slow);
                    check(s1 != null && s1.getAmplifier() == 0 && s1.getDuration() > 190 && s1.getDuration() <= 200,
                            "easy: expected Slowness I for 10 s, got " + s1);
                    check(!easy.hasEffect(mauled), "easy bites must not maul");
                    check(easy.startRiding(boatAt(h, 3.5, 3.5)), "on easy you can still get into a boat");
                    a.brain().vanish(false);

                    // Hard: Slowness I and Mauled: no jumping, no boats.
                    data.setDifficulty(LurkerDifficulty.HARD);
                    hard.setHealth(20F);
                    FogLurkerEntity b = hunter(h, hard, 3.5, 5.5);
                    check(b.doHurtTarget(hard), "the hard bite did not land");
                    check(Math.abs(hard.getHealth() - 8F) < 0.01F, "hard bite should still deal 6 hearts, health " + hard.getHealth());
                    var s2 = hard.getEffect(slow);
                    check(s2 != null && s2.getAmplifier() == 0 && s2.getDuration() > 190, "hard: the bite should give Slowness I for 10 s (" + s2 + ")");
                    var m = hard.getEffect(mauled);
                    check(m != null && m.getDuration() > 190 && m.getDuration() <= 200, "hard: no 10 s Mauled (" + m + ")");
                    hard.setDeltaMovement(Vec3.ZERO);
                    hard.jumpFromGround();
                    check(hard.getDeltaMovement().y <= 0.0, "a mauled player still jumped (vy " + hard.getDeltaMovement().y + ")");
                    hard.setSprinting(true);
                    hard.setYRot(37F);
                    hard.setDeltaMovement(Vec3.ZERO);
                    hard.jumpFromGround();
                    check(hard.getDeltaMovement().length() < 1e-4, "a mauled sprint-jump still gave a boost (" + hard.getDeltaMovement() + ")");
                    hard.setSprinting(false);
                    var boat = boatAt(h, 3.5, 7.5);
                    check(!hard.startRiding(boat), "a mauled player got into a boat");
                    check(!hard.isPassenger(), "a mauled player is sitting in a boat");
                    hard.removeEffect(mauled);
                    hard.jumpFromGround();
                    check(hard.getDeltaMovement().y > 0.3, "once it wears off you can jump again");
                    check(hard.startRiding(boat), "once it wears off you can get into a boat again");
                    hard.stopRiding();
                    b.brain().vanish(false);

                    // Hard, already in a boat: the bite drags you out.
                    check(rower.startRiding(rowboat), "test setup: could not seat the rower");
                    rower.setHealth(20F);
                    FogLurkerEntity c = hunter(h, rower, 3.5, 9.5);
                    check(c.doHurtTarget(rower), "the bite on the rower did not land");
                    check(!rower.isPassenger(), "a hard bite should drag you out of your boat");
                    c.brain().vanish(false);
                } finally {
                    data.setDifficulty(before);
                    for (var b : h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.vehicle.Boat.class,
                            new net.minecraft.world.phys.AABB(h.absolutePos(net.minecraft.core.BlockPos.ZERO)).inflate(20))) {
                        b.ejectPassengers();
                        b.discard();
                    }
                }
                h.succeed();
            }));
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "windup", timeoutTicks = 400)
    public void deathwishScreamsBeforeItKills(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 16);
            MinecraftServer server = h.getLevel().getServer();
            server.setDifficulty(Difficulty.NORMAL, true);
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(server, p);
            h.runAfterDelay(80, () -> logged(h, () -> {
                FogLurkerSavedData data = FogLurkerSavedData.get(server);
                LurkerDifficulty before = data.difficulty();
                data.setDifficulty(LurkerDifficulty.DEATHWISH);
                p.setHealth(20F);
                FogLurkerEntity l;
                try {
                    l = hunter(h, p, 2.7, 1.5); // already within reach
                } finally {
                    data.setDifficulty(before);
                }
                h.runAfterDelay(LurkerBrain.DEATHWISH_WINDUP - 8, () -> logged(h, () ->
                        check(p.isAlive() && p.getHealth() >= 20F, "deathwish bit before its wind-up was over")));
                h.runAfterDelay(LurkerBrain.DEATHWISH_WINDUP - 4, () -> h.succeedWhen(() -> {
                    check(p.isDeadOrDying(), "after the wind-up it should kill (" + l.brain().describe() + ")");
                    l.brain().vanish(false);
                }));
            }));
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "bell2", timeoutTicks = 600)
    public void bellsLoseTheirPowerAndEscapesEscalate(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 24);
            MinecraftServer server = h.getLevel().getServer();
            server.setDifficulty(Difficulty.NORMAL, true);
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(server, p);
            LurkerDirector.resetBells();
            FogLurkerSavedData data = FogLurkerSavedData.get(server);
            var profile = data.profile(p.getUUID());
            check(Math.abs(LurkerDirector.attackChance(LurkerDifficulty.EASY, profile) - 0.2) < 1e-9, "fresh players get the base chance");
            profile.escapes = 7;
            check(Math.abs(LurkerDirector.attackChance(LurkerDifficulty.EASY, profile) - 0.5) < 1e-9, "the bonus is capped at +30%");
            check(LurkerDirector.attackChance(LurkerDifficulty.DEATHWISH, profile) <= 1.0, "chance never goes above 100%");
            profile.escapes = 0;
            h.runAfterDelay(80, () -> logged(h, () -> {
                LurkerDifficulty before = data.difficulty();
                data.setDifficulty(LurkerDifficulty.MEDIUM);
                FogLurkerEntity first = hunter(h, p, 14.5, 1.5);
                FogLurkerEntity second = null;
                try {
                    check(LurkerDirector.onBell(h.getLevel(), p.blockPosition(), p) == 1, "the first bell should work");
                    check(first.brain().phase() == LurkerBrain.Phase.FLEE, "after the first bell it should flee");
                    check(profile.escapes == 1, "escaping with a bell should count as an escape, got " + profile.escapes);
                    check(Math.abs(LurkerDirector.attackChance(LurkerDifficulty.MEDIUM, profile) - (1.0 / 3.0 + 0.1)) < 1e-9,
                            "one escape = +10%");
                    second = hunter(h, p, 14.5, 3.5);
                    check(LurkerDirector.onBell(h.getLevel(), p.blockPosition(), p) == 0, "a second bell so soon should not work");
                    check(second.brain().phase() == LurkerBrain.Phase.ATTACK, "it should keep coming through the bell");
                } finally {
                    data.setDifficulty(before);
                }
                FogLurkerEntity hunting = second;
                p.setHealth(20F);
                h.succeedWhen(() -> {
                    check(p.getHealth() < 20F, "it has not reached the player yet (" + hunting.brain().describe() + ")");
                    check(profile.escapes == 0, "landing a hit should reset the escapes, still " + profile.escapes);
                    hunting.brain().vanish(false);
                    LurkerDirector.resetBells();
                });
            }));
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "gate", timeoutTicks = 200)
    public void neverTwoAtOnceForOnePlayer(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 16);
            MinecraftServer server = h.getLevel().getServer();
            ServerPlayer hunted = player(h, 1.5, 1.5);
            ServerPlayer free = player(h, 1.5, 6.5);
            kickOtherPlayers(server, hunted, free);
            FogLurkerEntity l = hunter(h, hunted, 6.5, 1.5);
            List<ServerPlayer> c = LurkerDirector.freeCandidates(server);
            check(!c.contains(hunted), "a player who is already being hunted was offered a second one");
            check(c.contains(free), "the other player should still be up for a visit");
            l.brain().vanish(true);
            h.runAfterDelay(5, () -> logged(h, () -> {
                check(!LurkerDirector.freeCandidates(server).contains(hunted), "it should not come straight back for the same player");
                h.succeed();
            }));
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "chat", timeoutTicks = 100)
    public void chatLearningCanBeTurnedOff(GameTestHelper h) {
        logged(h, () -> {
            MinecraftServer server = h.getLevel().getServer();
            ServerPlayer p = player(h, 1.5, 1.5);
            FogLurkerSavedData data = FogLurkerSavedData.get(server);
            var profile = data.profile(p.getUUID());
            profile.addChat("omg wait for me");
            profile.addChat("brb");
            String name = p.getGameProfile().getName();
            com.foglurker.learning.RecentChat.add(name, "omg wait for me");
            var cmds = server.getCommands().getDispatcher();
            cmds.execute("fglurk chatlearning off", p.createCommandSourceStack());
            check(profile.chatLearningOff, "chatlearning off did not stick");
            check(profile.chatSamples.isEmpty(), "turning it off should forget what it kept");
            check(com.foglurker.learning.RecentChat.last(16).stream().noneMatch(l -> l.startsWith("<" + name + "> ")),
                    "their lines are still in the recent chat it sends to Gemini");
            profile.addChat("this must not be kept");
            check(profile.chatSamples.isEmpty(), "it learned from chat after it was turned off");
            var saved = com.foglurker.learning.PlayerBehaviorProfile.load(profile.save());
            check(saved.chatLearningOff, "the choice must survive a restart");
            cmds.execute("fglurk chatlearning on", p.createCommandSourceStack());
            profile.addChat("ok back on");
            check(profile.chatSamples.size() == 1, "it should learn again after turning it back on");
            h.succeed();
        });
    }

    /** Runs {@code then} as soon as {@code done} is true, or after {@code maxTicks} ticks, whichever is first. */
    private static void waitUntil(GameTestHelper h, int maxTicks, java.util.function.BooleanSupplier done, Runnable then) {
        if (maxTicks <= 0 || done.getAsBoolean()) {
            then.run();
        } else {
            h.runAfterDelay(1, () -> waitUntil(h, maxTicks - 1, done, then));
        }
    }

    private static FogLurkerEntity hunter(GameTestHelper h, ServerPlayer p, double rx, double rz) {
        FogLurkerEntity l = LurkerDirector.spawn(p, Disguise.CRAWLER, Boolean.TRUE);
        check(l != null, "no spawn");
        Vec3 at = h.absoluteVec(new Vec3(rx, 0, rz));
        l.teleportTo(at.x, at.y, at.z);
        l.brain().huntNow();
        return l;
    }

    private static void box(GameTestHelper h, net.minecraft.world.level.block.state.BlockState wall, int half, int height) {
        ServerLevel level = h.getLevel();
        net.minecraft.core.BlockPos c = h.absolutePos(new net.minecraft.core.BlockPos(1, 0, 1));
        for (int x = -half; x <= half; x++) {
            for (int z = -half; z <= half; z++) {
                for (int y = 0; y <= height; y++) {
                    boolean shell = Math.abs(x) == half || Math.abs(z) == half || y == height;
                    if (shell) {
                        level.setBlockAndUpdate(c.offset(x, y, z), wall);
                    }
                }
            }
        }
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "towerleap", timeoutTicks = 700)
    public void itLeapsOntoThePartOfYourTowerAboveAGap(GameTestHelper h) {
        towerLeap(h, 3, 9, 6.5); // (the owner's video: six blocks of tower left over a gap of three)
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "towerleap2", timeoutTicks = 700)
    public void itLeapsOntoAShortPartOfYourTowerAboveAGap(GameTestHelper h) {
        towerLeap(h, 3, 6, 4.5); // (a six-block tower with the three blocks under the top three broken out)
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "towerleap3", timeoutTicks = 700)
    public void itLeapsFarUpATallPillar(GameTestHelper h) {
        towerLeap(h, 0, 14, 5.5);
    }

    /**
     * Your tower from {@code from} up to (not including) {@code to}, with you on top: it leaps up beside it, grabs on and
     * gets you.
     */
    private static void towerLeap(GameTestHelper h, int from, int to, double startX) {
        logged(h, () -> {
            flatten(h, 24);
            ServerLevel level = h.getLevel();
            for (int y = from; y < to; y++) {
                level.setBlockAndUpdate(h.absolutePos(new net.minecraft.core.BlockPos(1, y, 1)),
                        net.minecraft.world.level.block.Blocks.OAK_PLANKS.defaultBlockState());
            }
            ServerPlayer p = player(h, 1.5, 4.5); // (beside the tower until it is time to go up)
            kickOtherPlayers(level.getServer(), p);
            Vec3 top = h.absoluteVec(new Vec3(1.5, to, 1.5));
            h.runAfterDelay(60, () -> logged(h, () -> {
                p.setHealth(20F);
                FogLurkerEntity l = hunter(h, p, startX, 1.5);
                // (Up on your tower only now: from up there it finds no spot to appear within reach of you.)
                p.teleportTo(level, top.x, top.y, top.z, java.util.Set.of(), 0F, 0F);
                p.setOnGround(true); // (a real client says so; this test player has none)
                boolean[] leapt = {false};
                double[] highest = {l.getY()};
                h.succeedWhen(() -> {
                    p.setOnGround(true);
                    leapt[0] |= l.isLeaping();
                    if (l.isLeaping()) {
                        highest[0] = Math.max(highest[0], l.getY());
                    }
                    check(!l.isRemoved(), "it gave up (" + l.brain().describe() + ")");
                    check(leapt[0], "it should leap up beside your tower (last refusal: " + l.lastLeapRefusal + ", "
                            + l.brain().describe() + ", y " + l.getY() + " vs " + p.getY() + ")");
                    check(p.getHealth() < 20F, "it has not got up to you yet (" + l.brain().describe() + ", y " + l.getY()
                            + " vs " + p.getY() + ", highest in a leap " + highest[0] + ")");
                    l.brain().vanish(false);
                });
            }));
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "climb", timeoutTicks = 900)
    public void climbsYourTower(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 24);
            ServerLevel level = h.getLevel();
            // A 16 block deepslate tower (it cannot dig through it, and it is too tall to leap) with the player on top (the
            // test room's ceiling is 20 blocks up).
            for (int y = 0; y < 16; y++) {
                level.setBlockAndUpdate(h.absolutePos(new net.minecraft.core.BlockPos(1, y, 1)),
                        net.minecraft.world.level.block.Blocks.DEEPSLATE.defaultBlockState());
            }
            ServerPlayer p = player(h, 1.5, 4.5); // (beside the tower until it is time to go up)
            kickOtherPlayers(level.getServer(), p);
            Vec3 top = h.absoluteVec(new Vec3(1.5, 16, 1.5));
            h.runAfterDelay(80, () -> logged(h, () -> {
                p.setHealth(20F);
                FogLurkerEntity l = hunter(h, p, 6.5, 1.5);
                p.teleportTo(level, top.x, top.y, top.z, java.util.Set.of(), 0F, 0F);
                double[] fastestClimb = {0};
                h.succeedWhen(() -> {
                    if (l.isClimbing()) { // (checked every tick until it passes)
                        fastestClimb[0] = Math.max(fastestClimb[0], l.getDeltaMovement().y);
                    }
                    check(!l.isRemoved(), "it gave up (" + l.brain().describe() + ")");
                    // Vanilla climbing is about 0.12 blocks a tick; it climbs 50-75% faster than that.
                    check(fastestClimb[0] > 0.17, "it should climb faster than a spider (fastest " + fastestClimb[0] + ")");
                    check(p.getHealth() < 20F, "it has not reached the top of the tower yet ("
                            + l.brain().describe() + ", y " + l.getY() + " vs " + p.getY() + ")");
                    l.brain().vanish(false);
                });
            }));
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "dig", timeoutTicks = 1600)
    public void breaksIntoYourShelter(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 24);
            h.getLevel().getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_MOBGRIEFING).set(true, h.getLevel().getServer());
            box(h, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2, 3);
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(h.getLevel().getServer(), p);
            h.runAfterDelay(80, () -> logged(h, () -> {
                p.setHealth(20F);
                FogLurkerEntity l = hunter(h, p, 8.5, 1.5);
                h.succeedWhen(() -> {
                    check(!l.isRemoved(), "it gave up (" + l.brain().describe() + ")");
                    check(p.getHealth() < 20F, "it has not got into the stone shelter yet (" + l.brain().describe() + ")");
                    l.brain().vanish(false);
                });
            }));
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "deepslate", timeoutTicks = 700)
    public void deepslateShelterHolds(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 24);
            h.getLevel().getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_MOBGRIEFING).set(true, h.getLevel().getServer());
            var deepslate = net.minecraft.world.level.block.Blocks.DEEPSLATE.defaultBlockState();
            box(h, deepslate, 2, 3);
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(h.getLevel().getServer(), p);
            h.runAfterDelay(80, () -> logged(h, () -> {
                p.setHealth(20F);
                FogLurkerEntity l = hunter(h, p, 8.5, 1.5);
                check(!l.brain().canBreak(h.absolutePos(new net.minecraft.core.BlockPos(3, 1, 1))), "deepslate must be protected");
                h.runAfterDelay(500, () -> logged(h, () -> {
                    net.minecraft.core.BlockPos c = h.absolutePos(new net.minecraft.core.BlockPos(1, 0, 1));
                    int missing = 0;
                    for (int x = -2; x <= 2; x++) {
                        for (int z = -2; z <= 2; z++) {
                            for (int y = 0; y <= 3; y++) {
                                boolean shell = Math.abs(x) == 2 || Math.abs(z) == 2 || y == 3;
                                if (shell && !h.getLevel().getBlockState(c.offset(x, y, z)).is(net.minecraft.world.level.block.Blocks.DEEPSLATE)) {
                                    missing++;
                                }
                            }
                        }
                    }
                    check(missing == 0, missing + " deepslate block(s) were broken");
                    check(p.getHealth() >= 20F, "it got through deepslate");
                    if (!l.isRemoved()) {
                        l.brain().vanish(false);
                    }
                    h.succeed();
                }));
            }));
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "macarena", timeoutTicks = 400)
    public void macarena(GameTestHelper h) {
        logged(h, () -> {
            MinecraftServer server = h.getLevel().getServer();
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(server, p);
            var root = server.getCommands().getDispatcher().getRoot();
            check(root.getChild("foglurker-macarena") != null, "/foglurker-macarena is not registered");
            check(server.getCommands().getDispatcher().execute("foglurker-macarena 1", p.createCommandSourceStack().withPermission(0)) == 0
                    && h.getLevel().getEntities(com.foglurker.registry.ModEntities.FOG_LURKER.get(), FogLurkerEntity::isDancing).isEmpty(),
                    "/foglurker-macarena must be cheats only (and say so)");
            int before = h.getLevel().getEntities(com.foglurker.registry.ModEntities.FOG_LURKER.get(), e -> true).size();
            server.getCommands().getDispatcher().execute("foglurker-macarena 1", p.createCommandSourceStack().withPermission(2));
            List<? extends FogLurkerEntity> dancers = h.getLevel().getEntities(com.foglurker.registry.ModEntities.FOG_LURKER.get(),
                    FogLurkerEntity::isDancing);
            check(dancers.size() == 1 && before == 0, "expected exactly one dancer, found " + dancers.size());
            FogLurkerEntity dancer = dancers.get(0);
            check(dancer.isInvulnerable() && dancer.getDisguise() == Disguise.CRAWLER, "dancer should be the harmless pale crawler");
            float yaw = dancer.getYRot();
            h.runAfterDelay(com.foglurker.entity.MacarenaDance.TICKS_PER_COUNT * 15 + 4, () ->
                    check(Math.abs(net.minecraft.util.Mth.wrapDegrees(dancer.getYRot() - yaw + 90)) < 1,
                            "it should turn a quarter on count 16 (yaw " + dancer.getYRot() + ", was " + yaw + ")"));
            h.runAfterDelay(com.foglurker.entity.MacarenaDance.CYCLE_TICKS + 5, () -> {
                check(dancer.isRemoved(), "after one loop it should take a bow and vanish");
                check(LurkerDirector.active().isEmpty(), "a dancer must never count as a hunting creature");
                h.succeed();
            });
        });
    }

    private static net.minecraft.core.BlockPos rel(GameTestHelper h, int x, int y, int z) {
        return h.absolutePos(new net.minecraft.core.BlockPos(x, y, z));
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "ward", timeoutTicks = 1200)
    public void soulFireKeepsItBack(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 24);
            ServerLevel level = h.getLevel();
            var torch = rel(h, 2, 0, 1);
            level.setBlockAndUpdate(torch, net.minecraft.world.level.block.Blocks.SOUL_TORCH.defaultBlockState());
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(level.getServer(), p);
            check(com.foglurker.brain.Wards.isWarded(p), "a soul torch next to you should ward you");
            h.runAfterDelay(80, () -> logged(h, () -> {
                p.setHealth(20F);
                FogLurkerEntity l = hunter(h, p, 10.5, 1.5);
                h.runAfterDelay(240, () -> logged(h, () -> {
                    check(!l.isRemoved(), "it should still be circling (" + l.brain().describe() + ")");
                    check(p.getHealth() >= 20F, "it hit a player standing by soul fire");
                    check(l.distanceTo(p) > 4, "it came inside the soul fire's circle (" + l.distanceTo(p) + " blocks)");
                    // The torch goes out: now nothing protects you.
                    level.setBlockAndUpdate(torch, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                    h.succeedWhen(() -> {
                        check(p.getHealth() < 20F, "with the ward gone it should attack (" + (l.isRemoved() ? "gone" : l.brain().describe()) + ")");
                        if (!l.isRemoved()) {
                            l.brain().vanish(true);
                        }
                    });
                }));
            }));
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "bell", timeoutTicks = 400)
    public void bellDrivesItOff(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 24);
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(h.getLevel().getServer(), p);
            h.runAfterDelay(80, () -> logged(h, () -> {
                p.setHealth(20F);
                FogLurkerEntity l = hunter(h, p, 12.5, 1.5);
                int driven = LurkerDirector.onBell(h.getLevel(), p.blockPosition());
                check(driven == 1, "the bell should reach the one creature nearby, reached " + driven);
                check(l.brain().phase() == LurkerBrain.Phase.FLEE, "after the bell it should flee, but it is " + l.brain().phase());
                h.succeedWhen(() -> {
                    check(l.isRemoved(), "it has not left yet (" + l.brain().describe() + ")");
                    check(p.getHealth() >= 20F, "it still hit the player after the bell");
                });
            }));
        });
    }

    private static net.minecraft.resources.ResourceLocation fid(String path) {
        return com.foglurker.FogLurkerMod.id(path);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "structures", timeoutTicks = 400)
    public static void shipsFloatAtTheirWaterLineAndKeepTheirRedstone(GameTestHelper h) {
        logged(h, () -> {
            ServerLevel level = h.getLevel();
            MinecraftServer server = level.getServer();
            var reg = server.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE);
            var sets = server.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE_SET);
            for (String n : com.foglurker.world.FogStructures.SHIPS) {
                check(reg.get(fid(n)) != null, n + " is not registered");
            }
            for (String n : List.of("ships_moored", "ship_wrecks")) {
                check(sets.get(fid(n)) != null, "structure set " + n + " is not registered");
            }
            // Both ships keep the builder's two redstones: one in the hopper, one in the chest (no loot table).
            for (String n : com.foglurker.world.FogStructures.SHIPS) {
                net.minecraft.nbt.CompoundTag tag;
                try (var in = FogLurkerGameTests.class.getResourceAsStream("/data/foglurker/structure/ship/" + n + ".nbt")) {
                    check(in != null, n + ".nbt should be in the mod");
                    tag = net.minecraft.nbt.NbtIo.readCompressed(in, net.minecraft.nbt.NbtAccounter.unlimitedHeap());
                } catch (java.io.IOException e) {
                    throw new IllegalStateException(e);
                }
                int chests = 0;
                int hoppers = 0;
                for (net.minecraft.nbt.Tag t : tag.getList("blocks", 10)) {
                    var b = (net.minecraft.nbt.CompoundTag) t;
                    if (!b.contains("nbt")) {
                        continue;
                    }
                    var be = b.getCompound("nbt");
                    String id = be.getString("id");
                    if (id.equals("minecraft:chest") || id.equals("minecraft:hopper")) {
                        var items = be.getList("Items", 10);
                        check(items.size() == 1 && items.getCompound(0).getString("id").equals("minecraft:redstone")
                                && items.getCompound(0).getByte("Count") == 1, n + ": the " + id + " should hold one redstone, holds " + items);
                        check(!be.contains("LootTable"), n + ": the " + id + " should have no loot table");
                        if (id.equals("minecraft:chest")) {
                            chests++;
                        } else {
                            hoppers++;
                        }
                    }
                }
                check(chests == 1 && hoppers == 1, n + " should have one chest and one hopper, has " + chests + " and " + hoppers);
            }
            // The moored one floats: only on open water, with the sea's surface right under its bow signs.
            var gen = level.getChunkSource().getGenerator();
            var rs = level.getChunkSource().randomState();
            var moored = reg.get(fid("ship_moored"));
            check(moored instanceof com.foglurker.world.DryLandStructure d && d.waterLine().orElse(-1) == 6,
                    "the moored ship should float with the water up to its y 6");
            net.minecraft.world.level.ChunkPos sea = null;
            for (int r = 0; r <= 160 && sea == null; r += 4) {
                for (int dx = -r; dx <= r && sea == null; dx += 4) {
                    for (int dz = -r; dz <= r && sea == null; dz += 4) {
                        if (Math.max(Math.abs(dx), Math.abs(dz)) != r) {
                            continue;
                        }
                        boolean open = true;
                        for (int ox = -48; ox <= 48 && open; ox += 24) {
                            for (int oz = -48; oz <= 48 && open; oz += 24) {
                                open = com.foglurker.world.DryLandStructure.wetAt(gen, level, rs, dx * 16 + ox, dz * 16 + oz)
                                        && gen.getFirstFreeHeight(dx * 16 + ox, dz * 16 + oz,
                                        net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG, level, rs) < gen.getSeaLevel() - 12;
                            }
                        }
                        if (open) {
                            sea = new net.minecraft.world.level.ChunkPos(dx, dz);
                        }
                    }
                }
            }
            if (sea == null) {
                com.foglurker.FogLurkerMod.LOGGER.info("No deep open water within 2500 blocks of the middle of the test world: ship check skipped");
            } else {
                var start = moored.generate(server.registryAccess(), gen, gen.getBiomeSource(), rs, level.getStructureManager(),
                        level.getSeed(), sea, 0, level, b -> true);
                check(start.isValid(), "the moored ship should float on the open sea at chunk " + sea);
                int bottom = start.getPieces().get(0).getBoundingBox().minY();
                check(bottom + 6 == gen.getSeaLevel() - 1, "the sea should come up to the ship's y 6 (just under its bow signs): "
                        + "bottom " + bottom + ", sea level " + gen.getSeaLevel());
                com.foglurker.FogLurkerMod.LOGGER.info("Moored ship floats at chunk {}: {}", sea, com.foglurker.world.FogStructures.box(start.getBoundingBox()));
            }
            // ...and never on land.
            for (int k = 0; k < 40; k++) {
                var at = new net.minecraft.world.level.ChunkPos(400 + k * 9, 400 - k * 5);
                if (com.foglurker.world.DryLandStructure.wetAt(gen, level, rs, at.getMiddleBlockX(), at.getMiddleBlockZ())) {
                    continue;
                }
                var start = moored.generate(server.registryAccess(), gen, gen.getBiomeSource(), rs, level.getStructureManager(),
                        level.getSeed(), at, 0, level, b -> true);
                check(!start.isValid(), "the moored ship was built on land at chunk " + at);
            }
        });
        h.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "structures", timeoutTicks = 200)
    public static void structuresAreRegisteredWithLootAndTemplates(GameTestHelper h) {
        logged(h, () -> {
            MinecraftServer server = h.getLevel().getServer();
            var reg = server.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE);
            for (String n : com.foglurker.world.FogStructures.ALL) {
                check(reg.get(fid(n)) != null, n + " is not registered");
            }
            var sets = server.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE_SET);
            for (String n : List.of("castles", "wilderness", "fog_wells")) {
                check(sets.get(fid(n)) != null, "structure set " + n + " is not registered");
            }
            java.util.function.BiFunction<String, net.minecraft.tags.TagKey<net.minecraft.world.level.levelgen.structure.Structure>, Boolean> in =
                    (n, tag) -> reg.getHolderOrThrow(net.minecraft.resources.ResourceKey.create(
                            net.minecraft.core.registries.Registries.STRUCTURE, fid(n))).is(tag);
            for (String n : List.of("lookout_tower", "abandoned_castle", "hunters_bunker")) {
                check(in.apply(n, com.foglurker.world.FogStructures.LURKER_HOTSPOTS), n + " should be a lurker hotspot");
            }
            check(in.apply("fortified_castle", com.foglurker.world.FogStructures.WARDED_STRONGHOLDS), "the fortified castle should be warded");
            check(in.apply("fog_well", com.foglurker.world.FogStructures.FOG_WELLS), "the fog well should be tagged");
            check(!in.apply("abandoned_campfire", com.foglurker.world.FogStructures.LURKER_HOTSPOTS), "a campfire is not a hotspot");
            // Every chest's loot resolves and rolls, with the mod's own items in it.
            java.util.Map<String, net.minecraft.world.item.Item> must = java.util.Map.of(
                    "lookout_tower", com.foglurker.registry.ModItems.FOGGY_STICK.get(),
                    "abandoned_campfire", com.foglurker.registry.ModItems.FOGGY_STICK.get(),
                    "abandoned_castle", com.foglurker.registry.ModItems.TEETH_OF_THE_LURKER.get(),
                    "fortified_castle", com.foglurker.registry.ModItems.PROTECTOR_OF_THE_FOG.get(),
                    "hunters_bunker", com.foglurker.registry.ModItems.TEETH_OF_THE_LURKER.get(),
                    "fog_well", com.foglurker.registry.ModItems.FOG_OF_THE_NIGHT.get(),
                    "tower_destroyed", com.foglurker.registry.ModItems.ASCENSION_FROM_THE_FOG_SMITHING_TEMPLATE.get());
            for (String n : com.foglurker.world.FogStructures.ALL) {
                var table = server.reloadableRegistries().getLootTable(net.minecraft.resources.ResourceKey.create(
                        net.minecraft.core.registries.Registries.LOOT_TABLE, fid("chests/" + n)));
                check(table != net.minecraft.world.level.storage.loot.LootTable.EMPTY, "loot table chests/" + n + " not found");
                java.util.Set<net.minecraft.world.item.Item> seen = new java.util.HashSet<>();
                for (int seed = 0; seed < 40; seed++) {
                    var params = new net.minecraft.world.level.storage.loot.LootParams.Builder(h.getLevel())
                            .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, Vec3.ZERO)
                            .create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.CHEST);
                    var rolled = table.getRandomItems(params, seed);
                    for (ItemStack st : rolled) {
                        seen.add(st.getItem());
                    }
                    if (n.equals("tower_destroyed")) {
                        checkDestroyedTowerChest(rolled);
                    }
                }
                check(seen.contains(must.get(n)), "chests/" + n + " never gave " + must.get(n) + " in 40 rolls: " + seen);
            }
            // The common campfire can give the Ascension template too (12% a barrel): not only the rare structures and the kill.
            var campfire = server.reloadableRegistries().getLootTable(net.minecraft.resources.ResourceKey.create(
                    net.minecraft.core.registries.Registries.LOOT_TABLE, fid("chests/abandoned_campfire")));
            int fromCampfire = 0;
            for (int seed = 0; seed < 500; seed++) {
                var params = new net.minecraft.world.level.storage.loot.LootParams.Builder(h.getLevel())
                        .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, Vec3.ZERO)
                        .create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.CHEST);
                for (ItemStack st : campfire.getRandomItems(params, seed)) {
                    if (st.is(com.foglurker.registry.ModItems.ASCENSION_FROM_THE_FOG_SMITHING_TEMPLATE.get())) {
                        fromCampfire++;
                    }
                }
            }
            check(fromCampfire >= 30 && fromCampfire <= 95, "about 12% of campfire barrels hold the template: " + fromCampfire + " in 500");
            // Every template loads.
            var templates = server.getStructureManager();
            for (String n : List.of("lookout_tower", "abandoned_campfire", "hunters_bunker", "fog_well", "fog_well_village",
                    "abandoned_castle/courtyard_keep", "abandoned_castle/gatehouse", "abandoned_castle/wall_segment",
                    "abandoned_castle/corner_tower", "fortified_castle/main_keep", "fortified_castle/gatehouse",
                    "fortified_castle/wall_segment", "fortified_castle/corner_tower", "tower_destroyed")) {
                var t = templates.get(fid(n));
                check(t.isPresent() && t.get().getSize().getX() > 0, "template " + n + " did not load");
            }
            // The destroyed tower's chest is laid out by hand: the middle three slots, spyglass, note, template.
            var destroyed = templates.get(fid("tower_destroyed")).orElseThrow().save(new net.minecraft.nbt.CompoundTag());
            java.util.Map<Integer, String> slots = new java.util.TreeMap<>();
            String note = "";
            for (net.minecraft.nbt.Tag b : destroyed.getList("blocks", 10)) {
                net.minecraft.nbt.CompoundTag be = ((net.minecraft.nbt.CompoundTag) b).getCompound("nbt");
                for (net.minecraft.nbt.Tag it : be.getList("Items", 10)) {
                    slots.put((int) ((net.minecraft.nbt.CompoundTag) it).getByte("Slot"), ((net.minecraft.nbt.CompoundTag) it).getString("id"));
                    note += it.toString();
                }
            }
            check(slots.equals(java.util.Map.of(12, "minecraft:spyglass", 13, "minecraft:written_book",
                    14, "foglurker:ascension_from_the_fog_smithing_template")), "the destroyed tower's chest, slot by slot: " + slots);
            check(note.contains("UNKNOWN") && note.contains("Its weakness...") && note.contains("USE WA"), "the note is in it, signed UNKNOWN: " + note);
            h.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "structures2", timeoutTicks = 300)
    public static void structuresAssembleAndPlace(GameTestHelper h) {
        logged(h, () -> {
            ServerLevel level = h.getLevel();
            MinecraftServer server = level.getServer();
            var reg = server.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE);
            var gen = level.getChunkSource().getGenerator();
            // Each one is kept off water, and assembles (the castles from all their pieces) somewhere on dry land.
            var rs = level.getChunkSource().randomState();
            for (String n : com.foglurker.world.FogStructures.ALL) {
                var structure = reg.get(fid(n));
                check(structure instanceof com.foglurker.world.DryLandStructure, n + " is not kept off water");
                net.minecraft.world.level.levelgen.structure.StructureStart start = null;
                for (int k = 0; k < 80 && (start == null || !start.isValid()); k++) {
                    var at = new net.minecraft.world.level.ChunkPos(400 + k * 9, 400 - k * 5);
                    start = structure.generate(server.registryAccess(), gen, gen.getBiomeSource(), rs,
                        level.getStructureManager(), level.getSeed(), at, 0, level, b -> true);
                }
                check(start.isValid(), n + " did not assemble anywhere on dry land");
                int want = n.endsWith("castle") ? 6 : 1;
                check(start.getPieces().size() >= want, n + " has " + start.getPieces().size() + " pieces, wanted " + want);
                check(com.foglurker.world.DryLandStructure.onDryLand(gen, level, rs, start.getPieces()), n + " was laid out over water");
                com.foglurker.FogLurkerMod.LOGGER.info("Structure {} assembled from {} pieces, {}", n, start.getPieces().size(),
                        com.foglurker.world.FogStructures.box(start.getBoundingBox()));
            }
            // Out at sea none of them is ever built: find open water (everything within 48 blocks of a chunk's corner,
            // where a structure starts, is water) and try each one there.
            net.minecraft.world.level.ChunkPos sea = null;
            for (int r = 0; r <= 160 && sea == null; r += 4) {
                for (int dx = -r; dx <= r && sea == null; dx += 4) {
                    for (int dz = -r; dz <= r && sea == null; dz += 4) {
                        if (Math.max(Math.abs(dx), Math.abs(dz)) != r) {
                            continue; // (one ring at a time, nearest first)
                        }
                        boolean open = true;
                        for (int ox = -48; ox <= 48 && open; ox += 24) {
                            for (int oz = -48; oz <= 48 && open; oz += 24) {
                                open = com.foglurker.world.DryLandStructure.wetAt(gen, level, rs, dx * 16 + ox, dz * 16 + oz);
                            }
                        }
                        if (open) {
                            sea = new net.minecraft.world.level.ChunkPos(dx, dz);
                        }
                    }
                }
            }
            if (sea == null) {
                com.foglurker.FogLurkerMod.LOGGER.info("No open water within 2500 blocks of the middle of the test world: sea check skipped");
            } else {
                for (String n : com.foglurker.world.FogStructures.ALL) {
                    var structure = reg.get(fid(n));
                    var start = structure.generate(server.registryAccess(), gen, gen.getBiomeSource(), rs,
                        level.getStructureManager(), level.getSeed(), sea, 0, level, b -> true);
                    check(!start.isValid(), n + " was built out at sea, at chunk " + sea);
                    var inner = ((com.foglurker.world.DryLandStructure) structure).inner();
                    var bare = inner.generate(server.registryAccess(), gen, gen.getBiomeSource(), rs,
                            level.getStructureManager(), level.getSeed(), sea, 0, level, b -> true);
                    check(bare.isValid(), n + ": out at sea the layout itself fits, so the dry-land check is what must refuse it");
                }
                com.foglurker.FogLurkerMod.LOGGER.info("None of the structures is built out at sea (chunk {})", sea);
            }
            // A placed campfire leaves its barrel with the campfire loot in it.
            flatten(h, 24);
            var t = level.getStructureManager().get(fid("abandoned_campfire")).orElseThrow();
            var at = rel(h, -6, 0, -6); // (13 x 13, the fire in the middle)
            t.placeInWorld(level, at, at, new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings(),
                    level.getRandom(), 2);
            boolean found = false;
            for (var pos : net.minecraft.core.BlockPos.betweenClosed(at, at.offset(12, 5, 12))) {
                if (level.getBlockEntity(pos) instanceof net.minecraft.world.level.block.entity.BarrelBlockEntity barrel
                        && barrel.getLootTable() != null
                        && barrel.getLootTable().location().toString().equals("foglurker:chests/abandoned_campfire")) {
                    found = true;
                }
            }
            check(found, "the campfire's barrel has no loot table");
            check(level.getBlockState(at.offset(6, 1, 6)).is(net.minecraft.world.level.block.Blocks.CAMPFIRE)
                    && !level.getBlockState(at.offset(6, 1, 6)).getValue(net.minecraft.world.level.block.CampfireBlock.LIT),
                    "the campfire should be there, and out");
            h.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "structhooks", timeoutTicks = 200)
    public static void structureHooksWork(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 24);
            ServerLevel level = h.getLevel();
            MinecraftServer server = level.getServer();
            FogLurkerSavedData data = FogLurkerSavedData.get(server);
            if (data.inGrace()) {
                data.endGrace();
            }
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(server, p);
            long dayWas = level.getDayTime();
            double base = com.foglurker.config.FogLurkerConfig.COMMON.spawnChance.get();
            Runnable cleanUp = () -> {
                com.foglurker.world.FogStructures.testInside = null;
                com.foglurker.world.FogStructures.testWells = null;
                level.setDayTime(dayWas);
            };
            h.runAfterDelay(20, () -> logged(h, () -> {
                // Sleep paralysis: 25% in a bed in a hotspot, 5% anywhere else.
                com.foglurker.world.FogStructures.testInside = (pos, tag) -> tag == com.foglurker.world.FogStructures.LURKER_HOTSPOTS;
                check(com.foglurker.world.SleepParalysis.chance(p) == 0.25, "sleep paralysis in a hotspot should be 25%");
                check(com.foglurker.world.SleepParalysis.lieDown(p, 0.2), "a 0.2 roll in a hotspot should be sleep paralysis");
                com.foglurker.world.SleepParalysis.lieDown(p, 0.99);
                // Underground there is no lookout-tower view, even "inside" one.
                check(!com.foglurker.world.FogStructures.highInLookout(level, p.blockPosition()), "deep underground is not high up a tower");
                level.setDayTime(18000); // (the level notices it is night on its next tick)
            }));
            h.runAfterDelay(24, () -> logged(h, () -> {
                // The spawn roll: half again as likely with someone in a hotspot at night...
                check(Math.abs(LurkerDirector.spawnChance(server) - Math.min(1.0, base * 1.5)) < 1e-9,
                        "at night in a hotspot the roll should be " + Math.min(1.0, base * 1.5) + ", was " + LurkerDirector.spawnChance(server));
                // ...but not for someone outside one.
                com.foglurker.world.FogStructures.testInside = (pos, tag) -> false;
                check(Math.abs(LurkerDirector.spawnChance(server) - base) < 1e-9, "outside a hotspot the roll should stay " + base);
                check(com.foglurker.world.SleepParalysis.chance(p) == com.foglurker.world.SleepParalysis.CHANCE, "outside a hotspot it is 5%");
                com.foglurker.world.FogStructures.testInside = (pos, tag) -> tag == com.foglurker.world.FogStructures.LURKER_HOTSPOTS;
                level.setDayTime(6000);
            }));
            h.runAfterDelay(28, () -> logged(h, () -> {
                check(Math.abs(LurkerDirector.spawnChance(server) - base) < 1e-9, "by day the roll should stay " + base);
                // Villagers by a fog well hide; the one further off does not.
                var well = rel(h, 6, 0, 6);
                com.foglurker.world.FogStructures.testWells = List.of(well);
                check(com.foglurker.world.FogStructures.fogWellsNear(level, p.blockPosition(), 64).contains(well), "the well was not found");
                for (var old : level.getEntitiesOfClass(net.minecraft.world.entity.npc.Villager.class,
                        new net.minecraft.world.phys.AABB(well).inflate(48))) {
                    old.discard(); // (left over from other tests)
                }
                var near = net.minecraft.world.entity.EntityType.VILLAGER.create(level);
                var far = net.minecraft.world.entity.EntityType.VILLAGER.create(level);
                near.moveTo(well.getX() + 3.5, well.getY(), well.getZ() + 0.5);
                far.moveTo(well.getX() - 20.5, well.getY(), well.getZ() + 0.5);
                level.addFreshEntity(near);
                level.addFreshEntity(far);
                int hid = com.foglurker.brain.VillagersHide.hideAround(level, well, com.foglurker.brain.VillagersHide.PLACE_RADIUS, level.getGameTime());
                check(hid >= 1 && near.getBrain().hasMemoryValue(net.minecraft.world.entity.ai.memory.MemoryModuleType.HEARD_BELL_TIME)
                        && !far.getBrain().hasMemoryValue(net.minecraft.world.entity.ai.memory.MemoryModuleType.HEARD_BELL_TIME),
                        "only the villager by the well should hide (" + hid + " hid)");
                near.discard();
                far.discard();
                cleanUp.run();
                h.succeed();
            }));
            h.runAfterDelay(190, cleanUp); // (a failed step above still leaves nothing pretended behind)
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "herdlike", timeoutTicks = 500)
    public static void stolenAnimalsActLikeTheRealOnes(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 24);
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(h.getLevel().getServer(), p);
            FogLurkerEntity[] cowRef = new FogLurkerEntity[1];
            int[] facing = {0};
            int[] samples = {0};
            h.runAfterDelay(40, () -> logged(h, () -> {
                cowRef[0] = LurkerDirector.spawn(p, Disguise.COW, Boolean.FALSE);
                check(cowRef[0] != null, "could not spawn a cow copy");
            }));
            for (int i = 41; i <= 340; i++) {
                h.runAfterDelay(i, () -> {
                    FogLurkerEntity cow = cowRef[0];
                    if (cow == null || cow.isRemoved() || cow.distanceTo(p) > 40) {
                        return;
                    }
                    double want = Math.toDegrees(Math.atan2(p.getZ() - cow.getZ(), p.getX() - cow.getX())) - 90;
                    double off = Math.abs(net.minecraft.util.Mth.wrapDegrees(want - cow.getYHeadRot()));
                    samples[0]++;
                    if (off < 15) {
                        facing[0]++;
                    }
                });
            }
            h.runAfterDelay(360, () -> logged(h, () -> {
                // It used to stare almost all the time; a real cow only glances now and then.
                check(samples[0] >= 100, "the cow copy was not around to watch (" + samples[0] + " ticks)");
                check(facing[0] < samples[0] * 0.8, // (it glances at random, and learned stats allow up to 60%: still far from staring all the time)
                        "the cow copy stared at the player " + facing[0] + " of " + samples[0] + " ticks");
                FogLurkerMod.LOGGER.info("Herd copy faced the player {} of {} ticks", facing[0], samples[0]);
                if (cowRef[0] != null && !cowRef[0].isRemoved()) {
                    cowRef[0].brain().vanish(false);
                }
                h.succeed();
            }));
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "underbed", timeoutTicks = 200)
    public static void underTheBedOnlyWhileAsleep(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 24);
            MinecraftServer server = h.getLevel().getServer();
            FogLurkerSavedData data = FogLurkerSavedData.get(server);
            if (data.inGrace()) {
                data.endGrace();
            }
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(server, p);
            h.runAfterDelay(20, () -> logged(h, () -> {
                check(!com.foglurker.world.UnderTheBed.show(p), "never while they are awake");
                var head = rel(h, 3, 0, 4);
                var foot = head.north();
                var bed = net.minecraft.world.level.block.Blocks.RED_BED.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.BedBlock.FACING, net.minecraft.core.Direction.SOUTH);
                h.getLevel().setBlockAndUpdate(foot, bed.setValue(net.minecraft.world.level.block.BedBlock.PART,
                        net.minecraft.world.level.block.state.properties.BedPart.FOOT));
                h.getLevel().setBlockAndUpdate(head, bed.setValue(net.minecraft.world.level.block.BedBlock.PART,
                        net.minecraft.world.level.block.state.properties.BedPart.HEAD));
                p.startSleeping(head);
                check(p.isSleeping(), "the test player did not lie down");
                check(com.foglurker.world.UnderTheBed.lieDown(p, 0.0, 15),
                        "a low roll should bring it this sleep (" + com.foglurker.world.UnderTheBed.whyNot(p) + ")");
                check(!com.foglurker.world.UnderTheBed.lieDown(p, 0.99, 15), "a high roll should be a quiet sleep");
                check(com.foglurker.world.UnderTheBed.show(p), "it should show while they sleep");
                // Never in a sleep that is sleep paralysis.
                check(com.foglurker.world.SleepParalysis.lieDown(p, 0.0), "the test needs a sleep paralysis sleep");
                check(!com.foglurker.world.UnderTheBed.show(p), "not in a sleep paralysis sleep");
                com.foglurker.world.SleepParalysis.lieDown(p, 0.99);
                // Nor with it switched off in this world. (The world's own switch, not the config file: a config value
                // flipped off and on again in a test can be saved in the wrong order and stay off for the next run.)
                data.setNaturalSpawning(false);
                try {
                    check(!com.foglurker.world.UnderTheBed.lieDown(p, 0.0, 15), "with it switched off it never comes");
                } finally {
                    data.setNaturalSpawning(true);
                }
                p.stopSleeping();
                h.succeed();
            }));
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "newshapes", timeoutTicks = 100)
    public static void newShapesLookAndActRight(GameTestHelper h) {
        logged(h, () -> {
            // Every real mob of a new kind maps to its shape (a trader llama is a llama), and back.
            check(Disguise.byName("merchant") == Disguise.WANDERING_TRADER, "merchant should be the wandering trader");
            for (Disguise d : Disguise.values()) {
                if (d.renderType() != null && d != Disguise.DOG) {
                    var e = d.renderType().create(h.getLevel());
                    if (d == Disguise.BABY_VILLAGER && e instanceof net.minecraft.world.entity.AgeableMob child) {
                        child.setBaby(true);
                    }
                    check(e != null && Disguise.of(e) == d, d + " is not recognised from a real " + d.renderType());
                }
                check(d.isPassive() != (d.isHostile() || d == Disguise.PLAYER || d == Disguise.CRAWLER),
                        d + " must be exactly one of passive, hostile, a player copy or its true form");
            }
            check(Disguise.of(net.minecraft.world.entity.EntityType.TRADER_LLAMA.create(h.getLevel())) == Disguise.LLAMA,
                    "a trader llama should count as a llama");
            // Hostile shapes stalk like a zombie; villagers and animals blend in like a herd.
            flatten(h, 24);
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(h.getLevel().getServer(), p);
            h.runAfterDelay(40, () -> logged(h, () -> {
                FogLurkerEntity skeleton = LurkerDirector.spawn(p, Disguise.SKELETON, Boolean.FALSE);
                check(skeleton != null && skeleton.brain().encounter().mode() == LurkerBrain.Mode.ZOMBIE,
                        "a skeleton shape should stalk like a hostile mob");
                FogLurkerEntity villager = LurkerDirector.spawn(p, Disguise.VILLAGER, Boolean.FALSE);
                check(villager != null && villager.brain().encounter().mode() == LurkerBrain.Mode.HERD,
                        "a villager shape should blend in");
                check(villager.getVariant() >= 0 && villager.getVariant() < Disguise.VILLAGER_JOBS.length,
                        "a villager shape needs a job, got " + villager.getVariant());
                // In the dark it is any of the hostile kinds, not only a zombie.
                java.util.Set<Disguise> dark = java.util.EnumSet.noneOf(Disguise.class);
                RandomSource rr = RandomSource.create(1);
                for (int i = 0; i < 200; i++) {
                    dark.add(LurkerDirector.darkShapeForTests(h.getLevel(), p.blockPosition(), rr));
                }
                check(dark.size() >= 6 && dark.stream().allMatch(Disguise::isHostile), "dark shapes: " + dark);
                for (FogLurkerEntity l : List.of(skeleton, villager)) {
                    l.brain().vanish(false);
                }
                h.succeed();
            }));
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "haunt", timeoutTicks = 400)
    public void hauntings(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 16);
            ServerLevel level = h.getLevel();
            MinecraftServer server = level.getServer();
            level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_MOBGRIEFING).set(true, server);
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(server, p);
            p.teleportTo(level, p.getX(), p.getY(), p.getZ(), java.util.Set.of(), 0F, 0F); // facing +Z
            FogLurkerSavedData data = FogLurkerSavedData.get(server);
            RandomSource r = RandomSource.create(42);
            var blocks = net.minecraft.world.level.block.Blocks.TORCH.defaultBlockState();
            var behind = rel(h, 1, 0, -5);
            var soul = rel(h, 3, 0, -9);
            var inFront = rel(h, 1, 0, 7);
            level.setBlockAndUpdate(behind, blocks);
            level.setBlockAndUpdate(soul, net.minecraft.world.level.block.Blocks.SOUL_TORCH.defaultBlockState());
            level.setBlockAndUpdate(inFront, blocks);

            // Torches: only the ordinary one you cannot see goes out.
            check(com.foglurker.brain.Hauntings.snuffTorch(p, r), "the torch behind you should go out");
            check(level.getBlockState(behind).isAir(), "the torch behind the player is still there");
            check(level.getBlockState(soul).is(net.minecraft.world.level.block.Blocks.SOUL_TORCH), "a soul torch was put out");
            check(level.getBlockState(inFront).is(net.minecraft.world.level.block.Blocks.TORCH), "a torch in plain view was put out");
            check(!com.foglurker.brain.Hauntings.snuffTorch(p, r), "nothing left that it is allowed to put out");

            // Home: beds beat chests, and chests move home only when most of them are elsewhere.
            var prof = new com.foglurker.learning.PlayerBehaviorProfile();
            var a = new net.minecraft.core.BlockPos(0, 64, 0);
            var b = new net.minecraft.core.BlockPos(500, 64, 0);
            prof.usedContainerAt("o", a);
            prof.usedContainerAt("o", a);
            prof.usedContainerAt("o", b);
            check(prof.home().equals(a), "one chest far away must not move home");
            prof.usedContainerAt("o", b);
            prof.usedContainerAt("o", b);
            check(prof.home().equals(b), "home should follow where most chests are opened");
            prof.sleptAt("o", a);
            check(prof.home().equals(a) && prof.isNearHome("o", a.offset(5, 0, 5), 32), "a bed sets home");

            // Haunted books. In a chest they opened themselves (never one they did not), with their home in it at base.
            var chestPos = rel(h, 5, 0, 1);
            level.setBlockAndUpdate(chestPos, net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState());
            var mine = data.profile(p.getUUID());
            mine.sleptAt(level.dimension().location().toString(), chestPos);
            mine.addChat("anyone seen my pickaxe");
            mine.addChat("brb getting wood");
            check(!com.foglurker.brain.Hauntings.leaveBook(p, data, r, com.foglurker.brain.Hauntings.BookSpot.CONTAINER),
                    "never a book in a chest they have not opened themselves");
            mine.openedContainer(chestPos);
            check(com.foglurker.brain.Hauntings.leaveBook(p, data, r, com.foglurker.brain.Hauntings.BookSpot.CONTAINER),
                    "it should leave a book in the chest");
            var chest = (net.minecraft.world.Container) level.getBlockEntity(chestPos);
            ItemStack book = chest.getItem(0);
            checkHauntedBook(book, "in the chest");
            check(!com.foglurker.brain.Hauntings.leaveBook(p, data, r), "only one book every 4 minutes");
            // In a furnace they used: in its output slot, as if the furnace made it.
            mine.lastBookAt = Long.MIN_VALUE / 2;
            var furnacePos = rel(h, -4, 0, 2);
            level.setBlockAndUpdate(furnacePos, net.minecraft.world.level.block.Blocks.FURNACE.defaultBlockState());
            mine.openedContainer(furnacePos);
            check(com.foglurker.brain.Hauntings.leaveBook(p, data, r, com.foglurker.brain.Hauntings.BookSpot.FURNACE),
                    "it should leave a book in the furnace");
            checkHauntedBook(((net.minecraft.world.Container) level.getBlockEntity(furnacePos)).getItem(2), "in the furnace");
            // On an empty lectern.
            mine.lastBookAt = Long.MIN_VALUE / 2;
            var lecternPos = rel(h, 3, 0, -3);
            level.setBlockAndUpdate(lecternPos, net.minecraft.world.level.block.Blocks.LECTERN.defaultBlockState());
            check(com.foglurker.brain.Hauntings.leaveBook(p, data, r, com.foglurker.brain.Hauntings.BookSpot.LECTERN),
                    "it should leave a book on the lectern");
            check(level.getBlockState(lecternPos).getValue(net.minecraft.world.level.block.LecternBlock.HAS_BOOK)
                    && level.getBlockEntity(lecternPos) instanceof net.minecraft.world.level.block.entity.LecternBlockEntity lectern
                    && lectern.getBook().getHoverName().getString().equals(com.foglurker.brain.Hauntings.BOOK_TITLE),
                    "no haunted book on the lectern");
            // On the floor behind them, and never with their home written in it (anyone could pick it up).
            mine.lastBookAt = Long.MIN_VALUE / 2;
            for (var e : level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, p.getBoundingBox().inflate(16))) {
                e.discard();
            }
            check(com.foglurker.brain.Hauntings.leaveBook(p, data, r, com.foglurker.brain.Hauntings.BookSpot.GROUND),
                    "it should leave a book on the floor");
            var dropped = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, p.getBoundingBox().inflate(6),
                    e -> e.getItem().is(Items.WRITTEN_BOOK));
            check(dropped.size() == 1, "expected one book on the floor, found " + dropped.size());
            checkHauntedBook(dropped.get(0).getItem(), "on the floor");
            var floorBook = dropped.get(0);
            Vec3 toBook = floorBook.position().subtract(p.position());
            check(toBook.z < 0 && toBook.horizontalDistance() <= 5, "the floor book should be behind them (they face +Z): " + toBook);
            String coords = mine.homeX + " " + mine.homeY + " " + mine.homeZ;
            check(floorBook.getItem().get(net.minecraft.core.component.DataComponents.WRITTEN_BOOK_CONTENT).pages().stream()
                            .noneMatch(f -> f.raw().getString().contains(coords)),
                    "a book on the floor must never say where they live");
            // And with anything to put it in or on, one always appears.
            for (int seed = 0; seed < 8; seed++) {
                mine.lastBookAt = Long.MIN_VALUE / 2;
                chest.clearContent();
                check(com.foglurker.brain.Hauntings.leaveBook(p, data, RandomSource.create(seed)), "no book with seed " + seed);
            }

            // Knocking: nothing to knock on, then a window, then a door.
            check(com.foglurker.brain.Hauntings.knockSpot(level, p, r) == null, "nothing to knock on yet");
            var glass = rel(h, -6, 1, -1);
            level.setBlockAndUpdate(glass, net.minecraft.world.level.block.Blocks.GLASS_PANE.defaultBlockState());
            check(glass.equals(com.foglurker.brain.Hauntings.knockSpot(level, p, r)), "the window should be knocked on");
            level.setBlockAndUpdate(glass, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            var door = rel(h, -6, 0, 3);
            level.setBlockAndUpdate(door, net.minecraft.world.level.block.Blocks.OAK_DOOR.defaultBlockState());
            level.setBlockAndUpdate(door.above(), net.minecraft.world.level.block.Blocks.OAK_DOOR.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.DoorBlock.HALF,
                            net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER));
            check(door.equals(com.foglurker.brain.Hauntings.knockSpot(level, p, r)), "the door should be knocked on");
            check(com.foglurker.brain.Hauntings.knock(p, r), "knocking failed");

            // The test area is a pocket deep under real terrain, so right here it is "underground".
            check(com.foglurker.brain.SpotFinder.placeOf(level, p, null) == com.foglurker.brain.SpotFinder.Place.UNDERGROUND,
                    "120 blocks below the surface should count as underground");

            // A friend who is not online "joins".
            UUID ghost = UUID.randomUUID();
            var friend = data.profile(ghost);
            friend.lastKnownName = "GhostFriend";
            friend.addChat("lol come here");
            friend.lastSeenMillis = System.currentTimeMillis(); // plays here, just not right now
            check(com.foglurker.brain.Hauntings.ghostFriend(p, data, r), "an offline friend should be able to haunt");

            // Sounds, the apparition request and the random picker must all run cleanly.
            check(com.foglurker.brain.Hauntings.sound(p, data, r), "sound haunting failed");
            for (int seed = 0; seed < 30; seed++) { // (the new ones too: a door, a branch, something crawling)
                check(com.foglurker.brain.Hauntings.sound(p, data, net.minecraft.util.RandomSource.create(seed)), "sound " + seed + " failed");
            }
            com.foglurker.brain.Hauntings.apparition(p);
            // Jumpscares: every one of the sudden sounds runs (seeds 0..199 cover all thirteen), and the config switch stops them.
            for (int seed = 0; seed < 200; seed++) {
                check(com.foglurker.brain.Hauntings.jumpscare(p, net.minecraft.util.RandomSource.create(seed)), "jumpscare " + seed + " failed");
            }
            check(com.foglurker.brain.Hauntings.run(com.foglurker.brain.Hauntings.Kind.JUMPSCARE, p, data, r), "a jumpscare should run");
            com.foglurker.config.FogLurkerConfig.COMMON.jumpscares.set(false);
            try {
                check(!com.foglurker.brain.Hauntings.run(com.foglurker.brain.Hauntings.Kind.JUMPSCARE, p, data, r),
                        "with jumpscares off there must be none");
                check(!com.foglurker.brain.Hauntings.run(com.foglurker.brain.Hauntings.Kind.FOG_SURGE, p, data, r),
                        "with jumpscares off the fog must not rush in");
            } finally {
                com.foglurker.config.FogLurkerConfig.COMMON.jumpscares.set(true);
            }
            check(com.foglurker.brain.Hauntings.haunt(p, data, r) != null, "no haunting could run");
            // Let the queued footsteps, chat line and "left the game" play out.
            h.runAfterDelay(120, h::succeed);
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "places", timeoutTicks = 200)
    public void itWaitsOutsideYourWindow(GameTestHelper h) {
        logged(h, () -> {
            ServerLevel level = h.getLevel();
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(level.getServer(), p);
            // Build a field on the real surface far above the test pocket, and stand on it.
            int px = p.getBlockX();
            int pz = p.getBlockZ();
            int sy = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, px, pz) + 2;
            var grass = net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState();
            var air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
            for (int x = -18; x <= 18; x++) {
                for (int z = -18; z <= 18; z++) {
                    level.setBlock(new net.minecraft.core.BlockPos(px + x, sy - 1, pz + z), grass, 2);
                    for (int y = 0; y < 24; y++) {
                        level.setBlock(new net.minecraft.core.BlockPos(px + x, sy + y, pz + z), air, 2);
                    }
                }
            }
            p.teleportTo(level, px + 0.5, sy, pz + 0.5, java.util.Set.of(), 0F, 0F);
            var home = new net.minecraft.core.BlockPos(px, sy, pz);
            check(com.foglurker.brain.SpotFinder.placeOf(level, p, home) == com.foglurker.brain.SpotFinder.Place.SURFACE,
                    "standing in an open field should count as the surface");
            // Put a roof over the player: now they are indoors, at home.
            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    level.setBlock(new net.minecraft.core.BlockPos(px + x, sy + 3, pz + z),
                            net.minecraft.world.level.block.Blocks.OAK_PLANKS.defaultBlockState(), 2);
                }
            }
            check(com.foglurker.brain.SpotFinder.placeOf(level, p, home) == com.foglurker.brain.SpotFinder.Place.INDOORS,
                    "under a roof at home should count as indoors, got " + com.foglurker.brain.SpotFinder.placeOf(level, p, home));
            Vec3 outside = com.foglurker.brain.SpotFinder.findOutside(level, p, RandomSource.create(3));
            check(outside != null, "no spot outside the house was found");
            var feet = net.minecraft.core.BlockPos.containing(outside);
            check(level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, feet.getX(), feet.getZ()) == feet.getY(),
                    "the spot must be out in the open, not under the roof: " + feet.toShortString());
            double d = outside.distanceTo(p.position());
            check(d >= 3 && d <= 17, "it should stand 5-16 blocks from you, was " + d);
            // And the watcher really appears there: close, outside, and it does not flee at once.
            FogLurkerSavedData data = FogLurkerSavedData.get(level.getServer());
            data.profile(p.getUUID()).sleptAt(level.dimension().location().toString(), home);
            FogLurkerEntity l = LurkerDirector.spawn(p, Disguise.CRAWLER, Boolean.FALSE);
            check(l != null && l.distanceTo(p) < 20, "the watcher should appear right outside, was "
                    + (l == null ? "null" : String.valueOf(l.distanceTo(p))));
            h.runAfterDelay(30, () -> {
                check(!l.isRemoved() && !l.isFlopped(), "it left the window straight away");
                l.brain().vanish(true);
                // Send the player back down so later tests find them where they expect.
                h.succeed();
            });
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "sink", timeoutTicks = 300)
    public void sinksIntoTheGroundWhenSpotted(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 30);
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(h.getLevel().getServer(), p);
            h.runAfterDelay(80, () -> logged(h, () -> {
                FogLurkerEntity l = LurkerDirector.spawn(p, Disguise.CRAWLER, Boolean.FALSE);
                check(l != null, "no spawn");
                h.runAfterDelay(10, () -> logged(h, () -> {
                    check(l.onGround(), "it should be standing on the ground");
                    l.brain().vanish(false);
                    check(l.isFlopped() && !l.isRemoved(), "spotted in its real shape it should flop flat, not pop");
                    h.succeedWhen(() -> check(l.isRemoved(), "it never finished flopping"));
                }));
            }));
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "force", timeoutTicks = 1400)
    public void forceHideStalkAttackAndEndGrace(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 30);
            ServerLevel level = h.getLevel();
            MinecraftServer server = level.getServer();
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(server, p);
            var d = server.getCommands().getDispatcher();
            var op = p.createCommandSourceStack().withPermission(2).withSuppressedOutput();
            var noCheats = p.createCommandSourceStack().withPermission(0).withSuppressedOutput();
            check(d.execute("foglurker endgrace", noCheats) == 0, "endgrace must be cheats only");
            int out = LurkerDirector.active().size();
            check(d.execute("foglurker force attack", noCheats) == 0 && LurkerDirector.active().size() == out,
                    "force must be cheats only");
            // Without cheats the command is still found (no "Incorrect argument for command"), it just refuses.
            check(d.parse("foglurker force attack", noCheats).getExceptions().isEmpty()
                    && d.parse("foglurker force attack", noCheats).getContext().getCommand() != null,
                    "players without cheats should get a clear refusal, not a parse error");

            FogLurkerSavedData data = FogLurkerSavedData.get(server);
            d.execute("foglurker endgrace", op);
            check(!data.inGrace(), "endgrace did not end the grace period");
            LurkerDifficulty before = data.difficulty();
            data.setDifficulty(LurkerDifficulty.VERY_EASY); // the longest grace: must still be over
            check(!data.inGrace(), "switching to a longer mode brought the grace period back");
            data.setDifficulty(before);

            // A patch of tall grass 26 blocks away for it to hide in.
            var grass = net.minecraft.world.level.block.Blocks.TALL_GRASS.defaultBlockState();
            for (int x = 24; x <= 28; x++) {
                for (int z = -2; z <= 2; z++) {
                    net.minecraft.world.level.block.DoublePlantBlock.placeAt(level, grass, rel(h, x, 0, z), 2);
                }
            }
            Vec3 cover = com.foglurker.brain.SpotFinder.findCover(level, rel(h, 20, 0, 1), p.position(), 14, 20);
            check(cover != null && cover.distanceTo(Vec3.atBottomCenterOf(rel(h, 26, 0, 0))) < 4,
                    "it should find the tall grass to hide in, found " + cover);
            // The creature's own search, spread over ticks: a few rows a tick, the same answer.
            var spread = new com.foglurker.brain.SpotFinder.CoverSearch(rel(h, 20, 0, 1), p.position(), 14, 20);
            int ticks = 0;
            while (!spread.step(level, com.foglurker.brain.SpotFinder.CoverSearch.ROWS_PER_TICK)) {
                ticks++;
                check(spread.result() == null, "no answer before the search is done");
            }
            check(ticks + 1 == 5 && cover.equals(spread.result()),
                    "spread over 5 ticks with the same answer: " + (ticks + 1) + " ticks, " + spread.result());

            h.runAfterDelay(80, () -> logged(h, () -> {
                d.execute("foglurker force hide", op);
                FogLurkerEntity hider = LurkerDirector.active().get(0);
                check(hider.getDisguise() == Disguise.CRAWLER && !hider.brain().encounter().willAttack(), "hide: should be the pale crawler, not attacking");
                // Up to 13 s to walk to the grass (it can appear 15-55 blocks away) and lie down.
                h.runAfterDelay(260, () -> logged(h, () -> {
                    check(hider.isRemoved() || hider.isLying() || hider.isFlopped(),
                            "hide: it should be lying down by now (" + hider.brain().describe() + ")");
                    check(hider.isRemoved() || !hider.isLying() || hider.getBbHeight() < 0.7F, "lying down, its hitbox should be low too");
                    if (!hider.isRemoved()) {
                        hider.brain().vanish(true);
                    }

                    d.execute("foglurker force stalk", op);
                    FogLurkerEntity stalker = LurkerDirector.active().get(0);
                    String spawnedAt = stalker.blockPosition().toShortString() + " d=" + stalker.distanceTo(p);
                    check(stalker.brain().encounter().mode() == LurkerBrain.Mode.STALKER, "stalk: wrong mode");
                    // Look straight at it: it must drop flat and freeze.
                    double dx = stalker.getX() - p.getX();
                    double dz = stalker.getZ() - p.getZ();
                    float yaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90F;
                    p.teleportTo(level, p.getX(), p.getY(), p.getZ(), java.util.Set.of(), yaw, 0F);
                    p.setYHeadRot(yaw); // a real client keeps the head turned too; "looking" is judged by the head
                    // Give it up to 2 s to notice (it checks every tick; the test server runs far faster than 20/s).
                    waitUntil(h, 40, () -> stalker.isRemoved() || stalker.isLying(), () -> logged(h, () -> {
                        check(stalker.isRemoved() || stalker.isLying(), "stalk: looked at, it should drop flat ("
                                + stalker.brain().describe() + ", player at " + p.blockPosition().toShortString()
                                + " yaw " + p.getYRot() + ", dist " + stalker.distanceTo(p) + ", LOS " + p.hasLineOfSight(stalker)
                                + ", spawned " + spawnedAt + ", view " + p.getViewVector(1F) + " rot " + p.getYRot() + "/" + p.getXRot()
                                + ", dir " + stalker.position().subtract(p.getEyePosition()).normalize() + ")");
                        if (!stalker.isRemoved()) {
                            stalker.brain().vanish(true);
                        }
                        p.setHealth(20F);
                        d.execute("foglurker force attack", op);
                        FogLurkerEntity hunter = LurkerDirector.active().get(0);
                        check(hunter.brain().phase() == LurkerBrain.Phase.ATTACK, "attack: it should be hunting at once");
                        h.succeedWhen(() -> {
                            check(p.getHealth() < 20F, "attack: no hit yet (" + hunter.brain().describe() + ")");
                            hunter.brain().vanish(true);
                        });
                    }));
                }));
            }));
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "retention", timeoutTicks = 200)
    public void voiceSnippetsExpireAfterThirtyDays(GameTestHelper h) {
        logged(h, () -> {
            long day = 24L * 60 * 60 * 1000;
            long now = System.currentTimeMillis();
            short[] pcm = new short[48000];
            for (int i = 0; i < pcm.length; i++) {
                pcm[i] = (short) (Math.sin(i / 20.0) * 8000);
            }
            UUID gone = UUID.randomUUID();
            UUID active = UUID.randomUUID();
            VoiceConsent.optIn(gone);
            VoiceConsent.optIn(active);
            SnippetStore.saveAsync(gone, pcm.clone());
            SnippetStore.saveAsync(active, pcm.clone());
            // (Saving runs on another thread: on a busy machine give it up to 7.5 seconds. All the checks are
            // scheduled here, up front, and the first one that finds both saved runs the rest.)
            boolean[] ran = {false};
            for (int wait = 30; wait <= 150; wait += 30) {
                final boolean last = wait == 150;
                h.runAfterDelay(wait, () -> logged(h, () -> {
                if (ran[0]) {
                    return;
                }
                // Ticks can race by while the server catches up: wait for the saving thread itself (it runs its
                // jobs in order, so once an empty job has run, both saves before it are done).
                try {
                    SnippetStore.io().submit(() -> { }).get(10, TimeUnit.SECONDS);
                } catch (Exception e) {
                    throw new IllegalStateException("the snippet thread did not finish", e);
                }
                boolean saved = SnippetStore.count(gone) == 1 && SnippetStore.count(active) == 1;
                if (!saved && !last) {
                    return;
                }
                ran[0] = true;
                check(saved, "snippets were not saved");
                // "gone" removed the mod 31 days ago and never came back; "active" played yesterday.
                VoiceConsent.touch(gone, now - 31 * day);
                VoiceConsent.touch(active, now - day);
                int expired = VoiceConsent.expireStale(now, com.foglurker.voice.VoiceRetention.RETENTION_MILLIS);
                check(expired >= 1 && SnippetStore.count(gone) == 0 && !VoiceConsent.isOptedIn(gone),
                        "31 days unseen: snippets must be deleted");
                check(SnippetStore.count(active) == 1 && VoiceConsent.isOptedIn(active), "seen yesterday: snippets must stay");
                // The same expiry runs while the server sits empty (nobody online to trigger the usual check).
                UUID away = UUID.randomUUID();
                VoiceConsent.optIn(away);
                VoiceConsent.touch(away, now - 31 * day);
                com.foglurker.voice.VoiceRetention.emptyHeartbeat(now);
                check(!VoiceConsent.isOptedIn(away), "an empty server must still expire someone unseen for 30 days");

                // The whole mod unused for 31 days: everything is wiped when it next starts.
                com.foglurker.voice.VoiceRetention.stamp(now - 31 * day);
                com.foglurker.voice.VoiceRetention.onStart(now);
                check(SnippetStore.count(active) == 0 && !VoiceConsent.isOptedIn(active),
                        "after 31 days without the mod running, every snippet must be wiped on start");
                // ...but a normal restart keeps everything.
                VoiceConsent.optIn(active);
                com.foglurker.voice.VoiceRetention.onStart(now + day);
                check(VoiceConsent.isOptedIn(active), "a normal restart must not wipe anything");
                VoiceConsent.optOut(active);
                // A voice with no opt-in on record is never kept: a start-up sweep deletes it, and leaves opted-in players alone.
                UUID orphan = UUID.randomUUID();
                UUID keeper = UUID.randomUUID();
                VoiceConsent.optIn(keeper);
                java.nio.file.Path orphanFile = SecureStorage.voiceRoot().resolve(orphan.toString()).resolve("1-a.snip");
                java.nio.file.Path keeperFile = SecureStorage.voiceRoot().resolve(keeper.toString()).resolve("1-a.snip");
                SecureStorage.writeEncrypted(orphanFile, new byte[]{1, 2, 3, 4});
                SecureStorage.writeEncrypted(keeperFile, new byte[]{1, 2, 3, 4});
                com.foglurker.voice.VoiceRetention.onStart(now + day);
                check(!java.nio.file.Files.exists(orphanFile) && !java.nio.file.Files.exists(orphanFile.getParent()),
                        "a snippet with no opt-in on record must be deleted at start-up");
                check(java.nio.file.Files.exists(keeperFile), "the sweep must not touch an opted-in player's snippets");
                check(!VoiceConsent.hasUnsavedChanges(), "consent changes should be on disk");
                VoiceConsent.optOut(keeper);
                check(!java.nio.file.Files.exists(keeperFile), "opting out deletes the snippets");
                String note = new String(java.nio.file.Files.readAllBytes(SecureStorage.root().resolve("READ_ME.txt")),
                        StandardCharsets.UTF_8);
                check(note.contains("safe") || note.contains("delete it"), "the folder note is missing");
                h.succeed();
            }));
            }
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "secure", timeoutTicks = 200)
    public void secureFolderConsentAndSnippets(GameTestHelper h) {
        logged(h, () -> secureFolderConsentAndSnippetsImpl(h));
    }

    private static void secureFolderConsentAndSnippetsImpl(GameTestHelper h) throws Exception {
        byte[] plain = "hello from the fog".getBytes(StandardCharsets.UTF_8);
        byte[] enc = SecureStorage.encrypt(plain);
        check(!new String(enc, StandardCharsets.ISO_8859_1).contains("hello"), "ciphertext leaks plaintext");
        check(Arrays.equals(SecureStorage.decrypt(enc), plain), "decrypt(encrypt(x)) != x");
        enc[enc.length - 1] ^= 1;
        boolean tamperDetected = false;
        try {
            SecureStorage.decrypt(enc);
        } catch (IOException expected) {
            tamperDetected = true;
        }
        check(tamperDetected, "tampering was not detected");

        String key = "AIzaTESTKEY_0123456789abcdef";
        String realKey = ApiKeyStore.storedKey(); // put back afterwards so tests never delete a real key
        try {
            ApiKeyStore.set(key);
            check(key.equals(ApiKeyStore.get()), "API key did not round-trip");
            byte[] raw = Files.readAllBytes(SecureStorage.root().resolve("gemini_api_key.enc"));
            String onDisk = new String(raw, StandardCharsets.ISO_8859_1);
            check(!onDisk.contains("AIza") && !new String(raw, StandardCharsets.UTF_16LE).contains("AIza"),
                    "API key is stored in plain text");
            check(key.equals(new String(SecureStorage.decrypt(raw), StandardCharsets.UTF_8)), "the stored key does not decrypt back");
            check(!java.util.Arrays.equals(SecureStorage.encrypt(key.getBytes(StandardCharsets.UTF_8)),
                    SecureStorage.encrypt(key.getBytes(StandardCharsets.UTF_8))), "encrypting twice must never give the same bytes");
            check(ApiKeyStore.masked(key).equals("AIza…cdef"), "masking is wrong: " + ApiKeyStore.masked(key));
            ApiKeyStore.set(null);
            check(!Files.exists(SecureStorage.root().resolve("gemini_api_key.enc")), "clearing did not delete the key file");
        } finally {
            ApiKeyStore.set(realKey); // even if a check above failed
        }

        UUID id = UUID.randomUUID();
        check(!VoiceConsent.isOptedIn(id), "players must start opted out");
        SnippetStore.saveAsync(id, new short[4800]);
        VoiceConsent.optIn(id);
        check(VoiceConsent.isOptedIn(id), "opt-in did not stick");
        short[] pcm = new short[48000];
        for (int i = 0; i < pcm.length; i++) {
            pcm[i] = (short) (Math.sin(i / 20.0) * 8000);
        }
        short[] original = pcm.clone(); // saveAsync owns (and zeroes) the array it is given
        SnippetStore.saveAsync(id, pcm);
        h.runAfterDelay(40, () -> {
            check(SnippetStore.count(id) == 1, "expected exactly 1 snippet (the pre-opt-in one must be dropped), got "
                    + SnippetStore.count(id));
            short[] back = SnippetStore.loadRandom(id);
            check(back != null && Arrays.equals(back, original), "snippet did not round-trip");
            int deleted = VoiceConsent.optOut(id);
            check(deleted == 1 && SnippetStore.count(id) == 0, "opt-out must delete every snippet");
            check(!VoiceConsent.isOptedIn(id), "opt-out did not stick");
            h.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "chat", timeoutTicks = 100)
    public void chatCopiesTypingStyle(GameTestHelper h) {
        logged(h, () -> chatCopiesTypingStyleImpl(h));
    }

    private static void chatCopiesTypingStyleImpl(GameTestHelper h) throws Exception {
        ChatStyle style = ChatStyle.analyze(List.of("lol come here bro", "bro wait for me", "where r u",
                "lol ok", "i found diamonds bro", "dont go there"));
        String out = style.apply("Come here!", RandomSource.create(7));
        check(out.equals(out.toLowerCase()), "should be lowercase like the samples: " + out);
        check(!out.endsWith("!") && !out.endsWith("."), "should drop punctuation like the samples: " + out);

        MimicChat.Context ctx = new MimicChat.Context("Alex", "Steve", null, "north-east", false, List.of());
        for (MimicChat.Intent intent : MimicChat.Intent.values()) {
            String said = MimicChat.compose(ctx, intent, intent == MimicChat.Intent.REPLY ? "where are you" : null,
                    RandomSource.create(intent.ordinal())).get(5, TimeUnit.SECONDS);
            check(said != null && !said.isBlank() && said.length() <= 120, intent + " produced: " + said);
        }
        check(MimicChat.sanitize("<Alex> \"come here\"\nsecond line", ctx).equals("come here"), "sanitize failed");
        check(MimicChat.sanitize("Alex: §cfollow me", ctx).equals("follow me"), "sanitize failed on prefix/colour");
        h.succeed();
    }

    private static void setStatic(Class<?> c, String name, Object value) throws ReflectiveOperationException {
        java.lang.reflect.Field f = c.getDeclaredField(name);
        f.setAccessible(true);
        f.set(null, value);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "consentlock", timeoutTicks = 100)
    public void optOutWhileTheListIsLocked(GameTestHelper h) {
        logged(h, () -> {
            UUID id = UUID.randomUUID();
            check(VoiceConsent.optIn(id) && VoiceConsent.isOptedIn(id), "opt-in did not stick");
            java.nio.file.Path list = SecureStorage.root().resolve("voice_consent.json");
            java.nio.file.Path aside = SecureStorage.root().resolve("voice_consent.json.testaside");
            java.nio.file.Path marker = SecureStorage.root().resolve("voice_optouts").resolve(id.toString());
            Files.move(list, aside, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            try {
                Files.createSymbolicLink(list, list.getFileName()); // a link to itself: there, but cannot be opened
                setStatic(VoiceConsent.class, "loaded", false); // as if the server had just started
                setStatic(VoiceConsent.class, "retryAt", 0L);
                check(!VoiceConsent.isReadable(), "a list that cannot be opened must not count as readable");
                check(!VoiceConsent.isOptedIn(id), "while the list is locked nobody counts as opted in");
                VoiceConsent.optOut(id);
                check(Files.exists(marker), "an opt-out while the list is locked must be written down");
                // A restart before the list opens: only the marker remembers the opt-out.
                java.lang.reflect.Field pending = VoiceConsent.class.getDeclaredField("PENDING_OUT");
                pending.setAccessible(true);
                ((java.util.Set<?>) pending.get(null)).clear();
            } finally {
                Files.deleteIfExists(list); // the link, not what it points at
                Files.move(aside, list);
                setStatic(VoiceConsent.class, "retryAt", 0L);
            }
            check(VoiceConsent.isReadable(), "the list should open again");
            check(!VoiceConsent.isOptedIn(id), "the opt-out made while the list was locked must be applied");
            check(!Files.exists(marker), "the marker goes once the list on disk holds the opt-out");
            h.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "bell3", timeoutTicks = 400)
    public void ringingARealBellByHand(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 24);
            LurkerDirector.resetBells();
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(h.getLevel().getServer(), p);
            h.runAfterDelay(80, () -> logged(h, () -> {
                p.setHealth(20F);
                net.minecraft.core.BlockPos bell = h.absolutePos(new net.minecraft.core.BlockPos(4, 0, 4));
                h.getLevel().setBlockAndUpdate(bell, net.minecraft.world.level.block.Blocks.BELL.defaultBlockState());
                FogLurkerEntity l = hunter(h, p, 12.5, 1.5);
                p.gameMode.useItemOn(p, h.getLevel(), p.getMainHandItem(), net.minecraft.world.InteractionHand.MAIN_HAND,
                        new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(bell), net.minecraft.core.Direction.NORTH, bell, false));
                check(h.getLevel().getBlockEntity(bell) instanceof net.minecraft.world.level.block.entity.BellBlockEntity b && b.shaking,
                        "right-clicking the bell should ring it");
                h.runAfterDelay(3, () -> logged(h, () -> {
                    check(l.isRemoved() || l.brain().phase() == LurkerBrain.Phase.FLEE,
                            "a bell rung by hand should drive it off (" + l.brain().describe() + ")");
                    l.brain().vanish(true);
                    h.succeed();
                }));
            }));
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "meet4", timeoutTicks = 800)
    public void creativeAfterRunIsNoEscape(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 24);
            MinecraftServer server = h.getLevel().getServer();
            server.setDifficulty(Difficulty.NORMAL, true);
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(server, p);
            h.runAfterDelay(80, () -> logged(h, () -> {
                p.setHealth(20F);
                FogLurkerEntity l = LurkerDirector.spawnNightMeeting(p, true);
                check(l != null, "no spot for the night meeting");
                l.brain().forceKickScene(false); // (the rare kick ending is tested on its own)
                h.runAfterDelay(LurkerBrain.MEETING_RUN + 2, () -> logged(h, () -> {
                    p.setGameMode(GameType.CREATIVE);
                    h.runAfterDelay(5, () -> logged(h, () -> {
                        check(l.isRemoved() || l.brain().isEnded(), "it should leave a creative player (" + l.brain().describe() + ")");
                        check(LurkerDirector.leftAloneTicks(p) == 0, "switching to creative is not getting away: no 15-minute peace");
                        p.setGameMode(GameType.SURVIVAL);
                        h.succeed();
                    }));
                }));
            }));
        });
    }

    /** Another mod that refuses to let the creature die (Fabric's ALLOW_DEATH, registered once, switched on here). */
    private static volatile boolean cancelLurkerDeaths;

    static {
        net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.ALLOW_DEATH.register(
                (entity, source, amount) -> !(cancelLurkerDeaths && entity instanceof FogLurkerEntity));
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "deathcancel", timeoutTicks = 200)
    public void cancelledDeathChangesNothing(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 24);
            MinecraftServer server = h.getLevel().getServer();
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(server, p);
            h.runAfterDelay(40, () -> logged(h, () -> {
                FogLurkerEntity l = LurkerDirector.spawn(p, Disguise.ZOMBIE, Boolean.FALSE);
                check(l != null, "no spawn");
                l.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
                long restBefore = FogLurkerSavedData.get(server).restUntil();
                cancelLurkerDeaths = true;
                try {
                    // (not a player's hit: that would make it reveal itself first)
                    l.hurt(h.getLevel().damageSources().generic(), 100000F);
                } finally {
                    cancelLurkerDeaths = false;
                }
                check(l.getDisguise() == Disguise.ZOMBIE, "a cancelled death must keep its disguise, it is " + l.getDisguise());
                check(l.getMainHandItem().is(Items.IRON_SWORD), "a cancelled death must keep its gear");
                check(!l.brain().isEnded() && !l.isRemoved(), "a cancelled death must not end the visit");
                check(FogLurkerSavedData.get(server).restUntil() == restBefore, "a cancelled death must not start the rest");
                l.brain().vanish(true);
                h.succeed();
            }));
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "stopping", timeoutTicks = 200)
    public void closingTheWorldMidHuntIsAnEscape(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 24);
            MinecraftServer server = h.getLevel().getServer();
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(server, p);
            h.runAfterDelay(40, () -> logged(h, () -> {
                FogLurkerEntity l = hunter(h, p, 12.5, 1.5);
                var profile = FogLurkerSavedData.get(server).profile(p.getUUID());
                int before = profile.escapes;
                l.brain().onServerStopping();
                l.brain().onServerStopping(); // (only once per visit)
                check(profile.escapes == Math.min(before + 1, 10), "closing the world mid-hunt should count as getting away once, "
                        + before + " -> " + profile.escapes);
                profile.escapes = before;
                l.brain().vanish(true);
                h.succeed();
            }));
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "digsafe", timeoutTicks = 200)
    public void neverDigsIntoLavaOrWater(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 24);
            MinecraftServer server = h.getLevel().getServer();
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(server, p);
            h.runAfterDelay(40, () -> logged(h, () -> {
                FogLurkerEntity l = hunter(h, p, 8.5, 1.5);
                ServerLevel level = h.getLevel();
                var stone = net.minecraft.world.level.block.Blocks.STONE.defaultBlockState();
                net.minecraft.core.BlockPos dry = h.absolutePos(new net.minecraft.core.BlockPos(5, 1, 6));
                net.minecraft.core.BlockPos byLava = h.absolutePos(new net.minecraft.core.BlockPos(5, 1, 10));
                net.minecraft.core.BlockPos byWater = h.absolutePos(new net.minecraft.core.BlockPos(5, 1, 14));
                for (net.minecraft.core.BlockPos b : List.of(dry, byLava, byWater)) {
                    level.setBlock(b, stone, 2);
                }
                level.setBlock(byLava.east(), net.minecraft.world.level.block.Blocks.LAVA.defaultBlockState(), 2);
                level.setBlock(byWater.above(), net.minecraft.world.level.block.Blocks.WATER.defaultBlockState(), 2);
                check(l.brain().canBreak(dry), "plain stone should be breakable");
                check(!l.brain().canBreak(byLava), "stone holding back lava must never be broken");
                // One poured bucket is only a spill (it walks through those), so the stone under it may go...
                check(l.brain().canBreak(byWater), "stone under a single bucket of water should be breakable");
                // ...but not under a pool: two joined sources are a body of water.
                net.minecraft.core.BlockPos pool = byWater.above().south();
                level.setBlock(pool.below(), stone, 2);
                level.setBlock(pool, net.minecraft.world.level.block.Blocks.WATER.defaultBlockState(), 2);
                check(!l.brain().canBreak(byWater), "stone holding back a body of water must never be broken");
                level.setBlock(byLava.east(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
                level.setBlock(byWater.above(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
                level.setBlock(pool, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
                l.brain().vanish(true);
                h.succeed();
            }));
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "waterfall", timeoutTicks = 300)
    public static void waterfallFromALakeIsStillTheLake(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 24);
            ServerLevel level = h.getLevel();
            var stone = net.minecraft.world.level.block.Blocks.STONE.defaultBlockState();
            var water = net.minecraft.world.level.block.Blocks.WATER.defaultBlockState();
            // Two ledges 4 blocks high: a pool of two joined sources on one (a body of water), a lone poured bucket on
            // the other (a spill). Each runs off the east edge, falls, and spreads out over the ground below.
            for (int z0 : new int[] {0, 21}) {
                for (int x = 0; x <= 3; x++) {
                    for (int y = 0; y <= 3; y++) {
                        for (int z = z0 - 1; z <= z0 + 1; z++) {
                            level.setBlock(h.absolutePos(new net.minecraft.core.BlockPos(x, y, z)), stone, 2);
                        }
                    }
                }
            }
            level.setBlock(h.absolutePos(new net.minecraft.core.BlockPos(2, 4, 0)), water, 3);
            level.setBlock(h.absolutePos(new net.minecraft.core.BlockPos(3, 4, 0)), water, 3);
            level.setBlock(h.absolutePos(new net.minecraft.core.BlockPos(3, 4, 21)), water, 3);
            h.runAfterDelay(160, () -> logged(h, () -> {
                net.minecraft.core.BlockPos fall = h.absolutePos(new net.minecraft.core.BlockPos(4, 1, 0));
                net.minecraft.core.BlockPos run = h.absolutePos(new net.minecraft.core.BlockPos(6, 0, 0));
                net.minecraft.core.BlockPos spillFall = h.absolutePos(new net.minecraft.core.BlockPos(4, 1, 21));
                net.minecraft.core.BlockPos spillRun = h.absolutePos(new net.minecraft.core.BlockPos(6, 0, 21));
                for (net.minecraft.core.BlockPos b : List.of(fall, run, spillFall, spillRun)) {
                    check(level.getFluidState(b).is(net.minecraft.tags.FluidTags.WATER), "the water has not flowed to " + b.toShortString());
                }
                check(com.foglurker.brain.SpotFinder.isWaterBodyBlock(level, fall), "a waterfall from a pool is part of the pool");
                check(com.foglurker.brain.SpotFinder.isWaterBodyBlock(level, run), "water run out from under a pool's waterfall is part of the pool");
                check(!com.foglurker.brain.SpotFinder.isWaterBodyBlock(level, spillFall), "a lone bucket's waterfall is only a spill");
                check(!com.foglurker.brain.SpotFinder.isWaterBodyBlock(level, spillRun), "the run of a lone bucket's water is only a spill");
                h.succeed();
            }));
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "sleepvision", timeoutTicks = 200)
    public static void sleepPictureAfterThreeDaysOrSeeingIt(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 24);
            ServerLevel level = h.getLevel();
            MinecraftServer server = level.getServer();
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(server, p);
            var data = com.foglurker.world.FogLurkerSavedData.get(server);
            var prof = data.profile(p.getUUID());
            prof.sleepParalysisSeen = false;
            prof.sawRealShape = false;
            long now = server.overworld().getDayTime();
            prof.firstDayTime = now;
            check(com.foglurker.world.SleepParalysis.daysPassed(p, prof) < 3 && !com.foglurker.world.SleepParalysis.seesPicture(p, prof),
                    "someone who just started should not see the picture yet");
            prof.firstDayTime = now - 3 * 24000L;
            check(com.foglurker.world.SleepParalysis.seesPicture(p, prof), "after three days the picture shows every time they sleep");
            prof.firstDayTime = now;
            // In a disguise it does not count; seen as itself (its pale shape), it does.
            FogLurkerEntity l = com.foglurker.registry.ModEntities.FOG_LURKER.get().create(level);
            Vec3 at = h.absoluteVec(new Vec3(1.5, 0, 9.5));
            l.moveTo(at.x, at.y, at.z, 0F, 0F);
            l.setNoAi(true);
            l.setDisguise(Disguise.COW);
            level.addFreshEntity(l);
            Vec3 eye = p.getEyePosition();
            double dx = l.getX() - eye.x;
            double dz = l.getZ() - eye.z;
            p.teleportTo(level, p.getX(), p.getY(), p.getZ(), java.util.Set.of(),
                    (float) Math.toDegrees(Math.atan2(dz, dx)) - 90F, 5F);
            h.runAfterDelay(30, () -> logged(h, () -> {
                check(!prof.sawRealShape, "seeing it as a cow is not seeing it");
                l.setDisguise(Disguise.CRAWLER);
                h.runAfterDelay(30, () -> logged(h, () -> {
                    check(prof.sawRealShape, "looking straight at its pale shape should count as seeing it");
                    check(com.foglurker.world.SleepParalysis.seesPicture(p, prof), "once seen, the picture shows every time they sleep");
                    prof.sawRealShape = false;
                    l.discard();
                    h.succeed();
                }));
            }));
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "fogarmor", timeoutTicks = 100)
    public static void armourOfTheFogProtects(GameTestHelper h) {
        logged(h, () -> {
            MinecraftServer server = h.getLevel().getServer();
            ServerPlayer p = player(h, 1.5, 1.5);
            net.minecraft.world.entity.EquipmentSlot[] slots = {net.minecraft.world.entity.EquipmentSlot.HEAD,
                    net.minecraft.world.entity.EquipmentSlot.CHEST, net.minecraft.world.entity.EquipmentSlot.LEGS,
                    net.minecraft.world.entity.EquipmentSlot.FEET};
            for (int i = 0; i < 4; i++) {
                p.setItemSlot(slots[i], new net.minecraft.world.item.ItemStack(com.foglurker.armor.FogArmor.supplier(i).get()));
            }
            check(com.foglurker.armor.FogArmor.hasFullSet(p), "four pieces of Armour of the Fog should be a full set");
            check(com.foglurker.armor.FogArmor.damageReductionPercent(p) == 80,
                    "a full set made from netherite should take 80% off, took " + com.foglurker.armor.FogArmor.damageReductionPercent(p));
            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(com.foglurker.registry.ModEffects.MAULED, 200));
            check(!com.foglurker.effect.MauledEffect.isMauled(p), "a full set should shake off Mauled");
            check(server.getRecipeManager().byKey(fid("helmet_of_the_fog")).isPresent(), "the smithing recipe is not loaded");
            check(server.getRecipeManager().byKey(fid("ascension_from_the_fog_smithing_template")).isPresent(), "the template recipe is not loaded");
            com.foglurker.armor.FogArmor.checkFullSetAdvancement(p);
            var adv = server.getAdvancements().get(fid("ascension_from_the_fog"));
            check(adv != null && p.getAdvancements().getOrStartProgress(adv).isDone(), "the full set should earn its advancement");
            for (var slot : slots) {
                p.setItemSlot(slot, net.minecraft.world.item.ItemStack.EMPTY);
            }
            h.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "advancements", timeoutTicks = 100)
    public static void ownAdvancementsLoadAndAreGranted(GameTestHelper h) {
        logged(h, () -> {
            MinecraftServer server = h.getLevel().getServer();
            for (String n : List.of("root", "first_sighting", "still_breathing", "the_fog_lifts", "teeth_in_the_leg", "for_whom_the_bell_tolls", "hmm_did_i_do_that", "can_you_see_me", "pressed_fog", "forged_in_fog", "begone", "off_the_map", "lookout", "cold_ashes", "fallen_keep", "last_light", "dug_in", "something_in_the_well", "mapped_the_fog", "ascension_from_the_fog")) {
                check(server.getAdvancements().get(fid(n)) != null, "advancement foglurker:" + n + " did not load");
            }
            ServerPlayer p = player(h, 1.5, 1.5);
            com.foglurker.world.ModAdvancements.award(p, com.foglurker.world.ModAdvancements.BEGONE);
            check(com.foglurker.world.ModAdvancements.has(p, com.foglurker.world.ModAdvancements.BEGONE), "a granted advancement should be done");
            com.foglurker.world.ModAdvancements.award(p, "no_such_advancement"); // (a missing one is skipped, never thrown)
            h.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "bunkerdoor", timeoutTicks = 100)
    public static void theBunkerCanBeWalkedInto(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 24);
            ServerLevel level = h.getLevel();
            var template = level.getStructureManager().get(fid("hunters_bunker")).orElseThrow();
            // Buried as in the wild: in solid stone (inside the test's open space; the world's floor is close below).
            net.minecraft.core.BlockPos at = h.absolutePos(new net.minecraft.core.BlockPos(-5, 1, -11));
            for (net.minecraft.core.BlockPos b : net.minecraft.core.BlockPos.betweenClosed(at, at.offset(10, 16, 22))) {
                level.setBlock(b, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2);
            }
            template.placeInWorld(level, at, at, new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings(),
                    level.getRandom(), 2);
            // Something taller than a player, on the top step, must find its own way down the steps and in at the door
            // (nothing hanging in the way, nothing to dig).
            var walker = net.minecraft.world.entity.EntityType.ZOMBIE.create(level);
            net.minecraft.core.BlockPos top = at.offset(5, 13, 22);
            walker.moveTo(top.getX() + 0.5, top.getY(), top.getZ() + 0.5, 180F, 0F);
            walker.setOnGround(true); // (a walker only plans a path from where it stands)
            var path = walker.getNavigation().createPath(at.offset(5, 1, 8), 0);
            check(path != null && path.canReach(), "the bunker's steps and door cannot be walked: the path stops at "
                    + (path == null ? "the top" : path.getEndNode() == null ? "?" : path.getEndNode().asBlockPos().subtract(at).toShortString()));
            walker.discard();
            h.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "voiceclone", timeoutTicks = 900)
    public void voiceCopyNeedsSpokenConsentAndIsDeleted(GameTestHelper h) throws Exception {
        ServerPlayer p = player(h, 1.5, 1.5);
        UUID id = p.getUUID();
        record Seen(String method, String path, String key, String body) {
        }
        List<Seen> seen = java.util.Collections.synchronizedList(new ArrayList<>());
        short[] speech = new short[2400]; // 0.1 s of 24 kHz "speech" the fake Google sends back
        for (int i = 0; i < speech.length; i++) {
            speech[i] = (short) (Math.sin(i / 7.0) * 8000);
        }
        java.nio.ByteBuffer raw = java.nio.ByteBuffer.allocate(speech.length * 2).order(java.nio.ByteOrder.LITTLE_ENDIAN);
        raw.asShortBuffer().put(speech);
        String speechB64 = java.util.Base64.getEncoder().encodeToString(raw.array());
        com.sun.net.httpserver.HttpServer server = com.sun.net.httpserver.HttpServer.create(
                new java.net.InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", ex -> {
            String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            String path = ex.getRequestURI().getPath();
            seen.add(new Seen(ex.getRequestMethod(), path, ex.getRequestHeaders().getFirst("x-goog-api-key"), body));
            String reply = "{}";
            if (path.endsWith("/voices")) {
                reply = "{\"id\":\"voice_fake123\",\"type\":\"replicated\",\"model\":\"gemini-3.8-flash-tts\"}";
            } else if (path.endsWith("/interactions")) {
                reply = "{\"steps\":[{\"type\":\"model_output\",\"content\":[{\"type\":\"audio\",\"mime_type\":\"audio/l16\",\"data\":\""
                        + speechB64 + "\"}]}]}";
            }
            byte[] out = reply.getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().add("Content-Type", "application/json");
            ex.sendResponseHeaders(200, out.length);
            ex.getResponseBody().write(out);
            ex.close();
        });
        server.start();
        String previous = ApiKeyStore.storedKey();
        String key = "AIzaFAKE_test_key_0123456789abcdefXYZ";
        Runnable cleanUp = () -> {
            com.foglurker.chat.GeminiClient.setBaseUrlForTests(null);
            try {
                ApiKeyStore.set(previous);
            } catch (IOException ignored) {
            }
            server.stop(0);
        };
        boolean[] optedOut = {false};
        try {
            com.foglurker.chat.GeminiClient.setBaseUrlForTests("http://127.0.0.1:" + server.getAddress().getPort() + "/v1beta/models/");
            ApiKeyStore.set(key);
            VoiceConsent.optIn(id);
            com.foglurker.voice.VoiceClone.setForTests(id, null);
            var other = java.util.UUID.randomUUID();
            check(com.foglurker.voice.VoiceClone.accept(other), "the voice copy list should be readable");
            com.foglurker.voice.VoiceClone.forgetEveryone();
            check(!com.foglurker.voice.VoiceClone.hasAccepted(other), "wiping everything must withdraw accepted terms too");
            com.foglurker.voice.VoiceClone.accept(id); // (/fglurk ADVANCED accept-terms)
            check(com.foglurker.voice.VoiceClone.hasAccepted(id), "accepting the terms should be remembered");
            check(com.foglurker.voice.VoiceClone.stateOf(id).equals("none"), "status should say there is no voice copy yet");

            // Sound made into speech, and the audio Google sends back read right (raw 24 kHz PCM and WAV, to 48 kHz).
            var said = com.foglurker.voice.VoiceClone.synthesize(key, "voice_fake123", "hey come here").get(20, TimeUnit.SECONDS);
            check(said != null && said.length == speech.length * 2, "the line should come back as 48 kHz speech: " + (said == null ? null : said.length));
            Seen tts = seen.get(seen.size() - 1);
            check(tts.path().equals("/v1beta/interactions") && tts.body().contains("\"voice\":\"voice_fake123\"")
                    && tts.body().contains("hey come here") && key.equals(tts.key()) && !tts.path().contains(key),
                    "the speech request is wrong: " + tts.path());

            // Broken audio from Google is refused, not read forever (a chunk with a size that would go backwards).
            byte[] broken = new byte[64];
            java.nio.ByteBuffer bb = java.nio.ByteBuffer.wrap(broken).order(java.nio.ByteOrder.LITTLE_ENDIAN);
            bb.put("RIFF".getBytes(StandardCharsets.US_ASCII)).putInt(56).put("WAVE".getBytes(StandardCharsets.US_ASCII))
                    .put("junk".getBytes(StandardCharsets.US_ASCII)).putInt(-8);
            check(com.foglurker.voice.VoiceClone.parseAudio("{\"output_audio\":{\"data\":\""
                    + java.util.Base64.getEncoder().encodeToString(broken) + "\"}}") == null, "broken audio should be refused");

            // A copy made with another key is not "deleted" with this one (it would only get "not found"): it waits.
            var elsewhere = java.util.UUID.randomUUID();
            com.foglurker.voice.VoiceClone.setForTests(elsewhere, "voice_otherkey1");
            com.foglurker.voice.VoiceClone.madeWithForTests("voice_otherkey1", "AIzaANOTHER_key_0123456789abcdefXYZ");
            com.foglurker.voice.VoiceClone.forget(elsewhere);
            check(com.foglurker.voice.VoiceClone.pendingDeletes().contains("voice_otherkey1")
                    && seen.stream().noneMatch(s -> s.path().endsWith("voice_otherkey1")),
                    "a copy made with another key must wait for that key, not be counted as deleted");
            com.foglurker.voice.VoiceClone.dropPendingForTests("voice_otherkey1");

            // Nothing is sent until they have read the consent sentence and talked: then both go, as WAV.
            com.foglurker.voice.VoiceClone.startForTests(p);
            int before = seen.size();
            short[] voice = new short[SnippetStore.SAMPLE_RATE / 10];
            for (int i = 0; i < voice.length; i++) {
                voice[i] = (short) (Math.sin(i / 9.0) * 9000);
            }
            for (int i = 0; i < 50; i++) { // 5 s: the consent sentence
                com.foglurker.voice.VoiceClone.feed(id, voice.clone());
            }
            long now = System.currentTimeMillis();
            com.foglurker.voice.VoiceClone.stepForTests(id, now + 500);
            check("CONSENT".equals(com.foglurker.voice.VoiceClone.phaseForTests(id)), "still reading: it should wait for a pause");
            com.foglurker.voice.VoiceClone.stepForTests(id, now + 2000);
            check("REFERENCE".equals(com.foglurker.voice.VoiceClone.phaseForTests(id)), "after the sentence it should ask them to talk");
            check(seen.size() == before, "nothing may be sent before they have talked");
            for (int i = 0; i < 160; i++) { // 16 s of talking
                com.foglurker.voice.VoiceClone.feed(id, voice.clone());
            }
            com.foglurker.voice.VoiceClone.stepForTests(id, System.currentTimeMillis() + 2000);
            check("SENDING".equals(com.foglurker.voice.VoiceClone.phaseForTests(id)), "it should send them now");
            check(com.foglurker.voice.VoiceClone.start(p) != null && "SENDING".equals(com.foglurker.voice.VoiceClone.phaseForTests(id)),
                    "a new recording must not replace one that is being sent");
        } catch (Throwable t) {
            cleanUp.run();
            throw t;
        }
        h.succeedWhen(() -> {
            try {
                if (!optedOut[0]) {
                    check(com.foglurker.voice.VoiceClone.has(id), "the voice copy is not made yet");
                    check(com.foglurker.voice.VoiceClone.copiesMadeToday(id) == 1, "the copy should count towards the daily limit");
                    Seen made = seen.stream().filter(s -> s.path().equals("/v1beta/voices")).findFirst().orElseThrow();
                    check(made.method().equals("POST") && key.equals(made.key()) && !made.path().contains(key), "wrong voice request");
                    var root = com.google.gson.JsonParser.parseString(made.body()).getAsJsonObject();
                    var v = root.getAsJsonObject("voice");
                    check(root.get("store").getAsBoolean() && "replicated".equals(v.get("type").getAsString()), "it should ask for a stored copy");
                    for (String part : new String[]{"source_audio", "consent_audio"}) {
                        var a = v.getAsJsonObject("replicated").getAsJsonObject(part);
                        byte[] wav = java.util.Base64.getDecoder().decode(a.get("data").getAsString());
                        check("audio/wav".equals(a.get("mime_type").getAsString()) && wav.length > 44 && wav[0] == 'R' && wav[8] == 'W',
                                part + " should be a WAV file");
                    }
                    check(!made.body().contains(p.getGameProfile().getName()) && !made.body().contains(id.toString()),
                            "nothing naming the player may go to Google");
                    // Opting out of voice snippets deletes the copy, here and at Google.
                    VoiceConsent.optOut(id);
                    optedOut[0] = true;
                    check(!com.foglurker.voice.VoiceClone.has(id), "opting out must remove the voice copy at once");
                    check(!com.foglurker.voice.VoiceClone.hasAccepted(id), "opting out must withdraw the accepted terms too");
                    throw new GameTestAssertException("waiting for the delete");
                }
                check(seen.stream().anyMatch(s -> s.method().equals("DELETE") && s.path().equals("/v1beta/voices/voice_fake123")),
                        "the voice copy was not deleted at Google");
                check(!com.foglurker.voice.VoiceClone.pendingDeletes().contains("voice_fake123"), "the delete is still pending");
                cleanUp.run();
            } catch (GameTestAssertException e) {
                throw e;
            } catch (RuntimeException e) {
                throw new GameTestAssertException(e.toString());
            }
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "chatmemory", timeoutTicks = 100)
    public void chatOptOutKeepsNoWords(GameTestHelper h) {
        logged(h, () -> {
            MinecraftServer server = h.getLevel().getServer();
            ServerPlayer quiet = player(h, 1.5, 1.5);
            ServerPlayer other = player(h, 3.5, 1.5);
            var data = com.foglurker.world.FogLurkerSavedData.get(server);
            com.foglurker.learning.ChatMemory.reset();
            // Someone who turned learning off speaks: not even the server's memory of the last line keeps their words.
            com.foglurker.learning.ChatMemory.onChat(server, quiet, "synthetic secret line 42", false, null);
            var f = com.foglurker.learning.ChatMemory.class.getDeclaredField("last");
            f.setAccessible(true);
            Object said = f.get(null);
            check(said != null && !said.toString().contains("synthetic secret line 42"),
                    "an opted-out player's words must not be kept, even in memory: " + said);
            // ...and the next line is never paired with what they said.
            var prof = data.profile(other.getUUID());
            prof.forgetChat();
            prof.chatLearningOff = false;
            com.foglurker.learning.ChatMemory.onChat(server, other, "an answer", true, prof);
            check(prof.replyPairs.isEmpty(), "an answer to an opted-out player must not be learned: " + prof.replyPairs.size());
            com.foglurker.learning.ChatMemory.reset();
        });
        h.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "chatmemory", timeoutTicks = 100)
    public void geminiPromptsCarryNoNames(GameTestHelper h) {
        logged(h, () -> {
            // Synthetic names: the prompts sent to Gemini hold placeholders, and the answer gets the names back here.
            String copied = "Zqx_CopiedTest";
            String target = "Zqx_TargetTest";
            // (Lines it said before, and what it heard, can hold the names too: they are replaced inside quotes as well.)
            var ctx = new com.foglurker.chat.MimicChat.Context(copied, target, null, "north", true,
                    java.util.List.of("hey " + target + " over here", "its me " + copied.toLowerCase(java.util.Locale.ROOT)));
            for (var intent : com.foglurker.chat.MimicChat.Intent.values()) {
                String prompts = com.foglurker.chat.MimicChat.promptsForTests(ctx, intent, "where r u " + copied);
                String lower = prompts.toLowerCase(java.util.Locale.ROOT);
                check(!lower.contains(copied.toLowerCase(java.util.Locale.ROOT)) && !lower.contains(target.toLowerCase(java.util.Locale.ROOT)),
                        intent + ": a player's name went into the prompt");
                check(prompts.contains("{me}") && prompts.contains("{t}"), intent + ": the placeholders are missing");
            }
            String back = com.foglurker.chat.MimicChat.named("yo {t} its {me}", ctx);
            check(back.equals("yo " + target + " its " + copied), "names not put back: " + back);
        });
        h.succeed();
    }

    // =================================================================== Christmas: the crucifix, the enraged chase, churches

    private static ItemStack crucifix() {
        return new ItemStack(com.foglurker.registry.ModItems.CRUCIFIX.get());
    }

    private static int taggedDisplays(GameTestHelper h) {
        return h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.Display.BlockDisplay.class,
                new net.minecraft.world.phys.AABB(h.absolutePos(net.minecraft.core.BlockPos.ZERO)).inflate(80),
                d -> d.getTags().contains(com.foglurker.brain.DivineIntervention.TAG)).size();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "crucifix", timeoutTicks = 300)
    public void crucifixAnswersOnlyTheLurkersKillingBlowOnce(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 24);
            MinecraftServer server = h.getLevel().getServer();
            server.setDifficulty(Difficulty.NORMAL, true);
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(server, p);
            h.runAfterDelay(80, () -> logged(h, () -> { // (after the 3 s a new player cannot be hurt)
                FogLurkerEntity l = hunter(h, p, 6.5, 1.5);
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, crucifix());
                p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, new ItemStack(Items.TOTEM_OF_UNDYING));
                // Anything else that would kill you: the totem saves you as always, and the crucifix is kept.
                p.setHealth(2F);
                p.invulnerableTime = 0;
                p.hurt(h.getLevel().damageSources().generic(), 100F);
                check(p.isAlive() && p.getOffhandItem().isEmpty() && p.getMainHandItem().getCount() == 1,
                        "a fall or an arrow uses the totem, never the crucifix");
                // Its blow that does not kill: nothing happens.
                p.setHealth(20F);
                p.invulnerableTime = 0;
                p.hurt(com.foglurker.registry.ModDamageTypes.source(l, com.foglurker.registry.ModDamageTypes.LURKER), 2F);
                check(!l.brain().inIntervention() && p.getMainHandItem().getCount() == 1, "only the killing blow is answered");
                // Its killing blow, with a totem in the other hand: the crucifix answers, alone, and the hit never lands.
                p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, new ItemStack(Items.TOTEM_OF_UNDYING));
                p.setHealth(2F);
                p.invulnerableTime = 0;
                p.hurt(com.foglurker.registry.ModDamageTypes.source(l, com.foglurker.registry.ModDamageTypes.LURKER), 100F);
                check(p.isAlive() && p.getHealth() == 2F, "the killing blow must not land: health " + p.getHealth());
                check(p.getMainHandItem().isEmpty(), "the crucifix is used up");
                check(p.getOffhandItem().is(Items.TOTEM_OF_UNDYING), "never two items for one blow: the totem stays");
                check(l.brain().inIntervention() && !l.brain().canIntervene(), "the scene starts, and never twice");
                check(!l.hurt(h.getLevel().damageSources().playerAttack(p), 10F), "held by the hand, nothing reaches it");
                // Any way out cleans up every hand and cloud.
                l.brain().vanish(false);
                check(!l.brain().inIntervention() && com.foglurker.brain.DivineIntervention.liveParts() == 0
                        && taggedDisplays(h) == 0, "hands or clouds left behind: " + taggedDisplays(h));
                // A leftover hand from a crash or restart never comes back into the world.
                var stray = net.minecraft.world.entity.EntityType.BLOCK_DISPLAY.create(h.getLevel());
                stray.addTag(com.foglurker.brain.DivineIntervention.TAG);
                Vec3 at = h.absoluteVec(new Vec3(3, 2, 3));
                stray.moveTo(at.x, at.y, at.z);
                h.getLevel().addFreshEntity(stray);
                h.runAfterDelay(3, () -> logged(h, () -> { // (removed on the next server task, not inside the load callback)
                    check(stray.isRemoved() && taggedDisplays(h) == 0, "an orphaned hand was let into the world");
                    h.succeed();
                }));
            }));
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "crucifix2", timeoutTicks = 300)
    public void banishmentCarriesItAwayAndCleansUp(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 24);
            MinecraftServer server = h.getLevel().getServer();
            server.setDifficulty(Difficulty.NORMAL, true);
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(server, p);
            check(com.foglurker.brain.DivineIntervention.chooseOutcome(0.7, 0.69) == com.foglurker.brain.DivineIntervention.Outcome.BANISHED
                    && com.foglurker.brain.DivineIntervention.chooseOutcome(0.7, 0.7) == com.foglurker.brain.DivineIntervention.Outcome.ESCAPED
                    && com.foglurker.brain.DivineIntervention.chooseOutcome(0.0, 0.0) == com.foglurker.brain.DivineIntervention.Outcome.ESCAPED
                    && com.foglurker.brain.DivineIntervention.chooseOutcome(1.0, 0.999) == com.foglurker.brain.DivineIntervention.Outcome.BANISHED,
                    "the outcome follows the chance");
            h.runAfterDelay(80, () -> logged(h, () -> { // (after the 3 s a new player cannot be hurt)
                FogLurkerEntity l = hunter(h, p, 6.5, 1.5);
                l.brain().interveneUnderSkyForTests(p, com.foglurker.brain.DivineIntervention.Outcome.BANISHED);
                l.brain().stepInterventionForTests(150);
                check(taggedDisplays(h) > 0 && com.foglurker.brain.DivineIntervention.liveParts() == taggedDisplays(h),
                        "the clouds and hands are out: " + taggedDisplays(h));
                check(l.brain().interventionUnderSkyForTests() && l.brain().inIntervention(), "the full scene runs");
                check(l.getAct() == FogLurkerEntity.ACT_SKY_DREAD, "it cowers as the sky parts: act " + l.getAct());
                l.brain().stepInterventionForTests(30); // (past the grab)
                check(l.getAct() == FogLurkerEntity.ACT_HELD, "it struggles in the closed hand: act " + l.getAct());
                l.brain().stepInterventionForTests(60); // (the last moments before it is carried off)
                check(l.getAct() == FogLurkerEntity.ACT_HELD_LIMP, "it goes limp as it is carried off: act " + l.getAct());
                l.brain().stepInterventionForTests(400);
                check(l.brain().isEnded(), "carried away: it must be gone");
                check(com.foglurker.brain.DivineIntervention.liveParts() == 0 && taggedDisplays(h) == 0, "the hands and clouds are gone too");
                check(LurkerDirector.leftAloneTicks(p) > 0, "a banishment leaves them alone a long while");
                h.runAfterDelay(3, () -> logged(h, () -> { // (removed on the next server task)
                    check(l.isRemoved(), "carried away: it must be gone");
                    check(LurkerDirector.active().stream().noneMatch(x -> x == l), "and the director no longer counts it");
                    LurkerDirector.leaveAlone(p, 0);
                    h.succeed();
                }));
            }));
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "crucifix3", timeoutTicks = 400)
    public void escapeEnragesItOnceAndTheChaseEnds(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 24);
            MinecraftServer server = h.getLevel().getServer();
            server.setDifficulty(Difficulty.NORMAL, true);
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(server, p);
            h.runAfterDelay(80, () -> logged(h, () -> { // (after the 3 s a new player cannot be hurt)
                FogLurkerEntity l = hunter(h, p, 6.5, 1.5);
                var speed = l.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
                double before = speed.getValue();
                l.brain().interveneForTests(p, com.foglurker.brain.DivineIntervention.Outcome.ESCAPED);
                l.brain().stepInterventionForTests(60);
                check(l.getAct() == FogLurkerEntity.ACT_HELD, "held by the light: act " + l.getAct());
                l.brain().stepInterventionForTests(65); // (into the tearing free)
                check(l.getAct() == FogLurkerEntity.ACT_BREAK_FREE && l.brain().inIntervention(), "it tears itself free: act " + l.getAct());
                l.brain().stepInterventionForTests(400);
                check(!l.isRemoved() && l.brain().isEnraged() && l.isEnraged(), "it broke free, enraged");
                check(com.foglurker.brain.DivineIntervention.liveParts() == 0 && taggedDisplays(h) == 0, "no hand left behind");
                check(h.getLevel().noCollision(l), "it never lands inside blocks");
                check(Math.abs(speed.getValue() - before * 2) < 1e-6, "twice as fast: " + before + " -> " + speed.getValue());
                l.brain().breakFreeForTests(p, l.position()); // (again: the modifier must not stack)
                check(Math.abs(speed.getValue() - before * 2) < 1e-6, "the speed must not stack: " + speed.getValue());
                check(p.getUUID().equals(l.brain().musicForTests()), "the chase music plays for the one being chased");
                check(!l.brain().canIntervene(), "no second crucifix in the same visit");
                // Its blow, enraged, ends you whatever you wear.
                for (var slot : new net.minecraft.world.entity.EquipmentSlot[]{net.minecraft.world.entity.EquipmentSlot.HEAD,
                        net.minecraft.world.entity.EquipmentSlot.CHEST, net.minecraft.world.entity.EquipmentSlot.LEGS,
                        net.minecraft.world.entity.EquipmentSlot.FEET}) {
                    p.setItemSlot(slot, new ItemStack(switch (slot) {
                        case HEAD -> Items.NETHERITE_HELMET;
                        case CHEST -> Items.NETHERITE_CHESTPLATE;
                        case LEGS -> Items.NETHERITE_LEGGINGS;
                        default -> Items.NETHERITE_BOOTS;
                    }));
                }
                p.setHealth(20F);
                p.invulnerableTime = 0;
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, crucifix());
                l.doHurtTarget(p);
                check(!p.isAlive() || p.getHealth() <= 0F, "the enraged blow kills through full netherite");
                check(p.getMainHandItem().getCount() == 1 || p.isDeadOrDying(), "and no crucifix answers it a second time");
                h.succeed();
            }));
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "crucifix6", timeoutTicks = 40)
    public void aStillPartOfTheCrucifixSceneIsNotSentAgain(GameTestHelper h) {
        logged(h, () -> {
            ServerLevel level = h.getLevel();
            net.minecraft.world.entity.Display.BlockDisplay d = new net.minecraft.world.entity.Display.BlockDisplay(
                    net.minecraft.world.entity.EntityType.BLOCK_DISPLAY, level);
            d.setPos(h.absoluteVec(new Vec3(1.5, 2, 1.5)));
            level.addFreshEntity(d);
            try {
                org.joml.Quaternionf rot = new org.joml.Quaternionf();
                com.foglurker.brain.DivineIntervention.placeForTests(d, 1F, 30F, 2F, rot, 7F, 2F, 7F);
                check(d.saveWithoutId(new net.minecraft.nbt.CompoundTag()).getInt("interpolation_duration") == 0,
                        "its first pose is where it starts, at once (not a flight up from where it was made)");
                d.getEntityData().packDirty();
                com.foglurker.brain.DivineIntervention.placeForTests(d, 1F, 30F, 2F, rot, 7F, 2F, 7F);
                check(!d.getEntityData().isDirty(), "a part that has not moved must not be sent again (the client replays its last move)");
                com.foglurker.brain.DivineIntervention.placeForTests(d, 1F, 29F, 2F, rot, 7F, 2F, 7F);
                check(d.getEntityData().isDirty(), "a part that moved is sent");
                check(d.saveWithoutId(new net.minecraft.nbt.CompoundTag()).getInt("interpolation_duration") == 2, "and glides there");
                h.succeed();
            } finally {
                d.discard();
            }
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "crucifix6", timeoutTicks = 200)
    public void aKillingBlowAtArmsLengthFlingsItClearOfTheHand(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 24);
            MinecraftServer server = h.getLevel().getServer();
            server.setDifficulty(Difficulty.NORMAL, true);
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(server, p);
            h.runAfterDelay(80, () -> logged(h, () -> { // (after the 3 s a new player cannot be hurt)
                FogLurkerEntity l = hunter(h, p, 3.5, 1.5);
                l.brain().interveneUnderSkyForTests(p, com.foglurker.brain.DivineIntervention.Outcome.BANISHED);
                double d = Math.hypot(l.getX() - p.getX(), l.getZ() - p.getZ());
                check(d >= com.foglurker.brain.DivineIntervention.CLEAR_OF_HAND - 1, "thrown clear of the hand: " + d);
                check(h.getLevel().noCollision(l), "onto ground it fits on");
                l.brain().stepInterventionForTests(400);
                check(l.brain().isEnded(), "carried away all the same");
                check(com.foglurker.brain.DivineIntervention.liveParts() == 0 && taggedDisplays(h) == 0, "the hands and clouds are gone");
                LurkerDirector.leaveAlone(p, 0);
                h.succeed();
            }));
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "crucifix6", timeoutTicks = 300)
    public void theEnragedChaseIsNotCalledOffByItsLandingDistance(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 54);
            MinecraftServer server = h.getLevel().getServer();
            server.setDifficulty(Difficulty.NORMAL, true);
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(server, p);
            h.runAfterDelay(80, () -> logged(h, () -> {
                FogLurkerEntity l = hunter(h, p, 6.5, 1.5);
                // Where it lands when it breaks free: about 50 blocks off (45 to 55).
                l.brain().breakFreeForTests(p, new Vec3(p.getX() + 51, l.getY(), p.getZ()));
                check(l.brain().isEnraged() && l.distanceTo(p) > 48, "enraged, far off: " + l.distanceTo(p));
                int headStart = com.foglurker.config.FogLurkerConfig.COMMON.enragedHeadStartSeconds.get() * 20;
                for (int i = 0; i < headStart + 40 && !l.brain().isEnded(); i++) {
                    l.brain().tick();
                }
                check(!l.brain().isEnded() && !l.isRemoved() && l.brain().isEnraged(),
                        "after its head start it comes for them, it does not just go: " + l.brain().describe());
                l.brain().vanish(false);
                h.succeed();
            }));
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "crucifix7", timeoutTicks = 500)
    public void brokenFreeItDropsInSightAndStays(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 24);
            MinecraftServer server = h.getLevel().getServer();
            server.setDifficulty(Difficulty.NORMAL, true);
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(server, p);
            h.runAfterDelay(80, () -> logged(h, () -> {
                FogLurkerEntity l = hunter(h, p, 13.5, 1.5);
                Vec3 from = l.position();
                l.brain().interveneUnderSkyForTests(p, com.foglurker.brain.DivineIntervention.Outcome.ESCAPED);
                // The whole scene with real ticks: lifted, torn free, dropped... and then it is still there.
                h.runAfterDelay(com.foglurker.brain.DivineIntervention.END_AT_FOR_TESTS + 60, () -> logged(h, () -> {
                    check(!l.isRemoved() && !l.brain().isEnded(), "it must still be there after it is dropped: " + l.brain().describe());
                    check(l.brain().isEnraged(), "enraged");
                    double moved = Math.hypot(l.getX() - from.x, l.getZ() - from.z);
                    check(moved < 4, "it came down where it was dropped, in sight, not far away: " + moved + " blocks");
                    check(l.getHealth() >= l.getMaxHealth() - 0.01F, "the fall did not hurt it: " + l.getHealth());
                    // On the ground (enraged, it may be in the middle of a jump at any one tick: up to 2 s to land).
                    waitUntil(h, 40, l::onGround, () -> logged(h, () -> {
                        check(Math.abs(l.getY() - from.y) < 1.5 && l.onGround(), "on the ground: y " + l.getY() + " (from " + from.y + ")");
                        l.brain().vanish(false);
                        LurkerDirector.leaveAlone(p, 0);
                        h.succeed();
                    }));
                }));
            }));
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "recipes", timeoutTicks = 20)
    public void theCrucifixIsCraftedFromIronDownTheMiddleAndCopperAcross(GameTestHelper h) {
        logged(h, () -> {
            var server = h.getLevel().getServer();
            var recipe = server.getRecipeManager().byKey(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("foglurker", "crucifix")).map(r -> (Object) r.value()).orElse(null);
            check(recipe instanceof net.minecraft.world.item.crafting.ShapedRecipe, "a shaped crafting recipe for the crucifix: " + recipe);
            var shaped = (net.minecraft.world.item.crafting.ShapedRecipe) recipe;
            check(shaped.getResultItem(server.registryAccess()).is(com.foglurker.registry.ModItems.CRUCIFIX.get())
                    && shaped.getResultItem(server.registryAccess()).getCount() == 1, "it makes one crucifix");
            check(shaped.getWidth() == 3 && shaped.getHeight() == 3, "a 3x3 grid");
            var in = shaped.getIngredients();
            ItemStack iron = new ItemStack(Items.IRON_INGOT);
            ItemStack copper = new ItemStack(Items.COPPER_INGOT);
            // Iron down the middle, copper across. Row 1: nothing, iron ingot, nothing. Row 2: copper ingot, a copper or iron
            // block, copper ingot. Row 3: nothing, iron ingot, nothing.
            check(in.get(0).isEmpty() && in.get(1).test(iron) && in.get(2).isEmpty(), "row 1: nothing, iron ingot, nothing");
            check(in.get(3).test(copper) && in.get(5).test(copper) && !in.get(3).test(iron), "row 2: copper ingots at the sides");
            check(in.get(4).test(new ItemStack(Items.COPPER_BLOCK)) && in.get(4).test(new ItemStack(Items.IRON_BLOCK))
                    && !in.get(4).test(new ItemStack(Items.GOLD_BLOCK)), "row 2 middle: a copper block or an iron block");
            check(in.get(6).isEmpty() && in.get(7).test(iron) && in.get(8).isEmpty(), "row 3: nothing, iron ingot, nothing");
            h.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "crucifix8", timeoutTicks = 300)
    public void aHitAbsorptionHeartsSoakUpIsNoKillingBlow(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 24);
            MinecraftServer server = h.getLevel().getServer();
            server.setDifficulty(Difficulty.NORMAL, true);
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(server, p);
            h.runAfterDelay(80, () -> logged(h, () -> { // (after the 3 s a new player cannot be hurt)
                FogLurkerEntity l = hunter(h, p, 12.5, 1.5);
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(com.foglurker.registry.ModItems.CRUCIFIX.get()));
                // 6 health and 8 absorption, hit for 10: the golden hearts take 8, they live on 4. No killing blow. (Absorption
                // II, as from a golden apple: since 1.20.2 the hearts are capped by what the effect gives.)
                p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.ABSORPTION, 1200, 1));
                p.setHealth(6F);
                p.setAbsorptionAmount(8F);
                p.invulnerableTime = 0;
                p.hurt(p.damageSources().mobAttack(l), 10F);
                check(!l.brain().inIntervention() && p.getMainHandItem().getCount() == 1,
                        "absorbed: the crucifix is not used (health " + p.getHealth() + ", absorption " + p.getAbsorptionAmount() + ")");
                check(Math.abs(p.getHealth() - 4F) < 0.01F && p.getAbsorptionAmount() < 0.01F, "4 health left: " + p.getHealth());
                // The same hit with only 2 absorption: it would kill, and the crucifix answers (the old one from a church
                // works just the same).
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,
                        new ItemStack(com.foglurker.registry.ModItems.ABANDONED_CRUCIFIX.get()));
                p.setHealth(6F);
                p.setAbsorptionAmount(2F);
                p.invulnerableTime = 0;
                p.hurt(p.damageSources().mobAttack(l), 10F);
                check(l.brain().inIntervention() && p.isAlive() && p.getMainHandItem().isEmpty(), "the killing blow: the crucifix answers");
                l.brain().stepInterventionForTests(400);
                if (!l.brain().isEnded()) {
                    l.brain().vanish(false);
                }
                LurkerDirector.leaveAlone(p, 0);
                h.succeed();
            }));
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "crucifix5", timeoutTicks = 200)
    public void unloadingMidInterventionLeavesNothingAndChangesNoEntityListAtOnce(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 24);
            MinecraftServer server = h.getLevel().getServer();
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(server, p);
            FogLurkerEntity l = hunter(h, p, 6.5, 1.5);
            l.brain().interveneUnderSkyForTests(p, com.foglurker.brain.DivineIntervention.Outcome.BANISHED);
            l.brain().stepInterventionForTests(60);
            int parts = taggedDisplays(h);
            check(parts > 0, "the hands are out");
            // The entity manager calls this while it walks a section's entity list: nothing may be removed now.
            l.brain().onUnloaded();
            check(!l.isRemoved() && taggedDisplays(h) == parts, "nothing removed inside the unload callback");
            h.runAfterDelay(3, () -> logged(h, () -> {
                check(l.isRemoved(), "it is gone on the next server task");
                check(com.foglurker.brain.DivineIntervention.liveParts() == 0 && taggedDisplays(h) == 0,
                        "and no hand or cloud is left behind");
                h.succeed();
            }));
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "crucifix4", timeoutTicks = 300)
    public void survivingTheEnragedChaseEndsItCleanly(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 24);
            MinecraftServer server = h.getLevel().getServer();
            server.setDifficulty(Difficulty.NORMAL, true);
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(server, p);
            h.runAfterDelay(80, () -> logged(h, () -> { // (after the 3 s a new player cannot be hurt)
                FogLurkerEntity l = hunter(h, p, 12.5, 1.5);
                var speed = l.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
                l.brain().breakFreeForTests(p, l.position());
                check(l.brain().isEnraged(), "enraged");
                // The head start: it holds still.
                Vec3 was = l.position();
                l.brain().tick();
                check(l.position().distanceTo(was) < 0.5, "it waits out the head start");
                check(l.getAct() == FogLurkerEntity.ACT_GLARE, "it glares through the head start: act " + l.getAct());
                l.brain().setEnragedAgeForTests(10_000);
                l.brain().tick(); // past the end of the chase: they survived
                check(l.brain().isEnded() && !l.brain().isEnraged() && !l.isEnraged(), "the chase ends");
                check(l.getAct() != FogLurkerEntity.ACT_GLARE, "and the glare with it");
                check(speed.getModifier(com.foglurker.brain.LurkerBrain.ENRAGED_SPEED) == null, "its speed is back to normal");
                check(l.brain().musicForTests() == null, "the music is stopped");
                check(LurkerDirector.leftAloneTicks(p) > 0, "they earned their peace");
                LurkerDirector.leaveAlone(p, 0);
                h.succeed();
            }));
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "structures", timeoutTicks = 200)
    public void churchesAreRegisteredWithTheirLootAndTemplates(GameTestHelper h) {
        logged(h, () -> {
            MinecraftServer server = h.getLevel().getServer();
            var reg = server.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE);
            var sets = server.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE_SET);
            check(sets.get(fid("churches")) != null, "the churches structure set is not registered");
            var crucifix = com.foglurker.registry.ModItems.ABANDONED_CRUCIFIX.get(); // (the churches have the old one)
            for (String n : com.foglurker.world.FogStructures.CHURCHES) {
                check(reg.get(fid(n)) != null, n + " is not registered");
                var template = server.getStructureManager().get(fid(n));
                check(template.isPresent() && template.get().getSize().getX() == 11, n + " template missing");
                var table = server.reloadableRegistries().getLootTable(net.minecraft.resources.ResourceKey.create(
                        net.minecraft.core.registries.Registries.LOOT_TABLE, fid("chests/" + n)));
                check(table != net.minecraft.world.level.storage.loot.LootTable.EMPTY, "loot table chests/" + n + " not found");
                int withCross = 0;
                for (int seed = 0; seed < 400; seed++) {
                    var params = new net.minecraft.world.level.storage.loot.LootParams.Builder(h.getLevel())
                            .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, Vec3.ZERO)
                            .create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.CHEST);
                    int crosses = 0;
                    for (ItemStack st : table.getRandomItems(params, seed)) {
                        if (st.is(crucifix)) {
                            crosses += st.getCount();
                        }
                    }
                    check(crosses <= 1, n + ": never two crucifixes in one chest");
                    withCross += crosses;
                }
                check(withCross > 0 && withCross < 120, n + ": a crucifix in some chests, not most: " + withCross + "/400");
            }
            // The corrupted church's candles are out; the abandoned one's still burn.
            for (String n : com.foglurker.world.FogStructures.CHURCHES) {
                net.minecraft.nbt.CompoundTag tag;
                try (var in = FogLurkerGameTests.class.getResourceAsStream("/data/foglurker/structure/" + n + ".nbt")) {
                    check(in != null, n + ".nbt should be in the mod");
                    tag = net.minecraft.nbt.NbtIo.readCompressed(in, net.minecraft.nbt.NbtAccounter.unlimitedHeap());
                } catch (java.io.IOException e) {
                    throw new IllegalStateException(e);
                }
                boolean lit = false;
                boolean candle = false;
                for (net.minecraft.nbt.Tag t : tag.getList("palette", 10)) {
                    var b = (net.minecraft.nbt.CompoundTag) t;
                    if (b.getString("Name").endsWith("candle")) {
                        candle = true;
                        lit |= b.getCompound("Properties").getString("lit").equals("true");
                    }
                }
                check(candle && lit == n.equals("abandoned_church"), n + ": candles " + (lit ? "lit" : "out"));
            }
        });
        h.succeed();
    }

    // =================================================================== Christmas batch 2: winter omens

    /** Snow layers over the floor of a flattened room (radius r). */
    private static void snowFloor(GameTestHelper h, int r) {
        var c = h.absolutePos(net.minecraft.core.BlockPos.ZERO);
        var snow = net.minecraft.world.level.block.Blocks.SNOW.defaultBlockState();
        for (int x = -r; x <= r; x++) {
            for (int z = -r; z <= r; z++) {
                h.getLevel().setBlock(c.offset(x, 0, z), snow, 2);
            }
        }
    }

    private static double flatDistance(Vec3 a, Vec3 b) {
        return Math.sqrt((a.x - b.x) * (a.x - b.x) + (a.z - b.z) * (a.z - b.z));
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "winter1", timeoutTicks = 200)
    public void churchBellTollsFarAwayForOnePlayerWithItsOwnWait(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 24);
            MinecraftServer server = h.getLevel().getServer();
            ServerPlayer p1 = player(h, 1.5, 1.5);
            ServerPlayer p2 = player(h, 4.5, 1.5);
            kickOtherPlayers(server, p1, p2);
            com.foglurker.brain.WinterOmens.everyoneHasModForTests = true;
            try {
                com.foglurker.brain.WinterOmens.clearWaitForTests(p1);
                com.foglurker.brain.WinterOmens.clearWaitForTests(p2);
                int chunks = h.getLevel().getChunkSource().getLoadedChunksCount();
                RandomSource r = RandomSource.create(7);
                check(com.foglurker.brain.WinterOmens.bell(p1, r), "the bell should toll");
                var b = com.foglurker.brain.WinterOmens.lastBellForTests();
                check(b != null && b.player().equals(p1.getUUID()) && !b.church(), "a bell for p1, from out in the dark");
                double d = flatDistance(b.from(), p1.position());
                check(d >= 69.9 && d <= 100.1, "far off: " + d);
                check(!com.foglurker.brain.WinterOmens.bell(p1, r), "not again within its wait");
                check(com.foglurker.brain.WinterOmens.bell(p2, r)
                        && com.foglurker.brain.WinterOmens.lastBellForTests().player().equals(p2.getUUID()),
                        "another player nearby has their own wait (and their own bell)");
                for (int i = 0; i < 200; i++) { // the range, every time
                    com.foglurker.brain.WinterOmens.clearWaitForTests(p1);
                    check(com.foglurker.brain.WinterOmens.bell(p1, r), "the bell should toll again");
                    double di = flatDistance(com.foglurker.brain.WinterOmens.lastBellForTests().from(), p1.position());
                    check(di >= 69.9 && di <= 100.1, "always far off: " + di);
                }
                check(h.getLevel().getChunkSource().getLoadedChunksCount() == chunks, "no chunk may be loaded to look for a church");
                // Muted: it is the mod's own sound (so scareVolume reaches it) on the ambient slider.
                check(com.foglurker.registry.ModSounds.CHURCH_BELL.get().getLocation().getNamespace().equals(FogLurkerMod.MOD_ID),
                        "the bell must be the mod's own sound");
                com.foglurker.brain.WinterOmens.clearWaitForTests(p1);
                com.foglurker.config.FogLurkerConfig.COMMON.churchBells.set(false);
                check(!com.foglurker.brain.WinterOmens.bell(p1, r), "switched off: no bell");
            } finally {
                com.foglurker.config.FogLurkerConfig.COMMON.churchBells.set(true);
                com.foglurker.brain.WinterOmens.everyoneHasModForTests = false;
            }
            h.succeed();
        });
    }

    private static boolean allWool(GameTestHelper h) {
        for (var d : h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.Display.BlockDisplay.class,
                new net.minecraft.world.phys.AABB(h.absolutePos(net.minecraft.core.BlockPos.ZERO)).inflate(80),
                x -> x.getTags().contains(com.foglurker.brain.DivineIntervention.TAG))) {
            String block = d.saveWithoutId(new net.minecraft.nbt.CompoundTag()).getCompound("block_state").getString("Name");
            if (!block.endsWith("_wool")) {
                return false;
            }
        }
        return true;
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "winter2", timeoutTicks = 200)
    public void falseSalvationOpensForNothingAndNeverTouchesTheCrucifix(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 24);
            MinecraftServer server = h.getLevel().getServer();
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(server, p);
            p.setItemInHand(InteractionHand.MAIN_HAND, crucifix());
            FogLurkerEntity l = hunter(h, p, 9.5, 1.5);
            check(com.foglurker.brain.FalseSalvation.startForTests(p, true), "it should start");
            check(com.foglurker.brain.FalseSalvation.cloudsForTests() == 10 && taggedDisplays(h) == 10,
                    "a ring of ten clouds: " + taggedDisplays(h));
            check(!com.foglurker.brain.FalseSalvation.startForTests(p, true), "one at a time for a player");
            com.foglurker.brain.FalseSalvation.stepForTests(server, 100); // open wide
            check(taggedDisplays(h) == 10 && allWool(h), "only clouds: no hand ever comes");
            check(p.getMainHandItem().getCount() == 1 && p.getMainHandItem().is(com.foglurker.registry.ModItems.CRUCIFIX.get()),
                    "the crucifix is never used by it");
            check(l.brain().canIntervene() && !l.brain().inIntervention(), "and a real intervention is still possible");
            com.foglurker.brain.FalseSalvation.stepForTests(server, 200);
            check(com.foglurker.brain.FalseSalvation.active() == 0 && taggedDisplays(h) == 0
                    && com.foglurker.brain.DivineIntervention.liveParts() == 0, "the sky closes and nothing is left");
            // Under a roof: only the sound; nothing is put in the world.
            check(com.foglurker.brain.FalseSalvation.startForTests(p, false) && com.foglurker.brain.FalseSalvation.active() == 0
                    && taggedDisplays(h) == 0, "enclosed: the choir only");
            l.brain().vanish(false);
            h.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "winter3", timeoutTicks = 200)
    public void falseSalvationGivesWayToTheRealThingAndEndsOnUnloadAndLeaving(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 24);
            MinecraftServer server = h.getLevel().getServer();
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(server, p);
            // A real intervention ends a false one at once.
            check(com.foglurker.brain.FalseSalvation.startForTests(p, true), "it should start");
            FogLurkerEntity l = hunter(h, p, 6.5, 1.5);
            l.brain().interveneUnderSkyForTests(p, com.foglurker.brain.DivineIntervention.Outcome.BANISHED);
            check(com.foglurker.brain.FalseSalvation.active() == 0, "the real one ends the false one");
            check(com.foglurker.brain.DivineIntervention.liveParts() == taggedDisplays(h) && taggedDisplays(h) == 10 + 2 * com.foglurker.brain.DivineHand.BONES.size(),
                    "only the real scene is left: " + taggedDisplays(h));
            // ...and none starts while a real one is on.
            check(!com.foglurker.brain.FalseSalvation.startForTests(p, true), "never over a real one");
            l.brain().vanish(false);
            check(taggedDisplays(h) == 0, "the real scene cleaned up");
            // A cloud unloaded with its chunk: the whole scene ends, nothing left.
            check(com.foglurker.brain.FalseSalvation.startForTests(p, true), "it should start again");
            var one = h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.Display.BlockDisplay.class,
                    new net.minecraft.world.phys.AABB(h.absolutePos(net.minecraft.core.BlockPos.ZERO)).inflate(80),
                    x -> x.getTags().contains(com.foglurker.brain.DivineIntervention.TAG)).get(0);
            one.remove(net.minecraft.world.entity.Entity.RemovalReason.UNLOADED_TO_CHUNK);
            com.foglurker.brain.FalseSalvation.stepForTests(server, 1);
            check(com.foglurker.brain.FalseSalvation.active() == 0 && taggedDisplays(h) == 0
                    && com.foglurker.brain.DivineIntervention.liveParts() == 0, "unloaded: nothing left");
            // They leave: it ends.
            check(com.foglurker.brain.FalseSalvation.startForTests(p, true), "it should start once more");
            server.getPlayerList().remove(p);
            com.foglurker.brain.FalseSalvation.stepForTests(server, 1);
            check(com.foglurker.brain.FalseSalvation.active() == 0 && taggedDisplays(h) == 0, "they left: nothing left");
            h.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "winter4", timeoutTicks = 200)
    public void footprintsLeadUpOnSnowOnlyAndFade(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 36);
            snowFloor(h, 35);
            ServerLevel level = h.getLevel();
            MinecraftServer server = level.getServer();
            ServerPlayer p = player(h, 0.5, 0.5);
            kickOtherPlayers(server, p);
            var c = h.absolutePos(net.minecraft.core.BlockPos.ZERO);
            RandomSource r = RandomSource.create(3);
            for (int i = 0; i < 20; i++) {
                List<com.foglurker.world.FootprintTrails.Print> t = com.foglurker.brain.WinterOmens.footprintTrail(p, null, r);
                check(t.size() >= com.foglurker.world.FootprintTrails.MIN_PRINTS && t.size() <= com.foglurker.world.FootprintTrails.MAX_PRINTS,
                        "a trail of a sensible length: " + t.size());
                for (var pr : t) {
                    check(level.getBlockState(net.minecraft.core.BlockPos.containing(pr.x(), pr.y(), pr.z()))
                            .is(net.minecraft.world.level.block.Blocks.SNOW), "every print lies in snow");
                }
                Vec3 last = new Vec3(t.get(t.size() - 1).x(), 0, t.get(t.size() - 1).z());
                Vec3 first = new Vec3(t.get(0).x(), 0, t.get(0).z());
                check(flatDistance(last, p.position()) < 8.5 && flatDistance(first, p.position()) > flatDistance(last, p.position()),
                        "it leads up to them and stops short");
                // The packet carries it to within a sixteenth of a block.
                var back = com.foglurker.world.FootprintTrails.decode(com.foglurker.world.FootprintTrails.encode(t));
                check(back.size() == t.size(), "decoded size");
                for (int k = 0; k < t.size(); k++) {
                    check(Math.abs(back.get(k).x() - t.get(k).x()) <= 1 / 32.0 + 1e-9 && back.get(k).y() == t.get(k).y()
                            && Math.abs(back.get(k).z() - t.get(k).z()) <= 1 / 32.0 + 1e-9, "decoded print " + k);
                }
            }
            int y = c.getY();
            // Water across the way: the trail stops before it.
            level.setBlock(c.offset(-10, 0, -6), net.minecraft.world.level.block.Blocks.WATER.defaultBlockState(), 2);
            var wet = com.foglurker.world.FootprintTrails.compute(level, Vec3.atBottomCenterOf(c.offset(-20, 0, -6)),
                    Vec3.atBottomCenterOf(c.offset(0, 0, -6)), y);
            check(!wet.isEmpty() && wet.stream().allMatch(pr -> pr.x() < c.getX() - 10), "it stops at the water: " + wet.size());
            // A step of two blocks: it stops there.
            level.setBlock(c.offset(-12, 0, 6), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2);
            level.setBlock(c.offset(-12, 1, 6), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2);
            level.setBlock(c.offset(-12, 2, 6), net.minecraft.world.level.block.Blocks.SNOW.defaultBlockState(), 2);
            var steep = com.foglurker.world.FootprintTrails.compute(level, Vec3.atBottomCenterOf(c.offset(-20, 0, 6)),
                    Vec3.atBottomCenterOf(c.offset(0, 0, 6)), y);
            check(!steep.isEmpty() && steep.stream().allMatch(pr -> pr.x() < c.getX() - 12 && pr.y() == y), "it stops at the step");
            // No snow: no trail.
            for (int x = -22; x <= 2; x++) {
                level.setBlock(c.offset(x, 0, 12), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
            }
            check(com.foglurker.world.FootprintTrails.compute(level, Vec3.atBottomCenterOf(c.offset(-20, 0, 12)),
                    Vec3.atBottomCenterOf(c.offset(0, 0, 12)), y).isEmpty(), "no snow, no prints");
            // A client's trails: bounded, revealed a print at a time, faded and gone after their life.
            var some = com.foglurker.brain.WinterOmens.footprintTrail(p, null, r);
            var store = new com.foglurker.world.FootprintTrails.Store();
            for (int i = 0; i < 6; i++) {
                store.add(new com.foglurker.world.FootprintTrails.Trail(some, 300));
            }
            check(store.trails().size() == com.foglurker.world.FootprintTrails.MAX_TRAILS, "at most a few trails at once");
            var first = store.trails().get(0);
            check(first.shown() == 1, "one print at first");
            for (int i = 0; i < 299; i++) {
                store.tick();
            }
            check(store.trails().size() == 3 && first.shown() == some.size() && first.alpha() < 0.02F, "all shown, faded out");
            store.tick();
            check(store.trails().isEmpty(), "gone after their life");
            check(new com.foglurker.world.FootprintTrails.Trail(some, 5).life == com.foglurker.world.FootprintTrails.MIN_LIFE
                    && new com.foglurker.world.FootprintTrails.Trail(some, 999_999).life == com.foglurker.world.FootprintTrails.MAX_LIFE,
                    "life within its bounds");
            // Its own wait, per player.
            com.foglurker.brain.WinterOmens.everyoneHasModForTests = true;
            try {
                com.foglurker.brain.WinterOmens.clearWaitForTests(p);
                FogLurkerSavedData data = FogLurkerSavedData.get(server);
                check(com.foglurker.brain.WinterOmens.footprints(p, data, r), "a trail for them");
                check(!com.foglurker.brain.WinterOmens.footprints(p, data, r), "not again within its wait");
            } finally {
                com.foglurker.brain.WinterOmens.everyoneHasModForTests = false;
            }
            h.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "winter5", timeoutTicks = 200)
    public void frozenFigureOnlyInSnowfallInPlainSightAndToOneSide(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 36);
            ServerLevel level = h.getLevel();
            MinecraftServer server = level.getServer();
            ServerPlayer p = player(h, 0.5, 0.5);
            kickOtherPlayers(server, p);
            RandomSource r = RandomSource.create(11);
            com.foglurker.brain.WinterOmens.everyoneHasModForTests = true;
            try {
                com.foglurker.brain.WinterOmens.clearWaitForTests(p);
                check(!com.foglurker.brain.WinterOmens.frozen(p, r, false), "never without falling snow");
                Vec3 look = p.getViewVector(1F).multiply(1, 0, 1).normalize();
                for (int i = 0; i < 30; i++) {
                    var spot = com.foglurker.brain.WinterOmens.frozenSpot(p, r);
                    check(spot != null, "a spot in an open field");
                    Vec3 at = Vec3.atBottomCenterOf(spot);
                    double d = flatDistance(at, p.position());
                    check(d >= 21 && d <= 35, "far off: " + d);
                    Vec3 to = new Vec3(at.x - p.getX(), 0, at.z - p.getZ()).normalize();
                    double angle = Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, to.dot(look)))));
                    check(angle >= 12 && angle <= 58, "to one side, never ahead or behind: " + angle);
                    check(level.clip(new net.minecraft.world.level.ClipContext(p.getEyePosition(), at.add(0, 2, 0),
                            net.minecraft.world.level.ClipContext.Block.VISUAL, net.minecraft.world.level.ClipContext.Fluid.NONE, p))
                            .getType() == net.minecraft.world.phys.HitResult.Type.MISS, "in plain sight");
                }
                check(com.foglurker.brain.WinterOmens.frozen(p, r, true), "in falling snow it appears");
                check(!com.foglurker.brain.WinterOmens.frozen(p, r, true), "not again within its wait");
                // Walled in: nowhere it could be seen, so nothing.
                var c = p.blockPosition();
                for (int x = -3; x <= 3; x++) {
                    for (int z = -3; z <= 3; z++) {
                        if (Math.max(Math.abs(x), Math.abs(z)) == 3) {
                            for (int yy = 0; yy < 4; yy++) {
                                level.setBlock(c.offset(x, yy, z), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2);
                            }
                        }
                    }
                }
                check(com.foglurker.brain.WinterOmens.frozenSpot(p, r) == null, "walled in: no place in sight");
                com.foglurker.brain.WinterOmens.clearWaitForTests(p);
                com.foglurker.config.FogLurkerConfig.COMMON.frozenApparitions.set(false);
                check(!com.foglurker.brain.WinterOmens.frozen(p, r, true), "switched off: nothing");
            } finally {
                com.foglurker.config.FogLurkerConfig.COMMON.frozenApparitions.set(true);
                com.foglurker.brain.WinterOmens.everyoneHasModForTests = false;
            }
            h.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "winter6", timeoutTicks = 100)
    public void winterFogComesSlowlyOnlyWhereItIsColdAndKeepsTheView(GameTestHelper h) {
        logged(h, () -> {
            final float max = com.foglurker.util.WinterFog.MAX;
            check(com.foglurker.util.WinterFog.target(false, 1F, 15, 100) == 0F, "warm places: none");
            check(com.foglurker.util.WinterFog.target(true, 0F, 15, 100) == com.foglurker.util.WinterFog.COLD, "cold, clear");
            check(Math.abs(com.foglurker.util.WinterFog.target(true, 1F, 15, 100) - max) < 1e-6, "cold and snowing: the most");
            check(com.foglurker.util.WinterFog.target(true, 1F, 0, 100) == 0F, "under a roof or in a cave: none");
            check(com.foglurker.util.WinterFog.target(true, 1F, 15, 0) == 0F, "strength 0: none");
            check(Math.abs(com.foglurker.util.WinterFog.target(true, 1F, 15, 50) - max / 2) < 1e-6, "half strength: half");
            float w = 0F;
            int ticks = 0;
            while (w < max * 0.9F && ticks < 10_000) {
                float next = com.foglurker.util.WinterFog.step(w, max);
                check(next >= w && next <= max, "never jumps past its target");
                w = next;
                ticks++;
            }
            check(ticks > 100 && ticks < 400, "it comes in over seconds, not at once: " + ticks + " ticks");
            for (int i = 0; i < 2000; i++) {
                w = com.foglurker.util.WinterFog.step(w, 0F);
            }
            check(w == 0F, "and lifts completely");
            // Through the same fog curve as the creature's: you always still see a good way.
            check(com.foglurker.util.FogCurve.far(max, 512F) >= 50F, "long render distance: " + com.foglurker.util.FogCurve.far(max, 512F));
            check(com.foglurker.util.FogCurve.far(max, 64F) >= 30F, "short render distance: " + com.foglurker.util.FogCurve.far(max, 64F));
        });
        h.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "winter7", timeoutTicks = 300)
    public void winterOmensRespectTheirSwitchesAndStayCheap(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 36);
            ServerLevel level = h.getLevel();
            MinecraftServer server = level.getServer();
            ServerPlayer p = player(h, 0.5, 0.5);
            kickOtherPlayers(server, p);
            FogLurkerSavedData data = FogLurkerSavedData.get(server);
            RandomSource r = RandomSource.create(5);
            var c = com.foglurker.config.FogLurkerConfig.COMMON;
            com.foglurker.brain.WinterOmens.everyoneHasModForTests = true;
            try {
                // A world without snow: no prints, no figure; a bell still can toll.
                com.foglurker.brain.WinterOmens.clearWaitForTests(p);
                check(!com.foglurker.brain.WinterOmens.footprints(p, data, r), "no snow: no footprints");
                check(!com.foglurker.brain.WinterOmens.frozen(p, r), "no snowfall here: no figure");
                // Every one switched off: none of them runs as a haunting (the others are picked instead).
                c.churchBells.set(false);
                c.falseSalvation.set(false);
                c.footprints.set(false);
                c.frozenApparitions.set(false);
                snowFloor(h, 35);
                com.foglurker.brain.WinterOmens.clearWaitForTests(p);
                for (var k : List.of(com.foglurker.brain.Hauntings.Kind.BELL, com.foglurker.brain.Hauntings.Kind.FALSE_SALVATION,
                        com.foglurker.brain.Hauntings.Kind.FOOTPRINTS, com.foglurker.brain.Hauntings.Kind.FROZEN)) {
                    check(!com.foglurker.brain.Hauntings.run(k, p, data, r), k + " ran while switched off");
                }
                check(taggedDisplays(h) == 0 && com.foglurker.brain.FalseSalvation.active() == 0, "nothing left in the world");
                c.churchBells.set(true);
                c.falseSalvation.set(true);
                c.footprints.set(true);
                c.frozenApparitions.set(true);
                // Repeated encounters: what each one costs on the server, measured.
                long t0 = System.nanoTime();
                for (int i = 0; i < 500; i++) {
                    com.foglurker.brain.WinterOmens.clearWaitForTests(p);
                    check(com.foglurker.brain.WinterOmens.bell(p, r), "bell " + i);
                }
                long bell = System.nanoTime() - t0;
                t0 = System.nanoTime();
                for (int i = 0; i < 500; i++) {
                    com.foglurker.brain.WinterOmens.clearWaitForTests(p);
                    check(com.foglurker.brain.WinterOmens.footprints(p, data, r), "footprints " + i);
                }
                long prints = System.nanoTime() - t0;
                t0 = System.nanoTime();
                for (int i = 0; i < 500; i++) {
                    com.foglurker.brain.WinterOmens.clearWaitForTests(p);
                    check(com.foglurker.brain.WinterOmens.frozen(p, r, true), "frozen " + i);
                }
                long frozen = System.nanoTime() - t0;
                t0 = System.nanoTime();
                for (int i = 0; i < 50; i++) {
                    com.foglurker.brain.WinterOmens.clearWaitForTests(p);
                    check(com.foglurker.brain.FalseSalvation.startForTests(p, true), "false salvation " + i);
                    com.foglurker.brain.FalseSalvation.stepForTests(server, 200);
                }
                long sky = System.nanoTime() - t0;
                check(taggedDisplays(h) == 0 && com.foglurker.brain.FalseSalvation.active() == 0, "after 50 skies nothing is left");
                FogLurkerMod.LOGGER.info("Winter omens measured: bell {} us, footprints {} us, frozen figure {} us each (500 runs); "
                                + "false salvation {} us for a whole 190-tick scene (50 runs)",
                        bell / 500 / 1000, prints / 500 / 1000, frozen / 500 / 1000, sky / 50 / 1000);
                check(bell / 500 < 2_000_000 && prints / 500 < 5_000_000 && frozen / 500 < 5_000_000, "each well under a tick's budget");
            } finally {
                c.churchBells.set(true);
                c.falseSalvation.set(true);
                c.footprints.set(true);
                c.frozenApparitions.set(true);
                com.foglurker.brain.WinterOmens.everyoneHasModForTests = false;
            }
            h.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "features", timeoutTicks = 100)
    public void accessibilityVolumeOnlyTouchesItsOwnSounds(GameTestHelper h) {
        logged(h, () -> {
            check(com.foglurker.client.Accessibility.volumeFor(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("minecraft", "entity.zombie.ambient")) == 1F,
                    "other sounds are never changed");
            check(com.foglurker.client.Accessibility.volume(100) == 1F && com.foglurker.client.Accessibility.volume(0) == 0F
                    && com.foglurker.client.Accessibility.volume(50) == 0.5F && com.foglurker.client.Accessibility.volume(250) == 1F,
                    "the volume cap is a percentage that can only make it quieter");
        });
        h.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "features", timeoutTicks = 100)
    public void diagnosticsHoldNothingPersonal(GameTestHelper h) {
        logged(h, () -> {
            MinecraftServer server = h.getLevel().getServer();
            ServerPlayer p = player(h, 1.5, 1.5);
            String all = String.join("\n", com.foglurker.world.Diagnostics.report(server));
            check(all.contains("fog_lurker=") && all.contains("[settings]") && all.contains("learnChat="), "the report has versions and settings");
            check(!all.contains(p.getGameProfile().getName()) && !all.contains(p.getUUID().toString()), "no player name or UUID");
            check(!java.util.regex.Pattern.compile("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}").matcher(all).find(),
                    "no UUID of any kind");
            String key = com.foglurker.security.ApiKeyStore.get();
            check(key == null || !all.contains(key), "never the Gemini key");
            check(all.contains("gemini_key_set="), "only whether a key is set");
        });
        h.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "features", timeoutTicks = 100)
    public void scareHistoryIsBoundedAndVariesThePicks(GameTestHelper h) {
        logged(h, () -> {
            ServerPlayer p = player(h, 1.5, 1.5);
            var prof = new com.foglurker.learning.PlayerBehaviorProfile();
            for (int i = 0; i < 20; i++) {
                prof.noteScare(com.foglurker.brain.Hauntings.Kind.values()[i % 5].name());
            }
            check(prof.recentScares.size() == com.foglurker.learning.PlayerBehaviorProfile.SCARE_HISTORY, "the history is bounded");
            var back = com.foglurker.learning.PlayerBehaviorProfile.load(prof.save());
            check(back.recentScares.equals(prof.recentScares) || java.util.List.copyOf(back.recentScares).equals(java.util.List.copyOf(prof.recentScares)),
                    "the history survives a save and load");
            check(com.foglurker.learning.PlayerBehaviorProfile.load(new net.minecraft.nbt.CompoundTag()).recentScares.isEmpty(),
                    "older saves load with no history");
            var fresh = new com.foglurker.learning.PlayerBehaviorProfile();
            var k = com.foglurker.brain.Hauntings.Kind.SOUND;
            int before = com.foglurker.brain.Hauntings.varied(k, p, fresh);
            fresh.noteScare(k.name());
            int justNow = com.foglurker.brain.Hauntings.varied(k, p, fresh);
            for (int i = 0; i < 3; i++) {
                fresh.noteScare(com.foglurker.brain.Hauntings.Kind.KNOCK.name());
            }
            int earlier = com.foglurker.brain.Hauntings.varied(k, p, fresh);
            check(justNow < earlier && earlier < before && justNow >= 1,
                    "a kind used lately comes less often but is never ruled out: " + before + " " + earlier + " " + justNow);
        });
        h.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "chatmemory", timeoutTicks = 100)
    public void itLearnsHowTheyGreetAndAnswer(GameTestHelper h) {
        logged(h, () -> {
            MinecraftServer server = h.getLevel().getServer();
            ServerPlayer asker = player(h, 1.5, 1.5);
            ServerPlayer friend = player(h, 3.5, 1.5);
            var data = com.foglurker.world.FogLurkerSavedData.get(server);
            var prof = data.profile(friend.getUUID());
            prof.forgetChat();
            prof.chatLearningOff = false;
            com.foglurker.learning.ChatMemory.reset();
            // The friend greets their way, and answers a question within a few seconds.
            com.foglurker.learning.ChatMemory.onChat(server, friend, "yooo", true, prof);
            com.foglurker.learning.ChatMemory.onChat(server, asker, "where are you at", true, data.profile(asker.getUUID()));
            com.foglurker.learning.ChatMemory.onChat(server, friend, "by the big oak lol", true, prof);
            check(prof.greetings.contains("yooo"), "their greeting was not learned: " + prof.greetings);
            check(com.foglurker.learning.ChatMemory.answer(prof, "where r u at?") != null
                    && com.foglurker.learning.ChatMemory.answer(prof, "where r u at?").equals("by the big oak lol"),
                    "the same question (in shorthand) should get their answer");
            check(com.foglurker.learning.ChatMemory.answer(prof, "do you have iron") == null, "an unrelated question has no learned answer");
            // A copy of the friend answers the way they did (most of the time: 9 in 10).
            var ctx = new MimicChat.Context(friend.getGameProfile().getName(), asker.getGameProfile().getName(), prof, "east",
                    true, false, List.of());
            int theirs = 0;
            for (int i = 0; i < 40; i++) {
                String said = MimicChat.compose(ctx, MimicChat.Intent.REPLY, "where are u at", RandomSource.create(i)).get(5, TimeUnit.SECONDS);
                if (said.equals("by the big oak lol")) {
                    theirs++;
                }
            }
            check(com.foglurker.chat.GeminiClient.available() || theirs >= 25, "a copy should answer in their own words, did " + theirs + "/40");
            // The asker opting out takes their words out of the friend's learned answers too.
            com.foglurker.learning.ChatMemory.forget(data.profiles().values(), asker.getUUID());
            check(prof.replyPairs.stream().noneMatch(pr -> pr[2].equals(asker.getUUID().toString())),
                    "an opt-out must take their words out of other players' answers");
            // Opting out forgets it all.
            prof.forgetChat();
            check(prof.greetings.isEmpty() && prof.replyPairs.isEmpty() && prof.chatSamples.isEmpty(), "opting out must forget it all");
            // Their shorthand and laugh.
            var style = com.foglurker.chat.ChatStyle.analyze(List.of("idk man lmao", "idk where", "lmao no", "ok", "brb"));
            String typed = style.apply("I don't know where it is lol", RandomSource.create(1));
            check(typed.contains("idk") && typed.contains("lmao"), "their shorthand and laugh should be used: " + typed);
            h.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "patrol", timeoutTicks = 200)
    public void aPatrolOfPuppets(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 44); // (a patrol starts 26 to 40 blocks away)
            ServerLevel level = h.getLevel();
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(level.getServer(), p);
            h.runAfterDelay(20, () -> logged(h, () -> {
                FogLurkerEntity l = LurkerDirector.spawnPatrol(p);
                check(l != null, "no patrol");
                check(l.getDisguise() == Disguise.PILLAGER && l.brain().encounter().mode() == LurkerBrain.Mode.PATROL, "the creature should be one of the pillagers");
                var puppets = com.foglurker.brain.Puppets.of(level, l);
                check(puppets.size() >= 2 && puppets.size() <= 4, "2 to 4 puppets, got " + puppets.size());
                // One killed: it comes apart, nothing dropped.
                var first = (net.minecraft.world.entity.monster.Pillager) level.getEntity(puppets.get(0));
                first.hurt(level.damageSources().playerAttack(p), 1000F);
                check(first.isRemoved(), "a killed puppet should come apart");
                check(level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, first.getBoundingBox().inflate(4)).isEmpty()
                        && level.getEntitiesOfClass(net.minecraft.world.entity.ExperienceOrb.class, first.getBoundingBox().inflate(4)).isEmpty(),
                        "a puppet must drop nothing");
                // It leaves (or sheds its skin): the rest fall apart too.
                l.brain().vanish(false);
                check(com.foglurker.brain.Puppets.of(level, l).isEmpty(), "the puppets should fall apart when it goes");
                h.succeed();
            }));
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "babyvillager", timeoutTicks = 100)
    public void babyVillagersToo(GameTestHelper h) {
        logged(h, () -> {
            ServerLevel level = h.getLevel();
            var child = net.minecraft.world.entity.EntityType.VILLAGER.create(level);
            child.setBaby(true);
            check(Disguise.of(child) == Disguise.BABY_VILLAGER, "a real baby villager should count as one");
            var grown = net.minecraft.world.entity.EntityType.VILLAGER.create(level);
            check(Disguise.of(grown) == Disguise.VILLAGER, "a grown villager is a villager");
            check(Disguise.byName("baby_villager") == Disguise.BABY_VILLAGER, "/foglurker spawn baby_villager should work");
            FogLurkerEntity l = com.foglurker.registry.ModEntities.FOG_LURKER.get().create(level);
            l.setDisguise(Disguise.BABY_VILLAGER);
            check(l.getBbHeight() < 1.2F, "a baby villager copy should be child-sized, is " + l.getBbHeight());
            h.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "digaway", timeoutTicks = 200)
    public void itDigsAwayWithoutBreakingAnything(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 24);
            ServerLevel level = h.getLevel();
            FogLurkerEntity l = com.foglurker.registry.ModEntities.FOG_LURKER.get().create(level);
            Vec3 at = h.absoluteVec(new Vec3(4.5, 0, 4.5));
            l.moveTo(at.x, at.y, at.z, 0F, 0F);
            l.setNoAi(true);
            level.addFreshEntity(l);
            net.minecraft.core.BlockPos ground = net.minecraft.core.BlockPos.containing(at).below();
            var before = level.getBlockState(ground);
            l.beginFlop();
            h.runAfterDelay(FogLurkerEntity.FLOP_TICKS + 5, () -> logged(h, () -> {
                check(l.isRemoved(), "it should have dug itself away");
                check(level.getBlockState(ground) == before, "digging away must not touch the ground block");
                h.succeed();
            }));
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "chat", timeoutTicks = 100)
    public void noWoodsTalkWithoutTrees(GameTestHelper h) {
        logged(h, () -> {
            if (com.foglurker.chat.GeminiClient.available()) {
                h.succeed(); // the written lines come from Gemini then; this checks the built-in ones
                return;
            }
            MimicChat.Context ctx = new MimicChat.Context("Alex", "Steve", null, "east", false, false, List.of());
            for (int i = 0; i < 200; i++) {
                for (MimicChat.Intent intent : MimicChat.Intent.values()) {
                    String said = MimicChat.compose(ctx, intent, intent == MimicChat.Intent.REPLY ? "where are you" : null,
                            RandomSource.create(i * 31L + intent.ordinal())).get(5, TimeUnit.SECONDS);
                    check(!said.contains("wood") && !said.contains("forest") && !said.contains("tree"),
                            "with no trees around it must not talk about woods: " + said);
                }
            }
            h.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "damagedsave", timeoutTicks = 100)
    public void damagedSaveKeepsTheRest(GameTestHelper h) {
        logged(h, () -> {
            UUID good = UUID.randomUUID();
            net.minecraft.nbt.CompoundTag prof = new net.minecraft.nbt.CompoundTag();
            prof.putString("name", "Alex");
            prof.putFloat("sprint", Float.NaN);
            net.minecraft.nbt.ListTag chat = new net.minecraft.nbt.ListTag();
            for (int i = 0; i < 500; i++) {
                chat.add(net.minecraft.nbt.StringTag.valueOf("line " + i));
            }
            chat.add(net.minecraft.nbt.StringTag.valueOf("x".repeat(500)));
            prof.put("chat", chat);
            net.minecraft.nbt.CompoundTag profiles = new net.minecraft.nbt.CompoundTag();
            profiles.put(good.toString(), prof);
            profiles.put("not-a-uuid", new net.minecraft.nbt.CompoundTag());
            net.minecraft.nbt.CompoundTag root = new net.minecraft.nbt.CompoundTag();
            root.put("profiles", profiles);
            root.putLong("restUntil", 1234L);
            net.minecraft.nbt.ListTag notice = new net.minecraft.nbt.ListTag();
            notice.add(new net.minecraft.nbt.IntArrayTag(new int[]{1, 2})); // a damaged entry
            notice.add(new net.minecraft.nbt.IntArrayTag(net.minecraft.core.UUIDUtil.uuidToIntArray(good)));
            root.put("voiceNotice", notice);
            FogLurkerSavedData d = FogLurkerSavedData.load(root);
            check(d.restUntil() == 1234L, "the rest of the file must survive one damaged entry");
            var p = d.profileOrNull(good);
            check(p != null && "Alex".equals(p.lastKnownName), "the good profile must survive");
            check(Float.isFinite(p.sprintRatio), "a NaN must be replaced by the default");
            check(p.chatSamples.size() == 40 && p.chatSamples.peekLast().equals("line 499"),
                    "chat must be capped to the newest 40 valid lines, got " + p.chatSamples.size());
            h.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "sleepparalysis", timeoutTicks = 200)
    public void sleepParalysisRareAndForced(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 24);
            MinecraftServer server = h.getLevel().getServer();
            server.setDifficulty(Difficulty.NORMAL, true);
            ServerPlayer p = player(h, 1.5, 1.5);
            ServerPlayer q = player(h, 4.5, 1.5);
            kickOtherPlayers(server, p, q);
            h.runAfterDelay(80, () -> logged(h, () -> { // (after the 3 seconds a player who just joined cannot be hurt)
                // 5% in every mode: a roll under 0.05 is sleep paralysis, anything else a normal sleep.
                check(com.foglurker.world.SleepParalysis.lieDown(p, 0.049), "a roll under 5% should be sleep paralysis");
                check(!com.foglurker.world.SleepParalysis.lieDown(q, 0.051), "a roll over 5% should be a normal sleep");
                // Forced: the next sleep is a sure one, whatever the roll.
                var ops = server.createCommandSourceStack().withPermission(2);
                server.getCommands().performPrefixedCommand(ops, "foglurker force sleep-paralysis " + q.getGameProfile().getName());
                var qProf = FogLurkerSavedData.get(server).profile(q.getUUID());
                check(qProf.sleepParalysisForced, "force sleep-paralysis should mark their next sleep");
                check(com.foglurker.world.SleepParalysis.lieDown(q, 0.99), "a forced one happens whatever the roll");
                // It strikes: out of bed, half a heart, and no creature afterwards.
                q.setHealth(20F);
                int before = LurkerDirector.active().size();
                com.foglurker.world.SleepParalysis.strike(q);
                check(Math.abs(q.getHealth() - 19F) < 0.01F, "sleep paralysis should cost exactly half a heart, health is " + q.getHealth());
                check(!q.isSleeping(), "it should throw them out of bed");
                check(LurkerDirector.active().size() == before, "the creature must not appear after it");
                check(LurkerDirector.leftAloneTicks(q) > 0, "nothing should come for them right after it");
                check(qProf.sleepParalysisSeen && !qProf.sleepParalysisForced, "it should be remembered, and the force used up");
                // Back to bed: a normal sleep, even with the unluckiest roll.
                check(!com.foglurker.world.SleepParalysis.lieDown(q, 0.0), "going back to bed right after must be a normal sleep");
                h.succeed();
            }));
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "alwaysfog", timeoutTicks = 100)
    public void fogCommandSetsTheWorldsFog(GameTestHelper h) {
        logged(h, () -> {
            MinecraftServer server = h.getLevel().getServer();
            FogLurkerSavedData data = FogLurkerSavedData.get(server);
            LurkerDifficulty mode = data.difficulty();
            var ops = server.createCommandSourceStack().withPermission(2);
            // Each mode has its own: 15, 25, 45, 55, 60.
            int[] expected = {15, 25, 45, 55, 60};
            for (LurkerDifficulty d : LurkerDifficulty.values()) {
                data.setDifficulty(d);
                data.useModeFog();
                check(data.alwaysFog() == expected[d.ordinal()], d + " should have fog " + expected[d.ordinal()] + ", has " + data.alwaysFog());
            }
            data.setDifficulty(LurkerDifficulty.HARD);
            server.getCommands().performPrefixedCommand(ops, "foglurker fog 70");
            check(data.alwaysFog() == 70 && !data.alwaysFogFollowsMode(), "/foglurker fog 70 should set it to 70, it is " + data.alwaysFog());
            server.getCommands().performPrefixedCommand(ops, "foglurker fog 250");
            check(data.alwaysFog() == 70, "out-of-range numbers are refused");
            data.setDifficulty(LurkerDifficulty.EASY);
            check(data.alwaysFog() == 70, "a fog someone set stays when the mode changes");
            var saved = data.save(new net.minecraft.nbt.CompoundTag());
            check(FogLurkerSavedData.load(saved).alwaysFog() == 70, "it should be saved with the world");
            server.getCommands().performPrefixedCommand(ops, "foglurker fog default");
            check(data.alwaysFogFollowsMode() && data.alwaysFog() == 25, "default goes back to the mode's own (Easy 25), it is " + data.alwaysFog());
            // A 1.4.0 world saved 45 when nobody had set it: that means "the mode's own".
            var old = new net.minecraft.nbt.CompoundTag();
            old.putString("difficulty", "hard");
            old.putInt("alwaysFog", 45);
            check(FogLurkerSavedData.load(old).alwaysFog() == 55, "an old world's 45 follows the mode (Hard 55)");
            old.putInt("alwaysFog", 30);
            check(FogLurkerSavedData.load(old).alwaysFog() == 30, "an old world's chosen number is kept");
            data.setDifficulty(mode);
            data.useModeFog();
            h.succeed();
        });
    }
    /** The destroyed tower's chest: always the spyglass, the note signed UNKNOWN and the Ascension template, nothing else. */
    private static void checkDestroyedTowerChest(java.util.List<ItemStack> items) {
        java.util.List<String> got = items.stream().map(s -> s.getItem().toString()).sorted().toList();
        check(items.size() == 3 && items.stream().anyMatch(s -> s.is(net.minecraft.world.item.Items.SPYGLASS))
                && items.stream().anyMatch(s -> s.is(com.foglurker.registry.ModItems.ASCENSION_FROM_THE_FOG_SMITHING_TEMPLATE.get())),
                "the destroyed tower's chest should hold the spyglass, the note and the Ascension template, got " + got);
        ItemStack book = items.stream().filter(s -> s.is(net.minecraft.world.item.Items.WRITTEN_BOOK)).findFirst().orElse(ItemStack.EMPTY);
        var content = book.get(net.minecraft.core.component.DataComponents.WRITTEN_BOOK_CONTENT);
        String author = content == null ? "" : content.author();
        String title = content == null ? "" : content.title().raw();
        check(author.equals("UNKNOWN") && title.equals("Its weakness..."),
                "the destroyed tower's note should be \"Its weakness...\" by UNKNOWN, got \"" + title + "\" by \"" + author + "\"");
    }

    /** Each structure's ground (first air above it), in blocks above the bottom of its first piece (as in gen.py). */
    private static final java.util.Map<String, Integer> GROUND_DEPTH = java.util.Map.of("lookout_tower", 0,
            "abandoned_campfire", 1, "abandoned_castle", 5, "fortified_castle", 5, "fog_well", 13, "tower_destroyed", 1);

    /**
     * The ground here was cut away after the terrain was made (a cave or ravine opening up next to the structure):
     * the terrain the structure was placed by stands at its ground, the real ground well below it. The structure
     * was placed right; the carvers that run afterwards know nothing of structures (vanilla ones get the same).
     */
    private static boolean carvedAway(ServerLevel level, net.minecraft.world.level.chunk.ChunkGenerator gen, int x, int z, int top, int ground) {
        int terrain = gen.getFirstFreeHeight(x, z, net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG,
                level, level.getChunkSource().randomState());
        return Math.abs(terrain - ground) <= MAX_GROUND_STEP + 1 && top < terrain - MAX_GROUND_STEP;
    }

    /** The top of the natural ground here (first air above it), skipping trees, plants and snow layers. */
    private static int naturalSurface(ServerLevel level, int x, int z, int fromY) {
        var pos = new net.minecraft.core.BlockPos.MutableBlockPos(x, fromY, z);
        for (int y = fromY; y > level.getMinBuildHeight(); y--) {
            pos.setY(y);
            var st = level.getBlockState(pos);
            if (st.is(net.minecraft.tags.BlockTags.DIRT) || st.is(net.minecraft.tags.BlockTags.BASE_STONE_OVERWORLD)
                    || st.is(net.minecraft.tags.BlockTags.SAND) || st.is(net.minecraft.world.level.block.Blocks.GRAVEL)
                    || st.is(net.minecraft.world.level.block.Blocks.SNOW_BLOCK) || st.is(net.minecraft.tags.BlockTags.TERRACOTTA)
                    || st.is(net.minecraft.world.level.block.Blocks.GRASS_BLOCK) || st.is(net.minecraft.world.level.block.Blocks.MUD)) {
                return y + 1;
            }
        }
        return Integer.MIN_VALUE;
    }

    /**
     * Real, naturally generated copies of each structure in the test world: the ground just outside every piece
     * must meet the structure's own ground (it must not stand on stilts over a slope, or sink into one).
     */
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "structureheights", timeoutTicks = 40000)
    public static void structuresSitOnTheGround(GameTestHelper h) {
        logged(h, () -> {
            ServerLevel level = h.getLevel();
            MinecraftServer server = level.getServer();
            var reg = server.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE);
            var gen = level.getChunkSource().getGenerator();
            StringBuilder bad = new StringBuilder();
            for (var e : GROUND_DEPTH.entrySet()) {
                String n = e.getKey();
                var key = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.STRUCTURE, fid(n));
                var holder = reg.getHolderOrThrow(key);
                var structure = holder.value();
                java.util.Set<Long> seen = new java.util.HashSet<>();
                int copies = 0;
                int worst = 0;
                int carved = 0;
                java.util.List<Integer> all = new java.util.ArrayList<>();
                for (int o = 0; o < 6; o++) {
                    var origin = new net.minecraft.core.BlockPos(6000 + o * 2600, 64, -4000 + o * 1700);
                    var found = gen.findNearestMapStructure(level, net.minecraft.core.HolderSet.direct(holder), origin, 60, false);
                    if (found == null || !seen.add(net.minecraft.world.level.ChunkPos.asLong(found.getFirst().getX() >> 4, found.getFirst().getZ() >> 4))) {
                        continue;
                    }
                    var start = level.getChunk(found.getFirst().getX() >> 4, found.getFirst().getZ() >> 4).getStartForStructure(structure);
                    if (start == null || !start.isValid()) {
                        continue;
                    }
                    var box = start.getBoundingBox();
                    for (int cx = (box.minX() - 3) >> 4; cx <= (box.maxX() + 3) >> 4; cx++) {
                        for (int cz = (box.minZ() - 3) >> 4; cz <= (box.maxZ() + 3) >> 4; cz++) {
                            level.getChunk(cx, cz); // generated in full: terrain shaped round it, the pieces placed
                        }
                    }
                    copies++;
                    int lo = Integer.MAX_VALUE;
                    int hi = Integer.MIN_VALUE;
                    int ground = start.getPieces().get(0).getBoundingBox().minY() + e.getValue();
                    for (var piece : start.getPieces()) {
                        var b = piece.getBoundingBox();
                        for (int x = b.minX() - 1; x <= b.maxX() + 1; x++) {
                            for (int z = b.minZ() - 1; z <= b.maxZ() + 1; z++) {
                                boolean ring = x == b.minX() - 1 || x == b.maxX() + 1 || z == b.minZ() - 1 || z == b.maxZ() + 1;
                                var at = new net.minecraft.core.BlockPos(x, ground, z);
                                if (!ring || start.getPieces().stream().anyMatch(q -> q != piece && q.getBoundingBox().inflatedBy(1).isInside(at))) {
                                    continue;
                                }
                                int top = naturalSurface(level, x, z, b.maxY() + 12);
                                if (top != Integer.MIN_VALUE) {
                                    int d = top - ground;
                                    if (d < -MAX_GROUND_STEP && carvedAway(level, gen, x, z, top, ground)) {
                                        carved++;
                                        continue;
                                    }
                                    lo = Math.min(lo, d);
                                    hi = Math.max(hi, d);
                                    all.add(d);
                                }
                            }
                        }
                    }
                    com.foglurker.FogLurkerMod.LOGGER.info("Structure height {} at {}: ground outside it {}..{} blocks from its own",
                            n, box.getCenter().toShortString(), lo, hi);
                    worst = Math.max(worst, Math.max(Math.abs(lo), Math.abs(hi)));
                }
                java.util.Collections.sort(all);
                int p90 = all.isEmpty() ? 0 : Math.max(Math.abs(all.get(all.size() / 20)), Math.abs(all.get(all.size() - 1 - all.size() / 20)));
                com.foglurker.FogLurkerMod.LOGGER.info("Structure heights {}: {} copies, worst {}, 90% within {} ({} spots carved away by caves)",
                        n, copies, worst, p90, carved);
                if (p90 > MAX_GROUND_STEP) {
                    bad.append(n).append(" (90% within ").append(p90).append(", worst ").append(worst).append(") ");
                }
            }
            check(bad.length() == 0, "structures off the ground: " + bad);
            h.succeed();
        });
    }

    /** How far the ground round a structure may be from its own ground (a step you can walk up). */
    private static final int MAX_GROUND_STEP = 1;

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "sounds", timeoutTicks = 20)
    public void everyScareHasItsOwnSoundEventThatDefaultsToTheOldSound(GameTestHelper h) {
        logged(h, () -> {
            // Each sudden sound of the hauntings is its own event, so a recording can be dropped in for it. Each plays a
            // sound of the mod's own (or a vanilla sound); a player without the mod hears the vanilla sound instead.
            com.google.gson.JsonObject sounds;
            try (var in = FogLurkerGameTests.class.getResourceAsStream("/assets/foglurker/sounds.json")) {
                check(in != null, "sounds.json should be in the mod");
                sounds = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
            } catch (java.io.IOException e) {
                throw new IllegalStateException(e);
            }
            com.google.gson.JsonObject lang;
            try (var in = FogLurkerGameTests.class.getResourceAsStream("/assets/foglurker/lang/en_us.json")) {
                lang = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
            } catch (java.io.IOException e) {
                throw new IllegalStateException(e);
            }
            for (String event : sounds.keySet()) {
                var e = sounds.getAsJsonObject(event);
                check(e.has("subtitle") && lang.has(e.get("subtitle").getAsString()),
                        event + " needs a subtitle in the language file (players who rely on subtitles miss it otherwise)");
                check(net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.containsKey(com.foglurker.FogLurkerMod.id(event)),
                        event + " is in sounds.json but is not registered");
                for (var sound : e.getAsJsonArray("sounds")) {
                    // Every file a sound plays must be in the mod (a missing one is silent, with a warning in the log).
                    var o = sound.isJsonObject() ? sound.getAsJsonObject() : null;
                    if (o != null && o.has("type") && "event".equals(o.get("type").getAsString())) {
                        continue;
                    }
                    String name = o != null ? o.get("name").getAsString() : sound.getAsString();
                    if (name.startsWith("foglurker:")) {
                        check(FogLurkerGameTests.class.getResource("/assets/foglurker/sounds/"
                                + name.substring("foglurker:".length()) + ".ogg") != null, event + " plays " + name + ", which is not in the mod");
                    }
                }
            }
            for (String body : java.util.List.of("step", "step_sprint", "tail_drag", "breathe", "jaw_clack", "bone_crack", "alert",
                    "stand_creak", "death_fall", "hang_creak")) {
                // The sounds of its body (played on each player's game with its animations) have sounds of their own.
                check(sounds.has("lurker." + body), "sounds.json should have lurker." + body);
            }
            for (String event : java.util.List.of("lurker.scream", "lurker.reveal", "lurker.whisper", "scare.face_shriek",
                    "scare.distant_scream")) {
                // These five play one take each: the owner's sounds (tools/sfx). (The face shriek and the distant scream
                // keep their pitch: it undoes the low pitch they are played at for the vanilla sound a player without the mod hears.)
                var only = sounds.getAsJsonObject(event).getAsJsonArray("sounds");
                check(only.size() == 1, event + " should play its one recording, has " + only);
                var o = only.get(0).isJsonObject() ? only.get(0).getAsJsonObject() : null;
                String name = o != null ? o.get("name").getAsString() : only.get(0).getAsString();
                check(!name.contains("elevenlabs"), event + " should play its new take, plays " + only);
            }
            java.util.Set<String> seen = new java.util.HashSet<>();
            java.util.Set<String> defaults = new java.util.HashSet<>();
            int ownSounds = 0;
            for (com.foglurker.registry.ModSounds.Scare scare : com.foglurker.registry.ModSounds.Scare.values()) {
                var own = scare.own().getLocation();
                check(own.getNamespace().equals("foglurker") && own.getPath().startsWith("scare."), scare + " should have a foglurker:scare.* event, has " + own);
                check(seen.add(own.getPath()), scare + " shares its event with another scare");
                check(net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.containsKey(own), own + " should be registered");
                check(sounds.has(own.getPath()), "sounds.json should have " + own.getPath());
                var entry = sounds.getAsJsonObject(own.getPath());
                check(entry.has("subtitle"), own.getPath() + " should have a subtitle");
                var firstSound = entry.getAsJsonArray("sounds").get(0);
                var first = firstSound.isJsonObject() ? firstSound.getAsJsonObject() : new com.google.gson.JsonObject();
                String name = firstSound.isJsonObject() ? first.get("name").getAsString() : firstSound.getAsString();
                if (first.has("type") && "event".equals(first.get("type").getAsString())) {
                    // Played as a vanilla sound: the same one a player without the mod hears.
                    check(scare.vanilla().getLocation().toString().equals(name),
                            own.getPath() + " should play " + scare.vanilla().getLocation() + " by default, plays " + first);
                } else {
                    // A sound of the mod's own: the file must be in the mod.
                    check(name.startsWith("foglurker:") && FogLurkerGameTests.class.getResource(
                            "/assets/foglurker/sounds/" + name.substring("foglurker:".length()) + ".ogg") != null,
                            own.getPath() + " plays " + name + ", which is not in the mod");
                    ownSounds++;
                }
                check(defaults.add(name), own.getPath() + " shares its sound " + name + " with another scare");
            }
            check(ownSounds == com.foglurker.registry.ModSounds.Scare.values().length, "every scare has sounds of its own, " + ownSounds + " do");
            h.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "boat", timeoutTicks = 100)
    public void itsTrueFormWillNotSitInABoat(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 8);
            ServerLevel level = h.getLevel();
            // A boat put down where it stands: a mob would be seated in it (the cow shows the boat does that here).
            java.util.function.BiFunction<Double, Disguise, FogLurkerEntity> at = (rz, shape) -> {
                FogLurkerEntity l = com.foglurker.registry.ModEntities.FOG_LURKER.get().create(level);
                Vec3 p = h.absoluteVec(new Vec3(3.5, 0, rz));
                l.moveTo(p.x, p.y, p.z, 0F, 0F);
                l.setNoAi(true);
                l.setDisguise(shape);
                level.addFreshEntity(l);
                return l;
            };
            var boat1 = boatAt(h, 3.5, 2.5);
            var boat2 = boatAt(h, 3.5, 6.5);
            FogLurkerEntity itself = at.apply(2.5, Disguise.CRAWLER);
            FogLurkerEntity cow = at.apply(6.5, Disguise.COW);
            check(!itself.startRiding(boat1), "in its true form it should not get into a boat");
            h.runAfterDelay(20, () -> logged(h, () -> {
                check(!itself.isPassenger(), "it was seated in the boat put down where it stood");
                check(cow.getVehicle() == boat2, "disguised as a cow it should sit in a boat like a cow (the test is not working)");
                cow.setDisguise(Disguise.CRAWLER); // it shows what it is, sitting in the boat
                h.runAfterDelay(5, () -> logged(h, () -> {
                    check(!cow.isPassenger(), "seated in a boat when it showed its true form, it should climb out");
                    h.succeed();
                }));
            }));
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "nightsplit", timeoutTicks = 40)
    public void atNightItComesAsItselfAPlayerOrAHostileMob(GameTestHelper h) {
        logged(h, () -> {
            // 45% its true form, 20% a player (here a copy of you: nobody else is online), 35% a hostile mob.
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(h.getLevel().getServer(), p);
            FogLurkerSavedData data = FogLurkerSavedData.get(h.getLevel().getServer());
            LurkerDifficulty before = data.difficulty();
            long time = h.getLevel().getDayTime();
            h.getLevel().setDayTime(18000); // (the level notices it is night on its next tick)
            h.runAfterDelay(2, () -> logged(h, () -> {
            try {
                data.setDifficulty(LurkerDifficulty.MEDIUM);
                check(h.getLevel().isNight(), "the test needs it to be night");
                RandomSource r = RandomSource.create(42);
                int itself = 0, player = 0, hostile = 0, other = 0, n = 3000;
                for (int i = 0; i < n; i++) {
                    com.foglurker.brain.Encounter e = LurkerDirector.planForTests(p, r);
                    if (e.disguise() == Disguise.CRAWLER) {
                        itself++;
                    } else if (e.disguise() == Disguise.PLAYER) {
                        player++;
                    } else if (e.disguise().isHostile()) {
                        hostile++;
                    } else {
                        other++;
                    }
                }
                String got = itself + " itself, " + player + " player, " + hostile + " hostile, " + other + " other of " + n;
                check(other == 0, "at night it only comes as itself, a player or a hostile mob: " + got);
                check(Math.abs(itself - 0.45 * n) < 0.05 * n, "about 45% its true form: " + got);
                check(Math.abs(player - 0.20 * n) < 0.04 * n, "about 20% a player: " + got);
                check(Math.abs(hostile - 0.35 * n) < 0.05 * n, "about 35% a hostile mob: " + got);
            } finally {
                data.setDifficulty(before);
                h.getLevel().setDayTime(time);
            }
            h.succeed();
            }));
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "anims", timeoutTicks = 20)
    public void theBigOneHasItsNewerAnimationsAndTheOverlaysMoveOnlyTheirOwnBones(GameTestHelper h) {
        logged(h, () -> {
            // The head and tail animations are played on top of everything else, so each may only move its own bones;
            // the digging and the scream last exactly as long as the creature digs and screams.
            com.google.gson.JsonObject anims;
            try (var in = FogLurkerGameTests.class.getResourceAsStream("/assets/foglurker/rig/big_lurker.animation.json")) {
                check(in != null, "the big one's animation file should be in the mod");
                anims = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8))
                        .getAsJsonObject().getAsJsonObject("animations");
            } catch (java.io.IOException e) {
                throw new IllegalStateException(e);
            }
            java.util.List<String> tail = java.util.List.of("tail0", "tail1", "tail2", "tail3", "tail4", "tail5", "tail6");
            java.util.Map<String, java.util.List<String>> overlays = java.util.Map.of(
                    "look_up", java.util.List.of("neck", "neck2", "head", "jaw"),
                    "head_tilt", java.util.List.of("neck2", "head", "jaw"),
                    "sniff", java.util.List.of("neck", "neck2", "head", "jaw", "upper_jaw"),
                    "tail_drag", tail, "tail_wag", tail, "tail_whip", tail);
            for (var e : overlays.entrySet()) {
                var a = anims.getAsJsonObject("animation.big_lurker." + e.getKey());
                check(a != null, "the big one should have a " + e.getKey() + " animation");
                for (String bone : a.getAsJsonObject("bones").keySet()) {
                    check(e.getValue().contains(bone), e.getKey() + " should only move " + e.getValue() + ", moves " + bone);
                }
            }
            for (String full : java.util.List.of("dig", "scream", "stand_up", "crawl_under")) {
                var a = anims.getAsJsonObject("animation.big_lurker." + full);
                check(a != null && a.getAsJsonObject("bones").size() > 30, "the big one should have a whole-body " + full + " animation");
            }
            float dig = anims.getAsJsonObject("animation.big_lurker.dig").get("animation_length").getAsFloat();
            check(Math.abs(dig - FogLurkerEntity.FLOP_TICKS / 20F) < 1e-3F, "digging in lasts " + FogLurkerEntity.FLOP_TICKS + " ticks, its animation " + dig + " s");
            float scream = anims.getAsJsonObject("animation.big_lurker.scream").get("animation_length").getAsFloat();
            check(Math.abs(scream - FogLurkerEntity.SCREAM_TICKS / 20F) < 1e-3F, "a scream lasts " + FogLurkerEntity.SCREAM_TICKS + " ticks, its animation " + scream + " s");
            check(Math.abs(anims.getAsJsonObject("animation.big_lurker.jump_start").get("animation_length").getAsFloat()
                    - FogLurkerEntity.LEAP_WINDUP / 20F) < 1e-3F, "jump_start should last as long as its crouch before a leap");
            check(Math.abs(anims.getAsJsonObject("animation.big_lurker.jump_land").get("animation_length").getAsFloat()
                    - FogLurkerEntity.LAND_TICKS / 20F) < 1e-3F, "jump_land should last as long as it takes a landing");
            check(Math.abs(anims.getAsJsonObject("animation.big_lurker.swipe_up").get("animation_length").getAsFloat()
                    - FogLurkerEntity.KNOCK_TICKS / 20F) < 1e-3F, "swipe_up should last as long as its high swipe");
            check(anims.has("animation.big_lurker.jump_air"), "the big one should have jump_air");
            var climb = anims.getAsJsonObject("animation.big_lurker.climb_up");
            check(climb != null && climb.has("foglurker:cycle_distance") && climb.get("foglurker:cycle_distance").getAsFloat() > 1F,
                    "climb_up is played by how far it climbs, so it needs its cycle distance");
            for (String a : java.util.List.of("maul", "fall", "peek_left", "peek_right", "drop_from_hang", "stare", "stare_tilt",
                    "leap_wiggle", "feed",
                    "stand_stare", "sky_dread", "held_struggle", "held_limp", "enraged_glare", "frozen_stand")) {
                check(anims.has("animation.big_lurker." + a), "the big one should have " + a);
            }
            for (String a : java.util.List.of("ceiling_crawl", "turn_in_place", "flee", "leap_back_up", "swim",
                    "climb_down")) {
                var c = anims.getAsJsonObject("animation.big_lurker." + a);
                check(c != null && c.has("foglurker:cycle_distance") && c.get("foglurker:cycle_distance").getAsFloat() > 1F,
                        a + " is played by how far it moves (or turns), so it needs its cycle distance");
            }
            check(Math.abs(anims.getAsJsonObject("animation.big_lurker.break_free").get("animation_length").getAsFloat()
                    - com.foglurker.brain.DivineIntervention.BREAK_TICKS / 20F) < 1e-3F, "break_free should last as long as it takes to tear free");
            var spin = anims.getAsJsonObject("animation.big_lurker.head_spin");
            check(spin != null && Math.abs(spin.get("animation_length").getAsFloat() - FogLurkerEntity.HEAD_SPIN_TICKS / 20F) < 1e-3F,
                    "head_spin should last as long as its head takes to turn right round");
            var under = anims.getAsJsonObject("animation.big_lurker.crawl_under");
            check(under.has("foglurker:cycle_distance") && under.get("foglurker:cycle_distance").getAsFloat() > 1F,
                    "crawling under is played by how far it moves, so it needs its cycle distance");
            h.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "leapacross15", timeoutTicks = 200)
    public void itLeapsUpToFifteenBlocksAcross(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 24);
            ServerLevel level = h.getLevel();
            check(FogLurkerEntity.LEAP_ACROSS == 15.0, "fifteen blocks across, " + FogLurkerEntity.LEAP_ACROSS);
            FogLurkerEntity l = com.foglurker.registry.ModEntities.FOG_LURKER.get().create(level);
            Vec3 from = Vec3.atBottomCenterOf(h.absolutePos(new net.minecraft.core.BlockPos(-5, 0, 0)));
            l.moveTo(from.x, from.y, from.z, 0F, 0F);
            l.setNoAi(true);
            l.setDisguise(Disguise.CRAWLER);
            level.addFreshEntity(l);
            Vec3 far = from.add(15.5, 0, 0);
            Vec3 to = from.add(14.5, 0, 0);
            h.runAfterDelay(5, () -> logged(h, () -> {
                check(!l.leapAt(far), "it should not leap 15.5 blocks across");
                check(l.lastLeapRefusal != null && l.lastLeapRefusal.startsWith("too far"), "too far: " + l.lastLeapRefusal);
                check(l.leapAt(to), "it should leap 14.5 blocks across: " + l.lastLeapRefusal);
            }));
            h.runAfterDelay(5 + FogLurkerEntity.LEAP_WIGGLE_TICKS + FogLurkerEntity.LEAP_WINDUP + 90, () -> logged(h, () -> {
                check(!l.isLeaping(), "it should have landed");
                check(Math.hypot(l.getX() - to.x, l.getZ() - to.z) < 1.0, "it should land on the spot 14.5 blocks across, at "
                        + l.position() + " for " + to);
                l.discard();
                h.succeed();
            }));
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "leap", timeoutTicks = 180)
    public void itLeapsAboutFiveBlocksUpOntoALedgeButNotUnderARoof(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 8);
            ServerLevel level = h.getLevel();
            var stone = net.minecraft.world.level.block.Blocks.STONE.defaultBlockState();
            // A ledge five blocks up, three blocks away; and a second creature with a roof two blocks over it.
            for (int x = 2; x <= 4; x++) {
                for (int z = 5; z <= 7; z++) {
                    for (int y = 0; y < 5; y++) {
                        level.setBlock(h.absolutePos(new net.minecraft.core.BlockPos(x, y, z)), stone, 2);
                    }
                }
            }
            for (int x = -6; x <= -4; x++) {
                for (int z = 0; z <= 2; z++) {
                    level.setBlock(h.absolutePos(new net.minecraft.core.BlockPos(x, 2, z)), stone, 2);
                }
            }
            java.util.function.BiFunction<Double, Double, FogLurkerEntity> at = (rx, rz) -> {
                FogLurkerEntity l = com.foglurker.registry.ModEntities.FOG_LURKER.get().create(level);
                Vec3 p = Vec3.atBottomCenterOf(h.absolutePos(new net.minecraft.core.BlockPos((int) Math.floor(rx), 0, (int) Math.floor(rz))));
                l.moveTo(p.x, p.y, p.z, 0F, 0F);
                l.setNoAi(true);
                l.setDisguise(Disguise.CRAWLER);
                level.addFreshEntity(l);
                return l;
            };
            FogLurkerEntity jumper = at.apply(3.5, 1.5);
            FogLurkerEntity roofed = at.apply(-4.5, 1.5);
            Vec3 ledge = Vec3.atBottomCenterOf(h.absolutePos(new net.minecraft.core.BlockPos(3, 5, 6)));
            double ground = jumper.getY();
            // (every timer set here, up front: one set from inside another can be run twice by the test runner)
            double[] top = {ground};
            double startZ = jumper.getZ();
            h.runAfterDelay(5, () -> logged(h, () -> {
                check(!roofed.leapAt(Vec3.atBottomCenterOf(h.absolutePos(new net.minecraft.core.BlockPos(-5, 0, 8)))), "with a roof two blocks over it, it should not leap");
                check(jumper.leapAt(ledge), "it should leap up onto a ledge five blocks up: " + jumper.lastLeapRefusal + ", from " + jumper.position() + " to " + ledge);
                check(!jumper.leapAt(ledge), "it should not start a second leap while crouching for the first");
            }));
            // Like a cat: it creeps back a step, eyes on the ledge, then shimmies in its crouch, then springs.
            h.runAfterDelay(5 + FogLurkerEntity.LEAP_BACK_TICKS / 2, () -> logged(h, () -> {
                check(jumper.getAct() == FogLurkerEntity.ACT_LEAP_BACK, "it should creep back first, act " + jumper.getAct());
                check(jumper.getZ() < startZ - 0.3, "it should move back away from the ledge, z " + jumper.getZ() + " from " + startZ);
                check(Math.abs(jumper.getY() - ground) < 0.01, "it should still be on the ground");
            }));
            h.runAfterDelay(5 + FogLurkerEntity.LEAP_BACK_TICKS + FogLurkerEntity.LEAP_WIGGLE_TICKS / 2, () -> logged(h, () -> {
                check(jumper.getAct() == FogLurkerEntity.ACT_LEAP_WIGGLE, "it should shimmy before it springs, act " + jumper.getAct());
                check(jumper.getZ() < startZ - FogLurkerEntity.LEAP_BACK_DISTANCE + 0.1, "it should have crept back "
                        + FogLurkerEntity.LEAP_BACK_DISTANCE + ", z " + jumper.getZ() + " from " + startZ);
                check(Math.abs(jumper.getY() - ground) < 0.01, "it should still be on the ground");
            }));
            for (int i = 6; i <= 156; i++) {
                h.runAfterDelay(i, () -> top[0] = Math.max(top[0], jumper.getY()));
            }
            h.runAfterDelay(160, () -> logged(h, () -> {
                check(top[0] - ground >= 5.0, "it should get at least five blocks up, got " + (top[0] - ground));
                check(!jumper.isLeaping(), "it should have landed");
                check(Math.abs(jumper.getY() - ledge.y) < 0.1 && jumper.position().distanceTo(ledge) < 1.5,
                        "it should land on the ledge, is at " + jumper.position() + " for " + ledge);
                check(jumper.getHealth() == jumper.getMaxHealth(), "it should take no damage from its own leap");
                h.succeed();
            }));
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "towerknock", timeoutTicks = 120)
    public void offATowerItLeapsASmallGapAndKnocksYouDownFromABigOne(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 8);
            ServerLevel level = h.getLevel();
            var stone = net.minecraft.world.level.block.Blocks.STONE.defaultBlockState();
            java.util.function.BiConsumer<Integer, int[]> column = (x, ys) -> {
                for (int y : ys) {
                    level.setBlock(h.absolutePos(new net.minecraft.core.BlockPos(x, y, 2)), stone, 2);
                }
            };
            // A whole tower; one with a 3-block gap broken out of it (you kept towering above it); one with a
            // 5-block gap; and a block on its own, 8 up.
            column.accept(1, new int[] {0, 1, 2, 3, 4, 5});
            column.accept(3, new int[] {0, 1, 5, 6, 7});
            column.accept(5, new int[] {0, 6, 7});
            column.accept(7, new int[] {8});
            java.util.function.Function<int[], com.foglurker.brain.LurkerTowerKnock.Perch> on =
                    xy -> com.foglurker.brain.LurkerTowerKnock.perch(level, h.absolutePos(new net.minecraft.core.BlockPos(xy[0], xy[1], 2)));
            var whole = on.apply(new int[] {1, 5});
            var small = on.apply(new int[] {3, 7});
            var big = on.apply(new int[] {5, 7});
            var alone = on.apply(new int[] {7, 8});
            check(whole.kind() == com.foglurker.brain.LurkerTowerKnock.Kind.NONE, "a whole tower: it climbs it, " + whole);
            check(small.kind() == com.foglurker.brain.LurkerTowerKnock.Kind.GAP && small.gap() == 3
                    && small.upperBottom() == h.absolutePos(new net.minecraft.core.BlockPos(3, 5, 2)).getY(),
                    "a 3-block gap under the part you stand on: it leaps it, " + small);
            check(big.kind() == com.foglurker.brain.LurkerTowerKnock.Kind.CUT_OFF && big.gap() == 5, "a 5-block gap: it knocks you down, " + big);
            check(alone.kind() == com.foglurker.brain.LurkerTowerKnock.Kind.CUT_OFF, "a block on its own: it knocks you down, " + alone);
            float[] want = {1F, 2F, 3.5F, 4.5F, 6F};
            LurkerDifficulty[] modes = {LurkerDifficulty.VERY_EASY, LurkerDifficulty.EASY, LurkerDifficulty.MEDIUM,
                    LurkerDifficulty.HARD, LurkerDifficulty.DEATHWISH};
            for (int i = 0; i < modes.length; i++) {
                check(com.foglurker.brain.LurkerTowerKnock.knockHearts(modes[i]) == want[i],
                        modes[i] + ": the blow should be " + want[i] + " hearts");
            }
            // Knocked off: that fall does not hurt; the next one does.
            // (a player who has just joined cannot be hurt for 3 seconds: past that first)
            ServerPlayer p = player(h, 10.5, 10.5);
            h.runAfterDelay(70, () -> logged(h, () -> {
                p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                p.setHealth(20F);
                com.foglurker.world.KnockedOff.mark(p, 200);
                p.invulnerableTime = 0;
                p.hurt(level.damageSources().fall(), 8F);
                check(p.getHealth() == 20F, "the fall after it knocks you off should not hurt, health " + p.getHealth());
                p.invulnerableTime = 0;
                p.hurt(level.damageSources().fall(), 4F);
                check(p.getHealth() == 16F, "a later fall should hurt as usual, health " + p.getHealth());
                h.succeed();
            }));
        });
    }

    // =================================================================== Christmas batch 3: signs and paranoia

    /**
     * The signs' switches at their defaults. (Each test turns its own off and on again; a config file reload in the
     * background can bring an old "off" back into a later test, so each test starts from the defaults.)
     */
    private static void signsOn() {
        var c = com.foglurker.config.FogLurkerConfig.COMMON;
        if (!c.corruptedPresents.get()) {
            c.corruptedPresents.set(true);
        }
        if (c.presentWeight.get() != 6) {
            c.presentWeight.set(6);
        }
        if (!c.prophecies.get()) {
            c.prophecies.set(true);
        }
        if (!c.christmasTree.get()) {
            c.christmasTree.set(true);
        }
        if (!c.falseDeathMessages.get()) {
            c.falseDeathMessages.set(true);
        }
        if (!"rearrange".equals(c.disturbedBelongings.get())) {
            c.disturbedBelongings.set("rearrange");
            com.foglurker.brain.SignsOmens.modeForTests = null;
        }
        if (!c.churchBells.get()) {
            c.churchBells.set(true);
        }
        if (!c.naughtyOrNice.get()) {
            c.naughtyOrNice.set(true);
        }
        if (c.santaWarningPoints.get() != 200) {
            c.santaWarningPoints.set(200);
        }
        if (c.santaFuriousPoints.get() != 250) {
            c.santaFuriousPoints.set(250);
        }
        if (!c.naughtyOrNice.get()) {
            c.naughtyOrNice.set(true);
        }
    }

    /** Every one of the player's waits for the signs cleared. */
    private static void clearSigns(FogLurkerSavedData data, ServerPlayer p) {
        var o = data.profile(p.getUUID()).omens;
        o.signsAt.clear();
        o.presents.clear();
        o.prophecies.clear();
        data.profile(p.getUUID()).lastBookAt = Long.MIN_VALUE / 2;
    }

    /** Every item in a container, as copies (count and tags kept), in slot order. */
    private static List<ItemStack> contents(net.minecraft.world.Container c) {
        List<ItemStack> out = new ArrayList<>();
        for (int i = 0; i < c.getContainerSize(); i++) {
            out.add(c.getItem(i).copy());
        }
        return out;
    }

    /** {@code after} holds exactly the stacks in {@code before} (same counts, same tags), plus only what {@code extra} allows. */
    private static void checkConserved(List<ItemStack> before, net.minecraft.world.Container after,
                                       java.util.function.Predicate<ItemStack> extra, String what) {
        List<ItemStack> left = new ArrayList<>();
        for (int i = 0; i < after.getContainerSize(); i++) {
            if (!after.getItem(i).isEmpty()) {
                left.add(after.getItem(i).copy());
            }
        }
        for (ItemStack s : before) {
            if (s.isEmpty()) {
                continue;
            }
            boolean found = false;
            for (int i = 0; i < left.size(); i++) {
                if (ItemStack.matches(left.get(i), s)) {
                    left.remove(i);
                    found = true;
                    break;
                }
            }
            check(found, what + ": " + s + " (with its tags) is missing or changed");
        }
        for (ItemStack s : left) {
            check(extra.test(s), what + ": something new appeared: " + s);
        }
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "signs1", timeoutTicks = 200)
    public void corruptedPresentsLandAwayFromBuildsAndOpenOnlyOnce(GameTestHelper h) {
        logged(h, () -> {
            signsOn();
            flatten(h, 30);
            ServerLevel level = h.getLevel();
            MinecraftServer server = level.getServer();
            ServerPlayer p = player(h, 0.5, 0.5);
            ServerPlayer p2 = player(h, 2.5, 0.5);
            kickOtherPlayers(server, p, p2);
            FogLurkerSavedData data = FogLurkerSavedData.get(server);
            Runnable restore = keepProfile(data.profile(p.getUUID()));
            var c = com.foglurker.config.FogLurkerConfig.COMMON;
            var present = com.foglurker.registry.ModBlocks.CORRUPTED_PRESENT.get();
            RandomSource r = RandomSource.create(25);
            com.foglurker.brain.SignsOmens.openSkyForTests = true;
            try {
                data.profile(p.getUUID()).homeKnown = false;
                clearSigns(data, p);
                Vec3 look = p.getViewVector(1F).multiply(1, 0, 1).normalize();
                for (int i = 0; i < 25; i++) {
                    var spot = com.foglurker.brain.SignsOmens.presentSpot(p, null, r);
                    check(spot != null, "a spot in an open field");
                    Vec3 at = Vec3.atBottomCenterOf(spot);
                    double d = flatDistance(at, p.position());
                    check(d >= 7 && d <= 21.5, "8 to 20 blocks off: " + d);
                    Vec3 to = new Vec3(at.x - p.getX(), 0, at.z - p.getZ()).normalize();
                    check(to.dot(look) < -0.3, "behind them, where it is found by turning round");
                    check(level.getBlockState(spot).isAir() && level.getBlockState(spot.below()).is(net.minecraft.world.level.block.Blocks.GRASS_BLOCK),
                            "in the air, on natural ground");
                }
                // Not next to a build (a chest here), not on a floor (planks), not in a block.
                var base = h.absolutePos(new net.minecraft.core.BlockPos(10, 0, 10));
                level.setBlock(base, net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState(), 3);
                check(!com.foglurker.brain.SignsOmens.presentFits(level, p, null, base.east(3)), "never next to a chest");
                level.removeBlock(base, false);
                check(com.foglurker.brain.SignsOmens.presentFits(level, p, null, base.east(3)), "fine once the chest is gone");
                level.setBlock(base.east(3).below(), net.minecraft.world.level.block.Blocks.OAK_PLANKS.defaultBlockState(), 3);
                check(!com.foglurker.brain.SignsOmens.presentFits(level, p, null, base.east(3)), "never on planks");
                level.setBlock(base.east(3).below(), net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState(), 3);
                level.setBlock(base.east(3), net.minecraft.world.level.block.Blocks.TALL_GRASS.defaultBlockState(), 3);
                check(!com.foglurker.brain.SignsOmens.presentFits(level, p, null, base.east(3)), "never replacing a block");
                level.removeBlock(base.east(3), false);
                // Someone's home nearby: nothing (a fake profile with a home here).
                var other = data.profile(UUID.randomUUID());
                other.homeKnown = true;
                other.homeDim = com.foglurker.util.Ver.dim(level);
                other.homeX = base.getX();
                other.homeY = base.getY();
                other.homeZ = base.getZ();
                check(!com.foglurker.brain.SignsOmens.presentFits(level, p, data, base.east(3)), "never near anyone's home");
                other.homeKnown = false;

                // Left as a haunting: once per wait, at most two unopened.
                // (The test players of earlier tests stood here too, and their saved homes would keep every present
                // away: set aside while this test runs, then put back.)
                List<com.foglurker.learning.PlayerBehaviorProfile> homesAside = new ArrayList<>();
                for (var prof : data.profiles().values()) {
                    if (prof.homeKnown && prof != data.profile(p.getUUID())) {
                        prof.homeKnown = false;
                        homesAside.add(prof);
                    }
                }
                var o = data.profile(p.getUUID()).omens;
                net.minecraft.core.BlockPos pos;
                try {
                    check(com.foglurker.brain.SignsOmens.present(p, data, r), "a present for them");
                    check(o.presents.size() == 1, "it is remembered");
                    pos = net.minecraft.core.BlockPos.of(o.presents.get(0).pos());
                    check(level.getBlockState(pos).is(present), "and it is there");
                    check(!com.foglurker.brain.SignsOmens.present(p, data, r), "not again within its wait");
                    o.signsAt.clear();
                    check(com.foglurker.brain.SignsOmens.present(p, data, r), "a second one");
                    o.signsAt.clear();
                    check(!com.foglurker.brain.SignsOmens.present(p, data, r), "never more than two unopened");
                } finally {
                    homesAside.forEach(prof -> prof.homeKnown = true);
                }

                // Opened once: whoever clicks, however fast.
                var box = new net.minecraft.world.phys.AABB(pos).inflate(2);
                check(com.foglurker.brain.SignsOmens.unwrap(level, pos, p, true), "it unwraps");
                check(level.getBlockState(pos).isAir(), "and the box is gone");
                int items = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, box).size();
                check(items >= 1, "something dropped (at least the note)");
                check(!com.foglurker.brain.SignsOmens.unwrap(level, pos, p2, true), "the second player finds nothing");
                check(!com.foglurker.brain.SignsOmens.unwrap(level, pos, p, true), "nor a second click");
                check(level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, box).size() == items, "nothing more dropped");
                for (var e : level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, box)) {
                    e.discard();
                }
                com.foglurker.brain.SignsOmens.prunePresents(server, o, level.getGameTime());
                check(o.presents.size() == 1, "an opened present is forgotten, the other kept");
                // Unopened too long: quietly gone, nothing dropped.
                var second = net.minecraft.core.BlockPos.of(o.presents.get(0).pos());
                com.foglurker.brain.SignsOmens.prunePresents(server, o,
                        level.getGameTime() + com.foglurker.brain.SignsOmens.PRESENT_LIFE + 1);
                check(o.presents.isEmpty() && level.getBlockState(second).isAir(), "an old present is taken away");
                check(level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                        new net.minecraft.world.phys.AABB(second).inflate(2)).isEmpty(), "and nothing drops from it");

                // What is inside: ordinary things, never more than two stacks, sometimes nothing.
                var table = server.reloadableRegistries().getLootTable(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE, fid("gameplay/corrupted_present")));
                check(table != net.minecraft.world.level.storage.loot.LootTable.EMPTY, "the present's loot table is missing");
                int empty = 0;
                for (int seed = 0; seed < 300; seed++) {
                    var params = new net.minecraft.world.level.storage.loot.LootParams.Builder(level)
                            .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, Vec3.ZERO)
                            .create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.CHEST);
                    var got = table.getRandomItems(params, seed);
                    check(got.size() <= 2, "at most two things: " + got);
                    for (ItemStack st : got) {
                        check(!(st.getItem() instanceof net.minecraft.world.item.SwordItem) && !st.is(Items.TNT) && st.getCount() <= 8,
                                "ordinary things only: " + st);
                    }
                    if (got.isEmpty()) {
                        empty++;
                    }
                }
                check(empty < 150, "mostly something inside: " + empty + "/300 empty");
                // Breaking it drops what is inside too (the block's loot table points at the same one).
                var blockTable = server.reloadableRegistries().getLootTable(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE, fid("blocks/corrupted_present")));
                check(blockTable != net.minecraft.world.level.storage.loot.LootTable.EMPTY, "the block's loot table is missing");
                // Churches sometimes hold one.
                int inChurch = 0;
                var church = server.reloadableRegistries().getLootTable(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE, fid("chests/corrupted_church")));
                for (int seed = 0; seed < 400; seed++) {
                    var params = new net.minecraft.world.level.storage.loot.LootParams.Builder(level)
                            .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, Vec3.ZERO)
                            .create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.CHEST);
                    for (ItemStack st : church.getRandomItems(params, seed)) {
                        if (st.is(com.foglurker.registry.ModBlocks.CORRUPTED_PRESENT_ITEM.get())) {
                            inChurch++;
                        }
                    }
                }
                check(inChurch > 0 && inChurch < 120, "a present in some church chests: " + inChurch + "/400");

                // Switched off, or a weight of 0: never.
                clearSigns(data, p);
                c.corruptedPresents.set(false);
                check(!com.foglurker.brain.SignsOmens.present(p, data, r), "switched off: none");
                c.corruptedPresents.set(true);
                c.presentWeight.set(0);
                check(!com.foglurker.brain.SignsOmens.present(p, data, r), "weight 0: none");
            } finally {
                c.corruptedPresents.set(true);
                c.presentWeight.set(6);
                com.foglurker.brain.SignsOmens.openSkyForTests = false;
                restore.run();
            }
            h.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "signs2", timeoutTicks = 200)
    public void booksOfProphecyFitTheirPagesAndMakeOmensLikelierNotCertain(GameTestHelper h) {
        logged(h, () -> {
            signsOn();
            flatten(h, 24);
            ServerLevel level = h.getLevel();
            MinecraftServer server = level.getServer();
            ServerPlayer p = player(h, 0.5, 0.5);
            kickOtherPlayers(server, p);
            FogLurkerSavedData data = FogLurkerSavedData.get(server);
            Runnable restore = keepProfile(data.profile(p.getUUID()));
            var c = com.foglurker.config.FogLurkerConfig.COMMON;
            RandomSource r = RandomSource.create(12);
            try {
                // Every page fits a book page: at most 19 characters a line and 14 lines.
                List<String> pages = new ArrayList<>();
                com.foglurker.brain.SignsOmens.FORETOLD.values().forEach(v -> pages.addAll(List.of(v)));
                pages.add(com.foglurker.brain.SignsOmens.PROPHECY_COVER);
                pages.addAll(List.of(com.foglurker.brain.SignsOmens.PROPHECY_LAST));
                pages.addAll(List.of(com.foglurker.brain.SignsOmens.PRESENT_NOTES));
                for (String page : pages) {
                    String[] lines = page.split("\n", -1);
                    check(lines.length <= 14, "too many lines: " + page);
                    for (String line : lines) {
                        check(line.length() <= 19, "a line too long for a book page: \"" + line + "\"");
                    }
                    check(!page.toLowerCase(java.util.Locale.ROOT).contains("certain") || page.contains("none of this"),
                            "never promises anything for certain: " + page);
                }
                // The book: by ???, the cover, two or three prophecies, a last page; nothing about them.
                for (int i = 0; i < 20; i++) {
                    var foretold = com.foglurker.brain.SignsOmens.pickForetold(r);
                    check(foretold.size() >= 2 && foretold.size() <= 3, "two or three prophecies: " + foretold);
                    for (var k : foretold) {
                        check(com.foglurker.brain.SignsOmens.canComeTrue(k), k + " foretold while it cannot happen");
                    }
                    ItemStack book = com.foglurker.brain.SignsOmens.prophecyBook(foretold, r);
                    var content = book.get(net.minecraft.core.component.DataComponents.WRITTEN_BOOK_CONTENT);
                    check(book.is(Items.WRITTEN_BOOK) && content != null && content.title().raw().equals(com.foglurker.brain.SignsOmens.PROPHECY_TITLE)
                            && content.author().equals("???"), "a Book of Prophecies by ???");
                    int n = content.pages().size();
                    check(n == foretold.size() + 2 && n <= 5, "pages: " + n);
                    check(!content.toString().contains(p.getGameProfile().getName()), "no player's name in it");
                }
                // Only what can happen: the bells switched off are never foretold.
                c.churchBells.set(false);
                for (int i = 0; i < 100; i++) {
                    check(!com.foglurker.brain.SignsOmens.pickForetold(r).contains(com.foglurker.brain.Hauntings.Kind.BELL),
                            "a bell foretold while bells are off");
                }
                c.churchBells.set(true);

                // Left where a haunted book goes, once per wait, under the books' own limit.
                clearSigns(data, p);
                check(com.foglurker.brain.SignsOmens.prophecy(p, data, r), "a book of prophecies is left");
                var prof = data.profile(p.getUUID());
                var o = prof.omens;
                check(!o.prophecies.isEmpty() && o.prophecies.size() <= com.foglurker.learning.OmenNotes.MAX_PROPHECIES,
                        "what it foretold is remembered: " + o.prophecies);
                check(!com.foglurker.brain.SignsOmens.prophecy(p, data, r), "not again within its wait");
                o.signsAt.clear();
                check(!com.foglurker.brain.SignsOmens.prophecy(p, data, r), "nor within the haunted books' 4 minutes");
                // Likelier while it waits, never certain, and not for ever.
                long now = server.overworld().getGameTime();
                var foretoldKind = com.foglurker.brain.Hauntings.Kind.valueOf(o.prophecies.keySet().iterator().next());
                check(com.foglurker.brain.SignsOmens.boost(foretoldKind, prof, now) == com.foglurker.brain.SignsOmens.PROPHECY_BOOST,
                        "a foretold haunting is likelier");
                var notForetold = java.util.Arrays.stream(com.foglurker.brain.Hauntings.Kind.values())
                        .filter(k -> !o.prophecies.containsKey(k.name())).findFirst().orElseThrow();
                check(com.foglurker.brain.SignsOmens.boost(notForetold, prof, now) == 1, "the others are not");
                check(com.foglurker.brain.SignsOmens.boost(foretoldKind, prof, now + com.foglurker.brain.SignsOmens.PROPHECY_LIFE + 1) == 1,
                        "and it wears off");
                // When it happens, the journal says it was written, and that prophecy is used up.
                int notes = o.notes.size();
                com.foglurker.brain.SignsOmens.cameTrue(p, data, foretoldKind);
                check(!o.prophecies.containsKey(foretoldKind.name()) && o.notes.size() == notes + 1
                        && o.notes.peekLast().contains("it was written"), "it came true and the journal knows");
                com.foglurker.brain.SignsOmens.cameTrue(p, data, foretoldKind);
                check(o.notes.size() == notes + 1, "only once");

                // A restart: every wait, present and prophecy comes back as it was.
                o.signsAt.put("PRESENT", 1234L);
                o.presents.add(new com.foglurker.learning.OmenNotes.Present("minecraft:overworld", 42L, 77L));
                o.prophecies.put("BELL", 9999L);
                var copy = new com.foglurker.learning.OmenNotes();
                copy.load(o.save());
                check(copy.signsAt.equals(o.signsAt) && copy.presents.equals(o.presents) && copy.prophecies.equals(o.prophecies),
                        "saved and loaded unchanged");
                var old = new com.foglurker.learning.OmenNotes();
                old.load(new net.minecraft.nbt.CompoundTag());
                check(old.signsAt.isEmpty() && old.presents.isEmpty() && old.prophecies.isEmpty(), "an older save loads empty");
                // Off: never.
                clearSigns(data, p);
                c.prophecies.set(false);
                check(!com.foglurker.brain.SignsOmens.prophecy(p, data, r), "switched off: no book");
            } finally {
                c.prophecies.set(true);
                c.churchBells.set(true);
                restore.run();
            }
            h.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "signs3", timeoutTicks = 300)
    public void theChristmasTreeStandsFarOffInSightAndOnlyInTheDark(GameTestHelper h) {
        logged(h, () -> {
            signsOn();
            flatten(h, 58);
            ServerLevel level = h.getLevel();
            MinecraftServer server = level.getServer();
            ServerPlayer p = player(h, 0.5, 0.5);
            kickOtherPlayers(server, p);
            FogLurkerSavedData data = FogLurkerSavedData.get(server);
            Runnable restore = keepProfile(data.profile(p.getUUID()));
            RandomSource r = RandomSource.create(13);
            com.foglurker.brain.SignsOmens.openSkyForTests = true;
            com.foglurker.brain.WinterOmens.everyoneHasModForTests = true;
            try {
                clearSigns(data, p);
                Vec3 look = p.getViewVector(1F).multiply(1, 0, 1).normalize();
                for (int i = 0; i < 25; i++) {
                    var spot = com.foglurker.brain.SignsOmens.treeSpot(p, r);
                    check(spot != null, "a clearing far off");
                    Vec3 at = Vec3.atBottomCenterOf(spot);
                    double d = flatDistance(at, p.position());
                    check(d >= 29 && d <= 47, "far off: " + d);
                    Vec3 to = new Vec3(at.x - p.getX(), 0, at.z - p.getZ()).normalize();
                    double angle = Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, to.dot(look)))));
                    check(angle >= 8 && angle <= 47, "to one side of where they look: " + angle);
                    check(level.noCollision(new net.minecraft.world.phys.AABB(spot).inflate(2, 0, 2).expandTowards(0, 7, 0)),
                            "room for the tree");
                }
                // (counted before and after: the world may hold mobs or other tests' things of its own nearby)
                var around = new net.minecraft.world.phys.AABB(p.blockPosition()).inflate(60);
                java.util.function.Predicate<net.minecraft.world.entity.Entity> notPlayer = e -> !(e instanceof ServerPlayer);
                var before = new java.util.HashSet<>(level.getEntitiesOfClass(net.minecraft.world.entity.Entity.class, around, notPlayer));
                check(!com.foglurker.brain.SignsOmens.tree(p, data, r, false), "never in daylight without snow");
                check(com.foglurker.brain.SignsOmens.tree(p, data, r, true), "in the dark it stands there");
                check(!com.foglurker.brain.SignsOmens.tree(p, data, r, true), "not again within its wait");
                // Nothing in the world changed: it is drawn on their game only.
                var after = new java.util.HashSet<>(level.getEntitiesOfClass(net.minecraft.world.entity.Entity.class, around, notPlayer));
                after.removeAll(before);
                check(after.isEmpty(), "no entity was made for it: " + after);
                // Walled in: nowhere it could be seen.
                var cp = p.blockPosition();
                for (int x = -3; x <= 3; x++) {
                    for (int z = -3; z <= 3; z++) {
                        if (Math.max(Math.abs(x), Math.abs(z)) == 3) {
                            for (int yy = 0; yy < 4; yy++) {
                                level.setBlock(cp.offset(x, yy, z), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2);
                            }
                        }
                    }
                }
                check(com.foglurker.brain.SignsOmens.treeSpot(p, r) == null, "walled in: no place in sight");
                clearSigns(data, p);
                com.foglurker.config.FogLurkerConfig.COMMON.christmasTree.set(false);
                check(!com.foglurker.brain.SignsOmens.tree(p, data, r, true), "switched off: nothing");
            } finally {
                com.foglurker.config.FogLurkerConfig.COMMON.christmasTree.set(true);
                com.foglurker.brain.SignsOmens.openSkyForTests = false;
                com.foglurker.brain.WinterOmens.everyoneHasModForTests = false;
                restore.run();
            }
            h.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "signs4", timeoutTicks = 200)
    public void falseDeathMessagesAreMarkedPrivateAndChangeNothingReal(GameTestHelper h) {
        logged(h, () -> {
            signsOn();
            flatten(h, 24);
            ServerLevel level = h.getLevel();
            MinecraftServer server = level.getServer();
            ServerPlayer p = player(h, 0.5, 0.5);
            ServerPlayer other = player(h, 3.5, 0.5);
            kickOtherPlayers(server, p, other);
            FogLurkerSavedData data = FogLurkerSavedData.get(server);
            Runnable restore = keepProfile(data.profile(p.getUUID()));
            RandomSource r = RandomSource.create(14);
            var scoreboard = server.getScoreboard();
            var deaths = scoreboard.addObjective("fl_test_deaths", net.minecraft.world.scores.criteria.ObjectiveCriteria.DEATH_COUNT,
                    net.minecraft.network.chat.Component.literal("deaths"), net.minecraft.world.scores.criteria.ObjectiveCriteria.RenderType.INTEGER,
                    false, null);
            try {
                // The message itself: marked, grey and italic, nobody real in it, and it says so on hover.
                for (int i = 0; i < 40; i++) {
                    var msg = com.foglurker.brain.SignsOmens.falseDeathMessage(r);
                    String text = msg.getString();
                    check(text.startsWith(com.foglurker.brain.SignsOmens.FALSE_DEATH_MARK), "it starts with its mark: " + text);
                    check(msg.getStyle().getColor() != null
                            && msg.getStyle().getColor().equals(net.minecraft.network.chat.TextColor.fromLegacyFormat(net.minecraft.ChatFormatting.DARK_PURPLE)),
                            "the mark is purple");
                    var line = msg.getSiblings().get(0);
                    check(line.getStyle().isItalic() && line.getStyle().getColor() != null
                            && line.getStyle().getColor().equals(net.minecraft.network.chat.TextColor.fromLegacyFormat(net.minecraft.ChatFormatting.GRAY)),
                            "grey italics, unlike a real death message");
                    var hover = line.getStyle().getHoverEvent();
                    check(hover != null && hover.getValue(net.minecraft.network.chat.HoverEvent.Action.SHOW_TEXT).getString()
                            .equals(com.foglurker.brain.SignsOmens.FALSE_DEATH_HOVER), "it says it is an omen on hover");
                    for (ServerPlayer real : server.getPlayerList().getPlayers()) {
                        check(!text.contains(real.getGameProfile().getName()), "a real player named: " + text);
                    }
                    boolean alias = false;
                    for (String a : com.foglurker.brain.SignsOmens.ALIASES) {
                        alias |= text.contains(a);
                    }
                    check(alias, "about one of the faces it wears: " + text);
                }
                // Sent to them alone; nothing real changes.
                clearSigns(data, p);
                SYSTEM_CHAT.clear();
                int statBefore = p.getStats().getValue(net.minecraft.stats.Stats.CUSTOM.get(net.minecraft.stats.Stats.DEATHS));
                check(com.foglurker.brain.SignsOmens.falseDeath(p, data, r), "a false death message");
                var mine = SYSTEM_CHAT.getOrDefault(p.getGameProfile().getName(), List.of());
                check(mine.size() == 1 && mine.get(0).getString().startsWith(com.foglurker.brain.SignsOmens.FALSE_DEATH_MARK),
                        "they got it: " + mine);
                check(SYSTEM_CHAT.getOrDefault(other.getGameProfile().getName(), List.of()).isEmpty(), "nobody else did");
                check(p.isAlive() && p.getHealth() > 0, "they are fine");
                check(p.getStats().getValue(net.minecraft.stats.Stats.CUSTOM.get(net.minecraft.stats.Stats.DEATHS)) == statBefore,
                        "no death counted in their stats");
                check(scoreboard.getOrCreatePlayerScore(p, deaths).get() == 0
                        && scoreboard.getOrCreatePlayerScore(other, deaths).get() == 0,
                        "no death on the scoreboard");
                check(!com.foglurker.brain.SignsOmens.falseDeath(p, data, r), "not again within its wait");
                clearSigns(data, p);
                com.foglurker.config.FogLurkerConfig.COMMON.falseDeathMessages.set(false);
                check(!com.foglurker.brain.SignsOmens.falseDeath(p, data, r), "switched off: none");
            } finally {
                com.foglurker.config.FogLurkerConfig.COMMON.falseDeathMessages.set(true);
                scoreboard.removeObjective(deaths);
                restore.run();
            }
            h.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "signs5", timeoutTicks = 200)
    public void disturbedBelongingsAreMovedButNeverLostCopiedOrChanged(GameTestHelper h) {
        logged(h, () -> {
            signsOn();
            flatten(h, 30);
            ServerLevel level = h.getLevel();
            MinecraftServer server = level.getServer();
            ServerPlayer p = player(h, 20.5, 0.5);
            kickOtherPlayers(server, p);
            FogLurkerSavedData data = FogLurkerSavedData.get(server);
            var prof = data.profile(p.getUUID());
            Runnable restore = keepProfile(prof);
            var c = com.foglurker.config.FogLurkerConfig.COMMON;
            RandomSource r = RandomSource.create(15);
            try {
                var chestPos = h.absolutePos(new net.minecraft.core.BlockPos(0, 0, 0));
                level.setBlock(chestPos, net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState(), 3);
                var chest = (net.minecraft.world.level.block.entity.ChestBlockEntity) level.getBlockEntity(chestPos);
                // Full stacks, a named enchanted sword, a written book, a filled shulker box, a potion, single items.
                chest.setItem(0, new ItemStack(Items.COBBLESTONE, 64));
                chest.setItem(1, new ItemStack(Items.COBBLESTONE, 64));
                ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
                sword.enchant(level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                        .getHolderOrThrow(net.minecraft.world.item.enchantment.Enchantments.SHARPNESS), 5);
                sword.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Old Friend"));
                sword.setDamageValue(17);
                chest.setItem(4, sword);
                chest.setItem(9, com.foglurker.util.Ver.writtenBook("Mine", "me", List.of("do not touch")));
                ItemStack shulker = new ItemStack(Items.SHULKER_BOX);
                shulker.set(net.minecraft.core.component.DataComponents.CONTAINER,
                        net.minecraft.world.item.component.ItemContainerContents.fromItems(List.of(new ItemStack(Items.DIAMOND, 7))));
                chest.setItem(13, shulker);
                chest.setItem(20, net.minecraft.world.item.alchemy.PotionContents.createItemStack(Items.POTION,
                        net.minecraft.world.item.alchemy.Potions.STRONG_HEALING));
                chest.setItem(26, new ItemStack(Items.DIRT, 1));
                List<ItemStack> before = contents(chest);
                // Every way of moving them: exactly the same stacks afterwards, nothing more, nothing less.
                for (var how : com.foglurker.brain.SignsOmens.Arrangement.values()) {
                    List<ItemStack> was = contents(chest);
                    boolean moved = com.foglurker.brain.SignsOmens.rearrange(chest, how, r);
                    checkConserved(before, chest, s -> false, how.name());
                    if (moved) {
                        boolean differs = false;
                        for (int i = 0; i < was.size(); i++) {
                            differs |= !ItemStack.matches(was.get(i), chest.getItem(i));
                        }
                        check(differs, how + " said it moved things but nothing moved");
                    }
                }
                // A chest with one stack has nothing to move.
                var lonely = new net.minecraft.world.SimpleContainer(27);
                lonely.setItem(3, new ItemStack(Items.STICK, 5));
                check(!com.foglurker.brain.SignsOmens.rearrange(lonely, com.foglurker.brain.SignsOmens.Arrangement.REVERSE, r),
                        "one stack: nothing to move");

                // As a haunting: only their own chest at home, with nobody near.
                prof.homeKnown = true;
                prof.homeDim = com.foglurker.util.Ver.dim(level);
                prof.homeX = chestPos.getX();
                prof.homeY = chestPos.getY();
                prof.homeZ = chestPos.getZ();
                prof.openedContainers.clear();
                clearSigns(data, p);
                check(com.foglurker.brain.SignsOmens.disturbable(p, data, true).isEmpty(), "a chest they never opened: never");
                prof.openedContainer(chestPos);
                check(com.foglurker.brain.SignsOmens.disturbable(p, data, true).equals(List.of(chestPos)), "their own chest, nobody near");
                // Not while open.
                chest.startOpen(p);
                check(com.foglurker.brain.SignsOmens.disturbable(p, data, true).isEmpty(), "never while it is open");
                chest.stopOpen(p);
                // Not with a hopper at it.
                level.setBlock(chestPos.above(), net.minecraft.world.level.block.Blocks.HOPPER.defaultBlockState(), 3);
                check(com.foglurker.brain.SignsOmens.disturbable(p, data, true).isEmpty(), "never with a hopper on it");
                level.removeBlock(chestPos.above(), false);
                // Not someone else's (opened by another player too).
                var stranger = data.profile(UUID.randomUUID());
                stranger.openedContainer(chestPos);
                check(com.foglurker.brain.SignsOmens.disturbable(p, data, true).isEmpty(), "never a chest someone else opens");
                stranger.openedContainers.clear();
                // Not with anyone close by.
                p.teleportTo(chestPos.getX() + 3.5, chestPos.getY(), chestPos.getZ() + 0.5);
                check(com.foglurker.brain.SignsOmens.disturbable(p, data, true).isEmpty(), "never while anyone is near");
                p.teleportTo(chestPos.getX() + 20.5, chestPos.getY(), chestPos.getZ() + 0.5);
                // Never an ender chest, a shulker box or a barrel's lookalike.
                var ender = chestPos.east(2);
                level.setBlock(ender, net.minecraft.world.level.block.Blocks.ENDER_CHEST.defaultBlockState(), 3);
                prof.openedContainer(ender);
                var box = chestPos.west(2);
                level.setBlock(box, net.minecraft.world.level.block.Blocks.SHULKER_BOX.defaultBlockState(), 3);
                prof.openedContainer(box);
                check(com.foglurker.brain.SignsOmens.disturbable(p, data, true).equals(List.of(chestPos)), "only the plain chest");

                List<ItemStack> beforeHaunt = contents(chest);
                check(com.foglurker.brain.SignsOmens.disturb(p, data, r), "their things are disturbed");
                checkConserved(beforeHaunt, chest, s -> s.is(Items.WRITTEN_BOOK)
                        && s.get(net.minecraft.core.component.DataComponents.WRITTEN_BOOK_CONTENT).title().raw().equals("A Note"), "the haunting");
                check(!com.foglurker.brain.SignsOmens.disturb(p, data, r), "not again within its wait");
                // The note, if one was left, is the only thing added: take it out again for the next checks.
                for (int i = 0; i < chest.getContainerSize(); i++) {
                    if (chest.getItem(i).is(Items.WRITTEN_BOOK) && chest.getItem(i).get(net.minecraft.core.component.DataComponents.WRITTEN_BOOK_CONTENT)
                            .title().raw().equals("A Note")) {
                        chest.setItem(i, ItemStack.EMPTY);
                    }
                }

                // Visual only: the lid lifts while they are near; nothing inside moves.
                com.foglurker.brain.SignsOmens.modeForTests = com.foglurker.brain.SignsOmens.DisturbMode.VISUAL;
                clearSigns(data, p);
                p.teleportTo(chestPos.getX() + 6.5, chestPos.getY(), chestPos.getZ() + 0.5);
                List<ItemStack> beforeLid = contents(chest);
                check(com.foglurker.brain.SignsOmens.disturb(p, data, r), "the lid lifts");
                for (int i = 0; i < chest.getContainerSize(); i++) {
                    check(ItemStack.matches(beforeLid.get(i), chest.getItem(i)), "visual only, yet slot " + i + " changed");
                }
                // Off: nothing.
                com.foglurker.brain.SignsOmens.modeForTests = com.foglurker.brain.SignsOmens.DisturbMode.OFF;
                clearSigns(data, p);
                check(!com.foglurker.brain.SignsOmens.disturb(p, data, r), "switched off: nothing");
            } finally {
                com.foglurker.brain.SignsOmens.modeForTests = null;
                restore.run();
            }
            h.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "signs6", timeoutTicks = 100)
    public void signsAreRegisteredAsHauntingsAndRespectTheirSwitches(GameTestHelper h) {
        logged(h, () -> {
            signsOn();
            flatten(h, 24);
            ServerLevel level = h.getLevel();
            MinecraftServer server = level.getServer();
            ServerPlayer p = player(h, 0.5, 0.5);
            kickOtherPlayers(server, p);
            FogLurkerSavedData data = FogLurkerSavedData.get(server);
            Runnable restore = keepProfile(data.profile(p.getUUID()));
            var c = com.foglurker.config.FogLurkerConfig.COMMON;
            RandomSource r = RandomSource.create(16);
            try {
                check(net.minecraft.core.registries.BuiltInRegistries.BLOCK.containsKey(fid("corrupted_present")), "the present block is registered");
                check(net.minecraft.core.registries.BuiltInRegistries.ITEM.containsKey(fid("corrupted_present")), "and its item");
                // (Each one's own switch is checked in its own test.)
                // A present's weight is its setting.
                c.corruptedPresents.set(true);
                c.presentWeight.set(0);
                check(com.foglurker.brain.Hauntings.varied(com.foglurker.brain.Hauntings.Kind.PRESENT, p, data.profile(p.getUUID())) <= 1,
                        "weight 0: (almost) never picked");
                c.presentWeight.set(30);
                check(com.foglurker.brain.Hauntings.varied(com.foglurker.brain.Hauntings.Kind.PRESENT, p, new com.foglurker.learning.PlayerBehaviorProfile()) == 120,
                        "weight 30 is 30 (times 4)");
            } finally {
                c.presentWeight.set(6);
                restore.run();
            }
            h.succeed();
        });
    }

    // =================================================================== naughty or nice, and the hands

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "santa1", timeoutTicks = 200)
    public void santaGivesPresentsForGoodDeedsAtTheOwnersOdds(GameTestHelper h) {
        logged(h, () -> {
            signsOn();
            flatten(h, 24);
            ServerLevel level = h.getLevel();
            MinecraftServer server = level.getServer();
            ServerPlayer p = player(h, 0.5, 0.5);
            kickOtherPlayers(server, p);
            FogLurkerSavedData data = FogLurkerSavedData.get(server);
            Runnable restore = keepProfile(data.profile(p.getUUID()));
            RandomSource r = RandomSource.create(24);
            var list = data.profile(p.getUUID()).omens.nice;
            try {
                // The odds, as the owner set them: 25 / 25 / 10 / 30 / 5 / 5, and the amounts.
                java.util.Map<net.minecraft.world.item.Item, Integer> seen = new java.util.HashMap<>();
                int n = 40_000;
                for (int i = 0; i < n; i++) {
                    ItemStack gift = com.foglurker.brain.NaughtyOrNice.roll(r, i % 2 == 0);
                    seen.merge(gift.getItem(), 1, Integer::sum);
                    var it = gift.getItem();
                    int c = gift.getCount();
                    if (it == com.foglurker.registry.ModItems.FOGGY_STICK.get()) {
                        check(c >= 1 && c <= 3, "foggy stick: at most 3, got " + c);
                    } else if (it == Items.DIAMOND) {
                        check(c >= 1 && c <= 2, "diamonds: 1 or 2, got " + c);
                    } else if (it == com.foglurker.registry.ModItems.FOG_OF_THE_DAY.get() || it == com.foglurker.registry.ModItems.FOG_OF_THE_NIGHT.get()) {
                        check(c >= 1 && c <= 2, "fog: at most 2, got " + c);
                        check((it == com.foglurker.registry.ModItems.FOG_OF_THE_NIGHT.get()) == (i % 2 == 0), "night gives Fog of the Night");
                    } else if (it == Items.IRON_INGOT) {
                        check(c >= 1 && c <= 3, "iron: at most 3, got " + c);
                    } else {
                        check(c == 1 && (it == com.foglurker.registry.ModItems.INGOT_OF_THE_FOG.get()
                                || it == com.foglurker.registry.ModItems.ASCENSION_FROM_THE_FOG_SMITHING_TEMPLATE.get()), "unexpected present: " + gift);
                    }
                }
                double fog = seen.getOrDefault(com.foglurker.registry.ModItems.FOG_OF_THE_DAY.get(), 0)
                        + seen.getOrDefault(com.foglurker.registry.ModItems.FOG_OF_THE_NIGHT.get(), 0);
                double[][] want = {
                        {seen.getOrDefault(com.foglurker.registry.ModItems.FOGGY_STICK.get(), 0), 25},
                        {seen.getOrDefault(Items.DIAMOND, 0), 25}, {fog, 10}, {seen.getOrDefault(Items.IRON_INGOT, 0), 30},
                        {seen.getOrDefault(com.foglurker.registry.ModItems.INGOT_OF_THE_FOG.get(), 0), 5},
                        {seen.getOrDefault(com.foglurker.registry.ModItems.ASCENSION_FROM_THE_FOG_SMITHING_TEMPLATE.get(), 0), 5}};
                for (double[] w : want) {
                    check(Math.abs(w[0] * 100.0 / n - w[1]) < 1.2, "odds off: " + (w[0] * 100.0 / n) + "% for " + w[1] + "%");
                }
                // Good deeds since the last look: a present, straight into the inventory.
                com.foglurker.brain.NaughtyOrNice.takeSnapshot(p, list);
                list.lookFrom = list.points;
                p.awardStat(net.minecraft.stats.Stats.TRADED_WITH_VILLAGER, 3);
                p.awardStat(net.minecraft.stats.Stats.ANIMALS_BRED, 2);
                check(com.foglurker.brain.NaughtyOrNice.score(p, list) == 5, "3 trades and 2 breedings: 5 points");
                int[] levels = {1, 2, 0, 1};
                list.spawnLevel = levels[0];
                list.speedLevel = levels[1];
                list.damageLevel = levels[2];
                list.crucifixLevel = levels[3];
                SYSTEM_CHAT.clear();
                int before = p.getInventory().items.stream().mapToInt(ItemStack::getCount).sum();
                check(com.foglurker.brain.NaughtyOrNice.check(p, list, r) == 1, "nice");
                int after = p.getInventory().items.stream().mapToInt(ItemStack::getCount).sum();
                check(after > before, "the present is in their inventory");
                var said = SYSTEM_CHAT.getOrDefault(p.getGameProfile().getName(), List.of());
                check(said.size() == 2 && said.get(0).getString().contains("Happy holidays")
                        && said.get(1).getString().startsWith("Santa forgave you a little:"), "and they are told: " + said);
                check(list.spawnLevel + list.speedLevel + list.damageLevel + list.crucifixLevel == 3
                        && list.spawnLevel <= 1 && list.speedLevel <= 2 && list.damageLevel == 0 && list.crucifixLevel <= 1,
                        "being good undoes exactly one step, of one that was worse");
                // Again and again: back to normal one step at a time, never better than normal.
                for (int i = 0; i < 10; i++) {
                    com.foglurker.brain.NaughtyOrNice.forgive(p, list, r);
                }
                check(list.spawnLevel == 0 && list.speedLevel == 0 && list.damageLevel == 0 && list.crucifixLevel == 0,
                        "all back to normal");
                check(com.foglurker.brain.NaughtyOrNice.forgive(p, list, r) == null, "and never better than normal");
                for (var w : com.foglurker.brain.NaughtyOrNice.Worse.values()) {
                    check(com.foglurker.brain.NaughtyOrNice.factor(list, w) == 1.0, w + " back at 1x");
                }
                check(list.playedTicks == 0 && list.checks == 1, "the next period starts");
                // Inventory full: at their feet, and they are told so.
                for (int i = 0; i < p.getInventory().items.size(); i++) {
                    p.getInventory().items.set(i, new ItemStack(Items.BEDROCK, 64));
                }
                p.getInventory().offhand.set(0, new ItemStack(Items.BEDROCK, 64));
                SYSTEM_CHAT.clear();
                var box = new net.minecraft.world.phys.AABB(p.blockPosition()).inflate(3);
                int dropped = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, box).size();
                com.foglurker.brain.NaughtyOrNice.givePresent(p, new ItemStack(Items.DIAMOND, 2));
                check(level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, box).size() == dropped + 1,
                        "dropped at their feet");
                said = SYSTEM_CHAT.getOrDefault(p.getGameProfile().getName(), List.of());
                check(said.size() == 1 && said.get(0).getString().contains("inventory was full")
                        && said.get(0).getString().contains("2 × Diamond"), "told it was full: " + said);
                p.getInventory().clearContent();
                for (var e : level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, box)) {
                    e.discard();
                }
                // Neither good nor bad: nothing at all.
                SYSTEM_CHAT.clear();
                check(com.foglurker.brain.NaughtyOrNice.check(p, list, r) == 0, "neither");
                check(SYSTEM_CHAT.getOrDefault(p.getGameProfile().getName(), List.of()).isEmpty() && p.getInventory().isEmpty(),
                        "nothing given, nothing said");
                // Saved with them, and clamped on loading.
                list.spawnLevel = 1;
                list.speedLevel = 2;
                list.crucifixLevel = 1;
                var copy = new com.foglurker.learning.NiceList();
                copy.load(list.save());
                check(copy.spawnLevel == 1 && copy.speedLevel == 2 && copy.crucifixLevel == 1 && copy.snapshot.equals(list.snapshot),
                        "saved and loaded unchanged");
                var bad = list.save();
                bad.putInt("spawn", 99);
                bad.putInt("crucifix", -5);
                copy.load(bad);
                check(copy.spawnLevel == 3 && copy.crucifixLevel == 0, "a hand-edited save is clamped");
                // The period: 40 minutes of play.
                check(com.foglurker.brain.NaughtyOrNice.PERIOD_TICKS == 48000, "every 40 minutes (two in-game days)");
            } finally {
                p.getInventory().clearContent();
                restore.run();
            }
            h.succeed();
        });
    }

    // =================================================================== Christmas batch 5: release polish

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "xmas5a", timeoutTicks = 700)
    public void theSecretChristmasAdvancementsComeOnlyFromWhatHappened(GameTestHelper h) {
        logged(h, () -> {
            signsOn();
            flatten(h, 24);
            MinecraftServer server = h.getLevel().getServer();
            server.setDifficulty(Difficulty.NORMAL, true);
            var A = com.foglurker.world.ModAdvancements.class;
            String[] secret = {com.foglurker.world.ModAdvancements.DIVINE_INTERVENTION, com.foglurker.world.ModAdvancements.MIRACLE,
                    com.foglurker.world.ModAdvancements.ABANDONED, com.foglurker.world.ModAdvancements.AGAINST_ALL_ODDS,
                    com.foglurker.world.ModAdvancements.SILENT_NIGHT, com.foglurker.world.ModAdvancements.HE_WAS_WATCHING};
            // Loaded, hidden, with their names and descriptions.
            com.google.gson.JsonObject lang;
            try (var in = FogLurkerGameTests.class.getResourceAsStream("/assets/foglurker/lang/en_us.json")) {
                lang = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8))
                        .getAsJsonObject();
            } catch (java.io.IOException e) {
                throw new IllegalStateException(e);
            }
            for (String name : secret) {
                check(A != null && Boolean.TRUE.equals(com.foglurker.world.ModAdvancements.hidden(server, name)), name + " loaded and hidden");
                check(lang.has("advancements.foglurker." + name + ".title") && lang.has("advancements.foglurker." + name + ".description"),
                        name + " has its name and description");
            }
            ServerPlayer saved = player(h, 1.5, 1.5);
            ServerPlayer doomed = player(h, 1.5, 14.5);
            ServerPlayer nobody = player(h, 14.5, 1.5);
            kickOtherPlayers(server, saved, doomed, nobody);
            // Nothing for nothing.
            for (String name : secret) {
                check(!com.foglurker.world.ModAdvancements.has(saved, name), name + " is not given for nothing");
            }
            h.runAfterDelay(80, () -> logged(h, () -> {
                FogLurkerEntity a = hunter(h, saved, 6.5, 1.5);
                FogLurkerEntity b = hunter(h, doomed, 6.5, 14.5);
                a.brain().interveneForTests(saved, com.foglurker.brain.DivineIntervention.Outcome.BANISHED);
                b.brain().interveneForTests(doomed, com.foglurker.brain.DivineIntervention.Outcome.ESCAPED);
                check(com.foglurker.world.ModAdvancements.has(saved, com.foglurker.world.ModAdvancements.DIVINE_INTERVENTION)
                        && com.foglurker.world.ModAdvancements.has(doomed, com.foglurker.world.ModAdvancements.DIVINE_INTERVENTION),
                        "the Crucifix answered: Divine Intervention");
                check(!com.foglurker.world.ModAdvancements.has(saved, com.foglurker.world.ModAdvancements.MIRACLE),
                        "not a miracle before it is over");
                for (int i = 0; i < 700 && (a.brain().inIntervention() || b.brain().inIntervention()); i++) {
                    if (a.brain().inIntervention()) {
                        a.brain().stepInterventionForTests(1);
                    }
                    if (b.brain().inIntervention()) {
                        b.brain().stepInterventionForTests(1);
                    }
                }
                check(com.foglurker.world.ModAdvancements.has(saved, com.foglurker.world.ModAdvancements.MIRACLE)
                        && !com.foglurker.world.ModAdvancements.has(saved, com.foglurker.world.ModAdvancements.ABANDONED),
                        "banished: A Christmas Miracle, and only that");
                check(com.foglurker.world.ModAdvancements.has(doomed, com.foglurker.world.ModAdvancements.ABANDONED)
                        && !com.foglurker.world.ModAdvancements.has(doomed, com.foglurker.world.ModAdvancements.MIRACLE),
                        "broke free: God Has Abandoned Us, and only that");
                check(!com.foglurker.world.ModAdvancements.has(doomed, com.foglurker.world.ModAdvancements.AGAINST_ALL_ODDS),
                        "not survived yet");
                // Killing it in its rage is surviving it.
                b.invulnerableTime = 0;
                b.hurt(doomed.damageSources().playerAttack(doomed), 100000F);
                check(com.foglurker.world.ModAdvancements.has(doomed, com.foglurker.world.ModAdvancements.AGAINST_ALL_ODDS),
                        "killed in its rage: Against All Odds");
                // The mysterious bells.
                com.foglurker.brain.WinterOmens.everyoneHasModForTests = true;
                try {
                    com.foglurker.brain.WinterOmens.clearWaitForTests(saved);
                    check(com.foglurker.brain.WinterOmens.bell(saved, RandomSource.create(3)), "a bell");
                } finally {
                    com.foglurker.brain.WinterOmens.everyoneHasModForTests = false;
                }
                check(com.foglurker.world.ModAdvancements.has(saved, com.foglurker.world.ModAdvancements.SILENT_NIGHT), "Silent Night");
                // A prophecy coming true (and nothing for one that was never foretold).
                FogLurkerSavedData data = FogLurkerSavedData.get(server);
                com.foglurker.brain.SignsOmens.cameTrue(nobody, data, com.foglurker.brain.Hauntings.Kind.KNOCK);
                check(!com.foglurker.world.ModAdvancements.has(nobody, com.foglurker.world.ModAdvancements.HE_WAS_WATCHING),
                        "nothing was foretold: nothing");
                data.profile(saved.getUUID()).omens.prophecies.put(com.foglurker.brain.Hauntings.Kind.KNOCK.name(), Long.MAX_VALUE / 2);
                com.foglurker.brain.SignsOmens.cameTrue(saved, data, com.foglurker.brain.Hauntings.Kind.KNOCK);
                check(com.foglurker.world.ModAdvancements.has(saved, com.foglurker.world.ModAdvancements.HE_WAS_WATCHING),
                        "it was written: He Was Watching");
                // Once each, never again (whatever happens again, and after the progress is saved and read back).
                com.foglurker.world.ModAdvancements.award(saved, com.foglurker.world.ModAdvancements.MIRACLE);
                check(com.foglurker.world.ModAdvancements.has(saved, com.foglurker.world.ModAdvancements.MIRACLE), "still had");
                for (String name : secret) {
                    check(!com.foglurker.world.ModAdvancements.has(nobody, name), "the bystander got nothing: " + name);
                }
                LurkerDirector.leaveAlone(saved, 0);
                LurkerDirector.leaveAlone(doomed, 0);
                h.succeed();
            }));
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "xmas5c", timeoutTicks = 20)
    public void theSeasonalTitleScreenFollowsItsSetting(GameTestHelper h) {
        logged(h, () -> {
            var R = com.foglurker.util.SeasonalMenuRule.class;
            check(R != null && com.foglurker.util.SeasonalMenuRule.shows("on", 3) && com.foglurker.util.SeasonalMenuRule.shows("ON ", 12),
                    "on: always, whatever the month");
            check(!com.foglurker.util.SeasonalMenuRule.shows("off", 12), "off: never");
            for (int m = 1; m <= 12; m++) {
                check(com.foglurker.util.SeasonalMenuRule.shows("december", m) == (m == 12), "december: only in December (" + m + ")");
            }
            check(com.foglurker.util.SeasonalMenuRule.shows(null, 5) && com.foglurker.util.SeasonalMenuRule.shows("nonsense", 5),
                    "unreadable: the default (on)");
            check(com.foglurker.util.SeasonalMenuRule.valid("on") && com.foglurker.util.SeasonalMenuRule.valid("December")
                    && !com.foglurker.util.SeasonalMenuRule.valid("maybe") && !com.foglurker.util.SeasonalMenuRule.valid(3),
                    "the setting accepts on, off and december only");
            check("off".equals(com.foglurker.util.SeasonalMenuRule.toggled("on", 1))
                    && "on".equals(com.foglurker.util.SeasonalMenuRule.toggled("off", 1))
                    && "on".equals(com.foglurker.util.SeasonalMenuRule.toggled("december", 6))
                    && "off".equals(com.foglurker.util.SeasonalMenuRule.toggled("december", 12)), "the button switches what is shown");
            h.succeed();
        });
    }

    /** The value of one channel of one bone at its first or last key (0 if the bone has none). */
    private static double[] keyAt(com.google.gson.JsonObject anim, String bone, String channel, boolean last) {
        var b = anim.getAsJsonObject("bones").getAsJsonObject(bone);
        if (b == null || !b.has(channel)) {
            return new double[3];
        }
        var ch = b.get(channel);
        com.google.gson.JsonArray v;
        if (ch.isJsonArray()) {
            v = ch.getAsJsonArray();
        } else {
            var keys = new java.util.ArrayList<>(ch.getAsJsonObject().keySet());
            keys.sort(java.util.Comparator.comparingDouble(Double::parseDouble));
            var k = ch.getAsJsonObject().get(keys.get(last ? keys.size() - 1 : 0));
            v = k.isJsonArray() ? k.getAsJsonArray() : k.getAsJsonObject().getAsJsonArray("vector");
        }
        return new double[]{v.get(0).getAsDouble(), v.get(1).getAsDouble(), v.get(2).getAsDouble()};
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "xmas5b", timeoutTicks = 20)
    public void theNewCrucifixAnimationsJoinTheClipsAroundThem(GameTestHelper h) {
        logged(h, () -> {
            com.google.gson.JsonObject anims;
            try (var in = FogLurkerGameTests.class.getResourceAsStream("/assets/foglurker/rig/big_lurker.animation.json")) {
                anims = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8))
                        .getAsJsonObject().getAsJsonObject("animations");
            } catch (java.io.IOException e) {
                throw new IllegalStateException(e);
            }
            check(anims.size() == 57, "53 clips and the 4 new ones: " + anims.size());
            // name, length, loops, the clip it starts from, the clip it ends on (null: it loops)
            Object[][] want = {{"held_grabbed", 0.8, false, "sky_dread", "held_struggle"},
                    {"held_lift", 2.0, true, null, null},
                    {"enraged_land", 0.9, false, "fall", "enraged_glare"},
                    {"enraged_calm", 1.5, false, "enraged_glare", "idle"}};
            for (Object[] w : want) {
                var a = anims.getAsJsonObject("animation.big_lurker." + w[0]);
                check(a != null, "the big one should have " + w[0]);
                check(Math.abs(a.get("animation_length").getAsDouble() - (double) w[1]) < 1e-6, w[0] + " lasts " + w[1] + " s");
                check(a.getAsJsonObject("bones").size() > 30, w[0] + " moves the whole body");
                check("loop".equals(a.has("loop") ? a.get("loop").getAsString() : "") == (boolean) w[2], w[0] + " loops: " + w[2]);
                // Curves kept: every key is a Catmull-Rom key.
                for (var bone : a.getAsJsonObject("bones").entrySet()) {
                    for (var ch : bone.getValue().getAsJsonObject().entrySet()) {
                        if (ch.getValue().isJsonObject()) {
                            for (var k : ch.getValue().getAsJsonObject().entrySet()) {
                                check(!k.getValue().isJsonObject() || "catmullrom".equals(k.getValue().getAsJsonObject().get("lerp_mode").getAsString()),
                                        w[0] + "/" + bone.getKey() + " has a key that is not Catmull-Rom");
                            }
                        }
                    }
                }
                // It starts and ends exactly on its neighbours' poses: no pop going into it or out of it.
                if (w[3] != null) {
                    var from = anims.getAsJsonObject("animation.big_lurker." + w[3]);
                    var to = anims.getAsJsonObject("animation.big_lurker." + w[4]);
                    for (String bone : a.getAsJsonObject("bones").keySet()) {
                        for (String ch : List.of("rotation", "position")) {
                            double[] s0 = keyAt(a, bone, ch, false), f0 = keyAt(from, bone, ch, false);
                            double[] s1 = keyAt(a, bone, ch, true), t0 = keyAt(to, bone, ch, false);
                            // (a rotation may be written a whole turn apart: the same pose, and the rig blends these
                            // clips the short way round)
                            boolean rot = ch.equals("rotation");
                            for (int i = 0; i < 3; i++) {
                                double d0 = s0[i] - f0[i], d1 = s1[i] - t0[i];
                                if (rot) {
                                    d0 = ((d0 % 360) + 540) % 360 - 180;
                                    d1 = ((d1 % 360) + 540) % 360 - 180;
                                }
                                check(Math.abs(d0) < 0.05, w[0] + " starts on " + w[3] + ": " + bone + " " + ch);
                                check(Math.abs(d1) < 0.05, w[0] + " ends on " + w[4] + ": " + bone + " " + ch);
                            }
                        }
                    }
                }
            }
            h.succeed();
        });
    }

    // =================================================================== Christmas batch 4: atmosphere and aftermath

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "atmos1", timeoutTicks = 200)
    public void candlesOnlyGoOutOnTheirScreen(GameTestHelper h) {
        logged(h, () -> {
            var lit = net.minecraft.world.level.block.Blocks.CANDLE.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT, true)
                    .setValue(net.minecraft.world.level.block.CandleBlock.CANDLES, 3);
            var P = net.minecraft.world.level.block.state.properties.BlockStateProperties.class;
            check(P != null && com.foglurker.util.CandleFlicker.canDim(lit), "a lit candle can go out");
            var out = com.foglurker.util.CandleFlicker.dimmed(lit);
            check(!out.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT)
                    && out.getValue(net.minecraft.world.level.block.CandleBlock.CANDLES) == 3, "out, still three candles");
            check(!com.foglurker.util.CandleFlicker.canDim(out), "an unlit candle is left alone");
            var wet = lit.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED, true);
            check(!com.foglurker.util.CandleFlicker.canDim(wet), "a waterlogged candle is left alone");
            var cake = net.minecraft.world.level.block.Blocks.CANDLE_CAKE.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT, true);
            check(com.foglurker.util.CandleFlicker.canDim(cake), "a candle cake too");
            check(!com.foglurker.util.CandleFlicker.canDim(net.minecraft.world.level.block.Blocks.TORCH.defaultBlockState()),
                    "never anything else");
            // Lit again only if nobody changed it meanwhile: relit, another candle added, broken: left as it is.
            check(com.foglurker.util.CandleFlicker.mayRestore(out, out), "unchanged: lit again");
            check(!com.foglurker.util.CandleFlicker.mayRestore(lit, out), "relit by someone: left alone");
            check(!com.foglurker.util.CandleFlicker.mayRestore(out.setValue(net.minecraft.world.level.block.CandleBlock.CANDLES, 4), out),
                    "a candle added: left alone");
            check(!com.foglurker.util.CandleFlicker.mayRestore(net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), out),
                    "broken: left alone");
            // Bounded, and never a strobe; no flicker at all with flashes off.
            check(com.foglurker.util.CandleFlicker.MAX_OUT <= 8 && com.foglurker.util.CandleFlicker.RADIUS <= 12
                    && com.foglurker.util.CandleFlicker.REST_TICKS >= 20 && com.foglurker.util.CandleFlicker.FLICKER_MIN >= 2,
                    "bounded");
            check(!com.foglurker.util.CandleFlicker.mayFlicker(false) && com.foglurker.util.CandleFlicker.mayFlicker(true),
                    "flashes off: no flicker");
            h.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "atmos2", timeoutTicks = 200)
    public void theWrongReflectionNeedsStillWaterAhead(GameTestHelper h) {
        logged(h, () -> {
            signsOn();
            flatten(h, 24);
            ServerLevel level = h.getLevel();
            MinecraftServer server = level.getServer();
            ServerPlayer p = player(h, 0.5, 0.5);
            ServerPlayer other = player(h, -18.5, -18.5);
            kickOtherPlayers(server, p, other);
            p.setYRot(0F); // (looking along +z)
            p.setYHeadRot(0F);
            other.setYRot(180F);
            RandomSource r = RandomSource.create(17);
            com.foglurker.brain.WaterOmens.openSkyForTests = true;
            var water = net.minecraft.world.level.block.Blocks.WATER.defaultBlockState();
            try {
                level.setDayTime(18000);
                // No water: nothing.
                check(com.foglurker.brain.WaterOmens.spot(p, r) == null, "no water, no reflection");
                // A still pool ahead.
                for (int x = -9; x <= 9; x++) {
                    for (int z = 6; z <= 21; z++) {
                        level.setBlock(h.absolutePos(new net.minecraft.core.BlockPos(x, -1, z)), water, 2);
                    }
                }
                for (int i = 0; i < 20; i++) {
                    long[] s = com.foglurker.brain.WaterOmens.spot(p, r);
                    check(s != null && s.length == 2, "a strip of water ahead");
                    var far = net.minecraft.core.BlockPos.of(s[0]);
                    var near = net.minecraft.core.BlockPos.of(s[1]);
                    check(com.foglurker.brain.WaterOmens.stillSurface(level, far) && com.foglurker.brain.WaterOmens.stillSurface(level, near),
                            "still water at both ends");
                    check(far.distSqr(p.blockPosition()) > near.distSqr(p.blockPosition()), "its feet on the far side");
                    double d = Math.sqrt(far.distSqr(p.blockPosition()));
                    check(d >= 5 && d <= 21, "ahead, not too close: " + d);
                }
                // In daylight, no.
                level.setDayTime(6000);
                com.foglurker.brain.WaterOmens.clearWaitForTests(p);
                check(!com.foglurker.brain.WaterOmens.reflection(p, r), "never in daylight");
                // At night: once, then it waits.
                level.setDayTime(18000);
                // (Entities already near, such as ones a neighbouring test left, are not its doing.)
                var around = new net.minecraft.world.phys.AABB(p.blockPosition()).inflate(30);
                var before = new java.util.HashSet<>(level.getEntitiesOfClass(net.minecraft.world.entity.Entity.class,
                        around, e -> !(e instanceof ServerPlayer)));
                check(com.foglurker.brain.WaterOmens.reflection(p, r), "at night it shows");
                check(!com.foglurker.brain.WaterOmens.reflection(p, r), "not again within its wait");
                // Nothing in the world: no entity, the water unchanged.
                check(level.getEntitiesOfClass(net.minecraft.world.entity.Entity.class,
                        around, e -> !(e instanceof ServerPlayer) && !before.contains(e)).isEmpty(),
                        "no entity was made for it");
                check(level.getBlockState(h.absolutePos(new net.minecraft.core.BlockPos(0, -1, 10))).is(net.minecraft.world.level.block.Blocks.WATER),
                        "the water is untouched");
                // Looking away from water (the other player faces a dry corner): nothing.
                check(com.foglurker.brain.WaterOmens.spot(other, r) == null, "no water where they look");
                // Flowing water is not still water.
                var flowing = net.minecraft.world.level.material.Fluids.FLOWING_WATER.getFlowing(4, false).createLegacyBlock();
                level.setBlock(h.absolutePos(new net.minecraft.core.BlockPos(0, -1, 10)), flowing, 2);
                check(!com.foglurker.brain.WaterOmens.stillSurface(level, h.absolutePos(new net.minecraft.core.BlockPos(0, -1, 10))),
                        "flowing water is not still");
            } finally {
                com.foglurker.brain.WaterOmens.openSkyForTests = false;
                level.setDayTime(6000);
            }
            h.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "atmos3", timeoutTicks = 600)
    public void midnightComesOnceANightToThoseAwake(GameTestHelper h) {
        logged(h, () -> {
            signsOn();
            flatten(h, 24);
            ServerLevel level = h.getLevel();
            MinecraftServer server = level.getServer();
            FogLurkerSavedData data = FogLurkerSavedData.get(server);
            ServerPlayer p = player(h, 0.5, 0.5);
            ServerPlayer asleep = player(h, 6.5, 0.5);
            ServerPlayer hunted = player(h, -6.5, 0.5);
            kickOtherPlayers(server, p, asleep, hunted);
            server.setDifficulty(Difficulty.NORMAL, true);
            // The clock: midnight once a night, never twice, whatever /time does; never a night slept through.
            data.setMidnight(-1, -1);
            check(!com.foglurker.brain.MidnightEvent.due(6000, 100, data), "not at noon");
            check(!com.foglurker.brain.MidnightEvent.due(13000, 200, data), "not at dusk");
            check(com.foglurker.brain.MidnightEvent.due(18000, 1000, data), "midnight");
            check(!com.foglurker.brain.MidnightEvent.due(18300, 1300, data), "not twice in a night");
            check(!com.foglurker.brain.MidnightEvent.due(24000 + 6000, 1300 + 12000, data), "slept through: the next day has none");
            check(com.foglurker.brain.MidnightEvent.due(24000 + 18000, 1000 + 24000, data), "the next midnight");
            check(!com.foglurker.brain.MidnightEvent.due(18000, 1000 + 24000 + 200, data), "/time set back: not again so soon");
            check(!com.foglurker.brain.MidnightEvent.due(48000 + 18000, 1000 + 24000 + 400, data), "/time set on: not again so soon");
            check(com.foglurker.brain.MidnightEvent.due(48000 + 18000, 1000 + 24000 + 13000, data), "half a day of play later: yes");
            // A restart keeps it.
            var again = FogLurkerSavedData.load(data.save(new net.minecraft.nbt.CompoundTag()));
            check(again.midnightNight() == data.midnightNight() && again.midnightAt() == data.midnightAt(), "saved and loaded");
            check(!com.foglurker.brain.MidnightEvent.due(48000 + 18100, 1000 + 24000 + 13100, again), "not again after a restart");
            // Peaceful: nothing.
            data.endGrace();
            data.setRestUntil(0);
            server.setDifficulty(Difficulty.PEACEFUL, true);
            check(com.foglurker.brain.MidnightEvent.start(server, data, RandomSource.create(3)) == 0, "never on Peaceful");
            server.setDifficulty(Difficulty.NORMAL, true);
            // Only the one awake and not being hunted.
            level.setDayTime(18000);
            asleep.startSleeping(asleep.blockPosition());
            FogLurkerEntity l = hunter(h, hunted, -12.5, 0.5);
            check(com.foglurker.brain.MidnightEvent.eligible(p) && !com.foglurker.brain.MidnightEvent.eligible(asleep)
                    && !com.foglurker.brain.MidnightEvent.eligible(hunted), "awake and free only");
            int n = com.foglurker.brain.MidnightEvent.start(server, data, RandomSource.create(5));
            check(n == 1, "it came to one: " + n);
            h.runAfterDelay(com.foglurker.brain.MidnightEvent.AFTER[1] + 20, () -> logged(h, () -> {
                var got = com.foglurker.brain.MidnightEvent.gotForTests(p.getUUID());
                check(!got.isEmpty() && got.size() <= 2 && got.stream().distinct().count() == got.size(),
                        "a few omens together, never the same twice: " + got);
                check(got.stream().allMatch(k -> com.foglurker.brain.MidnightEvent.omens().contains(k)),
                        "from the midnight set: " + got);
                check(com.foglurker.brain.MidnightEvent.gotForTests(asleep.getUUID()).isEmpty()
                        && com.foglurker.brain.MidnightEvent.gotForTests(hunted.getUUID()).isEmpty(), "nothing for the others");
                asleep.stopSleeping();
                l.discard();
                level.setDayTime(6000);
                h.succeed();
            }));
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "atmos4", timeoutTicks = 700)
    public void theAftermathFollowsEachPlayersOwnOutcome(GameTestHelper h) {
        logged(h, () -> {
            flatten(h, 24);
            MinecraftServer server = h.getLevel().getServer();
            server.setDifficulty(Difficulty.NORMAL, true);
            ServerPlayer saved = player(h, 1.5, 1.5);
            ServerPlayer doomed = player(h, 1.5, 14.5);
            ServerPlayer bystander = player(h, 14.5, 1.5);
            kickOtherPlayers(server, saved, doomed, bystander);
            com.foglurker.brain.Aftermath.clearForTests();
            h.runAfterDelay(80, () -> logged(h, () -> { // (after the 3 s a new player cannot be hurt)
                // Two scenes at once: each player gets their own aftermath, the bystander none.
                FogLurkerEntity a = hunter(h, saved, 6.5, 1.5);
                FogLurkerEntity b = hunter(h, doomed, 6.5, 14.5);
                a.brain().interveneForTests(saved, com.foglurker.brain.DivineIntervention.Outcome.BANISHED);
                b.brain().interveneForTests(doomed, com.foglurker.brain.DivineIntervention.Outcome.ESCAPED);
                check(com.foglurker.brain.Aftermath.lastSentForTests(saved.getUUID()) == -1, "nothing before the end");
                for (int i = 0; i < 700 && (a.brain().inIntervention() || b.brain().inIntervention()); i++) {
                    if (a.brain().inIntervention()) {
                        a.brain().stepInterventionForTests(1);
                    }
                    if (b.brain().inIntervention()) {
                        b.brain().stepInterventionForTests(1);
                    }
                }
                check(com.foglurker.brain.Aftermath.lastSentForTests(saved.getUUID()) == com.foglurker.network.OmenPacket.DIVINE,
                        "banished: the golden aftermath");
                check(com.foglurker.brain.Aftermath.lastSentForTests(doomed.getUUID()) == com.foglurker.network.OmenPacket.FAILED,
                        "broke free: the dark aftermath");
                check(com.foglurker.brain.Aftermath.lastSentForTests(bystander.getUUID()) == -1, "nothing for anyone else");
                // Gone before it ends: nothing is sent to them.
                server.getPlayerList().remove(bystander);
                com.foglurker.brain.Aftermath.divine(bystander);
                check(com.foglurker.brain.Aftermath.lastSentForTests(bystander.getUUID()) == -1, "nothing for someone who left");
                // How it mixes (util/AftermathMix): the chase's own fog is never made thicker or thinner...
                var M = com.foglurker.util.AftermathMix.class;
                check(M != null && com.foglurker.util.AftermathMix.fog(0.9F, 0.3F, 0F, 1F) == 0.9F, "the chase fog stays as it is");
                // ...it broke free: a floor, never more, so the way out stays visible.
                check(com.foglurker.util.AftermathMix.fog(0.1F, 0.2F, 0F, 1F) == com.foglurker.util.AftermathMix.FAILED_FOG, "a floor");
                check(com.foglurker.util.FogCurve.far(com.foglurker.util.AftermathMix.FAILED_FOG, 192F) >= 40F
                        && com.foglurker.util.FogCurve.far(com.foglurker.util.AftermathMix.FAILED_FOG, 32F) >= 14F,
                        "still 40+ blocks of view (14+ at 2 chunks): " + com.foglurker.util.FogCurve.far(0.45F, 192F));
                // ...banished: the mod's fog cleared, the winter fog too; ignored while it broke free (danger first).
                check(Math.abs(com.foglurker.util.AftermathMix.fog(0F, 0.5F, 1F, 0F) - 0.1F) < 1e-6, "cleared");
                check(Math.abs(com.foglurker.util.AftermathMix.winter(0.4F, 1F, 0F) - 0.08F) < 1e-6
                        && com.foglurker.util.AftermathMix.winter(0.4F, 1F, 1F) == 0.4F, "winter cleared, not while it broke free");
                check(com.foglurker.util.AftermathMix.fog(0.2F, 0F, 1F, 1F) == com.foglurker.util.AftermathMix.FAILED_FOG,
                        "both at once: the danger wins");
                // ...the colour: darker when it broke free, golden only under open sky.
                check(com.foglurker.util.AftermathMix.brightness(0F) == 1F && com.foglurker.util.AftermathMix.brightness(1F) < 0.6F
                        && com.foglurker.util.AftermathMix.brightness(1F) > 0.5F, "darker, never black");
                check(com.foglurker.util.AftermathMix.gold(1F, 0F, false) == 0F && com.foglurker.util.AftermathMix.gold(1F, 0F, true) > 0F,
                        "under a roof: no golden sky");
                // ...and it blends in and out: never a jump, nothing left at the end.
                int total = com.foglurker.brain.Aftermath.DIVINE_TICKS;
                float prev = 0F;
                for (int t = 0; t <= com.foglurker.util.AftermathMix.FADE_IN; t++) {
                    float v = com.foglurker.util.AftermathMix.blend(t, total);
                    check(v >= prev && v - prev <= 0.05F, "fades in smoothly");
                    prev = v;
                }
                check(com.foglurker.util.AftermathMix.blend(total / 2, total) == 1F && com.foglurker.util.AftermathMix.blend(total, total) == 0F
                        && com.foglurker.util.AftermathMix.blend(-1, total) == 0F, "holds, then nothing left");
                check(com.foglurker.util.AftermathMix.fog(Float.NaN, Float.NaN, Float.NaN, Float.NaN) == 0F, "never NaN");
                LurkerDirector.leaveAlone(saved, 0);
                b.discard();
                h.succeed();
            }));
        });
    }

    // =================================================================== Santa is FURIOUS

    private static com.foglurker.learning.NiceList nice(ServerPlayer p) {
        return FogLurkerSavedData.get(p.server).profile(p.getUUID()).omens.nice;
    }

    /** A fresh one of these, killed here by {@code src}. @return it died */
    private static boolean killWith(GameTestHelper h, net.minecraft.world.entity.EntityType<? extends net.minecraft.world.entity.LivingEntity> type,
            net.minecraft.world.damagesource.DamageSource src) {
        var e = type.create(h.getLevel());
        check(e != null, "could not make " + type);
        Vec3 at = h.absoluteVec(new Vec3(4.5, 0, 4.5));
        e.moveTo(at.x, at.y, at.z, 0F, 0F);
        h.getLevel().addFreshEntity(e);
        e.invulnerableTime = 0;
        e.hurt(src, 100000F);
        boolean dead = e.isDeadOrDying();
        e.discard();
        // (Its drops and experience go too: later tests look for anything left in the world.)
        for (var left : h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.Entity.class, e.getBoundingBox().inflate(8),
                x -> x instanceof net.minecraft.world.entity.item.ItemEntity || x instanceof net.minecraft.world.entity.ExperienceOrb)) {
            left.discard();
        }
        return dead;
    }

    private static List<String> said(ServerPlayer p) {
        List<String> out = new ArrayList<>();
        for (var c : SYSTEM_CHAT.getOrDefault(p.getGameProfile().getName(), List.of())) {
            out.add(c.getString());
        }
        return out;
    }

    private static final String WARNING = "WARNING:\nyouve been VERY bad.\nafter killing 25 innocent animals.\nsanta will not forgive you.\nnor will the FogLurker.";
    private static final String FURIOUS = "santa is FURIOUS!\n\neven the FogLurker is impressed.";
    private static final String FORGIVEN = "Santa has forgiven you.\nBut he hasn't forgotten.\nYour punishment has ended. Your consequences remain.";
    private static final String VICTORY = "Santa acknowledges your victory.\n+10 Nice points.\nYour next qualifying killstreak will be judged more harshly for one Minecraft day.";

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "santa3", timeoutTicks = 200)
    public void santaCountsEveryDeedOnOneSlider(GameTestHelper h) {
        logged(h, () -> {
            signsOn();
            flatten(h, 24);
            MinecraftServer server = h.getLevel().getServer();
            ServerLevel level = h.getLevel();
            ServerPlayer p = player(h, 0.5, 0.5);
            kickOtherPlayers(server, p);
            var list = nice(p);
            list.points = 0;
            list.streak = 0;
            RandomSource r = RandomSource.create(5);
            var hit = p.damageSources().playerAttack(p);
            SYSTEM_CHAT.clear();
            check(com.foglurker.brain.NaughtyOrNice.STREAK_GAP_TICKS == 1200, "a killstreak's timer is one minute");
            // The owner's points, one deed at a time (one slider: nice above 0, naughty below).
            check(killWith(h, net.minecraft.world.entity.EntityType.ZOMBIE, hit) && list.points == 2, "an aggressive mob: +2: " + list.points);
            killWith(h, net.minecraft.world.entity.EntityType.CREEPER, hit);
            check(list.points == 4 && list.streak == 0, "another: +2, and monsters are no killstreak: " + list.points);
            SYSTEM_CHAT.clear(); // (the first monster earns Minecraft's Monster Hunter advancement: that message aside)
            killWith(h, net.minecraft.world.entity.EntityType.COW, hit);
            check(list.points == 2 && list.streak == 1, "a passive mob: -2: " + list.points);
            killWith(h, net.minecraft.world.entity.EntityType.IRON_GOLEM, hit);
            check(list.points == -3 && list.streak == 2, "an iron golem: -5, the nice points used up first: " + list.points);
            check(com.foglurker.brain.NaughtyOrNice.nicePoints(list) == 0 && com.foglurker.brain.NaughtyOrNice.naughtyPoints(list) == 3, "never both: 0 nice, 3 naughty");
            killWith(h, net.minecraft.world.entity.EntityType.VILLAGER, hit);
            check(list.points == -8 && list.streak == 3, "a villager: -5: " + list.points);
            // Deaths that were not their kill: nothing.
            killWith(h, net.minecraft.world.entity.EntityType.COW, level.damageSources().fall());
            killWith(h, net.minecraft.world.entity.EntityType.COW, level.damageSources().lava());
            check(list.points == -8 && list.streak == 3, "falls and lava count nothing");
            // Crops (broken the way a player breaks them): grown +2, torn up unripe -2. Farmland jumped on: -2.
            var crop = h.absolutePos(new net.minecraft.core.BlockPos(6, 0, 6));
            level.setBlockAndUpdate(crop.below(), net.minecraft.world.level.block.Blocks.FARMLAND.defaultBlockState());
            level.setBlockAndUpdate(crop, net.minecraft.world.level.block.Blocks.WHEAT.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.CropBlock.AGE, 7));
            check(p.gameMode.destroyBlock(crop) && list.points == -6, "a grown crop harvested: +2: " + list.points);
            level.setBlockAndUpdate(crop, net.minecraft.world.level.block.Blocks.WHEAT.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.CropBlock.AGE, 3));
            check(p.gameMode.destroyBlock(crop) && list.points == -8, "an unripe crop torn up: -2: " + list.points);
            level.setBlockAndUpdate(crop, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            var soil = level.getBlockState(crop.below());
            check(soil.is(net.minecraft.world.level.block.Blocks.FARMLAND), "farmland");
            soil.getBlock().fallOn(level, soil, crop.below(), p, 10F);
            check(level.getBlockState(crop.below()).is(net.minecraft.world.level.block.Blocks.DIRT) && list.points == -10,
                    "farmland trampled: -2: " + list.points);
            check(said(p).isEmpty(), "nothing said yet: " + said(p));
            // The 5th bad kill within a minute of the last: a killstreak, and they are told (once).
            list.clock += com.foglurker.brain.NaughtyOrNice.STREAK_GAP_TICKS;
            killWith(h, net.minecraft.world.entity.EntityType.COW, hit);
            check(list.streak == 4 && said(p).isEmpty(), "4 bad kills: no killstreak yet");
            killWith(h, net.minecraft.world.entity.EntityType.PIG, hit);
            check(list.streak == 5 && said(p).equals(List.of(com.foglurker.brain.NaughtyOrNice.STREAK_MESSAGE)), "the killstreak message: " + said(p));
            killWith(h, net.minecraft.world.entity.EntityType.SHEEP, hit);
            check(list.streak == 6 && said(p).size() == 1 && list.points == -16, "told once: " + said(p));
            // A minute with no bad kill (on their play clock): it ends, and they are told what it cost them.
            list.streakLastAt = list.clock - com.foglurker.brain.NaughtyOrNice.STREAK_GAP_TICKS;
            long clock = list.clock;
            com.foglurker.brain.NaughtyOrNice.tickSecond(server, FogLurkerSavedData.get(server));
            check(list.clock == clock + 20 && list.streak == 0, "ended by the clock");
            String summary = "You've lost: 4 nice points now: 0 and gained 16 naughty points now: 16\ncurrently: 0 nice points and 16 naughty points";
            check(said(p).equals(List.of(com.foglurker.brain.NaughtyOrNice.STREAK_MESSAGE, summary)), "the summary: " + said(p));
            // Fewer than 5 is no killstreak: it ends without a word.
            SYSTEM_CHAT.clear();
            for (int i = 0; i < 4; i++) {
                killWith(h, net.minecraft.world.entity.EntityType.CHICKEN, hit);
            }
            list.clock += com.foglurker.brain.NaughtyOrNice.STREAK_GAP_TICKS + 1;
            com.foglurker.brain.NaughtyOrNice.tickSecond(server, FogLurkerSavedData.get(server));
            check(list.streak == 0 && said(p).isEmpty() && list.points == -24, "4 kills: no killstreak, no summary: " + said(p));
            // Their points, asked for.
            SYSTEM_CHAT.clear();
            server.getCommands().performPrefixedCommand(p.createCommandSourceStack(), "foglurker points");
            check(said(p).equals(List.of("You currently have 24 naughty points and 0 nice points")), "/foglurker points: " + said(p));
            list.points = 52;
            check(com.foglurker.brain.NaughtyOrNice.pointsLine(p).getString().equals("You currently have 0 naughty points and 52 nice points"), "nice");
            list.points = -24;
            // At the next look the points they lost make them naughty: one step.
            com.foglurker.brain.NaughtyOrNice.takeSnapshot(p, list);
            list.lookFrom = 0;
            list.spawnLevel = list.speedLevel = list.damageLevel = list.crucifixLevel = 0;
            check(com.foglurker.brain.NaughtyOrNice.check(p, list, r) == -1, "losing points is naughty");
            check(list.spawnLevel + list.speedLevel + list.damageLevel + list.crucifixLevel == 1 && list.lookFrom == list.points,
                    "one step worse, and the next look starts from here");
            check(!list.furious, "not furious for that");
            h.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "santa4", timeoutTicks = 200)
    public void santaWarnsThenIsFurious(GameTestHelper h) {
        logged(h, () -> {
            signsOn();
            flatten(h, 24);
            MinecraftServer server = h.getLevel().getServer();
            ServerPlayer p = player(h, 0.5, 0.5);
            ServerPlayer v = player(h, 2.5, 0.5);
            ServerPlayer m = player(h, 4.5, 0.5);
            ServerPlayer both = player(h, 6.5, 0.5);
            ServerPlayer good = player(h, 8.5, 0.5);
            kickOtherPlayers(server, p, v, m, both, good);
            var c = com.foglurker.config.FogLurkerConfig.COMMON;
            RandomSource r = RandomSource.create(7);
            SYSTEM_CHAT.clear();
            try {
                check(c.santaWarningPoints.get() == 200 && c.santaFuriousPoints.get() == 250, "the warning at 200, FURIOUS at 250");
                // 199 naughty points: nothing said yet. 200: the owner's warning, once.
                var list = nice(p);
                com.foglurker.brain.NaughtyOrNice.change(p, list, -199);
                check(said(p).isEmpty() && !list.warned, "no warning before 200");
                com.foglurker.brain.NaughtyOrNice.change(p, list, -1);
                check(said(p).equals(List.of(WARNING)) && list.warned, "the warning at 200: " + said(p));
                com.foglurker.brain.NaughtyOrNice.change(p, list, -49);
                check(!list.furious && said(p).size() == 1, "the warning only once, and not furious at 249");
                com.foglurker.brain.NaughtyOrNice.change(p, list, -1);
                check(list.furious && list.everFurious && said(p).equals(List.of(WARNING, FURIOUS)), "FURIOUS at 250: " + said(p));
                check(said(v).isEmpty() && said(good).isEmpty(), "only they are told");
                // One step past both: the warning, then the fury.
                var bl = nice(both);
                com.foglurker.brain.NaughtyOrNice.change(both, bl, -300);
                check(bl.furious && said(both).equals(List.of(WARNING, FURIOUS)), "both, in order: " + said(both));
                // Real kills get there (villagers, at -5, with the lines set low).
                c.santaWarningPoints.set(9);
                c.santaFuriousPoints.set(10);
                var vl = nice(v);
                check(killWith(h, net.minecraft.world.entity.EntityType.VILLAGER, v.damageSources().playerAttack(v)), "villager dies");
                check(vl.points == -5 && !vl.furious && said(v).isEmpty(), "one villager: not yet");
                killWith(h, net.minecraft.world.entity.EntityType.VILLAGER, v.damageSources().playerAttack(v));
                check(vl.points == -10 && vl.furious && said(v).equals(List.of(WARNING, FURIOUS)), "the 2nd villager: " + said(v));
                c.santaWarningPoints.set(200);
                c.santaFuriousPoints.set(250);
                // As bad as it gets, and bad again: FURIOUS (the steps stay at their worst), and at the fury line.
                var ml = nice(m);
                com.foglurker.brain.NaughtyOrNice.takeSnapshot(m, ml);
                ml.lookFrom = ml.points;
                ml.spawnLevel = ml.speedLevel = ml.damageLevel = 3;
                ml.crucifixLevel = 1;
                com.foglurker.brain.NaughtyOrNice.change(m, ml, -2);
                check(com.foglurker.brain.NaughtyOrNice.check(m, ml, r) == -1 && ml.crucifixLevel == 2 && !ml.furious, "not all at the worst yet: one more step, no fury");
                com.foglurker.brain.NaughtyOrNice.change(m, ml, -2);
                check(com.foglurker.brain.NaughtyOrNice.check(m, ml, r) == -1 && ml.furious, "all at the worst and bad again: FURIOUS");
                check(ml.spawnLevel == 3 && ml.speedLevel == 3 && ml.damageLevel == 3 && ml.crucifixLevel == 2, "steps kept");
                check(com.foglurker.brain.NaughtyOrNice.naughtyPoints(ml) == 250, "FURIOUS is at the fury line: " + com.foglurker.brain.NaughtyOrNice.naughtyPoints(ml));
                // Neutral and nice players: nothing.
                var gl = nice(good);
                check(!gl.furious && !gl.everFurious && gl.points == 0, "a neutral player is untouched");
                for (var w : com.foglurker.brain.NaughtyOrNice.Worse.values()) {
                    check(com.foglurker.brain.NaughtyOrNice.factor(good, w) == 1.0, "neutral " + w + " at 1x");
                }
            } finally {
                c.santaWarningPoints.set(200);
                c.santaFuriousPoints.set(250);
            }
            h.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "santa5", timeoutTicks = 300)
    public void santaFuriousIsOnlyForThem(GameTestHelper h) {
        logged(h, () -> {
            signsOn();
            flatten(h, 24);
            MinecraftServer server = h.getLevel().getServer();
            FogLurkerSavedData data = FogLurkerSavedData.get(server);
            LurkerDifficulty before = data.difficulty();
            ServerPlayer p = player(h, 0.5, 0.5);
            ServerPlayer q = player(h, 0.5, 12.5);
            ServerPlayer armoured = player(h, 12.5, 12.5);
            kickOtherPlayers(server, p, q, armoured);
            // (A player who just joined cannot be hurt for 3 seconds.)
            h.runAfterDelay(80, () -> logged(h, () -> {
            var c = com.foglurker.config.FogLurkerConfig.COMMON;
            try {
                data.setDifficulty(LurkerDifficulty.MEDIUM);
                var pl = nice(p);
                pl.speedLevel = 1; // (1.25x, saved)
                pl.damageLevel = 2;
                com.foglurker.brain.NaughtyOrNice.makeFurious(p, pl);
                com.foglurker.brain.NaughtyOrNice.makeFurious(p, pl); // (again: changes nothing)
                check(pl.speedLevel == 1 && pl.damageLevel == 2, "the saved steps are kept apart");
                var N = com.foglurker.brain.NaughtyOrNice.Worse.class;
                // Absolute, not on top of the steps: 3x speed, the crucifix never, no spawn-rate factor.
                check(com.foglurker.brain.NaughtyOrNice.factor(p, com.foglurker.brain.NaughtyOrNice.Worse.SPEED) == 3.0, "3x speed");
                check(com.foglurker.brain.NaughtyOrNice.factor(p, com.foglurker.brain.NaughtyOrNice.Worse.CRUCIFIX) == 0.0, "crucifix 0");
                check(com.foglurker.brain.NaughtyOrNice.stepFactor(pl, com.foglurker.brain.NaughtyOrNice.Worse.SPEED) == 1.25, "1.25x saved");
                for (var w : N.getEnumConstants()) {
                    check(com.foglurker.brain.NaughtyOrNice.factor(q, w) == 1.0, "the neutral one: " + w + " at 1x");
                }
                // Its speed follows who it hunts.
                FogLurkerEntity l = hunter(h, p, 8.5, 0.5);
                var speed = l.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
                double plain = speed.getBaseValue();
                l.brain().naughtySpeed(p);
                check(Math.abs(speed.getValue() - plain * 3) < 1e-6, "3x as fast hunting them: " + speed.getValue() / plain);
                l.brain().naughtySpeed(q);
                check(Math.abs(speed.getValue() - plain) < 1e-6, "normal hunting someone else");
                l.brain().naughtySpeed(p);
                // Always attacks them; the neutral one gets the usual chance.
                var diff = data.difficulty();
                check(LurkerDirector.attackChance(diff, data.profile(p.getUUID()), p) == 1.0, "100% attack");
                check(LurkerDirector.attackChance(diff, data.profile(q.getUUID()), q)
                        == LurkerDirector.attackChance(diff, data.profile(q.getUUID())) * LurkerDirector.fearFactor(q), "usual chance for q");
                for (int i = 0; i < 20; i++) {
                    var enc = LurkerDirector.planForTests(p, RandomSource.create(i));
                    check(enc.willAttack(), "every visit to them attacks");
                }
                // The crucifix: the scene still plays, and always fails for them (never for the neutral one).
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(com.foglurker.registry.ModItems.CRUCIFIX.get()));
                p.setHealth(20F);
                l.doHurtTarget(p);
                check(p.isAlive() && l.brain().inIntervention()
                        && l.brain().interventionOutcomeForTests() == com.foglurker.brain.DivineIntervention.Outcome.ESCAPED,
                        "the crucifix answers, and fails: " + l.brain().interventionOutcomeForTests());
                double qChance = c.crucifixBanishChance.get() * com.foglurker.brain.NaughtyOrNice.factor(q, com.foglurker.brain.NaughtyOrNice.Worse.CRUCIFIX);
                check(qChance == c.crucifixBanishChance.get(), "the neutral one's crucifix as usual");
                l.discard();
                // One hit, whatever they wear (the neutral one in the same armour lives); a Totem still saves.
                var ap = nice(armoured);
                com.foglurker.brain.NaughtyOrNice.makeFurious(armoured, ap);
                for (ServerPlayer w : List.of(armoured, q)) {
                    w.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
                    w.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
                    w.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
                    w.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
                    w.setHealth(20F);
                }
                armoured.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, new ItemStack(Items.TOTEM_OF_UNDYING));
                FogLurkerEntity a = LurkerDirector.spawn(armoured, Disguise.CRAWLER, Boolean.TRUE);
                FogLurkerEntity b = LurkerDirector.spawn(q, Disguise.CRAWLER, Boolean.TRUE);
                check(a != null && b != null, "no spawn");
                a.doHurtTarget(armoured);
                check(armoured.isAlive() && armoured.getOffhandItem().isEmpty(), "a Totem of Undying still saves them");
                b.doHurtTarget(q);
                check(q.isAlive() && q.getHealth() > 1F, "the neutral one in the same armour lives: " + q.getHealth());
                a.discard();
                b.discard();
                FogLurkerEntity a2 = LurkerDirector.spawn(armoured, Disguise.CRAWLER, Boolean.TRUE);
                armoured.invulnerableTime = 0;
                armoured.setHealth(20F);
                a2.doHurtTarget(armoured);
                check(!armoured.isAlive(), "one hit through diamond armour");
                a2.discard();
                // It comes every 7.5 minutes of their play: busy (being hunted) waits a whole interval...
                for (FogLurkerEntity e : LurkerDirector.active()) {
                    e.discard();
                }
                FogLurkerEntity busy = hunter(h, p, 8.5, 0.5);
                pl.nextFuriousSpawnAt = pl.clock;
                com.foglurker.brain.NaughtyOrNice.furiousTick(p, pl);
                check(pl.nextFuriousSpawnAt == pl.clock + 9000 && com.foglurker.brain.NaughtyOrNice.FURIOUS_SPAWN_TICKS == 9000,
                        "hunted already: the next in 7.5 minutes");
                busy.discard();
                // ...the usual limit on how many are out holds...
                List<FogLurkerEntity> fill = new ArrayList<>();
                while (LurkerDirector.active().size() < c.maxConcurrent.get()) {
                    FogLurkerEntity f = LurkerDirector.spawn(q, Disguise.CRAWLER, Boolean.FALSE);
                    check(f != null, "no spawn");
                    fill.add(f);
                }
                pl.nextFuriousSpawnAt = pl.clock;
                int out = LurkerDirector.active().size();
                com.foglurker.brain.NaughtyOrNice.furiousTick(p, pl);
                check(LurkerDirector.active().size() == out && !LurkerDirector.isHunted(p.getUUID())
                        && pl.nextFuriousSpawnAt == pl.clock + 600, "too many out: none comes, it tries again soon");
                fill.forEach(FogLurkerEntity::discard);
                // ...and when it can: one comes for them, and it attacks.
                pl.nextFuriousSpawnAt = pl.clock;
                com.foglurker.brain.NaughtyOrNice.furiousTick(p, pl);
                check(LurkerDirector.isHunted(p.getUUID()) && pl.nextFuriousSpawnAt == pl.clock + 9000, "it came");
                FogLurkerEntity came = LurkerDirector.active().stream().filter(e -> e.brain().targetId().equals(p.getUUID())).findFirst().orElseThrow();
                check(came.brain().encounter().willAttack(), "and it attacks");
                came.discard();
                // Not due yet: nothing. Not for the neutral one, ever.
                pl.nextFuriousSpawnAt = pl.clock + 1;
                com.foglurker.brain.NaughtyOrNice.furiousTick(p, pl);
                check(!LurkerDirector.isHunted(p.getUUID()), "not before its time");
                check(!nice(q).furious && !LurkerDirector.isHunted(q.getUUID()), "nothing for the neutral one");
            } finally {
                data.setDifficulty(before);
                for (FogLurkerEntity e : LurkerDirector.active()) {
                    e.discard();
                }
            }
            h.succeed();
            }));
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "santa6", timeoutTicks = 200)
    public void santaForgivesButNeverForgets(GameTestHelper h) {
        logged(h, () -> {
            signsOn();
            flatten(h, 24);
            MinecraftServer server = h.getLevel().getServer();
            ServerPlayer p = player(h, 0.5, 0.5);
            kickOtherPlayers(server, p);
            RandomSource r = RandomSource.create(9);
            var list = nice(p);
            list.spawnLevel = 1;
            list.speedLevel = 2;
            list.damageLevel = 0;
            list.crucifixLevel = 1;
            com.foglurker.brain.NaughtyOrNice.change(p, list, -250);
            check(list.furious, "FURIOUS");
            com.foglurker.brain.NaughtyOrNice.takeSnapshot(p, list);
            list.lookFrom = list.points;
            // Good deeds while FURIOUS: the points come back up, but no present and nothing gets better. (Each kind of
            // deed their statistics show counts only so much per look: a thousand trades count as eight.)
            Runnable goodLook = () -> {
                p.awardStat(net.minecraft.stats.Stats.RAID_WIN, 2);
                p.awardStat(net.minecraft.stats.Stats.TRADED_WITH_VILLAGER, 1000);
                p.awardStat(net.minecraft.stats.Stats.ANIMALS_BRED, 5);
            };
            goodLook.run();
            check(com.foglurker.brain.NaughtyOrNice.score(p, list) == 33, "33 points: " + com.foglurker.brain.NaughtyOrNice.score(p, list));
            int items = p.getInventory().items.stream().mapToInt(ItemStack::getCount).sum();
            SYSTEM_CHAT.clear();
            check(com.foglurker.brain.NaughtyOrNice.check(p, list, r) == 1 && list.furious && com.foglurker.brain.NaughtyOrNice.naughtyPoints(list) == 217, "still FURIOUS at 217");
            check(p.getInventory().items.stream().mapToInt(ItemStack::getCount).sum() == items, "no present");
            check(list.spawnLevel == 1 && list.speedLevel == 2 && list.damageLevel == 0 && list.crucifixLevel == 1, "nothing better");
            check(said(p).size() == 1 && said(p).get(0).contains("217 naughty points") && said(p).get(0).contains("under 200"),
                    "told how far: " + said(p));
            // Being bad while FURIOUS: still a step worse (saved), never better.
            com.foglurker.brain.NaughtyOrNice.change(p, list, -10);
            check(com.foglurker.brain.NaughtyOrNice.check(p, list, r) == -1 && list.furious, "naughty");
            int steps = list.spawnLevel + list.speedLevel + list.damageLevel + list.crucifixLevel;
            check(steps == 5, "one saved step worse: " + steps);
            int[] saved = {list.spawnLevel, list.speedLevel, list.damageLevel, list.crucifixLevel};
            check(com.foglurker.brain.NaughtyOrNice.factor(p, com.foglurker.brain.NaughtyOrNice.Worse.SPEED) == 3.0, "still 3x");
            // Back under the warning line: forgiven (200 is not under it yet).
            SYSTEM_CHAT.clear();
            com.foglurker.brain.NaughtyOrNice.change(p, list, 27);
            check(list.furious && com.foglurker.brain.NaughtyOrNice.naughtyPoints(list) == 200 && said(p).isEmpty(), "200: still FURIOUS");
            com.foglurker.brain.NaughtyOrNice.change(p, list, 1);
            check(!list.furious && list.everFurious && said(p).equals(List.of(FORGIVEN)), "forgiven at 199: " + said(p));
            check(list.spawnLevel == saved[0] && list.speedLevel == saved[1] && list.damageLevel == saved[2] && list.crucifixLevel == saved[3],
                    "the saved steps, exactly");
            check(com.foglurker.brain.NaughtyOrNice.factor(p, com.foglurker.brain.NaughtyOrNice.Worse.SPEED) == com.foglurker.brain.NaughtyOrNice.STEPS[saved[1]], "speed back to its saved step");
            // But never again a present, nor a step undone.
            com.foglurker.brain.NaughtyOrNice.takeSnapshot(p, list);
            list.lookFrom = list.points;
            goodLook.run();
            items = p.getInventory().items.stream().mapToInt(ItemStack::getCount).sum();
            SYSTEM_CHAT.clear();
            check(com.foglurker.brain.NaughtyOrNice.check(p, list, r) == 1, "good");
            check(p.getInventory().items.stream().mapToInt(ItemStack::getCount).sum() == items, "no present, ever again");
            check(list.spawnLevel == saved[0] && list.speedLevel == saved[1] && list.damageLevel == saved[2] && list.crucifixLevel == saved[3],
                    "no step undone, ever again");
            check(com.foglurker.brain.NaughtyOrNice.forgive(p, list, r) == null, "forgive does nothing now");
            check(said(p).size() == 1 && said(p).get(0).contains("no more presents"), "told: " + said(p));
            // New bad deeds can make him FURIOUS again (the warning first).
            SYSTEM_CHAT.clear();
            com.foglurker.brain.NaughtyOrNice.change(p, list, -(250 - com.foglurker.brain.NaughtyOrNice.naughtyPoints(list)));
            check(list.furious && said(p).equals(List.of(WARNING, FURIOUS)), "FURIOUS again: " + said(p));
            check(list.spawnLevel == saved[0] && list.speedLevel == saved[1], "the saved steps untouched by the new fury");
            h.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "santa7", timeoutTicks = 200)
    public void santaCountsTheFogLurkersDefeat(GameTestHelper h) {
        logged(h, () -> {
            signsOn();
            flatten(h, 24);
            MinecraftServer server = h.getLevel().getServer();
            FogLurkerSavedData data = FogLurkerSavedData.get(server);
            LurkerDifficulty before = data.difficulty();
            ServerPlayer p = player(h, 0.5, 0.5);
            ServerPlayer other = player(h, 0.5, 14.5);
            kickOtherPlayers(server, p, other);
            var list = nice(p);
            list.points = 0;
            try {
                // A killstreak going on is not interrupted by the victory.
                for (int i = 0; i < 3; i++) {
                    com.foglurker.brain.NaughtyOrNice.onBadKill(p, list, -2);
                }
                // The real thing: their killing blow. +10 (not +2 more as a monster), its loot as always.
                data.setDifficulty(LurkerDifficulty.DEATHWISH);
                SYSTEM_CHAT.clear();
                FogLurkerEntity prey = hunter(h, p, 4.5, 4.5);
                prey.invulnerableTime = 0;
                prey.hurt(p.damageSources().playerAttack(p), 100000F);
                check(prey.isDeadOrDying(), "it should die");
                check(list.points == 4 && said(p).stream().filter(VICTORY::equals).count() == 1, "+10, once: " + list.points + " " + said(p));
                check(list.streak == 3, "the killstreak goes on");
                check(list.doubleUntil == list.clock + 24000, "the consequence: the next killstreak judged harder for a day");
                // Never twice for one: a second death call, a duplicate event.
                prey.die(p.damageSources().playerAttack(p));
                check(!com.foglurker.brain.NaughtyOrNice.onLurkerBeaten(p, prey.getUUID()) && list.points == 4, "counted once");
                // Sent away, or killed by something else: nothing.
                FogLurkerEntity gone = hunter(h, p, 8.5, 8.5);
                gone.brain().vanish(false);
                gone.discard();
                FogLurkerEntity burnt = hunter(h, p, 8.5, 2.5);
                burnt.invulnerableTime = 0;
                burnt.hurt(h.getLevel().damageSources().lava(), 100000F);
                check(list.points == 4, "nothing without their killing blow");
                check(nice(other).points == 0, "nothing for anyone else");
                // Short killstreaks do not use it up.
                list.clock += 1201;
                for (int i = 0; i < 4; i++) {
                    com.foglurker.brain.NaughtyOrNice.onBadKill(p, list, -2);
                }
                list.clock += 1201;
                check(list.points == -4 && list.doubleUntil > list.clock, "4 kills: normal, still waiting: " + list.points);
                // The next killstreak of 5: twice as harsh, the first five included.
                int from = list.points;
                for (int i = 0; i < 5; i++) {
                    com.foglurker.brain.NaughtyOrNice.onBadKill(p, list, -2);
                }
                check(list.points == from - 20 && list.doubleUntil == 0, "5 kills: twice as harsh: " + (list.points - from));
                com.foglurker.brain.NaughtyOrNice.onBadKill(p, list, -2);
                check(list.points == from - 24, "the 6th: twice");
                // Its day is up during the killstreak: normal from then.
                list.clock = list.streakDoubleUntil;
                list.streakLastAt = list.clock;
                com.foglurker.brain.NaughtyOrNice.onBadKill(p, list, -2);
                check(list.points == from - 26, "the day is over: normal");
                // The killstreak after: normal (used once).
                list.clock += 1201;
                from = list.points;
                for (int i = 0; i < 5; i++) {
                    com.foglurker.brain.NaughtyOrNice.onBadKill(p, list, -2);
                }
                check(list.points == from - 10, "the next killstreak is normal: " + (list.points - from));
                // A day of play passes with no killstreak: gone. (Their play, not the sky: sleeping changes nothing.)
                list.clock += 1201;
                com.foglurker.brain.NaughtyOrNice.onLurkerBeaten(p, UUID.randomUUID());
                h.getLevel().setDayTime(h.getLevel().getDayTime() + 24000);
                check(list.doubleUntil == list.clock + 24000, "the sky is not the clock");
                list.clock += 24001;
                from = list.points;
                for (int i = 0; i < 5; i++) {
                    com.foglurker.brain.NaughtyOrNice.onBadKill(p, list, -2);
                }
                check(list.points == from - 10, "a day later: normal");
                // Another victory starts the day again, never more than 2x.
                list.clock += 1201;
                com.foglurker.brain.NaughtyOrNice.onLurkerBeaten(p, UUID.randomUUID());
                list.clock += 20000;
                com.foglurker.brain.NaughtyOrNice.onLurkerBeaten(p, UUID.randomUUID());
                check(list.doubleUntil == list.clock + 24000, "refreshed, not added: " + (list.doubleUntil - list.clock));
                from = list.points;
                for (int i = 0; i < 5; i++) {
                    com.foglurker.brain.NaughtyOrNice.onBadKill(p, list, -2);
                }
                check(list.points == from - 20, "2x, never 4x: " + (list.points - from));
            } finally {
                data.setDifficulty(before);
            }
            h.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "santa8", timeoutTicks = 200)
    public void santaFuriousOutlastsSavesDeathsAndTravel(GameTestHelper h) {
        logged(h, () -> {
            signsOn();
            flatten(h, 24);
            MinecraftServer server = h.getLevel().getServer();
            FogLurkerSavedData data = FogLurkerSavedData.get(server);
            ServerPlayer p = player(h, 0.5, 0.5);
            kickOtherPlayers(server, p);
            var list = nice(p);
            list.speedLevel = 1;
            list.clock = 5000;
            for (int i = 0; i < 3; i++) {
                com.foglurker.brain.NaughtyOrNice.onBadKill(p, list, -2);
            }
            com.foglurker.brain.NaughtyOrNice.onLurkerBeaten(p, UUID.randomUUID());
            com.foglurker.brain.NaughtyOrNice.change(p, list, -300);
            check(list.furious, "FURIOUS");
            // A save from before all this loads as nothing new (not FURIOUS, nothing counted).
            var old = list.save();
            for (String k : List.of("points", "lookFrom", "clock", "streak", "streakAt", "streakStart", "streakBase", "streakAnnounced",
                    "streakDoubled", "streakDoubleUntil", "doubleUntil", "warned", "furious", "everFurious", "furiousSpawnAt")) {
                check(old.contains(k), "saved: " + k);
                old.remove(k);
            }
            var fresh = new com.foglurker.learning.NiceList();
            fresh.load(old);
            check(!fresh.furious && !fresh.everFurious && fresh.clock == 0 && fresh.streak == 0 && fresh.points == 0
                    && fresh.speedLevel == 1, "an old save: no points, nothing new, the steps kept");
            // A restart: everything back exactly (through the whole profile).
            var omens = new com.foglurker.learning.OmenNotes();
            omens.load(data.profile(p.getUUID()).omens.save());
            var back = omens.nice;
            check(back.furious && back.everFurious && back.clock == 5000 && back.streak == 3 && back.points == list.points
                    && back.streakStart == list.streakStart && back.doubleUntil == 5000 + 24000 && back.speedLevel == 1
                    && back.nextFuriousSpawnAt == list.nextFuriousSpawnAt, "saved and loaded unchanged");
            // A hand-edited save: FURIOUS means it has been FURIOUS; the points stay in range.
            var edited = list.save();
            edited.putBoolean("everFurious", false);
            edited.putInt("points", Integer.MIN_VALUE);
            fresh.load(edited);
            check(fresh.everFurious && fresh.points == -com.foglurker.learning.NiceList.MAX_POINTS, "clamped");
            // Death: the same list, the same fury. (Before travelling: a player still arriving in a dimension cannot be hurt.)
            p.hurt(h.getLevel().damageSources().fellOutOfWorld(), 100000F);
            check(!p.isAlive(), "dead");
            check(com.foglurker.brain.NaughtyOrNice.furious(p) && list.streak == 3, "FURIOUS after death");
            ServerPlayer again = server.getPlayerList().respawn(p, false, net.minecraft.world.entity.Entity.RemovalReason.KILLED);
            check(com.foglurker.brain.NaughtyOrNice.furious(again)
                    && com.foglurker.brain.NaughtyOrNice.factor(again, com.foglurker.brain.NaughtyOrNice.Worse.SPEED) == 3.0, "and after respawning");
            // Another dimension: still FURIOUS, the spree still on; it does not come to the Nether when overworld-only.
            var nether = server.getLevel(net.minecraft.world.level.Level.NETHER);
            check(nether != null, "no nether");
            again.teleportTo(nether, 0.5, 100, 0.5, 0F, 0F);
            check(com.foglurker.brain.NaughtyOrNice.furious(again) && list.streak == 3, "FURIOUS in the Nether, the killstreak still on");
            if (com.foglurker.config.FogLurkerConfig.COMMON.overworldOnly.get()) {
                check(LurkerDirector.furiousVisit(again) == LurkerDirector.FuriousVisit.NOT_NOW, "not in the Nether");
            }
            long clock = list.clock;
            com.foglurker.brain.NaughtyOrNice.tickSecond(server, data);
            check(list.clock == clock + 20, "their play still counts there");
            Vec3 home = h.absoluteVec(new Vec3(0.5, 0, 0.5));
            again.teleportTo(h.getLevel(), home.x, home.y, home.z, 0F, 0F);
            // Logged out: their clock stops (the spree and the victory's day wait for them).
            clock = list.clock;
            server.getPlayerList().remove(again);
            com.foglurker.brain.NaughtyOrNice.tickSecond(server, data);
            check(list.clock == clock && list.streak == 3 && list.furious, "nothing runs out while they are away");
            // Switched off: no fury at all.
            com.foglurker.config.FogLurkerConfig.COMMON.naughtyOrNice.set(false);
            try {
                check(!com.foglurker.brain.NaughtyOrNice.furious(again), "off: never FURIOUS");
            } finally {
                com.foglurker.config.FogLurkerConfig.COMMON.naughtyOrNice.set(true);
            }
            h.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "santa2", timeoutTicks = 200)
    public void santaMakesItWorseAStepAtATimeForBadDeeds(GameTestHelper h) {
        logged(h, () -> {
            signsOn();
            flatten(h, 24);
            ServerLevel level = h.getLevel();
            MinecraftServer server = level.getServer();
            ServerPlayer p = player(h, 0.5, 0.5);
            kickOtherPlayers(server, p);
            FogLurkerSavedData data = FogLurkerSavedData.get(server);
            Runnable restore = keepProfile(data.profile(p.getUUID()));
            RandomSource r = RandomSource.create(31);
            var list = data.profile(p.getUUID()).omens.nice;
            var c = com.foglurker.config.FogLurkerConfig.COMMON;
            try {
                list.spawnLevel = list.speedLevel = list.damageLevel = list.crucifixLevel = 0;
                com.foglurker.brain.NaughtyOrNice.takeSnapshot(p, list);
                list.lookFrom = list.points;
                check(killWith(h, net.minecraft.world.entity.EntityType.VILLAGER, p.damageSources().playerAttack(p)), "the villager dies");
                p.awardStat(net.minecraft.stats.Stats.TRADED_WITH_VILLAGER, 3);
                check(com.foglurker.brain.NaughtyOrNice.score(p, list) == 3 && list.points - list.lookFrom == -5,
                        "a villager killed (-5) outweighs 3 trades (+3)");
                SYSTEM_CHAT.clear();
                int before = p.getInventory().items.stream().mapToInt(ItemStack::getCount).sum();
                check(com.foglurker.brain.NaughtyOrNice.check(p, list, r) == -1, "naughty");
                check(p.getInventory().items.stream().mapToInt(ItemStack::getCount).sum() == before, "no present");
                int steps = list.spawnLevel + list.speedLevel + list.damageLevel + list.crucifixLevel;
                check(steps == 1, "exactly one thing a step worse");
                var said = SYSTEM_CHAT.getOrDefault(p.getGameProfile().getName(), List.of());
                check(said.size() == 1 && said.get(0).getString().startsWith("Santa didn't like that you've been bad. No present for you.")
                        && (said.get(0).getString().contains("1x → 1.25x") || said.get(0).getString().contains("1x → 0.75x")),
                        "told what got worse, and by how much: " + said);
                // Only one goes up each time, picked among those not yet at the worst: the others are never touched.
                for (int i = 0; i < 50; i++) {
                    list.spawnLevel = 3;
                    list.speedLevel = 3;
                    list.damageLevel = 3;
                    list.crucifixLevel = 0;
                    check(com.foglurker.brain.NaughtyOrNice.punish(p, list, r) == com.foglurker.brain.NaughtyOrNice.Worse.CRUCIFIX
                            && list.crucifixLevel == 1 && list.spawnLevel == 3 && list.speedLevel == 3 && list.damageLevel == 3,
                            "only the one not at its worst can go up");
                    list.spawnLevel = 3;
                    list.speedLevel = 1;
                    list.damageLevel = 3;
                    list.crucifixLevel = 2;
                    check(com.foglurker.brain.NaughtyOrNice.punish(p, list, r) == com.foglurker.brain.NaughtyOrNice.Worse.SPEED
                            && list.speedLevel == 2 && list.spawnLevel == 3 && list.damageLevel == 3 && list.crucifixLevel == 2,
                            "speed was the only one left");
                    list.spawnLevel = 1;
                    list.speedLevel = 0;
                    list.damageLevel = 2;
                    list.crucifixLevel = 1;
                    com.foglurker.brain.NaughtyOrNice.punish(p, list, r);
                    check(list.spawnLevel + list.speedLevel + list.damageLevel + list.crucifixLevel == 5, "exactly one step, never more");
                }
                list.spawnLevel = list.speedLevel = list.damageLevel = list.crucifixLevel = 0;
                // Step by step to the worst: 1x, 1.25x, 1.5x, 2x (the crucifix 1x, 0.75x, 0.5x), then no further.
                for (int i = 0; i < 20; i++) {
                    com.foglurker.brain.NaughtyOrNice.punish(p, list, r);
                }
                check(list.spawnLevel == 3 && list.speedLevel == 3 && list.damageLevel == 3 && list.crucifixLevel == 2, "all at the worst");
                check(com.foglurker.brain.NaughtyOrNice.punish(p, list, r) == null, "it can't get worse");
                for (var w : List.of(com.foglurker.brain.NaughtyOrNice.Worse.SPAWNS, com.foglurker.brain.NaughtyOrNice.Worse.SPEED,
                        com.foglurker.brain.NaughtyOrNice.Worse.DAMAGE)) {
                    check(com.foglurker.brain.NaughtyOrNice.factor(p, w) == 2.0, w + " at 2x");
                }
                check(com.foglurker.brain.NaughtyOrNice.factor(p, com.foglurker.brain.NaughtyOrNice.Worse.CRUCIFIX) == 0.5, "crucifix at 0.5x");
                check(com.foglurker.brain.NaughtyOrNice.x(1.25).equals("1.25x") && com.foglurker.brain.NaughtyOrNice.x(2.0).equals("2x")
                        && com.foglurker.brain.NaughtyOrNice.x(0.5).equals("0.5x"), "written as 1.25x, 2x, 0.5x");
                // What it changes: its speed while it hunts them (and only them).
                FogLurkerEntity l = hunter(h, p, 8.5, 0.5);
                var speed = l.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
                double plain = speed.getBaseValue();
                l.brain().naughtySpeed(p);
                check(Math.abs(speed.getValue() - plain * 2) < 1e-6, "twice as fast hunting them: " + speed.getValue());
                l.brain().naughtySpeed(p);
                check(Math.abs(speed.getValue() - plain * 2) < 1e-6, "the modifier never stacks");
                l.brain().naughtySpeed(null);
                check(Math.abs(speed.getValue() - plain) < 1e-6, "normal speed for anyone else");
                l.discard();
                // How often it comes: a roll's chance goes up with them (never above 1).
                double base = c.spawnChance.get();
                double chance = LurkerDirector.spawnChance(server);
                check(chance <= 1.0 && chance >= base, "the chance only goes up: " + chance);
                if (LurkerDirector.freeCandidates(server).contains(p)) {
                    check(Math.abs(chance - Math.min(1.0, base * 2)) < 1e-9 || LurkerDirector.inHotspotAtNight(p), "2x for them: " + chance);
                }
                // Switched off: nothing worse at all.
                c.naughtyOrNice.set(false);
                check(com.foglurker.brain.NaughtyOrNice.factor(p, com.foglurker.brain.NaughtyOrNice.Worse.DAMAGE) == 1.0
                        && com.foglurker.brain.NaughtyOrNice.factor(p, com.foglurker.brain.NaughtyOrNice.Worse.CRUCIFIX) == 1.0,
                        "off: everything as normal");
                int played = list.playedTicks;
                com.foglurker.brain.NaughtyOrNice.tickSecond(server, data);
                check(list.playedTicks == played, "off: Santa is not counting");
            } finally {
                c.naughtyOrNice.set(true);
                list.spawnLevel = list.speedLevel = list.damageLevel = list.crucifixLevel = 0;
                restore.run();
            }
            h.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "hands", timeoutTicks = 300)
    public void theHandsAreJointedAndTheirFingersReallyClose(GameTestHelper h) {
        logged(h, () -> {
            var bones = com.foglurker.brain.DivineHand.BONES;
            check(bones.size() == 28, "28 parts a hand: " + bones.size());
            java.util.Set<String> names = new java.util.HashSet<>();
            for (var b : bones) {
                check(names.add(b.name()), "two bones called " + b.name());
            }
            for (String n : List.of("sleeve", "cuff", "palm", "index_1", "index_3", "pinky_nail", "thumb_3", "thumb_nail", "middle_knuckle")) {
                check(names.contains(n), "no bone " + n);
            }
            // Open, the fingertips point down; closed, they come round to the palm side (+z) and up.
            var open = com.foglurker.brain.DivineHand.place(com.foglurker.brain.DivineHand.open(16F), 0F, 0F, 0F);
            var fist = com.foglurker.brain.DivineHand.place(com.foglurker.brain.DivineHand.fist(), 0F, 0F, 0F);
            for (String tip : List.of("pinky_3", "ring_3", "middle_3", "index_3")) {
                int i = java.util.stream.IntStream.range(0, bones.size()).filter(k -> bones.get(k).name().equals(tip)).findFirst().orElseThrow();
                var o = open.get(i);
                var f = fist.get(i);
                check(Float.isFinite(f.corner().x()) && Float.isFinite(f.rot().w()), "a finite pose");
                check(f.corner().y() > o.corner().y() + 1.0F, tip + " curls up into the fist");
                check(f.corner().z() > o.corner().z() + 0.5F, tip + " curls towards the palm");
            }
            // The joints hold together: each bone starts where its parent's joint chain puts it, whatever the pose.
            for (var pose : List.of(com.foglurker.brain.DivineHand.open(16F), com.foglurker.brain.DivineHand.fist())) {
                var placed = com.foglurker.brain.DivineHand.place(pose, 12F, 30F, -8F);
                for (int i = 0; i < bones.size(); i++) {
                    var s = placed.get(i).size();
                    check(Math.abs(s.x() - bones.get(i).size().x()) < 1e-5 && Math.abs(s.y() - bones.get(i).size().y()) < 1e-5,
                            "a bone changed size: " + bones.get(i).name());
                    check(Math.abs(placed.get(i).rot().lengthSquared() - 1F) < 1e-4, "a turn that is not a turn: " + bones.get(i).name());
                }
            }
            // The left hand is the mirror image of the right: every box's middle reflected across x.
            var rightHand = com.foglurker.brain.DivineHand.place(com.foglurker.brain.DivineHand.fist(), 10F, 20F, 5F, false);
            var leftHand = com.foglurker.brain.DivineHand.place(com.foglurker.brain.DivineHand.fist(), 10F, 20F, 5F, true);
            for (int i = 0; i < bones.size(); i++) {
                var a = rightHand.get(i);
                var b = leftHand.get(i);
                var ca = a.rot().transform(new org.joml.Vector3f(a.size()).mul(0.5F)).add(a.corner());
                var cb = b.rot().transform(new org.joml.Vector3f(b.size()).mul(0.5F)).add(b.corner());
                check(Math.abs(ca.x() + cb.x()) < 1e-3F && Math.abs(ca.y() - cb.y()) < 1e-3F && Math.abs(ca.z() - cb.z()) < 1e-3F,
                        "the left hand is not the mirror image at " + bones.get(i).name());
            }
            int thumb = java.util.stream.IntStream.range(0, bones.size()).filter(k -> bones.get(k).name().equals("thumb_2")).findFirst().orElseThrow();
            var t0 = com.foglurker.brain.DivineHand.place(com.foglurker.brain.DivineHand.open(16F), 0F, 0F, 0F, true).get(thumb);
            check(t0.rot().transform(new org.joml.Vector3f(t0.size()).mul(0.5F)).add(t0.corner()).x() < 0F, "the left thumb is on the other side");
            // In the scene: every part of both hands is out, and all of it is gone afterwards.
            flatten(h, 24);
            MinecraftServer server = h.getLevel().getServer();
            server.setDifficulty(Difficulty.NORMAL, true);
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(server, p);
            h.runAfterDelay(80, () -> logged(h, () -> {
                FogLurkerEntity l = hunter(h, p, 6.5, 1.5);
                l.brain().interveneUnderSkyForTests(p, com.foglurker.brain.DivineIntervention.Outcome.ESCAPED);
                l.brain().stepInterventionForTests(10);
                check(taggedDisplays(h) == 10 + 2 * bones.size(), "10 clouds and two hands of 28: " + taggedDisplays(h));
                l.brain().stepInterventionForTests(400);
                check(taggedDisplays(h) == 0 && com.foglurker.brain.DivineIntervention.liveParts() == 0, "nothing left behind");
                h.succeed();
            }));
        });
    }

    // ------------------------------------------------------------------ Christmas feature 25: performance, measured

    /** Server tick times (ms) read so far, per scenario. */
    private static final java.util.Map<String, List<Double>> PERF_TICKS = new java.util.LinkedHashMap<>();
    private static final java.util.Map<String, String> PERF_NOTES = new java.util.LinkedHashMap<>();
    private static long perfGcCount;
    private static long perfGcMs;

    /** The last 100 whole server ticks (the game keeps them), added to this scenario's samples. */
    private static void perfWindow(ServerLevel level, String scenario) {
        long[] nanos = perfTickNanos(level.getServer()).clone();
        List<Double> into = PERF_TICKS.computeIfAbsent(scenario, k -> new ArrayList<>());
        for (long n : nanos) {
            into.add(n / 1e6);
        }
        int entities = 0;
        for (var e : level.getAllEntities()) {
            entities++;
        }
        long gcCount = 0;
        long gcMs = 0;
        for (var gc : java.lang.management.ManagementFactory.getGarbageCollectorMXBeans()) {
            gcCount += Math.max(0, gc.getCollectionCount());
            gcMs += Math.max(0, gc.getCollectionTime());
        }
        long heap = java.lang.management.ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed() >> 20;
        PERF_NOTES.put(scenario, "entities " + entities + ", creatures " + LurkerDirector.active().size() + ", heap " + heap
                + " MB, GC +" + (gcCount - perfGcCount) + " (" + (gcMs - perfGcMs) + " ms)");
        perfGcCount = gcCount;
        perfGcMs = gcMs;
    }

    private static long[] perfTickNanos(MinecraftServer server) {
        return server.getTickTimesNanos();
    }

    /** Nearest-rank percentile of sorted values. */
    static double percentile(List<Double> sorted, double p) {
        if (sorted.isEmpty()) {
            return Double.NaN;
        }
        int i = (int) Math.ceil(p / 100.0 * sorted.size()) - 1;
        return sorted.get(Math.max(0, Math.min(sorted.size() - 1, i)));
    }

    /** Keeps each creature chasing from the far side of the field: back to its start when it gets within 8 blocks. */
    private static void keepChasing(GameTestHelper h, java.util.Map<FogLurkerEntity, Vec3> starts) {
        for (var e : starts.entrySet()) {
            FogLurkerEntity l = e.getKey();
            UUID id = l.brain().targetId();
            ServerPlayer t = id == null ? null : h.getLevel().getServer().getPlayerList().getPlayer(id);
            if (!l.isRemoved() && t != null && l.distanceTo(t) < 8) {
                l.teleportTo(e.getValue().x, e.getValue().y, e.getValue().z);
            }
        }
        for (ServerPlayer sp : h.getLevel().getServer().getPlayerList().getPlayers()) {
            if (sp.isAlive()) {
                sp.setHealth(sp.getMaxHealth()); // (a blow that lands anyway changes nothing measured)
            }
        }
    }

    /**
     * Feature 25: whole server ticks measured, the same field and settings each time: idle (one player, nothing
     * else), one creature stalking, one hunting, three players each hunted, the crucifix's scene with its clouds and
     * hands, the enraged chase after it, and idle again (to show drift). 200 ticks each, after 200 ticks of warm-up.
     * The numbers go to the log; the check is only that every scenario was measured and its median stays inside a
     * tick's 50 ms.
     */
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "perf25", timeoutTicks = 2000)
    public void serverTickTimesAreMeasuredForEachScenario(GameTestHelper h) {
        logged(h, () -> {
            PERF_TICKS.clear();
            PERF_NOTES.clear();
            flatten(h, 24);
            MinecraftServer server = h.getLevel().getServer();
            server.setDifficulty(Difficulty.NORMAL, true);
            ServerPlayer p = player(h, -18.5, 1.5);
            kickOtherPlayers(server, p);
            perfWindow(h.getLevel(), "warm-up");
            java.util.Map<FogLurkerEntity, Vec3> chasing = new java.util.HashMap<>();
            h.onEachTick(() -> keepChasing(h, chasing));
            ServerPlayer[] others = new ServerPlayer[2];
            FogLurkerEntity[] one = new FogLurkerEntity[1];
            // (80..280: warm-up, not counted: the first ticks after the field is built carry chunk work and JIT)
            h.runAfterDelay(280, () -> perfWindow(h.getLevel(), "warm-up"));
            // idle: 280..480
            h.runAfterDelay(380, () -> perfWindow(h.getLevel(), "idle"));
            h.runAfterDelay(480, () -> logged(h, () -> {
                perfWindow(h.getLevel(), "idle");
                FogLurkerEntity l = LurkerDirector.spawn(p, Disguise.CRAWLER, Boolean.FALSE);
                check(l != null, "no stalker");
                Vec3 at = h.absoluteVec(new Vec3(18.5, 0, 1.5));
                l.teleportTo(at.x, at.y, at.z);
                one[0] = l;
            }));
            // one stalking: 500..700
            h.runAfterDelay(600, () -> perfWindow(h.getLevel(), "stalking"));
            h.runAfterDelay(700, () -> logged(h, () -> {
                perfWindow(h.getLevel(), "stalking");
                one[0].discard();
                FogLurkerEntity l = hunter(h, p, 18.5, 1.5);
                chasing.put(l, l.position());
            }));
            // one hunting: 720..920
            h.runAfterDelay(820, () -> perfWindow(h.getLevel(), "hunting"));
            h.runAfterDelay(920, () -> logged(h, () -> {
                perfWindow(h.getLevel(), "hunting");
                for (int i = 0; i < 2; i++) {
                    double z = i == 0 ? -12.5 : 14.5;
                    others[i] = player(h, -18.5, z);
                    FogLurkerEntity l = hunter(h, others[i], 18.5, z);
                    chasing.put(l, l.position());
                }
            }));
            // three players, each hunted: 1040..1240 (their 3 s of spawn protection pass first)
            h.runAfterDelay(1140, () -> perfWindow(h.getLevel(), "three hunted"));
            h.runAfterDelay(1240, () -> logged(h, () -> {
                perfWindow(h.getLevel(), "three hunted");
                for (var l : chasing.keySet()) {
                    l.discard();
                }
                chasing.clear();
                for (ServerPlayer o : others) {
                    server.getPlayerList().remove(o);
                }
                FogLurkerEntity l = hunter(h, p, -12.5, 1.5);
                l.brain().interveneUnderSkyForTests(p, com.foglurker.brain.DivineIntervention.Outcome.ESCAPED);
                one[0] = l;
            }));
            // the crucifix's scene (clouds, both hands), escaping: 1240..1440
            h.runAfterDelay(1340, () -> perfWindow(h.getLevel(), "cinematic"));
            h.runAfterDelay(1440, () -> logged(h, () -> {
                perfWindow(h.getLevel(), "cinematic");
                FogLurkerEntity l = one[0];
                l.brain().stepInterventionForTests(400); // (to the end of the scene, if it has not got there)
                check(!l.isRemoved() && l.brain().isEnraged(), "it broke free, enraged");
                Vec3 at = h.absoluteVec(new Vec3(18.5, 0, 1.5));
                l.teleportTo(at.x, at.y, at.z);
                chasing.put(l, l.position());
            }));
            // the enraged chase: 1460..1660
            h.runAfterDelay(1560, () -> perfWindow(h.getLevel(), "enraged chase"));
            h.runAfterDelay(1660, () -> logged(h, () -> {
                perfWindow(h.getLevel(), "enraged chase");
                for (var l : chasing.keySet()) {
                    l.discard();
                }
                chasing.clear();
            }));
            // idle again (to show drift): 1680..1880
            h.runAfterDelay(1780, () -> perfWindow(h.getLevel(), "idle again"));
            h.runAfterDelay(1880, () -> logged(h, () -> {
                perfWindow(h.getLevel(), "idle again");
                PERF_TICKS.remove("warm-up");
                StringBuilder out = new StringBuilder("Server tick times (ms), whole ticks, 200 per scenario:");
                for (var e : PERF_TICKS.entrySet()) {
                    List<Double> sorted = new ArrayList<>(e.getValue());
                    sorted.sort(null);
                    double mean = sorted.stream().mapToDouble(Double::doubleValue).average().orElse(Double.NaN);
                    out.append(String.format(java.util.Locale.ROOT,
                            "%n  PERF server | %-13s | n %d | median %.2f | mean %.2f | p95 %.2f | p99 %.2f | max %.2f | %s",
                            e.getKey(), sorted.size(), percentile(sorted, 50), mean, percentile(sorted, 95),
                            percentile(sorted, 99), sorted.get(sorted.size() - 1), PERF_NOTES.get(e.getKey())));
                    check(sorted.size() == 200, e.getKey() + " measured " + sorted.size() + " ticks");
                    check(percentile(sorted, 50) < 50.0, e.getKey() + ": the median tick is over 50 ms: " + percentile(sorted, 50));
                }
                FogLurkerMod.LOGGER.info(out.toString());
                check(PERF_TICKS.size() == 7, "seven windows: " + PERF_TICKS.keySet());
                for (var l : chasing.keySet()) {
                    l.discard();
                }
                h.succeed();
            }));
        });
    }

    /**
     * Feature 25's one optimisation: the crucifix scene's parts are moved directly instead of through a full NBT save
     * and load of each part. The result must be exactly what the NBT way gave; and it is measured both ways.
     */
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "perf25b", timeoutTicks = 40)
    public void theCrucifixPartsMoveDirectlyExactlyAsTheNbtWayDid(GameTestHelper h) {
        logged(h, () -> {
            ServerLevel level = h.getLevel();
            Vec3 at = h.absoluteVec(new Vec3(1.5, 2, 1.5));
            net.minecraft.world.entity.Display.BlockDisplay a = new net.minecraft.world.entity.Display.BlockDisplay(
                    net.minecraft.world.entity.EntityType.BLOCK_DISPLAY, level);
            net.minecraft.world.entity.Display.BlockDisplay b = new net.minecraft.world.entity.Display.BlockDisplay(
                    net.minecraft.world.entity.EntityType.BLOCK_DISPLAY, level);
            a.setPos(at);
            b.setPos(at);
            level.addFreshEntity(a);
            level.addFreshEntity(b);
            try {
                org.joml.Quaternionf rot = new org.joml.Quaternionf().rotateXYZ(0.3F, 1.1F, -0.4F);
                boolean direct = com.foglurker.brain.DivineIntervention.poseForTests(a, 1.5F, 2.25F, -3F, rot, 0.5F, 1.25F, 2F, false);
                com.foglurker.brain.DivineIntervention.poseForTests(b, 1.5F, 2.25F, -3F, rot, 0.5F, 1.25F, 2F, true);
                check(direct, "the direct way should be in use (the optional mixin applies in the dev game)");
                var ta = a.saveWithoutId(new net.minecraft.nbt.CompoundTag());
                var tb = b.saveWithoutId(new net.minecraft.nbt.CompoundTag());
                for (String key : new String[]{"transformation", "interpolation_duration", "start_interpolation"}) {
                    check(java.util.Objects.equals(ta.get(key), tb.get(key)), key + " differs: " + ta.get(key) + " vs " + tb.get(key));
                }
                check(ta.contains("transformation") && ta.getInt("interpolation_duration") == 2, "posed at all: " + ta);
                // Measured: one scene's worth of moves (66 parts, every 2 ticks for about 10 s = 330 rounds), each way.
                var threads = (com.sun.management.ThreadMXBean) java.lang.management.ManagementFactory.getThreadMXBean();
                long tid = Thread.currentThread().getId();
                long[] nanos = new long[2];
                long[] bytes = new long[2];
                for (int way = 0; way < 2; way++) {
                    boolean byTag = way == 1;
                    for (int warm = 0; warm < 2000; warm++) {
                        com.foglurker.brain.DivineIntervention.poseForTests(byTag ? b : a, warm * 0.001F, 2F, 0F, rot, 1F, 1F, 1F, byTag);
                    }
                    long b0 = threads.getThreadAllocatedBytes(tid);
                    long t0 = System.nanoTime();
                    for (int i = 0; i < 66 * 330; i++) {
                        com.foglurker.brain.DivineIntervention.poseForTests(byTag ? b : a, i * 0.001F, 2F, 0F, rot, 1F, 1F, 1F, byTag);
                    }
                    nanos[way] = System.nanoTime() - t0;
                    bytes[way] = threads.getThreadAllocatedBytes(tid) - b0;
                }
                FogLurkerMod.LOGGER.info("PERF crucifix scene part moves, one scene's worth (21780): direct {} ms, {} MB allocated; "
                                + "NBT {} ms, {} MB allocated", String.format(java.util.Locale.ROOT, "%.1f", nanos[0] / 1e6),
                        String.format(java.util.Locale.ROOT, "%.1f", bytes[0] / 1048576.0), String.format(java.util.Locale.ROOT, "%.1f", nanos[1] / 1e6),
                        String.format(java.util.Locale.ROOT, "%.1f", bytes[1] / 1048576.0));
                check(bytes[0] * 2 < bytes[1], "the direct way should allocate far less: " + bytes[0] + " vs " + bytes[1]);
                h.succeed();
            } finally {
                a.discard();
                b.discard();
            }
        });
    }

    // =================================================================== psychological horror update (17 Dec)

    /** Every new setting of the update back at its default (tests change some). */
    private static void mindOn() {
        var c = com.foglurker.config.FogLurkerConfig.COMMON;
        if (!c.adaptive.get()) {
            c.adaptive.set(true);
        }
        if (!c.disguiseTells.get()) {
            c.disguiseTells.set(true);
        }
        if (!c.hallucinations.get()) {
            c.hallucinations.set(true);
        }
        if (!c.falseMultiplayer.get()) {
            c.falseMultiplayer.set(true);
        }
        if (!c.quietSpells.get()) {
            c.quietSpells.set(true);
        }
        if (!c.impersonateInChat.get()) {
            c.impersonateInChat.set(true);
        }
        if (!c.learnChat.get()) {
            c.learnChat.set(true);
        }
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "mind1", timeoutTicks = 400)
    public void aDisguiseGivesItselfAwayNowAndThen(GameTestHelper h) {
        logged(h, () -> {
            mindOn();
            flatten(h, 24);
            MinecraftServer server = h.getLevel().getServer();
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(server, p);
            h.runAfterDelay(60, () -> logged(h, () -> {
                FogLurkerEntity l = LurkerDirector.spawn(p, Disguise.PLAYER, Boolean.FALSE);
                check(l != null && l.brain() != null, "the copy did not come");
                LurkerBrain b = l.brain();
                // The wrong thing in its hand: something they never hold; put back afterwards.
                var prof = FogLurkerSavedData.get(server).profile(p.getUUID());
                prof.heldItems.put("minecraft:rotten_flesh", 5F); // (they do carry rotten flesh: never that one)
                ItemStack before = l.getMainHandItem().copy();
                check(b.tellForTests("WRONG_ITEM", p), "the wrong item");
                String odd = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(l.getMainHandItem().getItem()).toString();
                check(!l.getMainHandItem().isEmpty() && !prof.heldItems.containsKey(odd), "something they never hold: " + odd);
                b.endTellForTests();
                check(ItemStack.matches(before, l.getMainHandItem()), "its hand is put back: " + l.getMainHandItem());
                // Its head turned further round than a person's can.
                check(b.tellForTests("HEAD_TWIST", p) && Math.abs(l.headTwist) >= 150, "the head twist: " + l.headTwist);
                h.runAfterDelay(2, () -> logged(h, () -> {
                    float diff = Math.abs(net.minecraft.util.Mth.wrapDegrees(l.getYHeadRot() - l.yBodyRot));
                    check(diff >= 140, "its head should be turned right round: " + diff);
                    b.endTellForTests();
                    check(l.headTwist == 0F, "and back");
                    // A flicker of its real shape and its own shadow: flags every game draws; gone again afterwards.
                    check(b.tellForTests("FLICKER", p) && l.getTell() == FogLurkerEntity.TELL_FLICKER, "the flicker");
                    b.endTellForTests();
                    check(b.tellForTests("TRUE_SHADOW", p) && l.getTell() == FogLurkerEntity.TELL_SHADOW, "the true shadow");
                    b.endTellForTests();
                    check(l.getTell() == FogLurkerEntity.TELL_NONE, "no tell left showing");
                    // An old line of theirs: only lines it was allowed to learn.
                    prof.chatSamples.clear();
                    prof.chatSamples.add("brb getting food");
                    prof.chatLearningOff = true;
                    check(!b.tellForTests("OLD_LINE", p), "never a line of someone who opted out");
                    prof.chatLearningOff = false;
                    com.foglurker.config.FogLurkerConfig.COMMON.learnChat.set(false);
                    check(!b.tellForTests("OLD_LINE", p), "never with learnChat off");
                    com.foglurker.config.FogLurkerConfig.COMMON.learnChat.set(true);
                    check(b.tellForTests("OLD_LINE", p), "their own old line, said again");
                    int made = b.tellsMade();
                    b.vanish(true);
                    prof.chatSamples.clear();
                    prof.heldItems.remove("minecraft:rotten_flesh");
                    check(made >= 5, "the tells were counted: " + made);
                    h.succeed();
                }));
            }));
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "mind1b", timeoutTicks = 300)
    public void aTellIsNotUndoneByTheCopyItself(GameTestHelper h) {
        // The copy refreshes what it holds from the real player, mirrors their crouch and has its own habits: none of
        // that may cut a tell short or hide it. And the crouch-spam habit must show (a copy is drawn from its pose).
        // (Every step is scheduled here, at the start: scheduling more steps from inside a step would change the test's
        // own step list while the game goes through it.)
        logged(h, () -> {
            mindOn();
            flatten(h, 24);
            MinecraftServer server = h.getLevel().getServer();
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(server, p);
            var prof = FogLurkerSavedData.get(server).profile(p.getUUID());
            float crouch = prof.crouchSpamRate;
            float jump = prof.jumpRate;
            float swing = prof.idleSwingRate;
            Runnable putBack = () -> {
                prof.crouchSpamRate = crouch;
                prof.jumpRate = jump;
                prof.idleSwingRate = swing;
            };
            FogLurkerEntity[] copy = new FogLurkerEntity[1];
            net.minecraft.world.item.Item[] odd = new net.minecraft.world.item.Item[1];
            boolean[] crouched = {false};
            // (A wrong item shows for at least 100 ticks, a wrong habit for at least 60: the whole window is checked, so a
            // tell ended early by anything else fails the test instead of skipping its checks.)
            for (int i = 0; i <= 150; i++) {
                final int tick = i;
                h.runAfterDelay(60 + i, () -> logged(h, () -> {
                    try {
                        if (tick == 0) {
                            FogLurkerEntity l = LurkerDirector.spawn(p, Disguise.PLAYER, Boolean.FALSE);
                            check(l != null && l.brain() != null, "the copy did not come");
                            copy[0] = l;
                            prof.crouchSpamRate = 0F; // (they never crouch-spam: that is the habit it gets wrong)
                            prof.jumpRate = 1F;
                            prof.idleSwingRate = 1F;
                            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,
                                    new ItemStack(net.minecraft.world.item.Items.STONE_PICKAXE));
                            check(l.brain().tellForTests("WRONG_ITEM", p), "the wrong item");
                            odd[0] = l.getMainHandItem().getItem();
                            return;
                        }
                        FogLurkerEntity l = copy[0];
                        LurkerBrain b = l.brain();
                        if (tick < 100) {
                            check("WRONG_ITEM".equals(b.tellShowingForTests()), "the wrong item should still show at tick " + tick
                                    + " (showing: " + b.tellShowingForTests() + ")");
                            check(l.getMainHandItem().is(odd[0]), "the wrong item was swapped back early (tick " + tick + "): "
                                    + l.getMainHandItem());
                        } else if (tick == 110) {
                            b.endTellForTests();
                            check(b.tellForTests("WRONG_HABIT", p), "the wrong habit");
                        } else if (tick > 110) {
                            check("WRONG_HABIT".equals(b.tellShowingForTests()), "the wrong habit should still show at tick " + tick
                                    + " (showing: " + b.tellShowingForTests() + ")");
                            crouched[0] |= l.getPose() == net.minecraft.world.entity.Pose.CROUCHING;
                        }
                        if (tick == 150) {
                            b.endTellForTests();
                            boolean down = l.getPose() == net.minecraft.world.entity.Pose.CROUCHING;
                            b.vanish(true);
                            putBack.run();
                            check(crouched[0], "the crouch spam should show: the copy crouches (its pose), not only its sneak flag");
                            check(!down, "and it stands up again when the tell ends");
                            h.succeed();
                        }
                    } catch (RuntimeException | AssertionError e) {
                        putBack.run();
                        if (copy[0] != null && copy[0].brain() != null) {
                            copy[0].brain().vanish(true);
                        }
                        throw e;
                    }
                }));
            }
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "worldsetup", timeoutTicks = 120)
    public void aNewWorldWaitsForItsSetup(GameTestHelper h) {
        logged(h, () -> {
            MinecraftServer server = h.getLevel().getServer();
            FogLurkerSavedData data = FogLurkerSavedData.get(server);
            player(h, 1.5, 1.5); // (the mod only runs while someone is on)
            com.foglurker.config.LurkerDifficulty diff = data.difficulty();
            boolean nat = data.naturalSpawning();
            var tell = com.foglurker.config.FogLurkerConfig.COMMON.tellChance;
            int ownTell = tell.get();
            // Every setting on the menu has a name and a tip, none is there twice, and the owner's words are as given.
            com.google.gson.JsonObject lang;
            try (var in = FogLurkerGameTests.class.getResourceAsStream("/assets/foglurker/lang/en_us.json")) {
                check(in != null, "no en_us.json");
                lang = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8))
                        .getAsJsonObject();
            } catch (java.io.IOException e) {
                throw new RuntimeException(e);
            }
            java.util.Set<String> seen = new java.util.HashSet<>();
            for (com.foglurker.world.WorldSetup.Setting s : com.foglurker.world.WorldSetup.settings()) {
                check(seen.add(s.key()), "on the menu twice: " + s.key());
                check(lang.has("foglurker.setup." + s.key()) && lang.has("foglurker.setup." + s.key() + ".tip"), "no name or tip: " + s.key());
                Object v = s.current(); // (the config's own value, unclamped: the default must lie inside the menu's range)
                check(s.kind() == com.foglurker.world.WorldSetup.Kind.BOOL ? v instanceof Boolean
                        : v instanceof Integer i && i >= s.min() && i <= s.max(), "its value fits the menu: " + s.key() + " = " + v);
            }
            String[][] words = {{"foglurker.setup.skip", "SKIP CONFIG"}, {"foglurker.setup.skip.title", "Are you sure?"},
                    {"foglurker.setup.skip.message", "you will have to configure the mod in either the code or with commands"},
                    {"foglurker.setup.skip.cancel", "[CANCEL]"}, {"foglurker.setup.skip.proceed", "[PROCEED]"}};
            for (String[] w : words) {
                check(lang.has(w[0]) && w[1].equals(lang.get(w[0]).getAsString()), "the owner's words for " + w[0]);
            }
            // Every fixed text the two screens use (the pages, the buttons, the key box and its messages).
            java.util.List<String> fixed = new java.util.ArrayList<>(java.util.List.of("title", "subtitle", "accessibility", "done",
                    "difficulty", "difficulty.tip", "naturalSpawning", "naturalSpawning.tip", "key", "key.tip", "key_hint",
                    "key_saved", "key_env", "key_none", "key_bad", "key_failed", "key_busy"));
            for (com.foglurker.world.WorldSetup.Page pg : com.foglurker.world.WorldSetup.Page.values()) {
                fixed.add("page." + pg.name().toLowerCase(java.util.Locale.ROOT));
            }
            for (String k : fixed) {
                check(lang.has("foglurker.setup." + k), "no text for foglurker.setup." + k);
            }
            // Waiting for its setup: nothing of the mod runs (no grace timer, no spawn countdown, no scares).
            com.foglurker.world.WorldSetup.pendingForTests(true);
            long before = LurkerDirector.activeTicksForTests;
            h.runAfterDelay(20, () -> logged(h, () -> {
                try {
                    check(LurkerDirector.activeTicksForTests == before, "the mod ran while the world waited for its setup");
                } finally {
                    com.foglurker.world.WorldSetup.pendingForTests(false);
                }
            }));
            h.runAfterDelay(30, () -> logged(h, () -> {
                check(LurkerDirector.activeTicksForTests > before, "after the setup it runs");
                int mine = ownTell >= 100 ? 99 : ownTell + 1;
                java.util.Map<String, Object> chosen = new java.util.HashMap<>();
                chosen.put("tellChance", mine);
                try {
                    // Done: this world's own values over the config's while it is open; the config's back when it closes.
                    com.foglurker.config.LurkerDifficulty other = diff == com.foglurker.config.LurkerDifficulty.HARD
                            ? com.foglurker.config.LurkerDifficulty.EASY : com.foglurker.config.LurkerDifficulty.HARD;
                    com.foglurker.world.WorldSetup.pendingForTests(true);
                    com.foglurker.world.WorldSetup.finish(server, other, !nat, chosen);
                    check(!com.foglurker.world.WorldSetup.dormant() && !data.setupPending(), "Done starts it");
                    check(tell.get() == mine, "the world's own value is in place: " + tell.get());
                    check(data.setup() != null && data.setup().getInt("tellChance") == mine
                            && data.setup().size() == com.foglurker.world.WorldSetup.settings().size(), "saved with the world");
                    check(data.difficulty() == other && data.naturalSpawning() == !nat, "and its difficulty and natural spawning");
                    check(java.nio.file.Files.isRegularFile(com.foglurker.world.WorldSetup.restoreFileForTests()),
                            "the config's own values are kept aside meanwhile");
                    com.foglurker.world.WorldSetup.restoreForTests();
                    check(tell.get() == ownTell, "the config's own value is back when the world closes: " + tell.get());
                    check(!java.nio.file.Files.exists(com.foglurker.world.WorldSetup.restoreFileForTests()), "and that file is gone");
                    // SKIP CONFIG, PROCEED: it starts with the config file's values.
                    data.setSetupPending(true);
                    com.foglurker.world.WorldSetup.pendingForTests(true);
                    com.foglurker.world.WorldSetup.skip(server);
                    check(!com.foglurker.world.WorldSetup.dormant() && !data.setupPending(), "skipping starts it too");
                    check(tell.get() == ownTell, "with the config file's values: " + tell.get());
                } finally {
                    com.foglurker.world.WorldSetup.restoreForTests();
                    com.foglurker.world.WorldSetup.pendingForTests(false);
                    data.setSetup(null);
                    data.setSetupPending(false);
                    data.setDifficulty(diff);
                    data.setNaturalSpawning(nat);
                }
                h.succeed();
            }));
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "mind2", timeoutTicks = 100)
    public void aQuietSpellWanesKeepsAwayAndReturns(GameTestHelper h) {
        logged(h, () -> {
            mindOn();
            MinecraftServer server = h.getLevel().getServer();
            FogLurkerSavedData data = FogLurkerSavedData.get(server);
            com.foglurker.brain.QuietSpells.stop(data);
            com.foglurker.brain.QuietSpells.jitterForTests = 0;
            try {
                long d = 100;
                check(com.foglurker.brain.QuietSpells.phase(data, d) == com.foglurker.brain.QuietSpells.Phase.NONE, "no spell yet");
                for (long n = 0; n < 12; n++) {
                    check(com.foglurker.brain.QuietSpells.visitTonight(server, data, n) == LurkerDirector.isVisitNight(n),
                            "without jitter or a spell, the every-other-night rhythm: night " + n);
                }
                com.foglurker.brain.QuietSpells.start(server, data, d, 1, 2);
                check(com.foglurker.brain.QuietSpells.phase(data, d) == com.foglurker.brain.QuietSpells.Phase.WANING
                        && com.foglurker.brain.QuietSpells.spawnFactor(data, d) == 0.5
                        && com.foglurker.brain.QuietSpells.hauntingFactor(data, d) == 2.0, "first it comes less");
                for (long q = d + 1; q <= d + 2; q++) {
                    check(com.foglurker.brain.QuietSpells.phase(data, q) == com.foglurker.brain.QuietSpells.Phase.QUIET
                            && com.foglurker.brain.QuietSpells.spawnFactor(data, q) == 0
                            && Double.isInfinite(com.foglurker.brain.QuietSpells.hauntingFactor(data, q))
                            && !com.foglurker.brain.QuietSpells.visitTonight(server, data, q), "then it keeps away: day " + q);
                }
                check(com.foglurker.brain.QuietSpells.phase(data, d + 3) == com.foglurker.brain.QuietSpells.Phase.RETURN
                        && com.foglurker.brain.QuietSpells.visitTonight(server, data, d + 3), "then it returns that night, whatever the rhythm");
                check(com.foglurker.brain.QuietSpells.phase(data, d + 4) == com.foglurker.brain.QuietSpells.Phase.NONE, "and the spell is over");
                // Saved with the world.
                var copy = com.foglurker.brain.QuietSpells.State.load(data.quiet().save());
                check(copy.quietUntil() == d + 3, "the spell is saved: " + copy.quietUntil());
                check(copy.lastDay() == d, "and the day it last looked at, so a restart that day rolls for no new spell: " + copy.lastDay());
                // Switched off: no spell, whatever was planned.
                com.foglurker.config.FogLurkerConfig.COMMON.quietSpells.set(false);
                check(com.foglurker.brain.QuietSpells.phase(data, d + 1) == com.foglurker.brain.QuietSpells.Phase.NONE, "off: no quiet");
                com.foglurker.config.FogLurkerConfig.COMMON.quietSpells.set(true);
                com.foglurker.brain.QuietSpells.stop(data);
                // The jitter: some nights break the rhythm, always the same ones for the same world and night.
                com.foglurker.brain.QuietSpells.jitterForTests = 50;
                int flipped = 0;
                for (long n = 0; n < 60; n++) {
                    boolean a = com.foglurker.brain.QuietSpells.visitTonight(server, data, n);
                    check(a == com.foglurker.brain.QuietSpells.visitTonight(server, data, n), "the same answer for the same night");
                    flipped += a != LurkerDirector.isVisitNight(n) ? 1 : 0;
                }
                check(flipped >= 10 && flipped <= 50, "about half the nights broke the rhythm at 50%: " + flipped);
                // A planned visit counts toward the next spell.
                int v = data.quiet().visitsSince();
                com.foglurker.brain.QuietSpells.noteVisit(data);
                check(data.quiet().visitsSince() == v + 1, "visits are counted");
            } finally {
                com.foglurker.brain.QuietSpells.jitterForTests = -1;
                com.foglurker.brain.QuietSpells.stop(data);
            }
            h.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "mind3", timeoutTicks = 100)
    public void itLearnsHowAndWhereYouGetAway(GameTestHelper h) {
        logged(h, () -> {
            mindOn();
            flatten(h, 8);
            MinecraftServer server = h.getLevel().getServer();
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(server, p);
            var prof = new com.foglurker.learning.PlayerBehaviorProfile();
            check(com.foglurker.brain.Adaptation.extraWait(prof, com.foglurker.brain.Adaptation.WATER, p) == 0, "nothing learned yet");
            com.foglurker.brain.Adaptation.escaped(prof, com.foglurker.brain.Adaptation.WATER, p);
            check(com.foglurker.brain.Adaptation.extraWait(prof, com.foglurker.brain.Adaptation.WATER, null) == 0, "once is not a habit");
            com.foglurker.brain.Adaptation.escaped(prof, com.foglurker.brain.Adaptation.WATER, p);
            check(com.foglurker.brain.Adaptation.extraWait(prof, com.foglurker.brain.Adaptation.WATER, null) == 300, "twice: 15 s longer");
            check(com.foglurker.brain.Adaptation.extraWait(prof, com.foglurker.brain.Adaptation.WARD, null) == 0, "the water is not the ward");
            for (int i = 0; i < 5; i++) {
                com.foglurker.brain.Adaptation.escaped(prof, com.foglurker.brain.Adaptation.WATER, null);
            }
            check(com.foglurker.brain.Adaptation.extraWait(prof, com.foglurker.brain.Adaptation.WATER, null) == 900, "at most 45 s longer");
            // The same place twice: a hiding place. Hiding there, it waits another 20 s, and knows it.
            check(com.foglurker.brain.Adaptation.atHideout(prof, p), "twice in the same place makes a hideout");
            check(com.foglurker.brain.Adaptation.extraWait(prof, com.foglurker.brain.Adaptation.WATER, p) == 1300, "at the hideout: 65 s");
            // Bells: the cooldown grows after the second.
            check(com.foglurker.brain.Adaptation.bellFactor(prof) == 1.0, "no bells yet");
            for (int i = 0; i < 3; i++) {
                com.foglurker.brain.Adaptation.escaped(prof, com.foglurker.brain.Adaptation.BELL, null);
            }
            check(com.foglurker.brain.Adaptation.bellFactor(prof) == 2.0, "three bells: twice as long");
            // Its routine: out mostly in the third sixth of the night.
            check(com.foglurker.brain.Adaptation.plannedNightTime(List.of(prof), net.minecraft.util.RandomSource.create(1)) == -1,
                    "not enough known: the usual random moment");
            prof.nightOut[2] = 200;
            int span = (LurkerDirector.NIGHT_END - LurkerDirector.NIGHT_START) / 6;
            for (int i = 0; i < 20; i++) {
                int at = com.foglurker.brain.Adaptation.plannedNightTime(List.of(prof), net.minecraft.util.RandomSource.create(i));
                check(at >= LurkerDirector.NIGHT_START + 2 * span && at < LurkerDirector.NIGHT_START + 3 * span, "when they are out: " + at);
            }
            // Saved and loaded.
            prof.noteReplyDelay(60);
            var copy = com.foglurker.learning.PlayerBehaviorProfile.load(prof.save());
            check(copy.escapeCount(com.foglurker.brain.Adaptation.WATER) == 7 && copy.hideouts.size() == prof.hideouts.size()
                    && copy.nightOut[2] == 200 && copy.replyDelayTicks == 60F, "everything learned is saved");
            copy.forgetChat();
            check(copy.replyDelayTicks < 0, "how fast they answer is forgotten with their chat");
            // Off: nothing changes.
            com.foglurker.config.FogLurkerConfig.COMMON.adaptive.set(false);
            check(com.foglurker.brain.Adaptation.extraWait(prof, com.foglurker.brain.Adaptation.WATER, p) == 0
                    && com.foglurker.brain.Adaptation.bellFactor(prof) == 1.0
                    && com.foglurker.brain.Adaptation.plannedNightTime(List.of(prof), net.minecraft.util.RandomSource.create(1)) == -1,
                    "adaptive off: none of it");
            com.foglurker.config.FogLurkerConfig.COMMON.adaptive.set(true);
            h.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "mind4", timeoutTicks = 200)
    public void hallucinationsAreOnlyOnTheirScreen(GameTestHelper h) {
        logged(h, () -> {
            mindOn();
            flatten(h, 30);
            MinecraftServer server = h.getLevel().getServer();
            ServerLevel level = h.getLevel();
            ServerPlayer p = player(h, 1.5, 1.5);
            kickOtherPlayers(server, p);
            long time = server.overworld().getDayTime();
            List<com.foglurker.network.OmenPacket> sent = new java.util.concurrent.CopyOnWriteArrayList<>();
            com.foglurker.brain.Visions.sentForTests = sent;
            com.foglurker.brain.Visions.openSkyForTests = true; // (the test room is sealed, deep underground)
            try {
                server.overworld().setDayTime(18000); // (midnight: the dark places a shadow stands in)
                server.overworld().updateSkyBrightness();
                p.setYRot(0F);
                p.setYHeadRot(0F);
                int entities = level.getEntitiesOfClass(net.minecraft.world.entity.Entity.class, p.getBoundingBox().inflate(80)).size();
                var r = net.minecraft.util.RandomSource.create(5);
                for (var k : List.of(com.foglurker.brain.Visions.Kind.SHADOW, com.foglurker.brain.Visions.Kind.ANIMAL,
                        com.foglurker.brain.Visions.Kind.STEPS, com.foglurker.brain.Visions.Kind.SECOND_SHADOW,
                        com.foglurker.brain.Visions.Kind.GLIMPSE)) {
                    check(com.foglurker.brain.Visions.send(p, k, r), k + " should fit an open field at night");
                }
                check(sent.size() == 5, "one vision each: " + sent.size());
                for (var o : sent) {
                    check(o.kind() >= com.foglurker.network.OmenPacket.SHADOW && o.kind() <= com.foglurker.network.OmenPacket.FRIEND,
                            "a hallucination kind: " + o.kind());
                    if (o.positions().length > 0) {
                        var at = net.minecraft.core.BlockPos.of(o.positions()[0]);
                        double d = Math.sqrt(at.distSqr(p.blockPosition()));
                        check(d >= 10 && d <= 30, "where they can see it, not on top of them: " + d);
                    }
                }
                // Nothing in the world: no entity, nothing hurt.
                check(level.getEntitiesOfClass(net.minecraft.world.entity.Entity.class, p.getBoundingBox().inflate(80)).size() == entities,
                        "no entity was made for any of them");
                check(p.getHealth() == p.getMaxHealth(), "nobody is hurt");
                // One at a time: not again within three minutes.
                sent.clear();
                com.foglurker.brain.Visions.reset();
                check(com.foglurker.brain.Visions.hallucinate(p, r), "a hallucination comes");
                check(!com.foglurker.brain.Visions.hallucinate(p, r), "but not two in a row");
                // Off on the server: none.
                com.foglurker.brain.Visions.reset();
                com.foglurker.config.FogLurkerConfig.COMMON.hallucinations.set(false);
                check(!com.foglurker.brain.Visions.hallucinate(p, r), "hallucinations off: none");
                com.foglurker.config.FogLurkerConfig.COMMON.hallucinations.set(true);
            } finally {
                com.foglurker.brain.Visions.sentForTests = null;
                com.foglurker.brain.Visions.openSkyForTests = false;
                com.foglurker.brain.Visions.reset();
                server.overworld().setDayTime(time);
                server.overworld().updateSkyBrightness();
            }
            h.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "mind5", timeoutTicks = 1200)
    public void falseFriendsTalkOnlyToTheOneHaunted(GameTestHelper h) {
        logged(h, () -> {
            mindOn();
            flatten(h, 30);
            MinecraftServer server = h.getLevel().getServer();
            ServerPlayer p = player(h, 1.5, 1.5);
            ServerPlayer other = player(h, -20.5, -20.5);
            kickOtherPlayers(server, p, other);
            FogLurkerSavedData data = FogLurkerSavedData.get(server);
            // Two friends who play here but are away, and one who opted out.
            java.util.UUID a = java.util.UUID.randomUUID();
            java.util.UUID b = java.util.UUID.randomUUID();
            java.util.UUID out = java.util.UUID.randomUUID();
            for (var e : java.util.Map.of(a, "Wren_A", b, "Moss_B", out, "Kept_Out").entrySet()) {
                var prof = data.profile(e.getKey());
                prof.lastKnownName = e.getValue();
                prof.lastSeenMillis = System.currentTimeMillis();
            }
            data.profile(out).chatLearningOff = true;
            Runnable gone = () -> { // (made up for this test: long gone afterwards, so no other test ever names them)
                for (var id : List.of(a, b, out)) {
                    data.profile(id).lastSeenMillis = 1;
                }
            };
            try {
                SYSTEM_CHAT.clear();
                var r = net.minecraft.util.RandomSource.create(3);
                com.foglurker.brain.Visions.reset();
                boolean any = false;
                for (int i = 0; i < 20 && !any; i++) {
                    com.foglurker.brain.Visions.reset();
                    any = com.foglurker.brain.Visions.falseMultiplayer(p, data, r);
                }
                check(any, "a false multiplayer event started");
                h.runAfterDelay(950, () -> logged(h, () -> {
                    var mine = SYSTEM_CHAT.getOrDefault(p.getGameProfile().getName(), List.of());
                    String all = mine.stream().map(net.minecraft.network.chat.Component::getString).reduce("", (x, y) -> x + "\n" + y);
                    check(!all.contains("Kept_Out"), "never someone who opted out: " + all);
                    check(SYSTEM_CHAT.getOrDefault(other.getGameProfile().getName(), List.of()).isEmpty(), "nobody else saw it");
                    // Everyone who "joined" also "left".
                    for (String n : List.of("Wren_A", "Moss_B")) {
                        long joined = mine.stream().filter(c -> c.getString().equals(n + " joined the game")).count();
                        long left = mine.stream().filter(c -> c.getString().equals(n + " left the game")).count();
                        check(joined == left, n + " joined " + joined + " times and left " + left + ": " + all);
                    }
                    // Off: none.
                    com.foglurker.brain.Visions.reset();
                    com.foglurker.config.FogLurkerConfig.COMMON.falseMultiplayer.set(false);
                    check(!com.foglurker.brain.Visions.falseMultiplayer(p, data, r), "off: none");
                    com.foglurker.config.FogLurkerConfig.COMMON.falseMultiplayer.set(true);
                    gone.run();
                    h.succeed();
                }));
            } catch (RuntimeException e) {
                gone.run();
                throw e;
            }
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "mind6", timeoutTicks = 100)
    public void theStoryPlacesAreRareAndCanBeSwitchedOff(GameTestHelper h) {
        logged(h, () -> {
            MinecraftServer server = h.getLevel().getServer();
            var templates = server.getStructureManager();
            for (String n : com.foglurker.world.FogStructures.STORY) {
                var t = templates.get(fid(n));
                check(t.isPresent() && t.get().getSize().getX() > 0, "template " + n + " did not load");
                var reg = server.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE);
                var s = reg.get(fid(n));
                check(s instanceof com.foglurker.world.DryLandStructure d && d.story(), n + " is a story place (off with storytelling)");
            }
            // The shelter's chest holds a journal: one of the two, always.
            var shelter = server.reloadableRegistries().getLootTable(net.minecraft.resources.ResourceKey.create(
                    net.minecraft.core.registries.Registries.LOOT_TABLE, fid("chests/abandoned_shelter")));
            for (int i = 0; i < 20; i++) {
                var ctx = new net.minecraft.world.level.storage.loot.LootParams.Builder(h.getLevel())
                        .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, Vec3.ZERO)
                        .create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.CHEST);
                var items = shelter.getRandomItems(ctx, i);
                var book = items.stream().filter(s -> s.is(net.minecraft.world.item.Items.WRITTEN_BOOK)).findFirst().orElse(ItemStack.EMPTY);
                var content = book.get(net.minecraft.core.component.DataComponents.WRITTEN_BOOK_CONTENT);
                String title = content == null ? "" : content.title().raw();
                check(title.equals("Field Journal") || title.equals("Torn Pages"), "a journal in the shelter's chest: " + title);
            }
            // The sighting post's signs say what they should (waxed, so they stay that way).
            var post = templates.get(fid("sighting_post")).orElseThrow().save(new net.minecraft.nbt.CompoundTag()).toString();
            check(post.contains("IT WAS HERE") && post.contains("SEEN:") && post.contains("is_waxed:1b"), "the post's signs: " + post.length());
            // The set is rare: further apart than the wilderness camps.
            var sets = server.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE_SET);
            var story = sets.get(fid("storytelling"));
            check(story != null && story.placement() instanceof net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement rs
                    && rs.spacing() >= 32, "the storytelling places are spread far apart");
            h.succeed();
        });
    }
}
