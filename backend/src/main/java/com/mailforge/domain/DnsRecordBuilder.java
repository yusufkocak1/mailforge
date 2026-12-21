package com.mailforge.domain;

import com.mailforge.domain.DomainDtos.DnsRecord;
import java.util.ArrayList;
import java.util.List;

/** The DNS records a customer has to publish for a domain, and their current check state. */
public final class DnsRecordBuilder {

    public static final String VERIFY_HOST = "_mailforge";

    public static List<DnsRecord> build(Domain domain, DkimKey key, String mailHostname, boolean inbox) {
        String name = domain.getName();
        List<DnsRecord> records = new ArrayList<>();
        records.add(new DnsRecord("verification", "TXT", VERIFY_HOST, VERIFY_HOST + "." + name,
                verificationValue(domain), null, true, domain.isVerified()));
        if (inbox) {
            records.add(new DnsRecord("mx", "MX", "@", name, mailHostname, 10, true, domain.isMxOk()));
        }
        records.add(new DnsRecord("spf", "TXT", "@", name, spfValue(mailHostname), null, true, domain.isSpfOk()));
        if (key != null) {
            String host = key.getSelector() + "._domainkey";
            records.add(new DnsRecord("dkim", "TXT", host, host + "." + name, DkimService.dnsValue(key), null, true,
                    domain.isDkimOk()));
        }
        records.add(new DnsRecord("dmarc", "TXT", "_dmarc", "_dmarc." + name,
                "v=DMARC1; p=quarantine; adkim=s; aspf=r; rua=mailto:postmaster@" + name, null, false,
                domain.isDmarcOk()));
        if (inbox) {
            // Optional: lets Thunderbird and Outlook configure themselves from address + password.
            records.add(new DnsRecord("autoconfig", "CNAME", "autoconfig", "autoconfig." + name, mailHostname, null,
                    false, false));
            records.add(new DnsRecord("autodiscover", "CNAME", "autodiscover", "autodiscover." + name, mailHostname,
                    null, false, false));
        }
        return records;
    }

    public static String verificationValue(Domain domain) {
        return "mailforge-verify=" + domain.getVerificationToken();
    }

    public static String spfValue(String mailHostname) {
        return "v=spf1 a:" + mailHostname + " ~all";
    }

    private DnsRecordBuilder() {}
}
