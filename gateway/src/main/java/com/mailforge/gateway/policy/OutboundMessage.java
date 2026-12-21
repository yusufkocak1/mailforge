package com.mailforge.gateway.policy;

public record OutboundMessage(
        String queueId,
        SenderAccount account,
        String sender,
        int recipientCount,
        long sizeBytes,
        String clientAddress) {}
