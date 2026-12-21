package com.mailforge.gateway.policy;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class IpMatcherTest {

    @Test
    void emptyRuleListAllowsEverything() {
        assertTrue(IpMatcher.matchesAny("203.0.113.7", List.of()));
    }

    @Test
    void matchesSingleAddressAndCidr() {
        assertTrue(IpMatcher.matchesAny("203.0.113.7", List.of("203.0.113.7")));
        assertTrue(IpMatcher.matchesAny("10.1.2.3", List.of("192.168.0.0/16", "10.0.0.0/8")));
        assertTrue(IpMatcher.matchesAny("172.18.5.9", List.of("172.16.0.0/12")));
        assertFalse(IpMatcher.matchesAny("172.32.0.1", List.of("172.16.0.0/12")));
    }

    @Test
    void matchesIpv6() {
        assertTrue(IpMatcher.matchesAny("2001:db8::1", List.of("2001:db8::/32")));
        assertFalse(IpMatcher.matchesAny("2001:db9::1", List.of("2001:db8::/32")));
        assertFalse(IpMatcher.matchesAny("10.0.0.1", List.of("2001:db8::/32")));
    }

    @Test
    void rejectsGarbage() {
        assertFalse(IpMatcher.matchesAny("not-an-ip", List.of("0.0.0.0/0")));
        assertFalse(IpMatcher.matchesAny("10.0.0.1", List.of("10.0.0.0/99")));
    }
}
