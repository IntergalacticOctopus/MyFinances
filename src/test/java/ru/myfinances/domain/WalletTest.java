package ru.myfinances.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import ru.myfinances.service.NotificationService;
import ru.myfinances.service.WalletReport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WalletTest {

    private static final LocalDate DAY = LocalDate.of(2026, 11, 1);
    private final Wallet wallet = new Wallet();

    @Test
    void matchesAssignmentExample() {
        for (String category : List.of("Еда", "Развлечения", "Коммунальные услуги", "Такси", "Зарплата", "Бонус")) {
            wallet.addCategory(category);
        }
        spend("Еда", "300");
        spend("Еда", "500");
        spend("Развлечения", "3000");
        spend("Коммунальные услуги", "3000");
        spend("Такси", "1500");
        earn("Зарплата", "20000");
        earn("Зарплата", "40000");
        earn("Бонус", "3000");
        wallet.setBudget("Коммунальные услуги", new BigDecimal("2500"));
        wallet.setBudget("Еда", new BigDecimal("4000"));
        wallet.setBudget("Развлечения", new BigDecimal("3000"));

        WalletReport report = report();
        assertEquals(new BigDecimal("63000.00"), report.income());
        assertEquals(new BigDecimal("8300.00"), report.expense());
        assertEquals(new BigDecimal("54700.00"), report.balance());
        assertEquals(new BigDecimal("60000.00"), report.categories().get("Зарплата").income());
        assertEquals(new BigDecimal("-500.00"), remaining("Коммунальные услуги"));
        assertEquals(new BigDecimal("3200.00"), remaining("Еда"));
        assertEquals(new BigDecimal("0.00"), remaining("Развлечения"));
    }

    @Test
    void sumsCentsExactly() {
        wallet.addCategory("Работа");
        earn("Работа", "0.1");
        earn("Работа", "0.2");
        assertEquals(new BigDecimal("0.30"), report().balance());
    }

    @Test
    void rejectsInvalidAmounts() {
        for (String value : List.of("0", "-1", "0.005")) {
            assertThrows(IllegalArgumentException.class, () -> Money.positive(new BigDecimal(value)));
        }
    }

    @Test
    void renamePreservesBudgetAndHistory() {
        wallet.addCategory("Еда");
        spend("Еда", "10");
        wallet.setBudget("Еда", BigDecimal.TEN);
        wallet.renameCategory("Еда", "Продукты");
        assertEquals(new BigDecimal("0.00"), remaining("Продукты"));
        assertEquals("Продукты", wallet.getOperations().getFirst().category());
        assertThrows(IllegalArgumentException.class, () -> wallet.requireCategory("Еда"));
    }

    @Test
    void cannotOverwriteAnotherCategoryOnRename() {
        wallet.addCategory("A");
        wallet.addCategory("B");
        assertThrows(IllegalArgumentException.class, () -> wallet.renameCategory("A", "B"));
        assertEquals(2, wallet.getCategories().size());
    }

    @Test
    void removalRequiresUnusedCategory() {
        wallet.addCategory("Еда");
        wallet.setBudget("Еда", BigDecimal.ONE);
        assertThrows(IllegalArgumentException.class, () -> wallet.removeCategory("Еда"));
        wallet.removeBudget("Еда");
        wallet.removeCategory("Еда");
        assertTrue(wallet.getCategories().isEmpty());
        wallet.addCategory("Еда");
        spend("Еда", "7");
        assertThrows(IllegalArgumentException.class, () -> wallet.removeCategory("Еда"));
    }

    @Test
    void combinesCategorySelectionWithInclusiveDates() {
        for (String name : List.of("A", "B", "C")) {
            wallet.addCategory(name);
            earn(name, "2");
            wallet.record(new Operation(Operation.Type.EXPENSE, name, BigDecimal.ONE, DAY.plusDays(1), null));
            wallet.record(new Operation(Operation.Type.EXPENSE, name, BigDecimal.TEN, DAY.plusDays(2), null));
        }
        var report = WalletReport.calculate(wallet, DAY, DAY.plusDays(1), List.of("A", "B", "A"));
        assertEquals(4, report.count());
        assertEquals(new BigDecimal("4.00"), report.income());
        assertEquals(new BigDecimal("2.00"), report.expense());
    }

    @Test
    void rejectsUnknownCategoryAndReversedDates() {
        assertThrows(IllegalArgumentException.class, () -> WalletReport.calculate(wallet, null, null, List.of("X")));
        assertThrows(IllegalArgumentException.class, () -> WalletReport.calculate(wallet, DAY, DAY.minusDays(1),
            List.of()));
    }

    @Test
    void warnsAtEightyPercentAtLimitAndOnOverspend() {
        wallet.addCategory("Еда");
        wallet.setBudget("Еда", new BigDecimal("100"));
        earn("Еда", "100");
        spend("Еда", "79.99");
        var notifications = new NotificationService();
        assertTrue(notifications.check(wallet, "Еда").isEmpty());
        spend("Еда", "0.01");
        assertTrue(notifications.check(wallet, "Еда").getFirst().contains("80%"));
        spend("Еда", "20");
        assertTrue(notifications.check(wallet, "Еда").getFirst().contains("исчерпан"));
        assertTrue(notifications.check(wallet, "Еда").getLast().contains("нулю"));
        spend("Еда", "1.25");
        assertTrue(notifications.check(wallet, "Еда").getFirst().contains("превышен на 1.25"));
        assertTrue(notifications.check(wallet, "Еда").getLast().contains("Расходы превысили доходы"));
    }

    @Test
    void updatedLimitUsesExistingExpenses() {
        wallet.addCategory("Еда");
        spend("Еда", "12");
        wallet.setBudget("Еда", BigDecimal.TEN);
        wallet.setBudget("Еда", new BigDecimal("50"));
        assertEquals(new BigDecimal("38.00"), remaining("Еда"));
    }

    private BigDecimal remaining(String name) {
        return wallet.getBudgets().get(name).subtract(report().categories().get(name).expense());
    }

    private WalletReport report() {
        return WalletReport.calculate(wallet, null, null, List.of());
    }

    private void spend(String name, String amount) {
        wallet.record(new Operation(Operation.Type.EXPENSE, name, new BigDecimal(amount), DAY, null));
    }

    private void earn(String name, String amount) {
        wallet.record(new Operation(Operation.Type.INCOME, name, new BigDecimal(amount), DAY, null));
    }
}
