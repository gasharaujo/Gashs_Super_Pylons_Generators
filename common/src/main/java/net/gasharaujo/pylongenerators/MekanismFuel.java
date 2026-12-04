package net.gasharaujo.pylongenerators;

import com.mojang.logging.LogUtils;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.InvocationHandler;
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
        Class<?> action = Class.forName("mekanism.api.Action");
        Method energy = fuel.getMethod("getEnergyPerTick");
        Method extract = handler.getMethod("extractChemical", long.class, action);
        Method insert = java.util.Arrays.stream(handler.getMethods())
            .filter(method -> method.getName().equals("insertChemical") && method.getParameterCount() == 2)
            .findFirst().orElseThrow(NoSuchMethodException::new);
        api = new Api(handler, stack.getField("EMPTY").get(null), stack.getConstructor(provider, long.class),
            stack.getMethod("isEmpty"), stack.getMethod("getAmount"), stack.getMethod(forge ? "getType" : "getChemical"),
            chemical.getMethod("get", Class.class), fuel, fuel.getMethod("getBurnTicks"), energy,
            forge ? energy.getReturnType().getMethod("doubleValue") : null,
            insert, extract, action.getField("EXECUTE").get(null), action.getField("SIMULATE").get(null), resolve);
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
                        if (method.isDefault() && arguments.length != 3) yield InvocationHandler.invokeDefault(proxy, method, arguments);
                        Object input = arguments[1];
                        if (!active || (int) arguments[0] != 0 || !Platform.isServer(pylon) ||
                            (boolean) bindings.stackEmpty.invoke(input)) yield input;
                        yield insert(pylon, state, input, ((Enum<?>) arguments[2]).name().equals("EXECUTE"));
                    }
                    case "extractChemical" -> {
                        if (method.isDefault() && arguments.length != 3) yield InvocationHandler.invokeDefault(proxy, method, arguments);
                        if (!active || (int) arguments[0] != 0 || !Platform.isServer(pylon)) yield bindings.empty;
                        long tick = pylon.getLevel().getGameTime();
                        long requested = Math.max(0, (long) arguments[1]);
                        long allowed = state.chemicalBudget(false, tick, ChemicalTransfer.rate(pylon));
                        long drained = Math.min(Math.min(allowed, state.chemicalAmount), requested);
                        Object chemical = bindings.resolve.apply(state.chemical);
                        if (drained == 0 || chemical == null) yield bindings.empty;
                        if (((Enum<?>) arguments[2]).name().equals("EXECUTE")) {
                            state.chemicalAmount -= drained;
                            state.recordChemicalTransfer(false, tick, drained);
                            if (state.chemicalAmount == 0) state.chemical = "";
                            GeneratorAccess.of(pylon).gspg$sync();
                        }
                        yield bindings.stackConstructor.newInstance(chemical, drained);
                    }
                    default -> method.isDefault() ? InvocationHandler.invokeDefault(proxy, method, arguments) : null;
                };
            });
    }

    private static long capacity(PylonBlockEntityBase pylon) {
        return Math.max(0, pylon.getFluidCapacity());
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
        long tick = pylon.getLevel().getGameTime();
        long allowed = state.chemicalBudget(true, tick, ChemicalTransfer.rate(pylon));
        long accepted = Math.min(Math.min(allowed, amount), capacity(pylon) - state.chemicalAmount);
        if (accepted <= 0) return input;
        if (execute) {
            state.chemical = id;
            state.chemicalAmount += accepted;
            state.recordChemicalTransfer(true, tick, accepted);
            state.chemicalFuelId = id;
            state.chemicalFuelTicks = (int) (fuel.units() / Fuel.TICK);
            state.chemicalFuelPower = fuel.power();
            GeneratorAccess.of(pylon).gspg$sync();
        }
        return accepted == amount ? api.empty : api.stackConstructor.newInstance(chemical, amount - accepted);
    }

    static long move(Object source, Object target, long limit) {
        if (source == null || target == null || limit <= 0) return 0;
        try {
            Object offered = api.extract.invoke(source, limit, api.simulate);
            long available = (long) api.stackAmount.invoke(offered);
            if (available == 0) return 0;
            Object rejected = api.insert.invoke(target, offered, api.simulate);
            long accepted = available - (long) api.stackAmount.invoke(rejected);
            if (accepted <= 0) return 0;
            Object extracted = api.extract.invoke(source, accepted, api.execute);
            long drained = (long) api.stackAmount.invoke(extracted);
            if (drained == 0) return 0;
            Object remainder = api.insert.invoke(target, extracted, api.execute);
            long left = (long) api.stackAmount.invoke(remainder);
            if (left > 0) api.insert.invoke(source, remainder, api.execute);
            return drained - left;
        } catch (ReflectiveOperationException e) {
            LogUtils.getLogger().debug("Cannot transfer Mekanism chemical fuel", e);
            return 0;
        }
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
                       Method power, Method toDouble, Method insert, Method extract, Object execute, Object simulate,
                       Function<String, Object> resolve) {}
}
