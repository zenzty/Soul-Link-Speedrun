package net.zenzty.soullink.mixin.item;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CompassItem;
import net.minecraft.world.level.Level;
import net.zenzty.soullink.server.run.ClientDimensionAlias;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Stores {@link Level#OVERWORLD} on lodestone compasses bound inside temporary overworlds so the
 * aliased client dimension matches the tracker target.
 */
@Mixin(CompassItem.class)
public abstract class CompassItemMixin {

    @Redirect(
            method = "useOn",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/level/Level;dimension()Lnet/minecraft/resources/ResourceKey;"))
    private ResourceKey<Level> aliasLodestoneDimension(Level level) {
        return ClientDimensionAlias.toClientDimension(level.dimension());
    }
}
