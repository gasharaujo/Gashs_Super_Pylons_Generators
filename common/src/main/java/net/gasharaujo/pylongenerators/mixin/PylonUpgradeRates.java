package net.gasharaujo.pylongenerators.mixin;

import net.gasharaujo.superpylons.block.PylonUpgrade;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(value = PylonUpgrade.class, remap = false)
public interface PylonUpgradeRates {
    @Invoker("fluidTransfer")
    static long gspg$fluidTransfer(int tier) { throw new AssertionError(); }

    @Invoker("storageCapacity")
    static long gspg$storageCapacity(int base, PylonUpgrade upgrade) { throw new AssertionError(); }
}
