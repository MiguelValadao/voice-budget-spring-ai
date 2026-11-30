package dio.budgeting.application;

import dio.budgeting.domain.Transaction;
import dio.budgeting.domain.TransactionNotFoundException;
import dio.budgeting.domain.TransactionType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UseCasesTest {

    private static final LocalDate DAY_1 = LocalDate.of(2026, 11, 1);
    private static final LocalDate DAY_10 = LocalDate.of(2026, 11, 10);

    private InMemoryTransactionRepository repository;
    private CreateTransactionUseCase create;
    private ListTransactionsUseCase list;
    private GetBalanceUseCase balance;
    private DeleteTransactionUseCase delete;

    @BeforeEach
    void setUp() {
        repository = new InMemoryTransactionRepository();
        create = new CreateTransactionUseCase(repository);
        list = new ListTransactionsUseCase(repository);
        balance = new GetBalanceUseCase(repository);
        delete = new DeleteTransactionUseCase(repository);
    }

    @Test
    void createsTransactionWithDefaults() {
        Transaction t = create.execute("  Lunch ", new BigDecimal("25.90"), TransactionType.EXPENSE, null, null);

        assertThat(t.id()).isNotNull();
        assertThat(t.description()).isEqualTo("Lunch");
        assertThat(t.category()).isEqualTo("general");
        assertThat(t.date()).isEqualTo(LocalDate.now());
    }

    @Test
    void rejectsInvalidTransactions() {
        assertThatThrownBy(() -> create.execute("x", BigDecimal.ZERO, TransactionType.EXPENSE, null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> create.execute(" ", BigDecimal.TEN, TransactionType.EXPENSE, null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> create.execute("x", BigDecimal.TEN, null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void listsByPeriodAndType() {
        create.execute("Salary", new BigDecimal("5000"), TransactionType.INCOME, "salary", DAY_1);
        create.execute("Rent", new BigDecimal("1500"), TransactionType.EXPENSE, "housing", DAY_10);
        create.execute("Old", new BigDecimal("10"), TransactionType.EXPENSE, "food", DAY_1.minusMonths(1));

        List<Transaction> all = list.execute(DAY_1, DAY_10, null);
        List<Transaction> expenses = list.execute(DAY_1, DAY_10, TransactionType.EXPENSE);

        assertThat(all).extracting(Transaction::description).containsExactly("Salary", "Rent");
        assertThat(expenses).extracting(Transaction::description).containsExactly("Rent");
    }

    @Test
    void rejectsInvertedPeriod() {
        assertThatThrownBy(() -> list.execute(DAY_10, DAY_1, null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void calculatesBalanceAndExpensesByCategory() {
        create.execute("Salary", new BigDecimal("5000.00"), TransactionType.INCOME, "salary", DAY_1);
        create.execute("Rent", new BigDecimal("1500.00"), TransactionType.EXPENSE, "Housing", DAY_1);
        create.execute("Market", new BigDecimal("300.50"), TransactionType.EXPENSE, "food", DAY_10);
        create.execute("Restaurant", new BigDecimal("99.50"), TransactionType.EXPENSE, "food", DAY_10);

        BalanceSummary summary = balance.execute(DAY_1, DAY_10);

        assertThat(summary.totalIncome()).isEqualByComparingTo("5000");
        assertThat(summary.totalExpense()).isEqualByComparingTo("1900");
        assertThat(summary.balance()).isEqualByComparingTo("3100");
        assertThat(summary.expensesByCategory()).containsOnlyKeys("food", "housing");
        assertThat(summary.expensesByCategory().get("food")).isEqualByComparingTo("400");
    }

    @Test
    void deletesExistingTransactionAndFailsForUnknownId() {
        Transaction t = create.execute("Coffee", new BigDecimal("5"), TransactionType.EXPENSE, "food", DAY_1);

        delete.execute(t.id());

        assertThat(repository.findById(t.id())).isEmpty();
        assertThatThrownBy(() -> delete.execute(t.id())).isInstanceOf(TransactionNotFoundException.class);
    }
}
