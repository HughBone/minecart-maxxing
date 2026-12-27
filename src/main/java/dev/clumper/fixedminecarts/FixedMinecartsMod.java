package dev.clumper.fixedminecarts;

import dev.clumper.fixedminecarts.block.ModBlocks;
import dev.clumper.fixedminecarts.effect.ModEffects;
import dev.clumper.fixedminecarts.effect.ModPotions;
import dev.clumper.fixedminecarts.network.ModNetworking;
import dev.clumper.fixedminecarts.rail.RailInteractionHandler;
import dev.clumper.fixedminecarts.rail.TrackJumpHandler;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class FixedMinecartsMod implements ModInitializer {
    public static final String MOD_ID = "fixed_minecarts";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        ModBlocks.register();
        ModEffects.register();
        ModPotions.register();
        ModNetworking.registerCommon();
        RailInteractionHandler.register();
        TrackJumpHandler.register();

        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.REDSTONE_BLOCKS).register(output -> {
            output.insertAfter(Items.POWERED_RAIL,
                    ModBlocks.DIAMOND_POWERED_RAIL,
                    ModBlocks.NETHERITE_POWERED_RAIL,
                    ModBlocks.TIME_WARP_RAIL);
        });

        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FOOD_AND_DRINKS).register(output -> {
            output.accept(PotionContents.createItemStack(Items.POTION, ModPotions.MINECART));
            output.accept(PotionContents.createItemStack(Items.POTION, ModPotions.LONG_MINECART));
            output.accept(PotionContents.createItemStack(Items.SPLASH_POTION, ModPotions.MINECART));
            output.accept(PotionContents.createItemStack(Items.LINGERING_POTION, ModPotions.MINECART));
        });

        LOGGER.info("Fixed Minecarts initialized for Minecraft 26.3!");
    }
}
