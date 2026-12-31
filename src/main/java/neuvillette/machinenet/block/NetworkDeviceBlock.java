package neuvillette.machinenet.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import neuvillette.machinenet.MachineNet;
import neuvillette.machinenet.network.NetworkNode;

public abstract class NetworkDeviceBlock extends Block implements NetworkNode {
    protected NetworkDeviceBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected abstract MapCodec<? extends NetworkDeviceBlock> codec();

    /** 默认六面都可接线。side 是从设备指向网线的方向。 */
    public boolean canConnectCable(BlockState state, Direction side) {
        return true;
    }

    @Override
    public long[] getNetworkIds(ServerLevel level, BlockPos pos, BlockState state) {
        return level.getData(MachineNet.NETWORKS)
                .getAdjacentNetworkIds(pos.asLong(), side -> canConnectCable(state, side));
    }
}
