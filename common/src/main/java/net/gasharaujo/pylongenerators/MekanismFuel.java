package net.gasharaujo.pylongenerators;

import com.mojang.logging.LogUtils;
import java.math.BigDecimal;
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
        Class<?> provider = forge ? Class.forName("mekanism.api.providers.IGasProvider") : chemical;
        Class<?> action = Class.forName("mekanism.api.Action");
        Method stackType = stack.getMethod(forge ? "getType" : "getChemical");
        FuelReader fuel = forge ? gasFuel(chemical, stackType) : chemicalFuel(stack);
        Method extract = handler.getMethod("extractChemical", long.class, action);
        Method insert = java.util.Arrays.stream(handler.getMethods())
            .filter(method -> method.getName().equals("insertChemical") && method.getParameterCount() == 2)
            .findFirst().orElseThrow(NoSuchMethodException::new);
        api = new Api(handler, stack.getField("EMPTY").get(null), stack.getConstructor(provider, long.class),
            stack.getMethod("isEmpty"), stack.getMethod("getAmount"), stackType, fuel,
            insert, extract, action.getField("EXECUTE").get(null), action.getField("SIMULATE").get(null), resolve);
        return handler;
    }

    static Fuel storedFuel(GeneratorState state) {
        if (api == null || state.chemical.isEmpty()) return null;
        try {
            Object chemical = api.resolve.apply(state.chemical);
            return chemical == null ? null : profile(api.stackConstructor.newInstance(chemical, 1L));
        } catch (ReflectiveOperationException e) {
            LogUtils.getLogger().debug("Cannot read stored Mekanism fuel", e);
            return null;
        }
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
                        profile(arguments[1]) != null;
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
        if (profile(input) == null) return input;
        long amount = (long) api.stackAmount.invoke(input);
        long tick = pylon.getLevel().getGameTime();
        long allowed = state.chemicalBudget(true, tick, ChemicalTransfer.rate(pylon));
        long accepted = Math.min(Math.min(allowed, amount), capacity(pylon) - state.chemicalAmount);
        if (accepted <= 0) return input;
        if (execute) {
            state.chemical = id;
            state.chemicalAmount += accepted;
            state.recordChemicalTransfer(true, tick, accepted);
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

    private static Fuel profile(Object stack) {
        try {
            return api.fuel.read(stack);
        } catch (ReflectiveOperationException e) {
            LogUtils.getLogger().debug("Cannot read Mekanism chemical fuel", e);
            return null;
        }
    }

    private static FuelReader gasFuel(Class<?> gas, Method stackType) throws ReflectiveOperationException {
        Class<?> fuel = Class.forName("mekanism.api.chemical.gas.attribute.GasAttributes$Fuel");
        Method attribute = gas.getMethod("get", Class.class);
        Method ticks = fuel.getMethod("getBurnTicks");
        Method energy = fuel.getMethod("getEnergyPerTick");
        Class<?> units = Class.forName("mekanism.common.util.UnitDisplayUtils$EnergyUnit");
        Object forgeEnergy = units.getField("FORGE_ENERGY").get(null);
        Method convert = units.getMethod("convertTo", energy.getReturnType());
        return stack -> {
            Object data = attribute.invoke(stackType.invoke(stack), fuel);
            if (data == null) return null;
            BigDecimal power = new BigDecimal(convert.invoke(forgeEnergy, energy.invoke(data)).toString());
            return power.signum() > 0 ? Fuel.ticks(Math.max(1, (int) ticks.invoke(data)), power) : null;
        };
    }

    private static FuelReader chemicalFuel(Class<?> stack) throws ReflectiveOperationException {
        FuelReader legacy = legacyChemicalFuel(stack);
        try {
            Class<?> types = Class.forName("mekanism.api.datamaps.IMekanismDataMapTypes");
            Class<?> fuel = Class.forName("mekanism.api.datamaps.chemical.attribute.ChemicalFuel");
            var instance = types.getField("INSTANCE");
            Method map = types.getMethod("chemicalFuel");
            Method attribute = stack.getMethod("getData", map.getReturnType());
            Method ticks = fuel.getMethod("burnTicks");
            Method energy = fuel.getMethod("energyPerTick");
            return value -> {
                Object data = attribute.invoke(value, map.invoke(instance.get(null)));
                return data == null ? legacy.read(value) : chemicalProfile(data, ticks, energy);
            };
        } catch (ClassNotFoundException e) {
            return legacy;
        }
    }

    private static FuelReader legacyChemicalFuel(Class<?> stack) throws ReflectiveOperationException {
        Class<?> fuel;
        try {
            fuel = Class.forName("mekanism.api.chemical.attribute.ChemicalAttributes$Fuel");
        } catch (ClassNotFoundException e) {
            return value -> null;
        }
        Method attribute;
        try {
            attribute = stack.getMethod("getLegacy", Class.class);
        } catch (NoSuchMethodException e) {
            attribute = stack.getMethod("get", Class.class);
        }
        Method legacyAttribute = attribute;
        Method ticks = fuel.getMethod("getBurnTicks");
        Method energy = fuel.getMethod("getEnergyPerTick");
        return value -> {
            Object data = legacyAttribute.invoke(value, fuel);
            return data == null ? null : chemicalProfile(data, ticks, energy);
        };
    }

    private static Fuel chemicalProfile(Object data, Method ticks, Method energy) throws ReflectiveOperationException {
        long power = ((Number) energy.invoke(data)).longValue();
        return power > 0 ? Fuel.ticks(Math.max(1, (int) ticks.invoke(data)), BigDecimal.valueOf(power)) : null;
    }

    @FunctionalInterface
    private interface FuelReader {
        Fuel read(Object stack) throws ReflectiveOperationException;
    }

    private record Api(Class<?> handler, Object empty, Constructor<?> stackConstructor, Method stackEmpty,
                       Method stackAmount, Method stackType, FuelReader fuel,
                       Method insert, Method extract, Object execute, Object simulate,
                       Function<String, Object> resolve) {}
}
