package net.gasharaujo.pylongenerators;

import java.util.HashSet;
import java.util.Set;
import java.util.WeakHashMap;
import net.gasharaujo.superpylons.block.PylonBlockEntityBase;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.block.LightningRodBlock;

public final class LightningGeneration {
    private static final int ROD_RANGE = 128;
    private static final WeakHashMap<ServerLevel, Set<BlockPos>> RODS = new WeakHashMap<>();

    private LightningGeneration() {}

    static void tick(PylonBlockEntityBase pylon, ServerLevel level, Modifiers mods) {
        Set<BlockPos> rods = RODS.computeIfAbsent(level, unused -> new HashSet<>());
        rods.add(pylon.getBlockPos());
        if (!mods.enhanced()) return;
        var state = GeneratorAccess.of(pylon).gspg$state();
        long now = level.getGameTime();
        int interval = mods.lightningPeriod();
        if (state.nextLightning < 0 || state.nextLightning > now + interval) {
            state.nextLightning = now + interval;
            pylon.setChanged();
            return;
        }
        if (now < state.nextLightning) return;
        state.nextLightning = now + interval;
        pylon.setChanged();
        if (!Generation.seesSky(level, pylon.getBlockPos().above(), false)) return;
        float chance = level.isThundering() ? 1 : level.isRaining() ? 0.5f : 0.25f;
        if (level.getRandom().nextFloat() < chance) Platform.strike(level, pylon.getBlockPos().above());
    }

    public static void forget(ServerLevel level, BlockPos pos) {
        Set<BlockPos> rods = RODS.get(level);
        if (rods != null) rods.remove(pos);
    }

    public static BlockPos redirect(ServerLevel level, BlockPos origin, BlockPos vanilla) {
        Set<BlockPos> rods = RODS.get(level);
        if (rods == null || rods.isEmpty()) return vanilla;
        double closest = ROD_RANGE * ROD_RANGE;
        if (level.getBlockState(vanilla.below()).getBlock() instanceof LightningRodBlock) closest = origin.distSqr(vanilla);
        BlockPos result = vanilla;
        for (var iterator = rods.iterator(); iterator.hasNext();) {
            BlockPos pos = iterator.next();
            var pylon = generatorAt(level, pos);
            if (pylon == null) {
                iterator.remove();
                continue;
            }
            BlockPos strike = pos.above();
            double distance = origin.distSqr(strike);
            if (distance >= closest || GeneratorAccess.of(pylon).gspg$paused() ||
                !Generation.seesSky(level, strike, false)) continue;
            closest = distance;
            result = strike;
        }
        return result;
    }

    public static void onStrike(ServerLevel level, LightningBolt bolt) {
        BlockPos pos = bolt.blockPosition();
        PylonBlockEntityBase pylon = generatorAt(level, pos);
        if (pylon == null) pylon = generatorAt(level, pos.below());
        if (pylon == null || GeneratorAccess.of(pylon).gspg$paused()) return;
        Generation.credit(pylon, Modifiers.get(GeneratorAccess.of(pylon)).passivePower(Generator.LIGHTNING.power));
    }

    private static PylonBlockEntityBase generatorAt(ServerLevel level, BlockPos pos) {
        return level.hasChunkAt(pos) && level.getBlockEntity(pos) instanceof PylonBlockEntityBase pylon &&
            GeneratorAccess.generator(pylon) == Generator.LIGHTNING ? pylon : null;
    }
}
