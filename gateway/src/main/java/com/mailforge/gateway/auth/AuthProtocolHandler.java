package com.mailforge.gateway.auth;

import com.mailforge.gateway.net.ConnectionHandler;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Server side of the Dovecot authentication protocol (1.2), the dialect Postfix
 * speaks with smtpd_sasl_type = dovecot. Supports PLAIN and LOGIN.
 */
public final class AuthProtocolHandler implements ConnectionHandler {

    private static final AtomicLong CONNECTION_IDS = new AtomicLong();
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String USERNAME_PROMPT = encode("Username:");
    private static final String PASSWORD_PROMPT = encode("Password:");

    private final LoginVerifier verifier;
    private final Duration failureDelay;
    private final Map<String, LoginExchange> pending = new HashMap<>();

    public AuthProtocolHandler(LoginVerifier verifier) {
        this(verifier, Duration.ofSeconds(2));
    }

    public AuthProtocolHandler(LoginVerifier verifier, Duration failureDelay) {
        this.verifier = verifier;
        this.failureDelay = failureDelay;
    }

    @Override
    public void handle(BufferedReader in, Writer out) throws IOException {
        byte[] cookie = new byte[16];
        RANDOM.nextBytes(cookie);
        out.write("VERSION\t1\t2\n"
                + "MECH\tPLAIN\tplaintext\n"
                + "MECH\tLOGIN\tplaintext\n"
                + "SPID\t" + ProcessHandle.current().pid() + "\n"
                + "CUID\t" + CONNECTION_IDS.incrementAndGet() + "\n"
                + "COOKIE\t" + HexFormat.of().formatHex(cookie) + "\n"
                + "DONE\n");
        out.flush();

        String line;
        while ((line = in.readLine()) != null) {
            String[] fields = line.split("\t", -1);
            switch (fields[0]) {
                case "VERSION" -> {
                    if (fields.length < 2 || !"1".equals(fields[1])) {
                        return;
                    }
                }
                case "AUTH" -> startAuth(fields, out);
                case "CONT" -> continueAuth(fields, out);
                default -> {
                    // CPID and unknown commands need no answer.
                }
            }
        }
    }

    private void startAuth(String[] fields, Writer out) throws IOException {
        if (fields.length < 3) {
            return;
        }
        String id = fields[1];
        String mechanism = fields[2].toUpperCase();
        String initialResponse = null;
        for (int i = 3; i < fields.length; i++) {
            if (fields[i].startsWith("resp=")) {
                initialResponse = fields[i].substring(5);
            }
        }
        switch (mechanism) {
            case "PLAIN" -> {
                if (initialResponse == null) {
                    pending.put(id, LoginExchange.plain());
                    send(out, "CONT\t" + id + "\t");
                } else {
                    finishPlain(id, initialResponse, out);
                }
            }
            case "LOGIN" -> {
                if (initialResponse == null || initialResponse.isEmpty()) {
                    pending.put(id, LoginExchange.login(null));
                    send(out, "CONT\t" + id + "\t" + USERNAME_PROMPT);
                } else {
                    pending.put(id, LoginExchange.login(decode(initialResponse)));
                    send(out, "CONT\t" + id + "\t" + PASSWORD_PROMPT);
                }
            }
            default -> fail(id, null, out);
        }
    }

    private void continueAuth(String[] fields, Writer out) throws IOException {
        if (fields.length < 2) {
            return;
        }
        String id = fields[1];
        String data = fields.length > 2 ? fields[2] : "";
        LoginExchange exchange = pending.remove(id);
        if (exchange == null) {
            fail(id, null, out);
            return;
        }
        if (!exchange.loginMechanism()) {
            finishPlain(id, data, out);
        } else if (exchange.username() == null) {
            pending.put(id, LoginExchange.login(decode(data)));
            send(out, "CONT\t" + id + "\t" + PASSWORD_PROMPT);
        } else {
            finish(id, exchange.username(), decode(data), out);
        }
    }

    private void finishPlain(String id, String base64, Writer out) throws IOException {
        String decoded = decode(base64);
        String[] parts = decoded == null ? new String[0] : decoded.split("\0", -1);
        if (parts.length != 3 || (!parts[0].isEmpty() && !parts[0].equals(parts[1]))) {
            fail(id, null, out);
            return;
        }
        finish(id, parts[1], parts[2], out);
    }

    private void finish(String id, String username, String password, Writer out) throws IOException {
        var login = username == null ? Optional.<String>empty() : verifier.verify(username, password);
        if (login.isPresent()) {
            send(out, "OK\t" + id + "\tuser=" + escape(login.get()));
        } else {
            fail(id, username, out);
        }
    }

    private void fail(String id, String username, Writer out) throws IOException {
        try {
            Thread.sleep(failureDelay);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        send(out, "FAIL\t" + id + (username == null ? "" : "\tuser=" + escape(username)));
    }

    private static void send(Writer out, String line) throws IOException {
        out.write(line);
        out.write('\n');
        out.flush();
    }

    private static String decode(String base64) {
        try {
            return new String(Base64.getDecoder().decode(base64.trim()), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static String encode(String value) {
        return Base64.getEncoder().encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }

    private static String escape(String value) {
        return value.replace("\u0001", "\u00011").replace("\t", "\u0001t").replace("\n", "\u0001n");
    }

    private record LoginExchange(boolean loginMechanism, String username) {
        static LoginExchange plain() {
            return new LoginExchange(false, null);
        }

        static LoginExchange login(String username) {
            return new LoginExchange(true, username);
        }
    }
}
