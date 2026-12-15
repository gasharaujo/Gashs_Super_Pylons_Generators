package net.gasharaujo.pylongenerators;

import java.math.BigDecimal;
import java.math.RoundingMode;
import net.gasharaujo.superpylons.block.PylonBlockEntityBase;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

public final class Generation {
    private Generation() {}

    public static void tick(PylonBlockEntityBase pylon, ServerLevel level) {
        var access = GeneratorAccess.of(pylon);
        var state = access.gspg$state();
        Generator kind = state.kind;
        if (kind == null || access.gspg$paused()) return;
        var modifiers = Modifiers.get(access);
        if (kind.burnsFuel) burn(pylon, level, state, modifiers);
        else switch (kind) {
            case SOLAR -> {
                if (seesSky(level, pylon.getBlockPos().above(), true)) credit(pylon, modifiers.passivePower(kind.power));
            }
            case LIGHTNING -> LightningGeneration.tick(pylon, level, modifiers);
            case BUDDING -> BuddingGeneration.tick(pylon, level, modifiers);
            default -> { }
        }
    }

    static boolean seesSky(ServerLevel level, BlockPos pos, boolean allowBedrock) {
        if (!allowBedrock) return level.canSeeSky(pos);
        BlockPos.MutableBlockPos cursor = pos.mutable();
        int height = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, pos.getX(), pos.getZ());
        int top = Math.min(Platform.topY(level), height);
        for (int y = pos.getY(); y < top; y++) {
            cursor.setY(y);
            var state = level.getBlockState(cursor);
            if (!state.is(Blocks.BEDROCK) && Platform.blocksBeacon(level, cursor, state)) return false;
        }
        return true;
    }

    public static int room(PylonBlockEntityBase pylon) {
        return Math.max(0, pylon.getEnergyCapacity() - pylon.getEnergy());
    }

    static int credit(PylonBlockEntityBase pylon, int requested) {
        if (requested <= 0) return 0;
        var state = GeneratorAccess.of(pylon).gspg$state();
        var definition = state.definition(pylon.getLevel());
        if (definition == null || definition.parameter("native_tick", 1) == 0) return 0;
        int power = state.kind.power;
        double multiplier = state.kind.burnsFuel ? 1 : definition.multiplier() * definition.value() / power;
        requested = (int) Math.min(Integer.MAX_VALUE, Math.round(requested * multiplier));
        if (requested <= 0) return 0;
        state.crediting = true;
        try {
            return Platform.credit(pylon, requested);
        } finally {
            state.crediting = false;
        }
    }

    private static void burn(PylonBlockEntityBase pylon, ServerLevel level, GeneratorState state, Modifiers mods) {
        int room = room(pylon);
        if (room <= 0) return;
        var definition = state.definition(level);
        if (definition == null) return;
        double scale = state.kind.power == 0 ? definition.multiplier() :
            definition.multiplier() * definition.value() / state.kind.power;
        if (scale == 0) return;
        BigDecimal factor = BigDecimal.valueOf(scale);
        int divisor = mods.fuelCost();
        BigDecimal cost = BigDecimal.valueOf(divisor);
        if (state.divisor != divisor) {
            state.remainder = state.divisor == 0 ? BigDecimal.ZERO : state.remainder.multiply(cost)
                .divide(BigDecimal.valueOf(state.divisor), 20, RoundingMode.DOWN);
            state.divisor = divisor;
        }
        if (state.remainder.compareTo(cost) >= 0) {
            int added = credit(pylon, wholeEnergy(state.remainder, cost, room));
            state.remainder = state.remainder.subtract(cost.multiply(BigDecimal.valueOf(added)));
            room -= added;
        }
        long budget = mods.burst() ? Long.MAX_VALUE : (long) divisor * mods.quantity();
        while (budget > 0 && room > 0) {
            BigDecimal remaining = cost.multiply(BigDecimal.valueOf(room)).subtract(state.remainder);
            if (state.fuel == 0) {
                Input input = input(pylon, level, state);
                if (input == null) return;
                BigDecimal power = mods.fuelPower(input.fuel.power()).multiply(factor);
                long required = burnUnits(remaining, power, budget);
                long wanted = divideUp(required, input.fuel.units());
                long consumed = input.consume.take(wanted);
                if (consumed <= 0) return;
                state.fuel = consumed * input.fuel.units();
                state.fuelPower = input.fuel.power();
            }
            BigDecimal power = mods.fuelPower(state.fuelPower).multiply(factor);
            long used = burnUnits(remaining, power, Math.min(budget, state.fuel));
            BigDecimal produced = power.multiply(BigDecimal.valueOf(used)).add(state.remainder);
            int added = credit(pylon, wholeEnergy(produced, cost, room));
            state.remainder = produced.subtract(cost.multiply(BigDecimal.valueOf(added)));
            state.fuel -= used;
            pylon.setChanged();
            room -= added;
            budget -= used;
        }
    }

    private static Input input(PylonBlockEntityBase pylon, ServerLevel level, GeneratorState state) {
        Generator kind = state.kind;
        if (kind.burnsItems() && pylon.getStoredCount() > 0) {
            ItemStack stack = pylon.getStoredItem();
            Fuel fuel = Fuel.item(kind, level, pylon, stack);
            if (fuel != null) {
                return new Input(fuel, wanted -> {
                    long used = GeneratorAccess.of(pylon).gspg$extractItem(stack, Math.min(wanted, pylon.getStoredCount()));
                    ItemStack remainder = Platform.fuelRemainder(stack);
                    if (!remainder.isEmpty()) {
                        for (long count = used; count > 0; count -= remainder.getMaxStackSize()) {
                            Block.popResource(level, pylon.getBlockPos(),
                                remainder.copyWithCount((int) Math.min(count, remainder.getMaxStackSize())));
                        }
                    }
                    return used;
                });
            }
        }
        if (kind == Generator.BIO && state.chemicalAmount > 0) {
            Fuel fuel = MekanismFuel.storedFuel(state);
            if (fuel != null) return new Input(fuel, wanted -> {
                long drained = Math.min(wanted, state.chemicalAmount);
                state.chemicalAmount -= drained;
                if (state.chemicalAmount == 0) state.chemical = "";
                return drained;
            });
        }
        if (kind.hasTank() && pylon.getFluidAmount() > 0) {
            Fuel fuel = Fuel.liquid(kind, level, pylon);
            if (fuel != null) return new Input(fuel, wanted -> Platform.useFluid(pylon, wanted, fuel.batch()));
        }
        return null;
    }

    public static void push(PylonBlockEntityBase pylon, ServerLevel level) {
        Direction[] faces = Direction.values();
        int offset = Math.floorMod(level.getGameTime(), faces.length);
        for (int i = 0; i < faces.length && pylon.getAvailableEnergy() > 0; i++) {
            Direction face = faces[(i + offset) % faces.length];
            BlockPos neighbor = pylon.getBlockPos().relative(face);
            if (!level.hasChunkAt(neighbor)) continue;
            if (level.getBlockEntity(neighbor) instanceof PylonBlockEntityBase other && GeneratorAccess.generator(other) != null) continue;
            Platform.push(pylon, level, neighbor, face.getOpposite());
        }
    }

    private static int wholeEnergy(BigDecimal energy, BigDecimal cost, int room) {
        return energy.divide(cost, 0, RoundingMode.DOWN).min(BigDecimal.valueOf(room)).intValueExact();
    }

    private static long burnUnits(BigDecimal energy, BigDecimal power, long limit) {
        return energy.divide(power, 0, RoundingMode.CEILING).min(BigDecimal.valueOf(limit)).longValueExact();
    }

    private static long divideUp(long amount, long by) { return 1 + (amount - 1) / by; }
    private record Input(Fuel fuel, Consume consume) {}
    @FunctionalInterface private interface Consume { long take(long wanted); }
}
