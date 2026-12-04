package net.gasharaujo.pylongenerators;

import com.mojang.logging.LogUtils;
import java.math.BigDecimal;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.common.ModConfigSpec;

final class OritechFuel {
    private OritechFuel() {}

    static boolean accepts(ServerLevel level, Fluid fluid) {
        return find(level, fluid, Integer.MAX_VALUE) != null;
    }

    static Fuel liquid(ServerLevel level, Fluid fluid, long available) {
        var recipe = find(level, fluid, available);
        if (recipe == null) return null;
        try {
            var generators = Class.forName("rearth.oritech.init.OritechConfig").getField("generators").get(null);
            Object config = generators.getClass().getField("fuelGeneratorData").get(generators);
            int power = ((ModConfigSpec.IntValue) config.getClass().getField("energyPerTick").get(config)).get();
            return power > 0 ? new Fuel((long) recipe.ticks * Fuel.TICK, BigDecimal.valueOf(power), recipe.amount) : null;
        } catch (ReflectiveOperationException | LinkageError e) {
            LogUtils.getLogger().debug("Cannot read Oritech Fuel Generator settings", e);
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    private static RecipeFuel find(ServerLevel level, Fluid fluid, long available) {
        var type = (RecipeType<Recipe<RecipeInput>>) BuiltInRegistries.RECIPE_TYPE.get(Platform.id("oritech", "fuel_generator"));
        if (type == null) return null;
        try {
            for (var entry : level.getRecipeManager().getAllRecipesFor(type)) {
                var recipe = entry.value();
                var ingredient = recipe.getClass().getMethod("getFluidInput").invoke(recipe);
                if (!(boolean) ingredient.getClass().getMethod("matchesFluid", Fluid.class).invoke(ingredient, fluid)) continue;
                long amount = (long) ingredient.getClass().getMethod("amount").invoke(ingredient);
                if (amount <= 0 || amount > available || amount > Integer.MAX_VALUE) continue;
                int ticks = (int) recipe.getClass().getMethod("getTime").invoke(recipe);
                if (ticks > 0) return new RecipeFuel(ticks, (int) amount);
            }
        } catch (ReflectiveOperationException | LinkageError e) {
            LogUtils.getLogger().debug("Cannot read Oritech Fuel Generator recipes", e);
        }
        return null;
    }

    private record RecipeFuel(int ticks, int amount) {}
}
