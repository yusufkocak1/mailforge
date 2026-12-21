package com.mailforge.domain;

import com.mailforge.common.CryptoService;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * DKIM keys live in Postgres (private key encrypted) and are published to the
 * Redis hashes Rspamd signs from: DKIM_SELECTORS[domain] = selector and
 * DKIM_KEYS[selector.domain] = PEM private key.
 */
@Slf4j
@Service
public class DkimService {

    static final String SELECTORS_HASH = "DKIM_SELECTORS";
    static final String KEYS_HASH = "DKIM_KEYS";
    private static final DateTimeFormatter SELECTOR_DATE = DateTimeFormatter.ofPattern("yyyyMM").withZone(ZoneOffset.UTC);

    private final DkimKeyRepository keys;
    private final DomainRepository domains;
    private final CryptoService crypto;
    private final StringRedisTemplate redis;

    public DkimService(DkimKeyRepository keys, DomainRepository domains, CryptoService crypto, StringRedisTemplate redis) {
        this.keys = keys;
        this.domains = domains;
        this.crypto = crypto;
        this.redis = redis;
    }

    @Transactional
    public DkimKey createKey(Domain domain) {
        keys.findByDomainIdAndActiveTrue(domain.getId()).ifPresent(old -> {
            old.setActive(false);
            old.setRetiredAt(Instant.now());
            keys.saveAndFlush(old);
        });
        KeyPair pair = generate();
        DkimKey key = new DkimKey();
        key.setDomainId(domain.getId());
        key.setSelector(nextSelector(domain.getId()));
        key.setPublicKey(Base64.getEncoder().encodeToString(pair.getPublic().getEncoded()));
        key.setPrivateKeyEnc(crypto.encrypt(toPem(pair)));
        keys.save(key);
        publish(domain.getName(), key);
        return key;
    }

    public void unpublish(String domainName) {
        try {
            Object selector = redis.opsForHash().get(SELECTORS_HASH, domainName);
            redis.opsForHash().delete(SELECTORS_HASH, domainName);
            if (selector != null) {
                redis.opsForHash().delete(KEYS_HASH, selector + "." + domainName);
            }
        } catch (RuntimeException e) {
            log.warn("could not remove DKIM key of {} from Redis: {}", domainName, e.getMessage());
        }
    }

    @EventListener(ApplicationReadyEvent.class)
    public void publishAll() {
        try {
            int count = 0;
            for (DkimKey key : keys.findByActiveTrue()) {
                var domain = domains.findById(key.getDomainId());
                if (domain.isPresent()) {
                    publish(domain.get().getName(), key);
                    count++;
                }
            }
            log.info("published {} DKIM keys to Redis", count);
        } catch (RuntimeException e) {
            log.warn("DKIM keys could not be published to Redis: {}", e.getMessage());
        }
    }

    public static String dnsValue(DkimKey key) {
        return "v=DKIM1; k=rsa; p=" + key.getPublicKey();
    }

    private void publish(String domainName, DkimKey key) {
        redis.opsForHash().put(KEYS_HASH, key.getSelector() + "." + domainName, crypto.decrypt(key.getPrivateKeyEnc()));
        redis.opsForHash().put(SELECTORS_HASH, domainName, key.getSelector());
    }

    private String nextSelector(Long domainId) {
        String base = "mf" + SELECTOR_DATE.format(Instant.now());
        String selector = base;
        int suffix = 1;
        while (keys.existsByDomainIdAndSelector(domainId, selector)) {
            selector = base + "s" + (++suffix);
        }
        return selector;
    }

    private static KeyPair generate() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String toPem(KeyPair pair) {
        String body = Base64.getMimeEncoder(64, "\n".getBytes()).encodeToString(pair.getPrivate().getEncoded());
        return "-----BEGIN PRIVATE KEY-----\n" + body + "\n-----END PRIVATE KEY-----\n";
    }
}
