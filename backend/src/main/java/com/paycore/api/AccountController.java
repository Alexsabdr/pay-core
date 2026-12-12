package com.paycore.api;

import com.paycore.account.Account;
import com.paycore.account.AccountKind;
import com.paycore.account.AccountNotFoundException;
import com.paycore.account.AccountRepository;
import com.paycore.account.AccountService;
import com.paycore.ledger.LedgerEntry;
import com.paycore.ledger.LedgerRepository;
import com.paycore.security.CurrentUser;
import com.paycore.transfer.Transfer;
import com.paycore.transfer.TransferRepository;
import com.paycore.user.UserRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/accounts")
@Validated
public class AccountController {

    public record OpenAccountRequest(@NotBlank @Size(max = 64) String title) {}

    public record Recipient(String accountNumber, String name) {}

    private final AccountService service;
    private final AccountRepository accounts;
    private final LedgerRepository ledger;
    private final TransferRepository transfers;
    private final UserRepository users;

    public AccountController(
            AccountService service,
            AccountRepository accounts,
            LedgerRepository ledger,
            TransferRepository transfers,
            UserRepository users) {
        this.service = service;
        this.accounts = accounts;
        this.ledger = ledger;
        this.transfers = transfers;
        this.users = users;
    }

    @GetMapping
    public List<AccountView> list(@AuthenticationPrincipal Jwt jwt) {
        return service.accountsOf(CurrentUser.id(jwt)).stream().map(AccountView::of).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AccountView open(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody OpenAccountRequest request) {
        return AccountView.of(service.open(CurrentUser.id(jwt), request.title().trim()));
    }

    /** Lets the sender check who they are paying before sending: only a masked name is returned. */
    @GetMapping("/lookup")
    @Transactional(readOnly = true)
    public Recipient lookup(@RequestParam @Pattern(regexp = "\\d{20}") String number) {
        Account account = accounts.findByNumber(number)
                .filter(a -> a.getKind() == AccountKind.CLIENT)
                .orElseThrow(() -> new AccountNotFoundException(number));
        return new Recipient(account.getNumber(), users.findById(account.getOwnerId()).orElseThrow().maskedName());
    }

    @GetMapping("/{id}/statement")
    @Transactional(readOnly = true)
    public StatementView statement(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable long id,
            @RequestParam(required = false) Long before,
            @RequestParam(defaultValue = "30") @Min(1) @Max(100) int size) {
        long userId = CurrentUser.id(jwt);
        Account account = service.ownAccount(userId, id);
        List<LedgerEntry> page = ledger.statement(account.getId(), before, PageRequest.of(0, size + 1));
        boolean more = page.size() > size;
        List<LedgerEntry> items = more ? page.subList(0, size) : page;

        Map<UUID, Transfer> byId = transfers.findAllById(items.stream().map(LedgerEntry::getTransferId).toList())
                .stream().collect(Collectors.toMap(Transfer::getId, Function.identity()));
        Map<Long, Account> counterparts = accounts.findAllById(byId.values().stream()
                        .map(t -> t.getFromAccountId().equals(account.getId()) ? t.getToAccountId() : t.getFromAccountId())
                        .toList())
                .stream().collect(Collectors.toMap(Account::getId, Function.identity()));

        List<StatementView.Line> lines = items.stream().map(e -> {
            Transfer t = byId.get(e.getTransferId());
            long otherId = t.getFromAccountId().equals(account.getId()) ? t.getToAccountId() : t.getFromAccountId();
            return new StatementView.Line(e.getId(), t.getId(), e.getAmount(), e.getBalanceAfter(), e.getPostedAt(),
                    counterparty(counterparts.get(otherId), userId), t.getDescription());
        }).toList();
        return new StatementView(lines, more ? items.getLast().getId() : null);
    }

    private String counterparty(Account other, long userId) {
        if (other.getKind() == AccountKind.SYSTEM) return "Пополнение";
        if (other.isOwnedBy(userId)) return other.getTitle();
        return users.findById(other.getOwnerId()).map(u -> u.maskedName()).orElse("—");
    }
}
