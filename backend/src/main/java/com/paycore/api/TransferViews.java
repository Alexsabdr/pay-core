package com.paycore.api;

import com.paycore.account.Account;
import com.paycore.account.AccountKind;
import com.paycore.account.AccountRepository;
import com.paycore.transfer.Transfer;
import com.paycore.user.AppUser;
import com.paycore.user.UserRepository;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Builds views for a list of transfers with two extra queries in total, not two per transfer. */
@Component
public class TransferViews {

    private final AccountRepository accounts;
    private final UserRepository users;

    public TransferViews(AccountRepository accounts, UserRepository users) {
        this.accounts = accounts;
        this.users = users;
    }

    @Transactional(readOnly = true)
    public List<TransferView> forClient(long userId, List<Transfer> transfers) {
        Context ctx = load(transfers);
        return transfers.stream().map(t -> ctx.view(t, userId, false)).toList();
    }

    @Transactional(readOnly = true)
    public TransferView forClient(long userId, Transfer transfer) {
        return forClient(userId, List.of(transfer)).getFirst();
    }

    @Transactional(readOnly = true)
    public List<TransferView> forAnalyst(List<Transfer> transfers) {
        Context ctx = load(transfers);
        return transfers.stream().map(t -> ctx.view(t, null, true)).toList();
    }

    @Transactional(readOnly = true)
    public TransferView forAnalyst(Transfer transfer) {
        return forAnalyst(List.of(transfer)).getFirst();
    }

    private Context load(Collection<Transfer> transfers) {
        Set<Long> ids = new HashSet<>();
        transfers.forEach(t -> {
            ids.add(t.getFromAccountId());
            ids.add(t.getToAccountId());
        });
        Map<Long, Account> byId = accounts.findAllById(ids).stream()
                .collect(Collectors.toMap(Account::getId, Function.identity()));
        Set<Long> owners = byId.values().stream().map(Account::getOwnerId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, AppUser> people = users.findAllById(owners).stream()
                .collect(Collectors.toMap(AppUser::getId, Function.identity()));
        return new Context(byId, people);
    }

    private record Context(Map<Long, Account> accounts, Map<Long, AppUser> users) {

        TransferView view(Transfer t, Long viewer, boolean analyst) {
            Account from = accounts.get(t.getFromAccountId());
            Account to = accounts.get(t.getToAccountId());
            return new TransferView(
                    t.getId(),
                    t.getKind(),
                    t.getStatus(),
                    direction(from, to, viewer),
                    t.getAmount(),
                    t.getCurrency(),
                    t.getDescription(),
                    party(from, viewer, analyst),
                    party(to, viewer, analyst),
                    analyst ? t.getRiskScore() : null,
                    analyst ? t.reasons() : List.of(),
                    t.getDecisionNote(),
                    t.getCreatedAt(),
                    t.getCompletedAt());
        }

        private TransferView.Direction direction(Account from, Account to, Long viewer) {
            if (viewer == null) return TransferView.Direction.NONE;
            boolean out = from.isOwnedBy(viewer);
            boolean in = to.isOwnedBy(viewer);
            if (out && in) return TransferView.Direction.NONE;
            return out ? TransferView.Direction.OUT : TransferView.Direction.IN;
        }

        /** Customers see the other side's name masked ("Иван П."); analysts see the full name. */
        private TransferView.Party party(Account account, Long viewer, boolean analyst) {
            if (account.getKind() == AccountKind.SYSTEM) {
                return new TransferView.Party(account.getId(), account.getNumber(), "Пополнение");
            }
            AppUser owner = users.get(account.getOwnerId());
            boolean own = viewer != null && account.isOwnedBy(viewer);
            String name = analyst || own ? owner.getFullName() : owner.maskedName();
            return new TransferView.Party(account.getId(), account.getNumber(), own ? account.getTitle() : name);
        }
    }
}
