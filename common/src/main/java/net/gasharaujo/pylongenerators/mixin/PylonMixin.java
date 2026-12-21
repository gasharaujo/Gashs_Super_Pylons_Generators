package net.gasharaujo.pylongenerators.mixin;

import java.util.stream.Collector;
import java.util.stream.Stream;
import net.gasharaujo.pylongenerators.ChemicalTransfer;
import net.gasharaujo.pylongenerators.Generation;
import net.gasharaujo.pylongenerators.Generator;
import net.gasharaujo.pylongenerators.GeneratorAccess;
import net.gasharaujo.pylongenerators.GeneratorState;
import net.gasharaujo.pylongenerators.LightningGeneration;
import net.gasharaujo.pylongenerators.GeneratorRules;
import net.gasharaujo.superpylons.block.PylonBlockEntityBase;
import net.gasharaujo.superpylons.block.PylonUpgrade;
import net.gasharaujo.superpylons.block.PylonUpgradeData;
import net.gasharaujo.superpylons.block.PylonUpgradeData.Definition;
import net.gasharaujo.superpylons.block.PylonWire;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = PylonBlockEntityBase.class, remap = false)
abstract class PylonMixin implements GeneratorAccess {
    @Shadow private boolean contentsDropped;
    @Shadow private boolean automationPaused() { throw new AssertionError(); }
    @Shadow protected abstract void sync();
    @Shadow protected abstract void clearFluid();
    @Shadow protected abstract void capabilitiesChanged();
    @Shadow abstract long extractItemAmount(ItemStack item, long count, boolean simulate);
    @Shadow protected abstract void notifyPlayer(Player player, Component message);

    @Unique private final GeneratorState gspg$state = new GeneratorState();
    @Unique private PylonBlockEntityBase gspg$self() { return (PylonBlockEntityBase) (Object) this; }

    @Override public GeneratorState gspg$state() { return gspg$state; }
    @Override public PylonUpgrade gspg$upgrade(PylonUpgrade.Slot slot) { return gspg$self().getUpgrade(slot); }
    @Override public boolean gspg$paused() { return automationPaused(); }
    @Override public void gspg$sync() { sync(); }
    @Override public void gspg$invalidate() { capabilitiesChanged(); }
    @Override public long gspg$extractItem(ItemStack stack, long count) { return extractItemAmount(stack, count, false); }

    @Inject(method = "use", at = @At("HEAD"), cancellable = true)
    private void gspg$use(Player player, InteractionHand hand, CallbackInfoReturnable<Boolean> callback) {
        if (player.isSpectator() || gspg$self().isHub()) return;
        ItemStack stack = player.getItemInHand(hand);
        var pylon = gspg$self();
        Definition definition = PylonUpgradeData.forItem(pylon.getLevel(), stack);
        Generator next = definition == null || definition.slot() != PylonUpgrade.Slot.GENERATOR ?
            null : Generator.fromAddon(definition.addon());
        if (next == null) return;
        callback.setReturnValue(true);
        if (!(pylon.getLevel() instanceof ServerLevel)) return;
        if (gspg$state.kind != null || pylon.hasUpgradeSlot(PylonUpgrade.Slot.GENERATOR)) {
            gspg$message(player, "occupied");
            return;
        }
        if (pylon.isVoid() || next.hasTank() && !GeneratorRules.acceptsExistingFluid(pylon, next)) {
            gspg$message(player, "incompatible");
            return;
        }
        gspg$state.install(next, definition);
        if (!player.getAbilities().instabuild) stack.shrink(1);
        capabilitiesChanged();
        sync();
        notifyPlayer(player, Component.translatable("message.gash_super_pylons_generators.installed", gspg$state.upgradeItem().getHoverName()));
    }

    @Inject(method = "install", at = @At("HEAD"), cancellable = true)
    private void gspg$conflictingUpgrade(Player player, ItemStack stack, Definition next, CallbackInfo callback) {
        if (gspg$state.kind == null) return;
        if (next.slot() == PylonUpgrade.Slot.STORAGE && gspg$state.chemicalAmount > 0 &&
            gspg$state.chemicalAmount > ChemicalTransfer.capacity(next)) {
            notifyPlayer(player, Component.translatable("message.gash_super_pylons.storage_over_capacity"));
            callback.cancel();
            return;
        }
        if (next.slot() == PylonUpgrade.Slot.GENERATOR || next.behavior() == PylonUpgrade.VOID) {
            gspg$message(player, next.behavior() == PylonUpgrade.VOID ? "incompatible" : "occupied");
            callback.cancel();
        }
    }

    @Inject(method = "applyUpgradeSetup", at = @At("HEAD"), cancellable = true)
    private void gspg$conflictingSetup(Player player, String upgrades, CallbackInfo callback) {
        Definition storage = null;
        for (String id : upgrades.split(",")) {
            if (GeneratorState.isGeneratorToken(id)) {
                if (gspg$state.kind == null || !id.startsWith("gspg:" + gspg$state.kind.name() + ":")) {
                    gspg$message(player, "incompatible");
                    callback.cancel();
                    return;
                }
            }
            if (gspg$state.kind == null) continue;
            Definition next = PylonUpgradeData.setupDefinition(gspg$self().getLevel(), id);
            if (next != null && next.slot() == PylonUpgrade.Slot.STORAGE) storage = next;
            if (next != null && (next.slot() == PylonUpgrade.Slot.GENERATOR || next.behavior() == PylonUpgrade.VOID)) {
                gspg$message(player, "incompatible");
                callback.cancel();
                return;
            }
        }
        if (gspg$state.chemicalAmount > 0 && !java.util.Objects.equals(gspg$self().getUpgradeDefinition(PylonUpgrade.Slot.STORAGE), storage) &&
            gspg$state.chemicalAmount > ChemicalTransfer.capacity(storage)) {
            notifyPlayer(player, Component.translatable("message.gash_super_pylons.storage_over_capacity"));
            callback.cancel();
        }
    }

    @Inject(method = "moveToPylon", at = @At("RETURN"), cancellable = true)
    private void gspg$moveChemicalBetweenPylons(ServerLevel level, PylonWire.Type type, PylonBlockEntityBase target,
                                                long limit, CallbackInfoReturnable<Long> callback) {
        if (type != PylonWire.Type.FLUID) return;
        long moved = callback.getReturnValueJ();
        if (limit > moved) callback.setReturnValue(moved + ChemicalTransfer.between(gspg$self(), target, limit - moved));
    }

    @Inject(method = "upgradeRemovalBlocker", at = @At("HEAD"), cancellable = true)
    private void gspg$allowRemovingEnergy(Definition upgrade, CallbackInfoReturnable<String> callback) {
        if (upgrade.slot() == PylonUpgrade.Slot.STORAGE && gspg$state.chemicalAmount > 0 &&
            gspg$state.chemicalAmount > ChemicalTransfer.capacity(null)) {
            callback.setReturnValue("storage_over_capacity");
            return;
        }
        if (gspg$state.kind != null && upgrade.slot() == PylonUpgrade.Slot.ENERGY &&
            gspg$self().getEnergy() <= gspg$state.capacity(gspg$self().getLevel())) callback.setReturnValue(null);
    }

    @Inject(method = "tryRemoveUpgrade", at = @At("HEAD"), cancellable = true)
    private void gspg$remove(Player player, CallbackInfoReturnable<Boolean> callback) {
        Generator kind = gspg$state.kind;
        if (kind == null || gspg$self().hasAnyUpgrades()) return;
        callback.setReturnValue(true);
        var pylon = gspg$self();
        if (!(pylon.getLevel() instanceof ServerLevel server)) return;
        if (pylon.getEnergy() > 0 || pylon.getFluidAmount() > 0 || gspg$state.hasFuel()) {
            gspg$message(player, "drain");
            return;
        }
        ItemStack item = gspg$state.upgradeItem();
        gspg$state.load("");
        LightningGeneration.forget(server, pylon.getBlockPos());
        if (!player.getInventory().add(item)) Block.popResource(server, pylon.getBlockPos(), item);
        capabilitiesChanged();
        sync();
    }

    // Append before return callbacks so other addons can serialize their own upgrades as well.
    @Redirect(method = "saveUpgrades", at = @At(value = "INVOKE",
        target = "Ljava/util/stream/Stream;collect(Ljava/util/stream/Collector;)Ljava/lang/Object;"))
    private Object gspg$save(Stream<String> upgrades, Collector<String, ?, String> collector) {
        String original = upgrades.collect(collector);
        if (gspg$state.kind == null) return original;
        return original.isEmpty() ? gspg$state.save() : original + "," + gspg$state.save();
    }

    @Inject(method = "loadUpgrades", at = @At("RETURN"))
    private void gspg$load(String saved, CallbackInfo callback) {
        if (!gspg$self().isHub() && !gspg$self().isVoid() && !gspg$self().hasUpgradeSlot(PylonUpgrade.Slot.GENERATOR)) gspg$state.load(saved);
        else gspg$state.load("");
    }

    @Inject(method = "isEnergy", at = @At("HEAD"), cancellable = true)
    private void gspg$energy(CallbackInfoReturnable<Boolean> callback) {
        if (gspg$state.kind != null) callback.setReturnValue(true);
    }

    @Inject(method = "getEnergyCapacity", at = @At("RETURN"), cancellable = true)
    private void gspg$capacity(CallbackInfoReturnable<Integer> callback) {
        if (gspg$state.kind != null) callback.setReturnValue(Math.max(callback.getReturnValueI(), gspg$state.capacity(gspg$self().getLevel())));
    }

    @Inject(method = "energyLimit", at = @At("HEAD"), cancellable = true)
    private void gspg$creditLimit(boolean input, int requested, CallbackInfoReturnable<Integer> callback) {
        if (input && gspg$state.crediting) callback.setReturnValue(Math.min(requested, Generation.room(gspg$self())));
    }

    @Inject(method = "getEnergyTransferRate", at = @At("RETURN"), cancellable = true)
    private void gspg$energyRate(CallbackInfoReturnable<Integer> callback) {
        Generator kind = gspg$state.kind;
        if (kind == null) return;
        var definition = gspg$state.definition(gspg$self().getLevel());
        int fallback = kind.buffer.energyTransfer();
        int rate = definition == null ? fallback : definition.parameter("transfer", fallback);
        callback.setReturnValue(Math.max(callback.getReturnValueI(), rate));
    }

    @Inject(method = "isTank", at = @At("HEAD"), cancellable = true)
    private void gspg$tank(CallbackInfoReturnable<Boolean> callback) {
        if (gspg$state.kind != null && gspg$state.kind.hasTank()) callback.setReturnValue(true);
    }

    @Inject(method = "canFillFluid", at = @At("HEAD"), cancellable = true)
    private void gspg$fluids(Fluid fluid, CallbackInfoReturnable<Boolean> callback) {
        if (gspg$state.kind != null && gspg$state.kind.hasTank()) {
            callback.setReturnValue(GeneratorRules.acceptsFluid(gspg$self(), gspg$state.kind, fluid));
        }
    }

    @Inject(method = "hasItemStorage", at = @At("HEAD"), cancellable = true)
    private void gspg$bioItemStorage(CallbackInfoReturnable<Boolean> callback) {
        if (gspg$state.kind == Generator.BIO) callback.setReturnValue(false);
    }

    @Inject(method = "canStoreItem", at = @At("HEAD"), cancellable = true)
    private void gspg$items(ItemStack stack, CallbackInfoReturnable<Boolean> callback) {
        if (Generator.from(stack.getItem()) != null) callback.setReturnValue(false);
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void gspg$tick(ServerLevel level, CallbackInfo callback) {
        var pylon = gspg$self();
        if (!pylon.isRemoved() && gspg$state.kind != null && !automationPaused()) {
            var definition = gspg$state.definition(level);
            if (definition == null) return;
            if (definition.parameter("native_tick", 1) != 0) Generation.tick(pylon, level);
            int interval = Math.max(1, definition.interval());
            if (Math.floorMod(level.getGameTime(), interval) == Math.floorMod(pylon.getBlockPos().hashCode(), interval)) {
                PylonUpgradeData.run(new PylonUpgradeData.Context(pylon, level, definition));
            }
        }
    }

    @Inject(method = "hasPackedDrop", at = @At("HEAD"), cancellable = true)
    private void gspg$pack(CallbackInfoReturnable<Boolean> callback) {
        if (gspg$state.kind != null) callback.setReturnValue(true);
    }

    @Redirect(method = "dropContents", at = @At(value = "INVOKE",
        target = "Lnet/gasharaujo/superpylons/block/PylonBlockEntityBase;clearFluid()V"))
    private void gspg$packFuelTank(PylonBlockEntityBase pylon) {
        Generator generator = gspg$state.kind;
        if (generator != null && (generator.hasTank() || generator == Generator.COAL && pylon.getFluidAmount() > 0)) return;
        clearFluid();
    }

    @Inject(method = "dropContents", at = @At("HEAD"))
    private void gspg$drop(CallbackInfo callback) {
        var pylon = gspg$self();
        if (!contentsDropped && gspg$state.kind != null && pylon.getLevel() instanceof ServerLevel server) {
            LightningGeneration.forget(server, pylon.getBlockPos());
        }
    }

    @Unique private void gspg$message(Player player, String message) {
        notifyPlayer(player, Component.translatable("message.gash_super_pylons_generators." + message));
    }
}
