package com.mailforge.gateway.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.BufferedReader;
import java.io.StringReader;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class AuthProtocolHandlerTest {

    private final LoginVerifier verifier = (user, password) ->
            "mf-app".equals(user) && "secret".equals(password) ? Optional.of("mf-app") : Optional.empty();

    @Test
    void handshakeAnnouncesMechanisms() throws Exception {
        List<String> lines = run("VERSION\t1\t2\nCPID\t42\n");
        assertEquals("VERSION\t1\t2", lines.get(0));
        assertTrue(lines.contains("MECH\tPLAIN\tplaintext"));
        assertTrue(lines.contains("MECH\tLOGIN\tplaintext"));
        assertEquals("DONE", lines.get(lines.size() - 1));
    }

    @Test
    void plainWithInitialResponseSucceeds() throws Exception {
        List<String> lines = run("VERSION\t1\t2\nAUTH\t1\tPLAIN\tservice=smtp\tresp=" + b64("\0mf-app\0secret") + "\n");
        assertEquals("OK\t1\tuser=mf-app", last(lines));
    }

    @Test
    void plainWithWrongPasswordFails() throws Exception {
        List<String> lines = run("VERSION\t1\t2\nAUTH\t7\tPLAIN\tservice=smtp\tresp=" + b64("\0mf-app\0nope") + "\n");
        assertEquals("FAIL\t7\tuser=mf-app", last(lines));
    }

    @Test
    void plainWithoutInitialResponseUsesContinuation() throws Exception {
        List<String> lines = run("VERSION\t1\t2\nAUTH\t2\tPLAIN\tservice=smtp\nCONT\t2\t" + b64("\0mf-app\0secret") + "\n");
        assertTrue(lines.contains("CONT\t2\t"));
        assertEquals("OK\t2\tuser=mf-app", last(lines));
    }

    @Test
    void plainRejectsForeignAuthorizationIdentity() throws Exception {
        List<String> lines = run("VERSION\t1\t2\nAUTH\t3\tPLAIN\tservice=smtp\tresp=" + b64("other\0mf-app\0secret") + "\n");
        assertEquals("FAIL\t3", last(lines));
    }

    @Test
    void loginMechanismAsksForUsernameThenPassword() throws Exception {
        List<String> lines = run("VERSION\t1\t2\nAUTH\t4\tLOGIN\tservice=smtp\n"
                + "CONT\t4\t" + b64("mf-app") + "\nCONT\t4\t" + b64("secret") + "\n");
        assertTrue(lines.contains("CONT\t4\t" + b64("Username:")));
        assertTrue(lines.contains("CONT\t4\t" + b64("Password:")));
        assertEquals("OK\t4\tuser=mf-app", last(lines));
    }

    @Test
    void unknownMechanismFails() throws Exception {
        assertEquals("FAIL\t5", last(run("VERSION\t1\t2\nAUTH\t5\tCRAM-MD5\tservice=smtp\n")));
    }

    private List<String> run(String input) throws Exception {
        StringWriter out = new StringWriter();
        new AuthProtocolHandler(verifier, Duration.ZERO).handle(new BufferedReader(new StringReader(input)), out);
        return out.toString().lines().toList();
    }

    private static String last(List<String> lines) {
        return lines.get(lines.size() - 1);
    }

    private static String b64(String value) {
        return Base64.getEncoder().encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }
}
