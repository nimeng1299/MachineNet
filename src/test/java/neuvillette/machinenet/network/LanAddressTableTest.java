package neuvillette.machinenet.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

class LanAddressTableTest {
    private static final IpAddress IP = IpAddress.parse("192.168.1.2");
    private static final BlockPos POS = new BlockPos(-12, 64, 8);
    private final LanAddressTable table = new LanAddressTable();

    @Test
    void allocatesOncePerPositionAndStoresBothDirections() {
        AtomicInteger changes = new AtomicInteger();
        LanAddressTable tracked = new LanAddressTable(changes::incrementAndGet);
        BlockPos.MutableBlockPos cursor = POS.mutable();
        assertEquals(IP, tracked.allocateLanIpAddress(cursor));
        cursor.move(1, 0, 0);
        assertEquals(POS, tracked.getMachinePosition(IP));
        assertEquals(IP, tracked.getLanIpAddress(POS));
        assertEquals(IP, tracked.allocateLanIpAddress(POS));
        assertEquals(1, changes.get());
        assertEquals(IpAddress.parse("192.168.1.3"), tracked.allocateLanIpAddress(cursor));
        assertEquals(2, changes.get());
    }

    @Test
    void honorsSavedBindingsAndReusesReleasedAddresses() {
        IpAddress manual = IpAddress.parse("192.168.1.42");
        table.record(manual, POS);
        table.record(IP, POS.east());
        LanAddressTable restored = new LanAddressTable();
        restored.load(table.save());

        assertEquals(manual, restored.allocateLanIpAddress(POS));
        assertEquals(IpAddress.parse("192.168.1.3"), restored.allocateLanIpAddress(POS.west()));
        assertEquals(POS.east(), restored.getMachinePosition(IP));
        restored.remove(IP);
        assertEquals(IP, restored.allocateLanIpAddress(POS.north()));
    }

    @Test
    void fullPoolStillReturnsExistingAddressesWithoutChangingTheTable() {
        for (int host = 2; host <= 254; host++) {
            assertEquals(new IpAddress(192, 168, 1, host), table.allocateLanIpAddress(POS.east(host)));
        }
        CompoundTag full = table.save();
        assertNull(table.allocateLanIpAddress(POS));
        assertEquals(IP, table.allocateLanIpAddress(POS.east(2)));
        assertEquals(full, table.save());
    }

    @Test
    void recordsASnapshotOfThePositionAndRemovesBothDirections() {
        BlockPos.MutableBlockPos cursor = POS.mutable();
        table.record(IP, cursor);
        cursor.move(1, 0, 0);
        assertEquals(POS, table.getMachinePosition(IP));
        assertEquals(IP, table.getLanIpAddress(POS));
        assertNull(table.getLanIpAddress(cursor));

        table.remove(IP);
        assertNull(table.getMachinePosition(IP));
        assertNull(table.getLanIpAddress(POS));
    }

    @Test
    void replacingEitherSideReleasesOldBindings() {
        IpAddress otherIp = IpAddress.parse("192.168.1.3");
        BlockPos otherPos = POS.east();
        table.record(IP, POS);
        table.record(otherIp, otherPos);
        table.record(IP, otherPos);
        assertNull(table.getLanIpAddress(POS));
        assertNull(table.getMachinePosition(otherIp));
        assertEquals(otherPos, table.getMachinePosition(IP));
        assertEquals(IP, table.getLanIpAddress(otherPos));
    }

    @Test
    void differentSwitchesCanRecordTheSameIpIndependently() {
        LanAddressTable other = new LanAddressTable();
        table.record(IP, POS);
        other.record(IP, POS.east());
        assertEquals(POS, table.getMachinePosition(IP));
        assertEquals(POS.east(), other.getMachinePosition(IP));
    }

    @Test
    void restoresBothDirectionsAndPersistsReplacementsAndRemovals() {
        IpAddress otherIp = IpAddress.parse("192.168.1.3");
        BlockPos otherPos = new BlockPos(32, -60, -100);
        table.record(IP, POS);
        table.record(otherIp, otherPos);
        LanAddressTable restored = new LanAddressTable();
        restored.load(table.save());
        assertEquals(POS, restored.getMachinePosition(IP));
        assertEquals(otherIp, restored.getLanIpAddress(otherPos));

        restored.record(IP, POS.north());
        restored.remove(otherIp);
        table.load(restored.save());
        assertEquals(POS.north(), table.getMachinePosition(IP));
        assertNull(table.getLanIpAddress(POS));
        assertNull(table.getMachinePosition(otherIp));
        assertNull(table.getLanIpAddress(otherPos));
    }

    @Test
    void onlyActualEditsMarkTheSwitchAsChanged() {
        AtomicInteger changes = new AtomicInteger();
        LanAddressTable tracked = new LanAddressTable(changes::incrementAndGet);
        tracked.record(IP, POS);
        tracked.record(IP, POS);
        tracked.load(tracked.save());
        assertEquals(1, changes.get());
        tracked.record(IP, POS.west());
        assertEquals(2, changes.get());
        tracked.remove(IP);
        tracked.remove(IP);
        assertEquals(3, changes.get());
    }

    @Test
    void loadsValidEntriesAndTreatsMissingTableAsEmpty() {
        table.record(IP, POS);
        CompoundTag saved = table.save();
        saved.putLong("invalid", POS.west().asLong());
        saved.putString("192.168.1.3", "invalid");
        table.load(saved);
        assertEquals(POS, table.getMachinePosition(IP));
        assertEquals(1, table.save().size());
        table.load(new CompoundTag());
        assertNull(table.getMachinePosition(IP));
        assertNull(table.getLanIpAddress(POS));
    }
}
