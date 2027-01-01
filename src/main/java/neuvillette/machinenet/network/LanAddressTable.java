package neuvillette.machinenet.network;

import java.util.Objects;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import neuvillette.machinenet.util.BiMap;

/** 单台交换机记录的局域网 IP 和同维度机器坐标。 */
public final class LanAddressTable {
    private final BiMap<IpAddress, BlockPos> machines = new BiMap<>();
    private final Runnable onChanged;

    public LanAddressTable() {
        this(() -> {});
    }

    public LanAddressTable(Runnable onChanged) {
        this.onChanged = Objects.requireNonNull(onChanged);
    }

    /** 优先返回已有记录，否则分配交换机所在 /24 网段的首个空闲主机地址。地址耗尽时返回 null。 */
    @Nullable
    public IpAddress allocateLanIpAddress(BlockPos pos) {
        IpAddress existing = getLanIpAddress(pos);
        if (existing != null) {
            return existing;
        }

        IpAddress switchIp = SwitchRegistry.DEFAULT_LAN_IP;
        for (int host = switchIp.fourth() + 1; host < 255; host++) {
            IpAddress candidate = new IpAddress(switchIp.first(), switchIp.second(), switchIp.third(), host);
            if (getMachinePosition(candidate) == null) {
                record(candidate, pos);
                return candidate;
            }
        }
        return null;
    }

    /** IP 或坐标已有记录时，以本次记录为准。 */
    public void record(IpAddress ip, BlockPos pos) {
        Objects.requireNonNull(ip, "ip");
        BlockPos position = pos.immutable();
        if (position.equals(machines.get(ip))) {
            return;
        }
        machines.inverse().remove(position);
        machines.put(ip, position);
        onChanged.run();
    }

    @Nullable
    public BlockPos getMachinePosition(IpAddress ip) {
        return machines.get(ip);
    }

    @Nullable
    public IpAddress getLanIpAddress(BlockPos pos) {
        return machines.inverse().get(pos);
    }

    public void remove(IpAddress ip) {
        if (machines.remove(ip) != null) {
            onChanged.run();
        }
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        machines.forEach((ip, pos) -> tag.putLong(ip.toString(), pos.asLong()));
        return tag;
    }

    /** 从交换机存档恢复整张表，读取时不触发变更通知。 */
    public void load(CompoundTag tag) {
        machines.clear();
        for (String key : tag.getAllKeys()) {
            if (!tag.contains(key, Tag.TAG_LONG)) {
                continue;
            }
            try {
                machines.put(IpAddress.parse(key), BlockPos.of(tag.getLong(key)));
            } catch (IllegalArgumentException ignored) {
                // 存档中的无效 IP 或重复坐标不影响其他记录。
            }
        }
    }
}
