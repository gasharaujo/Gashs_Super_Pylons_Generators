package net.gasharaujo.pylongenerators;

import net.gasharaujo.superpylons.block.PylonBlockEntityBase;
import net.gasharaujo.superpylons.block.SuperPylonBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

public final class Platform {
    public static final String ID = "gash_super_pylons_generators";
    public static final TagKey<Block> BUDDING_BLOCKS = TagKey.create(Registries.BLOCK, id(ID, "budding_blocks"));

    private Platform() {}

    static ResourceLocation id(String namespace, String path) { return ResourceLocation.fromNamespaceAndPath(namespace, path); }
    static String chemicalId(Object chemical) { return MekanismRegistration.id(chemical); }
    static boolean isServer(PylonBlockEntityBase pylon) { return pylon.getLevel() instanceof ServerLevel; }
    static double mekanismFePerJoule() { return 1.0; }
    static Item item(Generator kind) { return GeneratorsMod.ITEMS_BY_KIND.get(kind).get(); }
    public static IEnergyStorage energyPort(PylonBlockEntityBase pylon) {
        return ((SuperPylonBlockEntity) pylon).getEnergyHandler(null);
    }

    static int credit(PylonBlockEntityBase pylon, int requested) {
        return energyPort(pylon).receiveEnergy(requested, false);
    }

    static void push(PylonBlockEntityBase pylon, ServerLevel level, BlockPos pos, Direction side) {
        var target = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, side);
        if (target == null) return;
        var source = energyPort(pylon);
        int offered = source.extractEnergy(Integer.MAX_VALUE, true);
        if (offered > 0) source.extractEnergy(target.receiveEnergy(offered, false), false);
    }

    static Fluid fluid(PylonBlockEntityBase pylon) {
        var handler = ((SuperPylonBlockEntity) pylon).getFluidHandler();
        return handler == null ? Fluids.EMPTY : handler.getFluidInTank(0).getFluid();
    }

    static long useFluid(PylonBlockEntityBase pylon, long wanted, int batch) {
        var handler = ((SuperPylonBlockEntity) pylon).getFluidHandler();
        if (handler == null || wanted <= 0) return 0;
        var resource = handler.getFluidInTank(0);
        int amount = (int) Math.min(resource.getAmount() / batch, wanted) * batch;
        if (amount <= 0 || resource.isEmpty()) return 0;
        FluidStack request = resource.copy();
        request.setAmount(amount);
        return handler.drain(request, IFluidHandler.FluidAction.EXECUTE).getAmount() / batch;
    }

    static int burnTime(ServerLevel level, PylonBlockEntityBase pylon, ItemStack stack) { return stack.getBurnTime(RecipeType.SMELTING); }
    static ItemStack fuelRemainder(ItemStack stack) { return stack.getCraftingRemainingItem(); }

    static int bioRate() { return OritechFuel.rate(); }
    static Fuel bioItem(ServerLevel level, ItemStack item) { return OritechFuel.item(level, item); }
    static Fuel bioLiquid(ServerLevel level, Fluid fluid) { return OritechFuel.liquid(level, fluid); }

    public static boolean acceptsBioLiquid(PylonBlockEntityBase pylon, Fluid fluid) {
        if (fluid == Fluids.EMPTY) return false;
        return BioFallback.tagged(fluid) || pylon.getLevel() instanceof ServerLevel server && bioLiquid(server, fluid) != null;
    }

    static int topY(ServerLevel level) { return level.getMaxBuildHeight(); }
    static boolean blocksBeacon(ServerLevel level, BlockPos pos, BlockState state) { return state.getLightBlock(level, pos) >= 15; }

    static void strike(ServerLevel level, BlockPos pos) {
        var lightning = EntityType.LIGHTNING_BOLT.create(level);
        if (lightning == null) return;
        lightning.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
        level.addFreshEntity(lightning);
    }
}
