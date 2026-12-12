package com.paycore.risk;

/** What the scoring service sees about a transfer. Field names match the Python service's JSON (snake_case). */
public record RiskFeatures(
        long amountMinor,
        long availableMinor,
        int accountAgeDays,
        long transfersLastHour,
        long amountLast24hMinor,
        double averageAmount30dMinor,
        boolean newRecipient,
        int hourOfDay) {}
