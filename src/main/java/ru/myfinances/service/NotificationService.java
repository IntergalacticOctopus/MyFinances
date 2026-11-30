package ru.myfinances.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import ru.myfinances.domain.Wallet;

public class NotificationService {

    private static final BigDecimal WARNING_SHARE = new BigDecimal("0.80");

    public List<String> check(Wallet wallet, String category) {
        var messages = new ArrayList<String>();
        WalletReport report = WalletReport.calculate(wallet, null, null, List.of());
        BigDecimal limit = wallet.getBudgets().get(category);
        if (limit != null) {
            BigDecimal spent = report.categories().get(category).expense();
            if (spent.compareTo(limit) > 0) {
                messages.add("Бюджет «" + category + "» превышен на " + spent.subtract(limit));
            } else if (spent.compareTo(limit) == 0) {
                messages.add("Бюджет «" + category + "» исчерпан.");
            } else if (spent.compareTo(limit.multiply(WARNING_SHARE)) >= 0) {
                messages.add("Использовано не менее 80% бюджета «" + category + "». Остаток " + limit.subtract(spent));
            }
        }
        if (report.balance().signum() < 0) {
            messages.add("Расходы превысили доходы. Баланс " + report.balance());
        } else if (report.balance().signum() == 0 && report.count() > 0) {
            messages.add("Баланс кошелька равен нулю.");
        }
        return messages;
    }
}
