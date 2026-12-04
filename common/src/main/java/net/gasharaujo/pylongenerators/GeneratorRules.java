package net.gasharaujo.pylongenerators;

import net.gasharaujo.superpylons.block.PylonBlockEntityBase;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

public final class GeneratorRules {
    private GeneratorRules() {}

    public static boolean acceptsExistingFluid(PylonBlockEntityBase pylon, Generator kind) {
        return pylon.getFluidAmount() == 0 || acceptsFluid(pylon, kind, Platform.fluid(pylon));
    }

    public static boolean acceptsFluid(PylonBlockEntityBase pylon, Generator kind, Fluid fluid) {
        if (kind == Generator.MAGMATIC) return fluid == Fluids.LAVA;
        return kind == Generator.BIO && mayFuelBio(fluid) && pylon.getLevel() instanceof ServerLevel level &&
            Platform.acceptsBioLiquid(level, fluid);
    }

    static boolean mayFuelBio(Fluid fluid) {
        return fluid != Fluids.EMPTY && fluid != Fluids.LAVA && fluid != Fluids.FLOWING_LAVA;
    }
}
