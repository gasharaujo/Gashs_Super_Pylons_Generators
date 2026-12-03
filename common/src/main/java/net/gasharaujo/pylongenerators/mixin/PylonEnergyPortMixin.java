package net.gasharaujo.pylongenerators.mixin;

import net.gasharaujo.pylongenerators.Generation;
import net.gasharaujo.pylongenerators.GeneratorAccess;
import net.gasharaujo.pylongenerators.Platform;
import net.gasharaujo.superpylons.block.SuperPylonBlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = SuperPylonBlockEntity.class, remap = false)
abstract class PylonEnergyPortMixin {
    @Inject(method = "getEnergyHandler", at = @At("HEAD"), cancellable = true)
    private void gspg$allPorts(Direction side, CallbackInfoReturnable<Object> callback) {
        var pylon = (SuperPylonBlockEntity) (Object) this;
        if (side != null && GeneratorAccess.generator(pylon) != null) callback.setReturnValue(Platform.energyPort(pylon));
    }

    @Inject(method = "transferEnergy", at = @At("HEAD"), cancellable = true)
    private void gspg$allDirections(ServerLevel level, CallbackInfo callback) {
        var pylon = (SuperPylonBlockEntity) (Object) this;
        if (GeneratorAccess.generator(pylon) == null) return;
        Generation.push(pylon, level);
        callback.cancel();
    }
}
