package com.mailforge.mailbox;

import java.util.List;

public final class MailboxServiceAccess {

    public static String join(List<String> destinations, String source) {
        return MailboxService.joinDestinations(destinations, source);
    }

    private MailboxServiceAccess() {}
}
