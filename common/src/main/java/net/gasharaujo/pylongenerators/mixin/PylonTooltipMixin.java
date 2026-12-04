package net.gasharaujo.pylongenerators.mixin;

import java.util.function.Consumer;
import net.gasharaujo.pylongenerators.FuelRemaining;
import net.gasharaujo.pylongenerators.GeneratorAccess;
import net.gasharaujo.superpylons.block.PylonBlockEntityBase;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.gasharaujo.superpylons.compat.PylonTooltip", remap = false)
abstract class PylonTooltipMixin {
    @Inject(method = "append", at = @At("RETURN"))
    private static void gspg$appendGenerator(PylonBlockEntityBase pylon, Consumer<Component> lines, CallbackInfo callback) {
        var generator = GeneratorAccess.generator(pylon);
        if (generator == null) return;
        if (pylon.getInstalledUpgrades().isEmpty()) {
            lines.accept(Component.translatable("tooltip.gash_super_pylons.upgrades"));
        }
        lines.accept(Component.translatable("item.gash_super_pylons_generators." + generator.id()).withStyle(ChatFormatting.BLUE));
        if (generator.burnsFuel) lines.accept(FuelRemaining.tooltip(pylon));
    }
}
