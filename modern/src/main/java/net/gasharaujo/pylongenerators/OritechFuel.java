package net.gasharaujo.pylongenerators;

import com.mojang.logging.LogUtils;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

final class OritechFuel {
    private OritechFuel() {}

    static boolean accepts(ServerLevel level, Fluid fluid) {
        var type = recipeType();
        if (type == null) return false;
        try {
            for (var entry : level.recipeAccess().recipeMap().byType(type)) {
                var ingredient = fluidInput(entry.value());
                if (ingredient != null && ingredient.ingredient().fluids().stream().anyMatch(holder -> holder.value() == fluid)) {
                    return true;
                }
            }
        } catch (ReflectiveOperationException | LinkageError e) {
            LogUtils.getLogger().debug("Cannot read Oritech Fuel Generator fluid inputs", e);
        }
        return false;
    }

    static Fuel liquid(ServerLevel level, FluidStack stack) {
        var type = recipeType();
        if (type == null || stack.isEmpty()) return null;
        try {
            var input = (RecipeInput) Class.forName("rearth.oritech.init.recipes.OritechRecipeInput")
                .getConstructor(List.class, FluidStack.class).newInstance(List.of(), stack);
            var match = level.recipeAccess().getRecipeFor(type, input, level);
            if (match.isEmpty()) return null;
            var recipe = match.get().value();
            var ingredient = fluidInput(recipe);
            if (ingredient == null || !ingredient.test(stack)) return null;
            int ticks = (int) recipe.getClass().getMethod("time").invoke(recipe);
            var generators = Class.forName("rearth.oritech.config.OritechConfig").getField("generators").get(null);
            Object config = generators.getClass().getField("fuelGeneratorData").get(generators);
            int power = ((ModConfigSpec.IntValue) config.getClass().getField("energyPerTick").get(config)).get();
            return ticks > 0 && power > 0 ? new Fuel((long) ticks * Fuel.TICK, BigDecimal.valueOf(power), ingredient.amount()) : null;
        } catch (ReflectiveOperationException | LinkageError e) {
            LogUtils.getLogger().debug("Cannot read Oritech Fuel Generator fuel", e);
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    private static RecipeType<Recipe<RecipeInput>> recipeType() {
        return (RecipeType<Recipe<RecipeInput>>) BuiltInRegistries.RECIPE_TYPE.getValue(Platform.id("oritech", "fuel_generator"));
    }

    private static SizedFluidIngredient fluidInput(Recipe<?> recipe) throws ReflectiveOperationException {
        var ingredient = (Optional<?>) recipe.getClass().getMethod("fluidInput").invoke(recipe);
        return (SizedFluidIngredient) ingredient.orElse(null);
    }
}
