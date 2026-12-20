package net.zenzty.soullink.server.run;

import java.util.Optional;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.CommonPlayerSpawnInfo;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.zenzty.soullink.common.SoulLinkConstants;

/**
 * Aliases temporary Fantasy overworlds to {@link Level#OVERWORLD} on the network layer so vanilla
 * clients evaluate dimension-dependent items such as clocks using the overworld time.
 */
public final class ClientDimensionAlias {

    public static final ResourceKey<Level> TRANSITION_DIMENSION = ResourceKey.create(
            Registries.DIMENSION, Identifier.fromNamespaceAndPath(SoulLinkConstants.MOD_ID, "dimension_transition"));

    private ClientDimensionAlias() {}

    public static boolean isTemporaryOverworld(ResourceKey<Level> dimension) {
        if (dimension == null) {
            return false;
        }
        Identifier id = dimension.identifier();
        return SoulLinkConstants.MOD_ID.equals(id.getNamespace())
                && id.getPath().startsWith(WorldService.OVERWORLD_PREFIX);
    }

    public static ResourceKey<Level> toClientDimension(ResourceKey<Level> dimension) {
        return isTemporaryOverworld(dimension) ? Level.OVERWORLD : dimension;
    }

    public static GlobalPos remapGlobalPos(GlobalPos pos) {
        if (pos == null) {
            return null;
        }
        ResourceKey<Level> remapped = toClientDimension(pos.dimension());
        return remapped == pos.dimension() ? pos : GlobalPos.of(remapped, pos.pos());
    }

    public static CommonPlayerSpawnInfo remapSpawnInfo(CommonPlayerSpawnInfo info, ResourceKey<Level> clientDimension) {
        Optional<GlobalPos> deathLocation = info.lastDeathLocation();
        Optional<GlobalPos> remappedDeathLocation = deathLocation;
        boolean deathLocationChanged = false;
        if (deathLocation.isPresent()) {
            GlobalPos originalPos = deathLocation.get();
            GlobalPos remappedPos = remapGlobalPos(originalPos);
            if (remappedPos != originalPos) {
                remappedDeathLocation = Optional.of(remappedPos);
                deathLocationChanged = true;
            }
        }
        if (clientDimension == info.dimension() && !deathLocationChanged) {
            return info;
        }
        // spotless:off
        //? if >=26.4 {
        return new CommonPlayerSpawnInfo(
                info.dimensionType(),
                clientDimension,
                info.gameType(),
                info.previousGameType(),
                info.isFlat(),
                remappedDeathLocation,
                info.portalCooldown(),
                info.seaLevel());
        //?} else {
        /*return new CommonPlayerSpawnInfo(
                info.dimensionType(),
                clientDimension,
                info.seed(),
                info.gameType(),
                info.previousGameType(),
                info.isDebug(),
                info.isFlat(),
                remappedDeathLocation,
                info.portalCooldown(),
                info.seaLevel());
        *///?}
        // spotless:on
    }
}
