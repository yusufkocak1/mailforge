package com.mailforge.domain;

import java.util.ArrayList;
import java.util.Hashtable;
import java.util.List;
import java.util.Locale;
import javax.naming.NamingEnumeration;
import javax.naming.NamingException;
import javax.naming.directory.Attribute;
import javax.naming.directory.DirContext;
import javax.naming.directory.InitialDirContext;
import org.springframework.stereotype.Component;

@Component
public class JndiDnsResolver implements DnsResolver {

    @Override
    public List<String> txt(String name) {
        List<String> values = new ArrayList<>();
        for (String raw : lookup(name, "TXT")) {
            values.add(joinTxtChunks(raw));
        }
        return values;
    }

    @Override
    public List<String> mx(String name) {
        List<String> hosts = new ArrayList<>();
        for (String raw : lookup(name, "MX")) {
            String[] parts = raw.trim().split("\\s+");
            String host = parts[parts.length - 1].toLowerCase(Locale.ROOT);
            hosts.add(host.endsWith(".") ? host.substring(0, host.length() - 1) : host);
        }
        return hosts;
    }

    /**
     * Joins the character-strings of a TXT record as JNDI renders them: separated by
     * spaces, and quoted only when a chunk contains a space, quote or backslash. A long
     * DKIM key therefore arrives as {@code "v=DKIM1; k=rsa; p=MIIB..." Qx7...}: the
     * unquoted chunks belong to the value too.
     */
    static String joinTxtChunks(String raw) {
        String trimmed = raw.trim();
        if (trimmed.indexOf('"') < 0) {
            return trimmed;
        }
        StringBuilder sb = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < trimmed.length(); i++) {
            char c = trimmed.charAt(i);
            if (c == '"') {
                inQuotes = !inQuotes;
            } else if (inQuotes && c == '\\' && i + 1 < trimmed.length()) {
                sb.append(trimmed.charAt(++i));
            } else if (inQuotes || !Character.isWhitespace(c)) {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private static List<String> lookup(String name, String type) {
        Hashtable<String, String> env = new Hashtable<>();
        env.put("java.naming.factory.initial", "com.sun.jndi.dns.DnsContextFactory");
        env.put("com.sun.jndi.dns.timeout.initial", "2000");
        env.put("com.sun.jndi.dns.timeout.retries", "2");
        List<String> values = new ArrayList<>();
        try {
            DirContext context = new InitialDirContext(env);
            try {
                Attribute attribute = context.getAttributes(name, new String[] {type}).get(type);
                if (attribute != null) {
                    NamingEnumeration<?> all = attribute.getAll();
                    while (all.hasMore()) {
                        values.add(String.valueOf(all.next()));
                    }
                }
            } finally {
                context.close();
            }
        } catch (NamingException e) {
            return List.of();
        }
        return values;
    }
}
