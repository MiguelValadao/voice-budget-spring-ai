package dio.budgeting.application;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

public record BalanceSummary(
        LocalDate from,
        LocalDate to,
        BigDecimal totalIncome,
        BigDecimal totalExpense,
        BigDecimal balance,
        Map<String, BigDecimal> expensesByCategory) {
}
