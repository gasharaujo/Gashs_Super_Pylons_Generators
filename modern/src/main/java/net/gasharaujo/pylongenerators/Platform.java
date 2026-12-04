package net.gasharaujo.pylongenerators;

import net.gasharaujo.superpylons.block.PylonBlockEntityBase;
import net.gasharaujo.superpylons.block.SuperPylonBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.energy.EnergyHandlerUtil;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

public final class Platform {
    public static final String ID = "gash_super_pylons_generators";
    public static final TagKey<Block> BUDDING_BLOCKS = TagKey.create(Registries.BLOCK, id(ID, "budding_blocks"));

    private Platform() {}

    static Identifier id(String namespace, String path) { return Identifier.fromNamespaceAndPath(namespace, path); }
    static String chemicalId(Object chemical) { return MekanismRegistration.id(chemical); }
    static boolean isServer(PylonBlockEntityBase pylon) { return pylon.getLevel() instanceof ServerLevel; }
    static Item item(Generator kind) { return GeneratorsMod.ITEMS_BY_KIND.get(kind).get(); }
    public static EnergyHandler energyPort(PylonBlockEntityBase pylon) {
        return ((SuperPylonBlockEntity) pylon).getEnergyHandler(null);
    }

    static int credit(PylonBlockEntityBase pylon, int requested) {
        try (var tx = Transaction.openRoot()) {
            int amount = energyPort(pylon).insert(requested, tx);
            tx.commit();
            return amount;
        }
    }

    static void push(PylonBlockEntityBase pylon, ServerLevel level, BlockPos pos, Direction side) {
        var target = level.getCapability(Capabilities.Energy.BLOCK, pos, side);
        EnergyHandlerUtil.move(energyPort(pylon), target, Integer.MAX_VALUE, null);
    }

    static Fluid fluid(PylonBlockEntityBase pylon) {
        var handler = ((SuperPylonBlockEntity) pylon).getFluidHandler();
        return handler == null ? Fluids.EMPTY : handler.getResource(0).getFluid();
    }

    static long useFluid(PylonBlockEntityBase pylon, long wanted, int batch) {
        var handler = ((SuperPylonBlockEntity) pylon).getFluidHandler();
        if (handler == null || wanted <= 0) return 0;
        var resource = handler.getResource(0);
        long available = Math.min(handler.getAmountAsLong(0), Integer.MAX_VALUE);
        int amount = (int) Math.min(available / batch, wanted) * batch;
        if (amount <= 0 || resource.isEmpty()) return 0;
        try (var tx = Transaction.openRoot()) {
            int moved = handler.extract(0, resource, amount, tx);
            if (moved != amount) return 0;
            tx.commit();
            return moved / batch;
        }
    }

    static int burnTime(ServerLevel level, PylonBlockEntityBase pylon, ItemStack stack) { return ModernMinecraft.burnTime(level, pylon, stack); }
    static ItemStack fuelRemainder(ItemStack stack) { var remainder = stack.getCraftingRemainder();
        return remainder == null ? ItemStack.EMPTY : remainder.create(); }

    static boolean acceptsBioLiquid(ServerLevel level, Fluid fluid) {
        return OritechFuel.accepts(level, fluid);
    }

    static Fuel bioLiquid(ServerLevel level, PylonBlockEntityBase pylon, Fluid fluid) {
        return OritechFuel.liquid(level, bioFluid(pylon));
    }

    private static FluidStack bioFluid(PylonBlockEntityBase pylon) {
        var handler = ((SuperPylonBlockEntity) pylon).getFluidHandler();
        if (handler == null) return FluidStack.EMPTY;
        int amount = (int) Math.min(Integer.MAX_VALUE, handler.getAmountAsLong(0));
        return amount > 0 ? handler.getResource(0).toStack(amount) : FluidStack.EMPTY;
    }

    static int topY(ServerLevel level) { return level.getMaxY() + 1; }
    static boolean blocksBeacon(ServerLevel level, BlockPos pos, BlockState state) { return state.getLightDampening() >= 15; }

    static void strike(ServerLevel level, BlockPos pos) {
        var lightning = ModernMinecraft.lightning(level);
        if (lightning == null) return;
        lightning.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
        level.addFreshEntity(lightning);
    }
}
