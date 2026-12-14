package com.foglurker.registry;

import com.foglurker.FogLurkerMod;
import com.foglurker.block.CorruptedPresentBlock;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** The mod's blocks: so far only the Corrupted Present (Christmas update, feature 11). */
public final class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, FogLurkerMod.MOD_ID);

    public static final RegistryObject<Block> CORRUPTED_PRESENT = BLOCKS.register("corrupted_present",
            () -> new CorruptedPresentBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).strength(0.4F)
                    .sound(SoundType.WOOL).noOcclusion().pushReaction(PushReaction.DESTROY)));
    public static final RegistryObject<Item> CORRUPTED_PRESENT_ITEM = ModItems.ITEMS.register("corrupted_present",
            () -> new BlockItem(CORRUPTED_PRESENT.get(), new Item.Properties()));

    private ModBlocks() {
    }
}
