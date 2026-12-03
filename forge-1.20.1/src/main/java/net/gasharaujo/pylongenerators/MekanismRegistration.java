package net.gasharaujo.pylongenerators;

import com.mojang.logging.LogUtils;
import net.gasharaujo.superpylons.block.PylonBlockEntityBase;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.IForgeRegistry;

final class MekanismRegistration {
    private static IForgeRegistry<?> registry;
    private static Capability<?> capability;

    private MekanismRegistration() {}

    static void register(IEventBus bus) {
        if (!ModList.get().isLoaded("mekanism")) return;
        MinecraftForge.EVENT_BUS.addGenericListener(BlockEntity.class, MekanismRegistration::attach);
    }

    private static void attach(AttachCapabilitiesEvent<BlockEntity> event) {
        if (!(event.getObject() instanceof PylonBlockEntityBase pylon)) return;
        if (capability == null && !initialize()) return;
        LazyOptional<Object> port = LazyOptional.of(() -> MekanismFuel.port(pylon));
        event.addCapability(Platform.id(Platform.ID, "chemical_fuel"), new ICapabilityProvider() {
            @Override public <T> LazyOptional<T> getCapability(Capability<T> requested, Direction side) {
                return requested == capability && GeneratorAccess.generator(pylon) == Generator.BIO ? port.cast() : LazyOptional.empty();
            }
        });
        event.addListener(port::invalidate);
    }

    private static boolean initialize() {
        try {
            registry = (IForgeRegistry<?>) Class.forName("mekanism.api.MekanismAPI").getMethod("gasRegistry").invoke(null);
            MekanismFuel.initialize(true, MekanismRegistration::chemical);
            capability = (Capability<?>) Class.forName("mekanism.common.capabilities.Capabilities").getField("GAS_HANDLER").get(null);
            return true;
        } catch (ReflectiveOperationException | LinkageError | ClassCastException e) {
            LogUtils.getLogger().warn("Mekanism gas support is unavailable", e);
            return false;
        }
    }

    static Object portAt(ServerLevel level, BlockPos pos, Direction side) {
        BlockEntity entity = level.getBlockEntity(pos);
        return entity == null || capability == null ? null : entity.getCapability(capability, side).orElse(null);
    }

    private static Object chemical(String name) {
        var id = ResourceLocation.tryParse(name);
        return name.isEmpty() || id == null ? null : registry.getValue(id);
    }

    @SuppressWarnings("unchecked")
    static String id(Object chemical) {
        var key = ((IForgeRegistry<Object>) registry).getKey(chemical);
        return key == null ? null : key.toString();
    }
}
