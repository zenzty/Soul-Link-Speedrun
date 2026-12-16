package net.zenzty.soullink.mixin.server;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.PlayerSpawnFinder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.CollisionGetter;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Prevents vanilla PlayerSpawnFinder from synchronously loading chunks during server shutdown,
 * which otherwise re-enters DistanceManager.runAllUpdates() while iterating chunksToUpdateFutures.
 */
@Mixin(PlayerSpawnFinder.class)
public abstract class PlayerSpawnFinderMixin {

    // spotless:off
    //? if >=26.2 {
    @Inject(method = "getLevelRespawnPos", at = @At("HEAD"), cancellable = true)
    //?} else {
    /*@Inject(method = "getOverworldRespawnPos", at = @At("HEAD"), cancellable = true)
    *///?}
    // spotless:on
    private static void skipRespawnLookupDuringShutdown(
            ServerLevel level, int x, int z, CallbackInfoReturnable<BlockPos> cir) {
        if (!level.getServer().isRunning()) {
            cir.setReturnValue(null);
        }
    }

    @Inject(method = "fixupSpawnHeight", at = @At("HEAD"), cancellable = true)
    private static void skipFixupDuringShutdown(CollisionGetter level, BlockPos pos, CallbackInfoReturnable<Vec3> cir) {
        if (level instanceof ServerLevel serverLevel && !serverLevel.getServer().isRunning()) {
            cir.setReturnValue(Vec3.atBottomCenterOf(pos));
        }
    }
}
