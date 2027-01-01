package neuvillette.machinenet.network;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.longs.LongSets;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.function.LongConsumer;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.event.level.ChunkEvent;
import neuvillette.machinenet.MachineNet;
import neuvillette.machinenet.block.NetworkCableBlock;
import neuvillette.machinenet.block.NetworkDeviceBlock;
import neuvillette.machinenet.block.NetworkSwitchBlock;

/** 每个服务端维度独立维护已加载的网线和机器。ID 只在当前维度的运行期间有效。 */
public final class CableNetworks {
    private static final Direction[] SIDES = Direction.values();
    private final Long2ObjectOpenHashMap<Network> byCable = new Long2ObjectOpenHashMap<>();
    private final Long2ObjectOpenHashMap<EnumSet<Direction>> deviceSides = new Long2ObjectOpenHashMap<>();
    private final LongSet switchPositions = new LongOpenHashSet();
    private final ResourceKey<Level> dimension;
    private final SwitchRegistry registry;
    private long nextId = 1;

    /** 创建独立网络。服务端应从当前维度的 NETWORKS 附件获取共享实例。 */
    public CableNetworks() {
        this(Level.OVERWORLD, new SwitchRegistry());
    }

    public CableNetworks(ServerLevel level) {
        this(level.dimension(), SwitchRegistry.get(level.getServer()));
    }

    CableNetworks(ResourceKey<Level> dimension, SwitchRegistry registry) {
        this.dimension = dimension;
        this.registry = registry;
    }

    private static final class Network {
        long id;
        final LongSet cables;
        // 首台接入的交换机登记到存档，其余的按接入顺序候补。
        LongSet switches = LongSets.EMPTY_SET;

        Network(long id, LongSet cables) {
            this.id = id;
            this.cables = cables;
        }
    }

    private static boolean isNetworkBlock(BlockState state) {
        return state.getBlock() instanceof NetworkCableBlock || state.getBlock() instanceof NetworkDeviceBlock;
    }

    public static void onChunkLoad(ChunkEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level && event.getChunk() instanceof LevelChunk chunk) {
            CableNetworks networks = level.getData(MachineNet.NETWORKS);
            chunk.findBlocks(CableNetworks::isNetworkBlock, (pos, state) -> {
                if (state.getBlock() instanceof NetworkDeviceBlock device) {
                    networks.updateDevice(pos.asLong(), device, state);
                    // 旧存档里的交换机和网线没有互连的方块状态。等区块可用后再读取邻居。
                    if (state.is(MachineNet.NETWORK_SWITCH)) {
                        level.scheduleTick(pos, device, 1);
                    }
                } else {
                    networks.addCable(pos.asLong());
                }
            });
        }
    }

    public static void onChunkUnload(ChunkEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level && event.getChunk() instanceof LevelChunk chunk) {
            LongSet removed = new LongOpenHashSet();
            chunk.findBlocks(CableNetworks::isNetworkBlock, (pos, state) -> removed.add(pos.asLong()));
            if (!removed.isEmpty()) {
                level.getData(MachineNet.NETWORKS).removeNodes(removed);
            }
        }
    }

    /** 0 表示该位置没有已加载的网线。 */
    public long getCableNetworkId(long pos) {
        Network network = byCable.get(pos);
        return network == null ? 0 : network.id;
    }

    /** 所有可接线面上的网线已合并，未接线的机器没有 ID。 */
    public long getDeviceNetworkId(long pos) {
        Network network = getDeviceNetwork(pos);
        return network == null ? 0 : network.id;
    }

    @Nullable
    private Network getDeviceNetwork(long pos) {
        EnumSet<Direction> sides = deviceSides.get(pos);
        if (sides != null) {
            for (Direction side : sides) {
                Network network = byCable.get(BlockPos.offset(pos, side));
                if (network != null) {
                    return network;
                }
            }
        }
        return null;
    }

    public void updateDevice(long pos, NetworkDeviceBlock device, BlockState state) {
        updateDevice(pos, side -> device.canConnectCable(state, side), device instanceof NetworkSwitchBlock);
    }

    public void updateDevice(long pos, Predicate<Direction> canConnect) {
        updateDevice(pos, canConnect, false);
    }

    void updateDevice(long pos, Predicate<Direction> canConnect, boolean isSwitch) {
        EnumSet<Direction> sides = EnumSet.noneOf(Direction.class);
        for (Direction side : SIDES) {
            if (canConnect.test(side)) {
                sides.add(side);
            }
        }
        EnumSet<Direction> previous = deviceSides.put(pos, sides);
        boolean typeChanged = isSwitch ? switchPositions.add(pos) : switchPositions.remove(pos);
        if (sides.equals(previous) && !typeChanged) {
            return;
        }
        if (previous != null && (!sides.containsAll(previous) || (typeChanged && !isSwitch))) {
            // 原接线面上的网线属于同一网络。按新接线面搜索，保留仍连通的分支。
            LongSet boundary = new LongOpenHashSet();
            forEachDeviceCable(pos, previous, boundary::add);
            if (!boundary.isEmpty()) {
                split(byCable.get(boundary.iterator().nextLong()), boundary);
            }
        }
        if (sides.size() > 1 && (previous == null || !previous.containsAll(sides))) {
            mergeConnections(pos);
        }
        if (isSwitch) {
            connectSwitch(getDeviceNetwork(pos), pos);
        }
    }

    private void connectSwitch(@Nullable Network network, long pos) {
        if (network == null) {
            return;
        }
        if (network.switches.isEmpty()) {
            network.switches = new LongLinkedOpenHashSet(1);
            registry.register(dimension, network.id, pos);
        }
        network.switches.add(pos);
    }

    public void addCable(long pos) {
        if (byCable.containsKey(pos)) {
            return;
        }
        Network target = mergeConnections(pos);
        if (target == null) {
            target = new Network(nextId++, new LongOpenHashSet());
        }
        target.cables.add(pos);
        byCable.put(pos, target);
        if (switchPositions.isEmpty()) {
            return;
        }
        for (Direction side : SIDES) {
            long neighbor = BlockPos.offset(pos, side);
            if (switchPositions.contains(neighbor) && deviceSides.get(neighbor).contains(side.getOpposite())) {
                connectSwitch(target, neighbor);
            }
        }
    }

    // 机器将可接线面上的网线彼此连通。相邻机器之间没有直接连接。
    private void forEachConnectedCable(long pos, LongConsumer visit) {
        EnumSet<Direction> sides = deviceSides.get(pos);
        if (sides != null) {
            forEachDeviceCable(pos, sides, visit);
            return;
        }
        for (Direction side : SIDES) {
            long neighbor = BlockPos.offset(pos, side);
            if (byCable.containsKey(neighbor)) {
                visit.accept(neighbor);
            } else {
                EnumSet<Direction> ports = deviceSides.get(neighbor);
                if (ports != null && ports.contains(side.getOpposite())) {
                    forEachDeviceCable(neighbor, ports, visit);
                }
            }
        }
    }

    private void forEachDeviceCable(long pos, EnumSet<Direction> sides, LongConsumer visit) {
        for (Direction side : sides) {
            long cable = BlockPos.offset(pos, side);
            if (byCable.containsKey(cable)) {
                visit.accept(cable);
            }
        }
    }

    private Network mergeConnections(long pos) {
        LongArrayList connections = new LongArrayList(SIDES.length);
        forEachConnectedCable(pos, connections::add);
        Network target = null;
        for (long cable : connections) {
            Network neighbor = byCable.get(cable);
            if (target == null || neighbor.cables.size() > target.cables.size()) {
                target = neighbor;
            }
        }
        for (long cable : connections) {
            Network neighbor = byCable.get(cable);
            if (neighbor != target) {
                merge(target, neighbor);
            }
        }
        return target;
    }

    private void merge(Network target, Network source) {
        for (long cable : source.cables) {
            target.cables.add(cable);
            byCable.put(cable, target);
        }
        if (!source.switches.isEmpty()) {
            registry.unregister(dimension, source.id);
            for (long pos : source.switches) {
                connectSwitch(target, pos);
            }
        }
    }

    public void removeNode(long pos) {
        removeNodes(LongSets.singleton(pos));
    }

    void removeNodes(LongSet removed) {
        // 先按原接线面收集仍保留的断点，再一次性移除整批网线和机器。
        Map<Network, LongSet> boundaries = new HashMap<>();
        for (long pos : removed) {
            forEachConnectedCable(pos, neighbor -> {
                if (!removed.contains(neighbor)) {
                    boundaries.computeIfAbsent(byCable.get(neighbor), key -> new LongOpenHashSet()).add(neighbor);
                }
            });
        }
        for (long pos : removed) {
            deviceSides.remove(pos);
            switchPositions.remove(pos);
            Network network = byCable.remove(pos);
            if (network != null) {
                network.cables.remove(pos);
                // 最后一段网线消失时没有断点，仍需撤销交换机登记。
                if (!network.switches.isEmpty()) {
                    boundaries.computeIfAbsent(network, key -> new LongOpenHashSet());
                }
            }
        }
        boundaries.forEach(this::split);
    }

    private void split(Network original, LongSet boundary) {
        long oldId = original.id;
        Network largest = original;
        while (boundary.size() > 1) {
            LongSet part = findDetachedPart(original, boundary);
            if (part.isEmpty()) {
                break;
            }
            Network detached = new Network(nextId++, part);
            for (long cable : part) {
                original.cables.remove(cable);
                byCable.put(cable, detached);
            }
            if (largest == original || detached.cables.size() > largest.cables.size()) {
                largest = detached;
            }
        }
        // 分裂后让最大的连通分量保留原 ID。
        if (largest.cables.size() > original.cables.size()) {
            original.id = largest.id;
            largest.id = oldId;
        }
        // 等 ID 交换完毕后，只重新分配原网络的交换机，跳过已拆除或断线的机器。
        if (!original.switches.isEmpty()) {
            registry.unregister(dimension, oldId);
            LongSet previous = original.switches;
            original.switches = LongSets.EMPTY_SET;
            for (long pos : previous) {
                if (switchPositions.contains(pos)) {
                    connectSwitch(getDeviceNetwork(pos), pos);
                }
            }
        }
    }

    private LongSet findDetachedPart(Network network, LongSet boundary) {
        long start = boundary.iterator().nextLong();
        boundary.remove(start);
        Search first = new Search(start);
        if (boundary.size() == 1) {
            // 只有两侧时交替扩展。相遇说明仍连通，否则先搜索完的一侧更小。
            Search second = new Search(boundary.iterator().nextLong());
            while (true) {
                if (second.visited.contains(first.advance(network))) {
                    return LongSets.EMPTY_SET;
                }
                if (first.queue.isEmpty()) {
                    return first.visited;
                }
                Search swap = first;
                first = second;
                second = swap;
            }
        }
        // 多个断点时，每个剩余分量至少包含一个断点。找到全部断点即可停止。
        while (!first.queue.isEmpty()) {
            boundary.remove(first.advance(network));
            if (boundary.isEmpty()) {
                return LongSets.EMPTY_SET;
            }
        }
        return first.visited;
    }

    private final class Search {
        final LongSet visited = new LongOpenHashSet();
        final LongArrayFIFOQueue queue = new LongArrayFIFOQueue();

        Search(long start) {
            visited.add(start);
            queue.enqueue(start);
        }

        long advance(Network network) {
            long pos = queue.dequeueLong();
            forEachConnectedCable(pos, neighbor -> {
                if (byCable.get(neighbor) == network && visited.add(neighbor)) {
                    queue.enqueue(neighbor);
                }
            });
            return pos;
        }
    }
}
