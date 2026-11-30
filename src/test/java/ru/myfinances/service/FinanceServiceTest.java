package ru.myfinances.service;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.myfinances.domain.Operation;
import ru.myfinances.repository.JsonAccountRepository;
import ru.myfinances.repository.WalletSnapshots;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FinanceServiceTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-01T00:00:00Z"), ZoneOffset.UTC);
    @TempDir
    Path directory;
    private JsonAccountRepository repository;
    private FinanceService service;

    @BeforeEach
    void open() throws IOException {
        repository = new JsonAccountRepository(directory);
        service = new FinanceService(repository, new WalletSnapshots(), CLOCK);
    }

    @AfterEach
    void close() throws IOException {
        repository.close();
    }

    @Test
    void onlyAuthenticatedUsersHaveWallets() throws IOException {
        assertThrows(IllegalArgumentException.class, service::wallet);
        service.register("anna", "secret-value");
        assertFalse(Files.readString(directory.resolve("accounts.json")).contains("secret-value"));
        assertThrows(IllegalArgumentException.class, () -> service.login("anna", "wrong"));
        assertNull(service.currentLogin());
    }

    @Test
    void rejectsBlankCredentialsAndDuplicateLogins() throws IOException {
        assertThrows(IllegalArgumentException.class, () -> service.register(" ", "pass"));
        assertThrows(IllegalArgumentException.class, () -> service.register("anna", " "));
        service.register("anna", "pass");
        assertThrows(IllegalArgumentException.class, () -> service.register("anna", "other"));
    }

    @Test
    void transferPersistsBothSidesAcrossRestart() throws IOException {
        prepareAccounts();
        service.transfer("boris", new BigDecimal("3.75"));
        assertEquals(new BigDecimal("6.25"), balance());
        assertEquals("boris", service.wallet().getOperations().getLast().counterparty());
        service.logout();
        repository.close();
        open();
        service.login("boris", "pass");
        assertEquals(new BigDecimal("3.75"), balance());
        Operation incoming = service.wallet().getOperations().getFirst();
        assertEquals("anna", incoming.counterparty());
        assertEquals(Operation.Type.INCOME, incoming.type());
        assertEquals("2026-11-01", incoming.date().toString());
    }

    @Test
    void invalidTransferLeavesBothBalancesUntouched() throws IOException {
        prepareAccounts();
        assertThrows(IllegalArgumentException.class, () -> service.transfer("anna", BigDecimal.ONE));
        assertThrows(IllegalArgumentException.class, () -> service.transfer("absent", BigDecimal.ONE));
        assertThrows(IllegalArgumentException.class, () -> service.transfer("boris", new BigDecimal("10.01")));
        assertThrows(IllegalArgumentException.class, () -> service.transfer("boris", BigDecimal.ZERO));
        assertEquals(new BigDecimal("10.00"), balance());
        service.logout();
        service.login("boris", "pass");
        assertTrue(service.wallet().getOperations().isEmpty());
    }

    @Test
    void exportImportRestoresOnlyTheOwnersWallet() throws IOException {
        prepareAccounts();
        service.wallet().setBudget("Работа", BigDecimal.TEN);
        Path snapshot = directory.resolve("wallet.json");
        service.exportWallet(snapshot);
        assertFalse(Files.readString(snapshot).contains("passwordHash"));
        service.record(Operation.Type.EXPENSE, "Работа", BigDecimal.ONE, null);
        service.importWallet(snapshot);
        assertEquals(new BigDecimal("10.00"), balance());
        assertEquals(new BigDecimal("10.00"), service.wallet().getBudgets().get("Работа"));
        service.logout();
        service.login("boris", "pass");
        assertThrows(IllegalArgumentException.class, () -> service.importWallet(snapshot));
        assertTrue(service.wallet().getOperations().isEmpty());
    }

    @Test
    void staleSnapshotCannotUndoOneSideOfTransfer() throws IOException {
        prepareAccounts();
        Path snapshot = directory.resolve("old.json");
        service.exportWallet(snapshot);
        service.transfer("boris", BigDecimal.ONE);
        assertThrows(IllegalArgumentException.class, () -> service.importWallet(snapshot));
        assertEquals(new BigDecimal("9.00"), balance());
    }

    @Test
    void brokenOrInconsistentImportKeepsOriginalData() throws IOException {
        prepareAccounts();
        Path snapshot = directory.resolve("invalid.json");
        Files.writeString(snapshot, "{");
        assertThrows(IOException.class, () -> service.importWallet(snapshot));
        Files.writeString(snapshot, """
            {"version":1,"owner":"anna","wallet":{"categories":[],"budgets":{"missing":10},"operations":[]}}
            """);
        assertThrows(IOException.class, () -> service.importWallet(snapshot));
        assertEquals(new BigDecimal("10.00"), balance());
    }

    @Test
    void importRejectsNumericOperationType() throws IOException {
        prepareAccounts();
        Path snapshot = directory.resolve("invalid-type.json");
        Files.writeString(snapshot, """
            {
              "version": 1,
              "owner": "anna",
              "wallet": {
                "categories": ["Еда"],
                "budgets": {},
                "operations": [{"type": 0, "category": "Еда", "amount": 1, "date": "2026-11-01"}]
              }
            }
            """);
        assertThrows(IOException.class, () -> service.importWallet(snapshot));
        assertEquals(new BigDecimal("10.00"), balance());
    }

    @Test
    void unreadableDatabaseIsNeverResetOnRegister() throws IOException {
        Path database = directory.resolve("accounts.json");
        Files.writeString(database, "broken");
        assertThrows(IOException.class, () -> service.register("anna", "pass"));
        assertEquals("broken", Files.readString(database));
    }

    private void prepareAccounts() throws IOException {
        service.register("anna", "pass");
        service.register("boris", "pass");
        service.login("anna", "pass");
        service.wallet().addCategory("Работа");
        service.record(Operation.Type.INCOME, "Работа", BigDecimal.TEN, null);
    }

    private BigDecimal balance() {
        return WalletReport.calculate(service.wallet(), null, null, List.of()).balance();
    }
}
