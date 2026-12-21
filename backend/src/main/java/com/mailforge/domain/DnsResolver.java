package com.mailforge.domain;

import java.util.List;

public interface DnsResolver {

    List<String> txt(String name);

    /** MX targets without the trailing dot, lowercased. */
    List<String> mx(String name);
}
