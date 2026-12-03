package net.gasharaujo.pylongenerators;

import java.util.EnumMap;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

@Mod(Platform.ID)
public final class GeneratorsMod {
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, Platform.ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Platform.ID);
    static final EnumMap<Generator, Supplier<Item>> ITEMS_BY_KIND = new EnumMap<>(Generator.class);

    public GeneratorsMod(FMLJavaModLoadingContext context) {
        IEventBus bus = context.getModEventBus();
        for (Generator kind : Generator.values()) {
            ITEMS_BY_KIND.put(kind, ITEMS.register(kind.id(), () -> new GeneratorItem(new Item.Properties(), kind)));
        }
        TABS.register("generators", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup." + Platform.ID))
            .icon(() -> Generator.REDSTONE.stack())
            .displayItems((parameters, output) -> {
                for (Generator kind : Generator.values()) output.accept(kind.stack());
            }).build());
        ITEMS.register(bus);
        TABS.register(bus);
        MinecraftForge.EVENT_BUS.addListener(GeneratorsMod::lightning);
        MekanismRegistration.register(bus);
    }

    private static void lightning(EntityJoinLevelEvent event) {
        if (!event.loadedFromDisk() && event.getLevel() instanceof ServerLevel level && event.getEntity() instanceof LightningBolt bolt) {
            LightningGeneration.onStrike(level, bolt);
        }
    }

    private static final class GeneratorItem extends Item {
        private final Generator kind;

        private GeneratorItem(Properties properties, Generator kind) {
            super(properties);
            this.kind = kind;
        }

        @Override
        public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable("tooltip." + Platform.ID + "." + kind.id()));
        }
    }
}
