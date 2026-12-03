package net.gasharaujo.pylongenerators;

import java.util.ArrayDeque;
import net.gasharaujo.superpylons.block.PylonBlockEntityBase;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BuddingAmethystBlock;
import net.minecraft.world.level.block.state.BlockState;

public final class BuddingGeneration {
    private static final ThreadLocal<ArrayDeque<Tick>> TICKS = new ThreadLocal<>();

    private BuddingGeneration() {}

    static void tick(PylonBlockEntityBase pylon, ServerLevel level, Modifiers mods) {
        if (!mods.enhanced() || Generation.room(pylon) <= 0) return;
        if (Math.floorMod(level.getGameTime(), mods.interval()) != Math.floorMod(pylon.getBlockPos().hashCode(), mods.interval())) return;
        BlockPos source = pylon.getBlockPos().relative(pylon.workDirection());
        if (!level.hasChunkAt(source)) return;
        BlockState state = level.getBlockState(source);
        if (!budding(state)) return;
        for (int i = 0; i < mods.quantity(); i++) {
            if (Generation.room(pylon) <= 0 || level.getBlockState(source) != state) return;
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
        if (ticks == null && !budding(state)) return;
        if (ticks == null) {
            ticks = new ArrayDeque<>();
            TICKS.set(ticks);
        }
        Tick tick = new Tick(level, source.immutable());
        if (budding(state)) {
            for (var direction : net.minecraft.core.Direction.values()) {
                BlockPos pos = source.relative(direction);
                if (level.hasChunkAt(pos) && level.getBlockEntity(pos) instanceof PylonBlockEntityBase pylon &&
                    GeneratorAccess.generator(pylon) == Generator.BUDDING && pylon.workDirection() == direction.getOpposite()) {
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
        return target(level, pos) == null ? null : Blocks.AIR.defaultBlockState();
    }

    public static boolean intercept(Level level, BlockPos pos, BlockState result) {
        PylonBlockEntityBase pylon = target(level, pos);
        if (pylon == null) return false;
        var access = GeneratorAccess.of(pylon);
        if (!result.isAir() && result.getBlock() != pylon.getBlockState().getBlock() && !access.gspg$paused()) {
            var ticks = TICKS.get();
            TICKS.remove();
            try {
                Generation.credit(pylon, Modifiers.get(access).passivePower(Generator.BUDDING.power));
            } finally {
                TICKS.set(ticks);
            }
        }
        return true;
    }

    private static PylonBlockEntityBase target(Level level, BlockPos pos) {
        var ticks = TICKS.get();
        Tick tick = ticks == null ? null : ticks.peek();
        if (tick == null || tick.level != level || !tick.source.closerThan(pos, 1.01)) return null;
        for (var pylon : tick.pylons) if (pylon.getBlockPos().equals(pos)) return pylon;
        return null;
    }

    private record Tick(ServerLevel level, BlockPos source, java.util.List<PylonBlockEntityBase> pylons) {
        Tick(ServerLevel level, BlockPos source) { this(level, source, new java.util.ArrayList<>(2)); }
    }
}
