package neuvillette.machinenet.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import neuvillette.machinenet.MachineNet;
import neuvillette.machinenet.network.NetworkNode;

public abstract class NetworkDeviceBlock extends Block implements EntityBlock, NetworkNode {
    protected NetworkDeviceBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected abstract MapCodec<? extends NetworkDeviceBlock> codec();

    @Override
    public NetworkDeviceBlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new NetworkDeviceBlockEntity(pos, state);
    }

    /** 默认六面都可接线。side 是从设备指向网线的方向。 */
    public boolean canConnectCable(BlockState state, Direction side) {
        return true;
    }

    @Override
    public long getNetworkId(ServerLevel level, BlockPos pos) {
        return level.getData(MachineNet.NETWORKS).getDeviceNetworkId(pos.asLong());
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (level instanceof ServerLevel server) {
            server.getData(MachineNet.NETWORKS).updateDevice(pos.asLong(), side -> canConnectCable(state, side));
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (level instanceof ServerLevel server && !newState.is(this)) {
            server.getData(MachineNet.NETWORKS).removeNode(pos.asLong());
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
