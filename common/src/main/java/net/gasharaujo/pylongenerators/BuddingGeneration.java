package net.gasharaujo.pylongenerators;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import net.gasharaujo.superpylons.block.PylonBlockEntityBase;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BuddingAmethystBlock;
import net.minecraft.world.level.block.state.BlockState;

public final class BuddingGeneration {
    private static final Direction[] FACES = Direction.values();
    private static final ThreadLocal<ArrayDeque<Tick>> TICKS = new ThreadLocal<>();

    private BuddingGeneration() {}

    static void tick(PylonBlockEntityBase pylon, ServerLevel level, Modifiers mods) {
        if (!mods.enhanced() || Generation.room(pylon) <= 0) return;
        if (Math.floorMod(level.getGameTime(), mods.interval()) != Math.floorMod(pylon.getBlockPos().hashCode(), mods.interval())) return;
        List<BlockPos> sources = new ArrayList<>(FACES.length);
        for (Direction face : FACES) {
            BlockPos source = pylon.getBlockPos().relative(face);
            if (level.hasChunkAt(source) && budding(level.getBlockState(source))) sources.add(source);
        }
        if (sources.isEmpty()) return;
        // Share the extra tick budget across adjacent budding blocks.
        int first = Math.floorMod(level.getGameTime() / mods.interval(), sources.size());
        for (int i = 0; i < mods.quantity(); i++) {
            if (Generation.room(pylon) <= 0) return;
            BlockPos source = sources.get((first + i) % sources.size());
            BlockState state = level.getBlockState(source);
            if (!budding(state)) continue;
            if (state.isRandomlyTicking()) state.randomTick(level, source, level.getRandom());
            else state.tick(level, source, level.getRandom());
        }
    }

    private static boolean budding(BlockState state) {
        return state.getBlock() instanceof BuddingAmethystBlock || state.is(Platform.BUDDING_BLOCKS) ||
            BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().contains("budding");
    }

    public static void enter(BlockState state, ServerLevel level, BlockPos source) {
        ArrayDeque<Tick> ticks = TICKS.get();
        boolean isBudding = budding(state);
        if (ticks == null && !isBudding) return;
        if (ticks == null) {
            ticks = new ArrayDeque<>();
            TICKS.set(ticks);
        }
        Tick tick = new Tick(level, source.immutable());
        if (isBudding) {
            for (Direction direction : FACES) {
                BlockPos pos = source.relative(direction);
                if (level.hasChunkAt(pos) && level.getBlockEntity(pos) instanceof PylonBlockEntityBase pylon &&
                    GeneratorAccess.generator(pylon) == Generator.BUDDING) {
                    tick.pylons.add(pylon);
                }
            }
        }
        ticks.push(tick);
    }

    public static void exit() {
        var ticks = TICKS.get();
        if (ticks != null) {
            ticks.pop();
            if (ticks.isEmpty()) TICKS.remove();
        }
    }

    public static BlockState probe(Level level, BlockPos pos) {
        Tick tick = adjacentTick(level, pos);
        return tick == null || tick.pylonAt(pos) == null ? null : Blocks.AIR.defaultBlockState();
    }

    public static boolean intercept(Level level, BlockPos pos, BlockState result) {
        Tick tick = adjacentTick(level, pos);
        if (tick == null) return false;
        PylonBlockEntityBase target = tick.pylonAt(pos);
        if (target == null) {
            if (result.isAir() || result == level.getBlockState(pos)) return false;
        } else if (result.isAir() || result.getBlock() == target.getBlockState().getBlock()) {
            return true;
        }
        PylonBlockEntityBase recipient = tick.recipient(target);
        if (recipient != null) creditGrowth(recipient);
        return true;
    }

    private static boolean canReceiveGrowth(PylonBlockEntityBase pylon) {
        return pylon != null && !pylon.isRemoved() && !GeneratorAccess.of(pylon).gspg$paused() && Generation.room(pylon) > 0;
    }

    private static void creditGrowth(PylonBlockEntityBase pylon) {
        var ticks = TICKS.get();
        TICKS.remove();
        try {
            Generation.credit(pylon, Modifiers.get(GeneratorAccess.of(pylon)).passivePower(Generator.BUDDING.power));
        } finally {
            TICKS.set(ticks);
        }
    }

    private static Tick adjacentTick(Level level, BlockPos pos) {
        var ticks = TICKS.get();
        Tick tick = ticks == null ? null : ticks.peek();
        if (tick == null || tick.level != level || tick.pylons.isEmpty() ||
            tick.source.equals(pos) || !tick.source.closerThan(pos, 1.01)) return null;
        return tick;
    }

    private record Tick(ServerLevel level, BlockPos source, List<PylonBlockEntityBase> pylons) {
        Tick(ServerLevel level, BlockPos source) { this(level, source, new ArrayList<>(2)); }

        PylonBlockEntityBase pylonAt(BlockPos pos) {
            for (var pylon : pylons) if (pylon.getBlockPos().equals(pos)) return pylon;
            return null;
        }

        PylonBlockEntityBase recipient(PylonBlockEntityBase target) {
            if (canReceiveGrowth(target)) return target;
            for (var pylon : pylons) if (canReceiveGrowth(pylon)) return pylon;
            return null;
        }
    }
}
