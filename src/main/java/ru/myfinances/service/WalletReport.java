package ru.myfinances.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

import ru.myfinances.domain.Operation;
import ru.myfinances.domain.Wallet;

public record WalletReport(Map<String, Totals> categories, BigDecimal income, BigDecimal expense, int count) {

    private static final BigDecimal ZERO = new BigDecimal("0.00");

    public record Totals(BigDecimal income, BigDecimal expense) {

        Totals add(Operation operation) {
            if (operation.type() == Operation.Type.INCOME) {
                return new Totals(income.add(operation.amount()), expense);
            }
            return new Totals(income, expense.add(operation.amount()));
        }
    }

    public BigDecimal balance() {
        return income.subtract(expense);
    }

    public static WalletReport calculate(Wallet wallet, LocalDate from, LocalDate to, Collection<String> selected) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new IllegalArgumentException("Начало периода позже окончания.");
        }
        Map<String, Totals> rows = new LinkedHashMap<>();
        for (String name : selected.isEmpty() ? wallet.getCategories() : selected) {
            wallet.requireCategory(name);
            rows.put(name, new Totals(ZERO, ZERO));
        }
        Totals sum = new Totals(ZERO, ZERO);
        int count = 0;
        for (Operation op : wallet.getOperations()) {
            if (rows.containsKey(op.category()) && (from == null || !op.date().isBefore(from))
                && (to == null || !op.date().isAfter(to))) {
                rows.put(op.category(), rows.get(op.category()).add(op));
                sum = sum.add(op);
                count++;
            }
        }
        return new WalletReport(rows, sum.income(), sum.expense(), count);
    }
}
