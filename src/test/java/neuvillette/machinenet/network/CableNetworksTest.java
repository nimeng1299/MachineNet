package neuvillette.machinenet.network;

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
        networks.removeNode(0);
        assertEquals(0, networks.getCableNetworkId(0));
        assertNotEquals(id, networks.getCableNetworkId(left));
        assertTrue(networks.getCableNetworkId(left) > 0);
        assertEquals(id, networks.getCableNetworkId(right));
        networks.removeNode(end);
        assertEquals(id, networks.getCableNetworkId(right));
    }

    @Test
    void deviceMergesExistingNetworksAndSplitsThemOnRemoval() {
        long west = BlockPos.asLong(-1, 0, 0);
        long east = BlockPos.asLong(1, 0, 0);
        long end = BlockPos.asLong(2, 0, 0);
        networks.addCable(west);
        networks.addCable(east);
        networks.addCable(end);
        long id = networks.getCableNetworkId(east);
        assertNotEquals(id, networks.getCableNetworkId(west));

        networks.updateDevice(0, side -> true);
        assertEquals(id, networks.getCableNetworkId(west));
        assertEquals(id, networks.getDeviceNetworkId(0));
        assertEquals(id, networks.getCableNetworkId(end));
        networks.removeNode(0);
        assertEquals(0, networks.getDeviceNetworkId(0));
        assertEquals(id, networks.getCableNetworkId(east));
        assertNotEquals(id, networks.getCableNetworkId(west));
    }

    @Test
    void deviceFiltersCablesAddedLaterAndReactsToSideChanges() {
        long up = BlockPos.asLong(0, 1, 0);
        long east = BlockPos.asLong(1, 0, 0);
        long west = BlockPos.asLong(-1, 0, 0);
        networks.updateDevice(0, side -> side == Direction.UP || side == Direction.EAST);
        networks.addCable(west);
        assertEquals(0, networks.getDeviceNetworkId(0));
        networks.addCable(up);
        long id = networks.getCableNetworkId(up);
        assertEquals(id, networks.getDeviceNetworkId(0));
        networks.addCable(east);
        assertEquals(id, networks.getCableNetworkId(east));
        assertNotEquals(id, networks.getCableNetworkId(west));

        networks.updateDevice(0, side -> side.getAxis() == Direction.Axis.X);
        long horizontal = networks.getDeviceNetworkId(0);
        assertEquals(horizontal, networks.getCableNetworkId(west));
        assertEquals(horizontal, networks.getCableNetworkId(east));
        assertNotEquals(horizontal, networks.getCableNetworkId(up));
        networks.updateDevice(0, side -> false);
        assertEquals(0, networks.getDeviceNetworkId(0));
        assertNotEquals(networks.getCableNetworkId(west), networks.getCableNetworkId(east));
    }

    @Test
    void closingOneSidePreservesTheIdOfTheLargerConnectedPart() {
        networks.updateDevice(0, side -> true);
        for (int i = 1; i <= 3; i++) {
            networks.addCable(BlockPos.asLong(0, i, 0));
            if (i <= 2) {
                networks.addCable(BlockPos.asLong(i, 0, 0));
                networks.addCable(BlockPos.asLong(-i, 0, 0));
            }
        }
        long id = networks.getDeviceNetworkId(0);
        networks.updateDevice(0, side -> side != Direction.UP);
        assertEquals(id, networks.getDeviceNetworkId(0));
        assertEquals(id, networks.getCableNetworkId(BlockPos.asLong(-2, 0, 0)));
        assertEquals(id, networks.getCableNetworkId(BlockPos.asLong(2, 0, 0)));
        assertNotEquals(id, networks.getCableNetworkId(BlockPos.asLong(0, 3, 0)));
    }

    @Test
    void cuttingTheCableBetweenTwoDevicesSeparatesTheirNetworks() {
        long left = BlockPos.asLong(-1, 0, 0);
        long right = BlockPos.asLong(1, 0, 0);
        networks.updateDevice(left, side -> true);
        networks.updateDevice(right, side -> true);
        networks.addCable(BlockPos.asLong(-2, 0, 0));
        networks.addCable(BlockPos.asLong(2, 0, 0));
        assertNotEquals(networks.getDeviceNetworkId(left), networks.getDeviceNetworkId(right));
        networks.addCable(0);
        assertEquals(networks.getCableNetworkId(0), networks.getDeviceNetworkId(left));
        assertEquals(networks.getCableNetworkId(0), networks.getDeviceNetworkId(right));
        networks.removeNode(0);
        assertNotEquals(networks.getDeviceNetworkId(left), networks.getDeviceNetworkId(right));
    }

    @Test
    void alternatePathThroughDeviceKeepsNetworkConnectedAfterCut() {
        long up = BlockPos.asLong(0, 1, 0);
        long east = BlockPos.asLong(1, 0, 0);
        long corner = BlockPos.asLong(1, 1, 0);
        networks.addCable(up);
        networks.addCable(east);
        networks.addCable(corner);
        long id = networks.getCableNetworkId(corner);
        networks.updateDevice(0, side -> true);
        networks.removeNode(corner);
        assertEquals(id, networks.getCableNetworkId(up));
        assertEquals(id, networks.getCableNetworkId(east));
        networks.removeNode(up);
        assertEquals(id, networks.getDeviceNetworkId(0));
        networks.removeNode(east);
        assertEquals(0, networks.getDeviceNetworkId(0));
    }

    @Test
    void adjacentMachinesNeedACableBetweenTheirNetworks() {
        long other = BlockPos.asLong(1, 0, 0);
        networks.updateDevice(0, side -> true);
        networks.updateDevice(other, side -> true);
        networks.addCable(BlockPos.asLong(-1, 0, 0));
        assertEquals(0, networks.getDeviceNetworkId(other));
        networks.addCable(BlockPos.asLong(2, 0, 0));
        assertNotEquals(networks.getDeviceNetworkId(0), networks.getDeviceNetworkId(other));
    }

    @Test
    void sixWayJunctionCanSplitIntoSixIndependentNetworks() {
        networks.addCable(0);
        for (Direction side : Direction.values()) {
            networks.addCable(BlockPos.offset(0, side));
        }
        networks.removeNode(0);
        Set<Long> ids = new HashSet<>();
        for (Direction side : Direction.values()) {
            ids.add(networks.getCableNetworkId(BlockPos.offset(0, side)));
        }
        assertEquals(6, ids.size());
        networks.updateDevice(0, side -> true);
        long id = networks.getDeviceNetworkId(0);
        assertTrue(ids.contains(id));
        for (Direction side : Direction.values()) {
            assertEquals(id, networks.getCableNetworkId(BlockPos.offset(0, side)));
        }
    }

    @Test
    void unloadingAndReloadingTheMiddleChunkRestoresConnectivity() {
        long device = BlockPos.asLong(0, 64, 0);
        long left = BlockPos.asLong(-1, 64, 0);
        long right = BlockPos.asLong(16, 64, 0);
        networks.addCable(left);
        networks.updateDevice(device, side -> true);
        for (int x = 1; x <= 16; x++) {
            networks.addCable(BlockPos.asLong(x, 64, 0));
        }
        assertEquals(networks.getCableNetworkId(left), networks.getCableNetworkId(right));
        LongSet middle = new LongOpenHashSet();
        for (int x = 0; x < 16; x++) {
            middle.add(BlockPos.asLong(x, 64, 0));
        }
        networks.removeNodes(middle);
        assertEquals(0, networks.getDeviceNetworkId(device));
        assertNotEquals(networks.getCableNetworkId(left), networks.getCableNetworkId(right));
        middle.remove(device);
        for (long cable : middle) {
            assertEquals(0, networks.getCableNetworkId(cable));
            networks.addCable(cable);
        }
        assertNotEquals(networks.getCableNetworkId(left), networks.getCableNetworkId(right));
        networks.updateDevice(device, side -> true);
        assertEquals(networks.getCableNetworkId(left), networks.getCableNetworkId(right));
    }

    @Test
    void cuttingEitherEndOfALongLineKeepsTheMiddleId() {
        for (int x = -50_000; x <= 50_000; x++) {
            networks.addCable(BlockPos.asLong(x, 0, 0));
        }
        long id = networks.getCableNetworkId(0);
        for (int sign : new int[] {-1, 1}) {
            networks.removeNode(BlockPos.asLong(sign * 49_999, 0, 0));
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
                networks.removeNode(pos.asLong());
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
