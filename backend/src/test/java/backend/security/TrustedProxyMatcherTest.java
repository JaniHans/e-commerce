package backend.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.InetAddress;
import org.junit.jupiter.api.Test;

class TrustedProxyMatcherTest {

    @Test
    void emptySpecMatchesNothing() {
        TrustedProxyMatcher matcher = new TrustedProxyMatcher("");
        assertThat(matcher.matches("10.0.0.1")).isFalse();
        assertThat(matcher.matches("127.0.0.1")).isFalse();
    }

    @Test
    void literalIpMatches() {
        TrustedProxyMatcher matcher = new TrustedProxyMatcher("10.0.0.1, 10.0.0.2");
        assertThat(matcher.matches("10.0.0.1")).isTrue();
        assertThat(matcher.matches("10.0.0.3")).isFalse();
    }

    @Test
    void cidrMatches() {
        TrustedProxyMatcher matcher = new TrustedProxyMatcher("10.0.0.0/8");
        assertThat(matcher.matches("10.1.2.3")).isTrue();
        assertThat(matcher.matches("11.0.0.1")).isFalse();
    }

    @Test
    void localhostHostnameMatchesResolvedLoopback() throws Exception {
        TrustedProxyMatcher matcher = new TrustedProxyMatcher("localhost");
        boolean matched = false;
        for (InetAddress address : InetAddress.getAllByName("localhost")) {
            if (matcher.matches(address.getHostAddress())) {
                matched = true;
                break;
            }
        }
        assertThat(matched).isTrue();
    }
}
