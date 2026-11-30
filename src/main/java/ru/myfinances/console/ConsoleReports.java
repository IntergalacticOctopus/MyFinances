package ru.myfinances.console;

import java.io.PrintStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import ru.myfinances.domain.Operation;
import ru.myfinances.domain.Wallet;
import ru.myfinances.service.WalletReport;

final class ConsoleReports {

    private final PrintStream out;

    ConsoleReports(PrintStream out) {
        this.out = out;
    }

    void stats(Wallet wallet, CommandLine command) {
        LocalDate from = null;
        LocalDate to = null;
        List<String> selected = new ArrayList<>();
        List<String> words = command.words();
        for (int i = 1; i < words.size(); i++) {
            String word = words.get(i);
            if (word.equals("--")) {
                selected.addAll(words.subList(i + 1, words.size()));
                break;
            }
            if (word.equals("--from") || word.equals("--to")) {
                if (++i == words.size()) {
                    throw new IllegalArgumentException("После " + word + " укажите дату.");
                }
                if (word.equals("--from")) {
                    from = command.date(i);
                } else {
                    to = command.date(i);
                }
            } else {
                selected.add(word);
            }
        }

        WalletReport report = WalletReport.calculate(wallet, from, to, selected);
        if (report.count() == 0) {
            out.println("По выборке нет операций.");
        }
        out.printf("%-24s %14s %14s%n", "Категория", "Доходы", "Расходы");
        report.categories().forEach((name, row) -> out.printf("%-24s %14s %14s%n", name, row.income(), row.expense()));
        out.printf("Итого доходы %s | расходы %s | разница %s%n", report.income(), report.expense(), report.balance());
    }

    void budgets(Wallet wallet) {
        if (wallet.getBudgets().isEmpty()) {
            out.println("Бюджеты ещё не заданы.");
            return;
        }
        WalletReport report = WalletReport.calculate(wallet, null, null, List.of());
        out.printf("%-24s %14s %14s %14s%n", "Категория", "Лимит", "Потрачено", "Остаток");
        wallet.getBudgets().forEach((name, limit) -> {
            BigDecimal spent = report.categories().get(name).expense();
            out.printf("%-24s %14s %14s %14s%n", name, limit, spent, limit.subtract(spent));
        });
    }

    void history(Wallet wallet) {
        if (wallet.getOperations().isEmpty()) {
            out.println("В кошельке ещё нет операций.");
            return;
        }
        out.printf("%-10s %-7s %-24s %14s  %s%n", "Дата", "Тип", "Категория", "Сумма", "Контрагент");
        for (Operation op : wallet.getOperations()) {
            String type = op.type() == Operation.Type.INCOME ? "Доход" : "Расход";
            out.printf("%-10s %-7s %-24s %14s  %s%n", op.date(), type, op.category(), op.amount(),
                op.counterparty() == null ? "" : op.counterparty());
        }
    }
}
