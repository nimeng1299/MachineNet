package neuvillette.machinenet.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

class SwitchRegistryTest {
    private final SwitchRegistry registry = new SwitchRegistry();
    private final CableNetworks networks = new CableNetworks(Level.OVERWORLD, registry);

    private static long pos(int x) {
        return BlockPos.asLong(x, 64, 0);
    }

    private static GlobalPos position(int x) {
        return GlobalPos.of(Level.OVERWORLD, BlockPos.of(pos(x)));
    }

    private void addSwitch(int x) {
        networks.updateDevice(pos(x), side -> true, true);
    }

    private void assertOwner(int x, long id) {
        assertNotEquals(0, id);
        assertEquals(position(x), registry.getSwitchPosition(Level.OVERWORLD, id));
        assertEquals(id, registry.getNetworkId(position(x)));
        assertEquals(IpAddress.parse("192.168.1.1"), registry.getDefaultLanIpAddress(position(x)));
    }

    @Test
    void firstSwitchKeepsItsBindingUntilRemoved() {
        networks.addCable(pos(0));
        long id = networks.getCableNetworkId(pos(0));
        addSwitch(1);
        addSwitch(-1);
        addSwitch(1);
        assertOwner(1, id);
        assertEquals(id, networks.getDeviceNetworkId(pos(-1)));
        assertEquals(0, registry.getNetworkId(position(-1)));
        assertNull(registry.getDefaultLanIpAddress(position(-1)));

        networks.removeNode(pos(1));
        assertEquals(0, registry.getNetworkId(position(1)));
        assertNull(registry.getDefaultLanIpAddress(position(1)));
        assertOwner(-1, id);
        networks.removeNode(pos(-1));
        assertNull(registry.getSwitchPosition(Level.OVERWORLD, id));
    }

    @Test
    void registersOnConnectionAndForgetsTheLastRemovedCable() {
        addSwitch(0);
        assertNull(registry.getSwitchPosition(Level.OVERWORLD, 0));
        assertNull(registry.getDefaultLanIpAddress(position(0)));
        networks.addCable(pos(1));
        long id = networks.getCableNetworkId(pos(1));
        assertOwner(0, id);
        networks.removeNode(pos(1));
        assertNull(registry.getSwitchPosition(Level.OVERWORLD, id));
        assertEquals(0, registry.getNetworkId(position(0)));
        assertNull(registry.getDefaultLanIpAddress(position(0)));
        networks.addCable(pos(-1));
        assertOwner(0, networks.getCableNetworkId(pos(-1)));
    }

    @Test
    void mergeKeepsTheSurvivingNetworksSwitchAndSplitRestoresBoth() {
        networks.addCable(pos(-1));
        networks.addCable(pos(1));
        networks.addCable(pos(2));
        addSwitch(-2);
        addSwitch(3);
        long left = networks.getCableNetworkId(pos(-1));
        long right = networks.getCableNetworkId(pos(1));
        assertOwner(-2, left);
        assertOwner(3, right);

        networks.addCable(pos(0));
        assertOwner(3, right);
        assertNull(registry.getSwitchPosition(Level.OVERWORLD, left));
        assertEquals(0, registry.getNetworkId(position(-2)));
        assertNull(registry.getDefaultLanIpAddress(position(-2)));
        networks.removeNode(pos(0));
        assertOwner(-2, networks.getCableNetworkId(pos(-1)));
        assertOwner(3, right);
    }

    @Test
    void placingASwitchAcrossTwoNetworksDoesNotDisplaceAnExistingSwitch() {
        networks.addCable(pos(-1));
        networks.addCable(pos(1));
        networks.addCable(pos(2));
        addSwitch(-2);
        long left = networks.getCableNetworkId(pos(-1));
        long right = networks.getCableNetworkId(pos(1));
        addSwitch(0);
        assertOwner(-2, right);
        assertNull(registry.getSwitchPosition(Level.OVERWORLD, left));
        assertEquals(0, registry.getNetworkId(position(0)));
        networks.removeNode(pos(0));
        assertOwner(-2, networks.getCableNetworkId(pos(-1)));
        assertNull(registry.getSwitchPosition(Level.OVERWORLD, right));
    }

    @Test
    void batchUnloadAndReloadRebuildsBindings() {
        addSwitch(0);
        networks.addCable(pos(1));
        networks.addCable(pos(2));
        addSwitch(3);
        long id = networks.getCableNetworkId(pos(2));
        networks.removeNodes(LongSet.of(pos(0), pos(1)));
        assertOwner(3, id);
        networks.addCable(pos(1));
        addSwitch(0);
        assertOwner(3, id);
        networks.removeNodes(LongSet.of(pos(0), pos(1), pos(2), pos(3)));
        assertNull(registry.getSwitchPosition(Level.OVERWORLD, id));
        assertEquals(0, registry.getNetworkId(position(3)));
    }

    @Test
    void sameIdAndCoordinatesAreIndependentAcrossDimensionsAndSaves() {
        CableNetworks nether = new CableNetworks(Level.NETHER, registry);
        networks.addCable(pos(0));
        nether.addCable(pos(0));
        long id = networks.getCableNetworkId(pos(0));
        assertEquals(id, nether.getCableNetworkId(pos(0)));
        addSwitch(1);
        nether.updateDevice(pos(1), side -> true, true);
        GlobalPos other = GlobalPos.of(Level.NETHER, BlockPos.of(pos(1)));
        assertEquals(other, registry.getSwitchPosition(Level.NETHER, id));
        assertEquals(id, registry.getNetworkId(other));
        assertNull(new SwitchRegistry().getSwitchPosition(Level.OVERWORLD, id));
        nether.removeNode(pos(1));
        assertNull(registry.getSwitchPosition(Level.NETHER, id));
        assertOwner(1, id);
    }
}
