package com.foglurker.util;

import com.foglurker.network.ModNetwork;
import com.foglurker.network.OmenPacket;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.WrittenBookContent;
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

import org.jetbrains.annotations.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The few calls the 2.3.0 hauntings (the fake save screen, the journal, things it takes, faces in the windows) need
 * that are spelled differently in each Minecraft version. This is the Fabric 1.21.1 one.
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
        return p instanceof net.fabricmc.fabric.api.entity.FakePlayer;
    }

    /** Their game has the mod (so it can show the fake save screen and the faces in the windows). */
    public static boolean hasMod(ServerPlayer p) {
        return net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.canSend(p, OmenPacket.TYPE);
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
        return stack.getComponentsPatch().isEmpty();
    }

    /** "dark forest" for minecraft:dark_forest. */
    public static String biome(ServerLevel level, BlockPos pos) {
        return level.getBiome(pos).unwrapKey().map(k -> k.location().getPath().replace('_', ' ')).orElse("");
    }

    // ------------------------------------------------------------------ the journal

    /** A written book with these pages (plain text). */
    public static ItemStack writtenBook(String title, String author, List<String> pages) {
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        List<Filterable<Component>> list = new ArrayList<>();
        for (String page : pages) {
            list.add(Filterable.passThrough(Component.literal(page)));
        }
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough(title), author, 0, list, true));
        return book;
    }

    /** Where the journal keeps whose it is and how far it has been written (in the book's custom data). */
    public static final String JOURNAL_KEY = "FogLurkerJournal";

    /** A written book: the journal, for {@code owner}, with these pages (plain text). */
    public static ItemStack journal(String title, String author, UUID owner, int rev, List<String> pages) {
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough(title), author, 0, List.of(), true));
        writePages(book, owner, rev, pages);
        book.set(DataComponents.CUSTOM_NAME, Component.literal(title).withStyle(s -> s.withColor(ChatFormatting.DARK_GRAY).withItalic(false)));
        return book;
    }

    private static CompoundTag journalData(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? new CompoundTag() : compound(data.copyTag(), JOURNAL_KEY);
    }

    /** Whose journal this is, or null if it is not one. */
    @Nullable
    public static UUID journalOwner(ItemStack stack) {
        if (!stack.is(Items.WRITTEN_BOOK) || !stack.has(DataComponents.CUSTOM_DATA)) {
            return null;
        }
        String owner = string(journalData(stack), "owner");
        try {
            return owner.isEmpty() ? null : UUID.fromString(owner);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public static int journalRev(ItemStack stack) {
        return getInt(journalData(stack), "rev", -1);
    }

    /** Writes the journal's pages again (the cover and every note so far). */
    public static void writePages(ItemStack book, UUID owner, int rev, List<String> pages) {
        WrittenBookContent old = book.get(DataComponents.WRITTEN_BOOK_CONTENT);
        List<Filterable<Component>> list = new ArrayList<>();
        for (String page : pages) {
            list.add(Filterable.passThrough(Component.literal(page)));
        }
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(
                old != null ? old.title() : Filterable.passThrough("Journal"), old != null ? old.author() : "", 0, list, true));
        CustomData data = book.get(DataComponents.CUSTOM_DATA);
        CompoundTag tag = data == null ? new CompoundTag() : data.copyTag();
        CompoundTag j = new CompoundTag();
        j.putString("owner", owner.toString());
        j.putInt("rev", rev);
        tag.put(JOURNAL_KEY, j);
        book.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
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
