package com.mailforge.credential;

public final class CredentialServiceAccess {

    public static String normalizeIps(String raw) {
        return CredentialService.normalizeIps(raw);
    }

    private CredentialServiceAccess() {}
}
