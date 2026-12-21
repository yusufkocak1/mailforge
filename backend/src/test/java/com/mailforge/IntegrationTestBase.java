package com.mailforge;

import com.mailforge.domain.DnsResolver;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doAnswer;

@SpringBootTest(classes = {MailForgeApplication.class, IntegrationTestBase.TestBeans.class})
public abstract class IntegrationTestBase {

    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    static {
        POSTGRES.start();
    }

    public static final Map<String, List<String>> TXT_RECORDS = new ConcurrentHashMap<>();
    public static final Map<String, List<String>> MX_RECORDS = new ConcurrentHashMap<>();
    public static final Map<String, String> REDIS_HASH = new ConcurrentHashMap<>();

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("mailforge.modules", () -> "smtp,inbox");
        registry.add("mailforge.mail-hostname", () -> "mail.mailforge.test");
        registry.add("mailforge.service-token", () -> "test-service-token");
        registry.add("mailforge.superadmin-email", () -> "root@mailforge.test");
        registry.add("mailforge.superadmin-password", () -> "RootPassword1!");
        registry.add("mailforge.webhook-interval-ms", () -> "3600000");
    }

    @TestConfiguration
    static class TestBeans {

        @Bean
        @Primary
        DnsResolver fakeDns() {
            return new DnsResolver() {
                @Override
                public List<String> txt(String name) {
                    return TXT_RECORDS.getOrDefault(name, List.of());
                }

                @Override
                public List<String> mx(String name) {
                    return MX_RECORDS.getOrDefault(name, List.of());
                }
            };
        }

        @Bean
        @Primary
        @SuppressWarnings("unchecked")
        StringRedisTemplate fakeRedis() {
            StringRedisTemplate template = mock(StringRedisTemplate.class);
            HashOperations<String, Object, Object> hash = mock(HashOperations.class);
            when(template.opsForHash()).thenReturn(hash);
            doAnswer(inv -> {
                REDIS_HASH.put(inv.getArgument(0) + "|" + inv.getArgument(1), inv.getArgument(2));
                return null;
            }).when(hash).put(anyString(), any(), any());
            when(hash.get(anyString(), any())).thenAnswer(inv -> REDIS_HASH.get(inv.getArgument(0) + "|" + inv.getArgument(1)));
            return template;
        }
    }
}
