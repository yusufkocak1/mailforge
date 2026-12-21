package com.mailforge.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "domain")
public class Domain {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long tenantId;
    private String name;
    private String verificationToken;
    private boolean verified;
    private Instant verifiedAt;
    private boolean active = true;
    private boolean mxOk;
    private boolean spfOk;
    private boolean dkimOk;
    private boolean dmarcOk;
    private Instant lastCheckedAt;

    @Column(updatable = false, insertable = false)
    private Instant createdAt;
}
