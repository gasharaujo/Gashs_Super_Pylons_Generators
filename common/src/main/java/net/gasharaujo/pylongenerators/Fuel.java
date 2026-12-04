package net.gasharaujo.pylongenerators;

import java.math.BigDecimal;
import net.gasharaujo.superpylons.block.PylonBlockEntityBase;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

record Fuel(long units, BigDecimal power, int batch) {
    static final int TICK = 125;
    static final int LAVA_MB = 50;

    static Fuel item(Generator kind, ServerLevel level, PylonBlockEntityBase pylon, ItemStack stack) {
        if (stack.isEmpty()) return null;
        return switch (kind) {
            case REDSTONE -> stack.is(Items.REDSTONE) ? ticks(160, 80) :
                stack.is(Items.REDSTONE_BLOCK) ? ticks(1440, 80) : null;
            case SLIME -> stack.is(Items.SLIME_BALL) ? ticks(320, 60) :
                stack.is(Items.SLIME_BLOCK) ? ticks(2880, 60) : null;
            case COAL -> furnace(level, pylon, stack, kind.power);
            default -> null;
        };
    }

    static Fuel furnace(ServerLevel level, PylonBlockEntityBase pylon, ItemStack item, int power) {
        int ticks = Platform.burnTime(level, pylon, item);
        if (ticks > 0 && item.getItem() instanceof net.minecraft.world.item.BlockItem) {
            ticks = CompressedFuel.burnTime(level, pylon, item, ticks);
        }
        return ticks > 0 ? ticks(ticks, power) : null;
    }

    static Fuel liquid(Generator kind, ServerLevel level, PylonBlockEntityBase pylon) {
        var fluid = Platform.fluid(pylon);
        if (kind == Generator.MAGMATIC) {
            return GeneratorRules.acceptsFluid(pylon, kind, fluid) ? new Fuel(LAVA_MB, BigDecimal.valueOf(kind.power), 1) : null;
        }
        return kind == Generator.BIO && GeneratorRules.mayFuelBio(fluid) ? Platform.bioLiquid(level, pylon, fluid) : null;
    }

    static Fuel ticks(int ticks, int power) {
        return ticks(ticks, BigDecimal.valueOf(power));
    }

    static Fuel ticks(int ticks, BigDecimal power) {
        return new Fuel((long) ticks * TICK, power, 1);
    }
}
