package dio.budgeting.application;

import dio.budgeting.domain.Transaction;
import dio.budgeting.domain.TransactionRepository;
import dio.budgeting.domain.TransactionType;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

@Service
public class GetBalanceUseCase {

    private final TransactionRepository repository;

    public GetBalanceUseCase(TransactionRepository repository) {
        this.repository = repository;
    }

    @Tool(name = "getBalance", resultConverter = IsoDateToolResultConverter.class,
            description = "Calculates total income, total expenses, balance and expenses per category for a date range.")
    public BalanceSummary execute(
            @ToolParam(description = "Start date in ISO format (yyyy-MM-dd). Omit for the first day of the current month",
                    required = false) LocalDate from,
            @ToolParam(description = "End date in ISO format (yyyy-MM-dd). Omit for today", required = false)
            LocalDate to) {
        Period period = Period.resolve(from, to);
        List<Transaction> transactions = repository.findByPeriod(period.from(), period.to(), null);

        BigDecimal income = sum(transactions, TransactionType.INCOME);
        BigDecimal expense = sum(transactions, TransactionType.EXPENSE);

        Map<String, BigDecimal> byCategory = new TreeMap<>();
        transactions.stream()
                .filter(t -> t.type() == TransactionType.EXPENSE)
                .forEach(t -> byCategory.merge(t.category(), t.amount(), BigDecimal::add));

        return new BalanceSummary(period.from(), period.to(), income, expense, income.subtract(expense), byCategory);
    }

    private static BigDecimal sum(List<Transaction> transactions, TransactionType type) {
        return transactions.stream()
                .filter(t -> t.type() == type)
                .map(Transaction::amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
