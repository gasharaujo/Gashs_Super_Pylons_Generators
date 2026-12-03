package net.gasharaujo.pylongenerators.world;

import net.gasharaujo.pylongenerators.GeneratorAccess;
import net.gasharaujo.superpylons.block.SuperPylonBlockEntity;
import net.minecraft.core.Direction;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = SuperPylonBlockEntity.class, remap = false)
abstract class ForgeEnergyCapabilityMixin {
    @Shadow private LazyOptional<IEnergyStorage> internalCapability;

    @Inject(method = "getCapability", at = @At("HEAD"), cancellable = true)
    private void gspg$allFaces(Capability<?> capability, Direction side, CallbackInfoReturnable<LazyOptional<?>> ci) {
        var pylon = (SuperPylonBlockEntity) (Object) this;
        if (capability == ForgeCapabilities.ENERGY && !pylon.isRemoved() && GeneratorAccess.generator(pylon) != null) {
            ci.setReturnValue(internalCapability);
        }
    }
}
