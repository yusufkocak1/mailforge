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
@Table(name = "dkim_key")
public class DkimKey {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long domainId;
    private String selector;
    private String publicKey;
    private String privateKeyEnc;
    private boolean active = true;
    private Instant retiredAt;

    @Column(updatable = false, insertable = false)
    private Instant createdAt;
}
