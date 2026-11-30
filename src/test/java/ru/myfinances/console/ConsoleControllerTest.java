package ru.myfinances.console;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Clock;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.myfinances.repository.JsonAccountRepository;
import ru.myfinances.repository.WalletSnapshots;
import ru.myfinances.service.FinanceService;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConsoleControllerTest {

    @TempDir
    Path directory;

    @Test
    void eofSavesWalletAndNextLoginRestoresIt() throws IOException {
        run("""
            register anna
            pass
            login anna
            pass
            category "Коммунальные услуги"
            budget "Коммунальные услуги" 2500
            expense "Коммунальные услуги" 3000,00 2026-10-01
            """);
        String output = run("""
            login anna
            pass
            budgets
            stats --from 2026-10-01 --to 2026-10-01 "Коммунальные услуги"
            history
            exit
            """);
        assertTrue(output.contains("-500.00"));
        assertTrue(output.contains("расходы 3000.00"));
        assertTrue(output.contains("2026-10-01"));
        assertTrue(output.contains("До свидания!"));
    }

    @Test
    void reportsErrorsAndContinuesCommandLoop() throws IOException {
        String output = run("""
            unknown argument
            balance
            register anna
            pass
            login anna
            pass
            category Еда
            expense Еда abc
            expense Еда 10 2026-02-30
            expense Нет 10
            category "без конца
            income Еда 1.75
            stats --from 2027-01-01
            stats Нет Еда
            unknown argument
            help
            balance
            exit
            """);
        assertTrue(output.contains("Сначала войдите"));
        assertTrue(output.contains("> Ошибка: Неизвестная команда"));
        assertTrue(output.contains("anna> Ошибка: Неизвестная команда"));
        assertTrue(output.contains("Введите сумму"));
        assertTrue(output.contains("ГГГГ-ММ-ДД"));
        assertTrue(output.contains("Категория не найдена: Нет"));
        assertTrue(output.contains("кавычки"));
        assertTrue(output.contains("По выборке нет операций"));
        assertTrue(output.contains("Примеры"));
        assertTrue(output.contains("Баланс: 1.75"));
    }

    @Test
    void switchesAccountsAndShowsTransferInRecipientHistory() throws IOException {
        String output = run("""
            register anna
            first
            register boris
            second
            login anna
            first
            category Работа
            income Работа 100
            transfer boris 35
            logout
            login boris
            second
            history
            balance
            exit
            """);
        assertFalse(output.contains("Ошибка"));
        assertTrue(output.contains("35.00  anna"));
        assertTrue(output.contains("Баланс: 35.00"));
    }

    private String run(String commands) throws IOException {
        var input = new BufferedReader(new StringReader(commands));
        var bytes = new ByteArrayOutputStream();
        try (var repo = new JsonAccountRepository(directory);
             var out = new PrintStream(bytes, true, StandardCharsets.UTF_8)) {
            var service = new FinanceService(repo, new WalletSnapshots(), Clock.systemUTC());
            new ConsoleController(service, input, out, input::readLine).run();
        }
        return bytes.toString(StandardCharsets.UTF_8);
    }
}
