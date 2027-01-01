package neuvillette.machinenet.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class IpAddressTest {
    @Test
    void parsesOctetsInDisplayOrder() {
        assertEquals(new IpAddress(192, 168, 1, 10), IpAddress.parse("192.168.1.10"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0.0.0.0", "255.255.255.255", "10.0.0.1", "203.0.113.42"})
    void roundTripsDottedDecimal(String address) {
        assertEquals(address, IpAddress.parse(address).toString());
    }

    @Test
    void rejectsOutOfRangeOctetsOnConstruction() {
        assertThrows(IllegalArgumentException.class, () -> new IpAddress(-1, 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new IpAddress(0, 0, 0, 256));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "", "1.2.3", "1.2.3.4.5", "1.2.3.4.", "1..3.4", "1.2.3.", "1.256.3.4",
            "1.2.-1.4", "1.2.3.+4", "01.2.3.4", "1.2.3.4 ", "a.b.c.d", "::1"
    })
    void rejectsInvalidAddresses(String address) {
        assertThrows(IllegalArgumentException.class, () -> IpAddress.parse(address));
    }

    @ParameterizedTest
    @CsvSource({
            "192.168.1.10, 192.168.1.0, 255.255.255.0, true",
            "192.168.2.10, 192.168.1.0, 255.255.255.0, false",
            "192.168.1.127, 192.168.1.10, 255.255.255.128, true",
            "192.168.1.128, 192.168.1.10, 255.255.255.128, false",
            "0.0.0.0, 255.255.255.255, 0.0.0.0, true",
            "10.0.0.1, 10.0.0.1, 255.255.255.255, true",
            "10.0.0.2, 10.0.0.1, 255.255.255.255, false"
    })
    void checksSubnetMembership(String address, String network, String mask, boolean expected) {
        assertEquals(expected, IpAddress.parse(address).isInSubnet(IpAddress.parse(network), IpAddress.parse(mask)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"255.0.255.0", "255.255.255.127", "0.0.0.1"})
    void rejectsNonContiguousSubnetMasks(String mask) {
        IpAddress address = IpAddress.parse("192.168.1.10");
        assertThrows(IllegalArgumentException.class, () -> address.isInSubnet(address, IpAddress.parse(mask)));
    }
}
