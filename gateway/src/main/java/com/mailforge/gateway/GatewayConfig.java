package com.mailforge.gateway;

import java.nio.file.Path;
import java.util.Map;

public record GatewayConfig(
        String dbUrl,
        String dbUsername,
        String dbPassword,
        int authPort,
        int policyPort,
        Path maillogPath,
        boolean smtpModule,
        boolean inboxModule) {

    public static GatewayConfig fromEnv(Map<String, String> env) {
        return new GatewayConfig(
                env.getOrDefault("DB_URL", "jdbc:postgresql://localhost:5432/mailforge"),
                env.getOrDefault("DB_USERNAME", "mailforge"),
                env.getOrDefault("DB_PASSWORD", "mailforge"),
                Integer.parseInt(env.getOrDefault("AUTH_PORT", "12345")),
                Integer.parseInt(env.getOrDefault("POLICY_PORT", "10040")),
                Path.of(env.getOrDefault("MAILLOG_PATH", "/var/log/mail/postfix.log")),
                Boolean.parseBoolean(env.getOrDefault("SMTP_MODULE", "false")),
                Boolean.parseBoolean(env.getOrDefault("INBOX_MODULE", "false")));
    }
}
