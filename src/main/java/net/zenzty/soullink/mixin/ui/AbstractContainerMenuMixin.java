package net.zenzty.soullink.mixin.ui;

import java.util.function.Supplier;
import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.RemoteSlot;
import net.minecraft.world.item.ItemStack;
import net.zenzty.soullink.server.inventory.SharedInventoryHandler;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Defers held-slot durability packets while a synced-inventory player is actively mining so
 * parallel tool use does not reset vanilla client block-breaking progress
 */
@Mixin(AbstractContainerMenu.class)
public abstract class AbstractContainerMenuMixin {

    @Shadow
    @Final
    private NonNullList<RemoteSlot> remoteSlots;

    @Inject(method = "synchronizeSlotToRemote", at = @At("HEAD"), cancellable = true)
    private void deferDurabilitySyncWhileMining(
            int slotIndex, ItemStack stack, Supplier<ItemStack> supplier, CallbackInfo ci) {
        if (!((Object) this instanceof InventoryMenu inventoryMenu)) {
            return;
        }
        if (!(((InventoryMenuAccessor) inventoryMenu).getOwner() instanceof ServerPlayer player)) {
            return;
        }
        if (slotIndex < 0 || slotIndex >= remoteSlots.size()) {
            return;
        }
        if (SharedInventoryHandler.shouldDeferMainHandSlotSync(player, slotIndex, remoteSlots.get(slotIndex), stack)) {
            ci.cancel();
        }
    }
}
