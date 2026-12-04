package net.gasharaujo.pylongenerators;

import java.util.List;
import com.mojang.logging.LogUtils;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.common.ModConfigSpec;

final class OritechFuel {
    private OritechFuel() {}

    @SuppressWarnings("unchecked")
    static Fuel item(ServerLevel level, ItemStack stack) {
        var type = (RecipeType<Recipe<RecipeInput>>) BuiltInRegistries.RECIPE_TYPE.getValue(Platform.id("oritech", "bio_generator"));
        if (type == null) return null;
        try {
            RecipeInput input = (RecipeInput) Class.forName("rearth.oritech.init.recipes.OritechRecipeInput")
                .getConstructor(List.class, FluidStack.class).newInstance(List.of(stack), FluidStack.EMPTY);
            var match = level.recipeAccess().getRecipeFor(type, input, level);
            if (match.isEmpty()) return null;
            var recipe = match.get().value();
            if (((List<?>) recipe.getClass().getMethod("itemInputs").invoke(recipe)).size() != 1) return null;
            int ticks = (int) recipe.getClass().getMethod("time").invoke(recipe);
            var generators = Class.forName("rearth.oritech.config.OritechConfig").getField("generators").get(null);
            Object data = generators.getClass().getField("bioGeneratorData").get(generators);
            int power = ((ModConfigSpec.IntValue) data.getClass().getField("energyPerTick").get(data)).get();
            return ticks > 0 && power > 0 ? Fuel.ticks(ticks, power) : null;
        } catch (ReflectiveOperationException | LinkageError e) {
            LogUtils.getLogger().debug("Cannot read Oritech Biogenerator fuel", e);
            return null;
        }
    }
}
