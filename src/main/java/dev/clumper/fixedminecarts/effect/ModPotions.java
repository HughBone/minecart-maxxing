package dev.clumper.fixedminecarts.effect;

import dev.clumper.fixedminecarts.FixedMinecartsMod;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.alchemy.Potion;

public final class ModPotions {
    public static final Holder<Potion> MINECART = Registry.registerForHolder(
            BuiltInRegistries.POTION,
            FixedMinecartsMod.id("minecart"),
            new Potion("minecart", new MobEffectInstance(ModEffects.MINECART_MORPH, 3600))
    );

    public static final Holder<Potion> LONG_MINECART = Registry.registerForHolder(
            BuiltInRegistries.POTION,
            FixedMinecartsMod.id("long_minecart"),
            new Potion("minecart", new MobEffectInstance(ModEffects.MINECART_MORPH, 9600))
    );

    public static void register() {
        // Trigger static initialization
    }

    private ModPotions() {
    }
}
