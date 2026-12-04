package net.gasharaujo.pylongenerators;

import java.math.BigDecimal;
import java.util.regex.Pattern;

public final class GeneratorState {
    private static final String KEY = "gspg:";
    private static final Pattern SAVED_ENERGY = Pattern.compile("[0-9]{1,25}(?:\\.[0-9]{1,20})?");
    public Generator kind;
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
            ":" + chemicalAmount + ":" + chemical.replace(':', '/') + ":" + nextLightning;
    }

    public void load(String saved) {
        kind = null;
        fuel = 0;
        fuelPower = BigDecimal.ZERO;
        remainder = BigDecimal.ZERO;
        divisor = 0;
        chemicalAmount = 0;
        chemical = "";
        nextLightning = Long.MIN_VALUE;
        for (String token : saved.split(",")) {
            if (!token.startsWith(KEY)) continue;
            String[] fields = token.substring(KEY.length()).split(":", -1);
            if (fields.length != 8) continue;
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
