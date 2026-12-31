package neuvillette.machinenet.network;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

class CableNetworksTest {
    private final CableNetworks networks = new CableNetworks();

    @Test
    void mergesAndSplitsKeepingTheLargerNetworkId() {
        long left = BlockPos.asLong(-1, 0, 0);
        long right = BlockPos.asLong(1, 0, 0);
        long end = BlockPos.asLong(2, 0, 0);
        networks.addCable(left);
        networks.addCable(right);
        networks.addCable(end);
        long id = networks.getCableNetworkId(right);
        assertTrue(id > 0);
        assertNotEquals(id, networks.getCableNetworkId(left));

        networks.addCable(0);
        networks.addCable(0);
        assertEquals(id, networks.getCableNetworkId(left));
        assertEquals(id, networks.getCableNetworkId(0));
        networks.removeCable(0);
        assertEquals(0, networks.getCableNetworkId(0));
        assertNotEquals(id, networks.getCableNetworkId(left));
        assertTrue(networks.getCableNetworkId(left) > 0);
        assertEquals(id, networks.getCableNetworkId(right));
        networks.removeCable(end);
        assertEquals(id, networks.getCableNetworkId(right));
    }

    @Test
    void deviceFiltersSidesWithoutBridgingAndDeduplicatesLoops() {
        long up = BlockPos.asLong(0, 1, 0);
        long east = BlockPos.asLong(1, 0, 0);
        long corner = BlockPos.asLong(1, 1, 0);
        networks.addCable(up);
        networks.addCable(east);
        long a = networks.getCableNetworkId(up);
        long b = networks.getCableNetworkId(east);
        assertNotEquals(a, b);
        assertArrayEquals(new long[] {a, b}, networks.getAdjacentNetworkIds(0, side -> true));
        assertArrayEquals(new long[] {b}, networks.getAdjacentNetworkIds(0, side -> side == Direction.EAST));
        assertArrayEquals(new long[0], networks.getAdjacentNetworkIds(0, side -> side == Direction.DOWN));

        networks.addCable(corner);
        long id = networks.getCableNetworkId(corner);
        assertArrayEquals(new long[] {id}, networks.getAdjacentNetworkIds(0, side -> true));
        networks.addCable(0);
        networks.removeCable(corner);
        assertEquals(id, networks.getCableNetworkId(up));
        assertEquals(id, networks.getCableNetworkId(east));
    }

    @Test
    void sixWayJunctionCanSplitIntoSixIndependentNetworks() {
        networks.addCable(0);
        for (Direction side : Direction.values()) {
            networks.addCable(BlockPos.offset(0, side));
        }
        networks.removeCable(0);
        assertEquals(6, networks.getAdjacentNetworkIds(0, side -> true).length);
        networks.addCable(0);
        assertEquals(1, networks.getAdjacentNetworkIds(0, side -> true).length);
    }

    @Test
    void unloadingAndReloadingTheMiddleChunkRestoresConnectivity() {
        for (int x = -1; x <= 16; x++) {
            networks.addCable(BlockPos.asLong(x, 64, 0));
        }
        long left = BlockPos.asLong(-1, 64, 0);
        long right = BlockPos.asLong(16, 64, 0);
        LongSet middle = new LongOpenHashSet();
        for (int x = 0; x < 16; x++) {
            middle.add(BlockPos.asLong(x, 64, 0));
        }
        networks.removeCables(middle);
        assertNotEquals(networks.getCableNetworkId(left), networks.getCableNetworkId(right));
        for (long cable : middle) {
            assertEquals(0, networks.getCableNetworkId(cable));
            networks.addCable(cable);
        }
        assertEquals(networks.getCableNetworkId(left), networks.getCableNetworkId(right));
    }

    @Test
    void cuttingEitherEndOfALongLineKeepsTheMiddleId() {
        for (int x = -50_000; x <= 50_000; x++) {
            networks.addCable(BlockPos.asLong(x, 0, 0));
        }
        long id = networks.getCableNetworkId(0);
        for (int sign : new int[] {-1, 1}) {
            networks.removeCable(BlockPos.asLong(sign * 49_999, 0, 0));
            assertNotEquals(id, networks.getCableNetworkId(BlockPos.asLong(sign * 50_000, 0, 0)));
            assertEquals(id, networks.getCableNetworkId(BlockPos.asLong(sign * 49_998, 0, 0)));
        }
    }

    @Test
    void randomChangesMatchAFreshFloodFill() {
        Random random = new Random(42);
        Set<BlockPos> cables = new HashSet<>();
        for (int i = 0; i < 500; i++) {
            BlockPos pos = new BlockPos(random.nextInt(5), random.nextInt(3), random.nextInt(5));
            if (cables.add(pos)) {
                networks.addCable(pos.asLong());
            } else {
                cables.remove(pos);
                networks.removeCable(pos.asLong());
                assertEquals(0, networks.getCableNetworkId(pos.asLong()));
            }

            Set<BlockPos> remaining = new HashSet<>(cables);
            Set<Long> ids = new HashSet<>();
            while (!remaining.isEmpty()) {
                BlockPos start = remaining.iterator().next();
                long id = networks.getCableNetworkId(start.asLong());
                assertTrue(id > 0 && ids.add(id));
                ArrayDeque<BlockPos> queue = new ArrayDeque<>();
                remaining.remove(start);
                queue.add(start);
                while (!queue.isEmpty()) {
                    BlockPos current = queue.remove();
                    assertEquals(id, networks.getCableNetworkId(current.asLong()));
                    for (Direction side : Direction.values()) {
                        BlockPos next = current.relative(side);
                        if (remaining.remove(next)) {
                            queue.add(next);
                        }
                    }
                }
            }
        }
    }
}
