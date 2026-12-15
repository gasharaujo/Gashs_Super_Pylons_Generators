package net.gasharaujo.pylongenerators.mixin;

import net.gasharaujo.pylongenerators.ChemicalTransfer;
import net.gasharaujo.superpylons.block.PylonWire;
import net.gasharaujo.superpylons.block.SuperPylonBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = SuperPylonBlockEntity.class, remap = false)
abstract class PylonFluidTransferMixin {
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
