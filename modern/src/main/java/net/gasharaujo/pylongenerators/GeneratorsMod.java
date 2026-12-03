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
import net.minecraft.world.item.component.TooltipDisplay;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(Platform.ID)
public final class GeneratorsMod {
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, Platform.ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Platform.ID);
    static final EnumMap<Generator, Supplier<Item>> ITEMS_BY_KIND = new EnumMap<>(Generator.class);

    public GeneratorsMod(IEventBus bus) {
        for (Generator kind : Generator.values()) {
            ITEMS_BY_KIND.put(kind, ITEMS.register(kind.id(), () -> new GeneratorItem(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, Platform.id(Platform.ID, kind.id()))), kind)));
        }
        TABS.register("generators", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup." + Platform.ID))
            .icon(() -> Generator.REDSTONE.stack())
            .displayItems((parameters, output) -> {
                for (Generator kind : Generator.values()) output.accept(kind.stack());
            }).build());
        ITEMS.register(bus);
        TABS.register(bus);
        NeoForge.EVENT_BUS.addListener(GeneratorsMod::lightning);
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
        public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
            lines.accept(Component.translatable("tooltip." + Platform.ID + "." + kind.id()));
        }
    }
}
