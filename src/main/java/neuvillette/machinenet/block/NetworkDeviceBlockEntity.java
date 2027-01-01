package neuvillette.machinenet.block;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import neuvillette.machinenet.MachineNet;
import neuvillette.machinenet.network.IpAddress;
import neuvillette.machinenet.network.LanAddressTable;
import neuvillette.machinenet.network.SwitchRegistry;

public class NetworkDeviceBlockEntity extends BlockEntity {
    private static final String LAN_ADDRESS_TABLE = "LanAddressTable";
    private static final int LAN_IP_RETRY_TICKS = 10;

    @Nullable
    protected IpAddress publicIpAddress;
    @Nullable
    protected IpAddress lanIpAddress;
    @Nullable
    private final LanAddressTable lanAddressTable;
    private long nextLanIpRequestTick;

    public NetworkDeviceBlockEntity(BlockPos pos, BlockState state) {
        super(MachineNet.NETWORK_DEVICE.get(), pos, state);
        lanAddressTable = state.getBlock() instanceof NetworkSwitchBlock ? new LanAddressTable(this::setChanged) : null;
    }

    /** 放置和服务端 tick 共用重试时间，避免同一 tick 重复申请。 */
    void tryRequestLanIpAddress(ServerLevel server) {
        long now = server.getGameTime();
        if (getLanIpAddress() != null || now < nextLanIpRequestTick) {
            return;
        }
        nextLanIpRequestTick = now + LAN_IP_RETRY_TICKS;
        long networkId = server.getData(MachineNet.NETWORKS).getDeviceNetworkId(worldPosition.asLong());
        if (networkId == 0) {
            return;
        }
        NetworkDeviceBlockEntity networkSwitch = SwitchRegistry.getSwitchEntity(server.getServer(), server.dimension(), networkId);
        if (networkSwitch != null) {
            lanIpAddress = networkSwitch.allocateLanIpAddress(worldPosition);
        }
    }

    /** 仅交换机持有自己的局域网地址表。 */
    @Nullable
    public LanAddressTable getLanAddressTable() {
        return lanAddressTable;
    }

    /** 返回同维度机器已有的局域网 IP，未记录时自动分配。非交换机或无可用地址时返回 null。 */
    @Nullable
    public IpAddress allocateLanIpAddress(BlockPos pos) {
        return lanAddressTable == null ? null : lanAddressTable.allocateLanIpAddress(pos);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (lanAddressTable != null) {
            tag.put(LAN_ADDRESS_TABLE, lanAddressTable.save());
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (lanAddressTable != null) {
            lanAddressTable.load(tag.getCompound(LAN_ADDRESS_TABLE));
        }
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
