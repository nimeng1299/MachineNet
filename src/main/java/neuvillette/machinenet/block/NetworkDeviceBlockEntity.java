package neuvillette.machinenet.block;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import neuvillette.machinenet.MachineNet;
import neuvillette.machinenet.network.IpAddress;
import neuvillette.machinenet.network.SwitchRegistry;

public class NetworkDeviceBlockEntity extends BlockEntity {
    @Nullable
    protected IpAddress publicIpAddress;
    @Nullable
    protected IpAddress lanIpAddress;

    public NetworkDeviceBlockEntity(BlockPos pos, BlockState state) {
        super(MachineNet.NETWORK_DEVICE.get(), pos, state);
    }

    @Nullable
    public IpAddress getPublicIpAddress() {
        return publicIpAddress;
    }

    @Nullable
    public IpAddress getLanIpAddress() {
        if (lanIpAddress == null && level instanceof ServerLevel server
                && getBlockState().getBlock() instanceof NetworkSwitchBlock) {
            return SwitchRegistry.get(server.getServer())
                    .getDefaultLanIpAddress(GlobalPos.of(server.dimension(), getBlockPos()));
        }
        return lanIpAddress;
    }
}
