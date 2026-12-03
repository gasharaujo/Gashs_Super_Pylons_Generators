package net.gasharaujo.pylongenerators.client;

import net.gasharaujo.pylongenerators.Generator;
import net.gasharaujo.pylongenerators.GeneratorAccess;
import net.gasharaujo.superpylons.block.PylonBlockEntityBase;

public final class GeneratorStamps {
    private static final ThreadLocal<Generator> CURRENT = new ThreadLocal<>();

    private GeneratorStamps() {}

    public static void begin(PylonBlockEntityBase pylon) {
        Generator generator = GeneratorAccess.generator(pylon);
        if (generator == null) end();
        else CURRENT.set(generator);
    }

    public static Generator current() { return CURRENT.get(); }
    public static void end() { CURRENT.remove(); }

    public static Generator take() {
        Generator generator = current();
        end();
        return generator;
    }
}
