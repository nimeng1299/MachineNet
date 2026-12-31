package neuvillette.machinenet.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

public abstract class NetworkDeviceBlock extends Block {
    protected NetworkDeviceBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected abstract MapCodec<? extends NetworkDeviceBlock> codec();

    /** 默认六面都可接线。side 是从设备指向网线的方向。 */
    public boolean canConnectCable(BlockState state, Direction side) {
        return true;
    }
}
