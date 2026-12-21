package com.mailforge;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@AutoConfigureMockMvc
class ApiFlowIntegrationTest extends IntegrationTestBase {

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper mapper;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void tenantLifecycleFromSuperAdminToMailEngineViews() throws Exception {
        String root = login("root@mailforge.test", "RootPassword1!");

        JsonNode tenant = json(mvc.perform(auth(post("/api/admin/tenants"), root).content("""
                {"tenant":{"name":"Örnek Şirket","smtpEnabled":true,"inboxEnabled":true,"dailySendLimit":1000,
                 "storageQuotaMb":0,"maxDomains":0,"maxMailboxes":0},
                 "adminEmail":"owner@ornek.test","adminName":"Owner","adminPassword":"OwnerPassword1"}
                """)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(tenant.get("slug").asText()).isEqualTo("ornek-sirket");

        String owner = login("owner@ornek.test", "OwnerPassword1");

        JsonNode domain = json(mvc.perform(auth(post("/api/domains"), owner).content("{\"name\":\"Ornek.TEST.\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        long domainId = domain.at("/domain/id").asLong();
        assertThat(domain.at("/domain/name").asText()).isEqualTo("ornek.test");
        assertThat(domain.at("/domain/verified").asBoolean()).isFalse();
        List<String> purposes = domain.get("records").findValuesAsText("purpose");
        assertThat(purposes).containsExactly("verification", "mx", "spf", "dkim", "dmarc", "autoconfig", "autodiscover");

        String selector = domain.at("/domain/dkimSelector").asText();
        assertThat(REDIS_HASH).containsKey("DKIM_SELECTORS|ornek.test");
        assertThat(REDIS_HASH.get("DKIM_KEYS|" + selector + ".ornek.test")).startsWith("-----BEGIN PRIVATE KEY-----");

        String verifyValue = domain.get("records").get(0).get("value").asText();
        String dkimValue = domain.get("records").get(3).get("value").asText();
        TXT_RECORDS.put("_mailforge.ornek.test", List.of(verifyValue));
        TXT_RECORDS.put("ornek.test", List.of("v=spf1 a:mail.mailforge.test ~all"));
        TXT_RECORDS.put(selector + "._domainkey.ornek.test", List.of(dkimValue));
        MX_RECORDS.put("ornek.test", List.of("mail.mailforge.test"));

        mvc.perform(auth(post("/api/domains/" + domainId + "/check"), owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.domain.verified").value(true))
                .andExpect(jsonPath("$.domain.mxOk").value(true))
                .andExpect(jsonPath("$.domain.spfOk").value(true))
                .andExpect(jsonPath("$.domain.dkimOk").value(true))
                .andExpect(jsonPath("$.domain.dmarcOk").value(false));

        JsonNode credential = json(mvc.perform(auth(post("/api/smtp-credentials"), owner).content("""
                {"name":"Web app","domainIds":[%d],"perMinuteLimit":60,"perHourLimit":0,"perDayLimit":0,
                 "allowedIps":"10.0.0.0/8 203.0.113.5"}
                """.formatted(domainId))).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        String username = credential.at("/credential/username").asText();
        assertThat(username).startsWith("mf-");
        assertThat(credential.get("password").asText()).hasSize(24);
        assertThat(credential.at("/credential/allowedIps").asText()).isEqualTo("10.0.0.0/8,203.0.113.5");
        assertThat(credential.at("/credential/smtp/host").asText()).isEqualTo("mail.mailforge.test");

        mvc.perform(auth(post("/api/mailboxes"), owner).content("""
                {"localPart":"Info","domainId":%d,"displayName":"Info","password":"MailboxPass1","quotaMb":512}
                """.formatted(domainId))).andExpect(status().isCreated())
                .andExpect(jsonPath("$.address").value("info@ornek.test"));
        mvc.perform(auth(post("/api/aliases"), owner).content("""
                {"localPart":"sales","domainId":%d,"destinations":["info@ornek.test","boss@external.test"],"active":true}
                """.formatted(domainId))).andExpect(status().isCreated());
        mvc.perform(auth(post("/api/mailboxes"), owner).content("""
                {"localPart":"sales","domainId":%d,"password":"MailboxPass1","quotaMb":512}
                """.formatted(domainId))).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ADDRESS_TAKEN"));

        assertThat(jdbc.queryForList("SELECT login FROM mailforge.mail_sender_login WHERE pattern = '@ornek.test'", String.class))
                .containsExactly(username);
        assertThat(jdbc.queryForList("SELECT login FROM mailforge.mail_sender_login WHERE pattern = 'sales@ornek.test'", String.class))
                .containsExactly("info@ornek.test");
        assertThat(jdbc.queryForObject("SELECT quota_bytes FROM mailforge.mail_mailbox WHERE address = 'info@ornek.test'", Long.class))
                .isEqualTo(512L * 1024 * 1024);
        assertThat(jdbc.queryForObject("SELECT destination FROM mailforge.mail_alias_map WHERE source = 'sales@ornek.test'", String.class))
                .isEqualTo("info@ornek.test,boss@external.test");
        String hash = jdbc.queryForObject("SELECT password_hash FROM mailforge.mail_mailbox WHERE address = 'info@ornek.test'", String.class);
        assertThat(hash).startsWith("$2y$");

        // Client auto-configuration: public, only for verified domains, never credentials.
        String thunderbird = mvc.perform(get("/api/public/autoconfig/thunderbird").param("emailaddress", "info@ornek.test"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(thunderbird).contains("<hostname>mail.mailforge.test</hostname>", "<port>993</port>",
                "<username>%EMAILADDRESS%</username>").doesNotContain("MailboxPass1");
        mvc.perform(get("/api/public/autoconfig/thunderbird").param("emailaddress", "x@unknown.test"))
                .andExpect(status().isNotFound());
        String outlook = mvc.perform(post("/api/public/autoconfig/outlook").contentType(MediaType.TEXT_XML).content("""
                <Autodiscover><Request><EMailAddress>Info@ornek.test</EMailAddress></Request></Autodiscover>
                """)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(outlook).contains("<Server>mail.mailforge.test</Server>", "<LoginName>info@ornek.test</LoginName>");
        String apple = mvc.perform(get("/api/public/autoconfig/apple").param("email", "info@ornek.test"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(apple).contains("<string>EmailTypeIMAP</string>", "<string>mail.mailforge.test</string>");

        mvc.perform(auth(get("/api/overview"), owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$.domains").value(1))
                .andExpect(jsonPath("$.mailboxes").value(1))
                .andExpect(jsonPath("$.lastSevenDays.length()").value(7));

        mvc.perform(auth(delete("/api/domains/" + domainId), owner)).andExpect(status().isConflict());
    }

    @Test
    void modulesAndTenantsAreIsolated() throws Exception {
        String root = login("root@mailforge.test", "RootPassword1!");
        mvc.perform(auth(post("/api/admin/tenants"), root).content("""
                {"tenant":{"name":"Only Smtp","smtpEnabled":true,"inboxEnabled":false},
                 "adminEmail":"a@only-smtp.test","adminPassword":"OnlySmtpPass1"}
                """)).andExpect(status().isOk());
        mvc.perform(auth(post("/api/admin/tenants"), root).content("""
                {"tenant":{"name":"Other","smtpEnabled":true,"inboxEnabled":true},
                 "adminEmail":"a@other.test","adminPassword":"OtherPass123"}
                """)).andExpect(status().isOk());
        mvc.perform(auth(post("/api/admin/tenants"), root).content("""
                {"tenant":{"name":"Nothing","smtpEnabled":false,"inboxEnabled":false}}
                """)).andExpect(status().isBadRequest());

        String smtpOnly = login("a@only-smtp.test", "OnlySmtpPass1");
        String other = login("a@other.test", "OtherPass123");

        mvc.perform(auth(get("/api/mailboxes"), smtpOnly)).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("MODULE_NOT_ENABLED"));
        mvc.perform(auth(get("/api/smtp-credentials"), smtpOnly)).andExpect(status().isOk());

        long domainId = json(mvc.perform(auth(post("/api/domains"), smtpOnly).content("{\"name\":\"only-smtp.test\"}"))
                .andReturn().getResponse().getContentAsString()).at("/domain/id").asLong();
        mvc.perform(auth(get("/api/domains/" + domainId), smtpOnly)).andExpect(status().isOk())
                .andExpect(jsonPath("$.records[?(@.purpose == 'mx')]").isEmpty());
        mvc.perform(auth(get("/api/domains/" + domainId), other)).andExpect(status().isNotFound());
        mvc.perform(auth(post("/api/domains"), other).content("{\"name\":\"only-smtp.test\"}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DOMAIN_TAKEN"));

        mvc.perform(auth(get("/api/admin/tenants"), other)).andExpect(status().isForbidden());
        mvc.perform(auth(get("/api/domains"), root)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/domains")).andExpect(status().isUnauthorized());
    }

    @Test
    void postForgeProvisioningReturnsSenderAccount() throws Exception {
        MockHttpServletRequestBuilder request = post("/api/admin/integrations/postforge/provision")
                .header("X-Service-Token", "test-service-token")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"orgId":"42","orgName":"PF Customer","ownerEmail":"pf@customer.test","domain":"customer.test",
                         "fromName":"Customer","perMinuteLimit":30}
                        """);
        JsonNode first = json(mvc.perform(request).andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(first.at("/senderAccount/smtpHost").asText()).isEqualTo("mail.mailforge.test");
        assertThat(first.at("/senderAccount/smtpPort").asInt()).isEqualTo(587);
        assertThat(first.at("/senderAccount/security").asText()).isEqualTo("STARTTLS");
        assertThat(first.at("/senderAccount/fromEmail").asText()).isEqualTo("noreply@customer.test");
        assertThat(first.at("/senderAccount/maxPerMinute").asInt()).isEqualTo(30);
        assertThat(first.at("/senderAccount/password").asText()).hasSize(24);

        JsonNode second = json(mvc.perform(request).andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(second.get("tenantId").asLong()).isEqualTo(first.get("tenantId").asLong());
        assertThat(second.get("credentialId").asLong()).isNotEqualTo(first.get("credentialId").asLong());

        mvc.perform(get("/api/admin/billing/organizations").header("X-Service-Token", "wrong"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/billing/organizations").header("X-Service-Token", "test-service-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.organizationName == 'PF Customer')].subscriptionStatus").value("ACTIVE"));
        mvc.perform(get("/api/domains").header("X-Service-Token", "test-service-token"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void wrongPasswordIsRejected() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"root@mailforge.test\",\"password\":\"nope\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
                .andExpect(jsonPath("$.trackingCode").exists());
    }

    private String login(String email, String password) throws Exception {
        String body = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(java.util.Map.of("email", email, "password", password))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return json(body).get("token").asText();
    }

    private static MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder builder, String token) {
        return builder.header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON);
    }

    private JsonNode json(String body) throws Exception {
        return mapper.readTree(body);
    }

}
