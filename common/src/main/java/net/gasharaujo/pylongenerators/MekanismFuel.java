package net.gasharaujo.pylongenerators;

import com.mojang.logging.LogUtils;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.function.Function;
import net.gasharaujo.superpylons.block.PylonBlockEntityBase;

final class MekanismFuel {
    private static Api api;

    private MekanismFuel() {}

    static Class<?> initialize(boolean forge, Function<String, Object> resolve) throws ReflectiveOperationException {
        String prefix = "mekanism.api.chemical.";
        Class<?> handler = Class.forName(prefix + (forge ? "gas.IGasHandler" : "IChemicalHandler"));
        Class<?> stack = Class.forName(prefix + (forge ? "gas.GasStack" : "ChemicalStack"));
        Class<?> chemical = Class.forName(prefix + (forge ? "gas.Gas" : "Chemical"));
        Class<?> fuel = Class.forName(prefix + (forge ? "gas.attribute.GasAttributes$Fuel" : "attribute.ChemicalAttributes$Fuel"));
        Class<?> provider = forge ? Class.forName("mekanism.api.providers.IGasProvider") : chemical;
        Method energy = fuel.getMethod("getEnergyPerTick");
        api = new Api(handler, stack.getField("EMPTY").get(null), stack.getConstructor(provider, long.class),
            stack.getMethod("isEmpty"), stack.getMethod("getAmount"), stack.getMethod(forge ? "getType" : "getChemical"),
            chemical.getMethod("get", Class.class), fuel, fuel.getMethod("getBurnTicks"), energy,
            forge ? energy.getReturnType().getMethod("doubleValue") : null, resolve);
        return handler;
    }

    static Fuel storedFuel(GeneratorState state) {
        if (api == null || state.chemical.isEmpty()) return null;
        if (!state.chemical.equals(state.chemicalFuelId)) {
            Object chemical = api.resolve.apply(state.chemical);
            Fuel fuel = profile(chemical);
            if (fuel == null) return null;
            state.chemicalFuelId = state.chemical;
            state.chemicalFuelTicks = (int) (fuel.units() / Fuel.TICK);
            state.chemicalFuelPower = fuel.power();
        }
        return Fuel.ticks(state.chemicalFuelTicks, state.chemicalFuelPower);
    }

    static Object port(PylonBlockEntityBase pylon) {
        if (api == null) return null;
        Api bindings = api;
        return Proxy.newProxyInstance(bindings.handler.getClassLoader(), new Class<?>[]{bindings.handler},
            (proxy, method, arguments) -> {
                String name = method.getName();
                GeneratorState state = GeneratorAccess.of(pylon).gspg$state();
                boolean active = state.kind == Generator.BIO && !pylon.isRemoved();
                return switch (name) {
                    case "toString" -> "Bio Generator chemical tank";
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "equals" -> proxy == arguments[0];
                    case "getTanks", "getChemicalTanks" -> active ? 1 : 0;
                    case "getTankCapacity", "getChemicalTankCapacity" -> active && (int) arguments[0] == 0 ? capacity(pylon) : 0L;
                    case "getChemicalInTank" -> active && (int) arguments[0] == 0 ? stored(state) : bindings.empty;
                    case "setChemicalInTank" -> null;
                    case "isValid" -> active && (int) arguments[0] == 0 &&
                        profile(bindings.stackType.invoke(arguments[1])) != null;
                    case "insertChemical" -> {
                        if (method.isDefault() && arguments.length != 3) yield java.lang.reflect.InvocationHandler.invokeDefault(proxy, method, arguments);
                        Object input = arguments[1];
                        if (!active || (int) arguments[0] != 0 || !Platform.isServer(pylon) ||
                            (boolean) bindings.stackEmpty.invoke(input)) yield input;
                        yield insert(pylon, state, input, ((Enum<?>) arguments[2]).name().equals("EXECUTE"));
                    }
                    case "extractChemical" -> {
                        if (method.isDefault() && arguments.length != 3) yield java.lang.reflect.InvocationHandler.invokeDefault(proxy, method, arguments);
                        if (!active || (int) arguments[0] != 0 || !Platform.isServer(pylon)) yield bindings.empty;
                        long drained = Math.min(state.chemicalAmount, Math.max(0, (long) arguments[1]));
                        Object chemical = bindings.resolve.apply(state.chemical);
                        if (drained == 0 || chemical == null) yield bindings.empty;
                        if (((Enum<?>) arguments[2]).name().equals("EXECUTE")) {
                            state.chemicalAmount -= drained;
                            if (state.chemicalAmount == 0) state.chemical = "";
                            pylon.setChanged();
                        }
                        yield bindings.stackConstructor.newInstance(chemical, drained);
                    }
                    default -> method.isDefault() ? java.lang.reflect.InvocationHandler.invokeDefault(proxy, method, arguments) : null;
                };
            });
    }

    private static long capacity(PylonBlockEntityBase pylon) {
        return Math.max(0, Math.min(32_000, pylon.getFluidCapacity()));
    }

    private static Object stored(GeneratorState state) throws ReflectiveOperationException {
        if (state.chemicalAmount <= 0) return api.empty;
        Object chemical = api.resolve.apply(state.chemical);
        return chemical == null ? api.empty : api.stackConstructor.newInstance(chemical, state.chemicalAmount);
    }

    private static Object insert(PylonBlockEntityBase pylon, GeneratorState state, Object input, boolean execute)
        throws ReflectiveOperationException {
        Object chemical = api.stackType.invoke(input);
        String id = Platform.chemicalId(chemical);
        if (id == null || !state.chemical.isEmpty() && !state.chemical.equals(id)) return input;
        Fuel fuel = profile(chemical);
        if (fuel == null) return input;
        long amount = (long) api.stackAmount.invoke(input);
        long accepted = Math.min(amount, capacity(pylon) - state.chemicalAmount);
        if (accepted <= 0) return input;
        if (execute) {
            state.chemical = id;
            state.chemicalAmount += accepted;
            state.chemicalFuelId = id;
            state.chemicalFuelTicks = (int) (fuel.units() / Fuel.TICK);
            state.chemicalFuelPower = fuel.power();
            pylon.setChanged();
        }
        return accepted == amount ? api.empty : api.stackConstructor.newInstance(chemical, amount - accepted);
    }

    private static Fuel profile(Object chemical) {
        if (chemical == null) return null;
        try {
            Object data = api.attribute.invoke(chemical, api.fuelClass);
            if (data == null) return null;
            int ticks = (int) api.burnTicks.invoke(data);
            Object rate = api.power.invoke(data);
            double power = api.toDouble == null ? ((Number) rate).doubleValue() :
                (double) api.toDouble.invoke(rate) * Platform.mekanismFePerJoule();
            if (ticks <= 0 || power <= 0) return null;
            return Fuel.ticks(ticks, (int) Math.min(1_000_000, Math.max(1, Math.round(power))));
        } catch (ReflectiveOperationException e) {
            LogUtils.getLogger().debug("Cannot read Mekanism chemical fuel", e);
            return null;
        }
    }

    private record Api(Class<?> handler, Object empty, Constructor<?> stackConstructor, Method stackEmpty,
                       Method stackAmount, Method stackType, Method attribute, Class<?> fuelClass, Method burnTicks,
                       Method power, Method toDouble, Function<String, Object> resolve) {}
}
