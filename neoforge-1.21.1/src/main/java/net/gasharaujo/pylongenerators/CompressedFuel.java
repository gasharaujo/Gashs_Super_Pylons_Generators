package net.gasharaujo.pylongenerators;

import net.gasharaujo.superpylons.block.PylonBlockEntityBase;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;

final class CompressedFuel {
    private CompressedFuel() {}

    static int burnTime(ServerLevel level, PylonBlockEntityBase pylon, ItemStack block, int furnaceTime) {
        for (var entry : level.getRecipeManager().getRecipes()) {
            if (!(entry.value() instanceof CraftingRecipe crafting) ||
                crafting.getClass() != ShapedRecipe.class && crafting.getClass() != ShapelessRecipe.class) continue;
            var result = crafting.getResultItem(level.registryAccess());
            if (!result.is(block.getItem()) || result.getCount() != 1) continue;
            var inputs = crafting.getIngredients().stream().filter(ingredient -> !ingredient.isEmpty()).toList();
            if (inputs.size() < 2) continue;
            for (ItemStack candidate : java.util.Arrays.asList(inputs.get(0).getItems())) {
                if (candidate.is(block.getItem()) || !inputs.stream().allMatch(ingredient -> ingredient.test(candidate))) continue;
                int burn = Platform.burnTime(level, pylon, candidate);
                if (burn > 0) return (int) Math.min(Integer.MAX_VALUE, (long) burn * inputs.size());
            }
        }
        return furnaceTime;
    }
}
