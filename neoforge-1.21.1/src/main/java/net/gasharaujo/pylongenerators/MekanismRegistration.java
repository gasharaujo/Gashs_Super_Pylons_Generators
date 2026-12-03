package net.gasharaujo.pylongenerators;

import com.mojang.logging.LogUtils;
import net.gasharaujo.superpylons.SuperPylonsMod;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.Registry;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

final class MekanismRegistration {
    private static Registry<?> registry;
    private static BlockCapability<Object, Direction> block;

    private MekanismRegistration() {}

    static void register(IEventBus bus) {
        if (ModList.get().isLoaded("mekanism")) bus.addListener(MekanismRegistration::registerPort);
    }

    @SuppressWarnings("unchecked")
    private static void registerPort(RegisterCapabilitiesEvent event) {
        try {
            Object chemicals = Class.forName("mekanism.api.MekanismAPI").getField("CHEMICAL_REGISTRY").get(null);
            registry = (Registry<?>) chemicals;
            MekanismFuel.initialize(false, MekanismRegistration::chemical);
            var capabilities = Class.forName("mekanism.common.capabilities.Capabilities").getField("CHEMICAL").get(null);
            block = (BlockCapability<Object, Direction>) capabilities.getClass().getMethod("block").invoke(capabilities);
            event.registerBlockEntity(block, SuperPylonsMod.SUPER_PYLON_ENTITY.get(), (pylon, side) ->
                GeneratorAccess.generator(pylon) == Generator.BIO ? MekanismFuel.port(pylon) : null);
        } catch (ReflectiveOperationException | LinkageError | ClassCastException e) {
            LogUtils.getLogger().warn("Mekanism chemical support is unavailable", e);
        }
    }

    static Object portAt(ServerLevel level, BlockPos pos, Direction side) {
        return block == null ? null : level.getCapability(block, pos, side);
    }

    private static Object chemical(String name) {
        var id = net.minecraft.resources.ResourceLocation.tryParse(name);
        return name.isEmpty() || id == null ? null : registry.get(id);
    }

    @SuppressWarnings("unchecked")
    static String id(Object chemical) {
        var key = ((Registry<Object>) registry).getKey(chemical);
        return key == null ? null : key.toString();
    }
}
