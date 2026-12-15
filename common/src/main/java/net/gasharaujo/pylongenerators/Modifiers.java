package net.gasharaujo.pylongenerators;

import java.math.BigDecimal;
import net.gasharaujo.superpylons.block.PylonUpgrade;

public record Modifiers(int speed, int quantity, int quantityTier, int interval, boolean enhanced) {
    static Modifiers get(GeneratorAccess pylon) {
        var entity = (net.gasharaujo.superpylons.block.PylonBlockEntityBase) pylon;
        var speed = entity.getUpgradeDefinition(PylonUpgrade.Slot.SPEED);
        return new Modifiers(speed == null ? 0 : speed.tier(),
            entity.upgradeValue(PylonUpgrade.Slot.QUANTITY, 1, 1, 4096), entity.processingQuantityTier(),
            entity.upgradeValue(PylonUpgrade.Slot.SPEED, 60, 1, 72_000), entity.hasSuperUpgrade());
    }

    public boolean burst() { return enhanced && quantityTier > 0; }
    public int fuelCost() { return 25 * (5 + (enhanced && !burst() ? 4 : 6) * speed); }
    public BigDecimal fuelPower(BigDecimal base) {
        return base.multiply(BigDecimal.valueOf((speed + 1) * (enhanced && !burst() ? 2 : 1)));
    }
    public int passivePower(int base) { return (int) Math.min(Integer.MAX_VALUE, (long) base * (speed + 1) * quantity * (enhanced ? 2 : 1)); }
    public int lightningPeriod() {
        return Math.max(1, interval * (quantityTier == 6 ? 20 : 1200) / (quantityTier + 1));
    }
}
