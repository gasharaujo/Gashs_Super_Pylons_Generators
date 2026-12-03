package net.gasharaujo.pylongenerators;

import net.gasharaujo.superpylons.block.PylonBlockEntityBase;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.crafting.RecipeType;

final class ModernMinecraft {
    private ModernMinecraft() {}

    static LightningBolt lightning(ServerLevel level) {
        return EntityType.LIGHTNING_BOLT.create(level, EntitySpawnReason.EVENT);
    }

    static int burnTime(ServerLevel level, PylonBlockEntityBase pylon, ItemStack stack) {
        return stack.getBurnTime(RecipeType.SMELTING, level.fuelValues());
    }
}
