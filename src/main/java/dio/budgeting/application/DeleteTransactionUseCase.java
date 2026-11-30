package dio.budgeting.application;

import dio.budgeting.domain.TransactionNotFoundException;
import dio.budgeting.domain.TransactionRepository;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Service;

@Service
public class DeleteTransactionUseCase {

    private final TransactionRepository repository;

    public DeleteTransactionUseCase(TransactionRepository repository) {
        this.repository = repository;
    }

    @Tool(name = "deleteTransaction", description = "Deletes a transaction by its id. Use the list tool first to find the id.")
    public String execute(@ToolParam(description = "Transaction id") Long id) {
        repository.findById(id).orElseThrow(() -> new TransactionNotFoundException(id));
        repository.deleteById(id);
        return "Transaction " + id + " deleted";
    }
}
