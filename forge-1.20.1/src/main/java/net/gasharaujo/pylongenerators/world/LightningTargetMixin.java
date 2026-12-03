package net.gasharaujo.pylongenerators.world;

import net.gasharaujo.pylongenerators.LightningGeneration;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ServerLevel.class, remap = false)
abstract class LightningTargetMixin {
    @Inject(method = {"findLightningTargetAround", "m_143288_"}, at = @At("RETURN"), cancellable = true)
    private void gspg$findRod(BlockPos around, CallbackInfoReturnable<BlockPos> ci) {
        ci.setReturnValue(LightningGeneration.redirect((ServerLevel) (Object) this, around, ci.getReturnValue()));
    }
}
