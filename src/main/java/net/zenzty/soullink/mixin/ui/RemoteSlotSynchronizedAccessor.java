package net.zenzty.soullink.mixin.ui;

import net.minecraft.world.inventory.RemoteSlot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(RemoteSlot.Synchronized.class)
public interface RemoteSlotSynchronizedAccessor {

    @Accessor("remoteStack")
    ItemStack getRemoteStack();
}
