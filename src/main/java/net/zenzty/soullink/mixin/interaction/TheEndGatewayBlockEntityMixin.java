package net.zenzty.soullink.mixin.interaction;

import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.TheEndGatewayBlockEntity;
import net.zenzty.soullink.server.run.RunManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Allows delayed End gateways spawned after defeating the Ender Dragon in a temporary run End
 * dimension to generate their outer-island exit gateway and teleport entities.
 */
@Mixin(TheEndGatewayBlockEntity.class)
public abstract class TheEndGatewayBlockEntityMixin {

    @Redirect(
            method = "getPortalPosition",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/server/level/ServerLevel;dimension()Lnet/minecraft/resources/ResourceKey;"))
    private ResourceKey<Level> allowTemporaryEndGateway(ServerLevel level) {
        ResourceKey<Level> dimension = level.dimension();
        RunManager runManager = RunManager.getInstanceOrNull();
        if (runManager != null && dimension.equals(runManager.getTemporaryEndKey())) {
            return Level.END;
        }
        return dimension;
    }
}
