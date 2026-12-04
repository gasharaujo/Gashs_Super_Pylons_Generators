package net.gasharaujo.pylongenerators;

import java.math.BigDecimal;
import net.gasharaujo.superpylons.block.PylonUpgrade;

public record Modifiers(int speed, int quantity, int quantityTier, int interval, boolean enhanced) {
    static Modifiers get(GeneratorAccess pylon) {
        var speed = pylon.gspg$upgrade(PylonUpgrade.Slot.SPEED);
        var quantity = pylon.gspg$upgrade(PylonUpgrade.Slot.QUANTITY);
        return new Modifiers(speed == null ? 0 : speed.tier(), quantity == null ? 1 : quantity.value(),
            quantity == null ? 0 : quantity.tier(), speed == null ? 60 : speed.value(),
            pylon.gspg$upgrade(PylonUpgrade.Slot.SUPER) != null);
    }

    public boolean burst() { return enhanced && quantityTier > 0; }
    public int fuelCost() { return 25 * (5 + (enhanced && !burst() ? 4 : 6) * speed); }
    public BigDecimal fuelPower(BigDecimal base) {
        return base.multiply(BigDecimal.valueOf((speed + 1) * (enhanced && !burst() ? 2 : 1)));
    }
    public int passivePower(int base) { return base * (speed + 1) * quantity * (enhanced ? 2 : 1); }
    public int lightningPeriod() {
        return Math.max(1, interval * (quantityTier == 6 ? 20 : 1200) / (quantityTier + 1));
    }
}
