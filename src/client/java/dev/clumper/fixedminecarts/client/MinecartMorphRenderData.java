package dev.clumper.fixedminecarts.client;

import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;

public final class MinecartMorphRenderData {
    public static final RenderStateDataKey<Boolean> IS_MORPHED =
            RenderStateDataKey.create(() -> "fixed_minecarts:is_morphed");
    public static final RenderStateDataKey<Float> MORPH_YAW =
            RenderStateDataKey.create(() -> "fixed_minecarts:morph_yaw");
    public static final RenderStateDataKey<Float> MORPH_SPEED =
            RenderStateDataKey.create(() -> "fixed_minecarts:morph_speed");

    private MinecartMorphRenderData() {
    }
}
