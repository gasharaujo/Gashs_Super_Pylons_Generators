package net.gasharaujo.pylongenerators.world;

import net.gasharaujo.pylongenerators.BuddingGeneration;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockBehaviour.BlockStateBase;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = BlockStateBase.class, remap = false)
abstract class BuddingTicksMixin {
    @Inject(method = {"randomTick", "m_222972_", "tick", "m_222963_"}, at = @At("HEAD"))
    private void gspg$begin(ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
        BuddingGeneration.enter((BlockState) (Object) this, level, pos);
    }

    @Inject(method = {"randomTick", "m_222972_", "tick", "m_222963_"}, at = @At("RETURN"))
    private void gspg$end(ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
        BuddingGeneration.exit();
    }
}
