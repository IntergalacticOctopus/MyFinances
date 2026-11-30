package ru.myfinances.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

public record Operation(Type type, String category, BigDecimal amount, LocalDate date, String counterparty) {

    public enum Type { INCOME, EXPENSE }

    public Operation {
        Objects.requireNonNull(type, "Не указан тип операции.");
        Objects.requireNonNull(date, "Не указана дата операции.");
        category = Wallet.categoryName(category);
        amount = Money.positive(amount);
        if (counterparty != null && (!Wallet.TRANSFERS.equals(category) || counterparty.isBlank())) {
            throw new IllegalArgumentException("Некорректная запись перевода.");
        }
    }

    public Operation withCategory(String name) {
        return new Operation(type, name, amount, date, counterparty);
    }
}
