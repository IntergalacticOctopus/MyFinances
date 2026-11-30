package ru.myfinances.service;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import ru.myfinances.domain.Account;
import ru.myfinances.domain.Money;
import ru.myfinances.domain.Operation;
import ru.myfinances.domain.Wallet;
import ru.myfinances.repository.AccountRepository;
import ru.myfinances.repository.WalletSnapshots;

public class FinanceService {

    private final AccountRepository repository;
    private final WalletSnapshots snapshots;
    private final Clock clock;
    private Map<String, Account> accounts;
    private String currentLogin;

    public FinanceService(AccountRepository repository, WalletSnapshots snapshots, Clock clock) {
        this.repository = repository;
        this.snapshots = snapshots;
        this.clock = clock;
    }

    public void register(String login, String password) throws IOException {
        requireGuest();
        if (login == null || !login.matches("[\\p{L}\\p{N}_.-]{1,64}")) {
            throw new IllegalArgumentException("Логин: от 1 до 64 букв, цифр или знаков _ . -");
        }
        Map<String, Account> saved = repository.load();
        if (saved.containsKey(login)) {
            throw new IllegalArgumentException("Логин уже занят.");
        }
        saved.put(login, Passwords.create(password));
        repository.save(saved);
    }

    public void login(String login, String password) throws IOException {
        requireGuest();
        Map<String, Account> saved = repository.load();
        Account account = saved.get(login);
        if (account == null || !Passwords.matches(password, account)) {
            throw new IllegalArgumentException("Неверный логин или пароль.");
        }
        accounts = saved;
        currentLogin = login;
    }

    public String currentLogin() {
        return currentLogin;
    }

    public Wallet wallet() {
        if (currentLogin == null) {
            throw new IllegalArgumentException("Сначала войдите командой login.");
        }
        return accounts.get(currentLogin).wallet();
    }

    public void logout() throws IOException {
        wallet();
        repository.save(accounts);
        currentLogin = null;
        accounts = null;
    }

    private void requireGuest() {
        if (currentLogin != null) {
            throw new IllegalArgumentException("Сначала завершите текущий сеанс командой logout.");
        }
    }

    public void record(Operation.Type type, String category, BigDecimal amount, LocalDate date) {
        wallet().record(new Operation(type, category, amount, date == null ? LocalDate.now(clock) : date, null));
    }

    public void transfer(String recipient, BigDecimal amount) {
        Wallet sender = wallet();
        Account target = accounts.get(recipient);
        if (target == null || recipient.equals(currentLogin)) {
            throw new IllegalArgumentException("Укажите логин другого зарегистрированного пользователя.");
        }
        amount = Money.positive(amount);
        if (WalletReport.calculate(sender, null, null, List.of()).balance().compareTo(amount) < 0) {
            throw new IllegalArgumentException("Недостаточно средств для перевода.");
        }
        LocalDate date = LocalDate.now(clock);
        var outgoing = new Operation(Operation.Type.EXPENSE, Wallet.TRANSFERS, amount, date, recipient);
        var incoming = new Operation(Operation.Type.INCOME, Wallet.TRANSFERS, amount, date, currentLogin);
        sender.recordTransfer(outgoing);
        target.wallet().recordTransfer(incoming);
    }

    public void exportWallet(Path file) throws IOException {
        snapshots.exportWallet(file, currentLogin, wallet());
    }

    public void importWallet(Path file) throws IOException {
        Wallet current = wallet();
        Wallet replacement = snapshots.importWallet(file, currentLogin);
        if (!transfers(current).equals(transfers(replacement))) {
            throw new IllegalArgumentException("История переводов в снимке отличается от текущей.");
        }
        accounts.put(currentLogin, accounts.get(currentLogin).withWallet(replacement));
    }

    private List<Operation> transfers(Wallet wallet) {
        return wallet.getOperations().stream().filter(op -> op.counterparty() != null).toList();
    }
}
