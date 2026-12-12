package com.paycore.api;

import com.paycore.account.AccountService;
import com.paycore.idempotency.IdempotencyService;
import com.paycore.security.CurrentUser;
import com.paycore.transfer.TransferCommand;
import com.paycore.transfer.TransferRepository;
import com.paycore.transfer.TransferService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/transfers")
@Validated
public class TransferController {

    private final TransferService service;
    private final TransferRepository transfers;
    private final AccountService accounts;
    private final TransferViews views;
    private final IdempotencyService idempotency;

    public TransferController(
            TransferService service,
            TransferRepository transfers,
            AccountService accounts,
            TransferViews views,
            IdempotencyService idempotency) {
        this.service = service;
        this.transfers = transfers;
        this.accounts = accounts;
        this.views = views;
        this.idempotency = idempotency;
    }

    /**
     * Idempotency-Key is required: a mobile client that lost the response can resend the same request
     * and be sure the money moves once. A replayed response carries Idempotent-Replayed: true.
     */
    @PostMapping
    public ResponseEntity<String> create(
            @AuthenticationPrincipal Jwt jwt,
            @RequestHeader("Idempotency-Key") @Pattern(regexp = "[A-Za-z0-9-]{8,64}") String key,
            @Valid @RequestBody TransferCommand command) {
        long userId = CurrentUser.id(jwt);
        IdempotencyService.Response response = idempotency.execute(userId, key, command, 201,
                () -> views.forClient(userId, service.transfer(userId, command)));
        return ResponseEntity.status(response.status())
                .contentType(MediaType.APPLICATION_JSON)
                .header("Idempotent-Replayed", String.valueOf(response.replayed()))
                .body(response.body());
    }

    @GetMapping
    public List<TransferView> recent(
            @AuthenticationPrincipal Jwt jwt, @RequestParam(defaultValue = "50") @Min(1) @Max(200) int limit) {
        long userId = CurrentUser.id(jwt);
        List<Long> own = accounts.accountsOf(userId).stream().map(a -> a.getId()).toList();
        if (own.isEmpty()) return List.of();
        return views.forClient(userId, transfers.findForAccounts(own, PageRequest.of(0, limit)));
    }
}
