package neuvillette.machinenet.network;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

public interface NetworkNode {
    /** 返回当前接入的唯一网络 ID，未连接时返回 0。 */
    long getNetworkId(ServerLevel level, BlockPos pos);
}
