package ru.myfinances.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class Money {

    private Money() {
    }

    public static BigDecimal positive(BigDecimal value) {
        if (value == null || value.signum() <= 0) {
            throw new IllegalArgumentException("Сумма должна быть положительной.");
        }
        if (value.precision() - (long) value.scale() > 16 || value.scale() > 2) {
            throw new IllegalArgumentException("Допускается до 16 цифр в целой части суммы и до двух копеек.");
        }
        return value.setScale(2, RoundingMode.UNNECESSARY);
    }
}
