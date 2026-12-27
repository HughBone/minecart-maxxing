package dev.clumper.fixedminecarts.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.clumper.fixedminecarts.client.MinecartMorphRenderData;
import dev.clumper.fixedminecarts.effect.ModEffects;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.object.cart.MinecartModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.entity.state.MinecartRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Visually transforms any LivingEntity (Player or splashed Mob!) with the Minecart Potion effect
 * into a full 3D rolling Minecart model!
 */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin<
        T extends LivingEntity,
        S extends LivingEntityRenderState,
        M extends EntityModel<? super S>
        > extends EntityRenderer<T, S> {

    @Unique
    private static final Identifier FM$MINECART_TEXTURE =
            Identifier.withDefaultNamespace("textures/entity/minecart/minecart.png");

    @Unique
    private MinecartModel fm$minecartModel;

    @Unique
    private final MinecartRenderState fm$dummyCartState = new MinecartRenderState();

    protected LivingEntityRendererMixin(EntityRendererProvider.Context context) {
        super(context);
    }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void fm$initMinecartModel(
            EntityRendererProvider.Context context,
            M model,
            float shadowRadius,
            CallbackInfo ci
    ) {
        this.fm$minecartModel = new MinecartModel(context.bakeLayer(ModelLayers.MINECART));
    }

    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V",
            at = @At("TAIL"))
    private void fm$extractMinecartMorph(T entity, S state, float partialTick, CallbackInfo ci) {
        boolean morphed = entity.hasEffect(ModEffects.MINECART_MORPH);
        state.setData(MinecartMorphRenderData.IS_MORPHED, morphed);
        if (morphed) {
            float yaw = Mth.lerp(partialTick, entity.yRotO, entity.getYRot());
            float speed = (float) Math.hypot(entity.getDeltaMovement().x, entity.getDeltaMovement().z);
            state.setData(MinecartMorphRenderData.MORPH_YAW, yaw);
            state.setData(MinecartMorphRenderData.MORPH_SPEED, speed);
        }
    }

    @Inject(method = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            at = @At("HEAD"),
            cancellable = true)
    private void fm$renderAsMinecart(
            S state,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            CameraRenderState cameraState,
            CallbackInfo ci
    ) {
        if (!Boolean.TRUE.equals(state.getData(MinecartMorphRenderData.IS_MORPHED)) || this.fm$minecartModel == null) {
            return;
        }

        // Still allow nameplate rendering via EntityRenderer.submit
        super.submit(state, poseStack, collector, cameraState);

        float yaw = state.getDataOrDefault(MinecartMorphRenderData.MORPH_YAW, state.bodyRot);
        float speed = state.getDataOrDefault(MinecartMorphRenderData.MORPH_SPEED, 0.0f);

        poseStack.pushPose();
        // Slight vertical bob as the minecart rolls across terrain
        float bob = speed > 0.08f ? Mth.sin(state.ageInTicks * 1.4f) * Math.min(0.04f, speed * 0.04f) : 0.0f;
        poseStack.translate(0.0f, 0.375f + bob, 0.0f);
        // Align minecart nose with the player's facing yaw
        poseStack.rotateDegrees(Axis.YP, 90.0f - yaw);
        // Subtle pitch tilt when accelerating fast
        float tilt = Math.clamp(speed * 6.0f, 0.0f, 6.0f);
        poseStack.rotateDegrees(Axis.ZP, tilt);
        poseStack.scale(-1.0f, -1.0f, 1.0f);

        fm$dummyCartState.ageInTicks = state.ageInTicks;
        collector.submitModel(
                this.fm$minecartModel,
                this.fm$dummyCartState,
                poseStack,
                FM$MINECART_TEXTURE,
                state.lightCoords,
                OverlayTexture.NO_OVERLAY,
                state.outlineColor
        );

        poseStack.popPose();
        ci.cancel();
    }
}
