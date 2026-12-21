package com.mailforge.gateway.policy;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.BufferedReader;
import java.io.StringReader;
import java.io.StringWriter;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PolicyProtocolHandlerTest {

    @Test
    void answersEveryRequestWithAction() throws Exception {
        List<Map<String, String>> seen = new ArrayList<>();
        PolicyEngine engine = new PolicyEngine(null, null, null, Clock.systemUTC()) {
            @Override
            public String decide(Map<String, String> request) {
                seen.add(request);
                return "DUNNO";
            }
        };
        String input = "request=smtpd_access_policy\nprotocol_state=RCPT\nsasl_username=mf-app\n\n"
                + "request=smtpd_access_policy\nprotocol_state=END-OF-MESSAGE\nqueue_id=ABC123\n\n";
        StringWriter out = new StringWriter();
        new PolicyProtocolHandler(engine).handle(new BufferedReader(new StringReader(input)), out);

        assertEquals("action=DUNNO\n\naction=DUNNO\n\n", out.toString());
        assertEquals("mf-app", seen.get(0).get("sasl_username"));
        assertEquals("ABC123", seen.get(1).get("queue_id"));
    }

    @Test
    void anonymousRequestsPassThrough() {
        PolicyEngine engine = new PolicyEngine(null, null, null, Clock.systemUTC());
        assertEquals("DUNNO", engine.decide(Map.of("protocol_state", "RCPT")));
    }

    @Test
    void credentialChecksCoverAllWindowsAndTenantQuota() {
        SenderAccount account = new SenderAccount(SenderAccount.Kind.CREDENTIAL, 5, 9, "mf-app", true, true,
                10, 100, 1000, 5000, List.of());
        List<CounterCheck> checks = PolicyEngine.checksFor(account);
        assertEquals(5, checks.size());
        assertEquals(new CounterCheck("CREDENTIAL", 5, CounterWindow.MINUTE, 10), checks.get(0));
        assertEquals(new CounterCheck("TENANT", 9, CounterWindow.DAY, 5000), checks.get(4));
    }
}
