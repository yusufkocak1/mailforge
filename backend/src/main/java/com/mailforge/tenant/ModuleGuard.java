package com.mailforge.tenant;

import com.mailforge.common.ApiException;
import com.mailforge.common.ErrorCode;
import com.mailforge.config.MailForgeProperties;
import org.springframework.stereotype.Component;

@Component
public class ModuleGuard {

    private final MailForgeProperties properties;

    public ModuleGuard(MailForgeProperties properties) {
        this.properties = properties;
    }

    public void requireSmtp(Tenant tenant) {
        if (!properties.smtpInstalled()) {
            throw new ApiException(ErrorCode.MODULE_NOT_INSTALLED, "The SMTP module is not installed on this server");
        }
        if (!tenant.isSmtpEnabled()) {
            throw new ApiException(ErrorCode.MODULE_NOT_ENABLED, "SMTP sending is not enabled for this organization");
        }
    }

    public void requireInbox(Tenant tenant) {
        if (!properties.inboxInstalled()) {
            throw new ApiException(ErrorCode.MODULE_NOT_INSTALLED, "The inbox module is not installed on this server");
        }
        if (!tenant.isInboxEnabled()) {
            throw new ApiException(ErrorCode.MODULE_NOT_ENABLED, "Mailboxes are not enabled for this organization");
        }
    }

    public void validateRequested(boolean smtpEnabled, boolean inboxEnabled) {
        if (smtpEnabled && !properties.smtpInstalled()) {
            throw new ApiException(ErrorCode.MODULE_NOT_INSTALLED, "The SMTP module is not installed on this server");
        }
        if (inboxEnabled && !properties.inboxInstalled()) {
            throw new ApiException(ErrorCode.MODULE_NOT_INSTALLED, "The inbox module is not installed on this server");
        }
        if (!smtpEnabled && !inboxEnabled) {
            throw ApiException.badRequest("Enable at least one module (SMTP or inbox)");
        }
    }
}
