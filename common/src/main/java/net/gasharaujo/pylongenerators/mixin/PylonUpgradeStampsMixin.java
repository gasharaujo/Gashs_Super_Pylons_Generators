package net.gasharaujo.pylongenerators.mixin;

import java.util.List;
import java.util.function.Function;
import net.gasharaujo.pylongenerators.Platform;
import net.gasharaujo.pylongenerators.client.GeneratorStamps;
import net.gasharaujo.superpylons.block.PylonUpgrade;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "net.gasharaujo.superpylons.client.PylonUpgradeStamps", priority = 1100, remap = false)
abstract class PylonUpgradeStampsMixin {
    @Shadow
    static List<?> stamps(List<PylonUpgrade> upgrades, ItemStack furnace,
                          Function<String, TextureAtlasSprite> lookup, Function<PylonUpgrade, ?> model) {
        throw new AssertionError();
    }

    @Inject(method = "stamps", at = @At("RETURN"))
    private static void gspg$appendGenerator(List<PylonUpgrade> upgrades, ItemStack furnace,
                                             Function<String, TextureAtlasSprite> lookup, Function<PylonUpgrade, ?> model,
                                             CallbackInfoReturnable<List<Object>> callback) {
        var generator = GeneratorStamps.take();
        if (generator == null) return;
        // The native factory and its package-private stamp run inside the base module.
        String texture = Platform.ID + ":item/" + generator.id();
        Object stamp = stamps(List.of(PylonUpgrade.COBBLESTONE_GENERATOR), ItemStack.EMPTY,
            unused -> lookup.apply(texture), model).get(0);
        callback.getReturnValue().add(stamp);
    }
}
