package net.gasharaujo.pylongenerators;

import net.gasharaujo.pylongenerators.mixin.PylonUpgradeRates;
import net.gasharaujo.superpylons.block.PylonBlockEntityBase;
import net.gasharaujo.superpylons.block.PylonUpgrade;
import net.gasharaujo.superpylons.block.PylonUpgradeData.Definition;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

public final class ChemicalTransfer {
    private static final int BASE_CAPACITY = 32_000;

    private ChemicalTransfer() {}

    public static long capacity(Definition storage) {
        return PylonBlockEntityBase.storageCapacity(BASE_CAPACITY, storage);
    }

    static long rate(PylonBlockEntityBase pylon) {
        var storage = GeneratorAccess.of(pylon).gspg$upgrade(PylonUpgrade.Slot.STORAGE);
        return PylonUpgradeRates.gspg$fluidTransfer(storage == null || storage.isStorageDowngrade() ? 0 : storage.tier());
    }

    public static long adjacent(PylonBlockEntityBase pylon, ServerLevel level, BlockPos neighbor,
                                boolean importing, long limit) {
        if (GeneratorAccess.generator(pylon) != Generator.BIO || !level.hasChunkAt(neighbor)) return 0;
        Object own = MekanismFuel.port(pylon);
        if (own == null) return 0;
        Object other = MekanismRegistration.portAt(level, neighbor, pylon.workDirection().getOpposite());
        return importing ? MekanismFuel.move(other, own, limit) : MekanismFuel.move(own, other, limit);
    }

    public static long between(PylonBlockEntityBase source, PylonBlockEntityBase target, long limit) {
        if (source == target || GeneratorAccess.generator(source) != Generator.BIO ||
            GeneratorAccess.generator(target) != Generator.BIO) return 0;
        return MekanismFuel.move(MekanismFuel.port(source), MekanismFuel.port(target), limit);
    }
}
