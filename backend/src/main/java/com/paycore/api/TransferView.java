package com.paycore.api;

import com.paycore.transfer.TransferKind;
import com.paycore.transfer.TransferStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * A transfer as a person sees it. Risk details are filled only for analysts; a customer sees the status
 * and the decision note but never the score or the rules that fired.
 */
public record TransferView(
        UUID id,
        TransferKind kind,
        TransferStatus status,
        Direction direction,
        long amountMinor,
        String currency,
        String description,
        Party from,
        Party to,
        Double riskScore,
        List<String> riskReasons,
        String decisionNote,
        Instant createdAt,
        Instant completedAt) {

    public enum Direction {
        IN,
        OUT,
        /** Between two accounts of the same person, or seen by an analyst. */
        NONE
    }

    public record Party(long accountId, String accountNumber, String name) {}
}
