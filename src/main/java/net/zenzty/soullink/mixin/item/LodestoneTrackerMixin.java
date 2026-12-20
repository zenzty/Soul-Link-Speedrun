package net.zenzty.soullink.mixin.item;

import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.component.LodestoneTracker;
import net.minecraft.world.level.Level;
import net.zenzty.soullink.server.run.ClientDimensionAlias;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Matches aliased {@link Level#OVERWORLD} lodestone targets when validating them inside temporary
 * overworlds.
 */
@Mixin(LodestoneTracker.class)
public abstract class LodestoneTrackerMixin {

    @Redirect(
            method = "tick",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/server/level/ServerLevel;dimension()Lnet/minecraft/resources/ResourceKey;"))
    private ResourceKey<Level> aliasLodestoneTickDimension(ServerLevel level) {
        return ClientDimensionAlias.toClientDimension(level.dimension());
    }
}
