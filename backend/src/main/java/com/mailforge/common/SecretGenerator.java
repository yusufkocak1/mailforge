package com.mailforge.common;

import java.security.SecureRandom;

public final class SecretGenerator {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String LOWER_ALNUM = "abcdefghijkmnpqrstuvwxyz23456789";
    private static final String PASSWORD_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789";

    public static String lowerAlnum(int length) {
        return random(LOWER_ALNUM, length);
    }

    /** Alphanumeric only: SMTP clients and config files never need escaping. */
    public static String password(int length) {
        return random(PASSWORD_CHARS, length);
    }

    private static String random(String alphabet, int length) {
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(alphabet.charAt(RANDOM.nextInt(alphabet.length())));
        }
        return sb.toString();
    }

    private SecretGenerator() {}
}
