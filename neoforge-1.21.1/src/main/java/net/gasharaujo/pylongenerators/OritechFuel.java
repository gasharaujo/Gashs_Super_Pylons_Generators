package net.gasharaujo.pylongenerators;

import com.mojang.logging.LogUtils;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.neoforged.neoforge.common.ModConfigSpec;

final class OritechFuel {
    private OritechFuel() {}

    @SuppressWarnings("unchecked")
    static Fuel item(ServerLevel level, ItemStack stack) {
        var type = (RecipeType<Recipe<RecipeInput>>) BuiltInRegistries.RECIPE_TYPE.get(Platform.id("oritech", "bio_generator"));
        if (type == null) return null;
        try {
            var match = level.getRecipeManager().getRecipeFor(type, new SingleRecipeInput(stack), level);
            if (match.isEmpty()) return null;
            var recipe = match.get().value();
            if (recipe.getIngredients().size() != 1) return null;
            int ticks = (int) recipe.getClass().getMethod("getTime").invoke(recipe);
            var generators = Class.forName("rearth.oritech.init.OritechConfig").getField("generators").get(null);
            Object data = generators.getClass().getField("bioGeneratorData").get(generators);
            int power = ((ModConfigSpec.IntValue) data.getClass().getField("energyPerTick").get(data)).get();
            return ticks > 0 && power > 0 ? Fuel.ticks(ticks, power) : null;
        } catch (ReflectiveOperationException | LinkageError e) {
            LogUtils.getLogger().debug("Cannot read Oritech Biogenerator fuel", e);
            return null;
        }
    }
}
