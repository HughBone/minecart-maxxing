package dev.clumper.fixedminecarts.block;

import dev.clumper.fixedminecarts.FixedMinecartsMod;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;

import java.util.function.Function;

public final class ModBlocks {
    /** Vanilla powered rail max speed is 0.4 blocks/tick (8 b/s). */
    public static final double VANILLA_MAX_SPEED = 0.4;
    /** Diamond powered rail max speed: 1.2 blocks/tick (24 b/s, 3x vanilla). */
    public static final double DIAMOND_MAX_SPEED = 1.2;
    /** Netherite powered rail max speed: 2.5 blocks/tick (50 b/s, 6.25x vanilla). */
    public static final double NETHERITE_MAX_SPEED = 2.5;

    public static final Block DIAMOND_POWERED_RAIL = register(
            "diamond_powered_rail",
            props -> new UpgradedPoweredRailBlock(props, DIAMOND_MAX_SPEED, 0.16, 0.55),
            BlockBehaviour.Properties.ofFullCopy(Blocks.POWERED_RAIL)
    );

    public static final Block NETHERITE_POWERED_RAIL = register(
            "netherite_powered_rail",
            props -> new UpgradedPoweredRailBlock(props, NETHERITE_MAX_SPEED, 0.30, 0.90),
            BlockBehaviour.Properties.ofFullCopy(Blocks.POWERED_RAIL).strength(1.5f, 1200.0f)
    );

    public static final Block TIME_WARP_RAIL = register(
            "time_warp_rail",
            TimeWarpRailBlock::new,
            BlockBehaviour.Properties.ofFullCopy(Blocks.POWERED_RAIL).lightLevel(state ->
                    state.getValue(TimeWarpRailBlock.ACTIVE) ? 10 : 3)
    );

    private static Block register(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties) {
        ResourceKey<Block> blockKey = ResourceKey.create(Registries.BLOCK, FixedMinecartsMod.id(name));
        Block block = factory.apply(properties.setId(blockKey));
        Registry.register(BuiltInRegistries.BLOCK, blockKey, block);

        ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, FixedMinecartsMod.id(name));
        Item item = new BlockItem(block, new Item.Properties().setId(itemKey).useBlockDescriptionPrefix());
        Registry.register(BuiltInRegistries.ITEM, itemKey, item);
        return block;
    }

    public static void register() {
        // Trigger static initialization
    }

    private ModBlocks() {
    }
}
