package net.zenzty.soullink.server.run;

import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import xyz.nucleoid.fantasy.RuntimeLevelConfig;
import xyz.nucleoid.fantasy.RuntimeLevelHandle;

public record PooledRun(
        UUID runId,
        RuntimeLevelHandle overworld,
        RuntimeLevelHandle nether,
        RuntimeLevelHandle end,
        List<RuntimeLevelConfig> configs,
        long seed,
        BlockPos spawnPos) {

    public PooledRun withSpawn(BlockPos newSpawn) {
        return new PooledRun(this.runId, this.overworld, this.nether, this.end, this.configs, this.seed, newSpawn);
    }
}
