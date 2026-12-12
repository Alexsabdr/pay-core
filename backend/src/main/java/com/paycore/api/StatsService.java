package com.paycore.api;

import com.paycore.transfer.Transfer;
import com.paycore.transfer.TransferKind;
import com.paycore.transfer.TransferRepository;
import com.paycore.transfer.TransferStatus;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StatsService {

    private static final ZoneId BANK_ZONE = ZoneId.of("Europe/Moscow");

    public record Day(LocalDate date, long count, long volumeMinor, long reviewed, long declined) {}

    public record Stats(List<Day> days, Map<TransferStatus, Long> byStatus) {}

    private final TransferRepository transfers;
    private final Clock clock;

    public StatsService(TransferRepository transfers, Clock clock) {
        this.transfers = transfers;
        this.clock = clock;
    }

    /** Customer transfers per day for the dashboard; deposits are internal and left out. */
    @Transactional(readOnly = true)
    public Stats lastDays(int days) {
        LocalDate today = LocalDate.now(clock.withZone(BANK_ZONE));
        LocalDate first = today.minusDays(days - 1L);
        long[][] cells = new long[days][4];
        Map<TransferStatus, Long> byStatus = new EnumMap<>(TransferStatus.class);
        for (TransferStatus s : TransferStatus.values()) byStatus.put(s, 0L);

        for (Transfer t : transfers.findCreatedSince(first.atStartOfDay(BANK_ZONE).toInstant())) {
            if (t.getKind() != TransferKind.P2P) continue;
            int day = (int) (t.getCreatedAt().atZone(BANK_ZONE).toLocalDate().toEpochDay() - first.toEpochDay());
            if (day < 0 || day >= days) continue;
            cells[day][0]++;
            if (t.getStatus() == TransferStatus.COMPLETED) cells[day][1] += t.getAmount();
            if (t.getReviewedBy() != null || t.getStatus() == TransferStatus.PENDING_REVIEW) cells[day][2]++;
            if (t.getStatus() == TransferStatus.DECLINED) cells[day][3]++;
            byStatus.merge(t.getStatus(), 1L, Long::sum);
        }
        List<Day> result = new ArrayList<>();
        for (int i = 0; i < days; i++) {
            result.add(new Day(first.plusDays(i), cells[i][0], cells[i][1], cells[i][2], cells[i][3]));
        }
        return new Stats(result, byStatus);
    }
}
