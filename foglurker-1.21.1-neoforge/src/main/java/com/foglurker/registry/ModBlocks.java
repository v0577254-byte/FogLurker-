package com.foglurker.registry;

import com.foglurker.FogLurkerMod;
import com.foglurker.block.CorruptedPresentBlock;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/** The mod's blocks: so far only the Corrupted Present (Christmas update, feature 11). */
public final class ModBlocks {
    public static final Reg<Block> CORRUPTED_PRESENT = Reg.of(Registry.register(BuiltInRegistries.BLOCK, FogLurkerMod.id("corrupted_present"),
            new CorruptedPresentBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).strength(0.4F)
                    .sound(SoundType.WOOL).noOcclusion().pushReaction(PushReaction.DESTROY))));
    public static final Reg<Item> CORRUPTED_PRESENT_ITEM = Reg.of(Registry.register(BuiltInRegistries.ITEM, FogLurkerMod.id("corrupted_present"),
            new BlockItem(CORRUPTED_PRESENT.get(), new Item.Properties())));

    private ModBlocks() {
    }

    /** Registers them (by loading this class). */
    public static void register() {
    }

    /** Shows the present in the creative inventory. */
    public static void creativeTabs(net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent e) {
        if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            e.accept(CORRUPTED_PRESENT_ITEM.get());
        }
    }
}
