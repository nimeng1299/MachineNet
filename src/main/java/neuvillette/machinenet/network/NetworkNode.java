package neuvillette.machinenet.network;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

public interface NetworkNode {
    /** 返回当前接入的网络 ID，按升序去重。未接入网络时返回空数组。 */
    long[] getNetworkIds(ServerLevel level, BlockPos pos, BlockState state);
}
