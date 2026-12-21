package com.mailforge.tenant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "tenant")
public class Tenant {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;
    private String slug;

    @Enumerated(EnumType.STRING)
    private TenantStatus status = TenantStatus.ACTIVE;

    private String planCode = "STANDARD";
    private boolean smtpEnabled;
    private boolean inboxEnabled;
    private int dailySendLimit;
    private int storageQuotaMb;
    private int maxDomains;
    private int maxMailboxes;
    private String ownerEmail;
    private String externalSource;
    private String externalOrgId;
    private String webhookUrl;
    private String webhookSecretEnc;
    private String suspendedReason;

    @Column(updatable = false, insertable = false)
    private Instant createdAt;

    private Instant updatedAt = Instant.now();

    @PreUpdate
    void touch() {
        updatedAt = Instant.now();
    }

    public boolean isActive() {
        return status == TenantStatus.ACTIVE;
    }
}
