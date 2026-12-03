package net.gasharaujo.pylongenerators;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;

final class BioFallback {
    private static final TagKey<Fluid> FUELS = TagKey.create(Registries.FLUID, Platform.id(Platform.ID, "bio_fuels"));

    private BioFallback() {}

    static int rate() { return 350; }
    static Fuel item(ServerLevel level, ItemStack item) { return null; }

    static boolean tagged(Fluid fluid) {
        return BuiltInRegistries.FLUID.wrapAsHolder(fluid).is(FUELS);
    }

    static Fuel liquid(ServerLevel level, Fluid fluid) {
        return tagged(fluid) ? new Fuel(Fuel.TICK, rate(), 1) : null;
    }
}
