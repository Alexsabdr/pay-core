package com.paycore.demo;

import com.paycore.account.Account;
import com.paycore.account.AccountService;
import com.paycore.transfer.DepositService;
import com.paycore.transfer.TransferCommand;
import com.paycore.transfer.TransferService;
import com.paycore.user.AppUser;
import com.paycore.user.Role;
import com.paycore.user.UserRepository;
import java.time.Clock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Fills an empty database with demo people and money, going through the real services,
 * so the demo ledger is as consistent as a real one. All demo users have the password "demo".
 */
@Component
@ConditionalOnProperty(name = "paycore.demo-data", havingValue = "true")
public class DemoData implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoData.class);
    static final String PASSWORD = "demo";

    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final AccountService accounts;
    private final DepositService deposits;
    private final TransferService transfers;
    private final Clock clock;

    public DemoData(
            UserRepository users,
            PasswordEncoder passwords,
            AccountService accounts,
            DepositService deposits,
            TransferService transfers,
            Clock clock) {
        this.users = users;
        this.passwords = passwords;
        this.accounts = accounts;
        this.deposits = deposits;
        this.transfers = transfers;
        this.clock = clock;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (users.count() > 0) return;
        AppUser admin = user("analyst", "Мария Соколова", Role.ADMIN);
        AppUser anna = user("anna", "Анна Смирнова", Role.CLIENT);
        AppUser ivan = user("ivan", "Иван Петров", Role.CLIENT);
        AppUser olga = user("olga", "Ольга Кузнецова", Role.CLIENT);

        Account annaMain = accounts.open(anna.getId(), "Основной");
        Account annaSavings = accounts.open(anna.getId(), "Накопления");
        Account ivanSalary = accounts.open(ivan.getId(), "Зарплатный");
        Account olgaMain = accounts.open(olga.getId(), "Основной");

        deposits.deposit(annaMain.getId(), 18_450_000, admin.getId(), "Зарплата");
        deposits.deposit(ivanSalary.getId(), 9_200_000, admin.getId(), "Зарплата");
        deposits.deposit(olgaMain.getId(), 4_300_000, admin.getId(), "Пополнение наличными");

        pay(anna, annaMain, annaSavings, 5_000_000, "Отложить на отпуск");
        pay(anna, annaMain, ivanSalary, 320_000, "За ужин");
        pay(ivan, ivanSalary, olgaMain, 1_250_000, "Аренда, половина");
        pay(olga, olgaMain, annaMain, 89_900, "Подарок Лене");
        // Above the no-check limit while scoring is off: lands in the analyst's queue.
        pay(ivan, ivanSalary, annaMain, 2_500_000, "Возврат долга");
        log.info("Demo data created at {}: users analyst, anna, ivan, olga (password \"{}\")", clock.instant(), PASSWORD);
    }

    private AppUser user(String username, String name, Role role) {
        return users.save(new AppUser(username, passwords.encode(PASSWORD), name, role, clock.instant()));
    }

    private void pay(AppUser who, Account from, Account to, long amount, String description) {
        transfers.transfer(who.getId(), new TransferCommand(from.getId(), to.getNumber(), amount, description));
    }
}
