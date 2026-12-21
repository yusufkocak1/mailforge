package com.mailforge.delivery;

import com.mailforge.common.ApiException;
import com.mailforge.config.MailForgeProperties;
import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import org.springframework.stereotype.Component;

/** Keeps tenant webhooks away from internal services (SSRF). */
@Component
public class WebhookUrlGuard {

    private final MailForgeProperties properties;

    public WebhookUrlGuard(MailForgeProperties properties) {
        this.properties = properties;
    }

    public URI validate(String url) {
        URI uri;
        try {
            uri = URI.create(url.trim());
        } catch (IllegalArgumentException e) {
            throw ApiException.badRequest("Invalid webhook URL");
        }
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase();
        boolean allowPrivate = properties.webhookAllowPrivate();
        if (!scheme.equals("https") && !(allowPrivate && scheme.equals("http"))) {
            throw ApiException.badRequest("Webhook URL must use https");
        }
        if (uri.getHost() == null || uri.getUserInfo() != null) {
            throw ApiException.badRequest("Invalid webhook URL");
        }
        if (!allowPrivate) {
            try {
                for (InetAddress address : InetAddress.getAllByName(uri.getHost())) {
                    if (address.isLoopbackAddress() || address.isSiteLocalAddress() || address.isLinkLocalAddress()
                            || address.isAnyLocalAddress() || address.isMulticastAddress() || isUniqueLocal(address)) {
                        throw ApiException.badRequest("Webhook URL must point to a public address");
                    }
                }
            } catch (UnknownHostException e) {
                throw ApiException.badRequest("Webhook host cannot be resolved");
            }
        }
        return uri;
    }

    private static boolean isUniqueLocal(InetAddress address) {
        byte[] bytes = address.getAddress();
        return bytes.length == 16 && (bytes[0] & 0xFE) == 0xFC;
    }
}
