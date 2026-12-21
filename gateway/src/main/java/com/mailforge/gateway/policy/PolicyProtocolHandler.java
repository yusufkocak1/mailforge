package com.mailforge.gateway.policy;

import com.mailforge.gateway.net.ConnectionHandler;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.Writer;
import java.util.HashMap;
import java.util.Map;

/** Postfix SMTP access policy delegation protocol: name=value lines, blank line ends a request. */
public final class PolicyProtocolHandler implements ConnectionHandler {

    private final PolicyEngine engine;

    public PolicyProtocolHandler(PolicyEngine engine) {
        this.engine = engine;
    }

    @Override
    public void handle(BufferedReader in, Writer out) throws IOException {
        Map<String, String> request = new HashMap<>();
        String line;
        while ((line = in.readLine()) != null) {
            if (line.isEmpty()) {
                out.write("action=" + engine.decide(request) + "\n\n");
                out.flush();
                request = new HashMap<>();
                continue;
            }
            int eq = line.indexOf('=');
            if (eq > 0) {
                request.put(line.substring(0, eq), line.substring(eq + 1));
            }
        }
    }
}
