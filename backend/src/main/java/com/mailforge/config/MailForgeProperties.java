package com.mailforge.config;

import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "mailforge")
public record MailForgeProperties(
        String modules,
        String mailHostname,
        String panelBaseUrl,
        String jwtSecret,
        int jwtTtlMinutes,
        String secretEncKey,
        String serviceToken,
        String superadminEmail,
        String superadminPassword,
        boolean webhookAllowPrivate) {

    public Set<String> installedModules() {
        return Arrays.stream((modules == null ? "" : modules).split(","))
                .map(m -> m.trim().toLowerCase(Locale.ROOT))
                .filter(m -> !m.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
    }

    public boolean smtpInstalled() {
        return installedModules().contains("smtp");
    }

    public boolean inboxInstalled() {
        return installedModules().contains("inbox");
    }
}
