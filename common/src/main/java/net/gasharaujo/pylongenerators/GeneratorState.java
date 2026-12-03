package net.gasharaujo.pylongenerators;

public final class GeneratorState {
    private static final String KEY = "gspg:";
    public Generator kind;
    long fuel;
    int fuelPower;
    int remainder;
    int divisor;
    public boolean crediting;
    long nextLightning = Long.MIN_VALUE;
    public String chemical = "";
    public long chemicalAmount;
    public String chemicalFuelId = "";
    public int chemicalFuelTicks;
    public int chemicalFuelPower;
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
        return KEY + kind.name() + ":" + fuel + ":" + fuelPower + ":" + remainder + ":" + divisor +
            ":" + chemicalAmount + ":" + chemical.replace(':', '/') + ":" + nextLightning;
    }

    public void load(String saved) {
        kind = null;
        fuel = 0;
        fuelPower = 0;
        remainder = 0;
        divisor = 0;
        chemicalAmount = 0;
        chemical = "";
        chemicalFuelId = "";
        chemicalFuelTicks = 0;
        chemicalFuelPower = 0;
        nextLightning = Long.MIN_VALUE;
        for (String token : saved.split(",")) {
            if (!token.startsWith(KEY)) continue;
            String[] fields = token.substring(KEY.length()).split(":", -1);
            if (fields.length != 8) continue;
            try {
                Generator loaded = Generator.valueOf(fields[0]);
                long amount = Math.max(0, Long.parseLong(fields[1]));
                int power = Math.max(0, Math.min(100_000_000, Integer.parseInt(fields[2])));
                int scale = Math.max(0, Math.min(1025, Integer.parseInt(fields[4])));
                int fraction = Math.max(0, Math.min(100_000_000, Integer.parseInt(fields[3])));
                long gas = Math.max(0, Long.parseLong(fields[5]));
                int separator = fields[6].indexOf('/');
                long due = Long.parseLong(fields[7]);
                if (loaded == Generator.BIO && separator > 0 && gas > 0) {
                    chemical = fields[6].substring(0, separator) + ":" + fields[6].substring(separator + 1);
                    chemicalAmount = gas;
                }
                kind = loaded;
                fuel = loaded.burnsFuel && power > 0 ? amount : 0;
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

    public static boolean isGeneratorToken(String token) { return token.startsWith(KEY); }
}
