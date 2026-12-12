package com.paycore.risk;

import com.paycore.account.Account;
import com.paycore.transfer.TransferRepository;
import com.paycore.transfer.TransferStatus;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class RiskFeatureCollector {

    private static final ZoneId BANK_ZONE = ZoneId.of("Europe/Moscow");

    private final TransferRepository transfers;
    private final Clock clock;

    public RiskFeatureCollector(TransferRepository transfers, Clock clock) {
        this.transfers = transfers;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public RiskFeatures collect(Account from, Account to, long amount) {
        Instant now = clock.instant();
        return new RiskFeatures(
                amount,
                from.available(),
                (int) Duration.between(from.getOpenedAt(), now).toDays(),
                transfers.countOutgoingSince(from.getId(), now.minus(Duration.ofHours(1))),
                transfers.sumOutgoingSince(from.getId(), now.minus(Duration.ofDays(1))),
                transfers.averageCompletedSince(from.getId(), now.minus(Duration.ofDays(30))),
                !transfers.existsByFromAccountIdAndToAccountIdAndStatus(from.getId(), to.getId(), TransferStatus.COMPLETED),
                now.atZone(BANK_ZONE).getHour());
    }
}
