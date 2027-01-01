package neuvillette.machinenet.network;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import neuvillette.machinenet.MachineNet;
import neuvillette.machinenet.block.NetworkDeviceBlockEntity;
import neuvillette.machinenet.block.NetworkSwitchBlock;
import neuvillette.machinenet.util.BiMap;

/** 同一存档的所有维度共享，只在服务端主线程访问。仅登记已加载且已接线的交换机。 */
public final class SwitchRegistry {
    private static final IpAddress DEFAULT_LAN_IP = new IpAddress(192, 168, 1, 1);

    private record NetworkKey(ResourceKey<Level> dimension, long id) {}

    private final BiMap<NetworkKey, GlobalPos> switches = new BiMap<>();

    public static SwitchRegistry get(MinecraftServer server) {
        return server.overworld().getData(MachineNet.SWITCHES);
    }

    @Nullable
    public GlobalPos getSwitchPosition(ResourceKey<Level> dimension, long networkId) {
        return switches.get(new NetworkKey(dimension, networkId));
    }

    /** 跨维度查找当前方块实体，不加载区块，也不保留实体引用。 */
    @Nullable
    public static NetworkDeviceBlockEntity getSwitchEntity(MinecraftServer server, ResourceKey<Level> dimension, long networkId) {
        GlobalPos position = get(server).getSwitchPosition(dimension, networkId);
        ServerLevel level = server.getLevel(dimension);
        if (position == null || level == null) {
            return null;
        }
        BlockPos pos = position.pos();
        LevelChunk chunk = level.getChunkSource().getChunkNow(
                SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()));
        if (chunk != null && chunk.getBlockEntity(pos) instanceof NetworkDeviceBlockEntity device
                && !device.isRemoved() && device.getBlockState().getBlock() instanceof NetworkSwitchBlock) {
            return device;
        }
        return null;
    }

    /** 未登记的交换机返回 0，包括断线和冲突的交换机。 */
    public long getNetworkId(GlobalPos position) {
        NetworkKey key = switches.inverse().get(position);
        return key == null ? 0 : key.id();
    }

    /** 默认地址随登记转移，断线或冲突的交换机不占用该地址。 */
    @Nullable
    public IpAddress getDefaultLanIpAddress(GlobalPos position) {
        return getNetworkId(position) == 0 ? null : DEFAULT_LAN_IP;
    }

    void register(ResourceKey<Level> dimension, long networkId, long pos) {
        switches.put(new NetworkKey(dimension, networkId), GlobalPos.of(dimension, BlockPos.of(pos)));
    }

    void unregister(ResourceKey<Level> dimension, long networkId) {
        switches.remove(new NetworkKey(dimension, networkId));
    }
}
