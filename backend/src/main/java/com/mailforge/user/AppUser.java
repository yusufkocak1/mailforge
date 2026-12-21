package com.mailforge.user;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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
@Table(name = "app_user")
public class AppUser {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long tenantId;
    private String email;
    private String passwordHash;
    private String fullName;

    @Enumerated(EnumType.STRING)
    private UserRole role;

    private boolean active = true;
    private String totpSecretEnc;
    private boolean totpEnabled;
    private Instant lastLoginAt;

    @Column(updatable = false, insertable = false)
    private Instant createdAt;
}
