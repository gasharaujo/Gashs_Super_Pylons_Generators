package net.gasharaujo.pylongenerators.mixin;

import java.util.List;
import java.util.function.Function;
import net.gasharaujo.superpylons.block.PylonUpgrade;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(targets = "net.gasharaujo.superpylons.client.PylonUpgradeStamps", remap = false)
public interface PylonUpgradeStampsMixin {
    @Invoker("stamps")
    static List<?> gspg$stamps(List<PylonUpgrade> upgrades, ItemStack furnace,
                               Function<String, TextureAtlasSprite> lookup, Function<PylonUpgrade, ?> model) {
        throw new AssertionError();
    }
}
