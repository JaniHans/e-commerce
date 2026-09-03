package backend.security;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.List;

/**
 * Matches a TCP peer against configured proxy hostnames, literal IPs, or CIDR ranges.
 * <p>
 * Empty configuration matches nothing, so published {@code :8080} traffic cannot
 * supply its own {@code X-Forwarded-*} client address.
 * </p>
 */
final class TrustedProxyMatcher {

    private final List<String> entries;

    TrustedProxyMatcher(String spec) {
        this.entries = parse(spec);
    }

    boolean matches(String remoteAddr) {
        if (remoteAddr == null || remoteAddr.isBlank() || entries.isEmpty()) {
            return false;
        }
        InetAddress peer;
        try {
            peer = InetAddress.getByName(remoteAddr.trim());
        } catch (UnknownHostException ex) {
            return false;
        }
        for (String entry : entries) {
            if (entry.contains("/")) {
                if (cidrContains(entry, peer)) {
                    return true;
                }
                continue;
            }
            try {
                for (InetAddress candidate : InetAddress.getAllByName(entry)) {
                    if (peer.equals(candidate)) {
                        return true;
                    }
                }
            } catch (UnknownHostException ignored) {
                // Compose DNS is unavailable until the frontend service exists; skip.
            }
        }
        return false;
    }

    private static List<String> parse(String spec) {
        List<String> parsed = new ArrayList<>();
        if (spec == null || spec.isBlank()) {
            return parsed;
        }
        for (String token : spec.split(",")) {
            String trimmed = token.trim();
            if (!trimmed.isEmpty()) {
                parsed.add(trimmed);
            }
        }
        return parsed;
    }

    private static boolean cidrContains(String cidr, InetAddress address) {
        int slash = cidr.lastIndexOf('/');
        if (slash <= 0 || slash == cidr.length() - 1) {
            return false;
        }
        InetAddress network;
        int prefix;
        try {
            network = InetAddress.getByName(cidr.substring(0, slash).trim());
            prefix = Integer.parseInt(cidr.substring(slash + 1).trim());
        } catch (UnknownHostException | NumberFormatException ex) {
            return false;
        }
        byte[] networkBytes = network.getAddress();
        byte[] addressBytes = address.getAddress();
        if (networkBytes.length != addressBytes.length) {
            return false;
        }
        int maxPrefix = networkBytes.length * 8;
        if (prefix < 0 || prefix > maxPrefix) {
            return false;
        }
        int fullBytes = prefix / 8;
        int remainBits = prefix % 8;
        for (int i = 0; i < fullBytes; i++) {
            if (networkBytes[i] != addressBytes[i]) {
                return false;
            }
        }
        if (remainBits == 0) {
            return true;
        }
        int mask = 0xFF << (8 - remainBits);
        return (networkBytes[fullBytes] & mask) == (addressBytes[fullBytes] & mask);
    }
}
