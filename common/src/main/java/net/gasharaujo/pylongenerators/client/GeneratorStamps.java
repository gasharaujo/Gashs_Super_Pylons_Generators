package net.gasharaujo.pylongenerators.client;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.gasharaujo.pylongenerators.Generator;
import net.gasharaujo.pylongenerators.GeneratorAccess;
import net.gasharaujo.pylongenerators.Platform;
import net.gasharaujo.pylongenerators.mixin.PylonUpgradeStampsMixin;
import net.gasharaujo.superpylons.block.PylonBlockEntityBase;
import net.gasharaujo.superpylons.block.PylonUpgrade;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.item.ItemStack;

public final class GeneratorStamps {
    private static final ThreadLocal<Generator> CURRENT = new ThreadLocal<>();

    private GeneratorStamps() {}

    public static void begin(PylonBlockEntityBase pylon) {
        Generator generator = GeneratorAccess.generator(pylon);
        if (generator == null) end();
        else CURRENT.set(generator);
    }

    public static Generator current() { return CURRENT.get(); }
    public static void end() { CURRENT.remove(); }

    public static List<?> stamps(List<PylonUpgrade> upgrades, ItemStack furnace,
                                 Function<String, TextureAtlasSprite> lookup, Function<PylonUpgrade, ?> model) {
        List<?> nativeStamps = PylonUpgradeStampsMixin.gspg$stamps(upgrades, furnace, lookup, model);
        var generator = current();
        if (generator == null) return nativeStamps;
        var result = new ArrayList<Object>(nativeStamps);
        // Use the base stamp factory so the sprite has the same face layout and lighting.
        String texture = Platform.ID + ":item/" + generator.id();
        result.add(PylonUpgradeStampsMixin.gspg$stamps(List.of(PylonUpgrade.COBBLESTONE_GENERATOR),
            ItemStack.EMPTY, unused -> lookup.apply(texture), model).get(0));
        return result;
    }
}
