package dio.budgeting.application;

import dio.budgeting.domain.Transaction;
import dio.budgeting.domain.TransactionRepository;
import dio.budgeting.domain.TransactionType;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

@Service
public class ListTransactionsUseCase {

    private final TransactionRepository repository;

    public ListTransactionsUseCase(TransactionRepository repository) {
        this.repository = repository;
    }

    @Tool(name = "listTransactions", resultConverter = IsoDateToolResultConverter.class,
            description = "Lists transactions within a date range (inclusive), optionally filtered by type.")
    public List<Transaction> execute(
            @ToolParam(description = "Start date in ISO format (yyyy-MM-dd). Omit for the first day of the current month",
                    required = false) LocalDate from,
            @ToolParam(description = "End date in ISO format (yyyy-MM-dd). Omit for today", required = false)
            LocalDate to,
            @ToolParam(description = "INCOME or EXPENSE. Omit to list both", required = false) TransactionType type) {
        Period period = Period.resolve(from, to);
        return repository.findByPeriod(period.from(), period.to(), type);
    }
}
