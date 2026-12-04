package net.gasharaujo.pylongenerators;

import java.math.BigDecimal;
import java.math.RoundingMode;
import net.gasharaujo.superpylons.block.PylonBlockEntityBase;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

public final class FuelRemaining {
    private static final String KEY = "tooltip.gash_super_pylons_generators.fuel_";

    private FuelRemaining() {}

    public static Component tooltip(PylonBlockEntityBase pylon) {
        var access = GeneratorAccess.of(pylon);
        var state = access.gspg$state();
        var mods = Modifiers.get(access);
        MutableComponent remaining;
        if (mods.burst()) {
            BigDecimal energy = BigDecimal.valueOf(state.fuel)
                .multiply(mods.fuelPower(state.fuelPower))
                .divide(BigDecimal.valueOf(mods.fuelCost()), 0, RoundingMode.DOWN);
            remaining = Component.translatable(KEY + "energy", energy.toPlainString());
        } else {
            long burnUnitsPerSecond = 20L * mods.fuelCost() * mods.quantity();
            String seconds = BigDecimal.valueOf(state.fuel)
                .divide(BigDecimal.valueOf(burnUnitsPerSecond), 1, RoundingMode.CEILING)
                .stripTrailingZeros().toPlainString();
            remaining = Component.translatable(KEY + "time", seconds);
        }
        if (pylon.getFluidAmount() > 0 && (state.kind == Generator.MAGMATIC ||
            state.kind == Generator.BIO && GeneratorRules.mayFuelBio(Platform.fluid(pylon)))) {
            remaining.append(" | ").append(Component.translatable(KEY + "liquid",
                pylon.getFluidAmount(), pylon.getFluidName()));
        }
        if (state.chemicalAmount > 0) {
            remaining.append(" | ").append(Component.translatable(KEY + "chemical", state.chemicalAmount));
        }
        return Component.translatable(KEY + "remaining", remaining);
    }
}
