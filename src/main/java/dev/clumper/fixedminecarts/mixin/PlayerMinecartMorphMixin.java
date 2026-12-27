package dev.clumper.fixedminecarts.mixin;

import dev.clumper.fixedminecarts.effect.ModEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Rail-free minecart driving physics when the player drinks the Minecart Potion!
 * Roll freely across grass, stone, hills, and plains with smooth momentum, carving turns,
 * and zero rails required.
 */
@Mixin(Player.class)
public abstract class PlayerMinecartMorphMixin extends LivingEntity {
    protected PlayerMinecartMorphMixin(EntityType<? extends LivingEntity> entityType, Level level) {
        super(entityType, level);
    }

    @Inject(method = "travel", at = @At("HEAD"), cancellable = true)
    private void fm$minecartMorphTravel(Vec3 travelVector, CallbackInfo ci) {
        Player self = (Player) (Object) this;
        if (!self.hasEffect(ModEffects.MINECART_MORPH)) {
            return;
        }
        // Let normal flight, water, lava, or riding another vehicle work normally
        if (self.getAbilities().flying || self.isInWater() || self.isInLava() || self.isPassenger() || self.isFallFlying()) {
            return;
        }

        double forwardInput = travelVector.z;
        double strafeInput = travelVector.x;

        Vec3 vel = self.getDeltaMovement();
        double yawRad = Math.toRadians(self.getYRot());
        double forwardX = -Math.sin(yawRad);
        double forwardZ = Math.cos(yawRad);
        double leftX = Math.cos(yawRad);
        double leftZ = Math.sin(yawRad);

        // Smooth momentum-driven minecart acceleration (~19 blocks/sec top speed without any rails!)
        double maxRollSpeed = self.isSprinting() ? 1.05 : 0.92;
        double accel = self.onGround() ? 0.085 : 0.032;

        double vx = vel.x;
        double vz = vel.z;
        double vy = vel.y;

        if (Math.abs(forwardInput) > 0.01 || Math.abs(strafeInput) > 0.01) {
            double wishX = forwardX * forwardInput + leftX * strafeInput;
            double wishZ = forwardZ * forwardInput + leftZ * strafeInput;
            double wishLen = Math.hypot(wishX, wishZ);
            if (wishLen > 0.001) {
                wishX /= wishLen;
                wishZ /= wishLen;
            }
            // Steering blends existing velocity gently into the desired direction so it feels like rolling on wheels!
            vx += wishX * accel;
            vz += wishZ * accel;
        }

        // Rolling friction (low drag so you coast like a minecart!)
        double drag = self.onGround() ? 0.935 : 0.98;
        if (forwardInput < -0.1 && self.onGround()) {
            // Holding S acts like a minecart brake
            drag = 0.82;
        }
        vx *= drag;
        vz *= drag;

        // Soft speed cap (allows higher speeds temporarily if boosted by upgraded rails!)
        double horizSpeed = Math.hypot(vx, vz);
        if (horizSpeed > maxRollSpeed) {
            double excess = horizSpeed - maxRollSpeed;
            double clamped = maxRollSpeed + excess * 0.92;
            vx = vx / horizSpeed * clamped;
            vz = vz / horizSpeed * clamped;
        }

        // Gravity (standard minecart-ish drop)
        if (!self.isNoGravity()) {
            vy -= 0.08;
        }
        vy *= 0.98;

        self.setDeltaMovement(vx, vy, vz);
        self.move(MoverType.SELF, self.getDeltaMovement());

        // Refresh velocity after collision
        Vec3 postMove = self.getDeltaMovement();
        if (self.horizontalCollision && self.onGround()) {
            // Slight bounce-preserve when brushing a wall
            self.setDeltaMovement(postMove.x * 0.85, postMove.y, postMove.z * 0.85);
        }

        self.calculateEntityAnimation(false);
        ci.cancel();
    }
}
