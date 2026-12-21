package com.mailforge.domain;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

public final class DomainDtos {

    public record DomainRequest(@NotBlank @Size(max = 253) String name) {}

    public record DnsRecord(String purpose, String type, String host, String fqdn, String value, Integer priority,
                            boolean required, boolean ok) {}

    public record DomainResponse(Long id, String name, boolean verified, boolean active, boolean mxOk, boolean spfOk,
                                 boolean dkimOk, boolean dmarcOk, Instant lastCheckedAt, Instant createdAt,
                                 String dkimSelector, long mailboxCount) {}

    public record DomainDetail(DomainResponse domain, List<DnsRecord> records) {}

    private DomainDtos() {}
}
