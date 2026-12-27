package dev.clumper.fixedminecarts.rail;

import dev.clumper.fixedminecarts.block.ModBlocks;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.PoweredRailBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Handles:
 * 1) In-world upgrading of Powered Rails with Diamond -> Diamond Powered Rail,
 *    and Netherite Ingot -> Netherite Powered Rail.
 * 2) Resuming Time Warp when a riding player right-clicks a junction button/lever or item.
 */
public final class RailInteractionHandler {
    public static void register() {
        UseBlockCallback.EVENT.register((player, level, hand, hitResult) -> {
            if (hand != InteractionHand.MAIN_HAND) {
                return InteractionResult.PASS;
            }

            // If riding a Time-Warped minecart and clicking a block (e.g. a junction button or lever),
            // let the button press happen AND schedule Time Warp resume 3 ticks later so redstone flips first!
            if (!level.isClientSide() && player.getVehicle() instanceof AbstractMinecart cart
                    && cart instanceof MinecartEnhancementAccess access && access.fm$isTimeWarped()) {
                access.fm$requestTimeWarpResume(3);
                return InteractionResult.PASS;
            }

            BlockPos pos = hitResult.getBlockPos();
            BlockState state = level.getBlockState(pos);
            ItemStack stack = player.getItemInHand(hand);

            if (state.is(Blocks.POWERED_RAIL) && stack.is(Items.DIAMOND)) {
                return upgradeRail(player, level, pos, state, stack, ModBlocks.DIAMOND_POWERED_RAIL.defaultBlockState(), false);
            }

            if ((state.is(Blocks.POWERED_RAIL) || state.is(ModBlocks.DIAMOND_POWERED_RAIL))
                    && stack.is(Items.NETHERITE_INGOT)) {
                return upgradeRail(player, level, pos, state, stack, ModBlocks.NETHERITE_POWERED_RAIL.defaultBlockState(), true);
            }

            return InteractionResult.PASS;
        });

        UseItemCallback.EVENT.register((player, level, hand) -> {
            if (!level.isClientSide() && player.getVehicle() instanceof AbstractMinecart cart
                    && cart instanceof MinecartEnhancementAccess access && access.fm$isTimeWarped()) {
                access.fm$requestTimeWarpResume(0);
            }
            return InteractionResult.PASS;
        });
    }

    private static InteractionResult upgradeRail(
            Player player,
            Level level,
            BlockPos pos,
            BlockState oldState,
            ItemStack stack,
            BlockState targetDefault,
            boolean isNetherite
    ) {
        if (!level.isClientSide()) {
            BlockState upgraded = targetDefault
                    .setValue(PoweredRailBlock.SHAPE, oldState.getValue(PoweredRailBlock.SHAPE))
                    .setValue(PoweredRailBlock.POWERED, oldState.getValue(PoweredRailBlock.POWERED))
                    .setValue(PoweredRailBlock.WATERLOGGED, oldState.getValue(PoweredRailBlock.WATERLOGGED));

            level.setBlockAndUpdate(pos, upgraded);
            if (!player.isCreative()) {
                stack.shrink(1);
            }

            level.playSound(
                    null,
                    pos,
                    isNetherite ? SoundEvents.SMITHING_TABLE_USE : SoundEvents.AMETHYST_BLOCK_CHIME,
                    SoundSource.BLOCKS,
                    0.9f,
                    isNetherite ? 1.15f : 1.35f
            );

            if (level instanceof ServerLevel serverLevel) {
                serverLevel.sendParticles(
                        isNetherite ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.GLOW,
                        pos.getX() + 0.5,
                        pos.getY() + 0.25,
                        pos.getZ() + 0.5,
                        14,
                        0.3, 0.15, 0.3,
                        0.04
                );
            }
        }
        return InteractionResult.SUCCESS;
    }

    private RailInteractionHandler() {
    }
}
