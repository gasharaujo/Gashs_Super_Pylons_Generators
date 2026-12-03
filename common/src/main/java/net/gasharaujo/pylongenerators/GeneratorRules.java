package net.gasharaujo.pylongenerators;

import net.gasharaujo.superpylons.block.PylonBlockEntityBase;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

public final class GeneratorRules {
    private GeneratorRules() {}

    public static boolean acceptsExistingFluid(PylonBlockEntityBase pylon, ServerLevel level, Generator kind) {
        return pylon.getFluidAmount() == 0 || acceptsFluid(pylon, kind, Platform.fluid(pylon));
    }

    public static boolean acceptsFluid(PylonBlockEntityBase pylon, Generator kind, Fluid fluid) {
        return fluid == Fluids.LAVA || kind == Generator.BIO && Platform.acceptsBioLiquid(pylon, fluid);
    }
}
