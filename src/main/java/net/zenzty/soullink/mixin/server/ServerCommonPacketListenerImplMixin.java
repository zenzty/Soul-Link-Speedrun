package net.zenzty.soullink.mixin.server;

import io.netty.channel.ChannelFutureListener;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundLoginPacket;
import net.minecraft.network.protocol.game.ClientboundRespawnPacket;
import net.minecraft.network.protocol.game.ClientboundSetDefaultSpawnPositionPacket;
import net.minecraft.network.protocol.game.CommonPlayerSpawnInfo;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelData;
import net.zenzty.soullink.server.run.ClientDimensionAlias;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Rewrites outbound dimension references so temporary Fantasy overworlds appear as
 * {@link Level#OVERWORLD} to vanilla clients.
 */
@Mixin(ServerCommonPacketListenerImpl.class)
public abstract class ServerCommonPacketListenerImplMixin {

    @Shadow
    public abstract void send(Packet<?> packet, ChannelFutureListener listener);

    @Unique private ResourceKey<Level> soullinkServerDimension;

    @Unique private ResourceKey<Level> soullinkClientDimension;

    @Unique private boolean soullinkSendingDimensionPacket;

    @Inject(
            method = "send(Lnet/minecraft/network/protocol/Packet;Lio/netty/channel/ChannelFutureListener;)V",
            at = @At("HEAD"),
            cancellable = true)
    private void aliasTemporaryOverworld(Packet<?> packet, ChannelFutureListener listener, CallbackInfo ci) {
        if (soullinkSendingDimensionPacket || !((Object) this instanceof ServerGamePacketListenerImpl)) {
            return;
        }

        if (packet instanceof ClientboundLoginPacket login) {
            CommonPlayerSpawnInfo info = login.commonPlayerSpawnInfo();
            ResourceKey<Level> realDim = info.dimension();
            ResourceKey<Level> clientDim = ClientDimensionAlias.toClientDimension(realDim);
            soullinkServerDimension = realDim;
            soullinkClientDimension = clientDim;

            CommonPlayerSpawnInfo remappedInfo = ClientDimensionAlias.remapSpawnInfo(info, clientDim);
            if (remappedInfo != info) {
                // spotless:off
                //? if >=26.2 {
                ClientboundLoginPacket rewritten = new ClientboundLoginPacket(
                        login.playerId(),
                        login.hardcore(),
                        login.levels(),
                        login.maxPlayers(),
                        login.chunkRadius(),
                        login.simulationDistance(),
                        login.reducedDebugInfo(),
                        login.showDeathScreen(),
                        login.doLimitedCrafting(),
                        remappedInfo,
                        login.onlineMode(),
                        login.enforcesSecureChat());
                //?} else {
                /*ClientboundLoginPacket rewritten = new ClientboundLoginPacket(
                        login.playerId(),
                        login.hardcore(),
                        login.levels(),
                        login.maxPlayers(),
                        login.chunkRadius(),
                        login.simulationDistance(),
                        login.reducedDebugInfo(),
                        login.showDeathScreen(),
                        login.doLimitedCrafting(),
                        remappedInfo,
                        login.enforcesSecureChat());
                *///?}
                // spotless:on
                sendAliased(rewritten, listener);
                ci.cancel();
            }
            return;
        }

        if (packet instanceof ClientboundRespawnPacket respawn) {
            CommonPlayerSpawnInfo info = respawn.commonPlayerSpawnInfo();
            ResourceKey<Level> realDim = info.dimension();
            ResourceKey<Level> clientDim = ClientDimensionAlias.toClientDimension(realDim);
            boolean needsTransition = soullinkClientDimension != null
                    && clientDim.equals(soullinkClientDimension)
                    && !realDim.equals(soullinkServerDimension);
            soullinkServerDimension = realDim;
            soullinkClientDimension = clientDim;

            CommonPlayerSpawnInfo remappedInfo = ClientDimensionAlias.remapSpawnInfo(info, clientDim);
            if (needsTransition || remappedInfo != info) {
                soullinkSendingDimensionPacket = true;
                try {
                    if (needsTransition) {
                        CommonPlayerSpawnInfo transitionInfo =
                                ClientDimensionAlias.remapSpawnInfo(info, ClientDimensionAlias.TRANSITION_DIMENSION);
                        send(new ClientboundRespawnPacket(transitionInfo, respawn.dataToKeep()), null);
                    }
                    Packet<?> finalPacket = remappedInfo == info
                            ? respawn
                            : new ClientboundRespawnPacket(remappedInfo, respawn.dataToKeep());
                    send(finalPacket, listener);
                } finally {
                    soullinkSendingDimensionPacket = false;
                }
                ci.cancel();
            }
            return;
        }

        if (packet instanceof ClientboundSetDefaultSpawnPositionPacket spawnPos) {
            LevelData.RespawnData data = spawnPos.respawnData();
            GlobalPos remappedPos = ClientDimensionAlias.remapGlobalPos(data.globalPos());
            if (remappedPos != data.globalPos()) {
                LevelData.RespawnData remappedData = new LevelData.RespawnData(remappedPos, data.yaw(), data.pitch());
                sendAliased(new ClientboundSetDefaultSpawnPositionPacket(remappedData), listener);
                ci.cancel();
            }
        }
    }

    @Unique private void sendAliased(Packet<?> packet, ChannelFutureListener listener) {
        soullinkSendingDimensionPacket = true;
        try {
            send(packet, listener);
        } finally {
            soullinkSendingDimensionPacket = false;
        }
    }
}
