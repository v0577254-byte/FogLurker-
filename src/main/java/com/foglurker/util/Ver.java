package com.foglurker.util;

import com.foglurker.network.ModNetwork;
import com.foglurker.network.OmenPacket;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The few calls the 2.3.0 hauntings (the fake save screen, the journal, things it takes, faces in the windows) need
 * that are spelled differently in each Minecraft version. This is the Forge 1.20.1 one.
 */
public final class Ver {
    private Ver() {
    }

    public static ServerLevel level(ServerPlayer p) {
        return p.serverLevel();
    }

    public static MinecraftServer server(ServerPlayer p) {
        return p.server;
    }

    public static String name(ServerPlayer p) {
        return p.getGameProfile().getName();
    }

    public static String dim(Level level) {
        return level.dimension().location().toString();
    }

    public static boolean night(Level level) {
        return level.isNight();
    }

    public static boolean fake(ServerPlayer p) {
        return p instanceof net.minecraftforge.common.util.FakePlayer;
    }

    /** Their game has the mod (so it can show the fake save screen and the faces in the windows). */
    public static boolean hasMod(ServerPlayer p) {
        return ModNetwork.CHANNEL.isRemotePresent(p.connection.connection);
    }

    public static void send(ServerPlayer p, OmenPacket msg) {
        if (hasMod(p)) {
            ModNetwork.send(p, msg);
        }
    }

    public static String itemId(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    /** The item with this id, or null if there is none (any more). */
    @Nullable
    public static Item item(String id) {
        ResourceLocation key = ResourceLocation.tryParse(id);
        return key != null && BuiltInRegistries.ITEM.containsKey(key) ? BuiltInRegistries.ITEM.get(key) : null;
    }

    /** Nothing special about this stack: no name, enchantments, contents or anything else on it. */
    public static boolean plain(ItemStack stack) {
        return !stack.hasTag();
    }

    /** "dark forest" for minecraft:dark_forest. */
    public static String biome(ServerLevel level, BlockPos pos) {
        return level.getBiome(pos).unwrapKey().map(k -> k.location().getPath().replace('_', ' ')).orElse("");
    }

    // ------------------------------------------------------------------ the journal

    /** A written book with these pages (plain text). */
    public static ItemStack writtenBook(String title, String author, List<String> pages) {
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        CompoundTag tag = book.getOrCreateTag();
        tag.putString("title", title);
        tag.putString("author", author);
        tag.putBoolean("resolved", true);
        ListTag list = new ListTag();
        for (String page : pages) {
            list.add(StringTag.valueOf(Component.Serializer.toJson(Component.literal(page))));
        }
        tag.put("pages", list);
        return book;
    }

    /** Where the journal keeps whose it is and how far it has been written. */
    public static final String JOURNAL_KEY = "FogLurkerJournal";

    /** A written book: the journal, for {@code owner}, with these pages (plain text). */
    public static ItemStack journal(String title, String author, UUID owner, int rev, List<String> pages) {
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        CompoundTag tag = book.getOrCreateTag();
        tag.putString("title", title);
        tag.putString("author", author);
        tag.putBoolean("resolved", true);
        writePages(book, owner, rev, pages);
        book.setHoverName(Component.literal(title).withStyle(s -> s.withColor(ChatFormatting.DARK_GRAY).withItalic(false)));
        return book;
    }

    /** Whose journal this is, or null if it is not one. */
    @Nullable
    public static UUID journalOwner(ItemStack stack) {
        if (!stack.is(Items.WRITTEN_BOOK) || !stack.hasTag() || !stack.getTag().contains(JOURNAL_KEY, Tag.TAG_COMPOUND)) {
            return null;
        }
        try {
            return UUID.fromString(stack.getTag().getCompound(JOURNAL_KEY).getString("owner"));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public static int journalRev(ItemStack stack) {
        return stack.hasTag() ? stack.getTag().getCompound(JOURNAL_KEY).getInt("rev") : -1;
    }

    /** Writes the journal's pages again (the cover and every note so far). */
    public static void writePages(ItemStack book, UUID owner, int rev, List<String> pages) {
        CompoundTag tag = book.getOrCreateTag();
        ListTag list = new ListTag();
        for (String page : pages) {
            list.add(StringTag.valueOf(Component.Serializer.toJson(Component.literal(page))));
        }
        tag.put("pages", list);
        CompoundTag j = new CompoundTag();
        j.putString("owner", owner.toString());
        j.putInt("rev", rev);
        tag.put(JOURNAL_KEY, j);
    }

    // ------------------------------------------------------------------ saving

    public static List<String> strings(CompoundTag t, String key) {
        List<String> out = new ArrayList<>();
        ListTag list = t.getList(key, Tag.TAG_STRING);
        for (int i = 0; i < list.size(); i++) {
            out.add(list.getString(i));
        }
        return out;
    }

    public static ListTag stringList(Iterable<String> values) {
        ListTag list = new ListTag();
        values.forEach(v -> list.add(StringTag.valueOf(v)));
        return list;
    }

    public static CompoundTag compound(CompoundTag t, String key) {
        return t.getCompound(key);
    }

    public static String string(CompoundTag t, String key) {
        return t.getString(key);
    }

    public static long getLong(CompoundTag t, String key, long fallback) {
        return t.contains(key) ? t.getLong(key) : fallback;
    }

    public static int getInt(CompoundTag t, String key, int fallback) {
        return t.contains(key) ? t.getInt(key) : fallback;
    }

    public static boolean getBool(CompoundTag t, String key) {
        return t.getBoolean(key);
    }
}
