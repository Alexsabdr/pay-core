package com.paycore.api;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record StatementView(List<Line> items, Long nextCursor) {

    public record Line(
            long entryId,
            UUID transferId,
            long amountMinor,
            long balanceAfterMinor,
            Instant postedAt,
            String counterparty,
            String description) {}
}
