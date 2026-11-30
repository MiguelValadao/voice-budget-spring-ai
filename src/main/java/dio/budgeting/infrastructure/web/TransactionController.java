package dio.budgeting.infrastructure.web;

import dio.budgeting.application.BalanceSummary;
import dio.budgeting.application.CreateTransactionUseCase;
import dio.budgeting.application.DeleteTransactionUseCase;
import dio.budgeting.application.GetBalanceUseCase;
import dio.budgeting.application.ListTransactionsUseCase;
import dio.budgeting.domain.Transaction;
import dio.budgeting.domain.TransactionType;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;

/**
 * Classic REST adapter. Calls the very same use cases exposed to the model as tools.
 */
@RestController
@RequestMapping("/transactions")
public class TransactionController {

    private final CreateTransactionUseCase createTransaction;
    private final ListTransactionsUseCase listTransactions;
    private final GetBalanceUseCase getBalance;
    private final DeleteTransactionUseCase deleteTransaction;

    public TransactionController(CreateTransactionUseCase createTransaction,
                                 ListTransactionsUseCase listTransactions,
                                 GetBalanceUseCase getBalance,
                                 DeleteTransactionUseCase deleteTransaction) {
        this.createTransaction = createTransaction;
        this.listTransactions = listTransactions;
        this.getBalance = getBalance;
        this.deleteTransaction = deleteTransaction;
    }

    @PostMapping
    public ResponseEntity<Transaction> create(@Valid @RequestBody CreateTransactionRequest request) {
        Transaction created = createTransaction.execute(request.description(), request.amount(), request.type(),
                request.category(), request.date());
        return ResponseEntity.created(URI.create("/transactions/" + created.id())).body(created);
    }

    @GetMapping
    public List<Transaction> list(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) TransactionType type) {
        return listTransactions.execute(from, to, type);
    }

    @GetMapping("/balance")
    public BalanceSummary balance(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return getBalance.execute(from, to);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        deleteTransaction.execute(id);
        return ResponseEntity.noContent().build();
    }
}
