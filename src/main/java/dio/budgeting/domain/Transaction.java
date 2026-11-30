package dio.budgeting.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Domain model for a financial transaction. Framework-free and always valid.
 */
public record Transaction(
        Long id,
        String description,
        BigDecimal amount,
        TransactionType type,
        String category,
        LocalDate date) {

    public Transaction {
        if (description == null || description.isBlank()) {
            throw new IllegalArgumentException("Description is required");
        }
        if (amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException("Amount must be greater than zero");
        }
        if (type == null) {
            throw new IllegalArgumentException("Type is required (INCOME or EXPENSE)");
        }
        description = description.trim();
        category = (category == null || category.isBlank()) ? "general" : category.trim().toLowerCase();
        date = date == null ? LocalDate.now() : date;
    }

    public static Transaction create(String description, BigDecimal amount, TransactionType type,
                                     String category, LocalDate date) {
        return new Transaction(null, description, amount, type, category, date);
    }
}
