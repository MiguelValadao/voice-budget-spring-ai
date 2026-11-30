package dio.budgeting.application;

import dio.budgeting.domain.Transaction;
import dio.budgeting.domain.TransactionRepository;
import dio.budgeting.domain.TransactionType;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;

@Service
public class CreateTransactionUseCase {

    private final TransactionRepository repository;

    public CreateTransactionUseCase(TransactionRepository repository) {
        this.repository = repository;
    }

    @Tool(name = "createTransaction", resultConverter = IsoDateToolResultConverter.class,
            description = "Registers a new financial transaction (an income or an expense) and returns it with its id.")
    public Transaction execute(
            @ToolParam(description = "Short description, e.g. groceries at the market") String description,
            @ToolParam(description = "Positive amount of money, e.g. 42.50") BigDecimal amount,
            @ToolParam(description = "INCOME for money received, EXPENSE for money spent") TransactionType type,
            @ToolParam(description = "Category in lower case, e.g. food, transport, salary, housing, leisure",
                    required = false) String category,
            @ToolParam(description = "Date in ISO format (yyyy-MM-dd). Omit to use today", required = false)
            LocalDate date) {
        return repository.save(Transaction.create(description, amount, type, category, date));
    }
}
