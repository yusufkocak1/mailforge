package com.mailforge.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.mailforge.config.MailForgeProperties;
import com.mailforge.credential.CredentialServiceAccess;
import com.mailforge.delivery.DeliveryControllerAccess;
import com.mailforge.delivery.WebhookSigner;
import com.mailforge.domain.DomainService;
import com.mailforge.domain.JndiDnsResolverAccess;
import com.mailforge.mailbox.MailboxServiceAccess;
import java.util.List;
import org.junit.jupiter.api.Test;

class HelpersTest {

    @Test
    void cryptoRoundTripsAndUsesFreshIv() {
        var props = new MailForgeProperties("smtp", "h", "u", "x".repeat(32), 60, "key", null, null, null, false);
        CryptoService crypto = new CryptoService(props);
        String a = crypto.encrypt("secret value");
        assertThat(a).isNotEqualTo(crypto.encrypt("secret value"));
        assertThat(crypto.decrypt(a)).isEqualTo("secret value");
    }

    @Test
    void normalizesDomains() {
        assertThat(DomainService.normalize(" Example.COM. ")).isEqualTo("example.com");
        assertThat(DomainService.normalize("şirket.com.tr")).isEqualTo("xn--irket-idb.com.tr");
        assertThatThrownBy(() -> DomainService.normalize("localhost")).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> DomainService.normalize("a..b.com")).isInstanceOf(ApiException.class);
    }

    @Test
    void validatesAliasDestinations() {
        assertThat(MailboxServiceAccess.join(List.of(" A@x.test", "a@x.test", "b@y.test"), "s@x.test"))
                .isEqualTo("a@x.test,b@y.test");
        assertThatThrownBy(() -> MailboxServiceAccess.join(List.of("s@x.test"), "s@x.test")).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> MailboxServiceAccess.join(List.of("not-an-email"), "s@x.test")).isInstanceOf(ApiException.class);
    }

    @Test
    void validatesIpRules() {
        assertThat(CredentialServiceAccess.normalizeIps(" 10.0.0.0/8,  2001:db8::/32 1.2.3.4 ")).isEqualTo("10.0.0.0/8,2001:db8::/32,1.2.3.4");
        assertThat(CredentialServiceAccess.normalizeIps("  ")).isNull();
        assertThatThrownBy(() -> CredentialServiceAccess.normalizeIps("example.com")).isInstanceOf(ApiException.class);
    }

    @Test
    void csvEscapesQuotesAndFormulas() {
        assertThat(DeliveryControllerAccess.csv("a\"b")).isEqualTo("\"a\"\"b\"");
        assertThat(DeliveryControllerAccess.csv("=HYPERLINK(1)")).isEqualTo("\"'=HYPERLINK(1)\"");
        assertThat(DeliveryControllerAccess.csv(null)).isEmpty();
    }

    @Test
    void joinsTxtChunks() {
        assertThat(JndiDnsResolverAccess.join("\"v=DKIM1; k=rsa; \" \"p=ABC\"")).isEqualTo("v=DKIM1; k=rsa; p=ABC");
        assertThat(JndiDnsResolverAccess.join("v=spf1 -all")).isEqualTo("v=spf1 -all");
        // JNDI quotes only chunks with spaces; a long DKIM key's later chunks come unquoted.
        assertThat(JndiDnsResolverAccess.join("\"v=DKIM1; k=rsa; p=AB\" CD EF")).isEqualTo("v=DKIM1; k=rsa; p=ABCDEF");
        assertThat(JndiDnsResolverAccess.join("AB \"C D\"")).isEqualTo("ABC D");
    }

    @Test
    void signsWebhooksLikeStripeStyleHmac() {
        assertThat(WebhookSigner.sign("whsec_test", 1700000000L, "{}"))
                .isEqualTo("sha256=" + hmac("whsec_test", "1700000000.{}"));
    }

    private static String hmac(String key, String data) {
        try {
            var mac = javax.crypto.Mac.getInstance("HmacSHA256");
            mac.init(new javax.crypto.spec.SecretKeySpec(key.getBytes(), "HmacSHA256"));
            return java.util.HexFormat.of().formatHex(mac.doFinal(data.getBytes()));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
