package net.gasharaujo.pylongenerators;

import java.util.Locale;
import net.gasharaujo.superpylons.block.PylonUpgrade;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public enum Generator {
    REDSTONE(PylonUpgrade.ENERGY_1, 80, true),
    SLIME(PylonUpgrade.ENERGY_1, 60, true),
    SOLAR(PylonUpgrade.ENERGY_2, 35, false),
    MAGMATIC(PylonUpgrade.ENERGY_2, 60, true),
    COAL(PylonUpgrade.ENERGY_1, 60, true),
    BIO(PylonUpgrade.ENERGY_4, 0, true),
    LIGHTNING(PylonUpgrade.ENERGY_4, 40_000, false),
    BUDDING(PylonUpgrade.ENERGY_4, 1_000, false);

    public final PylonUpgrade buffer;
    public final int power;
    public final boolean burnsFuel;

    Generator(PylonUpgrade buffer, int power, boolean burnsFuel) {
        this.buffer = buffer;
        this.power = power;
        this.burnsFuel = burnsFuel;
    }

    public static Generator fromAddon(String name) {
        for (Generator generator : values()) {
            if (generator.definitionId().equals(name)) return generator;
        }
        return null;
    }

    public String definitionId() { return "gash_super_pylons_generators:" + id(); }

    public String id() { return name().toLowerCase(Locale.ROOT) + "_generator"; }
    public boolean hasTank() { return this == MAGMATIC || this == BIO; }
    public boolean burnsItems() { return this == REDSTONE || this == SLIME || this == COAL; }
    public ItemStack stack() { return new ItemStack(Platform.item(this)); }

    public static Generator from(Item item) {
        for (Generator kind : values()) if (Platform.item(kind) == item) return kind;
        return null;
    }
}
