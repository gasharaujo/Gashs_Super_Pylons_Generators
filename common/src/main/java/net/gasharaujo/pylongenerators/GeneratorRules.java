package net.gasharaujo.pylongenerators;

import net.gasharaujo.superpylons.block.PylonBlockEntityBase;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

public final class GeneratorRules {
    private GeneratorRules() {}

    public static boolean acceptsExistingFluid(PylonBlockEntityBase pylon, Generator kind) {
        return pylon.getFluidAmount() == 0 || acceptsFluid(kind, Platform.fluid(pylon));
    }

    public static boolean acceptsFluid(Generator kind, Fluid fluid) {
        return kind == Generator.MAGMATIC && fluid == Fluids.LAVA;
    }
}
