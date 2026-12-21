package com.mailforge.gateway.policy;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.List;

/** Matches a client address against single addresses and CIDR blocks (IPv4 and IPv6). */
public final class IpMatcher {

    public static boolean matchesAny(String address, List<String> rules) {
        if (rules.isEmpty()) {
            return true;
        }
        byte[] client = parse(address);
        if (client == null) {
            return false;
        }
        return rules.stream().anyMatch(rule -> matches(client, rule));
    }

    private static boolean matches(byte[] client, String rule) {
        int slash = rule.indexOf('/');
        byte[] network = parse(slash < 0 ? rule : rule.substring(0, slash));
        if (network == null || network.length != client.length) {
            return false;
        }
        int bits;
        try {
            bits = slash < 0 ? network.length * 8 : Integer.parseInt(rule.substring(slash + 1));
        } catch (NumberFormatException e) {
            return false;
        }
        if (bits < 0 || bits > network.length * 8) {
            return false;
        }
        for (int i = 0; i < network.length && bits > 0; i++, bits -= 8) {
            int mask = bits >= 8 ? 0xFF : (0xFF << (8 - bits)) & 0xFF;
            if ((client[i] & mask) != (network[i] & mask)) {
                return false;
            }
        }
        return true;
    }

    private static byte[] parse(String value) {
        String trimmed = value.trim();
        if (trimmed.isEmpty() || !trimmed.matches("[0-9a-fA-F:.]+")) {
            return null;
        }
        try {
            return InetAddress.getByName(trimmed).getAddress();
        } catch (UnknownHostException e) {
            return null;
        }
    }

    private IpMatcher() {}
}
