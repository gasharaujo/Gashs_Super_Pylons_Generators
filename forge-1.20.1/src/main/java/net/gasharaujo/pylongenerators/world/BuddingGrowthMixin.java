package net.gasharaujo.pylongenerators.world;

import net.gasharaujo.pylongenerators.BuddingGeneration;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = Level.class, remap = false)
abstract class BuddingGrowthMixin {
    @Inject(method = {"getBlockState", "m_8055_"}, at = @At("HEAD"), cancellable = true)
    private void gspg$probe(BlockPos pos, CallbackInfoReturnable<BlockState> ci) {
        BlockState state = BuddingGeneration.probe((Level) (Object) this, pos);
        if (state != null) ci.setReturnValue(state);
    }

    @Inject(method = {"setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z", "m_6933_(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z"}, at = @At("HEAD"), cancellable = true)
    private void gspg$preventGrowth(BlockPos pos, BlockState state, int flags, int recursion, CallbackInfoReturnable<Boolean> ci) {
        if (BuddingGeneration.intercept((Level) (Object) this, pos, state)) ci.setReturnValue(false);
    }
}
