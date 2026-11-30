package ru.myfinances;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Clock;

import ru.myfinances.console.ConsoleController;
import ru.myfinances.repository.JsonAccountRepository;
import ru.myfinances.repository.WalletSnapshots;
import ru.myfinances.service.FinanceService;

public class MyFinancesApp {

    public static void main(String[] args) {
        Path directory = Path.of(System.getProperty("myfinances.data", "data"));
        var terminal = System.console();
        try (var repository = new JsonAccountRepository(directory)) {
            var service = new FinanceService(repository, new WalletSnapshots(), Clock.systemDefaultZone());
            PrintStream out = terminal == null ? new PrintStream(System.out, true, StandardCharsets.UTF_8) : System.out;
            BufferedReader in = new BufferedReader(terminal == null
                ? new InputStreamReader(System.in, StandardCharsets.UTF_8) : terminal.reader());
            ConsoleController.PasswordReader passwords = terminal == null ? in::readLine : () -> {
                char[] password = terminal.readPassword();
                return password == null ? null : new String(password);
            };
            new ConsoleController(service, in, out, passwords).run();
        } catch (IOException e) {
            PrintStream err = terminal == null ? new PrintStream(System.err, true, StandardCharsets.UTF_8) : System.err;
            err.println("Ошибка ввода или сохранения: " + e.getMessage());
            System.exit(1);
        }
    }
}
