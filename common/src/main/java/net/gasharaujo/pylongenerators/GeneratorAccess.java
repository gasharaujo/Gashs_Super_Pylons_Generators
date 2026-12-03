package net.gasharaujo.pylongenerators;

import net.gasharaujo.superpylons.block.PylonBlockEntityBase;
import net.gasharaujo.superpylons.block.PylonUpgrade;

public interface GeneratorAccess {
    GeneratorState gspg$state();
    PylonUpgrade gspg$upgrade(PylonUpgrade.Slot slot);
    boolean gspg$paused();
    void gspg$sync();
    void gspg$invalidate();
    long gspg$extractItem(net.minecraft.world.item.ItemStack stack, long count);

    static GeneratorAccess of(PylonBlockEntityBase pylon) {
        return (GeneratorAccess) pylon;
    }

    static Generator generator(PylonBlockEntityBase pylon) {
        return of(pylon).gspg$state().kind;
    }
}
