package com.paycore.transfer;

import java.time.Instant;
import java.util.UUID;

/** Payload of transfer events in the outbox and in webhooks. */
public record TransferEvent(
        UUID transferId,
        TransferStatus status,
        long amountMinor,
        String currency,
        Long fromAccountId,
        Long toAccountId,
        Instant at) {

    static TransferEvent of(Transfer t, Instant at) {
        return new TransferEvent(
                t.getId(), t.getStatus(), t.getAmount(), t.getCurrency(), t.getFromAccountId(), t.getToAccountId(), at);
    }

    static String type(Transfer t) {
        return switch (t.getStatus()) {
            case PENDING_REVIEW -> "transfer.held";
            case COMPLETED -> "transfer.completed";
            case DECLINED -> "transfer.declined";
        };
    }
}
