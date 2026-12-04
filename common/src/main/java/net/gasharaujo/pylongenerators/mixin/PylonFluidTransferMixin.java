package net.gasharaujo.pylongenerators.mixin;

import net.gasharaujo.pylongenerators.ChemicalTransfer;
import net.gasharaujo.pylongenerators.Generator;
import net.gasharaujo.pylongenerators.GeneratorAccess;
import net.gasharaujo.superpylons.block.PylonWire;
import net.gasharaujo.superpylons.block.SuperPylonBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = SuperPylonBlockEntity.class, remap = false)
abstract class PylonFluidTransferMixin {
    @Redirect(method = {"load", "m_142466_", "loadAdditional"}, at = @At(value = "INVOKE",
        target = "Lnet/gasharaujo/superpylons/block/SuperPylonBlockEntity;canFillFluid(Lnet/minecraft/world/level/material/Fluid;)Z"))
    private boolean gspg$loadLegacyFluid(SuperPylonBlockEntity pylon, Fluid fluid) {
        // Preserve old tank contents for extraction when loading an existing pylon.
        var generator = GeneratorAccess.generator(pylon);
        return pylon.canFillFluid(fluid) || generator == Generator.BIO && fluid != Fluids.EMPTY ||
            generator == Generator.COAL && fluid == Fluids.LAVA;
    }

    @Inject(method = "transferAdjacentExternal", at = @At("RETURN"), cancellable = true)
    private void gspg$moveChemicals(ServerLevel level, BlockPos neighbor, PylonWire.Type type, boolean importing,
                                    long limit, CallbackInfoReturnable<Long> callback) {
        if (type != PylonWire.Type.FLUID) return;
        long moved = callback.getReturnValueJ();
        if (limit > moved) {
            moved += ChemicalTransfer.adjacent((SuperPylonBlockEntity) (Object) this, level, neighbor, importing, limit - moved);
            callback.setReturnValue(moved);
        }
    }
}
