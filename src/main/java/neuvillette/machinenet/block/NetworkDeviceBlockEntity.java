package neuvillette.machinenet.block;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import neuvillette.machinenet.MachineNet;

public class NetworkDeviceBlockEntity extends BlockEntity {
    @Nullable
    protected String ipAddress;

    public NetworkDeviceBlockEntity(BlockPos pos, BlockState state) {
        super(MachineNet.NETWORK_DEVICE.get(), pos, state);
    }

    @Nullable
    public String getIpAddress() {
        return ipAddress;
    }
}
