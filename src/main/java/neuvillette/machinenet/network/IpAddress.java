package neuvillette.machinenet.network;

import java.util.regex.Pattern;

/** 不可变的 IPv4 地址，四段按点分十进制的顺序排列。 */
public record IpAddress(int first, int second, int third, int fourth) {
    private static final Pattern OCTET = Pattern.compile("0|[1-9][0-9]{0,2}");

    public IpAddress {
        checkOctet(first);
        checkOctet(second);
        checkOctet(third);
        checkOctet(fourth);
    }

    private static void checkOctet(int value) {
        if (value < 0 || value > 255) {
            throw new IllegalArgumentException("IPv4 octet out of range: " + value);
        }
    }

    /** 解析如 192.168.1.10 的地址，各段不允许有前导零。 */
    public static IpAddress parse(String address) {
        String[] parts = address.split("\\.", 5);
        if (parts.length != 4) {
            throw new IllegalArgumentException("Expected four IPv4 octets: " + address);
        }
        return new IpAddress(parseOctet(parts[0]), parseOctet(parts[1]), parseOctet(parts[2]), parseOctet(parts[3]));
    }

    private static int parseOctet(String part) {
        if (!OCTET.matcher(part).matches()) {
            throw new IllegalArgumentException("Invalid IPv4 octet: " + part);
        }
        return Integer.parseInt(part);
    }

    /**
     * 判断当前地址是否属于指定子网。networkAddress 可以是该子网内的任意地址。
     *
     * @throws IllegalArgumentException 如果子网掩码中的 1 没有从最高位开始连续排列
     */
    public boolean isInSubnet(IpAddress networkAddress, IpAddress subnetMask) {
        int mask = subnetMask.toInt();
        if (Integer.bitCount(mask) != Integer.numberOfLeadingZeros(~mask)) {
            throw new IllegalArgumentException("Invalid IPv4 subnet mask: " + subnetMask);
        }
        return (toInt() & mask) == (networkAddress.toInt() & mask);
    }

    private int toInt() {
        return (first << 24) | (second << 16) | (third << 8) | fourth;
    }

    @Override
    public String toString() {
        return first + "." + second + "." + third + "." + fourth;
    }
}
