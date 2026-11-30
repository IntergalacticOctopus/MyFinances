package ru.myfinances.console;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

import ru.myfinances.domain.Operation;
import ru.myfinances.domain.Wallet;
import ru.myfinances.service.FinanceService;
import ru.myfinances.service.NotificationService;
import ru.myfinances.service.WalletReport;

public class ConsoleController {

    private static final String HELP = """
        register "логин"                       создать аккаунт
        login "логин"                          войти
        logout                                 сохранить кошелёк и выйти из аккаунта
        exit                                   сохранить кошелёк и закрыть программу
        После register или login введите пароль на следующей строке.

        category "название"                    добавить категорию
        categories                            посмотреть список категорий
        rename "категория" "новое название"    переименовать категорию
        remove-category "категория"            удалить пустую категорию без бюджета
        budget "категория" "лимит"             задать или поменять лимит
        unbudget "категория"                   снять лимит
        budgets                               посмотреть лимиты и остатки

        income "категория" "сумма"             записать доход
        expense "категория" "сумма"            записать расход
        transfer "логин получателя" "сумма"    перевести деньги
        balance                               посмотреть баланс
        history                               посмотреть операции
        stats                                 посмотреть сводку по доходам и расходам

        export "новый файл.json"               сохранить копию кошелька
        import "файл.json"                     восстановить кошелёк из копии
        help                                  показать эту справку

        Примеры
          category "Еда"
          expense "Еда" 500
          expense "Еда" 350 2026-11-10
          stats --from 2026-11-01 --to 2026-11-30 "Еда"

        У дохода и расхода дату можно дописать после суммы. Без даты берётся сегодняшний день.
        В stats можно указать начало или конец периода, а также несколько категорий.
        """;

    @FunctionalInterface
    public interface PasswordReader {
        String read() throws IOException;
    }

    private final FinanceService service;
    private final NotificationService notifications = new NotificationService();
    private final BufferedReader in;
    private final PrintStream out;
    private final PasswordReader passwords;
    private final ConsoleReports reports;

    public ConsoleController(FinanceService service, BufferedReader in, PrintStream out, PasswordReader passwords) {
        this.service = service;
        this.in = in;
        this.out = out;
        this.passwords = passwords;
        reports = new ConsoleReports(out);
    }

    public void run() throws IOException {
        out.println("MyFinances. Для начала введите register или login с логином. Список команд — help.");
        while (true) {
            out.print(service.currentLogin() == null ? "> " : service.currentLogin() + "> ");
            out.flush();
            String line = in.readLine();
            if (line == null) {
                finish();
                return;
            }
            try {
                CommandLine cmd = CommandLine.parse(line);
                if (!cmd.words().isEmpty() && !execute(cmd)) {
                    return;
                }
            } catch (IllegalArgumentException e) {
                out.println("Ошибка: " + e.getMessage());
            } catch (FileAlreadyExistsException e) {
                out.println("Файл уже существует. Выберите новое имя.");
            } catch (NoSuchFileException e) {
                out.println("Файл или каталог не найден: " + e.getFile());
            } catch (IOException e) {
                out.println("Ошибка работы с файлом: " + e.getMessage());
            }
        }
    }

    private boolean execute(CommandLine cmd) throws IOException {
        String action = cmd.get(0).toLowerCase(Locale.ROOT);
        switch (action) {
            case "help" -> {
                cmd.expect(0, 0, "help");
                out.print(HELP);
            }
            case "exit" -> {
                cmd.expect(0, 0, "exit");
                finish();
                return false;
            }
            case "register", "login" -> authenticate(action, cmd);
            case "logout" -> {
                cmd.expect(0, 0, "logout");
                service.logout();
                out.println("Кошелёк сохранён. Вы вышли из аккаунта.");
            }
            default -> walletCommand(action, cmd);
        }
        return true;
    }

    private void authenticate(String action, CommandLine cmd) throws IOException {
        cmd.expect(1, 1, action + " \"логин\"");
        out.print("Пароль: ");
        out.flush();
        String password = passwords.read();
        if (password == null) {
            throw new IllegalArgumentException("Ввод пароля прерван.");
        }
        if (action.equals("register")) {
            service.register(cmd.get(1), password);
            out.println("Пользователь создан. Для входа введите login " + cmd.get(1));
        } else {
            service.login(cmd.get(1), password);
            out.println("Вы вошли как " + cmd.get(1));
        }
    }

    private void finish() throws IOException {
        if (service.currentLogin() != null) {
            service.logout();
        }
        out.println("До свидания!");
    }

    private void walletCommand(String action, CommandLine cmd) throws IOException {
        switch (action) {
            case "income", "expense" -> {
                cmd.expect(2, 3, action + " \"Еда\" 500 (после суммы можно указать дату)");
                Operation.Type type = action.equals("income") ? Operation.Type.INCOME : Operation.Type.EXPENSE;
                service.record(type, cmd.get(1), cmd.amount(2), cmd.words().size() == 4 ? cmd.date(3) : null);
                confirmed(cmd.get(1));
            }
            case "budget" -> {
                cmd.expect(2, 2, "budget \"Еда\" 5000");
                service.wallet().setBudget(cmd.get(1), cmd.amount(2));
                confirmed(cmd.get(1));
            }
            case "transfer" -> {
                cmd.expect(2, 2, "transfer \"логин получателя\" 500");
                service.transfer(cmd.get(1), cmd.amount(2));
                confirmed(Wallet.TRANSFERS);
            }
            case "category", "rename", "remove-category", "unbudget" -> editCategory(action, cmd, service.wallet());
            case "stats" -> reports.stats(service.wallet(), cmd);
            case "export", "import" -> {
                cmd.expect(1, 1, action + " \"мой кошелёк.json\"");
                if (action.equals("export")) {
                    service.exportWallet(Path.of(cmd.get(1)));
                    out.println("Снимок сохранён.");
                } else {
                    service.importWallet(Path.of(cmd.get(1)));
                    out.println("Кошелёк восстановлен.");
                }
            }
            case "budgets", "history", "balance", "categories" -> showWallet(action, cmd, service.wallet());
            default -> throw new IllegalArgumentException("Неизвестная команда. Введите help.");
        }
    }

    private void editCategory(String action, CommandLine cmd, Wallet wallet) {
        if (action.equals("rename")) {
            cmd.expect(2, 2, "rename \"Еда\" \"Продукты\"");
            wallet.renameCategory(cmd.get(1), cmd.get(2));
        } else {
            cmd.expect(1, 1, action + " \"название категории\"");
            switch (action) {
                case "category" -> wallet.addCategory(cmd.get(1));
                case "unbudget" -> wallet.removeBudget(cmd.get(1));
                default -> wallet.removeCategory(cmd.get(1));
            }
        }
        out.println("Готово.");
    }

    private void showWallet(String action, CommandLine cmd, Wallet wallet) {
        cmd.expect(0, 0, action);
        switch (action) {
            case "budgets" -> reports.budgets(wallet);
            case "history" -> reports.history(wallet);
            case "balance" -> out.println("Баланс: " + WalletReport.calculate(wallet, null, null, List.of()).balance());
            case "categories" -> out.println(wallet.getCategories().isEmpty()
                ? "Категорий пока нет." : String.join(", ", wallet.getCategories()));
            default -> throw new IllegalStateException("Команда вывода не поддерживается: " + action);
        }
    }

    private void confirmed(String category) {
        out.println("Записано.");
        notifications.check(service.wallet(), category).forEach(message -> out.println("Внимание! " + message));
    }
}
