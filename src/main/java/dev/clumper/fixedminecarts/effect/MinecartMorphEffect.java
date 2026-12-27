package dev.clumper.fixedminecarts.effect;

import dev.clumper.fixedminecarts.block.UpgradedPoweredRailBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.PoweredRailBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Turns the player into a living minecart that rolls freely across any terrain — no rails needed!
 */
public class MinecartMorphEffect extends MobEffect {
    public MinecartMorphEffect(MobEffectCategory category, int color) {
        super(category, color);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return true;
    }

    @Override
    public boolean applyEffectTick(ServerLevel level, LivingEntity entity, int amplifier) {
        Vec3 vel = entity.getDeltaMovement();
        double horizontalSpeed = Math.hypot(vel.x, vel.z);

        // Emit subtle minecart wheel sparks / dust while rolling fast
        if (horizontalSpeed > 0.22 && entity.onGround() && entity.tickCount % 2 == 0) {
            level.sendParticles(
                    ParticleTypes.CRIT,
                    entity.getX() - vel.x * 0.4,
                    entity.getY() + 0.1,
                    entity.getZ() - vel.z * 0.4,
                    1, 0.12, 0.04, 0.12, 0.02
            );
        }

        // Play rolling minecart metallic clack rhythm
        if (horizontalSpeed > 0.25 && entity.onGround() && entity.tickCount % 8 == 0) {
            float pitch = (float) Math.min(1.6, 0.75 + horizontalSpeed * 0.6);
            level.playSound(
                    null,
                    entity.getX(), entity.getY(), entity.getZ(),
                    SoundEvents.MINECART_RIDING,
                    SoundSource.PLAYERS,
                    0.25f,
                    pitch
            );
        }

        // Bonus interaction: rolling over powered rails while morphed into a minecart still boosts you!
        BlockPos pos = entity.blockPosition();
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof PoweredRailBlock && state.getValue(PoweredRailBlock.POWERED)) {
            double boost = 0.25;
            if (state.getBlock() instanceof UpgradedPoweredRailBlock upgraded) {
                boost = upgraded.isNetheriteTier() ? 0.65 : 0.42;
            }
            if (horizontalSpeed > 0.05) {
                Vec3 dir = new Vec3(vel.x / horizontalSpeed, 0.0, vel.z / horizontalSpeed);
                entity.setDeltaMovement(vel.add(dir.scale(boost)));
                entity.syncVelocity = true;
            }
        } else if (state.is(Blocks.POWERED_RAIL) && !state.getValue(PoweredRailBlock.POWERED)) {
            entity.setDeltaMovement(vel.scale(0.5));
        }

        // Ram mobs out of the way when rolling fast!
        if (entity instanceof Player && horizontalSpeed > 0.42) {
            AABB hitBox = entity.getBoundingBox().inflate(0.35, 0.1, 0.35);
            List<LivingEntity> targets = level.getEntitiesOfClass(
                    LivingEntity.class,
                    hitBox,
                    other -> other != entity && other.isAlive() && !other.isSpectator()
            );
            for (LivingEntity target : targets) {
                Vec3 pushDir = target.position().subtract(entity.position());
                double len = Math.max(0.01, Math.hypot(pushDir.x, pushDir.z));
                double strength = Math.min(1.8, horizontalSpeed * 1.4);
                target.push(pushDir.x / len * strength, 0.35 + horizontalSpeed * 0.2, pushDir.z / len * strength);
                target.syncVelocity = true;
                level.playSound(
                        null,
                        target.getX(), target.getY(), target.getZ(),
                        SoundEvents.ANVIL_LAND,
                        SoundSource.PLAYERS,
                        0.35f,
                        1.4f
                );
            }
        }

        return true;
    }
}
