package com.mailforge.gateway.auth;

import java.util.Optional;

public interface LoginVerifier {

    /** Returns the canonical login name when the password matches an active account. */
    Optional<String> verify(String username, String password);
}
