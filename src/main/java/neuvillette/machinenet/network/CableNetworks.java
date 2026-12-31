package neuvillette.machinenet.network;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.longs.LongSets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.event.level.ChunkEvent;
import neuvillette.machinenet.MachineNet;
import neuvillette.machinenet.block.NetworkCableBlock;

/** 每个服务端维度独立维护已加载的网线。ID 只在当前维度的运行期间有效。 */
public final class CableNetworks {
    private static final Direction[] SIDES = Direction.values();
    private final Long2ObjectOpenHashMap<Network> byCable = new Long2ObjectOpenHashMap<>();
    private long nextId = 1;

    private static final class Network {
        long id;
        final LongSet cables;

        Network(long id, LongSet cables) {
            this.id = id;
            this.cables = cables;
        }
    }

    public static void onChunkLoad(ChunkEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level && event.getChunk() instanceof LevelChunk chunk) {
            CableNetworks networks = level.getData(MachineNet.NETWORKS);
            // findBlocks 会跳过调色板中没有网线的区段，不访问相邻区块。
            chunk.findBlocks(state -> state.getBlock() instanceof NetworkCableBlock,
                    (pos, state) -> networks.addCable(pos.asLong()));
        }
    }

    public static void onChunkUnload(ChunkEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level && event.getChunk() instanceof LevelChunk chunk) {
            LongSet removed = new LongOpenHashSet();
            chunk.findBlocks(state -> state.getBlock() instanceof NetworkCableBlock,
                    (pos, state) -> removed.add(pos.asLong()));
            if (!removed.isEmpty()) {
                level.getData(MachineNet.NETWORKS).removeCables(removed);
            }
        }
    }

    /** 0 表示该位置没有已加载的网线。 */
    public long getCableNetworkId(long pos) {
        Network network = byCable.get(pos);
        return network == null ? 0 : network.id;
    }

    /** 机器只查询可接线面的网络，不参与网线之间的连通性计算。 */
    public long[] getAdjacentNetworkIds(long pos, Predicate<Direction> canConnect) {
        LongArrayList ids = new LongArrayList(SIDES.length);
        for (Direction side : SIDES) {
            long id = getCableNetworkId(BlockPos.offset(pos, side));
            if (id != 0 && canConnect.test(side) && !ids.contains(id)) {
                ids.add(id);
            }
        }
        long[] result = ids.toLongArray();
        Arrays.sort(result);
        return result;
    }

    public void addCable(long pos) {
        if (byCable.containsKey(pos)) {
            return;
        }
        Network target = null;
        int connections = 0;
        for (Direction side : SIDES) {
            Network neighbor = byCable.get(BlockPos.offset(pos, side));
            if (neighbor != null) {
                connections++;
                if (target == null || neighbor.cables.size() > target.cables.size()) {
                    target = neighbor;
                }
            }
        }
        if (target == null) {
            target = new Network(nextId++, new LongOpenHashSet());
        } else if (connections > 1) {
            for (Direction side : SIDES) {
                Network neighbor = byCable.get(BlockPos.offset(pos, side));
                if (neighbor != null && neighbor != target) {
                    merge(target, neighbor);
                }
            }
        }
        target.cables.add(pos);
        byCable.put(pos, target);
    }

    private void merge(Network target, Network source) {
        for (long cable : source.cables) {
            target.cables.add(cable);
            byCable.put(cable, target);
        }
    }

    public void removeCable(long pos) {
        removeCables(LongSets.singleton(pos));
    }

    void removeCables(LongSet removed) {
        // 先移除整批网线，再按原网络收集断点，避免卸载区块时逐根重建。
        for (long pos : removed) {
            Network network = byCable.remove(pos);
            if (network != null) {
                network.cables.remove(pos);
            }
        }
        Map<Network, LongSet> boundaries = new HashMap<>();
        for (long pos : removed) {
            for (Direction side : SIDES) {
                long neighbor = BlockPos.offset(pos, side);
                Network network = byCable.get(neighbor);
                if (network != null) {
                    boundaries.computeIfAbsent(network, key -> new LongOpenHashSet()).add(neighbor);
                }
            }
        }
        boundaries.forEach(this::split);
    }

    private void split(Network original, LongSet boundary) {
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
            long oldId = original.id;
            original.id = largest.id;
            largest.id = oldId;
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
            for (Direction side : SIDES) {
                long neighbor = BlockPos.offset(pos, side);
                if (byCable.get(neighbor) == network && visited.add(neighbor)) {
                    queue.enqueue(neighbor);
                }
            }
            return pos;
        }
    }
}
