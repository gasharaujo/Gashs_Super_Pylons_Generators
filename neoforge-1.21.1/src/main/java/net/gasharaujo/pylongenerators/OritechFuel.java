package net.gasharaujo.pylongenerators;

import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.ModConfigSpec;

final class OritechFuel {
    private OritechFuel() {}

    static int rate() { return rate("bioGeneratorData", 64, BioFallback.rate()); }

    static Fuel item(ServerLevel level, ItemStack stack) {
        int power = rate();
        for (Recipe<?> recipe : recipes(level, "bio_generator")) {
            var ingredients = recipe.getIngredients();
            if (ingredients.size() == 1 && ingredients.getFirst().test(stack)) {
                int time = duration(recipe);
                if (time > 0) return Fuel.ticks(time, power);
            }
        }
        return null;
    }

    static Fuel liquid(ServerLevel level, Fluid fluid) {
        for (Recipe<?> recipe : recipes(level, "fuel_generator")) {
            try {
                Object ingredient = recipe.getClass().getMethod("getFluidInput").invoke(recipe);
                var type = ingredient.getClass();
                if (!(boolean) type.getMethod("matchesFluid", Fluid.class).invoke(ingredient, fluid)) continue;
                int time = duration(recipe);
                long amount = (long) type.getMethod("amount").invoke(ingredient);
                if (time > 0 && amount > 0 && amount <= Integer.MAX_VALUE) {
                    return new Fuel((long) time * Fuel.TICK, rate("fuelGeneratorData", 256, 256), (int) amount);
                }
            } catch (ReflectiveOperationException | LinkageError ignored) {
                return BioFallback.liquid(level, fluid);
            }
        }
        return BioFallback.liquid(level, fluid);
    }

    @SuppressWarnings("unchecked")
    private static List<Recipe<?>> recipes(ServerLevel level, String path) {
        RecipeType<?> type = BuiltInRegistries.RECIPE_TYPE.get(Platform.id("oritech", path));
        if (type == null) return List.of();
        return level.getRecipeManager().getAllRecipesFor((RecipeType<Recipe<RecipeInput>>) type).stream().<Recipe<?>>map(entry -> entry.value()).toList();
    }

    private static int duration(Recipe<?> recipe) {
        try {
            return (int) recipe.getClass().getMethod("getTime").invoke(recipe);
        } catch (ReflectiveOperationException | LinkageError ignored) {
            return 0;
        }
    }

    private static int rate(String machine, int configuredDefault, int absentDefault) {
        if (!ModList.get().isLoaded("oritech")) return absentDefault;
        try {
            var config = Class.forName("rearth.oritech.init.OritechConfig").getField("generators").get(null);
            Object data = config.getClass().getField(machine).get(config);
            return Math.max(1, ((ModConfigSpec.IntValue) data.getClass().getField("energyPerTick").get(data)).get());
        } catch (ReflectiveOperationException | LinkageError | IllegalStateException ignored) {
            return configuredDefault;
        }
    }
}
