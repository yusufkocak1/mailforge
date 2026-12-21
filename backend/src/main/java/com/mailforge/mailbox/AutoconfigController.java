package com.mailforge.mailbox;

import com.mailforge.config.MailForgeProperties;
import com.mailforge.domain.Domain;
import com.mailforge.domain.DomainRepository;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Mail client auto-configuration: the user types address and password, the client
 * fetches server, ports and security from here.
 *
 * <ul>
 *   <li>Thunderbird (and K-9/Thunderbird for Android): {@code autoconfig.<domain>/mail/config-v1.1.xml}
 *       or {@code <domain>/.well-known/autoconfig/mail/config-v1.1.xml}</li>
 *   <li>Outlook: {@code autodiscover.<domain>/autodiscover/autodiscover.xml} (POX)</li>
 *   <li>iPhone/iPad/macOS Mail: a configuration profile downloaded from the panel</li>
 * </ul>
 *
 * The frontend nginx maps those well-known paths to {@code /api/public/autoconfig/*}.
 * Only the server settings are returned, never credentials; an address whose domain
 * is not a verified, active MailForge domain gets 404.
 */
@RestController
@RequestMapping("/api/public/autoconfig")
public class AutoconfigController {

    static final int IMAPS_PORT = 993;
    static final int SUBMISSIONS_PORT = 465;
    static final int SUBMISSION_PORT = 587;

    private static final Pattern ADDRESS = Pattern.compile("^[^@\\s<>\"']+@([A-Za-z0-9.-]+\\.[A-Za-z]{2,})$");
    private static final Pattern OUTLOOK_ADDRESS = Pattern.compile("<EMailAddress>\\s*([^<\\s]+)\\s*</EMailAddress>",
            Pattern.CASE_INSENSITIVE);

    private final DomainRepository domains;
    private final MailForgeProperties properties;

    public AutoconfigController(DomainRepository domains, MailForgeProperties properties) {
        this.domains = domains;
        this.properties = properties;
    }

    @GetMapping("/thunderbird")
    public ResponseEntity<String> thunderbird(@RequestParam(name = "emailaddress", required = false) String address,
                                              @RequestParam(name = "domain", required = false) String domainParam) {
        String domainName = address != null ? domainOf(address).orElse(null) : normalize(domainParam);
        if (domainName == null || findDomain(domainName).isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        String host = escape(properties.mailHostname());
        String d = escape(domainName);
        String xml = """
                <?xml version="1.0" encoding="UTF-8"?>
                <clientConfig version="1.1">
                  <emailProvider id="%1$s">
                    <domain>%1$s</domain>
                    <displayName>%1$s</displayName>
                    <displayShortName>%1$s</displayShortName>
                    <incomingServer type="imap">
                      <hostname>%2$s</hostname>
                      <port>%3$d</port>
                      <socketType>SSL</socketType>
                      <authentication>password-cleartext</authentication>
                      <username>%%EMAILADDRESS%%</username>
                    </incomingServer>
                    <outgoingServer type="smtp">
                      <hostname>%2$s</hostname>
                      <port>%4$d</port>
                      <socketType>SSL</socketType>
                      <authentication>password-cleartext</authentication>
                      <username>%%EMAILADDRESS%%</username>
                    </outgoingServer>
                    <outgoingServer type="smtp">
                      <hostname>%2$s</hostname>
                      <port>%5$d</port>
                      <socketType>STARTTLS</socketType>
                      <authentication>password-cleartext</authentication>
                      <username>%%EMAILADDRESS%%</username>
                    </outgoingServer>
                  </emailProvider>
                </clientConfig>
                """.formatted(d, host, IMAPS_PORT, SUBMISSIONS_PORT, SUBMISSION_PORT);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_XML).body(xml);
    }

    /** Outlook sends a POX request naming the address; GET is accepted too for manual testing. */
    @RequestMapping(value = "/outlook", method = {RequestMethod.POST, RequestMethod.GET})
    public ResponseEntity<String> outlook(@RequestBody(required = false) String request,
                                          @RequestParam(name = "email", required = false) String emailParam) {
        String address = emailParam;
        if (address == null && request != null) {
            Matcher m = OUTLOOK_ADDRESS.matcher(request);
            address = m.find() ? m.group(1) : null;
        }
        Optional<String> domainName = address == null ? Optional.empty() : domainOf(address);
        if (domainName.isEmpty() || findDomain(domainName.get()).isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        String host = escape(properties.mailHostname());
        String user = escape(address.trim().toLowerCase(Locale.ROOT));
        String xml = """
                <?xml version="1.0" encoding="utf-8"?>
                <Autodiscover xmlns="http://schemas.microsoft.com/exchange/autodiscover/responseschema/2006">
                  <Response xmlns="http://schemas.microsoft.com/exchange/autodiscover/outlook/responseschema/2006a">
                    <Account>
                      <AccountType>email</AccountType>
                      <Action>settings</Action>
                      <Protocol>
                        <Type>IMAP</Type>
                        <Server>%1$s</Server>
                        <Port>%2$d</Port>
                        <LoginName>%3$s</LoginName>
                        <DomainRequired>off</DomainRequired>
                        <SPA>off</SPA>
                        <SSL>on</SSL>
                        <AuthRequired>on</AuthRequired>
                      </Protocol>
                      <Protocol>
                        <Type>SMTP</Type>
                        <Server>%1$s</Server>
                        <Port>%4$d</Port>
                        <LoginName>%3$s</LoginName>
                        <DomainRequired>off</DomainRequired>
                        <SPA>off</SPA>
                        <Encryption>SSL</Encryption>
                        <AuthRequired>on</AuthRequired>
                        <UsePOPAuth>off</UsePOPAuth>
                        <SMTPLast>off</SMTPLast>
                      </Protocol>
                    </Account>
                  </Response>
                </Autodiscover>
                """.formatted(host, IMAPS_PORT, user, SUBMISSIONS_PORT);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_XML).body(xml);
    }

    /** Apple configuration profile for one address; the password is asked on the device. */
    @GetMapping("/apple")
    public ResponseEntity<byte[]> apple(@RequestParam("email") String address) {
        Optional<String> domainName = domainOf(address);
        if (domainName.isEmpty() || findDomain(domainName.get()).isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        String email = address.trim().toLowerCase(Locale.ROOT);
        String host = escape(properties.mailHostname());
        String e = escape(email);
        // Stable per address, so installing the profile again replaces the old one.
        String uuid = UUID.nameUUIDFromBytes(("mailforge:" + email).getBytes(StandardCharsets.UTF_8)).toString();
        String accountUuid = UUID.nameUUIDFromBytes(("mailforge-account:" + email).getBytes(StandardCharsets.UTF_8)).toString();
        String plist = """
                <?xml version="1.0" encoding="UTF-8"?>
                <!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
                <plist version="1.0">
                <dict>
                  <key>PayloadContent</key>
                  <array>
                    <dict>
                      <key>EmailAccountDescription</key><string>%1$s</string>
                      <key>EmailAccountType</key><string>EmailTypeIMAP</string>
                      <key>EmailAddress</key><string>%1$s</string>
                      <key>IncomingMailServerAuthentication</key><string>EmailAuthPassword</string>
                      <key>IncomingMailServerHostName</key><string>%2$s</string>
                      <key>IncomingMailServerPortNumber</key><integer>%3$d</integer>
                      <key>IncomingMailServerUseSSL</key><true/>
                      <key>IncomingMailServerUsername</key><string>%1$s</string>
                      <key>OutgoingMailServerAuthentication</key><string>EmailAuthPassword</string>
                      <key>OutgoingMailServerHostName</key><string>%2$s</string>
                      <key>OutgoingMailServerPortNumber</key><integer>%4$d</integer>
                      <key>OutgoingMailServerUseSSL</key><true/>
                      <key>OutgoingMailServerUsername</key><string>%1$s</string>
                      <key>OutgoingPasswordSameAsIncomingPassword</key><true/>
                      <key>PayloadDescription</key><string>%1$s e-posta hesabı</string>
                      <key>PayloadDisplayName</key><string>%1$s</string>
                      <key>PayloadIdentifier</key><string>mailforge.account.%5$s</string>
                      <key>PayloadType</key><string>com.apple.mail.managed</string>
                      <key>PayloadUUID</key><string>%5$s</string>
                      <key>PayloadVersion</key><integer>1</integer>
                    </dict>
                  </array>
                  <key>PayloadDescription</key><string>%1$s adresini Mail uygulamasına ekler. Şifre kurulumda sorulur.</string>
                  <key>PayloadDisplayName</key><string>%1$s</string>
                  <key>PayloadIdentifier</key><string>mailforge.profile.%6$s</string>
                  <key>PayloadRemovalDisallowed</key><false/>
                  <key>PayloadType</key><string>Configuration</string>
                  <key>PayloadUUID</key><string>%6$s</string>
                  <key>PayloadVersion</key><integer>1</integer>
                </dict>
                </plist>
                """.formatted(e, host, IMAPS_PORT, SUBMISSIONS_PORT, accountUuid, uuid);
        String filename = email.replaceAll("[^A-Za-z0-9._-]", "_") + ".mobileconfig";
        return ResponseEntity.status(HttpStatus.OK)
                .header(HttpHeaders.CONTENT_TYPE, "application/x-apple-aspen-config")
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .body(plist.getBytes(StandardCharsets.UTF_8));
    }

    private Optional<Domain> findDomain(String name) {
        return domains.findByName(name).filter(d -> d.isActive() && d.isVerified());
    }

    static Optional<String> domainOf(String address) {
        if (address == null) {
            return Optional.empty();
        }
        Matcher m = ADDRESS.matcher(address.trim());
        return m.matches() ? Optional.of(m.group(1).toLowerCase(Locale.ROOT)) : Optional.empty();
    }

    private static String normalize(String domain) {
        if (domain == null || domain.isBlank()) {
            return null;
        }
        return domain.trim().toLowerCase(Locale.ROOT);
    }

    static String escape(String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
                .replace("'", "&apos;");
    }
}
