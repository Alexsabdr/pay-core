package com.paycore.api;

import com.paycore.account.AccountService;
import com.paycore.ledger.ReconciliationService;
import com.paycore.outbox.OutboxProperties;
import com.paycore.outbox.OutboxRepository;
import com.paycore.security.CurrentUser;
import com.paycore.transfer.DepositService;
import com.paycore.transfer.TransferRepository;
import com.paycore.transfer.TransferService;
import com.paycore.transfer.TransferStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    public record ApproveRequest(@Size(max = 280) String note) {}

    public record DeclineRequest(@NotBlank @Size(max = 280) String note) {}

    public record DepositRequest(@Positive long amountMinor, @Size(max = 140) String description) {}

    public record BlockRequest(@NotNull Boolean blocked) {}

    public record OutboxStatus(long pending, long dead) {}

    private final TransferService transfers;
    private final TransferRepository transferRepository;
    private final DepositService deposits;
    private final AccountService accounts;
    private final ReconciliationService reconciliation;
    private final OutboxRepository outbox;
    private final OutboxProperties outboxProperties;
    private final TransferViews views;
    private final StatsService stats;

    public AdminController(
            TransferService transfers,
            TransferRepository transferRepository,
            DepositService deposits,
            AccountService accounts,
            ReconciliationService reconciliation,
            OutboxRepository outbox,
            OutboxProperties outboxProperties,
            TransferViews views,
            StatsService stats) {
        this.transfers = transfers;
        this.transferRepository = transferRepository;
        this.deposits = deposits;
        this.accounts = accounts;
        this.reconciliation = reconciliation;
        this.outbox = outbox;
        this.outboxProperties = outboxProperties;
        this.views = views;
        this.stats = stats;
    }

    @GetMapping("/reviews")
    public List<TransferView> reviews() {
        return views.forAnalyst(transferRepository.findByStatusOrderByCreatedAt(TransferStatus.PENDING_REVIEW));
    }

    @PostMapping("/transfers/{id}/approve")
    public TransferView approve(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID id, @Valid @RequestBody ApproveRequest request) {
        return views.forAnalyst(transfers.approve(id, CurrentUser.id(jwt), request.note()));
    }

    @PostMapping("/transfers/{id}/decline")
    public TransferView decline(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID id, @Valid @RequestBody DeclineRequest request) {
        return views.forAnalyst(transfers.reject(id, CurrentUser.id(jwt), request.note().trim()));
    }

    @PostMapping("/accounts/{id}/deposit")
    public TransferView deposit(
            @AuthenticationPrincipal Jwt jwt, @PathVariable long id, @Valid @RequestBody DepositRequest request) {
        String description = request.description() == null ? "Пополнение" : request.description();
        return views.forAnalyst(deposits.deposit(id, request.amountMinor(), CurrentUser.id(jwt), description));
    }

    @PatchMapping("/accounts/{id}")
    public AccountView block(@PathVariable long id, @Valid @RequestBody BlockRequest request) {
        return AccountView.of(accounts.setBlocked(id, request.blocked()));
    }

    @GetMapping("/reconciliation")
    public ReconciliationService.Report reconciliation() {
        return reconciliation.run();
    }

    @GetMapping("/outbox")
    public OutboxStatus outbox() {
        return new OutboxStatus(outbox.countByPublishedAtIsNull(), outbox.countDead(outboxProperties.maxAttempts()));
    }

    @GetMapping("/stats")
    public StatsService.Stats stats() {
        return stats.lastDays(14);
    }
}
