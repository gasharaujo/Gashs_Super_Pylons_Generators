package net.gasharaujo.pylongenerators.mixin;

import java.util.List;
import net.gasharaujo.pylongenerators.client.GeneratorStamps;
import net.gasharaujo.superpylons.block.SuperPylonBlockEntity;
import net.gasharaujo.superpylons.client.SuperPylonRenderer;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = SuperPylonRenderer.class, remap = false)
abstract class PylonRendererMixin {
    private static final String EXTRACT_RENDER_STATE =
        "extractRenderState(Lnet/gasharaujo/superpylons/block/SuperPylonBlockEntity;" +
        "Lnet/gasharaujo/superpylons/client/SuperPylonRenderer$State;FLnet/minecraft/world/phys/Vec3;" +
        "Lnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V";

    @Inject(method = EXTRACT_RENDER_STATE, at = @At("HEAD"))
    private void gspg$begin(SuperPylonBlockEntity pylon, SuperPylonRenderer.State state, float partialTick,
                             Vec3 camera, ModelFeatureRenderer.CrumblingOverlay breaking, CallbackInfo callback) {
        GeneratorStamps.begin(pylon);
    }

    @Redirect(method = EXTRACT_RENDER_STATE, at = @At(value = "INVOKE", target = "Ljava/util/List;isEmpty()Z", ordinal = 0))
    private boolean gspg$skipEmpty(List<?> upgrades) {
        return upgrades.isEmpty() && GeneratorStamps.current() == null;
    }

    @Inject(method = EXTRACT_RENDER_STATE, at = @At("RETURN"))
    private void gspg$end(CallbackInfo callback) {
        GeneratorStamps.end();
    }
}
