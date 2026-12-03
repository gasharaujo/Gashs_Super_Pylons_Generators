package net.gasharaujo.pylongenerators;

import net.gasharaujo.superpylons.block.PylonBlockEntityBase;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

record Fuel(long units, int power, int batch) {
    static final int TICK = 125;
    static final int LAVA_MB = 5;

    static Fuel item(Generator kind, ServerLevel level, PylonBlockEntityBase pylon, ItemStack stack) {
        if (stack.isEmpty()) return null;
        return switch (kind) {
            case REDSTONE -> stack.is(Items.REDSTONE) ? ticks(160, 80) :
                stack.is(Items.REDSTONE_BLOCK) ? ticks(1440, 80) : null;
            case SLIME -> stack.is(Items.SLIME_BALL) ? ticks(320, 60) :
                stack.is(Items.SLIME_BLOCK) ? ticks(2880, 60) : null;
            case COAL -> furnace(level, pylon, stack, kind.power);
            case BIO -> {
                Fuel bio = Platform.bioItem(level, stack);
                yield bio != null ? bio : furnace(level, pylon, stack, Platform.bioRate());
            }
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

    static Fuel liquid(Generator kind, ServerLevel level, Fluid fluid) {
        if (kind == Generator.MAGMATIC && fluid == Fluids.LAVA) return new Fuel(LAVA_MB, 60, 1);
        if (kind != Generator.BIO) return null;
        if (fluid == Fluids.LAVA) return new Fuel(LAVA_MB, Platform.bioRate(), 1);
        return Platform.bioLiquid(level, fluid);
    }

    static Fuel ticks(int ticks, int power) {
        return new Fuel((long) ticks * TICK, power, 1);
    }
}
