package com.mailforge.domain;

public final class JndiDnsResolverAccess {

    public static String join(String raw) {
        return JndiDnsResolver.joinTxtChunks(raw);
    }

    private JndiDnsResolverAccess() {}
}
