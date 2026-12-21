package com.mailforge.credential;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "smtp_credential")
public class SmtpCredential {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long tenantId;
    private String name;
    private String username;
    private String passwordHash;
    private int perMinuteLimit;
    private int perHourLimit;
    private int perDayLimit;
    private String allowedIps;

    @Enumerated(EnumType.STRING)
    private CredentialStatus status = CredentialStatus.ACTIVE;

    private String suspendedReason;
    private Instant lastUsedAt;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "smtp_credential_domain", joinColumns = @JoinColumn(name = "credential_id"))
    @Column(name = "domain_id")
    private Set<Long> domainIds = new HashSet<>();

    @Column(updatable = false, insertable = false)
    private Instant createdAt;
}
