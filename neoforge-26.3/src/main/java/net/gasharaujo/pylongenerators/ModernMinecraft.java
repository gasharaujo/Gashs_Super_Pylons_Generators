package net.gasharaujo.pylongenerators;

import net.gasharaujo.superpylons.block.PylonBlockEntityBase;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.item.ItemStack;
import java.util.Optional;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.component.CookingFuel;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.providers.number.ints.ResolvableInt;
import net.minecraft.world.phys.Vec3;
import net.minecraft.util.context.ContextKeySet;
import net.neoforged.neoforge.common.loot.NeoForgeLootContextParams;

final class ModernMinecraft {
    private static final ContextKeySet FUEL_CONTEXT = new ContextKeySet.Builder()
        .required(LootContextParams.ORIGIN)
        .required(LootContextParams.BLOCK_STATE)
        .optional(LootContextParams.BLOCK_ENTITY)
        .optional(NeoForgeLootContextParams.QUERIED_STACK)
        .build();

    private ModernMinecraft() {}

    static LightningBolt lightning(ServerLevel level) {
        return EntityTypes.LIGHTNING_BOLT.create(level, EntitySpawnReason.EVENT);
    }

    static int burnTime(ServerLevel level, PylonBlockEntityBase pylon, ItemStack stack) {
        if (!stack.has(DataComponents.COOKING_FUEL)) return 0;
        var parameters = new LootParams.Builder(level)
            .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pylon.getBlockPos()))
            .withParameter(LootContextParams.BLOCK_STATE, pylon.getBlockState())
            .withParameter(LootContextParams.BLOCK_ENTITY, pylon)
            .withParameter(NeoForgeLootContextParams.QUERIED_STACK, stack)
            .create(FUEL_CONTEXT);
        var context = new LootContext.Builder(parameters).create(Optional.empty());
        return ResolvableInt.getFromItem(stack, DataComponents.COOKING_FUEL, CookingFuel::burnTime, context, 0);
    }
}
