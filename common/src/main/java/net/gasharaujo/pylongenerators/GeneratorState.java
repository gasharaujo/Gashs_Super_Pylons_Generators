package net.gasharaujo.pylongenerators;

import java.math.BigDecimal;
import java.util.regex.Pattern;
import net.gasharaujo.superpylons.block.PylonUpgradeData;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.ItemStack;

public final class GeneratorState {
    private static final String KEY = "gspg:";
    private static final Pattern SAVED_ENERGY = Pattern.compile("[0-9]{1,25}(?:\\.[0-9]{1,20})?");
    public Generator kind;
    private String definitionId = "";
    private String itemId = "";

    public void install(Generator generator, PylonUpgradeData.Definition definition) {
        kind = generator;
        definitionId = definition.id();
        itemId = definition.item();
    }

    public PylonUpgradeData.Definition definition(Level level) {
        if (kind == null) return null;
        var definition = PylonUpgradeData.definition(level, definitionId.isEmpty() ? kind.definitionId() : definitionId);
        return definition != null && definition.addon().equals(kind.definitionId()) &&
            (itemId.isEmpty() || definition.item().equals(itemId)) ? definition : null;
    }

    public ItemStack upgradeItem() {
        if (kind == null) return ItemStack.EMPTY;
        if (itemId.isEmpty()) return kind.stack();
        var item = PylonUpgradeData.item(itemId);
        return item.isEmpty() ? kind.stack() : item;
    }

    public int capacity(Level level) {
        var definition = definition(level);
        int fallback = kind == null ? 0 : kind.buffer.value();
        return definition == null ? fallback : definition.parameter("capacity", fallback);
    }
    long fuel;
    BigDecimal fuelPower = BigDecimal.ZERO;
    BigDecimal remainder = BigDecimal.ZERO;
    int divisor;
    public boolean crediting;
    long nextLightning = Long.MIN_VALUE;
    public String chemical = "";
    public long chemicalAmount;
    private long chemicalTick = Long.MIN_VALUE;
    private long chemicalsReceived;
    private long chemicalsSent;

    long chemicalBudget(boolean input, long tick, long rate) {
        return tick != chemicalTick ? rate : Math.max(0, rate - (input ? chemicalsReceived : chemicalsSent));
    }

    void recordChemicalTransfer(boolean input, long tick, long amount) {
        if (tick != chemicalTick) {
            chemicalTick = tick;
            chemicalsReceived = 0;
            chemicalsSent = 0;
        }
        if (input) chemicalsReceived += amount;
        else chemicalsSent += amount;
    }

    public boolean hasFuel() { return fuel > 0 || chemicalAmount > 0; }

    public String save() {
        if (kind == null) return "";
        return KEY + kind.name() + ":" + fuel + ":" + fuelPower.stripTrailingZeros().toPlainString() + ":" +
            remainder.stripTrailingZeros().toPlainString() + ":" + divisor +
            ":" + chemicalAmount + ":" + chemical.replace(':', '/') + ":" + nextLightning + ":" + definitionId + "|" + itemId;
    }

    public void load(String saved) {
        kind = null;
        definitionId = "";
        itemId = "";
        fuel = 0;
        fuelPower = BigDecimal.ZERO;
        remainder = BigDecimal.ZERO;
        divisor = 0;
        chemicalAmount = 0;
        chemical = "";
        nextLightning = Long.MIN_VALUE;
        for (String token : saved.split(",")) {
            if (!token.startsWith(KEY)) continue;
            String[] fields = token.substring(KEY.length()).split(":", 9);
            if (fields.length < 8) continue;
            try {
                Generator loaded = Generator.valueOf(fields[0]);
                long amount = Math.max(0, Long.parseLong(fields[1]));
                BigDecimal power = savedEnergy(fields[2]);
                int scale = Math.max(0, Math.min(1025, Integer.parseInt(fields[4])));
                BigDecimal fraction = savedEnergy(fields[3]);
                long gas = Math.max(0, Long.parseLong(fields[5]));
                int separator = fields[6].indexOf('/');
                long due = Long.parseLong(fields[7]);
                if (loaded == Generator.BIO && separator > 0 && gas > 0) {
                    chemical = fields[6].substring(0, separator) + ":" + fields[6].substring(separator + 1);
                    chemicalAmount = gas;
                }
                kind = loaded;
                if (fields.length == 9) {
                    String[] identity = fields[8].split("\\|", 2);
                    definitionId = identity[0];
                    if (identity.length == 2) itemId = identity[1];
                }
                fuel = loaded.burnsFuel && power.signum() > 0 ? amount : 0;
                fuelPower = power;
                remainder = fraction;
                divisor = scale;
                nextLightning = due;
                return;
            } catch (IllegalArgumentException ignored) {
                // Ignore invalid saved generator records.
            }
        }
    }

    private static BigDecimal savedEnergy(String value) {
        return SAVED_ENERGY.matcher(value).matches() ? new BigDecimal(value) : BigDecimal.ZERO;
    }

    public static boolean isGeneratorToken(String token) { return token.startsWith(KEY); }
}
