package com.paycore.risk;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

/** What the scoring service sees about a transfer. Sent as snake_case JSON to the Python service. */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record RiskFeatures(
        long amountMinor,
        long availableMinor,
        int accountAgeDays,
        long transfersLastHour,
        long amountDayMinor,
        double averageAmountMinor,
        boolean newRecipient,
        int hourOfDay) {}
