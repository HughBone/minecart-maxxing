package dev.clumper.fixedminecarts.effect;

import dev.clumper.fixedminecarts.FixedMinecartsMod;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

public final class ModEffects {
    public static final Holder<MobEffect> MINECART_MORPH = Registry.registerForHolder(
            BuiltInRegistries.MOB_EFFECT,
            FixedMinecartsMod.id("minecart_morph"),
            new MinecartMorphEffect(MobEffectCategory.BENEFICIAL, 0x9AA5B1)
                    .addAttributeModifier(
                            Attributes.STEP_HEIGHT,
                            FixedMinecartsMod.id("minecart_morph_step_height"),
                            0.6,
                            AttributeModifier.Operation.ADD_VALUE
                    )
    );

    public static void register() {
        // Trigger static initialization
    }

    private ModEffects() {
    }
}
